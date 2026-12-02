package com.example.ui.screens.reports

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Receipt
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
import com.example.data.export.StaffReportExporter
import com.example.data.model.SaleWithItems
import com.example.data.model.StaffBillItem
import com.example.data.model.StaffReportData
import com.example.data.model.StaffReportItem
import com.example.data.repository.StaffReportEngine
import com.example.data.util.CurrencyFormatter
import com.example.ui.viewmodel.PosViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Native App Color System (Matches existing POS reports)
private val PageBg = Color(0xFFF8FAFC)
private val CardBg = Color(0xFFFFFFFF)
private val PrimaryIndigo = Color(0xFF4F46E5)
private val IndigoLightBg = Color(0xFFEEF2FF)
private val DarkSlate = Color(0xFF0F172A)
private val MutedSlate = Color(0xFF64748B)
private val SubtleBorder = Color(0xFFE2E8F0)
private val SuccessGreen = Color(0xFF16A34A)
private val SuccessGreenLight = Color(0xFFDCFCE7)
private val WarningAmber = Color(0xFFD97706)
private val WarningAmberLight = Color(0xFFFEF3C7)
private val DangerRed = Color(0xFFDC2626)
private val DangerRedLight = Color(0xFFFEE2E2)

enum class StaffPeriodPreset {
    TODAY,
    SEVEN_DAYS,
    THIRTY_DAYS,
    CUSTOM
}

enum class StaffListFilter {
    ACTIVE_IN_PERIOD,
    ALL_STAFF
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffReportScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialTab: StaffReportViewTab = StaffReportViewTab.OVERVIEW
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val salesWithItems by viewModel.sales.collectAsStateWithLifecycle()
    val customerPayments by viewModel.customerPayments.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val selectedSaleDetail by viewModel.selectedSaleDetail.collectAsStateWithLifecycle()
    val configuredStaff by viewModel.configuredStaff.collectAsStateWithLifecycle()
    val staffAttendance by viewModel.staffAttendance.collectAsStateWithLifecycle()
    val staffPayroll by viewModel.staffPayroll.collectAsStateWithLifecycle()

    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }

    // Period state
    var selectedPreset by remember { mutableStateOf(StaffPeriodPreset.TODAY) }
    var customStartMillis by remember {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        mutableStateOf(cal.timeInMillis)
    }
    var customEndMillis by remember {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        mutableStateOf(cal.timeInMillis)
    }

    var showCustomDateDialog by remember { mutableStateOf(false) }
    var staffFilter by remember { mutableStateOf(StaffListFilter.ACTIVE_IN_PERIOD) }
    var showAllDistributionStaff by remember { mutableStateOf(false) }

    // Selected staff for drill-down
    var selectedStaffDetail by remember { mutableStateOf<StaffReportItem?>(null) }
    var showActivityDialog by remember { mutableStateOf<StaffReportItem?>(null) }
    var showCreditCollectionsDialog by remember { mutableStateOf<StaffReportItem?>(null) }

    // Compute period bounds
    val (startTime, endTime, periodLabel, formattedRange) = remember(
        selectedPreset,
        customStartMillis,
        customEndMillis
    ) {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        val dayFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)

        when (selectedPreset) {
            StaffPeriodPreset.TODAY -> {
                cal.timeInMillis = now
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
                val dateStr = dayFormat.format(Date(s))
                Quad(s, e, "Today", "$dateStr – $dateStr")
            }
            StaffPeriodPreset.SEVEN_DAYS -> {
                cal.timeInMillis = now
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val e = cal.timeInMillis
                cal.add(Calendar.DAY_OF_YEAR, -6)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val s = cal.timeInMillis
                Quad(s, e, "7 Days", "${dayFormat.format(Date(s))} – ${dayFormat.format(Date(e))}")
            }
            StaffPeriodPreset.THIRTY_DAYS -> {
                cal.timeInMillis = now
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val e = cal.timeInMillis
                cal.add(Calendar.DAY_OF_YEAR, -29)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val s = cal.timeInMillis
                Quad(s, e, "30 Days", "${dayFormat.format(Date(s))} – ${dayFormat.format(Date(e))}")
            }
            StaffPeriodPreset.CUSTOM -> {
                Quad(
                    customStartMillis,
                    customEndMillis,
                    "Custom",
                    "${dayFormat.format(Date(customStartMillis))} – ${dayFormat.format(Date(customEndMillis))}"
                )
            }
        }
    }

    // Generate Staff Report Data via Engine
    val reportData = remember(
        salesWithItems,
        customerPayments,
        configuredStaff,
        startTime,
        endTime,
        periodLabel,
        formattedRange
    ) {
        StaffReportEngine.generateStaffReport(
            salesWithItems = salesWithItems,
            customerPayments = customerPayments,
            startTime = startTime,
            endTime = endTime,
            periodLabel = periodLabel,
            formattedDateRange = formattedRange,
            configuredStaff = configuredStaff
        )
    }

    // Keep selected staff synced if data updates
    val currentSelectedStaff = remember(selectedStaffDetail, reportData) {
        if (selectedStaffDetail == null) null
        else reportData.allStaffList.find { it.staffId == selectedStaffDetail!!.staffId }
            ?: selectedStaffDetail
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PageBg)
            .testTag("staff_report_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // =================================================================
            // 1. STAFF REPORT HEADER
            // =================================================================
            StaffReportHeader(
                onBack = onBack,
                onExportCsv = {
                    try {
                        val exportDir = File(context.filesDir, "reports").apply { mkdirs() }
                        val file = File(exportDir, "Staff_Report_${System.currentTimeMillis()}.csv")
                        StaffReportExporter.generateStaffReportCsv(
                            data = reportData,
                            storeName = settings.storeName.ifBlank { "POS Store" },
                            storeGstin = settings.taxId,
                            targetFile = file
                        )
                        viewModel.showCustomSnackbar("Staff Report exported to ${file.name}")
                    } catch (e: Exception) {
                        viewModel.showCustomSnackbar("Export failed: ${e.message}")
                    }
                },
                onRefresh = {
                    viewModel.showCustomSnackbar("Staff Report refreshed")
                }
            )

            // =================================================================
            // 2. REPORT PERIOD SELECTOR
            // =================================================================
            StaffPeriodSelector(
                selectedPreset = selectedPreset,
                onPresetSelected = { selectedPreset = it },
                formattedRange = formattedRange,
                onOpenCalendarPicker = { showCustomDateDialog = true }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // =================================================================
            // 2.5 STAFF REPORT TABS ROW (Board S Screen 1)
            // =================================================================
            StaffReportTabsRow(
                selectedTab = activeTab,
                onTabSelected = { activeTab = it }
            )

            Spacer(modifier = Modifier.height(14.dp))

            when (activeTab) {
                StaffReportViewTab.OVERVIEW -> {
                    // =================================================================
                    // 15. EMPTY STATE OR REPORT CONTENT
                    // =================================================================
                    if (!reportData.hasData) {
                        StaffReportEmptyState(
                            onChangePeriod = {
                                selectedPreset = StaffPeriodPreset.THIRTY_DAYS
                            }
                        )
                    } else {
                        // =============================================================
                        // 3. OVERVIEW KPI SECTION (2 x 2 Grid)
                        // =============================================================
                        StaffKpiSection(reportData = reportData)

                        Spacer(modifier = Modifier.height(14.dp))

                        // =============================================================
                        // 4. STAFF REVENUE DISTRIBUTION
                        // =============================================================
                        StaffRevenueDistributionCard(
                            reportData = reportData,
                            showAllStaff = showAllDistributionStaff,
                            onToggleShowAll = { showAllDistributionStaff = !showAllDistributionStaff },
                            onStaffClick = { staff -> selectedStaffDetail = staff }
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // =============================================================
                        // 5. COMPACT STAFF INSIGHT (TWO EQUAL-WIDTH MINI CARDS)
                        // =============================================================
                        StaffCompactInsightRow(reportData = reportData)

                        Spacer(modifier = Modifier.height(16.dp))

                        // =============================================================
                        // 6 & 7. STAFF DETAILS LIST & FILTER
                        // =============================================================
                        StaffDetailsSection(
                            reportData = reportData,
                            currentFilter = staffFilter,
                            onFilterChange = { staffFilter = it },
                            onStaffClick = { staff -> selectedStaffDetail = staff }
                        )
                    }
                }

                StaffReportViewTab.ATTENDANCE -> {
                    // Board S Screen 3: Attendance
                    StaffAttendanceTabContent(
                        attendanceList = staffAttendance,
                        onClockIn = { id, name, role -> viewModel.clockInStaff(id, name, role) },
                        onClockOut = { id -> viewModel.clockOutStaff(id) }
                    )
                }

                StaffReportViewTab.PERFORMANCE -> {
                    if (!reportData.hasData) {
                        StaffReportEmptyState(onChangePeriod = { selectedPreset = StaffPeriodPreset.THIRTY_DAYS })
                    } else {
                        StaffDetailsSection(
                            reportData = reportData,
                            currentFilter = StaffListFilter.ALL_STAFF,
                            onFilterChange = {},
                            onStaffClick = { staff -> selectedStaffDetail = staff }
                        )
                    }
                }

                StaffReportViewTab.SALARY_ADVANCES -> {
                    // Board S Screen 4: Salary & Advances
                    StaffSalaryAdvancesTabContent(
                        payrollList = staffPayroll,
                        onDisburseSalary = { id, amt -> viewModel.recordStaffSalary(id, amt) }
                    )
                }
            }

            // Generous clearance above the persistent bottom navigation bar
            Spacer(modifier = Modifier.height(100.dp))
        }

        // =====================================================================
        // 8. STAFF DETAIL MODAL BOTTOM SHEET
        // =====================================================================
        if (currentSelectedStaff != null) {
            val staff = currentSelectedStaff
            StaffDetailModalSheet(
                staff = staff,
                onDismiss = { selectedStaffDetail = null },
                onBillClick = { bill ->
                    viewModel.selectSaleDetail(bill.originalSaleWithItems)
                },
                onViewCreditCollections = {
                    showCreditCollectionsDialog = staff
                },
                onViewActivity = {
                    showActivityDialog = staff
                }
            )
        }

        // Selected bills open full-screen canonical InvoiceWithReturnsHost in PosMainContainer.

        // =====================================================================
        // 1. MODERN CUSTOM DATE RANGE CALENDAR PICKER
        // =====================================================================
        if (showCustomDateDialog) {
            ModernDateRangePickerModal(
                initialStartMillis = customStartMillis,
                initialEndMillis = customEndMillis,
                onDismiss = { showCustomDateDialog = false },
                onApply = { start, end ->
                    customStartMillis = start
                    customEndMillis = end
                    selectedPreset = StaffPeriodPreset.CUSTOM
                    showCustomDateDialog = false
                }
            )
        }

        // =====================================================================
        // CREDIT COLLECTIONS DETAIL DIALOG
        // =====================================================================
        if (showCreditCollectionsDialog != null) {
            val staff = showCreditCollectionsDialog!!
            CreditCollectionsDialog(
                staff = staff,
                onDismiss = { showCreditCollectionsDialog = null }
            )
        }

        // =====================================================================
        // STAFF ACTIVITY / AUDIT DIALOG
        // =====================================================================
        if (showActivityDialog != null) {
            val staff = showActivityDialog!!
            StaffActivityDialog(
                staff = staff,
                onDismiss = { showActivityDialog = null }
            )
        }
    }
}

// =============================================================================
// 1. STAFF REPORT HEADER
// =============================================================================
@Composable
private fun StaffReportHeader(
    onBack: () -> Unit,
    onExportCsv: () -> Unit,
    onRefresh: () -> Unit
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
                    .testTag("report_back_button")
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
                    text = "Staff Report",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkSlate
                )
                Text(
                    text = "Sales by staff and bill activity",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MutedSlate
                )
            }
        }

        // Overflow / Export Actions
        Box {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF1F5F9),
                modifier = Modifier
                    .size(40.dp)
                    .clickable { showMenu = true }
                    .testTag("staff_report_menu_button")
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
                    text = { Text("Export as CSV", color = DarkSlate, fontWeight = FontWeight.Medium) },
                    onClick = {
                        showMenu = false
                        onExportCsv()
                    },
                    modifier = Modifier.testTag("export_staff_report_csv")
                )
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(Icons.Outlined.History, contentDescription = null, tint = MutedSlate)
                    },
                    text = { Text("Refresh Data", color = DarkSlate) },
                    onClick = {
                        showMenu = false
                        onRefresh()
                    }
                )
            }
        }
    }
}

// =============================================================================
// 2. REPORT PERIOD SELECTOR
// =============================================================================
@Composable
private fun StaffPeriodSelector(
    selectedPreset: StaffPeriodPreset,
    onPresetSelected: (StaffPeriodPreset) -> Unit,
    formattedRange: String,
    onOpenCalendarPicker: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Quick Filters row (Today, 7 Days, 30 Days, Custom)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val presets = listOf(
                Pair(StaffPeriodPreset.TODAY, "Today"),
                Pair(StaffPeriodPreset.SEVEN_DAYS, "7 Days"),
                Pair(StaffPeriodPreset.THIRTY_DAYS, "30 Days"),
                Pair(StaffPeriodPreset.CUSTOM, "Custom")
            )

            presets.forEach { (preset, label) ->
                val isSelected = selectedPreset == preset
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) PrimaryIndigo else CardBg,
                    border = BorderStroke(1.dp, if (isSelected) PrimaryIndigo else SubtleBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clickable {
                            if (preset == StaffPeriodPreset.CUSTOM) {
                                onOpenCalendarPicker()
                            } else {
                                onPresetSelected(preset)
                            }
                        }
                        .testTag("period_preset_${preset.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.5.sp
                            ),
                            color = if (isSelected) Color.White else DarkSlate
                        )
                    }
                }
            }
        }

        // Compact row displaying selected date range (Tapping also opens calendar picker)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = CardBg,
            border = BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clickable { onOpenCalendarPicker() }
                .testTag("staff_report_date_range_pill")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = "Date Range",
                        tint = PrimaryIndigo,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = formattedRange,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = DarkSlate
                    )
                }

                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Select Date",
                    tint = MutedSlate,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

// =============================================================================
// 3. OVERVIEW KPI SECTION (2 x 2 Grid)
// =============================================================================
@Composable
private fun StaffKpiSection(reportData: StaffReportData) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Row 1: Total Revenue & Total Bills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StaffKpiCard(
                title = "Total Revenue",
                value = CurrencyFormatter.formatInr(reportData.totalRevenue.toDouble()),
                icon = Icons.Outlined.AccountBalanceWallet,
                iconTint = PrimaryIndigo,
                iconBg = IndigoLightBg,
                modifier = Modifier
                    .weight(1f)
                    .testTag("kpi_total_revenue")
            )

            StaffKpiCard(
                title = "Total Bills",
                value = reportData.totalBills.toString(),
                icon = Icons.Outlined.Receipt,
                iconTint = SuccessGreen,
                iconBg = SuccessGreenLight,
                modifier = Modifier
                    .weight(1f)
                    .testTag("kpi_total_bills")
            )
        }

        // Row 2: Active Staff & Avg Bill Value
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StaffKpiCard(
                title = "Active Staff",
                value = reportData.activeStaffCount.toString(),
                icon = Icons.Outlined.Groups,
                iconTint = Color(0xFF0284C7),
                iconBg = Color(0xFFE0F2FE),
                modifier = Modifier
                    .weight(1f)
                    .testTag("kpi_active_staff")
            )

            StaffKpiCard(
                title = "Avg Bill Value",
                value = CurrencyFormatter.formatInr(reportData.avgBillValue.toDouble()),
                icon = Icons.Outlined.TrendingUp,
                iconTint = Color(0xFF7C3AED),
                iconBg = Color(0xFFF3E8FF),
                modifier = Modifier
                    .weight(1f)
                    .testTag("kpi_avg_bill")
            )
        }
    }
}

@Composable
private fun StaffKpiCard(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    iconBg: Color,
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
                    fontSize = 17.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = DarkSlate,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// =============================================================================
// 4. STAFF REVENUE DISTRIBUTION
// =============================================================================
@Composable
private fun StaffRevenueDistributionCard(
    reportData: StaffReportData,
    showAllStaff: Boolean,
    onToggleShowAll: () -> Unit,
    onStaffClick: (StaffReportItem) -> Unit
) {
    val activeStaff = reportData.activeStaffList
    val displayStaff = if (showAllStaff || activeStaff.size <= 4) activeStaff else activeStaff.take(4)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("staff_revenue_distribution_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, SubtleBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Revenue by Staff",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkSlate
                )

                Text(
                    text = "${reportData.activeStaffCount} Active",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = MutedSlate
                )
            }

            // Proportional horizontal bar list
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                displayStaff.forEach { staff ->
                    StaffDistributionRow(
                        staff = staff,
                        onClick = { onStaffClick(staff) }
                    )
                }
            }

            if (activeStaff.size > 4) {
                HorizontalDivider(color = SubtleBorder, thickness = 0.8.dp)

                TextButton(
                    onClick = onToggleShowAll,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .testTag("toggle_view_all_distribution_staff")
                ) {
                    Text(
                        text = if (showAllStaff) "Show Less" else "View All Staff (${activeStaff.size}) >",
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

@Composable
private fun StaffDistributionRow(
    staff: StaffReportItem,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(vertical = 3.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = staff.displayName,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = DarkSlate,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = CurrencyFormatter.formatInr(staff.totalRevenue.toDouble()),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkSlate
                )

                Text(
                    text = String.format(Locale.US, "%.1f%%", staff.revenueSharePercentage),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MutedSlate
                )
            }
        }

        // Proportional Progress Bar
        val progress = (staff.revenueSharePercentage / 100.0).toFloat().coerceIn(0.01f, 1f)
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = PrimaryIndigo,
            trackColor = Color(0xFFF1F5F9),
            strokeCap = StrokeCap.Round
        )
    }
}

// =============================================================================
// 5. COMPACT STAFF INSIGHT (TWO EQUAL-WIDTH MINI CARDS)
// =============================================================================
@Composable
private fun StaffCompactInsightRow(reportData: StaffReportData) {
    if (reportData.topRevenueStaffName == null && reportData.mostBillsStaffName == null) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Mini Card 1: Top Revenue
        Surface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFF8FAFC),
            border = BorderStroke(1.dp, SubtleBorder)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Top Revenue",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MutedSlate
                )
                Text(
                    text = reportData.topRevenueStaffName ?: "—",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = reportData.topRevenueStaffAmount?.let { CurrencyFormatter.formatInr(it.toDouble()) } ?: "—",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = PrimaryIndigo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Mini Card 2: Most Bills
        Surface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFF8FAFC),
            border = BorderStroke(1.dp, SubtleBorder)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Most Bills",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MutedSlate
                )
                Text(
                    text = reportData.mostBillsStaffName ?: "—",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = reportData.mostBillsStaffCount?.let { "$it ${if (it == 1) "bill" else "bills"}" } ?: "—",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = DarkSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// =============================================================================
// 6 & 7. STAFF DETAILS LIST & FILTER
// =============================================================================
@Composable
private fun StaffDetailsSection(
    reportData: StaffReportData,
    currentFilter: StaffListFilter,
    onFilterChange: (StaffListFilter) -> Unit,
    onStaffClick: (StaffReportItem) -> Unit
) {
    val staffList = when (currentFilter) {
        StaffListFilter.ACTIVE_IN_PERIOD -> reportData.activeStaffList
        StaffListFilter.ALL_STAFF -> reportData.allStaffList
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Section Title & Small Filter Chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = "Staff Details",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkSlate
                )
                Text(
                    text = "Bills handled in this period",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = MutedSlate
                )
            }

            // Compact Filter: Active in Period / All Staff
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StaffFilterChip(
                    text = "Active in Period",
                    isSelected = currentFilter == StaffListFilter.ACTIVE_IN_PERIOD,
                    onClick = { onFilterChange(StaffListFilter.ACTIVE_IN_PERIOD) },
                    testTag = "filter_active_staff"
                )

                StaffFilterChip(
                    text = "All Staff",
                    isSelected = currentFilter == StaffListFilter.ALL_STAFF,
                    onClick = { onFilterChange(StaffListFilter.ALL_STAFF) },
                    testTag = "filter_all_staff"
                )
            }
        }

        // Staff Cards List
        if (staffList.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = CardBg,
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No staff recorded in this category",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                staffList.forEach { staff ->
                    CompactStaffCard(
                        staff = staff,
                        onClick = { onStaffClick(staff) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StaffFilterChip(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isSelected) PrimaryIndigo else Color(0xFFF1F5F9),
        border = BorderStroke(1.dp, if (isSelected) PrimaryIndigo else SubtleBorder),
        modifier = Modifier
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (isSelected) Color.White else MutedSlate,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

// Compact Staff Card matching Section 13 & 14
@Composable
private fun CompactStaffCard(
    staff: StaffReportItem,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .testTag("staff_card_${staff.staffId}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, SubtleBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Row 1: Name and Right Chevron with optional subtle initial
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = IndigoLightBg,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = staff.displayName.take(1).uppercase(Locale.US),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = PrimaryIndigo
                            )
                        }
                    }

                    Text(
                        text = staff.displayName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.Default.KeyboardArrowRight,
                    contentDescription = "View Details",
                    tint = MutedSlate,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Row 2: X Bills · ₹Y Revenue
            Text(
                text = "${staff.billCount} ${if (staff.billCount == 1) "Bill" else "Bills"} · ${CurrencyFormatter.formatInr(staff.totalRevenue.toDouble())} Revenue",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = DarkSlate
            )

            // Row 3: Avg Bill ₹Z      Share W%
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Avg Bill ${CurrencyFormatter.formatInr(staff.avgBillValue.toDouble())}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = MutedSlate
                )

                Text(
                    text = "Share ${String.format(Locale.US, "%.1f%%", staff.revenueSharePercentage)}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = PrimaryIndigo
                )
            }

            // Row 4: Subtle thin progress indicator
            val progress = (staff.revenueSharePercentage / 100.0).toFloat().coerceIn(0.01f, 1f)
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = PrimaryIndigo,
                trackColor = Color(0xFFF1F5F9),
                strokeCap = StrokeCap.Round
            )
        }
    }
}

// =============================================================================
// 8. STAFF DETAIL SCREEN / BOTTOM SHEET
// =============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StaffDetailModalSheet(
    staff: StaffReportItem,
    onDismiss: () -> Unit,
    onBillClick: (StaffBillItem) -> Unit,
    onViewCreditCollections: () -> Unit,
    onViewActivity: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .padding(horizontal = 20.dp, vertical = 6.dp)
                .verticalScroll(rememberScrollState())
                .testTag("staff_detail_sheet")
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = staff.displayName,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate
                    )
                    Text(
                        text = "Staff sales details",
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
                        .testTag("close_staff_detail_sheet")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = DarkSlate,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Top 3 Compact Metrics: Bills, Revenue, Avg Bill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetailMiniMetricCard(
                    title = "Bills",
                    value = staff.billCount.toString(),
                    modifier = Modifier.weight(1f)
                )

                DetailMiniMetricCard(
                    title = "Revenue",
                    value = CurrencyFormatter.formatInr(staff.totalRevenue.toDouble()),
                    modifier = Modifier.weight(1.3f)
                )

                DetailMiniMetricCard(
                    title = "Avg Bill",
                    value = CurrencyFormatter.formatInr(staff.avgBillValue.toDouble()),
                    modifier = Modifier.weight(1.3f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // =================================================================
            // 9. PAYMENT COLLECTION SECTION
            // =================================================================
            Text(
                text = "Payment Collection",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = DarkSlate
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (staff.paymentBreakdown.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No payments collected in this period",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CardBg,
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        staff.paymentBreakdown.forEach { pItem ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PaymentBadge(method = pItem.method)
                                    Text(
                                        text = "${pItem.count} ${if (pItem.count == 1) "bill" else "bills"}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                        color = MutedSlate
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = CurrencyFormatter.formatInr(pItem.amount.toDouble()),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = DarkSlate
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.1f%%", pItem.percentage),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = MutedSlate
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // =================================================================
            // 12. CREDIT COLLECTIONS RECEIVED (OPTIONAL SEPARATE SECTION)
            // =================================================================
            if (staff.creditCollections.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFF0FDF4),
                    border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onViewCreditCollections() }
                        .testTag("staff_credit_collections_row")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Credit Collections Received",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color(0xFF166534)
                                )
                                Text(
                                    text = "(Separate from Sales)",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                                    color = Color(0xFF15803D)
                                )
                            }
                            Text(
                                text = "${CurrencyFormatter.formatInr(staff.totalCreditCollectionsAmount.toDouble())} · ${staff.creditCollectionsCount} transactions",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = Color(0xFF166534)
                            )
                        }

                        Icon(
                            imageVector = Icons.Default.KeyboardArrowRight,
                            contentDescription = "View Collections",
                            tint = Color(0xFF166534),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // =================================================================
            // 13. STAFF ACTIVITY / AUDIT (OPTIONAL)
            // =================================================================
            if (staff.activityItems.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DangerRedLight,
                    border = BorderStroke(1.dp, Color(0xFFFECACA)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onViewActivity() }
                        .testTag("staff_activity_row")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Activity & Audit Log",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = DangerRed
                            )
                            Text(
                                text = "${staff.activityItems.size} cancelled bills recorded >",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = Color(0xFF991B1B)
                            )
                        }

                        Icon(
                            imageVector = Icons.Default.KeyboardArrowRight,
                            contentDescription = "View Activity",
                            tint = DangerRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // =================================================================
            // 10. BILL HISTORY (INDIVIDUAL POLISHED CARDS)
            // =================================================================
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bill Details",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkSlate
                )

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = IndigoLightBg,
                    modifier = Modifier.padding(2.dp)
                ) {
                    Text(
                        text = "${staff.bills.size}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = PrimaryIndigo,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (staff.bills.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No bills found for this staff member",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    staff.bills.forEach { bill ->
                        CompactBillCard(
                            bill = bill,
                            onClick = { onBillClick(bill) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}

@Composable
private fun DetailMiniMetricCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MutedSlate
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = DarkSlate,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// Compact Bill Card matching Section 18
@Composable
private fun CompactBillCard(
    bill: StaffBillItem,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, SubtleBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .testTag("staff_bill_row_${bill.receiptNumber.replace("#", "")}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Row 1: Bill Number (Bold) on left, Amount (Bold) on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bill.receiptNumber,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkSlate
                )

                Text(
                    text = CurrencyFormatter.formatInr(bill.amount.toDouble()),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkSlate
                )
            }

            // Row 2: Date/time (secondary) on left, Payment pill & chevron on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${bill.formattedDate} · ${bill.formattedTime}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = MutedSlate
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PaymentBadge(method = bill.paymentMethod)

                    Icon(
                        imageVector = Icons.Default.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MutedSlate,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PaymentBadge(method: String) {
    val (bg, textCol) = when (method.uppercase(Locale.US)) {
        "CASH" -> Pair(Color(0xFFDCFCE7), Color(0xFF15803D))
        "UPI" -> Pair(Color(0xFFE0E7FF), Color(0xFF4338CA))
        "CARD" -> Pair(Color(0xFFE0F2FE), Color(0xFF0369A1))
        "CREDIT" -> Pair(Color(0xFFF1F5F9), Color(0xFF334155))
        "BANK TRANSFER" -> Pair(Color(0xFFFEF3C7), Color(0xFFB45309))
        else -> Pair(Color(0xFFF1F5F9), Color(0xFF475569))
    }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg
    ) {
        Text(
            text = method,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = textCol,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

// =============================================================================
// 10. ORIGINAL INVOICE / BILL DETAILS MODAL (Reused Architecture)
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
                .testTag("original_invoice_detail_modal")
        ) {
            // Header: Invoice Details & Method Pill, then receipt number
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

                PaymentBadge(method = StaffReportEngine.normalizePaymentMethod(saleItem.sale.paymentMethod))
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Metadata Card matching Section 21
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
                    Text(
                        text = dateFormat.format(Date(saleItem.sale.timestamp)),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = DarkSlate
                    )
                    Text(
                        text = "Billed by ${saleItem.sale.cashierName.ifBlank { "Unassigned" }}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = DarkSlate
                    )
                    if (saleItem.sale.customerName.isNotBlank()) {
                        Text(
                            text = "Customer ${saleItem.sale.customerName}",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = DarkSlate
                        )
                    }

                    // Small subtle status pill instead of oversized green text
                    val statusText = if (saleItem.sale.status.uppercase(Locale.US) == "COMPLETED") "Completed"
                    else saleItem.sale.status.lowercase(Locale.US).replaceFirstChar { it.titlecase(Locale.US) }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (saleItem.sale.status == "CANCELLED") DangerRedLight else SuccessGreenLight,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (saleItem.sale.status == "CANCELLED") DangerRed else SuccessGreen,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Items Purchased Section matching Section 22 (Zero items case handled gracefully)
            Text(
                text = "Items",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = DarkSlate
            )

            Spacer(modifier = Modifier.height(6.dp))

            if (saleItem.items.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Item details unavailable for this historical invoice.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = MutedSlate,
                        modifier = Modifier.padding(12.dp)
                    )
                }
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
                            Text(
                                text = item.productName,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = DarkSlate
                            )
                            Text(
                                text = "${item.quantity} × $currencySymbol${String.format(Locale.US, "%.2f", item.unitPrice)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                color = MutedSlate
                            )
                        }

                        Text(
                            text = "$currencySymbol${String.format(Locale.US, "%.2f", item.totalPrice)}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = DarkSlate
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = SubtleBorder)

            // Financial Summary
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Subtotal", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                Text(
                    "$currencySymbol${String.format(Locale.US, "%.2f", saleItem.sale.subtotal)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkSlate
                )
            }
            if (saleItem.sale.discountAmount > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Discount", style = MaterialTheme.typography.bodySmall, color = DangerRed)
                    Text(
                        "-$currencySymbol${String.format(Locale.US, "%.2f", saleItem.sale.discountAmount)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = DangerRed
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Tax (${saleItem.sale.taxRate}%)", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                Text(
                    "$currencySymbol${String.format(Locale.US, "%.2f", saleItem.sale.taxAmount)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkSlate
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Total Charged",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkSlate
                )
                Text(
                    CurrencyFormatter.formatInr(saleItem.sale.totalAmount),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = PrimaryIndigo
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Action Buttons matching Section 23
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onPrintReceipt(saleItem) },
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                ) {
                    Text("View Receipt", maxLines = 1)
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                ) {
                    Text("Done", maxLines = 1)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

// =============================================================================
// 15. EMPTY STATE COMPONENT
// =============================================================================
@Composable
private fun StaffReportEmptyState(
    onChangePeriod: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp)
            .testTag("staff_report_empty_state"),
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
                        imageVector = Icons.Outlined.Badge,
                        contentDescription = null,
                        tint = MutedSlate,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Text(
                text = "No staff sales for this period",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = DarkSlate,
                textAlign = TextAlign.Center
            )

            Text(
                text = "No finalized bills were recorded in the selected date range.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                color = MutedSlate,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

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

// =============================================================================
// CREDIT COLLECTIONS DIALOG
// =============================================================================
@Composable
private fun CreditCollectionsDialog(
    staff: StaffReportItem,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CardBg,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("credit_collections_dialog")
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
                            text = "Collections Received",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = DarkSlate
                        )
                        Text(
                            text = "Received by ${staff.displayName}",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = MutedSlate
                        )
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = MutedSlate)
                    }
                }

                HorizontalDivider(color = SubtleBorder)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    staff.creditCollections.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFF8FAFC),
                            border = BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = item.paymentNumber,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = DarkSlate
                                    )
                                    Text(
                                        text = CurrencyFormatter.formatInr(item.amount.toDouble()),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = SuccessGreen
                                    )
                                }
                                Text(
                                    text = "Customer: ${item.customerName} · ${item.paymentMethod}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = MutedSlate
                                )
                                Text(
                                    text = "${item.formattedDate} ${item.formattedTime}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                                    color = MutedSlate
                                )
                            }
                        }
                    }
                }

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
// STAFF ACTIVITY DIALOG
// =============================================================================
@Composable
private fun StaffActivityDialog(
    staff: StaffReportItem,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CardBg,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("staff_activity_dialog")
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
                            text = "Activity & Audit Log",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = DarkSlate
                        )
                        Text(
                            text = "Logged actions for ${staff.displayName}",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = MutedSlate
                        )
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = MutedSlate)
                    }
                }

                HorizontalDivider(color = SubtleBorder)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    staff.activityItems.forEach { act ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = DangerRedLight,
                            border = BorderStroke(1.dp, Color(0xFFFECACA)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${act.action}: ${act.receiptNumber}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = DangerRed
                                    )
                                    Text(
                                        text = CurrencyFormatter.formatInr(act.amount.toDouble()),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = DangerRed
                                    )
                                }
                                Text(
                                    text = "${act.formattedDate} ${act.formattedTime}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = DarkSlate
                                )
                                Text(
                                    text = "Reason: ${act.reason}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                                    color = MutedSlate
                                )
                            }
                        }
                    }
                }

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
// MODERN CUSTOM DATE RANGE CALENDAR PICKER (Section 1 - 6)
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

    // Start with the month containing initialEndMillis (or current month)
    var currentMonthCalendar by remember {
        val cal = Calendar.getInstance().apply {
            timeInMillis = initialEndMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        mutableStateOf(cal)
    }

    // Temporary start and end selections
    var tempStartDayStart by remember {
        val cal = Calendar.getInstance().apply {
            timeInMillis = initialStartMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        mutableStateOf<Long?>(cal.timeInMillis)
    }

    var tempEndDayStart by remember {
        val cal = Calendar.getInstance().apply {
            timeInMillis = initialEndMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        mutableStateOf<Long?>(cal.timeInMillis)
    }

    // Today's day start
    val todayDayStart = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = CardBg,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .testTag("modern_date_range_picker_modal")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header: Title and Close X
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Select Date Range",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate
                    )

                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFF1F5F9),
                        modifier = Modifier
                            .size(32.dp)
                            .clickable { onDismiss() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = DarkSlate,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Section 5: Start / End Summary Cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Start Date Card
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Start Date",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = MutedSlate
                            )
                            Text(
                                text = tempStartDayStart?.let { dayFormat.format(Date(it)) } ?: "Select date",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (tempStartDayStart != null) DarkSlate else MutedSlate,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // End Date Card
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "End Date",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = MutedSlate
                            )
                            Text(
                                text = tempEndDayStart?.let { dayFormat.format(Date(it)) } ?: "Select date",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (tempEndDayStart != null) DarkSlate else MutedSlate,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Month Navigation Header: <  October 2026  >
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            val newCal = (currentMonthCalendar.clone() as Calendar).apply {
                                add(Calendar.MONTH, -1)
                            }
                            currentMonthCalendar = newCal
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChevronLeft,
                            contentDescription = "Previous Month",
                            tint = DarkSlate
                        )
                    }

                    Text(
                        text = monthYearFormat.format(currentMonthCalendar.time),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate
                    )

                    IconButton(
                        onClick = {
                            val newCal = (currentMonthCalendar.clone() as Calendar).apply {
                                add(Calendar.MONTH, 1)
                            }
                            currentMonthCalendar = newCal
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Next Month",
                            tint = DarkSlate
                        )
                    }
                }

                // Days of week header: Mo Tu We Th Fr Sa Su
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    val daysOfWeek = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
                    daysOfWeek.forEach { dayLabel ->
                        Text(
                            text = dayLabel,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MutedSlate,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(36.dp)
                        )
                    }
                }

                // Calendar Grid calculation for current month
                val daysInMonth = currentMonthCalendar.getActualMaximum(Calendar.DAY_OF_MONTH)
                // Determine day of week for day 1 (Calendar.SUNDAY = 1, MONDAY = 2, ... SATURDAY = 7)
                // Convert to Monday = 0, Tuesday = 1, ... Sunday = 6
                val day1DayOfWeek = currentMonthCalendar.get(Calendar.DAY_OF_WEEK)
                val mondayBasedOffset = when (day1DayOfWeek) {
                    Calendar.MONDAY -> 0
                    Calendar.TUESDAY -> 1
                    Calendar.WEDNESDAY -> 2
                    Calendar.THURSDAY -> 3
                    Calendar.FRIDAY -> 4
                    Calendar.SATURDAY -> 5
                    Calendar.SUNDAY -> 6
                    else -> 0
                }

                val totalCells = mondayBasedOffset + daysInMonth
                val totalRows = (totalCells + 6) / 7

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (row in 0 until totalRows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            for (col in 0 until 7) {
                                val cellIndex = row * 7 + col
                                val dayNumber = cellIndex - mondayBasedOffset + 1

                                if (dayNumber in 1..daysInMonth) {
                                    val cellCal = (currentMonthCalendar.clone() as Calendar).apply {
                                        set(Calendar.DAY_OF_MONTH, dayNumber)
                                        set(Calendar.HOUR_OF_DAY, 0)
                                        set(Calendar.MINUTE, 0)
                                        set(Calendar.SECOND, 0)
                                        set(Calendar.MILLISECOND, 0)
                                    }
                                    val cellMillis = cellCal.timeInMillis

                                    val isStart = tempStartDayStart != null && cellMillis == tempStartDayStart
                                    val isEnd = tempEndDayStart != null && cellMillis == tempEndDayStart
                                    val isInRange = tempStartDayStart != null && tempEndDayStart != null &&
                                            cellMillis > tempStartDayStart!! && cellMillis < tempEndDayStart!!
                                    val isToday = cellMillis == todayDayStart

                                    // Calendar Day Cell
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(
                                                when {
                                                    isStart || isEnd -> CircleShape
                                                    isInRange -> RoundedCornerShape(4.dp)
                                                    else -> CircleShape
                                                }
                                            )
                                            .background(
                                                when {
                                                    isStart || isEnd -> PrimaryIndigo
                                                    isInRange -> IndigoLightBg
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .clickable {
                                                // Date Range selection logic:
                                                if (tempStartDayStart == null || (tempStartDayStart != null && tempEndDayStart != null)) {
                                                    // First tap sets start date, clears end date
                                                    tempStartDayStart = cellMillis
                                                    tempEndDayStart = null
                                                } else {
                                                    // Second tap sets end date
                                                    val start = tempStartDayStart!!
                                                    if (cellMillis < start) {
                                                        // Intelligently swap or make it new start
                                                        tempStartDayStart = cellMillis
                                                        tempEndDayStart = start
                                                    } else {
                                                        tempEndDayStart = cellMillis
                                                    }
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = dayNumber.toString(),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontSize = 12.5.sp,
                                                fontWeight = if (isStart || isEnd || isToday) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = when {
                                                isStart || isEnd -> Color.White
                                                isInRange -> PrimaryIndigo
                                                isToday -> PrimaryIndigo
                                                else -> DarkSlate
                                            }
                                        )

                                        // Subtle indicator for Today when not selected as endpoint
                                        if (isToday && !isStart && !isEnd) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .border(BorderStroke(1.dp, PrimaryIndigo.copy(alpha = 0.5f)), CircleShape)
                                            )
                                        }
                                    }
                                } else {
                                    // Empty padding cell
                                    Spacer(modifier = Modifier.size(36.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Section 6: Action Buttons (Cancel & Apply Range)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Text("Cancel")
                    }

                    val canApply = tempStartDayStart != null && tempEndDayStart != null
                    Button(
                        onClick = {
                            if (tempStartDayStart != null && tempEndDayStart != null) {
                                val sCal = Calendar.getInstance().apply {
                                    timeInMillis = tempStartDayStart!!
                                    set(Calendar.HOUR_OF_DAY, 0)
                                    set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }
                                val eCal = Calendar.getInstance().apply {
                                    timeInMillis = tempEndDayStart!!
                                    set(Calendar.HOUR_OF_DAY, 23)
                                    set(Calendar.MINUTE, 59)
                                    set(Calendar.SECOND, 59)
                                    set(Calendar.MILLISECOND, 999)
                                }
                                onApply(sCal.timeInMillis, eCal.timeInMillis)
                            }
                        },
                        enabled = canApply,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryIndigo,
                            disabledContainerColor = PrimaryIndigo.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier
                            .weight(1.2f)
                            .height(42.dp)
                            .testTag("apply_custom_date_range_button")
                    ) {
                        Text("Apply Range")
                    }
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
