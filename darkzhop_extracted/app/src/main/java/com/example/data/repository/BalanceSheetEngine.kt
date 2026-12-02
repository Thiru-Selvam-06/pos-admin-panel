package com.example.data.repository

import com.example.data.model.BalanceSheetCollectionMix
import com.example.data.model.BalanceSheetDailyItem
import com.example.data.model.BalanceSheetExpenseCategoryInsight
import com.example.data.model.BalanceSheetKpiSummary
import com.example.data.model.BalanceSheetMonthlyItem
import com.example.data.model.BalanceSheetPeriodComparison
import com.example.data.model.BalanceSheetPeriodMode
import com.example.data.model.BalanceSheetReportData
import com.example.data.model.BalanceSheetSecondarySummary
import com.example.data.model.BalanceSheetTransactionItem
import com.example.data.model.BalanceSheetTransactionType
import com.example.data.model.BalanceSheetYearlyMonthItem
import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.PurchaseEntity
import com.example.data.model.SaleWithItems
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object BalanceSheetEngine {

    private val MONTH_NAMES = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    fun calculateBalanceSheet(
        salesWithItems: List<SaleWithItems>,
        purchases: List<PurchaseEntity>,
        customerPayments: List<CustomerPaymentEntity>,
        periodMode: BalanceSheetPeriodMode,
        startTime: Long,
        endTime: Long,
        periodLabel: String,
        formattedDateRange: String,
        previousPeriodStartTime: Long? = null,
        previousPeriodEndTime: Long? = null,
        previousPeriodLabel: String = "previous period"
    ): BalanceSheetReportData {
        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)
        val timeFormat = SimpleDateFormat("hh:mm a", Locale.US)
        val monthYearFormat = SimpleDateFormat("MMMM yyyy", Locale.US)

        // 1. Filter completed/finalized sales within current timeframe
        val currentPeriodSales = salesWithItems.filter {
            it.sale.timestamp in startTime..endTime
        }

        val finalizedSales = currentPeriodSales.filter {
            val st = it.sale.status.uppercase(Locale.US).trim()
            st !in listOf("CANCELLED", "DRAFT")
        }

        // 2. Filter valid purchases/expenses within timeframe
        val currentPeriodPurchases = purchases.filter {
            it.invoiceDate in startTime..endTime
        }

        val validPurchases = currentPeriodPurchases.filter {
            val st = it.status.uppercase(Locale.US).trim()
            st !in listOf("CANCELLED", "DRAFT")
        }

        // 3. Filter valid credit settlements/payments within timeframe
        val validPayments = customerPayments.filter {
            it.timestamp in startTime..endTime && !it.isReversed
        }

        // 4. Calculate Sales, Expenses, Cash Collected, Net Position using BigDecimal
        var totalSales = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        var totalDiscounts = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        var immediateSalesCash = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        var creditSalesAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)

        for (saleItem in finalizedSales) {
            val saleAmt = BigDecimal.valueOf(saleItem.sale.totalAmount).setScale(2, RoundingMode.HALF_UP)
            val discAmt = BigDecimal.valueOf(saleItem.sale.discountAmount).setScale(2, RoundingMode.HALF_UP)
            totalSales = totalSales.add(saleAmt)
            totalDiscounts = totalDiscounts.add(discAmt)

            val method = saleItem.sale.paymentMethod.uppercase(Locale.US).trim()
            if (method == "CREDIT") {
                creditSalesAmount = creditSalesAmount.add(saleAmt)
            } else {
                immediateSalesCash = immediateSalesCash.add(saleAmt)
            }
        }

        var totalExpenses = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        for (p in validPurchases) {
            val pAmt = BigDecimal.valueOf(p.totalAmount).setScale(2, RoundingMode.HALF_UP)
            totalExpenses = totalExpenses.add(pAmt)
        }

        var creditCollectedAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        for (pay in validPayments) {
            val payAmt = BigDecimal.valueOf(pay.amount).setScale(2, RoundingMode.HALF_UP)
            creditCollectedAmount = creditCollectedAmount.add(payAmt)
        }

        // Cash Collected = immediate sales cash + credit payments received in this period
        val cashCollected = immediateSalesCash.add(creditCollectedAmount)

        // Net Position = Sales - Expenses
        val netPosition = totalSales.subtract(totalExpenses)

        // Outstanding credit for the period
        val outstandingCredit = creditSalesAmount.subtract(creditCollectedAmount).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)

        val kpi = BalanceSheetKpiSummary(
            sales = totalSales,
            expenses = totalExpenses,
            cashCollected = cashCollected,
            netPosition = netPosition
        )

        val secondary = BalanceSheetSecondarySummary(
            billCount = finalizedSales.size,
            outstandingCredit = outstandingCredit,
            creditSalesAmount = creditSalesAmount,
            creditCollectedAmount = creditCollectedAmount,
            totalDiscounts = totalDiscounts
        )

        // 5. Daily Aggregation
        val dailyMap = mutableMapOf<String, DailyAccumulator>()
        val cal = Calendar.getInstance()

        for (saleItem in finalizedSales) {
            cal.timeInMillis = saleItem.sale.timestamp
            val dayKey = String.format(Locale.US, "%04d-%03d", cal.get(Calendar.YEAR), cal.get(Calendar.DAY_OF_YEAR))
            val acc = dailyMap.getOrPut(dayKey) {
                val startOfDay = (cal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                DailyAccumulator(startOfDay, dateFormat.format(Date(saleItem.sale.timestamp)))
            }
            val amt = BigDecimal.valueOf(saleItem.sale.totalAmount).setScale(2, RoundingMode.HALF_UP)
            val disc = BigDecimal.valueOf(saleItem.sale.discountAmount).setScale(2, RoundingMode.HALF_UP)
            acc.sales = acc.sales.add(amt)
            acc.discounts = acc.discounts.add(disc)
            acc.billCount++
            if (saleItem.sale.paymentMethod.uppercase(Locale.US).trim() == "CREDIT") {
                acc.creditSales = acc.creditSales.add(amt)
            }
        }

        for (p in validPurchases) {
            cal.timeInMillis = p.invoiceDate
            val dayKey = String.format(Locale.US, "%04d-%03d", cal.get(Calendar.YEAR), cal.get(Calendar.DAY_OF_YEAR))
            val acc = dailyMap.getOrPut(dayKey) {
                val startOfDay = (cal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                DailyAccumulator(startOfDay, dateFormat.format(Date(p.invoiceDate)))
            }
            val amt = BigDecimal.valueOf(p.totalAmount).setScale(2, RoundingMode.HALF_UP)
            acc.expenses = acc.expenses.add(amt)
        }

        for (pay in validPayments) {
            cal.timeInMillis = pay.timestamp
            val dayKey = String.format(Locale.US, "%04d-%03d", cal.get(Calendar.YEAR), cal.get(Calendar.DAY_OF_YEAR))
            val acc = dailyMap.getOrPut(dayKey) {
                val startOfDay = (cal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                DailyAccumulator(startOfDay, dateFormat.format(Date(pay.timestamp)))
            }
            val amt = BigDecimal.valueOf(pay.amount).setScale(2, RoundingMode.HALF_UP)
            acc.creditCollected = acc.creditCollected.add(amt)
        }

        val dailyItems = dailyMap.values.map { acc ->
            BalanceSheetDailyItem(
                dateMillis = acc.dateMillis,
                formattedDate = acc.formattedDate,
                sales = acc.sales,
                expenses = acc.expenses,
                netPosition = acc.sales.subtract(acc.expenses),
                billCount = acc.billCount,
                creditSales = acc.creditSales,
                creditCollected = acc.creditCollected,
                discounts = acc.discounts
            )
        }.sortedByDescending { it.dateMillis }

        // 6. Monthly Aggregation
        val monthlyMap = mutableMapOf<String, MonthlyAccumulator>()

        for (saleItem in finalizedSales) {
            cal.timeInMillis = saleItem.sale.timestamp
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH)
            val monthKey = "$year-$month"
            val acc = monthlyMap.getOrPut(monthKey) {
                MonthlyAccumulator(year, month, monthYearFormat.format(Date(saleItem.sale.timestamp)))
            }
            val amt = BigDecimal.valueOf(saleItem.sale.totalAmount).setScale(2, RoundingMode.HALF_UP)
            val disc = BigDecimal.valueOf(saleItem.sale.discountAmount).setScale(2, RoundingMode.HALF_UP)
            acc.sales = acc.sales.add(amt)
            acc.discounts = acc.discounts.add(disc)
            acc.billCount++
            if (saleItem.sale.paymentMethod.uppercase(Locale.US).trim() == "CREDIT") {
                acc.creditSales = acc.creditSales.add(amt)
            } else {
                acc.cashCollected = acc.cashCollected.add(amt)
            }
        }

        for (p in validPurchases) {
            cal.timeInMillis = p.invoiceDate
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH)
            val monthKey = "$year-$month"
            val acc = monthlyMap.getOrPut(monthKey) {
                MonthlyAccumulator(year, month, monthYearFormat.format(Date(p.invoiceDate)))
            }
            val amt = BigDecimal.valueOf(p.totalAmount).setScale(2, RoundingMode.HALF_UP)
            acc.expenses = acc.expenses.add(amt)
        }

        for (pay in validPayments) {
            cal.timeInMillis = pay.timestamp
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH)
            val monthKey = "$year-$month"
            val acc = monthlyMap.getOrPut(monthKey) {
                MonthlyAccumulator(year, month, monthYearFormat.format(Date(pay.timestamp)))
            }
            val amt = BigDecimal.valueOf(pay.amount).setScale(2, RoundingMode.HALF_UP)
            acc.creditCollected = acc.creditCollected.add(amt)
            acc.cashCollected = acc.cashCollected.add(amt)
        }

        val monthlyItems = monthlyMap.values.map { acc ->
            val out = acc.creditSales.subtract(acc.creditCollected).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
            BalanceSheetMonthlyItem(
                year = acc.year,
                month = acc.month,
                monthName = acc.monthName,
                sales = acc.sales,
                expenses = acc.expenses,
                netPosition = acc.sales.subtract(acc.expenses),
                billCount = acc.billCount,
                outstandingCredit = out,
                cashCollected = acc.cashCollected,
                creditCollected = acc.creditCollected,
                discounts = acc.discounts
            )
        }.sortedWith(compareByDescending<BalanceSheetMonthlyItem> { it.year }.thenByDescending { it.month })

        // 7. Yearly Month Items (All 12 calendar months for the selected year)
        cal.timeInMillis = startTime
        val selectedYear = cal.get(Calendar.YEAR)

        val yearlyMonthItems = (0..11).map { mIdx ->
            val mName = MONTH_NAMES[mIdx]
            val key = "$selectedYear-$mIdx"
            val acc = monthlyMap[key]
            if (acc != null) {
                BalanceSheetYearlyMonthItem(
                    monthIndex = mIdx,
                    monthName = mName,
                    sales = acc.sales,
                    expenses = acc.expenses,
                    netPosition = acc.sales.subtract(acc.expenses),
                    billCount = acc.billCount
                )
            } else {
                BalanceSheetYearlyMonthItem(
                    monthIndex = mIdx,
                    monthName = mName,
                    sales = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    expenses = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    netPosition = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    billCount = 0
                )
            }
        }

        // 8. Transaction list
        val transactions = mutableListOf<BalanceSheetTransactionItem>()

        for (saleItem in finalizedSales) {
            val isCredit = saleItem.sale.paymentMethod.uppercase(Locale.US).trim() == "CREDIT"
            val displayNum = if (saleItem.sale.receiptNumber.startsWith("#")) saleItem.sale.receiptNumber else "#${saleItem.sale.receiptNumber}"
            val title = if (saleItem.sale.customerName.isNotBlank() && saleItem.sale.customerName != "Walk-in Customer") {
                "Bill $displayNum · ${saleItem.sale.customerName}"
            } else {
                "Bill $displayNum"
            }
            val subtitle = "${dateFormat.format(Date(saleItem.sale.timestamp))} · ${timeFormat.format(Date(saleItem.sale.timestamp))}"
            val cat = if (isCredit) "Credit Sale" else "Sale (${saleItem.sale.paymentMethod})"
            val amt = BigDecimal.valueOf(saleItem.sale.totalAmount).setScale(2, RoundingMode.HALF_UP)

            transactions.add(
                BalanceSheetTransactionItem(
                    id = "sale_${saleItem.sale.id}",
                    rawId = saleItem.sale.id,
                    type = if (isCredit) BalanceSheetTransactionType.CREDIT else BalanceSheetTransactionType.SALES,
                    title = title,
                    subtitle = subtitle,
                    categoryOrMethod = cat,
                    amount = amt,
                    isPositive = true,
                    timestamp = saleItem.sale.timestamp,
                    formattedDate = dateFormat.format(Date(saleItem.sale.timestamp)),
                    staffName = saleItem.sale.cashierName,
                    customerName = saleItem.sale.customerName,
                    originalSaleWithItems = saleItem
                )
            )
        }

        for (p in validPurchases) {
            val displayNum = if (p.purchaseNumber.startsWith("#")) p.purchaseNumber else "#${p.purchaseNumber}"
            val category = when {
                p.notes.isNotBlank() -> p.notes
                p.supplierName.isNotBlank() -> p.supplierName
                else -> "General Expense"
            }
            val title = "Expense $displayNum"
            val subtitle = "${dateFormat.format(Date(p.invoiceDate))} · $category"
            val amt = BigDecimal.valueOf(p.totalAmount).setScale(2, RoundingMode.HALF_UP)

            transactions.add(
                BalanceSheetTransactionItem(
                    id = "purchase_${p.id}",
                    rawId = p.id,
                    type = BalanceSheetTransactionType.EXPENSES,
                    title = title,
                    subtitle = subtitle,
                    categoryOrMethod = "Expense",
                    amount = amt,
                    isPositive = false,
                    timestamp = p.invoiceDate,
                    formattedDate = dateFormat.format(Date(p.invoiceDate)),
                    customerName = p.supplierName,
                    originalPurchase = p
                )
            )
        }

        for (pay in validPayments) {
            val title = if (pay.customerName.isNotBlank()) "Credit Collection · ${pay.customerName}" else "Credit Collection"
            val refText = if (pay.referenceBillNumber.isNotBlank()) "Bill #${pay.referenceBillNumber} · " else ""
            val staffText = if (pay.receivedBy.isNotBlank()) "Received by ${pay.receivedBy}" else ""
            val subtitle = "$refText${pay.paymentMethod} · $staffText".trim().trimEnd('·').trim()
            val amt = BigDecimal.valueOf(pay.amount).setScale(2, RoundingMode.HALF_UP)

            transactions.add(
                BalanceSheetTransactionItem(
                    id = "payment_${pay.id}",
                    rawId = pay.id,
                    type = BalanceSheetTransactionType.COLLECTIONS,
                    title = title,
                    subtitle = subtitle.ifBlank { "${dateFormat.format(Date(pay.timestamp))} · ${pay.paymentMethod}" },
                    categoryOrMethod = "Collection",
                    amount = amt,
                    isPositive = true,
                    timestamp = pay.timestamp,
                    formattedDate = dateFormat.format(Date(pay.timestamp)),
                    staffName = pay.receivedBy,
                    customerName = pay.customerName,
                    originalPayment = pay
                )
            )
        }

        transactions.sortByDescending { it.timestamp }

        // 9. Collection Mix
        val immediatePct = if (totalSales > BigDecimal.ZERO) {
            immediateSalesCash.multiply(BigDecimal.valueOf(100)).divide(totalSales, 1, RoundingMode.HALF_UP).toDouble()
        } else 0.0

        val creditPct = if (totalSales > BigDecimal.ZERO) {
            creditSalesAmount.multiply(BigDecimal.valueOf(100)).divide(totalSales, 1, RoundingMode.HALF_UP).toDouble()
        } else 0.0

        val collectionMix = BalanceSheetCollectionMix(
            immediateSalesAmount = immediateSalesCash,
            creditSalesAmount = creditSalesAmount,
            outstandingAtPeriodEnd = outstandingCredit,
            immediatePercentage = immediatePct,
            creditPercentage = creditPct
        )

        // 10. Period Comparison
        var periodComparison: BalanceSheetPeriodComparison? = null
        if (previousPeriodStartTime != null && previousPeriodEndTime != null) {
            val prevFinalizedSales = salesWithItems.filter {
                it.sale.timestamp in previousPeriodStartTime..previousPeriodEndTime &&
                    it.sale.status.uppercase(Locale.US).trim() !in listOf("CANCELLED", "DRAFT")
            }
            val prevValidPurchases = purchases.filter {
                it.invoiceDate in previousPeriodStartTime..previousPeriodEndTime &&
                    it.status.uppercase(Locale.US).trim() !in listOf("CANCELLED", "DRAFT")
            }

            var prevSales = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            for (s in prevFinalizedSales) {
                prevSales = prevSales.add(BigDecimal.valueOf(s.sale.totalAmount).setScale(2, RoundingMode.HALF_UP))
            }

            var prevExpenses = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            for (p in prevValidPurchases) {
                prevExpenses = prevExpenses.add(BigDecimal.valueOf(p.totalAmount).setScale(2, RoundingMode.HALF_UP))
            }

            val prevNet = prevSales.subtract(prevExpenses)

            if (prevSales > BigDecimal.ZERO) {
                val salesDelta = totalSales.subtract(prevSales)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(prevSales, 1, RoundingMode.HALF_UP)
                    .toDouble()

                val netDelta = if (prevNet != BigDecimal.ZERO) {
                    netPosition.subtract(prevNet)
                        .multiply(BigDecimal.valueOf(100))
                        .divide(prevNet.abs(), 1, RoundingMode.HALF_UP)
                        .toDouble()
                } else null

                periodComparison = BalanceSheetPeriodComparison(
                    salesDeltaPercentage = Math.abs(salesDelta),
                    isSalesPositive = salesDelta >= 0.0,
                    netPositionDeltaPercentage = netDelta?.let { Math.abs(it) },
                    isNetPositionPositive = (netDelta ?: 0.0) >= 0.0,
                    comparisonLabel = previousPeriodLabel
                )
            }
        }

        // 11. Top Expense Category
        var topExpenseCategory: BalanceSheetExpenseCategoryInsight? = null
        if (validPurchases.isNotEmpty()) {
            val expGroup = validPurchases.groupBy {
                when {
                    it.notes.isNotBlank() -> it.notes.trim()
                    it.supplierName.isNotBlank() -> it.supplierName.trim()
                    else -> "Supplies"
                }
            }
            val topEntry = expGroup.maxByOrNull { entry ->
                entry.value.sumOf { it.totalAmount }
            }
            if (topEntry != null) {
                val catAmt = BigDecimal.valueOf(topEntry.value.sumOf { it.totalAmount }).setScale(2, RoundingMode.HALF_UP)
                topExpenseCategory = BalanceSheetExpenseCategoryInsight(
                    topCategoryName = topEntry.key,
                    topCategoryAmount = catAmt
                )
            }
        }

        val hasActivity = finalizedSales.isNotEmpty() || validPurchases.isNotEmpty() || validPayments.isNotEmpty()

        return BalanceSheetReportData(
            periodMode = periodMode,
            periodLabel = periodLabel,
            formattedDateRange = formattedDateRange,
            startTime = startTime,
            endTime = endTime,
            kpi = kpi,
            secondary = secondary,
            dailyItems = dailyItems,
            monthlyItems = monthlyItems,
            yearlyMonthItems = yearlyMonthItems,
            transactions = transactions,
            collectionMix = collectionMix,
            comparison = periodComparison,
            topExpenseCategory = topExpenseCategory,
            hasData = hasActivity
        )
    }

    private class DailyAccumulator(
        val dateMillis: Long,
        val formattedDate: String
    ) {
        var sales: BigDecimal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        var expenses: BigDecimal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        var billCount: Int = 0
        var creditSales: BigDecimal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        var creditCollected: BigDecimal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        var discounts: BigDecimal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
    }

    private class MonthlyAccumulator(
        val year: Int,
        val month: Int,
        val monthName: String
    ) {
        var sales: BigDecimal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        var expenses: BigDecimal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        var billCount: Int = 0
        var creditSales: BigDecimal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        var cashCollected: BigDecimal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        var creditCollected: BigDecimal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        var discounts: BigDecimal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
    }
}
