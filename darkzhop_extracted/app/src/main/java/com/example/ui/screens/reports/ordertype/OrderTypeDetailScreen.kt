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
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.LocalAtm
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SaleWithItems
import com.example.data.util.CurrencyFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OrderTypeDetailScreen(
    report: OrderTypeDetailReport,
    selectedTab: OrderTypeDetailTab,
    onTabSelected: (OrderTypeDetailTab) -> Unit,
    currencySymbol: String,
    onBack: () -> Unit,
    onSelectProduct: (OrderTypeProductItem) -> Unit,
    onSelectBill: (SaleWithItems) -> Unit,
    onTimeframeChange: (OrderTypeTimeframe) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler {
        onBack()
    }

    var showTimeframeDropdown by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OrderTypeTheme.ScreenBg)
            .navigationBarsPadding()
    ) {
        // =====================================================================
        // TOP APP BAR: Back Arrow, Icon + Title, Date Subtitle, Timeframe Pill
        // =====================================================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("btn_order_type_detail_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = OrderTypeTheme.TextDark
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Order Type Icon in rounded colored square
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(android.graphics.Color.parseColor(report.colorHex)).copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when (report.iconType) {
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

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = report.orderTypeName,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 18.sp,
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

            // Timeframe Dropdown Pill
            Box {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
                    modifier = Modifier.clickable { showTimeframeDropdown = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = report.timeframe.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = OrderTypeTheme.PrimaryIndigo
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = OrderTypeTheme.PrimaryIndigo,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = showTimeframeDropdown,
                    onDismissRequest = { showTimeframeDropdown = false }
                ) {
                    OrderTypeTimeframe.entries.forEach { tf ->
                        DropdownMenuItem(
                            text = { Text(tf.label) },
                            onClick = {
                                onTimeframeChange(tf)
                                showTimeframeDropdown = false
                            }
                        )
                    }
                }
            }
        }

        // =====================================================================
        // THREE FIXED TABS: Overview | Products | Orders
        // =====================================================================
        TabRow(
            selectedTabIndex = selectedTab.ordinal,
            containerColor = Color.White,
            contentColor = OrderTypeTheme.PrimaryIndigo,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab.ordinal]),
                    color = OrderTypeTheme.PrimaryIndigo,
                    height = 3.dp
                )
            },
            divider = {
                HorizontalDivider(color = OrderTypeTheme.CardBorder)
            }
        ) {
            OrderTypeDetailTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                Tab(
                    selected = isSelected,
                    onClick = { onTabSelected(tab) },
                    text = {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isSelected) OrderTypeTheme.PrimaryIndigo else OrderTypeTheme.TextMuted
                        )
                    }
                )
            }
        }

        // =====================================================================
        // TAB CONTENT
        // =====================================================================
        when (selectedTab) {
            OrderTypeDetailTab.OVERVIEW -> {
                OverviewTabContent(
                    report = report,
                    currencySymbol = currencySymbol
                )
            }
            OrderTypeDetailTab.PRODUCTS -> {
                ProductsTabContent(
                    products = report.products,
                    orderTypeName = report.orderTypeName,
                    currencySymbol = currencySymbol,
                    onSelectProduct = onSelectProduct
                )
            }
            OrderTypeDetailTab.ORDERS -> {
                OrdersTabContent(
                    bills = report.bills,
                    currencySymbol = currencySymbol,
                    onSelectBill = onSelectBill
                )
            }
        }
    }
}

// =============================================================================
// TAB 1: OVERVIEW CONTENT (SCREEN 2)
// =============================================================================
@Composable
private fun OverviewTabContent(
    report: OrderTypeDetailReport,
    currencySymbol: String
) {
    var selectedTooltipIndex by remember { mutableStateOf<Int?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(2.dp))
        }

        // =====================================================================
        // 3 KPI CARDS ROW: Total Orders | Total Sales | Avg Order Value
        // =====================================================================
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DetailKpiCard(
                    icon = Icons.Default.People,
                    iconBg = Color(0xFFEFF6FF),
                    iconTint = Color(0xFF3B82F6),
                    value = "${report.totalOrders}",
                    label = "Total Orders",
                    growthPercent = report.growthOrdersPercent,
                    modifier = Modifier.weight(1f)
                )
                DetailKpiCard(
                    icon = Icons.Default.LocalAtm,
                    iconBg = Color(0xFFECFDF5),
                    iconTint = Color(0xFF10B981),
                    value = CurrencyFormatter.formatInr(report.totalSales, currencySymbol),
                    label = "Total Sales",
                    growthPercent = report.growthSalesPercent,
                    modifier = Modifier.weight(1.2f)
                )
                DetailKpiCard(
                    icon = Icons.Default.TrendingUp,
                    iconBg = Color(0xFFFEF3C7),
                    iconTint = Color(0xFFF59E0B),
                    value = CurrencyFormatter.formatInr(report.avgOrderValue, currencySymbol),
                    label = "Avg Order Value",
                    growthPercent = report.growthAovPercent,
                    modifier = Modifier.weight(1.1f)
                )
            }
        }

        // =====================================================================
        // AUTOMATIC PERFORMANCE CHART (HOURLY / DAILY)
        // =====================================================================
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = OrderTypeTheme.CardBg),
                border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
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
                            text = report.chartTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = OrderTypeTheme.TextDark
                        )
                        Text(
                            text = report.timeframe.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                            color = OrderTypeTheme.TextMuted
                        )
                    }

                    // Bar Chart
                    val maxSale = (report.performanceBars.maxOfOrNull { it.sales } ?: 100.0).coerceAtLeast(10.0)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        report.performanceBars.forEachIndexed { idx, bar ->
                            val heightFrac = (bar.sales / maxSale).toFloat().coerceIn(0.06f, 1f)
                            val isSelected = selectedTooltipIndex == idx

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        selectedTooltipIndex = if (isSelected) null else idx
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.55f)
                                        .height((100 * heightFrac).dp)
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(if (isSelected) Color(0xFF1E1B4B) else OrderTypeTheme.PrimaryIndigo)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = bar.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    color = if (isSelected) OrderTypeTheme.PrimaryIndigo else OrderTypeTheme.TextMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Tooltip
                    selectedTooltipIndex?.let { selIdx ->
                        val b = report.performanceBars.getOrNull(selIdx)
                        if (b != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF1E293B),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(b.fullTimeRangeLabel, color = Color.White, style = MaterialTheme.typography.bodySmall)
                                    Text("${b.orders} orders • ${CurrencyFormatter.formatInr(b.sales, currencySymbol)}", color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        // =====================================================================
        // PAYMENT MIX (PROPORTIONAL SEGMENTED BAR + LEGEND)
        // =====================================================================
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = OrderTypeTheme.CardBg),
                border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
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
                            text = "Payment Mix",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = OrderTypeTheme.TextDark
                        )
                        Text(
                            text = "At checkout",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                            color = OrderTypeTheme.TextMuted
                        )
                    }

                    // Proportional Multi-Segment Horizontal Bar
                    val totalAllocated = report.paymentMix.sumOf { it.amount }

                    if (totalAllocated > 0.0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .clip(RoundedCornerShape(6.dp))
                        ) {
                            report.paymentMix.forEach { pm ->
                                val weight = (pm.amount / totalAllocated).toFloat()
                                if (weight > 0.001f) {
                                    Box(
                                        modifier = Modifier
                                            .weight(weight)
                                            .height(12.dp)
                                            .background(Color(android.graphics.Color.parseColor(pm.colorHex)))
                                    )
                                }
                            }
                        }
                    }

                    // Legend Grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        report.paymentMix.forEach { pm ->
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.Start,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color(android.graphics.Color.parseColor(pm.colorHex)))
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = pm.methodName,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                        color = OrderTypeTheme.TextDark
                                    )
                                }
                                Text(
                                    text = "${pm.sharePercent}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = OrderTypeTheme.TextMuted
                                )
                                Text(
                                    text = CurrencyFormatter.formatInr(pm.amount, currencySymbol),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                    color = OrderTypeTheme.TextDark,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // =====================================================================
        // HIGHLIGHTS CARD (SINGLE COMPACT CARD REPLACING CONFUSING QUICK INSIGHTS)
        // =====================================================================
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = OrderTypeTheme.CardBg),
                border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Highlights",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = OrderTypeTheme.TextDark
                    )

                    HorizontalDivider(color = OrderTypeTheme.CardBorder)

                    // Row 1: Peak Time
                    HighlightRow(
                        icon = Icons.Default.AccessTime,
                        iconTint = Color(0xFF3B82F6),
                        title = "Peak Time",
                        primaryValue = report.highlights.peakHourTime,
                        secondaryValue = "${CurrencyFormatter.formatInr(report.highlights.peakHourSales, currencySymbol)} (${report.highlights.peakHourSharePercent}%)"
                    )

                    HorizontalDivider(color = OrderTypeTheme.CardBorder)

                    // Row 2: Top Product
                    HighlightRow(
                        icon = Icons.Default.Fastfood,
                        iconTint = OrderTypeTheme.PrimaryIndigo,
                        title = "Top Product",
                        primaryValue = report.highlights.topProductName,
                        secondaryValue = CurrencyFormatter.formatInr(report.highlights.topProductSales, currencySymbol)
                    )

                    HorizontalDivider(color = OrderTypeTheme.CardBorder)

                    // Row 3: Avg Items / Order
                    HighlightRow(
                        icon = Icons.Default.ShoppingCart,
                        iconTint = Color(0xFF10B981),
                        title = "Avg Items / Order",
                        primaryValue = "${report.highlights.avgItemsPerOrder} items",
                        secondaryValue = "Per finalized order"
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

// =============================================================================
// TAB 2: PRODUCTS CONTENT (SCREEN 3)
// =============================================================================
@Composable
private fun ProductsTabContent(
    products: List<OrderTypeProductItem>,
    orderTypeName: String,
    currencySymbol: String,
    onSelectProduct: (OrderTypeProductItem) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var sortOption by remember { mutableStateOf("Highest Qty Sold") }
    var showSortMenu by remember { mutableStateOf(false) }

    val categories = remember(products) {
        listOf("All") + products.map { it.category }.distinct()
    }

    val filteredProducts = remember(products, searchQuery, selectedCategory, sortOption) {
        var list = products.filter {
            (selectedCategory == "All" || it.category.equals(selectedCategory, ignoreCase = true)) &&
                    (searchQuery.isBlank() || it.productName.contains(searchQuery.trim(), ignoreCase = true))
        }

        list = when (sortOption) {
            "Highest Sales" -> list.sortedByDescending { it.totalSales }
            "Lowest Sales" -> list.sortedBy { it.totalSales }
            "Highest Avg Price" -> list.sortedByDescending { it.avgSellingPrice }
            "Name" -> list.sortedBy { it.productName }
            else -> list.sortedByDescending { it.qtySold }
        }
        list
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
        }

        // Search Field
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search product...", color = OrderTypeTheme.TextMuted, fontSize = 13.5.sp) },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = OrderTypeTheme.TextMuted, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    Box {
                        IconButton(onClick = { showSortMenu = true }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.FilterList, contentDescription = "Sort", tint = OrderTypeTheme.TextDark, modifier = Modifier.size(18.dp))
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            listOf("Highest Qty Sold", "Highest Sales", "Lowest Sales", "Highest Avg Price", "Name").forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text(opt, fontWeight = if (sortOption == opt) FontWeight.Bold else FontWeight.Normal) },
                                    onClick = {
                                        sortOption = opt
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = OrderTypeTheme.PrimaryIndigo,
                    unfocusedBorderColor = OrderTypeTheme.CardBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("input_search_product")
            )
        }

        // Category Chips
        if (categories.size > 1) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        val isSelected = cat == selectedCategory
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (isSelected) OrderTypeTheme.PrimaryIndigo else Color.White,
                            border = BorderStroke(1.dp, if (isSelected) OrderTypeTheme.PrimaryIndigo else OrderTypeTheme.CardBorder),
                            modifier = Modifier.clickable { selectedCategory = cat }
                        ) {
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) Color.White else OrderTypeTheme.TextDark,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Column Headers
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Product", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold), color = OrderTypeTheme.TextMuted, modifier = Modifier.weight(1.5f))
                Text("Qty Sold", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold), color = OrderTypeTheme.TextMuted, modifier = Modifier.weight(0.9f), textAlign = TextAlign.Center)
                Text("Sales", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold), color = OrderTypeTheme.TextMuted, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Spacer(modifier = Modifier.width(24.dp))
            }
        }

        if (filteredProducts.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No products found for this order type",
                            style = MaterialTheme.typography.bodySmall,
                            color = OrderTypeTheme.TextMuted
                        )
                    }
                }
            }
        } else {
            items(filteredProducts) { prod ->
                ProductRowCard(
                    product = prod,
                    currencySymbol = currencySymbol,
                    onClick = { onSelectProduct(prod) }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

// =============================================================================
// TAB 3: ORDERS CONTENT (SCREEN 5)
// =============================================================================
@Composable
private fun OrdersTabContent(
    bills: List<OrderTypeBillItem>,
    currencySymbol: String,
    onSelectBill: (SaleWithItems) -> Unit
) {
    var selectedStatus by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }

    val allCount = bills.size
    val paidCount = remember(bills) { bills.count { it.billStatus.equals("COMPLETED", ignoreCase = true) || it.billStatus.equals("PAID", ignoreCase = true) } }
    val creditCount = remember(bills) { bills.count { it.paymentSummary.contains("CREDIT", ignoreCase = true) } }
    val voidedCount = remember(bills) { bills.count { it.billStatus.equals("REFUNDED", ignoreCase = true) || it.billStatus.equals("CANCELLED", ignoreCase = true) } }

    val filteredBills = remember(bills, selectedStatus, searchQuery) {
        bills.filter { b ->
            val statusMatches = when (selectedStatus) {
                "PAID" -> b.billStatus.equals("COMPLETED", ignoreCase = true) || b.billStatus.equals("PAID", ignoreCase = true)
                "CREDIT" -> b.paymentSummary.contains("CREDIT", ignoreCase = true)
                "VOIDED" -> b.billStatus.equals("REFUNDED", ignoreCase = true) || b.billStatus.equals("CANCELLED", ignoreCase = true)
                else -> true
            }

            val queryMatches = searchQuery.isBlank() ||
                    b.billNumber.contains(searchQuery.trim(), ignoreCase = true) ||
                    b.customerName.contains(searchQuery.trim(), ignoreCase = true) ||
                    b.customerPhone.contains(searchQuery.trim(), ignoreCase = true) ||
                    b.totalAmount.toString().contains(searchQuery.trim())

            statusMatches && queryMatches
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
        }

        // Status Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "ALL" to "All ($allCount)",
                    "PAID" to "Paid ($paidCount)",
                    "CREDIT" to "Credit ($creditCount)",
                    "VOIDED" to "Voided ($voidedCount)"
                ).forEach { (code, label) ->
                    val isSelected = selectedStatus == code
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isSelected) OrderTypeTheme.PrimaryIndigo else Color.White,
                        border = BorderStroke(1.dp, if (isSelected) OrderTypeTheme.PrimaryIndigo else OrderTypeTheme.CardBorder),
                        modifier = Modifier.clickable { selectedStatus = code }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isSelected) Color.White else OrderTypeTheme.TextDark,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Search Field
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search bill, customer or amount...", color = OrderTypeTheme.TextMuted, fontSize = 13.5.sp) },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = OrderTypeTheme.TextMuted, modifier = Modifier.size(18.dp))
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = OrderTypeTheme.PrimaryIndigo,
                    unfocusedBorderColor = OrderTypeTheme.CardBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("input_search_orders")
            )
        }

        if (filteredBills.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No bills found matching filters",
                            style = MaterialTheme.typography.bodySmall,
                            color = OrderTypeTheme.TextMuted
                        )
                    }
                }
            }
        } else {
            items(filteredBills) { bill ->
                OrderBillCard(
                    bill = bill,
                    currencySymbol = currencySymbol,
                    onClick = { onSelectBill(bill.saleWithItems) }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

// =============================================================================
// HELPER COMPOSABLES
// =============================================================================
@Composable
private fun DetailKpiCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconBg: Color,
    iconTint: Color,
    value: String,
    label: String,
    growthPercent: Double?,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = OrderTypeTheme.CardBg),
        border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
            }

            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = OrderTypeTheme.TextDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                color = OrderTypeTheme.TextMuted,
                maxLines = 1
            )

            if (growthPercent != null) {
                val isPositive = growthPercent >= 0.0
                Text(
                    text = "${if (isPositive) "↑ +" else "↓ "}${growthPercent}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (isPositive) OrderTypeTheme.PositiveGreen else OrderTypeTheme.DangerRed
                )
            }
        }
    }
}

@Composable
private fun HighlightRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    primaryValue: String,
    secondaryValue: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = OrderTypeTheme.TextMuted
                )
                Text(
                    text = primaryValue,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = OrderTypeTheme.TextDark
                )
            }
        }

        Text(
            text = secondaryValue,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = OrderTypeTheme.TextMuted
        )
    }
}

@Composable
private fun ProductRowCard(
    product: OrderTypeProductItem,
    currencySymbol: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .testTag("product_row_${product.productId}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = OrderTypeTheme.CardBg),
        border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1.5f)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFFEF3C7)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = product.productName.take(1).uppercase(),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFD97706)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column {
                    Text(
                        text = product.productName,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = OrderTypeTheme.TextDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${product.shareOfOrderTypeSales}% share",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = OrderTypeTheme.TextMuted
                    )
                }
            }

            Text(
                text = "${product.qtySold} pcs",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = OrderTypeTheme.TextDark,
                modifier = Modifier.weight(0.9f),
                textAlign = TextAlign.Center
            )

            Text(
                text = CurrencyFormatter.formatInr(product.totalSales, currencySymbol),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = OrderTypeTheme.TextDark,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.End
            )

            Spacer(modifier = Modifier.width(4.dp))

            Icon(
                imageVector = Icons.Default.KeyboardArrowRight,
                contentDescription = null,
                tint = OrderTypeTheme.TextMuted,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun OrderBillCard(
    bill: OrderTypeBillItem,
    currencySymbol: String,
    onClick: () -> Unit
) {
    val dateFmt = remember(bill.timestamp) {
        val fmt = SimpleDateFormat("dd MMM yyyy · hh:mm a", Locale.US)
        fmt.format(Date(bill.timestamp))
    }

    val isPaid = bill.billStatus.equals("COMPLETED", ignoreCase = true) || bill.billStatus.equals("PAID", ignoreCase = true)
    val isCredit = bill.paymentSummary.contains("CREDIT", ignoreCase = true)
    val (statusLabel, statusBg, statusColor) = when {
        isCredit -> Triple("CREDIT", OrderTypeTheme.WarningAmberBg, OrderTypeTheme.WarningAmber)
        isPaid -> Triple("PAID", OrderTypeTheme.PositiveGreenBg, OrderTypeTheme.PositiveGreen)
        else -> Triple(bill.billStatus, OrderTypeTheme.DangerRedBg, OrderTypeTheme.DangerRed)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag("order_bill_${bill.billNumber}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = OrderTypeTheme.CardBg),
        border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFF1F5F9)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "🧾",
                        fontSize = 18.sp
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Bill #${bill.billNumber}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = OrderTypeTheme.TextDark
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = statusBg
                        ) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = dateFmt,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = OrderTypeTheme.TextMuted
                    )

                    Text(
                        text = if (bill.customerPhone.isNotBlank()) "${bill.customerName} · ${bill.customerPhone}" else bill.customerName,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = OrderTypeTheme.TextMuted
                    )

                    Text(
                        text = bill.paymentSummary,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                        color = OrderTypeTheme.PrimaryIndigo
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = CurrencyFormatter.formatInr(bill.totalAmount, currencySymbol),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = OrderTypeTheme.TextDark
                )

                Spacer(modifier = Modifier.width(4.dp))

                Icon(
                    imageVector = Icons.Default.KeyboardArrowRight,
                    contentDescription = null,
                    tint = OrderTypeTheme.TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
