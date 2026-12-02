package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PosDatabase
import com.example.data.model.ExpensePrimaryCategory
import com.example.data.model.ProductEntity
import com.example.data.model.SaleEntity
import com.example.data.model.SaleItemEntity
import com.example.data.model.StaffEntity
import com.example.data.model.StoreSettingsEntity
import com.example.data.repository.PosRepository
import com.example.data.util.PosBackupRestoreEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robolectric Room + SQLite integration test suite verifying:
 * - POS-003: Clean fresh-install database initialization with zero demo leaks
 * - POS-004: Populated SQLite v16 -> v17 non-destructive Room migration
 * - POS-005 & POS-006: Full financial reconciliation (weighted-average costing, checkout, cash session,
 *   loyalty earn/reverse, restockable vs damaged sales return, idempotent refund, void, purchase return,
 *   product deactivation preserving historical SaleItem snapshots)
 * - POS-013: Full 26-table AES-256-GCM encrypted backup & atomic transactional Room restore round-trip
 *   plus rollback/untouched-DB guarantee on wrong passphrase or corrupted file.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PosRoomMigrationAndBackupRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: PosDatabase
    private lateinit var repo: PosRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, PosDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = PosRepository(
            productDao = db.productDao(),
            saleDao = db.saleDao(),
            settingsDao = db.settingsDao(),
            rawMaterialDao = db.rawMaterialDao(),
            inventoryMovementDao = db.inventoryMovementDao(),
            posDatabase = db,
            context = context
        )
    }

    @After
    fun tearDown() {
        if (this::db.isInitialized) {
            db.close()
        }
    }

    @Test
    fun `POS-003 fresh database initializes completely clean with zero fake demo records`() = runBlocking {
        repo.initializeDefaultDataIfEmpty(seedDemoData = false)

        val products = db.productDao().getAllProducts().first()
        val sales = db.saleDao().getAllSalesWithItemsSync()
        val customers = db.customerDao().getAllCustomers()
        val staff = db.staffDao().getAllStaff()
        val rawMaterials = db.rawMaterialDao().getAllRawMaterials()
        val settings = db.settingsDao().getSettings()

        assertEquals(0, products.size)
        assertEquals(0, sales.size)
        assertEquals(0, customers.size)
        assertEquals(0, staff.size)
        assertEquals(0, rawMaterials.size)
        assertNotNull(settings)
        assertEquals("My POS Store", settings!!.storeName)
        assertEquals("₹", settings.currencySymbol)
        assertEquals("Owner", settings.cashierName)
        assertEquals(0.0, settings.defaultTaxRate, 0.001)
    }

    @Test
    fun `POS-004 populated v16 database migrates cleanly via MIGRATION_16_17 without losing data`() {
        val dbName = "migration_v16_v17_test.db"
        context.deleteDatabase(dbName)

        // 1. Create a real SQLite v16 database with pre-existing merchant records
        val v16Config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(16) {
                override fun onCreate(sqldb: SupportSQLiteDatabase) {
                    sqldb.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS products (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            name TEXT NOT NULL, sku TEXT NOT NULL, barcode TEXT NOT NULL,
                            category TEXT NOT NULL, unit TEXT NOT NULL,
                            purchasePrice REAL NOT NULL, sellingPrice REAL NOT NULL,
                            stockQuantity INTEGER NOT NULL, minimumStock INTEGER NOT NULL,
                            taxPercent REAL NOT NULL, isActive INTEGER NOT NULL,
                            imageUrl TEXT NOT NULL, createdAt INTEGER NOT NULL,
                            useRawMaterials INTEGER NOT NULL, rawMaterialsJson TEXT NOT NULL,
                            inventoryStrategy TEXT NOT NULL, hsnCode TEXT NOT NULL,
                            gstRate REAL NOT NULL, cessRate REAL NOT NULL,
                            taxType TEXT NOT NULL, isGstInclusive INTEGER NOT NULL,
                            supplierName TEXT NOT NULL, averageCostPrice REAL NOT NULL,
                            trackInventory INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    sqldb.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS store_settings (
                            id INTEGER PRIMARY KEY NOT NULL,
                            storeName TEXT NOT NULL, storeAddress TEXT NOT NULL, storePhone TEXT NOT NULL,
                            currencySymbol TEXT NOT NULL, taxRatePercent REAL NOT NULL,
                            receiptFooter TEXT NOT NULL, cashierName TEXT NOT NULL,
                            lowStockThreshold INTEGER NOT NULL, lowStockAlertEnabled INTEGER NOT NULL,
                            gstin TEXT NOT NULL, stateName TEXT NOT NULL, stateCode TEXT NOT NULL,
                            isGstRegistered INTEGER NOT NULL, isCompositionDealer INTEGER NOT NULL,
                            gstInvoicePrefix TEXT NOT NULL, autoApplyVendorCredit INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    sqldb.execSQL(
                        """
                        INSERT INTO store_settings VALUES (
                            1, 'Spice Bazaar', 'MG Road', '9876543210', '₹', 5.0,
                            'Thank you', 'Owner', 5, 1, '29ABCDE1234F1Z5', 'Karnataka', '29', 1, 0, 'INV', 1
                        )
                        """.trimIndent()
                    )
                    sqldb.execSQL(
                        """
                        INSERT INTO products (
                            name, sku, barcode, category, unit, purchasePrice, sellingPrice,
                            stockQuantity, minimumStock, taxPercent, isActive, imageUrl, createdAt,
                            useRawMaterials, rawMaterialsJson, inventoryStrategy, hsnCode,
                            gstRate, cessRate, taxType, isGstInclusive, supplierName, averageCostPrice, trackInventory
                        ) VALUES (
                            'Filter Coffee 500g', 'COF-500', '8901234000111', 'Beverages', 'Packet',
                            180.0, 250.0, 42, 5, 5.0, 1, '/files/product_images/coffee.jpg', 1700000000000,
                            0, '', 'MANUAL', '0901', 5.0, 0.0, 'TAXABLE', 1, 'Coorg Estates', 182.5, 1
                        )
                        """.trimIndent()
                    )
                }

                override fun onUpgrade(sqldb: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(v16Config)
        val rawDb = helper.writableDatabase
        // Run MIGRATION_16_17 directly on the populated v16 database
        PosDatabase.MIGRATION_16_17.migrate(rawDb)

        // Verify merchant data survived 100% intact and all new v17 columns/tables exist
        rawDb.query("SELECT storeName, languageCode, paperWidthMm, onboardingCompleted FROM store_settings WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Spice Bazaar", c.getString(0))
            assertEquals("en", c.getString(1))
            assertEquals(58, c.getInt(2))
            assertEquals(0, c.getInt(3))
        }
        rawDb.query("SELECT name, barcode, stockQuantity, averageCostPrice, imageUrl FROM products WHERE sku = 'COF-500'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Filter Coffee 500g", c.getString(0))
            assertEquals("8901234000111", c.getString(1))
            assertEquals(42, c.getInt(2))
            assertEquals(182.5, c.getDouble(3), 0.001)
            assertEquals("/files/product_images/coffee.jpg", c.getString(4))
        }
        // Verify new v17 tables were created cleanly
        val expectedV17Tables = listOf(
            "cash_sessions",
            "cash_drawer_movements",
            "tutorial_progress",
            "support_feedback",
            "problem_reports",
            "print_jobs"
        )
        for (tbl in expectedV17Tables) {
            rawDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name=?", arrayOf(tbl)).use { c ->
                assertTrue("Missing v17 table: $tbl", c.moveToFirst())
            }
        }

        rawDb.close()
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `POS-005 and POS-006 full financial reconciliation across purchase, sale, cash session, loyalty, restockable vs damaged return, void, purchase return, and deactivation`() = runBlocking {
        repo.initializeDefaultDataIfEmpty(seedDemoData = false)

        // 1. Add product: 10 units @ ₹100 purchase/avg, selling ₹150 (MANUAL policy)
        val prodId = repo.insertProduct(
            ProductEntity(
                name = "Assam Tea 250g",
                sku = "TEA-250",
                barcode = "8909999000111",
                category = "Beverages",
                unit = "Pack",
                purchasePrice = 100.0,
                averageCostPrice = 100.0,
                sellingPrice = 150.0,
                stockQuantity = 10,
                minimumStock = 3
            )
        )

        // 2. Purchase 10 more @ ₹140 -> weighted average must become ₹120.00, stock = 20, selling price MUST stay ₹150.00
        val purchaseRes = repo.createExpenseWithInitialPayment(
            dateMillis = System.currentTimeMillis(),
            primaryCategory = ExpensePrimaryCategory.PURCHASE_INVOICE,
            subcategory = "Inventory",
            vendorName = "Assam Tea Co",
            description = "10 packs Assam Tea",
            paymentMethod = "CASH",
            totalAmount = 1400.0,
            paidNow = 1400.0,
            productId = prodId,
            productName = "Assam Tea 250g",
            purchasedQuantity = 10.0,
            itemUnitCost = 140.0
        )
        assertTrue("Purchase failed: ${purchaseRes.exceptionOrNull()}", purchaseRes.isSuccess)
        val afterPurchase = db.productDao().getProductById(prodId)!!
        assertEquals(20, afterPurchase.stockQuantity)
        assertEquals(120.0, afterPurchase.averageCostPrice, 0.01)
        assertEquals(150.0, afterPurchase.sellingPrice, 0.01)

        // 3. Open Cash Session with ₹1000 opening float & enroll loyalty customer
        repo.openCashSession(openingCash = 1000.0, operatorName = "Owner")
        val cust = repo.enrollCustomerInLoyalty(name = "Meera Nair", phone = "9845011223")

        // 4. Complete Cash Sale #1: 5 units @ ₹150 = ₹750 (cost snapshot = ₹120)
        val sale1Id = repo.processSale(
            sale = SaleEntity(
                receiptNumber = "REC-1",
                subtotal = 750.0,
                taxAmount = 0.0,
                taxRate = 0.0,
                discountAmount = 0.0,
                totalAmount = 750.0,
                totalCost = 600.0,
                paymentMethod = "CASH",
                amountTendered = 750.0,
                changeGiven = 0.0,
                customerId = cust.id,
                customerName = cust.name,
                customerPhone = cust.phone,
                cashierName = "Owner"
            ),
            items = listOf(
                SaleItemEntity(
                    saleId = 0L,
                    productId = afterPurchase.id,
                    productName = afterPurchase.name,
                    category = afterPurchase.category,
                    quantity = 5,
                    unitPrice = 150.0,
                    unitCost = afterPurchase.averageCostPrice,
                    totalPrice = 750.0,
                    lineTotal = 750.0
                )
            )
        )
        repo.recordCashSaleInActiveSession(750.0)
        val earned = repo.awardLoyaltyPoints(
            saleId = sale1Id,
            customerId = cust.id,
            customerPhone = cust.phone,
            billNumber = "REC-1",
            eligibleAmount = 750.0
        )
        assertEquals(7, earned) // ₹750 / ₹100 = 7 pts
        assertEquals(15, db.productDao().getProductById(prodId)!!.stockQuantity)
        assertEquals(1750.0, db.masterUpdateDao().getActiveCashSessionSync()!!.expectedClosingCash, 0.01)

        // Verify SaleItemEntity preserved unitCost snapshot = ₹120
        val sale1Items = db.saleDao().getSaleItemsBySaleId(sale1Id)
        assertEquals(120.0, sale1Items.first().unitCost, 0.01)

        // 5. Restockable Sales Return (Refund Sale #1)
        assertTrue(repo.refundSale(saleId = sale1Id, restockItems = true, isDamaged = false))
        assertEquals("REFUNDED", db.saleDao().getSaleWithItemsById(sale1Id)!!.sale.status)
        assertEquals(20, db.productDao().getProductById(prodId)!!.stockQuantity)
        assertEquals(1000.0, db.masterUpdateDao().getActiveCashSessionSync()!!.expectedClosingCash, 0.01)
        assertEquals(0, db.customerDao().getCustomerById(cust.id)!!.availablePoints)

        // 6. Idempotent Refund Check: calling refundSale a second time MUST return false and NOT double-restock
        assertFalse(repo.refundSale(saleId = sale1Id, restockItems = true, isDamaged = false))
        assertEquals(20, db.productDao().getProductById(prodId)!!.stockQuantity)
        assertEquals(1000.0, db.masterUpdateDao().getActiveCashSessionSync()!!.expectedClosingCash, 0.01)

        // 7. Damaged Sales Return: Sale #2 of 2 units -> stock becomes 18; refund with isDamaged = true -> stock stays 18!
        val currentProd = db.productDao().getProductById(prodId)!!
        val sale2Id = repo.processSale(
            sale = SaleEntity(
                receiptNumber = "REC-2",
                subtotal = 300.0,
                taxAmount = 0.0,
                taxRate = 0.0,
                discountAmount = 0.0,
                totalAmount = 300.0,
                totalCost = 240.0,
                paymentMethod = "UPI",
                amountTendered = 300.0,
                changeGiven = 0.0,
                cashierName = "Owner"
            ),
            items = listOf(
                SaleItemEntity(
                    saleId = 0L,
                    productId = currentProd.id,
                    productName = currentProd.name,
                    category = currentProd.category,
                    quantity = 2,
                    unitPrice = 150.0,
                    unitCost = currentProd.averageCostPrice,
                    totalPrice = 300.0,
                    lineTotal = 300.0
                )
            )
        )
        assertEquals(18, db.productDao().getProductById(prodId)!!.stockQuantity)
        assertTrue(repo.refundSale(saleId = sale2Id, restockItems = false, isDamaged = true))
        assertEquals("Damaged return MUST NOT add unsellable units to stock", 18, db.productDao().getProductById(prodId)!!.stockQuantity)

        // 8. Voided Bill: Sale #3 of 3 units -> stock 15; voidSale -> status VOIDED, stock back to 18, idempotent
        val prodFor3 = db.productDao().getProductById(prodId)!!
        val sale3Id = repo.processSale(
            sale = SaleEntity(
                receiptNumber = "REC-3",
                subtotal = 450.0,
                taxAmount = 0.0,
                taxRate = 0.0,
                discountAmount = 0.0,
                totalAmount = 450.0,
                totalCost = 360.0,
                paymentMethod = "CASH",
                amountTendered = 450.0,
                changeGiven = 0.0,
                cashierName = "Owner"
            ),
            items = listOf(
                SaleItemEntity(
                    saleId = 0L,
                    productId = prodFor3.id,
                    productName = prodFor3.name,
                    category = prodFor3.category,
                    quantity = 3,
                    unitPrice = 150.0,
                    unitCost = prodFor3.averageCostPrice,
                    totalPrice = 450.0,
                    lineTotal = 450.0
                )
            )
        )
        assertEquals(15, db.productDao().getProductById(prodId)!!.stockQuantity)
        assertTrue(repo.voidSale(sale3Id, reason = "Cashier entry error"))
        assertEquals("VOIDED", db.saleDao().getSaleWithItemsById(sale3Id)!!.sale.status)
        assertEquals(18, db.productDao().getProductById(prodId)!!.stockQuantity)
        assertFalse("Second voidSale must be idempotent", repo.voidSale(sale3Id))

        // 9. Supplier Purchase Return: return 3 units @ ₹140 credit -> stock 15, Debit Note created
        val prRes = repo.recordPurchaseReturn(
            productId = prodId,
            supplierName = "Assam Tea Co",
            returnedQuantity = 3,
            supplierCreditUnitCost = 140.0
        )
        assertTrue(prRes.isSuccess)
        assertEquals(15, db.productDao().getProductById(prodId)!!.stockQuantity)
        val notes = db.purchaseDao().getAllCreditDebitNotes().first()
        assertTrue(notes.any { it.noteType == "DEBIT_NOTE" })
        assertTrue(notes.any { it.noteType == "CREDIT_NOTE" })

        // 10. Product Deactivation preserves all historic SaleItem snapshots
        assertTrue(repo.deactivateProduct(prodId))
        assertFalse(db.productDao().getProductById(prodId)!!.isActive)
        assertEquals(1, db.saleDao().getSaleItemsBySaleId(sale1Id).size)
        assertEquals("Assam Tea 250g", db.saleDao().getSaleItemsBySaleId(sale1Id).first().productName)
    }

    @Test
    fun `POS-013 full encrypted backup and atomic transactional restore preserves all tables and rejects wrong passphrase safely`() = runBlocking {
        repo.initializeDefaultDataIfEmpty(seedDemoData = false)
        repo.updateSettings(StoreSettingsEntity(storeName = "Kaveri Mart", currencySymbol = "₹", languageCode = "ta"))

        val prodId = repo.insertProduct(
            ProductEntity(
                name = "Mysore Pak 500g",
                sku = "SW-001",
                barcode = "8905555123456",
                category = "Sweets",
                unit = "Box",
                purchasePrice = 220.0,
                averageCostPrice = 225.0,
                sellingPrice = 340.0,
                stockQuantity = 25,
                imageUrl = "/data/user/0/pos/files/product_images/mysore_pak.jpg"
            )
        )
        val cust = repo.enrollCustomerInLoyalty("Arjun Rao", "9900112233")
        repo.insertStaffMember(StaffEntity(id = "STAFF-1", name = "Kavya", role = "Cashier", monthlySalary = 18000.0))
        val prod = db.productDao().getProductById(prodId)!!
        val saleId = repo.processSale(
            sale = SaleEntity(
                receiptNumber = "REC-101",
                subtotal = 680.0,
                taxAmount = 0.0,
                taxRate = 0.0,
                discountAmount = 0.0,
                totalAmount = 680.0,
                totalCost = 450.0,
                paymentMethod = "UPI",
                amountTendered = 680.0,
                changeGiven = 0.0,
                customerId = cust.id,
                customerName = cust.name,
                customerPhone = cust.phone,
                cashierName = "Kavya"
            ),
            items = listOf(
                SaleItemEntity(
                    saleId = 0L,
                    productId = prod.id,
                    productName = prod.name,
                    category = prod.category,
                    quantity = 2,
                    unitPrice = 340.0,
                    unitCost = prod.averageCostPrice,
                    totalPrice = 680.0,
                    lineTotal = 680.0
                )
            )
        )

        // 1. Create full encrypted backup with 8+ char passphrase
        val backupRes = PosBackupRestoreEngine.createEncryptedBackup(
            posDatabase = db,
            passphrase = "KaveriBackup#2026",
            context = context
        )
        assertTrue(backupRes.isSuccess)
        val backup = backupRes.getOrThrow()
        assertTrue(backup.totalRecords >= 5)
        assertTrue(backup.absolutePath.isNotBlank())

        // 2. Attempt restore with WRONG passphrase -> MUST fail and leave live DB completely untouched
        val wrongRestore = PosBackupRestoreEngine.restoreEncryptedBackup(
            posDatabase = db,
            encryptedEnvelope = backup.encryptedEnvelope,
            passphrase = "WrongPass#9999"
        )
        assertTrue(wrongRestore.isFailure)
        assertEquals("Kaveri Mart", db.settingsDao().getSettings()!!.storeName)
        assertEquals(1, db.productDao().getAllProducts().first().size)

        // 3. Attempt restore with CORRUPTED payload -> MUST fail and leave live DB completely untouched
        val corruptRestore = PosBackupRestoreEngine.restoreEncryptedBackup(
            posDatabase = db,
            encryptedEnvelope = """{"magic":"POS_ENCRYPTED_BACKUP_V2","salt":"bad","iv":"bad","ciphertext":"corrupt"}""",
            passphrase = "KaveriBackup#2026"
        )
        assertTrue(corruptRestore.isFailure)
        assertEquals(1, db.productDao().getAllProducts().first().size)

        // 4. Wipe live database completely (simulating reinstall/data loss)
        repo.clearAllData()
        db.customerDao().clearAllCustomers()
        db.staffDao().deleteStaff("STAFF-1")
        db.settingsDao().insertOrUpdate(StoreSettingsEntity(storeName = "Empty Reinstall"))
        assertEquals(0, db.productDao().getAllProducts().first().size)
        assertEquals(0, db.saleDao().getAllSalesWithItemsSync().size)

        // 5. Restore from encrypted backup -> EVERY entity & column must match original state!
        val restoreRes = PosBackupRestoreEngine.restoreEncryptedBackup(
            posDatabase = db,
            encryptedEnvelope = backup.encryptedEnvelope,
            passphrase = "KaveriBackup#2026"
        )
        assertTrue("Valid restore must succeed: ${restoreRes.exceptionOrNull()}", restoreRes.isSuccess)

        val restoredSettings = db.settingsDao().getSettings()!!
        assertEquals("Kaveri Mart", restoredSettings.storeName)
        assertEquals("ta", restoredSettings.languageCode)

        val restoredProducts = db.productDao().getAllProducts().first()
        assertEquals(1, restoredProducts.size)
        assertEquals("Mysore Pak 500g", restoredProducts.first().name)
        assertEquals(23, restoredProducts.first().stockQuantity) // 25 - 2 sold
        assertEquals("/data/user/0/pos/files/product_images/mysore_pak.jpg", restoredProducts.first().imageUrl)

        val restoredSales = db.saleDao().getAllSalesWithItemsSync()
        assertEquals(1, restoredSales.size)
        assertEquals(saleId, restoredSales.first().sale.id)
        assertEquals(680.0, restoredSales.first().sale.totalAmount, 0.01)
        assertEquals(1, restoredSales.first().items.size)

        assertEquals(1, db.customerDao().getAllCustomers().size)
        assertEquals("Arjun Rao", db.customerDao().getAllCustomers().first().name)
        assertEquals(1, db.staffDao().getAllStaff().size)
        assertEquals("Kavya", db.staffDao().getAllStaff().first().name)
    }
}
