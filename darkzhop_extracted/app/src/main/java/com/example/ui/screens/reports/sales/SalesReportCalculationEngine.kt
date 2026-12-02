package com.example.ui.screens.reports.sales

import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.RefundRecordEntity
import com.example.data.model.RefundSettlementStatus
import com.example.data.model.SaleWithItems
import com.example.data.model.SalesReturnWithItems
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

object SalesReportCalculationEngine {

    /**
     * Determines whether a sale is considered valid for sales revenue.
     */
    fun isEffectiveSale(sale: SaleWithItems): Boolean {
        val status = sale.sale.status.trim().uppercase()
        return status != "REFUNDED" && status != "CANCELLED" && status != "VOIDED"
    }

    /**
     * Computes start and end timestamps for a selected date and range mode.
     */
    fun calculateDateBounds(
        range: SalesReportDateRange,
        referenceTime: Long = System.currentTimeMillis()
    ): Pair<Long, Long> {
        val cal = Calendar.getInstance()
        cal.timeInMillis = referenceTime

        return when (range) {
            SalesReportDateRange.TODAY -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val end = cal.timeInMillis
                Pair(start, end)
            }
            SalesReportDateRange.YESTERDAY -> {
                cal.add(Calendar.DAY_OF_YEAR, -1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val end = cal.timeInMillis
                Pair(start, end)
            }
            SalesReportDateRange.LAST_7_DAYS -> {
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val end = cal.timeInMillis
                cal.add(Calendar.DAY_OF_YEAR, -6)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                Pair(start, end)
            }
            SalesReportDateRange.THIS_WEEK -> {
                cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                cal.add(Calendar.DAY_OF_WEEK, 6)
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val end = cal.timeInMillis
                Pair(start, end)
            }
            SalesReportDateRange.THIS_MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val end = cal.timeInMillis
                Pair(start, end)
            }
            SalesReportDateRange.THIS_YEAR -> {
                cal.set(Calendar.DAY_OF_YEAR, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                cal.set(Calendar.MONTH, 11)
                cal.set(Calendar.DAY_OF_MONTH, 31)
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val end = cal.timeInMillis
                Pair(start, end)
            }
            SalesReportDateRange.CUSTOM -> {
                // Default to Today if custom bounds not explicitly overridden
                calculateDateBounds(SalesReportDateRange.TODAY, referenceTime)
            }
        }
    }

    /**
     * Formats user-facing date label, e.g. "Today · 12 Oct" or "September 2026".
     */
    fun formatDisplayDateLabel(range: SalesReportDateRange, startDate: Long, endDate: Long): String {
        val startCal = Calendar.getInstance().apply { timeInMillis = startDate }
        val nowCal = Calendar.getInstance()

        val isToday = startCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
                startCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)

        val dayMonthFmt = SimpleDateFormat("dd MMM", Locale.US)
        val fullDateFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)

        return when (range) {
            SalesReportDateRange.TODAY -> {
                if (isToday) "Today · ${dayMonthFmt.format(Date(startDate))}"
                else fullDateFmt.format(Date(startDate))
            }
            SalesReportDateRange.YESTERDAY -> "Yesterday · ${dayMonthFmt.format(Date(startDate))}"
            SalesReportDateRange.LAST_7_DAYS -> "${dayMonthFmt.format(Date(startDate))} – ${dayMonthFmt.format(Date(endDate))}"
            SalesReportDateRange.THIS_WEEK -> "This Week · ${dayMonthFmt.format(Date(startDate))}"
            SalesReportDateRange.THIS_MONTH -> SimpleDateFormat("MMMM yyyy", Locale.US).format(Date(startDate))
            SalesReportDateRange.THIS_YEAR -> "Jan – Dec ${SimpleDateFormat("yyyy", Locale.US).format(Date(startDate))}"
            SalesReportDateRange.CUSTOM -> "${dayMonthFmt.format(Date(startDate))} – ${dayMonthFmt.format(Date(endDate))}"
        }
    }

    /**
     * Computes the paid / collected amount and due amount for a single sale,
     * reconciling with customer credit payments if applicable.
     */
    fun computeSalePaymentStatus(
        saleWithItems: SaleWithItems,
        payments: List<CustomerPaymentEntity>
    ): Pair<Double, Double> { // Pair(collected, due)
        val sale = saleWithItems.sale
        val statusUpper = sale.status.trim().uppercase()
        if (statusUpper == "REFUNDED" || statusUpper == "CANCELLED" || statusUpper == "VOIDED") {
            return Pair(0.0, 0.0)
        }

        val isCredit = sale.paymentMethod.contains("CREDIT", ignoreCase = true) || statusUpper == "CREDIT"
        if (!isCredit) {
            // Cash, Card, UPI, etc. are collected in full
            return Pair(sale.totalAmount, 0.0)
        }

        // Credit sale: Check if any customer payments reconcile against this bill
        val billPayments = payments.filter { payment ->
            !payment.isReversed && (
                    (payment.referenceBillId != null && payment.referenceBillId == sale.id) ||
                            (payment.referenceBillNumber.isNotBlank() && payment.referenceBillNumber == sale.receiptNumber)
                    )
        }

        val totalPaid = billPayments.sumOf { it.amount }
        val collected = totalPaid.coerceAtMost(sale.totalAmount)
        val due = (sale.totalAmount - collected).coerceAtLeast(0.0)
        return Pair(collected, due)
    }

    /**
     * Aggregates sales into 24 hourly buckets for a single day.
     * Guarantees all 24 hours (0 to 23) exist.
     */
    fun generateHourlyBuckets(
        dayTimestamp: Long,
        salesForDay: List<SaleWithItems>,
        payments: List<CustomerPaymentEntity>
    ): List<SalesChartBucket> {
        val cal = Calendar.getInstance()
        cal.timeInMillis = dayTimestamp

        // Group sales by hour of day
        val salesByHour = mutableMapOf<Int, MutableList<SaleWithItems>>()
        for (i in 0..23) {
            salesByHour[i] = mutableListOf()
        }

        for (item in salesForDay) {
            if (!isEffectiveSale(item)) continue
            cal.timeInMillis = item.sale.timestamp
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            salesByHour[hour]?.add(item)
        }

        val buckets = mutableListOf<SalesChartBucket>()
        for (hour in 0..23) {
            cal.timeInMillis = dayTimestamp
            cal.set(Calendar.HOUR_OF_DAY, hour)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val bucketStart = cal.timeInMillis

            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
            val bucketEnd = cal.timeInMillis

            val matchingSales = salesByHour[hour] ?: emptyList()
            val totalSales = matchingSales.sumOf { it.sale.totalAmount }
            val distinctCount = matchingSales.map { it.sale.id }.distinct().size

            var collectedSum = 0.0
            var dueSum = 0.0
            for (sale in matchingSales) {
                val (c, d) = computeSalePaymentStatus(sale, payments)
                collectedSum += c
                dueSum += d
            }

            val shortLabel = formatHourShort(hour)
            val periodTitle = formatHourRangeTitle(hour)

            buckets.add(
                SalesChartBucket(
                    id = "hour_$hour",
                    startTimestamp = bucketStart,
                    endTimestamp = bucketEnd,
                    label = shortLabel,
                    periodTitle = periodTitle,
                    totalSales = totalSales,
                    distinctBillsCount = distinctCount,
                    collectedAmount = collectedSum,
                    dueAmount = dueSum,
                    matchingSales = matchingSales.sortedByDescending { it.sale.timestamp },
                    hourOfDay = hour
                )
            )
        }

        return buckets
    }

    /**
     * Aggregates sales into daily buckets (for 7 days / week).
     */
    fun generateDailyBuckets(
        startDate: Long,
        endDate: Long,
        salesInRange: List<SaleWithItems>,
        payments: List<CustomerPaymentEntity>
    ): List<SalesChartBucket> {
        val buckets = mutableListOf<SalesChartBucket>()
        val cal = Calendar.getInstance()
        cal.timeInMillis = startDate
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        val dayFmt = SimpleDateFormat("EEE", Locale.US)
        val fullDayFmt = SimpleDateFormat("EEE · dd MMM", Locale.US)

        while (cal.timeInMillis <= endDate) {
            val dayStart = cal.timeInMillis
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
            val dayEnd = cal.timeInMillis

            val matching = salesInRange.filter {
                isEffectiveSale(it) && it.sale.timestamp in dayStart..dayEnd
            }
            val totalSales = matching.sumOf { it.sale.totalAmount }
            val distinctCount = matching.map { it.sale.id }.distinct().size

            var cSum = 0.0
            var dSum = 0.0
            for (s in matching) {
                val (c, d) = computeSalePaymentStatus(s, payments)
                cSum += c
                dSum += d
            }

            val isMultiWeek = (endDate - startDate) > 8 * 86400000L
            val shortLabel = if (isMultiWeek) {
                SimpleDateFormat("d MMM", Locale.US).format(Date(dayStart))
            } else {
                dayFmt.format(Date(dayStart))
            }
            val title = fullDayFmt.format(Date(dayStart))

            buckets.add(
                SalesChartBucket(
                    id = "day_${dayStart}",
                    startTimestamp = dayStart,
                    endTimestamp = dayEnd,
                    label = shortLabel,
                    periodTitle = title,
                    totalSales = totalSales,
                    distinctBillsCount = distinctCount,
                    collectedAmount = cSum,
                    dueAmount = dSum,
                    matchingSales = matching.sortedByDescending { it.sale.timestamp }
                )
            )

            cal.add(Calendar.DAY_OF_YEAR, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
        }

        return buckets
    }

    /**
     * Aggregates sales into weekly buckets for a selected month, matching Image C Phone 3 & Image D Phone 1:
     * 1-6 Sep, 7-13 Sep, 14-20 Sep, 21-27 Sep, 28-30 Sep.
     */
    fun generateWeeklyBuckets(
        startDate: Long,
        endDate: Long,
        salesInRange: List<SaleWithItems>,
        payments: List<CustomerPaymentEntity>
    ): List<SalesChartBucket> {
        val buckets = mutableListOf<SalesChartBucket>()
        val cal = Calendar.getInstance().apply { timeInMillis = startDate }
        val monthShort = SimpleDateFormat("MMM", Locale.US).format(Date(startDate))
        val maxDaysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

        // Generate 5 calendar week segments: 1..6, 7..13, 14..20, 21..27, 28..max
        val weekRanges = listOf(
            1 to 6.coerceAtMost(maxDaysInMonth),
            7 to 13.coerceAtMost(maxDaysInMonth),
            14 to 20.coerceAtMost(maxDaysInMonth),
            21 to 27.coerceAtMost(maxDaysInMonth),
            28 to maxDaysInMonth
        ).filter { it.first <= maxDaysInMonth }

        weekRanges.forEachIndexed { index, (startDay, endDay) ->
            cal.timeInMillis = startDate
            cal.set(Calendar.DAY_OF_MONTH, startDay)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val weekStart = cal.timeInMillis

            cal.set(Calendar.DAY_OF_MONTH, endDay)
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
            val weekEnd = cal.timeInMillis

            val matching = salesInRange.filter {
                isEffectiveSale(it) && it.sale.timestamp in weekStart..weekEnd
            }
            val totalSales = matching.sumOf { it.sale.totalAmount }
            val distinctCount = matching.map { it.sale.id }.distinct().size

            var cSum = 0.0
            var dSum = 0.0
            for (s in matching) {
                val (c, d) = computeSalePaymentStatus(s, payments)
                cSum += c
                dSum += d
            }

            val shortLabel = "$startDay–$endDay\n$monthShort"
            val title = "$startDay – $endDay $monthShort"

            buckets.add(
                SalesChartBucket(
                    id = "week_${index + 1}",
                    startTimestamp = weekStart,
                    endTimestamp = weekEnd,
                    label = shortLabel,
                    periodTitle = title,
                    totalSales = totalSales,
                    distinctBillsCount = distinctCount,
                    collectedAmount = cSum,
                    dueAmount = dSum,
                    matchingSales = matching.sortedByDescending { it.sale.timestamp }
                )
            )
        }
        return buckets
    }

    /**
     * Aggregates sales into monthly buckets for a year, matching Image D Phone 2:
     * Jan, Feb, Mar, Apr, May, Jun, Jul, Aug, Sep, Oct, Nov, Dec.
     */
    fun generateMonthlyBuckets(
        startDate: Long,
        endDate: Long,
        salesInRange: List<SaleWithItems>,
        payments: List<CustomerPaymentEntity>
    ): List<SalesChartBucket> {
        val buckets = mutableListOf<SalesChartBucket>()
        val cal = Calendar.getInstance().apply { timeInMillis = startDate }
        val year = cal.get(Calendar.YEAR)
        val monthNames = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        val fullMonthFmt = SimpleDateFormat("MMMM yyyy", Locale.US)

        for (m in 0..11) {
            cal.set(Calendar.YEAR, year)
            cal.set(Calendar.MONTH, m)
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val mStart = cal.timeInMillis

            cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
            val mEnd = cal.timeInMillis

            val matching = salesInRange.filter {
                isEffectiveSale(it) && it.sale.timestamp in mStart..mEnd
            }
            val totalSales = matching.sumOf { it.sale.totalAmount }
            val distinctCount = matching.map { it.sale.id }.distinct().size

            var cSum = 0.0
            var dSum = 0.0
            for (s in matching) {
                val (c, d) = computeSalePaymentStatus(s, payments)
                cSum += c
                dSum += d
            }

            buckets.add(
                SalesChartBucket(
                    id = "month_$m",
                    startTimestamp = mStart,
                    endTimestamp = mEnd,
                    label = monthNames[m],
                    periodTitle = fullMonthFmt.format(Date(mStart)),
                    totalSales = totalSales,
                    distinctBillsCount = distinctCount,
                    collectedAmount = cSum,
                    dueAmount = dSum,
                    matchingSales = matching.sortedByDescending { it.sale.timestamp }
                )
            )
        }
        return buckets
    }

    /**
     * Comprehensive aggregation of all metrics for the Sales Report.
     */
    fun computeSummaryMetrics(
        sales: List<SaleWithItems>,
        payments: List<CustomerPaymentEntity>,
        dateRange: SalesReportDateRange = SalesReportDateRange.TODAY,
        grouping: SalesTimeGrouping? = null,
        customStartDate: Long? = null,
        customEndDate: Long? = null,
        salesReturns: List<SalesReturnWithItems> = emptyList(),
        refundRecords: List<RefundRecordEntity> = emptyList()
    ): SalesReportSummaryMetrics {
        val (start, end) = if (customStartDate != null && customEndDate != null) {
            Pair(customStartDate, customEndDate)
        } else {
            calculateDateBounds(dateRange)
        }

        val matchingSales = sales.filter { item ->
            isEffectiveSale(item) && item.sale.timestamp in start..end
        }

        val grossSales = matchingSales.sumOf { it.sale.totalAmount }
        val distinctCount = matchingSales.map { it.sale.id }.distinct().size

        // Reconcile net sales against accepted sales returns in range + standalone refunds (returnId == null)
        // NEVER subtract both a salesReturn and its linked refundRecord!
        val periodReturnsTotal = salesReturns
            .filter { it.salesReturn.status != "REVERSED" && it.salesReturn.timestamp in start..end }
            .sumOf { it.salesReturn.totalReturnValue }
        val periodStandaloneRefunds = refundRecords
            .filter {
                it.returnId == null &&
                    it.createdAt in start..end &&
                    it.status != RefundSettlementStatus.REVERSED.code &&
                    it.status != RefundSettlementStatus.FAILED.code
            }
            .sumOf { it.paidAmount }
        val totalSales = (grossSales - periodReturnsTotal - periodStandaloneRefunds).coerceAtLeast(0.0)

        var totalCollected = 0.0
        var totalDue = 0.0
        for (item in matchingSales) {
            val (c, d) = computeSalePaymentStatus(item, payments)
            totalCollected += c
            totalDue += d
        }
        val periodCashUpiRefundsPaid = refundRecords
            .filter {
                it.createdAt in start..end &&
                    it.status != RefundSettlementStatus.REVERSED.code &&
                    it.status != RefundSettlementStatus.FAILED.code
            }
            .sumOf { it.paidAmount }
        totalCollected = (totalCollected - periodCashUpiRefundsPaid).coerceAtLeast(0.0)

        // Percentage calculations
        val totalRevenueForPercent = totalCollected + totalDue
        val (collectedPct, duePct) = if (totalRevenueForPercent > 0.0) {
            val cPct = ((totalCollected / totalRevenueForPercent) * 100.0).roundToInt()
            val dPct = 100 - cPct
            Pair(cPct, dPct)
        } else {
            Pair(100, 0)
        }

        val isSingleDay = dateRange == SalesReportDateRange.TODAY ||
                dateRange == SalesReportDateRange.YESTERDAY ||
                (end - start <= 86400000L * 1.5)

        val isMonthRange = dateRange == SalesReportDateRange.THIS_MONTH ||
                (end - start in (86400000L * 25)..(86400000L * 35))

        val isYearRange = dateRange == SalesReportDateRange.THIS_YEAR ||
                (end - start > 86400000L * 35)

        val effectiveGrouping = grouping ?: when {
            isSingleDay -> SalesTimeGrouping.HOUR
            isMonthRange -> SalesTimeGrouping.WEEK
            isYearRange -> SalesTimeGrouping.MONTH
            else -> SalesTimeGrouping.DAY
        }

        val buckets = when (effectiveGrouping) {
            SalesTimeGrouping.HOUR -> generateHourlyBuckets(start, matchingSales, payments)
            SalesTimeGrouping.WEEK -> generateWeeklyBuckets(start, end, matchingSales, payments)
            SalesTimeGrouping.MONTH -> generateMonthlyBuckets(start, end, matchingSales, payments)
            SalesTimeGrouping.DAY -> generateDailyBuckets(start, end, matchingSales, payments)
        }

        val maxSales = buckets.maxOfOrNull { it.totalSales } ?: 0.0
        val maxBucketSales = if (maxSales <= 0.0) 10000.0 else maxSales

        val dateDisplayLabel = formatDisplayDateLabel(dateRange, start, end)

        val recentSales = matchingSales
            .sortedByDescending { it.sale.timestamp }
            .take(10)

        return SalesReportSummaryMetrics(
            dateRange = dateRange,
            grouping = effectiveGrouping,
            startDate = start,
            endDate = end,
            dateDisplayLabel = dateDisplayLabel,
            totalSales = totalSales,
            distinctBillsCount = distinctCount,
            collectedAmount = totalCollected,
            dueAmount = totalDue,
            collectedPercentage = collectedPct,
            duePercentage = duePct,
            buckets = buckets,
            maxBucketSales = maxBucketSales,
            allMatchingSales = matchingSales,
            recentSales = recentSales
        )
    }

    /**
     * Helpers for time display.
     */
    fun formatHourShort(hour: Int): String {
        return when (hour) {
            0 -> "12 AM"
            12 -> "12 PM"
            in 1..11 -> "$hour AM"
            else -> "${hour - 12} PM"
        }
    }

    fun formatHourRangeTitle(hour: Int): String {
        val startStr = formatHourShort(hour)
        val nextHour = (hour + 1) % 24
        val endStr = formatHourShort(nextHour)
        return "$startStr – $endStr"
    }

    /**
     * Returns adjacent hours for "Nearby hours".
     */
    fun getNearbyHourlyBuckets(
        selectedHour: Int,
        allBuckets: List<SalesChartBucket>,
        count: Int = 4
    ): List<SalesChartBucket> {
        val nearbyList = mutableListOf<SalesChartBucket>()
        val candidates = listOf(
            selectedHour - 1,
            selectedHour - 2,
            selectedHour - 3,
            selectedHour - 4,
            selectedHour + 1,
            selectedHour + 2
        )

        for (h in candidates) {
            if (h in 0..23 && h != selectedHour) {
                allBuckets.find { it.hourOfDay == h }?.let { nearbyList.add(it) }
            }
            if (nearbyList.size >= count) break
        }

        if (nearbyList.size < count) {
            for (b in allBuckets) {
                if (b.hourOfDay != selectedHour && !nearbyList.contains(b)) {
                    nearbyList.add(b)
                }
                if (nearbyList.size >= count) break
            }
        }

        return nearbyList
    }

    /**
     * General nearby/breakdown buckets matching Images A, C, D:
     * - Hourly: "Nearby hours"
     * - Daily: "Nearby days"
     * - Weekly: "Weeks in [Month]" (returns all weeks in the month)
     * - Monthly: "Nearby months"
     */
    fun getNearbyBuckets(
        selectedBucket: SalesChartBucket?,
        allBuckets: List<SalesChartBucket>,
        grouping: SalesTimeGrouping,
        count: Int = 4
    ): Pair<String, List<SalesChartBucket>> {
        if (allBuckets.isEmpty()) return Pair("Nearby", emptyList())

        return when (grouping) {
            SalesTimeGrouping.HOUR -> {
                val hour = selectedBucket?.hourOfDay ?: 20
                Pair("Nearby hours", getNearbyHourlyBuckets(hour, allBuckets, count))
            }
            SalesTimeGrouping.WEEK -> {
                // Return all week breakdown items for the month (matching Image C Phone 3 & Image D Phone 1)
                val cal = Calendar.getInstance().apply { timeInMillis = allBuckets.first().startTimestamp }
                val monthName = SimpleDateFormat("MMMM", Locale.US).format(Date(cal.timeInMillis))
                Pair("Weeks in $monthName", allBuckets)
            }
            SalesTimeGrouping.MONTH -> {
                val currentIndex = allBuckets.indexOfFirst { it.id == selectedBucket?.id }
                val nearby = mutableListOf<SalesChartBucket>()
                if (currentIndex > 0) nearby.add(allBuckets[currentIndex - 1])
                if (currentIndex >= 0 && currentIndex < allBuckets.size - 1) nearby.add(allBuckets[currentIndex + 1])
                if (nearby.isEmpty()) {
                    allBuckets.filter { it.id != selectedBucket?.id }.take(count).let { nearby.addAll(it) }
                }
                Pair("Nearby months", nearby)
            }
            SalesTimeGrouping.DAY -> {
                val currentIndex = allBuckets.indexOfFirst { it.id == selectedBucket?.id }
                val nearby = mutableListOf<SalesChartBucket>()
                if (currentIndex > 0) nearby.add(allBuckets[currentIndex - 1])
                if (currentIndex >= 0 && currentIndex < allBuckets.size - 1) nearby.add(allBuckets[currentIndex + 1])
                if (nearby.size < count) {
                    allBuckets.filter { it.id != selectedBucket?.id && !nearby.contains(it) }.take(count - nearby.size).let { nearby.addAll(it) }
                }
                Pair("Nearby days", nearby)
            }
        }
    }
}
