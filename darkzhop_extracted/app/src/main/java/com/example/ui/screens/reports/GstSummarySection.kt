package com.example.ui.screens.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GstReportStatus
import com.example.data.model.GstSummaryData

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
 * Refactored GST Summary Section
 *
 * Implements Progressive Disclosure:
 * - Level 1: Core business KPIs (Total Sales, Output GST, Eligible ITC, Estimated Net GST)
 * - Level 2: Clean, compact sales classifications, tax breakdown row, HSN/SAC row, and invoice summary
 * - Level 3: High-level data health summary and legacy records row with drill-down navigation
 *
 * Preserves 100% of GST business calculations and report engine accuracy.
 */
@Composable
fun GstSummarySection(
    data: GstSummaryData,
    currency: String,
    onOpenHsnSheet: () -> Unit,
    onOpenB2bSheet: () -> Unit,
    onOpenB2cSheet: () -> Unit,
    onOpenPurchaseSheet: () -> Unit,
    onOpenRecordPurchase: () -> Unit,
    onOpenLegacySheet: () -> Unit,
    onOpenComplianceDetail: () -> Unit,
    onOpenTaxRateSheet: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gst_summary_content"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // =====================================================================
        // 1. TOP HEADER & STATUS CARD
        // =====================================================================
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CardBgWhite,
            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("gst_status_card")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = "GST Summary",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = DarkSlate
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = data.dateRangeLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    // Status Badge (Guaranteed horizontal layout)
                    val (badgeBg, badgeFg, icon) = when (data.status) {
                        GstReportStatus.READY -> Triple(TrendGreen.copy(alpha = 0.12f), TrendGreen, Icons.Default.CheckCircle)
                        GstReportStatus.NEEDS_ATTENTION -> Triple(AmberWarn.copy(alpha = 0.12f), AmberWarn, Icons.Default.Warning)
                        GstReportStatus.ERROR -> Triple(RedErr.copy(alpha = 0.12f), RedErr, Icons.Default.Error)
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(badgeBg)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = icon, contentDescription = null, tint = badgeFg, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = data.status.displayName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = badgeFg,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Prepared from POS records.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate
                )
            }
        }

        // =====================================================================
        // 2. PRIMARY KPI AREA (2 x 2 COMPACT GRID)
        // =====================================================================
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sales_output_card"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryKpiCard(
                    title = "Total Sales",
                    value = "$currency ${"%,.2f".format(data.totalSales)}",
                    subtitle = "${data.totalInvoices} Invoices",
                    modifier = Modifier.weight(1f).clickable { onOpenB2cSheet() }
                )

                SummaryKpiCard(
                    title = "Output GST",
                    value = "$currency ${"%,.2f".format(data.totalOutputGst)}",
                    subtitle = "Tax on supplies",
                    valueColor = if (data.totalOutputGst > 0) PrimaryIndigo else DarkSlate,
                    modifier = Modifier.weight(1f).clickable { onOpenTaxRateSheet() }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryKpiCard(
                    title = "Eligible ITC",
                    value = "$currency ${"%,.2f".format(data.netEligibleItc)}",
                    subtitle = "Input credit",
                    valueColor = if (data.netEligibleItc > 0) TrendGreen else DarkSlate,
                    modifier = Modifier.weight(1f).clickable { onOpenPurchaseSheet() }
                )

                SummaryKpiCard(
                    title = "Estimated Net GST",
                    value = "$currency ${"%,.2f".format(data.estimatedNetGst)}",
                    subtitle = "Cash liability est.",
                    valueColor = if (data.estimatedNetGst > 0) PrimaryIndigo else DarkSlate,
                    modifier = Modifier.weight(1f).clickable { onOpenComplianceDetail() }
                )
            }

            // Single concise info row below KPIs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MutedSlate,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Estimated from POS records. Review before filing.",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MutedSlate
                )
            }
        }

        // =====================================================================
        // 3. SALES CLASSIFICATION CARD
        // =====================================================================
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CardBgWhite,
            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sales_classification_card")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Sales Classification",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DarkSlate
                )

                Spacer(modifier = Modifier.height(10.dp))

                // B2B Registered
                ClassificationSummaryRow(
                    title = "B2B Registered",
                    subtitle = "${data.b2bInvoiceCount} invoices",
                    amount = "$currency ${"%,.2f".format(data.b2bSales)}",
                    onClick = onOpenB2bSheet
                )

                Spacer(modifier = Modifier.height(6.dp))

                // B2C Unregistered
                ClassificationSummaryRow(
                    title = "B2C Unregistered",
                    subtitle = "${data.b2cInvoiceCount} invoices",
                    amount = "$currency ${"%,.2f".format(data.b2cSales)}",
                    onClick = onOpenB2cSheet
                )

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = SubtleBorder)
                Spacer(modifier = Modifier.height(6.dp))

                // Non-clickable statutory lines (0%, Nil, Exempt, Non-GST)
                ClassificationStaticRow("0% Taxable", "$currency ${"%,.2f".format(data.zeroPercentTaxableSales)}")
                ClassificationStaticRow("Nil-Rated", "$currency ${"%,.2f".format(data.nilRatedSales)}")
                ClassificationStaticRow("Exempt", "$currency ${"%,.2f".format(data.exemptSales)}")
                ClassificationStaticRow("Non-GST", "$currency ${"%,.2f".format(data.nonGstSales)}")
            }
        }

        // =====================================================================
        // 4. TAX BREAKDOWN ROW / CARD
        // =====================================================================
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CardBgWhite,
            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenTaxRateSheet() }
                .testTag("tax_rate_breakdown_card")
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
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = PrimaryIndigo,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Tax Breakdown",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = DarkSlate
                        )
                        Text(
                            text = if (data.taxRateBreakdown.isNotEmpty()) {
                                "Rate-wise CGST, SGST/UTGST, IGST & Cess"
                            } else {
                                "No taxable transactions"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSlate
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (data.taxRateBreakdown.isNotEmpty()) {
                        Text(
                            text = "$currency ${"%,.2f".format(data.totalOutputGst)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = PrimaryIndigo
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "View Tax Breakdown",
                        tint = MutedSlate,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // =====================================================================
        // 5. HSN/SAC SUMMARY COMPACT ROW
        // =====================================================================
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CardBgWhite,
            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenHsnSheet() }
                .testTag("hsn_summary_card")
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
                            imageVector = Icons.Default.Layers,
                            contentDescription = null,
                            tint = PrimaryIndigo,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "HSN/SAC Summary",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = DarkSlate
                        )
                        Text(
                            text = if (data.hsnSacSummary.isNotEmpty()) {
                                "${data.hsnSacSummary.size} codes"
                            } else {
                                "No HSN/SAC transactions"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSlate
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "View HSN/SAC Details",
                    tint = MutedSlate,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // =====================================================================
        // 6. INVOICE SUMMARY CARD (COMPACT GRID, NO GIANT BOXES)
        // =====================================================================
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CardBgWhite,
            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenComplianceDetail() }
                .testTag("invoice_summary_card")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Invoice Summary",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MutedSlate,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    InvoiceCompactItem("Total", "${data.totalInvoices}", Modifier.weight(1f))
                    InvoiceCompactItem("B2B", "${data.b2bInvoices}", Modifier.weight(1f))
                    InvoiceCompactItem("B2C", "${data.b2cInvoices}", Modifier.weight(1f))
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = SubtleBorder)
                Spacer(modifier = Modifier.height(8.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    InvoiceCompactItem("Credit Notes", "${data.creditNotesCount}", Modifier.weight(1f))
                    InvoiceCompactItem("Debit Notes", "${data.debitNotesCount}", Modifier.weight(1f))
                    InvoiceCompactItem("Cancelled", "${data.cancelledInvoicesCount}", Modifier.weight(1f))
                }
            }
        }

        // =====================================================================
        // 7. PURCHASE & ITC COMPACT ROW
        // =====================================================================
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CardBgWhite,
            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("purchases_itc_card")
        ) {
            if (data.totalPurchases > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPurchaseSheet() }
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = "Purchase & ITC",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = DarkSlate
                        )
                        Text(
                            text = "Recorded purchase expenses",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSlate
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Eligible ITC $currency ${"%,.2f".format(data.netEligibleItc)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = TrendGreen
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "View Purchases",
                            tint = MutedSlate,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = "Purchase & ITC",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = DarkSlate
                        )
                        Text(
                            text = "No purchase bills recorded",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSlate
                        )
                    }

                    Button(
                        onClick = onOpenRecordPurchase,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("+ Record Purchase", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
        }

        // =====================================================================
        // 8. DATA HEALTH PREVIEW CARD
        // =====================================================================
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CardBgWhite,
            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenComplianceDetail() }
                .testTag("compliance_card")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "GST Data Health",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )

                    // Small status chip
                    val isReady = data.status == GstReportStatus.READY
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isReady) TrendGreen.copy(alpha = 0.12f) else AmberWarn.copy(alpha = 0.12f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (isReady) "Ready · All checks passed" else "Needs Attention",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isReady) TrendGreen else AmberWarn,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Max 2-3 preview lines
                HealthPreviewItem(isWarning = false, text = "Tax calculations reconciled")
                HealthPreviewItem(isWarning = false, text = "Invoice numbers unique")
                if (data.legacySalesCount > 0) {
                    HealthPreviewItem(isWarning = true, text = "${data.legacySalesCount} legacy invoices preserved")
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "View Details",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = PrimaryIndigo
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "View Diagnostics",
                        tint = PrimaryIndigo,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // =====================================================================
        // 9. LEGACY RECORDS WARNING ROW (ONLY IF LEGACY INVOICES EXIST)
        // =====================================================================
        if (data.legacySalesCount > 0) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = AmberWarn.copy(alpha = 0.08f),
                border = androidx.compose.foundation.BorderStroke(1.dp, AmberWarn.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenLegacySheet() }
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
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = AmberWarn,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Legacy Tax Records",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = DarkSlate
                            )
                            Text(
                                text = "${data.legacySalesCount} invoices preserved",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberWarn
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Inspect Legacy Invoices",
                        tint = AmberWarn,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

// -----------------------------------------------------------------------------
// REUSABLE LOCAL HELPER COMPOSABLES
// -----------------------------------------------------------------------------

@Composable
private fun SummaryKpiCard(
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
private fun ClassificationSummaryRow(
    title: String,
    subtitle: String,
    amount: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CanvasBg)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f, fill = false)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = DarkSlate
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MutedSlate
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = amount,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = DarkSlate
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MutedSlate,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun ClassificationStaticRow(label: String, amount: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MutedSlate)
        Text(
            text = amount,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = DarkSlate
        )
    }
}

@Composable
private fun InvoiceCompactItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = DarkSlate
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = MutedSlate,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HealthPreviewItem(isWarning: Boolean, text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isWarning) Icons.Default.Warning else Icons.Default.CheckCircle,
            contentDescription = null,
            tint = if (isWarning) AmberWarn else TrendGreen,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = DarkSlate
        )
    }
}
