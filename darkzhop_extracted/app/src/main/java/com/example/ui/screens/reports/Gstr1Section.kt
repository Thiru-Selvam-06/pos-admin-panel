package com.example.ui.screens.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PriceChange
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.B2BCustomerSummaryRow
import com.example.data.model.B2CDailySummaryRow
import com.example.data.model.ComplianceCheckItem
import com.example.data.model.ComplianceSeverity
import com.example.data.model.CreditDebitNoteEntity
import com.example.data.model.GstClassification
import com.example.data.model.GstReportStatus
import com.example.data.model.Gstr1Data
import com.example.data.model.Gstr1DocumentSeriesSummary
import com.example.data.model.Gstr1HsnSacRow
import com.example.data.model.SaleItemEntity
import com.example.data.model.SaleWithItems
import com.example.data.model.TaxRateSummaryRow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PrimaryIndigo = Color(0xFF4F46E5)
private val DarkSlate = Color(0xFF0F172A)
private val MutedSlate = Color(0xFF64748B)
private val CardBgWhite = Color(0xFFFFFFFF)
private val SubtleBorder = Color(0xFFE2E8F0)
private val CanvasBg = Color(0xFFF8FAFC)
private val TrendGreen = Color(0xFF16A34A)
private val AmberWarn = Color(0xFFD97706)
private val RedErr = Color(0xFFDC2626)

/**
 * GSTR-1 Outward Supplies Preparation Section.
 * Prepared from finalized POS sales and immutable tax snapshots.
 *
 * Fully adheres to the established POS design system (Indigo/Purple, rounded cards, M3).
 */
@Composable
fun Gstr1PreparationSection(
    data: Gstr1Data,
    currency: String,
    salesWithItems: List<SaleWithItems>,
    onOpenExport: () -> Unit
) {
    var showB2bSheet by remember { mutableStateOf(false) }
    var showB2cSheet by remember { mutableStateOf(false) }
    var showNilExemptSheet by remember { mutableStateOf(false) }
    var showHsnSacSheet by remember { mutableStateOf(false) }
    var showCreditDebitNotesSheet by remember { mutableStateOf(false) }
    var showDocumentsSheet by remember { mutableStateOf(false) }
    var showTaxRateSheet by remember { mutableStateOf(false) }
    var showComplianceSheet by remember { mutableStateOf(false) }
    var selectedInvoiceForDetail by remember { mutableStateOf<SaleWithItems?>(null) }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        // 1. Preparation Header with "Prepared from POS records"
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CardBgWhite,
            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = "GSTR-1 Preparation",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = DarkSlate
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(PrimaryIndigo.copy(alpha = 0.1f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Prepared from POS records",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = PrimaryIndigo,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = data.periodLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSlate,
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    // Compliance Status Pill: Guaranteed horizontal layout
                    val (statusBg, statusFg, statusIcon) = when (data.status) {
                        GstReportStatus.READY -> Triple(TrendGreen.copy(alpha = 0.12f), TrendGreen, Icons.Default.CheckCircle)
                        GstReportStatus.NEEDS_ATTENTION -> Triple(AmberWarn.copy(alpha = 0.12f), AmberWarn, Icons.Default.Warning)
                        GstReportStatus.ERROR -> Triple(RedErr.copy(alpha = 0.12f), RedErr, Icons.Default.Error)
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(statusBg)
                            .border(1.dp, statusFg.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                            .clickable { showComplianceSheet = true }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("gstr1_status_badge"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(statusIcon, contentDescription = null, tint = statusFg, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = data.status.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = statusFg,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = data.statusSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate
                )
            }
        }

        // 2. GSTR-1 KPIs (2 x 2 Compact Grid)
        Column(
            modifier = Modifier.fillMaxWidth().testTag("gstr1_overview_card"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Gstr1CompactKpi(
                    title = "Outward Supplies",
                    value = "$currency ${"%,.0f".format(data.totalOutwardSupplies)}",
                    subtitle = "Gross value",
                    modifier = Modifier.weight(1f)
                )
                Gstr1CompactKpi(
                    title = "Taxable Value",
                    value = "$currency ${"%,.0f".format(data.taxableValue)}",
                    subtitle = "Tax base",
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Gstr1CompactKpi(
                    title = "Output GST",
                    value = "$currency ${"%,.0f".format(data.totalOutputGst)}",
                    subtitle = "CGST, SGST, IGST",
                    valueColor = if (data.totalOutputGst > 0) TrendGreen else DarkSlate,
                    modifier = Modifier.weight(1f).clickable { showTaxRateSheet = true }
                )
                Gstr1CompactKpi(
                    title = "Invoices",
                    value = "${data.totalInvoices}",
                    subtitle = "${data.b2bInvoiceCount} B2B · ${data.b2cInvoiceCount} B2C",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. Outward Supplies (GSTR-1 Sections)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CardBgWhite,
            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "GSTR-1 Sections",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DarkSlate
                )
                Spacer(modifier = Modifier.height(10.dp))

                // Table 4A: B2B Registered
                Gstr1SectionRow(
                    tag = "gstr1_b2b_row",
                    icon = Icons.Default.Store,
                    title = "B2B Registered",
                    subtitle = "${data.b2bInvoiceCount} invoices",
                    amount = data.b2bTotalAmount,
                    currency = currency,
                    onClick = { showB2bSheet = true }
                )

                // Table 5: B2C Large
                Gstr1SectionRow(
                    tag = "gstr1_b2c_large_row",
                    icon = Icons.Default.ReceiptLong,
                    title = "B2C Large",
                    subtitle = "${data.b2cLargeInvoiceCount} invoices",
                    amount = data.b2cLargeTotalAmount,
                    currency = currency,
                    onClick = { showB2cSheet = true }
                )

                // Table 7: B2C Others
                Gstr1SectionRow(
                    tag = "gstr1_b2c_row",
                    icon = Icons.Default.ReceiptLong,
                    title = "B2C Others",
                    subtitle = "${data.b2cOthersInvoiceCount} invoices",
                    amount = data.b2cOthersTotalAmount,
                    currency = currency,
                    onClick = { showB2cSheet = true }
                )

                // Table 8: Nil / Exempt / Non-GST Supplies
                Gstr1SectionRow(
                    tag = "gstr1_nil_exempt_row",
                    icon = Icons.Default.PriceChange,
                    title = "Nil / Exempt / Non-GST",
                    subtitle = "0% Taxable (${data.zeroPercentTaxableCount}) · Nil (${data.nilRatedCount})",
                    amount = data.totalNilExemptNonGstAmount,
                    currency = currency,
                    onClick = { showNilExemptSheet = true }
                )

                // Table 12: HSN/SAC Summary
                Gstr1SectionRow(
                    tag = "gstr1_hsn_row",
                    icon = Icons.Default.Layers,
                    title = "HSN/SAC",
                    subtitle = "${data.allHsnSacRows.size} codes",
                    amount = null,
                    currency = currency,
                    warningBadge = data.missingHsnCount > 0,
                    onClick = { showHsnSacSheet = true }
                )

                // Table 9B: Credit / Debit Notes
                Gstr1SectionRow(
                    tag = "gstr1_credit_debit_row",
                    icon = Icons.Default.SwapHoriz,
                    title = "Credit / Debit Notes",
                    subtitle = "${data.creditNotesCount} credit · ${data.debitNotesCount} debit",
                    amount = null,
                    currency = currency,
                    onClick = { showCreditDebitNotesSheet = true }
                )

                // Table 13: Documents Issued
                Gstr1SectionRow(
                    tag = "gstr1_documents_row",
                    icon = Icons.Default.Description,
                    title = "Documents Issued",
                    subtitle = "${data.finalizedInvoicesCount} finalized · ${data.cancelledInvoicesCount} cancelled",
                    amount = null,
                    currency = currency,
                    onClick = { showDocumentsSheet = true }
                )
            }
        }

        // 4. Rate-wise Tax Breakdown Card (Compact Row)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CardBgWhite,
            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showTaxRateSheet = true }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(PrimaryIndigo.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PriceChange,
                            contentDescription = null,
                            tint = PrimaryIndigo,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Tax Rate Breakdown",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = DarkSlate
                        )
                        Text(
                            text = "${data.taxRateBreakdown.size} rates compiled from items",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSlate
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "View Rate Breakdown",
                    tint = MutedSlate,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // 5. GSTR-1 Data Health Compact Row
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CardBgWhite,
            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showComplianceSheet = true }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(PrimaryIndigo.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Assignment,
                            contentDescription = null,
                            tint = PrimaryIndigo,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "GSTR-1 Data Health",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = DarkSlate
                        )
                        Text(
                            text = "${data.complianceItems.count { it.severity == ComplianceSeverity.SUCCESS }} of ${data.complianceItems.size} checks passed",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSlate
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MutedSlate,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // 6. Action Button: Export GSTR-1 Report (Clean, compact height)
        Button(
            onClick = onOpenExport,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .testTag("export_gstr1_btn"),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo)
        ) {
            Text(
                text = "Export GSTR-1 Preparation Report",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    // Modal Drill-down Sheets
    if (showB2bSheet) {
        Gstr1B2bSheet(
            currency = currency,
            customers = data.b2bCustomers,
            salesWithItems = salesWithItems,
            onSelectInvoice = { selectedInvoiceForDetail = it },
            onDismiss = { showB2bSheet = false }
        )
    }

    if (showB2cSheet) {
        Gstr1B2cSheet(
            currency = currency,
            data = data,
            salesWithItems = salesWithItems,
            onSelectInvoice = { selectedInvoiceForDetail = it },
            onDismiss = { showB2cSheet = false }
        )
    }

    if (showNilExemptSheet) {
        Gstr1NilExemptSheet(
            currency = currency,
            data = data,
            salesWithItems = salesWithItems,
            onDismiss = { showNilExemptSheet = false }
        )
    }

    if (showHsnSacSheet) {
        Gstr1HsnSacSheet(
            currency = currency,
            allRows = data.allHsnSacRows,
            b2bRows = data.b2bHsnSacRows,
            b2cRows = data.b2cHsnSacRows,
            salesWithItems = salesWithItems,
            onSelectInvoice = { selectedInvoiceForDetail = it },
            onDismiss = { showHsnSacSheet = false }
        )
    }

    if (showCreditDebitNotesSheet) {
        Gstr1CreditDebitNotesSheet(
            currency = currency,
            creditNotes = data.creditNotes,
            debitNotes = data.debitNotes,
            onDismiss = { showCreditDebitNotesSheet = false }
        )
    }

    if (showDocumentsSheet) {
        Gstr1DocumentsSheet(
            data = data,
            onDismiss = { showDocumentsSheet = false }
        )
    }

    if (showTaxRateSheet) {
        Gstr1TaxRateSheet(
            currency = currency,
            rates = data.taxRateBreakdown,
            salesWithItems = salesWithItems,
            onSelectInvoice = { selectedInvoiceForDetail = it },
            onDismiss = { showTaxRateSheet = false }
        )
    }

    if (showComplianceSheet) {
        Gstr1ComplianceSheet(
            items = data.complianceItems,
            onDismiss = { showComplianceSheet = false }
        )
    }

    // Invoice Tax Snapshot Dialog
    selectedInvoiceForDetail?.let { saleWithItems ->
        InvoiceTaxBreakdownDialog(
            currency = currency,
            saleWithItems = saleWithItems,
            onDismiss = { selectedInvoiceForDetail = null }
        )
    }
}

@Composable
private fun Gstr1CompactKpi(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    valueColor: Color = DarkSlate
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CardBgWhite,
        border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MutedSlate,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = MutedSlate,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun Gstr1SectionRow(
    tag: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    amount: Double?,
    currency: String,
    warningBadge: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(CanvasBg)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (warningBadge) AmberWarn.copy(alpha = 0.12f) else PrimaryIndigo.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (warningBadge) AmberWarn else PrimaryIndigo,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = DarkSlate
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (warningBadge) AmberWarn else MutedSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (amount != null) {
                Text(
                    text = "$currency ${"%,.2f".format(amount)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = DarkSlate
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MutedSlate, modifier = Modifier.size(18.dp))
        }
    }
}

/**
 * Drill-down Sheet 1: B2B Registered Outward Supplies
 * Customer-wise list -> Tap customer -> Invoices list -> Tap invoice -> Detailed Tax Breakdown.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Gstr1B2bSheet(
    currency: String,
    customers: List<B2BCustomerSummaryRow>,
    salesWithItems: List<SaleWithItems>,
    onSelectInvoice: (SaleWithItems) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var selectedCustomer by remember { mutableStateOf<B2BCustomerSummaryRow?>(null) }
    val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    val filteredCustomers = customers.filter {
        it.customerName.contains(searchQuery, ignoreCase = true) ||
                it.customerGstin.contains(searchQuery, ignoreCase = true)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CanvasBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .padding(horizontal = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedCustomer != null) {
                        IconButton(onClick = { selectedCustomer = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                    Column {
                        Text(
                            text = if (selectedCustomer != null) selectedCustomer!!.customerName else "B2B Registered Supplies",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = DarkSlate
                        )
                        Text(
                            text = if (selectedCustomer != null)
                                "GSTIN: ${selectedCustomer!!.customerGstin} · ${selectedCustomer!!.invoiceCount} invoices"
                            else
                                "${customers.size} registered business recipients",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (selectedCustomer == null) {
                // Customer-wise list
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search recipient customer or GSTIN...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MutedSlate) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (filteredCustomers.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("No B2B registered customers found for this period.", color = MutedSlate)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                        items(filteredCustomers) { cust ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = CardBgWhite,
                                border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                                modifier = Modifier.fillMaxWidth().clickable { selectedCustomer = cust }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(PrimaryIndigo.copy(alpha = 0.1f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = cust.customerName.take(1).uppercase(),
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = PrimaryIndigo
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(cust.customerName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = DarkSlate)
                                            Text("GSTIN: ${cust.customerGstin}", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                            Text("${cust.invoiceCount} invoices", style = MaterialTheme.typography.labelSmall, color = PrimaryIndigo)
                                        }
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("$currency ${"%,.2f".format(cust.totalAmount)}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                        Text("GST: $currency ${"%,.2f".format(cust.totalGst)}", style = MaterialTheme.typography.labelSmall, color = TrendGreen)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Invoices belonging to the selected customer
                val customerInvoices = remember(selectedCustomer, salesWithItems) {
                    salesWithItems.filter {
                        it.sale.customerName == selectedCustomer!!.customerName ||
                                (it.sale.customerGstin.isNotBlank() && it.sale.customerGstin == selectedCustomer!!.customerGstin)
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                    items(customerInvoices) { item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CardBgWhite,
                            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier.fillMaxWidth().clickable { onSelectInvoice(item) }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = item.sale.receiptNumber,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = DarkSlate
                                    )
                                    Text(
                                        text = dateFormat.format(Date(item.sale.timestamp)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedSlate
                                    )
                                    Text(
                                        text = "PoS: ${item.sale.placeOfSupplyStateCode.ifBlank { "State" }} · ${item.sale.supplyType}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PrimaryIndigo
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "Total: $currency ${"%,.2f".format(item.sale.totalAmount)}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = DarkSlate
                                    )
                                    Text(
                                        text = "Taxable: $currency ${"%,.2f".format(item.sale.taxableAmount)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedSlate
                                    )
                                    Text(
                                        text = "GST: $currency ${"%,.2f".format(item.sale.totalTax)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = TrendGreen
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Drill-down Sheet 2: B2C Outward Supplies
 * Summary metrics -> Daily B2C list -> Underlying transactions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Gstr1B2cSheet(
    currency: String,
    data: Gstr1Data,
    salesWithItems: List<SaleWithItems>,
    onSelectInvoice: (SaleWithItems) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedDateLabel by remember { mutableStateOf<String?>(null) }
    val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CanvasBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedDateLabel != null) {
                        IconButton(onClick = { selectedDateLabel = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                    Column {
                        Text(
                            text = if (selectedDateLabel != null) "B2C Sales: $selectedDateLabel" else "B2C Outward Supplies",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = DarkSlate
                        )
                        Text(
                            text = "Unregistered retail supplies",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (selectedDateLabel == null) {
                // Summary Metrics Box with Versioned Statutory Rule Banner
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CardBgWhite,
                    border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Total B2C Sales", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                Text("$currency ${"%,.2f".format(data.b2cTotalAmount)}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("GST Amount", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                Text("$currency ${"%,.2f".format(data.b2cTotalGst)}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TrendGreen)
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Invoice Count", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                Text("${data.b2cInvoiceCount}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = DarkSlate)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Average Invoice", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                Text("$currency ${"%,.2f".format(data.b2cAverageInvoice)}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = DarkSlate)
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        // Statutory Rule Banner based on return period
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(CanvasBg)
                                .border(1.dp, SubtleBorder, RoundedCornerShape(8.dp))
                                .padding(8.dp)
                        ) {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Info,
                                        contentDescription = null,
                                        tint = PrimaryIndigo,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Return Period Rule: ${data.b2cReportingRule.version}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = DarkSlate
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = data.b2cReportingRule.description,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = MutedSlate
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Sub-tabs: [ Table 5: B2C Large ] [ Table 7: B2C Others ] [ Daily Timeline ]
                var b2cSubTab by remember { mutableStateOf(0) } // 0 = Table 7, 1 = Table 5, 2 = Daily
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(CanvasBg)
                        .border(1.dp, SubtleBorder, RoundedCornerShape(8.dp))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tabs = listOf(
                        "Table 7: Others (${data.b2cOthersInvoiceCount})",
                        "Table 5: Large (${data.b2cLargeInvoiceCount})",
                        "Daily Timeline"
                    )
                    tabs.forEachIndexed { index, label ->
                        val isSel = b2cSubTab == index
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSel) CardBgWhite else Color.Transparent)
                                .clickable { b2cSubTab = index }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 10.sp
                                ),
                                color = if (isSel) PrimaryIndigo else MutedSlate,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                when (b2cSubTab) {
                    0 -> {
                        // Table 7: B2C Others
                        if (data.b2cOthersList.isEmpty()) {
                            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text("No B2C Others transactions in this period", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                                items(data.b2cOthersList) { row ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = CardBgWhite,
                                        border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Text(
                                                    text = "Place of Supply: ${row.placeOfSupply}",
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = DarkSlate
                                                )
                                                Text(
                                                    text = "${row.supplyType} · ${row.invoiceCount} invoices",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = PrimaryIndigo
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "$currency ${"%,.2f".format(row.totalAmount)}",
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = DarkSlate
                                                )
                                                Text(
                                                    text = "GST: $currency ${"%,.2f".format(row.totalGst)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TrendGreen
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        // Table 5: B2C Large
                        if (data.b2cLargeInvoices.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = CardBgWhite,
                                border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = TrendGreen, modifier = Modifier.size(32.dp))
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("No Inter-state Invoices > $currency ${"%,.0f".format(data.b2cReportingRule.interStateLargeThreshold)}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = DarkSlate)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("All inter-state & intra-state unregistered supplies fall under Table 7 (B2C Others).", style = MaterialTheme.typography.labelSmall, color = MutedSlate, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                }
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                                items(data.b2cLargeInvoices) { inv ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = CardBgWhite,
                                        border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            val fullSale = salesWithItems.find { it.sale.id == inv.saleId }
                                            if (fullSale != null) onSelectInvoice(fullSale)
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Text(inv.invoiceNumber, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                                Text("POS: ${inv.placeOfSupply} · Inter-state", style = MaterialTheme.typography.labelSmall, color = PrimaryIndigo)
                                                Text("Threshold: > $currency ${"%,.0f".format(inv.applicableThreshold)}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MutedSlate)
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text("$currency ${"%,.2f".format(inv.totalAmount)}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                                Text("IGST: $currency ${"%,.2f".format(inv.igstAmount)}", style = MaterialTheme.typography.labelSmall, color = TrendGreen)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    2 -> {
                        // Daily Timeline
                        Text("DAILY B2C SALES", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MutedSlate)
                        Spacer(modifier = Modifier.height(8.dp))

                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                            items(data.b2cDailyList) { dayRow ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = CardBgWhite,
                                    border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                                    modifier = Modifier.fillMaxWidth().clickable { selectedDateLabel = dayRow.dateLabel }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(dayRow.dateLabel, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                            Text("${dayRow.invoiceCount} invoices", style = MaterialTheme.typography.labelSmall, color = PrimaryIndigo)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("$currency ${"%,.2f".format(dayRow.totalAmount)}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                            Text("GST: $currency ${"%,.2f".format(dayRow.totalGst)}", style = MaterialTheme.typography.labelSmall, color = TrendGreen)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Invoices for that day
                val dayInvoices = remember(selectedDateLabel, salesWithItems) {
                    salesWithItems.filter {
                        it.sale.invoiceClassification == "B2C" &&
                                dateFormat.format(Date(it.sale.timestamp)) == selectedDateLabel
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                    items(dayInvoices) { item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CardBgWhite,
                            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier.fillMaxWidth().clickable { onSelectInvoice(item) }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(item.sale.receiptNumber, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                    Text("${item.items.size} items · ${item.sale.paymentMethod}", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("$currency ${"%,.2f".format(item.sale.totalAmount)}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                    Text("Tax: $currency ${"%,.2f".format(item.sale.totalTax)}", style = MaterialTheme.typography.labelSmall, color = TrendGreen)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Drill-down Sheet 3: Nil-Rated, Exempt & Non-GST Supplies
 * Explicitly separates 0% Taxable, Nil-Rated, Exempt, and Non-GST categories.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Gstr1NilExemptSheet(
    currency: String,
    data: Gstr1Data,
    salesWithItems: List<SaleWithItems>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedCategory by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CanvasBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedCategory != null) {
                        IconButton(onClick = { selectedCategory = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                    Column {
                        Text(
                            text = if (selectedCategory != null) selectedCategory!! else "Nil / Exempt / Non-GST",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = DarkSlate
                        )
                        Text(
                            text = "Distinct statutory classifications",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (selectedCategory == null) {
                // 4 distinct category cards
                val categories = listOf(
                    Triple("0% Taxable Supplies", data.zeroPercentTaxableAmount, "${data.zeroPercentTaxableCount} items taxed at zero statutory rate"),
                    Triple("Nil-Rated Supplies", data.nilRatedAmount, "${data.nilRatedCount} items notified as nil-rated supplies"),
                    Triple("Exempt Supplies", data.exemptAmount, "${data.exemptCount} items exempted under statutory notification"),
                    Triple("Non-GST Supplies", data.nonGstAmount, "${data.nonGstCount} items outside GST purview")
                )

                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                    items(categories) { (title, amount, desc) ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CardBgWhite,
                            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier.fillMaxWidth().clickable { selectedCategory = title }
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                    Text(desc, style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("$currency ${"%,.2f".format(amount)}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                    Text("View items", style = MaterialTheme.typography.labelSmall, color = PrimaryIndigo)
                                }
                            }
                        }
                    }
                }
            } else {
                // Filter items under the selected category
                val targetClassification = when (selectedCategory) {
                    "0% Taxable Supplies" -> GstClassification.TAXABLE.name
                    "Nil-Rated Supplies" -> GstClassification.NIL_RATED.name
                    "Exempt Supplies" -> GstClassification.EXEMPT.name
                    else -> GstClassification.NON_GST.name
                }

                val matchingItems = remember(targetClassification, salesWithItems) {
                    salesWithItems.flatMap { it.items }
                        .filter {
                            if (targetClassification == GstClassification.TAXABLE.name) {
                                it.gstClassification == targetClassification && it.taxRate == 0.0
                            } else {
                                it.gstClassification == targetClassification
                            }
                        }
                }

                if (matchingItems.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("No items found under $selectedCategory.", color = MutedSlate)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                        items(matchingItems) { item ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = CardBgWhite,
                                border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(item.productName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = DarkSlate)
                                        Text("HSN/SAC: ${item.hsnSac.ifBlank { "Missing" }} · Qty: ${item.quantity} ${item.uqc}", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("$currency ${"%,.2f".format(item.lineTotal)}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                        Text(item.gstClassification, style = MaterialTheme.typography.labelSmall, color = PrimaryIndigo)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Drill-down Sheet 4: HSN/SAC Summary of Outward Supplies
 * Supports ALL, B2B, and B2C views as required by current GST Portal reporting.
 * Missing HSN flagged as "Missing HSN/SAC" (never silent "N/A").
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Gstr1HsnSacSheet(
    currency: String,
    allRows: List<Gstr1HsnSacRow>,
    b2bRows: List<Gstr1HsnSacRow>,
    b2cRows: List<Gstr1HsnSacRow>,
    salesWithItems: List<SaleWithItems>,
    onSelectInvoice: (SaleWithItems) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableStateOf("ALL") } // "ALL", "B2B", "B2C"
    var searchQuery by remember { mutableStateOf("") }
    var selectedHsnRow by remember { mutableStateOf<Gstr1HsnSacRow?>(null) }

    val activeList = when (selectedTab) {
        "B2B" -> b2bRows
        "B2C" -> b2cRows
        else -> allRows
    }

    val filteredList = activeList.filter {
        it.hsnSac.contains(searchQuery, ignoreCase = true) ||
                it.description.contains(searchQuery, ignoreCase = true)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CanvasBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .padding(horizontal = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedHsnRow != null) {
                        IconButton(onClick = { selectedHsnRow = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                    Column {
                        Text(
                            text = if (selectedHsnRow != null) "HSN/SAC: ${selectedHsnRow!!.hsnSac}" else "HSN/SAC Summary",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = DarkSlate
                        )
                        Text(
                            text = if (selectedHsnRow != null) selectedHsnRow!!.description else "Table 12 outward supply mapping",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (selectedHsnRow == null) {
                // Segmented Tabs: [ All Supplies ] [ B2B Registered ] [ B2C Retail ]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(CanvasBg)
                        .border(1.dp, SubtleBorder, RoundedCornerShape(10.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("ALL" to "All Supplies", "B2B" to "B2B Registered", "B2C" to "B2C Retail").forEach { (key, label) ->
                        val isSelected = selectedTab == key
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) CardBgWhite else Color.Transparent)
                                .border(1.dp, if (isSelected) SubtleBorder else Color.Transparent, RoundedCornerShape(8.dp))
                                .clickable { selectedTab = key }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium),
                                color = if (isSelected) PrimaryIndigo else MutedSlate
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search HSN/SAC code or description...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MutedSlate) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (filteredList.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("No HSN/SAC entries found for $selectedTab view.", color = MutedSlate)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                        items(filteredList) { row ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = CardBgWhite,
                                border = androidx.compose.foundation.BorderStroke(1.dp, if (row.isMissingHsn) AmberWarn.copy(alpha = 0.5f) else SubtleBorder),
                                modifier = Modifier.fillMaxWidth().clickable { selectedHsnRow = row }
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (row.isMissingHsn) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(AmberWarn.copy(alpha = 0.12f))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text("Missing HSN/SAC", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = AmberWarn)
                                                }
                                            } else {
                                                Text(row.hsnSac, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Rate: ${"%,.0f".format(row.gstRate)}%", style = MaterialTheme.typography.labelSmall, color = PrimaryIndigo)
                                        }
                                        Text("$currency ${"%,.2f".format(row.taxableValue)}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(row.description, style = MaterialTheme.typography.bodySmall, color = MutedSlate)

                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Qty: ${row.totalQuantity} ${row.uqc}", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                        Text(
                                            "Tax: $currency ${"%,.2f".format(row.totalTax)} (CGST ${"%,.0f".format(row.cgstAmount)} + SGST ${"%,.0f".format(row.sgstAmount)} + IGST ${"%,.0f".format(row.igstAmount)})",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = TrendGreen
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Contributing items / invoices for the selected HSN/SAC code
                val contributingSales = remember(selectedHsnRow, salesWithItems) {
                    salesWithItems.filter { saleWithItems ->
                        saleWithItems.items.any { item ->
                            if (selectedHsnRow!!.isMissingHsn) item.hsnSac.trim().isBlank()
                            else item.hsnSac.trim() == selectedHsnRow!!.hsnSac.trim()
                        }
                    }
                }

                Text(
                    text = "${contributingSales.size} transactions contributing to HSN/SAC ${selectedHsnRow!!.hsnSac}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MutedSlate
                )
                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                    items(contributingSales) { item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CardBgWhite,
                            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier.fillMaxWidth().clickable { onSelectInvoice(item) }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(item.sale.receiptNumber, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                    Text("Customer: ${item.sale.customerName.ifBlank { "Walk-in Customer" }}", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("$currency ${"%,.2f".format(item.sale.totalAmount)}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                    Text("View Invoice Snapshot", style = MaterialTheme.typography.labelSmall, color = PrimaryIndigo)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Drill-down Sheet 5: Credit / Debit Notes Outward Adjustments
 * Tabs for Credit Notes and Debit Notes. Retains original invoice ref, customer, GSTIN, reason, adjustments.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Gstr1CreditDebitNotesSheet(
    currency: String,
    creditNotes: List<CreditDebitNoteEntity>,
    debitNotes: List<CreditDebitNoteEntity>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableStateOf("CREDIT") }
    val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    val activeNotes = if (selectedTab == "CREDIT") creditNotes else debitNotes

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CanvasBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Table 9B: Credit / Debit Notes", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                    Text("Outward supply adjustment records", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Tabs: [ Credit Notes (x) ] [ Debit Notes (y) ]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(CanvasBg)
                    .border(1.dp, SubtleBorder, RoundedCornerShape(10.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("CREDIT" to "Credit Notes (${creditNotes.size})", "DEBIT" to "Debit Notes (${debitNotes.size})").forEach { (tab, label) ->
                    val isSelected = selectedTab == tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) CardBgWhite else Color.Transparent)
                            .border(1.dp, if (isSelected) SubtleBorder else Color.Transparent, RoundedCornerShape(8.dp))
                            .clickable { selectedTab = tab }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium),
                            color = if (isSelected) PrimaryIndigo else MutedSlate
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (activeNotes.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text("No adjustment notes recorded for this period.", color = MutedSlate)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                    items(activeNotes) { note ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CardBgWhite,
                            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(note.noteNumber, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                        Text(dateFormat.format(Date(note.timestamp)), style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "$currency ${"%,.2f".format(Math.abs(note.totalAmountAdjustment))}",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (note.noteType == "CREDIT_NOTE") AmberWarn else TrendGreen
                                        )
                                        Text(
                                            text = "Tax Adj: $currency ${"%,.2f".format(Math.abs(note.totalTaxAdjustment))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedSlate
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                androidx.compose.material3.HorizontalDivider(color = SubtleBorder)
                                Spacer(modifier = Modifier.height(8.dp))

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Ref Invoice: ${note.originalReceiptNumber.ifBlank { "Unreferenced" }}", style = MaterialTheme.typography.labelSmall, color = PrimaryIndigo)
                                    Text("Reason: ${note.reason}", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                }
                                if (note.customerName.isNotBlank() || note.customerGstin.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Recipient: ${note.customerName} ${if (note.customerGstin.isNotBlank()) "(GSTIN: ${note.customerGstin})" else ""}", style = MaterialTheme.typography.labelSmall, color = DarkSlate)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Drill-down Sheet 6: Documents / Invoice Summary (Table 13)
 * Displays document series info, counts, and historical legacy notices.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Gstr1DocumentsSheet(
    data: Gstr1Data,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CanvasBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Table 13: Documents Issued", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                    Text("Statutory document numbering summary", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Summary Counters
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Total Issued" to "${data.totalInvoicesCount}",
                    "Finalized" to "${data.finalizedInvoicesCount}",
                    "Cancelled" to "${data.cancelledInvoicesCount}",
                    "Adjustments" to "${data.creditNotesCount + data.debitNotesCount}"
                ).forEach { (label, count) ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CardBgWhite)
                            .border(1.dp, SubtleBorder, RoundedCornerShape(8.dp))
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(count, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MutedSlate)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text("DOCUMENT SERIES", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MutedSlate)
            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                items(data.documentSeriesList) { series ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CardBgWhite,
                        border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(series.documentType, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(PrimaryIndigo.copy(alpha = 0.1f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("Series: ${series.seriesPrefix}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = PrimaryIndigo)
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("From: ${series.fromNumber}", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                    Text("To: ${series.toNumber}", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Total Issued: ${series.totalIssued}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = DarkSlate)
                                    Text("Cancelled: ${series.cancelledCount} · Net: ${series.netIssued}", style = MaterialTheme.typography.labelSmall, color = TrendGreen)
                                }
                            }

                            if (series.isLegacyOrIncomplete) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Notice: Historical legacy invoices included; continuous sequential numbering cannot be guaranteed for older receipts.",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = AmberWarn
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Drill-down Sheet 7: Dynamic Tax Rate Breakdown
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Gstr1TaxRateSheet(
    currency: String,
    rates: List<TaxRateSummaryRow>,
    salesWithItems: List<SaleWithItems>,
    onSelectInvoice: (SaleWithItems) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedRate by remember { mutableStateOf<Double?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CanvasBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedRate != null) {
                        IconButton(onClick = { selectedRate = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                    Column {
                        Text(
                            text = if (selectedRate != null) "${"%,.0f".format(selectedRate)}% GST Rate Invoices" else "Tax Rate Breakdown",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = DarkSlate
                        )
                        Text(
                            text = "Rate-wise outward supply classification",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (selectedRate == null) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                    items(rates) { row ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CardBgWhite,
                            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier.fillMaxWidth().clickable { selectedRate = row.ratePercentage }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(PrimaryIndigo.copy(alpha = 0.1f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${"%,.0f".format(row.ratePercentage)}%",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = PrimaryIndigo
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text("Taxable: $currency ${"%,.2f".format(row.taxableValue)}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = DarkSlate)
                                        Text("${row.invoiceCount} invoices", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Tax: $currency ${"%,.2f".format(row.taxAmount)}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = TrendGreen)
                                    Text("CGST ${"%,.0f".format(row.cgstAmount)} · SGST ${"%,.0f".format(row.sgstAmount)}", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                }
                            }
                        }
                    }
                }
            } else {
                val matchingSales = remember(selectedRate, salesWithItems) {
                    salesWithItems.filter { sale ->
                        sale.items.any { it.taxRate == selectedRate }
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                    items(matchingSales) { item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CardBgWhite,
                            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier.fillMaxWidth().clickable { onSelectInvoice(item) }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(item.sale.receiptNumber, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                    Text("${item.items.size} items", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("$currency ${"%,.2f".format(item.sale.totalAmount)}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                    Text("View Snapshot", style = MaterialTheme.typography.labelSmall, color = PrimaryIndigo)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Drill-down Sheet 8: GSTR-1 Data Health & Validation Checklist
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Gstr1ComplianceSheet(
    items: List<ComplianceCheckItem>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CanvasBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("GSTR-1 Data Health & Validation", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                    Text("Outward supplies statutory verification checklist", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                items(items) { check ->
                    val (icon, color) = when (check.severity) {
                        ComplianceSeverity.SUCCESS -> Icons.Default.CheckCircle to TrendGreen
                        ComplianceSeverity.WARNING -> Icons.Default.Warning to AmberWarn
                        ComplianceSeverity.ERROR -> Icons.Default.Error to RedErr
                        ComplianceSeverity.INFO -> Icons.Default.Info to PrimaryIndigo
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CardBgWhite,
                        border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(check.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(check.subtitle, style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Invoice Tax Snapshot Modal Dialog.
 * Displays the complete immutable tax snapshot for any finalized invoice:
 * GSTIN, Place of Supply, Supplier State, Recipient State, Supply Type (Intrastate/Interstate),
 * Taxable Value, CGST, SGST/UTGST, IGST, Cess, Total, line items.
 */
@Composable
fun InvoiceTaxBreakdownDialog(
    currency: String,
    saleWithItems: SaleWithItems,
    onDismiss: () -> Unit
) {
    val sale = saleWithItems.sale
    val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CardBgWhite,
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.85f)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(sale.receiptNumber, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                        Text(dateFormat.format(Date(sale.timestamp)), style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                androidx.compose.material3.HorizontalDivider(color = SubtleBorder)
                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                    item {
                        // Recipient & Place of Supply Context Card
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CanvasBg,
                            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("TAX CONTEXT & PLACE OF SUPPLY", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MutedSlate)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Classification:", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                    Text(sale.invoiceClassification, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = PrimaryIndigo)
                                }
                                if (sale.customerGstin.isNotBlank()) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Customer GSTIN:", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                        Text(sale.customerGstin, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Place of Supply:", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                    Text(sale.placeOfSupplyStateCode.ifBlank { "Store State" }, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Supply Type:", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                    Text(sale.supplyType, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Snapshot Version:", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                    Text(sale.taxSnapshotVersion, style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                }
                            }
                        }
                    }

                    item {
                        Text("LINE ITEMS (${saleWithItems.items.size})", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MutedSlate)
                    }

                    items(saleWithItems.items) { lineItem ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = CanvasBg,
                            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(lineItem.productName, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                    Text("$currency ${"%,.2f".format(lineItem.lineTotal)}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("HSN/SAC: ${lineItem.hsnSac.ifBlank { "Missing" }} · Qty ${lineItem.quantity} ${lineItem.uqc}", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                    Text("Rate: ${"%,.0f".format(lineItem.taxRate)}%", style = MaterialTheme.typography.labelSmall, color = PrimaryIndigo)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Taxable: $currency ${"%,.2f".format(lineItem.taxableAmount)}", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                    Text("Tax: $currency ${"%,.2f".format(lineItem.totalTax)}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = TrendGreen)
                                }
                            }
                        }
                    }

                    item {
                        // Totals Summary Box
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CardBgWhite,
                            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Taxable Value", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                                    Text("$currency ${"%,.2f".format(sale.taxableAmount)}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                }
                                if (sale.cgstAmount > 0) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("CGST", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                                        Text("$currency ${"%,.2f".format(sale.cgstAmount)}", style = MaterialTheme.typography.bodySmall, color = DarkSlate)
                                    }
                                }
                                if (sale.sgstAmount > 0) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("SGST/UTGST", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                                        Text("$currency ${"%,.2f".format(sale.sgstAmount + sale.utgstAmount)}", style = MaterialTheme.typography.bodySmall, color = DarkSlate)
                                    }
                                }
                                if (sale.igstAmount > 0) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("IGST", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                                        Text("$currency ${"%,.2f".format(sale.igstAmount)}", style = MaterialTheme.typography.bodySmall, color = DarkSlate)
                                    }
                                }
                                if (sale.cessAmount > 0) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Cess", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                                        Text("$currency ${"%,.2f".format(sale.cessAmount)}", style = MaterialTheme.typography.bodySmall, color = DarkSlate)
                                    }
                                }
                                androidx.compose.material3.HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = SubtleBorder)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Invoice Total", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                    Text("$currency ${"%,.2f".format(sale.totalAmount)}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = PrimaryIndigo)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo)
                ) {
                    Text("Close Snapshot")
                }
            }
        }
    }
}
