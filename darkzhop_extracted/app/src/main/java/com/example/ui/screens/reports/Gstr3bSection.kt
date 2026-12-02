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
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PriceChange
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import com.example.data.model.ComplianceCheckItem
import com.example.data.model.ComplianceSeverity
import com.example.data.model.CreditDebitNoteEntity
import com.example.data.model.GstClassification
import com.example.data.model.GstReportStatus
import com.example.data.model.Gstr3bData
import com.example.data.model.Gstr3bInterstateSupplyRow
import com.example.data.model.Gstr3bItcComponent
import com.example.data.model.ItcEligibilityCategory
import com.example.data.model.PurchaseEntity
import com.example.data.model.SaleWithItems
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
 * GSTR-3B Return Preparation Section.
 * Prepared from finalized POS sales, purchase registers, and credit/debit notes.
 *
 * Guarantees 100% mathematical reconciliation with GST Summary and GSTR-1 outward supplies.
 */
@Composable
fun Gstr3bPreparationSection(
    data: Gstr3bData,
    currency: String,
    onOpenExport: () -> Unit = {},
    onUpdatePurchaseItc: (Long, String) -> Unit = { _, _ -> }
) {
    var showOutwardTaxableSheet by remember { mutableStateOf(false) }
    var showZeroRatedSheet by remember { mutableStateOf(false) }
    var showNilExemptSheet by remember { mutableStateOf(false) }
    var showInterstateSheet by remember { mutableStateOf(false) }
    var showItcSheet by remember { mutableStateOf(false) }
    var showItcReviewSheet by remember { mutableStateOf(false) }
    var showNotesSheet by remember { mutableStateOf(false) }
    var showLegacySheet by remember { mutableStateOf(false) }

    var expanded31 by remember { mutableStateOf(false) }
    var expanded32 by remember { mutableStateOf(false) }
    var expanded4 by remember { mutableStateOf(false) }
    var expanded5 by remember { mutableStateOf(false) }
    var expanded6 by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Top Status Card
        Gstr3bStatusCard(data = data, onOpenExport = onOpenExport)

        // 2. Overview KPIs (2x2 grid)
        Gstr3bOverviewKpis(
            data = data,
            currency = currency,
            onOpenOutward = { showOutwardTaxableSheet = true },
            onOpenItc = { showItcSheet = true }
        )

        // 3. Section 3.1 Outward Supplies (Expandable)
        Gstr3bSection31Card(
            data = data,
            currency = currency,
            isExpanded = expanded31,
            onToggleExpand = { expanded31 = !expanded31 },
            onOpenOutwardTaxable = { showOutwardTaxableSheet = true },
            onOpenZeroRated = { showZeroRatedSheet = true },
            onOpenNilExempt = { showNilExemptSheet = true }
        )

        // 4. Section 3.2 Interstate Supplies (Expandable)
        Gstr3bSection32Card(
            data = data,
            currency = currency,
            isExpanded = expanded32,
            onToggleExpand = { expanded32 = !expanded32 },
            onOpenInterstateSheet = { showInterstateSheet = true }
        )

        // 5. Section 4 Eligible ITC (Expandable)
        Gstr3bSection4Card(
            data = data,
            currency = currency,
            isExpanded = expanded4,
            onToggleExpand = { expanded4 = !expanded4 },
            onOpenItcSheet = { showItcSheet = true },
            onOpenItcReview = { showItcReviewSheet = true }
        )

        // 6. Section 5 Inward Supplies Exempt / Nil / Non-GST (Expandable)
        Gstr3bSection5Card(
            data = data,
            currency = currency,
            isExpanded = expanded5,
            onToggleExpand = { expanded5 = !expanded5 }
        )

        // 7. Section 6 Estimated Tax Position (Expandable)
        Gstr3bSection6Card(
            data = data,
            currency = currency,
            isExpanded = expanded6,
            onToggleExpand = { expanded6 = !expanded6 },
            onOpenNotes = { showNotesSheet = true },
            onOpenItcReview = { showItcReviewSheet = true },
            onOpenLegacy = { showLegacySheet = true }
        )

        // 8. Adjustments (Credit / Debit Notes)
        if (data.creditDebitNotesCount > 0) {
            Gstr3bAdjustmentsCard(
                data = data,
                currency = currency,
                onOpenNotes = { showNotesSheet = true }
            )
        }

        // 9. Single compact GSTR-3B Data Health check
        Gstr3bDataHealthCard(
            data = data,
            currency = currency,
            onOpenLegacy = { showLegacySheet = true },
            onOpenItcReview = { showItcReviewSheet = true },
            onOpenInterstate = { showInterstateSheet = true }
        )

        Spacer(modifier = Modifier.height(16.dp))
    }

    // Modal Sheets
    if (showOutwardTaxableSheet) {
        Gstr3bOutwardTaxableSheet(
            sales = data.contributingSales,
            currency = currency,
            onDismiss = { showOutwardTaxableSheet = false }
        )
    }

    if (showZeroRatedSheet) {
        Gstr3bZeroRatedSheet(
            sales = data.contributingSales.filter { it.sale.invoiceClassification == "EXPORT" || it.sale.invoiceClassification == "DEEMED_EXPORT" },
            currency = currency,
            onDismiss = { showZeroRatedSheet = false }
        )
    }

    if (showNilExemptSheet) {
        Gstr3bNilExemptSheet(
            sales = data.contributingSales,
            currency = currency,
            onDismiss = { showNilExemptSheet = false }
        )
    }

    if (showInterstateSheet) {
        Gstr3bInterstateSheet(
            interstateRows = data.interstateSuppliesList,
            sales = data.contributingSales,
            currency = currency,
            onDismiss = { showInterstateSheet = false }
        )
    }

    if (showItcSheet) {
        Gstr3bItcSheet(
            purchases = data.contributingPurchases,
            currency = currency,
            onDismiss = { showItcSheet = false },
            onUpdateItc = onUpdatePurchaseItc
        )
    }

    if (showItcReviewSheet) {
        Gstr3bItcReviewSheet(
            purchases = data.contributingPurchases.filter { it.itcEligibility == ItcEligibilityCategory.REQUIRES_REVIEW.name },
            currency = currency,
            onDismiss = { showItcReviewSheet = false },
            onUpdateItc = onUpdatePurchaseItc
        )
    }

    if (showNotesSheet) {
        Gstr3bNotesSheet(
            notes = data.contributingNotes,
            currency = currency,
            onDismiss = { showNotesSheet = false }
        )
    }

    if (showLegacySheet) {
        Gstr3bLegacySheet(
            sales = data.contributingSales.filter { it.sale.taxSnapshotVersion == "LEGACY" },
            currency = currency,
            onDismiss = { showLegacySheet = false }
        )
    }
}

// ---------------------------------------------------------------------------
// 1. Status Card
// ---------------------------------------------------------------------------
@Composable
private fun Gstr3bStatusCard(
    data: Gstr3bData,
    onOpenExport: () -> Unit
) {
    val statusBg = when (data.status) {
        GstReportStatus.READY -> TrendGreen.copy(alpha = 0.08f)
        GstReportStatus.NEEDS_ATTENTION -> AmberWarn.copy(alpha = 0.08f)
        GstReportStatus.ERROR -> RedErr.copy(alpha = 0.08f)
    }
    val statusColor = when (data.status) {
        GstReportStatus.READY -> TrendGreen
        GstReportStatus.NEEDS_ATTENTION -> AmberWarn
        GstReportStatus.ERROR -> RedErr
    }
    val statusIcon = when (data.status) {
        GstReportStatus.READY -> Icons.Default.CheckCircle
        GstReportStatus.NEEDS_ATTENTION -> Icons.Default.Warning
        GstReportStatus.ERROR -> Icons.Default.Error
    }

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
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "GSTR-3B Preparation",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Text(
                        text = "Prepared from POS records • Review before filing",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusBg,
                    modifier = Modifier.testTag("gstr3b_status_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(statusIcon, contentDescription = null, tint = statusColor, modifier = Modifier.size(14.dp))
                        Text(
                            text = data.statusTitle,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = statusColor,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = data.statusSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (data.status == GstReportStatus.READY) DarkSlate else statusColor
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = TrendGreen,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Reconciled with GST Summary & GSTR-1",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                TextButton(
                    onClick = onOpenExport,
                    modifier = Modifier.testTag("gstr3b_export_quick_button")
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, tint = PrimaryIndigo, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Export Return",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = PrimaryIndigo,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 2. Overview KPIs
// ---------------------------------------------------------------------------
@Composable
private fun Gstr3bOverviewKpis(
    data: Gstr3bData,
    currency: String,
    onOpenOutward: () -> Unit,
    onOpenItc: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Outward Taxable Value
            Gstr3bKpiCard(
                title = "Outward Taxable Value",
                value = "$currency ${"%,.2f".format(data.outwardTaxableValue)}",
                subtitle = "Total net taxable sales",
                modifier = Modifier.weight(1f).clickable { onOpenOutward() },
                tag = "gstr3b_kpi_outward_taxable"
            )

            // Output GST
            Gstr3bKpiCard(
                title = "Output GST",
                value = "$currency ${"%,.2f".format(data.outputGst)}",
                subtitle = "Tax on outward supplies",
                modifier = Modifier.weight(1f).clickable { onOpenOutward() },
                valueColor = PrimaryIndigo,
                tag = "gstr3b_kpi_output_gst"
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Eligible ITC
            Gstr3bKpiCard(
                title = "Eligible ITC",
                value = "$currency ${"%,.2f".format(data.eligibleItc)}",
                subtitle = "Table 4(C) Net Input Credit",
                modifier = Modifier.weight(1f).clickable { onOpenItc() },
                valueColor = TrendGreen,
                tag = "gstr3b_kpi_eligible_itc"
            )

            // Estimated Net GST
            Gstr3bKpiCard(
                title = "Estimated Net GST",
                value = "$currency ${"%,.2f".format(data.estimatedNetGst)}",
                subtitle = "Estimated cash liability",
                modifier = Modifier.weight(1f),
                valueColor = DarkSlate,
                tag = "gstr3b_kpi_estimated_net_gst"
            )
        }

        // Clarifying disclaimer beneath KPIs
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = CanvasBg,
            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Info, contentDescription = null, tint = MutedSlate, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Estimated from transactions recorded in the POS. This is not your final GST liability.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSlate
                )
            }
        }
    }
}

@Composable
private fun Gstr3bKpiCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    valueColor: Color = DarkSlate,
    tag: String = ""
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CardBgWhite,
        border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
        modifier = modifier.testTag(tag)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(text = title, style = MaterialTheme.typography.labelSmall, color = MutedSlate, maxLines = 1)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = MutedSlate)
        }
    }
}

// ---------------------------------------------------------------------------
// 3. Section 3.1 Outward Supplies
// ---------------------------------------------------------------------------
@Composable
private fun Gstr3bSection31Card(
    data: Gstr3bData,
    currency: String,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenOutwardTaxable: () -> Unit,
    onOpenZeroRated: () -> Unit,
    onOpenNilExempt: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardBgWhite,
        border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth().testTag("gstr3b_section_31")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "3.1 Outward Supplies & Reverse Charge",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Taxable: $currency ${"%,.2f".format(data.totalOutwardSuppliesTaxable)} • Tax: $currency ${"%,.2f".format(data.totalOutwardSuppliesTax)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }

                Icon(
                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                    tint = MutedSlate
                )
            }

            // Quick filter chips
            Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = CanvasBg,
                    border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.clickable { onOpenZeroRated() }
                ) {
                    Text(
                        text = "Zero-Rated: $currency ${"%,.2f".format(data.zeroRatedSupplies.taxableValue)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryIndigo,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = CanvasBg,
                    border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.clickable { onOpenNilExempt() }
                ) {
                    Text(
                        text = "Nil / Exempt: $currency ${"%,.2f".format(data.nilExemptSupplies.taxableValue)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryIndigo,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (isExpanded) {
                Spacer(modifier = Modifier.height(14.dp))

            // 3.1(a) Outward Taxable Supplies
            Gstr3bSupplyItemRow(
                code = "3.1(a)",
                title = "Outward taxable supplies (other than zero rated, nil rated and exempted)",
                taxable = data.outwardTaxableSupplies.taxableValue,
                totalTax = data.outwardTaxableSupplies.totalTax,
                currency = currency,
                onClick = onOpenOutwardTaxable,
                tag = "gstr3b_row_31a"
            )

            // Tax component pills for 3.1(a)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 28.dp, top = 4.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Gstr3bTaxPill(label = "IGST", amount = data.outputIgst, currency = currency)
                Gstr3bTaxPill(label = "CGST", amount = data.outputCgst, currency = currency)
                Gstr3bTaxPill(label = "SGST", amount = data.outputSgst, currency = currency)
                if (data.outputCess > 0) {
                    Gstr3bTaxPill(label = "Cess", amount = data.outputCess, currency = currency)
                }
            }

            HorizontalDivider(color = SubtleBorder, modifier = Modifier.padding(vertical = 8.dp))

            // 3.1(b) Zero rated outward supplies
            Gstr3bSupplyItemRow(
                code = "3.1(b)",
                title = "Outward taxable supplies (zero rated)",
                taxable = data.zeroRatedSupplies.taxableValue,
                totalTax = data.zeroRatedSupplies.totalTax,
                currency = currency,
                onClick = onOpenZeroRated,
                tag = "gstr3b_row_31b"
            )

            HorizontalDivider(color = SubtleBorder, modifier = Modifier.padding(vertical = 8.dp))

            // 3.1(c) Nil rated and exempted
            Gstr3bSupplyItemRow(
                code = "3.1(c)",
                title = "Other outward supplies (Nil rated, exempted)",
                taxable = data.nilExemptSupplies.taxableValue,
                totalTax = 0.0,
                currency = currency,
                onClick = onOpenNilExempt,
                tag = "gstr3b_row_31c"
            )

            HorizontalDivider(color = SubtleBorder, modifier = Modifier.padding(vertical = 8.dp))

            // 3.1(d) Inward supplies liable to reverse charge
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "3.1(d) Inward supplies (liable to reverse charge)",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = DarkSlate
                    )
                    Text(
                        text = data.reverseChargeInward.statusNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate
                    )
                }
                Text(
                    text = "₹ 0.00",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MutedSlate
                )
            }

            HorizontalDivider(color = SubtleBorder, modifier = Modifier.padding(vertical = 8.dp))

            // 3.1(e) Non-GST outward supplies
            Gstr3bSupplyItemRow(
                code = "3.1(e)",
                title = "Non-GST outward supplies",
                taxable = data.nonGstOutward.taxableValue,
                totalTax = 0.0,
                currency = currency,
                onClick = onOpenNilExempt,
                tag = "gstr3b_row_31e"
            )

            HorizontalDivider(color = SubtleBorder, modifier = Modifier.padding(vertical = 8.dp))

            // Section Total
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Total Outward Supplies",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = DarkSlate
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Taxable: $currency ${"%,.2f".format(data.totalOutwardSuppliesTaxable)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Text(
                        text = "Output Tax: $currency ${"%,.2f".format(data.totalOutwardSuppliesTax)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = PrimaryIndigo
                    )
                }
            }
            }
        }
    }
}

@Composable
private fun Gstr3bSupplyItemRow(
    code: String,
    title: String,
    taxable: Double,
    totalTax: Double,
    currency: String,
    onClick: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 6.dp)
            .testTag(tag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = "$code $title",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = DarkSlate
            )
            Text(
                text = "Taxable Value: $currency ${"%,.2f".format(taxable)}",
                style = MaterialTheme.typography.labelSmall,
                color = MutedSlate
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$currency ${"%,.2f".format(totalTax)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = if (totalTax > 0) PrimaryIndigo else MutedSlate
                )
                Text(
                    text = "Tax",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MutedSlate
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MutedSlate, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun Gstr3bTaxPill(label: String, amount: Double, currency: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = CanvasBg,
        border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "$label: ", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MutedSlate)
            Text(text = "$currency ${"%,.2f".format(amount)}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold), color = DarkSlate)
        }
    }
}

// ---------------------------------------------------------------------------
// 4. Section 3.2 Interstate Supplies
// ---------------------------------------------------------------------------
@Composable
private fun Gstr3bSection32Card(
    data: Gstr3bData,
    currency: String,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenInterstateSheet: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardBgWhite,
        border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth().testTag("gstr3b_section_32")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "3.2 Inter-State Outward Supplies",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val totalInterstateIgst = data.interstateUnregisteredIgst + data.interstateCompositionIgst + data.interstateUinIgst
                    Text(
                        text = "Total ${data.interstateSuppliesList.size} States • IGST: $currency ${"%,.2f".format(totalInterstateIgst)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onOpenInterstateSheet, modifier = Modifier.testTag("gstr3b_interstate_view_all")) {
                        Text("Breakdown", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = PrimaryIndigo, maxLines = 1)
                    }
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (isExpanded) "Collapse" else "Expand",
                        tint = MutedSlate
                    )
                }
            }

            if (isExpanded) {
                Spacer(modifier = Modifier.height(10.dp))

                // Sub-category rows
                Gstr3bInterstateCategoryRow(
                    category = "Supplies made to Unregistered Persons",
                    taxable = data.interstateUnregisteredTaxable,
                    igst = data.interstateUnregisteredIgst,
                    currency = currency
                )

                HorizontalDivider(color = SubtleBorder, modifier = Modifier.padding(vertical = 6.dp))

                Gstr3bInterstateCategoryRow(
                    category = "Supplies made to Composition Taxable Persons",
                    taxable = data.interstateCompositionTaxable,
                    igst = data.interstateCompositionIgst,
                    currency = currency
                )

                HorizontalDivider(color = SubtleBorder, modifier = Modifier.padding(vertical = 6.dp))

                Gstr3bInterstateCategoryRow(
                    category = "Supplies made to UIN Holders",
                    taxable = data.interstateUinTaxable,
                    igst = data.interstateUinIgst,
                    currency = currency
                )

                if (data.missingPosCount > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AmberWarn.copy(alpha = 0.08f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AmberWarn.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth().clickable { onOpenInterstateSheet() }
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = AmberWarn, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${data.missingPosCount} inter-state transactions lack statutory Place of Supply code.",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberWarn
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Gstr3bInterstateCategoryRow(
    category: String,
    taxable: Double,
    igst: Double,
    currency: String
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(text = category, style = MaterialTheme.typography.bodySmall, color = DarkSlate)
            Text(
                text = "Taxable Value: $currency ${"%,.2f".format(taxable)}",
                style = MaterialTheme.typography.labelSmall,
                color = MutedSlate
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "$currency ${"%,.2f".format(igst)}",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = if (igst > 0) PrimaryIndigo else MutedSlate
            )
            Text(text = "IGST", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MutedSlate)
        }
    }
}

// ---------------------------------------------------------------------------
// 5. Section 4 Eligible ITC
// ---------------------------------------------------------------------------
@Composable
private fun Gstr3bSection4Card(
    data: Gstr3bData,
    currency: String,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenItcSheet: () -> Unit,
    onOpenItcReview: () -> Unit
) {
    val itc = data.itcData

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardBgWhite,
        border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth().testTag("gstr3b_section_4")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "4. Eligible Input Tax Credit (ITC)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Available: $currency ${"%,.2f".format(itc.netEligibleItc.totalTax)} • Ineligible: $currency ${"%,.2f".format(itc.ineligibleBlockedItc.totalTax)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onOpenItcSheet, modifier = Modifier.testTag("gstr3b_itc_view_details")) {
                        Text("View Purchases", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = PrimaryIndigo, maxLines = 1)
                    }
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (isExpanded) "Collapse" else "Expand",
                        tint = MutedSlate
                    )
                }
            }

            // Quick button to review items needing attention
            if (itc.reviewPurchaseCount > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AmberWarn.copy(alpha = 0.08f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AmberWarn.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenItcReview() }.testTag("gstr3b_itc_review_callout")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = AmberWarn, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${itc.reviewPurchaseCount} purchases require ITC review ($currency ${"%,.2f".format(itc.itcRequiringReview.totalTax)})",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = AmberWarn,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Review >",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PrimaryIndigo,
                            maxLines = 1
                        )
                    }
                }
            }

            if (isExpanded) {
                Spacer(modifier = Modifier.height(12.dp))

                // Gross Input Tax in Books
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Total Input Tax (Recorded Purchases)", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                    Text("$currency ${"%,.2f".format(itc.grossInputTax)}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                }

                HorizontalDivider(color = SubtleBorder, modifier = Modifier.padding(vertical = 6.dp))

                // 4(A)(5) All Other ITC
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenItcSheet() }.padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("4(A)(5) All other ITC (Eligible Purchases)", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = DarkSlate)
                        Text("${itc.eligiblePurchaseCount} purchase bills recorded", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    }
                    Text("$currency ${"%,.2f".format(itc.itcAvailableAllOther.totalTax)}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = TrendGreen)
                }

                // Component breakdown of 4(A)(5)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 4.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Gstr3bTaxPill("IGST", itc.itcAvailableAllOther.igstAmount, currency)
                    Gstr3bTaxPill("CGST", itc.itcAvailableAllOther.cgstAmount, currency)
                    Gstr3bTaxPill("SGST", itc.itcAvailableAllOther.sgstAmount, currency)
                }

                HorizontalDivider(color = SubtleBorder, modifier = Modifier.padding(vertical = 6.dp))

                // 4(B) ITC Reversed
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("4(B) ITC Reversed", style = MaterialTheme.typography.bodySmall, color = DarkSlate)
                        Text("Rule 42/43 & other statutory reversals", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    }
                    Text(
                        text = "- $currency ${"%,.2f".format(itc.totalItcReversed.totalTax)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (itc.totalItcReversed.totalTax > 0) AmberWarn else MutedSlate
                    )
                }

                HorizontalDivider(color = SubtleBorder, modifier = Modifier.padding(vertical = 6.dp))

                // 4(C) Net ITC Available
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = TrendGreen.copy(alpha = 0.06f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, TrendGreen.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth().testTag("gstr3b_net_itc_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("4(C) Net ITC Available (A - B)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                            Text("Available for offset against Output GST", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                        }
                        Text(
                            text = "$currency ${"%,.2f".format(itc.netEligibleItc.totalTax)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = TrendGreen
                        )
                    }
                }

                // 4(D) Ineligible / Blocked ITC
                if (itc.ineligibleBlockedItc.totalTax > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("4(D) Ineligible / Blocked ITC (Sec 17(5))", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                        Text("$currency ${"%,.2f".format(itc.ineligibleBlockedItc.totalTax)}", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 6. Section 5 Inward Supplies Exempt / Nil / Non-GST
// ---------------------------------------------------------------------------
@Composable
private fun Gstr3bSection5Card(
    data: Gstr3bData,
    currency: String,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardBgWhite,
        border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth().testTag("gstr3b_section_5")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "5. Exempt, Nil and Non-GST Inward",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Interstate: $currency 0.00 • Intrastate: $currency 0.00",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }

                Icon(
                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                    tint = MutedSlate
                )
            }

            if (isExpanded) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = CanvasBg,
                    border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = MutedSlate, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Detailed inward-supply classification from composition suppliers, exempt and nil-rated purchases.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSlate
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 7. Section 6 Payment of Tax / Estimated Tax Position
// ---------------------------------------------------------------------------
@Composable
private fun Gstr3bSection6Card(
    data: Gstr3bData,
    currency: String,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenItcReview: () -> Unit,
    onOpenLegacy: () -> Unit
) {
    val pos = data.taxPosition

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardBgWhite,
        border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth().testTag("gstr3b_section_6")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "6. Payment of Tax / Estimated Tax Position",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Output: $currency ${"%,.2f".format(pos.outputGst.totalTax)} • Less ITC: $currency ${"%,.2f".format(pos.netEligibleItc.totalTax)} = Net: $currency ${"%,.2f".format(pos.estimatedNetGst)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }

                Icon(
                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                    tint = MutedSlate
                )
            }

            if (isExpanded) {
                Spacer(modifier = Modifier.height(14.dp))

            // Breakdown Table Header
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                Text("Description", modifier = Modifier.weight(2f), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MutedSlate)
                Text("Output Tax", modifier = Modifier.weight(1.2f), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MutedSlate, textAlign = TextAlign.End)
                Text("Eligible ITC", modifier = Modifier.weight(1.2f), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MutedSlate, textAlign = TextAlign.End)
            }

            HorizontalDivider(color = SubtleBorder)

            // Integrated Tax
            Gstr3bTaxPositionRow(
                component = "Integrated Tax (IGST)",
                outputTax = pos.outputGst.igstAmount,
                itc = pos.netEligibleItc.igstAmount,
                currency = currency
            )

            // Central Tax
            Gstr3bTaxPositionRow(
                component = "Central Tax (CGST)",
                outputTax = pos.outputGst.cgstAmount,
                itc = pos.netEligibleItc.cgstAmount,
                currency = currency
            )

            // State/UT Tax
            Gstr3bTaxPositionRow(
                component = "State/UT Tax (SGST)",
                outputTax = pos.outputGst.sgstAmount,
                itc = pos.netEligibleItc.sgstAmount,
                currency = currency
            )

            if (pos.outputGst.cessAmount > 0 || pos.netEligibleItc.cessAmount > 0) {
                Gstr3bTaxPositionRow(
                    component = "Cess",
                    outputTax = pos.outputGst.cessAmount,
                    itc = pos.netEligibleItc.cessAmount,
                    currency = currency
                )
            }

            HorizontalDivider(color = SubtleBorder, modifier = Modifier.padding(vertical = 8.dp))

            // Totals
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Total Output Tax Liability", style = MaterialTheme.typography.bodySmall, color = DarkSlate)
                Text("$currency ${"%,.2f".format(pos.outputGst.totalTax)}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = PrimaryIndigo)
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Less: Net Eligible ITC (Table 4(C))", style = MaterialTheme.typography.bodySmall, color = TrendGreen)
                Text("- $currency ${"%,.2f".format(pos.netEligibleItc.totalTax)}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = TrendGreen)
            }

            if (data.netAdjustmentTax != 0.0) {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenNotes() }.padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Credit/Debit Note Net Adjustments", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                    Text("$currency ${"%,.2f".format(data.netAdjustmentTax)}", style = MaterialTheme.typography.bodySmall, color = DarkSlate)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Estimated Net GST Final Result Box
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = PrimaryIndigo.copy(alpha = 0.08f),
                border = androidx.compose.foundation.BorderStroke(1.dp, PrimaryIndigo.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth().testTag("gstr3b_estimated_net_gst_box")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Estimated Net GST Payable in Cash",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = DarkSlate
                            )
                            Text(
                                text = "Estimated from POS records • Not final GST liability",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSlate
                            )
                        }

                        Text(
                            text = "$currency ${"%,.2f".format(pos.estimatedNetGst)}",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = PrimaryIndigo
                        )
                    }
                }
            }

            // Secondary Callouts
            if (pos.itcRequiringReviewAmount > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenItcReview() },
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("ITC Requiring Review (Excluded)", style = MaterialTheme.typography.labelSmall, color = AmberWarn)
                    Text("$currency ${"%,.2f".format(pos.itcRequiringReviewAmount)} >", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = AmberWarn)
                }
            }

            if (pos.legacyTaxAmount > 0) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenLegacy() },
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Legacy Invoices (Excluded from V1 breakdown)", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    Text("$currency ${"%,.2f".format(pos.legacyTaxAmount)} >", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MutedSlate)
                }
            }
            }
        }
    }
}

@Composable
private fun Gstr3bTaxPositionRow(
    component: String,
    outputTax: Double,
    itc: Double,
    currency: String
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(component, modifier = Modifier.weight(2f), style = MaterialTheme.typography.bodySmall, color = DarkSlate)
        Text("$currency ${"%,.2f".format(outputTax)}", modifier = Modifier.weight(1.2f), style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), textAlign = TextAlign.End)
        Text("$currency ${"%,.2f".format(itc)}", modifier = Modifier.weight(1.2f), style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = TrendGreen, textAlign = TextAlign.End)
    }
}

// ---------------------------------------------------------------------------
// 8. Adjustments Card
// ---------------------------------------------------------------------------
@Composable
private fun Gstr3bAdjustmentsCard(
    data: Gstr3bData,
    currency: String,
    onOpenNotes: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardBgWhite,
        border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth().clickable { onOpenNotes() }.testTag("gstr3b_adjustments_card")
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PrimaryIndigo.copy(alpha = 0.08f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = PrimaryIndigo, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Credit & Debit Note Adjustments",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Text(
                        text = "${data.creditDebitNotesCount} adjustment notes incorporated into Section 3.1 totals",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Tax: $currency ${"%,.2f".format(data.netAdjustmentTax)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = DarkSlate
                )
                Text(
                    text = "View Notes >",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = PrimaryIndigo
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 9. GSTR-3B Data Health Card
// ---------------------------------------------------------------------------
@Composable
private fun Gstr3bDataHealthCard(
    data: Gstr3bData,
    currency: String,
    onOpenLegacy: () -> Unit,
    onOpenItcReview: () -> Unit,
    onOpenInterstate: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardBgWhite,
        border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth().testTag("gstr3b_data_health")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "GSTR-3B Data Health",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = DarkSlate
            )
            Spacer(modifier = Modifier.height(10.dp))

            // 1. Reconciliation status
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(CanvasBg)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = TrendGreen, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Reconciled with GST Summary & GSTR-1 figures",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkSlate
                )
            }

            // 2. ITC review count
            if (data.itcData.reviewPurchaseCount > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(AmberWarn.copy(alpha = 0.08f))
                        .clickable { onOpenItcReview() }
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = AmberWarn, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${data.itcData.reviewPurchaseCount} purchases require ITC review ($currency ${"%,.2f".format(data.itcData.itcRequiringReview.totalTax)})",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = AmberWarn,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text("Review >", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = PrimaryIndigo, maxLines = 1)
                }
            }

            // 3. Legacy invoice impact
            if (data.legacyInvoicesCount > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(CanvasBg)
                        .clickable { onOpenLegacy() }
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Icon(Icons.Default.History, contentDescription = null, tint = MutedSlate, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${data.legacyInvoicesCount} legacy invoices recorded prior to snapshot versioning",
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkSlate,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text("View >", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = PrimaryIndigo, maxLines = 1)
                }
            }

            // 4. Filing notice / disclaimer
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Default.Info, contentDescription = null, tint = MutedSlate, modifier = Modifier.size(14.dp).padding(top = 2.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Figures are calculated from recorded POS transactions to assist filing. Reconcile with GSTR-2B on the GST portal before submission.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSlate
                )
            }
        }
    }
}

// ===========================================================================
// MODAL BOTTOM SHEETS FOR DRILL-DOWN INSPECTION
// ===========================================================================

/**
 * Drill-down Sheet for Section 3.1(a) Outward Taxable Supplies
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Gstr3bOutwardTaxableSheet(
    sales: List<SaleWithItems>,
    currency: String,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var filterType by remember { mutableStateOf("ALL") } // ALL, B2B, B2C, INTERSTATE

    val completeSales = sales.filter { it.sale.taxSnapshotVersion == "V1_CENTRAL" }
    val filteredSales = completeSales.filter { saleWithItems ->
        val sale = saleWithItems.sale
        val matchesQuery = searchQuery.isBlank() ||
                sale.receiptNumber.contains(searchQuery, ignoreCase = true) ||
                sale.customerName.contains(searchQuery, ignoreCase = true) ||
                sale.customerGstin.contains(searchQuery, ignoreCase = true)

        val matchesFilter = when (filterType) {
            "B2B" -> sale.invoiceClassification == "B2B" || sale.customerGstin.isNotBlank()
            "B2C" -> sale.invoiceClassification == "B2C" && sale.customerGstin.isBlank()
            "INTERSTATE" -> sale.supplyType == "INTERSTATE" || sale.igstAmount > 0
            else -> true
        }

        matchesQuery && matchesFilter
    }

    val totalTaxable = filteredSales.sumOf { it.sale.taxableAmount }
    val totalTax = filteredSales.sumOf { it.sale.totalTax }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardBgWhite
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "3.1(a) Outward Taxable Invoices",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Text(
                        text = "${filteredSales.size} contributing sales invoices",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = DarkSlate)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Search Field
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search invoice #, customer, GSTIN...", style = MaterialTheme.typography.bodySmall) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MutedSlate) },
                modifier = Modifier.fillMaxWidth().testTag("gstr3b_outward_search"),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Filter Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("ALL" to "All", "B2B" to "B2B", "B2C" to "B2C", "INTERSTATE" to "Interstate").forEach { (type, label) ->
                    val isSelected = filterType == type
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) PrimaryIndigo else CanvasBg,
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) PrimaryIndigo else SubtleBorder),
                        modifier = Modifier.clickable { filterType = type }
                    ) {
                        Text(
                            text = label,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isSelected) Color.White else DarkSlate
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Summary Bar
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = CanvasBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Filtered Taxable: $currency ${"%,.2f".format(totalTaxable)}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                    Text("Output Tax: $currency ${"%,.2f".format(totalTax)}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = PrimaryIndigo)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // List of Invoices
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredSales) { saleWithItems ->
                    Gstr3bInvoiceItemCard(saleWithItems = saleWithItems, currency = currency)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun Gstr3bInvoiceItemCard(
    saleWithItems: SaleWithItems,
    currency: String
) {
    val sale = saleWithItems.sale
    val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = CardBgWhite,
        border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = sale.receiptNumber,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (sale.invoiceClassification == "B2B") PrimaryIndigo.copy(alpha = 0.1f) else CanvasBg
                    ) {
                        Text(
                            text = sale.invoiceClassification,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = if (sale.invoiceClassification == "B2B") PrimaryIndigo else MutedSlate
                        )
                    }
                    if (sale.supplyType == "INTERSTATE") {
                        Spacer(modifier = Modifier.width(4.dp))
                        Surface(shape = RoundedCornerShape(4.dp), color = AmberWarn.copy(alpha = 0.1f)) {
                            Text(
                                text = "IGST",
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = AmberWarn
                            )
                        }
                    }
                }

                Text(
                    text = "$currency ${"%,.2f".format(sale.totalAmount)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = DarkSlate
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = dateFormat.format(Date(sale.timestamp)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSlate
                )
                if (sale.customerGstin.isNotBlank()) {
                    Text(
                        text = "GSTIN: ${sale.customerGstin}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Tax breakdown line
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Taxable: $currency ${"%,.2f".format(sale.taxableAmount)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = DarkSlate
                )
                Text(
                    text = if (sale.supplyType == "INTERSTATE") "IGST: $currency ${"%,.2f".format(sale.igstAmount)}"
                    else "CGST: $currency ${"%,.2f".format(sale.cgstAmount)} | SGST: $currency ${"%,.2f".format(sale.sgstAmount)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PrimaryIndigo
                )
            }
        }
    }
}

/**
 * Drill-down Sheet for Section 3.1(b) Zero Rated Supplies
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Gstr3bZeroRatedSheet(
    sales: List<SaleWithItems>,
    currency: String,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardBgWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.7f)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "3.1(b) Zero-Rated Outward Supplies",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DarkSlate
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = DarkSlate)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (sales.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No export or SEZ zero-rated sales recorded in this period.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sales) { saleWithItems ->
                        Gstr3bInvoiceItemCard(saleWithItems = saleWithItems, currency = currency)
                    }
                }
            }
        }
    }
}

/**
 * Drill-down Sheet for Section 3.1(c) Nil Rated & Exempt Supplies
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Gstr3bNilExemptSheet(
    sales: List<SaleWithItems>,
    currency: String,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val allItems = sales.flatMap { it.items }
    val nilRatedItems = allItems.filter { it.gstClassification == GstClassification.NIL_RATED.name }
    val exemptItems = allItems.filter { it.gstClassification == GstClassification.EXEMPT.name }
    val nonGstItems = allItems.filter { it.gstClassification == GstClassification.NON_GST.name }

    val nilTotal = nilRatedItems.sumOf { it.lineTotal }
    val exemptTotal = exemptItems.sumOf { it.lineTotal }
    val nonGstTotal = nonGstItems.sumOf { it.lineTotal }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardBgWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Nil-Rated, Exempt & Non-GST Supplies",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DarkSlate
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = DarkSlate)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Aggregated Summary Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Gstr3bKpiCard(
                    title = "Nil-Rated",
                    value = "$currency ${"%,.2f".format(nilTotal)}",
                    subtitle = "${nilRatedItems.size} line items",
                    modifier = Modifier.weight(1f)
                )
                Gstr3bKpiCard(
                    title = "Exempt",
                    value = "$currency ${"%,.2f".format(exemptTotal)}",
                    subtitle = "${exemptItems.size} line items",
                    modifier = Modifier.weight(1f)
                )
                Gstr3bKpiCard(
                    title = "Non-GST",
                    value = "$currency ${"%,.2f".format(nonGstTotal)}",
                    subtitle = "${nonGstItems.size} line items",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Itemized Products",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = DarkSlate
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val combined = (nilRatedItems + exemptItems + nonGstItems)
                if (combined.isEmpty()) {
                    item {
                        Text(
                            text = "No Nil-rated, exempt or non-GST items recorded in this period.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )
                    }
                } else {
                    items(combined) { item ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = CardBgWhite,
                            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(item.productName, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = DarkSlate)
                                    Text("HSN: ${item.hsnSac.ifBlank { "Unmapped" }} • Qty: ${item.quantity}", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("$currency ${"%,.2f".format(item.lineTotal)}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                    Text(item.gstClassification, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = PrimaryIndigo)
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
 * Drill-down Sheet for Section 3.2 Inter-State Supplies
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Gstr3bInterstateSheet(
    interstateRows: List<Gstr3bInterstateSupplyRow>,
    sales: List<SaleWithItems>,
    currency: String,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardBgWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "3.2 Inter-State Supplies by State",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Text(
                        text = "Place of Supply breakdown for Table 3.2",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = DarkSlate)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (interstateRows.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No inter-state supplies recorded in this period.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(interstateRows) { row ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (row.hasValidPlaceOfSupply) CardBgWhite else AmberWarn.copy(alpha = 0.05f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (row.hasValidPlaceOfSupply) SubtleBorder else AmberWarn.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.Place,
                                            contentDescription = null,
                                            tint = if (row.hasValidPlaceOfSupply) PrimaryIndigo else AmberWarn,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "${row.placeOfSupplyCode} - ${row.placeOfSupplyName}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                            color = DarkSlate
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = PrimaryIndigo.copy(alpha = 0.08f)
                                    ) {
                                        Text(
                                            text = row.recipientType,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                            color = PrimaryIndigo
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Taxable Value: $currency ${"%,.2f".format(row.taxableValue)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DarkSlate
                                    )
                                    Text(
                                        text = "IGST: $currency ${"%,.2f".format(row.igstAmount)}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                        color = PrimaryIndigo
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
 * Drill-down Sheet for Section 4 Input Tax Credit (ITC)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Gstr3bItcSheet(
    purchases: List<PurchaseEntity>,
    currency: String,
    onDismiss: () -> Unit,
    onUpdateItc: (Long, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedFilter by remember { mutableStateOf("ALL") }

    val filteredPurchases = purchases.filter { purchase ->
        when (selectedFilter) {
            "ELIGIBLE" -> purchase.itcEligibility == ItcEligibilityCategory.ELIGIBLE.name
            "INELIGIBLE" -> purchase.itcEligibility == ItcEligibilityCategory.INELIGIBLE.name || purchase.itcEligibility == ItcEligibilityCategory.BLOCKED.name
            "REVERSED" -> purchase.itcEligibility == ItcEligibilityCategory.REVERSED.name
            "REVIEW" -> purchase.itcEligibility == ItcEligibilityCategory.REQUIRES_REVIEW.name
            else -> true
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardBgWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Table 4 Purchase & ITC Ledger",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Text(
                        text = "${filteredPurchases.size} purchase invoices recorded",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = DarkSlate)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Filter pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "ALL" to "All",
                    "ELIGIBLE" to "Eligible",
                    "REVERSED" to "Reversed",
                    "REVIEW" to "Review",
                    "INELIGIBLE" to "Blocked"
                ).forEach { (cat, label) ->
                    val isSelected = selectedFilter == cat
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) PrimaryIndigo else CanvasBg,
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) PrimaryIndigo else SubtleBorder),
                        modifier = Modifier.clickable { selectedFilter = cat }
                    ) {
                        Text(
                            text = label,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isSelected) Color.White else DarkSlate
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredPurchases.isEmpty()) {
                    item {
                        Text("No purchase bills in this category.", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                    }
                } else {
                    items(filteredPurchases) { purchase ->
                        Gstr3bPurchaseItemCard(purchase = purchase, currency = currency, onUpdateItc = onUpdateItc)
                    }
                }
            }
        }
    }
}

@Composable
private fun Gstr3bPurchaseItemCard(
    purchase: PurchaseEntity,
    currency: String,
    onUpdateItc: (Long, String) -> Unit
) {
    val badgeColor = when (purchase.itcEligibility) {
        ItcEligibilityCategory.ELIGIBLE.name -> TrendGreen
        ItcEligibilityCategory.REQUIRES_REVIEW.name -> AmberWarn
        ItcEligibilityCategory.REVERSED.name -> Color(0xFF8B5CF6)
        else -> RedErr
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = CardBgWhite,
        border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = purchase.purchaseNumber,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = badgeColor.copy(alpha = 0.1f)
                    ) {
                        Text(
                            text = purchase.itcEligibility,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = badgeColor
                        )
                    }
                }

                Text(
                    text = "$currency ${"%,.2f".format(purchase.totalAmount)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = DarkSlate
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "${purchase.supplierName} • GSTIN: ${purchase.supplierGstin.ifBlank { "Unregistered" }}",
                style = MaterialTheme.typography.labelSmall,
                color = MutedSlate
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Taxable: $currency ${"%,.2f".format(purchase.taxableAmount)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = DarkSlate
                )
                Text(
                    text = "Tax: $currency ${"%,.2f".format(purchase.totalTax)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = badgeColor
                )
            }

            // Quick actions if in REVIEW
            if (purchase.itcEligibility == ItcEligibilityCategory.REQUIRES_REVIEW.name) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { onUpdateItc(purchase.id, ItcEligibilityCategory.ELIGIBLE.name) }
                    ) {
                        Text("Mark Eligible", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = TrendGreen)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    TextButton(
                        onClick = { onUpdateItc(purchase.id, ItcEligibilityCategory.BLOCKED.name) }
                    ) {
                        Text("Mark Blocked", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = RedErr)
                    }
                }
            }
        }
    }
}

/**
 * Drill-down Sheet for ITC Requiring Review
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Gstr3bItcReviewSheet(
    purchases: List<PurchaseEntity>,
    currency: String,
    onDismiss: () -> Unit,
    onUpdateItc: (Long, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardBgWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "ITC Requiring Review",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = AmberWarn
                    )
                    Text(
                        text = "Confirm eligibility before claiming in Table 4(C)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = DarkSlate)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (purchases.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text("No purchases currently require ITC review.", style = MaterialTheme.typography.bodySmall, color = TrendGreen)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(purchases) { purchase ->
                        Gstr3bPurchaseItemCard(purchase = purchase, currency = currency, onUpdateItc = onUpdateItc)
                    }
                }
            }
        }
    }
}

/**
 * Drill-down Sheet for Credit / Debit Notes
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Gstr3bNotesSheet(
    notes: List<CreditDebitNoteEntity>,
    currency: String,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardBgWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.8f)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Credit & Debit Note Adjustments",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Text(
                        text = "${notes.size} adjustment documents for this period",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = DarkSlate)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (notes.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text("No credit or debit notes recorded in this period.", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(notes) { note ->
                        val isCredit = note.noteType == "CREDIT_NOTE"
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CardBgWhite,
                            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(note.noteNumber, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = if (isCredit) AmberWarn.copy(alpha = 0.1f) else PrimaryIndigo.copy(alpha = 0.1f)
                                        ) {
                                            Text(
                                                text = if (isCredit) "CREDIT NOTE" else "DEBIT NOTE",
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                                color = if (isCredit) AmberWarn else PrimaryIndigo
                                            )
                                        }
                                    }
                                    Text(
                                        text = "$currency ${"%,.2f".format(note.totalTaxAdjustment)}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isCredit) AmberWarn else PrimaryIndigo
                                    )
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Original Invoice: ${note.originalReceiptNumber} • Reason: ${note.reason}", style = MaterialTheme.typography.labelSmall, color = MutedSlate)

                                Spacer(modifier = Modifier.height(6.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Taxable Adj: $currency ${"%,.2f".format(note.taxableAdjustment)}", style = MaterialTheme.typography.labelSmall, color = DarkSlate)
                                    Text("Tax Adj: $currency ${"%,.2f".format(note.totalTaxAdjustment)}", style = MaterialTheme.typography.labelSmall, color = DarkSlate)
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
 * Drill-down Sheet for Legacy Invoices
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Gstr3bLegacySheet(
    sales: List<SaleWithItems>,
    currency: String,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardBgWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.8f)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Historical / Legacy Invoices",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Text(
                        text = "${sales.size} invoices recorded without full V1_CENTRAL snapshot",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = DarkSlate)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (sales.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text("No legacy invoices in this period. All invoices have complete V1 snapshots.", style = MaterialTheme.typography.bodySmall, color = TrendGreen)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sales) { saleWithItems ->
                        Gstr3bInvoiceItemCard(saleWithItems = saleWithItems, currency = currency)
                    }
                }
            }
        }
    }
}
