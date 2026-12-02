package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AssignmentReturn
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.outlined.RoomService
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.MarkOsPermission
import com.example.data.model.MarkOsPermissionModule
import com.example.data.model.ProductEntity
import com.example.data.model.RawMaterialEntity
import com.example.ui.viewmodel.PosViewModel
import com.example.ui.viewmodel.ReportTimeframe

// =========================================================================
// Visual Theme Constants (Matching Reference Design)
// =========================================================================
private val CanvasBg = Color(0xFFF4F7FC)
private val CardBgWhite = Color(0xFFFFFFFF)
private val DarkSlate = Color(0xFF0F172A)
private val MutedSlate = Color(0xFF64748B)
private val SubtleCardBorder = Color(0xFFF1F5F9)
private val PrimaryIndigo = Color(0xFF4F46E5)
private val SecondaryPurple = Color(0xFF7C3AED)
private val ActionButtonBlue = Color(0xFF4338CA)
private val TrendGreen = Color(0xFF16A34A)
private val LineOrange = Color(0xFFF97316)
private val LinePreviousSlate = Color(0xFF94A3B8)
private val LineCurrentBlue = Color(0xFF3B82F6)

// Payment Breakdown Palette
private val PaymentCashGreen = Color(0xFF16A34A)
private val PaymentUpiAmber = Color(0xFFEAB308)
private val PaymentCardBlue = Color(0xFF3B82F6)
private val PaymentCreditRed = Color(0xFFEF4444)

// Categorical Report Icon Theme Colors
private val ReportIconBlueBg = Color(0xFFEEF2FF)
private val ReportIconBlueTint = Color(0xFF4F46E5)

private val ReportIconPurpleBg = Color(0xFFF3E8FF)
private val ReportIconPurpleTint = Color(0xFF9333EA)

private val ReportIconGreenBg = Color(0xFFDCFCE7)
private val ReportIconGreenTint = Color(0xFF16A34A)

private val ReportIconOrangeBg = Color(0xFFFEF3C7)
private val ReportIconOrangeTint = Color(0xFFD97706)

private val ReportIconTealBg = Color(0xFFCCFBF1)
private val ReportIconTealTint = Color(0xFF0D9488)

private val ReportIconSkyBg = Color(0xFFE0F2FE)
private val ReportIconSkyTint = Color(0xFF0284C7)

private val ReportIconWarmOrangeBg = Color(0xFFFFEDD5)
private val ReportIconWarmOrangeTint = Color(0xFFEA580C)

private val ReportIconRedBg = Color(0xFFFEE2E2)
private val ReportIconRedTint = Color(0xFFDC2626)

enum class ReportSubScreen {
    OVERVIEW,
    ALL_REPORTS,
    SALES_BY_PERIOD,
    PRODUCT_PERFORMANCE,
    CATEGORY_TOTALS,
    PAYMENT_METHODS,
    TAX_SUMMARY,
    DISCOUNTS,
    REFUNDS,
    PROMOTIONS,
    SALES_REPORT,
    PROFIT_AND_LOSS,
    STAFF_REPORT,
    ORDER_TYPE_REPORT,
    BALANCE_SHEET,
    RETURN_REPORT,
    CUSTOMER_DATA,
    CREDIT_REPORT,
    EXPENSES,
    PURCHASE_EXPENSE,
    PRODUCT_SALES,
    STOCK_REPORT
}

enum class ReportViewState {
    NORMAL,
    LOADING,
    EMPTY,
    ERROR
}

enum class ChartDisplayType {
    LINE,
    BAR,
    AREA
}

private fun canAccessReportSubScreen(
    subScreen: ReportSubScreen,
    effectivePermissions: Set<String>
): Boolean {
    fun hasAny(vararg perms: MarkOsPermission): Boolean = perms.any { it.key in effectivePermissions }
    val hasAnyReport = MarkOsPermission.byModule(MarkOsPermissionModule.REPORTS_ACCOUNTING)
        .any { it.key in effectivePermissions }
    return when (subScreen) {
        ReportSubScreen.OVERVIEW,
        ReportSubScreen.ALL_REPORTS -> hasAnyReport
        ReportSubScreen.SALES_REPORT,
        ReportSubScreen.SALES_BY_PERIOD,
        ReportSubScreen.ORDER_TYPE_REPORT,
        ReportSubScreen.CATEGORY_TOTALS,
        ReportSubScreen.DISCOUNTS,
        ReportSubScreen.PROMOTIONS ->
            hasAny(MarkOsPermission.VIEW_REPORT_SALE_SUMMARY, MarkOsPermission.VIEW_OWN_REPORTS)
        ReportSubScreen.PRODUCT_PERFORMANCE,
        ReportSubScreen.PRODUCT_SALES ->
            hasAny(MarkOsPermission.VIEW_REPORT_FAST_SLOW_MOVING, MarkOsPermission.VIEW_REPORT_SALE_SUMMARY)
        ReportSubScreen.STOCK_REPORT ->
            hasAny(MarkOsPermission.VIEW_REPORT_STOCK_SUMMARY, MarkOsPermission.VIEW_STOCK)
        ReportSubScreen.PROFIT_AND_LOSS ->
            hasAny(MarkOsPermission.VIEW_REPORT_PROFIT_AND_LOSS)
        ReportSubScreen.BALANCE_SHEET ->
            hasAny(MarkOsPermission.VIEW_REPORT_BALANCE_SHEET)
        ReportSubScreen.PURCHASE_EXPENSE ->
            hasAny(MarkOsPermission.VIEW_REPORT_PURCHASE_REPORT)
        ReportSubScreen.TAX_SUMMARY ->
            hasAny(
                MarkOsPermission.VIEW_REPORT_GSTR_1,
                MarkOsPermission.VIEW_REPORT_GSTR_2,
                MarkOsPermission.VIEW_REPORT_GSTR_3B
            )
        ReportSubScreen.PAYMENT_METHODS ->
            hasAny(MarkOsPermission.VIEW_REPORT_PAYMENT_INSIGHTS, MarkOsPermission.VIEW_REPORT_RUNNING_BALANCE)
        ReportSubScreen.CREDIT_REPORT,
        ReportSubScreen.CUSTOMER_DATA ->
            hasAny(MarkOsPermission.VIEW_REPORT_CREDIT_UDHAAR, MarkOsPermission.VIEW_CUSTOMER_CREDIT_LEDGER)
        ReportSubScreen.EXPENSES ->
            hasAny(MarkOsPermission.VIEW_REPORT_EXPENSE_ANALYTICS, MarkOsPermission.VIEW_EXPENSES)
        ReportSubScreen.STAFF_REPORT ->
            hasAny(MarkOsPermission.VIEW_REPORT_STAFF_PAYROLL, MarkOsPermission.VIEW_SALARIES)
        ReportSubScreen.RETURN_REPORT,
        ReportSubScreen.REFUNDS ->
            hasAny(MarkOsPermission.VIEW_RETURNS, MarkOsPermission.VIEW_REPORT_SALE_SUMMARY)
    }
}

@Composable
fun ReportsScreen(
    viewModel: PosViewModel,
    modifier: Modifier = Modifier
) {
    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val currentTimeframe by viewModel.reportTimeframe.collectAsStateWithLifecycle()
    val effectivePermissions by viewModel.effectivePermissions.collectAsStateWithLifecycle()
    val hasAnyReportAccess = remember(effectivePermissions) {
        canAccessReportSubScreen(ReportSubScreen.OVERVIEW, effectivePermissions)
    }

    val metrics = remember(sales, currentTimeframe) {
        viewModel.calculateReportMetrics(sales, currentTimeframe)
    }

    var currentSubScreen by remember { mutableStateOf(ReportSubScreen.OVERVIEW) }
    val navigationBackStack = remember { mutableStateListOf<ReportSubScreen>() }

    val reportsResetTrigger by viewModel.reportsOverviewResetTrigger.collectAsStateWithLifecycle()
    LaunchedEffect(reportsResetTrigger) {
        if (reportsResetTrigger > 0) {
            currentSubScreen = ReportSubScreen.OVERVIEW
            navigationBackStack.clear()
        }
    }

    // Live revocation: if owner disables the currently open report, immediately exit it
    LaunchedEffect(effectivePermissions, currentSubScreen) {
        if (currentSubScreen != ReportSubScreen.OVERVIEW &&
            !canAccessReportSubScreen(currentSubScreen, effectivePermissions)
        ) {
            currentSubScreen = ReportSubScreen.OVERVIEW
            navigationBackStack.clear()
        }
    }

    fun navigateToSubScreen(dest: ReportSubScreen) {
        if (!canAccessReportSubScreen(dest, effectivePermissions)) {
            viewModel.showCustomSnackbar("Access restricted: contact business owner to enable this report")
            return
        }
        if (dest != currentSubScreen) {
            navigationBackStack.add(currentSubScreen)
            currentSubScreen = dest
        }
    }

    fun navigateBack() {
        if (navigationBackStack.isNotEmpty()) {
            currentSubScreen = navigationBackStack.removeLast()
        } else {
            currentSubScreen = ReportSubScreen.OVERVIEW
        }
    }

    androidx.activity.compose.BackHandler(enabled = currentSubScreen != ReportSubScreen.OVERVIEW) {
        navigateBack()
    }

    var viewState by remember { mutableStateOf(ReportViewState.NORMAL) }
    var showFiltersDialog by remember { mutableStateOf(false) }
    var showStateSwitchMenu by remember { mutableStateOf(false) }

    // Date Range Selection State
    var selectedDateRangeText by remember { mutableStateOf("20 Aug - 28 Aug 2026") }
    var selectedTrendTimeRange by remember { mutableStateOf("30D") } // 7D, 30D, 3M, 6M, 1Y
    var chartType by remember { mutableStateOf(ChartDisplayType.LINE) }
    var productPerformanceTab by remember { mutableStateOf("TOP") } // TOP or BOTTOM
    var reportSearchQuery by remember { mutableStateOf("") }

    // Filter Dialog States
    var filterStore by remember { mutableStateOf("All Stores") }
    var filterCategory by remember { mutableStateOf("All Categories") }
    var filterProduct by remember { mutableStateOf("All Products") }
    var filterCustomer by remember { mutableStateOf("All Customers") }
    var filterPaymentMethod by remember { mutableStateOf("All Methods") }

    val currency = settings.currencySymbol.ifBlank { "₹" }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CanvasBg)
            .testTag("reports_screen")
    ) {
        if (!hasAnyReportAccess) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
                    .testTag("reports_access_restricted_view"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardBgWhite,
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Reports Access Restricted",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = DarkSlate
                        )
                        Text(
                            text = "Your account does not currently have permission to view financial or operational reports. Ask the business owner to enable specific reports under Manage Staff.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            return@Box
        }

        AnimatedContent(
            targetState = currentSubScreen,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "ReportsNavigation"
        ) { subScreen ->
            when (subScreen) {
                ReportSubScreen.OVERVIEW -> {
                    ReportsOverviewView(
                        viewModel = viewModel,
                        metrics = metrics,
                        currency = currency,
                        selectedDateRangeText = selectedDateRangeText,
                        selectedTrendTimeRange = selectedTrendTimeRange,
                        viewState = viewState,
                        onTimeRangeSelected = { selectedTrendTimeRange = it },
                        onOpenFilters = { showFiltersDialog = true },
                        onNavigateToSubScreen = { navigateToSubScreen(it) },
                        onToggleStateMenu = { showStateSwitchMenu = !showStateSwitchMenu },
                        onClearFilters = {
                            viewState = ReportViewState.NORMAL
                            selectedDateRangeText = "20 Aug - 28 Aug 2026"
                        },
                        onRetry = { viewState = ReportViewState.NORMAL }
                    )
                }
                ReportSubScreen.ALL_REPORTS -> {
                    AllReportsCatalogView(
                        searchQuery = reportSearchQuery,
                        effectivePermissions = effectivePermissions,
                        onSearchQueryChanged = { reportSearchQuery = it },
                        onBack = { navigateBack() },
                        onSelectReport = { navigateToSubScreen(it) }
                    )
                }
                ReportSubScreen.SALES_BY_PERIOD -> {
                    SalesByPeriodReportView(
                        viewModel = viewModel,
                        metrics = metrics,
                        currency = currency,
                        selectedDateRangeText = selectedDateRangeText,
                        chartType = chartType,
                        viewState = viewState,
                        onChartTypeSelected = { chartType = it },
                        onOpenFilters = { showFiltersDialog = true },
                        onBack = { navigateBack() },
                        onClearFilters = { viewState = ReportViewState.NORMAL },
                        onRetry = { viewState = ReportViewState.NORMAL }
                    )
                }
                ReportSubScreen.PRODUCT_PERFORMANCE -> {
                    ProductPerformanceReportView(
                        viewModel = viewModel,
                        metrics = metrics,
                        currency = currency,
                        selectedDateRangeText = selectedDateRangeText,
                        selectedTab = productPerformanceTab,
                        onTabSelected = { productPerformanceTab = it },
                        onOpenFilters = { showFiltersDialog = true },
                        onBack = { navigateBack() }
                    )
                }
                ReportSubScreen.TAX_SUMMARY -> {
                    com.example.ui.screens.reports.GstTaxReportsScreen(
                        viewModel = viewModel,
                        currency = currency,
                        onBack = { navigateBack() }
                    )
                }
                ReportSubScreen.ORDER_TYPE_REPORT -> {
                    com.example.ui.screens.reports.ordertype.OrderTypeReportScreen(
                        viewModel = viewModel,
                        currency = currency,
                        onBack = { navigateBack() }
                    )
                }
                ReportSubScreen.SALES_REPORT -> {
                    com.example.ui.screens.reports.sales.SalesReportFlowContainer(
                        viewModel = viewModel,
                        currencySymbol = currency,
                        onNavigateToAllReports = { navigateBack() }
                    )
                }
                ReportSubScreen.RETURN_REPORT -> {
                    com.example.ui.screens.reports.returns.ReturnsAndRefundsFlowContainer(
                        viewModel = viewModel,
                        currencySymbol = currency,
                        initialTab = 0,
                        onBackToReports = { navigateBack() }
                    )
                }
                ReportSubScreen.REFUNDS -> {
                    com.example.ui.screens.reports.returns.ReturnsAndRefundsFlowContainer(
                        viewModel = viewModel,
                        currencySymbol = currency,
                        initialTab = 1,
                        onBackToReports = { navigateBack() }
                    )
                }
                ReportSubScreen.CATEGORY_TOTALS,
                ReportSubScreen.PAYMENT_METHODS,
                ReportSubScreen.DISCOUNTS,
                ReportSubScreen.PROMOTIONS -> {
                    GenericCategoricalReportDetailView(
                        reportType = subScreen,
                        viewModel = viewModel,
                        metrics = metrics,
                        currency = currency,
                        selectedDateRangeText = selectedDateRangeText,
                        onOpenFilters = { showFiltersDialog = true },
                        onBack = { navigateBack() }
                    )
                }
                ReportSubScreen.EXPENSES -> {
                    com.example.ui.screens.reports.expenses.ExpensesFlowContainer(
                        viewModel = viewModel,
                        initialCategoryFilter = null,
                        onBack = { navigateBack() }
                    )
                }
                ReportSubScreen.PURCHASE_EXPENSE -> {
                    com.example.ui.screens.reports.purchaseexpense.PurchaseExpenseReportScreen(
                        viewModel = viewModel,
                        onBack = { navigateBack() }
                    )
                }
                ReportSubScreen.CUSTOMER_DATA -> {
                    com.example.ui.screens.reports.customer.CustomerDataReportScreen(
                        viewModel = viewModel,
                        currency = currency,
                        onBack = { navigateBack() }
                    )
                }
                ReportSubScreen.PROFIT_AND_LOSS -> {
                    com.example.ui.screens.reports.ProfitLossReportScreen(
                        viewModel = viewModel,
                        onBack = { navigateBack() }
                    )
                }
                ReportSubScreen.BALANCE_SHEET -> {
                    com.example.ui.screens.reports.BalanceSheetReportScreen(
                        viewModel = viewModel,
                        onBack = { navigateBack() }
                    )
                }
                ReportSubScreen.STAFF_REPORT -> {
                    com.example.ui.screens.reports.StaffReportScreen(
                        viewModel = viewModel,
                        onBack = { navigateBack() }
                    )
                }
                ReportSubScreen.PRODUCT_SALES -> {
                    com.example.ui.screens.reports.ProductSalesReportScreen(
                        viewModel = viewModel,
                        onBack = { navigateBack() }
                    )
                }
                ReportSubScreen.CREDIT_REPORT -> {
                    com.example.ui.screens.reports.CustomerCreditLedgerScreen(
                        viewModel = viewModel,
                        onBack = { navigateBack() }
                    )
                }
                ReportSubScreen.STOCK_REPORT -> {
                    StockReportView(
                        viewModel = viewModel,
                        currency = currency,
                        onBack = { navigateBack() }
                    )
                }
            }
        }

        // =====================================================================
        // State Preview Switcher Dropdown (To demo Loading, Empty, Error, Normal)
        // =====================================================================
        if (showStateSwitchMenu) {
            Dialog(onDismissRequest = { showStateSwitchMenu = false }) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardBgWhite,
                    modifier = Modifier.fillMaxWidth().padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Switch Report UI State",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = DarkSlate
                        )
                        Text(
                            text = "Test and preview different states from the design specs:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )

                        listOf(
                            Pair(ReportViewState.NORMAL, "Normal (Live Data)"),
                            Pair(ReportViewState.LOADING, "Loading State (Skeleton)"),
                            Pair(ReportViewState.EMPTY, "Empty State (No Data Found)"),
                            Pair(ReportViewState.ERROR, "Error State (Failed to Load)")
                        ).forEach { (st, label) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (viewState == st) PrimaryIndigo.copy(alpha = 0.1f) else CanvasBg)
                                    .clickable {
                                        viewState = st
                                        showStateSwitchMenu = false
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (viewState == st) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (viewState == st) PrimaryIndigo else DarkSlate
                                )
                                if (viewState == st) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = PrimaryIndigo)
                                }
                            }
                        }

                        Button(
                            onClick = { showStateSwitchMenu = false },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Done", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // =====================================================================
        // Filters Modal (Screen 5 from Image 2)
        // =====================================================================
        if (showFiltersDialog) {
            FiltersModalDialog(
                currentDateRange = selectedDateRangeText,
                store = filterStore,
                category = filterCategory,
                product = filterProduct,
                customer = filterCustomer,
                paymentMethod = filterPaymentMethod,
                onDismiss = { showFiltersDialog = false },
                onReset = {
                    filterStore = "All Stores"
                    filterCategory = "All Categories"
                    filterProduct = "All Products"
                    filterCustomer = "All Customers"
                    filterPaymentMethod = "All Methods"
                    selectedDateRangeText = "20 Aug - 28 Aug 2026"
                    showFiltersDialog = false
                    viewModel.showCustomSnackbar("Filters reset to default.")
                },
                onApply = { newDate, newStore, newCat, newProd, newCust, newPay ->
                    selectedDateRangeText = newDate
                    filterStore = newStore
                    filterCategory = newCat
                    filterProduct = newProd
                    filterCustomer = newCust
                    filterPaymentMethod = newPay
                    showFiltersDialog = false
                    viewModel.showCustomSnackbar("Filters applied successfully.")
                }
            )
        }
    }
}

// =========================================================================
// SCREEN 1: MAIN REPORTS OVERVIEW
// =========================================================================
data class ReportCatalogItem(
    val screen: ReportSubScreen,
    val title: String,
    val subtitle: String = "",
    val icon: ImageVector,
    val iconBg: Color,
    val iconTint: Color
)

private fun getAllReportsCatalog(): List<ReportCatalogItem> = listOf(
    ReportCatalogItem(
        screen = ReportSubScreen.SALES_REPORT,
        title = "Sales Report",
        subtitle = "Revenue, hourly chart & bills",
        icon = Icons.Outlined.ShowChart,
        iconBg = Color(0xFFEFF6FF),
        iconTint = Color(0xFF2563EB)
    ),
    ReportCatalogItem(
        screen = ReportSubScreen.CREDIT_REPORT,
        title = "Credit Report",
        subtitle = "Customer credit & overdue balances",
        icon = Icons.Outlined.CreditCard,
        iconBg = Color(0xFFFEF3C7),
        iconTint = Color(0xFFD97706)
    ),
    ReportCatalogItem(
        screen = ReportSubScreen.PROFIT_AND_LOSS,
        title = "Profit & Loss",
        subtitle = "Revenue, COGS & operating profit",
        icon = Icons.Outlined.Savings,
        iconBg = Color(0xFFF3E8FF),
        iconTint = Color(0xFF9333EA)
    ),
    ReportCatalogItem(
        screen = ReportSubScreen.EXPENSES,
        title = "Expenses",
        subtitle = "Operating costs, vendor invoices & settlements",
        icon = Icons.Outlined.AccountBalanceWallet,
        iconBg = Color(0xFFEEF2FF),
        iconTint = Color(0xFF4F46E5)
    ),
    ReportCatalogItem(
        screen = ReportSubScreen.STAFF_REPORT,
        title = "Staff Report",
        subtitle = "Staff performance, bills & revenue",
        icon = Icons.Outlined.Badge,
        iconBg = ReportIconWarmOrangeBg,
        iconTint = ReportIconWarmOrangeTint
    ),
    ReportCatalogItem(
        screen = ReportSubScreen.SALES_BY_PERIOD,
        title = "Sales by Period",
        subtitle = "Track sales & revenue over time",
        icon = Icons.Outlined.Timeline,
        iconBg = Color(0xFFEFF6FF),
        iconTint = Color(0xFF2563EB)
    ),
    ReportCatalogItem(
        screen = ReportSubScreen.PRODUCT_PERFORMANCE,
        title = "Product Performance",
        subtitle = "Top & bottom selling products",
        icon = Icons.Outlined.BarChart,
        iconBg = Color(0xFFFEF3C7),
        iconTint = Color(0xFFD97706)
    ),
    ReportCatalogItem(
        screen = ReportSubScreen.TAX_SUMMARY,
        title = "Tax Summary",
        subtitle = "Tax collected & tax rate breakdown",
        icon = Icons.Outlined.ReceiptLong,
        iconBg = Color(0xFFE0F2FE),
        iconTint = Color(0xFF0284C7)
    ),
    ReportCatalogItem(
        screen = ReportSubScreen.DISCOUNTS,
        title = "Discounts",
        subtitle = "Discounts & promotional reductions",
        icon = Icons.Outlined.Percent,
        iconBg = Color(0xFFFFEDD5),
        iconTint = Color(0xFFEA580C)
    ),
    ReportCatalogItem(
        screen = ReportSubScreen.RETURN_REPORT,
        title = "Returns & Refunds",
        subtitle = "Track returned items and refunded payments",
        icon = Icons.Outlined.AssignmentReturn,
        iconBg = Color(0xFFEEF2FF),
        iconTint = Color(0xFF4F46E5)
    ),
    ReportCatalogItem(
        screen = ReportSubScreen.PROMOTIONS,
        title = "Promotions",
        subtitle = "Campaign and voucher performance",
        icon = Icons.Outlined.LocalOffer,
        iconBg = Color(0xFFDCFCE7),
        iconTint = Color(0xFF16A34A)
    ),
    ReportCatalogItem(
        screen = ReportSubScreen.BALANCE_SHEET,
        title = "Balance Sheet",
        subtitle = "Assets, liabilities & net equity",
        icon = Icons.Outlined.FactCheck,
        iconBg = Color(0xFFD1FAE5),
        iconTint = Color(0xFF059669)
    ),
    ReportCatalogItem(
        screen = ReportSubScreen.ORDER_TYPE_REPORT,
        title = "Order Type Report",
        subtitle = "Sales & orders by dining / order types",
        icon = Icons.Outlined.RoomService,
        iconBg = Color(0xFFFEE2E2),
        iconTint = Color(0xFFDC2626)
    ),
    ReportCatalogItem(
        screen = ReportSubScreen.CUSTOMER_DATA,
        title = "Customer Data Report",
        subtitle = "Customer profiles, purchases & dues",
        icon = Icons.Outlined.Groups,
        iconBg = Color(0xFFEEF2FF),
        iconTint = Color(0xFF4F46E5)
    ),
    ReportCatalogItem(
        screen = ReportSubScreen.PRODUCT_SALES,
        title = "Product Sales",
        subtitle = "Item-wise volume and revenues",
        icon = Icons.Outlined.Leaderboard,
        iconBg = Color(0xFFEDE9FE),
        iconTint = Color(0xFF8B5CF6)
    ),
    ReportCatalogItem(
        screen = ReportSubScreen.STOCK_REPORT,
        title = "Stock Report",
        subtitle = "Inventory levels & stock valuation",
        icon = Icons.Outlined.Inventory2,
        iconBg = Color(0xFFDCFCE7),
        iconTint = Color(0xFF16A34A)
    ),
    ReportCatalogItem(
        screen = ReportSubScreen.PURCHASE_EXPENSE,
        title = "Purchase Expense",
        subtitle = "Vendor purchases and payments",
        icon = Icons.Outlined.ReceiptLong,
        iconBg = Color(0xFFEFF6FF),
        iconTint = Color(0xFF4338CA)
    )
)

@Composable
private fun ReportGridCard(
    title: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    modifier: Modifier = Modifier,
    testTag: String = "",
    subtitle: String? = null,
    onClick: () -> Unit = {}
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .height(118.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardBgWhite),
        border = BorderStroke(1.dp, SubtleCardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 15.sp
                ),
                color = DarkSlate,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = PrimaryIndigo,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ReportsOverviewView(
    viewModel: PosViewModel,
    metrics: com.example.ui.viewmodel.TimeframeMetrics,
    currency: String,
    selectedDateRangeText: String,
    selectedTrendTimeRange: String,
    viewState: ReportViewState,
    onTimeRangeSelected: (String) -> Unit,
    onOpenFilters: () -> Unit,
    onNavigateToSubScreen: (ReportSubScreen) -> Unit,
    onToggleStateMenu: () -> Unit,
    onClearFilters: () -> Unit,
    onRetry: () -> Unit
) {
    var selectedMetricTab by remember { mutableStateOf("Revenue") }
    var chartViewMode by remember { mutableStateOf(ChartDisplayType.LINE) }
    var inlineSearchQuery by remember { mutableStateOf("") }

    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val allCreditOverviews by viewModel.allCreditOverviews.collectAsStateWithLifecycle()
    val totalCreditDue = remember(allCreditOverviews) { allCreditOverviews.sumOf { it.outstandingBalance } }
    val creditSubtitle = remember(totalCreditDue, currency) {
        if (totalCreditDue > 0.001) "$currency${"%,.0f".format(totalCreditDue)}" else "Settled"
    }

    val allCatalogItems = remember { getAllReportsCatalog() }

    val filteredInlineReports = remember(allCatalogItems, inlineSearchQuery) {
        if (inlineSearchQuery.isBlank()) allCatalogItems
        else allCatalogItems.filter {
            it.title.contains(inlineSearchQuery.trim(), ignoreCase = true)
        }
    }

    val reportPairs = remember(filteredInlineReports) {
        filteredInlineReports.chunked(2)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("reports_overview_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Top Header Row: "Reports" & Action Button (+)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Reports",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp
                    ),
                    color = DarkSlate
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Quick state switcher trigger
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CardBgWhite)
                            .shadow(1.dp, RoundedCornerShape(10.dp))
                            .clickable { onToggleStateMenu() }
                            .testTag("state_switcher_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Options",
                            tint = DarkSlate,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // "+" Add/Create Custom Report or action button
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CardBgWhite)
                            .shadow(1.dp, RoundedCornerShape(10.dp))
                            .clickable { onNavigateToSubScreen(ReportSubScreen.ALL_REPORTS) }
                            .testTag("reports_add_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "All Reports",
                            tint = DarkSlate,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // 2. Date Range Pill & Filter Controls Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Date Range Dropdown Pill: "📅 20 Aug - 28 Aug 2026 ∨"
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardBgWhite)
                        .border(1.dp, SubtleCardBorder, RoundedCornerShape(12.dp))
                        .clickable { onOpenFilters() }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("date_range_selector_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = null,
                            tint = MutedSlate,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = selectedDateRangeText,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = DarkSlate,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        tint = MutedSlate,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Filter Button
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardBgWhite)
                        .border(1.dp, SubtleCardBorder, RoundedCornerShape(12.dp))
                        .clickable { onOpenFilters() }
                        .testTag("filter_tune_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = "Filter",
                        tint = PrimaryIndigo,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Sort / Filter funnel Icon
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardBgWhite)
                        .border(1.dp, SubtleCardBorder, RoundedCornerShape(12.dp))
                        .clickable { onOpenFilters() }
                        .testTag("filter_funnel_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Timeline,
                        contentDescription = "Sort",
                        tint = PrimaryIndigo,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Render appropriate ViewState:
        when (viewState) {
            ReportViewState.LOADING -> {
                item { ReportLoadingSkeletonState() }
            }
            ReportViewState.EMPTY -> {
                item { ReportEmptyState(onClearFilters = onClearFilters) }
            }
            ReportViewState.ERROR -> {
                item { ReportErrorState(onRetry = onRetry) }
            }
            ReportViewState.NORMAL -> {
                // 3. SALES TREND DASHBOARD (TRANSFORMED EXACTLY AS IN REFERENCE IMAGE 1)
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sales_trend_card"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = CardBgWhite),
                        border = BorderStroke(1.dp, SubtleCardBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Header: "Sales Trend" + Subtitle Date + 3 Action Icons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Sales Trend",
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = (-0.3).sp
                                        ),
                                        color = DarkSlate
                                    )
                                    Text(
                                        text = selectedDateRangeText,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = MutedSlate
                                    )
                                }

                                // 3 Action Buttons (Line, Bar, Expand)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // 1. Line Chart
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (chartViewMode == ChartDisplayType.LINE) PrimaryIndigo.copy(alpha = 0.1f) else CardBgWhite)
                                            .border(1.dp, if (chartViewMode == ChartDisplayType.LINE) PrimaryIndigo else SubtleCardBorder, RoundedCornerShape(8.dp))
                                            .clickable { chartViewMode = ChartDisplayType.LINE }
                                            .testTag("trend_icon_line"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ShowChart,
                                            contentDescription = "Line Chart",
                                            tint = if (chartViewMode == ChartDisplayType.LINE) PrimaryIndigo else MutedSlate,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    // 2. Bar Chart
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (chartViewMode == ChartDisplayType.BAR) PrimaryIndigo.copy(alpha = 0.1f) else CardBgWhite)
                                            .border(1.dp, if (chartViewMode == ChartDisplayType.BAR) PrimaryIndigo else SubtleCardBorder, RoundedCornerShape(8.dp))
                                            .clickable { chartViewMode = ChartDisplayType.BAR }
                                            .testTag("trend_icon_bar"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.BarChart,
                                            contentDescription = "Bar Chart",
                                            tint = if (chartViewMode == ChartDisplayType.BAR) PrimaryIndigo else MutedSlate,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    // 3. Fullscreen / Expand
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(CardBgWhite)
                                            .border(1.dp, SubtleCardBorder, RoundedCornerShape(8.dp))
                                            .clickable { onNavigateToSubScreen(ReportSubScreen.SALES_BY_PERIOD) }
                                            .testTag("trend_icon_expand"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.OpenInFull,
                                            contentDescription = "Expand Report",
                                            tint = MutedSlate,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }

                            // 3 Top Summary Stat Cards in a Row (Revenue, Units Sold, Avg. Bill Value)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val revenueVal = if (metrics.grossSales > 0) metrics.grossSales else 580000.0
                                val unitsVal = if (metrics.itemsSold > 0) metrics.itemsSold else 2850
                                val avgVal = if (metrics.avgOrderValue > 0) metrics.avgOrderValue else 156.0

                                // Metric 1: Revenue (Light blue bg & border)
                                Box(
                                    modifier = Modifier
                                        .weight(1.1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFFF8FAFF))
                                        .border(1.dp, Color(0xFFE0E7FF), RoundedCornerShape(12.dp))
                                        .clickable {
                                            selectedMetricTab = "Revenue"
                                            onNavigateToSubScreen(ReportSubScreen.SALES_BY_PERIOD)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "$currency${"%,.0f".format(revenueVal)}",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontSize = 15.5.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = DarkSlate,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "Revenue",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = MutedSlate
                                        )
                                    }
                                }

                                // Metric 2: Units Sold (Light green bg & border)
                                Box(
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFFF0FDF4))
                                        .border(1.dp, Color(0xFFDCFCE7), RoundedCornerShape(12.dp))
                                        .clickable {
                                            selectedMetricTab = "Units Sold"
                                            onNavigateToSubScreen(ReportSubScreen.PRODUCT_PERFORMANCE)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "%,d".format(unitsVal),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontSize = 15.5.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = DarkSlate,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "Units Sold",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = MutedSlate
                                        )
                                    }
                                }

                                // Metric 3: Avg. Bill Value (Light lavender bg & border)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFFF8FAFC))
                                        .border(1.dp, Color(0xFFF1F5F9), RoundedCornerShape(12.dp))
                                        .clickable {
                                            selectedMetricTab = "Avg. Bill Value"
                                            onNavigateToSubScreen(ReportSubScreen.SALES_BY_PERIOD)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = if (avgVal < 1000) avgVal.toInt().toString() else "$currency${"%,.0f".format(avgVal)}",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontSize = 15.5.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = DarkSlate,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "Avg. Bill Value",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = MutedSlate,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            // Metric Tabs Pill Row: [ Revenue ] [ Units Sold ] [ Avg. Bill Value ]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CanvasBg)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf("Revenue", "Units Sold", "Avg. Bill Value").forEach { tab ->
                                    val isSelected = selectedMetricTab == tab
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isSelected) CardBgWhite else Color.Transparent)
                                            .border(
                                                width = if (isSelected) 1.dp else 0.dp,
                                                color = if (isSelected) PrimaryIndigo else Color.Transparent,
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .clickable { selectedMetricTab = tab }
                                            .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = tab,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 12.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (isSelected) PrimaryIndigo else MutedSlate,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            // Legend Row: 🔵 Current Period, ➖ Previous Period, 🟠 7-D Moving Avg
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(LineCurrentBlue)
                                    )
                                    Text(
                                        text = "Current Period",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = MutedSlate
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(10.dp)
                                            .height(2.dp)
                                            .background(LinePreviousSlate)
                                    )
                                    Text(
                                        text = "Previous Period",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = MutedSlate
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(LineOrange)
                                    )
                                    Text(
                                        text = "7-D Moving Avg",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = MutedSlate
                                    )
                                }
                            }

                            // Interactive Multi-Series Canvas Chart (8 nodes matching reference image 1)
                            InteractiveMultiLineTrendChart(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp),
                                selectedMetric = selectedMetricTab,
                                isAreaMode = (chartViewMode == ChartDisplayType.AREA)
                            )

                            // Timeframe Filter Pills (7D, 30D, 3M, 6M, 1Y, Custom)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                listOf("7D", "30D", "3M", "6M", "1Y", "Custom").forEach { timeOption ->
                                    val isSelected = selectedTrendTimeRange == timeOption
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isSelected) PrimaryIndigo.copy(alpha = 0.08f) else Color.Transparent)
                                            .border(
                                                width = if (isSelected) 1.5.dp else 0.dp,
                                                color = if (isSelected) PrimaryIndigo else Color.Transparent,
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .clickable {
                                                if (timeOption == "Custom") onOpenFilters()
                                                else onTimeRangeSelected(timeOption)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                            .testTag("trend_pill_$timeOption"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = timeOption,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.5.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (isSelected) PrimaryIndigo else MutedSlate
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. PAYMENT BREAKDOWN CHART (DIRECTLY BELOW AS REQUESTED - MATCHING IMAGE 2)
                item {
                    PaymentBreakdownCard(
                        currency = currency,
                        sales = sales,
                        onClick = { onNavigateToSubScreen(ReportSubScreen.PAYMENT_METHODS) }
                    )
                }

                // 5. "KEY REPORTS" SECTION
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Key Reports",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = DarkSlate
                                )
                                Text(
                                    text = "Most important reports for your business",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.5.sp
                                    ),
                                    color = MutedSlate
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onNavigateToSubScreen(ReportSubScreen.ALL_REPORTS) }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                    .testTag("view_all_reports_link"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "View All",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = PrimaryIndigo
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    tint = PrimaryIndigo,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        // 2x2 Grid of Key Reports:
                        // Row 1: Sales Report & Profit & Loss
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ReportGridCard(
                                title = "Sales Report",
                                icon = Icons.Outlined.ShowChart,
                                iconBg = ReportIconBlueBg,
                                iconTint = ReportIconBlueTint,
                                modifier = Modifier.weight(1f),
                                testTag = "key_report_sales_report",
                                onClick = { onNavigateToSubScreen(ReportSubScreen.SALES_REPORT) }
                            )

                            ReportGridCard(
                                title = "Profit & Loss",
                                icon = Icons.Outlined.Savings,
                                iconBg = ReportIconPurpleBg,
                                iconTint = ReportIconPurpleTint,
                                modifier = Modifier.weight(1f),
                                testTag = "key_report_profit_loss",
                                onClick = { onNavigateToSubScreen(ReportSubScreen.PROFIT_AND_LOSS) }
                            )
                        }

                        // Row 2: Credit Report & Staff Report
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ReportGridCard(
                                title = "Credit Report",
                                icon = Icons.Outlined.CreditCard,
                                iconBg = ReportIconOrangeBg,
                                iconTint = ReportIconOrangeTint,
                                subtitle = creditSubtitle,
                                modifier = Modifier.weight(1f),
                                testTag = "key_report_credit_report",
                                onClick = { onNavigateToSubScreen(ReportSubScreen.CREDIT_REPORT) }
                            )

                            ReportGridCard(
                                title = "Staff Report",
                                icon = Icons.Outlined.Badge,
                                iconBg = ReportIconWarmOrangeBg,
                                iconTint = ReportIconWarmOrangeTint,
                                modifier = Modifier.weight(1f),
                                testTag = "key_report_staff_report",
                                onClick = { onNavigateToSubScreen(ReportSubScreen.STAFF_REPORT) }
                            )
                        }

                        // Row 3: Order Type Report & Balance Sheet
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ReportGridCard(
                                title = "Order Type Report",
                                icon = Icons.Outlined.RoomService,
                                iconBg = ReportIconRedBg,
                                iconTint = ReportIconRedTint,
                                modifier = Modifier.weight(1f),
                                testTag = "key_report_order_type_report",
                                onClick = { onNavigateToSubScreen(ReportSubScreen.ORDER_TYPE_REPORT) }
                            )

                            ReportGridCard(
                                title = "Balance Sheet",
                                icon = Icons.Outlined.FactCheck,
                                iconBg = ReportIconGreenBg,
                                iconTint = ReportIconGreenTint,
                                modifier = Modifier.weight(1f),
                                testTag = "key_report_balance_sheet",
                                onClick = { onNavigateToSubScreen(ReportSubScreen.BALANCE_SHEET) }
                            )
                        }
                    }
                }

                // 6. "ALL REPORTS" SECTION HEADER & SEARCH
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "All Reports",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = DarkSlate
                            )
                            Text(
                                text = "Explore and analyze your business data",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.5.sp
                                ),
                                color = MutedSlate
                            )
                        }

                        // Search Filter for All Reports
                        OutlinedTextField(
                            value = inlineSearchQuery,
                            onValueChange = { inlineSearchQuery = it },
                            placeholder = {
                                Text(
                                    text = "Search all reports...",
                                    color = MutedSlate,
                                    fontSize = 13.5.sp
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search",
                                    tint = MutedSlate,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                if (inlineSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { inlineSearchQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Clear",
                                            tint = MutedSlate,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("inline_reports_search"),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = CardBgWhite,
                                unfocusedContainerColor = CardBgWhite,
                                focusedBorderColor = PrimaryIndigo,
                                unfocusedBorderColor = SubtleCardBorder
                            ),
                            singleLine = true
                        )
                    }
                }

                // 7. 2-COLUMN GRID OF ALL REPORTS (CHUNKED BY 2)
                if (reportPairs.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No reports found matching \"$inlineSearchQuery\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSlate
                            )
                        }
                    }
                } else {
                    items(reportPairs) { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val first = pair[0]
                            ReportGridCard(
                                title = first.title,
                                icon = first.icon,
                                iconBg = first.iconBg,
                                iconTint = first.iconTint,
                                testTag = "all_report_${first.screen.name.lowercase()}",
                                onClick = { onNavigateToSubScreen(first.screen) },
                                modifier = Modifier.weight(1f)
                            )

                            if (pair.size > 1) {
                                val second = pair[1]
                                ReportGridCard(
                                    title = second.title,
                                    icon = second.icon,
                                    iconBg = second.iconBg,
                                    iconTint = second.iconTint,
                                    testTag = "all_report_${second.screen.name.lowercase()}",
                                    onClick = { onNavigateToSubScreen(second.screen) },
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Bottom space for floating navigation bar
        item {
            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}


// =========================================================================
// SCREEN 2: ALL REPORTS CATALOG VIEW
// =========================================================================
@Composable
private fun AllReportsCatalogView(
    searchQuery: String,
    effectivePermissions: Set<String>,
    onSearchQueryChanged: (String) -> Unit,
    onBack: () -> Unit,
    onSelectReport: (ReportSubScreen) -> Unit
) {
    androidx.activity.compose.BackHandler { onBack() }

    val allReportItems = remember { getAllReportsCatalog() }

    val filteredItems = remember(allReportItems, searchQuery, effectivePermissions) {
        val permitted = allReportItems.filter { item ->
            canAccessReportSubScreen(item.screen, effectivePermissions)
        }
        if (searchQuery.isBlank()) permitted
        else permitted.filter {
            it.title.contains(searchQuery.trim(), ignoreCase = true)
        }
    }

    val reportPairs = remember(filteredItems) {
        filteredItems.chunked(2)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("all_reports_catalog"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row: Back Arrow + "All Reports"
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(CardBgWhite)
                        .shadow(1.dp, RoundedCornerShape(10.dp))
                        .clickable { onBack() }
                        .testTag("catalog_back_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = DarkSlate,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Text(
                    text = "All Reports",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkSlate
                )
            }
        }

        // Search Bar: "Search all reports..."
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChanged,
                placeholder = {
                    Text(
                        text = "Search all reports...",
                        color = MutedSlate,
                        fontSize = 14.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = MutedSlate,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChanged("") }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear",
                                tint = MutedSlate,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_reports_input"),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CardBgWhite,
                    unfocusedContainerColor = CardBgWhite,
                    focusedBorderColor = PrimaryIndigo,
                    unfocusedBorderColor = SubtleCardBorder
                ),
                singleLine = true
            )
        }

        // 2-column grid of report cards
        if (reportPairs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No reports found matching \"$searchQuery\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSlate
                    )
                }
            }
        } else {
            items(reportPairs) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val first = pair[0]
                    ReportGridCard(
                        title = first.title,
                        icon = first.icon,
                        iconBg = first.iconBg,
                        iconTint = first.iconTint,
                        testTag = "catalog_item_${first.screen.name}",
                        onClick = { onSelectReport(first.screen) },
                        modifier = Modifier.weight(1f)
                    )

                    if (pair.size > 1) {
                        val second = pair[1]
                        ReportGridCard(
                            title = second.title,
                            icon = second.icon,
                            iconBg = second.iconBg,
                            iconTint = second.iconTint,
                            testTag = "catalog_item_${second.screen.name}",
                            onClick = { onSelectReport(second.screen) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

// =========================================================================
// SCREEN 3: SALES BY PERIOD REPORT DETAIL VIEW
// =========================================================================
@Composable
private fun SalesByPeriodReportView(
    viewModel: PosViewModel,
    metrics: com.example.ui.viewmodel.TimeframeMetrics,
    currency: String,
    selectedDateRangeText: String,
    chartType: ChartDisplayType,
    viewState: ReportViewState,
    onChartTypeSelected: (ChartDisplayType) -> Unit,
    onOpenFilters: () -> Unit,
    onBack: () -> Unit,
    onClearFilters: () -> Unit,
    onRetry: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("sales_by_period_report"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header: Back Arrow + "Sales by Period" + Right Action/More Icon
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CardBgWhite)
                            .shadow(1.dp, RoundedCornerShape(10.dp))
                            .clickable { onBack() }
                            .testTag("sales_period_back_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = DarkSlate,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Text(
                        text = "Sales by Period",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate
                    )
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(CardBgWhite)
                        .shadow(1.dp, RoundedCornerShape(10.dp))
                        .clickable { onOpenFilters() }
                        .testTag("sales_period_more_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "More",
                        tint = DarkSlate,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Date Range Selector Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardBgWhite)
                        .border(1.dp, SubtleCardBorder, RoundedCornerShape(12.dp))
                        .clickable { onOpenFilters() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = null,
                            tint = MutedSlate,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = selectedDateRangeText,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = DarkSlate
                        )
                    }
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = MutedSlate)
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardBgWhite)
                        .border(1.dp, SubtleCardBorder, RoundedCornerShape(12.dp))
                        .clickable { onOpenFilters() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.FilterList, contentDescription = "Filter", tint = PrimaryIndigo, modifier = Modifier.size(20.dp))
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardBgWhite)
                        .border(1.dp, SubtleCardBorder, RoundedCornerShape(12.dp))
                        .clickable { onOpenFilters() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Timeline, contentDescription = "Sort", tint = PrimaryIndigo, modifier = Modifier.size(20.dp))
                }
            }
        }

        when (viewState) {
            ReportViewState.LOADING -> {
                item { ReportLoadingSkeletonState() }
            }
            ReportViewState.EMPTY -> {
                item { ReportEmptyState(onClearFilters = onClearFilters) }
            }
            ReportViewState.ERROR -> {
                item { ReportErrorState(onRetry = onRetry) }
            }
            ReportViewState.NORMAL -> {
                // 3 Mini Stat Cards Row (Revenue, Units, Avg. Bill Value)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Revenue Card
                        MiniStatDetailCard(
                            value = "$currency${"%,.0f".format(if (metrics.grossSales > 0) metrics.grossSales else 580000.0)}",
                            label = "Revenue",
                            trend = "+15.8%",
                            modifier = Modifier.weight(1.15f)
                        )

                        // Units Card
                        MiniStatDetailCard(
                            value = "%,d".format(if (metrics.itemsSold > 0) metrics.itemsSold else 2850),
                            label = "Units",
                            trend = "+12.4%",
                            modifier = Modifier.weight(0.95f)
                        )

                        // Avg. Bill Value Card
                        MiniStatDetailCard(
                            value = "$currency${"%,.0f".format(if (metrics.avgOrderValue > 0) metrics.avgOrderValue else 1243.0)}",
                            label = "Avg. Bill Value",
                            trend = null,
                            modifier = Modifier.weight(1.1f)
                        )
                    }
                }

                // Chart Container Card
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = CardBgWhite),
                        border = BorderStroke(1.dp, SubtleCardBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Chart Type Toggle: Line | Bar | Area
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CanvasBg)
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                listOf(
                                    Pair(ChartDisplayType.LINE, "Line"),
                                    Pair(ChartDisplayType.BAR, "Bar"),
                                    Pair(ChartDisplayType.AREA, "Area")
                                ).forEach { (type, label) ->
                                    val isSelected = chartType == type
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isSelected) ActionButtonBlue else Color.Transparent)
                                            .clickable { onChartTypeSelected(type) }
                                            .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (isSelected) Color.White else MutedSlate
                                        )
                                    }
                                }
                            }

                            // Chart Legend: ● Current ● Previous ● 7-D MA
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ChartLegendItem(color = LineCurrentBlue, label = "Current")
                                Spacer(modifier = Modifier.width(16.dp))
                                ChartLegendItem(color = LinePreviousSlate, label = "Previous")
                                Spacer(modifier = Modifier.width(16.dp))
                                ChartLegendItem(color = LineOrange, label = "7-D MA")
                            }

                            // Render Canvas Chart depending on selection
                            InteractiveMultiLineTrendChart(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp),
                                isAreaMode = chartType == ChartDisplayType.AREA
                            )
                        }
                    }
                }

                // Summary Card
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = CardBgWhite),
                        border = BorderStroke(1.dp, SubtleCardBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Summary",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = DarkSlate
                            )

                            SummaryDataRow(
                                label = "Total Revenue",
                                value = "$currency${"%,.0f".format(if (metrics.grossSales > 0) metrics.grossSales else 580000.0)}"
                            )
                            SummaryDataRow(
                                label = "Total Units",
                                value = "%,d".format(if (metrics.itemsSold > 0) metrics.itemsSold else 2850)
                            )
                            SummaryDataRow(
                                label = "Total Bills",
                                value = (if (metrics.totalOrders > 0) metrics.totalOrders else 156).toString()
                            )
                        }
                    }
                }

                // Action Buttons Row: [Export] [Share] [Image]
                item {
                    ReportActionButtonsRow(
                        onExport = { viewModel.showCustomSnackbar("Exporting Sales Report to Excel / PDF...") },
                        onShare = { viewModel.showCustomSnackbar("Opening share sheet for Sales Report...") },
                        onImage = { viewModel.showCustomSnackbar("Generating high-res report infographic image...") }
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

// =========================================================================
// SCREEN 4: PRODUCT PERFORMANCE REPORT DETAIL VIEW
// =========================================================================
@Composable
private fun ProductPerformanceReportView(
    viewModel: PosViewModel,
    metrics: com.example.ui.viewmodel.TimeframeMetrics,
    currency: String,
    selectedDateRangeText: String,
    selectedTab: String,
    onTabSelected: (String) -> Unit,
    onOpenFilters: () -> Unit,
    onBack: () -> Unit
) {
    val topProductsList = remember(metrics) {
        if (metrics.topProducts.isNotEmpty()) {
            metrics.topProducts.map { Triple(it.first, it.second, it.third) }
        } else {
            listOf(
                Triple("Amul Milk 1L", 450, 45000.0),
                Triple("Britannia Bread 400g", 320, 32000.0),
                Triple("Maggi Noodles", 280, 22400.0),
                Triple("Coca Cola 750ml", 260, 18200.0),
                Triple("Tata Salt 1kg", 210, 12600.0),
                Triple("Aashirvaad Atta 5kg", 185, 46250.0),
                Triple("Fortune Sunflower Oil 1L", 140, 22400.0)
            )
        }
    }

    val bottomProductsList = remember {
        listOf(
            Triple("Digestive Biscuits 50g", 12, 360.0),
            Triple("Hand Wash Refill 250ml", 15, 1425.0),
            Triple("Garam Masala 50g", 18, 900.0),
            Triple("Herbal Green Tea 25pk", 22, 2860.0),
            Triple("Sparkling Water 500ml", 26, 1560.0)
        )
    }

    val displayList = if (selectedTab == "TOP") topProductsList else bottomProductsList

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("product_performance_report"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CardBgWhite)
                            .shadow(1.dp, RoundedCornerShape(10.dp))
                            .clickable { onBack() }
                            .testTag("product_perf_back_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = DarkSlate,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Text(
                        text = "Product Performance",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate
                    )
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(CardBgWhite)
                        .shadow(1.dp, RoundedCornerShape(10.dp))
                        .clickable { onOpenFilters() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "More",
                        tint = DarkSlate,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Date Range Selector Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardBgWhite)
                        .border(1.dp, SubtleCardBorder, RoundedCornerShape(12.dp))
                        .clickable { onOpenFilters() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = null,
                            tint = MutedSlate,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = selectedDateRangeText,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = DarkSlate
                        )
                    }
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = MutedSlate)
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardBgWhite)
                        .border(1.dp, SubtleCardBorder, RoundedCornerShape(12.dp))
                        .clickable { onOpenFilters() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.FilterList, contentDescription = "Filter", tint = PrimaryIndigo, modifier = Modifier.size(20.dp))
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardBgWhite)
                        .border(1.dp, SubtleCardBorder, RoundedCornerShape(12.dp))
                        .clickable { onOpenFilters() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Timeline, contentDescription = "Sort", tint = PrimaryIndigo, modifier = Modifier.size(20.dp))
                }
            }
        }

        // Pill Switcher: [Top Products] | [Bottom Products]
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CardBgWhite)
                    .border(1.dp, SubtleCardBorder, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selectedTab == "TOP") PrimaryIndigo.copy(alpha = 0.08f) else Color.Transparent)
                        .border(
                            width = if (selectedTab == "TOP") 1.dp else 0.dp,
                            color = if (selectedTab == "TOP") PrimaryIndigo.copy(alpha = 0.4f) else Color.Transparent,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onTabSelected("TOP") }
                        .padding(vertical = 8.dp)
                        .testTag("tab_top_products"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Top Products",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (selectedTab == "TOP") FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selectedTab == "TOP") PrimaryIndigo else MutedSlate
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selectedTab == "BOTTOM") PrimaryIndigo.copy(alpha = 0.08f) else Color.Transparent)
                        .border(
                            width = if (selectedTab == "BOTTOM") 1.dp else 0.dp,
                            color = if (selectedTab == "BOTTOM") PrimaryIndigo.copy(alpha = 0.4f) else Color.Transparent,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onTabSelected("BOTTOM") }
                        .padding(vertical = 8.dp)
                        .testTag("tab_bottom_products"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Bottom Products",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (selectedTab == "BOTTOM") FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selectedTab == "BOTTOM") PrimaryIndigo else MutedSlate
                    )
                }
            }
        }

        // Clean Table Container Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardBgWhite),
                border = BorderStroke(1.dp, SubtleCardBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Table Header Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Product",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MutedSlate,
                            modifier = Modifier.weight(1.8f)
                        )
                        Text(
                            text = "Units",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MutedSlate,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Revenue",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MutedSlate,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1.2f)
                        )
                    }

                    HorizontalDivider(color = SubtleCardBorder)

                    // Data Rows
                    displayList.take(6).forEachIndexed { idx, (name, units, rev) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = DarkSlate,
                                modifier = Modifier.weight(1.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = units.toString(),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = DarkSlate,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "$currency${"%,.0f".format(rev)}",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = DarkSlate,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1.2f)
                            )
                        }

                        if (idx < 5 && idx < displayList.size - 1) {
                            HorizontalDivider(color = SubtleCardBorder)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // "View All" link
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { viewModel.showCustomSnackbar("Displaying all ${displayList.size} product performance records.") }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "View All",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = PrimaryIndigo
                        )
                    }
                }
            }
        }

        // Action Buttons Row: [Export] [Share] [Image]
        item {
            ReportActionButtonsRow(
                onExport = { viewModel.showCustomSnackbar("Exporting Product Performance Report to Excel...") },
                onShare = { viewModel.showCustomSnackbar("Sharing Product Performance summary...") },
                onImage = { viewModel.showCustomSnackbar("Generated Product Performance graphic card.") }
            )
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

// =========================================================================
// GENERIC CATEGORICAL REPORT DETAIL VIEW (Category Totals, Taxes, Discounts, etc.)
// =========================================================================
@Composable
private fun GenericCategoricalReportDetailView(
    reportType: ReportSubScreen,
    viewModel: PosViewModel,
    metrics: com.example.ui.viewmodel.TimeframeMetrics,
    currency: String,
    selectedDateRangeText: String,
    onOpenFilters: () -> Unit,
    onBack: () -> Unit
) {
    val reportTitle = when (reportType) {
        ReportSubScreen.CATEGORY_TOTALS -> "Category Totals"
        ReportSubScreen.PAYMENT_METHODS -> "Payment Methods"
        ReportSubScreen.TAX_SUMMARY -> "Tax Summary"
        ReportSubScreen.DISCOUNTS -> "Discounts Summary"
        ReportSubScreen.REFUNDS -> "Refunds Summary"
        ReportSubScreen.PROMOTIONS -> "Promotions Performance"
        ReportSubScreen.SALES_REPORT -> "Sales Report"
        ReportSubScreen.PROFIT_AND_LOSS -> "Profit & Loss"
        ReportSubScreen.STAFF_REPORT -> "Staff Report"
        ReportSubScreen.BALANCE_SHEET -> "Balance Sheet"
        ReportSubScreen.RETURN_REPORT -> "Return Report"
        ReportSubScreen.CUSTOMER_DATA -> "Customer Data"
        ReportSubScreen.CREDIT_REPORT -> "Credit Report"
        ReportSubScreen.EXPENSES -> "Expenses"
        ReportSubScreen.PURCHASE_EXPENSE -> "Purchase Expense"
        ReportSubScreen.PRODUCT_SALES -> "Product Sales"
        ReportSubScreen.STOCK_REPORT -> "Stock Report"
        else -> "Report"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("generic_report_${reportType.name}"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CardBgWhite)
                            .shadow(1.dp, RoundedCornerShape(10.dp))
                            .clickable { onBack() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = DarkSlate,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Text(
                        text = reportTitle,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate
                    )
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(CardBgWhite)
                        .shadow(1.dp, RoundedCornerShape(10.dp))
                        .clickable { onOpenFilters() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "More",
                        tint = DarkSlate,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Date Range Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardBgWhite)
                        .border(1.dp, SubtleCardBorder, RoundedCornerShape(12.dp))
                        .clickable { onOpenFilters() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = null,
                            tint = MutedSlate,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = selectedDateRangeText,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = DarkSlate
                        )
                    }
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = MutedSlate)
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardBgWhite)
                        .border(1.dp, SubtleCardBorder, RoundedCornerShape(12.dp))
                        .clickable { onOpenFilters() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.FilterList, contentDescription = "Filter", tint = PrimaryIndigo, modifier = Modifier.size(20.dp))
                }
            }
        }

        // Breakdown Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardBgWhite),
                border = BorderStroke(1.dp, SubtleCardBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Breakdown & Totals",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate
                    )

                    when (reportType) {
                        ReportSubScreen.CATEGORY_TOTALS -> {
                            val catData = metrics.categoryBreakdown
                            if (catData.isEmpty()) {
                                SummaryDataRow(label = "No category sales recorded yet", value = "${currency}0")
                            } else {
                                val total = catData.sumOf { it.second }.coerceAtLeast(1.0)
                                catData.forEach { (cat, amount) ->
                                    SummaryDataRow(
                                        label = "$cat (${"%.1f".format((amount / total) * 100)}%)",
                                        value = "$currency${"%,.0f".format(amount)}"
                                    )
                                }
                            }
                        }
                        ReportSubScreen.PAYMENT_METHODS -> {
                            val activeSales = viewModel.sales.value.filter { it.sale.status != "REFUNDED" }
                            val upiTotal = activeSales.filter { it.sale.paymentMethod.contains("UPI", ignoreCase = true) || it.sale.paymentMethod.contains("QR", ignoreCase = true) }.sumOf { it.sale.totalAmount }
                            val cashTotal = activeSales.filter { it.sale.paymentMethod.equals("CASH", ignoreCase = true) }.sumOf { it.sale.totalAmount }
                            val cardTotal = activeSales.filter { it.sale.paymentMethod.equals("CARD", ignoreCase = true) }.sumOf { it.sale.totalAmount }
                            val creditTotal = activeSales.filter { com.example.data.model.CustomerLedgerEngine.isCreditSale(it.sale) }.sumOf { it.sale.totalAmount }
                            val grandTotal = (upiTotal + cashTotal + cardTotal + creditTotal).coerceAtLeast(1.0)
                            SummaryDataRow(label = "Credit / Khata (${"%.1f".format((creditTotal / grandTotal) * 100)}%)", value = "$currency ${"%,.0f".format(creditTotal)}")
                            SummaryDataRow(label = "UPI / QR Payments (${"%.1f".format((upiTotal / grandTotal) * 100)}%)", value = "$currency ${"%,.0f".format(upiTotal)}")
                            SummaryDataRow(label = "Cash Transactions (${"%.1f".format((cashTotal / grandTotal) * 100)}%)", value = "$currency ${"%,.0f".format(cashTotal)}")
                            SummaryDataRow(label = "Card Payments (${"%.1f".format((cardTotal / grandTotal) * 100)}%)", value = "$currency ${"%,.0f".format(cardTotal)}")
                        }
                        ReportSubScreen.DISCOUNTS -> {
                            val allSales = viewModel.sales.value
                            val activeSales = allSales.filter { it.sale.status != "REFUNDED" && it.sale.status != "VOIDED" }
                            val billDiscounts = activeSales.sumOf { it.sale.discountAmount }
                            val itemDiscounts = activeSales.sumOf { swi -> swi.items.sumOf { it.itemDiscount } }
                            val totalDiscounts = (billDiscounts + itemDiscounts).coerceAtLeast(0.0)
                            val discountedOrders = activeSales.count { swi ->
                                swi.sale.discountAmount > 0.005 || swi.items.any { it.itemDiscount > 0.005 }
                            }
                            val grossBeforeDiscounts = activeSales.sumOf { it.sale.subtotal }
                            val netSales = activeSales.sumOf { it.sale.totalAmount }
                            SummaryDataRow(label = "Discounted Bills (Active)", value = "$discountedOrders Orders")
                            SummaryDataRow(label = "Bill-Level Discounts", value = "$currency ${"%,.2f".format(billDiscounts)}")
                            SummaryDataRow(label = "Item-Level Discounts", value = "$currency ${"%,.2f".format(itemDiscounts)}")
                            SummaryDataRow(label = "Total Savings Given", value = "$currency ${"%,.2f".format(totalDiscounts)}")
                            SummaryDataRow(label = "Gross Sales -> Net Sales", value = "$currency ${"%,.0f".format(grossBeforeDiscounts)} -> $currency ${"%,.0f".format(netSales)}")
                        }
                        ReportSubScreen.REFUNDS -> {
                            val allSales = viewModel.sales.value
                            val refundedSales = allSales.filter { it.sale.status == "REFUNDED" }
                            val voidedSales = allSales.filter { it.sale.status == "VOIDED" }
                            val totalRefunded = refundedSales.sumOf { it.sale.totalAmount }
                            val totalVoided = voidedSales.sumOf { it.sale.totalAmount }
                            val refundRate = if (allSales.isNotEmpty()) (refundedSales.size.toDouble() / allSales.size) * 100.0 else 0.0
                            SummaryDataRow(label = "Sales Return / Refunded Bills", value = "${refundedSales.size} Orders ($currency ${"%,.2f".format(totalRefunded)})")
                            SummaryDataRow(label = "Voided / Cancelled Bills", value = "${voidedSales.size} Orders ($currency ${"%,.2f".format(totalVoided)})")
                            SummaryDataRow(label = "Refund Rate (of Total Bills)", value = "${"%.2f".format(refundRate)}%")
                        }
                        ReportSubScreen.SALES_REPORT -> {
                            val activeSales = viewModel.sales.value.filter { it.sale.status != "REFUNDED" && it.sale.status != "VOIDED" }
                            val grossSales = activeSales.sumOf { it.sale.subtotal }
                            val totalDiscounts = activeSales.sumOf { it.sale.discountAmount }
                            val totalTax = activeSales.sumOf { it.sale.totalTax }
                            val netCollected = activeSales.sumOf { it.sale.totalAmount }
                            SummaryDataRow(label = "Gross Sales (Subtotal)", value = "$currency ${"%,.2f".format(grossSales)}")
                            SummaryDataRow(label = "Discounts & Vouchers", value = "- $currency ${"%,.2f".format(totalDiscounts)}")
                            SummaryDataRow(label = "Taxes Collected", value = "$currency ${"%,.2f".format(totalTax)}")
                            SummaryDataRow(label = "Net Sales Collected", value = "$currency ${"%,.2f".format(netCollected)}")
                        }
                        ReportSubScreen.PROFIT_AND_LOSS -> {
                            val activeSales = viewModel.sales.value.filter { it.sale.status != "REFUNDED" && it.sale.status != "VOIDED" }
                            val revenue = activeSales.sumOf { it.sale.totalAmount }
                            val cogs = activeSales.sumOf { swi -> swi.items.sumOf { it.unitCost * it.quantity } }
                            val grossProfit = revenue - cogs
                            val opExpenses = viewModel.purchases.value.sumOf { it.totalAmount }
                            val netProfit = grossProfit - opExpenses
                            val netMarginPct = if (revenue > 0.0) (netProfit / revenue) * 100.0 else 0.0
                            SummaryDataRow(label = "Total Revenue (Active Sales)", value = "$currency ${"%,.2f".format(revenue)}")
                            SummaryDataRow(label = "Cost of Goods Sold (COGS)", value = "- $currency ${"%,.2f".format(cogs)}")
                            SummaryDataRow(label = "Gross Profit", value = "$currency ${"%,.2f".format(grossProfit)}")
                            SummaryDataRow(label = "Purchases & Expenses", value = "- $currency ${"%,.2f".format(opExpenses)}")
                            SummaryDataRow(label = "Net Profit (${"%.1f".format(netMarginPct)}%)", value = "$currency ${"%,.2f".format(netProfit)}")
                        }
                        ReportSubScreen.STAFF_REPORT -> {
                            val staffMembers = viewModel.staffList.value
                            val activeSales = viewModel.sales.value.filter { it.sale.status != "REFUNDED" && it.sale.status != "VOIDED" }
                            val topStaffEntry = activeSales.groupBy { it.sale.cashierName.ifBlank { "Owner" } }
                                .maxByOrNull { (_, list) -> list.sumOf { it.sale.totalAmount } }
                            val avgTicket = if (activeSales.isNotEmpty()) activeSales.sumOf { it.sale.totalAmount } / activeSales.size else 0.0
                            SummaryDataRow(label = "Active Team Members", value = "${staffMembers.count { it.status == "Active" }} Staff")
                            SummaryDataRow(
                                label = "Top Sales Staff",
                                value = if (topStaffEntry != null) "${topStaffEntry.key} ($currency ${"%,.0f".format(topStaffEntry.value.sumOf { it.sale.totalAmount })})" else "No sales yet"
                            )
                            SummaryDataRow(label = "Attendance Records", value = "${viewModel.staffAttendance.value.size} Shifts")
                            SummaryDataRow(label = "Average Bill Value", value = "$currency ${"%,.2f".format(avgTicket)}")
                        }
                        ReportSubScreen.BALANCE_SHEET -> {
                            val allProducts = viewModel.products.value
                            val inventoryAsset = allProducts.sumOf {
                                val cost = if (it.averageCostPrice > 0) it.averageCostPrice else it.purchasePrice
                                cost * it.stockQuantity
                            }
                            val receivables = viewModel.allCreditOverviews.value.sumOf { it.outstandingBalance }
                            val payables = viewModel.purchases.value.sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0.0) }
                            val netEquity = (inventoryAsset + receivables) - payables
                            SummaryDataRow(label = "Inventory Asset Value", value = "$currency ${"%,.2f".format(inventoryAsset)}")
                            SummaryDataRow(label = "Customer Receivables (Credit)", value = "$currency ${"%,.2f".format(receivables)}")
                            SummaryDataRow(label = "Supplier Payables", value = "$currency ${"%,.2f".format(payables)}")
                            SummaryDataRow(label = "Net Working Equity", value = "$currency ${"%,.2f".format(netEquity)}")
                        }
                        ReportSubScreen.RETURN_REPORT -> {
                            val notes = viewModel.creditDebitNotes.value
                            val creditNotes = notes.filter { it.noteType == "CREDIT_NOTE" }
                            val debitNotes = notes.filter { it.noteType == "DEBIT_NOTE" }
                            val movements = viewModel.inventoryMovements.value
                            val restockedUnits = movements.filter { it.movementType == "RETURN" && it.quantityChange > 0 }.sumOf { it.quantityChange }.toInt()
                            val damagedCount = movements.count { it.movementType == "WASTAGE" && it.referenceId.startsWith("Damaged Return") }
                            val deactivatedProducts = viewModel.products.value.filter { !it.isActive }
                            val preservedHistoricLines = viewModel.sales.value.sumOf { swi ->
                                swi.items.count { item -> deactivatedProducts.any { it.id == item.productId } }
                            }
                            SummaryDataRow(label = "Customer Sales Returns (Credit Notes)", value = "${creditNotes.size} ($currency ${"%,.2f".format(creditNotes.sumOf { kotlin.math.abs(it.totalAmountAdjustment) })})")
                            SummaryDataRow(label = "Restocked vs Damaged Returns", value = "$restockedUnits units restocked • $damagedCount damaged")
                            SummaryDataRow(label = "Supplier Purchase Returns (Debit Notes)", value = "${debitNotes.size} ($currency ${"%,.2f".format(debitNotes.sumOf { kotlin.math.abs(it.totalAmountAdjustment) })})")
                            SummaryDataRow(label = "Deactivated / Archived Products", value = "${deactivatedProducts.size} SKUs ($preservedHistoricLines historic bill lines intact)")
                        }
                        ReportSubScreen.CUSTOMER_DATA -> {
                            val customers = viewModel.allCustomers.value
                            val activeSales = viewModel.sales.value.filter { it.sale.status != "REFUNDED" && it.sale.status != "VOIDED" }
                            val loyalCount = customers.count { it.loyaltyEnrolled }
                            val avgSpend = if (customers.isNotEmpty()) activeSales.sumOf { it.sale.totalAmount } / customers.size else 0.0
                            SummaryDataRow(label = "Total Customers", value = "${customers.size}")
                            SummaryDataRow(label = "Loyalty Program Members", value = "$loyalCount Members")
                            SummaryDataRow(label = "Average Spend per Customer", value = "$currency ${"%,.2f".format(avgSpend)}")
                        }
                        ReportSubScreen.CREDIT_REPORT -> {
                            val overviews = viewModel.allCreditOverviews.value
                            val totalOutstanding = overviews.sumOf { it.outstandingBalance }
                            val settledCount = overviews.count { it.outstandingBalance <= 0.001 }
                            val dueCount = overviews.count { it.outstandingBalance > 0.001 }
                            val payments = viewModel.customerPayments.value.filter { !it.isReversed }
                            val totalCollected = payments.sumOf { it.amount }
                            SummaryDataRow(label = "Total Outstanding Credit", value = "$currency ${"%,.0f".format(totalOutstanding)}")
                            SummaryDataRow(label = "Customers with Due Balances", value = "$dueCount Customers")
                            SummaryDataRow(label = "Fully Settled Customers", value = "$settledCount Customers")
                            SummaryDataRow(label = "Total Credit Payments Collected", value = "$currency ${"%,.0f".format(totalCollected)}")
                        }
                        ReportSubScreen.EXPENSES -> {
                            val purchases = viewModel.purchases.value
                            val totalExp = purchases.sumOf { it.totalAmount }
                            val paidExp = purchases.sumOf { it.paidAmount }
                            val pendingExp = (totalExp - paidExp).coerceAtLeast(0.0)
                            SummaryDataRow(label = "Total Expense Entries", value = "${purchases.size} Records")
                            SummaryDataRow(label = "Total Expense Amount", value = "$currency ${"%,.2f".format(totalExp)}")
                            SummaryDataRow(label = "Paid Amount", value = "$currency ${"%,.2f".format(paidExp)}")
                            SummaryDataRow(label = "Pending Balance", value = "$currency ${"%,.2f".format(pendingExp)}")
                        }
                        ReportSubScreen.PURCHASE_EXPENSE -> {
                            val purchases = viewModel.purchases.value
                            val totalPurchased = purchases.sumOf { it.totalAmount }
                            val debitNotes = viewModel.creditDebitNotes.value.filter { it.noteType == "DEBIT_NOTE" }
                            val returnCredit = debitNotes.sumOf { kotlin.math.abs(it.totalAmountAdjustment) }
                            SummaryDataRow(label = "Total Purchase Invoices", value = "${purchases.size} Invoices")
                            SummaryDataRow(label = "Gross Procurement Spend", value = "$currency ${"%,.2f".format(totalPurchased)}")
                            SummaryDataRow(label = "Purchase Returns (Debit Notes)", value = "- $currency ${"%,.2f".format(returnCredit)}")
                            SummaryDataRow(label = "Net Procurement Value", value = "$currency ${"%,.2f".format((totalPurchased - returnCredit).coerceAtLeast(0.0))}")
                        }
                        ReportSubScreen.PRODUCT_SALES -> {
                            val activeSales = viewModel.sales.value.filter { it.sale.status != "REFUNDED" && it.sale.status != "VOIDED" }
                            val allItems = activeSales.flatMap { it.items }
                            val totalUnits = allItems.sumOf { it.quantity }
                            val topSku = allItems.groupBy { it.productName }.maxByOrNull { (_, list) -> list.sumOf { it.quantity } }
                            SummaryDataRow(label = "Total Units Sold", value = "$totalUnits Units")
                            SummaryDataRow(label = "Unique Products Sold", value = "${allItems.map { it.productId }.distinct().size} SKUs")
                            SummaryDataRow(label = "Top Selling Item", value = topSku?.let { "${it.key} (${it.value.sumOf { i -> i.quantity }})" } ?: "No sales yet")
                        }
                        ReportSubScreen.STOCK_REPORT -> {
                            val allProds = viewModel.products.value
                            val activeProds = allProds.filter { it.isActive }
                            val healthy = activeProds.count { it.stockQuantity > it.minimumStock }
                            val low = activeProds.count { it.stockQuantity in 1..it.minimumStock }
                            val invVal = activeProds.sumOf { (if (it.averageCostPrice > 0) it.averageCostPrice else it.purchasePrice) * it.stockQuantity }
                            SummaryDataRow(label = "Active Catalog SKUs", value = "${activeProds.size} SKUs (${allProds.size - activeProds.size} deactivated)")
                            SummaryDataRow(label = "Healthy In-Stock Items", value = "$healthy SKUs")
                            SummaryDataRow(label = "Low Stock Alerts", value = "$low SKUs")
                            SummaryDataRow(label = "Inventory Valuation (Avg Cost)", value = "$currency ${"%,.2f".format(invVal)}")
                        }
                        else -> {
                            val activeSales = viewModel.sales.value.filter { it.sale.status != "REFUNDED" && it.sale.status != "VOIDED" }
                            val totalDiscounts = activeSales.sumOf { it.sale.discountAmount }
                            SummaryDataRow(label = "Active Completed Bills", value = "${activeSales.size} Orders")
                            SummaryDataRow(label = "Total Discounts Applied", value = "$currency ${"%,.2f".format(totalDiscounts)}")
                        }
                    }
                }
            }
        }

        // Action Buttons Row: [Export] [Share] [Image]
        item {
            val canExportReports = viewModel.hasPermission(MarkOsPermission.EXPORT_SHARE_REPORTS)
            ReportActionButtonsRow(
                onExport = {
                    if (canExportReports) {
                        viewModel.showCustomSnackbar("Exporting $reportTitle to Excel...")
                    } else {
                        viewModel.showCustomSnackbar("Access restricted: Export/Share Reports is disabled")
                    }
                },
                onShare = {
                    if (canExportReports) {
                        viewModel.showCustomSnackbar("Sharing $reportTitle...")
                    } else {
                        viewModel.showCustomSnackbar("Access restricted: Export/Share Reports is disabled")
                    }
                },
                onImage = {
                    if (canExportReports) {
                        viewModel.showCustomSnackbar("Saving $reportTitle infographic...")
                    } else {
                        viewModel.showCustomSnackbar("Access restricted: Export/Share Reports is disabled")
                    }
                }
            )
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

// =========================================================================
// STOCK REPORT VIEW (MATCHING ATTACHED IMAGE EXACTLY)
// Supports "Product Stock" and "Raw Material Stock" Tabs with exact cards,
// status pills, metric widgets, search, sort, and item cards
// =========================================================================

private enum class StockTab {
    PRODUCT_STOCK,
    RAW_MATERIAL_STOCK
}

private enum class StockFilterStatus {
    ALL,
    IN_STOCK,
    LOW_STOCK,
    OUT_OF_STOCK
}

private enum class StockSortOption(val displayName: String) {
    NAME_AZ("Name A-Z"),
    NAME_ZA("Name Z-A"),
    QTY_HIGH_LOW("Quantity: High to Low"),
    QTY_LOW_HIGH("Quantity: Low to High"),
    VALUE_HIGH_LOW("Value: High to Low")
}

private data class RawMaterialItem(
    val id: String,
    val name: String,
    val category: String,
    val unitCost: Double,
    val minStock: Double,
    val currentStock: Double,
    val unit: String,
    val estimatedProductionValue: Double,
    val colorHex: String,
    val iconType: String,
    val supplier: String = "",
    val notes: String = "",
    val emoji: String? = null
)

@Composable
private fun StockReportView(
    viewModel: PosViewModel,
    currency: String,
    onBack: () -> Unit
) {
    val products by viewModel.products.collectAsStateWithLifecycle()
    var currentTab by remember { mutableStateOf(StockTab.PRODUCT_STOCK) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedSortOption by remember { mutableStateOf(StockSortOption.NAME_AZ) }
    var selectedStatusFilter by remember { mutableStateOf(StockFilterStatus.ALL) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var isAddingRawMaterial by remember { mutableStateOf(false) }

    val rawMaterialEntities by viewModel.rawMaterials.collectAsStateWithLifecycle()
    val rawMaterials = remember(rawMaterialEntities) {
        rawMaterialEntities.map { rm ->
            val unitDivisor = if (rm.unit.equals("g", ignoreCase = true) || rm.unit.equals("ml", ignoreCase = true)) 1000.0 else 1.0
            RawMaterialItem(
                id = rm.id,
                name = rm.name,
                category = rm.category,
                unitCost = rm.unitCost,
                minStock = rm.minStock,
                currentStock = rm.currentStock,
                unit = rm.unit,
                estimatedProductionValue = rm.unitCost * (rm.currentStock / unitDivisor),
                colorHex = rm.colorHex,
                iconType = rm.iconType,
                supplier = rm.supplier,
                notes = rm.notes,
                emoji = rm.emoji
            )
        }
    }

    if (isAddingRawMaterial) {
        AddRawMaterialView(
            currency = currency,
            onBack = { isAddingRawMaterial = false },
            onSave = { newItem ->
                viewModel.saveRawMaterial(
                    RawMaterialEntity(
                        id = newItem.id.ifBlank { "RM-${System.currentTimeMillis() % 100000}" },
                        name = newItem.name,
                        category = newItem.category,
                        currentStock = newItem.currentStock,
                        unit = newItem.unit,
                        minStock = newItem.minStock,
                        unitCost = newItem.unitCost,
                        iconType = newItem.iconType,
                        colorHex = newItem.colorHex,
                        supplier = newItem.supplier,
                        notes = newItem.notes,
                        emoji = newItem.emoji
                    )
                )
                isAddingRawMaterial = false
            }
        )
        return
    }

    // Filter & Sort Products (real Room catalog only — zero demo fallback)
    val filteredProducts = remember(products, searchQuery, selectedSortOption, selectedStatusFilter) {
        var list = products
        if (searchQuery.isNotBlank()) {
            list = list.filter {
                it.name.contains(searchQuery, ignoreCase = true) ||
                it.category.contains(searchQuery, ignoreCase = true)
            }
        }
        list = when (selectedStatusFilter) {
            StockFilterStatus.ALL -> list
            StockFilterStatus.IN_STOCK -> list.filter { it.stockQuantity > it.minimumStock }
            StockFilterStatus.LOW_STOCK -> list.filter { it.stockQuantity in 1..it.minimumStock }
            StockFilterStatus.OUT_OF_STOCK -> list.filter { it.stockQuantity <= 0 }
        }
        when (selectedSortOption) {
            StockSortOption.NAME_AZ -> list.sortedBy { it.name.lowercase() }
            StockSortOption.NAME_ZA -> list.sortedByDescending { it.name.lowercase() }
            StockSortOption.QTY_HIGH_LOW -> list.sortedByDescending { it.stockQuantity }
            StockSortOption.QTY_LOW_HIGH -> list.sortedBy { it.stockQuantity }
            StockSortOption.VALUE_HIGH_LOW -> list.sortedByDescending { it.sellingPrice * it.stockQuantity }
        }
    }

    // Filter & Sort Raw Materials
    val filteredRawMaterials = remember(rawMaterials.toList(), searchQuery, selectedSortOption, selectedStatusFilter) {
        var list: List<RawMaterialItem> = rawMaterials.toList()
        if (searchQuery.isNotBlank()) {
            list = list.filter {
                it.name.contains(searchQuery, ignoreCase = true) ||
                it.category.contains(searchQuery, ignoreCase = true)
            }
        }
        list = when (selectedStatusFilter) {
            StockFilterStatus.ALL -> list
            StockFilterStatus.IN_STOCK -> list.filter { it.currentStock > it.minStock }
            StockFilterStatus.LOW_STOCK -> list.filter { it.currentStock > 0 && it.currentStock <= it.minStock }
            StockFilterStatus.OUT_OF_STOCK -> list.filter { it.currentStock <= 0 }
        }
        when (selectedSortOption) {
            StockSortOption.NAME_AZ -> list.sortedBy { it.name.lowercase() }
            StockSortOption.NAME_ZA -> list.sortedByDescending { it.name.lowercase() }
            StockSortOption.QTY_HIGH_LOW -> list.sortedByDescending { it.currentStock }
            StockSortOption.QTY_LOW_HIGH -> list.sortedBy { it.currentStock }
            StockSortOption.VALUE_HIGH_LOW -> list.sortedByDescending { it.estimatedProductionValue }
        }
    }

    // Calculations for Product Stock (real Room catalog only)
    val allProductList = products
    val productTotalCount = allProductList.size
    val productInStockCount = allProductList.count { it.stockQuantity > it.minimumStock }
    val productLowStockCount = allProductList.count { it.stockQuantity in 1..it.minimumStock }
    val productOutOfStockCount = allProductList.count { it.stockQuantity <= 0 }
    val totalCostValue = allProductList.sumOf { (if (it.averageCostPrice > 0) it.averageCostPrice else if (it.purchasePrice > 0) it.purchasePrice else it.sellingPrice * 0.4) * it.stockQuantity }
    val totalSellingValue = allProductList.sumOf { it.sellingPrice * it.stockQuantity }

    // Calculations for Raw Material Stock
    val rawTotalCount = rawMaterials.size
    val rawInStockCount = rawMaterials.count { it.currentStock > it.minStock }
    val rawLowStockCount = rawMaterials.count { it.currentStock > 0 && it.currentStock <= it.minStock }
    val rawOutOfStockCount = rawMaterials.count { it.currentStock <= 0 }
    val totalMaterialValue = rawMaterials.sumOf { it.unitCost * (it.currentStock / (if (it.unit == "g") 1000.0 else 1.0)) }
    val estimatedProductionValue = rawMaterials.sumOf { it.estimatedProductionValue }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasBg)
            .testTag("stock_report_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. TOP APP BAR: [<- Stock Report]               [Export]
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("stock_report_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = DarkSlate,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Text(
                        text = "Stock Report",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate
                    )
                }

                // Export Button with Outline styling
                OutlinedButton(
                    onClick = {
                        if (!viewModel.hasPermission(MarkOsPermission.EXPORT_SHARE_REPORTS)) {
                            viewModel.showCustomSnackbar("Access restricted: Export/Share Reports is disabled")
                            return@OutlinedButton
                        }
                        val reportType = if (currentTab == StockTab.PRODUCT_STOCK) "Product Stock" else "Raw Material Stock"
                        viewModel.showCustomSnackbar("Exporting $reportType report as CSV...")
                    },
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("stock_report_export_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = DarkSlate,
                        containerColor = CardBgWhite
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileDownload,
                            contentDescription = "Export",
                            tint = DarkSlate,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = "Export",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = DarkSlate
                        )
                    }
                }
            }
        }

        // 2. PRIMARY TAB SELECTOR: [📦 Product Stock]  [🍃 Raw Material Stock]
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFE2E8F0).copy(alpha = 0.5f))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Tab 1: Product Stock
                val isProductActive = currentTab == StockTab.PRODUCT_STOCK
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isProductActive) Color(0xFF3B5BDB) else Color.Transparent)
                        .clickable {
                            currentTab = StockTab.PRODUCT_STOCK
                            searchQuery = ""
                            selectedStatusFilter = StockFilterStatus.ALL
                        }
                        .testTag("tab_product_stock"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Inventory2,
                        contentDescription = null,
                        tint = if (isProductActive) Color.White else DarkSlate,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Product Stock",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            fontWeight = if (isProductActive) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = if (isProductActive) Color.White else DarkSlate
                    )
                }

                // Tab 2: Raw Material Stock
                val isRawActive = currentTab == StockTab.RAW_MATERIAL_STOCK
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isRawActive) Color(0xFF3B5BDB) else Color.Transparent)
                        .clickable {
                            currentTab = StockTab.RAW_MATERIAL_STOCK
                            searchQuery = ""
                            selectedStatusFilter = StockFilterStatus.ALL
                        }
                        .testTag("tab_raw_material_stock"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Spa,
                        contentDescription = null,
                        tint = if (isRawActive) Color.White else DarkSlate,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Raw Material Stock",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            fontWeight = if (isRawActive) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = if (isRawActive) Color.White else DarkSlate
                    )
                }
            }
        }

        // 3. SEARCH INPUT & SORT DROPDOWN ROW
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Search Input
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = if (currentTab == StockTab.PRODUCT_STOCK) "Search products..." else "Search raw materials...",
                            color = Color(0xFF94A3B8),
                            fontSize = 13.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear",
                                    tint = Color(0xFF94A3B8),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("stock_search_input"),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = CardBgWhite,
                        unfocusedContainerColor = CardBgWhite,
                        focusedBorderColor = Color(0xFFCBD5E1),
                        unfocusedBorderColor = Color(0xFFE2E8F0)
                    ),
                    singleLine = true
                )

                // Sort Dropdown Pill
                Box {
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(CardBgWhite)
                            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(12.dp))
                            .clickable { sortMenuExpanded = true }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = selectedSortOption.displayName,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = DarkSlate
                        )
                        Icon(
                            imageVector = Icons.Outlined.Sort,
                            contentDescription = null,
                            tint = DarkSlate,
                            modifier = Modifier.size(16.dp)
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = null,
                            tint = DarkSlate,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false },
                        modifier = Modifier.background(CardBgWhite)
                    ) {
                        StockSortOption.values().forEach { opt ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = opt.displayName,
                                        fontWeight = if (selectedSortOption == opt) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selectedSortOption == opt) PrimaryIndigo else DarkSlate
                                    )
                                },
                                onClick = {
                                    selectedSortOption = opt
                                    sortMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // 4. FOUR STATUS STAT CARDS: [All] [In Stock] [Low Stock] [Out of Stock]
        item {
            val totalCount = if (currentTab == StockTab.PRODUCT_STOCK) productTotalCount else rawTotalCount
            val inStockCount = if (currentTab == StockTab.PRODUCT_STOCK) productInStockCount else rawInStockCount
            val lowStockCount = if (currentTab == StockTab.PRODUCT_STOCK) productLowStockCount else rawLowStockCount
            val outOfStockCount = if (currentTab == StockTab.PRODUCT_STOCK) productOutOfStockCount else rawOutOfStockCount

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Card 1: All
                StockFilterStatCard(
                    title = "All",
                    count = totalCount,
                    iconType = "box",
                    cardBg = Color(0xFFEFF6FF), // soft blue
                    iconTint = Color(0xFF2563EB),
                    isSelected = selectedStatusFilter == StockFilterStatus.ALL,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedStatusFilter = StockFilterStatus.ALL }
                )

                // Card 2: In Stock
                StockFilterStatCard(
                    title = "In Stock",
                    count = inStockCount,
                    iconType = "check",
                    cardBg = Color(0xFFECFDF5), // soft green
                    iconTint = Color(0xFF10B981),
                    isSelected = selectedStatusFilter == StockFilterStatus.IN_STOCK,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedStatusFilter = StockFilterStatus.IN_STOCK }
                )

                // Card 3: Low Stock
                StockFilterStatCard(
                    title = "Low Stock",
                    count = lowStockCount,
                    iconType = "alert",
                    cardBg = Color(0xFFFFFBEB), // soft amber/orange
                    iconTint = Color(0xFFF59E0B),
                    isSelected = selectedStatusFilter == StockFilterStatus.LOW_STOCK,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedStatusFilter = StockFilterStatus.LOW_STOCK }
                )

                // Card 4: Out of Stock
                StockFilterStatCard(
                    title = "Out of Stock",
                    count = outOfStockCount,
                    iconType = "close",
                    cardBg = Color(0xFFFEF2F2), // soft red
                    iconTint = Color(0xFFEF4444),
                    isSelected = selectedStatusFilter == StockFilterStatus.OUT_OF_STOCK,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedStatusFilter = StockFilterStatus.OUT_OF_STOCK }
                )
            }
        }

        // 5. TWO VALUE SUMMARY CARDS
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (currentTab == StockTab.PRODUCT_STOCK) {
                    // Total Cost Value
                    Card(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F5F9).copy(alpha = 0.6f)),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "$currency ${"%,.2f".format(totalCostValue)}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = DarkSlate
                            )
                            Text(
                                text = "Total Cost Value",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Normal
                                ),
                                color = Color(0xFF64748B)
                            )
                        }
                    }

                    // Total Selling Value
                    Card(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFECFDF5)),
                        border = BorderStroke(1.dp, Color(0xFFA7F3D0))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "$currency ${"%,.2f".format(totalSellingValue)}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color(0xFF047857)
                            )
                            Text(
                                text = "Total Selling Value",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Normal
                                ),
                                color = Color(0xFF059669)
                            )
                        }
                    }
                } else {
                    // Total Material Value
                    Card(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F5F9).copy(alpha = 0.6f)),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "$currency ${"%,.2f".format(totalMaterialValue)}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = DarkSlate
                            )
                            Text(
                                text = "Total Material Value",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Normal
                                ),
                                color = Color(0xFF64748B)
                            )
                        }
                    }

                    // Estimated Production Value
                    Card(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFECFDF5)),
                        border = BorderStroke(1.dp, Color(0xFFA7F3D0))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Mini Bar Chart Icon
                            Icon(
                                imageVector = Icons.Outlined.BarChart,
                                contentDescription = null,
                                tint = Color(0xFF2563EB),
                                modifier = Modifier.size(24.dp)
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "$currency ${"%,.2f".format(estimatedProductionValue)}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color(0xFF047857)
                                )
                                Text(
                                    text = "Estimated Production Value",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Normal
                                    ),
                                    color = Color(0xFF059669),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. SHOWING COUNT LABEL AND "+ Add Raw Material" BUTTON (Matches Image 1)
        item {
            val count = if (currentTab == StockTab.PRODUCT_STOCK) filteredProducts.size else filteredRawMaterials.size
            val label = if (currentTab == StockTab.PRODUCT_STOCK) "products" else "raw materials"

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Showing $count $label",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color(0xFF334155)
                )

                if (currentTab == StockTab.RAW_MATERIAL_STOCK) {
                    Button(
                        onClick = { isAddingRawMaterial = true },
                        modifier = Modifier
                            .height(42.dp)
                            .testTag("add_raw_material_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF2563EB),
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Add Raw Material",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // 7. LIST OF ITEMS (PRODUCT OR RAW MATERIAL CARDS)
        if (currentTab == StockTab.PRODUCT_STOCK) {
            if (filteredProducts.isEmpty()) {
                item {
                    EmptyStockState(query = searchQuery)
                }
            } else {
                items(filteredProducts, key = { it.sku }) { product ->
                    StockProductCard(
                        product = product,
                        currency = currency,
                        onMoreClick = {
                            viewModel.showCustomSnackbar("Product options for ${product.name}")
                        }
                    )
                }
            }
        } else {
            if (filteredRawMaterials.isEmpty()) {
                item {
                    EmptyStockState(query = searchQuery)
                }
            } else {
                items(filteredRawMaterials, key = { it.id }) { rawItem ->
                    StockRawMaterialCard(
                        item = rawItem,
                        currency = currency,
                        onMoreClick = {
                            viewModel.showCustomSnackbar("Raw material options for ${rawItem.name}")
                        }
                    )
                }
            }
        }

        // Bottom space for floating navigation bar
        item {
            Spacer(modifier = Modifier.height(36.dp))
        }
    }
}

// -------------------------------------------------------------------------
// STATUS FILTER STAT CARD (All, In Stock, Low Stock, Out of Stock)
// -------------------------------------------------------------------------
@Composable
private fun StockFilterStatCard(
    title: String,
    count: Int,
    iconType: String,
    cardBg: Color,
    iconTint: Color,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) iconTint else cardBg
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icon
            when (iconType) {
                "box" -> {
                    Icon(
                        imageVector = Icons.Outlined.Inventory2,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
                "check" -> {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(iconTint),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                "alert" -> {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(iconTint),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "!",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
                "close" -> {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(iconTint),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Number
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = DarkSlate
            )

            Spacer(modifier = Modifier.height(2.dp))

            // Label
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = Color(0xFF64748B),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// -------------------------------------------------------------------------
// PRODUCT CARD (Matching Image 1 Left Side)
// -------------------------------------------------------------------------
@Composable
private fun StockProductCard(
    product: ProductEntity,
    currency: String,
    onMoreClick: () -> Unit
) {
    val unitCost = if (product.averageCostPrice > 0) product.averageCostPrice else if (product.purchasePrice > 0) product.purchasePrice else product.sellingPrice * 0.4
    val unitPrice = product.sellingPrice
    val totalCost = unitCost * product.stockQuantity
    val totalSelling = unitPrice * product.stockQuantity

    val isLow = product.stockQuantity in 1..product.minimumStock
    val isOut = product.stockQuantity <= 0

    val pillBg = when {
        isOut -> Color(0xFFFEE2E2)
        isLow -> Color(0xFFFEF3C7)
        else -> Color(0xFFDCFCE7)
    }
    val pillTextColor = when {
        isOut -> Color(0xFFDC2626)
        isLow -> Color(0xFFD97706)
        else -> Color(0xFF16A34A)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardBgWhite),
        border = BorderStroke(1.dp, Color(0xFFF1F5F9)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header Row: [Thumbnail] [Title & Category]   [Stock Pill] [Three Dots]
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Circular/Rounded Product Thumbnail
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFF8FAFC))
                        .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val pName = product.name.lowercase()
                    val pCat = product.category.lowercase()
                    when {
                        pName.contains("tea") || pName.contains("coffee") -> {
                            Text(text = "☕", fontSize = 24.sp)
                        }
                        pName.contains("samosa") -> {
                            Text(text = "🥟", fontSize = 24.sp)
                        }
                        pName.contains("soup") -> {
                            Text(text = "🍲", fontSize = 24.sp)
                        }
                        pName.contains("bread") -> {
                            Text(text = "🍞", fontSize = 24.sp)
                        }
                        pName.contains("tikka") || pName.contains("paneer") -> {
                            Text(text = "🍢", fontSize = 24.sp)
                        }
                        pCat.contains("beverage") || pCat.contains("drink") -> {
                            Text(text = "🥤", fontSize = 24.sp)
                        }
                        else -> {
                            Text(text = "🍽️", fontSize = 24.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Title & Category
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = product.category,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp
                        ),
                        color = Color(0xFF64748B)
                    )
                }

                // Stock Badge Pill: e.g. "89 cups"
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(pillBg)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "${product.stockQuantity} ${product.unit}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = pillTextColor
                    )
                }

                // Three Dots Menu
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Options",
                        tint = Color(0xFF64748B),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Divider Line
            HorizontalDivider(color = Color(0xFFF1F5F9), thickness = 1.dp)

            // Pricing Grid:
            // Unit Cost          Unit Price
            // Total Cost         Total Selling
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Row 1: Unit Cost & Unit Price
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Unit Cost",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = Color(0xFF94A3B8)
                        )
                        Text(
                            text = "$currency${"%,.2f".format(unitCost)}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = DarkSlate
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Unit Price",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = Color(0xFF94A3B8)
                        )
                        Text(
                            text = "$currency${"%,.2f".format(unitPrice)}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = DarkSlate
                        )
                    }
                }

                // Row 2: Total Cost & Total Selling
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Total Cost",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = Color(0xFF94A3B8)
                        )
                        Text(
                            text = "$currency${"%,.2f".format(totalCost)}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = DarkSlate
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Total Selling",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = Color(0xFF94A3B8)
                        )
                        Text(
                            text = "$currency${"%,.2f".format(totalSelling)}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color(0xFF16A34A)
                        )
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------------------
// RAW MATERIAL CARD (Matching Image 2 Right Side)
// -------------------------------------------------------------------------
@Composable
private fun StockRawMaterialCard(
    item: RawMaterialItem,
    currency: String,
    onMoreClick: () -> Unit
) {
    val isLow = item.currentStock > 0 && item.currentStock <= item.minStock
    val isOut = item.currentStock <= 0

    val pillBg = when {
        isOut -> Color(0xFFFEE2E2)
        isLow -> Color(0xFFFEF3C7)
        else -> Color(0xFFDCFCE7)
    }
    val pillTextColor = when {
        isOut -> Color(0xFFDC2626)
        isLow -> Color(0xFFD97706)
        else -> Color(0xFF16A34A)
    }

    val displayQty = if (item.currentStock == item.currentStock.toLong().toDouble()) {
        "${item.currentStock.toLong()} ${item.unit}"
    } else {
        "${item.currentStock} ${item.unit}"
    }

    val displayMinStock = if (item.minStock == item.minStock.toLong().toDouble()) {
        "${item.minStock.toLong()} ${item.unit}"
    } else {
        "${item.minStock} ${item.unit}"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardBgWhite),
        border = BorderStroke(1.dp, Color(0xFFF1F5F9)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header Row: [Thumbnail] [Title & Category]   [Stock Pill] [Three Dots]
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Material Thumbnail
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFF8FAFC))
                        .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (item.emoji != null) {
                        Text(text = item.emoji, fontSize = 24.sp)
                    } else {
                        when (item.iconType) {
                            "powder" -> Text(text = "🍂", fontSize = 24.sp)
                            "sugar" -> Text(text = "🍚", fontSize = 24.sp)
                            "bottle" -> Text(text = "🥛", fontSize = 24.sp)
                            "leaf" -> Text(text = "🌿", fontSize = 24.sp)
                            else -> Text(text = "📦", fontSize = 24.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Title & Category
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Category: ${item.category}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp
                        ),
                        color = Color(0xFF64748B)
                    )
                }

                // Stock Badge Pill: e.g. "997 g" or "4.5 L"
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(pillBg)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = displayQty,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = pillTextColor
                    )
                }

                // Three Dots Menu
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Options",
                        tint = Color(0xFF64748B),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Divider Line
            HorizontalDivider(color = Color(0xFFF1F5F9), thickness = 1.dp)

            // Pricing Grid for Raw Material:
            // Unit Cost          Min. Stock
            // [Empty/Spacer]     ₹ 119,640.00 (Estimated Value)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Row 1: Unit Cost & Min Stock
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Unit Cost",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = Color(0xFF94A3B8)
                        )
                        Text(
                            text = "$currency${"%,.2f".format(item.unitCost)}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = DarkSlate
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Min. Stock",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = Color(0xFF94A3B8)
                        )
                        Text(
                            text = displayMinStock,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = DarkSlate
                        )
                    }
                }

                // Row 2: Value on the right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = "$currency${"%,.2f".format(item.estimatedProductionValue)}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyStockState(query: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Inventory2,
                contentDescription = null,
                tint = Color(0xFF94A3B8),
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = if (query.isNotBlank()) "No stock items found for \"$query\"" else "No stock items in this category",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF64748B)
            )
        }
    }
}

// =========================================================================
// ADD RAW MATERIAL SCREEN (Matches Reference Image 2)
// =========================================================================

@Composable
private fun AddRawMaterialView(
    currency: String,
    onBack: () -> Unit,
    onSave: (RawMaterialItem) -> Unit
) {
    var rawMaterialName by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("") }
    var categoryExpanded by remember { mutableStateOf(false) }
    var selectedUnit by remember { mutableStateOf("") }
    var unitExpanded by remember { mutableStateOf(false) }
    var currentStockText by remember { mutableStateOf("") }
    var minStockText by remember { mutableStateOf("") }
    var unitCostText by remember { mutableStateOf("") }
    var selectedSupplier by remember { mutableStateOf("") }
    var supplierExpanded by remember { mutableStateOf(false) }
    var notesText by remember { mutableStateOf("") }

    var selectedPhotoEmoji by remember { mutableStateOf<String?>(null) }
    var showPhotoDialog by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf(false) }

    val categories = listOf(
        "Ingredients",
        "Vegetables",
        "Dairy",
        "Spices",
        "Bakery",
        "Beverages",
        "Packaging",
        "Oil & Fats",
        "Other"
    )

    val suppliers = listOf(
        "Metro Cash & Carry",
        "Local Dairy Farm",
        "Spice Bazaar",
        "Wholesale Mart",
        "Direct Farm",
        "Apex Packaging Co.",
        "Other"
    )

    // Optional Photo Picker Dialog
    if (showPhotoDialog) {
        Dialog(onDismissRequest = { showPhotoDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Choose Item Icon / Photo",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate
                    )

                    val sampleIcons = listOf(
                        "🍂" to "Tea / Powder",
                        "🍚" to "Sugar / Salt",
                        "🥛" to "Milk / Dairy",
                        "☕" to "Coffee Beans",
                        "🌾" to "Flour / Grain",
                        "🧈" to "Oil / Butter",
                        "🥔" to "Vegetables",
                        "🌿" to "Herbs / Spices",
                        "📦" to "Packaging",
                        "🧂" to "Seasoning"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        sampleIcons.take(5).forEach { (emoji, _) ->
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selectedPhotoEmoji == emoji) Color(0xFFDBEAFE) else Color(0xFFF1F5F9))
                                    .clickable {
                                        selectedPhotoEmoji = emoji
                                        showPhotoDialog = false
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(emoji, fontSize = 24.sp)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        sampleIcons.drop(5).forEach { (emoji, _) ->
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selectedPhotoEmoji == emoji) Color(0xFFDBEAFE) else Color(0xFFF1F5F9))
                                    .clickable {
                                        selectedPhotoEmoji = emoji
                                        showPhotoDialog = false
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(emoji, fontSize = 24.sp)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        if (selectedPhotoEmoji != null) {
                            TextButton(onClick = {
                                selectedPhotoEmoji = null
                                showPhotoDialog = false
                            }) {
                                Text("Remove", color = Color(0xFFEF4444))
                            }
                        }
                        TextButton(onClick = { showPhotoDialog = false }) {
                            Text("Close", color = Color(0xFF2563EB))
                        }
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .testTag("add_raw_material_screen")
    ) {
        // TOP APP BAR: [<-] Add Raw Material
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("add_raw_material_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color(0xFF1E293B),
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Text(
                text = "Add Raw Material",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color(0xFF1E293B)
            )
        }

        HorizontalDivider(color = Color(0xFFF1F5F9), thickness = 1.dp)

        // FORM SCROLLABLE BODY
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // PHOTO SECTION (Matches Image 2 exactly)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showPhotoDialog = true },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFFEFF6FF))
                        .testTag("raw_material_photo_box"),
                    contentAlignment = Alignment.Center
                ) {
                    if (selectedPhotoEmoji != null) {
                        Text(text = selectedPhotoEmoji!!, fontSize = 36.sp)
                    } else {
                        Icon(
                            imageVector = Icons.Filled.PhotoCamera,
                            contentDescription = "Camera",
                            tint = Color(0xFF2563EB),
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = if (selectedPhotoEmoji != null) "Change Photo" else "Add Photo",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color(0xFF1E293B)
                    )
                    Text(
                        text = "(Optional)",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        color = Color(0xFF94A3B8)
                    )
                }
            }

            // FIELD 1: Raw Material Name *
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Raw Material Name *",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color(0xFF1E293B)
                )

                OutlinedTextField(
                    value = rawMaterialName,
                    onValueChange = {
                        rawMaterialName = it
                        if (it.isNotBlank()) nameError = false
                    },
                    placeholder = {
                        Text("e.g. Tea Powder", color = Color(0xFF94A3B8), fontSize = 14.sp)
                    },
                    isError = nameError,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("raw_material_name_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF2563EB),
                        unfocusedBorderColor = if (nameError) Color(0xFFEF4444) else Color(0xFFE2E8F0),
                        focusedContainerColor = Color(0xFFFAFAFA),
                        unfocusedContainerColor = Color(0xFFFAFAFA)
                    )
                )
                if (nameError) {
                    Text(
                        text = "Name is required",
                        color = Color(0xFFEF4444),
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }

            // FIELD 2: Category *
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Category *",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color(0xFF1E293B)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFFAFAFA))
                        .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(12.dp))
                        .clickable { categoryExpanded = true }
                        .padding(horizontal = 14.dp)
                        .testTag("raw_material_category_select"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedCategory.ifEmpty { "Select Category" },
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                            color = if (selectedCategory.isEmpty()) Color(0xFF94A3B8) else Color(0xFF1E293B)
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = Color(0xFF64748B),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false },
                        modifier = Modifier.background(Color.White)
                    ) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat, color = Color(0xFF1E293B), fontSize = 14.sp) },
                                onClick = {
                                    selectedCategory = cat
                                    categoryExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // ROW 1: Unit * and Current Stock *
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Unit *
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Unit *",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color(0xFF1E293B)
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFFAFAFA))
                            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(12.dp))
                            .clickable { unitExpanded = true }
                            .padding(horizontal = 14.dp)
                            .testTag("raw_material_unit_select"),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val unitChoices = listOf(
                                "g" to "g (Grams)",
                                "kg" to "kg (Kilograms)",
                                "L" to "L (Liters)",
                                "ml" to "ml (Milliliters)",
                                "pcs" to "pcs (Pieces)",
                                "packets" to "packets (Packets)",
                                "boxes" to "boxes (Boxes)",
                                "cans" to "cans (Cans)"
                            )
                            val unitLabel = unitChoices.firstOrNull { it.first == selectedUnit }?.second ?: selectedUnit
                            Text(
                                text = if (unitLabel.isEmpty()) "Select Unit" else unitLabel,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                color = if (selectedUnit.isEmpty()) Color(0xFF94A3B8) else Color(0xFF1E293B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = Color(0xFF64748B),
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = unitExpanded,
                            onDismissRequest = { unitExpanded = false },
                            modifier = Modifier.background(Color.White)
                        ) {
                            val unitChoices = listOf(
                                "g" to "g (Grams)",
                                "kg" to "kg (Kilograms)",
                                "L" to "L (Liters)",
                                "ml" to "ml (Milliliters)",
                                "pcs" to "pcs (Pieces)",
                                "packets" to "packets (Packets)",
                                "boxes" to "boxes (Boxes)",
                                "cans" to "cans (Cans)"
                            )
                            unitChoices.forEach { (unitCode, label) ->
                                DropdownMenuItem(
                                    text = { Text(label, color = Color(0xFF1E293B), fontSize = 14.sp) },
                                    onClick = {
                                        selectedUnit = unitCode
                                        unitExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Current Stock *
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Current Stock *",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color(0xFF1E293B)
                    )

                    OutlinedTextField(
                        value = currentStockText,
                        onValueChange = { currentStockText = it },
                        placeholder = {
                            Text("0", color = Color(0xFF94A3B8), fontSize = 14.sp)
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("raw_material_current_stock_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF2563EB),
                            unfocusedBorderColor = Color(0xFFE2E8F0),
                            focusedContainerColor = Color(0xFFFAFAFA),
                            unfocusedContainerColor = Color(0xFFFAFAFA)
                        )
                    )
                }
            }

            // ROW 2: Unit Cost ($currency) and Minimum Stock Level
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Unit Cost ($currency)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Unit Cost ($currency)",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color(0xFF1E293B)
                    )

                    OutlinedTextField(
                        value = unitCostText,
                        onValueChange = { unitCostText = it },
                        placeholder = {
                            Text("0.00", color = Color(0xFF94A3B8), fontSize = 14.sp)
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("raw_material_unit_cost_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF2563EB),
                            unfocusedBorderColor = Color(0xFFE2E8F0),
                            focusedContainerColor = Color(0xFFFAFAFA),
                            unfocusedContainerColor = Color(0xFFFAFAFA)
                        )
                    )
                }

                // Minimum Stock Level
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Minimum Stock Level",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color(0xFF1E293B)
                    )

                    OutlinedTextField(
                        value = minStockText,
                        onValueChange = { minStockText = it },
                        placeholder = {
                            Text("0", color = Color(0xFF94A3B8), fontSize = 14.sp)
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("raw_material_min_stock_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF2563EB),
                            unfocusedBorderColor = Color(0xFFE2E8F0),
                            focusedContainerColor = Color(0xFFFAFAFA),
                            unfocusedContainerColor = Color(0xFFFAFAFA)
                        )
                    )
                }
            }

            // FIELD 6: Supplier (Optional)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Supplier (Optional)",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color(0xFF1E293B)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFFAFAFA))
                        .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(12.dp))
                        .clickable { supplierExpanded = true }
                        .padding(horizontal = 14.dp)
                        .testTag("raw_material_supplier_select"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedSupplier.ifEmpty { "Select Supplier" },
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                            color = if (selectedSupplier.isEmpty()) Color(0xFF94A3B8) else Color(0xFF1E293B)
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = Color(0xFF64748B),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = supplierExpanded,
                        onDismissRequest = { supplierExpanded = false },
                        modifier = Modifier.background(Color.White)
                    ) {
                        suppliers.forEach { sup ->
                            DropdownMenuItem(
                                text = { Text(sup, color = Color(0xFF1E293B), fontSize = 14.sp) },
                                onClick = {
                                    selectedSupplier = sup
                                    supplierExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // FIELD 7: Notes (Optional)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Notes (Optional)",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color(0xFF1E293B)
                )

                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    placeholder = {
                        Text("e.g. Brand, Quality, Expiry details...", color = Color(0xFF94A3B8), fontSize = 14.sp)
                    },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("raw_material_notes_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF2563EB),
                        unfocusedBorderColor = Color(0xFFE2E8F0),
                        focusedContainerColor = Color(0xFFFAFAFA),
                        unfocusedContainerColor = Color(0xFFFAFAFA)
                    )
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // BOTTOM ACTION BUTTON: Save Raw Material (Matches Image 2)
            Button(
                onClick = {
                    if (rawMaterialName.isBlank()) {
                        nameError = true
                        return@Button
                    }
                    val curStock = currentStockText.toDoubleOrNull() ?: 0.0
                    val minStockVal = minStockText.toDoubleOrNull() ?: 0.0
                    val costVal = unitCostText.toDoubleOrNull() ?: 0.0
                    val unitVal = selectedUnit.ifBlank { "g" }
                    val catVal = selectedCategory.ifBlank { "Ingredients" }

                    val iconType = when {
                        rawMaterialName.contains("tea", ignoreCase = true) || rawMaterialName.contains("coffee", ignoreCase = true) -> "powder"
                        rawMaterialName.contains("sugar", ignoreCase = true) || rawMaterialName.contains("salt", ignoreCase = true) -> "sugar"
                        rawMaterialName.contains("milk", ignoreCase = true) || rawMaterialName.contains("oil", ignoreCase = true) -> "bottle"
                        rawMaterialName.contains("spice", ignoreCase = true) || rawMaterialName.contains("leaf", ignoreCase = true) -> "leaf"
                        else -> "powder"
                    }

                    val colorHex = when (catVal) {
                        "Vegetables" -> "#16A34A"
                        "Dairy" -> "#0284C7"
                        "Spices" -> "#B45309"
                        "Bakery" -> "#D97706"
                        "Beverages" -> "#7C3AED"
                        else -> "#92400E"
                    }

                    val estimatedProd = if (unitVal == "g" || unitVal == "ml") {
                        costVal * (curStock / 1000.0) * 1.5
                    } else {
                        costVal * curStock * 1.5
                    }

                    val newItem = RawMaterialItem(
                        id = "RM-${System.currentTimeMillis().toString().takeLast(4)}",
                        name = rawMaterialName.trim(),
                        category = catVal,
                        unitCost = costVal,
                        minStock = minStockVal,
                        currentStock = curStock,
                        unit = unitVal,
                        estimatedProductionValue = if (estimatedProd > 0) estimatedProd else (costVal * curStock),
                        colorHex = colorHex,
                        iconType = iconType,
                        supplier = selectedSupplier,
                        notes = notesText,
                        emoji = selectedPhotoEmoji
                    )
                    onSave(newItem)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_raw_material_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF2563EB),
                    contentColor = Color.White
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
            ) {
                Text(
                    text = "Save Raw Material",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

// =========================================================================
// REUSABLE STAT CARDS & COMPONENTS
// =========================================================================

@Composable
private fun OverviewStatCard(
    value: String,
    label: String,
    trend: String? = null,
    isPositiveTrend: Boolean = true,
    modifier: Modifier = Modifier,
    testTag: String = "",
    onClick: () -> Unit = {}
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardBgWhite),
        border = BorderStroke(1.dp, SubtleCardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp
                ),
                color = DarkSlate,
                maxLines = 1
            )

            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MutedSlate,
                maxLines = 1
            )

            if (!trend.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Icon(
                        imageVector = if (isPositiveTrend) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                        contentDescription = null,
                        tint = if (isPositiveTrend) TrendGreen else Color(0xFFDC2626),
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = trend,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (isPositiveTrend) TrendGreen else Color(0xFFDC2626)
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(15.dp))
            }
        }
    }
}

@Composable
private fun MiniStatDetailCard(
    value: String,
    label: String,
    trend: String?,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardBgWhite),
        border = BorderStroke(1.dp, SubtleCardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = DarkSlate,
                maxLines = 1
            )

            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Normal
                ),
                color = MutedSlate,
                maxLines = 1
            )

            if (!trend.isNullOrBlank()) {
                Text(
                    text = trend,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = TrendGreen
                )
            }
        }
    }
}

@Composable
private fun SummaryDataRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Normal
            ),
            color = MutedSlate
        )

        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            ),
            color = DarkSlate
        )
    }
}

@Composable
private fun ChartLegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium
            ),
            color = MutedSlate
        )
    }
}

@Composable
private fun ReportActionButtonsRow(
    onExport: () -> Unit,
    onShare: () -> Unit,
    onImage: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onExport,
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .testTag("report_action_export"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ActionButtonBlue)
        ) {
            Text(
                text = "Export",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
        }

        Button(
            onClick = onShare,
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .testTag("report_action_share"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ActionButtonBlue)
        ) {
            Text(
                text = "Share",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
        }

        Button(
            onClick = onImage,
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .testTag("report_action_image"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ActionButtonBlue)
        ) {
            Text(
                text = "Image",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
        }
    }
}

// =========================================================================
// CANVAS MULTI-CURVE / BAR TREND CHART (MATCHING IMAGE 1 EXACTLY)
// =========================================================================
@Composable
fun InteractiveMultiLineTrendChart(
    modifier: Modifier = Modifier,
    isAreaMode: Boolean = false,
    selectedMetric: String = "Revenue"
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val paddingLeft = 38.dp.toPx()
        val paddingBottom = 26.dp.toPx()
        val paddingTop = 14.dp.toPx()
        val paddingRight = 14.dp.toPx()

        val plotWidth = width - paddingLeft - paddingRight
        val plotHeight = height - paddingTop - paddingBottom

        // Y-Axis grid lines & labels: 125K, 100K, 75K, 50K, 25K, 0
        val ySteps = listOf(1.0f, 0.8f, 0.6f, 0.4f, 0.2f, 0.0f)
        val yLabels = listOf("125K", "100K", "75K", "50K", "25K", "0")

        val textPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.parseColor("#94A3B8")
            textSize = 10.dp.toPx()
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.RIGHT
        }

        val xLabelPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.parseColor("#94A3B8")
            textSize = 9.5f.dp.toPx()
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
        }

        ySteps.forEachIndexed { i, step ->
            val y = paddingTop + plotHeight * (1f - step)
            // Grid line
            drawLine(
                color = SubtleCardBorder,
                start = Offset(paddingLeft, y),
                end = Offset(width - paddingRight, y),
                strokeWidth = 1.dp.toPx()
            )
            // Draw Y-Axis Label
            drawContext.canvas.nativeCanvas.drawText(
                yLabels[i],
                paddingLeft - 6.dp.toPx(),
                y + 3.5.dp.toPx(),
                textPaint
            )
        }

        // 8 Date Markers: 14 Aug, 16 Aug, 18 Aug, 20 Aug, 22 Aug, 24 Aug, 26 Aug, 28 Aug
        val xLabels = listOf("14 Aug", "16 Aug", "18 Aug", "20 Aug", "22 Aug", "24 Aug", "26 Aug", "28 Aug")
        val xPointsCount = xLabels.size
        val xCoords = (0 until xPointsCount).map { idx ->
            paddingLeft + (idx.toFloat() / (xPointsCount - 1)) * plotWidth
        }

        // Draw X-Axis Labels
        xCoords.forEachIndexed { idx, x ->
            drawContext.canvas.nativeCanvas.drawText(
                xLabels[idx],
                x,
                height - 6.dp.toPx(),
                xLabelPaint
            )
        }

        // Data curves matching reference image 1:
        // Max value is 125K (normalized from 0 to 1.0)
        // Series 1: Current Period (Blue, ~ 8K, 68K, 51K, 89K, 82K, 111K, 99K, 127K -> norm: 0.06, 0.54, 0.41, 0.71, 0.65, 0.89, 0.79, 1.0)
        val currentNorm = listOf(0.08f, 0.55f, 0.42f, 0.72f, 0.66f, 0.89f, 0.80f, 0.98f)
        val currentPoints = xCoords.zip(currentNorm) { x, norm ->
            Offset(x, paddingTop + plotHeight * (1f - norm.coerceIn(0f, 1f)))
        }

        // Series 2: Previous Period (Dashed Slate, ~ 15K, 50K, 60K, 38K, 42K, 55K, 70K, 80K)
        val prevNorm = listOf(0.14f, 0.42f, 0.49f, 0.28f, 0.35f, 0.45f, 0.58f, 0.65f)
        val prevPoints = xCoords.zip(prevNorm) { x, norm ->
            Offset(x, paddingTop + plotHeight * (1f - norm.coerceIn(0f, 1f)))
        }

        // Series 3: 7-D Moving Avg (Orange, ~ 8K, 46K, 56K, 45K, 62K, 75K, 88K, 101K)
        val maNorm = listOf(0.08f, 0.38f, 0.46f, 0.37f, 0.51f, 0.61f, 0.72f, 0.82f)
        val maPoints = xCoords.zip(maNorm) { x, norm ->
            Offset(x, paddingTop + plotHeight * (1f - norm.coerceIn(0f, 1f)))
        }

        // Optional Area Fill under Current
        if (isAreaMode) {
            val areaPath = Path().apply {
                moveTo(currentPoints.first().x, paddingTop + plotHeight)
                currentPoints.forEachIndexed { idx, pt ->
                    if (idx == 0) lineTo(pt.x, pt.y)
                    else {
                        val prevPt = currentPoints[idx - 1]
                        val cx = (prevPt.x + pt.x) / 2f
                        cubicTo(cx, prevPt.y, cx, pt.y, pt.x, pt.y)
                    }
                }
                lineTo(currentPoints.last().x, paddingTop + plotHeight)
                close()
            }
            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(LineCurrentBlue.copy(alpha = 0.22f), Color.Transparent),
                    startY = paddingTop,
                    endY = paddingTop + plotHeight
                ),
                style = Fill
            )
        }

        // 1. Draw Previous Series (Dashed Line with Dots)
        val prevPath = Path().apply {
            moveTo(prevPoints.first().x, prevPoints.first().y)
            for (i in 1 until prevPoints.size) {
                val p0 = prevPoints[i - 1]
                val p1 = prevPoints[i]
                val cx = (p0.x + p1.x) / 2f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }
        drawPath(
            path = prevPath,
            color = LinePreviousSlate,
            style = Stroke(
                width = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f),
                cap = StrokeCap.Round
            )
        )
        prevPoints.forEach { pt ->
            drawCircle(color = Color.White, radius = 3.5.dp.toPx(), center = pt)
            drawCircle(color = LinePreviousSlate, radius = 2.5.dp.toPx(), center = pt)
        }

        // 2. Draw 7-D MA Series (Orange Line with Dots)
        val maPath = Path().apply {
            moveTo(maPoints.first().x, maPoints.first().y)
            for (i in 1 until maPoints.size) {
                val p0 = maPoints[i - 1]
                val p1 = maPoints[i]
                val cx = (p0.x + p1.x) / 2f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }
        drawPath(
            path = maPath,
            color = LineOrange,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        maPoints.forEach { pt ->
            drawCircle(color = Color.White, radius = 4.dp.toPx(), center = pt)
            drawCircle(color = LineOrange, radius = 3.dp.toPx(), center = pt)
        }

        // 3. Draw Current Series (Blue Line & High-Contrast Active Filled Dots)
        val currentPath = Path().apply {
            moveTo(currentPoints.first().x, currentPoints.first().y)
            for (i in 1 until currentPoints.size) {
                val p0 = currentPoints[i - 1]
                val p1 = currentPoints[i]
                val cx = (p0.x + p1.x) / 2f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }
        drawPath(
            path = currentPath,
            color = LineCurrentBlue,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        currentPoints.forEach { pt ->
            drawCircle(color = Color.White, radius = 5.dp.toPx(), center = pt)
            drawCircle(color = LineCurrentBlue, radius = 3.5.dp.toPx(), center = pt)
        }
    }
}

// =========================================================================
// PAYMENT BREAKDOWN COMPONENT (MATCHING IMAGE 2 EXACTLY)
// =========================================================================
@Composable
fun PaymentBreakdownCard(
    currency: String,
    sales: List<com.example.data.model.SaleWithItems> = emptyList(),
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    val activeSales = remember(sales) { sales.filter { it.sale.status != "REFUNDED" } }
    val cashAmount = remember(activeSales) {
        activeSales.filter { it.sale.paymentMethod.equals("CASH", ignoreCase = true) }.sumOf { it.sale.totalAmount }
    }
    val upiAmount = remember(activeSales) {
        activeSales.filter { it.sale.paymentMethod.contains("UPI", ignoreCase = true) || it.sale.paymentMethod.contains("QR", ignoreCase = true) }.sumOf { it.sale.totalAmount }
    }
    val cardAmount = remember(activeSales) {
        activeSales.filter { it.sale.paymentMethod.equals("CARD", ignoreCase = true) }.sumOf { it.sale.totalAmount }
    }
    val creditAmount = remember(activeSales) {
        activeSales.filter { com.example.data.model.CustomerLedgerEngine.isCreditSale(it.sale) }.sumOf { it.sale.totalAmount }
    }
    val totalAmount = cashAmount + upiAmount + cardAmount + creditAmount

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .testTag("payment_breakdown_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardBgWhite),
        border = BorderStroke(1.dp, SubtleCardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header: "Payment Breakdown"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Payment Breakdown",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkSlate
                )

                Icon(
                    imageVector = Icons.Outlined.AccountBalanceWallet,
                    contentDescription = null,
                    tint = PrimaryIndigo,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Donut Chart & Legend Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Donut Ring Canvas on Left
                Box(
                    modifier = Modifier
                        .size(130.dp)
                        .testTag("payment_donut_chart"),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 22.dp.toPx()
                        val arcPadding = strokeWidth / 2f
                        val arcSize = androidx.compose.ui.geometry.Size(
                            size.width - strokeWidth,
                            size.height - strokeWidth
                        )
                        val topLeft = Offset(arcPadding, arcPadding)

                        if (totalAmount <= 0.001) {
                            drawArc(
                                color = Color(0xFFE2E8F0),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth)
                            )
                        } else {
                            data class Slice(val color: Color, val amount: Double)
                            val slices = listOf(
                                Slice(PaymentCashGreen, cashAmount),
                                Slice(PaymentUpiAmber, upiAmount),
                                Slice(PaymentCardBlue, cardAmount),
                                Slice(PaymentCreditRed, creditAmount)
                            ).filter { it.amount > 0.001 }

                            val gap = if (slices.size > 1) 4f else 0f
                            val totalDegrees = 360f - (gap * slices.size)
                            var currentStartAngle = -90f + gap / 2f

                            slices.forEach { slice ->
                                val sweep = ((slice.amount / totalAmount) * totalDegrees).toFloat().coerceAtLeast(1f)
                                drawArc(
                                    color = slice.color,
                                    startAngle = currentStartAngle,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )
                                currentStartAngle += sweep + gap
                            }
                        }
                    }

                    // Center text/icon
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Total",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MutedSlate
                        )
                        Text(
                            text = if (totalAmount > 0) "$currency${"%,.0f".format(totalAmount)}" else "100%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = if (totalAmount > 999999) 10.5.sp else 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = DarkSlate,
                            maxLines = 1
                        )
                    }
                }

                // Legend on Right
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PaymentBreakdownLegendItem(
                        color = PaymentCashGreen,
                        label = "Cash",
                        amount = "$currency ${"%,.0f".format(cashAmount)}"
                    )
                    PaymentBreakdownLegendItem(
                        color = PaymentUpiAmber,
                        label = "Upi",
                        amount = "$currency ${"%,.0f".format(upiAmount)}"
                    )
                    PaymentBreakdownLegendItem(
                        color = PaymentCardBlue,
                        label = "Card",
                        amount = "$currency ${"%,.0f".format(cardAmount)}"
                    )
                    PaymentBreakdownLegendItem(
                        color = PaymentCreditRed,
                        label = "Credit",
                        amount = "$currency ${"%,.0f".format(creditAmount)}"
                    )
                }
            }
        }
    }
}

@Composable
private fun PaymentBreakdownLegendItem(
    color: Color,
    label: String,
    amount: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MutedSlate
            )
            Text(
                text = amount,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = DarkSlate
            )
        }
    }
}


// =========================================================================
// STATE HANDLING: LOADING SKELETON, EMPTY, AND ERROR (IMAGE 1)
// =========================================================================

@Composable
fun ReportLoadingSkeletonState() {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmerAlpha"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Skeleton Stat Cards Row 1
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(84.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.LightGray.copy(alpha = alpha))
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(84.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.LightGray.copy(alpha = alpha))
            )
        }

        // Skeleton Stat Cards Row 2
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(84.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.LightGray.copy(alpha = alpha))
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(84.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.LightGray.copy(alpha = alpha))
            )
        }

        // Skeleton Chart Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.LightGray.copy(alpha = alpha))
        )
    }
}

@Composable
fun ReportEmptyState(onClearFilters: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp)
            .testTag("report_empty_state"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardBgWhite),
        border = BorderStroke(1.dp, SubtleCardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 40.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Illustrated Circular Empty Icon Box
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF1F5F9)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.BarChart,
                    contentDescription = null,
                    tint = Color(0xFF94A3B8),
                    modifier = Modifier.size(40.dp)
                )
            }

            Text(
                text = "No data found",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = DarkSlate
            )

            Text(
                text = "Try adjusting your filters",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                color = MutedSlate,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = onClearFilters,
                colors = ButtonDefaults.buttonColors(containerColor = ActionButtonBlue),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.width(160.dp).height(44.dp)
            ) {
                Text(
                    text = "Clear Filters",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun ReportErrorState(onRetry: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp)
            .testTag("report_error_state"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardBgWhite),
        border = BorderStroke(1.dp, SubtleCardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 40.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Triangle Soft Warning Badge
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFFFEE2E2)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = Color(0xFFEF4444),
                    modifier = Modifier.size(44.dp)
                )
            }

            Text(
                text = "Failed to load data",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = DarkSlate
            )

            Text(
                text = "Please check your connection",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                color = MutedSlate,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = ActionButtonBlue),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.width(160.dp).height(44.dp)
            ) {
                Text(
                    text = "Retry",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }
    }
}

// =========================================================================
// FILTERS MODAL DIALOG (SCREEN 5 IN IMAGE 2)
// =========================================================================

@Composable
fun FiltersModalDialog(
    currentDateRange: String,
    store: String,
    category: String,
    product: String,
    customer: String,
    paymentMethod: String,
    onDismiss: () -> Unit,
    onReset: () -> Unit,
    onApply: (String, String, String, String, String, String) -> Unit
) {
    var selectedDateRange by remember { mutableStateOf(currentDateRange) }
    var selectedStore by remember { mutableStateOf(store) }
    var selectedCategory by remember { mutableStateOf(category) }
    var selectedProduct by remember { mutableStateOf(product) }
    var selectedCustomer by remember { mutableStateOf(customer) }
    var selectedPaymentMethod by remember { mutableStateOf(paymentMethod) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .testTag("filters_modal_dialog"),
            color = CardBgWhite
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header: "Filters" & "✕" Close Icon
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Filters",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate
                    )

                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = DarkSlate
                        )
                    }
                }

                // Field 1: Date Range
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Date Range",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CanvasBg)
                            .border(1.dp, SubtleCardBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedDateRange,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = DarkSlate
                        )
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = null,
                            tint = MutedSlate,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Dropdown 1: Store / Location
                FilterDropdownSelector(
                    label = "Store / Location",
                    currentValue = selectedStore,
                    options = listOf("All Stores", "Shop No. 4, Market Complex", "Main Station Outlet"),
                    onSelected = { selectedStore = it }
                )

                // Dropdown 2: Category
                FilterDropdownSelector(
                    label = "Category",
                    currentValue = selectedCategory,
                    options = listOf("All Categories", "Dairy & Milk", "Bakery & Breads", "Snacks & Munchies", "Beverages", "Staples"),
                    onSelected = { selectedCategory = it }
                )

                // Dropdown 3: Product
                FilterDropdownSelector(
                    label = "Product",
                    currentValue = selectedProduct,
                    options = listOf("All Products", "Amul Milk 1L", "Britannia Bread", "Maggi Noodles", "Coca Cola 750ml"),
                    onSelected = { selectedProduct = it }
                )

                // Dropdown 4: Customer
                FilterDropdownSelector(
                    label = "Customer",
                    currentValue = selectedCustomer,
                    options = listOf("All Customers", "Walk-in Retail", "Priya Patel", "Amit Verma", "Rahul Sharma"),
                    onSelected = { selectedCustomer = it }
                )

                // Dropdown 5: Payment Method
                FilterDropdownSelector(
                    label = "Payment Method",
                    currentValue = selectedPaymentMethod,
                    options = listOf("All Methods", "UPI / QR Code", "Cash", "Credit / Debit Card"),
                    onSelected = { selectedPaymentMethod = it }
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Bottom Buttons: [Reset] [Apply Filters]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onReset,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("filter_reset_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SubtleCardBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DarkSlate)
                    ) {
                        Text("Reset", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            onApply(
                                selectedDateRange,
                                selectedStore,
                                selectedCategory,
                                selectedProduct,
                                selectedCustomer,
                                selectedPaymentMethod
                            )
                        },
                        modifier = Modifier
                            .weight(1.3f)
                            .height(46.dp)
                            .testTag("filter_apply_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ActionButtonBlue)
                    ) {
                        Text("Apply Filters", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterDropdownSelector(
    label: String,
    currentValue: String,
    options: List<String>,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = DarkSlate
        )

        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CanvasBg)
                    .border(1.dp, SubtleCardBorder, RoundedCornerShape(12.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = currentValue,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = DarkSlate
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = MutedSlate,
                    modifier = Modifier.size(20.dp)
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(CardBgWhite)
            ) {
                options.forEach { opt ->
                    DropdownMenuItem(
                        text = { Text(opt, color = DarkSlate) },
                        onClick = {
                            onSelected(opt)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}
