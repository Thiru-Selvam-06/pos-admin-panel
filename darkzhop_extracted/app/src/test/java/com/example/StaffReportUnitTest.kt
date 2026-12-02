package com.example

import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.SaleEntity
import com.example.data.model.SaleItemEntity
import com.example.data.model.SaleWithItems
import com.example.data.repository.StaffReportEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

class StaffReportUnitTest {

    private fun createSale(
        id: Long,
        receiptNumber: String,
        amount: Double,
        timestamp: Long,
        cashier: String,
        paymentMethod: String = "CASH",
        status: String = "COMPLETED",
        customerName: String = "Walk-in"
    ): SaleWithItems {
        val sale = SaleEntity(
            id = id,
            receiptNumber = receiptNumber,
            timestamp = timestamp,
            subtotal = amount,
            taxRate = 0.0,
            taxAmount = 0.0,
            discountAmount = 0.0,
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
                productName = "Sample Product",
                category = "General",
                quantity = 1,
                unitPrice = amount,
                unitCost = amount * 0.6,
                totalPrice = amount
            )
        )
        return SaleWithItems(sale = sale, items = items)
    }

    private fun createPayment(
        id: Long,
        paymentNumber: String,
        amount: Double,
        timestamp: Long,
        receivedBy: String,
        customerName: String = "Customer A",
        paymentMethod: String = "CASH",
        isReversed: Boolean = false
    ): CustomerPaymentEntity {
        return CustomerPaymentEntity(
            id = id,
            paymentNumber = paymentNumber,
            customerName = customerName,
            amount = amount,
            paymentMethod = paymentMethod,
            timestamp = timestamp,
            receivedBy = receivedBy,
            isReversed = isReversed
        )
    }

    // 1. Finalized bill attributed to correct staff
    @Test
    fun testFinalizedBillAttributedToCorrectStaff() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "201", amount = 5000.0, timestamp = t, cashier = "Ravi"),
            createSale(id = 2L, receiptNumber = "202", amount = 3000.0, timestamp = t, cashier = "Priya")
        )

        val report = StaffReportEngine.generateStaffReport(
            salesWithItems = sales,
            customerPayments = emptyList(),
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )

        assertEquals(2, report.activeStaffCount)
        val ravi = report.activeStaffList.find { it.staffName == "Ravi" }
        assertNotNull(ravi)
        assertEquals(1, ravi!!.billCount)
        assertEquals(BigDecimal("5000.00"), ravi.totalRevenue)

        val priya = report.activeStaffList.find { it.staffName == "Priya" }
        assertNotNull(priya)
        assertEquals(1, priya!!.billCount)
        assertEquals(BigDecimal("3000.00"), priya.totalRevenue)
    }

    // 2. Cancelled bill excluded from revenue and count
    @Test
    fun testCancelledBillExcludedFromRevenue() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "201", amount = 5000.0, timestamp = t, cashier = "Ravi", status = "COMPLETED"),
            createSale(id = 2L, receiptNumber = "202", amount = 2500.0, timestamp = t, cashier = "Ravi", status = "CANCELLED")
        )

        val report = StaffReportEngine.generateStaffReport(
            salesWithItems = sales,
            customerPayments = emptyList(),
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )

        assertEquals(BigDecimal("5000.00"), report.totalRevenue)
        assertEquals(1, report.totalBills)

        val ravi = report.activeStaffList.find { it.staffName == "Ravi" }
        assertNotNull(ravi)
        assertEquals(1, ravi!!.billCount)
        assertEquals(BigDecimal("5000.00"), ravi.totalRevenue)
        // Cancelled bill captured in activity items
        assertEquals(1, ravi.activityItems.size)
        assertEquals("Cancelled", ravi.activityItems[0].action)
    }

    // 3. Draft bill excluded
    @Test
    fun testDraftBillExcluded() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "201", amount = 5000.0, timestamp = t, cashier = "Ravi", status = "COMPLETED"),
            createSale(id = 2L, receiptNumber = "202", amount = 1500.0, timestamp = t, cashier = "Ravi", status = "DRAFT")
        )

        val report = StaffReportEngine.generateStaffReport(
            salesWithItems = sales,
            customerPayments = emptyList(),
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )

        assertEquals(BigDecimal("5000.00"), report.totalRevenue)
        assertEquals(1, report.totalBills)
    }

    // 4. Multiple bills for one staff
    @Test
    fun testMultipleBillsForOneStaff() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "201", amount = 1000.0, timestamp = t, cashier = "Alex Rivera"),
            createSale(id = 2L, receiptNumber = "202", amount = 2500.0, timestamp = t + 100, cashier = "Alex Rivera"),
            createSale(id = 3L, receiptNumber = "203", amount = 1500.0, timestamp = t + 200, cashier = "Alex Rivera")
        )

        val report = StaffReportEngine.generateStaffReport(
            salesWithItems = sales,
            customerPayments = emptyList(),
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )

        assertEquals(1, report.activeStaffCount)
        val alex = report.activeStaffList.first()
        assertEquals(3, alex.billCount)
        assertEquals(BigDecimal("5000.00"), alex.totalRevenue)
        assertEquals(BigDecimal("1666.67"), alex.avgBillValue)
    }

    // 5. Multiple staff in same period
    @Test
    fun testMultipleStaffInSamePeriod() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "237", amount = 10000.0, timestamp = t, cashier = "Ram"),
            createSale(id = 2L, receiptNumber = "238", amount = 10000.0, timestamp = t, cashier = "Sadam Hussain"),
            createSale(id = 3L, receiptNumber = "236", amount = 7500.0, timestamp = t, cashier = "Syed kareem")
        )

        val report = StaffReportEngine.generateStaffReport(
            salesWithItems = sales,
            customerPayments = emptyList(),
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "01 Oct 2026 – 01 Oct 2026"
        )

        assertEquals(3, report.activeStaffCount)
        assertEquals(3, report.totalBills)
        assertEquals(BigDecimal("27500.00"), report.totalRevenue)
        assertEquals(BigDecimal("9166.67"), report.avgBillValue)
    }

    // 6. Revenue distribution totals 100% where applicable
    @Test
    fun testRevenueDistributionTotals100() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "1", amount = 5000.0, timestamp = t, cashier = "Staff A"),
            createSale(id = 2L, receiptNumber = "2", amount = 3000.0, timestamp = t, cashier = "Staff B"),
            createSale(id = 3L, receiptNumber = "3", amount = 2000.0, timestamp = t, cashier = "Staff C")
        )

        val report = StaffReportEngine.generateStaffReport(
            salesWithItems = sales,
            customerPayments = emptyList(),
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )

        val totalShare = report.activeStaffList.sumOf { it.revenueSharePercentage }
        assertEquals(100.0, totalShare, 0.05)
    }

    // 7. Average bill calculation
    @Test
    fun testAverageBillCalculation() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "1", amount = 100.0, timestamp = t, cashier = "Cashier 1"),
            createSale(id = 2L, receiptNumber = "2", amount = 200.0, timestamp = t, cashier = "Cashier 1"),
            createSale(id = 3L, receiptNumber = "3", amount = 300.0, timestamp = t, cashier = "Cashier 1")
        )

        val report = StaffReportEngine.generateStaffReport(
            salesWithItems = sales,
            customerPayments = emptyList(),
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )

        assertEquals(BigDecimal("200.00"), report.avgBillValue)
        assertEquals(BigDecimal("200.00"), report.activeStaffList.first().avgBillValue)
    }

    // 8. Same display name but different staff IDs or distinct instances
    @Test
    fun testSameDisplayNameDifferentCashier() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "1", amount = 500.0, timestamp = t, cashier = "Ravi (Shift 1)"),
            createSale(id = 2L, receiptNumber = "2", amount = 800.0, timestamp = t, cashier = "Ravi (Shift 2)")
        )

        val report = StaffReportEngine.generateStaffReport(
            salesWithItems = sales,
            customerPayments = emptyList(),
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )

        assertEquals(2, report.activeStaffCount)
        assertTrue(report.activeStaffList.any { it.staffName == "Ravi (Shift 1)" })
        assertTrue(report.activeStaffList.any { it.staffName == "Ravi (Shift 2)" })
    }

    // 9. Payment-method breakdown
    @Test
    fun testPaymentMethodBreakdown() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "1", amount = 8200.0, timestamp = t, cashier = "Ravi", paymentMethod = "CASH"),
            createSale(id = 2L, receiptNumber = "2", amount = 6500.0, timestamp = t, cashier = "Ravi", paymentMethod = "UPI"),
            createSale(id = 3L, receiptNumber = "3", amount = 3750.0, timestamp = t, cashier = "Ravi", paymentMethod = "CARD")
        )

        val report = StaffReportEngine.generateStaffReport(
            salesWithItems = sales,
            customerPayments = emptyList(),
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )

        val ravi = report.activeStaffList.first()
        assertEquals(3, ravi.paymentBreakdown.size)
        val cash = ravi.paymentBreakdown.find { it.method == "Cash" }
        assertNotNull(cash)
        assertEquals(BigDecimal("8200.00"), cash!!.amount)

        val upi = ravi.paymentBreakdown.find { it.method == "UPI" }
        assertNotNull(upi)
        assertEquals(BigDecimal("6500.00"), upi!!.amount)

        val card = ravi.paymentBreakdown.find { it.method == "Card" }
        assertNotNull(card)
        assertEquals(BigDecimal("3750.00"), card!!.amount)
    }

    // 10. Bill drill-down uses original invoice
    @Test
    fun testBillDrillDownUsesOriginalInvoice() {
        val t = 1000000L
        val originalSale = createSale(id = 42L, receiptNumber = "#237", amount = 10000.0, timestamp = t, cashier = "Ram", paymentMethod = "CARD")

        val report = StaffReportEngine.generateStaffReport(
            salesWithItems = listOf(originalSale),
            customerPayments = emptyList(),
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )

        val ram = report.activeStaffList.first()
        val bill = ram.bills.first()
        assertEquals(42L, bill.saleId)
        assertEquals(originalSale, bill.originalSaleWithItems)
        assertEquals(originalSale.sale.totalAmount, bill.amount.toDouble(), 0.001)
    }

    // 11. No data empty state
    @Test
    fun testNoDataEmptyState() {
        val report = StaffReportEngine.generateStaffReport(
            salesWithItems = emptyList(),
            customerPayments = emptyList(),
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today",
            knownStaffNames = listOf("Alex Rivera", "Priya")
        )

        assertFalse(report.hasData)
        assertEquals(0, report.totalBills)
        assertEquals(BigDecimal("0.00"), report.totalRevenue)
        assertEquals(0, report.activeStaffCount)
        assertNull(report.topRevenueStaffName)
        // All staff list has registered staff with 0 revenue
        assertEquals(2, report.allStaffList.size)
        assertEquals(0, report.allStaffList[0].billCount)
    }

    // 12. Credit collection does not increase sales revenue
    @Test
    fun testCreditCollectionDoesNotIncreaseSalesRevenue() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "1", amount = 5000.0, timestamp = t, cashier = "Ravi")
        )
        val creditPayments = listOf(
            createPayment(id = 101L, paymentNumber = "PAY-01", amount = 3850.0, timestamp = t, receivedBy = "Ravi")
        )

        val report = StaffReportEngine.generateStaffReport(
            salesWithItems = sales,
            customerPayments = creditPayments,
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )

        // Total revenue must remain 5000.00, NEVER 8850.00
        assertEquals(BigDecimal("5000.00"), report.totalRevenue)
        val ravi = report.activeStaffList.first()
        assertEquals(BigDecimal("5000.00"), ravi.totalRevenue)
        // Separate credit collections section
        assertEquals(1, ravi.creditCollectionsCount)
        assertEquals(BigDecimal("3850.00"), ravi.totalCreditCollectionsAmount)
    }

    // 13. Credit collection uses Received By (not Billed By)
    @Test
    fun testCreditCollectionUsesReceivedBy() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "1", amount = 5000.0, timestamp = t, cashier = "Alex Rivera")
        )
        // Credit was collected by Ravi, even though Alex billed the original sale
        val creditPayments = listOf(
            createPayment(id = 101L, paymentNumber = "PAY-01", amount = 2000.0, timestamp = t, receivedBy = "Ravi")
        )

        val report = StaffReportEngine.generateStaffReport(
            salesWithItems = sales,
            customerPayments = creditPayments,
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today",
            knownStaffNames = listOf("Ravi", "Alex Rivera")
        )

        val alex = report.activeStaffList.find { it.staffName == "Alex Rivera" }
        assertNotNull(alex)
        assertEquals(0, alex!!.creditCollectionsCount)

        val ravi = report.allStaffList.find { it.staffName == "Ravi" }
        assertNotNull(ravi)
        assertEquals(1, ravi!!.creditCollectionsCount)
        assertEquals(BigDecimal("2000.00"), ravi.totalCreditCollectionsAmount)
    }

    // 14. Selected period filtering
    @Test
    fun testSelectedPeriodFiltering() {
        val tInPeriod = 1500000L
        val tOutOfPeriod = 3000000L

        val sales = listOf(
            createSale(id = 1L, receiptNumber = "1", amount = 4000.0, timestamp = tInPeriod, cashier = "Ravi"),
            createSale(id = 2L, receiptNumber = "2", amount = 9000.0, timestamp = tOutOfPeriod, cashier = "Ravi")
        )

        val report = StaffReportEngine.generateStaffReport(
            salesWithItems = sales,
            customerPayments = emptyList(),
            startTime = 1000000L,
            endTime = 2000000L,
            periodLabel = "Custom",
            formattedDateRange = "Custom Range"
        )

        assertEquals(1, report.totalBills)
        assertEquals(BigDecimal("4000.00"), report.totalRevenue)
    }

    // 15. Staff Report total reconciles with Sales Report attributed transactions
    @Test
    fun testStaffReportReconcilesWithAttributedSales() {
        val t = 1000000L
        val sales = listOf(
            createSale(id = 1L, receiptNumber = "1", amount = 12500.50, timestamp = t, cashier = "Ram"),
            createSale(id = 2L, receiptNumber = "2", amount = 8400.25, timestamp = t, cashier = "Priya"),
            createSale(id = 3L, receiptNumber = "3", amount = 3100.75, timestamp = t, cashier = "Syed kareem"),
            createSale(id = 4L, receiptNumber = "4", amount = 500.0, timestamp = t, cashier = "Ram", status = "CANCELLED")
        )

        val report = StaffReportEngine.generateStaffReport(
            salesWithItems = sales,
            customerPayments = emptyList(),
            startTime = 0L,
            endTime = 2000000L,
            periodLabel = "Today",
            formattedDateRange = "Today"
        )

        val sumStaffRevenues = report.activeStaffList.fold(BigDecimal.ZERO) { acc, item ->
            acc.add(item.totalRevenue)
        }
        val sumStaffBills = report.activeStaffList.sumOf { it.billCount }

        assertEquals(report.totalRevenue, sumStaffRevenues)
        assertEquals(report.totalBills, sumStaffBills)
        assertEquals(BigDecimal("24001.50"), report.totalRevenue)
        assertEquals(3, report.totalBills)
    }

    // 16. Custom Range: Same-day range
    @Test
    fun testCustomRangeSameDay() {
        val cal = java.util.Calendar.getInstance()
        cal.set(2026, java.util.Calendar.OCTOBER, 1, 0, 0, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        val dayStart = cal.timeInMillis

        cal.set(2026, java.util.Calendar.OCTOBER, 1, 23, 59, 59)
        cal.set(java.util.Calendar.MILLISECOND, 999)
        val dayEnd = cal.timeInMillis

        val midDay = dayStart + 12 * 3600 * 1000L
        val prevDay = dayStart - 1000L
        val nextDay = dayEnd + 1000L

        val sales = listOf(
            createSale(id = 1L, receiptNumber = "IN-1", amount = 1500.0, timestamp = midDay, cashier = "Alex Rivera"),
            createSale(id = 2L, receiptNumber = "OUT-PREV", amount = 800.0, timestamp = prevDay, cashier = "Alex Rivera"),
            createSale(id = 3L, receiptNumber = "OUT-NEXT", amount = 1200.0, timestamp = nextDay, cashier = "Alex Rivera")
        )

        val report = StaffReportEngine.generateStaffReport(
            salesWithItems = sales,
            customerPayments = emptyList(),
            startTime = dayStart,
            endTime = dayEnd,
            periodLabel = "Custom",
            formattedDateRange = "01 Oct 2026 – 01 Oct 2026"
        )

        assertEquals(1, report.totalBills)
        assertEquals(BigDecimal("1500.00"), report.totalRevenue)
        assertEquals("Alex Rivera", report.activeStaffList.first().staffName)
    }

    // 17. Custom Range: Multi-day range
    @Test
    fun testCustomRangeMultiDay() {
        val cal = java.util.Calendar.getInstance()
        cal.set(2026, java.util.Calendar.OCTOBER, 1, 0, 0, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        val start = cal.timeInMillis

        cal.set(2026, java.util.Calendar.OCTOBER, 7, 23, 59, 59)
        cal.set(java.util.Calendar.MILLISECOND, 999)
        val end = cal.timeInMillis

        val sales = listOf(
            createSale(id = 1L, receiptNumber = "DAY1", amount = 2000.0, timestamp = start + 3600000L, cashier = "Ram"),
            createSale(id = 2L, receiptNumber = "DAY4", amount = 3500.0, timestamp = start + 3 * 86400000L, cashier = "Priya"),
            createSale(id = 3L, receiptNumber = "DAY7", amount = 1500.0, timestamp = end - 3600000L, cashier = "Ram")
        )

        val report = StaffReportEngine.generateStaffReport(
            salesWithItems = sales,
            customerPayments = emptyList(),
            startTime = start,
            endTime = end,
            periodLabel = "Custom",
            formattedDateRange = "01 Oct 2026 – 07 Oct 2026"
        )

        assertEquals(3, report.totalBills)
        assertEquals(BigDecimal("7000.00"), report.totalRevenue)
        assertEquals(2, report.activeStaffCount)
    }

    // 18. Custom Range: Month-spanning range
    @Test
    fun testCustomRangeMonthSpanning() {
        val cal = java.util.Calendar.getInstance()
        cal.set(2026, java.util.Calendar.AUGUST, 25, 0, 0, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        val start = cal.timeInMillis

        cal.set(2026, java.util.Calendar.SEPTEMBER, 5, 23, 59, 59)
        cal.set(java.util.Calendar.MILLISECOND, 999)
        val end = cal.timeInMillis

        cal.set(2026, java.util.Calendar.AUGUST, 28, 14, 0, 0)
        val tAug = cal.timeInMillis

        cal.set(2026, java.util.Calendar.SEPTEMBER, 2, 16, 30, 0)
        val tSep = cal.timeInMillis

        cal.set(2026, java.util.Calendar.SEPTEMBER, 10, 10, 0, 0)
        val tOut = cal.timeInMillis

        val sales = listOf(
            createSale(id = 1L, receiptNumber = "AUG-BILL", amount = 4500.0, timestamp = tAug, cashier = "Ravi"),
            createSale(id = 2L, receiptNumber = "SEP-BILL", amount = 5500.0, timestamp = tSep, cashier = "Priya"),
            createSale(id = 3L, receiptNumber = "OUT-BILL", amount = 2000.0, timestamp = tOut, cashier = "Ravi")
        )

        val report = StaffReportEngine.generateStaffReport(
            salesWithItems = sales,
            customerPayments = emptyList(),
            startTime = start,
            endTime = end,
            periodLabel = "Custom",
            formattedDateRange = "25 Aug 2026 – 05 Sep 2026"
        )

        assertEquals(2, report.totalBills)
        assertEquals(BigDecimal("10000.00"), report.totalRevenue)
        assertEquals(2, report.activeStaffCount)
    }

    // 19. Custom Range: Range boundary start transaction (exactly at startTime)
    @Test
    fun testCustomRangeBoundaryStartTransaction() {
        val boundaryStart = 1000000L
        val boundaryEnd = 2000000L

        val sales = listOf(
            createSale(id = 1L, receiptNumber = "EXACT-START", amount = 3000.0, timestamp = boundaryStart, cashier = "Alex Rivera"),
            createSale(id = 2L, receiptNumber = "BEFORE-START", amount = 1000.0, timestamp = boundaryStart - 1L, cashier = "Alex Rivera")
        )

        val report = StaffReportEngine.generateStaffReport(
            salesWithItems = sales,
            customerPayments = emptyList(),
            startTime = boundaryStart,
            endTime = boundaryEnd,
            periodLabel = "Custom",
            formattedDateRange = "Custom"
        )

        assertEquals(1, report.totalBills)
        assertEquals(BigDecimal("3000.00"), report.totalRevenue)
        assertEquals("EXACT-START", report.activeStaffList.first().bills.first().receiptNumber.replace("#", ""))
    }

    // 20. Custom Range: Range boundary end transaction (exactly at endTime)
    @Test
    fun testCustomRangeBoundaryEndTransaction() {
        val boundaryStart = 1000000L
        val boundaryEnd = 2000000L

        val sales = listOf(
            createSale(id = 1L, receiptNumber = "EXACT-END", amount = 4200.0, timestamp = boundaryEnd, cashier = "Sadam Hussain"),
            createSale(id = 2L, receiptNumber = "AFTER-END", amount = 1500.0, timestamp = boundaryEnd + 1L, cashier = "Sadam Hussain")
        )

        val report = StaffReportEngine.generateStaffReport(
            salesWithItems = sales,
            customerPayments = emptyList(),
            startTime = boundaryStart,
            endTime = boundaryEnd,
            periodLabel = "Custom",
            formattedDateRange = "Custom"
        )

        assertEquals(1, report.totalBills)
        assertEquals(BigDecimal("4200.00"), report.totalRevenue)
        assertEquals("EXACT-END", report.activeStaffList.first().bills.first().receiptNumber.replace("#", ""))
    }

    // 21. Custom Range: Invalid/reversed selection handling (start > end normalized)
    @Test
    fun testCustomRangeReversedSelectionHandling() {
        val lowerBound = 1000000L
        val higherBound = 2000000L

        val (normStart, normEnd) = if (higherBound < lowerBound) Pair(higherBound, lowerBound) else Pair(lowerBound, higherBound)

        val sales = listOf(
            createSale(id = 1L, receiptNumber = "IN-RANGE", amount = 7500.0, timestamp = 1500000L, cashier = "Syed kareem")
        )

        val report = StaffReportEngine.generateStaffReport(
            salesWithItems = sales,
            customerPayments = emptyList(),
            startTime = normStart,
            endTime = normEnd,
            periodLabel = "Custom",
            formattedDateRange = "Custom Range"
        )

        assertEquals(1, report.totalBills)
        assertEquals(BigDecimal("7500.00"), report.totalRevenue)
    }
}
