package com.example

import com.example.data.model.SaleEntity
import com.example.data.model.SaleItemEntity
import com.example.data.model.SaleWithItems
import com.example.ui.screens.ReportSubScreen
import com.example.ui.screens.reports.ordertype.OrderTypeCalculationEngine
import com.example.ui.screens.reports.ordertype.OrderTypeDetailTab
import com.example.ui.screens.reports.ordertype.OrderTypeTimeframe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OrderTypeReportUnitTest {

    private fun createSale(
        id: Long,
        receiptNumber: String,
        amount: Double,
        timestamp: Long,
        orderType: String,
        status: String = "COMPLETED",
        paymentMethod: String = "CASH",
        customerName: String = "Test Customer"
    ): SaleWithItems {
        val sale = SaleEntity(
            id = id,
            receiptNumber = receiptNumber,
            timestamp = timestamp,
            subtotal = amount,
            taxRate = 0.05,
            taxAmount = amount * 0.05,
            discountAmount = 0.0,
            totalAmount = amount * 1.05,
            totalCost = amount * 0.5,
            paymentMethod = paymentMethod,
            amountTendered = amount * 1.05,
            changeGiven = 0.0,
            status = status,
            customerName = customerName,
            cashierName = "Cashier 1",
            orderType = orderType
        )
        val items = listOf(
            SaleItemEntity(
                id = id * 10,
                saleId = id,
                productId = 101L,
                productName = "Paneer Butter Masala",
                category = "Main Course",
                quantity = 2,
                unitPrice = amount / 2,
                unitCost = (amount / 2) * 0.5,
                totalPrice = amount
            )
        )
        return SaleWithItems(sale = sale, items = items)
    }

    @Test
    fun testOrderTypeOverallReportCalculation() {
        val now = System.currentTimeMillis()
        val sales = listOf(
            createSale(1L, "REC-001", 1000.0, now - 10000, "Dine-In"),
            createSale(2L, "REC-002", 500.0, now - 20000, "Dine-In"),
            createSale(3L, "REC-003", 600.0, now - 30000, "Takeaway"),
            createSale(4L, "REC-004", 400.0, now - 40000, "Delivery"),
            createSale(5L, "REC-005", 200.0, now - 50000, "Dine-In", status = "CANCELLED") // Excluded
        )

        val report = OrderTypeCalculationEngine.calculateOverallReport(
            allSalesWithItems = sales,
            timeframe = OrderTypeTimeframe.DAYS_7,
            now = now
        )

        // Eligible sales: 4 (1 cancelled excluded)
        assertEquals(4, report.totalOrders)
        // Expected sales sum: (1000 + 500 + 600 + 400) * 1.05 = 2500 * 1.05 = 2625.0
        assertEquals(2625.0, report.totalSales, 0.01)
        // 3 active order types: Dine-In, Takeaway, Delivery
        assertEquals(3, report.orderTypesCount)
        // AOV = 2625.0 / 4 = 656.25
        assertEquals(656.25, report.avgOrderValue, 0.01)

        val dineIn = report.orderTypes.find { it.name.equals("Dine-In", ignoreCase = true) }
        assertNotNull(dineIn)
        assertEquals(2, dineIn!!.orderCount)
        assertEquals(1575.0, dineIn.totalSales, 0.01)
        // Share = 1575 / 2625 = 60.0%
        assertEquals(60.0, dineIn.sharePercent, 0.1)

        val takeaway = report.orderTypes.find { it.name.equals("Takeaway", ignoreCase = true) }
        assertNotNull(takeaway)
        assertEquals(1, takeaway!!.orderCount)
        assertEquals(630.0, takeaway.totalSales, 0.01)

        val delivery = report.orderTypes.find { it.name.equals("Delivery", ignoreCase = true) }
        assertNotNull(delivery)
        assertEquals(1, delivery!!.orderCount)
        assertEquals(420.0, delivery.totalSales, 0.01)
    }

    @Test
    fun testOrderTypeDetailReportCalculation() {
        val now = System.currentTimeMillis()
        val sales = listOf(
            createSale(1L, "REC-001", 1000.0, now - 10000, "Dine-In", paymentMethod = "CASH"),
            createSale(2L, "REC-002", 500.0, now - 20000, "Dine-In", paymentMethod = "CARD"),
            createSale(3L, "REC-003", 600.0, now - 30000, "Takeaway")
        )

        val detail = OrderTypeCalculationEngine.calculateOrderTypeDetail(
            orderTypeName = "Dine-In",
            allSalesWithItems = sales,
            timeframe = OrderTypeTimeframe.DAYS_7,
            now = now
        )

        assertEquals("Dine-In", detail.orderTypeName)
        assertEquals(2, detail.totalOrders)
        assertEquals(1575.0, detail.totalSales, 0.01)
        assertEquals(787.5, detail.avgOrderValue, 0.01)

        // Products breakdown
        assertEquals(1, detail.products.size)
        val prod = detail.products[0]
        assertEquals("Paneer Butter Masala", prod.productName)
        assertEquals(4, prod.qtySold)

        // Bills breakdown
        assertEquals(2, detail.bills.size)
        assertEquals("REC-001", detail.bills[0].billNumber)
        assertEquals("REC-002", detail.bills[1].billNumber)

        // Payment mix breakdown (Cash, UPI, Card, Credit)
        val cashMix = detail.paymentMix.find { it.methodName == "Cash" }
        assertNotNull(cashMix)
        assertEquals(1050.0, cashMix!!.amount, 0.01)

        val cardMix = detail.paymentMix.find { it.methodName == "Card" }
        assertNotNull(cardMix)
        assertEquals(525.0, cardMix!!.amount, 0.01)
    }

    @Test
    fun testReportSubScreenEnumExists() {
        val enumVal = ReportSubScreen.ORDER_TYPE_REPORT
        assertNotNull(enumVal)
        assertEquals("ORDER_TYPE_REPORT", enumVal.name)
    }

    @Test
    fun testOrderTypeDetailTabsAndFlowScreens() {
        // Verify only Overview, Products, Orders tabs exist
        val tabs = OrderTypeDetailTab.values()
        assertEquals(3, tabs.size)
        assertEquals(OrderTypeDetailTab.OVERVIEW, tabs[0])
        assertEquals(OrderTypeDetailTab.PRODUCTS, tabs[1])
        assertEquals(OrderTypeDetailTab.ORDERS, tabs[2])

        // Verify flow screens include Main Overview, Detail, Product Detail, and Canonical Bill Details
        val flowScreens = com.example.ui.screens.reports.ordertype.OrderTypeFlowScreen.values()
        assertEquals(4, flowScreens.size)
        assertTrue(flowScreens.contains(com.example.ui.screens.reports.ordertype.OrderTypeFlowScreen.MAIN_OVERVIEW))
        assertTrue(flowScreens.contains(com.example.ui.screens.reports.ordertype.OrderTypeFlowScreen.ORDER_TYPE_DETAIL))
        assertTrue(flowScreens.contains(com.example.ui.screens.reports.ordertype.OrderTypeFlowScreen.PRODUCT_DETAIL))
        assertTrue(flowScreens.contains(com.example.ui.screens.reports.ordertype.OrderTypeFlowScreen.BILL_DETAILS))
    }
}

