package com.example.ui.screens.reports.expenses

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.export.ExpensesExporter
import com.example.data.model.ExpenseDatePreset
import com.example.data.model.ExpenseFilterState
import com.example.data.model.ExpensePaymentMethod
import com.example.data.model.ExpensePaymentStatus
import com.example.data.model.ExpensePrimaryCategory
import com.example.data.model.ExpenseSortOption
import com.example.data.model.ExpenseStatusTab
import com.example.data.model.ExpenseVendorEntity
import com.example.data.model.ExpensesOverviewData
import com.example.data.repository.ExpensesCalculationEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesOverviewScreen(
    overviewData: ExpensesOverviewData,
    vendors: List<ExpenseVendorEntity>,
    storeName: String,
    currencySymbol: String,
    onBack: () -> Unit,
    onUpdateFilter: ((ExpenseFilterState) -> ExpenseFilterState) -> Unit,
    onResetFilters: () -> Unit,
    onStartAddExpenseWithCategory: (ExpensePrimaryCategory) -> Unit,
    onOpenExpenseDetail: (Long) -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    val context = LocalContext.current
    val filterState = overviewData.filterState

    var showDateRangeSheet by remember { mutableStateOf(false) }
    var showChooseCategorySheet by remember { mutableStateOf(false) }
    var showSearchFilterSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }

    val hasAnyExpensesInPeriod = overviewData.periodMatchedRecords.isNotEmpty()
    val hasAnyExpensesInDb = overviewData.totalDatabaseRecordsCount > 0

    Scaffold(
        containerColor = PvosExpenseColors.PageBackground,
        topBar = {
            Surface(
                color = PvosExpenseColors.CardBackground,
                shadowElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("expenses_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = PvosExpenseColors.TextPrimary
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { showDateRangeSheet = true },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Expenses",
                            color = PvosExpenseColors.TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = overviewData.formattedDateRange,
                            color = PvosExpenseColors.TextMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    IconButton(
                        onClick = { showSearchFilterSheet = true },
                        modifier = Modifier.testTag("expenses_search_filter_button")
                    ) {
                        Box {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search and Filter",
                                tint = if (filterState.hasAdvancedFilters) PvosExpenseColors.IndigoPrimary else PvosExpenseColors.TextPrimary
                            )
                            if (filterState.hasAdvancedFilters) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(PvosExpenseColors.IndigoAccent)
                                        .align(Alignment.TopEnd)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { showExportSheet = true },
                        modifier = Modifier.testTag("expenses_export_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FileUpload,
                            contentDescription = "Export Expenses",
                            tint = PvosExpenseColors.TextPrimary
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (hasAnyExpensesInPeriod) {
                ExtendedFloatingActionButton(
                    onClick = { showChooseCategorySheet = true },
                    containerColor = PvosExpenseColors.IndigoPrimary,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("expenses_fab_add")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add Expense"
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Add Expense",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .testTag("expenses_overview_lazy_column"),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 96.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Quick Date Range Pills + Custom Range Selector Bar (A1, A2, B1, B2, B3)
                item {
                    QuickDateRangeSection(
                        filterState = filterState,
                        formattedDateRange = overviewData.formattedDateRange,
                        onSelectPreset = { preset ->
                            if (preset == ExpenseDatePreset.CUSTOM) {
                                showDateRangeSheet = true
                            } else {
                                onUpdateFilter { it.copy(datePreset = preset) }
                            }
                        },
                        onOpenCustomDateSheet = { showDateRangeSheet = true }
                    )
                }

                // Active search / advanced filter chips row if active
                if (filterState.hasAdvancedFilters) {
                    item {
                        ActiveFilterBanner(
                            filterState = filterState,
                            onEditFilters = { showSearchFilterSheet = true },
                            onClearFilters = onResetFilters
                        )
                    }
                }

                // 2. KPI Summary Section (2x2 Grid matching A1/A2)
                item {
                    ExpensesKpiSummaryGrid(
                        overviewData = overviewData,
                        currencySymbol = currencySymbol,
                        hasData = hasAnyExpensesInPeriod,
                        onClickDueKpi = {
                            onUpdateFilter { it.copy(statusTab = ExpenseStatusTab.DUE) }
                        },
                        onClickPaidKpi = {
                            onUpdateFilter { it.copy(statusTab = ExpenseStatusTab.PAID) }
                        }
                    )
                }

                if (!hasAnyExpensesInPeriod) {
                    // Empty State Card (A1)
                    item {
                        ExpensesEmptyStateCard(
                            isFilteredEmpty = hasAnyExpensesInDb,
                            onAddExpense = { showChooseCategorySheet = true },
                            onResetFilters = onResetFilters
                        )
                    }
                } else {
                    // 3. 4 Category Summary Cards Row (A2: Shop, Purchase, Staff, Other)
                    item {
                        CategoryMiniCardsRow(
                            categoryBreakdown = overviewData.categoryBreakdown,
                            selectedCategory = filterState.selectedCategory,
                            currencySymbol = currencySymbol,
                            onToggleCategory = { clickedCategory ->
                                onUpdateFilter { current ->
                                    val nextCat = if (current.selectedCategory == clickedCategory) null else clickedCategory
                                    current.copy(selectedCategory = nextCat)
                                }
                            }
                        )
                    }

                    // 4. Donut Chart + Category Breakdown Legend (A2, B1, B2, B3)
                    item {
                        ExpensesDonutChartCard(
                            totalExpenses = overviewData.totalExpenses,
                            categoryBreakdown = overviewData.categoryBreakdown,
                            currencySymbol = currencySymbol
                        )
                    }

                    // 5. All | Paid | Due Segmented Control (A2, A8, B1, B2, B3)
                    item {
                        StatusSegmentedControl(
                            selectedTab = filterState.statusTab,
                            allCount = overviewData.periodMatchedRecords.size,
                            paidCount = overviewData.periodMatchedRecords.count { it.paymentStatus == ExpensePaymentStatus.PAID },
                            dueCount = overviewData.periodMatchedRecords.count {
                                it.paymentStatus == ExpensePaymentStatus.PARTIALLY_PAID ||
                                    it.paymentStatus == ExpensePaymentStatus.DUE
                            },
                            onSelectTab = { tab ->
                                onUpdateFilter { it.copy(statusTab = tab) }
                            }
                        )
                    }

                    // 6. Expense List Items
                    if (overviewData.tabFilteredRecords.isEmpty()) {
                        item {
                            TabFilteredEmptyCard(
                                statusTab = filterState.statusTab,
                                onShowAll = {
                                    onUpdateFilter { it.copy(statusTab = ExpenseStatusTab.ALL) }
                                }
                            )
                        }
                    } else {
                        items(
                            items = overviewData.tabFilteredRecords,
                            key = { it.purchase.id }
                        ) { record ->
                            ExpenseListItemCard(
                                record = record,
                                currencySymbol = currencySymbol,
                                isDueTabActive = filterState.statusTab == ExpenseStatusTab.DUE,
                                onClick = { onOpenExpenseDetail(record.purchase.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    // --- Overlays / Bottom Sheets ---
    if (showDateRangeSheet) {
        SelectDateRangeBottomSheet(
            currentFilter = filterState,
            onDismiss = { showDateRangeSheet = false },
            onApply = { preset, customStart, customEnd, fromMins, toMins ->
                onUpdateFilter {
                    it.copy(
                        datePreset = preset,
                        customStartDateMillis = customStart,
                        customEndDateMillis = customEnd,
                        fromTimeMinutes = fromMins,
                        toTimeMinutes = toMins
                    )
                }
                showDateRangeSheet = false
            }
        )
    }

    if (showChooseCategorySheet) {
        ChooseExpenseCategoryBottomSheet(
            onDismiss = { showChooseCategorySheet = false },
            onSelectCategory = { category ->
                showChooseCategorySheet = false
                onStartAddExpenseWithCategory(category)
            }
        )
    }

    if (showSearchFilterSheet) {
        SearchAndAdvancedFilterBottomSheet(
            currentFilter = filterState,
            vendors = vendors,
            onDismiss = { showSearchFilterSheet = false },
            onReset = {
                onResetFilters()
                showSearchFilterSheet = false
            },
            onApply = { updated ->
                onUpdateFilter { updated }
                showSearchFilterSheet = false
            }
        )
    }

    if (showExportSheet) {
        ExportExpensesBottomSheet(
            overviewData = overviewData,
            onDismiss = { showExportSheet = false },
            onExportPdf = {
                showExportSheet = false
                val file = ExpensesExporter.generatePdfFile(
                    context = context,
                    overviewData = overviewData,
                    storeName = storeName,
                    currencySymbol = currencySymbol
                )
                ExpensesExporter.shareFile(
                    context = context,
                    file = file,
                    mimeType = "application/pdf",
                    chooserTitle = "Export Expenses PDF"
                ).onFailure {
                    onShowSnackbar("PDF saved to ${file.name}")
                }.onSuccess {
                    onShowSnackbar("Expenses PDF report generated.")
                }
            },
            onExportCsv = {
                showExportSheet = false
                val file = ExpensesExporter.generateCsvFile(
                    context = context,
                    overviewData = overviewData,
                    storeName = storeName,
                    currencySymbol = currencySymbol
                )
                ExpensesExporter.shareFile(
                    context = context,
                    file = file,
                    mimeType = "text/csv",
                    chooserTitle = "Export Expenses CSV"
                ).onFailure {
                    onShowSnackbar("CSV saved to ${file.name}")
                }.onSuccess {
                    onShowSnackbar("Expenses CSV report generated.")
                }
            },
            onShareSummary = {
                showExportSheet = false
                val pdfFile = ExpensesExporter.generatePdfFile(
                    context = context,
                    overviewData = overviewData,
                    storeName = storeName,
                    currencySymbol = currencySymbol
                )
                ExpensesExporter.shareFile(
                    context = context,
                    file = pdfFile,
                    mimeType = "application/pdf",
                    chooserTitle = "Share Expenses Report"
                )
            }
        )
    }
}

@Composable
private fun QuickDateRangeSection(
    filterState: ExpenseFilterState,
    formattedDateRange: String,
    onSelectPreset: (ExpenseDatePreset) -> Unit,
    onOpenCustomDateSheet: () -> Unit
) {
    val quickPresets = listOf(
        ExpenseDatePreset.TODAY,
        ExpenseDatePreset.SEVEN_DAYS,
        ExpenseDatePreset.THIRTY_DAYS,
        ExpenseDatePreset.CUSTOM
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            color = PvosExpenseColors.SubtleSurface,
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                quickPresets.forEach { preset ->
                    val isSelected = filterState.datePreset == preset ||
                        (preset == ExpenseDatePreset.CUSTOM && filterState.datePreset == ExpenseDatePreset.THIS_MONTH)
                    val bgColor = if (isSelected) PvosExpenseColors.IndigoPrimary else Color.Transparent
                    val textColor = if (isSelected) Color.White else PvosExpenseColors.TextSecondary

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(bgColor)
                            .clickable { onSelectPreset(preset) }
                            .padding(vertical = 8.dp)
                            .testTag("expense_date_pill_${preset.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = preset.label,
                            color = textColor,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        if (filterState.datePreset == ExpenseDatePreset.CUSTOM || filterState.datePreset == ExpenseDatePreset.THIS_MONTH) {
            Surface(
                color = PvosExpenseColors.CardBackground,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenCustomDateSheet)
                    .testTag("expense_custom_date_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = "Custom Date Range",
                            tint = PvosExpenseColors.IndigoAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${filterState.datePreset.label}: $formattedDateRange",
                            color = PvosExpenseColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Change Date Range",
                        tint = PvosExpenseColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveFilterBanner(
    filterState: ExpenseFilterState,
    onEditFilters: () -> Unit,
    onClearFilters: () -> Unit
) {
    Surface(
        color = PvosExpenseColors.IndigoSoftBg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, PvosExpenseColors.IndigoBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onEditFilters)
            ) {
                Icon(
                    imageVector = Icons.Default.FilterList,
                    contentDescription = "Active Filters",
                    tint = PvosExpenseColors.IndigoPrimary,
                    modifier = Modifier.size(16.dp)
                )
                val summaryParts = buildList {
                    if (filterState.searchQuery.isNotBlank()) add("\"${filterState.searchQuery}\"")
                    filterState.selectedCategory?.let { add(it.shortLabel) }
                    filterState.selectedStatus?.let { add(it.displayLabel) }
                    filterState.selectedPaymentMethod?.let { add(it.displayName) }
                    if (!filterState.selectedVendor.isNullOrBlank()) add(filterState.selectedVendor)
                    if (filterState.sortOption != ExpenseSortOption.LATEST_FIRST) add(filterState.sortOption.label)
                }
                Text(
                    text = "Filters: ${summaryParts.joinToString(" • ")}",
                    color = PvosExpenseColors.IndigoPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(
                onClick = onClearFilters,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.testTag("expenses_clear_filters_btn")
            ) {
                Text(
                    text = "Reset",
                    color = PvosExpenseColors.IndigoPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ExpensesKpiSummaryGrid(
    overviewData: ExpensesOverviewData,
    currencySymbol: String,
    hasData: Boolean,
    onClickDueKpi: () -> Unit,
    onClickPaidKpi: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiSummaryCard(
                title = "Total Expenses",
                value = formatIndianCurrency(overviewData.totalExpenses, currencySymbol, includeDecimals = true),
                icon = Icons.Default.Storage,
                iconTint = PvosExpenseColors.IndigoAccent,
                iconBg = PvosExpenseColors.IndigoSoftBg,
                modifier = Modifier
                    .weight(1f)
                    .testTag("kpi_total_expenses")
            )
            KpiSummaryCard(
                title = "Paid",
                value = formatIndianCurrency(overviewData.totalPaid, currencySymbol, includeDecimals = true),
                icon = Icons.Default.CheckCircle,
                iconTint = PvosExpenseColors.PaidGreen,
                iconBg = PvosExpenseColors.PaidGreenBg,
                onClick = onClickPaidKpi,
                modifier = Modifier
                    .weight(1f)
                    .testTag("kpi_paid_expenses")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiSummaryCard(
                title = "Due",
                value = formatIndianCurrency(overviewData.totalDue, currencySymbol, includeDecimals = true),
                icon = Icons.Default.Schedule,
                iconTint = PvosExpenseColors.DueRed,
                iconBg = PvosExpenseColors.DueRedBg,
                onClick = onClickDueKpi,
                modifier = Modifier
                    .weight(1f)
                    .testTag("kpi_due_expenses")
            )
            if (hasData) {
                KpiSummaryCard(
                    title = "Outstanding",
                    value = overviewData.outstandingCount.toString(),
                    icon = Icons.Default.CalendarToday,
                    iconTint = PvosExpenseColors.IndigoAccent,
                    iconBg = PvosExpenseColors.IndigoSoftBg,
                    onClick = onClickDueKpi,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_outstanding_count")
                )
            } else {
                KpiSummaryCard(
                    title = "Categories",
                    value = overviewData.activeCategoriesCount.toString(),
                    icon = Icons.Default.Layers,
                    iconTint = PvosExpenseColors.IndigoAccent,
                    iconBg = PvosExpenseColors.IndigoSoftBg,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_categories_count")
                )
            }
        }
    }
}

@Composable
private fun KpiSummaryCard(
    title: String,
    value: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PvosExpenseColors.CardBackground),
        border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = PvosExpenseColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = value,
                    color = PvosExpenseColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CategoryMiniCardsRow(
    categoryBreakdown: List<com.example.data.model.ExpenseCategoryBreakdownItem>,
    selectedCategory: ExpensePrimaryCategory?,
    currencySymbol: String,
    onToggleCategory: (ExpensePrimaryCategory) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        categoryBreakdown.forEach { item ->
            val isSelected = selectedCategory == item.category
            Card(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onToggleCategory(item.category) }
                    .testTag("category_card_${item.category.name.lowercase()}"),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) PvosExpenseColors.IndigoSoftBg else PvosExpenseColors.CardBackground
                ),
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) PvosExpenseColors.IndigoPrimary else PvosExpenseColors.CardBorder
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ExpenseCategoryIconBox(
                        category = item.category,
                        size = 32.dp,
                        iconSize = 18.dp
                    )
                    Text(
                        text = item.category.shortLabel,
                        color = PvosExpenseColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                    Text(
                        text = formatIndianCurrency(item.amount, currencySymbol, includeDecimals = false),
                        color = PvosExpenseColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusSegmentedControl(
    selectedTab: ExpenseStatusTab,
    allCount: Int,
    paidCount: Int,
    dueCount: Int,
    onSelectTab: (ExpenseStatusTab) -> Unit
) {
    Surface(
        color = PvosExpenseColors.SubtleSurface,
        shape = RoundedCornerShape(50),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ExpenseStatusTab.entries.forEach { tab ->
                val isSelected = selectedTab == tab
                val count = when (tab) {
                    ExpenseStatusTab.ALL -> allCount
                    ExpenseStatusTab.PAID -> paidCount
                    ExpenseStatusTab.DUE -> dueCount
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(if (isSelected) PvosExpenseColors.IndigoPrimary else Color.Transparent)
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 8.dp)
                        .testTag("expense_status_tab_${tab.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${tab.label} ($count)",
                        color = if (isSelected) Color.White else PvosExpenseColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpensesEmptyStateCard(
    isFilteredEmpty: Boolean,
    onAddExpense: () -> Unit,
    onResetFilters: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("expenses_empty_state_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = PvosExpenseColors.CardBackground),
        border = BorderStroke(1.dp, PvosExpenseColors.CardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(PvosExpenseColors.IndigoSoftBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Description,
                    contentDescription = "No expenses",
                    tint = PvosExpenseColors.IndigoAccent,
                    modifier = Modifier.size(38.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = if (isFilteredEmpty) "No expenses found for this period" else "No expenses yet",
                color = PvosExpenseColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (isFilteredEmpty) {
                    "Try adjusting your date range or clearing active filters to view recorded expenses."
                } else {
                    "Add your first expense to start tracking business spending."
                },
                color = PvosExpenseColors.TextMuted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(22.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isFilteredEmpty) {
                    OutlinedButton(
                        onClick = onResetFilters,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PvosExpenseColors.IndigoPrimary)
                    ) {
                        Text(
                            text = "Reset Filters",
                            color = PvosExpenseColors.IndigoPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Button(
                    onClick = onAddExpense,
                    colors = ButtonDefaults.buttonColors(containerColor = PvosExpenseColors.IndigoPrimary),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    modifier = Modifier.testTag("empty_state_add_expense_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Add Expense",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun TabFilteredEmptyCard(
    statusTab: ExpenseStatusTab,
    onShowAll: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PvosExpenseColors.CardBackground),
        border = BorderStroke(1.dp, PvosExpenseColors.CardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "No ${statusTab.label.lowercase(Locale.US)} expenses in this period",
                color = PvosExpenseColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            TextButton(onClick = onShowAll) {
                Text(
                    text = "View All Expenses",
                    color = PvosExpenseColors.IndigoPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Screen A3 — Date Range Filter Bottom Sheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectDateRangeBottomSheet(
    currentFilter: ExpenseFilterState,
    onDismiss: () -> Unit,
    onApply: (ExpenseDatePreset, Long?, Long?, Int, Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val now = System.currentTimeMillis()
    val (initialStart, initialEnd) = ExpensesCalculationEngine.calculateDateBounds(currentFilter, now)

    var selectedPreset by remember { mutableStateOf(currentFilter.datePreset) }
    var fromDateMillis by remember { mutableLongStateOf(currentFilter.customStartDateMillis ?: initialStart) }
    var toDateMillis by remember { mutableLongStateOf(currentFilter.customEndDateMillis ?: initialEnd) }
    var fromTimeMinutes by remember { mutableIntStateOf(currentFilter.fromTimeMinutes) }
    var toTimeMinutes by remember { mutableIntStateOf(currentFilter.toTimeMinutes) }
    var validationError by remember { mutableStateOf<String?>(null) }

    var showFromDatePicker by remember { mutableStateOf(false) }
    var showToDatePicker by remember { mutableStateOf(false) }
    var showFromTimeDropdown by remember { mutableStateOf(false) }
    var showToTimeDropdown by remember { mutableStateOf(false) }

    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }

    val timeOptions = remember {
        listOf(
            0 to "12:00 AM",
            6 * 60 to "06:00 AM",
            9 * 60 to "09:00 AM",
            12 * 60 to "12:00 PM",
            15 * 60 to "03:00 PM",
            18 * 60 to "06:00 PM",
            21 * 60 to "09:00 PM",
            (23 * 60 + 59) to "11:59 PM"
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PvosExpenseColors.CardBackground,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("select_date_range_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Spacer(modifier = Modifier.width(24.dp))
                Text(
                    text = "Select Date Range",
                    color = PvosExpenseColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = PvosExpenseColors.TextSecondary
                    )
                }
            }

            // Preset Grid (Today | 7 Days, 30 Days | This Month, Custom)
            val row1 = listOf(ExpenseDatePreset.TODAY, ExpenseDatePreset.SEVEN_DAYS)
            val row2 = listOf(ExpenseDatePreset.THIRTY_DAYS, ExpenseDatePreset.THIS_MONTH)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row1.forEach { preset ->
                    DatePresetTile(
                        preset = preset,
                        isSelected = selectedPreset == preset,
                        onClick = {
                            selectedPreset = preset
                            validationError = null
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row2.forEach { preset ->
                    DatePresetTile(
                        preset = preset,
                        isSelected = selectedPreset == preset,
                        onClick = {
                            selectedPreset = preset
                            validationError = null
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DatePresetTile(
                    preset = ExpenseDatePreset.CUSTOM,
                    isSelected = selectedPreset == ExpenseDatePreset.CUSTOM,
                    onClick = {
                        selectedPreset = ExpenseDatePreset.CUSTOM
                        validationError = null
                    },
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.weight(1f))
            }

            // Date Range From / To
            Text(
                text = "Date Range",
                color = PvosExpenseColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = PvosExpenseColors.PageBackground,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            selectedPreset = ExpenseDatePreset.CUSTOM
                            showFromDatePicker = true
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "From",
                                color = PvosExpenseColors.TextMuted,
                                fontSize = 11.sp
                            )
                            Text(
                                text = dateFormatter.format(Date(fromDateMillis)),
                                color = PvosExpenseColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Select From Date",
                            tint = PvosExpenseColors.TextMuted
                        )
                    }
                }

                Surface(
                    color = PvosExpenseColors.PageBackground,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            selectedPreset = ExpenseDatePreset.CUSTOM
                            showToDatePicker = true
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "To",
                                color = PvosExpenseColors.TextMuted,
                                fontSize = 11.sp
                            )
                            Text(
                                text = dateFormatter.format(Date(toDateMillis)),
                                color = PvosExpenseColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Select To Date",
                            tint = PvosExpenseColors.TextMuted
                        )
                    }
                }
            }

            // Time Range (Optional)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Time Range ",
                    color = PvosExpenseColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "(Optional)",
                    color = PvosExpenseColors.TextMuted,
                    fontSize = 12.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        color = PvosExpenseColors.PageBackground,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showFromTimeDropdown = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "From",
                                    color = PvosExpenseColors.TextMuted,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = ExpensesCalculationEngine.formatMinutesAsTimeLabel(fromTimeMinutes),
                                    color = PvosExpenseColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "From Time",
                                tint = PvosExpenseColors.TextMuted
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = showFromTimeDropdown,
                        onDismissRequest = { showFromTimeDropdown = false }
                    ) {
                        timeOptions.forEach { (mins, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    fromTimeMinutes = mins
                                    showFromTimeDropdown = false
                                }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        color = PvosExpenseColors.PageBackground,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showToTimeDropdown = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "To",
                                    color = PvosExpenseColors.TextMuted,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = ExpensesCalculationEngine.formatMinutesAsTimeLabel(toTimeMinutes),
                                    color = PvosExpenseColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "To Time",
                                tint = PvosExpenseColors.TextMuted
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = showToTimeDropdown,
                        onDismissRequest = { showToTimeDropdown = false }
                    ) {
                        timeOptions.forEach { (mins, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    toTimeMinutes = mins
                                    showToTimeDropdown = false
                                }
                            )
                        }
                    }
                }
            }

            validationError?.let { err ->
                Text(
                    text = err,
                    color = PvosExpenseColors.DueRed,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Button(
                onClick = {
                    if (selectedPreset == ExpenseDatePreset.CUSTOM) {
                        val check = ExpensesCalculationEngine.validateDateRange(
                            startDateMillis = fromDateMillis,
                            endDateMillis = toDateMillis,
                            fromTimeMinutes = fromTimeMinutes,
                            toTimeMinutes = toTimeMinutes
                        )
                        if (!check.first) {
                            validationError = check.second
                            return@Button
                        }
                    }
                    onApply(selectedPreset, fromDateMillis, toDateMillis, fromTimeMinutes, toTimeMinutes)
                },
                colors = ButtonDefaults.buttonColors(containerColor = PvosExpenseColors.IndigoPrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("date_range_apply_button")
            ) {
                Text(
                    text = "Apply",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showFromDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = fromDateMillis)
        DatePickerDialog(
            onDismissRequest = { showFromDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { fromDateMillis = it }
                        showFromDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showFromDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (showToDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = toDateMillis)
        DatePickerDialog(
            onDismissRequest = { showToDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { toDateMillis = it }
                        showToDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showToDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
private fun DatePresetTile(
    preset: ExpenseDatePreset,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (isSelected) PvosExpenseColors.IndigoSoftBg else PvosExpenseColors.PageBackground,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) PvosExpenseColors.IndigoPrimary else PvosExpenseColors.CardBorder
        ),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("date_preset_tile_${preset.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DateRange,
                    contentDescription = preset.label,
                    tint = if (isSelected) PvosExpenseColors.IndigoPrimary else PvosExpenseColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = preset.label,
                    color = if (isSelected) PvosExpenseColors.IndigoPrimary else PvosExpenseColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                )
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = PvosExpenseColors.IndigoPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Screen A4 — Choose Category Bottom Sheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChooseExpenseCategoryBottomSheet(
    onDismiss: () -> Unit,
    onSelectCategory: (ExpensePrimaryCategory) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PvosExpenseColors.CardBackground,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("choose_category_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Spacer(modifier = Modifier.width(24.dp))
                Text(
                    text = "Choose Category",
                    color = PvosExpenseColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = PvosExpenseColors.TextSecondary
                    )
                }
            }

            ExpensePrimaryCategory.entries.forEach { category ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectCategory(category) }
                        .testTag("choose_category_option_${category.name.lowercase()}"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (category == ExpensePrimaryCategory.SHOP_EXPENSE) {
                            PvosExpenseColors.IndigoSoftBg.copy(alpha = 0.55f)
                        } else {
                            PvosExpenseColors.PageBackground
                        }
                    ),
                    border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExpenseCategoryIconBox(category = category, size = 44.dp, iconSize = 22.dp)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = category.displayName,
                                color = PvosExpenseColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = category.subtitle,
                                color = PvosExpenseColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Select",
                            tint = PvosExpenseColors.TextMuted
                        )
                    }
                }
            }
        }
    }
}

/**
 * Screen B4 — Search & Advanced Filters Bottom Sheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchAndAdvancedFilterBottomSheet(
    currentFilter: ExpenseFilterState,
    vendors: List<ExpenseVendorEntity>,
    onDismiss: () -> Unit,
    onReset: () -> Unit,
    onApply: (ExpenseFilterState) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var searchQuery by remember { mutableStateOf(currentFilter.searchQuery) }
    var datePreset by remember { mutableStateOf(currentFilter.datePreset) }
    var selectedCategory by remember { mutableStateOf(currentFilter.selectedCategory) }
    var selectedStatus by remember { mutableStateOf(currentFilter.selectedStatus) }
    var selectedMethod by remember { mutableStateOf(currentFilter.selectedPaymentMethod) }
    var selectedVendor by remember { mutableStateOf(currentFilter.selectedVendor) }
    var sortOption by remember { mutableStateOf(currentFilter.sortOption) }

    var showCategoryDropdown by remember { mutableStateOf(false) }
    var showStatusDropdown by remember { mutableStateOf(false) }
    var showMethodDropdown by remember { mutableStateOf(false) }
    var showVendorDropdown by remember { mutableStateOf(false) }
    var showSortDropdown by remember { mutableStateOf(false) }
    var showPresetDropdown by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PvosExpenseColors.CardBackground,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("search_and_filter_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Spacer(modifier = Modifier.width(24.dp))
                Text(
                    text = "Search & Filter",
                    color = PvosExpenseColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = PvosExpenseColors.TextSecondary
                    )
                }
            }

            // Search
            Text(
                text = "Search",
                color = PvosExpenseColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search by vendor, description, or amount", fontSize = 13.sp) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = PvosExpenseColors.TextMuted
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PvosExpenseColors.IndigoPrimary,
                    unfocusedBorderColor = PvosExpenseColors.CardBorder,
                    focusedContainerColor = PvosExpenseColors.PageBackground,
                    unfocusedContainerColor = PvosExpenseColors.PageBackground
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_filter_query_input")
            )

            // Date Range Selector
            FilterDropdownRow(
                label = "Date Range",
                selectedText = datePreset.label,
                expanded = showPresetDropdown,
                onExpandChange = { showPresetDropdown = it }
            ) {
                ExpenseDatePreset.entries.forEach { preset ->
                    DropdownMenuItem(
                        text = { Text(preset.label) },
                        onClick = {
                            datePreset = preset
                            showPresetDropdown = false
                        }
                    )
                }
            }

            // Category Filter
            FilterDropdownRow(
                label = "Category",
                selectedText = selectedCategory?.displayName ?: "All Categories",
                expanded = showCategoryDropdown,
                onExpandChange = { showCategoryDropdown = it }
            ) {
                DropdownMenuItem(
                    text = { Text("All Categories") },
                    onClick = {
                        selectedCategory = null
                        showCategoryDropdown = false
                    }
                )
                ExpensePrimaryCategory.entries.forEach { cat ->
                    DropdownMenuItem(
                        text = { Text(cat.displayName) },
                        onClick = {
                            selectedCategory = cat
                            showCategoryDropdown = false
                        }
                    )
                }
            }

            // Status Filter
            FilterDropdownRow(
                label = "Status",
                selectedText = selectedStatus?.displayLabel ?: "All Status",
                expanded = showStatusDropdown,
                onExpandChange = { showStatusDropdown = it }
            ) {
                DropdownMenuItem(
                    text = { Text("All Status") },
                    onClick = {
                        selectedStatus = null
                        showStatusDropdown = false
                    }
                )
                listOf(
                    ExpensePaymentStatus.PAID,
                    ExpensePaymentStatus.PARTIALLY_PAID,
                    ExpensePaymentStatus.DUE
                ).forEach { st ->
                    DropdownMenuItem(
                        text = { Text(st.displayLabel) },
                        onClick = {
                            selectedStatus = st
                            showStatusDropdown = false
                        }
                    )
                }
            }

            // Payment Method Filter
            FilterDropdownRow(
                label = "Payment Method",
                selectedText = selectedMethod?.displayName ?: "All Methods",
                expanded = showMethodDropdown,
                onExpandChange = { showMethodDropdown = it }
            ) {
                DropdownMenuItem(
                    text = { Text("All Methods") },
                    onClick = {
                        selectedMethod = null
                        showMethodDropdown = false
                    }
                )
                ExpensePaymentMethod.entries.forEach { m ->
                    DropdownMenuItem(
                        text = { Text(m.displayName) },
                        onClick = {
                            selectedMethod = m
                            showMethodDropdown = false
                        }
                    )
                }
            }

            // Vendor Filter
            FilterDropdownRow(
                label = "Vendor",
                selectedText = selectedVendor ?: "All Vendors",
                expanded = showVendorDropdown,
                onExpandChange = { showVendorDropdown = it }
            ) {
                DropdownMenuItem(
                    text = { Text("All Vendors") },
                    onClick = {
                        selectedVendor = null
                        showVendorDropdown = false
                    }
                )
                vendors.forEach { v ->
                    DropdownMenuItem(
                        text = { Text(v.name) },
                        onClick = {
                            selectedVendor = v.name
                            showVendorDropdown = false
                        }
                    )
                }
            }

            // Amount Sort
            FilterDropdownRow(
                label = "Amount Sort",
                selectedText = sortOption.label,
                expanded = showSortDropdown,
                onExpandChange = { showSortDropdown = it }
            ) {
                ExpenseSortOption.entries.forEach { opt ->
                    DropdownMenuItem(
                        text = { Text(opt.label) },
                        onClick = {
                            sortOption = opt
                            showSortDropdown = false
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onReset,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("search_filter_reset_button")
                ) {
                    Text(
                        text = "Reset",
                        color = PvosExpenseColors.TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = {
                        onApply(
                            currentFilter.copy(
                                searchQuery = searchQuery.trim(),
                                datePreset = datePreset,
                                selectedCategory = selectedCategory,
                                selectedStatus = selectedStatus,
                                selectedPaymentMethod = selectedMethod,
                                selectedVendor = selectedVendor,
                                sortOption = sortOption
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PvosExpenseColors.IndigoPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("search_filter_apply_button")
                ) {
                    Text(
                        text = "Apply",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterDropdownRow(
    label: String,
    selectedText: String,
    expanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    menuContent: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = PvosExpenseColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(0.42f)
        )

        Box(modifier = Modifier.weight(0.58f)) {
            Surface(
                color = PvosExpenseColors.PageBackground,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onExpandChange(true) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = selectedText,
                        color = PvosExpenseColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = label,
                        tint = PvosExpenseColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { onExpandChange(false) }
            ) {
                menuContent()
            }
        }
    }
}

/**
 * Screen A8 — Export Expenses Bottom Sheet (PDF | CSV | Share)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportExpensesBottomSheet(
    overviewData: ExpensesOverviewData,
    onDismiss: () -> Unit,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    onShareSummary: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PvosExpenseColors.CardBackground,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("export_expenses_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Export Expenses",
                        color = PvosExpenseColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Download or share expense report for the selected period (${overviewData.formattedDateRange}).",
                        color = PvosExpenseColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = PvosExpenseColors.TextSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ExportActionTile(
                    label = "PDF",
                    icon = Icons.Default.PictureAsPdf,
                    iconTint = PvosExpenseColors.DueRed,
                    iconBg = PvosExpenseColors.DueRedBg,
                    onClick = onExportPdf,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_pdf_button")
                )
                ExportActionTile(
                    label = "CSV",
                    icon = Icons.Default.TableChart,
                    iconTint = PvosExpenseColors.PaidGreen,
                    iconBg = PvosExpenseColors.PaidGreenBg,
                    onClick = onExportCsv,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_csv_button")
                )
                ExportActionTile(
                    label = "Share",
                    icon = Icons.Default.Share,
                    iconTint = PvosExpenseColors.IndigoPrimary,
                    iconBg = PvosExpenseColors.IndigoSoftBg,
                    onClick = onShareSummary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_share_button")
                )
            }
        }
    }
}

@Composable
private fun ExportActionTile(
    label: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = PvosExpenseColors.PageBackground,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = label,
                color = PvosExpenseColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
