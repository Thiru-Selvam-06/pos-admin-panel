package com.example.data.cloud

import android.content.Context
import com.example.data.model.StoreSettingsEntity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Input contract for atomic four-document founding business registration.
 * Keeps [businessId] and [outletId] stable across retries so repeated attempts never create
 * duplicate businesses or partial records.
 */
data class CloudBusinessRegistrationDraft(
    val businessId: String = generateStableBusinessId(),
    val outletId: String = generateStableOutletId(),
    val displayName: String,
    val legalName: String? = null,
    val gstin: String? = null,
    val businessType: String? = null,
    val businessPhone: String? = null,
    val businessEmail: String? = null,
    val businessAddress: String? = null,
    val currencyCode: String = "INR",
    val countryCode: String = "IN",
    val primaryOutletName: String = "Main Outlet",
    val primaryOutletCode: String = "MAIN",
    val primaryOutletStateCode: String? = null,
    val primaryOutletTimezone: String = "Asia/Kolkata"
) {
    companion object {
        val SUGGESTED_BUSINESS_TYPES: List<String> = listOf(
            "Retail Store",
            "Grocery & Supermarket",
            "Restaurant & Cafe",
            "Bakery & Sweets",
            "Pharmacy & Medical",
            "Apparel & Footwear",
            "Electronics & Mobile",
            "Salon & Services"
        )

        fun generateStableBusinessId(): String =
            "biz_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        fun generateStableOutletId(): String =
            "out_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        /**
         * Pre-fills a business registration draft from the existing local Room [StoreSettingsEntity]
         * for explicit merchant review and confirmation. Never uploads any local POS records.
         */
        fun fromLocalStoreSettings(
            settings: StoreSettingsEntity,
            stableBusinessId: String = generateStableBusinessId(),
            stableOutletId: String = generateStableOutletId()
        ): CloudBusinessRegistrationDraft {
            val cleanedName = settings.storeName.trim()
            val cleanGstin = settings.taxId.trim().uppercase().take(15).takeIf { it.isNotEmpty() }
            val inferredStateCode = cleanGstin
                ?.take(2)
                ?.takeIf { it.length == 2 && it.all(Char::isDigit) }
            val resolvedCurrency = when (settings.currencySymbol.trim()) {
                "₹", "Rs", "Rs.", "INR" -> "INR"
                "$", "USD" -> "USD"
                "€", "EUR" -> "EUR"
                "£", "GBP" -> "GBP"
                "AED", "د.إ" -> "AED"
                else -> "INR"
            }
            return CloudBusinessRegistrationDraft(
                businessId = stableBusinessId,
                outletId = stableOutletId,
                displayName = cleanedName.take(100),
                legalName = null,
                gstin = cleanGstin,
                businessType = null,
                businessPhone = settings.storePhone.trim()
                    .take(CloudBusiness.MAX_BUSINESS_PHONE_LENGTH)
                    .takeIf { it.isNotEmpty() },
                businessEmail = settings.storeEmail.trim()
                    .take(CloudBusiness.MAX_BUSINESS_EMAIL_LENGTH)
                    .takeIf { it.isNotEmpty() },
                businessAddress = settings.storeAddress.trim()
                    .take(CloudBusiness.MAX_BUSINESS_ADDRESS_LENGTH)
                    .takeIf { it.isNotEmpty() },
                currencyCode = resolvedCurrency,
                countryCode = if (resolvedCurrency == "INR") "IN" else "IN",
                primaryOutletName = "Main Outlet",
                primaryOutletCode = "MAIN",
                primaryOutletStateCode = inferredStateCode,
                primaryOutletTimezone = "Asia/Kolkata"
            )
        }

        /**
         * Explicit synthetic development draft for verifying the 4-document atomic registration
         * contract without touching or uploading real merchant Room data.
         */
        fun createSyntheticDevelopmentDraft(): CloudBusinessRegistrationDraft =
            CloudBusinessRegistrationDraft(
                displayName = "Mark OS Synthetic Dev Store",
                currencyCode = "INR",
                countryCode = "IN",
                primaryOutletName = "Synthetic Primary Outlet",
                primaryOutletCode = "DEV01",
                primaryOutletTimezone = "Asia/Kolkata"
            )
    }
}

/**
 * Validated, exact four-document payload bundle prepared for a single atomic `WriteBatch`.
 * Every path and map key matches `firestore.rules` 1:1.
 */
data class AtomicBusinessRegistrationBundle(
    val businessPath: String,
    val businessPayload: Map<String, Any>,
    val foundingMemberPath: String,
    val foundingMemberPayload: Map<String, Any>,
    val primaryOutletPath: String,
    val primaryOutletPayload: Map<String, Any>,
    val membershipIndexPath: String,
    val membershipIndexPayload: Map<String, Any>
)

data class CloudBusinessRegistrationResult(
    val business: CloudBusiness,
    val businessId: String,
    val primaryOutletId: String,
    val alreadyExistedForOwner: Boolean,
    val fromServer: Boolean,
    val verifiedAtEpochMs: Long
)

/**
 * Native repository implementing the four-document atomic business registration contract
 * and authorized business/outlet server reads:
 * 1. `/businesses/{businessId}`
 * 2. `/businesses/{businessId}/members/{ownerUid}`
 * 3. `/businesses/{businessId}/outlets/{outletId}`
 * 4. `/users/{ownerUid}/businessMemberships/{businessId}`
 *
 * Strict guardrails:
 * - Never invoked automatically upon Google Sign-In.
 * - Never reads or uploads local Room POS tables (products, sales, customers, inventory, expenses).
 * - Uses one authorized atomic `WriteBatch` to prevent partial business creation.
 * - Persists stable pending [businessId] and [outletId] per UID across retries/restarts to prevent duplicates.
 */
class CloudBusinessRegistrationRepository(
    private val appContext: Context,
    private val firestoreProvider: () -> FirebaseFirestore? = {
        MarkOsCloudFoundation.getActiveFirestoreOrNull(appContext)
    },
    private val authProvider: () -> FirebaseAuth? = {
        MarkOsCloudFoundation.getActiveAuthOrNull(appContext)
    }
) {
    private val pendingDraftPrefs by lazy {
        appContext.applicationContext.getSharedPreferences(
            PENDING_DRAFT_PREFS_NAME,
            Context.MODE_PRIVATE
        )
    }

    /**
     * Returns stable pending `(businessId, outletId)` for an in-progress registration for [uid],
     * creating and persisting them once until cleared upon confirmed server registration or sign-out.
     */
    fun getOrCreatePendingDraftIds(uid: String): Pair<String, String> {
        val bizKey = "pending_biz_$uid"
        val outKey = "pending_out_$uid"
        val existingBiz = pendingDraftPrefs.getString(bizKey, null)
        val existingOut = pendingDraftPrefs.getString(outKey, null)
        if (!existingBiz.isNullOrBlank() &&
            !existingOut.isNullOrBlank() &&
            CloudPaths.isValidDocumentId(existingBiz) &&
            CloudPaths.isValidDocumentId(existingOut)
        ) {
            return existingBiz to existingOut
        }
        val newBiz = CloudBusinessRegistrationDraft.generateStableBusinessId()
        val newOut = CloudBusinessRegistrationDraft.generateStableOutletId()
        pendingDraftPrefs.edit()
            .putString(bizKey, newBiz)
            .putString(outKey, newOut)
            .apply()
        return newBiz to newOut
    }

    /**
     * Clears persisted pending registration IDs after confirmed registration or sign-out.
     */
    fun clearPendingDraftIds(uid: String) {
        pendingDraftPrefs.edit()
            .remove("pending_biz_$uid")
            .remove("pending_out_$uid")
            .apply()
    }

    /**
     * Executes the authorized four-document atomic `WriteBatch` for the authenticated user and
     * confirms the resulting `/businesses/{businessId}` document from `Source.SERVER`.
     */
    suspend fun registerBusinessAtomically(
        draft: CloudBusinessRegistrationDraft
    ): Result<CloudBusinessRegistrationResult> {
        val ownerUid = authProvider()?.currentUser?.uid
        if (ownerUid.isNullOrBlank() || !CloudPaths.isValidDocumentId(ownerUid)) {
            return Result.failure(
                CloudOperationFailure(
                    ClassifiedCloudError(
                        category = CloudFailureCategory.UNAUTHENTICATED,
                        code = "UNAUTHENTICATED",
                        userMessage = "Sign in with Google before registering a cloud business identity.",
                        actionGuidance = "Use Continue with Google to authenticate first.",
                        isPermanent = true,
                        operation = OperationType.WRITE.value
                    )
                )
            )
        }

        val db = firestoreProvider()
            ?: return Result.failure(
                CloudOperationFailure(
                    ClassifiedCloudError(
                        category = CloudFailureCategory.CONFIGURATION_MISMATCH,
                        code = "FIRESTORE_UNAVAILABLE",
                        userMessage = "Cloud Firestore is not configured for this build.",
                        actionGuidance = "Verify google-services.json and firestore_database_id configuration.",
                        isPermanent = true,
                        operation = OperationType.WRITE.value
                    )
                )
            )

        val bundle = buildAtomicBatchPayloads(ownerUid, draft).getOrElse { return Result.failure(it) }
        val businessRef = db.document(bundle.businessPath)

        return try {
            // Check membership index first (owner-readable even before business exists; avoids false
            // PERMISSION_DENIED on non-existent /businesses/{id} get when rules check member existence)
            val existingIndex = db.document(bundle.membershipIndexPath).get(Source.SERVER).await()
            if (existingIndex.exists()) {
                val existingBusinessSnap = businessRef.get(Source.SERVER).await()
                val existingBusiness = existingBusinessSnap.toObject(
                    CloudBusiness::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existingBusiness != null && existingBusiness.ownerUserId == ownerUid) {
                    return Result.success(
                        CloudBusinessRegistrationResult(
                            business = existingBusiness,
                            businessId = draft.businessId,
                            primaryOutletId = draft.outletId,
                            alreadyExistedForOwner = true,
                            fromServer = !existingBusinessSnap.metadata.isFromCache,
                            verifiedAtEpochMs = System.currentTimeMillis()
                        )
                    )
                }
                return Result.failure(
                    CloudOperationFailure(
                        ClassifiedCloudError(
                            category = CloudFailureCategory.DOCUMENT_CONFLICT,
                            code = "BUSINESS_ALREADY_EXISTS",
                            userMessage = "A business registration already exists for this business identifier.",
                            actionGuidance = "Refresh business memberships instead of overwriting.",
                            isPermanent = true,
                            operation = OperationType.CREATE.value,
                            sanitizedPath = CloudFirestoreErrorClassifier.sanitizePathForDiagnostics(bundle.businessPath)
                        )
                    )
                )
            }

            // Single atomic four-document WriteBatch required by firestore.rules
            val batch = db.batch()
            batch.set(businessRef, bundle.businessPayload)
            batch.set(db.document(bundle.foundingMemberPath), bundle.foundingMemberPayload)
            batch.set(db.document(bundle.primaryOutletPath), bundle.primaryOutletPayload)
            batch.set(db.document(bundle.membershipIndexPath), bundle.membershipIndexPayload)
            batch.commit().await()

            // Server readback confirmation
            val confirmedSnap = businessRef.get(Source.SERVER).await()
            val fromServer = !confirmedSnap.metadata.isFromCache
            if (!fromServer || !confirmedSnap.exists()) {
                return Result.failure(
                    CloudOperationFailure(
                        ClassifiedCloudError(
                            category = CloudFailureCategory.ATOMIC_REGISTRATION_FAILED,
                            code = "SERVER_CONFIRMATION_FAILED",
                            userMessage = "Atomic business registration could not be confirmed from server.",
                            actionGuidance = "Verify connectivity and retry using the same draft IDs.",
                            isPermanent = false,
                            operation = OperationType.GET.value,
                            sanitizedPath = CloudFirestoreErrorClassifier.sanitizePathForDiagnostics(bundle.businessPath)
                        )
                    )
                )
            }

            val confirmedBusiness = confirmedSnap.toObject(
                CloudBusiness::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: CloudBusiness(
                id = draft.businessId,
                businessId = draft.businessId,
                ownerUserId = ownerUid,
                primaryOutletId = draft.outletId,
                displayName = draft.displayName.trim(),
                legalName = draft.legalName?.trim()?.takeIf { it.isNotEmpty() },
                gstin = draft.gstin?.trim()?.uppercase()?.takeIf { it.isNotEmpty() },
                businessType = draft.businessType?.trim()?.takeIf { it.isNotEmpty() },
                businessPhone = draft.businessPhone?.trim()?.takeIf { it.isNotEmpty() },
                businessEmail = draft.businessEmail?.trim()?.takeIf { it.isNotEmpty() },
                businessAddress = draft.businessAddress?.trim()?.takeIf { it.isNotEmpty() },
                currencyCode = draft.currencyCode.trim().uppercase(),
                countryCode = draft.countryCode.trim().uppercase(),
                status = CloudBusinessStatus.ACTIVE.name,
                planTier = "FREE"
            )

            Result.success(
                CloudBusinessRegistrationResult(
                    business = confirmedBusiness,
                    businessId = draft.businessId,
                    primaryOutletId = draft.outletId,
                    alreadyExistedForOwner = false,
                    fromServer = true,
                    verifiedAtEpochMs = System.currentTimeMillis()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, bundle.businessPath)
            Result.failure(
                CloudOperationFailure(
                    CloudFirestoreErrorClassifier.classifyFirestoreError(
                        exception = e,
                        operationType = OperationType.WRITE,
                        path = bundle.businessPath,
                        isAtomicBusinessBatch = true
                    ),
                    e
                )
            )
        }
    }

    /**
     * Fetches authorized business details from `/businesses/{businessId}` via `Source.SERVER`.
     */
    suspend fun fetchAuthorizedBusinessDetailsFromServer(businessId: String): Result<CloudBusiness> {
        val uid = authProvider()?.currentUser?.uid
        if (uid.isNullOrBlank() || !CloudPaths.isValidDocumentId(uid)) {
            return Result.failure(
                CloudOperationFailure(
                    ClassifiedCloudError(
                        category = CloudFailureCategory.UNAUTHENTICATED,
                        code = "UNAUTHENTICATED",
                        userMessage = "Sign in with Google to load business details.",
                        isPermanent = true,
                        operation = OperationType.GET.value
                    )
                )
            )
        }
        if (!CloudPaths.isValidDocumentId(businessId)) {
            return Result.failure(
                CloudOperationFailure(
                    ClassifiedCloudError(
                        category = CloudFailureCategory.INVALID_DOCUMENT_DATA,
                        code = "INVALID_BUSINESS_ID",
                        userMessage = "Invalid business identifier.",
                        isPermanent = true,
                        operation = OperationType.GET.value
                    )
                )
            )
        }
        val db = firestoreProvider()
            ?: return Result.failure(
                CloudOperationFailure(
                    ClassifiedCloudError(
                        category = CloudFailureCategory.CONFIGURATION_MISMATCH,
                        code = "FIRESTORE_UNAVAILABLE",
                        userMessage = "Cloud Firestore is not configured for this build.",
                        isPermanent = true,
                        operation = OperationType.GET.value
                    )
                )
            )

        val path = CloudPaths.business(businessId)
        return try {
            val snap = db.document(path).get(Source.SERVER).await()
            if (!snap.exists()) {
                return Result.failure(
                    CloudOperationFailure(
                        ClassifiedCloudError(
                            category = CloudFailureCategory.UNKNOWN,
                            code = "BUSINESS_NOT_FOUND",
                            userMessage = "Business document could not be found on server.",
                            isPermanent = true,
                            operation = OperationType.GET.value,
                            sanitizedPath = CloudFirestoreErrorClassifier.sanitizePathForDiagnostics(path)
                        )
                    )
                )
            }
            val business = snap.toObject(
                CloudBusiness::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: CloudBusiness(
                id = snap.id,
                businessId = snap.getString("businessId") ?: businessId,
                ownerUserId = snap.getString("ownerUserId").orEmpty(),
                displayName = snap.getString("displayName").orEmpty(),
                legalName = snap.getString("legalName"),
                gstin = snap.getString("gstin"),
                businessType = snap.getString("businessType"),
                businessPhone = snap.getString("businessPhone"),
                businessEmail = snap.getString("businessEmail"),
                businessAddress = snap.getString("businessAddress"),
                currencyCode = snap.getString("currencyCode") ?: "INR",
                countryCode = snap.getString("countryCode") ?: "IN",
                status = snap.getString("status") ?: CloudBusinessStatus.ACTIVE.name,
                planTier = snap.getString("planTier") ?: "FREE"
            )
            Result.success(business)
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
     * Fetches authorized outlets for [businessId] via `Source.SERVER`, strictly honoring the
     * authoritative `/businesses/{businessId}/members/{uid}` outlet scope (`ALL_OUTLETS` vs
     * `ASSIGNED_OUTLETS`) enforced by `firestore.rules`.
     */
    suspend fun fetchAuthorizedOutletsFromServer(businessId: String): Result<List<CloudOutlet>> {
        val uid = authProvider()?.currentUser?.uid
        if (uid.isNullOrBlank() || !CloudPaths.isValidDocumentId(uid)) {
            return Result.failure(
                CloudOperationFailure(
                    ClassifiedCloudError(
                        category = CloudFailureCategory.UNAUTHENTICATED,
                        code = "UNAUTHENTICATED",
                        userMessage = "Sign in with Google to load outlets.",
                        isPermanent = true,
                        operation = OperationType.LIST.value
                    )
                )
            )
        }
        if (!CloudPaths.isValidDocumentId(businessId)) {
            return Result.failure(
                CloudOperationFailure(
                    ClassifiedCloudError(
                        category = CloudFailureCategory.INVALID_DOCUMENT_DATA,
                        code = "INVALID_BUSINESS_ID",
                        userMessage = "Invalid business identifier.",
                        isPermanent = true,
                        operation = OperationType.LIST.value
                    )
                )
            )
        }
        val db = firestoreProvider()
            ?: return Result.failure(
                CloudOperationFailure(
                    ClassifiedCloudError(
                        category = CloudFailureCategory.CONFIGURATION_MISMATCH,
                        code = "FIRESTORE_UNAVAILABLE",
                        userMessage = "Cloud Firestore is not configured for this build.",
                        isPermanent = true,
                        operation = OperationType.LIST.value
                    )
                )
            )

        val memberPath = CloudPaths.businessMember(businessId, uid)
        val outletsPath = "${CloudCollections.BUSINESSES}/$businessId/${CloudCollections.OUTLETS}"
        return try {
            val memberSnap = db.document(memberPath).get(Source.SERVER).await()
            val member = memberSnap.toObject(
                CloudBusinessMember::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            if (!memberSnap.exists() || member == null || member.status != CloudMembershipStatus.ACTIVE.name) {
                return Result.failure(
                    CloudOperationFailure(
                        ClassifiedCloudError(
                            category = CloudFailureCategory.PERMISSION_DENIED,
                            code = "MEMBERSHIP_INACTIVE",
                            userMessage = "Your membership for this business is not active.",
                            actionGuidance = "Contact the business owner to restore access.",
                            isPermanent = true,
                            operation = OperationType.GET.value,
                            sanitizedPath = CloudFirestoreErrorClassifier.sanitizePathForDiagnostics(memberPath)
                        )
                    )
                )
            }

            val outletsCollection = db.collection(CloudCollections.BUSINESSES)
                .document(businessId)
                .collection(CloudCollections.OUTLETS)

            val outlets = if (member.outletScope == CloudOutletScope.ALL_OUTLETS.name) {
                outletsCollection.get(Source.SERVER).await().documents.mapNotNull { doc ->
                    doc.toObject(CloudOutlet::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            } else {
                val assignedIds = member.assignedOutletIds
                    .filter { CloudPaths.isValidDocumentId(it) }
                    .distinct()
                if (assignedIds.isEmpty()) {
                    emptyList()
                } else {
                    assignedIds.chunked(10).flatMap { chunk ->
                        outletsCollection
                            .whereIn("outletId", chunk)
                            .get(Source.SERVER)
                            .await()
                            .documents
                            .mapNotNull { doc ->
                                doc.toObject(
                                    CloudOutlet::class.java,
                                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                )
                            }
                    }
                }
            }
            Result.success(outlets.sortedBy { it.name.lowercase() })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, outletsPath)
            Result.failure(
                CloudOperationFailure(
                    CloudFirestoreErrorClassifier.classifyFirestoreError(e, OperationType.LIST, outletsPath),
                    e
                )
            )
        }
    }

    companion object {
        private const val PENDING_DRAFT_PREFS_NAME = "mark_os_cloud_pending_reg"

        /**
         * Pure deterministic validator and payload builder producing the exact 4-document batch
         * matching `firestore.rules` constraints 1:1.
         */
        fun buildAtomicBatchPayloads(
            ownerUid: String,
            draft: CloudBusinessRegistrationDraft
        ): Result<AtomicBusinessRegistrationBundle> {
            fun invalid(code: String, message: String): Result<AtomicBusinessRegistrationBundle> =
                Result.failure(
                    CloudOperationFailure(
                        ClassifiedCloudError(
                            category = CloudFailureCategory.INVALID_DOCUMENT_DATA,
                            code = code,
                            userMessage = message,
                            isPermanent = true,
                            operation = OperationType.CREATE.value
                        )
                    )
                )

            if (!CloudPaths.isValidDocumentId(ownerUid)) {
                return invalid("INVALID_OWNER_UID", "Invalid authenticated owner UID.")
            }
            if (!CloudPaths.isValidDocumentId(draft.businessId)) {
                return invalid("INVALID_BUSINESS_ID", "Business ID must be 1..128 alphanumeric, underscore, or hyphen characters.")
            }
            if (!CloudPaths.isValidDocumentId(draft.outletId)) {
                return invalid("INVALID_OUTLET_ID", "Outlet ID must be 1..128 alphanumeric, underscore, or hyphen characters.")
            }

            val cleanBusinessName = draft.displayName.trim()
            if (cleanBusinessName.isEmpty() || cleanBusinessName.length > 100) {
                return invalid("INVALID_BUSINESS_NAME", "Business display name must be 1..100 characters.")
            }
            val cleanLegalName = draft.legalName?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanLegalName != null && cleanLegalName.length > 140) {
                return invalid("INVALID_LEGAL_NAME", "Legal name must be 140 characters or fewer.")
            }
            val cleanGstin = draft.gstin?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
            if (cleanGstin != null && cleanGstin.length > 15) {
                return invalid("INVALID_GSTIN", "GSTIN must be 15 characters or fewer.")
            }
            val cleanBusinessType = draft.businessType?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanBusinessType != null && cleanBusinessType.length > CloudBusiness.MAX_BUSINESS_TYPE_LENGTH) {
                return invalid("INVALID_BUSINESS_TYPE", "Business type must be ${CloudBusiness.MAX_BUSINESS_TYPE_LENGTH} characters or fewer.")
            }
            val cleanBusinessPhone = draft.businessPhone?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanBusinessPhone != null && cleanBusinessPhone.length > CloudBusiness.MAX_BUSINESS_PHONE_LENGTH) {
                return invalid("INVALID_BUSINESS_PHONE", "Business phone must be ${CloudBusiness.MAX_BUSINESS_PHONE_LENGTH} characters or fewer.")
            }
            val cleanBusinessEmail = draft.businessEmail?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanBusinessEmail != null && cleanBusinessEmail.length > CloudBusiness.MAX_BUSINESS_EMAIL_LENGTH) {
                return invalid("INVALID_BUSINESS_EMAIL", "Business email must be ${CloudBusiness.MAX_BUSINESS_EMAIL_LENGTH} characters or fewer.")
            }
            val cleanBusinessAddress = draft.businessAddress?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanBusinessAddress != null && cleanBusinessAddress.length > CloudBusiness.MAX_BUSINESS_ADDRESS_LENGTH) {
                return invalid("INVALID_BUSINESS_ADDRESS", "Business address must be ${CloudBusiness.MAX_BUSINESS_ADDRESS_LENGTH} characters or fewer.")
            }
            val cleanCurrency = draft.currencyCode.trim().uppercase()
            if (cleanCurrency.length !in 3..6) {
                return invalid("INVALID_CURRENCY", "Currency code must be 3..6 characters.")
            }
            val cleanCountry = draft.countryCode.trim().uppercase()
            if (cleanCountry.length !in 2..4) {
                return invalid("INVALID_COUNTRY", "Country code must be 2..4 characters.")
            }
            val cleanOutletName = draft.primaryOutletName.trim()
            if (cleanOutletName.isEmpty() || cleanOutletName.length > 100) {
                return invalid("INVALID_OUTLET_NAME", "Outlet name must be 1..100 characters.")
            }
            val cleanOutletCode = draft.primaryOutletCode.trim().uppercase()
            if (cleanOutletCode.isEmpty() || cleanOutletCode.length > 24) {
                return invalid("INVALID_OUTLET_CODE", "Outlet code must be 1..24 characters.")
            }
            val cleanStateCode = draft.primaryOutletStateCode?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanStateCode != null && cleanStateCode.length > 8) {
                return invalid("INVALID_STATE_CODE", "State code must be 8 characters or fewer.")
            }
            val cleanTimezone = draft.primaryOutletTimezone.trim()
            if (cleanTimezone.isEmpty() || cleanTimezone.length > 64) {
                return invalid("INVALID_TIMEZONE", "Timezone must be 1..64 characters.")
            }

            val businessModel = CloudBusiness(
                businessId = draft.businessId,
                ownerUserId = ownerUid,
                primaryOutletId = draft.outletId,
                displayName = cleanBusinessName,
                legalName = cleanLegalName,
                gstin = cleanGstin,
                businessType = cleanBusinessType,
                businessPhone = cleanBusinessPhone,
                businessEmail = cleanBusinessEmail,
                businessAddress = cleanBusinessAddress,
                currencyCode = cleanCurrency,
                countryCode = cleanCountry,
                status = CloudBusinessStatus.ACTIVE.name,
                planTier = "FREE"
            )

            val memberModel = CloudBusinessMember(
                businessId = draft.businessId,
                userId = ownerUid,
                role = CloudBusinessRole.OWNER.name,
                outletScope = CloudOutletScope.ALL_OUTLETS.name,
                assignedOutletIds = emptyList(),
                status = CloudMembershipStatus.ACTIVE.name,
                invitedByUserId = ownerUid
            )

            val outletModel = CloudOutlet(
                businessId = draft.businessId,
                outletId = draft.outletId,
                ownerUserId = ownerUid,
                authorizedMemberUids = listOf(ownerUid),
                name = cleanOutletName,
                code = cleanOutletCode,
                stateCode = cleanStateCode,
                timezone = cleanTimezone,
                status = CloudOutletStatus.ACTIVE.name
            )

            val membershipIndexModel = CloudUserBusinessMembershipIndex(
                userId = ownerUid,
                businessId = draft.businessId,
                businessDisplayName = cleanBusinessName,
                role = CloudBusinessRole.OWNER.name,
                status = CloudMembershipStatus.ACTIVE.name
            )

            return Result.success(
                AtomicBusinessRegistrationBundle(
                    businessPath = CloudPaths.business(draft.businessId),
                    businessPayload = businessModel.toCreateMap(),
                    foundingMemberPath = CloudPaths.businessMember(draft.businessId, ownerUid),
                    foundingMemberPayload = memberModel.toCreateMap(),
                    primaryOutletPath = CloudPaths.outlet(draft.businessId, draft.outletId),
                    primaryOutletPayload = outletModel.toCreateMap(),
                    membershipIndexPath = CloudPaths.userBusinessMembershipIndex(ownerUid, draft.businessId),
                    membershipIndexPayload = membershipIndexModel.toCreateMap()
                )
            )
        }
    }
}
