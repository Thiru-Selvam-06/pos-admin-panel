package com.example.ui.screens.reports.sales

import androidx.compose.ui.graphics.Color
import com.example.data.model.SaleWithItems

/**
 * Design system colors matching reference image.
 */
object SalesReportTheme {
    val Background = Color(0xFFF8FAFC)
    val SurfaceWhite = Color(0xFFFFFFFF)
    val TextNavy = Color(0xFF14243B)
    val TextMuted = Color(0xFF64748B)
    val PrimaryBlue = Color(0xFF1266F6)
    val PaleBlueBg = Color(0xFFEEF2FF)
    val BarLightBlue = Color(0xFFBFDBFE)
    val CardBorder = Color(0xFFE2E8F0)
    val CollectedGreen = Color(0xFF16B66B)
    val CollectedGreenBg = Color(0xFFDCFCE7)
    val DueAmber = Color(0xFFF2A51A)
    val DueAmberBg = Color(0xFFFEF3C7)
}

/**
 * Clean currency formatter for POS sales reports (e.g. ₹55,500, ₹50,000, ₹5,500, ₹0).
 */
fun formatSalesAmount(amount: Double, symbol: String = "₹"): String {
    val isNegative = amount < -0.001
    val rounded = Math.round(Math.abs(amount))
    val s = rounded.toString()
    val len = s.length
    val formattedLong = if (len <= 3) {
        s
    } else {
        val lastThree = s.substring(len - 3)
        val rest = s.substring(0, len - 3)
        val restFormatted = StringBuilder()
        var count = 0
        for (i in rest.length - 1 downTo 0) {
            restFormatted.insert(0, rest[i])
            count++
            if (count % 2 == 0 && i > 0) {
                restFormatted.insert(0, ',')
            }
        }
        "$restFormatted,$lastThree"
    }
    return if (isNegative) "-$symbol$formattedLong" else "$symbol$formattedLong"
}

/**
 * Supported date range modes for the Sales Report.
 */
enum class SalesReportDateRange(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    LAST_7_DAYS("Last 7 Days"),
    THIS_WEEK("This Week"),
    THIS_MONTH("This Month"),
    THIS_YEAR("This Year"),
    CUSTOM("Custom")
}

/**
 * Grouping intervals for time-based aggregation.
 */
enum class SalesTimeGrouping(val label: String) {
    HOUR("Hour"),
    DAY("Day"),
    WEEK("Week"),
    MONTH("Month")
}

/**
 * A time bucket on the chart (hourly, daily, weekly, or monthly).
 */
data class SalesChartBucket(
    val id: String,                // e.g. "hour_20" or "day_20261012"
    val startTimestamp: Long,
    val endTimestamp: Long,
    val label: String,             // Short label for X-axis: "8 PM", "12 AM", "Mon", "12 Oct"
    val periodTitle: String,       // Full period title: "8 PM – 9 PM", "Monday · 12 Oct"
    val totalSales: Double,        // Reconciled sales amount
    val distinctBillsCount: Int,   // Number of distinct sales/bills
    val collectedAmount: Double,   // Total collected so far
    val dueAmount: Double,         // Total due
    val matchingSales: List<SaleWithItems> = emptyList(),
    val hourOfDay: Int = -1        // 0..23 for hourly grouping
)

/**
 * Comprehensive aggregated metrics for a selected date range.
 */
data class SalesReportSummaryMetrics(
    val dateRange: SalesReportDateRange,
    val grouping: SalesTimeGrouping = SalesTimeGrouping.HOUR,
    val startDate: Long,
    val endDate: Long,
    val dateDisplayLabel: String,         // e.g. "Today · 12 Oct" or "12 Oct 2026"
    val totalSales: Double,
    val distinctBillsCount: Int,
    val collectedAmount: Double,
    val dueAmount: Double,
    val collectedPercentage: Int,         // 0..100
    val duePercentage: Int,               // 0..100
    val buckets: List<SalesChartBucket>,  // Complete buckets (all 24 hours for daily)
    val maxBucketSales: Double,           // Max value for chart Y-axis scale
    val allMatchingSales: List<SaleWithItems>,
    val recentSales: List<SaleWithItems>  // Top recent sales for overview
)

/**
 * Navigation state within the Sales Report flow.
 */
sealed class SalesReportScreenDestination {
    object OVERVIEW : SalesReportScreenDestination()
    data class TIMELINE(val selectedBucketId: String? = null) : SalesReportScreenDestination()
    data class FILTERED_BILLS(val bucketId: String) : SalesReportScreenDestination()
    data class INVOICE_DETAIL(val saleWithItems: SaleWithItems) : SalesReportScreenDestination()
}
