package com.example.ui.screens.reports

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.export.BalanceSheetExporter
import com.example.data.model.BalanceSheetCollectionMix
import com.example.data.model.BalanceSheetDailyItem
import com.example.data.model.BalanceSheetMonthlyItem
import com.example.data.model.BalanceSheetPeriodMode
import com.example.data.model.BalanceSheetReportData
import com.example.data.model.BalanceSheetTransactionItem
import com.example.data.model.BalanceSheetTransactionType
import com.example.data.model.BalanceSheetYearlyMonthItem
import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.PurchaseEntity
import com.example.data.model.SaleWithItems
import com.example.data.repository.BalanceSheetEngine
import com.example.data.util.CurrencyFormatter
import com.example.ui.viewmodel.PosViewModel
import java.io.File
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Unified POS Theme Colors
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BalanceSheetReportScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val salesWithItems by viewModel.sales.collectAsStateWithLifecycle()
    val purchases by viewModel.purchases.collectAsStateWithLifecycle()
    val customerPayments by viewModel.customerPayments.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val selectedSaleDetail by viewModel.selectedSaleDetail.collectAsStateWithLifecycle()

    // 1. Period Mode State: Daily, Monthly, Yearly
    var periodMode by remember { mutableStateOf(BalanceSheetPeriodMode.DAILY) }

    // Date references
    val now = remember { System.currentTimeMillis() }
    var selectedDailyDateMillis by remember { mutableLongStateOf(now) }
    var selectedMonthYearCal by remember {
        val c = Calendar.getInstance().apply { timeInMillis = now }
        mutableStateOf(Pair(c.get(Calendar.YEAR), c.get(Calendar.MONTH)))
    }
    var selectedYear by remember {
        val c = Calendar.getInstance().apply { timeInMillis = now }
        mutableIntStateOf(c.get(Calendar.YEAR))
    }

    // Modal dialogs
    var showCustomDateDialog by remember { mutableStateOf(false) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var showYearPicker by remember { mutableStateOf(false) }
    var showDetailedReport by remember { mutableStateOf(false) }
    var detailedReportFilter by remember { mutableStateOf(BalanceSheetTransactionType.ALL) }
    var selectedExpenseDetail by remember { mutableStateOf<PurchaseEntity?>(null) }
    var selectedPaymentDetail by remember { mutableStateOf<CustomerPaymentEntity?>(null) }

    // Expanded states
    var expandedDailyDateMillis by remember { mutableStateOf<Long?>(null) }
    var expandedMonthKey by remember { mutableStateOf<String?>(null) }

    // Compute period bounds based on selected mode
    val (startTime, endTime, periodLabel, formattedRange, prevStart, prevEnd, prevLabel) = remember(
        periodMode,
        selectedDailyDateMillis,
        selectedMonthYearCal,
        selectedYear
    ) {
        val dayFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)
        val monthFormat = SimpleDateFormat("MMMM yyyy", Locale.US)
        val cal = Calendar.getInstance()

        when (periodMode) {
            BalanceSheetPeriodMode.DAILY -> {
                cal.timeInMillis = selectedDailyDateMillis
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val s = cal.timeInMillis

                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val e = cal.timeInMillis
                val label = dayFormat.format(Date(s))

                // Previous day
                val pStart = s - 86400000L
                val pEnd = e - 86400000L
                Septuple(s, e, label, label, pStart, pEnd, "previous day")
            }
            BalanceSheetPeriodMode.MONTHLY -> {
                cal.set(Calendar.YEAR, selectedMonthYearCal.first)
                cal.set(Calendar.MONTH, selectedMonthYearCal.second)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val s = cal.timeInMillis

                val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                cal.set(Calendar.DAY_OF_MONTH, maxDay)
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val e = cal.timeInMillis

                val label = monthFormat.format(Date(s))
                val rangeStr = "${dayFormat.format(Date(s))} – ${dayFormat.format(Date(e))}"

                // Previous month
                val prevCal = (cal.clone() as Calendar).apply {
                    add(Calendar.MONTH, -1)
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val pStart = prevCal.timeInMillis
                val pMaxDay = prevCal.getActualMaximum(Calendar.DAY_OF_MONTH)
                prevCal.set(Calendar.DAY_OF_MONTH, pMaxDay)
                prevCal.set(Calendar.HOUR_OF_DAY, 23)
                prevCal.set(Calendar.MINUTE, 59)
                prevCal.set(Calendar.SECOND, 59)
                prevCal.set(Calendar.MILLISECOND, 999)
                val pEnd = prevCal.timeInMillis

                Septuple(s, e, label, rangeStr, pStart, pEnd, "previous month")
            }
            BalanceSheetPeriodMode.YEARLY -> {
                cal.set(Calendar.YEAR, selectedYear)
                cal.set(Calendar.MONTH, Calendar.JANUARY)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val s = cal.timeInMillis

                cal.set(Calendar.MONTH, Calendar.DECEMBER)
                cal.set(Calendar.DAY_OF_MONTH, 31)
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val e = cal.timeInMillis

                val label = selectedYear.toString()
                val rangeStr = "01 Jan $selectedYear – 31 Dec $selectedYear"

                // Previous year
                val prevCal = (cal.clone() as Calendar).apply {
                    add(Calendar.YEAR, -1)
                    set(Calendar.MONTH, Calendar.JANUARY)
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val pStart = prevCal.timeInMillis
                prevCal.set(Calendar.MONTH, Calendar.DECEMBER)
                prevCal.set(Calendar.DAY_OF_MONTH, 31)
                prevCal.set(Calendar.HOUR_OF_DAY, 23)
                prevCal.set(Calendar.MINUTE, 59)
                prevCal.set(Calendar.SECOND, 59)
                prevCal.set(Calendar.MILLISECOND, 999)
                val pEnd = prevCal.timeInMillis

                Septuple(s, e, label, rangeStr, pStart, pEnd, "previous year")
            }
        }
    }

    // Generate Balance Sheet Report Data
    val reportData = remember(
        salesWithItems,
        purchases,
        customerPayments,
        periodMode,
        startTime,
        endTime,
        periodLabel,
        formattedRange,
        prevStart,
        prevEnd,
        prevLabel
    ) {
        BalanceSheetEngine.calculateBalanceSheet(
            salesWithItems = salesWithItems,
            purchases = purchases,
            customerPayments = customerPayments,
            periodMode = periodMode,
            startTime = startTime,
            endTime = endTime,
            periodLabel = periodLabel,
            formattedDateRange = formattedRange,
            previousPeriodStartTime = prevStart,
            previousPeriodEndTime = prevEnd,
            previousPeriodLabel = prevLabel
        )
    }

    // Back handling hierarchy: modals -> detailed report -> parent back
    BackHandler {
        when {
            selectedSaleDetail != null -> viewModel.selectSaleDetail(null)
            selectedExpenseDetail != null -> selectedExpenseDetail = null
            selectedPaymentDetail != null -> selectedPaymentDetail = null
            showDetailedReport -> showDetailedReport = false
            else -> onBack()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PageBg)
            .testTag("balance_sheet_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // =================================================================
            // 2. SCREEN TITLE & OVERFLOW
            // =================================================================
            BalanceSheetHeader(
                onBack = onBack,
                onExportCsv = {
                    try {
                        val exportDir = File(context.filesDir, "reports").apply { mkdirs() }
                        val file = File(exportDir, "Balance_Sheet_${System.currentTimeMillis()}.csv")
                        BalanceSheetExporter.generateBalanceSheetCsv(
                            data = reportData,
                            storeName = settings.storeName.ifBlank { "POS Store" },
                            storeGstin = settings.taxId,
                            targetFile = file
                        )
                        viewModel.showCustomSnackbar("Balance Sheet exported to ${file.name}")
                    } catch (e: Exception) {
                        viewModel.showCustomSnackbar("Export failed: ${e.message}")
                    }
                },
                onExportPdf = {
                    try {
                        val exportDir = File(context.filesDir, "reports").apply { mkdirs() }
                        val file = File(exportDir, "Balance_Sheet_${System.currentTimeMillis()}.pdf")
                        BalanceSheetExporter.generateBalanceSheetPdf(
                            data = reportData,
                            storeName = settings.storeName.ifBlank { "POS Store" },
                            storeGstin = settings.taxId,
                            targetFile = file
                        )
                        viewModel.showCustomSnackbar("PDF exported to ${file.name}")
                    } catch (e: Exception) {
                        viewModel.showCustomSnackbar("PDF Export failed: ${e.message}")
                    }
                },
                onShare = {
                    try {
                        val exportDir = File(context.filesDir, "reports").apply { mkdirs() }
                        val file = File(exportDir, "Balance_Sheet_${System.currentTimeMillis()}.pdf")
                        BalanceSheetExporter.generateBalanceSheetPdf(
                            data = reportData,
                            storeName = settings.storeName.ifBlank { "POS Store" },
                            storeGstin = settings.taxId,
                            targetFile = file
                        )
                        val shareIntent = BalanceSheetExporter.createShareIntent(
                            context = context,
                            file = file,
                            mimeType = "application/pdf",
                            subject = "Balance Sheet Report - ${reportData.periodLabel}"
                        )
                        context.startActivity(Intent.createChooser(shareIntent, "Share Balance Sheet"))
                    } catch (e: Exception) {
                        viewModel.showCustomSnackbar("Share failed: ${e.message}")
                    }
                }
            )

            // =================================================================
            // 3. PRIMARY PERIOD MODE (Segmented Selector: Daily | Monthly | Yearly)
            // =================================================================
            PeriodModeSegmentedSelector(
                selectedMode = periodMode,
                onModeSelected = { newMode ->
                    periodMode = newMode
                    expandedDailyDateMillis = null
                    expandedMonthKey = null
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // =================================================================
            // 4. PERIOD SELECTION CONTROLS (Intelligent according to mode)
            // =================================================================
            PeriodNavigator(
                periodMode = periodMode,
                periodLabel = periodLabel,
                formattedRange = formattedRange,
                onPrevious = {
                    val cal = Calendar.getInstance()
                    when (periodMode) {
                        BalanceSheetPeriodMode.DAILY -> {
                            cal.timeInMillis = selectedDailyDateMillis
                            cal.add(Calendar.DAY_OF_YEAR, -1)
                            selectedDailyDateMillis = cal.timeInMillis
                        }
                        BalanceSheetPeriodMode.MONTHLY -> {
                            var y = selectedMonthYearCal.first
                            var m = selectedMonthYearCal.second - 1
                            if (m < 0) {
                                m = 11
                                y -= 1
                            }
                            selectedMonthYearCal = Pair(y, m)
                        }
                        BalanceSheetPeriodMode.YEARLY -> {
                            selectedYear -= 1
                        }
                    }
                },
                onNext = {
                    val cal = Calendar.getInstance()
                    when (periodMode) {
                        BalanceSheetPeriodMode.DAILY -> {
                            cal.timeInMillis = selectedDailyDateMillis
                            cal.add(Calendar.DAY_OF_YEAR, 1)
                            selectedDailyDateMillis = cal.timeInMillis
                        }
                        BalanceSheetPeriodMode.MONTHLY -> {
                            var y = selectedMonthYearCal.first
                            var m = selectedMonthYearCal.second + 1
                            if (m > 11) {
                                m = 0
                                y += 1
                            }
                            selectedMonthYearCal = Pair(y, m)
                        }
                        BalanceSheetPeriodMode.YEARLY -> {
                            selectedYear += 1
                        }
                    }
                },
                onOpenPicker = {
                    when (periodMode) {
                        BalanceSheetPeriodMode.DAILY -> showCustomDateDialog = true
                        BalanceSheetPeriodMode.MONTHLY -> showMonthPicker = true
                        BalanceSheetPeriodMode.YEARLY -> showYearPicker = true
                    }
                }
            )

            Spacer(modifier = Modifier.height(14.dp))

            // =================================================================
            // 5. TOP SUMMARY — CLEAN 2 × 2 KPI GRID
            // =================================================================
            BalanceSheetKpiSection(reportData = reportData)

            Spacer(modifier = Modifier.height(12.dp))

            // =================================================================
            // 6. SECONDARY SUMMARY (Compact & Expandable)
            // =================================================================
            SecondarySummaryCard(
                secondary = reportData.secondary,
                onViewDetails = { showDetailedReport = true }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // =================================================================
            // 17. EMPTY STATE OR MODE-SPECIFIC BODY
            // =================================================================
            if (!reportData.hasData) {
                BalanceSheetEmptyState(
                    onChangePeriod = {
                        periodMode = BalanceSheetPeriodMode.MONTHLY
                    }
                )
            } else {
                when (periodMode) {
                    // =========================================================
                    // 7. DAILY MODE: Chronological date cards
                    // =========================================================
                    BalanceSheetPeriodMode.DAILY -> {
                        DailyModeSection(
                            dailyItems = reportData.dailyItems,
                            expandedDateMillis = expandedDailyDateMillis,
                            onToggleExpand = { dMillis ->
                                expandedDailyDateMillis = if (expandedDailyDateMillis == dMillis) null else dMillis
                            },
                            onViewDetailed = { showDetailedReport = true }
                        )
                    }

                    // =========================================================
                    // 8. MONTHLY MODE: Monthly breakdown cards
                    // =========================================================
                    BalanceSheetPeriodMode.MONTHLY -> {
                        MonthlyModeSection(
                            monthlyItems = reportData.monthlyItems,
                            expandedKey = expandedMonthKey,
                            onToggleExpand = { key ->
                                expandedMonthKey = if (expandedMonthKey == key) null else key
                            },
                            onDrillDownDaily = { item ->
                                val c = Calendar.getInstance().apply {
                                    set(Calendar.YEAR, item.year)
                                    set(Calendar.MONTH, item.month)
                                    set(Calendar.DAY_OF_MONTH, 1)
                                }
                                selectedDailyDateMillis = c.timeInMillis
                                periodMode = BalanceSheetPeriodMode.DAILY
                            },
                            onViewDetailed = { showDetailedReport = true }
                        )
                    }

                    // =========================================================
                    // 9. YEARLY MODE: Month breakdown & compact trend
                    // =========================================================
                    BalanceSheetPeriodMode.YEARLY -> {
                        YearlyModeSection(
                            selectedYear = selectedYear,
                            yearlyMonths = reportData.yearlyMonthItems,
                            onMonthClick = { mItem ->
                                selectedMonthYearCal = Pair(selectedYear, mItem.monthIndex)
                                periodMode = BalanceSheetPeriodMode.MONTHLY
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(100.dp))
        }

        // =====================================================================
        // 10 & 11. DETAILED REPORT (FULL BOTTOM SHEET / MODAL)
        // =====================================================================
        if (showDetailedReport) {
            BalanceSheetDetailedReportModal(
                reportData = reportData,
                currentFilter = detailedReportFilter,
                onFilterChange = { detailedReportFilter = it },
                onDismiss = { showDetailedReport = false },
                onSelectSale = { saleWithItems ->
                    viewModel.selectSaleDetail(saleWithItems)
                },
                onSelectExpense = { purchase ->
                    selectedExpenseDetail = purchase
                },
                onSelectPayment = { payment ->
                    selectedPaymentDetail = payment
                }
            )
        }

        // Selected bills open full-screen canonical InvoiceWithReturnsHost in PosMainContainer.

        // =====================================================================
        // EXPENSE DETAIL MODAL
        // =====================================================================
        if (selectedExpenseDetail != null) {
            ExpenseDetailModal(
                purchase = selectedExpenseDetail!!,
                currencySymbol = settings.currencySymbol.ifBlank { "₹" },
                onDismiss = { selectedExpenseDetail = null }
            )
        }

        // =====================================================================
        // CREDIT PAYMENT DETAIL MODAL
        // =====================================================================
        if (selectedPaymentDetail != null) {
            CreditPaymentDetailModal(
                payment = selectedPaymentDetail!!,
                currencySymbol = settings.currencySymbol.ifBlank { "₹" },
                onDismiss = { selectedPaymentDetail = null }
            )
        }

        // =====================================================================
        // MODERN DATE RANGE PICKER (For Daily Mode)
        // =====================================================================
        if (showCustomDateDialog) {
            ModernDateRangePickerModal(
                initialStartMillis = startTime,
                initialEndMillis = endTime,
                onDismiss = { showCustomDateDialog = false },
                onApply = { start, _ ->
                    selectedDailyDateMillis = start
                    showCustomDateDialog = false
                }
            )
        }

        // =====================================================================
        // MONTH SELECTOR MODAL (For Monthly Mode)
        // =====================================================================
        if (showMonthPicker) {
            MonthPickerModal(
                currentYear = selectedMonthYearCal.first,
                currentMonth = selectedMonthYearCal.second,
                onDismiss = { showMonthPicker = false },
                onSelect = { y, m ->
                    selectedMonthYearCal = Pair(y, m)
                    showMonthPicker = false
                }
            )
        }

        // =====================================================================
        // YEAR SELECTOR MODAL (For Yearly Mode)
        // =====================================================================
        if (showYearPicker) {
            YearPickerModal(
                currentYear = selectedYear,
                onDismiss = { showYearPicker = false },
                onSelect = { y ->
                    selectedYear = y
                    showYearPicker = false
                }
            )
        }
    }
}

// =============================================================================
// 2. HEADER COMPONENT
// =============================================================================
@Composable
private fun BalanceSheetHeader(
    onBack: () -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    onShare: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF1F5F9),
                modifier = Modifier
                    .size(40.dp)
                    .clickable { onBack() }
                    .testTag("balance_sheet_back_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = DarkSlate,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column {
                Text(
                    text = "Balance Sheet",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkSlate
                )
                Text(
                    text = "Sales, expenses and cash position",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MutedSlate
                )
            }
        }

        // Overflow menu (Export PDF, CSV, Share)
        Box {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF1F5F9),
                modifier = Modifier
                    .size(40.dp)
                    .clickable { showMenu = true }
                    .testTag("balance_sheet_overflow_menu")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Options",
                        tint = DarkSlate,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false }
            ) {
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(Icons.Outlined.FileDownload, contentDescription = null, tint = PrimaryIndigo)
                    },
                    text = { Text("Export as PDF", color = DarkSlate, fontWeight = FontWeight.Medium) },
                    onClick = {
                        showMenu = false
                        onExportPdf()
                    },
                    modifier = Modifier.testTag("export_pdf_action")
                )
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = PrimaryIndigo)
                    },
                    text = { Text("Export as CSV", color = DarkSlate, fontWeight = FontWeight.Medium) },
                    onClick = {
                        showMenu = false
                        onExportCsv()
                    },
                    modifier = Modifier.testTag("export_csv_action")
                )
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(Icons.Outlined.Share, contentDescription = null, tint = MutedSlate)
                    },
                    text = { Text("Share Report", color = DarkSlate) },
                    onClick = {
                        showMenu = false
                        onShare()
                    },
                    modifier = Modifier.testTag("share_report_action")
                )
            }
        }
    }
}

// =============================================================================
// 3. PRIMARY PERIOD MODE SELECTOR (Segmented: Daily | Monthly | Yearly)
// =============================================================================
@Composable
private fun PeriodModeSegmentedSelector(
    selectedMode: BalanceSheetPeriodMode,
    onModeSelected: (BalanceSheetPeriodMode) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFF1F5F9),
        border = BorderStroke(1.dp, SubtleBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            BalanceSheetPeriodMode.entries.forEach { mode ->
                val isSelected = selectedMode == mode
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) PrimaryIndigo else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clickable { onModeSelected(mode) }
                        .testTag("period_mode_${mode.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp
                            ),
                            color = if (isSelected) Color.White else MutedSlate
                        )
                    }
                }
            }
        }
    }
}

// =============================================================================
// 4. PERIOD NAVIGATOR
// =============================================================================
@Composable
private fun PeriodNavigator(
    periodMode: BalanceSheetPeriodMode,
    periodLabel: String,
    formattedRange: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenPicker: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CardBg,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(44.dp)
            .testTag("period_navigator")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onPrevious,
                modifier = Modifier
                    .size(34.dp)
                    .testTag("period_nav_prev")
            ) {
                Icon(
                    imageVector = Icons.Default.ChevronLeft,
                    contentDescription = "Previous",
                    tint = DarkSlate,
                    modifier = Modifier.size(20.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onOpenPicker() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("period_nav_center")
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarMonth,
                    contentDescription = null,
                    tint = PrimaryIndigo,
                    modifier = Modifier.size(17.dp)
                )

                Text(
                    text = periodLabel,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkSlate
                )

                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Select",
                    tint = MutedSlate,
                    modifier = Modifier.size(16.dp)
                )
            }

            IconButton(
                onClick = onNext,
                modifier = Modifier
                    .size(34.dp)
                    .testTag("period_nav_next")
            ) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Next",
                    tint = DarkSlate,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

// =============================================================================
// 5. TOP SUMMARY — CLEAN 2 × 2 KPI GRID
// =============================================================================
@Composable
private fun BalanceSheetKpiSection(reportData: BalanceSheetReportData) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Row 1: Sales & Expenses
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiCard(
                title = "Sales",
                value = CurrencyFormatter.formatInr(reportData.kpi.sales.toDouble()),
                icon = Icons.Outlined.Receipt,
                iconTint = PrimaryIndigo,
                iconBg = IndigoLightBg,
                modifier = Modifier
                    .weight(1f)
                    .testTag("kpi_sales")
            )

            KpiCard(
                title = "Expenses",
                value = CurrencyFormatter.formatInr(reportData.kpi.expenses.toDouble()),
                icon = Icons.Outlined.TrendingDown,
                iconTint = DangerRed,
                iconBg = DangerRedLight,
                modifier = Modifier
                    .weight(1f)
                    .testTag("kpi_expenses")
            )
        }

        // Row 2: Cash Collected & Net Position
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiCard(
                title = "Cash Collected",
                value = CurrencyFormatter.formatInr(reportData.kpi.cashCollected.toDouble()),
                icon = Icons.Outlined.Payments,
                iconTint = SuccessGreen,
                iconBg = SuccessGreenLight,
                subtitle = "Actual money in",
                modifier = Modifier
                    .weight(1f)
                    .testTag("kpi_cash_collected")
            )

            val isNetPositive = reportData.kpi.netPosition >= BigDecimal.ZERO
            KpiCard(
                title = "Net Position",
                value = CurrencyFormatter.formatInr(reportData.kpi.netPosition.toDouble()),
                icon = if (isNetPositive) Icons.Outlined.TrendingUp else Icons.Outlined.TrendingDown,
                iconTint = if (isNetPositive) SuccessGreen else DangerRed,
                iconBg = if (isNetPositive) SuccessGreenLight else DangerRedLight,
                subtitle = "Sales - Expenses",
                modifier = Modifier
                    .weight(1f)
                    .testTag("kpi_net_position")
            )
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    iconBg: Color,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, SubtleBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MutedSlate
                )

                Surface(
                    shape = CircleShape,
                    color = iconBg,
                    modifier = Modifier.size(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = DarkSlate,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                    color = MutedSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// =============================================================================
// 6. SECONDARY SUMMARY (Compact & Expandable)
// =============================================================================
@Composable
private fun SecondarySummaryCard(
    secondary: com.example.data.model.BalanceSheetSecondarySummary,
    onViewDetails: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("secondary_summary_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, SubtleBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Operational Overview",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkSlate
                )

                Text(
                    text = "View Detailed Report >",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = PrimaryIndigo,
                    modifier = Modifier
                        .clickable { onViewDetails() }
                        .testTag("view_detailed_report_secondary_link")
                )
            }

            // 4 compact cells in a 2x2 or 4-row layout
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SecondaryMiniItem(
                    label = "Bills",
                    value = "${secondary.billCount} Bills",
                    modifier = Modifier.weight(1f)
                )
                SecondaryMiniItem(
                    label = "Outstanding",
                    value = CurrencyFormatter.formatInr(secondary.outstandingCredit.toDouble()),
                    valueColor = if (secondary.outstandingCredit > BigDecimal.ZERO) DangerRed else DarkSlate,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SecondaryMiniItem(
                    label = "Credit Collected",
                    value = CurrencyFormatter.formatInr(secondary.creditCollectedAmount.toDouble()),
                    valueColor = SuccessGreen,
                    modifier = Modifier.weight(1f)
                )
                SecondaryMiniItem(
                    label = "Discounts",
                    value = CurrencyFormatter.formatInr(secondary.totalDiscounts.toDouble()),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SecondaryMiniItem(
    label: String,
    value: String,
    valueColor: Color = DarkSlate,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = MutedSlate
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// =============================================================================
// 7. DAILY MODE SECTION
// =============================================================================
@Composable
private fun DailyModeSection(
    dailyItems: List<BalanceSheetDailyItem>,
    expandedDateMillis: Long?,
    onToggleExpand: (Long) -> Unit,
    onViewDetailed: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Daily Breakdown",
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            ),
            color = DarkSlate
        )

        dailyItems.forEach { item ->
            val isExpanded = expandedDateMillis == item.dateMillis
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onToggleExpand(item.dateMillis) }
                    .testTag("daily_card_${item.dateMillis}"),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, SubtleBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Header: Date & Chevron
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.formattedDate,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = DarkSlate
                        )

                        Icon(
                            imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isExpanded) "Collapse" else "Expand",
                            tint = MutedSlate,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // 3 columns: Sales, Expenses, Net
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sales", style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = MutedSlate)
                            Text(
                                text = CurrencyFormatter.formatInr(item.sales.toDouble()),
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                                color = DarkSlate,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text("Expenses", style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = MutedSlate)
                            Text(
                                text = CurrencyFormatter.formatInr(item.expenses.toDouble()),
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                                color = DangerRed,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text("Net", style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = MutedSlate)
                            Text(
                                text = CurrencyFormatter.formatInr(item.netPosition.toDouble()),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (item.netPosition >= BigDecimal.ZERO) SuccessGreen else DangerRed,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Expanded Section
                    if (isExpanded) {
                        HorizontalDivider(color = SubtleBorder, thickness = 0.8.dp)

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            DetailRow(label = "Bills", value = "${item.billCount}")
                            DetailRow(label = "Credit Sales", value = CurrencyFormatter.formatInr(item.creditSales.toDouble()))
                            DetailRow(label = "Credit Collected", value = CurrencyFormatter.formatInr(item.creditCollected.toDouble()), valueColor = SuccessGreen)
                            DetailRow(label = "Discounts", value = CurrencyFormatter.formatInr(item.discounts.toDouble()))

                            Spacer(modifier = Modifier.height(4.dp))

                            TextButton(
                                onClick = onViewDetailed,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(36.dp)
                                    .testTag("daily_card_view_detailed_${item.dateMillis}")
                            ) {
                                Text(
                                    text = "View Detailed Report >",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.5.sp
                                    ),
                                    color = PrimaryIndigo
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// 8. MONTHLY MODE SECTION
// =============================================================================
@Composable
private fun MonthlyModeSection(
    monthlyItems: List<BalanceSheetMonthlyItem>,
    expandedKey: String?,
    onToggleExpand: (String) -> Unit,
    onDrillDownDaily: (BalanceSheetMonthlyItem) -> Unit,
    onViewDetailed: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Monthly Breakdown",
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            ),
            color = DarkSlate
        )

        monthlyItems.forEach { item ->
            val key = "${item.year}-${item.month}"
            val isExpanded = expandedKey == key

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onToggleExpand(key) }
                    .testTag("monthly_card_$key"),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, SubtleBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Header: Month & Right Chevron
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.monthName,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = DarkSlate
                        )

                        Icon(
                            imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isExpanded) "Collapse" else "Expand",
                            tint = MutedSlate,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // 3 columns: Sales, Expenses, Net
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sales", style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = MutedSlate)
                            Text(
                                text = CurrencyFormatter.formatInr(item.sales.toDouble()),
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                                color = DarkSlate,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text("Expenses", style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = MutedSlate)
                            Text(
                                text = CurrencyFormatter.formatInr(item.expenses.toDouble()),
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                                color = DangerRed,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text("Net", style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = MutedSlate)
                            Text(
                                text = CurrencyFormatter.formatInr(item.netPosition.toDouble()),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (item.netPosition >= BigDecimal.ZERO) SuccessGreen else DangerRed,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Compact info subtitle
                    Text(
                        text = "${item.billCount} Bills · ${CurrencyFormatter.formatInr(item.outstandingCredit.toDouble())} Outstanding Credit",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = MutedSlate
                    )

                    // Expanded Section
                    if (isExpanded) {
                        HorizontalDivider(color = SubtleBorder, thickness = 0.8.dp)

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            DetailRow(label = "Cash Collected", value = CurrencyFormatter.formatInr(item.cashCollected.toDouble()))
                            DetailRow(label = "Credit Collected", value = CurrencyFormatter.formatInr(item.creditCollected.toDouble()), valueColor = SuccessGreen)
                            DetailRow(label = "Discounts", value = CurrencyFormatter.formatInr(item.discounts.toDouble()))

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onDrillDownDaily(item) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                        .testTag("monthly_drill_daily_$key")
                                ) {
                                    Text("Daily Breakdown", fontSize = 12.sp, maxLines = 1)
                                }

                                Button(
                                    onClick = onViewDetailed,
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                        .testTag("monthly_view_detailed_$key")
                                ) {
                                    Text("Detailed Report", fontSize = 12.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// 9. YEARLY MODE SECTION
// =============================================================================
@Composable
private fun YearlyModeSection(
    selectedYear: Int,
    yearlyMonths: List<BalanceSheetYearlyMonthItem>,
    onMonthClick: (BalanceSheetYearlyMonthItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "$selectedYear Month-by-Month",
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            ),
            color = DarkSlate
        )

        // Compact Monthly Trend Visualizer (Single clean visualization as per Section 9)
        val maxSales = yearlyMonths.maxOfOrNull { it.sales.toDouble() }?.takeIf { it > 0.0 } ?: 1.0
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = CardBg,
            border = BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Sales Trend ($selectedYear)",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = DarkSlate
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(70.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    yearlyMonths.forEach { m ->
                        val ratio = (m.sales.toDouble() / maxSales).toFloat().coerceIn(0.05f, 1f)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onMonthClick(m) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(14.dp)
                                    .height((50 * ratio).dp)
                                    .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                    .background(if (m.sales > BigDecimal.ZERO) PrimaryIndigo else Color(0xFFE2E8F0))
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = m.monthName.take(1),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                color = MutedSlate
                            )
                        }
                    }
                }
            }
        }

        // List of Month cards
        yearlyMonths.forEach { mItem ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CardBg,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onMonthClick(mItem) }
                    .testTag("yearly_month_card_${mItem.monthIndex}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mItem.monthName,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = DarkSlate
                        )
                        Text(
                            text = "${CurrencyFormatter.formatInr(mItem.sales.toDouble())} Sales · ${CurrencyFormatter.formatInr(mItem.expenses.toDouble())} Expenses",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = MutedSlate
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${CurrencyFormatter.formatInr(mItem.netPosition.toDouble())} Net",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (mItem.netPosition >= BigDecimal.ZERO) SuccessGreen else DangerRed
                        )

                        Icon(
                            imageVector = Icons.Default.KeyboardArrowRight,
                            contentDescription = "Open Month",
                            tint = MutedSlate,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

// =============================================================================
// 10 & 11. DETAILED REPORT MODAL
// =============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BalanceSheetDetailedReportModal(
    reportData: BalanceSheetReportData,
    currentFilter: BalanceSheetTransactionType,
    onFilterChange: (BalanceSheetTransactionType) -> Unit,
    onDismiss: () -> Unit,
    onSelectSale: (SaleWithItems) -> Unit,
    onSelectExpense: (PurchaseEntity) -> Unit,
    onSelectPayment: (CustomerPaymentEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val filteredTransactions = remember(reportData.transactions, currentFilter) {
        when (currentFilter) {
            BalanceSheetTransactionType.ALL -> reportData.transactions
            BalanceSheetTransactionType.SALES -> reportData.transactions.filter { it.type == BalanceSheetTransactionType.SALES }
            BalanceSheetTransactionType.EXPENSES -> reportData.transactions.filter { it.type == BalanceSheetTransactionType.EXPENSES }
            BalanceSheetTransactionType.CREDIT -> reportData.transactions.filter { it.type == BalanceSheetTransactionType.CREDIT }
            BalanceSheetTransactionType.COLLECTIONS -> reportData.transactions.filter { it.type == BalanceSheetTransactionType.COLLECTIONS }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardBg,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFCBD5E1))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp)
                .verticalScroll(rememberScrollState())
                .testTag("detailed_report_sheet")
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Detailed Report",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 19.sp,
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

                Surface(
                    shape = CircleShape,
                    color = Color(0xFFF1F5F9),
                    modifier = Modifier
                        .size(32.dp)
                        .clickable { onDismiss() }
                        .testTag("close_detailed_report")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = DarkSlate, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Summary Strip: Sales, Expenses, Credit Sales, Credit Collected
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryMiniItem(
                            label = "Sales",
                            value = CurrencyFormatter.formatInr(reportData.kpi.sales.toDouble()),
                            modifier = Modifier.weight(1f)
                        )
                        SecondaryMiniItem(
                            label = "Expenses",
                            value = CurrencyFormatter.formatInr(reportData.kpi.expenses.toDouble()),
                            valueColor = DangerRed,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryMiniItem(
                            label = "Credit Sales",
                            value = CurrencyFormatter.formatInr(reportData.secondary.creditSalesAmount.toDouble()),
                            modifier = Modifier.weight(1f)
                        )
                        SecondaryMiniItem(
                            label = "Credit Collected",
                            value = CurrencyFormatter.formatInr(reportData.secondary.creditCollectedAmount.toDouble()),
                            valueColor = SuccessGreen,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 15. Period Comparison (Subtle row as requested)
            if (reportData.comparison != null && reportData.comparison.salesDeltaPercentage != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = IndigoLightBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val isUp = reportData.comparison.isSalesPositive
                        Icon(
                            imageVector = if (isUp) Icons.Outlined.TrendingUp else Icons.Outlined.TrendingDown,
                            contentDescription = null,
                            tint = if (isUp) SuccessGreen else DangerRed,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Sales ${if (isUp) "↑" else "↓"} ${String.format(Locale.US, "%.1f%%", reportData.comparison.salesDeltaPercentage)} ${reportData.comparison.comparisonLabel}",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                            color = DarkSlate
                        )
                    }
                }
            }

            // 16. Top Expense Category Insight
            if (reportData.topExpenseCategory != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, Color(0xFFFECACA)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.Category, contentDescription = null, tint = DangerRed, modifier = Modifier.size(14.dp))
                        Text(
                            text = "Top Expense Category: ${reportData.topExpenseCategory.topCategoryName} · ${CurrencyFormatter.formatInr(reportData.topExpenseCategory.topCategoryAmount.toDouble())}",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                            color = Color(0xFF991B1B)
                        )
                    }
                }
            }

            // 14. Sales Collection Mix (Compact proportional bar)
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Sales Collection Mix",
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                color = DarkSlate
            )
            Spacer(modifier = Modifier.height(6.dp))

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val immRatio = (reportData.collectionMix.immediatePercentage / 100.0).toFloat().coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { immRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = PrimaryIndigo,
                        trackColor = Color(0xFFCBD5E1),
                        strokeCap = StrokeCap.Round
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "Immediate: ${CurrencyFormatter.formatInr(reportData.collectionMix.immediateSalesAmount.toDouble())} (${String.format(Locale.US, "%.1f%%", reportData.collectionMix.immediatePercentage)})",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = DarkSlate
                        )
                        Text(
                            text = "Credit: ${CurrencyFormatter.formatInr(reportData.collectionMix.creditSalesAmount.toDouble())} (${String.format(Locale.US, "%.1f%%", reportData.collectionMix.creditPercentage)})",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = MutedSlate
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Filter Chips: All | Sales | Expenses | Credit | Collections
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BalanceSheetTransactionType.entries.forEach { fType ->
                    val isSel = currentFilter == fType
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSel) PrimaryIndigo else Color(0xFFF1F5F9),
                        border = BorderStroke(1.dp, if (isSel) PrimaryIndigo else SubtleBorder),
                        modifier = Modifier
                            .clickable { onFilterChange(fType) }
                            .testTag("tx_filter_${fType.name.lowercase()}")
                    ) {
                        Text(
                            text = fType.label,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isSel) Color.White else MutedSlate,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Transaction Cards List
            if (filteredTransactions.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                        Text("No transactions found for this filter", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    filteredTransactions.forEach { tx ->
                        Card(
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = CardBg),
                            border = BorderStroke(1.dp, SubtleBorder),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    when (tx.type) {
                                        BalanceSheetTransactionType.SALES, BalanceSheetTransactionType.CREDIT -> {
                                            tx.originalSaleWithItems?.let { onSelectSale(it) }
                                        }
                                        BalanceSheetTransactionType.EXPENSES -> {
                                            tx.originalPurchase?.let { onSelectExpense(it) }
                                        }
                                        BalanceSheetTransactionType.COLLECTIONS -> {
                                            tx.originalPayment?.let { onSelectPayment(it) }
                                        }
                                        else -> {}
                                    }
                                }
                                .testTag("tx_item_${tx.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tx.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = DarkSlate,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = tx.subtitle,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                        color = MutedSlate,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = tx.categoryOrMethod,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = when (tx.type) {
                                            BalanceSheetTransactionType.SALES -> SuccessGreen
                                            BalanceSheetTransactionType.EXPENSES -> DangerRed
                                            BalanceSheetTransactionType.CREDIT -> PrimaryIndigo
                                            BalanceSheetTransactionType.COLLECTIONS -> Color(0xFF0284C7)
                                            else -> MutedSlate
                                        }
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (tx.isPositive) "+${CurrencyFormatter.formatInr(tx.amount.toDouble())}" else "-${CurrencyFormatter.formatInr(tx.amount.toDouble())}",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (tx.isPositive) SuccessGreen else DangerRed
                                    )

                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowRight,
                                        contentDescription = "Details",
                                        tint = MutedSlate,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}

// =============================================================================
// ORIGINAL INVOICE MODAL
// =============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OriginalInvoiceDetailModal(
    saleItem: SaleWithItems,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onPrintReceipt: (SaleWithItems) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dateFormat = SimpleDateFormat("dd MMM yyyy · hh:mm a", Locale.US)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardBg,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFCBD5E1))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState())
                .testTag("invoice_detail_modal")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Invoice Details",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate
                    )
                    Text(
                        text = saleItem.sale.receiptNumber,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = PrimaryIndigo
                    )
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = IndigoLightBg,
                    modifier = Modifier.padding(4.dp)
                ) {
                    Text(
                        text = saleItem.sale.paymentMethod,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = PrimaryIndigo,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(text = dateFormat.format(Date(saleItem.sale.timestamp)), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = DarkSlate)
                    Text(text = "Billed by ${saleItem.sale.cashierName.ifBlank { "Admin" }}", style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium), color = DarkSlate)
                    if (saleItem.sale.customerName.isNotBlank()) {
                        Text(text = "Customer: ${saleItem.sale.customerName}", style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = DarkSlate)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Items",
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                color = DarkSlate
            )

            Spacer(modifier = Modifier.height(6.dp))

            if (saleItem.items.isEmpty()) {
                Text("Item details recorded in ledger.", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
            } else {
                saleItem.items.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = item.productName, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium), color = DarkSlate)
                            Text(text = "${item.quantity} × $currencySymbol${String.format(Locale.US, "%.2f", item.unitPrice)}", style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp), color = MutedSlate)
                        }
                        Text(
                            text = "$currencySymbol${String.format(Locale.US, "%.2f", item.totalPrice)}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                            color = DarkSlate
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = SubtleBorder)

            DetailRow(label = "Subtotal", value = "$currencySymbol${String.format(Locale.US, "%.2f", saleItem.sale.subtotal)}")
            if (saleItem.sale.discountAmount > 0) {
                DetailRow(label = "Discount", value = "-$currencySymbol${String.format(Locale.US, "%.2f", saleItem.sale.discountAmount)}", valueColor = DangerRed)
            }
            DetailRow(label = "Tax (${saleItem.sale.taxRate}%)", value = "$currencySymbol${String.format(Locale.US, "%.2f", saleItem.sale.taxAmount)}")
            DetailRow(label = "Total Charged", value = CurrencyFormatter.formatInr(saleItem.sale.totalAmount), valueColor = PrimaryIndigo, isBold = true)

            Spacer(modifier = Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { onPrintReceipt(saleItem) }, modifier = Modifier.weight(1f).height(42.dp)) {
                    Text("View Receipt", maxLines = 1)
                }
                Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo), modifier = Modifier.weight(1f).height(42.dp)) {
                    Text("Done", maxLines = 1)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

// =============================================================================
// EXPENSE DETAIL MODAL
// =============================================================================
@Composable
private fun ExpenseDetailModal(
    purchase: PurchaseEntity,
    currencySymbol: String,
    onDismiss: () -> Unit
) {
    val dateFormat = SimpleDateFormat("dd MMM yyyy · hh:mm a", Locale.US)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CardBg,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("expense_detail_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Expense Details",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                            color = DarkSlate
                        )
                        Text(
                            text = purchase.purchaseNumber,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                            color = DangerRed
                        )
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = MutedSlate)
                    }
                }

                HorizontalDivider(color = SubtleBorder)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DetailRow(label = "Supplier / Payee", value = purchase.supplierName.ifBlank { "Metro Supplies" })
                    if (purchase.supplierGstin.isNotBlank()) {
                        DetailRow(label = "Supplier GSTIN", value = purchase.supplierGstin)
                    }
                    DetailRow(label = "Date & Time", value = dateFormat.format(Date(purchase.invoiceDate)))
                    DetailRow(label = "Category / Notes", value = purchase.notes.ifBlank { "General Business Expense" })
                    DetailRow(label = "Taxable Amount", value = "$currencySymbol${String.format(Locale.US, "%.2f", purchase.taxableAmount)}")
                    DetailRow(label = "Tax Paid", value = "$currencySymbol${String.format(Locale.US, "%.2f", purchase.totalTax)}")
                    DetailRow(
                        label = "Total Expense Amount",
                        value = CurrencyFormatter.formatInr(purchase.totalAmount),
                        valueColor = DangerRed,
                        isBold = true
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                ) {
                    Text("Close")
                }
            }
        }
    }
}

// =============================================================================
// CREDIT PAYMENT DETAIL MODAL
// =============================================================================
@Composable
private fun CreditPaymentDetailModal(
    payment: CustomerPaymentEntity,
    currencySymbol: String,
    onDismiss: () -> Unit
) {
    val dateFormat = SimpleDateFormat("dd MMM yyyy · hh:mm a", Locale.US)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CardBg,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("payment_detail_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Credit Settlement",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                            color = DarkSlate
                        )
                        Text(
                            text = payment.paymentNumber,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                            color = SuccessGreen
                        )
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = MutedSlate)
                    }
                }

                HorizontalDivider(color = SubtleBorder)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DetailRow(label = "Customer Name", value = payment.customerName.ifBlank { "Customer" })
                    DetailRow(label = "Payment Method", value = payment.paymentMethod)
                    DetailRow(label = "Date & Time", value = dateFormat.format(Date(payment.timestamp)))
                    DetailRow(label = "Received By", value = payment.receivedBy.ifBlank { "Staff" })
                    if (payment.referenceBillNumber.isNotBlank()) {
                        DetailRow(label = "Applied to Bill", value = "#${payment.referenceBillNumber}")
                    }
                    DetailRow(
                        label = "Amount Collected",
                        value = CurrencyFormatter.formatInr(payment.amount),
                        valueColor = SuccessGreen,
                        isBold = true
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                ) {
                    Text("Close")
                }
            }
        }
    }
}

// =============================================================================
// MONTH PICKER MODAL
// =============================================================================
@Composable
private fun MonthPickerModal(
    currentYear: Int,
    currentMonth: Int,
    onDismiss: () -> Unit,
    onSelect: (year: Int, month: Int) -> Unit
) {
    var year by remember { mutableIntStateOf(currentYear) }
    val months = remember {
        listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CardBg,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("month_picker_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Year Navigator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { year -= 1 }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Prev Year", tint = DarkSlate)
                    }

                    Text(text = "$year", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)

                    IconButton(onClick = { year += 1 }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Next Year", tint = DarkSlate)
                    }
                }

                HorizontalDivider(color = SubtleBorder)

                // 12 Months Grid
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(12) { mIdx ->
                        val isSel = (year == currentYear && mIdx == currentMonth)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSel) PrimaryIndigo else Color(0xFFF1F5F9),
                            modifier = Modifier
                                .height(38.dp)
                                .clickable { onSelect(year, mIdx) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = months[mIdx].take(3),
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isSel) Color.White else DarkSlate
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                ) {
                    Text("Cancel", color = DarkSlate)
                }
            }
        }
    }
}

// =============================================================================
// YEAR PICKER MODAL
// =============================================================================
@Composable
private fun YearPickerModal(
    currentYear: Int,
    onDismiss: () -> Unit,
    onSelect: (year: Int) -> Unit
) {
    val years = remember { (2022..2030).toList() }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CardBg,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("year_picker_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Select Year",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DarkSlate
                )

                HorizontalDivider(color = SubtleBorder)

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(years) { y ->
                        val isSel = y == currentYear
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSel) PrimaryIndigo else Color(0xFFF1F5F9),
                            modifier = Modifier
                                .height(38.dp)
                                .clickable { onSelect(y) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "$y",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isSel) Color.White else DarkSlate
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                ) {
                    Text("Cancel", color = DarkSlate)
                }
            }
        }
    }
}

// =============================================================================
// MODERN DATE RANGE PICKER MODAL (Reused Architecture from Staff Report)
// =============================================================================
@Composable
private fun ModernDateRangePickerModal(
    initialStartMillis: Long,
    initialEndMillis: Long,
    onDismiss: () -> Unit,
    onApply: (start: Long, end: Long) -> Unit
) {
    val dayFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }
    val monthYearFormat = remember { SimpleDateFormat("MMMM yyyy", Locale.US) }

    var displayedMonthCal by remember {
        val c = Calendar.getInstance().apply { timeInMillis = initialStartMillis }
        c.set(Calendar.DAY_OF_MONTH, 1)
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        mutableStateOf(c)
    }

    var startMillis by remember { mutableLongStateOf(initialStartMillis) }
    var endMillis by remember { mutableLongStateOf(initialEndMillis) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = CardBg,
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
                .testTag("modern_date_range_picker_modal")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Select Date",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        ),
                        color = DarkSlate
                    )

                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = MutedSlate)
                    }
                }

                // Selected Date Pill
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = IndigoLightBg,
                    border = BorderStroke(1.dp, Color(0xFFC7D2FE)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = dayFormat.format(Date(startMillis)),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = PrimaryIndigo,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }

                // Month Navigator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            val next = (displayedMonthCal.clone() as Calendar).apply {
                                add(Calendar.MONTH, -1)
                            }
                            displayedMonthCal = next
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Prev Month", tint = DarkSlate)
                    }

                    Text(
                        text = monthYearFormat.format(displayedMonthCal.time),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )

                    IconButton(
                        onClick = {
                            val next = (displayedMonthCal.clone() as Calendar).apply {
                                add(Calendar.MONTH, 1)
                            }
                            displayedMonthCal = next
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Next Month", tint = DarkSlate)
                    }
                }

                // Day of Week Headers
                val daysOfWeek = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    daysOfWeek.forEach { d ->
                        Text(
                            text = d,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                            color = MutedSlate,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Calendar Grid
                val monthDays = remember(displayedMonthCal) {
                    val c = (displayedMonthCal.clone() as Calendar)
                    val daysInMonth = c.getActualMaximum(Calendar.DAY_OF_MONTH)
                    c.set(Calendar.DAY_OF_MONTH, 1)
                    val firstDayOfWeek = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7
                    val list = mutableListOf<Long?>()
                    for (i in 0 until firstDayOfWeek) list.add(null)
                    for (d in 1..daysInMonth) {
                        c.set(Calendar.DAY_OF_MONTH, d)
                        list.add(c.timeInMillis)
                    }
                    list
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(7),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(monthDays) { dMillis ->
                        if (dMillis == null) {
                            Box(modifier = Modifier.aspectRatio(1f))
                        } else {
                            val dCal = Calendar.getInstance().apply { timeInMillis = dMillis }
                            val dayNum = dCal.get(Calendar.DAY_OF_MONTH)

                            val sCal = Calendar.getInstance().apply { timeInMillis = startMillis }
                            val isSelected = dCal.get(Calendar.YEAR) == sCal.get(Calendar.YEAR) &&
                                dCal.get(Calendar.DAY_OF_YEAR) == sCal.get(Calendar.DAY_OF_YEAR)

                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(CircleShape)
                                    .background(if (isSelected) PrimaryIndigo else Color.Transparent)
                                    .clickable {
                                        dCal.set(Calendar.HOUR_OF_DAY, 0)
                                        dCal.set(Calendar.MINUTE, 0)
                                        dCal.set(Calendar.SECOND, 0)
                                        dCal.set(Calendar.MILLISECOND, 0)
                                        startMillis = dCal.timeInMillis
                                        dCal.set(Calendar.HOUR_OF_DAY, 23)
                                        dCal.set(Calendar.MINUTE, 59)
                                        dCal.set(Calendar.SECOND, 59)
                                        dCal.set(Calendar.MILLISECOND, 999)
                                        endMillis = dCal.timeInMillis
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$dayNum",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) Color.White else DarkSlate
                                )
                            }
                        }
                    }
                }

                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Text("Cancel", maxLines = 1)
                    }

                    Button(
                        onClick = { onApply(startMillis, endMillis) },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("apply_date_picker_button")
                    ) {
                        Text("Apply", maxLines = 1)
                    }
                }
            }
        }
    }
}

// =============================================================================
// 17. EMPTY STATE COMPONENT
// =============================================================================
@Composable
private fun BalanceSheetEmptyState(
    onChangePeriod: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp)
            .testTag("balance_sheet_empty_state"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, SubtleBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFFF1F5F9),
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.AccountBalance,
                        contentDescription = null,
                        tint = MutedSlate,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Text(
                text = "No financial activity",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = DarkSlate,
                textAlign = TextAlign.Center
            )

            Text(
                text = "No completed sales or expenses were recorded for this period.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                color = MutedSlate,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onChangePeriod,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(40.dp)
                    .testTag("empty_change_period_button")
            ) {
                Text(
                    text = "Change Period",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                )
            }
        }
    }
}

// Utility Composable for Detail Rows
@Composable
private fun DetailRow(
    label: String,
    value: String,
    valueColor: Color = DarkSlate,
    isBold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = MutedSlate)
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

private data class Septuple<A, B, C, D, E, F, G>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E,
    val sixth: F,
    val seventh: G
)
