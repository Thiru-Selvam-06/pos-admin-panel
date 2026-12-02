package com.example.ui.screens.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PriceChange
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.B2BCustomerSummaryRow
import com.example.data.model.B2CDailySummaryRow
import com.example.data.model.GstAnalyticsData
import com.example.data.model.GstSummaryData
import com.example.data.model.Gstr1Data
import com.example.data.model.Gstr3bData
import com.example.data.model.HsnSacSummaryRow
import com.example.data.model.PurchaseEntity
import com.example.data.model.SaleWithItems
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Unified POS & GST Design Palette
val GstPrimaryIndigo = Color(0xFF4F46E5)
val GstPrimaryLight = Color(0xFFEEF2FF)
val GstDarkSlate = Color(0xFF0F172A)
val GstMutedSlate = Color(0xFF64748B)
val GstCardBgWhite = Color(0xFFFFFFFF)
val GstSubtleBorder = Color(0xFFE2E8F0)
val GstCanvasBg = Color(0xFFF8FAFC)
val GstTrendGreen = Color(0xFF16A34A)
val GstAmberWarn = Color(0xFFD97706)
val GstRedErr = Color(0xFFDC2626)

// -----------------------------------------------------------------------------
// Standard Reusable Metric & Section Cards (Reference Consistent)
// -----------------------------------------------------------------------------
@Composable
fun GstMetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = GstDarkSlate,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = GstCardBgWhite,
        border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable { onClick() } else Modifier
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = GstMutedSlate,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = GstMutedSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun GstSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    trailingFilter: Boolean = false,
    onFilterClick: () -> Unit = {}
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = GstCardBgWhite,
            border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
            modifier = Modifier.weight(1f).height(44.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = GstMutedSlate,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            color = GstMutedSlate.copy(alpha = 0.8f)
                        )
                    }
                    androidx.compose.foundation.text.BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.sp,
                            color = GstDarkSlate
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (trailingFilter) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = GstCardBgWhite,
                border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
                modifier = Modifier
                    .size(44.dp)
                    .clickable { onFilterClick() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Filter",
                        tint = GstDarkSlate,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Screen 11: HSN/SAC Details (Reference Image Screen 11)
// -----------------------------------------------------------------------------
@Composable
fun HsnSacDetailsScreenContent(
    currency: String,
    hsnRows: List<HsnSacSummaryRow>,
    onSelectHsn: (HsnSacSummaryRow) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filtered = hsnRows.filter {
        it.hsnSac.contains(searchQuery, ignoreCase = true) ||
                it.description.contains(searchQuery, ignoreCase = true)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "HSN/SAC Details",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = GstDarkSlate
        )

        GstSearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search HSN/SAC or product..."
        )

        if (filtered.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = GstCardBgWhite,
                border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.padding(32.dp), contentAlignment = Alignment.Center) {
                    Text("No HSN/SAC records found.", style = MaterialTheme.typography.bodyMedium, color = GstMutedSlate)
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filtered.forEach { row ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GstCardBgWhite,
                        border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectHsn(row) }
                            .testTag("hsn_item_${row.hsnSac}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Left Badge with HSN code
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (row.isMissingHsn) GstAmberWarn.copy(alpha = 0.12f) else Color(0xFFF1F5F9))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = row.hsnSac,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (row.isMissingHsn) GstAmberWarn else GstDarkSlate
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            // Product Name & Count
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.description,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = GstDarkSlate,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${row.totalQuantity} items • ${row.invoiceCount} invoices",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GstMutedSlate
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            // Amount & Chevron
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "$currency ${"%,.2f".format(row.taxableValue)}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = GstDarkSlate
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = GstMutedSlate,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Screen 12: HSN Item Transactions (Reference Image Screen 12)
// -----------------------------------------------------------------------------
@Composable
fun HsnItemTransactionsScreenContent(
    currency: String,
    hsnRow: HsnSacSummaryRow,
    salesWithItems: List<SaleWithItems>,
    onSelectTransaction: (SaleWithItems) -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("") }

    // Filter sales that contain this HSN code
    val matchingSales = remember(salesWithItems, hsnRow.hsnSac, searchQuery) {
        salesWithItems.filter { saleWithItems ->
            val hasHsn = saleWithItems.items.any { item ->
                item.hsnSac.equals(hsnRow.hsnSac, ignoreCase = true) ||
                        (hsnRow.isMissingHsn && item.hsnSac.isBlank())
            }
            if (!hasHsn) return@filter false
            if (searchQuery.isBlank()) true
            else {
                val invNum = saleWithItems.sale.invoiceNumber.ifBlank { "INV-${saleWithItems.sale.id}" }
                invNum.contains(searchQuery, ignoreCase = true) ||
                        saleWithItems.sale.customerName.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        // HSN Title & Description
        Column {
            Text(
                text = "HSN: ${hsnRow.hsnSac}",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = GstDarkSlate
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = hsnRow.description,
                style = MaterialTheme.typography.bodySmall,
                color = GstMutedSlate
            )
        }

        // 2x2 Metric Cards Grid
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GstMetricCard(
                    label = "Taxable Value",
                    value = "$currency ${"%,.2f".format(hsnRow.taxableValue)}",
                    modifier = Modifier.weight(1f)
                )
                GstMetricCard(
                    label = "GST Amount",
                    value = "$currency ${"%,.2f".format(hsnRow.totalGst)}",
                    valueColor = GstDarkSlate,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GstMetricCard(
                    label = "Total Items",
                    value = "${hsnRow.totalQuantity}",
                    modifier = Modifier.weight(1f)
                )
                GstMetricCard(
                    label = "Total Invoices",
                    value = "${hsnRow.invoiceCount}",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Transactions Section
        Text(
            text = "Transactions",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = GstDarkSlate
        )

        GstSearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search invoice or customer..."
        )

        if (matchingSales.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = GstCardBgWhite,
                border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.padding(28.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No recorded transactions for this HSN.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = GstMutedSlate
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                matchingSales.forEach { saleWithItems ->
                    val sale = saleWithItems.sale
                    val invoiceNumber = sale.invoiceNumber.ifBlank { "INV-${sale.id}" }
                    val customerLabel = sale.customerName.ifBlank { "Walk-in Customer" }
                    val dateStr = dateFormat.format(Date(if (sale.invoiceDate > 0) sale.invoiceDate else sale.timestamp))

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GstCardBgWhite,
                        border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectTransaction(saleWithItems) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Left: Invoice & Date
                            Column(modifier = Modifier.weight(1.1f)) {
                                Text(
                                    text = invoiceNumber,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = GstDarkSlate
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = dateStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GstMutedSlate
                                )
                            }

                            // Middle: Customer Badge
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFF1F5F9))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = customerLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = GstDarkSlate,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            // Right: Amount, GST & Chevron
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "$currency ${"%,.2f".format(sale.totalAmount)}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = GstDarkSlate
                                    )
                                    Text(
                                        text = "GST: $currency ${"%,.2f".format(sale.totalTax)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                        color = GstMutedSlate
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = GstMutedSlate,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Screen 13: B2B Customer-wise Report (Reference Image Screen 13)
// -----------------------------------------------------------------------------
@Composable
fun B2bCustomersScreenContent(
    currency: String,
    customerRows: List<B2BCustomerSummaryRow>,
    onSelectCustomer: (B2BCustomerSummaryRow) -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("") }
    val filtered = customerRows.filter {
        it.customerName.contains(searchQuery, ignoreCase = true) ||
                it.customerGstin.contains(searchQuery, ignoreCase = true)
    }

    // Avatar palette to match colorful circle avatars in reference (purple, amber, blue, green)
    val avatarColors = listOf(
        Pair(Color(0xFFEDE9FE), Color(0xFF7C3AED)), // Purple
        Pair(Color(0xFFFEF3C7), Color(0xFFD97706)), // Amber
        Pair(Color(0xFFE0F2FE), Color(0xFF0284C7)), // Blue
        Pair(Color(0xFFDCFCE7), Color(0xFF16A34A)), // Green
        Pair(Color(0xFFFEE2E2), Color(0xFFDC2626))  // Red/coral
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "B2B Customers",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = GstDarkSlate
        )

        GstSearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search customer...",
            trailingFilter = true
        )

        if (filtered.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = GstCardBgWhite,
                border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No B2B invoices recorded in this period.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = GstMutedSlate
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filtered.forEachIndexed { index, row ->
                    val (bgCol, fgCol) = avatarColors[index % avatarColors.size]

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GstCardBgWhite,
                        border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectCustomer(row) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Avatar Icon
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(bgCol),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = fgCol,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            // Customer Info
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.customerName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = GstDarkSlate,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${row.invoiceCount} invoices",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GstMutedSlate
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            // Amounts & Chevron
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "$currency ${"%,.2f".format(row.totalAmount)}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = GstDarkSlate
                                    )
                                    Text(
                                        text = "GST: $currency ${"%,.2f".format(row.totalGst)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                        color = GstMutedSlate
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = GstMutedSlate,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Screen 14: B2C Customer-wise Report / B2C Summary (Reference Image Screen 14)
// -----------------------------------------------------------------------------
@Composable
fun B2cSummaryScreenContent(
    currency: String,
    totalB2cSales: Double,
    totalB2cGst: Double,
    dailyRows: List<B2CDailySummaryRow>
) {
    val totalInvoices = dailyRows.sumOf { it.invoiceCount }
    val avgInvoice = if (totalInvoices > 0) totalB2cSales / totalInvoices else 0.0

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "B2C Summary",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = GstDarkSlate
        )

        // 2x2 Metric Cards Grid
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GstMetricCard(
                    label = "Total B2C Sales",
                    value = "$currency ${"%,.2f".format(totalB2cSales)}",
                    modifier = Modifier.weight(1f)
                )
                GstMetricCard(
                    label = "GST Amount",
                    value = "$currency ${"%,.2f".format(totalB2cGst)}",
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GstMetricCard(
                    label = "Total Invoices",
                    value = "$totalInvoices",
                    modifier = Modifier.weight(1f)
                )
                GstMetricCard(
                    label = "Average Invoice",
                    value = "$currency ${"%,.2f".format(avgInvoice)}",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Daily B2C Sales Section
        Text(
            text = "Daily B2C Sales",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = GstDarkSlate
        )

        if (dailyRows.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = GstCardBgWhite,
                border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.padding(28.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No B2C transactions recorded.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = GstMutedSlate
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                dailyRows.forEach { row ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GstCardBgWhite,
                        border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = row.dateLabel,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = GstDarkSlate
                            )

                            Text(
                                text = "$currency ${"%,.2f".format(row.totalAmount)}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = GstDarkSlate
                            )

                            Text(
                                text = "${row.invoiceCount} invoices",
                                style = MaterialTheme.typography.labelSmall,
                                color = GstMutedSlate
                            )
                        }
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Screen 15: Purchase Details (ITC) (Reference Image Screen 15)
// -----------------------------------------------------------------------------
@Composable
fun PurchaseDetailsItcScreenContent(
    currency: String,
    purchases: List<PurchaseEntity>,
    onSelectSupplier: (String) -> Unit = {},
    onOpenItcEligibility: () -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("") }

    val totalPurchases = purchases.sumOf { it.totalAmount }
    val eligibleItc = purchases.filter { it.itcEligibility != "INELIGIBLE" && it.itcEligibility != "BLOCKED" }
        .sumOf { it.totalTax }

    // Aggregate supplier summary
    val supplierGroups = remember(purchases, searchQuery) {
        purchases.groupBy { it.supplierName.ifBlank { "Unregistered Supplier" } }
            .map { (name, list) ->
                SupplierRow(
                    name = name,
                    invoiceCount = list.size,
                    totalAmount = list.sumOf { it.totalAmount },
                    itcAmount = list.sumOf { it.totalTax }
                )
            }.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }

    val avatarColors = listOf(
        Pair(Color(0xFFE0F2FE), Color(0xFF0284C7)), // Blue
        Pair(Color(0xFFDCFCE7), Color(0xFF16A34A)), // Green
        Pair(Color(0xFFEDE9FE), Color(0xFF7C3AED)), // Purple
        Pair(Color(0xFFFEF3C7), Color(0xFFD97706))  // Amber
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Purchase Details (ITC)",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = GstDarkSlate
        )

        // 2 Metric Cards side by side
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GstMetricCard(
                label = "Total Purchases",
                value = "$currency ${"%,.2f".format(totalPurchases)}",
                modifier = Modifier.weight(1f)
            )
            GstMetricCard(
                label = "Eligible ITC",
                value = "$currency ${"%,.2f".format(eligibleItc)}",
                valueColor = GstDarkSlate,
                modifier = Modifier.weight(1f).clickable { onOpenItcEligibility() }
            )
        }

        GstSearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search supplier...",
            trailingFilter = true
        )

        if (supplierGroups.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = GstCardBgWhite,
                border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No purchase entries recorded.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = GstMutedSlate
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                supplierGroups.forEachIndexed { index, sup ->
                    val (bgCol, fgCol) = avatarColors[index % avatarColors.size]

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GstCardBgWhite,
                        border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectSupplier(sup.name) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(bgCol),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Store,
                                    contentDescription = null,
                                    tint = fgCol,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sup.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = GstDarkSlate,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${sup.invoiceCount} invoices",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GstMutedSlate
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "$currency ${"%,.2f".format(sup.totalAmount)}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = GstDarkSlate
                                    )
                                    Text(
                                        text = "ITC: $currency ${"%,.2f".format(sup.itcAmount)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                        color = GstMutedSlate
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = GstMutedSlate,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class SupplierRow(
    val name: String,
    val invoiceCount: Int,
    val totalAmount: Double,
    val itcAmount: Double
)

// -----------------------------------------------------------------------------
// Screen 16: ITC Eligibility (Reference Image Screen 16)
// -----------------------------------------------------------------------------
@Composable
fun ItcEligibilityScreenContent(
    currency: String,
    inputTaxOnPurchases: Double,
    ineligibleItc: Double,
    blockedItc: Double,
    netEligibleItc: Double
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "ITC Eligibility Breakdown",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = GstDarkSlate
        )

        // Main Breakdown Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = GstCardBgWhite,
            border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                ItcBreakdownRow(
                    label = "Input Tax on Purchases",
                    value = "$currency ${"%,.2f".format(inputTaxOnPurchases)}",
                    valueColor = GstDarkSlate
                )
                HorizontalDivider(color = GstSubtleBorder, modifier = Modifier.padding(vertical = 10.dp))
                ItcBreakdownRow(
                    label = "Ineligible ITC",
                    value = "$currency ${"%,.2f".format(ineligibleItc)}",
                    valueColor = GstDarkSlate
                )
                HorizontalDivider(color = GstSubtleBorder, modifier = Modifier.padding(vertical = 10.dp))
                ItcBreakdownRow(
                    label = "Blocked ITC",
                    value = "$currency ${"%,.2f".format(blockedItc)}",
                    valueColor = GstDarkSlate
                )
                HorizontalDivider(color = GstSubtleBorder, modifier = Modifier.padding(vertical = 10.dp))
                ItcBreakdownRow(
                    label = "Net Eligible ITC",
                    value = "$currency ${"%,.2f".format(netEligibleItc)}",
                    valueColor = GstTrendGreen,
                    isBold = true
                )
            }
        }

        // Bottom Info Notice
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFEFF6FF),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFBFDBFE)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = Color(0xFF2563EB),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "ITC is calculated based on purchase entries and tax applicability. Please verify with your accountant before filing.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                    color = Color(0xFF1E40AF)
                )
            }
        }
    }
}

@Composable
private fun ItcBreakdownRow(
    label: String,
    value: String,
    valueColor: Color = GstDarkSlate,
    isBold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (isBold) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
            else MaterialTheme.typography.bodyMedium,
            color = GstDarkSlate
        )
        Text(
            text = value,
            style = if (isBold) MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            else MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = valueColor
        )
    }
}

// -----------------------------------------------------------------------------
// Screen 17: Tax Liability (GSTR-3B) (Reference Image Screen 17)
// -----------------------------------------------------------------------------
@Composable
fun TaxLiabilitySummaryScreenContent(
    currency: String,
    outputGst: Double,
    eligibleItc: Double,
    estimatedNetGst: Double,
    cgstAmount: Double,
    sgstAmount: Double,
    igstAmount: Double,
    cessAmount: Double
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Tax Liability Summary",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = GstDarkSlate
        )

        // Tax Liability Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = GstCardBgWhite,
            border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Output GST", style = MaterialTheme.typography.bodyMedium, color = GstDarkSlate)
                    Text(
                        "$currency ${"%,.2f".format(outputGst)}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = GstDarkSlate
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Eligible ITC", style = MaterialTheme.typography.bodyMedium, color = GstDarkSlate)
                    Text(
                        "$currency ${"%,.2f".format(eligibleItc)}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = GstDarkSlate
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Highlighted Blue Box for Estimated Net GST
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFEEF2FF),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFC7D2FE)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Estimated Net GST",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF4338CA)
                            )
                            Text(
                                text = "$currency ${"%,.2f".format(estimatedNetGst)}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF4338CA)
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = GstPrimaryIndigo,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Estimated from transactions recorded in the POS. This is not your final liability on the GST portal.",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                                color = GstPrimaryIndigo
                            )
                        }
                    }
                }
            }
        }

        // Breakdown by Tax Type Section
        Text(
            text = "Breakdown by Tax Type",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = GstDarkSlate
        )

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = GstCardBgWhite,
            border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                TaxTypeRow(
                    label = "CGST",
                    icon = Icons.Default.AccountBalance,
                    iconBg = Color(0xFFFEE2E2),
                    iconTint = Color(0xFFDC2626),
                    amount = "$currency ${"%,.2f".format(cgstAmount)}"
                )
                HorizontalDivider(color = GstSubtleBorder, modifier = Modifier.padding(vertical = 10.dp))
                TaxTypeRow(
                    label = "SGST",
                    icon = Icons.Default.Receipt,
                    iconBg = Color(0xFFE0F2FE),
                    iconTint = Color(0xFF0284C7),
                    amount = "$currency ${"%,.2f".format(sgstAmount)}"
                )
                HorizontalDivider(color = GstSubtleBorder, modifier = Modifier.padding(vertical = 10.dp))
                TaxTypeRow(
                    label = "IGST",
                    icon = Icons.Default.SwapHoriz,
                    iconBg = Color(0xFFEDE9FE),
                    iconTint = Color(0xFF7C3AED),
                    amount = "$currency ${"%,.2f".format(igstAmount)}"
                )
                HorizontalDivider(color = GstSubtleBorder, modifier = Modifier.padding(vertical = 10.dp))
                TaxTypeRow(
                    label = "Cess",
                    icon = Icons.Default.PriceChange,
                    iconBg = Color(0xFFFEF3C7),
                    iconTint = Color(0xFFD97706),
                    amount = "$currency ${"%,.2f".format(cessAmount)}"
                )
            }
        }
    }
}

@Composable
private fun TaxTypeRow(
    label: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    amount: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = GstDarkSlate
            )
        }

        Text(
            text = amount,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = GstDarkSlate
        )
    }
}

// -----------------------------------------------------------------------------
// Screen 18: Filing Readiness (Reference Image Screen 18)
// -----------------------------------------------------------------------------
@Composable
fun FilingReadinessScreenContent(
    readinessScore: Int = 92,
    missingHsnCount: Int = 0,
    onDrillDownMissingHsn: () -> Unit = {}
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "GST Preparation Readiness",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = GstDarkSlate
        )

        // Circular Gauge Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = GstCardBgWhite,
            border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.size(110.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        progress = { readinessScore / 100f },
                        strokeWidth = 10.dp,
                        color = GstTrendGreen,
                        trackColor = Color(0xFFDCFCE7),
                        modifier = Modifier.fillMaxSize()
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$readinessScore%",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = GstDarkSlate
                        )
                        Text(
                            text = "Preparation Checks Passed",
                            style = MaterialTheme.typography.labelSmall,
                            color = GstMutedSlate
                        )
                    }
                }
            }
        }

        // Checklist Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = GstCardBgWhite,
            border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                ReadinessCheckRow(title = "Sales data available", isPassed = true)
                HorizontalDivider(color = GstSubtleBorder, modifier = Modifier.padding(vertical = 10.dp))
                ReadinessCheckRow(title = "Purchase data available", isPassed = true)
                HorizontalDivider(color = GstSubtleBorder, modifier = Modifier.padding(vertical = 10.dp))
                ReadinessCheckRow(title = "HSN/SAC mapped for all items", isPassed = missingHsnCount == 0)
                HorizontalDivider(color = GstSubtleBorder, modifier = Modifier.padding(vertical = 10.dp))
                ReadinessCheckRow(title = "GST rates applied correctly", isPassed = true)
                HorizontalDivider(color = GstSubtleBorder, modifier = Modifier.padding(vertical = 10.dp))
                ReadinessCheckRow(title = "No negative tax values", isPassed = true)

                if (missingHsnCount > 0) {
                    HorizontalDivider(color = GstSubtleBorder, modifier = Modifier.padding(vertical = 10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDrillDownMissingHsn() },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(GstAmberWarn.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("!", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = GstAmberWarn)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "$missingHsnCount items missing HSN/SAC",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = GstDarkSlate
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = GstMutedSlate,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadinessCheckRow(title: String, isPassed: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (isPassed) Color(0xFFDCFCE7) else GstAmberWarn.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPassed) Icons.Default.Check else Icons.Default.Warning,
                contentDescription = null,
                tint = if (isPassed) GstTrendGreen else GstAmberWarn,
                modifier = Modifier.size(14.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = GstDarkSlate
        )
    }
}

// -----------------------------------------------------------------------------
// Screen 19: Compliance & Data Health (Reference Image Screen 19)
// -----------------------------------------------------------------------------
@Composable
fun ComplianceHealthScreenContent(
    missingHsnCount: Int = 2,
    hsnMappedPercentage: Int = 98
) {
    val checks = listOf(
        ComplianceCardModel("Valid GST rates", "All items use valid GST rates", isPassed = true),
        ComplianceCardModel("HSN/SAC mapping", "$hsnMappedPercentage% items mapped", isPassed = true),
        ComplianceCardModel(
            "Missing HSN/SAC",
            if (missingHsnCount > 0) "$missingHsnCount items need HSN/SAC" else "All items mapped",
            isPassed = missingHsnCount == 0
        ),
        ComplianceCardModel("No negative stock", "Inventory is consistent", isPassed = true),
        ComplianceCardModel("No duplicate invoices", "All invoice numbers are unique", isPassed = true),
        ComplianceCardModel("Ready for filing", "Your data looks good!", isPassed = true)
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Compliance & Data Health",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = GstDarkSlate
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            checks.forEach { item ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = GstCardBgWhite,
                    border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(if (item.isPassed) Color(0xFFDCFCE7) else GstAmberWarn.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (item.isPassed) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (item.isPassed) GstTrendGreen else GstAmberWarn,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = GstDarkSlate
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = GstMutedSlate
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class ComplianceCardModel(
    val title: String,
    val subtitle: String,
    val isPassed: Boolean
)

// -----------------------------------------------------------------------------
// Screen 20: Export Report (Reference Image Screen 20)
// -----------------------------------------------------------------------------
@Composable
fun ExportReportScreenContent(
    dateRangeLabel: String,
    onExportRequested: (reportType: String, format: String) -> Unit
) {
    var selectedReportType by remember { mutableStateOf("GSTR-1 (Outward Supplies)") }
    var selectedFormat by remember { mutableStateOf("Excel (.xlsx)") }
    var showReportMenu by remember { mutableStateOf(false) }
    var showFormatMenu by remember { mutableStateOf(false) }

    val reportOptions = listOf(
        "GSTR-1 (Outward Supplies)",
        "GST Summary Report",
        "GSTR-3B Preparation Report",
        "Compliance & Data Health Report",
        "HSN / SAC Tax Report"
    )

    val formatOptions = listOf(
        "Excel (.xlsx)",
        "PDF Document (.pdf)",
        "CSV File (.csv)",
        "Technical JSON (.json)"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = GstCardBgWhite,
            border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Icon
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFEFF6FF)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.FileDownload,
                        contentDescription = null,
                        tint = GstPrimaryIndigo,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Export GST Report",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = GstDarkSlate
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Generate and export your GST reports for filing or sharing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = GstMutedSlate,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Field 1: Report Type
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Report Type",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = GstDarkSlate
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = GstCardBgWhite,
                            border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clickable { showReportMenu = true }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedReportType,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = GstDarkSlate
                                )
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = GstMutedSlate)
                            }
                        }

                        DropdownMenu(
                            expanded = showReportMenu,
                            onDismissRequest = { showReportMenu = false }
                        ) {
                            reportOptions.forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text(opt) },
                                    onClick = {
                                        selectedReportType = opt
                                        showReportMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Field 2: Date Range
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Date Range",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = GstDarkSlate
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF1F5F9),
                        border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = dateRangeLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = GstDarkSlate
                            )
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = GstMutedSlate)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Field 3: File Format
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "File Format",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = GstDarkSlate
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = GstCardBgWhite,
                            border = androidx.compose.foundation.BorderStroke(1.dp, GstSubtleBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clickable { showFormatMenu = true }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedFormat,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = GstDarkSlate
                                )
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = GstMutedSlate)
                            }
                        }

                        DropdownMenu(
                            expanded = showFormatMenu,
                            onDismissRequest = { showFormatMenu = false }
                        ) {
                            formatOptions.forEach { fmt ->
                                DropdownMenuItem(
                                    text = { Text(fmt) },
                                    onClick = {
                                        selectedFormat = fmt
                                        showFormatMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Primary Export Button
                Button(
                    onClick = { onExportRequested(selectedReportType, selectedFormat) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GstPrimaryIndigo),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("export_report_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.FileDownload,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Export Report",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}
