package com.example.ui.screens.reports.ordertype

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.SaleWithItems
import com.example.data.util.CurrencyFormatter
import com.example.ui.viewmodel.PosViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Root coordinator composable for Reports → Order Type Report.
 * Manages the entire 6-screen workflow as specified:
 * 1. Order Types — Main Overview
 * 2. Selected Order Type — Overview tab
 * 3. Selected Order Type — Products tab
 * 4. Product Detail for that Order Type
 * 5. Selected Order Type — Orders tab
 * 6. Canonical Bill Details
 */
@Composable
fun OrderTypeReportScreen(
    viewModel: PosViewModel,
    currency: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allSalesWithItems by viewModel.sales.collectAsStateWithLifecycle(initialValue = emptyList())

    var timeframe by remember { mutableStateOf(OrderTypeTimeframe.DAYS_7) }
    var customStart by remember { mutableStateOf<Long?>(null) }
    var customEnd by remember { mutableStateOf<Long?>(null) }

    var currentFlowScreen by remember { mutableStateOf(OrderTypeFlowScreen.MAIN_OVERVIEW) }
    var selectedOrderTypeName by remember { mutableStateOf<String?>(null) }
    var selectedTab by remember { mutableStateOf(OrderTypeDetailTab.OVERVIEW) }
    var selectedProduct by remember { mutableStateOf<OrderTypeProductItem?>(null) }
    var selectedBill by remember { mutableStateOf<SaleWithItems?>(null) }

    // Navigation history stack for natural back navigation
    val backStack = remember { mutableStateListOf<OrderTypeFlowScreen>() }

    fun navigateTo(screen: OrderTypeFlowScreen) {
        backStack.add(currentFlowScreen)
        currentFlowScreen = screen
    }

    fun navigateBack() {
        if (backStack.isNotEmpty()) {
            val prev = backStack.removeAt(backStack.size - 1)
            currentFlowScreen = prev
        } else {
            onBack()
        }
    }

    // Recalculate overall report whenever sales or timeframe changes
    val overallReport = remember(allSalesWithItems, timeframe, customStart, customEnd) {
        OrderTypeCalculationEngine.calculateOverallReport(
            allSalesWithItems = allSalesWithItems,
            timeframe = timeframe,
            customStart = customStart,
            customEnd = customEnd
        )
    }

    when (currentFlowScreen) {
        OrderTypeFlowScreen.MAIN_OVERVIEW -> {
            BackHandler {
                onBack()
            }
            OrderTypeMainOverviewScreen(
                report = overallReport,
                currentTimeframe = timeframe,
                currencySymbol = currency,
                onTimeframeSelected = { selectedTf ->
                    timeframe = selectedTf
                },
                onCustomDateRangeSelected = { start, end ->
                    customStart = start
                    customEnd = end
                    timeframe = OrderTypeTimeframe.CUSTOM
                },
                onSelectOrderType = { summaryItem ->
                    selectedOrderTypeName = summaryItem.name
                    selectedTab = OrderTypeDetailTab.OVERVIEW
                    navigateTo(OrderTypeFlowScreen.ORDER_TYPE_DETAIL)
                },
                onBack = onBack,
                modifier = modifier
            )
        }

        OrderTypeFlowScreen.ORDER_TYPE_DETAIL -> {
            val orderTypeName = selectedOrderTypeName ?: "Sale"
            val detailReport = remember(orderTypeName, allSalesWithItems, timeframe, customStart, customEnd) {
                OrderTypeCalculationEngine.calculateOrderTypeDetail(
                    orderTypeName = orderTypeName,
                    allSalesWithItems = allSalesWithItems,
                    timeframe = timeframe,
                    customStart = customStart,
                    customEnd = customEnd
                )
            }

            OrderTypeDetailScreen(
                report = detailReport,
                selectedTab = selectedTab,
                onTabSelected = { tab -> selectedTab = tab },
                currencySymbol = currency,
                onBack = { navigateBack() },
                onSelectProduct = { prod ->
                    selectedProduct = prod
                    navigateTo(OrderTypeFlowScreen.PRODUCT_DETAIL)
                },
                onSelectBill = { saleWithItems ->
                    selectedBill = saleWithItems
                    navigateTo(OrderTypeFlowScreen.BILL_DETAILS)
                },
                onTimeframeChange = { newTf ->
                    timeframe = newTf
                },
                modifier = modifier
            )
        }

        OrderTypeFlowScreen.PRODUCT_DETAIL -> {
            val prod = selectedProduct
            val orderTypeName = selectedOrderTypeName ?: "Sale"
            if (prod != null) {
                OrderTypeProductDetailScreen(
                    product = prod,
                    orderTypeName = orderTypeName,
                    allSalesWithItems = allSalesWithItems,
                    timeframe = timeframe,
                    dateRangeText = overallReport.dateRangeText,
                    currencySymbol = currency,
                    onBack = { navigateBack() },
                    onSelectBill = { saleWithItems ->
                        selectedBill = saleWithItems
                        navigateTo(OrderTypeFlowScreen.BILL_DETAILS)
                    },
                    modifier = modifier
                )
            } else {
                navigateBack()
            }
        }

        OrderTypeFlowScreen.BILL_DETAILS -> {
            val bill = selectedBill
            if (bill != null) {
                CanonicalBillDetailsScreen(
                    saleWithItems = bill,
                    currencySymbol = currency,
                    onBack = { navigateBack() },
                    onPrint = { saleToPrint ->
                        viewModel.printSaleReceipt(saleToPrint)
                    },
                    onReturnItems = { viewModel.openSaleForReturn(bill) },
                    onRefundPayment = { viewModel.openSaleForRefund(bill) },
                    onVoidBill = { viewModel.voidSale(bill.sale.id) },
                    modifier = modifier
                )
            } else {
                navigateBack()
            }
        }
    }
}

/**
 * Screen 1: Order Types — Main Overview.
 * Visibly displays:
 * - title: "Order Types"
 * - Date Range Subtitle & Timeframe Presets (Today / 7 Days / 30 Days / Custom)
 * - 4 KPI cards: Total Orders, Total Sales, Order Types, Avg Order Value
 * - Proportional Chart: "Sales by Order Type"
 * - Order Type Performance list (clickable items drill-down to Order Type Detail)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderTypeMainOverviewScreen(
    report: OrderTypeOverallReport,
    currentTimeframe: OrderTypeTimeframe,
    currencySymbol: String,
    onTimeframeSelected: (OrderTypeTimeframe) -> Unit,
    onCustomDateRangeSelected: (Long, Long) -> Unit,
    onSelectOrderType: (OrderTypeSummaryItem) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCustomDatePicker by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OrderTypeTheme.ScreenBg)
            .navigationBarsPadding()
    ) {
        // TOP APP BAR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("btn_order_type_main_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = OrderTypeTheme.TextDark
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Order Types",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = OrderTypeTheme.TextDark
                )
                Text(
                    text = report.dateRangeText,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = OrderTypeTheme.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // TIMEFRAME PRESET CHIPS ROW
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OrderTypeTimeframe.entries.forEach { tf ->
                val isSelected = tf == currentTimeframe
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) OrderTypeTheme.PrimaryIndigo else Color.White,
                    border = if (isSelected) null else BorderStroke(1.dp, OrderTypeTheme.CardBorder),
                    modifier = Modifier
                        .clickable {
                            if (tf == OrderTypeTimeframe.CUSTOM) {
                                showCustomDatePicker = true
                            } else {
                                onTimeframeSelected(tf)
                            }
                        }
                        .testTag("timeframe_chip_${tf.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (tf == OrderTypeTimeframe.CUSTOM) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = if (isSelected) Color.White else OrderTypeTheme.TextDark,
                                modifier = Modifier
                                    .size(14.dp)
                                    .padding(end = 4.dp)
                            )
                        }
                        Text(
                            text = tf.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isSelected) Color.White else OrderTypeTheme.TextDark
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // MAIN SCROLLABLE CONTENT
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("order_type_main_overview_list"),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 16.dp,
                vertical = 8.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 4 KPI SUMMARY CARDS (2x2 Grid)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Card 1: Total Orders
                        KpiSummaryCard(
                            label = "TOTAL ORDERS",
                            value = "%,d".format(report.totalOrders),
                            trendPercent = report.growthOrdersPercent,
                            modifier = Modifier.weight(1f),
                            testTag = "kpi_total_orders"
                        )

                        // Card 2: Total Sales (MUST BE "TOTAL SALES", NEVER "TOTAL REVENUE")
                        KpiSummaryCard(
                            label = "TOTAL SALES",
                            value = CurrencyFormatter.formatInr(report.totalSales, currencySymbol),
                            trendPercent = report.growthSalesPercent,
                            modifier = Modifier.weight(1f),
                            testTag = "kpi_total_sales"
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Card 3: Order Types Count
                        KpiSummaryCard(
                            label = "ORDER TYPES",
                            value = "${report.orderTypesCount}",
                            diffBadge = "${if (report.growthOrderTypesDiff >= 0) "+${report.growthOrderTypesDiff}" else "${report.growthOrderTypesDiff}"} vs prev",
                            modifier = Modifier.weight(1f),
                            testTag = "kpi_order_types_count"
                        )

                        // Card 4: Avg Order Value
                        KpiSummaryCard(
                            label = "AVG ORDER VALUE",
                            value = CurrencyFormatter.formatInr(report.avgOrderValue, currencySymbol),
                            trendPercent = report.growthAovPercent,
                            modifier = Modifier.weight(1f),
                            testTag = "kpi_avg_order_value"
                        )
                    }
                }
            }

            // PROPORTIONAL VISUAL BAR: Sales by Order Type
            item {
                SalesByOrderTypeCard(
                    report = report,
                    currencySymbol = currencySymbol
                )
            }

            // ORDER TYPE PERFORMANCE SECTION HEADER
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Order Type Performance",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = OrderTypeTheme.TextDark
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = OrderTypeTheme.PrimaryIndigoLight
                    ) {
                        Text(
                            text = "${report.orderTypes.size} Types",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = OrderTypeTheme.PrimaryIndigo,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // LIST OF ORDER TYPE PERFORMANCE CARDS
            if (report.orderTypes.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, OrderTypeTheme.CardBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "📊",
                                fontSize = 36.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No Order Type Data",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = OrderTypeTheme.TextDark
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "No finalized bills were recorded for the selected timeframe. Select another date range or record a bill with an Order Type.",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                color = OrderTypeTheme.TextMuted,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(report.orderTypes, key = { it.id }) { item ->
                    OrderTypeSummaryCard(
                        item = item,
                        currencySymbol = currencySymbol,
                        onClick = { onSelectOrderType(item) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // CUSTOM DATE RANGE PICKER DIALOG
    if (showCustomDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showCustomDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val sel = datePickerState.selectedDateMillis ?: System.currentTimeMillis()
                    // Start of day to end of day
                    val start = (sel / 86400000L) * 86400000L
                    val end = start + 86399999L
                    onCustomDateRangeSelected(start, end)
                    showCustomDatePicker = false
                }) {
                    Text("Apply", color = OrderTypeTheme.PrimaryIndigo, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDatePicker = false }) {
                    Text("Cancel", color = OrderTypeTheme.TextMuted)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

/**
 * Single KPI Metric Card for Screen 1.
 */
@Composable
private fun KpiSummaryCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    trendPercent: Double? = null,
    diffBadge: String? = null,
    testTag: String = ""
) {
    Card(
        modifier = modifier.testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp
                ),
                color = OrderTypeTheme.TextMuted
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = OrderTypeTheme.TextDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            if (trendPercent != null) {
                val isPositive = trendPercent >= 0.0
                val trendColor = if (isPositive) OrderTypeTheme.PositiveGreen else OrderTypeTheme.DangerRed
                val trendBg = if (isPositive) OrderTypeTheme.PositiveGreenBg else OrderTypeTheme.DangerRedBg
                val trendIcon = if (isPositive) Icons.Default.TrendingUp else Icons.Default.TrendingDown
                val trendSign = if (isPositive) "+" else ""

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = trendBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = trendIcon,
                            contentDescription = null,
                            tint = trendColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "$trendSign${"%.1f".format(trendPercent)}% vs prev",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = trendColor
                        )
                    }
                }
            } else if (diffBadge != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = OrderTypeTheme.PrimaryIndigoLight
                ) {
                    Text(
                        text = diffBadge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = OrderTypeTheme.PrimaryIndigo,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

/**
 * Visual Proportional Stacked Bar: Sales by Order Type.
 */
@Composable
private fun SalesByOrderTypeCard(
    report: OrderTypeOverallReport,
    currencySymbol: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "Sales by Order Type",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = OrderTypeTheme.TextDark
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (report.orderTypes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color(0xFFE2E8F0))
                )
            } else {
                // Multi-segment horizontal bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                ) {
                    report.orderTypes.forEach { item ->
                        val weight = item.sharePercent.toFloat().coerceAtLeast(0.1f)
                        val itemColor = Color(android.graphics.Color.parseColor(item.colorHex))
                        Box(
                            modifier = Modifier
                                .weight(weight)
                                .height(14.dp)
                                .background(itemColor)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Legend chips below the bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                report.orderTypes.forEach { item ->
                    val itemColor = Color(android.graphics.Color.parseColor(item.colorHex))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(itemColor)
                        )
                        Text(
                            text = "${item.name}: ${item.sharePercent}%",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = OrderTypeTheme.TextMuted
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clickable Order Type Summary Card in Main Overview list.
 */
@Composable
private fun OrderTypeSummaryCard(
    item: OrderTypeSummaryItem,
    currencySymbol: String,
    onClick: () -> Unit
) {
    val itemColor = Color(android.graphics.Color.parseColor(item.colorHex))

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("order_type_item_${item.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon in rounded square
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(itemColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when (item.iconType) {
                        "restaurant" -> "🍽️"
                        "shopping_bag" -> "🛍️"
                        "delivery" -> "🛵"
                        "shopping_cart" -> "🛒"
                        "store" -> "🏪"
                        else -> "📋"
                    },
                    fontSize = 20.sp
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = OrderTypeTheme.TextDark
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "${item.orderCount} orders · ${item.sharePercent}% share",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = OrderTypeTheme.TextMuted
                )

                Text(
                    text = "AOV: ${CurrencyFormatter.formatInr(item.avgOrderValue, currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = OrderTypeTheme.PrimaryIndigo
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = CurrencyFormatter.formatInr(item.totalSales, currencySymbol),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = OrderTypeTheme.TextDark
                )

                if (item.growthSalesPercent != null) {
                    val isPos = item.growthSalesPercent >= 0.0
                    val col = if (isPos) OrderTypeTheme.PositiveGreen else OrderTypeTheme.DangerRed
                    val sign = if (isPos) "+" else ""
                    Text(
                        text = "$sign${"%.1f".format(item.growthSalesPercent)}%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = col
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Icon(
                    imageVector = Icons.Default.KeyboardArrowRight,
                    contentDescription = "Open",
                    tint = OrderTypeTheme.TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
