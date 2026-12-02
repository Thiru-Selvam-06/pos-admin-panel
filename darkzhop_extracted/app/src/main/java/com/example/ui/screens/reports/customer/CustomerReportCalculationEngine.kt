package com.example.ui.screens.reports.customer

import androidx.compose.ui.graphics.Color
import com.example.data.model.CustomerEntity
import com.example.data.model.CustomerLedgerEngine
import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.SaleEntity
import com.example.data.model.SaleWithItems
import com.example.data.model.resolveOrderType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object CustomerReportCalculationEngine {

    private val monthYearFormatter = SimpleDateFormat("MMMM yyyy", Locale.US)
    private val dateTimeFormatter = SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.US)
    private val dateFormatter = SimpleDateFormat("dd-MM-yyyy", Locale.US)

    /**
     * Aggregates and calculates the list of customer report items.
     * Guaranteed never to merge customers with the same name if their IDs differ.
     */
    fun calculateCustomerList(
        customers: List<CustomerEntity>,
        sales: List<SaleWithItems>,
        payments: List<CustomerPaymentEntity>,
        dateFilter: CustomerReportDateFilter = CustomerReportDateFilter.ALL_TIME,
        statusFilter: CustomerStatusFilter = CustomerStatusFilter.ALL,
        searchQuery: String = "",
        sortOrder: CustomerSortOrder = CustomerSortOrder.HIGHEST_PURCHASES,
        customDateRange: Pair<Long, Long>? = null
    ): List<CustomerReportListItem> {
        val (periodStart, periodEnd) = getDateRangeBounds(dateFilter, customDateRange)

        // Ensure we collect all unique customer profiles, including any un-saved customers from sales
        val allCustomerProfiles = buildComprehensiveCustomerList(customers, sales)

        val items = allCustomerProfiles.map { customer ->
            val customerSales = getSalesForCustomer(customer, sales)
            val customerPayments = getPaymentsForCustomer(customer, payments)

            // Period filtered sales and payments for metric calculations
            val periodSales = if (periodStart > 0 && periodEnd > 0) {
                customerSales.filter { it.sale.timestamp in periodStart..periodEnd }
            } else {
                customerSales
            }

            val periodPayments = if (periodStart > 0 && periodEnd > 0) {
                customerPayments.filter { it.timestamp in periodStart..periodEnd }
            } else {
                customerPayments
            }

            // Valid non-cancelled sales
            val activePeriodSales = periodSales.filter {
                val st = it.sale.status.uppercase()
                st != "CANCELLED" && st != "REFUNDED"
            }

            val totalSpent = activePeriodSales.sumOf { it.sale.totalAmount }
            val billsCount = activePeriodSales.size

            // Canonical credit ledger calculation
            val ledgerSummary = CustomerLedgerEngine.calculateCustomerLedger(
                customerId = customer.id,
                customerName = customer.name,
                customerMobile = customer.phone,
                sales = customerSales,
                payments = customerPayments
            )

            val pendingAmount = maxOf(0.0, ledgerSummary.outstandingBalance)
            val isCleared = pendingAmount <= 0.001
            val hasCreditHistory = customerSales.any { CustomerLedgerEngine.isCreditSale(it.sale) } ||
                    ledgerSummary.creditBills.isNotEmpty()

            val lastPurchaseTs = activePeriodSales.maxOfOrNull { it.sale.timestamp }
                ?: customerSales.filter { it.sale.status.uppercase() != "CANCELLED" }
                    .maxOfOrNull { it.sale.timestamp } ?: 0L

            val firstPurchaseTs = activePeriodSales.minOfOrNull { it.sale.timestamp }
                ?: customerSales.filter { it.sale.status.uppercase() != "CANCELLED" }
                    .minOfOrNull { it.sale.timestamp } ?: 0L

            val activePeriodPayments = periodPayments.filter { !it.isReversed }
            val paymentsCount = activePeriodPayments.size
            val totalPaid = activePeriodPayments.sumOf { it.amount }

            CustomerReportListItem(
                customerId = customer.id,
                name = customer.name,
                phone = customer.phone,
                email = customer.email,
                address = customer.address,
                gstin = getCustomerGstin(customer, customerSales),
                billsCount = billsCount,
                totalSpent = totalSpent,
                pendingAmount = pendingAmount,
                isCleared = isCleared,
                hasCreditHistory = hasCreditHistory,
                lastPurchaseTimestamp = lastPurchaseTs,
                firstPurchaseTimestamp = firstPurchaseTs,
                paymentsCount = paymentsCount,
                totalPaid = totalPaid
            )
        }

        // Apply Search
        val searchedItems = if (searchQuery.isBlank()) {
            items
        } else {
            val q = searchQuery.trim().lowercase()
            items.filter { item ->
                item.name.lowercase().contains(q) ||
                        item.phone.replace(" ", "").contains(q.replace(" ", "")) ||
                        item.customerId.lowercase().contains(q)
            }
        }

        // Apply Status Filter
        val filteredItems = when (statusFilter) {
            CustomerStatusFilter.ALL -> searchedItems
            CustomerStatusFilter.CLEARED -> searchedItems.filter { it.isCleared }
            CustomerStatusFilter.OUTSTANDING -> searchedItems.filter { !it.isCleared }
            CustomerStatusFilter.CREDIT -> searchedItems.filter { it.hasCreditHistory }
        }

        // Apply Sorting
        return when (sortOrder) {
            CustomerSortOrder.HIGHEST_PURCHASES -> filteredItems.sortedByDescending { it.totalSpent }
            CustomerSortOrder.MOST_BILLS -> filteredItems.sortedByDescending { it.billsCount }
            CustomerSortOrder.HIGHEST_OUTSTANDING -> filteredItems.sortedByDescending { it.pendingAmount }
            CustomerSortOrder.LATEST_PURCHASE -> filteredItems.sortedByDescending { it.lastPurchaseTimestamp }
            CustomerSortOrder.OLDEST_PURCHASE -> filteredItems.sortedBy { if (it.firstPurchaseTimestamp == 0L) Long.MAX_VALUE else it.firstPurchaseTimestamp }
            CustomerSortOrder.NAME_ASC -> filteredItems.sortedBy { it.displayName.lowercase() }
            CustomerSortOrder.NAME_DESC -> filteredItems.sortedByDescending { it.displayName.lowercase() }
        }
    }

    /**
     * Computes the top 4 KPIs for the Customer Report screen.
     */
    fun calculateSummaryMetrics(items: List<CustomerReportListItem>): CustomerReportSummary {
        val totalCustomers = items.size
        val totalPurchases = items.sumOf { it.totalSpent }
        val paymentsReceived = items.sumOf { it.totalPaid }
        val outstandingAmount = items.sumOf { it.pendingAmount }

        return CustomerReportSummary(
            totalCustomers = totalCustomers,
            totalPurchases = totalPurchases,
            paymentsReceived = paymentsReceived,
            outstandingAmount = outstandingAmount
        )
    }

    /**
     * Computes detailed overview metrics for a specific customer.
     */
    fun calculateCustomerOverview(
        customerId: String,
        customers: List<CustomerEntity>,
        sales: List<SaleWithItems>,
        payments: List<CustomerPaymentEntity>
    ): CustomerOverviewMetrics {
        val customer = customers.firstOrNull { it.id == customerId }
            ?: buildComprehensiveCustomerList(customers, sales).firstOrNull { it.id == customerId }
            ?: CustomerEntity(id = customerId, name = "Customer $customerId")

        val customerSales = getSalesForCustomer(customer, sales)
            .filter { it.sale.status.uppercase() != "CANCELLED" }
        val customerPayments = getPaymentsForCustomer(customer, payments)
            .filter { !it.isReversed }

        val ledgerSummary = CustomerLedgerEngine.calculateCustomerLedger(
            customerId = customer.id,
            customerName = customer.name,
            customerMobile = customer.phone,
            sales = customerSales,
            payments = customerPayments
        )

        val totalPurchases = customerSales.sumOf { it.sale.totalAmount }
        val totalBillsCount = customerSales.size
        val paymentsReceived = customerPayments.sumOf { it.amount }
        val totalPaymentsCount = customerPayments.size
        val pendingAmount = maxOf(0.0, ledgerSummary.outstandingBalance)
        val isCleared = pendingAmount <= 0.001
        val pendingBillsCount = ledgerSummary.creditBills.count { !it.isFullyPaid }
        val avgBillValue = if (totalBillsCount > 0) totalPurchases / totalBillsCount else 0.0

        val lastSale = customerSales.maxByOrNull { it.sale.timestamp }
        val lastBillItem = lastSale?.let { mapToBillItem(it) }

        // Build recent activity list (latest 5 events)
        val activities = mutableListOf<CustomerActivityItem>()
        for (saleItem in customerSales.sortedByDescending { it.sale.timestamp }.take(4)) {
            val isCred = CustomerLedgerEngine.isCreditSale(saleItem.sale)
            activities.add(
                CustomerActivityItem(
                    id = "sale_${saleItem.sale.id}",
                    title = "Bill #${saleItem.sale.receiptNumber}",
                    subtitle = dateTimeFormatter.format(Date(saleItem.sale.timestamp)),
                    amountText = "+ ₹${String.format(Locale.US, "%,.2f", saleItem.sale.totalAmount)}",
                    timestamp = saleItem.sale.timestamp,
                    isPayment = false,
                    isCredit = isCred
                )
            )
        }
        for (pay in customerPayments.sortedByDescending { it.timestamp }.take(4)) {
            activities.add(
                CustomerActivityItem(
                    id = "pay_${pay.id}",
                    title = "Payment Received (${pay.paymentMethod})",
                    subtitle = dateTimeFormatter.format(Date(pay.timestamp)) +
                            if (pay.referenceBillNumber.isNotBlank()) " · Bill #${pay.referenceBillNumber}" else "",
                    amountText = "- ₹${String.format(Locale.US, "%,.2f", pay.amount)}",
                    timestamp = pay.timestamp,
                    isPayment = true
                )
            )
        }

        val sortedActivities = activities.sortedByDescending { it.timestamp }.take(5)

        return CustomerOverviewMetrics(
            customerId = customer.id,
            customerName = customer.displayName(),
            customerPhone = customer.phone,
            customerAddress = customer.address,
            customerGstin = getCustomerGstin(customer, customerSales),
            isCleared = isCleared,
            outstandingAmount = pendingAmount,
            pendingBillsCount = pendingBillsCount,
            totalPurchases = totalPurchases,
            totalBillsCount = totalBillsCount,
            paymentsReceived = paymentsReceived,
            totalPaymentsCount = totalPaymentsCount,
            avgBillValue = avgBillValue,
            lastPurchaseBill = lastBillItem,
            recentActivities = sortedActivities
        )
    }

    /**
     * Calculates customer purchases grouped by month.
     */
    fun calculateMonthlyPurchases(
        customerId: String,
        customers: List<CustomerEntity>,
        sales: List<SaleWithItems>,
        dateFilter: CustomerReportDateFilter = CustomerReportDateFilter.ALL_TIME
    ): List<CustomerMonthlyPurchases> {
        val customer = customers.firstOrNull { it.id == customerId }
            ?: CustomerEntity(id = customerId, name = "")

        val customerSales = getSalesForCustomer(customer, sales)
            .filter { it.sale.status.uppercase() != "CANCELLED" }

        val (periodStart, periodEnd) = getDateRangeBounds(dateFilter, null)
        val filteredSales = if (periodStart > 0 && periodEnd > 0) {
            customerSales.filter { it.sale.timestamp in periodStart..periodEnd }
        } else {
            customerSales
        }

        val sortedSales = filteredSales.sortedByDescending { it.sale.timestamp }

        val grouped = sortedSales.groupBy { saleWithItems ->
            monthYearFormatter.format(Date(saleWithItems.sale.timestamp)).uppercase()
        }

        return grouped.map { (monthYear, salesInMonth) ->
            CustomerMonthlyPurchases(
                monthYearText = monthYear,
                bills = salesInMonth.map { mapToBillItem(it) }
            )
        }
    }

    /**
     * Calculates customer payments list.
     */
    fun calculateCustomerPayments(
        customerId: String,
        customers: List<CustomerEntity>,
        payments: List<CustomerPaymentEntity>,
        dateFilter: CustomerReportDateFilter = CustomerReportDateFilter.ALL_TIME
    ): List<CustomerPaymentItem> {
        val customer = customers.firstOrNull { it.id == customerId }
            ?: CustomerEntity(id = customerId, name = "")

        val customerPayments = getPaymentsForCustomer(customer, payments)
            .sortedByDescending { it.timestamp }

        val (periodStart, periodEnd) = getDateRangeBounds(dateFilter, null)
        val filtered = if (periodStart > 0 && periodEnd > 0) {
            customerPayments.filter { it.timestamp in periodStart..periodEnd }
        } else {
            customerPayments
        }

        return filtered.map { p ->
            val refText = if (p.referenceBillNumber.isNotBlank()) "Bill #${p.referenceBillNumber}" else "General Balance"
            val allocSummary = if (p.allocatedBillsJson.isNotBlank()) "Allocated to multiple bills" else refText

            CustomerPaymentItem(
                paymentId = p.id,
                paymentNumber = p.paymentNumber,
                amount = p.amount,
                formattedDateTime = dateTimeFormatter.format(Date(p.timestamp)),
                paymentMethod = p.paymentMethod,
                referenceBillText = refText,
                allocatedSummary = allocSummary,
                receivedBy = p.receivedBy,
                timestamp = p.timestamp,
                isReversed = p.isReversed,
                rawPayment = p
            )
        }
    }

    /**
     * Calculates customer behavioral analytics and insights.
     */
    fun calculateCustomerInsights(
        customerId: String,
        customers: List<CustomerEntity>,
        sales: List<SaleWithItems>,
        payments: List<CustomerPaymentEntity>
    ): CustomerInsightsData {
        val customer = customers.firstOrNull { it.id == customerId }
            ?: CustomerEntity(id = customerId, name = "")

        val customerSales = getSalesForCustomer(customer, sales)
            .filter { it.sale.status.uppercase() != "CANCELLED" }
            .sortedBy { it.sale.timestamp }

        val totalSpent = customerSales.sumOf { it.sale.totalAmount }
        val totalBills = customerSales.size
        val avgBillValue = if (totalBills > 0) totalSpent / totalBills else 0.0

        // Visit frequency per month:
        // Spans from first purchase to latest purchase (or minimum 1 month)
        val visitFrequencyPerMonth = if (customerSales.size >= 2) {
            val firstTs = customerSales.first().sale.timestamp
            val lastTs = customerSales.last().sale.timestamp
            val diffDays = maxOf(1, (lastTs - firstTs) / (1000 * 60 * 60 * 24))
            val months = maxOf(1.0, diffDays / 30.0)
            String.format(Locale.US, "%.1f", totalBills / months).toDoubleOrNull() ?: 1.0
        } else if (customerSales.size == 1) {
            1.0
        } else {
            0.0
        }

        // Average days between purchases
        val avgDaysBetweenPurchases = if (customerSales.size >= 2) {
            var totalGaps = 0L
            for (i in 0 until customerSales.size - 1) {
                val gap = customerSales[i + 1].sale.timestamp - customerSales[i].sale.timestamp
                totalGaps += maxOf(0L, gap / (1000 * 60 * 60 * 24))
            }
            (totalGaps / (customerSales.size - 1)).toInt()
        } else {
            null
        }

        // Spending trend (monthly aggregation over past 6 months or active period)
        val spendingTrend = calculateSpendingTrend(customerSales)

        // Top products purchased
        val productMap = mutableMapOf<String, Pair<Int, Double>>()
        for (sale in customerSales) {
            for (item in sale.items) {
                val current = productMap[item.productName] ?: Pair(0, 0.0)
                productMap[item.productName] = Pair(
                    current.first + item.quantity,
                    current.second + item.lineTotal.let { if (it > 0) it else item.totalPrice }
                )
            }
        }

        val totalQty = productMap.values.sumOf { it.first }
        val topProducts = productMap.entries
            .sortedByDescending { it.value.first }
            .take(5)
            .map { (name, pair) ->
                val pct = if (totalQty > 0) (pair.first.toFloat() / totalQty) * 100f else 0f
                CustomerTopProduct(
                    productName = name,
                    quantitySold = pair.first,
                    totalAmount = pair.second,
                    percentageOfTotal = pct
                )
            }

        // Preferred payment methods
        val methodCounts = mutableMapOf<String, Double>()
        for (sale in customerSales) {
            val meth = normalizePaymentMethod(sale.sale.paymentMethod)
            methodCounts[meth] = (methodCounts[meth] ?: 0.0) + sale.sale.totalAmount
        }

        val totalMethodAmount = methodCounts.values.sum()
        val colors = listOf(
            Color(0xFF4F46E5), // Indigo
            Color(0xFF10B981), // Emerald
            Color(0xFFF59E0B), // Amber
            Color(0xFF3B82F6), // Blue
            Color(0xFF8B5CF6)  // Purple
        )

        var cIdx = 0
        val paymentDistribution = methodCounts.entries
            .sortedByDescending { it.value }
            .map { (method, amt) ->
                val pct = if (totalMethodAmount > 0) Math.round((amt / totalMethodAmount) * 100).toInt() else 0
                val count = customerSales.count { normalizePaymentMethod(it.sale.paymentMethod) == method }
                CustomerPaymentMethodShare(
                    methodName = method,
                    percentage = pct,
                    amount = amt,
                    count = count,
                    color = colors[cIdx++ % colors.size]
                )
            }

        // Most used order type
        val orderTypeCounts = customerSales.groupBy { it.sale.resolveOrderType() }
            .mapValues { it.value.size }
        val mostUsedOrderType = orderTypeCounts.maxByOrNull { it.value }?.let {
            Pair(it.key, it.value)
        }

        val highestSale = customerSales.maxByOrNull { it.sale.totalAmount }
        val highestBill = highestSale?.let { mapToBillItem(it) }

        return CustomerInsightsData(
            totalSpent = totalSpent,
            totalBills = totalBills,
            avgBillValue = avgBillValue,
            visitFrequencyPerMonth = visitFrequencyPerMonth,
            avgDaysBetweenPurchases = avgDaysBetweenPurchases,
            spendingTrend = spendingTrend,
            topProducts = topProducts,
            paymentDistribution = paymentDistribution,
            mostUsedOrderType = mostUsedOrderType,
            highestBill = highestBill
        )
    }

    private fun calculateSpendingTrend(sales: List<SaleWithItems>): List<CustomerSpendingTrendPoint> {
        val cal = Calendar.getInstance()
        val result = mutableListOf<CustomerSpendingTrendPoint>()
        val monthShortFormatter = SimpleDateFormat("MMM", Locale.US)

        // Generate past 5 months up to current month
        for (i in 4 downTo 0) {
            val c = Calendar.getInstance()
            c.add(Calendar.MONTH, -i)
            c.set(Calendar.DAY_OF_MONTH, 1)
            c.set(Calendar.HOUR_OF_DAY, 0)
            c.set(Calendar.MINUTE, 0)
            c.set(Calendar.SECOND, 0)
            c.set(Calendar.MILLISECOND, 0)
            val startTs = c.timeInMillis

            c.set(Calendar.DAY_OF_MONTH, c.getActualMaximum(Calendar.DAY_OF_MONTH))
            c.set(Calendar.HOUR_OF_DAY, 23)
            c.set(Calendar.MINUTE, 59)
            c.set(Calendar.SECOND, 59)
            val endTs = c.timeInMillis

            val label = monthShortFormatter.format(Date(startTs))
            val amount = sales.filter { it.sale.timestamp in startTs..endTs }
                .sumOf { it.sale.totalAmount }

            result.add(CustomerSpendingTrendPoint(periodLabel = label, amount = amount))
        }

        return result
    }

    private fun normalizePaymentMethod(method: String): String {
        val upper = method.uppercase()
        return when {
            upper.contains("CASH") -> "Cash"
            upper.contains("UPI") || upper.contains("QR") -> "UPI"
            upper.contains("CARD") -> "Card"
            upper.contains("CREDIT") || upper.contains("DUE") -> "Credit"
            else -> "Other"
        }
    }

    private fun mapToBillItem(saleWithItems: SaleWithItems): CustomerBillItem {
        val sale = saleWithItems.sale
        val statusUpper = sale.status.uppercase()
        val isCredit = CustomerLedgerEngine.isCreditSale(sale)

        val statusText = when {
            statusUpper == "CANCELLED" -> "Cancelled"
            statusUpper == "REFUNDED" -> "Refunded"
            isCredit -> "Pending"
            sale.paymentMethod.contains("PARTIAL", ignoreCase = true) -> "Partial"
            else -> "Paid"
        }

        return CustomerBillItem(
            saleWithItems = saleWithItems,
            billId = sale.id,
            receiptNumber = sale.receiptNumber,
            formattedDateTime = dateTimeFormatter.format(Date(sale.timestamp)),
            totalAmount = sale.totalAmount,
            statusText = statusText,
            paymentMethod = sale.paymentMethod,
            timestamp = sale.timestamp,
            isCredit = isCredit,
            itemsCount = saleWithItems.items.sumOf { it.quantity }
        )
    }

    /**
     * Filters sales for this customer.
     * Prioritizes customerId matching.
     * Prevents same-name customer collisions.
     */
    fun getSalesForCustomer(customer: CustomerEntity, sales: List<SaleWithItems>): List<SaleWithItems> {
        val targetId = customer.id.trim()
        val targetPhone = customer.phone.trim()
        val targetName = customer.name.trim()

        return sales.filter { item ->
            val s = item.sale
            if (targetId.isNotBlank() && s.customerId.isNotBlank()) {
                s.customerId.trim() == targetId
            } else if (targetPhone.isNotBlank() && s.customerPhone.isNotBlank()) {
                s.customerPhone.trim() == targetPhone
            } else {
                targetName.isNotBlank() && s.customerName.trim().equals(targetName, ignoreCase = true)
            }
        }
    }

    /**
     * Filters payments for this customer.
     * Prioritizes customerId matching.
     */
    fun getPaymentsForCustomer(customer: CustomerEntity, payments: List<CustomerPaymentEntity>): List<CustomerPaymentEntity> {
        val targetId = customer.id.trim()
        val targetName = customer.name.trim()

        return payments.filter { p ->
            if (targetId.isNotBlank() && p.customerId.isNotBlank()) {
                p.customerId.trim() == targetId
            } else {
                targetName.isNotBlank() && p.customerName.trim().equals(targetName, ignoreCase = true)
            }
        }
    }

    private fun getCustomerGstin(customer: CustomerEntity, customerSales: List<SaleWithItems>): String {
        return customerSales.firstOrNull { it.sale.customerGstin.isNotBlank() }?.sale?.customerGstin ?: ""
    }

    /**
     * Returns a consolidated list of customers including existing DB customers
     * and any un-saved customer profiles referenced in sales records.
     */
    fun buildComprehensiveCustomerList(
        customers: List<CustomerEntity>,
        sales: List<SaleWithItems>
    ): List<CustomerEntity> {
        val result = mutableListOf<CustomerEntity>()
        val seenIds = mutableSetOf<String>()

        // 1. Add all saved customers (deduplicating by id)
        for (c in customers) {
            if (!seenIds.contains(c.id)) {
                result.add(c)
                seenIds.add(c.id)
            }
        }

        // 2. Discover any unique customers in sales not yet in DB
        for (saleItem in sales) {
            val s = saleItem.sale
            val id = if (s.customerId.isNotBlank()) s.customerId else if (s.customerPhone.isNotBlank()) "CUST-P-${s.customerPhone.trim()}" else ""
            if (id.isNotBlank() && !seenIds.contains(id)) {
                val name = s.customerName.trim()
                val phone = s.customerPhone.trim()
                if (name.isNotBlank() || phone.isNotBlank()) {
                    result.add(
                        CustomerEntity(
                            id = id,
                            name = name,
                            phone = phone,
                            address = "",
                            email = ""
                        )
                    )
                    seenIds.add(id)
                }
            }
        }

        return result
    }

    private fun getDateRangeBounds(
        dateFilter: CustomerReportDateFilter,
        customDateRange: Pair<Long, Long>?
    ): Pair<Long, Long> {
        if (customDateRange != null) return customDateRange

        val cal = Calendar.getInstance()
        return when (dateFilter) {
            CustomerReportDateFilter.ALL_TIME -> Pair(0L, Long.MAX_VALUE)
            CustomerReportDateFilter.TODAY -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                Pair(start, cal.timeInMillis)
            }
            CustomerReportDateFilter.LAST_7_DAYS -> {
                cal.add(Calendar.DAY_OF_YEAR, -7)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                val start = cal.timeInMillis
                Pair(start, System.currentTimeMillis())
            }
            CustomerReportDateFilter.LAST_30_DAYS -> {
                cal.add(Calendar.DAY_OF_YEAR, -30)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                val start = cal.timeInMillis
                Pair(start, System.currentTimeMillis())
            }
            CustomerReportDateFilter.THIS_MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                val start = cal.timeInMillis
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                Pair(start, cal.timeInMillis)
            }
        }
    }
}

fun CustomerEntity.displayName(): String {
    return name.trim().ifBlank {
        phone.trim().ifBlank { "Customer $id" }
    }
}
