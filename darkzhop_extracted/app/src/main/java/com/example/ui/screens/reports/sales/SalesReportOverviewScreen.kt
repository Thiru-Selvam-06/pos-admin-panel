package com.example.ui.screens.reports.sales

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxHeight
import com.example.data.model.SaleWithItems
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesReportOverviewScreen(
    summaryMetrics: SalesReportSummaryMetrics,
    currencySymbol: String,
    selectedBucketId: String?,
    onSelectBucket: (String) -> Unit,
    onOpenTimeline: (String) -> Unit,
    onSelectBill: (SaleWithItems) -> Unit,
    onSeeAllBills: () -> Unit,
    onDateRangeSelected: (SalesReportDateRange, Long?, Long?) -> Unit,
    onBackOrAllReports: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showDateRangeSheet by remember { mutableStateOf(false) }
    var showCustomDatePicker by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()

    // Determine currently highlighted bucket for the compact chart
    val activeBucket = remember(summaryMetrics.buckets, selectedBucketId) {
        if (selectedBucketId != null) {
            summaryMetrics.buckets.find { it.id == selectedBucketId }
        } else {
            // Default to the bucket with highest sales or 8 PM (20) if available
            summaryMetrics.buckets.filter { it.totalSales > 0 }
                .maxByOrNull { it.totalSales }
                ?: summaryMetrics.buckets.find { it.hourOfDay == 20 }
                ?: summaryMetrics.buckets.firstOrNull()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SalesReportTheme.Background)
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("sales_report_overview_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // =====================================================================
        // TOP ROW: Back Arrow, "Sales Report", Date Range Selector Pill
        // =====================================================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBackOrAllReports,
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("btn_sales_report_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back or All Reports",
                        tint = SalesReportTheme.TextNavy
                    )
                }
                Text(
                    text = "Sales Report",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp
                    ),
                    color = SalesReportTheme.TextNavy
                )
            }

            // Date selector pill
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SalesReportTheme.SurfaceWhite,
                border = BorderStroke(1.dp, SalesReportTheme.CardBorder),
                shadowElevation = 1.dp,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { showDateRangeSheet = true }
                    .testTag("btn_sales_report_date_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = SalesReportTheme.TextMuted,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = summaryMetrics.dateDisplayLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = SalesReportTheme.TextNavy,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = SalesReportTheme.TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // =====================================================================
        // SUMMARY ROW: Sales Card & Bills Card (Side by Side)
        // =====================================================================
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Sales Card
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .testTag("card_summary_sales"),
                shape = RoundedCornerShape(16.dp),
                color = SalesReportTheme.SurfaceWhite,
                border = BorderStroke(1.dp, SalesReportTheme.CardBorder),
                shadowElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            contentDescription = "Sales",
                            tint = SalesReportTheme.PrimaryBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Text(
                        text = formatSalesAmount(summaryMetrics.totalSales, currencySymbol),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp
                        ),
                        color = SalesReportTheme.TextNavy,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = "Sales",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = SalesReportTheme.TextMuted
                    )
                }
            }

            // Bills Card
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .testTag("card_summary_bills"),
                shape = RoundedCornerShape(16.dp),
                color = SalesReportTheme.SurfaceWhite,
                border = BorderStroke(1.dp, SalesReportTheme.CardBorder),
                shadowElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            contentDescription = "Bills",
                            tint = SalesReportTheme.PrimaryBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Text(
                        text = "${summaryMetrics.distinctBillsCount}",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp
                        ),
                        color = SalesReportTheme.TextNavy,
                        maxLines = 1
                    )

                    Text(
                        text = "Bills",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = SalesReportTheme.TextMuted
                    )
                }
            }
        }

        // =====================================================================
        // PAYMENT STATUS CARD: Collected vs Due with Thin Proportion Bar
        // =====================================================================
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("card_payment_status"),
            shape = RoundedCornerShape(16.dp),
            color = SalesReportTheme.SurfaceWhite,
            border = BorderStroke(1.dp, SalesReportTheme.CardBorder),
            shadowElevation = 1.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: Collected
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SalesReportTheme.CollectedGreenBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Collected",
                                tint = SalesReportTheme.CollectedGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = formatSalesAmount(summaryMetrics.collectedAmount, currencySymbol),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                               ),
                                color = SalesReportTheme.TextNavy,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Collected",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = SalesReportTheme.TextMuted
                            )
                        }
                    }

                    VerticalDivider(
                        modifier = Modifier
                            .height(36.dp)
                            .padding(horizontal = 8.dp),
                        color = SalesReportTheme.CardBorder
                    )

                    // Right: Due
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SalesReportTheme.DueAmberBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = "Due",
                                tint = SalesReportTheme.DueAmber,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = formatSalesAmount(summaryMetrics.dueAmount, currencySymbol),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                ),
                                color = SalesReportTheme.TextNavy,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Due",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = SalesReportTheme.TextMuted
                            )
                        }
                    }
                }

                // Thin rounded proportion progress bar
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val greenWeight = summaryMetrics.collectedPercentage.coerceIn(0, 100).toFloat() / 100f
                    val amberWeight = (1f - greenWeight).coerceIn(0f, 1f)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(SalesReportTheme.CardBorder)
                    ) {
                        if (greenWeight > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(greenWeight)
                                    .height(6.dp)
                                    .background(SalesReportTheme.CollectedGreen)
                            )
                        }
                        if (amberWeight > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(amberWeight)
                                    .height(6.dp)
                                    .background(SalesReportTheme.DueAmber)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${summaryMetrics.collectedPercentage}%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = SalesReportTheme.TextMuted
                        )
                        Text(
                            text = "${summaryMetrics.duePercentage}%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = SalesReportTheme.TextMuted
                        )
                    }
                }
            }
        }

        // =====================================================================
        // COMPACT CHART CARD: "Sales by hour"
        // =====================================================================
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("card_sales_by_hour_chart")
                .clickable {
                    onOpenTimeline(activeBucket?.id ?: summaryMetrics.buckets.firstOrNull()?.id ?: "")
                },
            shape = RoundedCornerShape(16.dp),
            color = SalesReportTheme.SurfaceWhite,
            border = BorderStroke(1.dp, SalesReportTheme.CardBorder),
            shadowElevation = 1.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Chart header row
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                            text = if (summaryMetrics.dateRange == SalesReportDateRange.LAST_7_DAYS ||
                                summaryMetrics.dateRange == SalesReportDateRange.THIS_WEEK
                            ) "Sales by day" else "Sales by hour",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            ),
                            color = SalesReportTheme.TextNavy
                        )
                    }

                    Text(
                        text = "Total: ${formatSalesAmount(summaryMetrics.totalSales, currencySymbol)}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        ),
                        color = SalesReportTheme.TextNavy
                    )
                }

                // Interactive Bar Chart
                InteractiveBarChart(
                    buckets = summaryMetrics.buckets,
                    selectedBucket = activeBucket,
                    currencySymbol = currencySymbol,
                    onSelectBucket = onSelectBucket,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                )
            }
        }

        // =====================================================================
        // BILLS TODAY (OR SELECTED RANGE) SECTION
        // =====================================================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val billsTitle = if (summaryMetrics.dateRange == SalesReportDateRange.TODAY) {
                "Bills today (${summaryMetrics.distinctBillsCount})"
            } else {
                "Bills (${summaryMetrics.distinctBillsCount})"
            }

            Text(
                text = billsTitle,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                ),
                color = SalesReportTheme.TextNavy
            )

            Text(
                text = "See all",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                ),
                color = SalesReportTheme.PrimaryBlue,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onSeeAllBills() }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .testTag("btn_see_all_bills")
            )
        }

        // List of recent bill items
        if (summaryMetrics.recentSales.isEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                shape = RoundedCornerShape(12.dp),
                color = SalesReportTheme.SurfaceWhite,
                border = BorderStroke(1.dp, SalesReportTheme.CardBorder)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No bills recorded for this period",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SalesReportTheme.TextMuted
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                summaryMetrics.recentSales.forEach { saleWithItems ->
                    BillListItemCard(
                        saleWithItems = saleWithItems,
                        currencySymbol = currencySymbol,
                        onClick = { onSelectBill(saleWithItems) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    // =========================================================================
    // DATE RANGE SELECTION BOTTOM SHEET
    // =========================================================================
    if (showDateRangeSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showDateRangeSheet = false },
            sheetState = sheetState,
            containerColor = SalesReportTheme.SurfaceWhite
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Select Date Range",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = SalesReportTheme.TextNavy
                )

                SalesReportDateRange.entries.forEach { range ->
                    val isSelected = summaryMetrics.dateRange == range
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                showDateRangeSheet = false
                                if (range == SalesReportDateRange.CUSTOM) {
                                    showCustomDatePicker = true
                                } else {
                                    onDateRangeSelected(range, null, null)
                                }
                            },
                        color = if (isSelected) SalesReportTheme.PaleBlueBg else Color.Transparent,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = range.label,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (isSelected) SalesReportTheme.PrimaryBlue else SalesReportTheme.TextNavy
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = SalesReportTheme.PrimaryBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    // Custom Date Picker Dialog
    if (showCustomDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = summaryMetrics.startDate
        )
        DatePickerDialog(
            onDismissRequest = { showCustomDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { pickedMillis ->
                            // Set to full day bounds
                            val cal = java.util.Calendar.getInstance()
                            cal.timeInMillis = pickedMillis
                            cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
                            cal.set(java.util.Calendar.MINUTE, 0)
                            cal.set(java.util.Calendar.SECOND, 0)
                            cal.set(java.util.Calendar.MILLISECOND, 0)
                            val start = cal.timeInMillis
                            cal.set(java.util.Calendar.HOUR_OF_DAY, 23)
                            cal.set(java.util.Calendar.MINUTE, 59)
                            cal.set(java.util.Calendar.SECOND, 59)
                            cal.set(java.util.Calendar.MILLISECOND, 999)
                            val end = cal.timeInMillis
                            onDateRangeSelected(SalesReportDateRange.CUSTOM, start, end)
                        }
                        showCustomDatePicker = false
                    }
                ) {
                    Text("Apply", color = SalesReportTheme.PrimaryBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDatePicker = false }) {
                    Text("Cancel", color = SalesReportTheme.TextMuted)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

/**
 * Interactive bar chart matching the reference visual style:
 * - Subtle horizontal gridlines and Y-axis scale (0, 10K, 20K, 30K)
 * - Vertical hourly bars: Pale blue for unselected, strong blue for selected
 * - Floating dark tooltip above the selected bar with amount and bill count
 * - Readable X-axis labels (12 AM, 4 AM, 8 AM, 12 PM, 4 PM, 8 PM)
 */
@Composable
fun InteractiveBarChart(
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

    // Grid scale levels (e.g. 30K, 20K, 10K, 0)
    val gridLevels = remember(maxSales) {
        val step = if (maxSales > 50000.0) 20000.0 else if (maxSales > 20000.0) 10000.0 else 5000.0
        val top = (Math.ceil(maxSales / step) * step).coerceAtLeast(step * 3)
        listOf(top, top * 0.66, top * 0.33, 0.0)
    }

    val topYValue = gridLevels.first()

    BoxWithConstraints(modifier = modifier) {
        val labelRowHeight = 22.dp
        val chartHeight = maxHeight - labelRowHeight
        val yAxisWidth = 36.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // Left Y-Axis Labels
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
                        color = SalesReportTheme.TextMuted,
                        textAlign = TextAlign.Start
                    )
                }
            }

            // Plot Area with Grid Lines and Bars
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
            ) {
                // Background subtle horizontal grid lines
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

                // 24 Hourly bars evenly spaced across the plot area
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    buckets.forEach { bucket ->
                        val isSelected = bucket.id == selectedBucket?.id
                        val barFraction = if (topYValue > 0.0) {
                            (bucket.totalSales / topYValue).coerceIn(0.04, 1.0).toFloat()
                        } else 0.04f

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(chartHeight)
                                .clickable { onSelectBucket(bucket.id) },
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
                                        .padding(bottom = 2.dp)
                                        .offset(y = (-2).dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = formatSalesAmount(bucket.totalSales, currencySymbol),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp
                                            ),
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = if (bucket.distinctBillsCount == 1) "1 bill" else "${bucket.distinctBillsCount} bills",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                            color = Color(0xFF94A3B8)
                                        )
                                    }
                                }
                            }

                            // The Bar
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.55f)
                                    .fillMaxHeight(barFraction)
                                    .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                    .background(
                                        if (isSelected) SalesReportTheme.PrimaryBlue else SalesReportTheme.BarLightBlue
                                    )
                            )
                        }
                    }
                }

                // X-Axis Bottom Labels Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(labelRowHeight)
                        .align(Alignment.BottomCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val keyLabels = listOf("12 AM", "4 AM", "8 AM", "12 PM", "4 PM", "8 PM")
                    keyLabels.forEach { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = SalesReportTheme.TextMuted
                        )
                    }
                }
            }
        }
    }
}

/**
 * Bill item row component matching the reference design:
 * Receipt icon, Bill #, Customer Name, Timestamp, Prominent Amount, and Status Badge.
 */
@Composable
fun BillListItemCard(
    saleWithItems: SaleWithItems,
    currencySymbol: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sale = saleWithItems.sale
    val statusUpper = sale.status.trim().uppercase()
    val isCredit = sale.paymentMethod.contains("CREDIT", ignoreCase = true) || statusUpper == "CREDIT"
    val isRefunded = statusUpper == "REFUNDED" || statusUpper == "CANCELLED"

    val (badgeText, badgeBg, badgeColor) = when {
        isRefunded -> Triple(statusUpper, Color(0xFFFEE2E2), Color(0xFFDC2626))
        isCredit -> Triple("Part paid", SalesReportTheme.DueAmberBg, SalesReportTheme.DueAmber)
        else -> Triple("Paid", SalesReportTheme.CollectedGreenBg, SalesReportTheme.CollectedGreen)
    }

    val dateFormatted = remember(sale.timestamp) {
        SimpleDateFormat("dd MMM yyyy   hh:mm a", Locale.US).format(Date(sale.timestamp))
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag("bill_item_${sale.receiptNumber}"),
        shape = RoundedCornerShape(14.dp),
        color = SalesReportTheme.SurfaceWhite,
        border = BorderStroke(1.dp, SalesReportTheme.CardBorder),
        shadowElevation = 0.5.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Icon + Bill Details
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SalesReportTheme.PaleBlueBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Receipt,
                        contentDescription = null,
                        tint = SalesReportTheme.PrimaryBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "#${sale.receiptNumber.replace("INV-2025-", "").replace("INV-", "")}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = SalesReportTheme.TextNavy
                        )
                        if (sale.customerName.isNotBlank()) {
                            Text(
                                text = sale.customerName,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                ),
                                color = SalesReportTheme.TextNavy,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Text(
                        text = dateFormatted,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = SalesReportTheme.TextMuted
                    )
                }
            }

            // Right: Amount + Status Badge + Chevron
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = formatSalesAmount(sale.totalAmount, currencySymbol),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        ),
                        color = SalesReportTheme.TextNavy
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = badgeBg
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Open Invoice",
                    tint = SalesReportTheme.TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
