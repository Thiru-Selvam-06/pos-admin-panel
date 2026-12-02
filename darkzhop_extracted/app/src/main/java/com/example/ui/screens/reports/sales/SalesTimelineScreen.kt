package com.example.ui.screens.reports.sales

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SalesTimelineScreen(
    summaryMetrics: SalesReportSummaryMetrics,
    allSales: List<com.example.data.model.SaleWithItems> = emptyList(),
    customerPayments: List<com.example.data.model.CustomerPaymentEntity> = emptyList(),
    currencySymbol: String,
    selectedBucketId: String?,
    onSelectBucket: (String) -> Unit,
    onViewBillsForBucket: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedGrouping by remember(summaryMetrics.grouping) {
        mutableStateOf(summaryMetrics.grouping)
    }
    var showGroupingMenu by remember { mutableStateOf(false) }

    val activeMetrics = remember(summaryMetrics, allSales, customerPayments, selectedGrouping) {
        if (selectedGrouping == summaryMetrics.grouping || allSales.isEmpty()) {
            summaryMetrics
        } else {
            SalesReportCalculationEngine.computeSummaryMetrics(
                sales = allSales,
                payments = customerPayments,
                dateRange = summaryMetrics.dateRange,
                grouping = selectedGrouping,
                customStartDate = summaryMetrics.startDate,
                customEndDate = summaryMetrics.endDate
            )
        }
    }

    val activeBucket = remember(activeMetrics.buckets, selectedBucketId) {
        if (selectedBucketId != null) {
            activeMetrics.buckets.find { it.id == selectedBucketId }
        } else {
            activeMetrics.buckets.filter { it.totalSales > 0 }
                .maxByOrNull { it.totalSales }
                ?: activeMetrics.buckets.find { it.hourOfDay == 20 }
                ?: activeMetrics.buckets.firstOrNull()
        }
    }

    val nearbyPeriods = remember(activeBucket, activeMetrics.buckets) {
        val currentHour = activeBucket?.hourOfDay ?: 20
        if (activeMetrics.grouping == SalesTimeGrouping.HOUR) {
            SalesReportCalculationEngine.getNearbyHourlyBuckets(currentHour, activeMetrics.buckets, count = 4)
        } else {
            val currIdx = activeMetrics.buckets.indexOfFirst { it.id == activeBucket?.id }
            activeMetrics.buckets.filterIndexed { index, _ -> index != currIdx }.take(4)
        }
    }

    val fullDateFormatted = remember(activeMetrics.startDate, activeMetrics.endDate, activeMetrics.dateRange) {
        activeMetrics.dateDisplayLabel
    }

    val isMonthRange = remember(activeMetrics.dateRange, activeMetrics.startDate, activeMetrics.endDate) {
        activeMetrics.dateRange == SalesReportDateRange.THIS_MONTH ||
                (activeMetrics.endDate - activeMetrics.startDate in (86400000L * 25)..(86400000L * 35))
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SalesReportTheme.Background)
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("sales_timeline_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // =====================================================================
        // HEADER: Back Arrow, "Sales Timeline"
        // =====================================================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(38.dp)
                    .testTag("btn_timeline_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = SalesReportTheme.TextNavy
                )
            }
            Text(
                text = "Sales Timeline",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp
                ),
                color = SalesReportTheme.TextNavy
            )
        }

        // =====================================================================
        // DATE PILL
        // =====================================================================
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SalesReportTheme.SurfaceWhite,
                border = BorderStroke(1.dp, SalesReportTheme.CardBorder),
                shadowElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = SalesReportTheme.TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = fullDateFormatted,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = SalesReportTheme.TextNavy
                    )
                }
            }
        }

        // =====================================================================
        // GROUP BY ROW OR MONTH SEGMENTED CONTROL (Image D)
        // =====================================================================
        if (isMonthRange) {
            // Segmented pill control: Day | Week | Month matching Image D Phone 1
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = SalesReportTheme.SurfaceWhite,
                border = BorderStroke(1.dp, SalesReportTheme.CardBorder),
                shadowElevation = 0.5.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        SalesTimeGrouping.DAY to "Day",
                        SalesTimeGrouping.WEEK to "Week",
                        SalesTimeGrouping.MONTH to "Month"
                    ).forEach { (grouping, label) ->
                        val isSelected = selectedGrouping == grouping
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSelected) SalesReportTheme.PrimaryBlue else Color.Transparent
                                )
                                .clickable { selectedGrouping = grouping },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 14.sp
                                ),
                                color = if (isSelected) Color.White else SalesReportTheme.TextNavy
                            )
                        }
                    }
                }
            }
        } else {
            // Standard Group by dropdown
            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SalesReportTheme.SurfaceWhite,
                    border = BorderStroke(1.dp, SalesReportTheme.CardBorder),
                    shadowElevation = 0.5.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showGroupingMenu = true }
                        .testTag("btn_timeline_grouping")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BarChart,
                                contentDescription = null,
                                tint = SalesReportTheme.PrimaryBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Group by: ${selectedGrouping.label}",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                ),
                                color = SalesReportTheme.TextNavy
                            )
                        }

                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            tint = SalesReportTheme.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = showGroupingMenu,
                    onDismissRequest = { showGroupingMenu = false }
                ) {
                    SalesTimeGrouping.entries.forEach { grouping ->
                        DropdownMenuItem(
                            text = { Text("Group by: ${grouping.label}") },
                            onClick = {
                                selectedGrouping = grouping
                                showGroupingMenu = false
                            }
                        )
                    }
                }
            }
        }

        // =====================================================================
        // LARGE INTERACTIVE CHART PANEL
        // =====================================================================
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("timeline_chart_panel"),
            shape = RoundedCornerShape(16.dp),
            color = SalesReportTheme.SurfaceWhite,
            border = BorderStroke(1.dp, SalesReportTheme.CardBorder),
            shadowElevation = 1.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimelineLargeBarChart(
                    buckets = activeMetrics.buckets,
                    selectedBucket = activeBucket,
                    currencySymbol = currencySymbol,
                    onSelectBucket = onSelectBucket,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                )
            }
        }

        // =====================================================================
        // SELECTED-PERIOD CARD (Directly below chart)
        // =====================================================================
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("card_selected_period"),
            shape = RoundedCornerShape(16.dp),
            color = SalesReportTheme.SurfaceWhite,
            border = BorderStroke(1.dp, SalesReportTheme.CardBorder),
            shadowElevation = 1.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Navigation Header: < 8 PM – 9 PM >
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val currentIndex = activeMetrics.buckets.indexOfFirst { it.id == activeBucket?.id }
                    val canGoPrev = currentIndex > 0
                    val canGoNext = currentIndex >= 0 && currentIndex < activeMetrics.buckets.size - 1

                    IconButton(
                        onClick = {
                            if (canGoPrev) {
                                onSelectBucket(activeMetrics.buckets[currentIndex - 1].id)
                            }
                        },
                        enabled = canGoPrev,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous Period",
                            tint = if (canGoPrev) SalesReportTheme.TextNavy else SalesReportTheme.CardBorder
                        )
                    }

                    Text(
                        text = activeBucket?.periodTitle ?: "8 PM – 9 PM",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        ),
                        color = SalesReportTheme.TextNavy
                    )

                    IconButton(
                        onClick = {
                            if (canGoNext) {
                                onSelectBucket(activeMetrics.buckets[currentIndex + 1].id)
                            }
                        },
                        enabled = canGoNext,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next Period",
                            tint = if (canGoNext) SalesReportTheme.TextNavy else SalesReportTheme.CardBorder
                        )
                    }
                }

                // Stats row: Sales & Distinct Bills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Sales
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SalesReportTheme.PaleBlueBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ShoppingCart,
                                contentDescription = null,
                                tint = SalesReportTheme.PrimaryBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = formatSalesAmount(activeBucket?.totalSales ?: 0.0, currencySymbol),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                ),
                                color = SalesReportTheme.TextNavy
                            )
                            Text(
                                text = "Sales",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = SalesReportTheme.TextMuted
                            )
                        }
                    }

                    // Bill count
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SalesReportTheme.PaleBlueBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Receipt,
                                contentDescription = null,
                                tint = SalesReportTheme.PrimaryBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            val count = activeBucket?.distinctBillsCount ?: 0
                            Text(
                                text = "$count",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                ),
                                color = SalesReportTheme.TextNavy
                            )
                            Text(
                                text = if (count == 1) "Bill" else "Bills",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = SalesReportTheme.TextMuted
                            )
                        }
                    }
                }

                // Primary Button: "View 1 bill" / "View N bills"
                val billsCount = activeBucket?.distinctBillsCount ?: 0
                val buttonText = when (billsCount) {
                    0 -> "No bills in this period"
                    1 -> "View 1 bill"
                    else -> "View $billsCount bills"
                }

                Button(
                    onClick = {
                        activeBucket?.id?.let { onViewBillsForBucket(it) }
                    },
                    enabled = billsCount > 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("btn_view_bucket_bills"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SalesReportTheme.PrimaryBlue,
                        disabledContainerColor = Color(0xFFCBD5E1)
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = buttonText,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = Color.White
                        )
                        if (billsCount > 0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // =====================================================================
        // NEARBY PERIODS SECTION
        // =====================================================================
        if (nearbyPeriods.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val nearbyTitle = if (activeMetrics.grouping == SalesTimeGrouping.HOUR) "Nearby hours" else "Nearby periods"
                Text(
                    text = nearbyTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    ),
                    color = SalesReportTheme.TextNavy,
                    modifier = Modifier.padding(top = 4.dp)
                )

                nearbyPeriods.forEach { bucket ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectBucket(bucket.id) }
                            .testTag("nearby_period_${bucket.id}"),
                        shape = RoundedCornerShape(12.dp),
                        color = SalesReportTheme.SurfaceWhite,
                        border = BorderStroke(1.dp, SalesReportTheme.CardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = bucket.periodTitle,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                ),
                                color = SalesReportTheme.TextNavy
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = formatSalesAmount(bucket.totalSales, currencySymbol),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    ),
                                    color = SalesReportTheme.TextNavy
                                )

                                Text(
                                    text = if (bucket.distinctBillsCount == 1) "1 bill" else "${bucket.distinctBillsCount} bills",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = SalesReportTheme.TextMuted
                                )

                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = SalesReportTheme.TextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

/**
 * Large Interactive Bar Chart for Phone 2 with smooth horizontal scrolling,
 * sticky Y-axis on the left, clear vertical bars, floating dark tooltip,
 * and axis labels that move synchronously with each bar.
 */
@Composable
fun TimelineLargeBarChart(
    buckets: List<SalesChartBucket>,
    selectedBucket: SalesChartBucket?,
    currencySymbol: String,
    onSelectBucket: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (buckets.isEmpty()) return

    val maxSales = remember(buckets) {
        val maxVal = buckets.maxOfOrNull { it.totalSales } ?: 0.0
        if (maxVal <= 0.0) 30000.0 else maxVal
    }

    val gridLevels = remember(maxSales) {
        val step = if (maxSales > 50000.0) 20000.0 else if (maxSales > 20000.0) 10000.0 else 5000.0
        val top = (Math.ceil(maxSales / step) * step).coerceAtLeast(step * 3)
        listOf(top, top * 0.66, top * 0.33, 0.0)
    }

    val topYValue = gridLevels.first()

    BoxWithConstraints(modifier = modifier) {
        val labelRowHeight = 24.dp
        val chartHeight = maxHeight - labelRowHeight
        val yAxisWidth = 36.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // Y-Axis Labels (Fixed on Left)
            Column(
                modifier = Modifier
                    .width(yAxisWidth)
                    .height(chartHeight),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                gridLevels.forEach { level ->
                    Text(
                        text = if (level >= 1000.0) "${(level / 1000.0).toInt()}K" else "${level.toInt()}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = SalesReportTheme.TextMuted
                    )
                }
            }

            // Horizontally Scrollable Plot Area (Bars + Moving Labels)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
            ) {
                // Horizontal background grid lines across visible width
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    gridLevels.forEach { _ ->
                        HorizontalDivider(
                            modifier = Modifier.fillMaxWidth(),
                            color = SalesReportTheme.CardBorder.copy(alpha = 0.6f),
                            thickness = 1.dp
                        )
                    }
                }

                val barScrollState = rememberScrollState()

                // Comfortable width per column to let axis labels breathe without squeeze
                val minColumnWidth = when {
                    buckets.size > 20 -> 44.dp
                    buckets.size in 10..20 -> 48.dp
                    buckets.size in 6..9 -> 56.dp
                    else -> 68.dp
                }

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(barScrollState),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    buckets.forEach { bucket ->
                        val isSelected = bucket.id == selectedBucket?.id
                        val barFraction = if (topYValue > 0.0) {
                            (bucket.totalSales / topYValue).coerceIn(0.04, 1.0).toFloat()
                        } else 0.04f

                        Column(
                            modifier = Modifier
                                .width(minColumnWidth)
                                .fillMaxHeight()
                                .clickable { onSelectBucket(bucket.id) }
                                .testTag("timeline_bar_${bucket.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            // Dark Tooltip above selected bar
                            if (isSelected) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF1E293B),
                                    shadowElevation = 6.dp,
                                    modifier = Modifier
                                        .padding(bottom = 4.dp)
                                        .offset(y = (-2).dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = formatSalesAmount(bucket.totalSales, currencySymbol),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp
                                            ),
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = if (bucket.distinctBillsCount == 1) "1 bill" else "${bucket.distinctBillsCount} bills",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            color = Color(0xFF94A3B8)
                                        )
                                    }
                                }
                            }

                            // The Bar
                            val barThickness = if (minColumnWidth > 50.dp) 24.dp else 18.dp
                            Box(
                                modifier = Modifier
                                    .width(barThickness)
                                    .height((chartHeight - 36.dp) * barFraction)
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(
                                        if (isSelected) SalesReportTheme.PrimaryBlue else SalesReportTheme.BarLightBlue
                                    )
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            // X-Axis Label moving directly with this bar!
                            Text(
                                text = bucket.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (isSelected) SalesReportTheme.PrimaryBlue else SalesReportTheme.TextMuted,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                modifier = Modifier.height(labelRowHeight)
                            )
                        }
                    }
                }
            }
        }
    }
}
