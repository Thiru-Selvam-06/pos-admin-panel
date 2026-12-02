package com.example.ui.screens.reports.returns

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AssignmentReturn
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RefundRecordEntity
import com.example.data.model.RefundSettlementStatus
import com.example.data.model.ReturnDocumentStatus
import com.example.data.model.ReturnReasonOption
import com.example.data.model.SalesReturnWithItems
import com.example.data.repository.ReturnsRefundsEngine
import com.example.ui.theme.LocalPosStrings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal object ReturnsTheme {
    val ScreenBg = Color(0xFFF8FAFC)
    val CardBg = Color(0xFFFFFFFF)
    val CardBorder = Color(0xFFE2E8F0)
    val PrimaryIndigo = Color(0xFF4F46E5)
    val IndigoSoftBg = Color(0xFFEEF2FF)
    val TextPrimary = Color(0xFF0F172A)
    val TextMuted = Color(0xFF64748B)
    val Emerald = Color(0xFF059669)
    val EmeraldSoftBg = Color(0xFFECFDF5)
    val Amber = Color(0xFFD97706)
    val AmberSoftBg = Color(0xFFFFFBEB)
    val Rose = Color(0xFFDC2626)
    val RoseSoftBg = Color(0xFFFEF2F2)
    val Blue = Color(0xFF2563EB)
    val BlueSoftBg = Color(0xFFEFF6FF)
}

enum class ReturnsDateFilter(val label: String) {
    TODAY("Today"),
    LAST_7_DAYS("7 Days"),
    LAST_30_DAYS("30 Days"),
    ALL_TIME("All Time")
}

enum class ReturnsSortOrder(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    HIGHEST("Highest Value")
}

internal fun computeReturnsDateBounds(filter: ReturnsDateFilter, now: Long = System.currentTimeMillis()): Pair<Long, Long> {
    if (filter == ReturnsDateFilter.ALL_TIME) return 0L to Long.MAX_VALUE
    val cal = Calendar.getInstance().apply { timeInMillis = now }
    cal.set(Calendar.HOUR_OF_DAY, 23)
    cal.set(Calendar.MINUTE, 59)
    cal.set(Calendar.SECOND, 59)
    cal.set(Calendar.MILLISECOND, 999)
    val end = cal.timeInMillis

    val startCal = Calendar.getInstance().apply { timeInMillis = now }
    when (filter) {
        ReturnsDateFilter.TODAY -> Unit
        ReturnsDateFilter.LAST_7_DAYS -> startCal.add(Calendar.DAY_OF_YEAR, -6)
        ReturnsDateFilter.LAST_30_DAYS -> startCal.add(Calendar.DAY_OF_YEAR, -29)
        ReturnsDateFilter.ALL_TIME -> Unit
    }
    startCal.set(Calendar.HOUR_OF_DAY, 0)
    startCal.set(Calendar.MINUTE, 0)
    startCal.set(Calendar.SECOND, 0)
    startCal.set(Calendar.MILLISECOND, 0)
    return startCal.timeInMillis to end
}

/**
 * Combined Returns & Refunds screen (Reference Screens A & F).
 * Opens directly from the existing Reports catalog with Returns tab active by default.
 */
@Composable
fun ReturnsAndRefundsScreen(
    salesReturns: List<SalesReturnWithItems>,
    refundRecords: List<RefundRecordEntity>,
    currencySymbol: String,
    activeTab: Int,
    onSelectTab: (Int) -> Unit,
    onOpenReturnDetail: (Long) -> Unit,
    onOpenRefundDetail: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalPosStrings.current
    var dateFilter by remember { mutableStateOf(ReturnsDateFilter.LAST_30_DAYS) }
    var sortOrder by remember { mutableStateOf(ReturnsSortOrder.NEWEST) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val (startTs, endTs) = remember(dateFilter) { computeReturnsDateBounds(dateFilter) }
    val dateRangeSubtitle = remember(dateFilter, startTs, endTs) {
        if (dateFilter == ReturnsDateFilter.ALL_TIME) {
            "All recorded dates"
        } else {
            val fmt = SimpleDateFormat("dd MMM yyyy", Locale.US)
            if (dateFilter == ReturnsDateFilter.TODAY) {
                "Today • ${fmt.format(Date(startTs))}"
            } else {
                "${fmt.format(Date(startTs))} – ${fmt.format(Date(endTs))}"
            }
        }
    }

    val filteredReturns = remember(salesReturns, startTs, endTs, sortOrder) {
        val inRange = salesReturns.filter { it.salesReturn.timestamp in startTs..endTs }
        when (sortOrder) {
            ReturnsSortOrder.NEWEST -> inRange.sortedByDescending { it.salesReturn.timestamp }
            ReturnsSortOrder.OLDEST -> inRange.sortedBy { it.salesReturn.timestamp }
            ReturnsSortOrder.HIGHEST -> inRange.sortedByDescending { it.salesReturn.totalReturnValue }
        }
    }

    val filteredRefunds = remember(refundRecords, startTs, endTs, sortOrder) {
        val inRange = refundRecords.filter { it.createdAt in startTs..endTs }
        when (sortOrder) {
            ReturnsSortOrder.NEWEST -> inRange.sortedByDescending { it.createdAt }
            ReturnsSortOrder.OLDEST -> inRange.sortedBy { it.createdAt }
            ReturnsSortOrder.HIGHEST -> inRange.sortedByDescending { it.approvedAmount }
        }
    }

    val returnsMetrics = remember(filteredReturns) {
        ReturnsRefundsEngine.computeReturnsMetrics(filteredReturns)
    }
    val refundsMetrics = remember(filteredRefunds) {
        ReturnsRefundsEngine.computeRefundsMetrics(filteredRefunds)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ReturnsTheme.ScreenBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .testTag("returns_and_refunds_screen")
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ReturnsTheme.CardBg)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_returns_refunds_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = strings.back,
                        tint = ReturnsTheme.TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.returnsAndRefunds,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp
                        ),
                        color = ReturnsTheme.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = null,
                            tint = ReturnsTheme.TextMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = dateRangeSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = ReturnsTheme.TextMuted
                        )
                    }
                }
            }

            // Segmented Indigo Tabs: Returns | Refunds
            Surface(
                color = ReturnsTheme.CardBg,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Date Filter Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReturnsDateFilter.entries.forEach { preset ->
                            val selected = dateFilter == preset
                            FilterChip(
                                selected = selected,
                                onClick = { dateFilter = preset },
                                label = {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ReturnsTheme.IndigoSoftBg,
                                    selectedLabelColor = ReturnsTheme.PrimaryIndigo
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = ReturnsTheme.CardBorder,
                                    selectedBorderColor = ReturnsTheme.PrimaryIndigo.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier.testTag("chip_date_${preset.name.lowercase()}")
                            )
                        }
                    }

                    // Segmented Tab Row
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF1F5F9),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SegmentedTabButton(
                                label = strings.returnsTab,
                                count = filteredReturns.size,
                                selected = activeTab == 0,
                                onClick = { onSelectTab(0) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tab_returns")
                            )
                            SegmentedTabButton(
                                label = strings.refundsTab,
                                count = filteredRefunds.size,
                                selected = activeTab == 1,
                                onClick = { onSelectTab(1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tab_refunds")
                            )
                        }
                    }
                }
            }

            // Content Body
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activeTab == 0) {
                    // 2x2 Returns KPI Grid
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                KpiSummaryCard(
                                    title = strings.returnValue,
                                    value = ReturnsRefundsEngine.formatMoney(returnsMetrics.totalReturnValue, currencySymbol),
                                    subtitle = null,
                                    icon = Icons.Outlined.AssignmentReturn,
                                    iconBg = ReturnsTheme.EmeraldSoftBg,
                                    iconTint = ReturnsTheme.Emerald,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("kpi_return_value")
                                )
                                KpiSummaryCard(
                                    title = strings.returnTransactions,
                                    value = returnsMetrics.returnTransactions.toString(),
                                    subtitle = "${returnsMetrics.billsAffected} ${strings.billsAffected.lowercase()}",
                                    icon = Icons.Outlined.Description,
                                    iconBg = ReturnsTheme.IndigoSoftBg,
                                    iconTint = ReturnsTheme.PrimaryIndigo,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("kpi_return_txns")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                KpiSummaryCard(
                                    title = strings.returnedUnits,
                                    value = ReturnsRefundsEngine.formatQty(returnsMetrics.unitsReturned),
                                    subtitle = if (returnsMetrics.restockedUnits > 0) "${ReturnsRefundsEngine.formatQty(returnsMetrics.restockedUnits)} restocked" else null,
                                    icon = Icons.Outlined.Inventory2,
                                    iconBg = ReturnsTheme.BlueSoftBg,
                                    iconTint = ReturnsTheme.Blue,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("kpi_returned_units")
                                )
                                KpiSummaryCard(
                                    title = strings.defectiveItems,
                                    value = ReturnsRefundsEngine.formatQty(returnsMetrics.defectiveUnits),
                                    subtitle = if (returnsMetrics.quarantineUnits > 0) "${ReturnsRefundsEngine.formatQty(returnsMetrics.quarantineUnits)} pending review" else null,
                                    icon = Icons.Outlined.WarningAmber,
                                    iconBg = ReturnsTheme.RoseSoftBg,
                                    iconTint = ReturnsTheme.Rose,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("kpi_defective_items")
                                )
                            }
                        }
                    }

                    // List Section Header + Sort
                    item {
                        RecordsSectionHeader(
                            title = "Return Records (${filteredReturns.size})",
                            sortOrder = sortOrder,
                            expanded = sortMenuExpanded,
                            onToggle = { sortMenuExpanded = !sortMenuExpanded },
                            onDismiss = { sortMenuExpanded = false },
                            onSelectSort = {
                                sortOrder = it
                                sortMenuExpanded = false
                            }
                        )
                    }

                    if (filteredReturns.isEmpty()) {
                        item {
                            EmptyLedgerStateCard(
                                icon = Icons.Outlined.AssignmentReturn,
                                title = strings.noReturnsFound,
                                description = "Customer product returns processed from any saved invoice will appear here with full stock and audit history.",
                                showResetFilter = dateFilter != ReturnsDateFilter.ALL_TIME,
                                onResetFilter = { dateFilter = ReturnsDateFilter.ALL_TIME }
                            )
                        }
                    } else {
                        items(filteredReturns, key = { it.salesReturn.id }) { item ->
                            ReturnRecordCard(
                                record = item,
                                currencySymbol = currencySymbol,
                                viewDetailsLabel = strings.viewDetails,
                                onClick = { onOpenReturnDetail(item.salesReturn.id) }
                            )
                        }
                    }
                } else {
                    // 2x2 Refunds KPI Grid
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                KpiSummaryCard(
                                    title = strings.refundsPaid,
                                    value = ReturnsRefundsEngine.formatMoney(refundsMetrics.refundsPaid, currencySymbol),
                                    subtitle = if (refundsMetrics.cashRefundsPaid > 0) "Cash: ${ReturnsRefundsEngine.formatMoney(refundsMetrics.cashRefundsPaid, currencySymbol)}" else null,
                                    icon = Icons.Outlined.AccountBalanceWallet,
                                    iconBg = ReturnsTheme.EmeraldSoftBg,
                                    iconTint = ReturnsTheme.Emerald,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("kpi_refunds_paid")
                                )
                                KpiSummaryCard(
                                    title = strings.refundsPending,
                                    value = ReturnsRefundsEngine.formatMoney(refundsMetrics.refundsPending, currencySymbol),
                                    subtitle = "Unpaid payable",
                                    icon = Icons.Outlined.Schedule,
                                    iconBg = ReturnsTheme.AmberSoftBg,
                                    iconTint = ReturnsTheme.Amber,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("kpi_refunds_pending")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                KpiSummaryCard(
                                    title = strings.refundTransactions,
                                    value = refundsMetrics.refundTransactions.toString(),
                                    subtitle = "${refundsMetrics.billsRefunded} bills",
                                    icon = Icons.Outlined.Payments,
                                    iconBg = ReturnsTheme.IndigoSoftBg,
                                    iconTint = ReturnsTheme.PrimaryIndigo,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("kpi_refund_txns")
                                )
                                KpiSummaryCard(
                                    title = strings.paymentReversals,
                                    value = refundsMetrics.paymentReversals.toString(),
                                    subtitle = null,
                                    icon = Icons.Outlined.SwapHoriz,
                                    iconBg = ReturnsTheme.BlueSoftBg,
                                    iconTint = ReturnsTheme.Blue,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("kpi_payment_reversals")
                                )
                            }
                        }
                    }

                    item {
                        RecordsSectionHeader(
                            title = "Refund Records (${filteredRefunds.size})",
                            sortOrder = sortOrder,
                            expanded = sortMenuExpanded,
                            onToggle = { sortMenuExpanded = !sortMenuExpanded },
                            onDismiss = { sortMenuExpanded = false },
                            onSelectSort = {
                                sortOrder = it
                                sortMenuExpanded = false
                            }
                        )
                    }

                    if (filteredRefunds.isEmpty()) {
                        item {
                            EmptyLedgerStateCard(
                                icon = Icons.Outlined.Payments,
                                title = strings.noRefundsFound,
                                description = "Completed and pending refund payouts linked to returns or invoices will appear here separately from returned goods.",
                                showResetFilter = dateFilter != ReturnsDateFilter.ALL_TIME,
                                onResetFilter = { dateFilter = ReturnsDateFilter.ALL_TIME }
                            )
                        }
                    } else {
                        items(filteredRefunds, key = { it.id }) { refund ->
                            RefundRecordCard(
                                record = refund,
                                currencySymbol = currencySymbol,
                                viewDetailsLabel = strings.viewDetails,
                                onClick = { onOpenRefundDetail(refund.id) }
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun SegmentedTabButton(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) ReturnsTheme.PrimaryIndigo else Color.Transparent,
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                ),
                color = if (selected) Color.White else ReturnsTheme.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                shape = CircleShape,
                color = if (selected) Color.White.copy(alpha = 0.22f) else ReturnsTheme.CardBorder
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    ),
                    color = if (selected) Color.White else ReturnsTheme.TextPrimary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun KpiSummaryCard(
    title: String,
    value: String,
    subtitle: String?,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ReturnsTheme.CardBg,
        border = BorderStroke(1.dp, ReturnsTheme.CardBorder),
        shadowElevation = 0.5.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    ),
                    color = ReturnsTheme.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = ReturnsTheme.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = ReturnsTheme.TextMuted.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordsSectionHeader(
    title: String,
    sortOrder: ReturnsSortOrder,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
    onSelectSort: (ReturnsSortOrder) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            ),
            color = ReturnsTheme.TextPrimary
        )
        Box {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ReturnsTheme.IndigoSoftBg,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onToggle)
                    .testTag("btn_sort_returns_refunds")
            ) {
                Text(
                    text = "Sort: ${sortOrder.label} ▾",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ReturnsTheme.PrimaryIndigo,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
                ReturnsSortOrder.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        onClick = { onSelectSort(option) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ReturnRecordCard(
    record: SalesReturnWithItems,
    currencySymbol: String,
    viewDetailsLabel: String,
    onClick: () -> Unit
) {
    val header = record.salesReturn
    val dateStr = remember(header.timestamp) {
        SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.US).format(Date(header.timestamp))
    }
    val reasonLabel = remember(header.primaryReason) {
        ReturnReasonOption.fromCode(header.primaryReason).label
    }
    val statusObj = ReturnDocumentStatus.fromCode(header.status)
    val (statusBg, statusTint) = when (statusObj) {
        ReturnDocumentStatus.COMPLETED -> ReturnsTheme.EmeraldSoftBg to ReturnsTheme.Emerald
        ReturnDocumentStatus.PENDING_REVIEW -> ReturnsTheme.AmberSoftBg to ReturnsTheme.Amber
        ReturnDocumentStatus.REVERSED -> ReturnsTheme.RoseSoftBg to ReturnsTheme.Rose
        ReturnDocumentStatus.RECORDED -> ReturnsTheme.IndigoSoftBg to ReturnsTheme.PrimaryIndigo
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ReturnsTheme.CardBg,
        border = BorderStroke(1.dp, ReturnsTheme.CardBorder),
        shadowElevation = 0.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("return_card_${header.returnNumber}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(ReturnsTheme.IndigoSoftBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.AssignmentReturn,
                    contentDescription = null,
                    tint = ReturnsTheme.PrimaryIndigo,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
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
                        Text(
                            text = header.returnNumber,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = ReturnsTheme.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(shape = RoundedCornerShape(6.dp), color = statusBg) {
                            Text(
                                text = statusObj.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                color = statusTint,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = ReturnsRefundsEngine.formatMoney(header.totalReturnValue, currencySymbol),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        color = ReturnsTheme.TextPrimary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ReceiptLong,
                        contentDescription = null,
                        tint = ReturnsTheme.TextMuted,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Bill #${header.originalReceiptNumber} • ${ReturnsRefundsEngine.formatQty(header.totalReturnedUnits)} unit(s) • $reasonLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = ReturnsTheme.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (header.customerName.isNotBlank()) {
                    Text(
                        text = header.customerName,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = ReturnsTheme.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = ReturnsTheme.TextMuted
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = viewDetailsLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = ReturnsTheme.PrimaryIndigo
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = ReturnsTheme.PrimaryIndigo,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RefundRecordCard(
    record: RefundRecordEntity,
    currencySymbol: String,
    viewDetailsLabel: String,
    onClick: () -> Unit
) {
    val dateStr = remember(record.createdAt) {
        SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.US).format(Date(record.createdAt))
    }
    val statusObj = RefundSettlementStatus.fromCode(record.status)
    val (statusBg, statusTint) = when (statusObj) {
        RefundSettlementStatus.PAID -> ReturnsTheme.EmeraldSoftBg to ReturnsTheme.Emerald
        RefundSettlementStatus.PENDING -> ReturnsTheme.AmberSoftBg to ReturnsTheme.Amber
        RefundSettlementStatus.PARTIALLY_PAID -> ReturnsTheme.BlueSoftBg to ReturnsTheme.Blue
        RefundSettlementStatus.FAILED, RefundSettlementStatus.REVERSED -> ReturnsTheme.RoseSoftBg to ReturnsTheme.Rose
    }

    val linkSummary = if (record.returnNumber.isNotBlank()) {
        "Return: ${record.returnNumber} | Bill #${record.originalReceiptNumber}"
    } else {
        "Refund Only | Bill #${record.originalReceiptNumber}"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ReturnsTheme.CardBg,
        border = BorderStroke(1.dp, ReturnsTheme.CardBorder),
        shadowElevation = 0.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("refund_card_${record.refundNumber}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(statusBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Payments,
                    contentDescription = null,
                    tint = statusTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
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
                        Text(
                            text = record.refundNumber,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = ReturnsTheme.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(shape = RoundedCornerShape(6.dp), color = statusBg) {
                            Text(
                                text = statusObj.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                color = statusTint,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = ReturnsRefundsEngine.formatMoney(record.approvedAmount, currencySymbol),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        color = ReturnsTheme.TextPrimary
                    )
                }

                Text(
                    text = linkSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = ReturnsTheme.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = "Method: ${record.method}${if (record.remainingPayable > 0.005) " • Remaining: ${ReturnsRefundsEngine.formatMoney(record.remainingPayable, currencySymbol)}" else ""}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = ReturnsTheme.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = ReturnsTheme.TextMuted
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = viewDetailsLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = ReturnsTheme.PrimaryIndigo
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = ReturnsTheme.PrimaryIndigo,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLedgerStateCard(
    icon: ImageVector,
    title: String,
    description: String,
    showResetFilter: Boolean,
    onResetFilter: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ReturnsTheme.CardBg,
        border = BorderStroke(1.dp, ReturnsTheme.CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(ReturnsTheme.IndigoSoftBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ReturnsTheme.PrimaryIndigo,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ReturnsTheme.TextPrimary
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = ReturnsTheme.TextMuted
            )
            if (showResetFilter) {
                OutlinedButton(
                    onClick = onResetFilter,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("btn_show_all_time")
                ) {
                    Text("Show All Time", color = ReturnsTheme.PrimaryIndigo)
                }
            }
        }
    }
}
