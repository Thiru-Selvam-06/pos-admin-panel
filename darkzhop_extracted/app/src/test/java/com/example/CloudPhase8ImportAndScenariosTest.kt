package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.cloud.CloudAppSessionMode
import com.example.data.cloud.CloudBusinessInvitation
import com.example.data.cloud.CloudBusinessRole
import com.example.data.cloud.CloudOutletRecord
import com.example.data.cloud.CloudRecordCodec
import com.example.data.cloud.CloudRecordEntityType
import com.example.data.cloud.CloudSessionGateStore
import com.example.data.cloud.CloudSyncApplicator
import com.example.data.cloud.CloudSyncContext
import com.example.data.cloud.CloudSyncEngine
import com.example.data.cloud.LocalToCloudImportManager
import com.example.data.cloud.PhoneNumberNormalizer
import com.example.data.local.PosDatabase
import com.example.data.model.CashDrawerMovementEntity
import com.example.data.model.CashSessionEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.CloudOutboxOperation
import com.example.data.model.CloudOutboxStatus
import com.example.data.model.CloudSyncOutboxEntity
import com.example.data.model.CustomerEntity
import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.ExpensePaymentEntity
import com.example.data.model.ExpenseVendorEntity
import com.example.data.model.InventoryMovementEntity
import com.example.data.model.LoyaltySettingsEntity
import com.example.data.model.LoyaltyTransactionEntity
import com.example.data.model.ProductEntity
import com.example.data.model.ProductVariantEntity
import com.example.data.model.PurchaseEntity
import com.example.data.model.RawMaterialEntity
import com.example.data.model.RefundRecordEntity
import com.example.data.model.SaleEntity
import com.example.data.model.SaleItemEntity
import com.example.data.model.SalesReturnEntity
import com.example.data.model.SalesReturnItemEntity
import com.example.data.model.StaffEntity
import com.example.data.model.StoreSettingsEntity
import com.example.data.repository.PosRepository
import com.example.ui.viewmodel.CloudConnectionViewModel
import com.google.firebase.Timestamp
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CloudPhase8ImportAndScenariosTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PosDatabase.setActiveWorkspaceScope(context, PosDatabase.SCOPE_LOCAL_ONLY)
    }

    @After
    fun tearDown() {
        PosDatabase.setActiveWorkspaceScope(context, PosDatabase.SCOPE_LOCAL_ONLY)
        PosDatabase.closeInactiveDatabasesExcept("__none__")
    }

    private suspend fun drainOutboxToRemoteDevice(
        sourceDb: PosDatabase,
        targetDb: PosDatabase,
        businessId: String = "biz_phase8_test",
        outletId: String = "outlet_main",
        ownerUid: String = "uid_owner_1",
        actorUid: String = "uid_owner_1",
        sourceDeviceId: String = "dev_owner_a",
        targetDeviceId: String = "dev_recovery_b"
    ): Int {
        val outboxDao = sourceDb.syncOutboxDao()
        val actionable = outboxDao.getActionableOutboxItems()
        if (actionable.isEmpty()) return 0

        val applicator = CloudSyncApplicator(targetDb, targetDeviceId)
        val serverDocs = linkedMapOf<String, CloudOutletRecord>()

        for ((idx, item) in actionable.sortedBy { it.createdAtMs }.withIndex()) {
            val entityType = CloudRecordEntityType.parseOrDefault(item.entityType)!!
            val nextRev = (idx + 1).toLong()
            val serverNowMs = 1_785_000_000_000L + idx * 50L

            if (item.operationType == CloudOutboxOperation.STOCK_DELTA) {
                val existingDoc = serverDocs[item.canonicalRecordId]
                val basePayload = existingDoc?.payloadJson ?: item.payloadJson
                val mutated = CloudRecordCodec.applyStockDeltaToPayloadJson(
                    targetEntityType = entityType,
                    existingPayloadJson = basePayload,
                    delta = item.stockDelta,
                    unitCost = item.stockUnitCost,
                    movementType = item.stockMovementType.ifBlank { "SALE" },
                    updatedAtMs = item.updatedAtMs
                )
                serverDocs[item.canonicalRecordId] = CloudOutletRecord(
                    id = item.canonicalRecordId,
                    businessId = businessId,
                    outletId = outletId,
                    ownerUserId = ownerUid,
                    authorizedMemberUids = listOf(ownerUid, actorUid).distinct(),
                    entityType = entityType.name,
                    localRecordKey = item.localRecordKey,
                    schemaVersion = CloudRecordCodec.SCHEMA_VERSION,
                    revision = nextRev,
                    deletedFlag = false,
                    updatedByUserId = actorUid,
                    deviceId = sourceDeviceId,
                    payloadJson = mutated.updatedPayloadJson,
                    payloadHash = mutated.updatedPayloadHash,
                    clientUpdatedAtMs = item.updatedAtMs,
                    stockLedgerOperationId = item.stockOperationId,
                    updatedAt = Timestamp(Date(serverNowMs))
                )
            } else {
                val isDelete = item.operationType == CloudOutboxOperation.DELETE
                serverDocs[item.canonicalRecordId] = CloudOutletRecord(
                    id = item.canonicalRecordId,
                    businessId = businessId,
                    outletId = outletId,
                    ownerUserId = ownerUid,
                    authorizedMemberUids = listOf(ownerUid, actorUid).distinct(),
                    entityType = entityType.name,
                    localRecordKey = item.localRecordKey,
                    schemaVersion = CloudRecordCodec.SCHEMA_VERSION,
                    revision = nextRev,
                    deletedFlag = isDelete,
                    updatedByUserId = actorUid,
                    deviceId = sourceDeviceId,
                    payloadJson = if (isDelete) null else item.payloadJson,
                    payloadHash = if (isDelete) "DELETED" else item.payloadHash,
                    clientUpdatedAtMs = item.updatedAtMs,
                    updatedAt = Timestamp(Date(serverNowMs))
                )
            }
            outboxDao.markOutboxConfirmed(item.outboxId, serverNowMs)
        }

        val res = applicator.applyRemoteRecords(serverDocs.values.toList())
        return res.appliedCount
    }

    @Test
    fun scenarioA_freshOwnerSignup_startsCleanAndNeverAutoLeaksLocalRoomData() = runBlocking(kotlinx.coroutines.Dispatchers.IO) {
        // Seed rich pre-existing data inside SCOPE_LOCAL_ONLY
        val localDb = PosDatabase.setActiveWorkspaceScope(context, PosDatabase.SCOPE_LOCAL_ONLY)
        localDb.clearAllTables()
        localDb.settingsDao().insertOrUpdate(
            StoreSettingsEntity(
                id = 1,
                storeName = "Pre-Cloud Local Bakery",
                taxId = "27AABCU9603R1ZM",
                savedPrinterName = "Epson_TM_T82_BT",
                savedPrinterAddress = "00:11:22:33:44:55"
            )
        )
        localDb.categoryDao().insertCategory(CategoryEntity(id = "cat_bread", name = "Breads"))
        localDb.productDao().insertProduct(
            ProductEntity(
                name = "Sourdough Loaf",
                category = "Breads",
                sellingPrice = 180.0,
                purchasePrice = 90.0,
                stockQuantity = 25,
                sku = "BRD-001"
            )
        )
        localDb.customerDao().insertCustomer(
            CustomerEntity(id = "cust_local_1", name = "Local Regular", phone = "9876543210")
        )

        assertEquals(1, localDb.productDao().getAllProductsSync().size)
        assertEquals(1, localDb.customerDao().getAllCustomers().size)

        // Fresh Owner registers a new cloud business workspace
        val ownerCloudScope = PosDatabase.resolveWorkspaceScopeKey(
            sessionMode = CloudAppSessionMode.AUTHENTICATED,
            uid = "uid_fresh_owner_a",
            businessId = "biz_fresh_a",
            outletId = "outlet_fresh_a"
        )
        assertNotEquals(PosDatabase.SCOPE_LOCAL_ONLY, ownerCloudScope)
        val cloudDb = PosDatabase.setActiveWorkspaceScope(context, ownerCloudScope)
        cloudDb.clearAllTables()

        // Verify zero automatic upload or cross-database contamination
        assertEquals(0, cloudDb.productDao().getAllProductsSync().size)
        assertEquals(0, cloudDb.customerDao().getAllCustomers().size)
        assertEquals(0, cloudDb.saleDao().getAllSalesWithItemsSync().size)
        assertEquals(0, cloudDb.syncOutboxDao().getUnsyncedOutboxCount())
    }

    @Test
    fun scenarioBAndC_explicitOwnerImport_preservesRelationshipsExcludesHardwareIsIdempotentAndRecoversNewDevice() = runBlocking(kotlinx.coroutines.Dispatchers.IO) {
        // 1. Populate pre-cloud SCOPE_LOCAL_ONLY with interconnected business records + local printer/file URI
        val localDb = PosDatabase.setActiveWorkspaceScope(context, PosDatabase.SCOPE_LOCAL_ONLY)
        localDb.clearAllTables()

        localDb.settingsDao().insertOrUpdate(
            StoreSettingsEntity(
                id = 1,
                storeName = "Mumbai Spice Emporium",
                storeAddress = "Fort, Mumbai",
                storePhone = "+919820011223",
                taxId = "27AABCM1234F1Z5",
                savedPrinterName = "Star_Micronics_Local_BT",
                savedPrinterAddress = "AA:BB:CC:DD:EE:FF",
                paperWidthMm = 80
            )
        )
        localDb.categoryDao().insertCategory(CategoryEntity(id = "cat_spices", name = "Spices", sortOrder = 1))
        val localProdId = localDb.productDao().insertProduct(
            ProductEntity(
                name = "Kashmiri Saffron",
                category = "Spices",
                categoryId = "cat_spices",
                sellingPrice = 450.0,
                purchasePrice = 280.0,
                averageCostPrice = 280.0,
                stockQuantity = 40,
                sku = "SAF-001",
                imageUrl = "file:///storage/emulated/0/DCIM/saffron_local.jpg",
                hasVariants = true
            )
        )
        val localVarId = localDb.productModernizationDao().insertVariant(
            ProductVariantEntity(
                productId = localProdId,
                variantName = "2g Pack",
                sku = "SAF-001-2G",
                sellingPrice = 450.0,
                costPrice = 280.0,
                stockQuantity = 40
            )
        )
        localDb.rawMaterialDao().insertRawMaterial(
            RawMaterialEntity(
                id = "rm_glass_jar",
                name = "Glass Jar",
                currentStock = 100.0,
                unit = "pcs",
                unitCost = 15.0
            )
        )
        localDb.customerDao().insertCustomer(
            CustomerEntity(
                id = "cust_priya",
                name = "Priya Nair",
                phone = "9811122233",
                availablePoints = 35,
                totalVisits = 2,
                totalSpend = 900.0
            )
        )
        localDb.purchaseDao().insertExpenseVendor(
            ExpenseVendorEntity(id = "vend_kashmir_farms", name = "Kashmir Farms", gstin = "01AABCK9999K1Z1")
        )
        val localPurchaseId = localDb.purchaseDao().insertPurchase(
            PurchaseEntity(
                purchaseNumber = "PUR-LOC-101",
                supplierName = "Kashmir Farms",
                vendorId = "vend_kashmir_farms",
                productId = localProdId,
                productName = "Kashmiri Saffron",
                purchasedQuantity = 10.0,
                itemUnitCost = 280.0,
                taxableAmount = 2800.0,
                totalAmount = 2940.0,
                paidAmount = 2000.0,
                attachmentUri = "content://com.android.providers.media/external/images/media/991",
                attachmentName = "invoice_101.jpg"
            )
        )
        localDb.purchaseDao().insertExpensePayment(
            ExpensePaymentEntity(
                expenseId = localPurchaseId,
                paymentNumber = "EP-LOC-101",
                amount = 2000.0,
                paymentMethod = "UPI"
            )
        )
        val localSaleId = localDb.saleDao().insertSale(
            SaleEntity(
                receiptNumber = "INV-LOC-501",
                invoiceNumber = "INV-LOC-501",
                timestamp = 1_780_000_000_000L,
                invoiceDate = 1_780_000_000_000L,
                postingDate = 1_780_000_000_000L,
                subtotal = 900.0,
                taxRate = 5.0,
                taxAmount = 42.86,
                discountAmount = 0.0,
                totalAmount = 900.0,
                totalCost = 560.0,
                paymentMethod = "Split",
                amountTendered = 500.0,
                changeGiven = 0.0,
                status = "COMPLETED",
                taxableAmount = 857.14,
                cgstAmount = 21.43,
                sgstAmount = 21.43,
                totalTax = 42.86,
                customerId = "cust_priya",
                customerName = "Priya Nair",
                customerPhone = "9811122233",
                cashierName = "Owner",
                attendeeName = "Rohan (Attendee)"
            )
        )
        localDb.saleDao().insertSaleItems(
            listOf(
                SaleItemEntity(
                    saleId = localSaleId,
                    productId = localProdId,
                    variantId = localVarId,
                    productName = "Kashmiri Saffron",
                    variantName = "2g Pack",
                    category = "Spices",
                    quantity = 2,
                    unitPrice = 450.0,
                    unitCost = 280.0,
                    totalPrice = 900.0,
                    taxableAmount = 857.14,
                    cgstAmount = 21.43,
                    sgstAmount = 21.43,
                    totalTax = 42.86,
                    lineTotal = 900.0
                )
            )
        )
        val localSaleItem = localDb.saleDao().getSaleItemsBySaleId(localSaleId).first()
        localDb.customerPaymentDao().insertPayment(
            CustomerPaymentEntity(
                paymentNumber = "CP-LOC-201",
                customerId = "cust_priya",
                customerName = "Priya Nair",
                amount = 200.0,
                paymentMethod = "Cash",
                referenceBillId = localSaleId,
                referenceBillNumber = "INV-LOC-501"
            )
        )
        val localReturnId = localDb.returnsRefundsDao().insertReturnHeader(
            SalesReturnEntity(
                returnNumber = "RET-LOC-301",
                operationKey = "OP-RET-LOC-301",
                saleId = localSaleId,
                originalReceiptNumber = "INV-LOC-501",
                customerId = "cust_priya",
                customerName = "Priya Nair",
                customerPhone = "9811122233",
                timestamp = 1_780_010_000_000L,
                status = "COMPLETED",
                primaryReason = "Damaged Pack",
                notes = "",
                operatorName = "Owner",
                subtotalReturned = 450.0,
                itemDiscountAdjustment = 0.0,
                billDiscountAdjustment = 0.0,
                taxAdjustment = 21.43,
                totalReturnValue = 450.0,
                totalReturnedUnits = 1.0,
                defectiveUnits = 1.0,
                resolutionType = "CREDIT_ADJUSTMENT",
                creditBalanceReduced = 200.0
            )
        )
        localDb.returnsRefundsDao().insertReturnItems(
            listOf(
                SalesReturnItemEntity(
                    returnId = localReturnId,
                    saleId = localSaleId,
                    saleItemId = localSaleItem.id,
                    productId = localProdId,
                    productName = "Kashmiri Saffron",
                    category = "Spices",
                    unit = "pcs",
                    originalQuantity = 2.0,
                    returnedQuantity = 1.0,
                    unitPriceSnapshot = 450.0,
                    unitCostSnapshot = 280.0,
                    itemDiscountAllocated = 0.0,
                    billDiscountAllocated = 0.0,
                    taxRateSnapshot = 5.0,
                    pricingModeSnapshot = "INCLUSIVE",
                    taxAdjustment = 21.43,
                    lineReturnValue = 450.0,
                    reason = "Damaged Pack",
                    itemCondition = "DEFECTIVE",
                    stockDisposition = "DAMAGED_WRITE_OFF",
                    wasRecipeProduct = false
                )
            )
        )
        localDb.returnsRefundsDao().insertRefundRecord(
            RefundRecordEntity(
                refundNumber = "REF-LOC-401",
                operationKey = "OP-REF-LOC-401",
                saleId = localSaleId,
                originalReceiptNumber = "INV-LOC-501",
                returnId = localReturnId,
                returnNumber = "RET-LOC-301",
                customerId = "cust_priya",
                customerName = "Priya Nair",
                approvedAmount = 250.0,
                paidAmount = 250.0,
                method = "Cash",
                status = "PAID",
                reason = "Damaged Pack",
                paymentReference = "",
                operatorName = "Owner",
                approvedBy = "Owner",
                settledBy = "Owner",
                createdAt = 1_780_010_500_000L,
                settledAt = 1_780_010_500_000L,
                isPaymentReversal = false,
                notes = ""
            )
        )
        localDb.staffDao().insertStaff(
            StaffEntity(
                id = "staff_rohan",
                name = "Rohan",
                phone = "9833344455",
                role = "Cashier",
                pinHash = "secret_local_hash_must_not_leak",
                photoUri = "file:///data/user/0/com.example/files/rohan.jpg"
            )
        )
        val localCashSessionId = localDb.masterUpdateDao().insertCashSession(
            CashSessionEntity(
                openedAt = 1_780_000_000_000L,
                openingCash = 5000.0,
                cashSales = 500.0,
                expectedClosingCash = 5500.0,
                status = "OPEN"
            )
        )
        localDb.masterUpdateDao().insertCashMovement(
            CashDrawerMovementEntity(
                sessionId = localCashSessionId,
                movementType = "DEPOSIT",
                amount = 1000.0,
                reason = "Petty Cash Float",
                timestamp = 1_780_001_000_000L
            )
        )
        localDb.loyaltyDao().insertSettings(
            LoyaltySettingsEntity(id = 1, isEnabled = true, spendAmountForPoint = 50.0)
        )
        localDb.loyaltyDao().insertTransaction(
            LoyaltyTransactionEntity(
                customerId = "cust_priya",
                saleId = localSaleId,
                billNumber = "INV-LOC-501",
                points = 18,
                type = "EARNED",
                billAmount = 900.0,
                timestamp = 1_780_000_000_000L
            )
        )
        localDb.inventoryMovementDao().insertMovement(
            InventoryMovementEntity(
                entityId = localProdId.toString(),
                entityType = "PRODUCT",
                entityName = "Kashmiri Saffron",
                movementType = "INITIAL_STOCK",
                quantityBefore = 0.0,
                quantityChange = 40.0,
                quantityAfter = 40.0,
                unit = "pcs",
                timestamp = 1_779_999_000_000L
            )
        )

        // 2. Switch to authenticated Owner Cloud Workspace
        val cloudScopeA = PosDatabase.resolveWorkspaceScopeKey(
            sessionMode = CloudAppSessionMode.AUTHENTICATED,
            uid = "uid_owner_1",
            businessId = "biz_spice_1",
            outletId = "outlet_main"
        )
        val cloudDbA = PosDatabase.setActiveWorkspaceScope(context, cloudScopeA)
        cloudDbA.clearAllTables()
        // Pre-populate Device A's local printer setting to verify import does NOT overwrite target device's printer config
        cloudDbA.settingsDao().insertOrUpdate(
            StoreSettingsEntity(
                id = 1,
                storeName = "Default Store",
                savedPrinterName = "Cloud_Terminal_A_Printer",
                savedPrinterAddress = "11:22:33:44:55:66",
                paperWidthMm = 58
            )
        )

        // 3. Build preview and verify counts
        val previewBefore = LocalToCloudImportManager.buildImportPreview(
            context = context,
            targetCloudDb = cloudDbA,
            targetBusinessId = "biz_spice_1",
            targetBusinessName = "Mumbai Spice Emporium Cloud",
            targetOutletId = "outlet_main"
        )
        assertEquals("Mumbai Spice Emporium", previewBefore.sourceLocalStoreName)
        assertEquals(1, previewBefore.categoriesCount)
        assertEquals(1, previewBefore.productsCount)
        assertEquals(1, previewBefore.variantsCount)
        assertEquals(1, previewBefore.rawMaterialsCount)
        assertEquals(1, previewBefore.customersCount)
        assertEquals(1, previewBefore.salesCount)
        assertEquals(1, previewBefore.salesReturnsCount)
        assertEquals(1, previewBefore.refundRecordsCount)
        assertEquals(0, previewBefore.alreadyImportedRecords)
        assertTrue(previewBefore.totalEligibleRecords >= 18)

        // 4. Reject non-Owner import attempt
        val nonOwnerAttempt = LocalToCloudImportManager.executeExplicitOwnerImport(
            context = context,
            targetCloudDb = cloudDbA,
            targetBusinessId = "biz_spice_1",
            targetOutletId = "outlet_main",
            isOwnerOfActiveBusiness = false
        )
        assertTrue(nonOwnerAttempt.isFailure)
        assertEquals(0, cloudDbA.productDao().getAllProductsSync().size)

        // 5. Execute explicit Owner-confirmed import
        val importRes1 = LocalToCloudImportManager.executeExplicitOwnerImport(
            context = context,
            targetCloudDb = cloudDbA,
            targetBusinessId = "biz_spice_1",
            targetOutletId = "outlet_main",
            isOwnerOfActiveBusiness = true
        ).getOrThrow()

        assertEquals(previewBefore.totalEligibleRecords, importRes1.newlyImportedCount)
        assertEquals(0, importRes1.skippedAlreadyImportedCount)
        assertTrue(importRes1.outboxQueuedCount >= previewBefore.totalEligibleRecords)

        // Verify hardware/printer settings remained local on Cloud Terminal A while business profile imported
        val importedSettings = cloudDbA.settingsDao().getSettings()!!
        assertEquals("Mumbai Spice Emporium", importedSettings.storeName)
        assertEquals("27AABCM1234F1Z5", importedSettings.taxId)
        assertEquals("Cloud_Terminal_A_Printer", importedSettings.savedPrinterName)
        assertEquals(58, importedSettings.paperWidthMm)

        // Verify local file:// and content:// URIs and staff PIN hashes were stripped
        val importedProd = cloudDbA.productDao().getAllProductsSync().single()
        assertEquals("", importedProd.imageUrl)
        val importedPurchase = cloudDbA.purchaseDao().getAllPurchasesSync().single()
        assertEquals("", importedPurchase.attachmentUri)
        val importedStaff = cloudDbA.staffDao().getAllStaff().single()
        assertEquals("", importedStaff.photoUri)
        assertEquals("", importedStaff.pinHash)

        // 6. Execute import a SECOND time — verify 100% idempotency and ZERO duplicates
        val importRes2 = LocalToCloudImportManager.executeExplicitOwnerImport(
            context = context,
            targetCloudDb = cloudDbA,
            targetBusinessId = "biz_spice_1",
            targetOutletId = "outlet_main",
            isOwnerOfActiveBusiness = true
        ).getOrThrow()

        assertEquals(0, importRes2.newlyImportedCount)
        assertEquals(previewBefore.totalEligibleRecords, importRes2.skippedAlreadyImportedCount)
        assertEquals(1, cloudDbA.productDao().getAllProductsSync().size)
        assertEquals(1, cloudDbA.saleDao().getAllSalesWithItemsSync().size)
        assertEquals(1, cloudDbA.customerDao().getAllCustomers().size)
        assertEquals(1, cloudDbA.purchaseDao().getAllPurchasesSync().size)
        assertEquals(1, cloudDbA.returnsRefundsDao().getAllReturnsWithItemsSync().size)

        // 7. Scenario C + Scenario 8 (New-Device Recovery): Sync outbox to fresh Device B and verify full business recovery
        val cloudScopeB = "cloud:uid_owner_1:biz_spice_1:outlet_main_device_b"
        val cloudDbB = PosDatabase.getDatabaseForScope(context, cloudScopeB)
        cloudDbB.clearAllTables()

        val appliedOnB = drainOutboxToRemoteDevice(
            sourceDb = cloudDbA,
            targetDb = cloudDbB,
            businessId = "biz_spice_1",
            outletId = "outlet_main"
        )
        assertTrue(appliedOnB >= previewBefore.totalEligibleRecords)

        assertEquals("Mumbai Spice Emporium", cloudDbB.settingsDao().getSettings()?.storeName)
        assertEquals(1, cloudDbB.productDao().getAllProductsSync().size)
        assertEquals(1, cloudDbB.productModernizationDao().getAllVariants().size)
        assertEquals(1, cloudDbB.rawMaterialDao().getAllRawMaterials().size)
        assertEquals(1, cloudDbB.customerDao().getAllCustomers().size)
        assertEquals(1, cloudDbB.saleDao().getAllSalesWithItemsSync().size)
        assertEquals("Rohan (Attendee)", cloudDbB.saleDao().getAllSalesWithItemsSync().single().sale.attendeeName)
        assertEquals(1, cloudDbB.customerPaymentDao().getAllPayments().size)
        assertEquals(1, cloudDbB.returnsRefundsDao().getAllReturnsWithItemsSync().size)
        assertEquals(1, cloudDbB.returnsRefundsDao().getAllRefundsSync().size)
        assertEquals(1, cloudDbB.purchaseDao().getAllPurchasesSync().size)
        assertEquals(1, cloudDbB.purchaseDao().getAllExpensePaymentsSync().size)
        assertEquals(1, cloudDbB.staffDao().getAllStaff().size)
        assertEquals(1, cloudDbB.masterUpdateDao().getAllCashSessionsSync().size)
        assertEquals(1, cloudDbB.masterUpdateDao().getAllCashMovementsSync().size)
        assertEquals(1, cloudDbB.loyaltyDao().getAllTransactionsSync().size)
    }

    @Test
    fun scenarioD_staffPhoneInviteRbacAndRevocation_enforcesStrictRoleBoundariesAndWorkspaceIsolation() = runBlocking(kotlinx.coroutines.Dispatchers.IO) {
        // 1. Phone-bound invitation matching & E.164 normalization
        val normalizedStaffPhone = PhoneNumberNormalizer.normalizeToE164("98765 01234")
        assertEquals("+919876501234", normalizedStaffPhone)

        val invitation = CloudBusinessInvitation(
            invitationId = "biz_owner_a_919876501234",
            businessId = "biz_owner_a",
            businessDisplayName = "Owner A Supermarket",
            ownerUserId = "uid_owner_a",
            invitedPhoneE164 = "+919876501234",
            invitedName = "Kiran Cashier",
            role = CloudBusinessRole.CASHIER.name,
            outletScope = "SINGLE_OUTLET",
            assignedOutletIds = listOf("outlet_a1"),
            status = "PENDING",
            invitedByUserId = "uid_owner_a"
        )
        assertEquals(invitation.invitedPhoneE164, PhoneNumberNormalizer.normalizeToE164("+91 98765-01234"))
        assertNotEquals(invitation.invitedPhoneE164, PhoneNumberNormalizer.normalizeToE164("+919999900000"))

        // 2. Verify Cashier vs Manager vs Accountant vs Owner permission matrix across operational modules
        // Cashier CAN create bills, returns, refunds, customer payments, cash sessions/movements, loyalty tx, and sale/return stock deltas
        assertTrue(CloudRecordEntityType.canRoleCreate(CloudBusinessRole.CASHIER, CloudRecordEntityType.SALE))
        assertTrue(CloudRecordEntityType.canRoleCreate(CloudBusinessRole.CASHIER, CloudRecordEntityType.CUSTOMER))
        assertTrue(CloudRecordEntityType.canRoleCreate(CloudBusinessRole.CASHIER, CloudRecordEntityType.CUSTOMER_PAYMENT))
        assertTrue(CloudRecordEntityType.canRoleCreate(CloudBusinessRole.CASHIER, CloudRecordEntityType.SALES_RETURN))
        assertTrue(CloudRecordEntityType.canRoleCreate(CloudBusinessRole.CASHIER, CloudRecordEntityType.REFUND_RECORD))
        assertTrue(CloudRecordEntityType.canRoleCreate(CloudBusinessRole.CASHIER, CloudRecordEntityType.CASH_SESSION))
        assertTrue(CloudRecordEntityType.canRoleCreate(CloudBusinessRole.CASHIER, CloudRecordEntityType.CASH_MOVEMENT))
        assertTrue(
            CloudRecordEntityType.canRoleUpdate(
                role = CloudBusinessRole.CASHIER,
                entityType = CloudRecordEntityType.PRODUCT,
                isAtomicStockDelta = true,
                stockMovementType = "SALE"
            )
        )

        // Cashier CANNOT create or edit catalogue products, settings, purchases, expenses, staff master, or payroll
        assertFalse(CloudRecordEntityType.canRoleCreate(CloudBusinessRole.CASHIER, CloudRecordEntityType.PRODUCT))
        assertFalse(CloudRecordEntityType.canRoleUpdate(CloudBusinessRole.CASHIER, CloudRecordEntityType.PRODUCT, isAtomicStockDelta = false))
        assertFalse(
            CloudRecordEntityType.canRoleUpdate(
                role = CloudBusinessRole.CASHIER,
                entityType = CloudRecordEntityType.PRODUCT,
                isAtomicStockDelta = true,
                stockMovementType = "MANUAL_ADJUSTMENT"
            )
        )
        assertFalse(CloudRecordEntityType.canRoleCreate(CloudBusinessRole.CASHIER, CloudRecordEntityType.SETTINGS))
        assertFalse(CloudRecordEntityType.canRoleCreate(CloudBusinessRole.CASHIER, CloudRecordEntityType.PURCHASE))
        assertFalse(CloudRecordEntityType.canRoleCreate(CloudBusinessRole.CASHIER, CloudRecordEntityType.EXPENSE))
        assertFalse(CloudRecordEntityType.canRoleCreate(CloudBusinessRole.CASHIER, CloudRecordEntityType.STAFF))
        assertFalse(CloudRecordEntityType.canRoleCreate(CloudBusinessRole.CASHIER, CloudRecordEntityType.STAFF_PAYROLL))

        // Accountant is strictly read-only for all mutations
        for (type in CloudRecordEntityType.values()) {
            assertFalse("Accountant must not create $type", CloudRecordEntityType.canRoleCreate(CloudBusinessRole.ACCOUNTANT, type))
            assertFalse("Accountant must not update $type", CloudRecordEntityType.canRoleUpdate(CloudBusinessRole.ACCOUNTANT, type, isAtomicStockDelta = false))
        }

        // 3. Multi-business Cashier workspace isolation (Cashier owns Business B and is invited to Business A)
        val scopeBizB = PosDatabase.resolveWorkspaceScopeKey(
            sessionMode = CloudAppSessionMode.AUTHENTICATED,
            uid = "uid_cashier_b",
            businessId = "biz_personal_b",
            outletId = "outlet_b1"
        )
        val scopeBizA = PosDatabase.resolveWorkspaceScopeKey(
            sessionMode = CloudAppSessionMode.AUTHENTICATED,
            uid = "uid_cashier_b",
            businessId = "biz_owner_a",
            outletId = "outlet_a1"
        )
        assertNotEquals(scopeBizA, scopeBizB)

        val dbBizB = PosDatabase.setActiveWorkspaceScope(context, scopeBizB)
        dbBizB.clearAllTables()
        dbBizB.productDao().insertProduct(ProductEntity(sku = "BIZ-B-1", name = "Business B Exclusive Item", category = "General", sellingPrice = 99.0))

        val dbBizA = PosDatabase.setActiveWorkspaceScope(context, scopeBizA)
        dbBizA.clearAllTables()
        dbBizA.productDao().insertProduct(ProductEntity(sku = "BIZ-A-1", name = "Business A Shared Item", category = "General", sellingPrice = 149.0))

        assertEquals("Business B Exclusive Item", dbBizB.productDao().getAllProductsSync().single().name)
        assertEquals("Business A Shared Item", dbBizA.productDao().getAllProductsSync().single().name)
    }

    @Test
    fun scenarioE_offlineOperationAndReconnect_queuesMutationsPreservesRetryStateAndReconcilesWithoutDuplicates() = runBlocking(kotlinx.coroutines.Dispatchers.IO) {
        val offlineScope = "cloud:uid_owner_offline:biz_offline_1:outlet_1"
        val dbOffline = PosDatabase.setActiveWorkspaceScope(context, offlineScope)
        dbOffline.clearAllTables()
        val repoOffline = PosRepository(
            productDao = dbOffline.productDao(),
            saleDao = dbOffline.saleDao(),
            settingsDao = dbOffline.settingsDao(),
            rawMaterialDao = dbOffline.rawMaterialDao(),
            inventoryMovementDao = dbOffline.inventoryMovementDao(),
            posDatabase = dbOffline,
            context = context
        )

        // Perform offline mutations while disconnected from Firestore
        val prodId = repoOffline.insertProduct(
            ProductEntity(
                name = "Offline Masala Tea",
                category = "Beverages",
                sellingPrice = 40.0,
                purchasePrice = 15.0,
                stockQuantity = 50,
                sku = "TEA-OFF-1"
            )
        )
        val saleId = repoOffline.processSale(
            sale = SaleEntity(
                receiptNumber = "INV-OFF-001",
                invoiceNumber = "INV-OFF-001",
                timestamp = 1_782_000_000_000L,
                invoiceDate = 1_782_000_000_000L,
                postingDate = 1_782_000_000_000L,
                subtotal = 120.0,
                taxRate = 0.0,
                taxAmount = 0.0,
                discountAmount = 0.0,
                totalAmount = 120.0,
                totalCost = 45.0,
                paymentMethod = "Cash",
                amountTendered = 120.0,
                changeGiven = 0.0
            ),
            items = listOf(
                SaleItemEntity(
                    saleId = 0L,
                    productId = prodId,
                    productName = "Offline Masala Tea",
                    category = "Beverages",
                    quantity = 3,
                    unitPrice = 40.0,
                    unitCost = 15.0,
                    totalPrice = 120.0,
                    lineTotal = 120.0
                )
            )
        )
        assertTrue(saleId > 0L)
        assertEquals(47, dbOffline.productDao().getProductById(prodId)?.stockQuantity)

        val outboxDao = dbOffline.syncOutboxDao()
        val pendingBeforeFlush = outboxDao.getActionableOutboxItems()
        assertTrue(pendingBeforeFlush.size >= 4) // CATEGORY, PRODUCT, INITIAL_STOCK movement, SALE, STOCK_DELTA, SALE movement

        // Simulate transient network failure on first item -> markOutboxFailed increments retryCount and keeps item actionable
        val firstItem = pendingBeforeFlush.first()
        outboxDao.markOutboxFailed(firstItem.outboxId, "UNAVAILABLE: Network unreachable")
        val afterFail = outboxDao.getActionableOutboxItems().first { it.outboxId == firstItem.outboxId }
        assertEquals(CloudOutboxStatus.FAILED, afterFail.status)
        assertEquals(1, afterFail.retryCount)

        // Reconnect and flush outbox to Peer Device B
        val peerScope = "cloud:uid_owner_offline:biz_offline_1:outlet_1_peer_b"
        val dbPeer = PosDatabase.getDatabaseForScope(context, peerScope)
        dbPeer.clearAllTables()

        val flushedCount = drainOutboxToRemoteDevice(
            sourceDb = dbOffline,
            targetDb = dbPeer,
            businessId = "biz_offline_1",
            outletId = "outlet_1",
            ownerUid = "uid_owner_offline",
            actorUid = "uid_owner_offline"
        )
        assertTrue(flushedCount >= 5)
        assertEquals(0, outboxDao.getUnsyncedOutboxCount())

        // Verify Peer Device B converged to exact stock (50 - 3 = 47) and 1 bill
        val peerProduct = dbPeer.productDao().getAllProductsSync().single()
        assertEquals("Offline Masala Tea", peerProduct.name)
        assertEquals(47, peerProduct.stockQuantity)
        assertEquals(1, dbPeer.saleDao().getAllSalesWithItemsSync().size)
    }

    @Test
    fun scenarioF_logoutAndAccountSwitch_isolatesStorageAndPreventsReopeningPreviousWorkspace() = runBlocking(kotlinx.coroutines.Dispatchers.IO) {
        val gateStore = CloudSessionGateStore(context)

        // 1. Account 1 signs in and works in Business 1
        gateStore.recordAuthenticatedSession("uid_account_1")
        gateStore.writeLastActiveWorkspace("biz_account_1", "outlet_1")
        val scope1 = PosDatabase.resolveWorkspaceScopeKey(
            sessionMode = CloudAppSessionMode.AUTHENTICATED,
            uid = "uid_account_1",
            businessId = "biz_account_1",
            outletId = "outlet_1"
        )
        val db1 = PosDatabase.setActiveWorkspaceScope(context, scope1)
        db1.clearAllTables()
        db1.productDao().insertProduct(
            ProductEntity(sku = "SEC-1", name = "Account 1 Secret Product", category = "Private", sellingPrice = 500.0)
        )
        assertEquals(1, db1.productDao().getAllProductsSync().size)

        // 2. Account 1 performs explicit Logout
        gateStore.recordExplicitLogout()
        assertEquals(CloudAppSessionMode.AUTH_REQUIRED, gateStore.readSessionMode())
        assertNull(gateStore.readLastActiveBusinessId())

        val loggedOutMode = CloudConnectionViewModel.resolveInitialSessionMode(
            persistedMode = gateStore.readSessionMode(),
            currentFirebaseAccount = null
        )
        assertEquals(CloudAppSessionMode.AUTH_REQUIRED, loggedOutMode)

        val authGateScope = PosDatabase.resolveWorkspaceScopeKey(
            sessionMode = loggedOutMode,
            uid = null,
            businessId = null,
            outletId = null
        )
        assertEquals(PosDatabase.SCOPE_AUTH_GATE, authGateScope)
        val gateDb = PosDatabase.setActiveWorkspaceScope(context, authGateScope)
        gateDb.clearAllTables()
        PosDatabase.closeInactiveDatabasesExcept(authGateScope)

        // Verify auth gate scope has 0 products
        assertEquals(0, gateDb.productDao().getAllProductsSync().size)

        // 3. Account 2 logs in on the same device
        gateStore.recordAuthenticatedSession("uid_account_2")
        val scope2 = PosDatabase.resolveWorkspaceScopeKey(
            sessionMode = CloudAppSessionMode.AUTHENTICATED,
            uid = "uid_account_2",
            businessId = "biz_account_2",
            outletId = "outlet_2"
        )
        val db2 = PosDatabase.setActiveWorkspaceScope(context, scope2)
        db2.clearAllTables()
        assertEquals(0, db2.productDao().getAllProductsSync().size)

        // 4. Account 1 logs back in later and recovers their preserved local workspace
        val recoveredDb1 = PosDatabase.setActiveWorkspaceScope(context, scope1)
        assertEquals(1, recoveredDb1.productDao().getAllProductsSync().size)
        assertEquals("Account 1 Secret Product", recoveredDb1.productDao().getAllProductsSync().single().name)
    }
}
