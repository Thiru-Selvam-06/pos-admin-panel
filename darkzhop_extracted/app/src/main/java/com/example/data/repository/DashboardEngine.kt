package com.example.data.repository

import com.example.data.model.CustomerEntity
import com.example.data.model.CustomerLedgerEngine
import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.RefundRecordEntity
import com.example.data.model.RefundSettlementStatus
import com.example.data.model.ReturnDocumentStatus
import com.example.data.model.SaleWithItems
import com.example.data.model.SalesReturnWithItems
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Single data point for the 7-Day / 14-Day / 30-Day sales trend chart
 * integrated inside the Dashboard Hero Performance Card.
 */
data class DailySalesTrendPoint(
    val dayKey: String,
    val dateLabel: String,       // e.g. "26 Sep" or "Today"
    val fullDateText: String,    // e.g. "26 Sep 2026"
    val salesAmount: Double,
    val isToday: Boolean,
    val barRatio: Float          // 0f..1f relative to peak sales in timeframe
)

/**
 * Display item for the "Today's Bills" card on the Home Dashboard.
 * Accurately tracks payment method identity, customer/staff attribution,
 * and synchronized credit paid / pending amounts from real payment records.
 */
data class DashboardBillDisplayItem(
    val saleItem: SaleWithItems,
    val billId: Long,
    val billNumber: String,
    val displayBillTitle: String, // "Bill #82224"
    val timeFormatted: String,    // "12:47 PM"
    val partyName: String,        // "Walk-in" or "Priya"
    val paymentMethod: String,    // "CASH", "UPI", "CARD", "CREDIT", etc.
    val totalAmount: Double,
    val isCredit: Boolean,
    val paidAmount: Double,
    val pendingAmount: Double,
    val isEdited: Boolean
)

/**
 * Comprehensive, verified metrics for the Home Dashboard.
 * Reconciles strictly with the application's actual data sources.
 */
data class DashboardMetrics(
    val todaySales: Double,
    val yesterdaySales: Double,
    val salesGrowthPct: Double,
    val hasSalesGrowth: Boolean,

    val todayProfit: Double,
    val yesterdayProfit: Double,
    val profitGrowthPct: Double,
    val hasProfitGrowth: Boolean,

    val avgBill: Double,
    val yesterdayAvgBill: Double,
    val avgBillGrowthPct: Double,
    val hasAvgBillGrowth: Boolean,

    val todayBillsCount: Int,
    val yesterdayBillsCount: Int,
    val billsGrowthPct: Double,
    val hasBillsGrowth: Boolean,

    val newCustomersToday: Int,
    val newCustomersGrowthPct: Double,
    val hasNewCustomersGrowth: Boolean,

    val totalCustomers: Int,
    val newCustomersLabel: String, // e.g. "+2 today"

    val salesTrend: List<DailySalesTrendPoint>,
    val todayBills: List<DashboardBillDisplayItem>,
    val totalTodayBillsCount: Int
)

/**
 * Central computation engine for Home Dashboard metrics, sales trend,
 * customer statistics, and synchronized credit payment states.
 */
object DashboardEngine {

    /**
     * Calculates the start and end epoch milliseconds of a calendar day
     * relative to today (0 = today, -1 = yesterday, etc.).
     */
    fun getDayStartEnd(calendar: Calendar, dayOffsetFromToday: Int): Pair<Long, Long> {
        val cal = calendar.clone() as Calendar
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (dayOffsetFromToday != 0) {
            cal.add(Calendar.DAY_OF_YEAR, dayOffsetFromToday)
        }
        val start = cal.timeInMillis
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        val end = cal.timeInMillis
        return Pair(start, end)
    }

    /**
     * Computes percentage growth comparing today to yesterday.
     * Returns Pair(growthPercentage, isReliableComparison).
     */
    fun calculateGrowth(current: Double, previous: Double): Pair<Double, Boolean> {
        return when {
            previous > 0.001 -> {
                val pct = ((current - previous) / previous) * 100.0
                Pair(pct, true)
            }
            current > 0.001 -> {
                Pair(100.0, true)
            }
            else -> {
                Pair(0.0, false)
            }
        }
    }

    /**
     * Builds real-time credit payment allocation map.
     * Reconciles direct bill allocations and unallocated customer payments
     * oldest-first, matching CustomerLedgerModels exactly.
     */
    fun computeCreditAllocations(
        allSales: List<SaleWithItems>,
        allPayments: List<CustomerPaymentEntity>
    ): Map<Long, Double> {
        val directMap = mutableMapOf<Long, Double>()
        val generalMap = mutableMapOf<String, Double>()

        for (p in allPayments) {
            if (p.isReversed) continue
            val allocations = CustomerLedgerEngine.parseAllocatedBillsJson(p.allocatedBillsJson)
            if (allocations.isNotEmpty()) {
                allocations.forEach { (billId, amt) ->
                    directMap[billId] = (directMap[billId] ?: 0.0) + amt
                }
            } else if (p.referenceBillId != null && p.referenceBillId > 0) {
                directMap[p.referenceBillId] = (directMap[p.referenceBillId] ?: 0.0) + p.amount
            } else {
                val key = if (p.customerId.isNotBlank()) p.customerId else p.customerName.trim().lowercase()
                generalMap[key] = (generalMap[key] ?: 0.0) + p.amount
            }
        }

        // Apply unallocated customer general payments oldest-first
        val sortedCreditSales = allSales
            .filter { it.sale.status != "REFUNDED" && it.sale.status != "CANCELLED" && CustomerLedgerEngine.isCreditSale(it.sale) }
            .sortedBy { it.sale.timestamp }

        val remainingGeneral = generalMap.toMutableMap()
        val finalMap = directMap.toMutableMap()

        for (saleItem in sortedCreditSales) {
            val s = saleItem.sale
            val key = if (s.customerId.isNotBlank()) s.customerId else s.customerName.trim().lowercase()
            val avail = remainingGeneral[key] ?: 0.0
            val direct = finalMap[s.id] ?: 0.0
            val needed = maxOf(0.0, s.totalAmount - direct)
            val applied = minOf(needed, avail)
            if (applied > 0.0) {
                finalMap[s.id] = direct + applied
                remainingGeneral[key] = maxOf(0.0, avail - applied)
            }
        }

        return finalMap
    }

    /**
     * Primary metrics computation called whenever sales, customers, or payments update.
     */
    fun computeDashboardMetrics(
        salesList: List<SaleWithItems>,
        customersList: List<CustomerEntity>,
        paymentsList: List<CustomerPaymentEntity>,
        trendDays: Int = 7,
        referenceNow: Long = System.currentTimeMillis(),
        salesReturns: List<SalesReturnWithItems> = emptyList(),
        refundRecords: List<RefundRecordEntity> = emptyList()
    ): DashboardMetrics {
        val cal = Calendar.getInstance().apply { timeInMillis = referenceNow }

        val (todayStart, todayEnd) = getDayStartEnd(cal, 0)
        val (yesterdayStart, yesterdayEnd) = getDayStartEnd(cal, -1)

        // Valid completed sales (exclude drafts, refunds, cancellations, voids)
        val validSales = salesList.filter {
            val st = it.sale.status.trim().uppercase()
            st != "REFUNDED" && st != "CANCELLED" && st != "VOIDED" && st != "DRAFT"
        }

        val acceptedReturns = salesReturns.filter {
            it.salesReturn.status != ReturnDocumentStatus.REVERSED.code
        }
        val standaloneRefunds = refundRecords.filter {
            it.returnId == null &&
                it.status != RefundSettlementStatus.REVERSED.code &&
                it.status != RefundSettlementStatus.FAILED.code
        }

        fun returnDeductionInRange(startMs: Long, endMs: Long): Double {
            val retVal = acceptedReturns
                .filter { it.salesReturn.timestamp in startMs..endMs }
                .sumOf { it.salesReturn.totalReturnValue }
            val standaloneVal = standaloneRefunds
                .filter { it.createdAt in startMs..endMs }
                .sumOf { it.approvedAmount }
            return retVal + standaloneVal
        }

        // 1. TODAY'S SALES & PROFIT
        val todaySalesItems = validSales.filter { it.sale.timestamp in todayStart..todayEnd }
        val todayReturnDeduction = returnDeductionInRange(todayStart, todayEnd)
        val todaySales = (todaySalesItems.sumOf { it.sale.totalAmount } - todayReturnDeduction).coerceAtLeast(0.0)
        val todayProfit = todaySalesItems.sumOf { it.profit } - todayReturnDeduction
        val todayBillsCount = todaySalesItems.size

        // 2. YESTERDAY'S SALES & PROFIT
        val yesterdaySalesItems = validSales.filter { it.sale.timestamp in yesterdayStart..yesterdayEnd }
        val yesterdayReturnDeduction = returnDeductionInRange(yesterdayStart, yesterdayEnd)
        val yesterdaySales = (yesterdaySalesItems.sumOf { it.sale.totalAmount } - yesterdayReturnDeduction).coerceAtLeast(0.0)
        val yesterdayProfit = yesterdaySalesItems.sumOf { it.profit } - yesterdayReturnDeduction
        val yesterdayBillsCount = yesterdaySalesItems.size

        // Percentage comparisons
        val (salesGrowthPct, hasSalesGrowth) = calculateGrowth(todaySales, yesterdaySales)
        val (profitGrowthPct, hasProfitGrowth) = calculateGrowth(todayProfit, yesterdayProfit)

        // 3. AVG BILL & TOTAL BILLS
        val avgBill = if (todayBillsCount > 0) todaySales / todayBillsCount else 0.0
        val yesterdayAvgBill = if (yesterdayBillsCount > 0) yesterdaySales / yesterdayBillsCount else 0.0
        val (avgBillGrowthPct, hasAvgBillGrowth) = calculateGrowth(avgBill, yesterdayAvgBill)
        val (billsGrowthPct, hasBillsGrowth) = calculateGrowth(todayBillsCount.toDouble(), yesterdayBillsCount.toDouble())

        // 4. CUSTOMERS
        val uniqueSaleCustomerNames = validSales.map { it.sale.customerName.trim() }
            .filter { it.isNotBlank() && !it.equals("Walk-in Customer", ignoreCase = true) && !it.equals("Walk-in", ignoreCase = true) }
            .distinct()

        val totalCustomers = maxOf(customersList.size, uniqueSaleCustomerNames.size)

        // New customers created or transacted today
        val customersCreatedToday = customersList.count { it.createdAt in todayStart..todayEnd }
        val firstTransactedToday = uniqueSaleCustomerNames.count { name ->
            val firstTx = validSales.filter { it.sale.customerName.equals(name, ignoreCase = true) }
                .minByOrNull { it.sale.timestamp }
            firstTx != null && firstTx.sale.timestamp in todayStart..todayEnd
        }
        val newCustomersToday = maxOf(customersCreatedToday, firstTransactedToday)

        val customersCreatedYesterday = customersList.count { it.createdAt in yesterdayStart..yesterdayEnd }
        val (newCustomersGrowthPct, hasNewCustomersGrowth) = calculateGrowth(
            newCustomersToday.toDouble(),
            customersCreatedYesterday.toDouble()
        )
        val newCustomersLabel = "+$newCustomersToday today"

        // 5. SALES TREND (N DAYS: 7, 14, 30)
        val trendPoints = mutableListOf<DailySalesTrendPoint>()
        val dayFormat = SimpleDateFormat("d MMM", Locale.ENGLISH)
        val fullFormat = SimpleDateFormat("d MMM yyyy", Locale.ENGLISH)

        for (offset in (-(trendDays - 1))..0) {
            val (dStart, dEnd) = getDayStartEnd(cal, offset)
            val grossDaySales = validSales
                .filter { it.sale.timestamp in dStart..dEnd }
                .sumOf { it.sale.totalAmount }
            val dSales = (grossDaySales - returnDeductionInRange(dStart, dEnd)).coerceAtLeast(0.0)

            val isToday = (offset == 0)
            val dateLabel = if (isToday) "Today" else dayFormat.format(Date(dStart))
            val fullDate = fullFormat.format(Date(dStart))
            val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date(dStart))

            trendPoints.add(
                DailySalesTrendPoint(
                    dayKey = dayKey,
                    dateLabel = dateLabel,
                    fullDateText = fullDate,
                    salesAmount = dSales,
                    isToday = isToday,
                    barRatio = 0f // computed below
                )
            )
        }

        val maxTrendSales = trendPoints.maxOfOrNull { it.salesAmount } ?: 0.0
        val trendWithRatios = trendPoints.map { pt ->
            val ratio = if (maxTrendSales > 0.0) {
                (pt.salesAmount / maxTrendSales).toFloat().coerceIn(0.12f, 1f)
            } else {
                0.12f
            }
            pt.copy(barRatio = ratio)
        }

        // 6. TODAY'S BILLS (WITH CREDIT RECONCILIATION)
        val creditAllocations = computeCreditAllocations(salesList, paymentsList)
        val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())

        val billsSource = if (todaySalesItems.isNotEmpty()) {
            todaySalesItems.sortedByDescending { it.sale.timestamp }
        } else {
            // When today has no bills yet, gracefully display most recent valid sales
            validSales.sortedByDescending { it.sale.timestamp }
        }

        val billItems = billsSource.take(6).map { saleItem ->
            val s = saleItem.sale
            val rawReceipt = s.receiptNumber
            val cleanNum = if (rawReceipt.startsWith("REC-") || rawReceipt.startsWith("INV-")) {
                rawReceipt.substringAfterLast("-")
            } else {
                rawReceipt
            }

            val isCredit = CustomerLedgerEngine.isCreditSale(s)
            val paid = creditAllocations[s.id] ?: 0.0
            val pending = maxOf(0.0, s.totalAmount - paid)

            val party = when {
                s.customerName.isNotBlank() && !s.customerName.equals("Walk-in Customer", ignoreCase = true) -> s.customerName
                else -> "Walk-in"
            }

            val isEdited = s.status == "ADJUSTED" || s.customerNote.contains("Edited", ignoreCase = true)

            DashboardBillDisplayItem(
                saleItem = saleItem,
                billId = s.id,
                billNumber = cleanNum,
                displayBillTitle = "Bill #$cleanNum",
                timeFormatted = timeFormat.format(Date(s.timestamp)),
                partyName = party,
                paymentMethod = s.paymentMethod,
                totalAmount = s.totalAmount,
                isCredit = isCredit,
                paidAmount = paid,
                pendingAmount = pending,
                isEdited = isEdited
            )
        }

        return DashboardMetrics(
            todaySales = todaySales,
            yesterdaySales = yesterdaySales,
            salesGrowthPct = salesGrowthPct,
            hasSalesGrowth = hasSalesGrowth,

            todayProfit = todayProfit,
            yesterdayProfit = yesterdayProfit,
            profitGrowthPct = profitGrowthPct,
            hasProfitGrowth = hasProfitGrowth,

            avgBill = avgBill,
            yesterdayAvgBill = yesterdayAvgBill,
            avgBillGrowthPct = avgBillGrowthPct,
            hasAvgBillGrowth = hasAvgBillGrowth,

            todayBillsCount = todayBillsCount,
            yesterdayBillsCount = yesterdayBillsCount,
            billsGrowthPct = billsGrowthPct,
            hasBillsGrowth = hasBillsGrowth,

            newCustomersToday = newCustomersToday,
            newCustomersGrowthPct = newCustomersGrowthPct,
            hasNewCustomersGrowth = hasNewCustomersGrowth,

            totalCustomers = totalCustomers,
            newCustomersLabel = newCustomersLabel,

            salesTrend = trendWithRatios,
            todayBills = billItems,
            totalTodayBillsCount = todayBillsCount
        )
    }
}
