package com.example.data.cloud

import android.content.Context
import com.example.data.model.MarkOsPermissionRegistry
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class CloudStaffInviteDraft(
    val businessId: String,
    val businessDisplayName: String,
    val ownerUserId: String,
    val invitedName: String,
    val rawPhoneInput: String,
    val role: CloudBusinessRole,
    val outletScope: CloudOutletScope,
    val assignedOutletIds: List<String>,
    val permissions: List<String>? = null,
    val permissionsCustomized: Boolean = false
)

data class ValidatedStaffInvitePayload(
    val invitationId: String,
    val normalizedPhoneE164: String,
    val cleanedName: String,
    val role: CloudBusinessRole,
    val outletScope: CloudOutletScope,
    val assignedOutletIds: List<String>,
    val permissions: List<String>,
    val permissionsCustomized: Boolean,
    val documentMap: Map<String, Any>
)

/**
 * Pure repository for Phase 4B phone-bound staff invitations, multi-tenant team management,
 * role/outlet/granular permission edits, suspension/revocation, and atomic invitation acceptance.
 *
 * Security invariants enforced 1:1 with `firestore.rules`:
 * - Only verified `OWNER` may create or revoke invitations and edit/revoke staff memberships.
 * - Never grants `OWNER` role via invitation.
 * - Pending invitations can only be listed/read/accepted by an account whose Firebase token
 *   contains the matching verified `phone_number`.
 * - Accepting an invitation executes one atomic `WriteBatch` updating the invitation to `ACCEPTED`
 *   and creating/restoring ONLY the invited business's `members/{uid}` (with exact owner-configured
 *   granular permissions) and `businessMemberships/{bizId}` docs—preserving all of the invitee's
 *   own businesses untouched.
 */
class CloudTeamAccessRepository(
    private val appContext: Context,
    private val firestoreProvider: () -> FirebaseFirestore? = {
        MarkOsCloudFoundation.getActiveFirestoreOrNull(appContext)
    },
    private val authProvider: () -> FirebaseAuth? = {
        MarkOsCloudFoundation.getActiveAuthOrNull(appContext)
    }
) {
    /**
     * Queries pending staff invitations matching the authenticated user's verified Firebase phone
     * number (`request.auth.token.phone_number`). Never attempts unverified email/phone matching.
     */
    suspend fun fetchPendingInvitationsForCurrentUser(): Result<List<CloudBusinessInvitation>> {
        val currentUser = authProvider()?.currentUser
            ?: return Result.failure(unauthenticatedFailure("Sign in before checking invitations."))
        val verifiedPhone = currentUser.phoneNumber?.trim()?.takeIf { it.isNotEmpty() }
            ?: return Result.success(emptyList())
        val db = firestoreProvider()
            ?: return Result.failure(firestoreUnavailableFailure())

        val path = CloudCollections.BUSINESS_INVITATIONS
        return try {
            val snapshot = db.collection(CloudCollections.BUSINESS_INVITATIONS)
                .whereEqualTo("invitedPhoneE164", verifiedPhone)
                .get(Source.SERVER)
                .await()
            val pending = snapshot.documents
                .mapNotNull { it.toCloudBusinessInvitationOrNull() }
                .filter { it.status == CloudInvitationStatus.PENDING.name }
                .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            Result.success(pending)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                CloudOperationFailure(
                    CloudFirestoreErrorClassifier.classifyFirestoreError(
                        exception = e,
                        operationType = OperationType.LIST,
                        path = path
                    )
                )
            )
        }
    }

    /**
     * Fetches invitations created by the active business owner (`whereEqualTo("ownerUserId", uid)`),
     * filtered cleanly to [businessId] on the client to avoid requiring extra composite indexes.
     */
    suspend fun fetchSentInvitationsForBusiness(businessId: String): Result<List<CloudBusinessInvitation>> {
        val uid = authProvider()?.currentUser?.uid
            ?: return Result.failure(unauthenticatedFailure("Sign in before loading invitations."))
        if (!CloudPaths.isValidDocumentId(businessId)) {
            return Result.failure(invalidArgumentFailure("Invalid business identifier."))
        }
        val db = firestoreProvider()
            ?: return Result.failure(firestoreUnavailableFailure())

        return try {
            val snapshot = db.collection(CloudCollections.BUSINESS_INVITATIONS)
                .whereEqualTo("ownerUserId", uid)
                .get(Source.SERVER)
                .await()
            val filtered = snapshot.documents
                .mapNotNull { it.toCloudBusinessInvitationOrNull() }
                .filter { it.businessId == businessId }
                .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            Result.success(filtered)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                CloudOperationFailure(
                    CloudFirestoreErrorClassifier.classifyFirestoreError(
                        exception = e,
                        operationType = OperationType.LIST,
                        path = CloudCollections.BUSINESS_INVITATIONS
                    )
                )
            )
        }
    }

    /**
     * Fetches the current authenticated user's own `/businesses/{businessId}/members/{uid}` document
     * (`allow get: if request.auth.uid == memberId`). Works for every role (`OWNER`, `MANAGER`,
     * `CASHIER`, `ACCOUNTANT`) so the user's individual granular permissions are always authoritative.
     */
    suspend fun fetchOwnMemberRecord(businessId: String): Result<CloudBusinessMember?> {
        val uid = authProvider()?.currentUser?.uid
            ?: return Result.failure(unauthenticatedFailure("Sign in before checking membership."))
        if (!CloudPaths.isValidDocumentId(businessId)) {
            return Result.failure(invalidArgumentFailure("Invalid business identifier."))
        }
        val db = firestoreProvider()
            ?: return Result.failure(firestoreUnavailableFailure())

        val docPath = CloudPaths.businessMember(businessId, uid)
        return try {
            val snap = db.document(docPath).get(Source.SERVER).await()
            Result.success(snap.toCloudBusinessMemberOrNull())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                CloudOperationFailure(
                    CloudFirestoreErrorClassifier.classifyFirestoreError(
                        exception = e,
                        operationType = OperationType.GET,
                        path = docPath
                    )
                )
            )
        }
    }

    /**
     * Attaches a real-time snapshot listener to the current user's `/businesses/{businessId}/members/{uid}`
     * document so permission updates, outlet changes, or membership revocations by the Owner
     * propagate immediately to connected staff devices.
     */
    fun listenToOwnMemberRecord(
        businessId: String,
        onMemberChanged: (CloudBusinessMember?) -> Unit
    ): com.google.firebase.firestore.ListenerRegistration? {
        val uid = authProvider()?.currentUser?.uid ?: return null
        if (!CloudPaths.isValidDocumentId(businessId)) return null
        val db = firestoreProvider() ?: return null
        val docPath = CloudPaths.businessMember(businessId, uid)
        return db.document(docPath).addSnapshotListener { snapshot, error ->
            if (error != null) return@addSnapshotListener
            if (snapshot == null || !snapshot.exists()) {
                onMemberChanged(null)
            } else {
                onMemberChanged(snapshot.toCloudBusinessMemberOrNull())
            }
        }
    }

    /**
     * Lists team members under `/businesses/{businessId}/members` (`OWNER` or `MANAGER` read access).
     */
    suspend fun fetchBusinessMembers(businessId: String): Result<List<CloudBusinessMember>> {
        if (authProvider()?.currentUser?.uid.isNullOrBlank()) {
            return Result.failure(unauthenticatedFailure("Sign in before loading team members."))
        }
        if (!CloudPaths.isValidDocumentId(businessId)) {
            return Result.failure(invalidArgumentFailure("Invalid business identifier."))
        }
        val db = firestoreProvider()
            ?: return Result.failure(firestoreUnavailableFailure())

        val path = "${CloudPaths.business(businessId)}/${CloudCollections.MEMBERS}"
        return try {
            val snapshot = db.collection(path)
                .get(Source.SERVER)
                .await()
            val members = snapshot.documents
                .mapNotNull { it.toCloudBusinessMemberOrNull() }
                .sortedWith(
                    compareBy<CloudBusinessMember>(
                        { roleSortOrder(it.role) },
                        { it.status != CloudMembershipStatus.ACTIVE.name },
                        { it.userId }
                    )
                )
            Result.success(members)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                CloudOperationFailure(
                    CloudFirestoreErrorClassifier.classifyFirestoreError(
                        exception = e,
                        operationType = OperationType.LIST,
                        path = path
                    )
                )
            )
        }
    }

    /**
     * Owner creates a new phone-bound invitation in `/businessInvitations/{invitationId}` and confirms
     * creation from `Source.SERVER`.
     */
    suspend fun createStaffInvitation(draft: CloudStaffInviteDraft): Result<CloudBusinessInvitation> {
        val currentUser = authProvider()?.currentUser
            ?: return Result.failure(unauthenticatedFailure("Sign in before inviting team members."))
        val uid = currentUser.uid
        val db = firestoreProvider()
            ?: return Result.failure(firestoreUnavailableFailure())

        val validated = validateAndBuildInvitePayload(inviterUid = uid, draft = draft)
            .getOrElse { return Result.failure(it) }

        val docPath = CloudPaths.businessInvitation(validated.invitationId)
        return try {
            val ref = db.document(docPath)
            ref.set(validated.documentMap).await()
            val confirmed = ref.get(Source.SERVER).await().toCloudBusinessInvitationOrNull()
                ?: CloudBusinessInvitation(
                    id = validated.invitationId,
                    invitationId = validated.invitationId,
                    businessId = draft.businessId,
                    ownerUserId = draft.ownerUserId,
                    businessDisplayName = draft.businessDisplayName,
                    invitedPhoneE164 = validated.normalizedPhoneE164,
                    invitedName = validated.cleanedName,
                    role = validated.role.name,
                    outletScope = validated.outletScope.name,
                    assignedOutletIds = validated.assignedOutletIds,
                    status = CloudInvitationStatus.PENDING.name,
                    invitedByUserId = uid,
                    permissions = validated.permissions,
                    permissionsCustomized = validated.permissionsCustomized
                )
            Result.success(confirmed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                CloudOperationFailure(
                    CloudFirestoreErrorClassifier.classifyFirestoreError(
                        exception = e,
                        operationType = OperationType.WRITE,
                        path = docPath
                    )
                )
            )
        }
    }

    /**
     * Owner revokes a still-pending invitation (`PENDING -> REVOKED`).
     */
    suspend fun revokePendingInvitation(invitationId: String): Result<Unit> {
        if (authProvider()?.currentUser?.uid.isNullOrBlank()) {
            return Result.failure(unauthenticatedFailure("Sign in before revoking invitations."))
        }
        if (!CloudPaths.isValidDocumentId(invitationId)) {
            return Result.failure(invalidArgumentFailure("Invalid invitation identifier."))
        }
        val db = firestoreProvider()
            ?: return Result.failure(firestoreUnavailableFailure())

        val docPath = CloudPaths.businessInvitation(invitationId)
        return try {
            db.document(docPath).update(
                mapOf(
                    "status" to CloudInvitationStatus.REVOKED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                CloudOperationFailure(
                    CloudFirestoreErrorClassifier.classifyFirestoreError(
                        exception = e,
                        operationType = OperationType.UPDATE,
                        path = docPath
                    )
                )
            )
        }
    }

    /**
     * Verified invitee atomically accepts a `PENDING` invitation into:
     * 1. `/businessInvitations/{invitationId}` (`ACCEPTED` + `acceptedByUid`)
     * 2. `/businesses/{businessId}/members/{uid}` (`ACTIVE`, role, outletScope & custom permissions matching invite)
     * 3. `/users/{uid}/businessMemberships/{businessId}` (`ACTIVE` index for quick workspace switching)
     *
     * Handles both brand-new joiners and previously `REVOKED` staff being re-invited cleanly
     * without overwriting `createdAt` on existing docs. Never modifies any other business.
     */
    suspend fun acceptInvitationAtomically(invitationId: String): Result<CloudBusinessInvitation> {
        val currentUser = authProvider()?.currentUser
            ?: return Result.failure(unauthenticatedFailure("Sign in with your invited mobile number first."))
        val uid = currentUser.uid
        val verifiedPhone = currentUser.phoneNumber?.trim()?.takeIf { it.isNotEmpty() }
            ?: return Result.failure(
                CloudOperationFailure(
                    ClassifiedCloudError(
                        category = CloudFailureCategory.PERMISSION_DENIED,
                        code = "PHONE_VERIFICATION_REQUIRED",
                        userMessage = "Verify your mobile number via OTP before accepting a staff invitation.",
                        actionGuidance = "Link or sign in with the invited mobile number.",
                        isPermanent = true,
                        operation = OperationType.WRITE.value
                    )
                )
            )
        if (!CloudPaths.isValidDocumentId(invitationId)) {
            return Result.failure(invalidArgumentFailure("Invalid invitation identifier."))
        }
        val db = firestoreProvider()
            ?: return Result.failure(firestoreUnavailableFailure())

        val invPath = CloudPaths.businessInvitation(invitationId)
        return try {
            val invSnap = db.document(invPath).get(Source.SERVER).await()
            val invite = invSnap.toCloudBusinessInvitationOrNull()
                ?: return Result.failure(invalidArgumentFailure("This invitation was not found or was removed."))

            if (invite.status != CloudInvitationStatus.PENDING.name) {
                return Result.failure(
                    CloudOperationFailure(
                        ClassifiedCloudError(
                            category = CloudFailureCategory.DOCUMENT_CONFLICT,
                            code = "INVITATION_NOT_PENDING",
                            userMessage = if (invite.status == CloudInvitationStatus.ACCEPTED.name) {
                                "This invitation has already been accepted."
                            } else {
                                "This invitation was cancelled by the business owner."
                            },
                            isPermanent = true,
                            operation = OperationType.WRITE.value
                        )
                    )
                )
            }
            if (invite.invitedPhoneE164 != verifiedPhone) {
                return Result.failure(
                    CloudOperationFailure(
                        ClassifiedCloudError(
                            category = CloudFailureCategory.PERMISSION_DENIED,
                            code = "INVITE_PHONE_MISMATCH",
                            userMessage = "This invitation belongs to a different mobile number.",
                            isPermanent = true,
                            operation = OperationType.WRITE.value
                        )
                    )
                )
            }

            val memberPath = CloudPaths.businessMember(invite.businessId, uid)
            val indexPath = CloudPaths.userBusinessMembershipIndex(uid, invite.businessId)
            val existingMemberSnap = runCatching { db.document(memberPath).get(Source.SERVER).await() }.getOrNull()
            val existingIndexSnap = runCatching { db.document(indexPath).get(Source.SERVER).await() }.getOrNull()

            if (existingMemberSnap?.exists() == true &&
                existingMemberSnap.getString("status") == CloudMembershipStatus.ACTIVE.name
            ) {
                return Result.failure(
                    CloudOperationFailure(
                        ClassifiedCloudError(
                            category = CloudFailureCategory.DOCUMENT_CONFLICT,
                            code = "ALREADY_ACTIVE_MEMBER",
                            userMessage = "You are already an active team member of ${invite.businessDisplayName}.",
                            isPermanent = true,
                            operation = OperationType.WRITE.value
                        )
                    )
                )
            }

            val batch = db.batch()
            // 1. Mark invitation ACCEPTED
            batch.update(
                db.document(invPath),
                mapOf(
                    "status" to CloudInvitationStatus.ACCEPTED.name,
                    "acceptedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // 2. Create or reactivate authoritative member doc preserving exact owner-configured permissions
            if (existingMemberSnap?.exists() == true) {
                val updateMap = mutableMapOf<String, Any>(
                    "role" to invite.role,
                    "outletScope" to invite.outletScope,
                    "assignedOutletIds" to invite.assignedOutletIds,
                    "status" to CloudMembershipStatus.ACTIVE.name,
                    "invitedByUserId" to invite.invitedByUserId,
                    "invitationId" to invite.invitationId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (invite.permissionsCustomized || invite.permissions.isNotEmpty()) {
                    updateMap["permissions"] = invite.permissions
                    updateMap["permissionsCustomized"] = invite.permissionsCustomized
                }
                batch.update(db.document(memberPath), updateMap)
            } else {
                batch.set(
                    db.document(memberPath),
                    CloudBusinessMember(
                        businessId = invite.businessId,
                        userId = uid,
                        role = invite.role,
                        outletScope = invite.outletScope,
                        assignedOutletIds = invite.assignedOutletIds,
                        status = CloudMembershipStatus.ACTIVE.name,
                        invitedByUserId = invite.invitedByUserId,
                        invitationId = invite.invitationId,
                        permissions = invite.permissions,
                        permissionsCustomized = invite.permissionsCustomized
                    ).toCreateMap()
                )
            }

            // 3. Create or update user's membership index
            if (existingIndexSnap?.exists() == true) {
                batch.update(
                    db.document(indexPath),
                    mapOf(
                        "businessDisplayName" to invite.businessDisplayName,
                        "role" to invite.role,
                        "status" to CloudMembershipStatus.ACTIVE.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    db.document(indexPath),
                    CloudUserBusinessMembershipIndex(
                        userId = uid,
                        businessId = invite.businessId,
                        businessDisplayName = invite.businessDisplayName,
                        role = invite.role,
                        status = CloudMembershipStatus.ACTIVE.name
                    ).toCreateMap()
                )
            }

            batch.commit().await()
            Result.success(
                invite.copy(
                    status = CloudInvitationStatus.ACCEPTED.name,
                    acceptedByUid = uid
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                CloudOperationFailure(
                    CloudFirestoreErrorClassifier.classifyFirestoreError(
                        exception = e,
                        operationType = OperationType.WRITE,
                        path = invPath
                    )
                )
            )
        }
    }

    /**
     * Owner atomically updates a non-owner staff member's role, outlet assignment, status, and
     * individual granular permissions across both `/businesses/{businessId}/members/{memberUid}` and
     * `/users/{memberUid}/businessMemberships/{businessId}` so UI indices and enforcement never drift.
     */
    suspend fun updateMemberAccessAtomically(
        businessId: String,
        businessDisplayName: String,
        memberUid: String,
        newRole: CloudBusinessRole,
        newOutletScope: CloudOutletScope,
        newAssignedOutletIds: List<String>,
        newStatus: CloudMembershipStatus,
        newPermissions: List<String>? = null,
        permissionsCustomized: Boolean? = null
    ): Result<Unit> {
        val actorUid = authProvider()?.currentUser?.uid
            ?: return Result.failure(unauthenticatedFailure("Sign in as business owner to manage access."))
        if (!CloudPaths.isValidDocumentId(businessId) || !CloudPaths.isValidDocumentId(memberUid)) {
            return Result.failure(invalidArgumentFailure("Invalid business or staff identifier."))
        }
        if (memberUid == actorUid) {
            return Result.failure(invalidArgumentFailure("Owners cannot demote or revoke their own owner access."))
        }
        if (newRole == CloudBusinessRole.OWNER) {
            return Result.failure(invalidArgumentFailure("Only Manager, Cashier, or Accountant roles can be assigned to staff."))
        }

        val cleanedOutlets = if (newOutletScope == CloudOutletScope.ALL_OUTLETS) {
            emptyList()
        } else {
            newAssignedOutletIds.filter { CloudPaths.isValidDocumentId(it) }.distinct()
                .take(CloudBusinessMember.MAX_ASSIGNED_OUTLETS)
        }
        if (newOutletScope == CloudOutletScope.ASSIGNED_OUTLETS && cleanedOutlets.isEmpty()) {
            return Result.failure(invalidArgumentFailure("Select at least one outlet when using Assigned Outlets scope."))
        }

        val resolvedPerms: List<String>? = newPermissions?.let {
            MarkOsPermissionRegistry.resolveWithDependencies(it)
                .sorted()
                .take(CloudBusinessMember.MAX_CUSTOM_PERMISSIONS)
        }
        val resolvedCustomized: Boolean? = if (resolvedPerms != null) {
            val defaultSet = MarkOsPermissionRegistry.defaultPermissionsForRole(newRole)
            permissionsCustomized ?: (resolvedPerms.toSet() != defaultSet)
        } else {
            permissionsCustomized
        }

        val db = firestoreProvider()
            ?: return Result.failure(firestoreUnavailableFailure())

        val memberPath = CloudPaths.businessMember(businessId, memberUid)
        val indexPath = CloudPaths.userBusinessMembershipIndex(memberUid, businessId)
        return try {
            val batch = db.batch()
            val memberUpdateMap = mutableMapOf<String, Any>(
                "role" to newRole.name,
                "outletScope" to newOutletScope.name,
                "assignedOutletIds" to cleanedOutlets,
                "status" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (resolvedPerms != null) {
                memberUpdateMap["permissions"] = resolvedPerms
                memberUpdateMap["permissionsCustomized"] = resolvedCustomized ?: true
            }
            batch.update(db.document(memberPath), memberUpdateMap)

            val existingIndex = runCatching { db.document(indexPath).get(Source.SERVER).await() }.getOrNull()
            if (existingIndex?.exists() == true) {
                batch.update(
                    db.document(indexPath),
                    mapOf(
                        "businessDisplayName" to businessDisplayName,
                        "role" to newRole.name,
                        "status" to newStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    db.document(indexPath),
                    CloudUserBusinessMembershipIndex(
                        userId = memberUid,
                        businessId = businessId,
                        businessDisplayName = businessDisplayName,
                        role = newRole.name,
                        status = newStatus.name
                    ).toCreateMap()
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                CloudOperationFailure(
                    CloudFirestoreErrorClassifier.classifyFirestoreError(
                        exception = e,
                        operationType = OperationType.WRITE,
                        path = memberPath
                    )
                )
            )
        }
    }

    private fun unauthenticatedFailure(message: String): CloudOperationFailure =
        CloudOperationFailure(
            ClassifiedCloudError(
                category = CloudFailureCategory.UNAUTHENTICATED,
                code = "UNAUTHENTICATED",
                userMessage = message,
                isPermanent = true,
                operation = OperationType.GET.value
            )
        )

    private fun firestoreUnavailableFailure(): CloudOperationFailure =
        CloudOperationFailure(
            ClassifiedCloudError(
                category = CloudFailureCategory.CONFIGURATION_MISMATCH,
                code = "FIRESTORE_UNAVAILABLE",
                userMessage = "Cloud database is unavailable in this build.",
                isPermanent = true,
                operation = OperationType.WRITE.value
            )
        )

    private fun invalidArgumentFailure(message: String): CloudOperationFailure =
        CloudOperationFailure(
            ClassifiedCloudError(
                category = CloudFailureCategory.INVALID_DOCUMENT_DATA,
                code = "INVALID_ARGUMENT",
                userMessage = message,
                isPermanent = false,
                operation = OperationType.WRITE.value
            )
        )

    companion object {
        fun generateInvitationId(): String =
            "inv_${UUID.randomUUID().toString().replace("-", "").take(18)}"

        fun validateAndBuildInvitePayload(
            inviterUid: String,
            draft: CloudStaffInviteDraft,
            invitationId: String = generateInvitationId()
        ): Result<ValidatedStaffInvitePayload> {
            if (!CloudPaths.isValidDocumentId(inviterUid) ||
                !CloudPaths.isValidDocumentId(draft.businessId) ||
                !CloudPaths.isValidDocumentId(draft.ownerUserId) ||
                !CloudPaths.isValidDocumentId(invitationId)
            ) {
                return Result.failure(
                    IllegalArgumentException("Invalid business or account identifier.")
                )
            }
            val cleanName = draft.invitedName.trim()
                .take(CloudBusinessInvitation.MAX_INVITED_NAME_LENGTH)
            if (cleanName.length < 2) {
                return Result.failure(IllegalArgumentException("Enter the staff member's name (at least 2 characters)."))
            }
            val normalizedPhone = PhoneNumberNormalizer.normalizeToE164(draft.rawPhoneInput)
                ?: return Result.failure(
                    IllegalArgumentException(
                        PhoneNumberNormalizer.validateIndianMobileInput(draft.rawPhoneInput)
                            ?: "Enter a valid mobile number with country code."
                    )
                )
            if (draft.role == CloudBusinessRole.OWNER) {
                return Result.failure(IllegalArgumentException("Select Manager, Cashier, or Accountant role for staff."))
            }
            val cleanedOutlets = if (draft.outletScope == CloudOutletScope.ALL_OUTLETS) {
                emptyList()
            } else {
                draft.assignedOutletIds.filter { CloudPaths.isValidDocumentId(it) }.distinct()
                    .take(CloudBusinessMember.MAX_ASSIGNED_OUTLETS)
            }
            if (draft.outletScope == CloudOutletScope.ASSIGNED_OUTLETS && cleanedOutlets.isEmpty()) {
                return Result.failure(IllegalArgumentException("Choose at least one outlet for assigned staff."))
            }
            val cleanBusinessName = draft.businessDisplayName.trim().take(100)
            if (cleanBusinessName.isEmpty()) {
                return Result.failure(IllegalArgumentException("Business name is missing."))
            }

            val defaultRolePerms = MarkOsPermissionRegistry.defaultPermissionsForRole(draft.role)
            val resolvedPermissions: List<String> = if (draft.permissions != null) {
                MarkOsPermissionRegistry.resolveWithDependencies(draft.permissions)
                    .sorted()
                    .take(CloudBusinessMember.MAX_CUSTOM_PERMISSIONS)
            } else {
                emptyList()
            }
            val isCustomized = draft.permissionsCustomized ||
                (draft.permissions != null && resolvedPermissions.toSet() != defaultRolePerms)

            val invitation = CloudBusinessInvitation(
                id = invitationId,
                invitationId = invitationId,
                businessId = draft.businessId,
                ownerUserId = draft.ownerUserId,
                businessDisplayName = cleanBusinessName,
                invitedPhoneE164 = normalizedPhone,
                invitedName = cleanName,
                role = draft.role.name,
                outletScope = draft.outletScope.name,
                assignedOutletIds = cleanedOutlets,
                status = CloudInvitationStatus.PENDING.name,
                invitedByUserId = inviterUid,
                permissions = resolvedPermissions,
                permissionsCustomized = isCustomized
            )
            return Result.success(
                ValidatedStaffInvitePayload(
                    invitationId = invitationId,
                    normalizedPhoneE164 = normalizedPhone,
                    cleanedName = cleanName,
                    role = draft.role,
                    outletScope = draft.outletScope,
                    assignedOutletIds = cleanedOutlets,
                    permissions = resolvedPermissions,
                    permissionsCustomized = isCustomized,
                    documentMap = invitation.toCreateMap()
                )
            )
        }

        private fun roleSortOrder(role: String): Int = when (role) {
            CloudBusinessRole.OWNER.name -> 0
            CloudBusinessRole.MANAGER.name -> 1
            CloudBusinessRole.CASHIER.name -> 2
            CloudBusinessRole.ACCOUNTANT.name -> 3
            else -> 4
        }

        private fun DocumentSnapshot.toCloudBusinessInvitationOrNull(): CloudBusinessInvitation? {
            if (!exists()) return null
            val rawInvId = getString("invitationId")?.takeIf { it.isNotBlank() } ?: id
            val rawBizId = getString("businessId")?.takeIf { it.isNotBlank() } ?: return null
            val rawOwnerId = getString("ownerUserId")?.takeIf { it.isNotBlank() } ?: return null
            val rawBizName = getString("businessDisplayName")?.takeIf { it.isNotBlank() } ?: ""
            val rawPhone = getString("invitedPhoneE164")?.takeIf { it.isNotBlank() } ?: return null
            val rawName = getString("invitedName")?.takeIf { it.isNotBlank() } ?: "Staff"
            val rawRole = CloudBusinessRole.parseOrDefault(getString("role")).name
            val rawScope = CloudOutletScope.parseOrDefault(getString("outletScope")).name
            @Suppress("UNCHECKED_CAST")
            val outlets = (get("assignedOutletIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            @Suppress("UNCHECKED_CAST")
            val perms = (get("permissions") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val customized = getBoolean("permissionsCustomized") ?: perms.isNotEmpty()
            val rawStatus = CloudInvitationStatus.parseOrDefault(getString("status")).name
            val inviter = getString("invitedByUserId").orEmpty()
            val acceptedBy = getString("acceptedByUid")
            return CloudBusinessInvitation(
                id = id,
                invitationId = rawInvId,
                businessId = rawBizId,
                ownerUserId = rawOwnerId,
                businessDisplayName = rawBizName,
                invitedPhoneE164 = rawPhone,
                invitedName = rawName,
                role = rawRole,
                outletScope = rawScope,
                assignedOutletIds = outlets,
                status = rawStatus,
                invitedByUserId = inviter,
                acceptedByUid = acceptedBy,
                permissions = perms,
                permissionsCustomized = customized,
                createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
        }

        private fun DocumentSnapshot.toCloudBusinessMemberOrNull(): CloudBusinessMember? {
            if (!exists()) return null
            val rawBizId = getString("businessId")?.takeIf { it.isNotBlank() } ?: return null
            val rawUid = getString("userId")?.takeIf { it.isNotBlank() } ?: id
            val rawRole = CloudBusinessRole.parseOrDefault(getString("role")).name
            val rawScope = CloudOutletScope.parseOrDefault(getString("outletScope")).name
            @Suppress("UNCHECKED_CAST")
            val outlets = (get("assignedOutletIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            @Suppress("UNCHECKED_CAST")
            val perms = (get("permissions") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val customized = getBoolean("permissionsCustomized") ?: perms.isNotEmpty()
            val rawStatus = CloudMembershipStatus.parseOrDefault(getString("status")).name
            return CloudBusinessMember(
                id = id,
                businessId = rawBizId,
                userId = rawUid,
                role = rawRole,
                outletScope = rawScope,
                assignedOutletIds = outlets,
                status = rawStatus,
                invitedByUserId = getString("invitedByUserId").orEmpty(),
                invitationId = getString("invitationId"),
                permissions = perms,
                permissionsCustomized = customized,
                createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
        }
    }
}
