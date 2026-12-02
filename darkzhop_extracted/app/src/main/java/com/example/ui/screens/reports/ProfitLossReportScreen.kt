package com.example.ui.screens.reports

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.export.ProfitLossExporter
import com.example.data.model.BillProfitItem
import com.example.data.model.CategoryProfitItem
import com.example.data.model.ItcEligibilityCategory
import com.example.data.model.ProductProfitItem
import com.example.data.model.ProfitLossAnalysisTab
import com.example.data.model.ProfitLossReportData
import com.example.data.model.ProfitLossSortOption
import com.example.data.model.ProfitLossTimeframe
import com.example.data.model.PurchaseEntity
import com.example.data.model.SaleWithItems
import com.example.data.repository.ProfitLossEngine
import com.example.data.util.CurrencyFormatter
import com.example.ui.viewmodel.PosViewModel
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

// =========================================================================
// Native App Color System (Matches existing POS reports & theme)
// =========================================================================
private val PageBg = Color(0xFFF8FAFC)
private val CardBg = Color(0xFFFFFFFF)
private val PrimaryIndigo = Color(0xFF4F46E5)
private val IndigoLightBg = Color(0xFFEEF2FF)
private val DarkSlate = Color(0xFF0F172A)
private val MutedSlate = Color(0xFF64748B)
private val SubtleBorder = Color(0xFFE2E8F0)
private val SuccessGreen = Color(0xFF16A34A)
private val SuccessGreenLight = Color(0xFFDCFCE7)
private val DangerRed = Color(0xFFDC2626)
private val DangerRedLight = Color(0xFFFEE2E2)
private val WarningAmber = Color(0xFFD97706)
private val WarningAmberLight = Color(0xFFFEF3C7)

/**
 * Internal view navigation within Profit & Loss report
 */
enum class ProfitLossSubView {
    MAIN,
    BUSINESS_EXPENSES
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfitLossReportScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val salesWithItems by viewModel.sales.collectAsStateWithLifecycle()
    val purchases by viewModel.purchases.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val selectedSaleDetail by viewModel.selectedSaleDetail.collectAsStateWithLifecycle()

    val currency = settings.currencySymbol.ifBlank { "₹" }

    // Internal subpage navigation (Main P&L vs Business Expenses detail page)
    var currentSubView by remember { mutableStateOf(ProfitLossSubView.MAIN) }

    // Handle back button: if on Business Expenses subpage, return to Main P&L; otherwise return to Reports
    BackHandler {
        if (currentSubView == ProfitLossSubView.BUSINESS_EXPENSES) {
            currentSubView = ProfitLossSubView.MAIN
        } else {
            onBack()
        }
    }

    // Timeframe and date state (Preserved across child navigation)
    var selectedTimeframe by remember { mutableStateOf(ProfitLossTimeframe.TODAY) }
    val now = remember { System.currentTimeMillis() }

    var customStartMillis by remember {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        mutableStateOf(cal.timeInMillis)
    }

    var customEndMillis by remember {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        mutableStateOf(cal.timeInMillis)
    }

    // Modal dialogs and drill-downs
    var showCustomDateDialog by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showProfitBreakdownExpanded by remember { mutableStateOf(false) }
    var showMissingCostDialog by remember { mutableStateOf(false) }

    // Analysis drill-down tabs & sorting (Preserved across child navigation)
    var selectedAnalysisTab by remember { mutableStateOf(ProfitLossAnalysisTab.PRODUCTS) }
    var searchQuery by remember { mutableStateOf("") }
    var currentSort by remember { mutableStateOf(ProfitLossSortOption.PROFIT_HIGH) }
    var showSortSheet by remember { mutableStateOf(false) }

    // Drilldown selection
    var selectedProductDetail by remember { mutableStateOf<ProductProfitItem?>(null) }
    var selectedCategoryDrilldown by remember { mutableStateOf<CategoryProfitItem?>(null) }

    // Compute period bounds
    val (currentBounds, prevBounds) = remember(selectedTimeframe, customStartMillis, customEndMillis) {
        ProfitLossEngine.computeTimeframeBounds(
            timeframe = selectedTimeframe,
            customStart = customStartMillis,
            customEnd = customEndMillis,
            now = now
        )
    }

    // Primary report data calculation
    val reportData = remember(
        salesWithItems,
        purchases,
        products,
        selectedTimeframe,
        currentBounds,
        prevBounds,
        currency
    ) {
        ProfitLossEngine.calculateProfitLossReport(
            salesWithItems = salesWithItems,
            purchases = purchases,
            products = products,
            timeframe = selectedTimeframe,
            startTime = currentBounds.first,
            endTime = currentBounds.second,
            prevStartTime = prevBounds.first,
            prevEndTime = prevBounds.second,
            currencySymbol = currency
        )
    }

    // Filter operating expense records for the selected period (Same data used for P&L Net Profit)
    val operatingExpensesList = remember(purchases, currentBounds) {
        purchases.filter {
            it.status != "CANCELLED" &&
                    it.status != "DRAFT" &&
                    it.invoiceDate in currentBounds.first..currentBounds.second &&
                    ProfitLossEngine.isOperatingExpense(it)
        }
    }

    if (currentSubView == ProfitLossSubView.BUSINESS_EXPENSES) {
        // Dedicated Business Expenses child subpage (No modal/popup)
        ProfitLossBusinessExpensesPage(
            onBack = { currentSubView = ProfitLossSubView.MAIN },
            dateRangeLabel = reportData.formattedDateRange,
            totalExpenses = reportData.summary.totalExpenses,
            operatingExpenses = operatingExpensesList,
            currencySymbol = currency,
            modifier = modifier
        )
    } else {
        // Main Profit & Loss report screen
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(PageBg)
                .testTag("profit_loss_report_screen")
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // =================================================================
                // 1. HEADER
                // =================================================================
                item {
                    ProfitLossHeader(
                        onBack = onBack,
                        onExportClick = { showExportSheet = true }
                    )
                }

                // =================================================================
                // 2. PERIOD SELECTOR (Today | 7 Days | 30 Days | Custom)
                // =================================================================
                item {
                    ProfitLossPeriodSelector(
                        selectedTimeframe = selectedTimeframe,
                        onTimeframeSelected = { selectedTimeframe = it },
                        formattedDateRange = reportData.formattedDateRange,
                        onOpenCalendarPicker = { showCustomDateDialog = true }
                    )
                }

                // =================================================================
                // 3. TOP FINANCIAL SUMMARY (2x2 KPI GRID)
                // =================================================================
                item {
                    FinancialSummaryKpiGrid(
                        summary = reportData.summary,
                        currencySymbol = currency
                    )
                }

                // =================================================================
                // 4. SMALL SECONDARY SUMMARY (Expenses • Margin)
                // =================================================================
                item {
                    SecondarySummaryRow(
                        totalExpenses = reportData.summary.totalExpenses,
                        netMarginPct = reportData.summary.netMarginPct,
                        currencySymbol = currency
                    )
                }

                // =================================================================
                // 5. COST DATA HEALTH WARNING (Only if products missing cost)
                // =================================================================
                if (reportData.summary.isProfitEstimated) {
                    item {
                        CostDataHealthWarningCard(
                            missingCount = reportData.summary.missingCostProductCount,
                            onClick = { showMissingCostDialog = true }
                        )
                    }
                }

                // =================================================================
                // 6. PROFIT BREAKDOWN EXPANDABLE CARD
                // =================================================================
                item {
                    ProfitBreakdownExpandableCard(
                        summary = reportData.summary,
                        isExpanded = showProfitBreakdownExpanded,
                        onToggleExpand = { showProfitBreakdownExpanded = !showProfitBreakdownExpanded },
                        currencySymbol = currency
                    )
                }

                // =================================================================
                // 7. BUSINESS EXPENSES ENTRY CARD (Navigates to child subpage)
                // =================================================================
                item {
                    ExpenseQuickEntryCard(
                        totalExpenses = reportData.summary.totalExpenses,
                        expenseCount = operatingExpensesList.size,
                        currencySymbol = currency,
                        onClick = { currentSubView = ProfitLossSubView.BUSINESS_EXPENSES }
                    )
                }

                // =================================================================
                // 8. DETAILED ANALYSIS (Products | Categories | Bills)
                // =================================================================
                item {
                    DetailedAnalysisSection(
                        selectedTab = selectedAnalysisTab,
                        onTabSelected = { tab ->
                            selectedAnalysisTab = tab
                            searchQuery = ""
                            if (tab == ProfitLossAnalysisTab.BILLS && (currentSort == ProfitLossSortOption.MARGIN_HIGH || currentSort == ProfitLossSortOption.QUANTITY_HIGH)) {
                                currentSort = ProfitLossSortOption.PROFIT_HIGH
                            }
                        },
                        searchQuery = searchQuery,
                        onSearchQueryChanged = { searchQuery = it },
                        currentSort = currentSort,
                        onOpenSortPicker = { showSortSheet = true },
                        reportData = reportData,
                        currencySymbol = currency,
                        onProductClick = { selectedProductDetail = it },
                        onCategoryClick = { selectedCategoryDrilldown = it },
                        onBillClick = { bill ->
                            viewModel.selectSaleDetail(bill.originalSaleWithItems)
                        }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }

            // =====================================================================
            // MODALS & DRILL-DOWN SHEETS (Export, Date Picker, Missing Cost)
            // =====================================================================

            // 1. Modern Date Range Calendar Picker Modal
            if (showCustomDateDialog) {
                ModernDateRangePickerModal(
                    initialStartMillis = customStartMillis,
                    initialEndMillis = customEndMillis,
                    onDismiss = { showCustomDateDialog = false },
                    onApply = { start, end ->
                        customStartMillis = start
                        customEndMillis = end
                        selectedTimeframe = ProfitLossTimeframe.CUSTOM
                        showCustomDateDialog = false
                    }
                )
            }

            // 2. Export Bottom Sheet
            if (showExportSheet) {
                ProfitLossExportModal(
                    reportData = reportData,
                    onDismiss = { showExportSheet = false }
                )
            }

            // 3. Missing Cost Products Dialog
            if (showMissingCostDialog) {
                MissingCostProductsDialog(
                    missingProductNames = reportData.summary.missingCostProductNames,
                    onDismiss = { showMissingCostDialog = false }
                )
            }

            // 4. Product Profit Drill-Down Sheet
            if (selectedProductDetail != null) {
                ProductProfitDetailModal(
                    item = selectedProductDetail!!,
                    currencySymbol = currency,
                    allSales = salesWithItems,
                    onDismiss = { selectedProductDetail = null },
                    onBillClick = { saleItem ->
                        viewModel.selectSaleDetail(saleItem)
                    }
                )
            }

            // 5. Category Drill-Down Sheet
            if (selectedCategoryDrilldown != null) {
                CategoryProfitDetailModal(
                    item = selectedCategoryDrilldown!!,
                    currencySymbol = currency,
                    allProducts = reportData.products,
                    onDismiss = { selectedCategoryDrilldown = null },
                    onProductClick = { prod ->
                        selectedCategoryDrilldown = null
                        selectedProductDetail = prod
                    }
                )
            }

            // 6. Sort Options Bottom Sheet (Clean, Light M3 Bottom Sheet replacing dark floating popup)
            if (showSortSheet) {
                ProfitLossSortBottomSheet(
                    selectedTab = selectedAnalysisTab,
                    currentSort = currentSort,
                    onSortSelected = { sort ->
                        currentSort = sort
                    },
                    onDismiss = { showSortSheet = false }
                )
            }
        }
    }
}

// =============================================================================
// BUSINESS EXPENSES DEDICATED CHILD PAGE (Replaces Modal/Popup)
// =============================================================================
@Composable
private fun ProfitLossBusinessExpensesPage(
    onBack: () -> Unit,
    dateRangeLabel: String,
    totalExpenses: Double,
    operatingExpenses: List<PurchaseEntity>,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    var expandedPurchaseId by remember { mutableStateOf<Long?>(null) }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PageBg)
            .testTag("profit_loss_business_expenses_subpage")
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Profit & Loss",
                            tint = DarkSlate
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Column {
                        Text(
                            text = "Business Expenses",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = DarkSlate
                        )
                        Text(
                            text = dateRangeLabel,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = MutedSlate
                        )
                    }
                }
            }

            // Top Compact Summary Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(0.5.dp, RoundedCornerShape(16.dp))
                        .testTag("business_expenses_summary_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CardBg),
                    border = BorderStroke(1.dp, SubtleBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Total Business Expenses",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MutedSlate
                        )

                        Text(
                            text = CurrencyFormatter.formatInr(totalExpenses, currencySymbol),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = DarkSlate
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = IndigoLightBg
                            ) {
                                Text(
                                    text = "${operatingExpenses.size} recorded ${if (operatingExpenses.size == 1) "expense" else "expenses"}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = PrimaryIndigo,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }

                            Text(
                                text = "· Operating expenses recognized in P&L",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = MutedSlate
                            )
                        }
                    }
                }
            }

            // Empty State or List
            if (operatingExpenses.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(0.5.dp, RoundedCornerShape(16.dp)),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = CardBg),
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp, horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFF1F5F9),
                                modifier = Modifier.size(52.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.ReceiptLong,
                                        contentDescription = null,
                                        tint = MutedSlate,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }

                            Text(
                                text = "No business expenses recorded\nfor this period",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                textAlign = TextAlign.Center,
                                color = DarkSlate
                            )

                            Text(
                                text = "Operating expenses like utilities, rent, and maintenance are recorded here. Stock purchases flow into Cost of Goods Sold when products are sold.",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                textAlign = TextAlign.Center,
                                color = MutedSlate,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            } else {
                item {
                    Text(
                        text = "Recorded Operating Expenses",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                    )
                }

                items(operatingExpenses, key = { it.id }) { purchase ->
                    val isExpanded = expandedPurchaseId == purchase.id
                    val effectiveExpense = ProfitLossEngine.computeEffectiveOperatingExpense(purchase)

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(0.5.dp, RoundedCornerShape(14.dp))
                            .animateContentSize(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = CardBg),
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    expandedPurchaseId = if (isExpanded) null else purchase.id
                                }
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Row Header
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = purchase.supplierName.ifBlank { "Operating Expense" },
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = DarkSlate
                                    )

                                    val noteText = purchase.notes.ifBlank { "Operating Expense" }
                                    Text(
                                        text = "$noteText · ${dateFormat.format(Date(purchase.invoiceDate))}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                        color = MutedSlate
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = CurrencyFormatter.formatInr(effectiveExpense, currencySymbol),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = DarkSlate
                                    )

                                    Icon(
                                        imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = MutedSlate,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            // Inline Expansion with Invoice & Tax Breakdown
                            AnimatedVisibility(visible = isExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    HorizontalDivider(color = SubtleBorder)

                                    ExpenseDetailLine("Date", dateFormat.format(Date(purchase.invoiceDate)))
                                    ExpenseDetailLine("Bill / Ref #", purchase.purchaseNumber)
                                    ExpenseDetailLine("Supplier", purchase.supplierName)

                                    if (purchase.taxableAmount > 0.0) {
                                        ExpenseDetailLine("Taxable Amount", CurrencyFormatter.formatInr(purchase.taxableAmount, currencySymbol))
                                    }
                                    if (purchase.totalTax > 0.0) {
                                        ExpenseDetailLine("GST Amount", CurrencyFormatter.formatInr(purchase.totalTax, currencySymbol))
                                    }

                                    // ITC Status Line
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "ITC Status",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                            color = MutedSlate
                                        )

                                        val itcCategory = purchase.itcEligibility
                                        val isEligible = itcCategory == ItcEligibilityCategory.ELIGIBLE.name
                                        val isBlocked = itcCategory == ItcEligibilityCategory.BLOCKED.name
                                        val isIneligible = itcCategory == ItcEligibilityCategory.INELIGIBLE.name

                                        val (badgeBg, badgeColor, badgeText) = when {
                                            isEligible -> Triple(SuccessGreenLight, SuccessGreen, "Eligible ITC")
                                            isBlocked -> Triple(WarningAmberLight, WarningAmber, "Blocked ITC")
                                            isIneligible -> Triple(DangerRedLight, DangerRed, "ITC Not Eligible")
                                            else -> Triple(Color(0xFFF1F5F9), MutedSlate, "Requires Review")
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = badgeBg
                                        ) {
                                            Text(
                                                text = badgeText,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = badgeColor,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    HorizontalDivider(color = Color(0xFFF1F5F9))

                                    ExpenseDetailLine(
                                        label = "Recognized P&L Expense",
                                        value = CurrencyFormatter.formatInr(effectiveExpense, currencySymbol),
                                        isBold = true
                                    )
                                    ExpenseDetailLine(
                                        label = "Total Amount",
                                        value = CurrencyFormatter.formatInr(purchase.totalAmount, currencySymbol)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ExpenseDetailLine(
    label: String,
    value: String,
    isBold: Boolean = false,
    valueColor: Color = DarkSlate
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.sp,
                fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal
            ),
            color = if (isBold) DarkSlate else MutedSlate
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.sp,
                fontWeight = if (isBold) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = valueColor
        )
    }
}

// =============================================================================
// 1. HEADER
// =============================================================================
@Composable
private fun ProfitLossHeader(
    onBack: () -> Unit,
    onExportClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = DarkSlate
                )
            }

            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = "Profit & Loss",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkSlate
                )
                Text(
                    text = "Financial performance",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MutedSlate
                )
            }
        }

        IconButton(
            onClick = onExportClick,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(BorderStroke(1.dp, SubtleBorder), RoundedCornerShape(10.dp))
                .testTag("profit_loss_export_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.FileDownload,
                contentDescription = "Export Report",
                tint = PrimaryIndigo,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

// =============================================================================
// 2. PERIOD SELECTOR (Today | 7 Days | 30 Days | Custom)
// =============================================================================
@Composable
private fun ProfitLossPeriodSelector(
    selectedTimeframe: ProfitLossTimeframe,
    onTimeframeSelected: (ProfitLossTimeframe) -> Unit,
    formattedDateRange: String,
    onOpenCalendarPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFF1F5F9),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(3.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf(
                    Pair(ProfitLossTimeframe.TODAY, "Today"),
                    Pair(ProfitLossTimeframe.SEVEN_DAYS, "7 Days"),
                    Pair(ProfitLossTimeframe.THIRTY_DAYS, "30 Days"),
                    Pair(ProfitLossTimeframe.CUSTOM, "Custom")
                ).forEach { (preset, label) ->
                    val isSelected = selectedTimeframe == preset
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (isSelected) PrimaryIndigo else Color.Transparent)
                            .clickable {
                                onTimeframeSelected(preset)
                                if (preset == ProfitLossTimeframe.CUSTOM) {
                                    onOpenCalendarPicker()
                                }
                            }
                            .padding(vertical = 7.dp)
                            .testTag("timeframe_tab_${label.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isSelected) Color.White else MutedSlate
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = CardBg,
            border = BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenCalendarPicker() }
                .testTag("profit_loss_date_range_card")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = null,
                        tint = PrimaryIndigo,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = formattedDateRange,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = DarkSlate
                    )
                }

                Text(
                    text = "Change",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = PrimaryIndigo
                )
            }
        }
    }
}

// =============================================================================
// 3. TOP FINANCIAL SUMMARY (2x2 KPI Grid)
// =============================================================================
@Composable
private fun FinancialSummaryKpiGrid(
    summary: com.example.data.model.ProfitLossSummary,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            KpiCard(
                label = "Revenue",
                amount = summary.netRevenue,
                growthPct = summary.revenueGrowthPct,
                hasGrowth = summary.hasRevenueGrowth,
                currencySymbol = currencySymbol,
                amountColor = DarkSlate,
                modifier = Modifier.weight(1f)
            )

            KpiCard(
                label = "Cost of Goods",
                amount = summary.costOfGoodsSold,
                growthPct = 0.0,
                hasGrowth = false,
                currencySymbol = currencySymbol,
                amountColor = DarkSlate,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            KpiCard(
                label = "Gross Profit",
                amount = summary.grossProfit,
                growthPct = summary.grossProfitGrowthPct,
                hasGrowth = summary.hasGrossProfitGrowth,
                currencySymbol = currencySymbol,
                amountColor = if (summary.grossProfit >= 0) SuccessGreen else DangerRed,
                modifier = Modifier.weight(1f)
            )

            KpiCard(
                label = "Net Profit",
                amount = summary.netProfit,
                growthPct = summary.netProfitGrowthPct,
                hasGrowth = summary.hasNetProfitGrowth,
                currencySymbol = currencySymbol,
                amountColor = if (summary.netProfit >= 0) SuccessGreen else DangerRed,
                isPrimaryHighlight = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun KpiCard(
    label: String,
    amount: Double,
    growthPct: Double,
    hasGrowth: Boolean,
    currencySymbol: String,
    amountColor: Color,
    modifier: Modifier = Modifier,
    isPrimaryHighlight: Boolean = false
) {
    Card(
        modifier = modifier
            .shadow(if (isPrimaryHighlight) 1.dp else 0.5.dp, RoundedCornerShape(16.dp))
            .testTag("kpi_card_${label.lowercase().replace(" ", "_")}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(if (isPrimaryHighlight) 1.5.dp else 1.dp, if (isPrimaryHighlight) PrimaryIndigo.copy(alpha = 0.4f) else SubtleBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MutedSlate
                )

                if (hasGrowth) {
                    val isPositive = growthPct >= 0
                    val arrow = if (isPositive) "↑" else "↓"
                    val bg = if (isPositive) SuccessGreenLight else DangerRedLight
                    val textColor = if (isPositive) SuccessGreen else DangerRed
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = bg
                    ) {
                        Text(
                            text = "$arrow ${String.format(Locale.US, "%.1f", abs(growthPct))}%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = textColor,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Text(
                text = CurrencyFormatter.formatInr(amount, currencySymbol),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = amountColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// =============================================================================
// 4. SMALL SECONDARY SUMMARY (Expenses • Margin)
// =============================================================================
@Composable
private fun SecondarySummaryRow(
    totalExpenses: Double,
    netMarginPct: Double,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CardBg,
        border = BorderStroke(1.dp, SubtleBorder),
        shadowElevation = 0.5.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Expenses ${CurrencyFormatter.formatInr(totalExpenses, currencySymbol)}",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MutedSlate
            )

            Text(
                text = "  •  ",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = SubtleBorder
            )

            Text(
                text = "Margin ${String.format(Locale.US, "%.1f", netMarginPct)}%",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (netMarginPct >= 0) SuccessGreen else DangerRed
            )
        }
    }
}

// =============================================================================
// 5. COST DATA HEALTH WARNING
// =============================================================================
@Composable
private fun CostDataHealthWarningCard(
    missingCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = WarningAmberLight,
        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("cost_data_health_warning_card")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = WarningAmber,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Cost data incomplete · $missingCount products",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color(0xFF92400E)
                )
            }

            Text(
                text = "View →",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color(0xFF92400E)
            )
        }
    }
}

// =============================================================================
// 6. PROFIT BREAKDOWN EXPANDABLE CARD
// =============================================================================
@Composable
private fun ProfitBreakdownExpandableCard(
    summary: com.example.data.model.ProfitLossSummary,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(0.5.dp, RoundedCornerShape(16.dp))
            .testTag("profit_breakdown_expandable_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, SubtleBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        tint = PrimaryIndigo,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Profit Breakdown",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate
                    )
                }

                Icon(
                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MutedSlate,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = SubtleBorder)

                    BreakdownLineItem(label = "Gross Sales", value = CurrencyFormatter.formatInr(summary.grossSales, currencySymbol))
                    BreakdownLineItem(label = "Less: Discounts", value = "- ${CurrencyFormatter.formatInr(summary.totalDiscounts, currencySymbol)}", valueColor = DangerRed)
                    BreakdownLineItem(label = "Less: Returns & Refunds", value = "- ${CurrencyFormatter.formatInr(summary.totalReturnsAndRefunds, currencySymbol)}", valueColor = DangerRed)

                    HorizontalDivider(color = Color(0xFFF1F5F9))

                    BreakdownLineItem(label = "Net Revenue", value = CurrencyFormatter.formatInr(summary.netRevenue, currencySymbol), isBold = true)
                    BreakdownLineItem(label = "Less: Cost of Goods Sold (COGS)", value = "- ${CurrencyFormatter.formatInr(summary.costOfGoodsSold, currencySymbol)}", valueColor = MutedSlate)

                    HorizontalDivider(color = Color(0xFFF1F5F9))

                    BreakdownLineItem(label = "Gross Profit", value = CurrencyFormatter.formatInr(summary.grossProfit, currencySymbol), isBold = true, valueColor = if (summary.grossProfit >= 0) SuccessGreen else DangerRed)
                    BreakdownLineItem(label = "Less: Business Expenses", value = "- ${CurrencyFormatter.formatInr(summary.totalExpenses, currencySymbol)}", valueColor = DangerRed)

                    HorizontalDivider(color = SubtleBorder)

                    BreakdownLineItem(label = "Net Profit", value = CurrencyFormatter.formatInr(summary.netProfit, currencySymbol), isBold = true, valueColor = if (summary.netProfit >= 0) SuccessGreen else DangerRed)
                }
            }
        }
    }
}

@Composable
private fun BreakdownLineItem(
    label: String,
    value: String,
    isBold: Boolean = false,
    valueColor: Color = DarkSlate
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.5.sp,
                fontWeight = if (isBold) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (isBold) DarkSlate else MutedSlate
        )

        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.5.sp,
                fontWeight = if (isBold) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = valueColor
        )
    }
}

// =============================================================================
// 7. EXPENSES QUICK ENTRY CARD
// =============================================================================
@Composable
private fun ExpenseQuickEntryCard(
    totalExpenses: Double,
    expenseCount: Int,
    currencySymbol: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardBg,
        border = BorderStroke(1.dp, SubtleBorder),
        shadowElevation = 0.5.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("expense_quick_entry_card")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFEFF6FF),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.AccountBalanceWallet,
                            contentDescription = null,
                            tint = Color(0xFF2563EB),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "Business Expenses",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate
                    )
                    Text(
                        text = "$expenseCount recorded purchases & expenses",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = MutedSlate
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = CurrencyFormatter.formatInr(totalExpenses, currencySymbol),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkSlate
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MutedSlate,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

// =============================================================================
// 8. DETAILED ANALYSIS SECTION (Products | Categories | Bills)
// =============================================================================
@Composable
private fun DetailedAnalysisSection(
    selectedTab: ProfitLossAnalysisTab,
    onTabSelected: (ProfitLossAnalysisTab) -> Unit,
    searchQuery: String,
    onSearchQueryChanged: (String) -> Unit,
    currentSort: ProfitLossSortOption,
    onOpenSortPicker: () -> Unit,
    reportData: ProfitLossReportData,
    currencySymbol: String,
    onProductClick: (ProductProfitItem) -> Unit,
    onCategoryClick: (CategoryProfitItem) -> Unit,
    onBillClick: (BillProfitItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(0.5.dp, RoundedCornerShape(18.dp))
            .testTag("profit_loss_analysis_section"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, SubtleBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Section Header & Segmented Tabs
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF1F5F9),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf(
                        Pair(ProfitLossAnalysisTab.PRODUCTS, "Products"),
                        Pair(ProfitLossAnalysisTab.CATEGORIES, "Categories"),
                        Pair(ProfitLossAnalysisTab.BILLS, "Bills")
                    ).forEach { (tab, label) ->
                        val isSelected = selectedTab == tab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (isSelected) PrimaryIndigo else Color.Transparent)
                                .clickable { onTabSelected(tab) }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) Color.White else MutedSlate
                            )
                        }
                    }
                }
            }

            // 1. Full-Width Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChanged,
                placeholder = {
                    Text(
                        text = when (selectedTab) {
                            ProfitLossAnalysisTab.PRODUCTS -> "Search products..."
                            ProfitLossAnalysisTab.CATEGORIES -> "Search categories..."
                            ProfitLossAnalysisTab.BILLS -> "Search bills..."
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = MutedSlate
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MutedSlate,
                        modifier = Modifier.size(16.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChanged("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear", tint = MutedSlate, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("profit_loss_search_field"),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrimaryIndigo,
                    unfocusedBorderColor = SubtleBorder,
                    focusedContainerColor = Color(0xFFF8FAFC),
                    unfocusedContainerColor = Color(0xFFF8FAFC)
                ),
                singleLine = true
            )

            // 2. Compact Sort Selector Row (Visually matches date-range selector row)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = CardBg,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenSortPicker() }
                    .testTag("profit_loss_sort_selector")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Sort,
                            contentDescription = "Sort",
                            tint = PrimaryIndigo,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Sort: ${getSortOptionLabel(currentSort, selectedTab)}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = DarkSlate
                        )
                    }

                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Change sort order",
                        tint = MutedSlate,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Tab Content List
            when (selectedTab) {
                ProfitLossAnalysisTab.PRODUCTS -> {
                    val filteredProducts = reportData.products.filter {
                        searchQuery.isBlank() || it.productName.contains(searchQuery, ignoreCase = true) || it.category.contains(searchQuery, ignoreCase = true)
                    }
                    val sortedProducts = ProfitLossEngine.sortProducts(filteredProducts, currentSort)

                    if (sortedProducts.isEmpty()) {
                        EmptyListState("No products found")
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            sortedProducts.forEach { product ->
                                ProductRowItem(
                                    item = product,
                                    currencySymbol = currencySymbol,
                                    onClick = { onProductClick(product) }
                                )
                            }
                        }
                    }
                }
                ProfitLossAnalysisTab.CATEGORIES -> {
                    val filteredCategories = reportData.categories.filter {
                        searchQuery.isBlank() || it.categoryName.contains(searchQuery, ignoreCase = true)
                    }
                    val sortedCategories = ProfitLossEngine.sortCategories(filteredCategories, currentSort)

                    if (sortedCategories.isEmpty()) {
                        EmptyListState("No categories found")
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            sortedCategories.forEach { category ->
                                CategoryRowItem(
                                    item = category,
                                    currencySymbol = currencySymbol,
                                    onClick = { onCategoryClick(category) }
                                )
                            }
                        }
                    }
                }
                ProfitLossAnalysisTab.BILLS -> {
                    val filteredBills = reportData.bills.filter {
                        searchQuery.isBlank() ||
                                it.billNumber.contains(searchQuery, ignoreCase = true) ||
                                it.customerName.contains(searchQuery, ignoreCase = true)
                    }
                    val sortedBills = ProfitLossEngine.sortBills(filteredBills, currentSort)

                    if (sortedBills.isEmpty()) {
                        EmptyListState("No bills found")
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            sortedBills.forEach { bill ->
                                BillRowItem(
                                    item = bill,
                                    currencySymbol = currencySymbol,
                                    onClick = { onBillClick(bill) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun getSortOptionLabel(sort: ProfitLossSortOption, tab: ProfitLossAnalysisTab): String {
    return when (sort) {
        ProfitLossSortOption.PROFIT_HIGH -> "Highest Profit"
        ProfitLossSortOption.PROFIT_LOW -> "Lowest Profit"
        ProfitLossSortOption.REVENUE_HIGH -> "Highest Revenue"
        ProfitLossSortOption.MARGIN_HIGH -> "Highest Margin"
        ProfitLossSortOption.QUANTITY_HIGH -> "Highest Quantity"
        ProfitLossSortOption.COST_HIGH -> "Highest Cost"
    }
}

// =============================================================================
// CLEAN SORT OPTIONS BOTTOM SHEET (Replaces dark floating popup)
// =============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfitLossSortBottomSheet(
    selectedTab: ProfitLossAnalysisTab,
    currentSort: ProfitLossSortOption,
    onSortSelected: (ProfitLossSortOption) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val availableOptions = when (selectedTab) {
        ProfitLossAnalysisTab.PRODUCTS, ProfitLossAnalysisTab.CATEGORIES -> listOf(
            ProfitLossSortOption.PROFIT_HIGH to "Highest Profit",
            ProfitLossSortOption.PROFIT_LOW to "Lowest Profit",
            ProfitLossSortOption.REVENUE_HIGH to "Highest Revenue",
            ProfitLossSortOption.MARGIN_HIGH to "Highest Margin",
            ProfitLossSortOption.QUANTITY_HIGH to "Highest Quantity",
            ProfitLossSortOption.COST_HIGH to "Highest Cost"
        )
        ProfitLossAnalysisTab.BILLS -> listOf(
            ProfitLossSortOption.PROFIT_HIGH to "Highest Profit",
            ProfitLossSortOption.PROFIT_LOW to "Lowest Profit",
            ProfitLossSortOption.REVENUE_HIGH to "Highest Revenue",
            ProfitLossSortOption.COST_HIGH to "Highest Cost"
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardBg,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Sort Analysis",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 17.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate
                    )
                    val tabName = when (selectedTab) {
                        ProfitLossAnalysisTab.PRODUCTS -> "products"
                        ProfitLossAnalysisTab.CATEGORIES -> "categories"
                        ProfitLossAnalysisTab.BILLS -> "bills"
                    }
                    Text(
                        text = "Choose order for $tabName in detailed analysis",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = MutedSlate
                    )
                }

                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = DarkSlate
                    )
                }
            }

            HorizontalDivider(color = SubtleBorder)

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                availableOptions.forEach { (option, label) ->
                    val isSelected = currentSort == option
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) IndigoLightBg else Color.Transparent,
                        border = if (isSelected) BorderStroke(1.dp, PrimaryIndigo.copy(alpha = 0.35f)) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSortSelected(option)
                                onDismiss()
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) PrimaryIndigo else DarkSlate
                            )

                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = PrimaryIndigo,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyListState(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MutedSlate
        )
    }
}

@Composable
private fun ProductRowItem(
    item: ProductProfitItem,
    currencySymbol: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CardBg,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.productName,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.isCostMissing) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = WarningAmberLight
                        ) {
                            Text(
                                text = "Est.",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = WarningAmber,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "${item.unitsSold} sold · Rev ${CurrencyFormatter.formatInr(item.revenue, currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = MutedSlate
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = CurrencyFormatter.formatInr(item.grossProfit, currencySymbol),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (item.grossProfit >= 0) SuccessGreen else DangerRed
                )
                Text(
                    text = "${String.format(Locale.US, "%.1f", item.marginPct)}% margin",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = if (item.marginPct >= 0) SuccessGreen else DangerRed
                )
            }
        }
    }
}

@Composable
private fun CategoryRowItem(
    item: CategoryProfitItem,
    currencySymbol: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CardBg,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.categoryName,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkSlate
                )
                Text(
                    text = "${item.productCount} products · ${item.unitsSold} sold",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = MutedSlate
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = CurrencyFormatter.formatInr(item.grossProfit, currencySymbol),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (item.grossProfit >= 0) SuccessGreen else DangerRed
                )
                Text(
                    text = "${String.format(Locale.US, "%.1f", item.marginPct)}% margin",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = if (item.marginPct >= 0) SuccessGreen else DangerRed
                )
            }
        }
    }
}

@Composable
private fun BillRowItem(
    item: BillProfitItem,
    currencySymbol: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CardBg,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Bill #${item.billNumber}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate
                    )
                    Text(
                        text = "· ${item.formattedTime}",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = MutedSlate
                    )
                }

                Text(
                    text = "${item.customerName} · ${item.paymentMethod}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = MutedSlate
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = CurrencyFormatter.formatInr(item.grossProfit, currencySymbol),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (item.grossProfit >= 0) SuccessGreen else DangerRed
                )
                Text(
                    text = "Total ${CurrencyFormatter.formatInr(item.finalBillAmount, currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = MutedSlate
                )
            }
        }
    }
}

// =============================================================================
// MISSING COST PRODUCTS DIALOG
// =============================================================================
@Composable
private fun MissingCostProductsDialog(
    missingProductNames: List<String>,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = CardBg,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
                .testTag("missing_cost_products_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Incomplete Cost Data",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = DarkSlate
                        )
                        Text(
                            text = "${missingProductNames.size} products missing purchase costs",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = MutedSlate
                        )
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = DarkSlate)
                    }
                }

                Text(
                    text = "The following products do not have purchase/cost prices configured. Their profits are estimated assuming ₹0 cost:",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MutedSlate
                )

                HorizontalDivider(color = SubtleBorder)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(missingProductNames) { name ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFF8FAFC),
                            border = BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                                Text(name, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = DarkSlate)
                            }
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo)
                ) {
                    Text("Understood")
                }
            }
        }
    }
}

// =============================================================================
// PRODUCT PROFIT DETAIL BOTTOM SHEET
// =============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductProfitDetailModal(
    item: ProductProfitItem,
    currencySymbol: String,
    allSales: List<SaleWithItems>,
    onDismiss: () -> Unit,
    onBillClick: (SaleWithItems) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val associatedSales = remember(item, allSales) {
        val idSet = item.billIds.toSet()
        allSales.filter { it.sale.id in idSet }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardBg,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = item.productName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate
                    )
                    Text(
                        text = item.category,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = MutedSlate
                    )
                }

                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = DarkSlate)
                }
            }

            HorizontalDivider(color = SubtleBorder)

            // 2x2 Breakdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetailMiniCard("Units Sold", "${item.unitsSold}", modifier = Modifier.weight(1f))
                DetailMiniCard("Net Revenue", CurrencyFormatter.formatInr(item.revenue, currencySymbol), modifier = Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetailMiniCard("Cost of Goods", CurrencyFormatter.formatInr(item.totalCost, currencySymbol), modifier = Modifier.weight(1f))
                DetailMiniCard(
                    "Gross Profit",
                    CurrencyFormatter.formatInr(item.grossProfit, currencySymbol),
                    valueColor = if (item.grossProfit >= 0) SuccessGreen else DangerRed,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = "Associated Bills (${associatedSales.size})",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = DarkSlate,
                modifier = Modifier.padding(top = 6.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(associatedSales) { saleWithItems ->
                    val s = saleWithItems.sale
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                onBillClick(saleWithItems)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Bill #${s.receiptNumber}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                Text("${s.customerName} · ${s.paymentMethod}", style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp), color = MutedSlate)
                            }
                            Text(CurrencyFormatter.formatInr(s.totalAmount, currencySymbol), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// CATEGORY DRILL-DOWN BOTTOM SHEET
// =============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryProfitDetailModal(
    item: CategoryProfitItem,
    currencySymbol: String,
    allProducts: List<ProductProfitItem>,
    onDismiss: () -> Unit,
    onProductClick: (ProductProfitItem) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val categoryProducts = remember(item, allProducts) {
        allProducts.filter { it.category.equals(item.categoryName, ignoreCase = true) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardBg,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = item.categoryName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate
                    )
                    Text(
                        text = "${item.productCount} products · ${item.unitsSold} units sold",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = MutedSlate
                    )
                }

                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = DarkSlate)
                }
            }

            HorizontalDivider(color = SubtleBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetailMiniCard("Total Revenue", CurrencyFormatter.formatInr(item.revenue, currencySymbol), modifier = Modifier.weight(1f))
                DetailMiniCard(
                    "Total Profit",
                    CurrencyFormatter.formatInr(item.grossProfit, currencySymbol),
                    valueColor = if (item.grossProfit >= 0) SuccessGreen else DangerRed,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = "Products in Category",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = DarkSlate,
                modifier = Modifier.padding(top = 6.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categoryProducts) { prod ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                onProductClick(prod)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(prod.productName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                Text("${prod.unitsSold} sold", style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp), color = MutedSlate)
                            }
                            Text(CurrencyFormatter.formatInr(prod.grossProfit, currencySymbol), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = if (prod.grossProfit >= 0) SuccessGreen else DangerRed)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailMiniCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = DarkSlate
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp), color = MutedSlate)
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Bold), color = valueColor)
        }
    }
}

// =============================================================================
// MODERN DATE RANGE PICKER MODAL
// =============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModernDateRangePickerModal(
    initialStartMillis: Long,
    initialEndMillis: Long,
    onDismiss: () -> Unit,
    onApply: (Long, Long) -> Unit
) {
    var selectedStart by remember { mutableStateOf(initialStartMillis) }
    var selectedEnd by remember { mutableStateOf(initialEndMillis) }

    val cal = Calendar.getInstance().apply { timeInMillis = selectedStart }
    var displayMonth by remember { mutableStateOf(cal.get(Calendar.MONTH)) }
    var displayYear by remember { mutableStateOf(cal.get(Calendar.YEAR)) }

    val monthFormat = SimpleDateFormat("MMMM yyyy", Locale.US)
    val shortDateFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = CardBg,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
                .testTag("modern_date_range_picker_modal")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Select Custom Period",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = DarkSlate
                        )
                        Text(
                            text = "${shortDateFormat.format(Date(selectedStart))} – ${shortDateFormat.format(Date(selectedEnd))}",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = PrimaryIndigo
                        )
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = DarkSlate)
                    }
                }

                HorizontalDivider(color = SubtleBorder)

                // Month Navigator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val currentMonthCal = Calendar.getInstance().apply {
                        set(Calendar.YEAR, displayYear)
                        set(Calendar.MONTH, displayMonth)
                        set(Calendar.DAY_OF_MONTH, 1)
                    }

                    Text(
                        text = monthFormat.format(currentMonthCal.time),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate
                    )

                    Row {
                        IconButton(
                            onClick = {
                                if (displayMonth == 0) {
                                    displayMonth = 11
                                    displayYear -= 1
                                } else {
                                    displayMonth -= 1
                                }
                            }
                        ) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Month", tint = DarkSlate)
                        }

                        IconButton(
                            onClick = {
                                if (displayMonth == 11) {
                                    displayMonth = 0
                                    displayYear += 1
                                } else {
                                    displayMonth += 1
                                }
                            }
                        ) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next Month", tint = DarkSlate)
                        }
                    }
                }

                // Days of week
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa").forEach { d ->
                        Text(
                            text = d,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MutedSlate,
                            modifier = Modifier.width(32.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Calendar Grid
                val daysInMonth = remember(displayYear, displayMonth) {
                    val c = Calendar.getInstance().apply {
                        set(Calendar.YEAR, displayYear)
                        set(Calendar.MONTH, displayMonth)
                        set(Calendar.DAY_OF_MONTH, 1)
                    }
                    val firstDayOfWeek = c.get(Calendar.DAY_OF_WEEK) - 1
                    val maxDays = c.getActualMaximum(Calendar.DAY_OF_MONTH)

                    val list = mutableListOf<Int?>()
                    for (i in 0 until firstDayOfWeek) list.add(null)
                    for (d in 1..maxDays) list.add(d)
                    list
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(7),
                    modifier = Modifier.height(200.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(daysInMonth) { day ->
                        if (day == null) {
                            Spacer(modifier = Modifier.size(32.dp))
                        } else {
                            val thisDayMillis = Calendar.getInstance().apply {
                                set(Calendar.YEAR, displayYear)
                                set(Calendar.MONTH, displayMonth)
                                set(Calendar.DAY_OF_MONTH, day)
                                set(Calendar.HOUR_OF_DAY, 0)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }.timeInMillis

                            val isStart = isSameDay(thisDayMillis, selectedStart)
                            val isEnd = isSameDay(thisDayMillis, selectedEnd)
                            val isInRange = thisDayMillis in selectedStart..selectedEnd

                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        when {
                                            isStart || isEnd -> PrimaryIndigo
                                            isInRange -> IndigoLightBg
                                            else -> Color.Transparent
                                        }
                                    )
                                    .clickable {
                                        if (thisDayMillis < selectedStart || (selectedStart != selectedEnd && thisDayMillis > selectedEnd)) {
                                            selectedStart = thisDayMillis
                                            selectedEnd = thisDayMillis
                                        } else {
                                            selectedEnd = thisDayMillis
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$day",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.sp,
                                        fontWeight = if (isStart || isEnd) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = when {
                                        isStart || isEnd -> Color.White
                                        isInRange -> PrimaryIndigo
                                        else -> DarkSlate
                                    }
                                )
                            }
                        }
                    }
                }

                // Quick presets inside modal
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickRangeChip("Last 7D", onClick = {
                        val end = System.currentTimeMillis()
                        val start = end - 7 * 86400000L
                        selectedStart = start
                        selectedEnd = end
                    }, modifier = Modifier.weight(1f))

                    QuickRangeChip("Last 30D", onClick = {
                        val end = System.currentTimeMillis()
                        val start = end - 30 * 86400000L
                        selectedStart = start
                        selectedEnd = end
                    }, modifier = Modifier.weight(1f))

                    QuickRangeChip("This Month", onClick = {
                        val c = Calendar.getInstance()
                        c.set(Calendar.DAY_OF_MONTH, 1)
                        c.set(Calendar.HOUR_OF_DAY, 0)
                        c.set(Calendar.MINUTE, 0)
                        selectedStart = c.timeInMillis
                        selectedEnd = System.currentTimeMillis()
                    }, modifier = Modifier.weight(1f))
                }

                HorizontalDivider(color = SubtleBorder)

                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }

                    Button(
                        onClick = {
                            val actualStart = minOf(selectedStart, selectedEnd)
                            val actualEnd = maxOf(selectedStart, selectedEnd)
                            // Align actualEnd to 23:59:59.999
                            val endCal = Calendar.getInstance().apply {
                                timeInMillis = actualEnd
                                set(Calendar.HOUR_OF_DAY, 23)
                                set(Calendar.MINUTE, 59)
                                set(Calendar.SECOND, 59)
                                set(Calendar.MILLISECOND, 999)
                            }
                            onApply(actualStart, endCal.timeInMillis)
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo)
                    ) {
                        Text("Apply Range")
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickRangeChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFFF1F5F9),
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = DarkSlate,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 6.dp)
        )
    }
}

private fun isSameDay(millis1: Long, millis2: Long): Boolean {
    val cal1 = Calendar.getInstance().apply { timeInMillis = millis1 }
    val cal2 = Calendar.getInstance().apply { timeInMillis = millis2 }
    return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
            cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
}

// =============================================================================
// EXPORT BOTTOM SHEET
// =============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfitLossExportModal(
    reportData: ProfitLossReportData,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardBg,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Export Profit & Loss",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 17.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate
                    )
                    Text(
                        text = reportData.formattedDateRange,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = MutedSlate
                    )
                }

                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = DarkSlate)
                }
            }

            HorizontalDivider(color = SubtleBorder)

            // Export Actions
            ExportActionRow(
                title = "Share as PDF Summary",
                subtitle = "Formatted business report with financial KPI breakdowns",
                icon = Icons.Default.Share,
                onClick = {
                    onDismiss()
                    sharePdfReport(context, reportData)
                }
            )

            ExportActionRow(
                title = "Export Spreadsheet (CSV)",
                subtitle = "Detailed itemized data for accountants and reconciliation",
                icon = Icons.Outlined.FileDownload,
                onClick = {
                    onDismiss()
                    shareCsvReport(context, reportData)
                }
            )

            ExportActionRow(
                title = "Print Report",
                subtitle = "Send formatted statement directly to configured receipt/office printer",
                icon = Icons.Default.Print,
                onClick = {
                    onDismiss()
                    printReport(context, reportData)
                }
            )
        }
    }
}

@Composable
private fun ExportActionRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = IndigoLightBg,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = PrimaryIndigo, modifier = Modifier.size(20.dp))
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold), color = DarkSlate)
                Text(subtitle, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp), color = MutedSlate)
            }

            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MutedSlate, modifier = Modifier.size(18.dp))
        }
    }
}

private fun sharePdfReport(context: android.content.Context, reportData: ProfitLossReportData) {
    try {
        val pdfFile = ProfitLossExporter.generatePdf(context, reportData)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Profit & Loss Report - ${reportData.formattedDateRange}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Profit & Loss Report"))
    } catch (e: Exception) {
        android.widget.Toast.makeText(context, "Export error: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
    }
}

private fun shareCsvReport(context: android.content.Context, reportData: ProfitLossReportData) {
    try {
        val csvFile = ProfitLossExporter.generateCsvFile(context, reportData)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", csvFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Profit & Loss CSV - ${reportData.formattedDateRange}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export CSV"))
    } catch (e: Exception) {
        android.widget.Toast.makeText(context, "Export error: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
    }
}

private fun printReport(context: android.content.Context, reportData: ProfitLossReportData) {
    try {
        val printManager = context.getSystemService(android.content.Context.PRINT_SERVICE) as? android.print.PrintManager
        if (printManager != null) {
            val pdfFile = ProfitLossExporter.generatePdf(context, reportData)
            val printAdapter = object : android.print.PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: android.print.PrintAttributes?,
                    newAttributes: android.print.PrintAttributes?,
                    cancellationSignal: android.os.CancellationSignal?,
                    callback: LayoutResultCallback?,
                    extras: android.os.Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback?.onLayoutCancelled()
                        return
                    }
                    val info = android.print.PrintDocumentInfo.Builder("Profit_Loss_${reportData.formattedDateRange}.pdf")
                        .setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(1)
                        .build()
                    callback?.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out android.print.PageRange>?,
                    destination: android.os.ParcelFileDescriptor?,
                    cancellationSignal: android.os.CancellationSignal?,
                    callback: WriteResultCallback?
                ) {
                    try {
                        val pfd = destination
                        if (pfd == null) {
                            callback?.onWriteFailed("No destination file")
                            return
                        }
                        java.io.FileInputStream(pdfFile).use { input ->
                            java.io.FileOutputStream(pfd.fileDescriptor).use { output ->
                                input.copyTo(output)
                            }
                        }
                        callback?.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback?.onWriteFailed(e.message)
                    }
                }
            }
            printManager.print("Profit & Loss Report", printAdapter, null)
        } else {
            android.widget.Toast.makeText(context, "Printing not supported on this device", android.widget.Toast.LENGTH_SHORT).show()
        }
    } catch (e: Exception) {
        android.widget.Toast.makeText(context, "Print error: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
    }
}
