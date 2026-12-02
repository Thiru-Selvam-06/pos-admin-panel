package com.example

import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PosDatabase
import com.example.data.model.CustomerEntity
import com.example.data.model.MovementType
import com.example.data.model.ProductEntity
import com.example.data.model.ProductInventoryLotEntity
import com.example.data.model.ProductPromotionEntity
import com.example.data.model.ProductVariantEntity
import com.example.data.model.RawMaterialEntity
import com.example.data.model.ReturnItemCondition
import com.example.data.model.ReturnReasonOption
import com.example.data.model.ReturnResolutionType
import com.example.data.model.SaleEntity
import com.example.data.model.SaleItemEntity
import com.example.data.model.StockDisposition
import com.example.data.model.StoreSettingsEntity
import com.example.data.model.WholesalePriceTierEntity
import com.example.data.repository.PosRepository
import com.example.data.repository.ProductStockModeEngine
import com.example.data.repository.PromotionCalculationEngine
import com.example.data.repository.ReturnsRefundsEngine
import com.example.ui.screens.billing.CanonicalBillingCalculator
import com.example.ui.viewmodel.BarcodeScanOutcome
import com.example.ui.viewmodel.PosViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/**
 * Robolectric SQLite + Room v19 + Repository + ViewModel integration tests
 * covering Phases 1–21 of Product Management Modernization.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProductModernizationRobolectricTest {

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
    fun `Room v18 populated database migrates non-destructively via MIGRATION_18_19`() {
        val dbName = "migration_v18_v19_test.db"
        context.deleteDatabase(dbName)

        val v18Config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(18) {
                override fun onCreate(sqldb: SupportSQLiteDatabase) {
                    sqldb.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS store_settings (
                            id INTEGER PRIMARY KEY NOT NULL,
                            storeName TEXT NOT NULL,
                            defaultTaxRate REAL NOT NULL
                        )
                        """.trimIndent()
                    )
                    sqldb.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS categories (
                            id TEXT PRIMARY KEY NOT NULL,
                            name TEXT NOT NULL,
                            sortOrder INTEGER NOT NULL,
                            createdAt INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    sqldb.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS products (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            name TEXT NOT NULL,
                            category TEXT NOT NULL,
                            sellingPrice REAL NOT NULL,
                            purchasePrice REAL NOT NULL,
                            stockQuantity INTEGER NOT NULL,
                            expiryDate TEXT NOT NULL DEFAULT ''
                        )
                        """.trimIndent()
                    )
                    sqldb.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS sale_items (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            saleId INTEGER NOT NULL,
                            productId INTEGER NOT NULL,
                            productName TEXT NOT NULL,
                            quantity INTEGER NOT NULL,
                            unitPrice REAL NOT NULL,
                            totalPrice REAL NOT NULL
                        )
                        """.trimIndent()
                    )

                    sqldb.execSQL("INSERT INTO store_settings (id, storeName, defaultTaxRate) VALUES (1, 'Legacy Shop', 5.0)")
                    sqldb.execSQL("INSERT INTO categories (id, name, sortOrder, createdAt) VALUES ('cat_bev', 'Beverages', 0, 1000)")
                    sqldb.execSQL("INSERT INTO products (id, name, category, sellingPrice, purchasePrice, stockQuantity, expiryDate) VALUES (10, 'Cold Coffee', 'Beverages', 120.0, 50.0, 25, '2027-01-15')")
                    sqldb.execSQL("INSERT INTO sale_items (id, saleId, productId, productName, quantity, unitPrice, totalPrice) VALUES (1, 99, 10, 'Cold Coffee', 2, 120.0, 240.0)")
                }

                override fun onUpgrade(sqldb: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(v18Config)
        val sqldb = helper.writableDatabase

        PosDatabase.MIGRATION_18_19.migrate(sqldb)

        sqldb.query("SELECT storeName, enableMultipleVariants, enableSubcategories, enableWholesalePricing, enableCashierQuickAdd FROM store_settings WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Legacy Shop", c.getString(0))
            assertEquals(0, c.getInt(1))
            assertEquals(0, c.getInt(2))
            assertEquals(0, c.getInt(3))
            assertEquals(1, c.getInt(4))
        }

        sqldb.query("SELECT name, categoryId, expiryTrackingEnabled, trackInventory, hasVariants FROM products WHERE id = 10").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Cold Coffee", c.getString(0))
            assertEquals("cat_bev", c.getString(1))
            assertEquals(1, c.getInt(2))
            assertEquals(1, c.getInt(3))
            assertEquals(0, c.getInt(4))
        }

        sqldb.query("SELECT productName, variantId, variantName, pricingRuleApplied FROM sale_items WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Cold Coffee", c.getString(0))
            assertEquals(0L, c.getLong(1))
            assertEquals("", c.getString(2))
            assertEquals("", c.getString(3))
        }

        sqldb.execSQL("INSERT INTO product_variants (productId, variantName, sellingPrice, stockQuantity) VALUES (10, 'Large', 150.0, 12)")
        sqldb.execSQL("INSERT INTO wholesale_price_tiers (productId, tierName, minQuantity, pricePerUnit) VALUES (10, 'Bulk 10+', 10, 100.0)")
        sqldb.execSQL("INSERT INTO product_inventory_lots (productId, batchNo, expiryDate, quantityRemaining, unitCost) VALUES (10, 'B-01', '2027-01-15', 25, 50.0)")

        sqldb.query("SELECT COUNT(*) FROM product_variants").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }
        sqldb.query("SELECT COUNT(*) FROM wholesale_price_tiers").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }
        sqldb.query("SELECT COUNT(*) FROM product_inventory_lots").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }

        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `Product Settings disable is non-destructive and reports saved dependency counts`() = runBlocking {
        db.settingsDao().insertOrUpdate(
            StoreSettingsEntity(
                enableSubcategories = true,
                enableMultipleVariants = true,
                enableWholesalePricing = true
            )
        )

        val parentCat = repo.createCategory("Beverages").getOrThrow()
        repo.createSubcategory(parentCat.id, "Hot Drinks").getOrThrow()

        val savedProd = repo.saveProductWithExtensions(
            product = ProductEntity(
                sku = "FC-001",
                name = "Filter Coffee",
                category = parentCat.name,
                categoryId = parentCat.id,
                sellingPrice = 40.0,
                hasVariants = true,
                wholesaleEnabled = true
            ),
            variants = listOf(
                ProductVariantEntity(productId = 0L, variantName = "Small", sellingPrice = 30.0, stockQuantity = 10),
                ProductVariantEntity(productId = 0L, variantName = "Large", sellingPrice = 50.0, stockQuantity = 15)
            ),
            wholesaleTiers = listOf(
                WholesalePriceTierEntity(productId = 0L, tierName = "Bulk 10+", minQuantity = 10, pricePerUnit = 35.0)
            )
        ).getOrThrow()

        val summary = repo.getFeatureDependencySummary()
        assertEquals(1, summary.subcategoriesCount)
        assertEquals(2, summary.activeVariantsCount)
        assertEquals(1, summary.activeWholesaleTiersCount)

        // Disable all 3 settings -> saved database records MUST remain intact
        val current = db.settingsDao().getSettings()!!
        db.settingsDao().insertOrUpdate(
            current.copy(
                enableSubcategories = false,
                enableMultipleVariants = false,
                enableWholesalePricing = false
            )
        )

        assertEquals(2, db.productModernizationDao().getVariantsForProduct(savedProd.id).size)
        assertEquals(1, db.productModernizationDao().getWholesaleTiersForProduct(savedProd.id).size)
        assertEquals(1, db.categoryDao().getSubcategories(parentCat.id).size)
    }

    @Test
    fun `Category and Subcategory hierarchy enforces uniqueness and parent isolation`() = runBlocking {
        val beverages = repo.createCategory("Beverages").getOrThrow()
        val snacks = repo.createCategory("Snacks").getOrThrow()

        val hot = repo.createSubcategory(beverages.id, "Hot Drinks").getOrThrow()
        assertTrue(hot.isSubcategory)
        assertEquals(beverages.id, hot.parentCategoryId)

        val duplicateHot = repo.createSubcategory(beverages.id, "hot drinks")
        assertTrue(duplicateHot.isFailure)

        assertTrue(db.categoryDao().getSubcategories(snacks.id).isEmpty())
        assertEquals(1, db.categoryDao().getSubcategories(beverages.id).size)

        val deleteBlocked = repo.deleteCategorySafely(beverages.id)
        assertTrue(deleteBlocked.isFailure)
    }

    @Test
    fun `Variants enforce unique barcodes, deduct exact variant stock on sale, and restock exact variant on return`() = runBlocking {
        val saveRes = repo.saveProductWithExtensions(
            product = ProductEntity(
                sku = "POLO-001",
                name = "Classic Polo Tee",
                category = "Apparel",
                sellingPrice = 499.0,
                purchasePrice = 250.0,
                stockQuantity = 0,
                hasVariants = true
            ),
            variants = listOf(
                ProductVariantEntity(productId = 0L, variantName = "Small", barcode = "POLO-S-001", sellingPrice = 499.0, costPrice = 240.0, stockQuantity = 10),
                ProductVariantEntity(productId = 0L, variantName = "Medium", barcode = "POLO-M-001", sellingPrice = 529.0, costPrice = 250.0, stockQuantity = 20),
                ProductVariantEntity(productId = 0L, variantName = "Large", barcode = "POLO-L-001", sellingPrice = 549.0, costPrice = 260.0, stockQuantity = 15)
            )
        )
        assertTrue(saveRes.isSuccess)
        val polo = saveRes.getOrThrow()
        val variants = db.productModernizationDao().getVariantsForProduct(polo.id)
        assertEquals(3, variants.size)
        val medium = variants.first { it.variantName == "Medium" }
        val small = variants.first { it.variantName == "Small" }

        val dupBarcodeRes = repo.saveProductWithExtensions(
            product = ProductEntity(sku = "SHRT-002", name = "Other Shirt", category = "Apparel", sellingPrice = 399.0, hasVariants = true),
            variants = listOf(
                ProductVariantEntity(productId = 0L, variantName = "M", barcode = "POLO-M-001", sellingPrice = 399.0, stockQuantity = 5)
            )
        )
        assertTrue(dupBarcodeRes.isFailure)

        val saleId = repo.processSale(
            sale = SaleEntity(
                receiptNumber = "VAR-1001",
                subtotal = 1587.0,
                taxRate = 0.0,
                taxAmount = 0.0,
                discountAmount = 0.0,
                totalAmount = 1587.0,
                totalCost = 750.0,
                paymentMethod = "CASH",
                amountTendered = 1600.0,
                changeGiven = 13.0,
                status = "COMPLETED"
            ),
            items = listOf(
                SaleItemEntity(
                    saleId = 0L,
                    productId = polo.id,
                    productName = "${polo.name} (${medium.variantName})",
                    category = polo.category,
                    quantity = 3,
                    unitPrice = medium.sellingPrice,
                    unitCost = medium.costPrice,
                    totalPrice = medium.sellingPrice * 3,
                    lineTotal = medium.sellingPrice * 3,
                    variantId = medium.id,
                    variantName = medium.variantName
                )
            )
        )

        assertEquals(17, db.productModernizationDao().getVariantById(medium.id)!!.stockQuantity)
        assertEquals(10, db.productModernizationDao().getVariantById(small.id)!!.stockQuantity)
        assertEquals(0, db.productDao().getProductById(polo.id)!!.stockQuantity)

        val saleWithItems = db.saleDao().getSaleWithItemsById(saleId)!!
        assertEquals(medium.id, saleWithItems.items.first().variantId)
        assertEquals("Medium", saleWithItems.items.first().variantName)

        val retRes = repo.processItemReturn(
            saleId = saleId,
            lineRequests = listOf(
                ReturnsRefundsEngine.ReturnLineRequest(
                    saleItem = saleWithItems.items.first(),
                    returnQuantity = 1.0,
                    unit = "pcs",
                    reason = ReturnReasonOption.CUSTOMER_RETURN,
                    condition = ReturnItemCondition.RESALEABLE,
                    stockDisposition = StockDisposition.RESTOCKED
                )
            ),
            resolutionType = ReturnResolutionType.REFUND_CASH_NOW,
            operatorName = "Owner",
            operationKey = "op_var_ret_1"
        )
        assertTrue(retRes.isSuccess)
        assertEquals(18, db.productModernizationDao().getVariantById(medium.id)!!.stockQuantity)
        assertEquals(10, db.productModernizationDao().getVariantById(small.id)!!.stockQuantity)
    }

    @Test
    fun `Mode A and Mode B sales deduct finished stock and raw materials accurately`() = runBlocking {
        db.rawMaterialDao().insertRawMaterial(RawMaterialEntity(id = "RM-BOX", name = "Packaging Box", unit = "pcs", currentStock = 80.0))
        val tshirt = repo.saveProductWithExtensions(
            product = ProductEntity(
                sku = "BOX-TSH-1",
                name = "Boxed T-Shirt",
                category = "Apparel",
                sellingPrice = 500.0,
                purchasePrice = 250.0,
                stockQuantity = 100,
                useRawMaterials = true,
                inventoryStrategy = ProductStockModeEngine.MODE_FINISHED_AND_MATERIALS,
                rawMaterialsJson = "RM-BOX||Packaging Box||1||pcs||box||#64748B"
            )
        ).getOrThrow()

        repo.processSale(
            sale = SaleEntity(
                receiptNumber = "MODEA-1",
                subtotal = 2500.0,
                taxRate = 0.0,
                taxAmount = 0.0,
                discountAmount = 0.0,
                totalAmount = 2500.0,
                totalCost = 1250.0,
                paymentMethod = "CASH",
                amountTendered = 2500.0,
                changeGiven = 0.0,
                status = "COMPLETED"
            ),
            items = listOf(
                SaleItemEntity(
                    saleId = 0L, productId = tshirt.id, productName = tshirt.name, category = tshirt.category,
                    quantity = 5, unitPrice = 500.0, unitCost = 250.0, totalPrice = 2500.0, lineTotal = 2500.0
                )
            )
        )

        assertEquals(95, db.productDao().getProductById(tshirt.id)!!.stockQuantity)
        assertEquals(75.0, db.rawMaterialDao().getRawMaterialById("RM-BOX")!!.currentStock, 0.001)

        db.rawMaterialDao().insertRawMaterial(RawMaterialEntity(id = "RM-TEA", name = "Tea Powder", unit = "g", currentStock = 500.0))
        db.rawMaterialDao().insertRawMaterial(RawMaterialEntity(id = "RM-MILK", name = "Milk", unit = "ml", currentStock = 1000.0))
        val chai = repo.saveProductWithExtensions(
            product = ProductEntity(
                sku = "CHAI-M1",
                name = "Masala Chai",
                category = "Beverages",
                sellingPrice = 30.0,
                purchasePrice = 10.0,
                stockQuantity = 0,
                useRawMaterials = true,
                inventoryStrategy = ProductStockModeEngine.MODE_RECIPE_DRIVEN,
                rawMaterialsJson = "RM-TEA||Tea Powder||10||g||powder||#92400E;;RM-MILK||Milk||50||ml||milk||#3B82F6"
            )
        ).getOrThrow()

        repo.processSale(
            sale = SaleEntity(
                receiptNumber = "MODEB-1",
                subtotal = 90.0,
                taxRate = 0.0,
                taxAmount = 0.0,
                discountAmount = 0.0,
                totalAmount = 90.0,
                totalCost = 30.0,
                paymentMethod = "CASH",
                amountTendered = 100.0,
                changeGiven = 10.0,
                status = "COMPLETED"
            ),
            items = listOf(
                SaleItemEntity(
                    saleId = 0L, productId = chai.id, productName = chai.name, category = chai.category,
                    quantity = 3, unitPrice = 30.0, unitCost = 10.0, totalPrice = 90.0, lineTotal = 90.0
                )
            )
        )

        val teaAfter = db.rawMaterialDao().getRawMaterialById("RM-TEA")!!
        val milkAfter = db.rawMaterialDao().getRawMaterialById("RM-MILK")!!
        assertEquals(470.0, teaAfter.currentStock, 0.001)
        assertEquals(850.0, milkAfter.currentStock, 0.001)
        val availAfter = ProductStockModeEngine.evaluateAvailability(
            product = chai,
            rawMaterials = listOf(teaAfter, milkAfter),
            storeTrackStock = true,
            storeAllowOutOfStock = false
        )
        assertEquals(17, availAfter.availableUnits)
    }

    @Test
    fun `Catalogue Stock Update distinguishes Purchase Receipt weighted-average from Stock Adjustment`() = runBlocking {
        db.settingsDao().insertOrUpdate(StoreSettingsEntity(allowOutOfStockBilling = false))
        val prod = repo.saveProductWithExtensions(
            product = ProductEntity(
                sku = "OIL-1L",
                name = "Cold-Pressed Oil 1L",
                category = "Groceries",
                sellingPrice = 220.0,
                purchasePrice = 100.0,
                averageCostPrice = 100.0,
                stockQuantity = 10
            )
        ).getOrThrow()

        val receiptRes = repo.recordCatalogueStockUpdate(
            productId = prod.id,
            quantityChange = 10,
            isPurchaseReceipt = true,
            purchaseUnitCost = 140.0,
            supplierName = "Farm Fresh Mills",
            operatorName = "Owner"
        )
        assertTrue(receiptRes.isSuccess)
        val receipt = receiptRes.getOrThrow()
        assertEquals(20, receipt.newQuantity)
        assertEquals(120.0, receipt.newAverageCost, 0.001)
        assertEquals(220.0, receipt.sellingPriceUnchanged, 0.001)

        val updatedProd = db.productDao().getProductById(prod.id)!!
        assertEquals(20, updatedProd.stockQuantity)
        assertEquals(120.0, updatedProd.averageCostPrice, 0.001)
        assertEquals(220.0, updatedProd.sellingPrice, 0.001)

        val purchasesAfterReceipt = db.purchaseDao().getAllPurchasesSync()
        assertEquals(1, purchasesAfterReceipt.size)
        assertEquals(1400.0, purchasesAfterReceipt.first().totalAmount, 0.001)

        val adjRes = repo.recordCatalogueStockUpdate(
            productId = prod.id,
            quantityChange = -3,
            isPurchaseReceipt = false,
            adjustmentType = MovementType.WASTAGE,
            reason = "3 bottles leaked during handling",
            operatorName = "Owner"
        )
        assertTrue(adjRes.isSuccess)
        assertEquals(17, db.productDao().getProductById(prod.id)!!.stockQuantity)
        assertEquals(1, db.purchaseDao().getAllPurchasesSync().size)

        val negPurchase = repo.recordCatalogueStockUpdate(
            productId = prod.id,
            quantityChange = -2,
            isPurchaseReceipt = true,
            purchaseUnitCost = 100.0
        )
        assertTrue(negPurchase.isFailure)

        val belowZero = repo.recordCatalogueStockUpdate(
            productId = prod.id,
            quantityChange = -99,
            isPurchaseReceipt = false,
            adjustmentType = MovementType.MANUAL_ADJUSTMENT
        )
        assertTrue(belowZero.isFailure)
        assertEquals(17, db.productDao().getProductById(prod.id)!!.stockQuantity)
    }

    @Test
    fun `ViewModel supports subcategory reset, exact variant barcode scan, live customer wholesale repricing, and Billing Quick Add`() = runBlocking {
        db.settingsDao().insertOrUpdate(
            StoreSettingsEntity(
                enableSubcategories = true,
                enableMultipleVariants = true,
                enableWholesalePricing = true,
                enableCashierQuickAdd = true
            )
        )
        db.customerDao().insertCustomer(
            CustomerEntity(id = "CUST-W1", name = "Grand Bakery", phone = "9876543210")
        )

        val sugar = repo.saveProductWithExtensions(
            product = ProductEntity(
                sku = "SUG-R1",
                name = "Refined Sugar",
                category = "Groceries",
                sellingPrice = 100.0,
                purchasePrice = 70.0,
                stockQuantity = 100,
                wholesaleEnabled = true
            ),
            wholesaleTiers = listOf(
                WholesalePriceTierEntity(productId = 0L, tierName = "Bulk 10+", minQuantity = 10, pricePerUnit = 90.0),
                WholesalePriceTierEntity(productId = 0L, tierName = "Grand Bakery Deal", customerId = "CUST-W1", customerNameSnapshot = "Grand Bakery", minQuantity = 1, pricePerUnit = 80.0)
            )
        ).getOrThrow()

        val sneaker = repo.saveProductWithExtensions(
            product = ProductEntity(
                sku = "SHOE-01",
                name = "Runner Shoe",
                category = "Footwear",
                sellingPrice = 1500.0,
                hasVariants = true
            ),
            variants = listOf(
                ProductVariantEntity(productId = 0L, variantName = "UK 8", barcode = "SHOE-UK8", sellingPrice = 1500.0, stockQuantity = 8),
                ProductVariantEntity(productId = 0L, variantName = "UK 9", barcode = "SHOE-UK9", sellingPrice = 1600.0, stockQuantity = 6)
            )
        ).getOrThrow()

        val vm = PosViewModel(repo)
        repeat(10) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(40)
            if (vm.settings.value.enableWholesalePricing && vm.products.value.size >= 2 && vm.productVariants.value.size >= 2 && vm.wholesaleTiers.value.size >= 2) return@repeat
        }

        // 1. Subcategory resets to null when parent category changes
        vm.setPosSubcategory("sub_hot_1")
        assertEquals("sub_hot_1", vm.selectedPosSubcategoryId.value)
        vm.setPosCategory("Snacks")
        assertNull(vm.selectedPosSubcategoryId.value)

        // 2. Exact variant barcode scan adds UK 9 directly into cart
        val scanResult = vm.handleBarcodeScanWithResult("SHOE-UK9")
        assertTrue(scanResult is BarcodeScanOutcome.Added)
        val scannedCartItem = vm.cart.value.firstOrNull { it.product.id == sneaker.id }
        assertNotNull(scannedCartItem)
        assertEquals("UK 9", scannedCartItem!!.variantName)
        assertEquals(1600.0, scannedCartItem.baseUnitSellingPrice, 0.001)

        // 3. Live wholesale repricing when customer selected
        vm.addToCart(sugar)
        assertEquals(100.0, vm.cart.value.first { it.product.id == sugar.id }.baseUnitSellingPrice, 0.001)

        vm.setCheckoutCustomer("CUST-W1", "Grand Bakery", "9876543210")
        vm.repriceCartForCustomer("CUST-W1", "Grand Bakery")
        val repricedSugar = vm.cart.value.first { it.product.id == sugar.id }
        assertEquals(80.0, repricedSugar.baseUnitSellingPrice, 0.001)
        assertTrue(repricedSugar.pricingRuleLabel.contains("Grand Bakery"))

        // 4. Billing Cashier Quick Add preserves existing active cart, table slot, and customer
        val activeRowBefore = vm.activeRowId.value
        val cartCountBefore = vm.cart.value.size
        var quickAddedProd: ProductEntity? = null
        vm.saveProductWithExtensions(
            product = ProductEntity(sku = "QADD-1", name = "Quick Added Biscuit", category = "Snacks", sellingPrice = 25.0, stockQuantity = 30),
            stayInCurrentScreen = true,
            onResult = { res -> res.onSuccess { quickAddedProd = it } }
        )
        repeat(10) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(40)
            if (quickAddedProd != null) return@repeat
        }
        assertNotNull(quickAddedProd)
        assertEquals(activeRowBefore, vm.activeRowId.value)
        assertEquals("CUST-W1", vm.checkoutState.value.customerId)
        assertEquals(cartCountBefore, vm.cart.value.size)

        vm.addToCart(quickAddedProd!!)
        assertEquals(cartCountBefore + 1, vm.cart.value.size)

        // 5. Historical invoice snapshot immutability
        vm.setCheckoutPaymentMethod("CASH")
        vm.completeCheckout()
        repeat(10) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(40)
            if (db.saleDao().getAllSalesWithItemsSync().isNotEmpty()) return@repeat
        }

        val savedSales = db.saleDao().getAllSalesWithItemsSync()
        assertTrue(savedSales.isNotEmpty())
        val sugarLine = savedSales.first().items.first { it.productId == sugar.id }
        assertEquals(80.0, sugarLine.unitPrice, 0.001)
        assertTrue(sugarLine.pricingRuleApplied.contains("Grand Bakery"))

        val updatedTiers = db.productModernizationDao().getWholesaleTiersForProduct(sugar.id)
            .map { if (it.customerId == "CUST-W1") it.copy(pricePerUnit = 95.0) else it }
        db.productModernizationDao().deleteWholesaleTiersForProduct(sugar.id)
        db.productModernizationDao().insertWholesaleTiers(updatedTiers)

        val reloadedLine = db.saleDao().getSaleWithItemsById(savedSales.first().sale.id)!!.items.first { it.productId == sugar.id }
        assertEquals(80.0, reloadedLine.unitPrice, 0.001)
    }

    @Test
    fun `32-table encrypted backup and atomic restore preserves v19 settings, subcategories, variants, wholesale tiers, and lots`() = runBlocking {
        db.settingsDao().insertOrUpdate(
            StoreSettingsEntity(
                storeName = "Modern POS Mart",
                enableSubcategories = true,
                enableMultipleVariants = true,
                enableWholesalePricing = true,
                enableWarranty = true,
                enableMrp = true
            )
        )
        val parent = repo.createCategory("Apparel").getOrThrow()
        val child = repo.createSubcategory(parent.id, "T-Shirts").getOrThrow()
        val prod = repo.saveProductWithExtensions(
            product = ProductEntity(
                sku = "PREM-TEE",
                name = "Premium Tee",
                category = parent.name,
                categoryId = parent.id,
                subcategoryId = child.id,
                subcategoryName = child.name,
                sellingPrice = 599.0,
                mrp = 699.0,
                hasVariants = true,
                wholesaleEnabled = true,
                hasWarranty = true,
                warrantyPeriod = 6,
                warrantyUnit = "MONTHS"
            ),
            variants = listOf(
                ProductVariantEntity(productId = 0L, variantName = "Red / L", barcode = "TEE-RED-L", sellingPrice = 599.0, stockQuantity = 14)
            ),
            wholesaleTiers = listOf(
                WholesalePriceTierEntity(productId = 0L, tierName = "Dozen Pack", minQuantity = 12, pricePerUnit = 499.0)
            )
        ).getOrThrow()

        db.productModernizationDao().insertInventoryLot(
            ProductInventoryLotEntity(
                productId = prod.id,
                batchNo = "LOT-2026-A",
                expiryDate = "2028-12-31",
                quantityRemaining = 14,
                unitCost = 300.0
            )
        )

        val backupRes = repo.createEncryptedFullBackup("ModernPass#2026", context)
        assertTrue("Backup failed: ${backupRes.exceptionOrNull()}", backupRes.isSuccess)
        val envelope = backupRes.getOrThrow().encryptedEnvelope

        repo.clearAllData()
        assertEquals(0, db.productModernizationDao().getAllVariants().size)
        assertEquals(0, db.productModernizationDao().getAllWholesaleTiers().size)
        assertEquals(0, db.productModernizationDao().getLotsForProduct(prod.id).size)

        val restoreRes = repo.restoreEncryptedFullBackup(envelope, "ModernPass#2026")
        assertTrue("Restore failed: ${restoreRes.exceptionOrNull()}", restoreRes.isSuccess)

        val restoredSettings = db.settingsDao().getSettings()!!
        assertEquals("Modern POS Mart", restoredSettings.storeName)
        assertTrue(restoredSettings.enableSubcategories)
        assertTrue(restoredSettings.enableMultipleVariants)
        assertTrue(restoredSettings.enableWholesalePricing)
        assertTrue(restoredSettings.enableWarranty)
        assertTrue(restoredSettings.enableMrp)

        val restoredSubs = db.categoryDao().getSubcategories(parent.id)
        assertEquals(1, restoredSubs.size)
        assertEquals("T-Shirts", restoredSubs.first().name)

        val restoredVariants = db.productModernizationDao().getAllVariants()
        assertEquals(1, restoredVariants.size)
        assertEquals("Red / L", restoredVariants.first().variantName)
        assertEquals(14, restoredVariants.first().stockQuantity)

        val restoredTiers = db.productModernizationDao().getAllWholesaleTiers()
        assertEquals(1, restoredTiers.size)
        assertEquals(499.0, restoredTiers.first().pricePerUnit, 0.001)

        val restoredLots = db.productModernizationDao().getLotsForProduct(prod.id)
        assertEquals(1, restoredLots.size)
        assertEquals("LOT-2026-A", restoredLots.first().batchNo)
    }

    @Test
    fun `Room v19 migrates non-destructively to v20 via MIGRATION_19_20 preserving store_settings and creating product_promotions`() {
        val dbName = "migration_v19_v20_test.db"
        context.deleteDatabase(dbName)

        val v19Config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(19) {
                override fun onCreate(sqldb: SupportSQLiteDatabase) {
                    sqldb.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS store_settings (
                            id INTEGER PRIMARY KEY NOT NULL,
                            storeName TEXT NOT NULL,
                            defaultTaxRate REAL NOT NULL
                        )
                        """.trimIndent()
                    )
                    sqldb.execSQL("INSERT INTO store_settings (id, storeName, defaultTaxRate) VALUES (1, 'v19 Retail Mart', 5.0)")
                }

                override fun onUpgrade(sqldb: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(v19Config)
        val sqldb = helper.writableDatabase
        PosDatabase.MIGRATION_19_20.migrate(sqldb)

        sqldb.query("SELECT storeName, enablePromotionsOffers FROM store_settings WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("v19 Retail Mart", c.getString(0))
            assertEquals(1, c.getInt(1))
        }

        sqldb.execSQL(
            """
            INSERT INTO product_promotions (productId, promotionType, offerName, voucherCode, discountType, discountValue, autoApply, isActive)
            VALUES (10, 'VOUCHER', 'Save 15%', 'SAVE15', 'PERCENT', 15.0, 0, 1)
            """.trimIndent()
        )
        sqldb.query("SELECT voucherCode, discountValue FROM product_promotions WHERE productId = 10").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("SAVE15", c.getString(0))
            assertEquals(15.0, c.getDouble(1), 0.001)
        }

        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `Promotions and Vouchers enforce duplicate voucher codes, apply in Cart & CanonicalBillingCalculator, and survive 33-table Backup & Restore`() = runBlocking {
        db.settingsDao().insertOrUpdate(
            StoreSettingsEntity(
                storeName = "Promo POS Store",
                defaultTaxRate = 0.0,
                enablePromotionsOffers = true
            )
        )

        val coffee = repo.saveProductWithExtensions(
            product = ProductEntity(
                sku = "COF-100",
                name = "Artisan Coffee",
                category = "Beverages",
                sellingPrice = 200.0,
                purchasePrice = 90.0,
                stockQuantity = 50
            ),
            promotions = listOf(
                ProductPromotionEntity(
                    productId = 0L,
                    promotionType = PromotionCalculationEngine.TYPE_VOUCHER,
                    offerName = "Coffee Club 25%",
                    voucherCode = "COFFEE25",
                    discountType = PromotionCalculationEngine.DISCOUNT_PERCENT,
                    discountValue = 25.0,
                    autoApply = false,
                    isActive = true
                )
            )
        ).getOrThrow()

        // Duplicate voucher code across another product must fail cleanly
        val dupVoucherRes = repo.saveProductWithExtensions(
            product = ProductEntity(sku = "TEA-100", name = "Green Tea", category = "Beverages", sellingPrice = 100.0, stockQuantity = 20),
            promotions = listOf(
                ProductPromotionEntity(
                    productId = 0L,
                    promotionType = PromotionCalculationEngine.TYPE_VOUCHER,
                    offerName = "Duplicate Code",
                    voucherCode = "coffee25",
                    discountType = PromotionCalculationEngine.DISCOUNT_PERCENT,
                    discountValue = 10.0,
                    autoApply = false,
                    isActive = true
                )
            )
        )
        assertTrue(dupVoucherRes.isFailure)

        // Dependency summary reports active promotion
        assertEquals(1, repo.getFeatureDependencySummary().activePromotionsCount)

        // ViewModel cart & voucher redemption + CanonicalBillingCalculator integration
        val vm = PosViewModel(repo)
        repeat(10) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            delay(40)
            if (vm.productPromotions.value.isNotEmpty() && vm.products.value.isNotEmpty()) return@repeat
        }

        vm.addToCart(coffee)
        vm.updateCartItemQuantity(coffee.id, 1) // qty = 2, gross = ₹400
        assertEquals(0.0, vm.cart.value.first().promoDiscountAmount, 0.001)

        val applyRes = vm.applyVoucherCode("COFFEE25")
        assertTrue(applyRes.isValid)
        assertEquals(100.0, applyRes.estimatedSavings, 0.001)
        assertEquals("COFFEE25", vm.appliedVoucherCode.value)

        val cartItem = vm.cart.value.first()
        assertEquals(100.0, cartItem.promoDiscountAmount, 0.001)
        assertEquals(300.0, cartItem.totalPrice, 0.001)

        val calc = CanonicalBillingCalculator.calculate(
            cartItems = vm.cart.value,
            itemDiscounts = emptyMap(),
            itemAddOns = emptyMap(),
            overallDiscountAmount = 0.0,
            selectedCharges = emptyList(),
            defaultGstRate = 0.0
        )
        assertEquals(400.0, calc.subtotal, 0.001)
        assertEquals(100.0, calc.itemDiscountsTotal, 0.001)
        assertEquals(300.0, calc.grandTotal, 0.001)

        // Backup & Restore preserves product_promotions & enablePromotionsOffers
        val backupRes = repo.createEncryptedFullBackup("PromoPass#2026", context)
        assertTrue("Backup failed: ${backupRes.exceptionOrNull()}", backupRes.isSuccess)
        val envelope = backupRes.getOrThrow().encryptedEnvelope

        repo.clearAllData()
        assertEquals(0, db.productModernizationDao().getAllPromotions().size)

        val restoreRes = repo.restoreEncryptedFullBackup(envelope, "PromoPass#2026")
        assertTrue("Restore failed: ${restoreRes.exceptionOrNull()}", restoreRes.isSuccess)

        val restoredPromos = db.productModernizationDao().getAllPromotions()
        assertEquals(1, restoredPromos.size)
        assertEquals("COFFEE25", restoredPromos.first().voucherCode)
        assertTrue(db.settingsDao().getSettings()!!.enablePromotionsOffers)
    }
}

