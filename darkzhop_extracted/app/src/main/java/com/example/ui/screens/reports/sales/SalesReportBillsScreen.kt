package com.example.ui.screens.reports.sales

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SaleWithItems

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesReportBillsScreen(
    summaryMetrics: SalesReportSummaryMetrics,
    bucketId: String?,
    currencySymbol: String,
    onSelectBill: (SaleWithItems) -> Unit,
    onClearTimeSelection: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedStatusFilter by remember { mutableStateOf("ALL") } // ALL, PAID, PART_PAID
    var showFilterSheet by remember { mutableStateOf(false) }

    val currentBucket = remember(summaryMetrics.buckets, bucketId) {
        if (bucketId != null) summaryMetrics.buckets.find { it.id == bucketId } else null
    }

    val sourceBills = remember(currentBucket, summaryMetrics.allMatchingSales) {
        if (currentBucket != null) currentBucket.matchingSales else summaryMetrics.allMatchingSales
    }

    val filteredBills = remember(sourceBills, searchQuery, selectedStatusFilter) {
        sourceBills.filter { item ->
            val sale = item.sale
            val statusUpper = sale.status.trim().uppercase()
            val isCredit = sale.paymentMethod.contains("CREDIT", ignoreCase = true) || statusUpper == "CREDIT"
            val isPaid = !isCredit && statusUpper != "REFUNDED" && statusUpper != "CANCELLED"

            val statusMatches = when (selectedStatusFilter) {
                "PAID" -> isPaid
                "PART_PAID" -> isCredit
                else -> true
            }

            val queryMatches = if (searchQuery.isBlank()) true else {
                val q = searchQuery.trim().lowercase()
                sale.receiptNumber.lowercase().contains(q) ||
                        sale.customerName.lowercase().contains(q) ||
                        sale.totalAmount.toString().contains(q) ||
                        sale.paymentMethod.lowercase().contains(q)
            }

            statusMatches && queryMatches
        }
    }

    val fullDateFormatted = remember(summaryMetrics.startDate) {
        SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(summaryMetrics.startDate))
    }

    val totalAmountForContext = remember(currentBucket, summaryMetrics.totalSales) {
        currentBucket?.totalSales ?: summaryMetrics.totalSales
    }

    val billCountForContext = remember(currentBucket, summaryMetrics.distinctBillsCount) {
        currentBucket?.distinctBillsCount ?: summaryMetrics.distinctBillsCount
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SalesReportTheme.Background)
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("sales_report_bills_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // =====================================================================
        // HEADER: Back Arrow, Title e.g. "Bills · 8 PM – 9 PM", Context Subtitle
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
                    .testTag("btn_bills_screen_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = SalesReportTheme.TextNavy
                )
            }

            Column {
                val headerTitle = if (currentBucket != null) {
                    "Bills · ${currentBucket.periodTitle}"
                } else {
                    "Bills · ${summaryMetrics.dateDisplayLabel}"
                }

                Text(
                    text = headerTitle,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    ),
                    color = SalesReportTheme.TextNavy,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = "$fullDateFormatted  •  ${formatSalesAmount(totalAmountForContext, currencySymbol)}  •  ${if (billCountForContext == 1) "1 bill" else "$billCountForContext bills"}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = SalesReportTheme.TextMuted
                )
            }
        }

        // =====================================================================
        // SEARCH BAR & FILTER BUTTON
        // =====================================================================
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Search Input Field
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = SalesReportTheme.SurfaceWhite,
                border = BorderStroke(1.dp, SalesReportTheme.CardBorder),
                shadowElevation = 0.5.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search",
                        tint = SalesReportTheme.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Bill, customer, amount...",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                color = SalesReportTheme.TextMuted
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                color = SalesReportTheme.TextNavy
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_bills_search")
                        )
                    }
                }
            }

            // Filter Button
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selectedStatusFilter != "ALL") SalesReportTheme.PaleBlueBg else SalesReportTheme.SurfaceWhite,
                border = BorderStroke(
                    1.dp,
                    if (selectedStatusFilter != "ALL") SalesReportTheme.PrimaryBlue else SalesReportTheme.CardBorder
                ),
                shadowElevation = 0.5.dp,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showFilterSheet = true }
                    .testTag("btn_bills_filter")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.FilterList,
                        contentDescription = "Filter",
                        tint = if (selectedStatusFilter != "ALL") SalesReportTheme.PrimaryBlue else SalesReportTheme.TextNavy,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Filter",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        ),
                        color = if (selectedStatusFilter != "ALL") SalesReportTheme.PrimaryBlue else SalesReportTheme.TextNavy
                    )
                }
            }
        }

        // =====================================================================
        // BILL LIST ROWS
        // =====================================================================
        if (filteredBills.isEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                shape = RoundedCornerShape(16.dp),
                color = SalesReportTheme.SurfaceWhite,
                border = BorderStroke(1.dp, SalesReportTheme.CardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Receipt,
                        contentDescription = null,
                        tint = SalesReportTheme.CardBorder,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "No bills found",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = SalesReportTheme.TextNavy
                    )
                    Text(
                        text = if (searchQuery.isNotBlank()) "No bills match '$searchQuery'"
                        else "No transactions in this period",
                        style = MaterialTheme.typography.bodySmall,
                        color = SalesReportTheme.TextMuted
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                filteredBills.forEach { saleWithItems ->
                    FilteredBillItemCard(
                        saleWithItems = saleWithItems,
                        currencySymbol = currencySymbol,
                        onClick = { onSelectBill(saleWithItems) }
                    )
                }
            }
        }

        // =====================================================================
        // TIME SELECTION CONTEXT & "CLEAR TIME SELECTION"
        // =====================================================================
        if (currentBucket != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = SalesReportTheme.TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Showing bills for ${currentBucket.periodTitle}",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = SalesReportTheme.TextMuted
                    )
                }

                Text(
                    text = "Clear time selection",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    ),
                    color = SalesReportTheme.PrimaryBlue,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onClearTimeSelection() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("btn_clear_time_selection")
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    // Filter Bottom Sheet
    if (showFilterSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = sheetState,
            containerColor = SalesReportTheme.SurfaceWhite
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Filter Bills by Status",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = SalesReportTheme.TextNavy
                )

                val filterOptions = listOf(
                    "ALL" to "All Bills",
                    "PAID" to "Paid Bills Only",
                    "PART_PAID" to "Part Paid / Credit Only"
                )

                filterOptions.forEach { (key, label) ->
                    val isSelected = selectedStatusFilter == key
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                selectedStatusFilter = key
                                showFilterSheet = false
                            },
                        color = if (isSelected) SalesReportTheme.PaleBlueBg else Color.Transparent,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (isSelected) SalesReportTheme.PrimaryBlue else SalesReportTheme.TextNavy,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

/**
 * Filtered Bill Card matching Phone 3:
 * Left blue receipt icon, #272 Kani egg, 8:45 PM, right amount ₹18,770, Paid badge, chevron.
 */
@Composable
fun FilteredBillItemCard(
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

    val timeFormatted = remember(sale.timestamp) {
        SimpleDateFormat("h:mm a", Locale.US).format(Date(sale.timestamp))
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag("filtered_bill_${sale.receiptNumber}"),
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
                        text = timeFormatted,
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
