package com.example.data.model

import java.math.BigDecimal

enum class BalanceSheetPeriodMode(val label: String) {
    DAILY("Daily"),
    MONTHLY("Monthly"),
    YEARLY("Yearly")
}

enum class BalanceSheetTransactionType(val label: String) {
    ALL("All"),
    SALES("Sales"),
    EXPENSES("Expenses"),
    CREDIT("Credit"),
    COLLECTIONS("Collections")
}

data class BalanceSheetKpiSummary(
    val sales: BigDecimal,
    val expenses: BigDecimal,
    val cashCollected: BigDecimal,
    val netPosition: BigDecimal
)

data class BalanceSheetSecondarySummary(
    val billCount: Int,
    val outstandingCredit: BigDecimal,
    val creditSalesAmount: BigDecimal,
    val creditCollectedAmount: BigDecimal,
    val totalDiscounts: BigDecimal
)

data class BalanceSheetDailyItem(
    val dateMillis: Long,
    val formattedDate: String, // e.g. "01 Oct 2026"
    val sales: BigDecimal,
    val expenses: BigDecimal,
    val netPosition: BigDecimal,
    val billCount: Int,
    val creditSales: BigDecimal,
    val creditCollected: BigDecimal,
    val discounts: BigDecimal,
    val isExpanded: Boolean = false
)

data class BalanceSheetMonthlyItem(
    val year: Int,
    val month: Int, // 0-indexed: 0 = Jan, 8 = Sep, 9 = Oct
    val monthName: String, // e.g. "September 2026"
    val sales: BigDecimal,
    val expenses: BigDecimal,
    val netPosition: BigDecimal,
    val billCount: Int,
    val outstandingCredit: BigDecimal,
    val cashCollected: BigDecimal,
    val creditCollected: BigDecimal,
    val discounts: BigDecimal,
    val isExpanded: Boolean = false
)

data class BalanceSheetYearlyMonthItem(
    val monthIndex: Int, // 0 to 11
    val monthName: String, // "January", "February", etc.
    val sales: BigDecimal,
    val expenses: BigDecimal,
    val netPosition: BigDecimal,
    val billCount: Int
)

data class BalanceSheetTransactionItem(
    val id: String,
    val rawId: Long,
    val type: BalanceSheetTransactionType,
    val title: String, // e.g. "Bill #147", "Expense #EXP-021", "Credit Collection · Adam"
    val subtitle: String, // e.g. "01 Sep 2026 · 12:42 PM", "01 Sep 2026 · Supplies"
    val categoryOrMethod: String, // "Sale", "Expense", "Credit Sale", "Cash · Received by Ravi"
    val amount: BigDecimal,
    val isPositive: Boolean, // true for sales/collections, false for expenses
    val timestamp: Long,
    val formattedDate: String,
    val staffName: String = "",
    val customerName: String = "",
    val originalSaleWithItems: SaleWithItems? = null,
    val originalPurchase: PurchaseEntity? = null,
    val originalPayment: CustomerPaymentEntity? = null
)

data class BalanceSheetCollectionMix(
    val immediateSalesAmount: BigDecimal,
    val creditSalesAmount: BigDecimal,
    val outstandingAtPeriodEnd: BigDecimal,
    val immediatePercentage: Double,
    val creditPercentage: Double
)

data class BalanceSheetPeriodComparison(
    val salesDeltaPercentage: Double?,
    val isSalesPositive: Boolean,
    val netPositionDeltaPercentage: Double?,
    val isNetPositionPositive: Boolean,
    val comparisonLabel: String // e.g. "vs previous month" or "vs previous period"
)

data class BalanceSheetExpenseCategoryInsight(
    val topCategoryName: String,
    val topCategoryAmount: BigDecimal
)

data class BalanceSheetReportData(
    val periodMode: BalanceSheetPeriodMode,
    val periodLabel: String,
    val formattedDateRange: String,
    val startTime: Long,
    val endTime: Long,
    val kpi: BalanceSheetKpiSummary,
    val secondary: BalanceSheetSecondarySummary,
    val dailyItems: List<BalanceSheetDailyItem>,
    val monthlyItems: List<BalanceSheetMonthlyItem>,
    val yearlyMonthItems: List<BalanceSheetYearlyMonthItem>,
    val transactions: List<BalanceSheetTransactionItem>,
    val collectionMix: BalanceSheetCollectionMix,
    val comparison: BalanceSheetPeriodComparison?,
    val topExpenseCategory: BalanceSheetExpenseCategoryInsight?,
    val hasData: Boolean
)
