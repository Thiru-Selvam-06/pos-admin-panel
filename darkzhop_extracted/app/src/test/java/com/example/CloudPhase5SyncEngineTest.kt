package com.example

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.cloud.CloudAppSessionMode
import com.example.data.cloud.CloudOutletRecord
import com.example.data.cloud.CloudRecordCodec
import com.example.data.cloud.CloudRecordEntityType
import com.example.data.cloud.CloudSyncApplicator
import com.example.data.local.PosDatabase
import com.example.data.model.CategoryEntity
import com.example.data.model.CustomerEntity
import com.example.data.model.ProductEntity
import com.example.data.model.ProductInventoryLotEntity
import com.example.data.model.ProductPromotionEntity
import com.example.data.model.ProductVariantEntity
import com.example.data.model.StoreSettingsEntity
import com.example.data.model.WholesalePriceTierEntity
import com.example.data.repository.PosRepository
import kotlinx.coroutines.flow.first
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
class CloudPhase5SyncEngineTest {

    @After
    fun tearDown() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        PosDatabase.setActiveWorkspaceScope(context, PosDatabase.SCOPE_LOCAL_ONLY)
        PosDatabase.closeInactiveDatabasesExcept("__none__")
    }

    @Test
    fun migration20To21_createsSyncTablesNonDestructively(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbName = "migration_20_21_test_${System.currentTimeMillis()}.db"

        // Create a version-20 SQLite file using FrameworkSQLiteOpenHelperFactory
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(20) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS products (
                                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                sku TEXT NOT NULL, barcode TEXT NOT NULL DEFAULT '',
                                name TEXT NOT NULL, category TEXT NOT NULL,
                                sellingPrice REAL NOT NULL, purchasePrice REAL NOT NULL DEFAULT 0.0,
                                taxPercentage REAL NOT NULL DEFAULT 0.0, stockQuantity INTEGER NOT NULL DEFAULT 0,
                                minimumStock INTEGER NOT NULL DEFAULT 5, unit TEXT NOT NULL DEFAULT 'pcs',
                                isActive INTEGER NOT NULL DEFAULT 1, colorHex TEXT NOT NULL DEFAULT '#2563EB',
                                iconName TEXT NOT NULL DEFAULT 'category', description TEXT NOT NULL DEFAULT '',
                                brand TEXT NOT NULL DEFAULT '', hsnCode TEXT NOT NULL DEFAULT '',
                                expiryDate TEXT NOT NULL DEFAULT '', batchNo TEXT NOT NULL DEFAULT '',
                                isPriceInclusiveTax INTEGER NOT NULL DEFAULT 1, imageUrl TEXT NOT NULL DEFAULT '',
                                isFavorite INTEGER NOT NULL DEFAULT 0, isArchived INTEGER NOT NULL DEFAULT 0,
                                useRawMaterials INTEGER NOT NULL DEFAULT 0, rawMaterialsJson TEXT NOT NULL DEFAULT '',
                                inventoryStrategy TEXT NOT NULL DEFAULT 'MANUAL', createdAt INTEGER NOT NULL DEFAULT 0,
                                averageCostPrice REAL NOT NULL DEFAULT 0.0,
                                categoryId TEXT NOT NULL DEFAULT '', subcategoryId TEXT NOT NULL DEFAULT '',
                                subcategoryName TEXT NOT NULL DEFAULT '', productCode TEXT NOT NULL DEFAULT '',
                                mrp REAL NOT NULL DEFAULT 0.0, unitValue REAL NOT NULL DEFAULT 1.0,
                                maxStock INTEGER NOT NULL DEFAULT 0, trackInventory INTEGER NOT NULL DEFAULT 1,
                                allowOutOfStockSale INTEGER NOT NULL DEFAULT 0, hasVariants INTEGER NOT NULL DEFAULT 0,
                                wholesaleEnabled INTEGER NOT NULL DEFAULT 0, expiryTrackingEnabled INTEGER NOT NULL DEFAULT 0,
                                shelfLifeValue INTEGER NOT NULL DEFAULT 0, shelfLifeUnit TEXT NOT NULL DEFAULT 'MONTHS',
                                hasWarranty INTEGER NOT NULL DEFAULT 0, warrantyPeriod INTEGER NOT NULL DEFAULT 0,
                                warrantyUnit TEXT NOT NULL DEFAULT 'MONTHS', warrantyTerms TEXT NOT NULL DEFAULT ''
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            "INSERT INTO products (sku, name, category, sellingPrice, stockQuantity) VALUES ('SKU-V20', 'Legacy Coffee', 'Beverages', 120.0, 15)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        val rawV20Db = helper.writableDatabase
        PosDatabase.MIGRATION_20_21.migrate(rawV20Db)

        // Verify sync tables exist & seeded v20 row survived untouched
        rawV20Db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='cloud_sync_outbox'").use { cursor ->
            assertTrue(cursor.moveToFirst())
        }
        rawV20Db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='cloud_record_revisions'").use { cursor ->
            assertTrue(cursor.moveToFirst())
        }
        rawV20Db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='cloud_sync_checkpoint_state'").use { cursor ->
            assertTrue(cursor.moveToFirst())
        }
        rawV20Db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='cloud_applied_operations'").use { cursor ->
            assertTrue(cursor.moveToFirst())
        }
        rawV20Db.query("SELECT name, stockQuantity FROM products WHERE sku='SKU-V20'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Legacy Coffee", cursor.getString(0))
            assertEquals(15, cursor.getInt(1))
        }
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun settingsMergeAndProductCodec_preserveDeviceLocalFieldsAndStripImages() {
        val localSettings = StoreSettingsEntity(
            id = 1,
            storeName = "Local Name",
            languageCode = "ta",
            receiptLanguageCode = "ta",
            onboardingCompleted = true,
            tutorialSeen = true,
            enableSoundHaptics = false,
            savedPrinterName = "Epson BT-80",
            savedPrinterAddress = "AA:BB:CC:11:22:33",
            savedPrinterType = "BLUETOOTH",
            paperWidthMm = 80,
            autoPrintOnCheckout = false,
            autoKickCashDrawer = true,
            hasAutoCutter = true
        )
        val remoteSettings = StoreSettingsEntity(
            id = 1,
            storeName = "Cloud Master Store",
            taxId = "33AABCU9603R1ZM",
            currencySymbol = "₹",
            enablePromotionsOffers = true,
            languageCode = "hi",
            savedPrinterName = "Remote Printer Should Not Overwrite",
            paperWidthMm = 58
        )
        val encodedSettings = CloudRecordCodec.encodeStoreSettings(remoteSettings)
        assertFalse(encodedSettings.contains("savedPrinterName"))
        assertFalse(encodedSettings.contains("languageCode"))

        val merged = CloudRecordCodec.mergeRemoteStoreSettings(encodedSettings, localSettings)
        assertEquals("Cloud Master Store", merged.storeName)
        assertEquals("33AABCU9603R1ZM", merged.taxId)
        assertEquals("ta", merged.languageCode)
        assertEquals("Epson BT-80", merged.savedPrinterName)
        assertEquals("AA:BB:CC:11:22:33", merged.savedPrinterAddress)
        assertEquals(80, merged.paperWidthMm)
        assertTrue(merged.autoKickCashDrawer)
        assertFalse(merged.enableSoundHaptics)

        // Product image guards: never leak base64 data URIs or local file URIs
        val localProdWithBase64 = ProductEntity(
            id = 5,
            sku = "SKU-IMG",
            name = "Filter Coffee",
            category = "Beverages",
            sellingPrice = 45.0,
            imageUrl = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUg=="
        )
        val encodedProd = CloudRecordCodec.encodeProduct(localProdWithBase64)
        assertFalse(encodedProd.contains("data:image/"))
        assertEquals("", CloudRecordCodec.sanitizeCloudImageUrl("content://media/external/images/12"))
        assertEquals("", CloudRecordCodec.sanitizeCloudImageUrl("file:///data/user/0/photo.jpg"))
        assertEquals("https://cdn.example.com/coffee.png", CloudRecordCodec.sanitizeCloudImageUrl("https://cdn.example.com/coffee.png"))

        // Existing local photo preserved if remote imageUrl is blank
        val decodedOnSameDevice = CloudRecordCodec.decodeProduct(
            json = encodedProd,
            targetLocalId = 5L,
            existingLocalProduct = localProdWithBase64
        )
        assertEquals(localProdWithBase64.imageUrl, decodedOnSameDevice.imageUrl)
    }

    @Test
    fun repositoryOutboxEnqueue_coalescesCloudMutationsAndSkipsLocalOnlyMode(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()

        // 1. LOCAL_ONLY mode must never enqueue into cloud_sync_outbox
        val localDb = PosDatabase.setActiveWorkspaceScope(context, PosDatabase.SCOPE_LOCAL_ONLY)
        val localRepo = PosRepository(
            productDao = localDb.productDao(),
            saleDao = localDb.saleDao(),
            settingsDao = localDb.settingsDao(),
            rawMaterialDao = localDb.rawMaterialDao(),
            inventoryMovementDao = localDb.inventoryMovementDao(),
            posDatabase = localDb,
            context = context
        )
        localRepo.insertCustomer(CustomerEntity(id = "CUST-LOCAL-1", name = "Local Only Walkin"))
        assertEquals(0, localDb.syncOutboxDao().getUnsyncedOutboxCount())

        // 2. Cloud workspace mode enqueues & coalesces repeated pending edits cleanly
        val cloudScope = PosDatabase.resolveWorkspaceScopeKey(
            sessionMode = CloudAppSessionMode.AUTHENTICATED,
            uid = "uid_sync_test",
            businessId = "biz_sync_01",
            outletId = "out_sync_01"
        )
        val cloudDb = PosDatabase.setActiveWorkspaceScope(context, cloudScope)
        val cloudRepo = PosRepository(
            productDao = cloudDb.productDao(),
            saleDao = cloudDb.saleDao(),
            settingsDao = cloudDb.settingsDao(),
            rawMaterialDao = cloudDb.rawMaterialDao(),
            inventoryMovementDao = cloudDb.inventoryMovementDao(),
            posDatabase = cloudDb,
            context = context
        )
        cloudRepo.updateSettings(StoreSettingsEntity(id = 1, storeName = "Draft Name 1"))
        cloudRepo.updateSettings(StoreSettingsEntity(id = 1, storeName = "Draft Name 2"))

        val outboxItems = cloudDb.syncOutboxDao().getActionableOutboxItems()
        assertEquals(1, outboxItems.size)
        assertEquals("SETTINGS", outboxItems.first().entityType)
        assertEquals("SETTINGS_1", outboxItems.first().canonicalRecordId)
        assertTrue(outboxItems.first().payloadJson.contains("Draft Name 2"))

        // Save product with variant, wholesale tier, lot, and promotion
        val saveRes = cloudRepo.saveProductWithExtensions(
            product = ProductEntity(
                sku = "MASALA-CHAI",
                name = "Masala Chai",
                category = "Beverages",
                sellingPrice = 30.0,
                stockQuantity = 0,
                hasVariants = true,
                wholesaleEnabled = true,
                expiryTrackingEnabled = true,
                batchNo = "B-101",
                expiryDate = "2027-05-01"
            ),
            variants = listOf(
                ProductVariantEntity(productId = 0L, variantName = "Large 250ml", sellingPrice = 45.0, stockQuantity = 25)
            ),
            wholesaleTiers = listOf(
                WholesalePriceTierEntity(productId = 0L, tierName = "Bulk 10+", minQuantity = 10, pricePerUnit = 25.0)
            ),
            promotions = listOf(
                ProductPromotionEntity(productId = 0L, promotionType = "DISCOUNT", offerName = "Morning 10% Off", discountValue = 10.0)
            )
        )
        assertTrue(saveRes.isSuccess)
        val allOutbox = cloudDb.syncOutboxDao().getActionableOutboxItems()
        assertTrue(allOutbox.any { it.entityType == CloudRecordEntityType.CATEGORY.name })
        assertTrue(allOutbox.any { it.entityType == CloudRecordEntityType.PRODUCT.name })
        assertTrue(allOutbox.any { it.entityType == CloudRecordEntityType.PRODUCT_VARIANT.name })
        assertTrue(allOutbox.any { it.entityType == CloudRecordEntityType.WHOLESALE_TIER.name })
        assertTrue(allOutbox.any { it.entityType == CloudRecordEntityType.PRODUCT_PROMOTION.name })
    }

    @Test
    fun applicator_resolvesCrossDeviceParentIds_andNeverEchoesIntoOutbox(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val scopeB = PosDatabase.resolveWorkspaceScopeKey(
            sessionMode = CloudAppSessionMode.AUTHENTICATED,
            uid = "uid_device_b",
            businessId = "biz_sync_02",
            outletId = "out_sync_02"
        )
        val dbB = PosDatabase.setActiveWorkspaceScope(context, scopeB)
        // Seed pre-existing product so Device B allocates product.id = 2 for the synced product
        // (simulating different auto-increment IDs between Device A localId=42 and Device B localId=2)
        dbB.productDao().insertProduct(
            ProductEntity(sku = "EXISTING-B", name = "Existing Device B Item", category = "Misc", sellingPrice = 10.0)
        )

        val applicator = CloudSyncApplicator(posDatabase = dbB, localDeviceId = "pos_device_b")

        val remoteCat = CategoryEntity(id = "cat_bakery", name = "Bakery", sortOrder = 1)
        val remoteProd = ProductEntity(
            id = 42L,
            sku = "BREAD-42",
            name = "Sourdough Loaf",
            category = "Bakery",
            categoryId = "cat_bakery",
            sellingPrice = 180.0,
            hasVariants = true,
            wholesaleEnabled = true
        )
        val remoteVar = ProductVariantEntity(
            id = 77L,
            productId = 42L,
            variantName = "Sliced 500g",
            sellingPrice = 190.0,
            stockQuantity = 12
        )
        val remoteTier = WholesalePriceTierEntity(
            id = 88L,
            productId = 42L,
            variantId = 77L,
            tierName = "Cafe Rate",
            minQuantity = 5,
            pricePerUnit = 165.0
        )
        val remoteLot = ProductInventoryLotEntity(
            id = 99L,
            productId = 42L,
            variantId = 77L,
            batchNo = "LOT-42",
            expiryDate = "2027-01-15",
            quantityRemaining = 12,
            unitCost = 110.0
        )
        val remotePromo = ProductPromotionEntity(
            id = 101L,
            productId = 42L,
            promotionType = "VOUCHER",
            offerName = "Fresh Bread 20",
            voucherCode = "BREAD20",
            discountType = "FLAT",
            discountValue = 20.0
        )
        val remoteCustomer = CustomerEntity(id = "CUST-A-1", name = "Meera Krishnan", phone = "+919876500001")

        val prodCanonical = "PROD_devA_42_abcdef"
        val varCanonical = "VAR_devA_77_123456"

        fun makeRecord(canonicalId: String, type: CloudRecordEntityType, localKey: String, json: String): CloudOutletRecord {
            return CloudOutletRecord(
                id = canonicalId,
                businessId = "biz_sync_02",
                outletId = "out_sync_02",
                ownerUserId = "uid_owner",
                authorizedMemberUids = listOf("uid_owner", "uid_device_b"),
                entityType = type.name,
                localRecordKey = localKey,
                schemaVersion = 1L,
                revision = 1L,
                deletedFlag = false,
                updatedByUserId = "uid_owner",
                deviceId = "pos_device_a",
                payloadJson = json,
                payloadHash = CloudRecordCodec.sha256Hex(json),
                clientUpdatedAtMs = 1_700_000_000_000L
            )
        }

        // Deliberately deliver children BEFORE parent in input list to test topological sorting!
        val incomingBatch = listOf(
            makeRecord("WTIER_devA_88", CloudRecordEntityType.WHOLESALE_TIER, "88", CloudRecordCodec.encodeWholesaleTier(remoteTier, prodCanonical, varCanonical)),
            makeRecord("LOT_devA_99", CloudRecordEntityType.PRODUCT_LOT, "99", CloudRecordCodec.encodeProductLot(remoteLot, prodCanonical, varCanonical)),
            makeRecord("PROMO_devA_101", CloudRecordEntityType.PRODUCT_PROMOTION, "101", CloudRecordCodec.encodeProductPromotion(remotePromo, prodCanonical)),
            makeRecord(varCanonical, CloudRecordEntityType.PRODUCT_VARIANT, "77", CloudRecordCodec.encodeProductVariant(remoteVar, prodCanonical)),
            makeRecord(prodCanonical, CloudRecordEntityType.PRODUCT, "42", CloudRecordCodec.encodeProduct(remoteProd)),
            makeRecord("CAT_cat_bakery", CloudRecordEntityType.CATEGORY, "cat_bakery", CloudRecordCodec.encodeCategory(remoteCat)),
            makeRecord("CUST_CUST-A-1", CloudRecordEntityType.CUSTOMER, "CUST-A-1", CloudRecordCodec.encodeCustomer(remoteCustomer))
        )

        val applyResult = applicator.applyRemoteRecords(incomingBatch)
        assertEquals(7, applyResult.appliedCount)
        assertEquals(0, applyResult.skippedCount)

        // Anti-echo guarantee: outbox MUST remain completely empty after applying remote batch!
        assertEquals(0, dbB.syncOutboxDao().getUnsyncedOutboxCount())

        // Verify Device B mapped child entities cleanly to Device B's newly allocated local Product & Variant IDs!
        val syncedProduct = dbB.productDao().getProductBySkuOrBarcode("BREAD-42")
        assertNotNull(syncedProduct)
        assertEquals(2L, syncedProduct!!.id)

        val syncedVariants = dbB.productModernizationDao().getVariantsForProduct(syncedProduct.id)
        assertEquals(1, syncedVariants.size)
        assertEquals("Sliced 500g", syncedVariants.first().variantName)

        val syncedTiers = dbB.productModernizationDao().getWholesaleTiersForProduct(syncedProduct.id)
        assertEquals(1, syncedTiers.size)
        assertEquals(syncedVariants.first().id, syncedTiers.first().variantId)
        assertEquals(165.0, syncedTiers.first().pricePerUnit, 0.001)

        val syncedLots = dbB.productModernizationDao().getLotsForProduct(syncedProduct.id)
        assertEquals(1, syncedLots.size)
        assertEquals("LOT-42", syncedLots.first().batchNo)

        val syncedPromos = dbB.productModernizationDao().getPromotionsForProduct(syncedProduct.id)
        assertEquals(1, syncedPromos.size)
        assertEquals("BREAD20", syncedPromos.first().voucherCode)

        val syncedCustomer = dbB.customerDao().getCustomerById("CUST-A-1")
        assertEquals("Meera Krishnan", syncedCustomer?.name)

        // Verify idempotency: re-applying identical batch skips all 7 records without duplicate rows
        val secondApply = applicator.applyRemoteRecords(incomingBatch)
        assertEquals(0, secondApply.appliedCount)
        assertEquals(7, secondApply.skippedCount)
        assertEquals(1, dbB.productModernizationDao().getVariantsForProduct(syncedProduct.id).size)
    }
}
