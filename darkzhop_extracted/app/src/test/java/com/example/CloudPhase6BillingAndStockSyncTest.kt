package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.cloud.CloudAppSessionMode
import com.example.data.cloud.CloudBusinessRole
import com.example.data.cloud.CloudOutletRecord
import com.example.data.cloud.CloudRecordCodec
import com.example.data.cloud.CloudRecordEntityType
import com.example.data.cloud.CloudSyncApplicator
import com.example.data.local.PosDatabase
import com.example.data.model.CloudOutboxOperation
import com.example.data.model.ProductEntity
import com.example.data.model.ProductVariantEntity
import com.example.data.model.RawMaterialEntity
import com.example.data.model.SaleEntity
import com.example.data.model.SaleItemEntity
import com.example.data.repository.PosRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CloudPhase6BillingAndStockSyncTest {

    @After
    fun tearDown(): Unit {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        PosDatabase.setActiveWorkspaceScope(context, PosDatabase.SCOPE_LOCAL_ONLY)
        PosDatabase.closeInactiveDatabasesExcept("__none__")
    }

    @Test
    fun saleSnapshotAndLineItems_syncAcrossDevicesIdempotentlyWithZeroEcho(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val scopeB = PosDatabase.resolveWorkspaceScopeKey(
            sessionMode = CloudAppSessionMode.AUTHENTICATED,
            uid = "uid_device_b",
            businessId = "biz_p6_01",
            outletId = "out_p6_01"
        )
        val dbB = PosDatabase.setActiveWorkspaceScope(context, scopeB)

        // Pre-populate unrelated row on Device B so auto-increment IDs differ from Device A
        dbB.productDao().insertProduct(
            ProductEntity(sku = "DUMMY-B", name = "Dummy B", category = "Misc", sellingPrice = 10.0)
        )

        val applicator = CloudSyncApplicator(dbB, localDeviceId = "dev_b")

        val prodA = ProductEntity(
            id = 19L,
            sku = "DOSA-01",
            name = "Masala Dosa",
            category = "South Indian",
            sellingPrice = 140.0,
            taxPercentage = 5.0,
            hasVariants = true,
            stockQuantity = 30
        )
        val varA = ProductVariantEntity(
            id = 55L,
            productId = 19L,
            variantName = "Ghee Roast",
            sellingPrice = 160.0,
            stockQuantity = 12
        )

        val prodCanon = "PROD_devA_19_aabbcc"
        val varCanon = "VAR_devA_55_ddeeff"

        val saleA = SaleEntity(
            id = 88L,
            receiptNumber = "REC-2026-8801",
            timestamp = 1_735_000_123_000L,
            subtotal = 304.76,
            taxRate = 5.0,
            taxAmount = 15.24,
            discountAmount = 0.0,
            totalAmount = 320.0,
            totalCost = 140.0,
            paymentMethod = "QR_UPI",
            amountTendered = 320.0,
            changeGiven = 0.0,
            status = "COMPLETED",
            customerId = "CUST-1",
            customerName = "Ramesh Iyer",
            customerPhone = "+919840012345",
            cashierName = "Cashier Priya",
            invoiceNumber = "INV-2026-8801",
            invoiceDate = 1_735_000_123_000L,
            postingDate = 1_735_000_123_000L,
            financialYear = "2026-2027",
            taxableAmount = 304.76,
            cgstAmount = 7.62,
            sgstAmount = 7.62,
            totalTax = 15.24,
            invoiceClassification = "B2C",
            taxSnapshotVersion = "V1_CENTRAL",
            taxDataCompleteness = "COMPLETE",
            orderType = "Dine-In",
            attendeeName = "Waiter Kumar",
            tableName = "Table 04"
        )
        val itemsA = listOf(
            SaleItemEntity(
                id = 501L,
                saleId = 88L,
                productId = 19L,
                productName = "Masala Dosa",
                category = "South Indian",
                quantity = 2,
                unitPrice = 160.0,
                unitCost = 70.0,
                totalPrice = 320.0,
                recipeSnapshot = """[{"rawMaterialId":"rm_ghee","name":"Cow Ghee","quantity":15.0,"unit":"g"}]""",
                hsnSac = "996331",
                uqc = "NOS",
                gstClassification = "TAXABLE",
                taxRate = 5.0,
                pricingMode = "INCLUSIVE",
                grossValue = 320.0,
                taxableAmount = 304.76,
                cgstAmount = 7.62,
                sgstAmount = 7.62,
                totalTax = 15.24,
                lineTotal = 320.0,
                variantId = 55L,
                variantName = "Ghee Roast",
                pricingRuleApplied = "STANDARD",
                warrantySummarySnapshot = ""
            )
        )

        val saleJson = CloudRecordCodec.encodeSaleWithItems(
            sale = saleA,
            items = itemsA,
            operationId = "SALE_devA_REC_2026_8801",
            productCanonicalById = mapOf(19L to prodCanon),
            variantCanonicalById = mapOf(55L to varCanon)
        )

        fun rec(id: String, type: CloudRecordEntityType, localKey: String, json: String, rev: Long = 1L) = CloudOutletRecord(
            id = id,
            businessId = "biz_p6_01",
            outletId = "out_p6_01",
            ownerUserId = "uid_owner",
            authorizedMemberUids = listOf("uid_owner", "uid_device_b"),
            entityType = type.name,
            localRecordKey = localKey,
            schemaVersion = 1L,
            revision = rev,
            deletedFlag = false,
            updatedByUserId = "uid_owner",
            deviceId = "dev_a",
            payloadJson = json,
            payloadHash = CloudRecordCodec.sha256Hex(json),
            clientUpdatedAtMs = 1_735_000_200_000L
        )

        val batch = listOf(
            rec("SALE_devA_88", CloudRecordEntityType.SALE, "88", saleJson),
            rec(varCanon, CloudRecordEntityType.PRODUCT_VARIANT, "55", CloudRecordCodec.encodeProductVariant(varA, prodCanon)),
            rec(prodCanon, CloudRecordEntityType.PRODUCT, "19", CloudRecordCodec.encodeProduct(prodA))
        )

        val res = applicator.applyRemoteRecords(batch)
        assertEquals(3, res.appliedCount)
        assertEquals(0, dbB.syncOutboxDao().getUnsyncedOutboxCount())

        val syncedSale = dbB.saleDao().getSaleByReceiptNumber("REC-2026-8801")
        assertNotNull(syncedSale)
        assertEquals(320.0, syncedSale!!.sale.totalAmount, 0.001)
        assertEquals("Dine-In", syncedSale.sale.orderType)
        assertEquals("Waiter Kumar", syncedSale.sale.attendeeName)
        assertEquals(7.62, syncedSale.sale.cgstAmount, 0.001)
        assertEquals(1, syncedSale.items.size)

        val mappedProductB = dbB.productDao().getProductBySkuOrBarcode("DOSA-01")!!
        val mappedVariantB = dbB.productModernizationDao().getVariantsForProduct(mappedProductB.id).first()
        assertEquals(mappedProductB.id, syncedSale.items.first().productId)
        assertEquals(mappedVariantB.id, syncedSale.items.first().variantId)
        assertEquals("996331", syncedSale.items.first().hsnSac)

        // Replay must never duplicate sale or items
        val replay = applicator.applyRemoteRecords(batch)
        assertEquals(0, replay.appliedCount)
        assertEquals(1, dbB.saleDao().getAllSalesWithItemsSync().size)

        // Legal post-bill void revision sync updates status cleanly without duplicating
        val voidedSaleJson = CloudRecordCodec.encodeSaleWithItems(
            sale = saleA.copy(status = "VOIDED"),
            items = itemsA,
            operationId = "SALE_devA_REC_2026_8801",
            productCanonicalById = mapOf(19L to prodCanon),
            variantCanonicalById = mapOf(55L to varCanon)
        )
        applicator.applyRemoteRecords(listOf(rec("SALE_devA_88", CloudRecordEntityType.SALE, "88", voidedSaleJson, rev = 2L)))
        assertEquals("VOIDED", dbB.saleDao().getSaleByReceiptNumber("REC-2026-8801")!!.sale.status)
        assertEquals(1, dbB.saleDao().getAllSalesWithItemsSync().size)
    }

    @Test
    fun concurrentStockDeltaMath_preservesWeightedAverageCostAndPendingOfflineDeltas(): Unit = runBlocking {
        // 1. Concurrent delta accumulation via CloudRecordCodec.applyStockDeltaToPayloadJson:
        // Initial stock = 20 units @ ₹100.00
        val initialProduct = ProductEntity(
            id = 5L,
            sku = "BEANS-1KG",
            name = "Roasted Espresso Beans",
            category = "Coffee",
            sellingPrice = 450.0,
            purchasePrice = 100.0,
            averageCostPrice = 100.0,
            stockQuantity = 20
        )
        val j0 = CloudRecordCodec.encodeProduct(initialProduct)

        // Device A sells -3 -> 17 units @ avg ₹100.00
        val j1 = CloudRecordCodec.applyStockDeltaToPayloadJson(
            targetEntityType = CloudRecordEntityType.PRODUCT,
            existingPayloadJson = j0,
            delta = -3.0,
            movementType = "SALE"
        )
        assertEquals(17.0, j1.newStock, 0.001)
        assertEquals(100.0, j1.newAverageCost, 0.001)

        // Device B concurrently sells -5 -> 12 units @ avg ₹100.00
        val j2 = CloudRecordCodec.applyStockDeltaToPayloadJson(
            targetEntityType = CloudRecordEntityType.PRODUCT,
            existingPayloadJson = j1.updatedPayloadJson,
            delta = -5.0,
            movementType = "SALE"
        )
        assertEquals(12.0, j2.newStock, 0.001)

        // Owner receives +8 units @ ₹150.00 -> 20 units @ weighted avg ((12*100 + 8*150)/20 = 120.00)
        val j3 = CloudRecordCodec.applyStockDeltaToPayloadJson(
            targetEntityType = CloudRecordEntityType.PRODUCT,
            existingPayloadJson = j2.updatedPayloadJson,
            delta = 8.0,
            unitCost = 150.0,
            movementType = "PURCHASE"
        )
        assertEquals(20.0, j3.newStock, 0.001)
        assertEquals(120.0, j3.newAverageCost, 0.01)

        // Raw material delta check: 500.0g + 250.0g purchase @ ₹2.0/g when existing cost is ₹1.0/g -> ₹1.3333/g
        val rm = RawMaterialEntity(id = "rm_milk", name = "Milk", currentStock = 500.0, unit = "ml", unitCost = 1.0)
        val rmAfter = CloudRecordCodec.applyStockDeltaToPayloadJson(
            targetEntityType = CloudRecordEntityType.RAW_MATERIAL,
            existingPayloadJson = CloudRecordCodec.encodeRawMaterial(rm),
            delta = 250.0,
            unitCost = 2.0,
            movementType = "PURCHASE"
        )
        assertEquals(750.0, rmAfter.newStock, 0.001)
        assertEquals((500.0 * 1.0 + 250.0 * 2.0) / 750.0, rmAfter.newAverageCost, 0.001)

        // 2. Cashier vs Owner RBAC verification on atomic stock deltas:
        assertTrue(CloudRecordEntityType.canRoleUpdate(CloudBusinessRole.CASHIER, CloudRecordEntityType.PRODUCT, isAtomicStockDelta = true, stockMovementType = "SALE"))
        assertTrue(CloudRecordEntityType.canRoleUpdate(CloudBusinessRole.CASHIER, CloudRecordEntityType.RAW_MATERIAL, isAtomicStockDelta = true, stockMovementType = "RETURN"))
        assertFalse(CloudRecordEntityType.canRoleUpdate(CloudBusinessRole.CASHIER, CloudRecordEntityType.PRODUCT, isAtomicStockDelta = true, stockMovementType = "MANUAL_ADJUSTMENT"))
        assertFalse(CloudRecordEntityType.canRoleUpdate(CloudBusinessRole.CASHIER, CloudRecordEntityType.PRODUCT, isAtomicStockDelta = true, stockMovementType = "PURCHASE"))
        assertFalse(CloudRecordEntityType.canRoleUpdate(CloudBusinessRole.CASHIER, CloudRecordEntityType.PRODUCT, isAtomicStockDelta = false))
        assertFalse(CloudRecordEntityType.canRoleUpdate(CloudBusinessRole.ACCOUNTANT, CloudRecordEntityType.PRODUCT, isAtomicStockDelta = true, stockMovementType = "SALE"))
    }

    @Test
    fun repositoryCheckoutAndRawMaterials_enqueueSaleAndAtomicStockDeltas(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val scope = PosDatabase.resolveWorkspaceScopeKey(
            sessionMode = CloudAppSessionMode.AUTHENTICATED,
            uid = "uid_pos_checkout",
            businessId = "biz_p6_02",
            outletId = "out_p6_02"
        )
        val db = PosDatabase.setActiveWorkspaceScope(context, scope)
        val repo = PosRepository(
            productDao = db.productDao(),
            saleDao = db.saleDao(),
            settingsDao = db.settingsDao(),
            rawMaterialDao = db.rawMaterialDao(),
            inventoryMovementDao = db.inventoryMovementDao(),
            posDatabase = db,
            context = context
        )

        repo.insertRawMaterial(
            RawMaterialEntity(
                id = "rm_sugar",
                name = "Sugar",
                currentStock = 1000.0,
                unit = "g",
                unitCost = 0.05
            )
        )
        val prodId = repo.insertProduct(
            ProductEntity(
                sku = "CHAI-REG",
                name = "Chai",
                category = "Beverages",
                sellingPrice = 20.0,
                purchasePrice = 8.0,
                stockQuantity = 50,
                useRawMaterials = true,
                inventoryStrategy = "MANUAL_AND_RAW",
                rawMaterialsJson = "rm_sugar||Sugar||10.0||g"
            )
        )

        val saleId = repo.processSale(
            sale = SaleEntity(
                receiptNumber = "REC-P6-101",
                subtotal = 40.0,
                taxRate = 0.0,
                taxAmount = 0.0,
                discountAmount = 0.0,
                totalAmount = 40.0,
                totalCost = 16.0,
                paymentMethod = "CASH",
                amountTendered = 50.0,
                changeGiven = 10.0
            ),
            items = listOf(
                SaleItemEntity(
                    saleId = 0L,
                    productId = prodId,
                    productName = "Chai",
                    category = "Beverages",
                    quantity = 2,
                    unitPrice = 20.0,
                    unitCost = 8.0,
                    totalPrice = 40.0
                )
            )
        )
        assertTrue(saleId > 0L)
        assertEquals(48, db.productDao().getProductById(prodId)?.stockQuantity)
        assertEquals(980.0, db.rawMaterialDao().getRawMaterialById("rm_sugar")?.currentStock ?: 0.0, 0.001)

        val outbox = db.syncOutboxDao().getActionableOutboxItems()
        assertTrue(outbox.any { it.entityType == CloudRecordEntityType.SALE.name && it.operationType == CloudOutboxOperation.UPSERT })
        val stockDeltas = outbox.filter { it.operationType == CloudOutboxOperation.STOCK_DELTA }
        assertTrue(stockDeltas.any { it.entityType == CloudRecordEntityType.PRODUCT.name && it.stockDelta == -2.0 && it.stockMovementType == "SALE" })
        assertTrue(stockDeltas.any { it.entityType == CloudRecordEntityType.RAW_MATERIAL.name && it.stockDelta == -20.0 && it.stockMovementType == "SALE" })
        assertTrue(outbox.any { it.entityType == CloudRecordEntityType.INVENTORY_MOVEMENT.name })

        // Verify pending local STOCK_DELTA (-2.0) is preserved if an older remote product snapshot (qty=50) arrives before outbox flushes
        val prodCanon = db.syncOutboxDao().getRevisionByLocalKey(CloudRecordEntityType.PRODUCT.name, prodId.toString())!!.canonicalRecordId
        val staleRemoteProd = ProductEntity(
            id = prodId,
            sku = "CHAI-REG",
            name = "Chai Updated Label",
            category = "Beverages",
            sellingPrice = 20.0,
            purchasePrice = 8.0,
            stockQuantity = 50
        )
        CloudSyncApplicator(db, "dev_other").applyRemoteRecords(
            records = listOf(
                CloudOutletRecord(
                    id = prodCanon,
                    businessId = "biz_p6_02",
                    outletId = "out_p6_02",
                    ownerUserId = "uid_owner",
                    authorizedMemberUids = listOf("uid_owner"),
                    entityType = CloudRecordEntityType.PRODUCT.name,
                    localRecordKey = prodId.toString(),
                    schemaVersion = 1L,
                    revision = 2L,
                    deletedFlag = false,
                    updatedByUserId = "uid_owner",
                    deviceId = "dev_other",
                    payloadJson = CloudRecordCodec.encodeProduct(staleRemoteProd),
                    payloadHash = CloudRecordCodec.sha256Hex(CloudRecordCodec.encodeProduct(staleRemoteProd))
                )
            ),
            skipIfLocalPending = false
        )
        // Expected: 50 remote + (-2) local pending delta = 48!
        assertEquals(48, db.productDao().getProductById(prodId)?.stockQuantity)
    }
}
