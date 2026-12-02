package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PosDatabase
import com.example.data.model.CustomerEntity
import com.example.data.model.LoyaltyTransactionEntity
import com.example.data.model.MovementType
import com.example.data.model.ProductEntity
import com.example.data.model.RawMaterialEntity
import com.example.data.model.RefundSettlementStatus
import com.example.data.model.ReturnDocumentStatus
import com.example.data.model.ReturnItemCondition
import com.example.data.model.ReturnReasonOption
import com.example.data.model.ReturnResolutionType
import com.example.data.model.SaleEntity
import com.example.data.model.SaleItemEntity
import com.example.data.model.StockDisposition
import com.example.data.repository.PosRepository
import com.example.data.repository.ReturnsRefundsEngine
import com.example.ui.screens.reports.sales.SalesReportCalculationEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Full Robolectric SQLite + Room v18 integration tests covering the Phase 17 verification matrix:
 * - Room v17 -> v18 populated non-destructive migration
 * - Deterministic Bill #266 partial return (defective vs resaleable), stock & cash session reconciliation
 * - Multiple partial returns on one bill + over-return quantity blocking
 * - Operation-key idempotency against double-submit replays
 * - Inspection Pending quarantine -> Approve & Restock transition
 * - Recipe / prepared product return never restoring raw ingredients
 * - Pending refund settlement (Journey 4) + double-settlement prevention
 * - Manual UPI refund not touching cash drawer
 * - Standalone refund without fake product return (Journey 5)
 * - Credit bill return reducing unpaid receivable without false cash payout
 * - Proportional idempotent loyalty reversal
 * - Deactivated product preserving historic return snapshots
 * - 29-table AES-256-GCM encrypted backup & atomic restore round-trip
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReturnsRefundsRobolectricTest {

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

    private fun testSale(
        receiptNumber: String,
        subtotal: Double,
        totalAmount: Double,
        totalCost: Double = 0.0,
        paymentMethod: String = "CASH",
        amountTendered: Double = totalAmount,
        changeGiven: Double = 0.0,
        status: String = "COMPLETED",
        customerId: String = "",
        customerName: String = "",
        cashierName: String = "Owner"
    ): SaleEntity = SaleEntity(
        receiptNumber = receiptNumber,
        subtotal = subtotal,
        taxRate = 0.0,
        taxAmount = 0.0,
        discountAmount = 0.0,
        totalAmount = totalAmount,
        totalCost = totalCost,
        paymentMethod = paymentMethod,
        amountTendered = amountTendered,
        changeGiven = changeGiven,
        status = status,
        customerId = customerId,
        customerName = customerName,
        cashierName = cashierName
    )

    @Test
    fun `Room v17 populated database migrates cleanly via MIGRATION_17_18 preserving data and creating v18 tables`() {
        val dbName = "migration_v17_v18_test.db"
        context.deleteDatabase(dbName)

        val v17Config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(17) {
                override fun onCreate(sqldb: SupportSQLiteDatabase) {
                    sqldb.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS sales (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            receiptNumber TEXT NOT NULL,
                            timestamp INTEGER NOT NULL,
                            subtotal REAL NOT NULL,
                            discountAmount REAL NOT NULL,
                            taxAmount REAL NOT NULL,
                            totalAmount REAL NOT NULL,
                            paymentMethod TEXT NOT NULL,
                            amountTendered REAL NOT NULL,
                            changeGiven REAL NOT NULL,
                            customerName TEXT NOT NULL,
                            customerPhone TEXT NOT NULL,
                            customerId TEXT NOT NULL,
                            customerNote TEXT NOT NULL,
                            status TEXT NOT NULL,
                            cashierName TEXT NOT NULL,
                            orderType TEXT NOT NULL,
                            tableName TEXT NOT NULL,
                            attendeeName TEXT NOT NULL,
                            taxableAmount REAL NOT NULL,
                            cgstAmount REAL NOT NULL,
                            sgstAmount REAL NOT NULL,
                            utgstAmount REAL NOT NULL,
                            igstAmount REAL NOT NULL,
                            cessAmount REAL NOT NULL,
                            totalTax REAL NOT NULL,
                            customerGstin TEXT NOT NULL,
                            placeOfSupplyState TEXT NOT NULL,
                            invoiceType TEXT NOT NULL,
                            isInterState INTEGER NOT NULL,
                            taxRate REAL NOT NULL
                        )
                        """.trimIndent()
                    )
                    sqldb.execSQL(
                        """
                        INSERT INTO sales (
                            id, receiptNumber, timestamp, subtotal, discountAmount, taxAmount, totalAmount,
                            paymentMethod, amountTendered, changeGiven, customerName, customerPhone, customerId,
                            customerNote, status, cashierName, orderType, tableName, attendeeName,
                            taxableAmount, cgstAmount, sgstAmount, utgstAmount, igstAmount, cessAmount,
                            totalTax, customerGstin, placeOfSupplyState, invoiceType, isInterState, taxRate
                        ) VALUES (
                            266, '266', 1700000000000, 225.0, 0.0, 0.0, 225.0,
                            'CASH', 225.0, 0.0, 'Ramesh', '9876543210', 'C1',
                            '', 'COMPLETED', 'Hema', 'Takeaway', '', '',
                            225.0, 0.0, 0.0, 0.0, 0.0, 0.0,
                            0.0, '', '', 'TAX_INVOICE', 0, 0.0
                        )
                        """.trimIndent()
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(v17Config)
        val rawDb = helper.writableDatabase

        // Run actual MIGRATION_17_18
        PosDatabase.MIGRATION_17_18.migrate(rawDb)

        // Verify pre-existing v17 sale survived untouched
        rawDb.query("SELECT receiptNumber, totalAmount FROM sales WHERE id = 266").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("266", c.getString(0))
            assertEquals(225.0, c.getDouble(1), 0.001)
        }

        // Verify all 3 new tables accept inserts cleanly
        rawDb.execSQL(
            """
            INSERT INTO sales_returns (
                returnNumber, operationKey, saleId, originalReceiptNumber, customerId, customerName,
                customerPhone, timestamp, status, primaryReason, notes, operatorName, subtotalReturned,
                itemDiscountAdjustment, billDiscountAdjustment, taxAdjustment, totalReturnValue,
                totalReturnedUnits, defectiveUnits, resolutionType, creditBalanceReduced
            ) VALUES (
                'RET-266-01', 'op_mig_1', 266, '266', 'C1', 'Ramesh',
                '9876543210', 1700000100000, 'COMPLETED', 'MANUFACTURING_DEFECT', '', 'Hema',
                75.0, 0.0, 0.0, 0.0, 75.0, 1.0, 1.0, 'REFUND_CASH_NOW', 0.0
            )
            """.trimIndent()
        )
        rawDb.query("SELECT COUNT(*) FROM sales_returns").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }

        rawDb.query("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name IN ('sales_returns','sales_return_items','refund_records')").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(3, c.getInt(0))
        }

        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `Bill 266 partial defective return, second resaleable return, over-return guard, and idempotency`() = runBlocking {
        // 1. Open Cash Session with ₹1000 opening cash
        repo.openCashSession(openingCash = 1000.0, operatorName = "Hema")

        // 2. Create Flower Pot (stock 10, price ₹75, cost ₹40)
        val prodId = db.productDao().insertProduct(
            ProductEntity(
                name = "Flower Pot",
                sku = "FP-01",
                category = "Festive",
                unit = "pcs",
                purchasePrice = 40.0,
                averageCostPrice = 40.0,
                sellingPrice = 75.0,
                stockQuantity = 10
            )
        )

        // 3. Complete Bill #266: 3 x ₹75 = ₹225 cash (stock 10 -> 7, cash session 1000 -> 1225)
        val saleId = repo.processSale(
            sale = testSale(
                receiptNumber = "266",
                subtotal = 225.0,
                totalAmount = 225.0,
                totalCost = 120.0,
                paymentMethod = "CASH",
                amountTendered = 225.0,
                cashierName = "Hema"
            ),
            items = listOf(
                SaleItemEntity(
                    saleId = 0L,
                    productId = prodId,
                    productName = "Flower Pot",
                    category = "Festive",
                    quantity = 3,
                    unitPrice = 75.0,
                    unitCost = 40.0,
                    totalPrice = 225.0,
                    lineTotal = 225.0
                )
            )
        )
        repo.recordCashSaleInActiveSession(225.0)

        assertEquals(7, db.productDao().getProductById(prodId)!!.stockQuantity)
        assertEquals(1225.0, db.masterUpdateDao().getActiveCashSessionSync()!!.expectedClosingCash, 0.001)

        val savedBill = db.saleDao().getSaleWithItemsById(saleId)!!
        val lineItem = savedBill.items.first()

        // 4. Process Return #1: 1 defective unit, Cash Refund Now
        val opKey1 = "op_bill266_ret1"
        val res1 = repo.processItemReturn(
            saleId = saleId,
            lineRequests = listOf(
                ReturnsRefundsEngine.ReturnLineRequest(
                    saleItem = lineItem,
                    returnQuantity = 1.0,
                    unit = "pcs",
                    reason = ReturnReasonOption.MANUFACTURING_DEFECT,
                    condition = ReturnItemCondition.DEFECTIVE,
                    stockDisposition = StockDisposition.NOT_RESTOCKED
                )
            ),
            resolutionType = ReturnResolutionType.REFUND_CASH_NOW,
            refundMethod = "CASH",
            notes = "Cracked pot",
            operatorName = "Hema",
            operationKey = opKey1
        )
        assertTrue(res1.isSuccess)
        val out1 = res1.getOrThrow()
        assertFalse(out1.isDuplicateReplay)
        assertEquals("RET-266-01", out1.salesReturn.salesReturn.returnNumber)
        assertEquals(75.0, out1.salesReturn.salesReturn.totalReturnValue, 0.001)
        assertEquals("REF-266-01", out1.refundRecord!!.refundNumber)
        assertEquals(RefundSettlementStatus.PAID.code, out1.refundRecord!!.status)
        assertEquals(75.0, out1.refundRecord!!.paidAmount, 0.001)

        // Original invoice untouched!
        val billAfter = db.saleDao().getSaleWithItemsById(saleId)!!
        assertEquals(225.0, billAfter.sale.totalAmount, 0.001)
        assertEquals(3, billAfter.items.first().quantity)

        // Defective item did NOT increase saleable stock AND did NOT decrement a second time!
        assertEquals(7, db.productDao().getProductById(prodId)!!.stockQuantity)
        val wastageMoves = db.inventoryMovementDao().getAllMovementsFlow().first()
            .filter { it.movementType == MovementType.WASTAGE.name }
        assertEquals(1, wastageMoves.size)
        assertEquals(0.0, wastageMoves.first().quantityChange, 0.001)

        // Cash drawer reduced by ₹75: 1225 -> 1150
        val sessionAfterRet1 = db.masterUpdateDao().getActiveCashSessionSync()!!
        assertEquals(75.0, sessionAfterRet1.cashRefunds, 0.001)
        assertEquals(1150.0, sessionAfterRet1.expectedClosingCash, 0.001)

        // 5. Idempotent replay of exact same operationKey creates ZERO duplicates!
        val replay = repo.processItemReturn(
            saleId = saleId,
            lineRequests = listOf(
                ReturnsRefundsEngine.ReturnLineRequest(
                    saleItem = lineItem,
                    returnQuantity = 1.0,
                    unit = "pcs",
                    reason = ReturnReasonOption.MANUFACTURING_DEFECT,
                    condition = ReturnItemCondition.DEFECTIVE,
                    stockDisposition = StockDisposition.NOT_RESTOCKED
                )
            ),
            resolutionType = ReturnResolutionType.REFUND_CASH_NOW,
            operatorName = "Hema",
            operationKey = opKey1
        )
        assertTrue(replay.isSuccess)
        assertTrue(replay.getOrThrow().isDuplicateReplay)
        assertEquals(1, db.returnsRefundsDao().getAllReturnsWithItemsSync().size)
        assertEquals(1, db.returnsRefundsDao().getAllRefundsSync().size)
        assertEquals(1150.0, db.masterUpdateDao().getActiveCashSessionSync()!!.expectedClosingCash, 0.001)

        // 6. Process Return #2 on same bill: 1 resaleable unit, Refund Pending
        val res2 = repo.processItemReturn(
            saleId = saleId,
            lineRequests = listOf(
                ReturnsRefundsEngine.ReturnLineRequest(
                    saleItem = lineItem,
                    returnQuantity = 1.0,
                    unit = "pcs",
                    reason = ReturnReasonOption.CUSTOMER_RETURN,
                    condition = ReturnItemCondition.RESALEABLE,
                    stockDisposition = StockDisposition.RESTOCKED
                )
            ),
            resolutionType = ReturnResolutionType.REFUND_PENDING,
            refundMethod = "CASH",
            operatorName = "Hema",
            operationKey = "op_bill266_ret2"
        )
        assertTrue(res2.isSuccess)
        val out2 = res2.getOrThrow()
        assertEquals("RET-266-02", out2.salesReturn.salesReturn.returnNumber)
        assertEquals("REF-266-02", out2.refundRecord!!.refundNumber)
        assertEquals(RefundSettlementStatus.PENDING.code, out2.refundRecord!!.status)
        assertEquals(0.0, out2.refundRecord!!.paidAmount, 0.001)
        assertEquals(75.0, out2.refundRecord!!.remainingPayable, 0.001)

        // Stock increased once (7 -> 8); Cash session UNTOUCHED because refund is Pending (1150)
        assertEquals(8, db.productDao().getProductById(prodId)!!.stockQuantity)
        assertEquals(1150.0, db.masterUpdateDao().getActiveCashSessionSync()!!.expectedClosingCash, 0.001)

        // 7. Attempt to return 2 more units when only 1 remains -> MUST FAIL!
        val overReturn = repo.processItemReturn(
            saleId = saleId,
            lineRequests = listOf(
                ReturnsRefundsEngine.ReturnLineRequest(
                    saleItem = lineItem,
                    returnQuantity = 2.0,
                    unit = "pcs",
                    reason = ReturnReasonOption.CUSTOMER_RETURN,
                    condition = ReturnItemCondition.RESALEABLE,
                    stockDisposition = StockDisposition.RESTOCKED
                )
            ),
            resolutionType = ReturnResolutionType.REFUND_CASH_NOW,
            operatorName = "Hema",
            operationKey = "op_bill266_over"
        )
        assertTrue(overReturn.isFailure)

        // 8. Journey 4: Settle Pending Refund REF-266-02 in Cash -> PAID & cash session 1150 -> 1075
        val settle1 = repo.settlePendingRefund(
            refundId = out2.refundRecord!!.id,
            amountToPay = 75.0,
            method = "CASH",
            operatorName = "Hema"
        )
        assertTrue(settle1.isSuccess)
        assertEquals(RefundSettlementStatus.PAID.code, settle1.getOrThrow().status)
        assertEquals(1075.0, db.masterUpdateDao().getActiveCashSessionSync()!!.expectedClosingCash, 0.001)

        // Retry settling already-PAID refund -> blocked, no double cash payout!
        val settleRetry = repo.settlePendingRefund(
            refundId = out2.refundRecord!!.id,
            amountToPay = 75.0,
            method = "CASH",
            operatorName = "Hema"
        )
        assertTrue(settleRetry.isFailure)
        assertEquals(1075.0, db.masterUpdateDao().getActiveCashSessionSync()!!.expectedClosingCash, 0.001)
    }

    @Test
    fun `inspection pending quarantine approves to restock once and completes parent return`() = runBlocking {
        val prodId = db.productDao().insertProduct(
            ProductEntity(
                name = "Mixer Grinder",
                sku = "MG-1",
                category = "Appliances",
                sellingPrice = 1500.0,
                purchasePrice = 1000.0,
                averageCostPrice = 1000.0,
                stockQuantity = 5
            )
        )
        val saleId = repo.processSale(
            sale = testSale(receiptNumber = "501", subtotal = 1500.0, totalAmount = 1500.0, totalCost = 1000.0, paymentMethod = "UPI"),
            items = listOf(
                SaleItemEntity(
                    saleId = 0L, productId = prodId, productName = "Mixer Grinder", category = "Appliances",
                    quantity = 1, unitPrice = 1500.0, unitCost = 1000.0, totalPrice = 1500.0, lineTotal = 1500.0
                )
            )
        )
        assertEquals(4, db.productDao().getProductById(prodId)!!.stockQuantity)

        val sale = db.saleDao().getSaleWithItemsById(saleId)!!
        val res = repo.processItemReturn(
            saleId = saleId,
            lineRequests = listOf(
                ReturnsRefundsEngine.ReturnLineRequest(
                    sale.items.first(), 1.0, "pcs", ReturnReasonOption.OTHER,
                    ReturnItemCondition.INSPECTION_PENDING, StockDisposition.QUARANTINE
                )
            ),
            resolutionType = ReturnResolutionType.REFUND_UPI_MANUAL,
            refundMethod = "UPI",
            paymentReference = "UTR99887766",
            notes = "Customer claims motor noise",
            operatorName = "Owner",
            operationKey = "op_inspect_1"
        )
        assertTrue(res.isSuccess)
        val outcome = res.getOrThrow()
        assertEquals(ReturnDocumentStatus.PENDING_REVIEW.code, outcome.salesReturn.salesReturn.status)
        // Stock still 4 while quarantined!
        assertEquals(4, db.productDao().getProductById(prodId)!!.stockQuantity)
        // Manual UPI refund recorded with reference and PAID
        assertEquals("UTR99887766", outcome.refundRecord!!.paymentReference)
        assertEquals(RefundSettlementStatus.PAID.code, outcome.refundRecord!!.status)

        // Approve inspection -> restock to saleable inventory once (4 -> 5) and parent -> COMPLETED
        val retItemId = outcome.salesReturn.items.first().id
        val approve = repo.approveInspectionDisposition(retItemId, restockToSaleable = true, operatorName = "Owner")
        assertTrue(approve.isSuccess)
        assertEquals(5, db.productDao().getProductById(prodId)!!.stockQuantity)
        val refreshed = db.returnsRefundsDao().getReturnWithItemsById(outcome.salesReturn.salesReturn.id)!!
        assertEquals(ReturnDocumentStatus.COMPLETED.code, refreshed.salesReturn.status)
        assertEquals(StockDisposition.RESTOCKED.code, refreshed.items.first().stockDisposition)
    }

    @Test
    fun `recipe prepared product return never restores raw ingredients`() = runBlocking {
        val recipeJson = """[{"rawMaterialId":"RM-FLOUR","name":"Flour","quantity":0.2,"unit":"kg"}]"""
        db.rawMaterialDao().insertRawMaterial(
            RawMaterialEntity(id = "RM-FLOUR", name = "Flour", unit = "kg", currentStock = 10.0, unitCost = 50.0)
        )
        val prodId = db.productDao().insertProduct(
            ProductEntity(
                name = "Masala Dosa",
                sku = "MD-1",
                category = "Kitchen",
                sellingPrice = 100.0,
                purchasePrice = 30.0,
                stockQuantity = 20,
                useRawMaterials = true,
                rawMaterialsJson = recipeJson,
                inventoryStrategy = "CALCULATED_FROM_RAW"
            )
        )
        val saleId = repo.processSale(
            sale = testSale(receiptNumber = "601", subtotal = 100.0, totalAmount = 100.0, totalCost = 30.0, paymentMethod = "CASH"),
            items = listOf(
                SaleItemEntity(
                    saleId = 0L, productId = prodId, productName = "Masala Dosa", category = "Kitchen",
                    quantity = 1, unitPrice = 100.0, unitCost = 30.0, totalPrice = 100.0, lineTotal = 100.0,
                    recipeSnapshot = recipeJson
                )
            )
        )
        val rawAfterSale = db.rawMaterialDao().getRawMaterialById("RM-FLOUR")!!.currentStock
        val sale = db.saleDao().getSaleWithItemsById(saleId)!!

        // Even if cashier chooses RESTOCKED, prepared recipe product MUST NOT restore raw ingredients!
        val res = repo.processItemReturn(
            saleId = saleId,
            lineRequests = listOf(
                ReturnsRefundsEngine.ReturnLineRequest(
                    sale.items.first(), 1.0, "pcs", ReturnReasonOption.CUSTOMER_RETURN,
                    ReturnItemCondition.RESALEABLE, StockDisposition.RESTOCKED
                )
            ),
            resolutionType = ReturnResolutionType.REFUND_CASH_NOW,
            operatorName = "Owner",
            operationKey = "op_recipe_1"
        )
        assertTrue(res.isSuccess)
        val item = res.getOrThrow().salesReturn.items.first()
        assertTrue(item.wasRecipeProduct)
        assertEquals(StockDisposition.NOT_RESTOCKED.code, item.stockDisposition)
        assertEquals(rawAfterSale, db.rawMaterialDao().getRawMaterialById("RM-FLOUR")!!.currentStock, 0.0001)
    }

    @Test
    fun `standalone refund without item return creates RefundRecord with null returnId and zero SalesReturn`() = runBlocking {
        repo.openCashSession(openingCash = 500.0, operatorName = "Owner")
        val prodId = db.productDao().insertProduct(
            ProductEntity(name = "Tea Pack", sku = "TP-1", category = "Beverages", sellingPrice = 200.0, stockQuantity = 10)
        )
        val saleId = repo.processSale(
            sale = testSale(receiptNumber = "701", subtotal = 200.0, totalAmount = 200.0, totalCost = 120.0, paymentMethod = "UPI"),
            items = listOf(
                SaleItemEntity(
                    saleId = 0L, productId = prodId, productName = "Tea Pack", category = "Beverages",
                    quantity = 1, unitPrice = 200.0, unitCost = 120.0, totalPrice = 200.0, lineTotal = 200.0
                )
            )
        )

        val refRes = repo.recordStandaloneRefund(
            saleId = saleId,
            amount = 40.0,
            method = "UPI",
            reason = "Goodwill price match",
            payImmediately = true,
            paymentReference = "UTR554433",
            isPaymentReversal = true,
            operationKey = "op_standalone_701"
        )
        assertTrue(refRes.isSuccess)
        val refund = refRes.getOrThrow()
        assertNull(refund.returnId)
        assertEquals("", refund.returnNumber)
        assertEquals(40.0, refund.paidAmount, 0.001)
        assertTrue(refund.isPaymentReversal)
        // Zero fake SalesReturnEntity created!
        assertEquals(0, db.returnsRefundsDao().getAllReturnsWithItemsSync().size)
        // UPI refund did NOT touch cash drawer session!
        assertEquals(500.0, db.masterUpdateDao().getActiveCashSessionSync()!!.expectedClosingCash, 0.001)
    }

    @Test
    fun `credit bill return reduces unpaid receivable without falsely disbursing cash`() = runBlocking {
        repo.openCashSession(openingCash = 1000.0, operatorName = "Owner")
        db.customerDao().insertCustomer(CustomerEntity(id = "CUST-CR1", name = "Arun Traders", phone = "9999988888"))
        val prodId = db.productDao().insertProduct(
            ProductEntity(name = "Oil Can", sku = "OC-1", category = "Grocery", sellingPrice = 100.0, stockQuantity = 10)
        )
        val saleId = repo.processSale(
            sale = testSale(
                receiptNumber = "801",
                subtotal = 300.0,
                totalAmount = 300.0,
                totalCost = 210.0,
                paymentMethod = "CREDIT",
                amountTendered = 0.0,
                status = "CREDIT",
                customerId = "CUST-CR1",
                customerName = "Arun Traders"
            ),
            items = listOf(
                SaleItemEntity(
                    saleId = 0L, productId = prodId, productName = "Oil Can", category = "Grocery",
                    quantity = 3, unitPrice = 100.0, unitCost = 70.0, totalPrice = 300.0, lineTotal = 300.0
                )
            )
        )
        val sale = db.saleDao().getSaleWithItemsById(saleId)!!

        val res = repo.processItemReturn(
            saleId = saleId,
            lineRequests = listOf(
                ReturnsRefundsEngine.ReturnLineRequest(
                    sale.items.first(), 1.0, "pcs", ReturnReasonOption.DAMAGED_PRODUCT,
                    ReturnItemCondition.DEFECTIVE, StockDisposition.NOT_RESTOCKED
                )
            ),
            resolutionType = ReturnResolutionType.CREDIT_ADJUSTMENT,
            operatorName = "Owner",
            operationKey = "op_credit_801"
        )
        assertTrue(res.isSuccess)
        val out = res.getOrThrow()
        assertEquals(100.0, out.salesReturn.salesReturn.creditBalanceReduced, 0.001)
        assertNull(out.refundRecord) // No false cash refund created!
        assertEquals(1000.0, db.masterUpdateDao().getActiveCashSessionSync()!!.expectedClosingCash, 0.001)

        // Verify remaining unpaid due dropped from ₹300 to ₹200
        val allPayments = db.customerPaymentDao().getAllPayments()
        val (_, dueAfter) = SalesReportCalculationEngine.computeSalePaymentStatus(sale, allPayments)
        assertEquals(200.0, dueAfter, 0.001)
    }

    @Test
    fun `proportional loyalty reversal, deactivated product snapshot preservation, and 29-table backup restore`() = runBlocking {
        db.customerDao().insertCustomer(
            CustomerEntity(id = "CUST-L1", name = "Meena", phone = "9000011111", availablePoints = 30, totalSpend = 300.0, totalVisits = 1)
        )
        val prodId = db.productDao().insertProduct(
            ProductEntity(name = "Silk Saree", sku = "SS-1", category = "Apparel", sellingPrice = 100.0, stockQuantity = 10)
        )
        val saleId = repo.processSale(
            sale = testSale(
                receiptNumber = "901",
                subtotal = 300.0,
                totalAmount = 300.0,
                totalCost = 180.0,
                paymentMethod = "CASH",
                customerId = "CUST-L1",
                customerName = "Meena"
            ),
            items = listOf(
                SaleItemEntity(
                    saleId = 0L, productId = prodId, productName = "Silk Saree", category = "Apparel",
                    quantity = 3, unitPrice = 100.0, unitCost = 60.0, totalPrice = 300.0, lineTotal = 300.0
                )
            )
        )
        db.loyaltyDao().insertTransaction(
            LoyaltyTransactionEntity(customerId = "CUST-L1", customerPhone = "9000011111", saleId = saleId, billNumber = "901", points = 30, type = "EARNED", billAmount = 300.0)
        )

        val sale = db.saleDao().getSaleWithItemsById(saleId)!!
        val res = repo.processItemReturn(
            saleId = saleId,
            lineRequests = listOf(
                ReturnsRefundsEngine.ReturnLineRequest(
                    sale.items.first(), 1.0, "pcs", ReturnReasonOption.CUSTOMER_RETURN,
                    ReturnItemCondition.RESALEABLE, StockDisposition.RESTOCKED
                )
            ),
            resolutionType = ReturnResolutionType.REFUND_CASH_NOW,
            operatorName = "Owner",
            operationKey = "op_loy_901"
        )
        assertTrue(res.isSuccess)

        // Proportional 1/3 of 30 points = 10 reversed -> 20 remaining
        assertEquals(20, db.customerDao().getCustomerById("CUST-L1")!!.availablePoints)

        // Deactivate product after return -> historic return snapshot stays intact!
        val prod = db.productDao().getProductById(prodId)!!
        db.productDao().updateProduct(prod.copy(isActive = false))
        val historicReturns = db.returnsRefundsDao().getAllReturnsWithItemsSync()
        assertEquals(1, historicReturns.size)
        assertEquals("Silk Saree", historicReturns.first().items.first().productName)
        assertEquals(100.0, historicReturns.first().items.first().unitPriceSnapshot, 0.001)

        // 29-table AES-256-GCM Encrypted Backup & Atomic Restore round-trip
        val backupRes = repo.createEncryptedFullBackup("StrongPass#2026", context)
        assertTrue(backupRes.isSuccess)
        val envelope = backupRes.getOrThrow().encryptedEnvelope

        // Wipe database completely
        repo.clearAllData()
        assertEquals(0, db.returnsRefundsDao().getAllReturnsWithItemsSync().size)
        assertEquals(0, db.returnsRefundsDao().getAllRefundsSync().size)

        // Restore atomically
        val restoreRes = repo.restoreEncryptedFullBackup(envelope, "StrongPass#2026")
        assertTrue(restoreRes.isSuccess)
        val restoredReturns = db.returnsRefundsDao().getAllReturnsWithItemsSync()
        val restoredRefunds = db.returnsRefundsDao().getAllRefundsSync()
        assertEquals(1, restoredReturns.size)
        assertEquals("RET-901-01", restoredReturns.first().salesReturn.returnNumber)
        assertEquals(1, restoredReturns.first().items.size)
        assertEquals(1, restoredRefunds.size)
        assertEquals("REF-901-01", restoredRefunds.first().refundNumber)
        assertNotNull(db.saleDao().getSaleWithItemsById(saleId))
    }
}
