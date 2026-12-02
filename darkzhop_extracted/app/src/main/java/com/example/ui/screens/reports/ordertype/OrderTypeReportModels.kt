package com.example.ui.screens.reports.ordertype

import androidx.compose.ui.graphics.Color
import com.example.data.model.SaleWithItems

/**
 * Timeframe presets for Order Type Report.
 */
enum class OrderTypeTimeframe(val label: String) {
    TODAY("Today"),
    DAYS_7("7 Days"),
    DAYS_30("30 Days"),
    CUSTOM("Custom")
}

/**
 * Screen state within the Order Type Report workflow.
 */
enum class OrderTypeFlowScreen {
    MAIN_OVERVIEW,       // Screen 1: Order Types Main Screen
    ORDER_TYPE_DETAIL,   // Screens 2, 3, 5: Order Type Detail (Overview, Products, Orders)
    PRODUCT_DETAIL,      // Screen 4: Product Detail from Order Type
    BILL_DETAILS         // Screen 6: Canonical Bill Details
}

/**
 * Tabs inside Order Type Detail screen.
 */
enum class OrderTypeDetailTab(val label: String) {
    OVERVIEW("Overview"),
    PRODUCTS("Products"),
    ORDERS("Orders")
}

/**
 * Summary card item on the Main Screen list.
 */
data class OrderTypeSummaryItem(
    val id: String,
    val name: String,
    val orderCount: Int,
    val totalSales: Double,
    val sharePercent: Double,
    val avgOrderValue: Double,
    val colorHex: String,
    val iconType: String,
    val prevOrderCount: Int = 0,
    val prevTotalSales: Double = 0.0,
    val growthSalesPercent: Double? = null,
    val growthOrdersPercent: Double? = null
)

/**
 * Aggregate report for the Main Screen.
 */
data class OrderTypeOverallReport(
    val totalOrders: Int,
    val prevTotalOrders: Int,
    val growthOrdersPercent: Double?,
    val totalSales: Double,
    val prevTotalSales: Double,
    val growthSalesPercent: Double?,
    val orderTypesCount: Int,
    val prevOrderTypesCount: Int,
    val growthOrderTypesDiff: Int,
    val avgOrderValue: Double,
    val prevAvgOrderValue: Double,
    val growthAovPercent: Double?,
    val orderTypes: List<OrderTypeSummaryItem>,
    val timeframe: OrderTypeTimeframe,
    val dateRangeText: String,
    val startTimestamp: Long,
    val endTimestamp: Long
)

/**
 * Hourly / Daily performance bar for charts.
 */
data class OrderTypeChartBar(
    val label: String,
    val sales: Double,
    val orders: Int,
    val fullTimeRangeLabel: String
)

/**
 * Payment Mix item.
 */
data class OrderTypePaymentMixItem(
    val methodName: String,
    val amount: Double,
    val sharePercent: Double,
    val colorHex: String
)

/**
 * Single Highlights card data for Overview tab.
 */
data class OrderTypeHighlights(
    val peakHourTime: String,
    val peakHourSales: Double,
    val peakHourSharePercent: Double,
    val topProductName: String,
    val topProductSales: Double,
    val avgItemsPerOrder: Double,
    val busiestDayText: String? = null,
    val busiestDaySales: Double? = null
)

/**
 * Product item row in Products tab.
 */
data class OrderTypeProductItem(
    val productId: Long,
    val productName: String,
    val category: String,
    val qtySold: Int,
    val totalSales: Double,
    val shareOfOrderTypeSales: Double,
    val avgSellingPrice: Double,
    val iconName: String = "fastfood",
    val colorHex: String = "#4F46E5"
)

/**
 * Related bill row in Product Detail.
 */
data class ProductRelatedBillItem(
    val saleWithItems: SaleWithItems,
    val billNumber: String,
    val timestamp: Long,
    val customerName: String,
    val productQty: Int,
    val productSales: Double,
    val billStatus: String
)

/**
 * Bill row in Orders tab.
 */
data class OrderTypeBillItem(
    val saleWithItems: SaleWithItems,
    val billNumber: String,
    val timestamp: Long,
    val customerName: String,
    val customerPhone: String,
    val paymentSummary: String,
    val splitAllocations: List<Pair<String, Double>>,
    val billStatus: String,
    val totalAmount: Double,
    val orderType: String,
    val attendee: String,
    val table: String
)

/**
 * Detailed report state for a single Order Type.
 */
data class OrderTypeDetailReport(
    val orderTypeName: String,
    val iconType: String,
    val colorHex: String,
    val totalOrders: Int,
    val prevTotalOrders: Int,
    val growthOrdersPercent: Double?,
    val totalSales: Double,
    val prevTotalSales: Double,
    val growthSalesPercent: Double?,
    val avgOrderValue: Double,
    val prevAvgOrderValue: Double,
    val growthAovPercent: Double?,
    val performanceBars: List<OrderTypeChartBar>,
    val chartTitle: String,
    val paymentMix: List<OrderTypePaymentMixItem>,
    val highlights: OrderTypeHighlights,
    val products: List<OrderTypeProductItem>,
    val bills: List<OrderTypeBillItem>,
    val timeframe: OrderTypeTimeframe,
    val dateRangeText: String
)

/**
 * Design system colors for Order Type Report.
 */
object OrderTypeTheme {
    val ScreenBg = Color(0xFFF8FAFC)
    val CardBg = Color.White
    val CardBorder = Color(0xFFE2E8F0)
    val TextDark = Color(0xFF0F172A)
    val TextMuted = Color(0xFF64748B)
    val PrimaryIndigo = Color(0xFF4F46E5)
    val PrimaryIndigoLight = Color(0xFFEEF2FF)
    val PositiveGreen = Color(0xFF16A34A)
    val PositiveGreenBg = Color(0xFFDCFCE7)
    val WarningAmber = Color(0xFFD97706)
    val WarningAmberBg = Color(0xFFFEF3C7)
    val DangerRed = Color(0xFFDC2626)
    val DangerRedBg = Color(0xFFFEE2E2)

    // Palette for charts and categories
    val ColorDineIn = Color(0xFF3B82F6)    // Blue
    val ColorTakeaway = Color(0xFF8B5CF6)  // Purple / Violet
    val ColorDelivery = Color(0xFF10B981)  // Green / Emerald
    val ColorSale = Color(0xFFF59E0B)      // Amber / Orange
    val ColorRetail = Color(0xFF06B6D4)    // Cyan
    val ColorWalkIn = Color(0xFFEC4899)    // Pink
    val ColorUnassigned = Color(0xFF64748B)// Slate Gray

    fun getColorForOrderType(name: String): Color {
        return when (name.trim().lowercase()) {
            "dine-in", "dine in" -> ColorDineIn
            "takeaway", "take away", "pickup" -> ColorTakeaway
            "delivery", "online delivery" -> ColorDelivery
            "sale", "direct sale" -> ColorSale
            "retail", "retail & wholesale", "wholesale" -> ColorRetail
            "walk-in", "walk in" -> ColorWalkIn
            "unassigned" -> ColorUnassigned
            else -> PrimaryIndigo
        }
    }

    fun getColorHexForOrderType(name: String): String {
        return when (name.trim().lowercase()) {
            "dine-in", "dine in" -> "#3B82F6"
            "takeaway", "take away", "pickup" -> "#8B5CF6"
            "delivery", "online delivery" -> "#10B981"
            "sale", "direct sale" -> "#F59E0B"
            "retail", "retail & wholesale", "wholesale" -> "#06B6D4"
            "walk-in", "walk in" -> "#EC4899"
            "unassigned" -> "#64748B"
            else -> "#4F46E5"
        }
    }
}
