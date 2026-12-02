package com.example.data.cloud

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

sealed interface CloudProfileServerReadResult {
    data class Found(
        val profile: CloudUserProfile,
        val fromServer: Boolean,
        val verifiedAtEpochMs: Long
    ) : CloudProfileServerReadResult

    data class NotFound(
        val fromServer: Boolean,
        val verifiedAtEpochMs: Long
    ) : CloudProfileServerReadResult
}

data class CloudProfileWriteVerificationResult(
    val profile: CloudUserProfile,
    val wasCreated: Boolean,
    val privateContactSynced: Boolean,
    val fromServer: Boolean,
    val verifiedAtEpochMs: Long
)

data class CloudOperationFailure(
    val classified: ClassifiedCloudError,
    override val cause: Throwable? = null
) : Exception(classified.userMessage, cause)

/**
 * Authorized Cloud Firestore repository for `/users/{uid}`, `/users/{uid}/private/contact`,
 * and `/users/{uid}/businessMemberships`.
 *
 * Phase 2C invariants:
 * - Strictly uses the existing Phase 1C schema (`CloudTenantSchema.kt`) and security rules.
 * - Never creates unrestricted test collections or bypasses rules.
 * - Always verifies persistence and connectivity using `Source.SERVER` and `!snapshot.metadata.isFromCache`.
 * - Preserves immutable `userId` and `createdAt` timestamps on updates; retries are idempotent.
 * - Isolates email and phone strictly inside `/users/{uid}/private/contact`.
 */
class CloudUserProfileRepository(
    private val appContext: Context,
    private val firestoreProvider: () -> FirebaseFirestore? = {
        MarkOsCloudFoundation.getActiveFirestoreOrNull(appContext)
    },
    private val authProvider: () -> FirebaseAuth? = {
        MarkOsCloudFoundation.getActiveAuthOrNull(appContext)
    }
) {
    /**
     * Performs a genuine server-confirmed read of `/users/{uid}` (`Source.SERVER`).
     * Never treats a cached Firestore snapshot as a confirmed live cloud connection.
     */
    suspend fun fetchOwnUserProfileFromServer(): Result<CloudProfileServerReadResult> {
        val uid = resolveAuthorizedUid().getOrElse { return Result.failure(it) }
        val db = resolveFirestore().getOrElse { return Result.failure(it) }
        val path = CloudPaths.userProfile(uid)

        return try {
            val snapshot = db.document(path).get(Source.SERVER).await()
            val fromServer = !snapshot.metadata.isFromCache
            val verifiedAt = System.currentTimeMillis()
            if (!fromServer) {
                return Result.failure(
                    CloudOperationFailure(
                        ClassifiedCloudError(
                            category = CloudFailureCategory.UNAVAILABLE,
                            code = "CACHE_ONLY_RESPONSE",
                            userMessage = "Received cached data instead of a live server response.",
                            actionGuidance = "Check internet connectivity and verify again.",
                            isPermanent = false,
                            operation = OperationType.GET.value,
                            sanitizedPath = CloudFirestoreErrorClassifier.sanitizePathForDiagnostics(path)
                        )
                    )
                )
            }

            if (!snapshot.exists()) {
                Result.success(
                    CloudProfileServerReadResult.NotFound(
                        fromServer = true,
                        verifiedAtEpochMs = verifiedAt
                    )
                )
            } else {
                val profile = snapshot.toObject(
                    CloudUserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: CloudUserProfile(
                    id = snapshot.id,
                    userId = snapshot.getString("userId").orEmpty(),
                    displayName = snapshot.getString("displayName").orEmpty(),
                    preferredLanguage = snapshot.getString("preferredLanguage") ?: "en",
                    activeBusinessId = snapshot.getString("activeBusinessId"),
                    activeOutletId = snapshot.getString("activeOutletId"),
                    createdAt = snapshot.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                    updatedAt = snapshot.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                )
                Result.success(
                    CloudProfileServerReadResult.Found(
                        profile = profile,
                        fromServer = true,
                        verifiedAtEpochMs = verifiedAt
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(
                CloudOperationFailure(
                    CloudFirestoreErrorClassifier.classifyFirestoreError(e, OperationType.GET, path),
                    e
                )
            )
        }
    }

    /**
     * Explicit, idempotent profile creation or authorized update for `/users/{uid}` and isolated
     * `/users/{uid}/private/contact`, followed by a `Source.SERVER` readback confirmation.
     */
    suspend fun createOrUpdateOwnUserProfile(
        displayName: String,
        preferredLanguage: String,
        privateEmail: String? = null,
        privatePhone: String? = null
    ): Result<CloudProfileWriteVerificationResult> {
        val uid = resolveAuthorizedUid().getOrElse { return Result.failure(it) }
        val db = resolveFirestore().getOrElse { return Result.failure(it) }
        val profilePath = CloudPaths.userProfile(uid)
        val contactPath = CloudPaths.userPrivateContact(uid)

        val validatedProfile = validateProfileInputs(
            uid = uid,
            displayName = displayName,
            preferredLanguage = preferredLanguage
        ).getOrElse { return Result.failure(it) }

        val sanitizedEmail = privateEmail?.trim()?.takeIf { it.isNotEmpty() }
            ?.take(CloudUserPrivateContact.MAX_EMAIL_LENGTH)
        val sanitizedPhone = privatePhone?.trim()?.takeIf { it.isNotEmpty() }
            ?.take(CloudUserPrivateContact.MAX_PHONE_LENGTH)

        var activeOp = OperationType.GET
        var activePath = profilePath
        return try {
            val profileRef = db.document(profilePath)
            val existingSnapshot = profileRef.get(Source.SERVER).await()
            val wasCreated: Boolean

            if (!existingSnapshot.exists()) {
                activeOp = OperationType.CREATE
                profileRef.set(validatedProfile.toCreateMap()).await()
                wasCreated = true
            } else {
                activeOp = OperationType.UPDATE
                profileRef.update(validatedProfile.toAuthorizedUpdateMap(includeActiveSelection = false)).await()
                wasCreated = false
            }

            // Isolate PII strictly under /users/{uid}/private/contact when available
            var contactSynced = false
            if (sanitizedEmail != null || sanitizedPhone != null) {
                activePath = contactPath
                val contactRef = db.document(contactPath)
                activeOp = OperationType.GET
                val existingContact = contactRef.get(Source.SERVER).await()
                val contactModel = CloudUserPrivateContact(
                    userId = uid,
                    email = sanitizedEmail,
                    phone = sanitizedPhone
                )
                if (!existingContact.exists()) {
                    activeOp = OperationType.CREATE
                    contactRef.set(contactModel.toWriteMap()).await()
                } else {
                    activeOp = OperationType.UPDATE
                    contactRef.update(contactModel.toAuthorizedUpdateMap()).await()
                }
                contactSynced = true
            }

            // Server readback confirmation (never treat local cached write as verified!)
            activePath = profilePath
            activeOp = OperationType.GET
            val confirmedSnapshot = profileRef.get(Source.SERVER).await()
            val fromServer = !confirmedSnapshot.metadata.isFromCache
            if (!fromServer || !confirmedSnapshot.exists()) {
                return Result.failure(
                    CloudOperationFailure(
                        ClassifiedCloudError(
                            category = CloudFailureCategory.UNAVAILABLE,
                            code = "SERVER_CONFIRMATION_FAILED",
                            userMessage = "Profile could not be confirmed from the cloud server.",
                            actionGuidance = "Check internet connectivity and verify again.",
                            isPermanent = false,
                            operation = OperationType.GET.value,
                            sanitizedPath = CloudFirestoreErrorClassifier.sanitizePathForDiagnostics(profilePath)
                        )
                    )
                )
            }

            val confirmedProfile = confirmedSnapshot.toObject(
                CloudUserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: validatedProfile

            Result.success(
                CloudProfileWriteVerificationResult(
                    profile = confirmedProfile,
                    wasCreated = wasCreated,
                    privateContactSynced = contactSynced,
                    fromServer = true,
                    verifiedAtEpochMs = System.currentTimeMillis()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, activeOp, activePath)
            Result.failure(
                CloudOperationFailure(
                    CloudFirestoreErrorClassifier.classifyFirestoreError(e, activeOp, activePath),
                    e
                )
            )
        }
    }

    /**
     * Lists the authenticated user's own business memberships from `/users/{uid}/businessMemberships`
     * via `Source.SERVER` (strictly user-scoped, matching `allow list: if request.auth.uid == userId`).
     */
    suspend fun fetchOwnBusinessMembershipsFromServer(): Result<List<CloudUserBusinessMembershipIndex>> {
        val uid = resolveAuthorizedUid().getOrElse { return Result.failure(it) }
        val db = resolveFirestore().getOrElse { return Result.failure(it) }
        val path = "${CloudCollections.USERS}/$uid/${CloudCollections.USER_BUSINESS_MEMBERSHIPS}"

        return try {
            val querySnapshot = db.collection(CloudCollections.USERS)
                .document(uid)
                .collection(CloudCollections.USER_BUSINESS_MEMBERSHIPS)
                .get(Source.SERVER)
                .await()

            val memberships = querySnapshot.documents.mapNotNull { doc ->
                doc.toObject(
                    CloudUserBusinessMembershipIndex::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            Result.success(memberships)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(
                CloudOperationFailure(
                    CloudFirestoreErrorClassifier.classifyFirestoreError(e, OperationType.LIST, path),
                    e
                )
            )
        }
    }

    /**
     * Reads the authenticated user's isolated owner-only contact document
     * `/users/{uid}/private/contact` from `Source.SERVER`.
     */
    suspend fun fetchOwnPrivateContactFromServer(): Result<CloudUserPrivateContact?> {
        val uid = resolveAuthorizedUid().getOrElse { return Result.failure(it) }
        val db = resolveFirestore().getOrElse { return Result.failure(it) }
        val path = CloudPaths.userPrivateContact(uid)

        return try {
            val snapshot = db.document(path).get(Source.SERVER).await()
            if (!snapshot.exists()) {
                Result.success(null)
            } else {
                val contact = snapshot.toObject(
                    CloudUserPrivateContact::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: CloudUserPrivateContact(
                    id = snapshot.id,
                    userId = snapshot.getString("userId") ?: uid,
                    email = snapshot.getString("email"),
                    phone = snapshot.getString("phone"),
                    updatedAt = snapshot.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                )
                Result.success(contact)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(
                CloudOperationFailure(
                    CloudFirestoreErrorClassifier.classifyFirestoreError(e, OperationType.GET, path),
                    e
                )
            )
        }
    }

    /**
     * Persists the authenticated merchant's selected `activeBusinessId` and `activeOutletId`
     * on `/users/{uid}` and confirms from `Source.SERVER`.
     * Preserves immutable `userId` and `createdAt`; initializes `/users/{uid}` cleanly if needed.
     */
    suspend fun updateActiveBusinessSelection(
        businessId: String,
        outletId: String?,
        fallbackDisplayName: String,
        fallbackLanguage: String
    ): Result<CloudUserProfile> {
        val uid = resolveAuthorizedUid().getOrElse { return Result.failure(it) }
        val db = resolveFirestore().getOrElse { return Result.failure(it) }
        val profilePath = CloudPaths.userProfile(uid)

        val validated = validateProfileInputs(
            uid = uid,
            displayName = fallbackDisplayName,
            preferredLanguage = fallbackLanguage,
            activeBusinessId = businessId,
            activeOutletId = outletId
        ).getOrElse { return Result.failure(it) }

        var activeOp = OperationType.GET
        return try {
            val profileRef = db.document(profilePath)
            val existing = profileRef.get(Source.SERVER).await()
            if (!existing.exists()) {
                activeOp = OperationType.CREATE
                profileRef.set(validated.toCreateMap()).await()
            } else {
                activeOp = OperationType.UPDATE
                profileRef.update(
                    mapOf(
                        "activeBusinessId" to businessId,
                        "activeOutletId" to outletId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            activeOp = OperationType.GET
            val confirmed = profileRef.get(Source.SERVER).await()
            val profile = confirmed.toObject(
                CloudUserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: validated
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, activeOp, profilePath)
            Result.failure(
                CloudOperationFailure(
                    CloudFirestoreErrorClassifier.classifyFirestoreError(e, activeOp, profilePath),
                    e
                )
            )
        }
    }

    private fun resolveAuthorizedUid(): Result<String> {
        val uid = authProvider()?.currentUser?.uid
        if (uid.isNullOrBlank() || !CloudPaths.isValidDocumentId(uid)) {
            return Result.failure(
                CloudOperationFailure(
                    ClassifiedCloudError(
                        category = CloudFailureCategory.UNAUTHENTICATED,
                        code = "UNAUTHENTICATED",
                        userMessage = "Sign in with Google before accessing cloud user records.",
                        actionGuidance = "Use Continue with Google to sign in.",
                        isPermanent = true,
                        operation = OperationType.GET.value
                    )
                )
            )
        }
        return Result.success(uid)
    }

    private fun resolveFirestore(): Result<FirebaseFirestore> {
        val db = firestoreProvider()
            ?: return Result.failure(
                CloudOperationFailure(
                    ClassifiedCloudError(
                        category = CloudFailureCategory.CONFIGURATION_MISMATCH,
                        code = "FIRESTORE_UNAVAILABLE",
                        userMessage = "Cloud Firestore is not configured for this build.",
                        actionGuidance = "Verify google-services.json and firestore_database_id configuration.",
                        isPermanent = true,
                        operation = OperationType.GET.value
                    )
                )
            )
        return Result.success(db)
    }

    companion object {
        /**
         * Pure pre-write validator ensuring 1:1 compliance with Phase 1C `isValidUserProfile()` rules.
         */
        fun validateProfileInputs(
            uid: String,
            displayName: String,
            preferredLanguage: String,
            activeBusinessId: String? = null,
            activeOutletId: String? = null
        ): Result<CloudUserProfile> {
            if (!CloudPaths.isValidDocumentId(uid)) {
                return Result.failure(
                    CloudOperationFailure(
                        ClassifiedCloudError(
                            category = CloudFailureCategory.INVALID_DOCUMENT_DATA,
                            code = "INVALID_USER_ID",
                            userMessage = "Authenticated user identifier does not match required document ID format.",
                            isPermanent = true
                        )
                    )
                )
            }
            val cleanName = CloudUserProfile.sanitizeDisplayName(displayName)
            if (cleanName.isBlank() || cleanName.length > CloudUserProfile.MAX_DISPLAY_NAME_LENGTH) {
                return Result.failure(
                    CloudOperationFailure(
                        ClassifiedCloudError(
                            category = CloudFailureCategory.INVALID_DOCUMENT_DATA,
                            code = "INVALID_DISPLAY_NAME",
                            userMessage = "Display name must be between 1 and 80 characters.",
                            isPermanent = true
                        )
                    )
                )
            }
            val cleanLang = CloudUserProfile.sanitizeLanguageCode(preferredLanguage)
            if (activeBusinessId != null && !CloudPaths.isValidDocumentId(activeBusinessId)) {
                return Result.failure(
                    CloudOperationFailure(
                        ClassifiedCloudError(
                            category = CloudFailureCategory.INVALID_DOCUMENT_DATA,
                            code = "INVALID_BUSINESS_ID",
                            userMessage = "Selected business ID format is invalid.",
                            isPermanent = true
                        )
                    )
                )
            }
            if (activeOutletId != null && !CloudPaths.isValidDocumentId(activeOutletId)) {
                return Result.failure(
                    CloudOperationFailure(
                        ClassifiedCloudError(
                            category = CloudFailureCategory.INVALID_DOCUMENT_DATA,
                            code = "INVALID_OUTLET_ID",
                            userMessage = "Selected outlet ID format is invalid.",
                            isPermanent = true
                        )
                    )
                )
            }
            return Result.success(
                CloudUserProfile(
                    userId = uid,
                    displayName = cleanName,
                    preferredLanguage = cleanLang,
                    activeBusinessId = activeBusinessId,
                    activeOutletId = activeOutletId
                )
            )
        }
    }
}
