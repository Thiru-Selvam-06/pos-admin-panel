package com.example.data.model

/**
 * Period presets for Profit & Loss reporting.
 */
enum class ProfitLossTimeframe {
    TODAY,
    SEVEN_DAYS,
    THIRTY_DAYS,
    CUSTOM
}

/**
 * Analysis drill-down tabs in Profit & Loss.
 */
enum class ProfitLossAnalysisTab {
    PRODUCTS,
    CATEGORIES,
    BILLS
}

/**
 * Sorting options for products, categories, and bills.
 */
enum class ProfitLossSortOption {
    PROFIT_HIGH,
    PROFIT_LOW,
    REVENUE_HIGH,
    MARGIN_HIGH,
    QUANTITY_HIGH,
    COST_HIGH
}

/**
 * Product-level profitability data item.
 * Exactly reconciles with overall report totals.
 * All revenue figures represent Taxable Revenue excluding Output GST.
 */
data class ProductProfitItem(
    val productId: Long,
    val productName: String,
    val category: String,
    val unitsSold: Int,
    val grossRevenue: Double, // Gross taxable revenue before discount
    val discountAllocated: Double,
    val returnAllocated: Double,
    val revenue: Double, // Net taxable revenue after discounts and returns (excluding Output GST)
    val unitCost: Double,
    val totalCost: Double, // Net COGS after return adjustments
    val grossProfit: Double,
    val marginPct: Double,
    val isCostMissing: Boolean,
    val isLegitimateZeroCost: Boolean = false,
    val billIds: List<Long> = emptyList(),
    val outputTaxAllocated: Double = 0.0
)

/**
 * Category-level profitability data item.
 * Exactly reconciles with overall report totals.
 */
data class CategoryProfitItem(
    val categoryName: String,
    val productCount: Int,
    val unitsSold: Int,
    val revenue: Double, // Net taxable revenue
    val totalCost: Double, // Net COGS
    val grossProfit: Double,
    val marginPct: Double,
    val hasMissingCosts: Boolean,
    val outputTaxAllocated: Double = 0.0
)

/**
 * Bill-level profitability data item.
 * Uses "Bill", NOT "Invoice".
 * Reconciles customer bill total with net taxable revenue and output GST.
 */
data class BillProfitItem(
    val billId: Long,
    val billNumber: String,
    val timestamp: Long,
    val formattedTime: String,
    val customerName: String,
    val cashierName: String,
    val paymentMethod: String,
    val grossSubtotal: Double, // Pre-discount taxable gross
    val discountAmount: Double,
    val returnAmount: Double,
    val totalRevenue: Double, // Net taxable revenue (excluding Output GST)
    val totalCost: Double, // Net COGS
    val grossProfit: Double,
    val marginPct: Double,
    val hasMissingCost: Boolean,
    val originalSaleWithItems: SaleWithItems,
    val outputTax: Double = 0.0,
    val finalBillAmount: Double = totalRevenue + outputTax
)

/**
 * Categorized expense breakdown item.
 */
data class ExpenseBreakdownItem(
    val categoryName: String,
    val totalAmount: Double,
    val expenseCount: Int,
    val percentageOfTotal: Double,
    val isInventoryProcurement: Boolean = false
)

/**
 * Core financial summary cards and growth comparisons.
 */
data class ProfitLossSummary(
    val grossSales: Double, // Gross taxable sales before discounts (excluding Output GST)
    val totalDiscounts: Double,
    val totalReturnsAndRefunds: Double, // Taxable returns/refunds
    val netRevenue: Double, // Net taxable revenue
    val costOfGoodsSold: Double,
    val grossProfit: Double,

    // Differentiated expenses vs inventory procurement
    val operatingExpenses: Double, // Only genuine business/operating expenses
    val inventoryProcurements: Double, // Stock/procurement purchases (capitalized in inventory, flows into COGS when sold)
    val totalExpenses: Double, // Operating expenses deducted from Gross Profit to arrive at Net Profit
    val netProfit: Double,
    val grossMarginPct: Double,
    val netMarginPct: Double,

    // Previous-period comparison values
    val prevNetRevenue: Double,
    val prevGrossProfit: Double,
    val prevExpenses: Double,
    val prevNetProfit: Double,
    val revenueGrowthPct: Double,
    val hasRevenueGrowth: Boolean,
    val grossProfitGrowthPct: Double,
    val hasGrossProfitGrowth: Boolean,
    val netProfitGrowthPct: Double,
    val hasNetProfitGrowth: Boolean,

    // Data health
    val missingCostProductCount: Int,
    val missingCostProductNames: List<String>,
    val isProfitEstimated: Boolean,
    val hasNoRecordedOperatingExpenses: Boolean = false,

    // GST / Tax Reconciliation
    val outputGstCollected: Double = 0.0,
    val totalCustomerBillAmount: Double = netRevenue + outputGstCollected
)

/**
 * Complete data model representing the entire Profit & Loss state.
 */
data class ProfitLossReportData(
    val timeframe: ProfitLossTimeframe,
    val startTime: Long,
    val endTime: Long,
    val formattedDateRange: String,
    val summary: ProfitLossSummary,
    val products: List<ProductProfitItem>,
    val categories: List<CategoryProfitItem>,
    val bills: List<BillProfitItem>,
    val expenseBreakdown: List<ExpenseBreakdownItem>,
    val totalBillsCount: Int,
    val currencySymbol: String = "₹"
)
