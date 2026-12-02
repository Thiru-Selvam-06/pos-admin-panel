package com.example

import com.example.data.model.BalanceSheetPeriodMode
import com.example.data.model.BalanceSheetTransactionType
import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.PurchaseEntity
import com.example.data.model.SaleEntity
import com.example.data.model.SaleItemEntity
import com.example.data.model.SaleWithItems
import com.example.data.repository.BalanceSheetEngine
import com.example.data.util.CurrencyFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar

class BalanceSheetUnitTest {

    private fun createSale(
        id: Long,
        receiptNumber: String,
        amount: Double,
        timestamp: Long,
        paymentMethod: String = "CASH",
        status: String = "COMPLETED",
        discountAmount: Double = 0.0,
        cashier: String = "Alex Rivera",
        customerName: String = "Walk-in"
    ): SaleWithItems {
        val sale = SaleEntity(
            id = id,
            receiptNumber = receiptNumber,
            timestamp = timestamp,
            subtotal = amount + discountAmount,
            taxRate = 0.0,
            taxAmount = 0.0,
            discountAmount = discountAmount,
            totalAmount = amount,
            totalCost = amount * 0.6,
            paymentMethod = paymentMethod,
            amountTendered = amount,
            changeGiven = 0.0,
            status = status,
            customerName = customerName,
            cashierName = cashier
        )
        val items = listOf(
            SaleItemEntity(
                id = id * 10,
                saleId = id,
                productId = 1L,
                productName = "Product 1",
                category = "General",
                quantity = 1,
                unitPrice = amount,
                unitCost = amount * 0.6,
                totalPrice = amount
            )
        )
        return SaleWithItems(sale = sale, items = items)
    }

    private fun createPurchase(
        id: Long,
        purchaseNumber: String,
        amount: Double,
        timestamp: Long,
        supplierName: String = "Metro Wholesale",
        notes: String = "Supplies",
        status: String = "FINALIZED"
    ): PurchaseEntity {
        return PurchaseEntity(
            id = id,
            purchaseNumber = purchaseNumber,
            supplierName = supplierName,
            invoiceDate = timestamp,
            taxableAmount = amount,
            totalTax = 0.0,
            totalAmount = amount,
            notes = notes,
            status = status
        )
    }

    private fun createPayment(
        id: Long,
        paymentNumber: String,
        amount: Double,
        timestamp: Long,
        receivedBy: String = "Ravi",
        customerName: String = "Adam",
        paymentMethod: String = "CASH",
        isReversed: Boolean = false,
        refBillNumber: String = ""
    ): CustomerPaymentEntity {
        return CustomerPaymentEntity(
            id = id,
            paymentNumber = paymentNumber,
            customerName = customerName,
            amount = amount,
            paymentMethod = paymentMethod,
            timestamp = timestamp,
            receivedBy = receivedBy,
            isReversed = isReversed,
            referenceBillNumber = refBillNumber
        )
    }

    // 1. Finalized sales included
    @Test
    fun testFinalizedSalesIncluded() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "101", amount = 5000.0, timestamp = t, status = "COMPLETED"),
            createSale(id = 2L, receiptNumber = "102", amount = 3000.0, timestamp = t, status = "FINALIZED")
        )
        val report = BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = sales,
            purchases = emptyList(),
            customerPayments = emptyList(),
            periodMode = BalanceSheetPeriodMode.DAILY,
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )
        assertEquals(8000.0, report.kpi.sales.toDouble(), 0.001)
        assertEquals(2, report.secondary.billCount)
    }

    // 2. Cancelled bills excluded
    @Test
    fun testCancelledBillsExcluded() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "101", amount = 5000.0, timestamp = t, status = "COMPLETED"),
            createSale(id = 2L, receiptNumber = "102", amount = 3000.0, timestamp = t, status = "CANCELLED")
        )
        val report = BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = sales,
            purchases = emptyList(),
            customerPayments = emptyList(),
            periodMode = BalanceSheetPeriodMode.DAILY,
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )
        assertEquals(5000.0, report.kpi.sales.toDouble(), 0.001)
        assertEquals(1, report.secondary.billCount)
    }

    // 3. Draft bills excluded
    @Test
    fun testDraftBillsExcluded() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "101", amount = 4000.0, timestamp = t, status = "COMPLETED"),
            createSale(id = 2L, receiptNumber = "102", amount = 2000.0, timestamp = t, status = "DRAFT")
        )
        val report = BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = sales,
            purchases = emptyList(),
            customerPayments = emptyList(),
            periodMode = BalanceSheetPeriodMode.DAILY,
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )
        assertEquals(4000.0, report.kpi.sales.toDouble(), 0.001)
        assertEquals(1, report.secondary.billCount)
    }

    // 4. Daily filtering
    @Test
    fun testDailyFiltering() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.OCTOBER, 1, 12, 0, 0)
        }
        val oct1 = cal.timeInMillis

        cal.set(2026, Calendar.OCTOBER, 2, 12, 0, 0)
        val oct2 = cal.timeInMillis

        val sales = listOf(
            createSale(id = 1L, receiptNumber = "1", amount = 1000.0, timestamp = oct1),
            createSale(id = 2L, receiptNumber = "2", amount = 2000.0, timestamp = oct2)
        )

        cal.set(2026, Calendar.OCTOBER, 1, 0, 0, 0)
        val s = cal.timeInMillis
        cal.set(2026, Calendar.OCTOBER, 1, 23, 59, 59)
        val e = cal.timeInMillis

        val report = BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = sales,
            purchases = emptyList(),
            customerPayments = emptyList(),
            periodMode = BalanceSheetPeriodMode.DAILY,
            startTime = s,
            endTime = e,
            periodLabel = "01 Oct 2026",
            formattedDateRange = "01 Oct 2026"
        )
        assertEquals(1000.0, report.kpi.sales.toDouble(), 0.001)
        assertEquals(1, report.secondary.billCount)
    }

    // 5. Monthly filtering
    @Test
    fun testMonthlyFiltering() {
        val cal = Calendar.getInstance()
        cal.set(2026, Calendar.SEPTEMBER, 15, 12, 0, 0)
        val sepTime = cal.timeInMillis

        cal.set(2026, Calendar.OCTOBER, 15, 12, 0, 0)
        val octTime = cal.timeInMillis

        val sales = listOf(
            createSale(id = 1L, receiptNumber = "1", amount = 5000.0, timestamp = sepTime),
            createSale(id = 2L, receiptNumber = "2", amount = 3000.0, timestamp = octTime)
        )

        cal.set(2026, Calendar.SEPTEMBER, 1, 0, 0, 0)
        val s = cal.timeInMillis
        cal.set(2026, Calendar.SEPTEMBER, 30, 23, 59, 59)
        val e = cal.timeInMillis

        val report = BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = sales,
            purchases = emptyList(),
            customerPayments = emptyList(),
            periodMode = BalanceSheetPeriodMode.MONTHLY,
            startTime = s,
            endTime = e,
            periodLabel = "September 2026",
            formattedDateRange = "01 Sep 2026 – 30 Sep 2026"
        )
        assertEquals(5000.0, report.kpi.sales.toDouble(), 0.001)
    }

    // 6. Yearly filtering
    @Test
    fun testYearlyFiltering() {
        val cal = Calendar.getInstance()
        cal.set(2025, Calendar.DECEMBER, 31, 12, 0, 0)
        val y2025 = cal.timeInMillis

        cal.set(2026, Calendar.JUNE, 15, 12, 0, 0)
        val y2026 = cal.timeInMillis

        val sales = listOf(
            createSale(id = 1L, receiptNumber = "1", amount = 2000.0, timestamp = y2025),
            createSale(id = 2L, receiptNumber = "2", amount = 8000.0, timestamp = y2026)
        )

        cal.set(2026, Calendar.JANUARY, 1, 0, 0, 0)
        val s = cal.timeInMillis
        cal.set(2026, Calendar.DECEMBER, 31, 23, 59, 59)
        val e = cal.timeInMillis

        val report = BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = sales,
            purchases = emptyList(),
            customerPayments = emptyList(),
            periodMode = BalanceSheetPeriodMode.YEARLY,
            startTime = s,
            endTime = e,
            periodLabel = "2026",
            formattedDateRange = "01 Jan 2026 – 31 Dec 2026"
        )
        assertEquals(8000.0, report.kpi.sales.toDouble(), 0.001)
    }

    // 7. Date boundary inclusion
    @Test
    fun testDateBoundaryInclusion() {
        val start = 1000L
        val end = 5000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "1", amount = 1000.0, timestamp = start),
            createSale(id = 2L, receiptNumber = "2", amount = 2000.0, timestamp = 3000L),
            createSale(id = 3L, receiptNumber = "3", amount = 3000.0, timestamp = end),
            createSale(id = 4L, receiptNumber = "4", amount = 9999.0, timestamp = end + 1L),
            createSale(id = 5L, receiptNumber = "5", amount = 9999.0, timestamp = start - 1L)
        )
        val report = BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = sales,
            purchases = emptyList(),
            customerPayments = emptyList(),
            periodMode = BalanceSheetPeriodMode.DAILY,
            startTime = start,
            endTime = end,
            periodLabel = "Custom",
            formattedDateRange = "Range"
        )
        assertEquals(6000.0, report.kpi.sales.toDouble(), 0.001)
        assertEquals(3, report.secondary.billCount)
    }

    // 8. Expense aggregation
    @Test
    fun testExpenseAggregation() {
        val t = 1000000L
        val purchases = listOf(
            createPurchase(id = 1L, purchaseNumber = "EXP-1", amount = 1500.0, timestamp = t, status = "FINALIZED"),
            createPurchase(id = 2L, purchaseNumber = "EXP-2", amount = 2500.0, timestamp = t, status = "FINALIZED"),
            createPurchase(id = 3L, purchaseNumber = "EXP-3", amount = 4000.0, timestamp = t, status = "CANCELLED")
        )
        val report = BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = emptyList(),
            purchases = purchases,
            customerPayments = emptyList(),
            periodMode = BalanceSheetPeriodMode.DAILY,
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )
        assertEquals(4000.0, report.kpi.expenses.toDouble(), 0.001)
    }

    // 9. Net Position = Sales - Expenses
    @Test
    fun testNetPositionFormula() {
        val t = 1000000L
        val sales = listOf(createSale(id = 1L, receiptNumber = "1", amount = 98028.0, timestamp = t))
        val purchases = listOf(createPurchase(id = 1L, purchaseNumber = "E-1", amount = 14500.0, timestamp = t))

        val report = BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = sales,
            purchases = purchases,
            customerPayments = emptyList(),
            periodMode = BalanceSheetPeriodMode.MONTHLY,
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "September",
            formattedDateRange = "Sep"
        )
        assertEquals(98028.0, report.kpi.sales.toDouble(), 0.001)
        assertEquals(14500.0, report.kpi.expenses.toDouble(), 0.001)
        assertEquals(83528.0, report.kpi.netPosition.toDouble(), 0.001)
    }

    // 10. Credit sale counted once as Sales
    @Test
    fun testCreditSaleCountedOnceAsSales() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "182", amount = 3850.0, timestamp = t, paymentMethod = "CREDIT")
        )
        val report = BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = sales,
            purchases = emptyList(),
            customerPayments = emptyList(),
            periodMode = BalanceSheetPeriodMode.DAILY,
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )
        assertEquals(3850.0, report.kpi.sales.toDouble(), 0.001)
        assertEquals(0.0, report.kpi.cashCollected.toDouble(), 0.001)
        assertEquals(3850.0, report.secondary.outstandingCredit.toDouble(), 0.001)
    }

    // 11. Later credit settlement not counted as new Sales
    @Test
    fun testLaterCreditSettlementNotCountedAsNewSales() {
        val tSale = 1000000L
        val tPay = 2000000L

        val sales = listOf(
            createSale(id = 1L, receiptNumber = "182", amount = 3850.0, timestamp = tSale, paymentMethod = "CREDIT")
        )
        val payments = listOf(
            createPayment(id = 1L, paymentNumber = "PAY-1", amount = 1000.0, timestamp = tPay)
        )

        // Settle in period 2 (where no new sales happened)
        val report = BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = sales,
            purchases = emptyList(),
            customerPayments = payments,
            periodMode = BalanceSheetPeriodMode.DAILY,
            startTime = 1500000L,
            endTime = 2500000L,
            periodLabel = "Later Period",
            formattedDateRange = "Later"
        )
        assertEquals(0.0, report.kpi.sales.toDouble(), 0.001)
        assertEquals(1000.0, report.kpi.cashCollected.toDouble(), 0.001)
        assertEquals(1000.0, report.secondary.creditCollectedAmount.toDouble(), 0.001)
    }

    // 12. Credit settlement increases Cash Collected
    @Test
    fun testCreditSettlementIncreasesCashCollected() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "1", amount = 2000.0, timestamp = t, paymentMethod = "CASH"),
            createSale(id = 2L, receiptNumber = "2", amount = 3000.0, timestamp = t, paymentMethod = "CREDIT")
        )
        val payments = listOf(
            createPayment(id = 1L, paymentNumber = "PAY-1", amount = 1500.0, timestamp = t)
        )

        val report = BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = sales,
            purchases = emptyList(),
            customerPayments = payments,
            periodMode = BalanceSheetPeriodMode.DAILY,
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )
        assertEquals(5000.0, report.kpi.sales.toDouble(), 0.001)
        // Cash collected = immediate sales cash (2000) + settlement (1500) = 3500
        assertEquals(3500.0, report.kpi.cashCollected.toDouble(), 0.001)
    }

    // 13. Outstanding credit calculation
    @Test
    fun testOutstandingCreditCalculation() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "1", amount = 8616.0, timestamp = t, paymentMethod = "CREDIT")
        )
        val payments = listOf(
            createPayment(id = 1L, paymentNumber = "PAY-1", amount = 3850.0, timestamp = t)
        )

        val report = BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = sales,
            purchases = emptyList(),
            customerPayments = payments,
            periodMode = BalanceSheetPeriodMode.MONTHLY,
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Sep",
            formattedDateRange = "Sep"
        )
        assertEquals(8616.0, report.secondary.creditSalesAmount.toDouble(), 0.001)
        assertEquals(3850.0, report.secondary.creditCollectedAmount.toDouble(), 0.001)
        assertEquals(4766.0, report.secondary.outstandingCredit.toDouble(), 0.001)
    }

    // 14. Discounts calculation
    @Test
    fun testDiscountsCalculation() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "1", amount = 950.0, timestamp = t, discountAmount = 50.0),
            createSale(id = 2L, receiptNumber = "2", amount = 1700.0, timestamp = t, discountAmount = 300.0)
        )
        val report = BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = sales,
            purchases = emptyList(),
            customerPayments = emptyList(),
            periodMode = BalanceSheetPeriodMode.DAILY,
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )
        assertEquals(350.0, report.secondary.totalDiscounts.toDouble(), 0.001)
    }

    // 15. Multiple payment methods (Cash, UPI, Card, Bank Transfer)
    @Test
    fun testMultiplePaymentMethods() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "1", amount = 1000.0, timestamp = t, paymentMethod = "CASH"),
            createSale(id = 2L, receiptNumber = "2", amount = 2000.0, timestamp = t, paymentMethod = "UPI"),
            createSale(id = 3L, receiptNumber = "3", amount = 3000.0, timestamp = t, paymentMethod = "CARD"),
            createSale(id = 4L, receiptNumber = "4", amount = 4000.0, timestamp = t, paymentMethod = "BANK_TRANSFER"),
            createSale(id = 5L, receiptNumber = "5", amount = 5000.0, timestamp = t, paymentMethod = "CREDIT")
        )
        val report = BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = sales,
            purchases = emptyList(),
            customerPayments = emptyList(),
            periodMode = BalanceSheetPeriodMode.DAILY,
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )
        assertEquals(15000.0, report.kpi.sales.toDouble(), 0.001)
        assertEquals(10000.0, report.kpi.cashCollected.toDouble(), 0.001)
        assertEquals(5000.0, report.secondary.creditSalesAmount.toDouble(), 0.001)
    }

    // 16. Reversed payment handling
    @Test
    fun testReversedPaymentHandling() {
        val t = 1000000L
        val payments = listOf(
            createPayment(id = 1L, paymentNumber = "PAY-1", amount = 1200.0, timestamp = t, isReversed = false),
            createPayment(id = 2L, paymentNumber = "PAY-2", amount = 800.0, timestamp = t, isReversed = true)
        )
        val report = BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = emptyList(),
            purchases = emptyList(),
            customerPayments = payments,
            periodMode = BalanceSheetPeriodMode.DAILY,
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )
        assertEquals(1200.0, report.kpi.cashCollected.toDouble(), 0.001)
        assertEquals(1200.0, report.secondary.creditCollectedAmount.toDouble(), 0.001)
        assertEquals(1, report.transactions.size)
    }

    // 17. Bill drill-down ID mapping
    @Test
    fun testBillDrillDownIdMapping() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 42L, receiptNumber = "147", amount = 400.0, timestamp = t, paymentMethod = "CASH")
        )
        val report = BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = sales,
            purchases = emptyList(),
            customerPayments = emptyList(),
            periodMode = BalanceSheetPeriodMode.DAILY,
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )
        val tx = report.transactions.find { it.rawId == 42L }
        assertNotNull(tx)
        assertEquals("sale_42", tx!!.id)
        assertEquals(BalanceSheetTransactionType.SALES, tx.type)
        assertEquals(42L, tx.originalSaleWithItems?.sale?.id)
    }

    // 18. Expense drill-down ID mapping
    @Test
    fun testExpenseDrillDownIdMapping() {
        val t = 1000000L
        val purchases = listOf(
            createPurchase(id = 21L, purchaseNumber = "EXP-021", amount = 850.0, timestamp = t, notes = "Supplies")
        )
        val report = BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = emptyList(),
            purchases = purchases,
            customerPayments = emptyList(),
            periodMode = BalanceSheetPeriodMode.DAILY,
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )
        val tx = report.transactions.find { it.rawId == 21L }
        assertNotNull(tx)
        assertEquals("purchase_21", tx!!.id)
        assertEquals(BalanceSheetTransactionType.EXPENSES, tx.type)
        assertEquals(21L, tx.originalPurchase?.id)
    }

    // 19. Empty state
    @Test
    fun testEmptyState() {
        val report = BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = emptyList(),
            purchases = emptyList(),
            customerPayments = emptyList(),
            periodMode = BalanceSheetPeriodMode.DAILY,
            startTime = 0L,
            endTime = 1000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )
        assertFalse(report.hasData)
        assertEquals(0.0, report.kpi.sales.toDouble(), 0.001)
        assertEquals(0.0, report.kpi.expenses.toDouble(), 0.001)
        assertEquals(0.0, report.kpi.netPosition.toDouble(), 0.001)
        assertEquals(0, report.secondary.billCount)
    }

    // 20. Indian currency formatting
    @Test
    fun testIndianCurrencyFormatting() {
        assertEquals("₹0.00", CurrencyFormatter.formatInr(0.0))
        assertEquals("₹50.00", CurrencyFormatter.formatInr(50.0))
        assertEquals("₹1,250.00", CurrencyFormatter.formatInr(1250.0))
        assertEquals("₹27,500.00", CurrencyFormatter.formatInr(27500.0))
        assertEquals("₹98,028.00", CurrencyFormatter.formatInr(98028.0))
        assertEquals("₹1,42,519.40", CurrencyFormatter.formatInr(142519.40))
        assertEquals("-₹850.00", CurrencyFormatter.formatInr(-850.0))
    }

    // 21. Yearly month aggregation
    @Test
    fun testYearlyMonthAggregation() {
        val cal = Calendar.getInstance()
        cal.set(2026, Calendar.JANUARY, 10, 10, 0, 0)
        val janTime = cal.timeInMillis

        cal.set(2026, Calendar.FEBRUARY, 14, 10, 0, 0)
        val febTime = cal.timeInMillis

        val sales = listOf(
            createSale(id = 1L, receiptNumber = "1", amount = 82500.0, timestamp = janTime),
            createSale(id = 2L, receiptNumber = "2", amount = 94200.0, timestamp = febTime)
        )
        val purchases = listOf(
            createPurchase(id = 1L, purchaseNumber = "E-1", amount = 11200.0, timestamp = janTime),
            createPurchase(id = 2L, purchaseNumber = "E-2", amount = 14800.0, timestamp = febTime)
        )

        cal.set(2026, Calendar.JANUARY, 1, 0, 0, 0)
        val s = cal.timeInMillis
        cal.set(2026, Calendar.DECEMBER, 31, 23, 59, 59)
        val e = cal.timeInMillis

        val report = BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = sales,
            purchases = purchases,
            customerPayments = emptyList(),
            periodMode = BalanceSheetPeriodMode.YEARLY,
            startTime = s,
            endTime = e,
            periodLabel = "2026",
            formattedDateRange = "2026"
        )

        assertEquals(12, report.yearlyMonthItems.size)
        val jan = report.yearlyMonthItems[0]
        val feb = report.yearlyMonthItems[1]

        assertEquals("January", jan.monthName)
        assertEquals(82500.0, jan.sales.toDouble(), 0.001)
        assertEquals(11200.0, jan.expenses.toDouble(), 0.001)
        assertEquals(71300.0, jan.netPosition.toDouble(), 0.001)

        assertEquals("February", feb.monthName)
        assertEquals(94200.0, feb.sales.toDouble(), 0.001)
        assertEquals(14800.0, feb.expenses.toDouble(), 0.001)
        assertEquals(79400.0, feb.netPosition.toDouble(), 0.001)
    }

    // 22. Totals reconcile with source transactions
    @Test
    fun testTotalsReconcileWithSourceTransactions() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "1", amount = 15000.0, timestamp = t, paymentMethod = "CASH"),
            createSale(id = 2L, receiptNumber = "2", amount = 10000.0, timestamp = t, paymentMethod = "CREDIT"),
            createSale(id = 3L, receiptNumber = "3", amount = 5000.0, timestamp = t, paymentMethod = "UPI")
        )
        val purchases = listOf(
            createPurchase(id = 1L, purchaseNumber = "E-1", amount = 4000.0, timestamp = t),
            createPurchase(id = 2L, purchaseNumber = "E-2", amount = 2000.0, timestamp = t)
        )
        val payments = listOf(
            createPayment(id = 1L, paymentNumber = "P-1", amount = 3000.0, timestamp = t)
        )

        val report = BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = sales,
            purchases = purchases,
            customerPayments = payments,
            periodMode = BalanceSheetPeriodMode.DAILY,
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )

        val txSalesSum = report.transactions
            .filter { it.type == BalanceSheetTransactionType.SALES || it.type == BalanceSheetTransactionType.CREDIT }
            .sumOf { it.amount.toDouble() }
        val txExpensesSum = report.transactions
            .filter { it.type == BalanceSheetTransactionType.EXPENSES }
            .sumOf { it.amount.toDouble() }
        val txCollectionsSum = report.transactions
            .filter { it.type == BalanceSheetTransactionType.COLLECTIONS }
            .sumOf { it.amount.toDouble() }

        assertEquals(report.kpi.sales.toDouble(), txSalesSum, 0.001)
        assertEquals(report.kpi.expenses.toDouble(), txExpensesSum, 0.001)
        assertEquals(report.secondary.creditCollectedAmount.toDouble(), txCollectionsSum, 0.001)
        assertEquals(report.kpi.netPosition.toDouble(), txSalesSum - txExpensesSum, 0.001)
    }
}
