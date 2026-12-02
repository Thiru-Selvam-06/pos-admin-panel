package com.example

import com.example.data.model.CustomerEntity
import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.SaleEntity
import com.example.data.model.SaleItemEntity
import com.example.data.model.SaleWithItems
import com.example.ui.screens.ReportSubScreen
import com.example.ui.screens.reports.customer.CustomerDetailTab
import com.example.ui.screens.reports.customer.CustomerReportCalculationEngine
import com.example.ui.screens.reports.customer.CustomerReportDateFilter
import com.example.ui.screens.reports.customer.CustomerReportFlow
import com.example.ui.screens.reports.customer.CustomerReportListItem
import com.example.ui.screens.reports.customer.CustomerSortOrder
import com.example.ui.screens.reports.customer.CustomerStatusFilter
import com.example.ui.screens.reports.customer.displayName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class CustomerDataReportUnitTest {

    private fun createSale(
        id: Long,
        receiptNumber: String,
        amount: Double,
        timestamp: Long,
        customerId: String,
        customerName: String,
        customerPhone: String = "",
        paymentMethod: String = "CASH",
        status: String = "COMPLETED",
        items: List<Pair<String, Int>> = listOf("Item A" to 1)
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
            totalCost = amount * 0.5,
            paymentMethod = paymentMethod,
            amountTendered = amount,
            changeGiven = 0.0,
            status = status,
            customerId = customerId,
            customerName = customerName,
            customerPhone = customerPhone
        )

        val itemEntities = items.mapIndexed { idx, pair ->
            SaleItemEntity(
                id = idx.toLong() + 1,
                saleId = id,
                productId = idx.toLong() + 10,
                productName = pair.first,
                category = "General",
                quantity = pair.second,
                unitPrice = amount / items.sumOf { it.second },
                unitCost = (amount * 0.5) / items.sumOf { it.second },
                totalPrice = (amount / items.sumOf { it.second }) * pair.second,
                lineTotal = (amount / items.sumOf { it.second }) * pair.second
            )
        }

        return SaleWithItems(sale = sale, items = itemEntities)
    }

    private fun createPayment(
        id: Long,
        paymentNumber: String,
        customerId: String,
        customerName: String,
        amount: Double,
        timestamp: Long,
        method: String = "CASH",
        referenceBillId: Long? = null,
        referenceBillNumber: String = "",
        isReversed: Boolean = false,
        allocationsJson: String = ""
    ): CustomerPaymentEntity {
        return CustomerPaymentEntity(
            id = id,
            paymentNumber = paymentNumber,
            customerId = customerId,
            customerName = customerName,
            amount = amount,
            paymentMethod = method,
            timestamp = timestamp,
            referenceBillId = referenceBillId,
            referenceBillNumber = referenceBillNumber,
            isReversed = isReversed,
            allocatedBillsJson = allocationsJson
        )
    }

    // 1. Reports -> Customer Report opens new Customer List
    @Test
    fun testCustomerDataReportSubScreenRoute() {
        assertEquals("CUSTOMER_DATA", ReportSubScreen.CUSTOMER_DATA.name)
    }

    // 2. Customer search by name
    @Test
    fun testCustomerSearchByName() {
        val customers = listOf(
            CustomerEntity(id = "CUST-1", name = "Charan", phone = "9876543210"),
            CustomerEntity(id = "CUST-2", name = "Bala Murugan", phone = "9123456789")
        )
        val result = CustomerReportCalculationEngine.calculateCustomerList(
            customers = customers,
            sales = emptyList(),
            payments = emptyList(),
            searchQuery = "charan"
        )
        assertEquals(1, result.size)
        assertEquals("CUST-1", result.first().customerId)
    }

    // 3. Customer search by mobile
    @Test
    fun testCustomerSearchByMobile() {
        val customers = listOf(
            CustomerEntity(id = "CUST-1", name = "Charan", phone = "9876543210"),
            CustomerEntity(id = "CUST-2", name = "Bala Murugan", phone = "9123456789")
        )
        val result = CustomerReportCalculationEngine.calculateCustomerList(
            customers = customers,
            sales = emptyList(),
            payments = emptyList(),
            searchQuery = "91234"
        )
        assertEquals(1, result.size)
        assertEquals("CUST-2", result.first().customerId)
    }

    // 4. Same-name customers remain separate
    @Test
    fun testSameNameCustomersRemainSeparate() {
        val now = System.currentTimeMillis()
        val customers = listOf(
            CustomerEntity(id = "CUST-1001", name = "Adam", phone = "9876543210"),
            CustomerEntity(id = "CUST-1005", name = "Adam", phone = "9840011122")
        )
        val sales = listOf(
            createSale(1, "101", 5000.0, now, "CUST-1001", "Adam", "9876543210"),
            createSale(2, "102", 12000.0, now, "CUST-1005", "Adam", "9840011122")
        )

        val result = CustomerReportCalculationEngine.calculateCustomerList(
            customers = customers,
            sales = sales,
            payments = emptyList()
        )

        assertEquals(2, result.size)
        val cust1 = result.first { it.customerId == "CUST-1001" }
        val cust2 = result.first { it.customerId == "CUST-1005" }

        assertEquals(5000.0, cust1.totalSpent, 0.001)
        assertEquals(12000.0, cust2.totalSpent, 0.001)
        assertNotEquals(cust1.customerId, cust2.customerId)
    }

    // 5. Cleared filter
    @Test
    fun testClearedFilter() {
        val now = System.currentTimeMillis()
        val customers = listOf(
            CustomerEntity(id = "CUST-1", name = "Paid Customer", phone = "9000000001"),
            CustomerEntity(id = "CUST-2", name = "Due Customer", phone = "9000000002")
        )
        val sales = listOf(
            createSale(1, "1", 1000.0, now, "CUST-1", "Paid Customer", paymentMethod = "CASH"),
            createSale(2, "2", 3000.0, now, "CUST-2", "Due Customer", paymentMethod = "CREDIT")
        )

        val cleared = CustomerReportCalculationEngine.calculateCustomerList(
            customers = customers,
            sales = sales,
            payments = emptyList(),
            statusFilter = CustomerStatusFilter.CLEARED
        )

        assertEquals(1, cleared.size)
        assertEquals("CUST-1", cleared.first().customerId)
    }

    // 6. Outstanding filter
    @Test
    fun testOutstandingFilter() {
        val now = System.currentTimeMillis()
        val customers = listOf(
            CustomerEntity(id = "CUST-1", name = "Paid Customer", phone = "9000000001"),
            CustomerEntity(id = "CUST-2", name = "Due Customer", phone = "9000000002")
        )
        val sales = listOf(
            createSale(1, "1", 1000.0, now, "CUST-1", "Paid Customer", paymentMethod = "CASH"),
            createSale(2, "2", 3000.0, now, "CUST-2", "Due Customer", paymentMethod = "CREDIT")
        )

        val outstanding = CustomerReportCalculationEngine.calculateCustomerList(
            customers = customers,
            sales = sales,
            payments = emptyList(),
            statusFilter = CustomerStatusFilter.OUTSTANDING
        )

        assertEquals(1, outstanding.size)
        assertEquals("CUST-2", outstanding.first().customerId)
        assertEquals(3000.0, outstanding.first().pendingAmount, 0.001)
    }

    // 7. Credit filter
    @Test
    fun testCreditFilter() {
        val now = System.currentTimeMillis()
        val customers = listOf(
            CustomerEntity(id = "CUST-1", name = "Cash Only", phone = "9000000001"),
            CustomerEntity(id = "CUST-2", name = "Credit Buyer", phone = "9000000002")
        )
        val sales = listOf(
            createSale(1, "1", 1000.0, now, "CUST-1", "Cash Only", paymentMethod = "CASH"),
            createSale(2, "2", 3000.0, now, "CUST-2", "Credit Buyer", paymentMethod = "CREDIT")
        )

        val creditList = CustomerReportCalculationEngine.calculateCustomerList(
            customers = customers,
            sales = sales,
            payments = emptyList(),
            statusFilter = CustomerStatusFilter.CREDIT
        )

        assertEquals(1, creditList.size)
        assertEquals("CUST-2", creditList.first().customerId)
    }

    // 8. Date filter
    @Test
    fun testDateFilterControlsMetricsWithoutDeletingCustomer() {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 12)
        val todayTs = cal.timeInMillis

        cal.add(Calendar.DAY_OF_YEAR, -60)
        val oldTs = cal.timeInMillis

        val customers = listOf(
            CustomerEntity(id = "CUST-1", name = "Old Customer", phone = "9000000001")
        )
        val sales = listOf(
            createSale(1, "1", 5000.0, oldTs, "CUST-1", "Old Customer")
        )

        val todayFiltered = CustomerReportCalculationEngine.calculateCustomerList(
            customers = customers,
            sales = sales,
            payments = emptyList(),
            dateFilter = CustomerReportDateFilter.TODAY
        )

        // Customer identity remains discoverable
        assertEquals(1, todayFiltered.size)
        // But purchases in Today period is 0
        assertEquals(0.0, todayFiltered.first().totalSpent, 0.001)
        assertEquals(0, todayFiltered.first().billsCount)
    }

    // 9, 10, 11: Sorting tests
    @Test
    fun testCustomerSorting() {
        val now = System.currentTimeMillis()
        val customers = listOf(
            CustomerEntity(id = "CUST-A", name = "Alpha", phone = "111"),
            CustomerEntity(id = "CUST-B", name = "Beta", phone = "222")
        )
        val sales = listOf(
            createSale(1, "1", 2000.0, now, "CUST-A", "Alpha", paymentMethod = "CASH"),
            createSale(2, "2", 10000.0, now, "CUST-B", "Beta", paymentMethod = "CREDIT")
        )

        val byPurchases = CustomerReportCalculationEngine.calculateCustomerList(
            customers, sales, emptyList(), sortOrder = CustomerSortOrder.HIGHEST_PURCHASES
        )
        assertEquals("CUST-B", byPurchases.first().customerId)

        val byOutstanding = CustomerReportCalculationEngine.calculateCustomerList(
            customers, sales, emptyList(), sortOrder = CustomerSortOrder.HIGHEST_OUTSTANDING
        )
        assertEquals("CUST-B", byOutstanding.first().customerId)

        val byNameDesc = CustomerReportCalculationEngine.calculateCustomerList(
            customers, sales, emptyList(), sortOrder = CustomerSortOrder.NAME_DESC
        )
        assertEquals("CUST-B", byNameDesc.first().customerId)
    }

    // 12. Customer summary KPIs
    @Test
    fun testCustomerSummaryKpis() {
        val now = System.currentTimeMillis()
        val customers = listOf(
            CustomerEntity(id = "CUST-1", name = "Cust 1", phone = "111"),
            CustomerEntity(id = "CUST-2", name = "Cust 2", phone = "222")
        )
        val sales = listOf(
            createSale(1, "1", 5000.0, now, "CUST-1", "Cust 1", paymentMethod = "CASH"),
            createSale(2, "2", 7000.0, now, "CUST-2", "Cust 2", paymentMethod = "CREDIT")
        )
        val payments = listOf(
            createPayment(1, "PAY-1", "CUST-2", "Cust 2", 2000.0, now, referenceBillNumber = "2")
        )

        val items = CustomerReportCalculationEngine.calculateCustomerList(customers, sales, payments)
        val summary = CustomerReportCalculationEngine.calculateSummaryMetrics(items)

        assertEquals(2, summary.totalCustomers)
        assertEquals(12000.0, summary.totalPurchases, 0.001)
        assertEquals(2000.0, summary.paymentsReceived, 0.001)
        assertEquals(5000.0, summary.outstandingAmount, 0.001) // 7000 - 2000 = 5000
    }

    // 13, 14, 15: Customer card bill count, total spent, pending amount
    @Test
    fun testCustomerCardStats() {
        val now = System.currentTimeMillis()
        val customer = CustomerEntity(id = "CUST-1", name = "Charan", phone = "9876543210")
        val sales = listOf(
            createSale(1, "254", 5500.0, now, "CUST-1", "Charan", paymentMethod = "CASH"),
            createSale(2, "255", 5520.0, now, "CUST-1", "Charan", paymentMethod = "CREDIT")
        )
        val items = CustomerReportCalculationEngine.calculateCustomerList(listOf(customer), sales, emptyList())
        val card = items.first()

        assertEquals(2, card.billsCount)
        assertEquals(11020.0, card.totalSpent, 0.001)
        assertEquals(5520.0, card.pendingAmount, 0.001)
    }

    // 16, 17, 18, 19, 20: Overview calculations & Avg Bill Value
    @Test
    fun testCustomerOverviewCalculations() {
        val now = System.currentTimeMillis()
        val customer = CustomerEntity(id = "CUST-1", name = "Charan", phone = "9543262323", address = "Chennai")
        val sales = listOf(
            createSale(1, "254", 10000.0, now - 1000, "CUST-1", "Charan", paymentMethod = "CREDIT"),
            createSale(2, "255", 20000.0, now, "CUST-1", "Charan", paymentMethod = "CASH")
        )
        val payments = listOf(
            createPayment(1, "PAY-1", "CUST-1", "Charan", 6000.0, now, referenceBillNumber = "254")
        )

        val overview = CustomerReportCalculationEngine.calculateCustomerOverview(
            "CUST-1", listOf(customer), sales, payments
        )

        assertEquals("Charan", overview.customerName)
        assertEquals(30000.0, overview.totalPurchases, 0.001)
        assertEquals(2, overview.totalBillsCount)
        assertEquals(6000.0, overview.paymentsReceived, 0.001)
        assertEquals(1, overview.totalPaymentsCount)
        assertEquals(4000.0, overview.outstandingAmount, 0.001) // 10000 - 6000
        assertEquals(15000.0, overview.avgBillValue, 0.001) // 30000 / 2
        assertFalse(overview.isCleared)
        assertEquals("255", overview.lastPurchaseBill?.receiptNumber)
    }

    // 21, 22: Cleared vs Outstanding status banner
    @Test
    fun testClearedVsOutstandingBanner() {
        val now = System.currentTimeMillis()
        val custCleared = CustomerEntity(id = "CUST-C", name = "Cleared Cust")
        val custDue = CustomerEntity(id = "CUST-D", name = "Due Cust")

        val sales = listOf(
            createSale(1, "1", 5000.0, now, "CUST-C", "Cleared Cust", paymentMethod = "CASH"),
            createSale(2, "2", 8000.0, now, "CUST-D", "Due Cust", paymentMethod = "CREDIT")
        )

        val overviewC = CustomerReportCalculationEngine.calculateCustomerOverview("CUST-C", listOf(custCleared), sales, emptyList())
        val overviewD = CustomerReportCalculationEngine.calculateCustomerOverview("CUST-D", listOf(custDue), sales, emptyList())

        assertTrue(overviewC.isCleared)
        assertEquals(0.0, overviewC.outstandingAmount, 0.001)

        assertFalse(overviewD.isCleared)
        assertEquals(8000.0, overviewD.outstandingAmount, 0.001)
    }

    // 27, 28, 29: Purchases list, month grouping, purchase status
    @Test
    fun testMonthlyPurchasesGrouping() {
        val cal = Calendar.getInstance()
        cal.set(2026, Calendar.OCTOBER, 4, 18, 45)
        val octTs = cal.timeInMillis

        cal.set(2026, Calendar.SEPTEMBER, 28, 16, 12)
        val sepTs = cal.timeInMillis

        val cust = CustomerEntity(id = "CUST-1", name = "Charan")
        val sales = listOf(
            createSale(1, "257", 13770.0, octTs, "CUST-1", "Charan", paymentMethod = "CASH"),
            createSale(2, "252", 15000.0, sepTs, "CUST-1", "Charan", paymentMethod = "CASH")
        )

        val monthly = CustomerReportCalculationEngine.calculateMonthlyPurchases("CUST-1", listOf(cust), sales)
        assertEquals(2, monthly.size)
        assertTrue(monthly.any { it.monthYearText.contains("OCTOBER 2026", ignoreCase = true) })
        assertTrue(monthly.any { it.monthYearText.contains("SEPTEMBER 2026", ignoreCase = true) })
    }

    // 31, 32, 33: Payments history, payment method, allocation
    @Test
    fun testPaymentsHistory() {
        val now = System.currentTimeMillis()
        val cust = CustomerEntity(id = "CUST-1", name = "Charan")
        val payments = listOf(
            createPayment(1, "PAY-1", "CUST-1", "Charan", 5500.0, now, method = "Cash", referenceBillNumber = "254"),
            createPayment(2, "PAY-2", "CUST-1", "Charan", 11020.0, now, method = "UPI", referenceBillNumber = "256")
        )

        val list = CustomerReportCalculationEngine.calculateCustomerPayments("CUST-1", listOf(cust), payments)
        assertEquals(2, list.size)
        assertEquals(5500.0, list[0].amount, 0.001)
        assertEquals("Cash", list[0].paymentMethod)
        assertEquals("Bill #254", list[0].referenceBillText)
    }

    // 35: Credit settlement reduces pending but does NOT increase sales
    @Test
    fun testCreditSettlementAccountingRule() {
        val now = System.currentTimeMillis()
        val cust = CustomerEntity(id = "CUST-1", name = "Adam")

        // Bill created: ₹10,000 credit
        val sales = listOf(
            createSale(1, "100", 10000.0, now, "CUST-1", "Adam", paymentMethod = "CREDIT")
        )

        // Initially: Total purchases = 10000, pending = 10000
        val itemsInitial = CustomerReportCalculationEngine.calculateCustomerList(listOf(cust), sales, emptyList())
        assertEquals(10000.0, itemsInitial.first().totalSpent, 0.001)
        assertEquals(10000.0, itemsInitial.first().pendingAmount, 0.001)

        // Later customer pays ₹6,000
        val payments = listOf(
            createPayment(1, "PAY-100", "CUST-1", "Adam", 6000.0, now + 1000, referenceBillNumber = "100")
        )

        val itemsAfter = CustomerReportCalculationEngine.calculateCustomerList(listOf(cust), sales, payments)
        val customerAfter = itemsAfter.first()

        // Total purchases MUST REMAIN 10,000 (payment is not a sale!)
        assertEquals(10000.0, customerAfter.totalSpent, 0.001)
        // Pending reduces to 4,000
        assertEquals(4000.0, customerAfter.pendingAmount, 0.001)
        // Payments received is 6,000
        assertEquals(6000.0, customerAfter.totalPaid, 0.001)
    }

    // 39: Returns / Refunds
    @Test
    fun testRefundedSalesDoNotInflatePurchases() {
        val now = System.currentTimeMillis()
        val cust = CustomerEntity(id = "CUST-1", name = "Charan")
        val sales = listOf(
            createSale(1, "101", 5000.0, now, "CUST-1", "Charan", status = "COMPLETED"),
            createSale(2, "102", 3000.0, now, "CUST-1", "Charan", status = "REFUNDED")
        )

        val items = CustomerReportCalculationEngine.calculateCustomerList(listOf(cust), sales, emptyList())
        assertEquals(5000.0, items.first().totalSpent, 0.001)
        assertEquals(1, items.first().billsCount)
    }

    // 40, 41, 42, 43, 44: Insights calculations
    @Test
    fun testCustomerInsightsCalculations() {
        val now = System.currentTimeMillis()
        val cust = CustomerEntity(id = "CUST-1", name = "Charan")
        val sales = listOf(
            createSale(
                id = 1, receiptNumber = "251", amount = 15500.0, timestamp = now - 86400000L * 14,
                customerId = "CUST-1", customerName = "Charan", paymentMethod = "CASH",
                items = listOf("Necklace" to 12, "Ring" to 8)
            ),
            createSale(
                id = 2, receiptNumber = "252", amount = 8000.0, timestamp = now,
                customerId = "CUST-1", customerName = "Charan", paymentMethod = "UPI",
                items = listOf("Earring" to 6, "Bracelet" to 4)
            )
        )

        val insights = CustomerReportCalculationEngine.calculateCustomerInsights("CUST-1", listOf(cust), sales, emptyList())

        assertEquals(23500.0, insights.totalSpent, 0.001)
        assertEquals(2, insights.totalBills)
        assertEquals(11750.0, insights.avgBillValue, 0.001)
        assertEquals("251", insights.highestBill?.receiptNumber)
        assertEquals(15500.0, insights.highestBill?.totalAmount ?: 0.0, 0.001)

        // Top products
        assertEquals(4, insights.topProducts.size)
        assertEquals("Necklace", insights.topProducts[0].productName)
        assertEquals(12, insights.topProducts[0].quantitySold)
        assertEquals("Ring", insights.topProducts[1].productName)
        assertEquals(8, insights.topProducts[1].quantitySold)

        // Payment distribution
        assertTrue(insights.paymentDistribution.any { it.methodName == "Cash" })
        assertTrue(insights.paymentDistribution.any { it.methodName == "UPI" })
    }

    // 46. Customer with no name but mobile
    @Test
    fun testCustomerWithNoNameShowsMobileNumber() {
        val cust = CustomerEntity(id = "CUST-99", name = "", phone = "9876543210")
        val item = CustomerReportListItem(
            customerId = cust.id,
            name = cust.name,
            phone = cust.phone
        )
        assertEquals("9876543210", item.displayName)
        assertFalse(item.displayName.contains("?"))
        assertFalse(item.displayName.contains("Unknown"))
        assertFalse(item.displayName.contains("Unnamed"))
    }

    // 47. Customer with no mobile
    @Test
    fun testCustomerWithNoMobile() {
        val cust = CustomerEntity(id = "CUST-100", name = "Priya Patel", phone = "")
        val item = CustomerReportListItem(
            customerId = cust.id,
            name = cust.name,
            phone = cust.phone
        )
        assertEquals("Priya Patel", item.displayName)
        assertEquals("", item.displayPhone)
    }

    // 49. No duplicate records
    @Test
    fun testNoDuplicateCustomers() {
        val customers = listOf(
            CustomerEntity(id = "CUST-1", name = "Charan", phone = "9876543210"),
            CustomerEntity(id = "CUST-1", name = "Charan", phone = "9876543210") // duplicate ID in list
        )
        val consolidated = CustomerReportCalculationEngine.buildComprehensiveCustomerList(customers, emptyList())
        assertEquals(1, consolidated.size)
    }

    // 50. Flow and tab enums
    @Test
    fun testCustomerFlowAndTabEnums() {
        assertEquals(4, CustomerDetailTab.values().size)
        assertEquals("Overview", CustomerDetailTab.OVERVIEW.title)
        assertEquals("Purchases", CustomerDetailTab.PURCHASES.title)
        assertEquals("Payments", CustomerDetailTab.PAYMENTS.title)
        assertEquals("Insights", CustomerDetailTab.INSIGHTS.title)

        assertEquals(4, CustomerReportFlow.values().size)
    }
}
