package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Canonical Firestore & Cloud Storage hierarchy contracts for Mark OS:
 *
 *   User -> Business -> Outlet -> Authorized business records
 *
 * Key architectural boundaries:
 * 1. User identity (/users/{userId}) is strictly separated from business ownership (/businesses/{businessId})
 *    and outlet access (/businesses/{businessId}/members/{userId} + /outlets/{outletId}).
 * 2. A single user may own or belong to multiple businesses, and each business may operate multiple outlets.
 * 3. PII (email, phone) is isolated inside /users/{userId}/private/contact (owner-only).
 * 4. All collection paths here match firebase-blueprint.json and firestore.rules 1:1.
 * 5. Phase 1 defines these contracts only — existing Room tables remain untouched as the primary POS store.
 */
object CloudCollections {
    const val USERS = "users"
    const val USER_PRIVATE = "private"
    const val USER_PRIVATE_CONTACT_DOC = "contact"
    const val USER_BUSINESS_MEMBERSHIPS = "businessMemberships"

    const val BUSINESSES = "businesses"
    const val MEMBERS = "members"
    const val OUTLETS = "outlets"
    const val RECORDS = "records"
    const val STOCK_LEDGER = "stockLedger"
    const val SYNC_CHECKPOINTS = "syncCheckpoints"
    const val BUSINESS_INVITATIONS = "businessInvitations"
}

object CloudPaths {
    private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")

    fun isValidDocumentId(id: String): Boolean = VALID_ID_REGEX.matches(id)

    fun userProfile(userId: String): String = "${CloudCollections.USERS}/$userId"

    fun userPrivateContact(userId: String): String =
        "${CloudCollections.USERS}/$userId/${CloudCollections.USER_PRIVATE}/${CloudCollections.USER_PRIVATE_CONTACT_DOC}"

    fun userBusinessMembershipIndex(userId: String, businessId: String): String =
        "${CloudCollections.USERS}/$userId/${CloudCollections.USER_BUSINESS_MEMBERSHIPS}/$businessId"

    fun business(businessId: String): String = "${CloudCollections.BUSINESSES}/$businessId"

    fun businessMember(businessId: String, userId: String): String =
        "${CloudCollections.BUSINESSES}/$businessId/${CloudCollections.MEMBERS}/$userId"

    fun outlet(businessId: String, outletId: String): String =
        "${CloudCollections.BUSINESSES}/$businessId/${CloudCollections.OUTLETS}/$outletId"

    fun outletRecord(businessId: String, outletId: String, recordId: String): String =
        "${CloudCollections.BUSINESSES}/$businessId/${CloudCollections.OUTLETS}/$outletId/${CloudCollections.RECORDS}/$recordId"

    fun stockLedgerEntry(businessId: String, outletId: String, operationId: String): String =
        "${CloudCollections.BUSINESSES}/$businessId/${CloudCollections.OUTLETS}/$outletId/${CloudCollections.STOCK_LEDGER}/$operationId"

    fun outletSyncCheckpoint(businessId: String, outletId: String, deviceId: String): String =
        "${CloudCollections.BUSINESSES}/$businessId/${CloudCollections.OUTLETS}/$outletId/${CloudCollections.SYNC_CHECKPOINTS}/$deviceId"

    fun businessInvitation(invitationId: String): String =
        "${CloudCollections.BUSINESS_INVITATIONS}/$invitationId"
}

object CloudStoragePaths {
    fun productImage(businessId: String, outletId: String, productId: String, fileName: String): String =
        "businesses/$businessId/outlets/$outletId/products/$productId/$fileName"

    fun receiptAsset(businessId: String, outletId: String, saleId: String, fileName: String): String =
        "businesses/$businessId/outlets/$outletId/receipts/$saleId/$fileName"

    fun encryptedBackup(businessId: String, outletId: String, backupId: String): String =
        "businesses/$businessId/outlets/$outletId/backups/$backupId.enc"

    fun businessBranding(businessId: String, fileName: String): String =
        "businesses/$businessId/branding/$fileName"
}

enum class CloudBusinessRole {
    OWNER,
    MANAGER,
    CASHIER,
    ACCOUNTANT;

    companion object {
        fun parseOrDefault(raw: String?, fallback: CloudBusinessRole = CASHIER): CloudBusinessRole =
            entries.firstOrNull { it.name == raw } ?: fallback
    }
}

enum class CloudOutletScope {
    ALL_OUTLETS,
    ASSIGNED_OUTLETS;

    companion object {
        fun parseOrDefault(raw: String?, fallback: CloudOutletScope = ASSIGNED_OUTLETS): CloudOutletScope =
            entries.firstOrNull { it.name == raw } ?: fallback
    }
}

enum class CloudMembershipStatus {
    ACTIVE,
    INVITED,
    REVOKED;

    companion object {
        fun parseOrDefault(raw: String?, fallback: CloudMembershipStatus = REVOKED): CloudMembershipStatus =
            entries.firstOrNull { it.name == raw } ?: fallback
    }
}

enum class CloudInvitationStatus {
    PENDING,
    ACCEPTED,
    REVOKED;

    companion object {
        fun parseOrDefault(raw: String?, fallback: CloudInvitationStatus = PENDING): CloudInvitationStatus =
            entries.firstOrNull { it.name == raw } ?: fallback
    }
}

enum class CloudBusinessStatus {
    ACTIVE,
    SUSPENDED,
    ARCHIVED;

    companion object {
        fun parseOrDefault(raw: String?, fallback: CloudBusinessStatus = ACTIVE): CloudBusinessStatus =
            entries.firstOrNull { it.name == raw } ?: fallback
    }
}

enum class CloudOutletStatus {
    ACTIVE,
    INACTIVE,
    ARCHIVED;

    companion object {
        fun parseOrDefault(raw: String?, fallback: CloudOutletStatus = ACTIVE): CloudOutletStatus =
            entries.firstOrNull { it.name == raw } ?: fallback
    }
}

enum class CloudRecordEntityType {
    PRODUCT,
    CATEGORY,
    PRODUCT_VARIANT,
    WHOLESALE_TIER,
    PRODUCT_LOT,
    PRODUCT_PROMOTION,
    SALE,
    CUSTOMER,
    CUSTOMER_PAYMENT,
    SALES_RETURN,
    REFUND_RECORD,
    EXPENSE,
    EXPENSE_PAYMENT,
    EXPENSE_VENDOR,
    EXPENSE_SUBCATEGORY,
    VENDOR_CREDIT,
    PURCHASE,
    CREDIT_DEBIT_NOTE,
    RAW_MATERIAL,
    INVENTORY_MOVEMENT,
    STAFF,
    STAFF_ATTENDANCE,
    STAFF_PAYROLL,
    CASH_SESSION,
    CASH_MOVEMENT,
    SETTINGS,
    LOYALTY_SETTINGS,
    LOYALTY_TRANSACTION;

    val isFinancialImmutable: Boolean
        get() = this in FINANCIAL_TYPES

    val isSoftDeletableByOwner: Boolean
        get() = this in OWNER_SOFT_DELETABLE_TYPES

    val isSoftDeletableByManager: Boolean
        get() = this in MANAGER_SOFT_DELETABLE_TYPES

    companion object {
        private val FINANCIAL_TYPES = setOf(
            SALE, EXPENSE, EXPENSE_PAYMENT, PURCHASE, VENDOR_CREDIT, CREDIT_DEBIT_NOTE,
            CUSTOMER_PAYMENT, SALES_RETURN, REFUND_RECORD, INVENTORY_MOVEMENT,
            CASH_MOVEMENT, LOYALTY_TRANSACTION, STAFF_PAYROLL
        )

        private val OWNER_SOFT_DELETABLE_TYPES = setOf(
            PRODUCT, CATEGORY, PRODUCT_VARIANT, WHOLESALE_TIER, PRODUCT_LOT, PRODUCT_PROMOTION,
            CUSTOMER, RAW_MATERIAL, EXPENSE_VENDOR, EXPENSE_SUBCATEGORY, STAFF
        )

        private val MANAGER_SOFT_DELETABLE_TYPES = setOf(
            PRODUCT, CATEGORY, PRODUCT_VARIANT, WHOLESALE_TIER, PRODUCT_LOT, PRODUCT_PROMOTION,
            CUSTOMER, RAW_MATERIAL, EXPENSE_VENDOR, EXPENSE_SUBCATEGORY
        )

        fun parseOrDefault(raw: String?): CloudRecordEntityType? =
            entries.firstOrNull { it.name == raw }

        fun canRoleCreate(role: CloudBusinessRole, entityType: CloudRecordEntityType): Boolean = when (role) {
            CloudBusinessRole.OWNER -> true
            CloudBusinessRole.MANAGER -> entityType !in setOf(SETTINGS, STAFF, STAFF_PAYROLL, LOYALTY_SETTINGS)
            CloudBusinessRole.CASHIER -> entityType in setOf(
                SALE, CUSTOMER, CUSTOMER_PAYMENT, SALES_RETURN, REFUND_RECORD,
                CASH_SESSION, CASH_MOVEMENT, LOYALTY_TRANSACTION, INVENTORY_MOVEMENT
            )
            CloudBusinessRole.ACCOUNTANT -> false
        }

        fun canRoleUpdate(
            role: CloudBusinessRole,
            entityType: CloudRecordEntityType,
            isAtomicStockDelta: Boolean = false,
            stockMovementType: String = ""
        ): Boolean = when (role) {
            CloudBusinessRole.OWNER -> true
            CloudBusinessRole.MANAGER -> entityType !in setOf(SETTINGS, STAFF, STAFF_PAYROLL, LOYALTY_SETTINGS)
            CloudBusinessRole.CASHIER -> entityType in setOf(CUSTOMER, CASH_SESSION) ||
                (
                    isAtomicStockDelta &&
                        entityType in setOf(PRODUCT, PRODUCT_VARIANT, RAW_MATERIAL, PRODUCT_LOT) &&
                        stockMovementType in setOf("SALE", "RETURN")
                    )
            CloudBusinessRole.ACCOUNTANT -> false
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val preferredLanguage: String = "en",
    val activeBusinessId: String? = null,
    val activeOutletId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = linkedMapOf<String, Any?>(
        "userId" to userId,
        "displayName" to displayName,
        "preferredLanguage" to preferredLanguage,
        "activeBusinessId" to activeBusinessId,
        "activeOutletId" to activeOutletId,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

    /**
     * Authorized partial update map preserving immutable `userId` and `createdAt` fields
     * per Phase 1C `firestore.rules` (`affectedKeys().hasOnly(['displayName', 'preferredLanguage', 'activeBusinessId', 'activeOutletId', 'updatedAt'])`).
     */
    fun toAuthorizedUpdateMap(
        includeActiveSelection: Boolean = false
    ): Map<String, Any?> = buildMap {
        put("displayName", displayName)
        put("preferredLanguage", preferredLanguage)
        if (includeActiveSelection) {
            put("activeBusinessId", activeBusinessId)
            put("activeOutletId", activeOutletId)
        }
        put("updatedAt", FieldValue.serverTimestamp())
    }

    companion object {
        val SUPPORTED_LANGUAGES: Set<String> = setOf("en", "ta", "hi", "te", "kn", "ml")
        const val MAX_DISPLAY_NAME_LENGTH = 80

        fun sanitizeLanguageCode(raw: String?): String {
            val normalized = raw?.trim()?.lowercase()
            return if (normalized in SUPPORTED_LANGUAGES) normalized!! else "en"
        }

        fun sanitizeDisplayName(raw: String?, fallback: String = "Mark OS User"): String {
            val cleaned = raw?.trim().orEmpty().ifEmpty { fallback }
            return cleaned.take(MAX_DISPLAY_NAME_LENGTH)
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CloudUserPrivateContact(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String? = null,
    val phone: String? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toWriteMap(): Map<String, Any> = linkedMapOf<String, Any?>(
        "userId" to userId,
        "email" to email,
        "phone" to phone,
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

    /**
     * Authorized partial update map preserving immutable `userId` per Phase 1C `firestore.rules`
     * (`affectedKeys().hasOnly(['email', 'phone', 'updatedAt'])`).
     */
    fun toAuthorizedUpdateMap(): Map<String, Any?> = buildMap {
        if (email != null) put("email", email)
        if (phone != null) put("phone", phone)
        put("updatedAt", FieldValue.serverTimestamp())
    }

    companion object {
        const val MAX_EMAIL_LENGTH = 254
        const val MAX_PHONE_LENGTH = 32
    }
}

@Keep
@IgnoreExtraProperties
data class CloudUserBusinessMembershipIndex(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val businessDisplayName: String = "",
    val role: String = CloudBusinessRole.OWNER.name,
    val status: String = CloudMembershipStatus.ACTIVE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "businessId" to businessId,
        "businessDisplayName" to businessDisplayName,
        "role" to role,
        "status" to status,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CloudBusiness(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerUserId: String = "",
    val primaryOutletId: String = "",
    val displayName: String = "",
    val legalName: String? = null,
    val gstin: String? = null,
    val businessType: String? = null,
    val businessPhone: String? = null,
    val businessEmail: String? = null,
    val businessAddress: String? = null,
    val currencyCode: String = "INR",
    val countryCode: String = "IN",
    val status: String = CloudBusinessStatus.ACTIVE.name,
    val planTier: String = "FREE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    /**
     * Strict 1:1 parity with `firestore.rules` for `/businesses/{businessId}`.
     */
    fun toCreateMap(): Map<String, Any> = linkedMapOf<String, Any?>(
        "businessId" to businessId,
        "ownerUserId" to ownerUserId,
        "displayName" to displayName,
        "legalName" to legalName,
        "gstin" to gstin,
        "businessType" to businessType,
        "businessPhone" to businessPhone,
        "businessEmail" to businessEmail,
        "businessAddress" to businessAddress,
        "currencyCode" to currencyCode,
        "countryCode" to countryCode,
        "status" to CloudBusinessStatus.ACTIVE.name,
        "planTier" to "FREE",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

    companion object {
        const val MAX_BUSINESS_TYPE_LENGTH = 48
        const val MAX_BUSINESS_PHONE_LENGTH = 32
        const val MAX_BUSINESS_EMAIL_LENGTH = 254
        const val MAX_BUSINESS_ADDRESS_LENGTH = 300
    }
}

@Keep
@IgnoreExtraProperties
data class CloudBusinessMember(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val userId: String = "",
    val role: String = CloudBusinessRole.CASHIER.name,
    val outletScope: String = CloudOutletScope.ASSIGNED_OUTLETS.name,
    val assignedOutletIds: List<String> = emptyList(),
    val status: String = CloudMembershipStatus.ACTIVE.name,
    val invitedByUserId: String = "",
    val invitationId: String? = null,
    val permissions: List<String> = emptyList(),
    val permissionsCustomized: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = linkedMapOf<String, Any?>(
        "businessId" to businessId,
        "userId" to userId,
        "role" to role,
        "outletScope" to outletScope,
        "assignedOutletIds" to assignedOutletIds.take(MAX_ASSIGNED_OUTLETS),
        "status" to status,
        "invitedByUserId" to invitedByUserId,
        "invitationId" to invitationId,
        "permissions" to permissions.distinct().take(MAX_CUSTOM_PERMISSIONS).takeIf { it.isNotEmpty() || permissionsCustomized },
        "permissionsCustomized" to permissionsCustomized.takeIf { it || permissions.isNotEmpty() },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

    companion object {
        const val MAX_ASSIGNED_OUTLETS = 25
        const val MAX_CUSTOM_PERMISSIONS = 120
    }
}

@Keep
@IgnoreExtraProperties
data class CloudBusinessInvitation(
    @DocumentId val id: String = "",
    val invitationId: String = "",
    val businessId: String = "",
    val ownerUserId: String = "",
    val businessDisplayName: String = "",
    val invitedPhoneE164: String = "",
    val invitedName: String = "",
    val role: String = CloudBusinessRole.CASHIER.name,
    val outletScope: String = CloudOutletScope.ASSIGNED_OUTLETS.name,
    val assignedOutletIds: List<String> = emptyList(),
    val status: String = CloudInvitationStatus.PENDING.name,
    val invitedByUserId: String = "",
    val acceptedByUid: String? = null,
    val permissions: List<String> = emptyList(),
    val permissionsCustomized: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = linkedMapOf<String, Any?>(
        "invitationId" to invitationId,
        "businessId" to businessId,
        "ownerUserId" to ownerUserId,
        "businessDisplayName" to businessDisplayName,
        "invitedPhoneE164" to invitedPhoneE164,
        "invitedName" to invitedName,
        "role" to role,
        "outletScope" to outletScope,
        "assignedOutletIds" to assignedOutletIds.take(CloudBusinessMember.MAX_ASSIGNED_OUTLETS),
        "status" to CloudInvitationStatus.PENDING.name,
        "invitedByUserId" to invitedByUserId,
        "acceptedByUid" to null,
        "permissions" to permissions.distinct().take(CloudBusinessMember.MAX_CUSTOM_PERMISSIONS).takeIf { it.isNotEmpty() || permissionsCustomized },
        "permissionsCustomized" to permissionsCustomized.takeIf { it || permissions.isNotEmpty() },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

    companion object {
        const val MAX_INVITED_NAME_LENGTH = 80
    }
}

@Keep
@IgnoreExtraProperties
data class CloudOutlet(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val outletId: String = "",
    val ownerUserId: String = "",
    val authorizedMemberUids: List<String> = emptyList(),
    val name: String = "",
    val code: String = "",
    val stateCode: String? = null,
    val timezone: String = "Asia/Kolkata",
    val status: String = CloudOutletStatus.ACTIVE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = linkedMapOf<String, Any?>(
        "businessId" to businessId,
        "outletId" to outletId,
        "ownerUserId" to ownerUserId,
        "authorizedMemberUids" to authorizedMemberUids.distinct().take(MAX_AUTHORIZED_MEMBERS),
        "name" to name,
        "code" to code,
        "stateCode" to stateCode,
        "timezone" to timezone,
        "status" to CloudOutletStatus.ACTIVE.name,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

    companion object {
        const val MAX_AUTHORIZED_MEMBERS = 50
    }
}

@Keep
@IgnoreExtraProperties
data class CloudOutletRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val outletId: String = "",
    val ownerUserId: String = "",
    val authorizedMemberUids: List<String> = emptyList(),
    val entityType: String = CloudRecordEntityType.PRODUCT.name,
    val localRecordKey: String = "",
    val schemaVersion: Long = 1L,
    val revision: Long = 1L,
    val deletedFlag: Boolean = false,
    val updatedByUserId: String = "",
    val deviceId: String = "",
    val payloadJson: String? = null,
    val payloadHash: String? = null,
    val clientUpdatedAtMs: Long? = null,
    val stockLedgerOperationId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = linkedMapOf<String, Any?>(
        "businessId" to businessId,
        "outletId" to outletId,
        "ownerUserId" to ownerUserId,
        "authorizedMemberUids" to authorizedMemberUids.distinct().take(CloudOutlet.MAX_AUTHORIZED_MEMBERS),
        "entityType" to entityType,
        "localRecordKey" to localRecordKey,
        "schemaVersion" to schemaVersion,
        "revision" to revision,
        "deletedFlag" to deletedFlag,
        "updatedByUserId" to updatedByUserId,
        "deviceId" to deviceId,
        "payloadJson" to payloadJson,
        "payloadHash" to payloadHash,
        "clientUpdatedAtMs" to clientUpdatedAtMs,
        "stockLedgerOperationId" to stockLedgerOperationId,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

    /**
     * Authorized partial update map matching `firestore.rules` `canRoleUpdateOutletRecord`.
     */
    fun toUpdateMap(
        includeAuthorizedMembers: Boolean = false
    ): Map<String, Any?> = buildMap {
        if (includeAuthorizedMembers) {
            put(
                "authorizedMemberUids",
                authorizedMemberUids.distinct().take(CloudOutlet.MAX_AUTHORIZED_MEMBERS)
            )
        }
        put("schemaVersion", schemaVersion)
        put("revision", revision)
        put("deletedFlag", deletedFlag)
        put("updatedByUserId", updatedByUserId)
        put("deviceId", deviceId)
        if (payloadJson != null) put("payloadJson", payloadJson)
        if (payloadHash != null) put("payloadHash", payloadHash)
        if (clientUpdatedAtMs != null) put("clientUpdatedAtMs", clientUpdatedAtMs)
        if (stockLedgerOperationId != null) put("stockLedgerOperationId", stockLedgerOperationId)
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class CloudStockLedgerEntry(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val outletId: String = "",
    val ownerUserId: String = "",
    val operationId: String = "",
    val targetEntityType: String = CloudRecordEntityType.PRODUCT.name,
    val targetRecordId: String = "",
    val targetLocalKey: String = "",
    val movementType: String = "SALE",
    val delta: Double = 0.0,
    val unitCost: Double? = null,
    val referenceId: String = "",
    val actorUserId: String = "",
    val deviceId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = linkedMapOf<String, Any?>(
        "businessId" to businessId,
        "outletId" to outletId,
        "ownerUserId" to ownerUserId,
        "operationId" to operationId,
        "targetEntityType" to targetEntityType,
        "targetRecordId" to targetRecordId,
        "targetLocalKey" to targetLocalKey,
        "movementType" to movementType,
        "delta" to delta,
        "unitCost" to unitCost,
        "referenceId" to referenceId,
        "actorUserId" to actorUserId,
        "deviceId" to deviceId,
        "createdAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class CloudOutletSyncCheckpoint(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val outletId: String = "",
    val ownerUserId: String = "",
    val authorizedMemberUids: List<String> = emptyList(),
    val deviceId: String = "",
    val lastActorUserId: String = "",
    val lastSyncedRevision: Long = 0L,
    val appVersion: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "businessId" to businessId,
        "outletId" to outletId,
        "ownerUserId" to ownerUserId,
        "authorizedMemberUids" to authorizedMemberUids.distinct().take(CloudOutlet.MAX_AUTHORIZED_MEMBERS),
        "deviceId" to deviceId,
        "lastActorUserId" to lastActorUserId,
        "lastSyncedRevision" to lastSyncedRevision,
        "appVersion" to appVersion,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
