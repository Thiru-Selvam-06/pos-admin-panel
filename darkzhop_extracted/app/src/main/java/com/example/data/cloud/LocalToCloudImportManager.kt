package com.example.data.cloud

import android.content.Context
import com.example.data.local.PosDatabase
import com.example.data.model.CloudAppliedOperationEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Summary preview of pre-existing local-only Room data (`SCOPE_LOCAL_ONLY`) available for explicit
 * owner-confirmed import into an active authenticated cloud workspace (`cloud:<uid>:<biz>:<outlet>`).
 */
data class LocalToCloudImportPreview(
    val sourceLocalStoreName: String,
    val targetCloudBusinessId: String,
    val targetCloudBusinessName: String,
    val targetCloudOutletId: String,
    val hasLocalStoreSettings: Boolean,
    val categoriesCount: Int,
    val productsCount: Int,
    val variantsCount: Int,
    val wholesaleTiersCount: Int,
    val inventoryLotsCount: Int,
    val promotionsCount: Int,
    val rawMaterialsCount: Int,
    val customersCount: Int,
    val customerPaymentsCount: Int,
    val expenseVendorsCount: Int,
    val expenseSubcategoriesCount: Int,
    val purchasesAndExpensesCount: Int,
    val expensePaymentsCount: Int,
    val vendorCreditsCount: Int,
    val creditDebitNotesCount: Int,
    val salesCount: Int,
    val salesReturnsCount: Int,
    val refundRecordsCount: Int,
    val staffCount: Int,
    val staffAttendanceCount: Int,
    val staffPayrollCount: Int,
    val cashSessionsCount: Int,
    val cashMovementsCount: Int,
    val hasLoyaltySettings: Boolean,
    val loyaltyTransactionsCount: Int,
    val inventoryMovementsCount: Int,
    val totalEligibleRecords: Int,
    val alreadyImportedRecords: Int
) {
    val remainingToImportCount: Int
        get() = (totalEligibleRecords - alreadyImportedRecords).coerceAtLeast(0)

    val hasAnyLocalDataToImport: Boolean
        get() = totalEligibleRecords > 0
}

/**
 * Result of an explicit owner-confirmed Local-to-Cloud import execution.
 */
data class LocalToCloudImportResult(
    val targetCloudBusinessId: String,
    val targetCloudOutletId: String,
    val totalEligibleRecords: Int,
    val newlyImportedCount: Int,
    val skippedAlreadyImportedCount: Int,
    val outboxQueuedCount: Int,
    val completedAtEpochMs: Long = System.currentTimeMillis()
)

/**
 * Controlled, explicit, idempotent Local-to-Cloud import manager (Phase 8).
 */
object LocalToCloudImportManager {

    private class ImportExecutionContext(
        val appCtx: Context,
        val localDb: PosDatabase,
        val targetCloudDb: PosDatabase,
        val deviceId: String
    ) {
        val outboxDao = targetCloudDb.syncOutboxDao()
        val productMap = mutableMapOf<Long, Pair<Long, String>>()
        val variantMap = mutableMapOf<Long, Pair<Long, String>>()
        val purchaseMap = mutableMapOf<Long, Pair<Long, String>>()
        val saleMap = mutableMapOf<Long, Pair<Long, String>>()
        val saleItemMap = mutableMapOf<Long, Pair<Long, Int>>()
        val returnMap = mutableMapOf<Long, Pair<Long, String>>()
        val sessionMap = mutableMapOf<Long, Pair<Long, String>>()

        var totalEligible = 0
        var newlyImported = 0
        var skippedAlready = 0

        suspend fun markAndEnqueue(
            opKey: String,
            entityType: CloudRecordEntityType,
            newLocalRecordKey: String,
            payloadJson: String
        ) {
            val canonicalId = CloudSyncEngine.resolveOrAllocateCanonicalId(
                posDatabase = targetCloudDb,
                deviceId = deviceId,
                entityType = entityType,
                localRecordKey = newLocalRecordKey
            )
            outboxDao.markOperationApplied(
                CloudAppliedOperationEntity(
                    operationId = opKey,
                    entityType = entityType.name,
                    canonicalRecordId = canonicalId
                )
            )
            CloudSyncEngine.enqueueLocalUpsert(
                context = appCtx,
                posDatabase = targetCloudDb,
                entityType = entityType,
                localRecordKey = newLocalRecordKey,
                payloadJson = payloadJson
            )
            newlyImported++
        }
    }

    private fun importOpKey(entityType: CloudRecordEntityType, sourceKey: String): String {
        return "IMP_${entityType.name}_${CloudRecordCodec.sanitizeIdSegment(sourceKey, 72)}"
    }

    suspend fun buildImportPreview(
        context: Context,
        targetCloudDb: PosDatabase,
        targetBusinessId: String,
        targetBusinessName: String,
        targetOutletId: String
    ): LocalToCloudImportPreview = withContext(Dispatchers.IO) {
        val localDb = PosDatabase.getDatabaseForScope(context.applicationContext, PosDatabase.SCOPE_LOCAL_ONLY)
        val outboxDao = targetCloudDb.syncOutboxDao()

        val localSettings = localDb.settingsDao().getSettings()
        val categories = localDb.categoryDao().getAllCategories()
        val products = localDb.productDao().getAllProductsSync()
        val modDao = localDb.productModernizationDao()
        val variants = modDao.getAllVariants()
        val tiers = modDao.getAllWholesaleTiers()
        val lots = modDao.getAllInventoryLots()
        val promos = modDao.getAllPromotions()
        val rawMaterials = localDb.rawMaterialDao().getAllRawMaterials()
        val customers = localDb.customerDao().getAllCustomers()
        val customerPayments = localDb.customerPaymentDao().getAllPayments()
        val purchaseDao = localDb.purchaseDao()
        val expenseVendors = purchaseDao.getAllExpenseVendorsSync()
        val expenseSubcats = purchaseDao.getAllExpenseSubcategoriesSync()
        val purchases = purchaseDao.getAllPurchasesSync()
        val expensePayments = purchaseDao.getAllExpensePaymentsSync()
        val vendorCredits = purchaseDao.getAllVendorCreditTransactionsSync()
        val creditDebitNotes = purchaseDao.getAllCreditDebitNotesSync()
        val sales = localDb.saleDao().getAllSalesWithItemsSync()
        val returnsDao = localDb.returnsRefundsDao()
        val returns = returnsDao.getAllReturnsWithItemsSync()
        val refunds = returnsDao.getAllRefundsSync()
        val staffDao = localDb.staffDao()
        val staff = staffDao.getAllStaff()
        val attendance = staffDao.getAllAttendanceSync()
        val payroll = staffDao.getAllPayrollSync()
        val masterDao = localDb.masterUpdateDao()
        val cashSessions = masterDao.getAllCashSessionsSync()
        val cashMovements = masterDao.getAllCashMovementsSync()
        val loyaltyDao = localDb.loyaltyDao()
        val loyaltySettings = loyaltyDao.getSettings()
        val loyaltyTxs = loyaltyDao.getAllTransactionsSync()
        val invMovements = localDb.inventoryMovementDao().getAllMovementsSync()

        val opKeys = mutableListOf<String>()
        if (localSettings != null) opKeys += importOpKey(CloudRecordEntityType.SETTINGS, "1")
        categories.forEach { opKeys += importOpKey(CloudRecordEntityType.CATEGORY, it.id) }
        products.forEach { opKeys += importOpKey(CloudRecordEntityType.PRODUCT, it.id.toString()) }
        variants.forEach { opKeys += importOpKey(CloudRecordEntityType.PRODUCT_VARIANT, it.id.toString()) }
        tiers.forEach { opKeys += importOpKey(CloudRecordEntityType.WHOLESALE_TIER, it.id.toString()) }
        lots.forEach { opKeys += importOpKey(CloudRecordEntityType.PRODUCT_LOT, it.id.toString()) }
        promos.forEach { opKeys += importOpKey(CloudRecordEntityType.PRODUCT_PROMOTION, it.id.toString()) }
        rawMaterials.forEach { opKeys += importOpKey(CloudRecordEntityType.RAW_MATERIAL, it.id) }
        customers.forEach { opKeys += importOpKey(CloudRecordEntityType.CUSTOMER, it.id) }
        customerPayments.forEach { opKeys += importOpKey(CloudRecordEntityType.CUSTOMER_PAYMENT, it.id.toString()) }
        expenseVendors.forEach { opKeys += importOpKey(CloudRecordEntityType.EXPENSE_VENDOR, it.id) }
        expenseSubcats.forEach { opKeys += importOpKey(CloudRecordEntityType.EXPENSE_SUBCATEGORY, it.id) }
        purchases.forEach { p ->
            val pType = CloudRecordCodec.classifyPurchaseOrExpenseType(p)
            opKeys += importOpKey(pType, p.id.toString())
        }
        expensePayments.forEach { opKeys += importOpKey(CloudRecordEntityType.EXPENSE_PAYMENT, it.id.toString()) }
        vendorCredits.forEach { opKeys += importOpKey(CloudRecordEntityType.VENDOR_CREDIT, it.id.toString()) }
        creditDebitNotes.forEach { opKeys += importOpKey(CloudRecordEntityType.CREDIT_DEBIT_NOTE, it.id.toString()) }
        sales.forEach { opKeys += importOpKey(CloudRecordEntityType.SALE, it.sale.id.toString()) }
        returns.forEach { opKeys += importOpKey(CloudRecordEntityType.SALES_RETURN, it.salesReturn.id.toString()) }
        refunds.forEach { opKeys += importOpKey(CloudRecordEntityType.REFUND_RECORD, it.id.toString()) }
        staff.forEach { opKeys += importOpKey(CloudRecordEntityType.STAFF, it.id) }
        attendance.forEach { opKeys += importOpKey(CloudRecordEntityType.STAFF_ATTENDANCE, it.id.toString()) }
        payroll.forEach { opKeys += importOpKey(CloudRecordEntityType.STAFF_PAYROLL, it.id.toString()) }
        cashSessions.forEach { opKeys += importOpKey(CloudRecordEntityType.CASH_SESSION, it.id.toString()) }
        cashMovements.forEach { opKeys += importOpKey(CloudRecordEntityType.CASH_MOVEMENT, it.id.toString()) }
        if (loyaltySettings != null) opKeys += importOpKey(CloudRecordEntityType.LOYALTY_SETTINGS, "1")
        loyaltyTxs.forEach { opKeys += importOpKey(CloudRecordEntityType.LOYALTY_TRANSACTION, it.id.toString()) }
        invMovements.forEach { opKeys += importOpKey(CloudRecordEntityType.INVENTORY_MOVEMENT, it.id.toString()) }

        var alreadyApplied = 0
        for (key in opKeys) {
            if (outboxDao.isOperationApplied(key)) {
                alreadyApplied++
            }
        }

        LocalToCloudImportPreview(
            sourceLocalStoreName = localSettings?.storeName?.takeIf { it.isNotBlank() } ?: "Local POS Store",
            targetCloudBusinessId = targetBusinessId,
            targetCloudBusinessName = targetBusinessName.ifBlank { "Cloud Business Workspace" },
            targetCloudOutletId = targetOutletId,
            hasLocalStoreSettings = localSettings != null,
            categoriesCount = categories.size,
            productsCount = products.size,
            variantsCount = variants.size,
            wholesaleTiersCount = tiers.size,
            inventoryLotsCount = lots.size,
            promotionsCount = promos.size,
            rawMaterialsCount = rawMaterials.size,
            customersCount = customers.size,
            customerPaymentsCount = customerPayments.size,
            expenseVendorsCount = expenseVendors.size,
            expenseSubcategoriesCount = expenseSubcats.size,
            purchasesAndExpensesCount = purchases.size,
            expensePaymentsCount = expensePayments.size,
            vendorCreditsCount = vendorCredits.size,
            creditDebitNotesCount = creditDebitNotes.size,
            salesCount = sales.size,
            salesReturnsCount = returns.size,
            refundRecordsCount = refunds.size,
            staffCount = staff.size,
            staffAttendanceCount = attendance.size,
            staffPayrollCount = payroll.size,
            cashSessionsCount = cashSessions.size,
            cashMovementsCount = cashMovements.size,
            hasLoyaltySettings = loyaltySettings != null,
            loyaltyTransactionsCount = loyaltyTxs.size,
            inventoryMovementsCount = invMovements.size,
            totalEligibleRecords = opKeys.size,
            alreadyImportedRecords = alreadyApplied
        )
    }

    suspend fun executeExplicitOwnerImport(
        context: Context,
        targetCloudDb: PosDatabase,
        targetBusinessId: String,
        targetOutletId: String,
        isOwnerOfActiveBusiness: Boolean
    ): Result<LocalToCloudImportResult> = withContext(Dispatchers.IO) {
        if (!isOwnerOfActiveBusiness) {
            return@withContext Result.failure(
                SecurityException("Only the business owner can import local store records into the cloud workspace.")
            )
        }
        val activeScope = PosDatabase.activeScopeKey
        if (!CloudSyncEngine.shouldEnqueueForScope(activeScope)) {
            return@withContext Result.failure(
                IllegalStateException("Active workspace must be an authenticated cloud business workspace before importing local data.")
            )
        }
        if (targetBusinessId.isBlank() || targetOutletId.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Target cloud business and outlet must be selected.")
            )
        }

        try {
            val appCtx = context.applicationContext
            val localDb = PosDatabase.getDatabaseForScope(appCtx, PosDatabase.SCOPE_LOCAL_ONLY)
            val deviceId = CloudDeviceIdentity.getOrCreateDeviceId(appCtx)
            val ctx = ImportExecutionContext(appCtx, localDb, targetCloudDb, deviceId)

            importSettingsAndCatalogue(ctx)
            importRawMaterialsAndCustomers(ctx)
            importProcurementAndExpenses(ctx)
            importSalesAndCustomerPayments(ctx)
            importReturnsAndRefunds(ctx)
            importStaffAndCashAndLoyaltyAndMovements(ctx)

            val totalQueued = ctx.outboxDao.getUnsyncedOutboxCount()
            Result.success(
                LocalToCloudImportResult(
                    targetCloudBusinessId = targetBusinessId,
                    targetCloudOutletId = targetOutletId,
                    totalEligibleRecords = ctx.totalEligible,
                    newlyImportedCount = ctx.newlyImported,
                    skippedAlreadyImportedCount = ctx.skippedAlready,
                    outboxQueuedCount = totalQueued
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun importSettingsAndCatalogue(ctx: ImportExecutionContext) {
        val localSettings = ctx.localDb.settingsDao().getSettings()
        if (localSettings != null) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.SETTINGS, "1")
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
            } else {
                val existingCloudSettings = ctx.targetCloudDb.settingsDao().getSettings()
                val merged = CloudRecordCodec.mergeRemoteStoreSettings(
                    json = CloudRecordCodec.encodeStoreSettings(localSettings),
                    existingLocal = existingCloudSettings
                )
                ctx.targetCloudDb.settingsDao().insertOrUpdate(merged)
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.SETTINGS,
                    newLocalRecordKey = "1",
                    payloadJson = CloudRecordCodec.encodeStoreSettings(merged)
                )
            }
        }

        for (cat in ctx.localDb.categoryDao().getAllCategories()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.CATEGORY, cat.id)
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
            } else {
                ctx.targetCloudDb.categoryDao().insertCategory(cat)
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.CATEGORY,
                    newLocalRecordKey = cat.id,
                    payloadJson = CloudRecordCodec.encodeCategory(cat)
                )
            }
        }

        val existingCloudProducts = ctx.targetCloudDb.productDao().getAllProductsSync()
        for (prod in ctx.localDb.productDao().getAllProductsSync()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.PRODUCT, prod.id.toString())
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
                val matched = existingCloudProducts.firstOrNull {
                    (prod.sku.isNotBlank() && it.sku.equals(prod.sku, ignoreCase = true)) ||
                        it.name.equals(prod.name, ignoreCase = true)
                }
                if (matched != null) {
                    val canon = CloudSyncEngine.resolveOrAllocateCanonicalId(
                        posDatabase = ctx.targetCloudDb,
                        deviceId = ctx.deviceId,
                        entityType = CloudRecordEntityType.PRODUCT,
                        localRecordKey = matched.id.toString()
                    )
                    ctx.productMap[prod.id] = matched.id to canon
                }
            } else {
                val sanitizedImage = CloudRecordCodec.sanitizeCloudImageUrl(prod.imageUrl)
                val newProdId = ctx.targetCloudDb.productDao().insertProduct(
                    prod.copy(id = 0L, imageUrl = sanitizedImage)
                )
                val savedProd = prod.copy(id = newProdId, imageUrl = sanitizedImage)
                val canon = CloudSyncEngine.resolveOrAllocateCanonicalId(
                    posDatabase = ctx.targetCloudDb,
                    deviceId = ctx.deviceId,
                    entityType = CloudRecordEntityType.PRODUCT,
                    localRecordKey = newProdId.toString()
                )
                ctx.productMap[prod.id] = newProdId to canon
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.PRODUCT,
                    newLocalRecordKey = newProdId.toString(),
                    payloadJson = CloudRecordCodec.encodeProduct(savedProd)
                )
            }
        }

        val localModDao = ctx.localDb.productModernizationDao()
        val targetModDao = ctx.targetCloudDb.productModernizationDao()
        val existingCloudVariants = targetModDao.getAllVariants()
        for (v in localModDao.getAllVariants()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.PRODUCT_VARIANT, v.id.toString())
            val mappedProd = ctx.productMap[v.productId]
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
                if (mappedProd != null) {
                    val matchedV = existingCloudVariants.firstOrNull {
                        it.productId == mappedProd.first && it.variantName == v.variantName
                    }
                    if (matchedV != null) {
                        val vCanon = CloudSyncEngine.resolveOrAllocateCanonicalId(
                            posDatabase = ctx.targetCloudDb,
                            deviceId = ctx.deviceId,
                            entityType = CloudRecordEntityType.PRODUCT_VARIANT,
                            localRecordKey = matchedV.id.toString()
                        )
                        ctx.variantMap[v.id] = matchedV.id to vCanon
                    }
                }
            } else if (mappedProd != null) {
                val newVarId = targetModDao.insertVariant(v.copy(id = 0L, productId = mappedProd.first))
                val savedVar = v.copy(id = newVarId, productId = mappedProd.first)
                val vCanon = CloudSyncEngine.resolveOrAllocateCanonicalId(
                    posDatabase = ctx.targetCloudDb,
                    deviceId = ctx.deviceId,
                    entityType = CloudRecordEntityType.PRODUCT_VARIANT,
                    localRecordKey = newVarId.toString()
                )
                ctx.variantMap[v.id] = newVarId to vCanon
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.PRODUCT_VARIANT,
                    newLocalRecordKey = newVarId.toString(),
                    payloadJson = CloudRecordCodec.encodeProductVariant(savedVar, mappedProd.second)
                )
            }
        }

        for (tier in localModDao.getAllWholesaleTiers()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.WHOLESALE_TIER, tier.id.toString())
            val mappedProd = ctx.productMap[tier.productId]
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
            } else if (mappedProd != null) {
                val mappedVar = ctx.variantMap[tier.variantId]
                val newTierId = targetModDao.insertWholesaleTier(
                    tier.copy(id = 0L, productId = mappedProd.first, variantId = mappedVar?.first ?: 0L)
                )
                val savedTier = tier.copy(id = newTierId, productId = mappedProd.first, variantId = mappedVar?.first ?: 0L)
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.WHOLESALE_TIER,
                    newLocalRecordKey = newTierId.toString(),
                    payloadJson = CloudRecordCodec.encodeWholesaleTier(
                        tier = savedTier,
                        productCanonicalId = mappedProd.second,
                        variantCanonicalId = mappedVar?.second
                    )
                )
            }
        }

        for (lot in localModDao.getAllInventoryLots()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.PRODUCT_LOT, lot.id.toString())
            val mappedProd = ctx.productMap[lot.productId]
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
            } else if (mappedProd != null) {
                val mappedVar = ctx.variantMap[lot.variantId]
                val newLotId = targetModDao.insertInventoryLot(
                    lot.copy(id = 0L, productId = mappedProd.first, variantId = mappedVar?.first ?: 0L)
                )
                val savedLot = lot.copy(id = newLotId, productId = mappedProd.first, variantId = mappedVar?.first ?: 0L)
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.PRODUCT_LOT,
                    newLocalRecordKey = newLotId.toString(),
                    payloadJson = CloudRecordCodec.encodeProductLot(
                        lot = savedLot,
                        productCanonicalId = mappedProd.second,
                        variantCanonicalId = mappedVar?.second
                    )
                )
            }
        }

        for (promo in localModDao.getAllPromotions()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.PRODUCT_PROMOTION, promo.id.toString())
            val mappedProd = ctx.productMap[promo.productId]
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
            } else if (mappedProd != null) {
                val newPromoId = targetModDao.insertPromotion(promo.copy(id = 0L, productId = mappedProd.first))
                val savedPromo = promo.copy(id = newPromoId, productId = mappedProd.first)
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.PRODUCT_PROMOTION,
                    newLocalRecordKey = newPromoId.toString(),
                    payloadJson = CloudRecordCodec.encodeProductPromotion(savedPromo, mappedProd.second)
                )
            }
        }
    }

    private suspend fun importRawMaterialsAndCustomers(ctx: ImportExecutionContext) {
        for (rm in ctx.localDb.rawMaterialDao().getAllRawMaterials()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.RAW_MATERIAL, rm.id)
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
            } else {
                ctx.targetCloudDb.rawMaterialDao().insertRawMaterial(rm)
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.RAW_MATERIAL,
                    newLocalRecordKey = rm.id,
                    payloadJson = CloudRecordCodec.encodeRawMaterial(rm)
                )
            }
        }

        for (cust in ctx.localDb.customerDao().getAllCustomers()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.CUSTOMER, cust.id)
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
            } else {
                ctx.targetCloudDb.customerDao().insertCustomer(cust)
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.CUSTOMER,
                    newLocalRecordKey = cust.id,
                    payloadJson = CloudRecordCodec.encodeCustomer(cust)
                )
            }
        }
    }

    private suspend fun importProcurementAndExpenses(ctx: ImportExecutionContext) {
        val localPurchaseDao = ctx.localDb.purchaseDao()
        val targetPurchaseDao = ctx.targetCloudDb.purchaseDao()

        for (vendor in localPurchaseDao.getAllExpenseVendorsSync()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.EXPENSE_VENDOR, vendor.id)
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
            } else {
                targetPurchaseDao.insertExpenseVendor(vendor)
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.EXPENSE_VENDOR,
                    newLocalRecordKey = vendor.id,
                    payloadJson = CloudRecordCodec.encodeExpenseVendor(vendor)
                )
            }
        }

        for (sub in localPurchaseDao.getAllExpenseSubcategoriesSync()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.EXPENSE_SUBCATEGORY, sub.id)
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
            } else {
                targetPurchaseDao.insertExpenseSubcategory(sub)
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.EXPENSE_SUBCATEGORY,
                    newLocalRecordKey = sub.id,
                    payloadJson = CloudRecordCodec.encodeExpenseSubcategory(sub)
                )
            }
        }

        val existingCloudPurchases = targetPurchaseDao.getAllPurchasesSync()
        for (p in localPurchaseDao.getAllPurchasesSync()) {
            ctx.totalEligible++
            val pType = CloudRecordCodec.classifyPurchaseOrExpenseType(p)
            val opKey = importOpKey(pType, p.id.toString())
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
                val matchedP = existingCloudPurchases.firstOrNull { it.purchaseNumber == p.purchaseNumber }
                if (matchedP != null) {
                    val pCanon = CloudSyncEngine.resolveOrAllocateCanonicalId(
                        posDatabase = ctx.targetCloudDb,
                        deviceId = ctx.deviceId,
                        entityType = pType,
                        localRecordKey = matchedP.id.toString()
                    )
                    ctx.purchaseMap[p.id] = matchedP.id to pCanon
                }
            } else {
                val mappedProd = if (p.productId > 0L) ctx.productMap[p.productId] else null
                val sanitizedUri = CloudRecordCodec.sanitizeCloudImageUrl(p.attachmentUri)
                val toInsert = p.copy(
                    id = 0L,
                    productId = mappedProd?.first ?: 0L,
                    attachmentUri = sanitizedUri
                )
                val newPid = targetPurchaseDao.insertPurchase(toInsert)
                val savedP = toInsert.copy(id = newPid)
                val pCanon = CloudSyncEngine.resolveOrAllocateCanonicalId(
                    posDatabase = ctx.targetCloudDb,
                    deviceId = ctx.deviceId,
                    entityType = pType,
                    localRecordKey = newPid.toString()
                )
                ctx.purchaseMap[p.id] = newPid to pCanon
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = pType,
                    newLocalRecordKey = newPid.toString(),
                    payloadJson = CloudRecordCodec.encodePurchaseOrExpense(
                        purchase = savedP,
                        operationId = opKey,
                        productCanonicalId = mappedProd?.second.orEmpty()
                    )
                )
            }
        }

        for (ep in localPurchaseDao.getAllExpensePaymentsSync()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.EXPENSE_PAYMENT, ep.id.toString())
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
            } else {
                val mappedExp = ctx.purchaseMap[ep.expenseId]
                val toInsert = ep.copy(id = 0L, expenseId = mappedExp?.first ?: ep.expenseId)
                val newEpId = targetPurchaseDao.insertExpensePayment(toInsert)
                val savedEp = toInsert.copy(id = newEpId)
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.EXPENSE_PAYMENT,
                    newLocalRecordKey = newEpId.toString(),
                    payloadJson = CloudRecordCodec.encodeExpensePayment(
                        payment = savedEp,
                        expenseCanonicalId = mappedExp?.second.orEmpty(),
                        operationId = opKey
                    )
                )
            }
        }

        for (vc in localPurchaseDao.getAllVendorCreditTransactionsSync()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.VENDOR_CREDIT, vc.id.toString())
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
            } else {
                val mappedInv = vc.referenceInvoiceId?.let { ctx.purchaseMap[it] }
                val toInsert = vc.copy(id = 0L, referenceInvoiceId = mappedInv?.first)
                val newVcId = targetPurchaseDao.insertVendorCreditTransaction(toInsert)
                val savedVc = toInsert.copy(id = newVcId)
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.VENDOR_CREDIT,
                    newLocalRecordKey = newVcId.toString(),
                    payloadJson = CloudRecordCodec.encodeVendorCreditTransaction(
                        tx = savedVc,
                        referenceInvoiceCanonicalId = mappedInv?.second.orEmpty(),
                        operationId = opKey
                    )
                )
            }
        }

        for (note in localPurchaseDao.getAllCreditDebitNotesSync()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.CREDIT_DEBIT_NOTE, note.id.toString())
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
            } else {
                val toInsert = note.copy(id = 0L)
                val newNoteId = targetPurchaseDao.insertCreditDebitNote(toInsert)
                val savedNote = toInsert.copy(id = newNoteId)
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.CREDIT_DEBIT_NOTE,
                    newLocalRecordKey = newNoteId.toString(),
                    payloadJson = CloudRecordCodec.encodeCreditDebitNote(
                        note = savedNote,
                        operationId = opKey
                    )
                )
            }
        }
    }

    private suspend fun importSalesAndCustomerPayments(ctx: ImportExecutionContext) {
        val targetSaleDao = ctx.targetCloudDb.saleDao()
        val existingCloudSales = targetSaleDao.getAllSalesWithItemsSync()
        for (saleWithItems in ctx.localDb.saleDao().getAllSalesWithItemsSync()) {
            ctx.totalEligible++
            val s = saleWithItems.sale
            val opKey = importOpKey(CloudRecordEntityType.SALE, s.id.toString())
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
                val matchedSale = existingCloudSales.firstOrNull { it.sale.receiptNumber == s.receiptNumber }
                if (matchedSale != null) {
                    val sCanon = CloudSyncEngine.resolveOrAllocateCanonicalId(
                        posDatabase = ctx.targetCloudDb,
                        deviceId = ctx.deviceId,
                        entityType = CloudRecordEntityType.SALE,
                        localRecordKey = matchedSale.sale.id.toString()
                    )
                    ctx.saleMap[s.id] = matchedSale.sale.id to sCanon
                    saleWithItems.items.forEachIndexed { idx, oldItem ->
                        val newItem = matchedSale.items.getOrNull(idx)
                        if (newItem != null) {
                            ctx.saleItemMap[oldItem.id] = newItem.id to idx
                        }
                    }
                }
            } else {
                val newSaleId = targetSaleDao.insertSale(s.copy(id = 0L))
                val savedSale = s.copy(id = newSaleId)
                val remappedItems = saleWithItems.items.map { item ->
                    val mappedP = ctx.productMap[item.productId]
                    val mappedV = ctx.variantMap[item.variantId]
                    item.copy(
                        id = 0L,
                        saleId = newSaleId,
                        productId = mappedP?.first ?: item.productId,
                        variantId = mappedV?.first ?: item.variantId
                    )
                }
                targetSaleDao.insertSaleItems(remappedItems)
                val insertedItems = targetSaleDao.getSaleItemsBySaleId(newSaleId)
                saleWithItems.items.forEachIndexed { idx, oldItem ->
                    val newItem = insertedItems.getOrNull(idx)
                    if (newItem != null) {
                        ctx.saleItemMap[oldItem.id] = newItem.id to idx
                    }
                }
                val sCanon = CloudSyncEngine.resolveOrAllocateCanonicalId(
                    posDatabase = ctx.targetCloudDb,
                    deviceId = ctx.deviceId,
                    entityType = CloudRecordEntityType.SALE,
                    localRecordKey = newSaleId.toString()
                )
                ctx.saleMap[s.id] = newSaleId to sCanon
                val prodCanonById = mutableMapOf<Long, String>()
                val varCanonById = mutableMapOf<Long, String>()
                insertedItems.forEach { item ->
                    if (item.productId > 0L) {
                        prodCanonById[item.productId] = CloudSyncEngine.resolveOrAllocateCanonicalId(
                            posDatabase = ctx.targetCloudDb,
                            deviceId = ctx.deviceId,
                            entityType = CloudRecordEntityType.PRODUCT,
                            localRecordKey = item.productId.toString()
                        )
                    }
                    if (item.variantId > 0L) {
                        varCanonById[item.variantId] = CloudSyncEngine.resolveOrAllocateCanonicalId(
                            posDatabase = ctx.targetCloudDb,
                            deviceId = ctx.deviceId,
                            entityType = CloudRecordEntityType.PRODUCT_VARIANT,
                            localRecordKey = item.variantId.toString()
                        )
                    }
                }
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.SALE,
                    newLocalRecordKey = newSaleId.toString(),
                    payloadJson = CloudRecordCodec.encodeSaleWithItems(
                        sale = savedSale,
                        items = insertedItems,
                        operationId = opKey,
                        productCanonicalById = prodCanonById,
                        variantCanonicalById = varCanonById
                    )
                )
            }
        }

        for (cp in ctx.localDb.customerPaymentDao().getAllPayments()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.CUSTOMER_PAYMENT, cp.id.toString())
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
            } else {
                val mappedSale = cp.referenceBillId?.let { ctx.saleMap[it] }
                val toInsert = cp.copy(id = 0L, referenceBillId = mappedSale?.first)
                val newCpId = ctx.targetCloudDb.customerPaymentDao().insertPayment(toInsert)
                val savedCp = toInsert.copy(id = newCpId)
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.CUSTOMER_PAYMENT,
                    newLocalRecordKey = newCpId.toString(),
                    payloadJson = CloudRecordCodec.encodeCustomerPayment(
                        payment = savedCp,
                        referenceBillCanonicalId = mappedSale?.second.orEmpty(),
                        operationId = opKey
                    )
                )
            }
        }
    }

    private suspend fun importReturnsAndRefunds(ctx: ImportExecutionContext) {
        val localReturnsDao = ctx.localDb.returnsRefundsDao()
        val targetReturnsDao = ctx.targetCloudDb.returnsRefundsDao()
        val existingCloudReturns = targetReturnsDao.getAllReturnsWithItemsSync()
        for (retWithItems in localReturnsDao.getAllReturnsWithItemsSync()) {
            ctx.totalEligible++
            val r = retWithItems.salesReturn
            val opKey = importOpKey(CloudRecordEntityType.SALES_RETURN, r.id.toString())
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
                val matchedRet = existingCloudReturns.firstOrNull { it.salesReturn.returnNumber == r.returnNumber }
                if (matchedRet != null) {
                    val rCanon = CloudSyncEngine.resolveOrAllocateCanonicalId(
                        posDatabase = ctx.targetCloudDb,
                        deviceId = ctx.deviceId,
                        entityType = CloudRecordEntityType.SALES_RETURN,
                        localRecordKey = matchedRet.salesReturn.id.toString()
                    )
                    ctx.returnMap[r.id] = matchedRet.salesReturn.id to rCanon
                }
            } else {
                val mappedSale = ctx.saleMap[r.saleId]
                val newSaleId = mappedSale?.first ?: r.saleId
                val toInsertReturn = r.copy(id = 0L, saleId = newSaleId)
                val newRetId = targetReturnsDao.insertReturnHeader(toInsertReturn)
                val savedReturn = toInsertReturn.copy(id = newRetId)
                val saleItemIndexById = mutableMapOf<Long, Int>()
                val prodCanonById = mutableMapOf<Long, String>()
                val remappedRetItems = retWithItems.items.mapIndexed { idx, rItem ->
                    val mappedP = ctx.productMap[rItem.productId]
                    val mappedSItem = ctx.saleItemMap[rItem.saleItemId]
                    val newProdId = mappedP?.first ?: rItem.productId
                    val newSItemId = mappedSItem?.first ?: rItem.saleItemId
                    saleItemIndexById[newSItemId] = mappedSItem?.second ?: idx
                    if (newProdId > 0L) {
                        prodCanonById[newProdId] = mappedP?.second
                            ?: CloudSyncEngine.resolveOrAllocateCanonicalId(
                                posDatabase = ctx.targetCloudDb,
                                deviceId = ctx.deviceId,
                                entityType = CloudRecordEntityType.PRODUCT,
                                localRecordKey = newProdId.toString()
                            )
                    }
                    rItem.copy(
                        id = 0L,
                        returnId = newRetId,
                        saleId = newSaleId,
                        saleItemId = newSItemId,
                        productId = newProdId
                    )
                }
                targetReturnsDao.insertReturnItems(remappedRetItems)
                val rCanon = CloudSyncEngine.resolveOrAllocateCanonicalId(
                    posDatabase = ctx.targetCloudDb,
                    deviceId = ctx.deviceId,
                    entityType = CloudRecordEntityType.SALES_RETURN,
                    localRecordKey = newRetId.toString()
                )
                ctx.returnMap[r.id] = newRetId to rCanon
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.SALES_RETURN,
                    newLocalRecordKey = newRetId.toString(),
                    payloadJson = CloudRecordCodec.encodeSalesReturnWithItems(
                        salesReturn = savedReturn,
                        items = remappedRetItems,
                        saleCanonicalId = mappedSale?.second.orEmpty(),
                        productCanonicalById = prodCanonById,
                        saleItemIndexById = saleItemIndexById
                    )
                )
            }
        }

        for (ref in localReturnsDao.getAllRefundsSync()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.REFUND_RECORD, ref.id.toString())
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
            } else {
                val mappedSale = ctx.saleMap[ref.saleId]
                val mappedRet = ref.returnId?.let { ctx.returnMap[it] }
                val toInsert = ref.copy(
                    id = 0L,
                    saleId = mappedSale?.first ?: ref.saleId,
                    returnId = mappedRet?.first
                )
                val newRefId = targetReturnsDao.insertRefundRecord(toInsert)
                val savedRef = toInsert.copy(id = newRefId)
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.REFUND_RECORD,
                    newLocalRecordKey = newRefId.toString(),
                    payloadJson = CloudRecordCodec.encodeRefundRecord(
                        refund = savedRef,
                        saleCanonicalId = mappedSale?.second.orEmpty(),
                        returnCanonicalId = mappedRet?.second.orEmpty()
                    )
                )
            }
        }
    }

    private suspend fun importStaffAndCashAndLoyaltyAndMovements(ctx: ImportExecutionContext) {
        val localStaffDao = ctx.localDb.staffDao()
        val targetStaffDao = ctx.targetCloudDb.staffDao()
        for (st in localStaffDao.getAllStaff()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.STAFF, st.id)
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
            } else {
                val sanitizedPhoto = CloudRecordCodec.sanitizeCloudImageUrl(st.photoUri)
                val toInsert = st.copy(photoUri = sanitizedPhoto, pinHash = "")
                targetStaffDao.insertStaff(toInsert)
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.STAFF,
                    newLocalRecordKey = st.id,
                    payloadJson = CloudRecordCodec.encodeStaff(toInsert)
                )
            }
        }

        for (att in localStaffDao.getAllAttendanceSync()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.STAFF_ATTENDANCE, att.id.toString())
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
            } else {
                val toInsert = att.copy(id = 0L)
                val newAttId = targetStaffDao.insertAttendance(toInsert)
                val savedAtt = toInsert.copy(id = newAttId)
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.STAFF_ATTENDANCE,
                    newLocalRecordKey = newAttId.toString(),
                    payloadJson = CloudRecordCodec.encodeStaffAttendance(savedAtt)
                )
            }
        }

        for (pay in localStaffDao.getAllPayrollSync()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.STAFF_PAYROLL, pay.id.toString())
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
            } else {
                val mappedExp = pay.expenseId?.let { ctx.purchaseMap[it] }
                val toInsert = pay.copy(id = 0L, expenseId = mappedExp?.first)
                val newPayId = targetStaffDao.insertPayroll(toInsert)
                val savedPay = toInsert.copy(id = newPayId)
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.STAFF_PAYROLL,
                    newLocalRecordKey = newPayId.toString(),
                    payloadJson = CloudRecordCodec.encodeStaffPayroll(
                        payroll = savedPay,
                        expenseCanonicalId = mappedExp?.second.orEmpty(),
                        operationId = opKey
                    )
                )
            }
        }

        val localMasterDao = ctx.localDb.masterUpdateDao()
        val targetMasterDao = ctx.targetCloudDb.masterUpdateDao()
        val existingCloudSessions = targetMasterDao.getAllCashSessionsSync()
        for (cs in localMasterDao.getAllCashSessionsSync()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.CASH_SESSION, cs.id.toString())
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
                val matchedCs = existingCloudSessions.firstOrNull { it.openedAt == cs.openedAt }
                if (matchedCs != null) {
                    val csCanon = CloudSyncEngine.resolveOrAllocateCanonicalId(
                        posDatabase = ctx.targetCloudDb,
                        deviceId = ctx.deviceId,
                        entityType = CloudRecordEntityType.CASH_SESSION,
                        localRecordKey = matchedCs.id.toString()
                    )
                    ctx.sessionMap[cs.id] = matchedCs.id to csCanon
                }
            } else {
                val toInsert = cs.copy(id = 0L)
                val newCsId = targetMasterDao.insertCashSession(toInsert)
                val savedCs = toInsert.copy(id = newCsId)
                val csCanon = CloudSyncEngine.resolveOrAllocateCanonicalId(
                    posDatabase = ctx.targetCloudDb,
                    deviceId = ctx.deviceId,
                    entityType = CloudRecordEntityType.CASH_SESSION,
                    localRecordKey = newCsId.toString()
                )
                ctx.sessionMap[cs.id] = newCsId to csCanon
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.CASH_SESSION,
                    newLocalRecordKey = newCsId.toString(),
                    payloadJson = CloudRecordCodec.encodeCashSession(
                        session = savedCs,
                        originDeviceId = ctx.deviceId
                    )
                )
            }
        }

        for (cm in localMasterDao.getAllCashMovementsSync()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.CASH_MOVEMENT, cm.id.toString())
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
            } else {
                val mappedSess = ctx.sessionMap[cm.sessionId]
                val toInsert = cm.copy(id = 0L, sessionId = mappedSess?.first ?: cm.sessionId)
                val newCmId = targetMasterDao.insertCashMovement(toInsert)
                val savedCm = toInsert.copy(id = newCmId)
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.CASH_MOVEMENT,
                    newLocalRecordKey = newCmId.toString(),
                    payloadJson = CloudRecordCodec.encodeCashMovement(
                        movement = savedCm,
                        sessionCanonicalId = mappedSess?.second.orEmpty(),
                        originDeviceId = ctx.deviceId,
                        operationId = opKey
                    )
                )
            }
        }

        val localLoyaltyDao = ctx.localDb.loyaltyDao()
        val targetLoyaltyDao = ctx.targetCloudDb.loyaltyDao()
        val localLoyaltySettings = localLoyaltyDao.getSettings()
        if (localLoyaltySettings != null) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.LOYALTY_SETTINGS, "1")
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
            } else {
                targetLoyaltyDao.insertSettings(localLoyaltySettings.copy(id = 1))
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.LOYALTY_SETTINGS,
                    newLocalRecordKey = "1",
                    payloadJson = CloudRecordCodec.encodeLoyaltySettings(localLoyaltySettings.copy(id = 1))
                )
            }
        }

        for (ltx in localLoyaltyDao.getAllTransactionsSync()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.LOYALTY_TRANSACTION, ltx.id.toString())
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
            } else {
                val mappedSale = ltx.saleId?.let { ctx.saleMap[it] }
                val toInsert = ltx.copy(id = 0L, saleId = mappedSale?.first)
                val newLtxId = targetLoyaltyDao.insertTransaction(toInsert)
                val savedLtx = toInsert.copy(id = newLtxId)
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.LOYALTY_TRANSACTION,
                    newLocalRecordKey = newLtxId.toString(),
                    payloadJson = CloudRecordCodec.encodeLoyaltyTransaction(
                        tx = savedLtx,
                        saleCanonicalId = mappedSale?.second.orEmpty(),
                        operationId = opKey
                    )
                )
            }
        }

        val targetInvDao = ctx.targetCloudDb.inventoryMovementDao()
        for (mov in ctx.localDb.inventoryMovementDao().getAllMovementsSync()) {
            ctx.totalEligible++
            val opKey = importOpKey(CloudRecordEntityType.INVENTORY_MOVEMENT, mov.id.toString())
            if (ctx.outboxDao.isOperationApplied(opKey)) {
                ctx.skippedAlready++
            } else {
                val isProd = mov.entityType.equals("PRODUCT", ignoreCase = true)
                val mappedProd = if (isProd) mov.entityId.toLongOrNull()?.let { ctx.productMap[it] } else null
                val newEntityId = mappedProd?.first?.toString() ?: mov.entityId
                val targetCanon = if (isProd) {
                    mappedProd?.second ?: ""
                } else {
                    CloudSyncEngine.resolveOrAllocateCanonicalId(
                        posDatabase = ctx.targetCloudDb,
                        deviceId = ctx.deviceId,
                        entityType = CloudRecordEntityType.RAW_MATERIAL,
                        localRecordKey = mov.entityId
                    )
                }
                val toInsert = mov.copy(id = 0L, entityId = newEntityId)
                val newMovId = targetInvDao.insertMovement(toInsert)
                val savedMov = toInsert.copy(id = newMovId)
                ctx.markAndEnqueue(
                    opKey = opKey,
                    entityType = CloudRecordEntityType.INVENTORY_MOVEMENT,
                    newLocalRecordKey = newMovId.toString(),
                    payloadJson = CloudRecordCodec.encodeInventoryMovement(savedMov, targetCanon)
                )
            }
        }
    }
}
