package com.example

import com.example.data.model.CustomerEntity
import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.SaleEntity
import com.example.data.model.SaleItemEntity
import com.example.data.model.SaleWithItems
import com.example.data.repository.DashboardEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class HomeDashboardUnitTest {

    private fun createSaleWithItems(
        id: Long,
        receiptNumber: String,
        timestamp: Long,
        totalAmount: Double,
        cost: Double = 0.0,
        tax: Double = 0.0,
        paymentMethod: String = "CASH",
        status: String = "COMPLETED",
        customerName: String = "Walk-in Customer",
        customerId: String = ""
    ): SaleWithItems {
        val sale = SaleEntity(
            id = id,
            receiptNumber = receiptNumber,
            timestamp = timestamp,
            subtotal = totalAmount - tax,
            taxRate = 5.0,
            taxAmount = tax,
            discountAmount = 0.0,
            totalAmount = totalAmount,
            totalCost = cost,
            paymentMethod = paymentMethod,
            amountTendered = totalAmount,
            changeGiven = 0.0,
            status = status,
            customerId = customerId,
            customerName = customerName
        )
        val item = SaleItemEntity(
            id = id,
            saleId = id,
            productId = 1L,
            productName = "Sample Product",
            category = "General",
            quantity = 1,
            unitPrice = totalAmount,
            unitCost = cost,
            totalPrice = totalAmount
        )
        return SaleWithItems(sale = sale, items = listOf(item))
    }

    @Test
    fun testTodaySalesAndProfitCalculation() {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = now }

        val (todayStart, todayEnd) = DashboardEngine.getDayStartEnd(cal, 0)
        val (yesterdayStart, yesterdayEnd) = DashboardEngine.getDayStartEnd(cal, -1)

        val todaySale1 = createSaleWithItems(
            id = 1L,
            receiptNumber = "82221",
            timestamp = todayStart + 1000,
            totalAmount = 500.0,
            cost = 200.0,
            tax = 25.0
        )
        val todaySale2 = createSaleWithItems(
            id = 2L,
            receiptNumber = "82222",
            timestamp = todayStart + 5000,
            totalAmount = 284.0,
            cost = 100.0,
            tax = 14.0
        )
        val yesterdaySale = createSaleWithItems(
            id = 3L,
            receiptNumber = "82220",
            timestamp = yesterdayStart + 2000,
            totalAmount = 600.0,
            cost = 250.0,
            tax = 30.0
        )

        val sales = listOf(todaySale1, todaySale2, yesterdaySale)
        val metrics = DashboardEngine.computeDashboardMetrics(
            salesList = sales,
            customersList = emptyList(),
            paymentsList = emptyList(),
            trendDays = 7,
            referenceNow = now
        )

        // Today sales = 500 + 284 = 784
        assertEquals(784.0, metrics.todaySales, 0.001)
        assertEquals(2, metrics.todayBillsCount)

        // Profit = (500 - 25 - 200) + (284 - 14 - 100) = 275 + 170 = 445
        assertEquals(445.0, metrics.todayProfit, 0.001)

        // Yesterday sales = 600.0
        assertEquals(600.0, metrics.yesterdaySales, 0.001)

        // Growth = ((784 - 600) / 600) * 100 = 30.666%
        assertTrue(metrics.hasSalesGrowth)
        assertEquals(30.666, metrics.salesGrowthPct, 0.1)

        // Average bill = 784 / 2 = 392.0
        assertEquals(392.0, metrics.avgBill, 0.001)
    }

    @Test
    fun testExclusionOfRefundedAndCancelledSales() {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val (todayStart, _) = DashboardEngine.getDayStartEnd(cal, 0)

        val completedSale = createSaleWithItems(1L, "101", todayStart + 100, 300.0, 100.0)
        val refundedSale = createSaleWithItems(2L, "102", todayStart + 200, 400.0, 150.0, status = "REFUNDED")
        val cancelledSale = createSaleWithItems(3L, "103", todayStart + 300, 200.0, 50.0, status = "CANCELLED")

        val metrics = DashboardEngine.computeDashboardMetrics(
            salesList = listOf(completedSale, refundedSale, cancelledSale),
            customersList = emptyList(),
            paymentsList = emptyList(),
            referenceNow = now
        )

        // Only completed sale should count towards sales and profit
        assertEquals(300.0, metrics.todaySales, 0.001)
        assertEquals(1, metrics.todayBillsCount)
        assertEquals(1, metrics.todayBills.size)
        assertEquals("Bill #101", metrics.todayBills[0].displayBillTitle)
    }

    @Test
    fun testSynchronizedCreditPaymentsAllocation() {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val (todayStart, _) = DashboardEngine.getDayStartEnd(cal, 0)

        // Bill #235: Credit sale of ₹10,000 for customer Adam
        val creditSale = createSaleWithItems(
            id = 235L,
            receiptNumber = "235",
            timestamp = todayStart + 500,
            totalAmount = 10000.0,
            paymentMethod = "CREDIT",
            customerName = "Adam",
            customerId = "CUST-001"
        )

        // Initial state: no payments made
        val initialMetrics = DashboardEngine.computeDashboardMetrics(
            salesList = listOf(creditSale),
            customersList = emptyList(),
            paymentsList = emptyList(),
            referenceNow = now
        )
        val initialBill = initialMetrics.todayBills.first()
        assertTrue(initialBill.isCredit)
        assertEquals(0.0, initialBill.paidAmount, 0.001)
        assertEquals(10000.0, initialBill.pendingAmount, 0.001)

        // Customer pays ₹3,000 against Bill #235
        val payment1 = CustomerPaymentEntity(
            id = 1L,
            paymentNumber = "PAY-1",
            customerId = "CUST-001",
            customerName = "Adam",
            amount = 3000.0,
            paymentMethod = "CASH",
            referenceBillId = 235L,
            timestamp = todayStart + 2000
        )

        val updatedMetrics1 = DashboardEngine.computeDashboardMetrics(
            salesList = listOf(creditSale),
            customersList = emptyList(),
            paymentsList = listOf(payment1),
            referenceNow = now
        )
        val updatedBill1 = updatedMetrics1.todayBills.first()
        assertEquals(3000.0, updatedBill1.paidAmount, 0.001)
        assertEquals(7000.0, updatedBill1.pendingAmount, 0.001)

        // Customer pays another ₹7,000, fully settling the bill
        val payment2 = CustomerPaymentEntity(
            id = 2L,
            paymentNumber = "PAY-2",
            customerId = "CUST-001",
            customerName = "Adam",
            amount = 7000.0,
            paymentMethod = "UPI",
            referenceBillId = 235L,
            timestamp = todayStart + 3000
        )

        val updatedMetrics2 = DashboardEngine.computeDashboardMetrics(
            salesList = listOf(creditSale),
            customersList = emptyList(),
            paymentsList = listOf(payment1, payment2),
            referenceNow = now
        )
        val updatedBill2 = updatedMetrics2.todayBills.first()
        assertEquals(10000.0, updatedBill2.paidAmount, 0.001)
        assertEquals(0.0, updatedBill2.pendingAmount, 0.001)
    }

    @Test
    fun testCustomerStatistics() {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val (todayStart, _) = DashboardEngine.getDayStartEnd(cal, 0)
        val (yesterdayStart, _) = DashboardEngine.getDayStartEnd(cal, -1)

        val cust1 = CustomerEntity("C1", "Priya", createdAt = todayStart + 500)
        val cust2 = CustomerEntity("C2", "Rahul", createdAt = todayStart + 1500)
        val cust3 = CustomerEntity("C3", "Amit", createdAt = yesterdayStart + 500)

        val metrics = DashboardEngine.computeDashboardMetrics(
            salesList = emptyList(),
            customersList = listOf(cust1, cust2, cust3),
            paymentsList = emptyList(),
            referenceNow = now
        )

        assertEquals(3, metrics.totalCustomers)
        assertEquals(2, metrics.newCustomersToday)
        assertEquals("+2 today", metrics.newCustomersLabel)
    }

    @Test
    fun testSalesTrendPointsComputation() {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val (todayStart, _) = DashboardEngine.getDayStartEnd(cal, 0)

        val saleToday = createSaleWithItems(1L, "1", todayStart + 100, 1000.0)

        val metrics = DashboardEngine.computeDashboardMetrics(
            salesList = listOf(saleToday),
            customersList = emptyList(),
            paymentsList = emptyList(),
            trendDays = 7,
            referenceNow = now
        )

        assertEquals(7, metrics.salesTrend.size)
        val lastPoint = metrics.salesTrend.last()
        assertTrue(lastPoint.isToday)
        assertEquals("Today", lastPoint.dateLabel)
        assertEquals(1000.0, lastPoint.salesAmount, 0.001)
        assertEquals(1.0f, lastPoint.barRatio, 0.01f)
    }
}
