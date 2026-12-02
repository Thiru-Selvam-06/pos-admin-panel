package com.example.data.cloud

import androidx.room.withTransaction
import com.example.data.local.PosDatabase
import com.example.data.model.CloudAppliedOperationEntity
import com.example.data.model.CloudRecordRevisionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * Applies server-confirmed [CloudOutletRecord] batches directly into the active workspace's
 * [PosDatabase] DAOs inside an atomic Room transaction.
 *
 * CRITICAL ANTI-ECHO GUARANTEE:
 * Only calls Room DAOs (never [com.example.data.repository.PosRepository]), so inbound remote
 * changes NEVER re-enqueue into `cloud_sync_outbox`.
 */
class CloudSyncApplicator(
    private val posDatabase: PosDatabase,
    private val localDeviceId: String,
    private val role: CloudBusinessRole = CloudBusinessRole.OWNER,
    private val effectivePermissions: Set<String> = com.example.data.model.MarkOsPermission.ALL_KEYS
) {

    private val canViewCostPrices: Boolean
        get() = role == CloudBusinessRole.OWNER ||
            com.example.data.model.MarkOsPermission.VIEW_COST_PRICES.key in effectivePermissions

    data class ApplyBatchResult(
        val appliedCount: Int,
        val skippedCount: Int,
        val maxServerUpdatedAtMs: Long,
        val maxRevisionSeen: Long
    )

    suspend fun applyRemoteRecords(
        records: List<CloudOutletRecord>,
        skipIfLocalPending: Boolean = true
    ): ApplyBatchResult = withContext(Dispatchers.IO) {
        if (records.isEmpty()) {
            return@withContext ApplyBatchResult(0, 0, 0L, 0L)
        }
        val ordered = records.sortedWith(
            compareBy<CloudOutletRecord>(
                { CloudRecordCodec.dependencyApplyPriority(it) },
                { it.revision }
            )
        )

        var applied = 0
        var skipped = 0
        var maxServerTs = 0L
        var maxRev = 0L

        posDatabase.withTransaction {
            val outboxDao = posDatabase.syncOutboxDao()

            for (record in ordered) {
                val serverTsMs = record.updatedAt?.toDate()?.time ?: (record.clientUpdatedAtMs ?: 0L)
                if (serverTsMs > maxServerTs) maxServerTs = serverTsMs
                if (record.revision > maxRev) maxRev = record.revision

                val entityType = CloudRecordEntityType.parseOrDefault(record.entityType)
                val payloadJson = record.payloadJson
                if (entityType == null || (payloadJson.isNullOrBlank() && !record.deletedFlag)) {
                    skipped++
                    continue
                }

                // Enforce read authorization before projecting into local Room cache
                if (!com.example.data.model.MarkOsPermissionRegistry.canReadEntityType(role, effectivePermissions, entityType)) {
                    skipped++
                    continue
                }

                val existingRev = outboxDao.getRevisionByCanonicalId(record.id)
                val incomingHash = record.payloadHash ?: CloudRecordCodec.sha256Hex(payloadJson.orEmpty())

                // Skip identical revision/hash already committed locally
                if (existingRev != null &&
                    existingRev.cloudRevision >= record.revision &&
                    existingRev.lastPayloadHash == incomingHash &&
                    existingRev.isDeleted == record.deletedFlag
                ) {
                    skipped++
                    continue
                }

                // Protect unconfirmed offline edits on non-ledger entities from premature clobbering
                if (skipIfLocalPending && !entityType.isFinancialImmutable) {
                    val unsyncedCount = outboxDao.countUnsyncedForRecord(entityType.name, record.id)
                    if (unsyncedCount > 0 && record.deviceId != localDeviceId) {
                        skipped++
                        continue
                    }
                }

                val resolvedLocalKey = applySingleRecord(
                    record = record,
                    entityType = entityType,
                    payloadJson = payloadJson.orEmpty(),
                    existingRevision = existingRev
                )

                if (resolvedLocalKey != null) {
                    outboxDao.upsertRevision(
                        CloudRecordRevisionEntity(
                            canonicalRecordId = record.id,
                            entityType = entityType.name,
                            localRecordKey = resolvedLocalKey,
                            cloudRevision = record.revision,
                            lastPayloadHash = incomingHash,
                            isDeleted = record.deletedFlag,
                            lastUpdatedByUid = record.updatedByUserId,
                            lastDeviceId = record.deviceId,
                            serverUpdatedAtMs = serverTsMs,
                            localUpdatedAtMs = System.currentTimeMillis()
                        )
                    )
                    applied++
                } else {
                    skipped++
                }
            }
        }

        ApplyBatchResult(
            appliedCount = applied,
            skippedCount = skipped,
            maxServerUpdatedAtMs = maxServerTs,
            maxRevisionSeen = maxRev
        )
    }

    /**
     * Purges restricted Room tables and redacts cached cost price columns whenever a staff member's
     * effective permissions are restricted or updated in real time by the Owner.
     */
    suspend fun sanitizeLocalCacheForPermissions() = withContext(Dispatchers.IO) {
        if (role == CloudBusinessRole.OWNER) return@withContext
        val sqlite = posDatabase.openHelper.writableDatabase
        posDatabase.withTransaction {
            if (!canViewCostPrices) {
                sqlite.execSQL("UPDATE products SET purchasePrice = 0.0, averageCostPrice = 0.0")
                sqlite.execSQL("UPDATE product_variants SET costPrice = 0.0, averageCostPrice = 0.0")
                sqlite.execSQL("UPDATE product_inventory_lots SET unitCost = 0.0")
                sqlite.execSQL("UPDATE raw_materials SET unitCost = 0.0")
            }
            val isPurchasePredicate = "(productId > 0 OR isRawMaterialPurchase != 0 OR LOWER(TRIM(expenseCategory)) IN ('stock purchases', 'purchase invoice'))"
            if (!com.example.data.model.MarkOsPermissionRegistry.canReadEntityType(role, effectivePermissions, CloudRecordEntityType.EXPENSE)) {
                sqlite.execSQL("DELETE FROM purchases WHERE NOT $isPurchasePredicate")
                sqlite.execSQL("DELETE FROM expense_payments")
                sqlite.execSQL("DELETE FROM expense_subcategories")
                sqlite.execSQL("DELETE FROM cloud_record_revisions WHERE entityType IN ('EXPENSE', 'EXPENSE_PAYMENT', 'EXPENSE_SUBCATEGORY')")
            }
            if (!com.example.data.model.MarkOsPermissionRegistry.canReadEntityType(role, effectivePermissions, CloudRecordEntityType.PURCHASE)) {
                sqlite.execSQL("DELETE FROM purchases WHERE $isPurchasePredicate")
                sqlite.execSQL("DELETE FROM vendor_credit_transactions")
                sqlite.execSQL("DELETE FROM credit_debit_notes")
                sqlite.execSQL("DELETE FROM cloud_record_revisions WHERE entityType IN ('PURCHASE', 'VENDOR_CREDIT', 'CREDIT_DEBIT_NOTE')")
            }
            if (!com.example.data.model.MarkOsPermissionRegistry.canReadEntityType(role, effectivePermissions, CloudRecordEntityType.STAFF_PAYROLL)) {
                sqlite.execSQL("DELETE FROM staff_payroll")
                sqlite.execSQL("UPDATE staff SET monthlySalary = 0.0")
                sqlite.execSQL("DELETE FROM cloud_record_revisions WHERE entityType = 'STAFF_PAYROLL'")
            }
            if (!com.example.data.model.MarkOsPermissionRegistry.canReadEntityType(role, effectivePermissions, CloudRecordEntityType.STAFF)) {
                sqlite.execSQL("DELETE FROM staff")
                sqlite.execSQL("DELETE FROM cloud_record_revisions WHERE entityType = 'STAFF'")
            }
            if (!com.example.data.model.MarkOsPermissionRegistry.canReadEntityType(role, effectivePermissions, CloudRecordEntityType.SALE)) {
                sqlite.execSQL("DELETE FROM sale_items")
                sqlite.execSQL("DELETE FROM sales")
                sqlite.execSQL("DELETE FROM cloud_record_revisions WHERE entityType = 'SALE'")
            }
        }
    }

    private suspend fun applySingleRecord(
        record: CloudOutletRecord,
        entityType: CloudRecordEntityType,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String? {
        return when (entityType) {
            CloudRecordEntityType.SETTINGS -> applySettings(payloadJson)
            CloudRecordEntityType.CATEGORY -> applyCategory(record, payloadJson, existingRevision)
            CloudRecordEntityType.CUSTOMER -> applyCustomer(record, payloadJson, existingRevision)
            CloudRecordEntityType.PRODUCT -> applyProduct(record, payloadJson, existingRevision)
            CloudRecordEntityType.PRODUCT_VARIANT -> applyProductVariant(record, payloadJson, existingRevision)
            CloudRecordEntityType.WHOLESALE_TIER -> applyWholesaleTier(record, payloadJson, existingRevision)
            CloudRecordEntityType.PRODUCT_LOT -> applyProductLot(record, payloadJson, existingRevision)
            CloudRecordEntityType.PRODUCT_PROMOTION -> applyProductPromotion(record, payloadJson, existingRevision)
            CloudRecordEntityType.RAW_MATERIAL -> applyRawMaterial(record, payloadJson, existingRevision)
            CloudRecordEntityType.SALE -> applySale(record, payloadJson, existingRevision)
            CloudRecordEntityType.INVENTORY_MOVEMENT -> applyInventoryMovement(record, payloadJson, existingRevision)
            CloudRecordEntityType.EXPENSE_VENDOR -> applyExpenseVendor(record, payloadJson, existingRevision)
            CloudRecordEntityType.EXPENSE_SUBCATEGORY -> applyExpenseSubcategory(record, payloadJson, existingRevision)
            CloudRecordEntityType.PURCHASE,
            CloudRecordEntityType.EXPENSE -> applyPurchaseOrExpense(record, entityType, payloadJson, existingRevision)
            CloudRecordEntityType.EXPENSE_PAYMENT -> applyExpensePayment(record, payloadJson, existingRevision)
            CloudRecordEntityType.VENDOR_CREDIT -> applyVendorCredit(record, payloadJson, existingRevision)
            CloudRecordEntityType.CREDIT_DEBIT_NOTE -> applyCreditDebitNote(record, payloadJson, existingRevision)
            CloudRecordEntityType.CUSTOMER_PAYMENT -> applyCustomerPayment(record, payloadJson, existingRevision)
            CloudRecordEntityType.SALES_RETURN -> applySalesReturn(record, payloadJson, existingRevision)
            CloudRecordEntityType.REFUND_RECORD -> applyRefundRecord(record, payloadJson, existingRevision)
            CloudRecordEntityType.STAFF -> applyStaff(record, payloadJson, existingRevision)
            CloudRecordEntityType.STAFF_ATTENDANCE -> applyStaffAttendance(record, payloadJson, existingRevision)
            CloudRecordEntityType.STAFF_PAYROLL -> applyStaffPayroll(record, payloadJson, existingRevision)
            CloudRecordEntityType.CASH_SESSION -> applyCashSession(record, payloadJson, existingRevision)
            CloudRecordEntityType.CASH_MOVEMENT -> applyCashMovement(record, payloadJson, existingRevision)
            CloudRecordEntityType.LOYALTY_SETTINGS -> applyLoyaltySettings(payloadJson)
            CloudRecordEntityType.LOYALTY_TRANSACTION -> applyLoyaltyTransaction(record, payloadJson, existingRevision)
        }
    }

    private suspend fun applySettings(payloadJson: String): String {
        val dao = posDatabase.settingsDao()
        val existing = dao.getSettings()
        val merged = CloudRecordCodec.mergeRemoteStoreSettings(payloadJson, existing)
        dao.insertOrUpdate(merged)
        return "1"
    }

    private suspend fun applyCategory(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String {
        val dao = posDatabase.categoryDao()
        if (record.deletedFlag) {
            val catId = existingRevision?.localRecordKey ?: record.localRecordKey
            if (catId.isNotBlank()) dao.deleteCategory(catId)
            return catId
        }
        val decoded = CloudRecordCodec.decodeCategory(payloadJson)
        dao.insertCategory(decoded)
        return decoded.id
    }

    private suspend fun applyCustomer(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String {
        val dao = posDatabase.customerDao()
        if (record.deletedFlag) {
            // Soft-delete preserves historical sales attribution while marking notes/archived if needed
            return existingRevision?.localRecordKey ?: record.localRecordKey
        }
        val decoded = CloudRecordCodec.decodeCustomer(payloadJson)
        dao.insertCustomer(decoded)
        return decoded.id
    }

    private suspend fun applyProduct(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String? {
        val dao = posDatabase.productDao()
        val mappedLocalId = existingRevision?.localRecordKey?.toLongOrNull()
        if (record.deletedFlag) {
            if (mappedLocalId != null && mappedLocalId > 0L) {
                dao.archiveProduct(mappedLocalId)
                return mappedLocalId.toString()
            }
            return null
        }

        val existingLocal = mappedLocalId?.let { dao.getProductById(it) }
            ?: run {
                val obj = JSONObject(payloadJson)
                val sku = obj.optString("sku", "").trim()
                val barcode = obj.optString("barcode", "").trim()
                val lookup = sku.ifBlank { barcode }
                if (lookup.isNotBlank()) dao.getProductBySkuOrBarcode(lookup) else null
            }

        val targetId = existingLocal?.id ?: 0L
        var decoded = CloudRecordCodec.decodeProduct(
            json = payloadJson,
            targetLocalId = targetId,
            existingLocalProduct = existingLocal
        )
        if (!canViewCostPrices) {
            decoded = decoded.copy(purchasePrice = 0.0, averageCostPrice = 0.0)
        }
        val outboxDao = posDatabase.syncOutboxDao()
        record.stockLedgerOperationId?.takeIf { it.isNotBlank() }?.let { opId ->
            outboxDao.markOperationApplied(CloudAppliedOperationEntity(opId, "PRODUCT", record.id))
        }
        val pendingDelta = outboxDao.sumPendingStockDeltas("PRODUCT", record.id).roundToInt()
        if (pendingDelta != 0) {
            val adjusted = decoded.stockQuantity + pendingDelta
            decoded = decoded.copy(
                stockQuantity = if (decoded.allowOutOfStockSale) adjusted else adjusted.coerceAtLeast(0)
            )
        }
        val savedId = if (targetId > 0L) {
            dao.updateProduct(decoded)
            targetId
        } else {
            dao.insertProduct(decoded)
        }
        return savedId.toString()
    }

    private suspend fun applyProductVariant(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String? {
        val modDao = posDatabase.productModernizationDao()
        val outboxDao = posDatabase.syncOutboxDao()
        val mappedLocalId = existingRevision?.localRecordKey?.toLongOrNull()

        if (record.deletedFlag) {
            if (mappedLocalId != null && mappedLocalId > 0L) {
                modDao.deleteVariantById(mappedLocalId)
                return mappedLocalId.toString()
            }
            return null
        }

        val obj = JSONObject(payloadJson)
        val parentCanonicalId = obj.optString("productCanonicalId", "")
        val parentRev = if (parentCanonicalId.isNotBlank()) {
            outboxDao.getRevisionByCanonicalId(parentCanonicalId)
        } else {
            null
        }
        val localProductId = parentRev?.localRecordKey?.toLongOrNull() ?: return null

        val targetId = mappedLocalId ?: 0L
        var decoded = CloudRecordCodec.decodeProductVariant(
            json = payloadJson,
            targetLocalId = targetId,
            resolvedLocalProductId = localProductId
        )
        if (!canViewCostPrices) {
            decoded = decoded.copy(costPrice = 0.0, averageCostPrice = 0.0)
        }
        record.stockLedgerOperationId?.takeIf { it.isNotBlank() }?.let { opId ->
            outboxDao.markOperationApplied(CloudAppliedOperationEntity(opId, "PRODUCT_VARIANT", record.id))
        }
        val pendingDelta = outboxDao.sumPendingStockDeltas("PRODUCT_VARIANT", record.id).roundToInt()
        if (pendingDelta != 0) {
            decoded = decoded.copy(stockQuantity = (decoded.stockQuantity + pendingDelta).coerceAtLeast(0))
        }
        val savedId = if (targetId > 0L && modDao.getVariantById(targetId) != null) {
            modDao.updateVariant(decoded)
            targetId
        } else {
            modDao.insertVariant(decoded)
        }
        return savedId.toString()
    }

    private suspend fun applyWholesaleTier(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String? {
        val modDao = posDatabase.productModernizationDao()
        val outboxDao = posDatabase.syncOutboxDao()
        val mappedLocalId = existingRevision?.localRecordKey?.toLongOrNull()

        if (record.deletedFlag) {
            if (mappedLocalId != null && mappedLocalId > 0L) {
                modDao.deleteWholesaleTierById(mappedLocalId)
                return mappedLocalId.toString()
            }
            return null
        }

        val obj = JSONObject(payloadJson)
        val parentCanonicalId = obj.optString("productCanonicalId", "")
        val localProductId = if (parentCanonicalId.isNotBlank()) {
            outboxDao.getRevisionByCanonicalId(parentCanonicalId)?.localRecordKey?.toLongOrNull()
        } else null
        if (localProductId == null) return null

        val variantCanonicalId = obj.optString("variantCanonicalId", "")
        val localVariantId = if (variantCanonicalId.isNotBlank()) {
            outboxDao.getRevisionByCanonicalId(variantCanonicalId)?.localRecordKey?.toLongOrNull() ?: 0L
        } else 0L

        val targetId = mappedLocalId ?: 0L
        val decoded = CloudRecordCodec.decodeWholesaleTier(
            json = payloadJson,
            targetLocalId = targetId,
            resolvedLocalProductId = localProductId,
            resolvedLocalVariantId = localVariantId
        )
        val savedId = modDao.insertWholesaleTier(decoded)
        return savedId.toString()
    }

    private suspend fun applyProductLot(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String? {
        val modDao = posDatabase.productModernizationDao()
        val outboxDao = posDatabase.syncOutboxDao()
        val mappedLocalId = existingRevision?.localRecordKey?.toLongOrNull()

        val obj = JSONObject(payloadJson)
        val parentCanonicalId = obj.optString("productCanonicalId", "")
        val localProductId = if (parentCanonicalId.isNotBlank()) {
            outboxDao.getRevisionByCanonicalId(parentCanonicalId)?.localRecordKey?.toLongOrNull()
        } else null
        if (localProductId == null) return null

        val variantCanonicalId = obj.optString("variantCanonicalId", "")
        val localVariantId = if (variantCanonicalId.isNotBlank()) {
            outboxDao.getRevisionByCanonicalId(variantCanonicalId)?.localRecordKey?.toLongOrNull() ?: 0L
        } else 0L

        val targetId = mappedLocalId ?: 0L
        var decoded = CloudRecordCodec.decodeProductLot(
            json = payloadJson,
            targetLocalId = targetId,
            resolvedLocalProductId = localProductId,
            resolvedLocalVariantId = localVariantId
        )
        if (!canViewCostPrices) {
            decoded = decoded.copy(unitCost = 0.0)
        }
        record.stockLedgerOperationId?.takeIf { it.isNotBlank() }?.let { opId ->
            outboxDao.markOperationApplied(CloudAppliedOperationEntity(opId, "PRODUCT_LOT", record.id))
        }
        val pendingDelta = outboxDao.sumPendingStockDeltas("PRODUCT_LOT", record.id).roundToInt()
        if (pendingDelta != 0) {
            decoded = decoded.copy(quantityRemaining = (decoded.quantityRemaining + pendingDelta).coerceAtLeast(0))
        }
        val savedId = if (targetId > 0L) {
            modDao.updateInventoryLot(decoded)
            targetId
        } else {
            modDao.insertInventoryLot(decoded)
        }
        return savedId.toString()
    }

    private suspend fun applyProductPromotion(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String? {
        val modDao = posDatabase.productModernizationDao()
        val outboxDao = posDatabase.syncOutboxDao()
        val mappedLocalId = existingRevision?.localRecordKey?.toLongOrNull()

        val obj = JSONObject(payloadJson)
        val parentCanonicalId = obj.optString("productCanonicalId", "")
        val localProductId = if (parentCanonicalId.isNotBlank()) {
            outboxDao.getRevisionByCanonicalId(parentCanonicalId)?.localRecordKey?.toLongOrNull()
        } else null
        if (localProductId == null) return null

        val targetId = mappedLocalId ?: 0L
        val decoded = CloudRecordCodec.decodeProductPromotion(
            json = payloadJson,
            targetLocalId = targetId,
            resolvedLocalProductId = localProductId
        )
        val savedId = modDao.insertPromotion(decoded)
        return savedId.toString()
    }

    private suspend fun applyRawMaterial(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String {
        val dao = posDatabase.rawMaterialDao()
        val outboxDao = posDatabase.syncOutboxDao()
        if (record.deletedFlag) {
            val rmId = existingRevision?.localRecordKey ?: record.localRecordKey
            if (rmId.isNotBlank()) dao.deleteRawMaterial(rmId)
            return rmId
        }
        var decoded = CloudRecordCodec.decodeRawMaterial(payloadJson)
        if (!canViewCostPrices) {
            decoded = decoded.copy(unitCost = 0.0)
        }
        record.stockLedgerOperationId?.takeIf { it.isNotBlank() }?.let { opId ->
            outboxDao.markOperationApplied(CloudAppliedOperationEntity(opId, "RAW_MATERIAL", record.id))
        }
        val pendingDelta = outboxDao.sumPendingStockDeltas("RAW_MATERIAL", record.id)
        if (pendingDelta != 0.0) {
            decoded = decoded.copy(currentStock = (decoded.currentStock + pendingDelta).coerceAtLeast(0.0))
        }
        dao.insertRawMaterial(decoded)
        return decoded.id
    }

    private suspend fun applySale(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String {
        val saleDao = posDatabase.saleDao()
        val outboxDao = posDatabase.syncOutboxDao()

        val preDecoded = CloudRecordCodec.decodeSaleWithItems(payloadJson)
        val prodMap = mutableMapOf<String, Long>()
        preDecoded.itemProductCanonicalIds.filter { it.isNotBlank() }.distinct().forEach { canonId ->
            outboxDao.getRevisionByCanonicalId(canonId)?.localRecordKey?.toLongOrNull()?.let {
                prodMap[canonId] = it
            }
        }
        val varMap = mutableMapOf<String, Long>()
        preDecoded.itemVariantCanonicalIds.filter { it.isNotBlank() }.distinct().forEach { canonId ->
            outboxDao.getRevisionByCanonicalId(canonId)?.localRecordKey?.toLongOrNull()?.let {
                varMap[canonId] = it
            }
        }
        val decoded = CloudRecordCodec.decodeSaleWithItems(
            json = payloadJson,
            resolvedProductIdByCanonical = prodMap,
            resolvedVariantIdByCanonical = varMap
        )

        val mappedLocalSaleId = existingRevision?.localRecordKey?.toLongOrNull()
        val existingByReceipt = saleDao.getSaleByReceiptNumber(decoded.sale.receiptNumber)
        val existingSaleId = mappedLocalSaleId ?: existingByReceipt?.sale?.id

        if (existingSaleId != null && existingSaleId > 0L) {
            val currentLocal = saleDao.getSaleWithItemsById(existingSaleId)?.sale
            if (currentLocal != null && currentLocal.status != decoded.sale.status) {
                saleDao.updateSaleStatus(existingSaleId, decoded.sale.status)
            }
            outboxDao.markOperationApplied(
                CloudAppliedOperationEntity(decoded.operationId, "SALE", record.id)
            )
            return existingSaleId.toString()
        }

        if (outboxDao.isOperationApplied(decoded.operationId)) {
            return existingRevision?.localRecordKey ?: decoded.sale.receiptNumber
        }

        val insertedSaleId = saleDao.insertSale(decoded.sale)
        if (decoded.items.isNotEmpty()) {
            saleDao.insertSaleItems(decoded.items.map { it.copy(saleId = insertedSaleId) })
        }
        outboxDao.markOperationApplied(
            CloudAppliedOperationEntity(decoded.operationId, "SALE", record.id)
        )
        return insertedSaleId.toString()
    }

    private suspend fun applyInventoryMovement(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String {
        val outboxDao = posDatabase.syncOutboxDao()
        if (outboxDao.isOperationApplied(record.id) || existingRevision != null) {
            return existingRevision?.localRecordKey ?: record.localRecordKey
        }
        val obj = JSONObject(payloadJson)
        val targetCanon = obj.optString("targetCanonicalId", "")
        val rawEntityType = obj.optString("entityType", "PRODUCT")
        val resolvedTargetKey = if (targetCanon.isNotBlank()) {
            val rev = outboxDao.getRevisionByCanonicalId(targetCanon)
            if (rev != null) {
                if (rawEntityType == "PRODUCT_VARIANT") {
                    val varId = rev.localRecordKey.toLongOrNull() ?: 0L
                    val variant = if (varId > 0L) posDatabase.productModernizationDao().getVariantById(varId) else null
                    if (variant != null) "${variant.productId}:VAR:$varId" else rev.localRecordKey
                } else {
                    rev.localRecordKey
                }
            } else {
                obj.optString("entityId", "")
            }
        } else {
            obj.optString("entityId", "")
        }

        val decoded = CloudRecordCodec.decodeInventoryMovement(payloadJson, resolvedTargetKey)
        val insertedId = posDatabase.inventoryMovementDao().insertMovement(decoded)
        outboxDao.markOperationApplied(
            CloudAppliedOperationEntity(record.id, "INVENTORY_MOVEMENT", record.id)
        )
        return insertedId.toString()
    }

    private suspend fun applyExpenseVendor(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String {
        if (record.deletedFlag) {
            return existingRevision?.localRecordKey ?: record.localRecordKey
        }
        val decoded = CloudRecordCodec.decodeExpenseVendor(payloadJson)
        posDatabase.purchaseDao().insertExpenseVendor(decoded)
        return decoded.id
    }

    private suspend fun applyExpenseSubcategory(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String {
        if (record.deletedFlag) {
            return existingRevision?.localRecordKey ?: record.localRecordKey
        }
        val decoded = CloudRecordCodec.decodeExpenseSubcategory(payloadJson)
        posDatabase.purchaseDao().insertExpenseSubcategory(decoded)
        return decoded.id
    }

    private suspend fun applyPurchaseOrExpense(
        record: CloudOutletRecord,
        entityType: CloudRecordEntityType,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String {
        val dao = posDatabase.purchaseDao()
        val outboxDao = posDatabase.syncOutboxDao()
        val obj = JSONObject(payloadJson)
        val prodCanon = obj.optString("productCanonicalId", "")
        val resolvedProdId = if (prodCanon.isNotBlank()) {
            outboxDao.getRevisionByCanonicalId(prodCanon)?.localRecordKey?.toLongOrNull() ?: 0L
        } else 0L

        val mappedLocalId = existingRevision?.localRecordKey?.toLongOrNull()
        val numLookup = obj.optString("purchaseNumber", "").takeIf { it.isNotBlank() }?.let {
            dao.getPurchaseByNumber(it)?.id
        }
        val targetLocalId = mappedLocalId ?: numLookup ?: 0L
        val existingLocal = if (targetLocalId > 0L) dao.getPurchaseById(targetLocalId) else null

        val (opId, decoded) = CloudRecordCodec.decodePurchaseOrExpense(
            json = payloadJson,
            targetLocalId = existingLocal?.id ?: 0L,
            resolvedProductId = resolvedProdId,
            existingLocal = existingLocal
        )

        if (existingLocal != null) {
            dao.updatePurchase(decoded)
            outboxDao.markOperationApplied(CloudAppliedOperationEntity(opId, entityType.name, record.id))
            return existingLocal.id.toString()
        }
        if (outboxDao.isOperationApplied(opId)) {
            return existingRevision?.localRecordKey ?: decoded.purchaseNumber
        }
        val insertedId = dao.insertPurchase(decoded)
        outboxDao.markOperationApplied(CloudAppliedOperationEntity(opId, entityType.name, record.id))
        return insertedId.toString()
    }

    private suspend fun applyExpensePayment(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String? {
        val dao = posDatabase.purchaseDao()
        val outboxDao = posDatabase.syncOutboxDao()
        val obj = JSONObject(payloadJson)
        val expCanon = obj.optString("expenseCanonicalId", "")
        val resolvedExpenseId = if (expCanon.isNotBlank()) {
            outboxDao.getRevisionByCanonicalId(expCanon)?.localRecordKey?.toLongOrNull()
        } else null
        if (resolvedExpenseId == null) return null

        val mappedLocalId = existingRevision?.localRecordKey?.toLongOrNull()
        val existingLocal = mappedLocalId?.let { dao.getExpensePaymentById(it) }
        val (opId, decoded) = CloudRecordCodec.decodeExpensePayment(
            json = payloadJson,
            targetLocalId = existingLocal?.id ?: 0L,
            resolvedExpenseId = resolvedExpenseId
        )

        if (existingLocal != null) {
            dao.updateExpensePayment(decoded)
            outboxDao.markOperationApplied(CloudAppliedOperationEntity(opId, "EXPENSE_PAYMENT", record.id))
            return existingLocal.id.toString()
        }
        if (outboxDao.isOperationApplied(opId)) {
            return existingRevision?.localRecordKey ?: record.localRecordKey
        }
        val insertedId = dao.insertExpensePayment(decoded)
        outboxDao.markOperationApplied(CloudAppliedOperationEntity(opId, "EXPENSE_PAYMENT", record.id))
        return insertedId.toString()
    }

    private suspend fun applyVendorCredit(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String {
        val outboxDao = posDatabase.syncOutboxDao()
        if (existingRevision != null) return existingRevision.localRecordKey
        val obj = JSONObject(payloadJson)
        val refCanon = obj.optString("referenceInvoiceCanonicalId", "")
        val resolvedInvId = if (refCanon.isNotBlank()) {
            outboxDao.getRevisionByCanonicalId(refCanon)?.localRecordKey?.toLongOrNull()
        } else null
        val (opId, decoded) = CloudRecordCodec.decodeVendorCreditTransaction(payloadJson, resolvedInvId)
        if (outboxDao.isOperationApplied(opId)) {
            return record.localRecordKey
        }
        val insertedId = posDatabase.purchaseDao().insertVendorCreditTransaction(decoded)
        outboxDao.markOperationApplied(CloudAppliedOperationEntity(opId, "VENDOR_CREDIT", record.id))
        return insertedId.toString()
    }

    private suspend fun applyCreditDebitNote(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String {
        val dao = posDatabase.purchaseDao()
        val outboxDao = posDatabase.syncOutboxDao()
        if (existingRevision != null) return existingRevision.localRecordKey
        val (opId, decoded) = CloudRecordCodec.decodeCreditDebitNote(payloadJson)
        val existing = dao.getCreditDebitNoteByNumber(decoded.noteNumber)
        if (existing != null) {
            outboxDao.markOperationApplied(CloudAppliedOperationEntity(opId, "CREDIT_DEBIT_NOTE", record.id))
            return existing.id.toString()
        }
        if (outboxDao.isOperationApplied(opId)) {
            return record.localRecordKey
        }
        val insertedId = dao.insertCreditDebitNote(decoded)
        outboxDao.markOperationApplied(CloudAppliedOperationEntity(opId, "CREDIT_DEBIT_NOTE", record.id))
        return insertedId.toString()
    }

    private suspend fun applyCustomerPayment(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String {
        val dao = posDatabase.customerPaymentDao()
        val outboxDao = posDatabase.syncOutboxDao()
        val obj = JSONObject(payloadJson)
        val refBillCanon = obj.optString("referenceBillCanonicalId", "")
        val resolvedBillId = if (refBillCanon.isNotBlank()) {
            outboxDao.getRevisionByCanonicalId(refBillCanon)?.localRecordKey?.toLongOrNull()
        } else null

        val mappedLocalId = existingRevision?.localRecordKey?.toLongOrNull()
        val byNumber = obj.optString("paymentNumber", "").takeIf { it.isNotBlank() }?.let {
            dao.getPaymentByNumber(it)?.id
        }
        val existingId = mappedLocalId ?: byNumber
        val existingLocal = existingId?.let { dao.getPaymentById(it) }

        val (opId, decoded) = CloudRecordCodec.decodeCustomerPayment(
            json = payloadJson,
            targetLocalId = existingLocal?.id ?: 0L,
            resolvedReferenceBillId = resolvedBillId
        )
        if (existingLocal != null) {
            dao.updatePayment(decoded)
            outboxDao.markOperationApplied(CloudAppliedOperationEntity(opId, "CUSTOMER_PAYMENT", record.id))
            return existingLocal.id.toString()
        }
        if (outboxDao.isOperationApplied(opId)) {
            return existingRevision?.localRecordKey ?: decoded.paymentNumber
        }
        val insertedId = dao.insertPayment(decoded)
        outboxDao.markOperationApplied(CloudAppliedOperationEntity(opId, "CUSTOMER_PAYMENT", record.id))
        return insertedId.toString()
    }

    private suspend fun applySalesReturn(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String? {
        val returnsDao = posDatabase.returnsRefundsDao()
        val saleDao = posDatabase.saleDao()
        val outboxDao = posDatabase.syncOutboxDao()

        val decoded = CloudRecordCodec.decodeSalesReturnWithItems(payloadJson)
        val localSaleId = decoded.saleCanonicalId.takeIf { it.isNotBlank() }?.let {
            outboxDao.getRevisionByCanonicalId(it)?.localRecordKey?.toLongOrNull()
        } ?: saleDao.getSaleByReceiptNumber(decoded.salesReturn.originalReceiptNumber)?.sale?.id
        if (localSaleId == null || localSaleId <= 0L) return null

        val existingReturnId = existingRevision?.localRecordKey?.toLongOrNull()
            ?: returnsDao.getReturnByOperationKey(decoded.operationId)?.id

        if (existingReturnId != null && existingReturnId > 0L) {
            val existingWithItems = returnsDao.getReturnWithItemsById(existingReturnId)
            if (existingWithItems != null) {
                returnsDao.updateReturnHeader(
                    decoded.salesReturn.copy(
                        id = existingReturnId,
                        saleId = localSaleId
                    )
                )
                decoded.items.forEachIndexed { idx, lineMeta ->
                    val targetItem = existingWithItems.items.getOrNull(idx)
                        ?: existingWithItems.items.firstOrNull { it.productName == lineMeta.item.productName }
                    if (targetItem != null) {
                        returnsDao.updateReturnItem(
                            targetItem.copy(
                                itemCondition = lineMeta.item.itemCondition,
                                stockDisposition = lineMeta.item.stockDisposition
                            )
                        )
                    }
                }
            }
            outboxDao.markOperationApplied(CloudAppliedOperationEntity(decoded.operationId, "SALES_RETURN", record.id))
            return existingReturnId.toString()
        }

        if (outboxDao.isOperationApplied(decoded.operationId)) {
            return existingRevision?.localRecordKey ?: decoded.salesReturn.returnNumber
        }

        val insertedReturnId = returnsDao.insertReturnHeader(
            decoded.salesReturn.copy(id = 0L, saleId = localSaleId)
        )
        val saleItems = saleDao.getSaleItemsBySaleId(localSaleId)
        val lineEntities = decoded.items.map { meta ->
            val resolvedProdId = meta.productCanonicalId.takeIf { it.isNotBlank() }?.let {
                outboxDao.getRevisionByCanonicalId(it)?.localRecordKey?.toLongOrNull()
            } ?: meta.item.productId
            val resolvedSaleItemId = (if (meta.saleItemIndex >= 0) saleItems.getOrNull(meta.saleItemIndex)?.id else null)
                ?: saleItems.firstOrNull { it.productId == resolvedProdId && it.productName == meta.item.productName }?.id
                ?: saleItems.firstOrNull { it.productName == meta.item.productName }?.id
                ?: meta.item.saleItemId
            meta.item.copy(
                id = 0L,
                returnId = insertedReturnId,
                saleId = localSaleId,
                saleItemId = resolvedSaleItemId,
                productId = resolvedProdId
            )
        }
        if (lineEntities.isNotEmpty()) {
            returnsDao.insertReturnItems(lineEntities)
        }
        outboxDao.markOperationApplied(CloudAppliedOperationEntity(decoded.operationId, "SALES_RETURN", record.id))
        return insertedReturnId.toString()
    }

    private suspend fun applyRefundRecord(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String? {
        val returnsDao = posDatabase.returnsRefundsDao()
        val saleDao = posDatabase.saleDao()
        val outboxDao = posDatabase.syncOutboxDao()

        val obj = JSONObject(payloadJson)
        val saleCanon = obj.optString("saleCanonicalId", "")
        val receiptNumber = obj.optString("originalReceiptNumber", "")
        val localSaleId = saleCanon.takeIf { it.isNotBlank() }?.let {
            outboxDao.getRevisionByCanonicalId(it)?.localRecordKey?.toLongOrNull()
        } ?: saleDao.getSaleByReceiptNumber(receiptNumber)?.sale?.id
        if (localSaleId == null || localSaleId <= 0L) return null

        val returnCanon = obj.optString("returnCanonicalId", "")
        val localReturnId = returnCanon.takeIf { it.isNotBlank() }?.let {
            outboxDao.getRevisionByCanonicalId(it)?.localRecordKey?.toLongOrNull()
        }
        val opKey = obj.optString("operationKey", obj.optString("operationId", obj.optString("refundNumber")))
        val existingRefundId = existingRevision?.localRecordKey?.toLongOrNull()
            ?: returnsDao.getRefundByOperationKey(opKey)?.id

        val decoded = CloudRecordCodec.decodeRefundRecord(
            json = payloadJson,
            targetLocalId = existingRefundId ?: 0L,
            resolvedSaleId = localSaleId,
            resolvedReturnId = localReturnId
        )

        if (existingRefundId != null && existingRefundId > 0L) {
            returnsDao.updateRefundRecord(decoded)
            outboxDao.markOperationApplied(CloudAppliedOperationEntity(decoded.operationKey, "REFUND_RECORD", record.id))
            return existingRefundId.toString()
        }
        if (outboxDao.isOperationApplied(decoded.operationKey)) {
            return existingRevision?.localRecordKey ?: decoded.refundNumber
        }
        val insertedId = returnsDao.insertRefundRecord(decoded)
        outboxDao.markOperationApplied(CloudAppliedOperationEntity(decoded.operationKey, "REFUND_RECORD", record.id))
        return insertedId.toString()
    }

    private suspend fun applyStaff(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String {
        val dao = posDatabase.staffDao()
        if (record.deletedFlag) {
            val staffId = existingRevision?.localRecordKey ?: record.localRecordKey
            if (staffId.isNotBlank()) dao.updateStaffStatus(staffId, "Inactive")
            return staffId
        }
        val obj = JSONObject(payloadJson)
        val staffId = obj.getString("id")
        val existingLocal = dao.getStaffById(staffId)
        val decoded = CloudRecordCodec.decodeStaff(payloadJson, existingLocal)
        dao.insertStaff(decoded)
        return decoded.id
    }

    private suspend fun applyStaffAttendance(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String {
        val dao = posDatabase.staffDao()
        val mappedId = existingRevision?.localRecordKey?.toLongOrNull()
        val decoded = CloudRecordCodec.decodeStaffAttendance(payloadJson, mappedId ?: 0L)
        return if (mappedId != null && mappedId > 0L) {
            dao.updateAttendance(decoded)
            mappedId.toString()
        } else {
            dao.insertAttendance(decoded).toString()
        }
    }

    private suspend fun applyStaffPayroll(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String {
        val dao = posDatabase.staffDao()
        val outboxDao = posDatabase.syncOutboxDao()
        val obj = JSONObject(payloadJson)
        val expCanon = obj.optString("expenseCanonicalId", "")
        val resolvedExpenseId = if (expCanon.isNotBlank()) {
            outboxDao.getRevisionByCanonicalId(expCanon)?.localRecordKey?.toLongOrNull()
        } else null

        val mappedId = existingRevision?.localRecordKey?.toLongOrNull()
        val (opId, decoded) = CloudRecordCodec.decodeStaffPayroll(
            json = payloadJson,
            targetLocalId = mappedId ?: 0L,
            resolvedExpenseId = resolvedExpenseId
        )
        if (mappedId != null && mappedId > 0L) {
            dao.updatePayroll(decoded)
            outboxDao.markOperationApplied(CloudAppliedOperationEntity(opId, "STAFF_PAYROLL", record.id))
            return mappedId.toString()
        }
        if (outboxDao.isOperationApplied(opId)) {
            return existingRevision?.localRecordKey ?: record.localRecordKey
        }
        val insertedId = dao.insertPayroll(decoded)
        outboxDao.markOperationApplied(CloudAppliedOperationEntity(opId, "STAFF_PAYROLL", record.id))
        return insertedId.toString()
    }

    private suspend fun applyCashSession(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String {
        val dao = posDatabase.masterUpdateDao()
        val mappedId = existingRevision?.localRecordKey?.toLongOrNull()
        val decoded = CloudRecordCodec.decodeCashSession(payloadJson, mappedId ?: 0L)
        return if (mappedId != null && mappedId > 0L && dao.getCashSessionById(mappedId) != null) {
            dao.updateCashSession(decoded)
            mappedId.toString()
        } else {
            dao.insertCashSession(decoded).toString()
        }
    }

    private suspend fun applyCashMovement(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String? {
        val dao = posDatabase.masterUpdateDao()
        val outboxDao = posDatabase.syncOutboxDao()
        if (existingRevision != null) return existingRevision.localRecordKey
        val obj = JSONObject(payloadJson)
        val sessCanon = obj.optString("sessionCanonicalId", "")
        val resolvedSessionId = if (sessCanon.isNotBlank()) {
            outboxDao.getRevisionByCanonicalId(sessCanon)?.localRecordKey?.toLongOrNull()
        } else null
        if (resolvedSessionId == null || resolvedSessionId <= 0L) return null

        val (opId, decoded) = CloudRecordCodec.decodeCashMovement(payloadJson, resolvedSessionId)
        if (outboxDao.isOperationApplied(opId)) {
            return record.localRecordKey
        }
        val insertedId = dao.insertCashMovement(decoded)
        outboxDao.markOperationApplied(CloudAppliedOperationEntity(opId, "CASH_MOVEMENT", record.id))
        return insertedId.toString()
    }

    private suspend fun applyLoyaltySettings(payloadJson: String): String {
        val decoded = CloudRecordCodec.decodeLoyaltySettings(payloadJson)
        posDatabase.loyaltyDao().insertSettings(decoded)
        return "1"
    }

    private suspend fun applyLoyaltyTransaction(
        record: CloudOutletRecord,
        payloadJson: String,
        existingRevision: CloudRecordRevisionEntity?
    ): String {
        val outboxDao = posDatabase.syncOutboxDao()
        if (existingRevision != null) return existingRevision.localRecordKey
        val obj = JSONObject(payloadJson)
        val saleCanon = obj.optString("saleCanonicalId", "")
        val resolvedSaleId = if (saleCanon.isNotBlank()) {
            outboxDao.getRevisionByCanonicalId(saleCanon)?.localRecordKey?.toLongOrNull()
        } else null
        val (opId, decoded) = CloudRecordCodec.decodeLoyaltyTransaction(payloadJson, resolvedSaleId)
        if (outboxDao.isOperationApplied(opId)) {
            return record.localRecordKey
        }
        val insertedId = posDatabase.loyaltyDao().insertTransaction(decoded)
        outboxDao.markOperationApplied(CloudAppliedOperationEntity(opId, "LOYALTY_TRANSACTION", record.id))
        return insertedId.toString()
    }
}
