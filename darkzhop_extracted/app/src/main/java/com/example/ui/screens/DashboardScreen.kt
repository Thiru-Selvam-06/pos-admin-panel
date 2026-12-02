package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.InvoiceReturnState
import com.example.data.model.MarkOsPermission
import com.example.data.model.SaleWithItems
import com.example.data.model.StaffEntity
import com.example.data.repository.DailySalesTrendPoint
import com.example.data.repository.DashboardBillDisplayItem
import com.example.data.repository.DashboardEngine
import com.example.data.repository.ReturnsRefundsEngine
import com.example.data.util.CurrencyFormatter
import com.example.ui.components.MarkOsElevatedCard
import com.example.ui.components.MarkOsElevationTokens
import com.example.ui.navigation.HomeQuickDestination
import com.example.ui.navigation.PosScreen
import com.example.ui.screens.catalog.BrandIndigo
import com.example.ui.theme.LocalPosStrings
import com.example.ui.viewmodel.PosViewModel
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

// =========================================================================
// Refined Home Dashboard Design Palette (Approved Solid Indigo + Light Lower)
// =========================================================================
private val IndigoHeaderBg = Color(0xFF3730A3)
private val IndigoActionBtnBg = Color(0xFF4F46E5)
private val IndigoChartBoxBg = Color(0xFF4338CA)
private val IndigoSubText = Color(0xFFC7D2FE)
private val IndigoBarPastActive = Color(0xFF9EA6FA)
private val IndigoBarZero = Color(0xFF818CF8)
private val IndigoHeaderDivider = Color(0x2EFFFFFF)
private val IndigoVerticalDivider = Color(0x38FFFFFF)

private val LowerCanvasBg = Color(0xFFF5F6FA)
private val CardWhite = Color(0xFFFFFFFF)
private val CardSubtleBorder = Color(0xFFECEFF6)
private val LavenderIconBg = Color(0xFFEEF2FF)
private val DarkSlate = Color(0xFF161C2A)
private val MutedSlate = Color(0xFF566277)
private val HairlineDivider = Color(0xFFECEFF5)
private val DialogDividerColor = Color(0xFFF1F5F9)
private val GrowthPillGreen = Color(0xFF16A34A)
private val GrowthPillRed = Color(0xFFDC2626)
private val MarginPillBg = Color(0xFF4F46E5)
private val NotificationDotCoral = Color(0xFFF97316)

internal const val DASHBOARD_PREFS_NAME = "pos_dashboard_prefs"
internal const val KEY_DASHBOARD_CHART_EXPANDED = "dashboard_chart_expanded"

private enum class QuickActionType {
    PURCHASE,
    EXPENSE,
    RETURN,
    ATTENDANCE,
    CUSTOMERS
}

/**
 * Refined Main Home Dashboard Screen.
 *
 * Structure:
 * 1. Simplified full-width solid indigo (#3730A3) upper section extending behind
 *    the status bar with rounded bottom corners, compact date + store name,
 *    top-right notification button, balanced Today's Sales & Today's Profit,
 *    and a collapsible compact 7-day sales graph (#4338CA).
 * 2. Five plain white quick-action cards (Purchase, Expense, Return, Attendance, Customers)
 *    wired directly to existing POS modules with role-based permission checks.
 * 3. Today's Bills white rounded container with View All -> Sales History,
 *    minimal empty state with Create Sale -> Billing, or chronological recent bills
 *    opening the canonical Invoice -> More -> Return Items flow.
 */
@Composable
fun DashboardScreen(
    viewModel: PosViewModel,
    onNavigateTo: (PosScreen) -> Unit,
    modifier: Modifier = Modifier,
    onOpenQuickDestination: (HomeQuickDestination) -> Unit = {},
    cloudUiState: com.example.data.cloud.CloudConnectionUiState? = null,
    onSwitchWorkspaceClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val strings = LocalPosStrings.current
    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val allCustomers by viewModel.allCustomers.collectAsStateWithLifecycle()
    val customerPayments by viewModel.customerPayments.collectAsStateWithLifecycle()
    val salesReturns by viewModel.salesReturns.collectAsStateWithLifecycle()
    val refundRecords by viewModel.refundRecords.collectAsStateWithLifecycle()
    val staffList by viewModel.staffList.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val effectivePermissions by viewModel.effectivePermissions.collectAsStateWithLifecycle()

    val canViewTodaySales = MarkOsPermission.VIEW_TODAY_SALES.key in effectivePermissions
    val canViewTodayProfit = MarkOsPermission.VIEW_TODAY_PROFIT.key in effectivePermissions
    val canViewSalesAnalytics = MarkOsPermission.VIEW_SALES_ANALYTICS.key in effectivePermissions
    val canViewSalesHistory = MarkOsPermission.VIEW_SALES_HISTORY.key in effectivePermissions
    val canCreateBill = MarkOsPermission.CREATE_BILL.key in effectivePermissions

    val dashboardPrefs = remember(context) {
        context.getSharedPreferences(DASHBOARD_PREFS_NAME, Context.MODE_PRIVATE)
    }
    var isChartExpanded by remember(dashboardPrefs) {
        mutableStateOf(dashboardPrefs.getBoolean(KEY_DASHBOARD_CHART_EXPANDED, true))
    }

    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showReturnBillPicker by remember { mutableStateOf(false) }

    val storeTitle = settings.storeName.ifBlank { "My POS Store" }
    val currency = settings.currencySymbol.ifBlank { "₹" }
    val formattedDate = remember {
        SimpleDateFormat("EEE, d MMM", Locale.ENGLISH).format(Date())
    }

    // Reuse canonical DashboardEngine with 7-day window without recalculating in UI
    val metrics = remember(sales, allCustomers, customerPayments, salesReturns, refundRecords) {
        DashboardEngine.computeDashboardMetrics(
            salesList = sales,
            customersList = allCustomers,
            paymentsList = customerPayments,
            trendDays = 7,
            salesReturns = salesReturns,
            refundRecords = refundRecords
        )
    }

    // Map saleId -> return count so bill rows can display return indicators accurately
    val returnsBySaleId = remember(salesReturns) {
        salesReturns.groupBy { it.salesReturn.saleId }
    }

    fun handleQuickAction(action: QuickActionType) {
        val allowed = canStaffAccessQuickAction(
            effectivePermissions = effectivePermissions,
            action = action
        )
        if (!allowed) {
            viewModel.showCustomSnackbar(strings.accessRestrictedMessage)
            return
        }
        when (action) {
            QuickActionType.PURCHASE -> onOpenQuickDestination(HomeQuickDestination.PURCHASE)
            QuickActionType.EXPENSE -> onOpenQuickDestination(HomeQuickDestination.EXPENSE)
            QuickActionType.RETURN -> showReturnBillPicker = true
            QuickActionType.ATTENDANCE -> onOpenQuickDestination(HomeQuickDestination.ATTENDANCE)
            QuickActionType.CUSTOMERS -> onOpenQuickDestination(HomeQuickDestination.CUSTOMERS)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LowerCanvasBg)
            .testTag("dashboard_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            val workspaceBadgeLabel = remember(cloudUiState) {
                when {
                    cloudUiState == null -> null
                    cloudUiState.sessionMode == com.example.data.cloud.CloudAppSessionMode.LOCAL_ONLY -> "Local Mode"
                    cloudUiState.isSignedIn && cloudUiState.activeBusinessDisplayTitle.isNotBlank() -> {
                        val roleName = cloudUiState.activeRole?.name ?: "MEMBER"
                        val outletCode = cloudUiState.activeOutlet?.code?.takeIf { it.isNotBlank() }
                        listOfNotNull(cloudUiState.activeBusinessDisplayTitle, roleName, outletCode)
                            .joinToString(" • ")
                    }
                    cloudUiState.isSignedIn -> "Cloud Signed In • Tap to Setup"
                    else -> null
                }
            }

            // =================================================================
            // 1. SIMPLIFIED FULL-WIDTH SOLID INDIGO UPPER SECTION (#3730A3)
            // =================================================================
            IndigoUpperDashboardSection(
                formattedDate = formattedDate,
                storeName = storeTitle,
                workspaceBadgeLabel = workspaceBadgeLabel,
                onSwitchWorkspaceClick = onSwitchWorkspaceClick,
                todaySales = metrics.todaySales,
                todayProfit = metrics.todayProfit,
                profitGrowthPct = metrics.profitGrowthPct,
                hasProfitGrowth = metrics.hasProfitGrowth,
                todayBillsCount = metrics.todayBillsCount,
                salesTrend = metrics.salesTrend,
                isChartExpanded = isChartExpanded && canViewSalesAnalytics,
                canViewTodaySales = canViewTodaySales,
                canViewTodayProfit = canViewTodayProfit,
                canViewSalesAnalytics = canViewSalesAnalytics,
                currencySymbol = currency,
                onToggleChart = {
                    if (!canViewSalesAnalytics) {
                        viewModel.showCustomSnackbar(strings.accessRestrictedMessage)
                        return@IndigoUpperDashboardSection
                    }
                    val next = !isChartExpanded
                    isChartExpanded = next
                    dashboardPrefs.edit().putBoolean(KEY_DASHBOARD_CHART_EXPANDED, next).apply()
                },
                onNotificationClick = { showNotificationsDialog = true }
            )

            // =================================================================
            // 2. FIVE WHITE QUICK-ACTION CARDS (Purchase, Expense, Return, Attendance, Customers)
            // =================================================================
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                QuickActionsRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    onPurchaseClick = { handleQuickAction(QuickActionType.PURCHASE) },
                    onExpenseClick = { handleQuickAction(QuickActionType.EXPENSE) },
                    onReturnClick = { handleQuickAction(QuickActionType.RETURN) },
                    onAttendanceClick = { handleQuickAction(QuickActionType.ATTENDANCE) },
                    onCustomersClick = { handleQuickAction(QuickActionType.CUSTOMERS) }
                )
            }

            // =================================================================
            // 3. TODAY'S BILLS WHITE ROUNDED CONTAINER
            // =================================================================
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                TodayBillsCardSection(
                    bills = if (canViewSalesHistory || canViewTodaySales || canCreateBill) metrics.todayBills else emptyList(),
                    returnsBySaleId = returnsBySaleId,
                    currencySymbol = currency,
                    onViewAllClick = {
                        if (canViewSalesHistory) {
                            onNavigateTo(PosScreen.SALES)
                        } else {
                            viewModel.showCustomSnackbar(strings.accessRestrictedMessage)
                        }
                    },
                    onCreateSaleClick = {
                        if (canCreateBill) {
                            onNavigateTo(PosScreen.POS)
                        } else {
                            viewModel.showCustomSnackbar(strings.accessRestrictedMessage)
                        }
                    },
                    onBillClick = { billItem ->
                        if (canViewSalesHistory || canCreateBill) {
                            viewModel.selectSaleDetail(billItem.saleItem)
                        } else {
                            viewModel.showCustomSnackbar(strings.accessRestrictedMessage)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .padding(horizontal = 16.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }

        // Eligible Bill Picker for Return Quick Action (Prevents unlinked returns)
        if (showReturnBillPicker) {
            SelectEligibleBillForReturnDialog(
                sales = sales,
                salesReturns = salesReturns,
                refundRecords = refundRecords,
                currencySymbol = currency,
                onSelectSaleForReturn = { saleWithItems ->
                    showReturnBillPicker = false
                    viewModel.openSaleForReturn(saleWithItems)
                },
                onOpenReturnsHistory = {
                    showReturnBillPicker = false
                    onOpenQuickDestination(HomeQuickDestination.RETURNS_HISTORY)
                },
                onDismiss = { showReturnBillPicker = false }
            )
        }
    }

    // Notifications Dialog (Preserved)
    if (showNotificationsDialog) {
        DashboardNotificationsDialog(
            todayBillsCount = metrics.todayBillsCount,
            todaySales = metrics.todaySales,
            currencySymbol = currency,
            onDismiss = { showNotificationsDialog = false }
        )
    }
}

// =============================================================================
// REGION 1: SIMPLIFIED SOLID INDIGO HEADER + SALES/PROFIT + COLLAPSIBLE 7D GRAPH
// =============================================================================
@Composable
private fun IndigoUpperDashboardSection(
    formattedDate: String,
    storeName: String,
    workspaceBadgeLabel: String?,
    onSwitchWorkspaceClick: () -> Unit,
    todaySales: Double,
    todayProfit: Double,
    profitGrowthPct: Double,
    hasProfitGrowth: Boolean,
    todayBillsCount: Int,
    salesTrend: List<DailySalesTrendPoint>,
    isChartExpanded: Boolean,
    canViewTodaySales: Boolean,
    canViewTodayProfit: Boolean,
    canViewSalesAnalytics: Boolean,
    currencySymbol: String,
    onToggleChart: () -> Unit,
    onNotificationClick: () -> Unit
) {
    val strings = LocalPosStrings.current

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hero_performance_card"),
        color = IndigoHeaderBg,
        shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(
                        start = 20.dp,
                        end = 20.dp,
                        top = 10.dp,
                        bottom = if (isChartExpanded) 18.dp else 10.dp
                    )
            ) {
                // 1. SIMPLIFIED STORE HEADER (Compact Date + Store Name | Notification Bell Only)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = IndigoSubText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = storeName,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 19.sp,
                                lineHeight = 23.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.2).sp
                            ),
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (!workspaceBadgeLabel.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0x33FFFFFF),
                                border = BorderStroke(1.dp, Color(0x4DFFFFFF)),
                                modifier = Modifier
                                    .clickable(onClick = onSwitchWorkspaceClick)
                                    .testTag("dashboard_cloud_workspace_pill")
                            ) {
                                Text(
                                    text = workspaceBadgeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    NotificationHeaderButton(
                        showBadgeDot = todayBillsCount > 0,
                        onClick = onNotificationClick
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                HorizontalDivider(
                    color = IndigoHeaderDivider,
                    thickness = 1.dp
                )

                Spacer(modifier = Modifier.height(14.dp))

                // 2. TODAY'S SALES & TODAY'S PROFIT (Balanced Columns + Subtle Vertical Separator)
                val salesFormatted = if (canViewTodaySales) formatHeroCurrency(todaySales, currencySymbol) else "Restricted"
                val profitFormatted = if (canViewTodayProfit) formatHeroCurrency(todayProfit, currencySymbol) else "Restricted"
                val longestAmountLen = maxOf(salesFormatted.length, profitFormatted.length)
                val metricAmountFontSize = when {
                    longestAmountLen <= 8 -> 30.sp
                    longestAmountLen <= 11 -> 25.sp
                    longestAmountLen <= 14 -> 21.sp
                    else -> 18.sp
                }

                val billsCountText = if (!canViewTodaySales) {
                    "Access limited by owner"
                } else if (todayBillsCount == 1) {
                    strings.singleBillToday
                } else {
                    String.format(Locale.US, strings.billsTodayFormat, todayBillsCount)
                }

                // Profit percentage badge: strictly distinguish growth (arrow) vs margin (no arrow)
                val profitMarginPct = if (canViewTodayProfit && todaySales > 0.001 && todayProfit > 0.0) {
                    (todayProfit / todaySales) * 100.0
                } else {
                    null
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    // Left: Today's Sales + bill count
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = strings.todaysSales,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = IndigoSubText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = salesFormatted,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = metricAmountFontSize,
                                lineHeight = metricAmountFontSize * 1.12f,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.5).sp
                            ),
                            color = if (canViewTodaySales) Color.White else IndigoSubText,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("dashboard_today_sales_amount")
                        )

                        Text(
                            text = billsCountText,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Normal
                            ),
                            color = IndigoSubText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Subtle vertical separator between Sales and Profit
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .width(1.dp)
                            .height(58.dp)
                            .background(IndigoVerticalDivider)
                    )

                    // Right: Today's Profit + optional accurate growth/margin pill
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = strings.todaysProfit,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = IndigoSubText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = profitFormatted,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontSize = metricAmountFontSize,
                                    lineHeight = metricAmountFontSize * 1.12f,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.5).sp
                                ),
                                color = if (canViewTodayProfit) Color.White else IndigoSubText,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .testTag("dashboard_today_profit_amount")
                            )

                            if (canViewTodayProfit && hasProfitGrowth) {
                                Surface(
                                    shape = RoundedCornerShape(100.dp),
                                    color = if (profitGrowthPct >= 0.0) GrowthPillGreen else GrowthPillRed
                                ) {
                                    Text(
                                        text = formatGrowthBadge(profitGrowthPct),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        // Show clear profit margin subtitle (never with an upward growth arrow)
                        if (canViewTodayProfit && !hasProfitGrowth && profitMarginPct != null) {
                            Surface(
                                shape = RoundedCornerShape(100.dp),
                                color = MarginPillBg
                            ) {
                                val pctText = String.format(Locale.US, "%.1f%%", profitMarginPct)
                                Text(
                                    text = String.format(Locale.US, strings.profitMarginFormat, pctText),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = IndigoSubText,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                // 3. COLLAPSIBLE COMPACT 7-DAY SALES GRAPH (#4338CA)
                AnimatedVisibility(
                    visible = canViewSalesAnalytics && isChartExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        CompactSevenDaySalesGraph(
                            salesTrend = salesTrend,
                            currencySymbol = currencySymbol
                        )
                    }
                }

                // Subtle expand/collapse visibility control (keeps total indigo height compact)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (isChartExpanded) 4.dp else 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 32.dp)
                            .clip(RoundedCornerShape(100.dp))
                            .clickable(onClick = onToggleChart)
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("dashboard_chart_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (!isChartExpanded) {
                            Icon(
                                imageVector = Icons.Outlined.BarChart,
                                contentDescription = strings.showSalesGraph,
                                tint = IndigoSubText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Icon(
                            imageVector = if (isChartExpanded) {
                                Icons.Filled.KeyboardArrowUp
                            } else {
                                Icons.Filled.KeyboardArrowDown
                            },
                            contentDescription = if (isChartExpanded) {
                                strings.hideSalesGraph
                            } else {
                                strings.showSalesGraph
                            },
                            tint = IndigoSubText.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationHeaderButton(
    showBadgeDot: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("dashboard_notification_button"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(IndigoActionBtnBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Notifications,
                contentDescription = "Notifications",
                tint = Color.White,
                modifier = Modifier.size(21.dp)
            )
            if (showBadgeDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 8.dp, end = 8.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(NotificationDotCoral)
                )
            }
        }
    }
}

// =============================================================================
// COMPACT 7-DAY SALES GRAPH (NO HEADING, NO DROPDOWN, MATCHING REFERENCE)
// =============================================================================
@Composable
private fun CompactSevenDaySalesGraph(
    salesTrend: List<DailySalesTrendPoint>,
    currencySymbol: String
) {
    var selectedPointKey by remember(salesTrend) { mutableStateOf<String?>(null) }

    val peakPositive = remember(salesTrend) {
        salesTrend.maxOfOrNull { it.salesAmount }?.takeIf { it > 0.001 } ?: 0.0
    }
    val selectedPoint = remember(salesTrend, selectedPointKey) {
        salesTrend.firstOrNull { it.dayKey == selectedPointKey }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(IndigoChartBoxBg)
            .padding(horizontal = 10.dp, vertical = 12.dp)
            .testTag("dashboard_sales_graph_container")
    ) {
        if (selectedPoint != null) {
            Text(
                text = "${selectedPoint.fullDateText}: ${CurrencyFormatter.formatInr(selectedPoint.salesAmount, currencySymbol)}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            )
        }

        val maxBarHeight = 56.dp

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            salesTrend.forEach { point ->
                val isPositive = point.salesAmount > 0.001
                val isNegative = point.salesAmount < -0.001
                val isSelected = selectedPointKey == point.dayKey

                val barHeight = when {
                    isPositive && peakPositive > 0.001 -> {
                        val ratio = (point.salesAmount / peakPositive).toFloat().coerceIn(0.24f, 1f)
                        maxBarHeight * ratio
                    }
                    else -> 4.dp // Honest baseline for zero or negative net-sales days
                }

                val barColor = when {
                    isNegative -> Color(0xFFFCA5A5)
                    isSelected -> Color.White
                    point.isToday && isPositive -> Color.White
                    point.isToday -> Color.White.copy(alpha = 0.85f)
                    isPositive -> IndigoBarPastActive
                    else -> IndigoBarZero
                }

                val amountLabel = formatChartBarAmount(point.salesAmount, currencySymbol)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            selectedPointKey = if (selectedPointKey == point.dayKey) null else point.dayKey
                        }
                        .padding(vertical = 2.dp)
                        .testTag("sales_bar_${point.dayKey}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(maxBarHeight + 18.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = amountLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = if (point.isToday || isSelected) FontWeight.Bold else FontWeight.SemiBold
                                ),
                                color = when {
                                    isNegative -> Color(0xFFFCA5A5)
                                    point.isToday || isSelected -> Color.White
                                    else -> IndigoSubText
                                },
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.84f)
                                    .height(barHeight)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(barColor)
                            )
                        }
                    }

                    Text(
                        text = point.dateLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = if (point.isToday || isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (point.isToday || isSelected) Color.White else IndigoSubText,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }
    }
}

// =============================================================================
// REGION 2: FIVE WHITE QUICK-ACTION CARDS (Purchase, Expense, Return, Attendance, Customers)
// =============================================================================
@Composable
private fun QuickActionsRow(
    onPurchaseClick: () -> Unit,
    onExpenseClick: () -> Unit,
    onReturnClick: () -> Unit,
    onAttendanceClick: () -> Unit,
    onCustomersClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalPosStrings.current
    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(modifier = modifier.testTag("dashboard_quick_actions_row")) {
        val useScrollableRow = maxWidth < 345.dp || fontScale > 1.15f

        val actions = listOf(
            QuickActionUiModel(
                label = strings.quickActionPurchase,
                icon = Icons.Outlined.ShoppingBag,
                testTag = "quick_action_purchase",
                onClick = onPurchaseClick
            ),
            QuickActionUiModel(
                label = strings.quickActionExpense,
                icon = Icons.Outlined.AccountBalanceWallet,
                testTag = "quick_action_expense",
                onClick = onExpenseClick
            ),
            QuickActionUiModel(
                label = strings.quickActionReturn,
                icon = Icons.AutoMirrored.Filled.Undo,
                testTag = "quick_action_return",
                onClick = onReturnClick
            ),
            QuickActionUiModel(
                label = strings.quickActionAttendance,
                icon = Icons.Outlined.HowToReg, // Distinct from Customers
                testTag = "quick_action_attendance",
                onClick = onAttendanceClick
            ),
            QuickActionUiModel(
                label = strings.quickActionCustomers,
                icon = Icons.Outlined.Groups, // Distinct from Attendance
                testTag = "quick_action_customers",
                onClick = onCustomersClick
            )
        )

        if (useScrollableRow) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                actions.forEach { item ->
                    QuickActionCard(
                        item = item,
                        modifier = Modifier.widthIn(min = 76.dp)
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                actions.forEach { item ->
                    QuickActionCard(
                        item = item,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }
    }
}

private data class QuickActionUiModel(
    val label: String,
    val icon: ImageVector,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
private fun QuickActionCard(
    item: QuickActionUiModel,
    modifier: Modifier = Modifier
) {
    MarkOsElevatedCard(
        modifier = modifier
            .heightIn(min = 76.dp)
            .testTag(item.testTag),
        shape = RoundedCornerShape(MarkOsElevationTokens.StandardCornerRadius),
        containerColor = CardWhite,
        elevation = MarkOsElevationTokens.InteractiveGridElevation,
        border = null,
        onClick = item.onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Box(
                modifier = Modifier.size(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.label,
                    tint = IndigoHeaderBg,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.height(7.dp))

            Text(
                text = item.label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 14.sp,
                    letterSpacing = 0.sp
                ),
                color = DarkSlate,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

// =============================================================================
// REGION 3: TODAY'S BILLS WHITE ROUNDED CONTAINER
// =============================================================================
@Composable
private fun TodayBillsCardSection(
    bills: List<DashboardBillDisplayItem>,
    returnsBySaleId: Map<Long, List<com.example.data.model.SalesReturnWithItems>>,
    currencySymbol: String,
    onViewAllClick: () -> Unit,
    onCreateSaleClick: () -> Unit,
    onBillClick: (DashboardBillDisplayItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalPosStrings.current

    MarkOsElevatedCard(
        modifier = modifier.testTag("today_bills_card"),
        shape = RoundedCornerShape(20.dp),
        containerColor = CardWhite,
        elevation = MarkOsElevationTokens.ProminentSummaryElevation,
        border = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp)
        ) {
            // Section Header: Lavender Receipt Icon + Today's Bills / Recent transactions | View All >
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(LavenderIconBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ReceiptLong,
                            contentDescription = null,
                            tint = IndigoHeaderBg,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = strings.todaysBillsTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = DarkSlate,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = strings.recentTransactionsSubtitle,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = MutedSlate,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                TextButton(
                    onClick = onViewAllClick,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("dashboard_view_all_bills")
                ) {
                    Text(
                        text = strings.viewAllLabel,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = IndigoHeaderBg
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = IndigoHeaderBg,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (bills.isEmpty()) {
                // Approved Empty State: Minimal receipt icon + No bills yet + subtitle + Create Sale button
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ReceiptLong,
                        contentDescription = null,
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(48.dp)
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = strings.noBillsYetTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DarkSlate,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = strings.yourSalesWillAppearHere,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                        color = MutedSlate,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = onCreateSaleClick,
                        shape = RoundedCornerShape(100.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IndigoHeaderBg,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 32.dp, vertical = 12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .widthIn(min = 180.dp)
                            .testTag("dashboard_create_sale_button")
                    ) {
                        Text(
                            text = strings.createSaleButton,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(
                    color = HairlineDivider,
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                bills.forEachIndexed { index, billItem ->
                    if (index > 0) {
                        HorizontalDivider(
                            color = HairlineDivider,
                            thickness = 1.dp,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }

                    val hasReturns = returnsBySaleId[billItem.billId]?.isNotEmpty() == true

                    RecentBillRow(
                        bill = billItem,
                        hasReturns = hasReturns,
                        currencySymbol = currencySymbol,
                        onClick = { onBillClick(billItem) }
                    )
                }
            }
        }
    }
}

/**
 * Clean, compact bill row inside the Today's Bills container.
 * Tapping opens canonical Invoice Details -> More -> Return Items.
 */
@Composable
private fun RecentBillRow(
    bill: DashboardBillDisplayItem,
    hasReturns: Boolean,
    currencySymbol: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isVoided = bill.saleItem.sale.status.equals("VOIDED", ignoreCase = true)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp)
            .testTag("recent_bill_${bill.billNumber}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        PaymentMethodIcon(
            method = bill.paymentMethod,
            modifier = Modifier.size(38.dp)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = bill.displayBillTitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (isVoided) {
                    BillStatusPill(text = "Void", bg = Color(0xFFFEE2E2), fg = Color(0xFFDC2626))
                } else if (hasReturns) {
                    BillStatusPill(text = "Returned", bg = Color(0xFFEEF2FF), fg = IndigoHeaderBg)
                } else if (bill.isEdited) {
                    BillStatusPill(text = "Edited", bg = Color(0xFFFEF3C7), fg = Color(0xFFB45309))
                }
            }

            Text(
                text = "${bill.timeFormatted} • ${bill.partyName}",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = MutedSlate,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (bill.isCredit && bill.pendingAmount > 0.001) {
                val paidText = CurrencyFormatter.formatInr(bill.paidAmount, currencySymbol)
                val pendingText = CurrencyFormatter.formatInr(bill.pendingAmount, currencySymbol)
                Text(
                    text = if (bill.paidAmount > 0.001) "Paid $paidText • Pending $pendingText" else "Pending $pendingText",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color(0xFFD97706),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = CurrencyFormatter.formatInr(bill.totalAmount, currencySymbol),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = DarkSlate
            )

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color(0xFF94A3B8),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun BillStatusPill(text: String, bg: Color, fg: Color) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = bg
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = fg,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}

// =============================================================================
// ELIGIBLE BILL PICKER FOR RETURN QUICK ACTION (Canonical Return Workflow)
// =============================================================================
@Composable
private fun SelectEligibleBillForReturnDialog(
    sales: List<SaleWithItems>,
    salesReturns: List<com.example.data.model.SalesReturnWithItems>,
    refundRecords: List<com.example.data.model.RefundRecordEntity>,
    currencySymbol: String,
    onSelectSaleForReturn: (SaleWithItems) -> Unit,
    onOpenReturnsHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalPosStrings.current
    var query by remember { mutableStateOf("") }
    val dateFormat = remember { SimpleDateFormat("d MMM, hh:mm a", Locale.ENGLISH) }

    val eligibleBills = remember(sales, salesReturns, refundRecords, query) {
        val returnsBySale = salesReturns.groupBy { it.salesReturn.saleId }
        val refundsBySale = refundRecords.groupBy { it.saleId }
        val trimmed = query.trim()

        sales
            .sortedByDescending { it.sale.timestamp }
            .filter { saleWithItems ->
                val statusUpper = saleWithItems.sale.status.uppercase(Locale.US)
                val isEligibleStatus = statusUpper != "VOIDED" && statusUpper != "CANCELLED" && statusUpper != "REFUNDED"
                val summary = ReturnsRefundsEngine.buildInvoiceReturnSummary(
                    saleWithItems = saleWithItems,
                    allReturnsForSale = returnsBySale[saleWithItems.sale.id].orEmpty(),
                    allRefundsForSale = refundsBySale[saleWithItems.sale.id].orEmpty()
                )
                val canReturnMore = isEligibleStatus &&
                    summary.returnState != InvoiceReturnState.FULLY_RETURNED &&
                    (summary.originalUnitsSold - summary.returnedUnits) > 1e-6
                val matchesQuery = trimmed.isEmpty() ||
                    saleWithItems.sale.receiptNumber.contains(trimmed, ignoreCase = true) ||
                    saleWithItems.sale.customerName.contains(trimmed, ignoreCase = true) ||
                    saleWithItems.sale.customerPhone.contains(trimmed, ignoreCase = true)
                canReturnMore && matchesQuery
            }
    }

    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(horizontal = 20.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = CardWhite,
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("return_bill_picker_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.selectBillToReturnTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFF1F5F9),
                        modifier = Modifier
                            .size(32.dp)
                            .clickable(onClick = onDismiss)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close",
                                tint = DarkSlate,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(strings.searchBillHint, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = MutedSlate,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("return_bill_search_input")
                )

                if (eligibleBills.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.noEligibleBillsForReturn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        eligibleBills.take(40).forEach { saleWithItems ->
                            val sale = saleWithItems.sale
                            val party = sale.customerName.ifBlank { "Walk-in" }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, CardSubtleBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectSaleForReturn(saleWithItems) }
                                    .testTag("return_picker_bill_${sale.receiptNumber}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Bill #${sale.receiptNumber}",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = DarkSlate
                                        )
                                        Text(
                                            text = "${dateFormat.format(Date(sale.timestamp))} • $party",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                            color = MutedSlate,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = CurrencyFormatter.formatInr(sale.totalAmount, currencySymbol),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = IndigoHeaderBg
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = DialogDividerColor)

                OutlinedButton(
                    onClick = onOpenReturnsHistory,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("return_picker_open_history")
                ) {
                    Text(
                        text = strings.viewReturnsHistory,
                        color = IndigoHeaderBg,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

// =============================================================================
// PAYMENT METHOD ICON (Preserved Visual Identity)
// =============================================================================
@Composable
private fun PaymentMethodIcon(
    method: String,
    modifier: Modifier = Modifier
) {
    val norm = method.uppercase(Locale.US)

    when {
        norm.contains("CASH") -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFDCFCE7),
                border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
                modifier = modifier
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(22.dp, 15.dp)) {
                        drawRoundRect(
                            color = Color(0xFF16A34A),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                            style = Stroke(width = 1.8.dp.toPx())
                        )
                        drawCircle(
                            color = Color(0xFF16A34A),
                            radius = size.height * 0.28f,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }
                }
            }
        }

        norm.contains("UPI") || norm.contains("QR") -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = modifier
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(19.dp, 19.dp)) {
                        val w = size.width
                        val h = size.height
                        val leftPath = Path().apply {
                            moveTo(w * 0.15f, h * 0.85f)
                            lineTo(w * 0.48f, h * 0.15f)
                            lineTo(w * 0.48f, h * 0.52f)
                            lineTo(w * 0.30f, h * 0.85f)
                            close()
                        }
                        drawPath(leftPath, color = Color(0xFFEA580C))

                        val rightPath = Path().apply {
                            moveTo(w * 0.85f, h * 0.85f)
                            lineTo(w * 0.52f, h * 0.15f)
                            lineTo(w * 0.52f, h * 0.52f)
                            lineTo(w * 0.70f, h * 0.85f)
                            close()
                        }
                        drawPath(rightPath, color = Color(0xFF16A34A))
                    }
                }
            }
        }

        norm.contains("CARD") || norm.contains("MASTERCARD") || norm.contains("VISA") -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = modifier
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(21.dp, 15.dp)) {
                        val r = size.height * 0.44f
                        val cy = size.height / 2f
                        drawCircle(
                            color = Color(0xFFEB001B),
                            radius = r,
                            center = Offset(size.width * 0.38f, cy)
                        )
                        drawCircle(
                            color = Color(0xFFF79E1B).copy(alpha = 0.88f),
                            radius = r,
                            center = Offset(size.width * 0.62f, cy)
                        )
                    }
                }
            }
        }

        norm.contains("BANK") || norm.contains("TRANSFER") || norm.contains("NEFT") || norm.contains("RTGS") -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFEFF6FF),
                border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                modifier = modifier
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.AccountBalance,
                        contentDescription = "Bank Transfer",
                        tint = Color(0xFF2563EB),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        norm.contains("CREDIT") || norm.contains("DUE") -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFFEF3C7),
                border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                modifier = modifier
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.AccountBalanceWallet,
                        contentDescription = "Credit Sale",
                        tint = Color(0xFFD97706),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        else -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFF1F5F9),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = modifier
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Payments,
                        contentDescription = method,
                        tint = MutedSlate,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

// =============================================================================
// PRESERVED NOTIFICATIONS DIALOG
// =============================================================================
@Composable
private fun DashboardNotificationsDialog(
    todayBillsCount: Int,
    todaySales: Double,
    currencySymbol: String,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = CardWhite,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Store Notifications",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFF1F5F9),
                        modifier = Modifier
                            .size(32.dp)
                            .clickable(onClick = onDismiss)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close",
                                tint = DarkSlate,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = DialogDividerColor)

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFECFDF5),
                    border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Today's Business Summary",
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF065F46),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "$todayBillsCount bills finalized for ${CurrencyFormatter.formatInr(todaySales, currencySymbol)}",
                            color = Color(0xFF047857),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFEFF6FF),
                    border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "System Status",
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E40AF),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Hardware printer and barcode scanner online.",
                            color = Color(0xFF1D4ED8),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo)
                ) {
                    Text("Close")
                }
            }
        }
    }
}

// =============================================================================
// PERMISSIONS, FORMATTING & CONTEXT HELPERS
// =============================================================================
private fun canStaffAccessQuickAction(
    effectivePermissions: Set<String>,
    action: QuickActionType
): Boolean {
    return when (action) {
        QuickActionType.PURCHASE ->
            MarkOsPermission.VIEW_PURCHASES.key in effectivePermissions ||
                MarkOsPermission.CREATE_PURCHASES.key in effectivePermissions
        QuickActionType.EXPENSE ->
            MarkOsPermission.VIEW_EXPENSES.key in effectivePermissions ||
                MarkOsPermission.CREATE_EXPENSES.key in effectivePermissions
        QuickActionType.RETURN ->
            MarkOsPermission.VIEW_RETURNS.key in effectivePermissions ||
                MarkOsPermission.CREATE_SALES_RETURN.key in effectivePermissions ||
                MarkOsPermission.ISSUE_REFUND.key in effectivePermissions
        QuickActionType.ATTENDANCE ->
            MarkOsPermission.MARK_OWN_ATTENDANCE.key in effectivePermissions ||
                MarkOsPermission.VIEW_STAFF_ATTENDANCE.key in effectivePermissions ||
                MarkOsPermission.MANAGE_STAFF_ATTENDANCE.key in effectivePermissions
        QuickActionType.CUSTOMERS ->
            MarkOsPermission.VIEW_CUSTOMERS.key in effectivePermissions ||
                MarkOsPermission.ADD_CUSTOMERS.key in effectivePermissions ||
                MarkOsPermission.EDIT_CUSTOMERS.key in effectivePermissions
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Formats hero Sales/Profit amounts using Indian currency grouping,
 * omitting trailing ".00" for whole rupee values (e.g. ₹12,480) while preserving
 * exact decimals when present (e.g. ₹12,480.50).
 */
private fun formatHeroCurrency(amount: Double, currency: String): String {
    val formatted = CurrencyFormatter.formatInr(amount, currency)
    return if (formatted.endsWith(".00")) formatted.dropLast(3) else formatted
}

/**
 * Compact bar label formatting using Indian numbering for readable 7-day bars.
 */
private fun formatChartBarAmount(amount: Double, currency: String): String {
    if (abs(amount) < 0.005) return "${currency}0"
    val sign = if (amount < 0) "-" else ""
    val absVal = abs(amount)
    return when {
        absVal >= 100_000.0 -> "${sign}${currency}${DecimalFormat("0.#").format(absVal / 100_000.0)}L"
        absVal >= 10_000.0 -> {
            val formatted = CurrencyFormatter.formatInr(absVal, currency)
            val whole = if (formatted.endsWith(".00")) formatted.dropLast(3) else formatted
            "$sign$whole"
        }
        else -> {
            val formatted = CurrencyFormatter.formatInr(absVal, currency)
            val whole = if (formatted.endsWith(".00")) formatted.dropLast(3) else formatted
            "$sign$whole"
        }
    }
}

private fun formatGrowthBadge(pct: Double): String {
    val arrow = if (pct >= 0.0) "↑" else "↓"
    return "$arrow ${String.format(Locale.US, "%.1f", abs(pct))}%"
}
