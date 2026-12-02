package com.example.ui.screens.reports.customer

import com.example.data.model.CustomerEntity
import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.SaleWithItems
import androidx.compose.ui.graphics.Color

/**
 * Filter for Customer Status chips:
 * All, Cleared, Outstanding, Credit
 */
enum class CustomerStatusFilter {
    ALL,
    CLEARED,
    OUTSTANDING,
    CREDIT
}

/**
 * Sort options for Customer List
 */
enum class CustomerSortOrder(val displayName: String) {
    LATEST_PURCHASE("Latest Purchase"),
    HIGHEST_PURCHASES("Highest Purchases"),
    MOST_BILLS("Most Bills"),
    HIGHEST_OUTSTANDING("Highest Outstanding"),
    OLDEST_PURCHASE("Oldest Purchase"),
    NAME_ASC("Name A–Z"),
    NAME_DESC("Name Z–A")
}

/**
 * Date range filter for customer report
 */
enum class CustomerReportDateFilter(val displayName: String) {
    ALL_TIME("All Time"),
    TODAY("Today"),
    LAST_7_DAYS("Last 7 Days"),
    LAST_30_DAYS("Last 30 Days"),
    THIS_MONTH("This Month")
}

/**
 * 4 Main Tabs of Customer Detail screen:
 * Overview, Purchases, Payments, Insights
 */
enum class CustomerDetailTab(val title: String) {
    OVERVIEW("Overview"),
    PURCHASES("Purchases"),
    PAYMENTS("Payments"),
    INSIGHTS("Insights")
}

/**
 * Navigation flow within Customer Report module
 */
enum class CustomerReportFlow {
    CUSTOMER_LIST,
    CUSTOMER_DETAIL,
    CANONICAL_BILL_DETAILS,
    RECEIVE_PAYMENT
}

/**
 * Model representing a customer in the report list.
 * Note: Customer identity is ALWAYS tied to [customerId]. Two customers with identical names
 * maintain distinct customerIds and are never merged.
 */
data class CustomerReportListItem(
    val customerId: String,
    val name: String,
    val phone: String,
    val email: String = "",
    val address: String = "",
    val gstin: String = "",
    val billsCount: Int = 0,
    val totalSpent: Double = 0.0,
    val pendingAmount: Double = 0.0,
    val isCleared: Boolean = true,
    val hasCreditHistory: Boolean = false,
    val lastPurchaseTimestamp: Long = 0L,
    val firstPurchaseTimestamp: Long = 0L,
    val paymentsCount: Int = 0,
    val totalPaid: Double = 0.0
) {
    /**
     * Customer name display logic:
     * If customer has mobile but no name, show mobile number.
     * Never show "?", "Unknown", or "Unnamed Customer" as primary identity.
     */
    val displayName: String
        get() = name.trim().ifBlank {
            phone.trim().ifBlank { "Customer $customerId" }
        }

    val displayPhone: String
        get() = phone.trim()

    val initialLetter: String
        get() {
            val trimmed = name.trim()
            return if (trimmed.isNotEmpty() && trimmed.first().isLetter()) {
                trimmed.first().uppercase()
            } else {
                "C"
            }
        }
}

/**
 * Top summary KPI metrics for the Customer List screen (2x2 grid)
 */
data class CustomerReportSummary(
    val totalCustomers: Int = 0,
    val totalPurchases: Double = 0.0,
    val paymentsReceived: Double = 0.0,
    val outstandingAmount: Double = 0.0
)

/**
 * Detailed overview metrics for Customer Detail -> Overview tab
 */
data class CustomerOverviewMetrics(
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val customerAddress: String = "",
    val customerGstin: String = "",
    val isCleared: Boolean = true,
    val outstandingAmount: Double = 0.0,
    val pendingBillsCount: Int = 0,
    val totalPurchases: Double = 0.0,
    val totalBillsCount: Int = 0,
    val paymentsReceived: Double = 0.0,
    val totalPaymentsCount: Int = 0,
    val avgBillValue: Double = 0.0,
    val lastPurchaseBill: CustomerBillItem? = null,
    val recentActivities: List<CustomerActivityItem> = emptyList()
)

/**
 * Activity event item for recent activity section in Overview
 */
data class CustomerActivityItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val amountText: String,
    val timestamp: Long,
    val isPayment: Boolean,
    val isCredit: Boolean = false
)

/**
 * Monthly group of customer purchases
 */
data class CustomerMonthlyPurchases(
    val monthYearText: String,
    val bills: List<CustomerBillItem>
)

/**
 * Single bill item for Purchases tab
 */
data class CustomerBillItem(
    val saleWithItems: SaleWithItems,
    val billId: Long,
    val receiptNumber: String,
    val formattedDateTime: String,
    val totalAmount: Double,
    val statusText: String, // "Paid", "Pending", "Partial", "Refunded", "Cancelled"
    val paymentMethod: String,
    val timestamp: Long,
    val isCredit: Boolean,
    val itemsCount: Int
)

/**
 * Single payment item for Payments tab
 */
data class CustomerPaymentItem(
    val paymentId: Long,
    val paymentNumber: String,
    val amount: Double,
    val formattedDateTime: String,
    val paymentMethod: String,
    val referenceBillText: String,
    val allocatedSummary: String,
    val receivedBy: String,
    val timestamp: Long,
    val isReversed: Boolean,
    val rawPayment: CustomerPaymentEntity
)

/**
 * Top product purchased by a customer
 */
data class CustomerTopProduct(
    val productName: String,
    val quantitySold: Int,
    val totalAmount: Double,
    val percentageOfTotal: Float
)

/**
 * Payment method share for Insights
 */
data class CustomerPaymentMethodShare(
    val methodName: String,
    val percentage: Int,
    val amount: Double,
    val count: Int,
    val color: Color
)

/**
 * Spending trend point for line chart
 */
data class CustomerSpendingTrendPoint(
    val periodLabel: String,
    val amount: Double
)

/**
 * Complete metrics for Customer Detail -> Insights tab
 */
data class CustomerInsightsData(
    val totalSpent: Double = 0.0,
    val totalBills: Int = 0,
    val avgBillValue: Double = 0.0,
    val visitFrequencyPerMonth: Double = 0.0,
    val avgDaysBetweenPurchases: Int? = null,
    val spendingTrend: List<CustomerSpendingTrendPoint> = emptyList(),
    val topProducts: List<CustomerTopProduct> = emptyList(),
    val paymentDistribution: List<CustomerPaymentMethodShare> = emptyList(),
    val mostUsedOrderType: Pair<String, Int>? = null,
    val highestBill: CustomerBillItem? = null
)
