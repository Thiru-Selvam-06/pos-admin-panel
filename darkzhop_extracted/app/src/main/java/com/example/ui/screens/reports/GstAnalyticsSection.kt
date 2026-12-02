package com.example.ui.screens.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ComplianceSeverity
import com.example.data.model.GstAnalyticsData
import com.example.data.model.GstDataHealthIssue
import com.example.data.model.GstIssueCategory
import com.example.data.model.GstReconciliationItem
import com.example.data.model.GstReportStatus
import com.example.data.model.ProductEntity

private val PrimaryIndigo = Color(0xFF4F46E5)
private val DarkSlate = Color(0xFF0F172A)
private val MutedSlate = Color(0xFF64748B)
private val CardBgWhite = Color(0xFFFFFFFF)
private val SubtleBorder = Color(0xFFE2E8F0)
private val CanvasBg = Color(0xFFF8FAFC)
private val TrendGreen = Color(0xFF16A34A)
private val AmberWarn = Color(0xFFD97706)
private val RedErr = Color(0xFFDC2626)
private val LightGreen = Color(0xFFDCFCE7)
private val LightAmber = Color(0xFFFEF3C7)
private val LightRed = Color(0xFFFEE2E2)
private val LightPurple = Color(0xFFF3E8FF)

/**
 * GST Compliance & Data Health UI Section (Analytics Tab).
 * Answers: "Is the GST data recorded in this POS complete, consistent and ready for review?"
 */
@Composable
fun GstAnalyticsSection(
    data: GstAnalyticsData,
    currency: String,
    onOpenLegacySheet: () -> Unit = {},
    onOpenPurchaseSheet: () -> Unit = {},
    onOpenHsnSheet: () -> Unit = {}
) {
    var selectedFilter by remember { mutableStateOf("ALL") }
    var activeDrillDownIssue by remember { mutableStateOf<GstDataHealthIssue?>(null) }
    var showCatalogueSheet by remember { mutableStateOf(false) }
    var showReconciliationSheet by remember { mutableStateOf(false) }
    var showDiagnosticsSheet by remember { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gst_analytics_tab")
    ) {
        // 1. Overall Status Header Card
        TopDataHealthStatusHero(data = data)

        // 2. Compact Metric summary pills (Errors, Warnings, Passed, Legacy)
        HealthSummaryMetricsGrid(
            data = data,
            onSelectFilter = { filter ->
                selectedFilter = filter
                showDiagnosticsSheet = true
            },
            onOpenLegacy = onOpenLegacySheet
        )

        // 3. Compact 6 Core Health & Compliance Cards:
        // (1) Report Reconciliation
        CompactAnalyticsCard(
            title = "Report Reconciliation",
            subtitle = if (data.isReconciled) "Summary, GSTR-1, and GSTR-3B match" else "${data.reconciliationList.count { !it.isMatched }} variance(s) detected across returns",
            icon = if (data.isReconciled) Icons.Default.CheckCircle else Icons.Default.Warning,
            iconColor = if (data.isReconciled) TrendGreen else AmberWarn,
            actionText = "View Table >",
            onClick = { showReconciliationSheet = true },
            tag = "report_reconciliation_card"
        )

        // (2) GSTIN Format & Buyer Type Health
        CompactAnalyticsCard(
            title = "GSTIN Format & Buyer Type",
            subtitle = "${data.gstinHealth.formatValidCount} valid GSTINs • ${data.gstinHealth.formatInvalidCount} format issues",
            icon = if (data.gstinHealth.formatInvalidCount == 0) Icons.Default.CheckCircle else Icons.Default.Warning,
            iconColor = if (data.gstinHealth.formatInvalidCount == 0) TrendGreen else AmberWarn,
            onClick = {
                activeDrillDownIssue = GstDataHealthIssue(
                    id = "gstin_detail",
                    category = GstIssueCategory.GSTIN,
                    severity = ComplianceSeverity.WARNING,
                    title = "GSTIN Format Validation",
                    description = "Customer and supplier records with invalid 15-character GSTIN format syntax.",
                    affectedRecordType = "INVOICE",
                    affectedRecordIds = data.gstinHealth.invalidGstinInvoices.map { "${it.first} (${it.second})" },
                    suggestedAction = "Check customer tax profile and enter valid 15-character statutory GSTIN."
                )
            },
            tag = "analytics_gstin_card"
        )

        // (3) Place of Supply & Inter-State Health
        CompactAnalyticsCard(
            title = "Place of Supply & Inter-State",
            subtitle = if (data.posHealth.missingPosCount == 0) "All state assignments valid (${data.posHealth.interstateInvoicesCount} inter-state)" else "${data.posHealth.missingPosCount} transactions lack state code",
            icon = if (data.posHealth.missingPosCount == 0) Icons.Default.CheckCircle else Icons.Default.Warning,
            iconColor = if (data.posHealth.missingPosCount == 0) TrendGreen else AmberWarn,
            onClick = {
                activeDrillDownIssue = GstDataHealthIssue(
                    id = "pos_detail",
                    category = GstIssueCategory.PLACE_OF_SUPPLY,
                    severity = ComplianceSeverity.WARNING,
                    title = "Place of Supply Health",
                    description = "Transactions requiring statutory Place of Supply verification for inter-state IGST reporting.",
                    affectedRecordType = "INVOICE",
                    affectedRecordIds = data.posHealth.missingPosInvoices,
                    suggestedAction = "Ensure 2-digit statutory state code is recorded on customer invoice."
                )
            },
            tag = "analytics_pos_card"
        )

        // (4) Purchase & ITC Readiness
        CompactAnalyticsCard(
            title = "Purchase & ITC Readiness",
            subtitle = "${data.purchaseItcHealth.totalPurchasesCount - data.purchaseItcHealth.requiresReviewCount} confirmed purchases • ${data.purchaseItcHealth.requiresReviewCount} needing review",
            icon = if (data.purchaseItcHealth.requiresReviewCount == 0) Icons.Default.CheckCircle else Icons.Default.Warning,
            iconColor = if (data.purchaseItcHealth.requiresReviewCount == 0) TrendGreen else AmberWarn,
            onClick = onOpenPurchaseSheet,
            tag = "analytics_itc_card"
        )

        // (5) Catalogue GST Readiness
        CompactAnalyticsCard(
            title = "Catalogue GST Readiness",
            subtitle = "${data.catalogueReadiness.readyProductsCount} of ${data.catalogueReadiness.totalCatalogueProducts} items configured with GST rate & HSN",
            icon = if (data.catalogueReadiness.attentionProductsCount == 0) Icons.Default.CheckCircle else Icons.Default.Warning,
            iconColor = if (data.catalogueReadiness.attentionProductsCount == 0) TrendGreen else AmberWarn,
            onClick = { showCatalogueSheet = true },
            tag = "analytics_catalogue_card"
        )

        // (6) Legacy Records Note
        if (data.legacyCount > 0) {
            CompactAnalyticsCard(
                title = "Legacy Records Preserved",
                subtitle = "${data.legacyCount} invoices recorded prior to snapshot versioning",
                icon = Icons.Default.History,
                iconColor = PrimaryIndigo,
                onClick = onOpenLegacySheet,
                tag = "analytics_legacy_card"
            )
        }

        // (7) Full Diagnostic Audit Checks
        CompactAnalyticsCard(
            title = "Detailed Compliance Diagnostics",
            subtitle = "${data.issues.size} automated compliance tests run across POS records",
            icon = Icons.Default.Receipt,
            iconColor = PrimaryIndigo,
            actionText = "Inspect (${data.issues.size}) >",
            onClick = { showDiagnosticsSheet = true },
            tag = "analytics_diagnostics_card"
        )

        Spacer(modifier = Modifier.height(16.dp))
    }

    // Modal Issue Drill-Down Sheet
    activeDrillDownIssue?.let { issue ->
        IssueDrillDownSheet(
            issue = issue,
            onDismiss = { activeDrillDownIssue = null }
        )
    }

    // Modal Catalogue Readiness Sheet
    if (showCatalogueSheet) {
        CatalogueReadinessSheet(
            catalogue = data.catalogueReadiness,
            onDismiss = { showCatalogueSheet = false }
        )
    }

    // Modal Statutory Report Reconciliation Sheet
    if (showReconciliationSheet) {
        StatutoryReportReconciliationSheet(
            reconciliationList = data.reconciliationList,
            isReconciled = data.isReconciled,
            currency = currency,
            onDismiss = { showReconciliationSheet = false }
        )
    }

    // Modal Diagnostics Sheet
    if (showDiagnosticsSheet) {
        DiagnosticsSheet(
            issues = data.issues,
            selectedFilter = selectedFilter,
            onSelectFilter = { selectedFilter = it },
            onSelectIssue = { issue ->
                if (issue.category == GstIssueCategory.CATALOGUE_READINESS) {
                    showCatalogueSheet = true
                } else {
                    activeDrillDownIssue = issue
                }
            },
            onDismiss = { showDiagnosticsSheet = false }
        )
    }
}

/**
 * Top Hero card with overall status badge and issue counts.
 */
@Composable
private fun TopDataHealthStatusHero(data: GstAnalyticsData) {
    val (badgeBg, badgeColor, statusIcon) = when (data.status) {
        GstReportStatus.READY -> Triple(LightGreen, TrendGreen, Icons.Default.CheckCircle)
        GstReportStatus.NEEDS_ATTENTION -> Triple(LightAmber, AmberWarn, Icons.Default.Warning)
        GstReportStatus.ERROR -> Triple(LightRed, RedErr, Icons.Default.Error)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CardBgWhite,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("analytics_hero_status")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "GST Compliance & Data Health",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Check tax-data completeness and consistency before review or filing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = badgeBg,
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = null,
                            tint = badgeColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = data.statusTitle,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = badgeColor,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = SubtleBorder, thickness = 1.dp)
            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = data.statusSubtitle,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = DarkSlate
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "${data.errorCount} Errors • ${data.warningCount} Warnings • ${data.passedCount} Checks Passed • ${data.legacyCount} Legacy Records",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MutedSlate
            )
        }
    }
}

/**
 * 4 Compact tappable summary cards: Errors, Warnings, Passed, Legacy.
 */
@Composable
private fun HealthSummaryMetricsGrid(
    data: GstAnalyticsData,
    onSelectFilter: (String) -> Unit,
    onOpenLegacy: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Errors Card
        SummaryMetricBox(
            label = "Errors",
            count = "${data.errorCount}",
            color = if (data.errorCount > 0) RedErr else MutedSlate,
            bgColor = if (data.errorCount > 0) LightRed.copy(alpha = 0.5f) else CardBgWhite,
            modifier = Modifier.weight(1f).testTag("analytics_metric_errors"),
            onClick = { onSelectFilter("ERRORS") }
        )

        // Warnings Card
        SummaryMetricBox(
            label = "Warnings",
            count = "${data.warningCount}",
            color = if (data.warningCount > 0) AmberWarn else MutedSlate,
            bgColor = if (data.warningCount > 0) LightAmber.copy(alpha = 0.5f) else CardBgWhite,
            modifier = Modifier.weight(1f).testTag("analytics_metric_warnings"),
            onClick = { onSelectFilter("WARNINGS") }
        )

        // Passed Card
        SummaryMetricBox(
            label = "Passed",
            count = "${data.passedCount}",
            color = TrendGreen,
            bgColor = LightGreen.copy(alpha = 0.4f),
            modifier = Modifier.weight(1f).testTag("analytics_metric_passed"),
            onClick = { onSelectFilter("PASSED") }
        )

        // Legacy Card
        SummaryMetricBox(
            label = "Legacy",
            count = "${data.legacyCount}",
            color = if (data.legacyCount > 0) PrimaryIndigo else MutedSlate,
            bgColor = if (data.legacyCount > 0) LightPurple.copy(alpha = 0.5f) else CardBgWhite,
            modifier = Modifier.weight(1f).testTag("analytics_metric_legacy"),
            onClick = onOpenLegacy
        )
    }
}

@Composable
private fun SummaryMetricBox(
    label: String,
    count: String,
    color: Color,
    bgColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = modifier.clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = color
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MutedSlate,
                maxLines = 1
            )
        }
    }
}

/**
 * Report Reconciliation Card: Live comparison table across Summary, GSTR-1, and GSTR-3B.
 */
@Composable
private fun StatutoryReportReconciliationCard(
    reconciliationList: List<GstReconciliationItem>,
    isReconciled: Boolean,
    currency: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardBgWhite,
        border = BorderStroke(1.dp, if (isReconciled) SubtleBorder else RedErr.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("report_reconciliation_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isReconciled) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (isReconciled) TrendGreen else RedErr,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Report Reconciliation",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isReconciled) LightGreen else LightRed
                ) {
                    Text(
                        text = if (isReconciled) "100% Reconciled" else "Discrepancy Detected",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isReconciled) TrendGreen else RedErr,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Comparison of outward supply turnover and tax components across statutory views for the same period.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedSlate
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Table Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CanvasBg, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Metric", modifier = Modifier.weight(1.3f), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MutedSlate)
                Text("Summary", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MutedSlate)
                Text("GSTR-1", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MutedSlate)
                Text("GSTR-3B", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MutedSlate)
                Text("Status", modifier = Modifier.weight(0.8f), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MutedSlate)
            }

            Spacer(modifier = Modifier.height(4.dp))

            reconciliationList.forEachIndexed { idx, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.metricName,
                        modifier = Modifier.weight(1.3f),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = DarkSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$currency ${"%,.0f".format(item.summaryValue)}",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkSlate
                    )
                    Text(
                        text = "$currency ${"%,.0f".format(item.gstr1Value)}",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkSlate
                    )
                    Text(
                        text = "$currency ${"%,.0f".format(item.gstr3bValue)}",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkSlate
                    )
                    Row(
                        modifier = Modifier.weight(0.8f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (item.isMatched) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = TrendGreen, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Matched", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TrendGreen)
                        } else {
                            Icon(Icons.Default.Close, contentDescription = null, tint = RedErr, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Diff", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = RedErr)
                        }
                    }
                }
                if (idx < reconciliationList.size - 1) {
                    HorizontalDivider(color = SubtleBorder.copy(alpha = 0.5f), thickness = 0.5.dp)
                }
            }
        }
    }
}

/**
 * Filter Chips Row.
 */
@Composable
private fun CategoryFilterChipsRow(
    data: GstAnalyticsData,
    selectedFilter: String,
    onSelectFilter: (String) -> Unit
) {
    val filters = listOf(
        "ALL" to "All (${data.issues.size})",
        "ERRORS" to "Errors (${data.errorCount})",
        "WARNINGS" to "Warnings (${data.warningCount})",
        "PASSED" to "Passed (${data.passedCount})",
        "INVOICE" to "Invoice",
        "HSN" to "HSN/SAC",
        "GSTIN" to "GSTIN",
        "POS" to "Place of Supply",
        "ITC" to "ITC",
        "CATALOGUE" to "Catalogue"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        filters.forEach { (key, label) ->
            val isSelected = selectedFilter == key
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isSelected) PrimaryIndigo else CardBgWhite,
                border = BorderStroke(1.dp, if (isSelected) PrimaryIndigo else SubtleBorder),
                modifier = Modifier
                    .clickable { onSelectFilter(key) }
                    .testTag("filter_chip_${key.lowercase()}")
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSelected) Color.White else DarkSlate,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

/**
 * Individual Issue / Check Card.
 */
@Composable
private fun HealthIssueCard(
    issue: GstDataHealthIssue,
    onClick: () -> Unit
) {
    val (badgeBg, badgeColor, icon) = when (issue.severity) {
        ComplianceSeverity.SUCCESS -> Triple(LightGreen, TrendGreen, Icons.Default.CheckCircle)
        ComplianceSeverity.WARNING -> Triple(LightAmber, AmberWarn, Icons.Default.Warning)
        ComplianceSeverity.ERROR -> Triple(LightRed, RedErr, Icons.Default.Error)
        ComplianceSeverity.INFO -> Triple(LightPurple, PrimaryIndigo, Icons.Default.Info)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CardBgWhite,
        border = BorderStroke(1.dp, if (issue.severity == ComplianceSeverity.ERROR) RedErr.copy(alpha = 0.3f) else SubtleBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = issue.isTappable) { onClick() }
            .testTag("issue_card_${issue.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(18.dp).padding(top = 2.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = issue.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = DarkSlate
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = CanvasBg
                        ) {
                            Text(
                                text = issue.category.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MutedSlate,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = issue.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )

                    if (issue.suggestedAction.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Action: ${issue.suggestedAction}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (issue.severity == ComplianceSeverity.ERROR) RedErr else if (issue.severity == ComplianceSeverity.WARNING) AmberWarn else PrimaryIndigo
                        )
                    }
                }
            }

            if (issue.isTappable) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "View Details",
                    tint = MutedSlate,
                    modifier = Modifier.size(20.dp).padding(top = 2.dp)
                )
            }
        }
    }
}

/**
 * Dedicated HSN / SAC Health Card.
 */
@Composable
private fun HsnSacHealthCard(
    hsnHealth: com.example.data.model.HsnSacHealthData,
    onOpenHsnSheet: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardBgWhite,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth().testTag("hsn_sac_health_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Inventory, contentDescription = null, tint = PrimaryIndigo, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("HSN / SAC Data Health", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (hsnHealth.missingHsnInvoiceLinesCount == 0) LightGreen else LightAmber,
                    modifier = Modifier.clickable { onOpenHsnSheet() }
                ) {
                    Text(
                        text = if (hsnHealth.missingHsnInvoiceLinesCount == 0) "100% Mapped" else "${hsnHealth.missingHsnInvoiceLinesCount} Unmapped Lines >",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (hsnHealth.missingHsnInvoiceLinesCount == 0) TrendGreen else AmberWarn,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Total Line Items", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    Text("${hsnHealth.totalInvoiceLines}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("HSN Codes Used", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    Text("${hsnHealth.codesUsedCount} unique", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Missing UQC", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    Text("${hsnHealth.missingUqcCount}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = if (hsnHealth.missingUqcCount > 0) AmberWarn else DarkSlate)
                }
            }
        }
    }
}

/**
 * GSTIN Health Card (Format Valid / Invalid / Missing).
 */
@Composable
private fun GstinHealthCard(
    gstinHealth: com.example.data.model.GstinHealthData,
    onDrillDown: (List<String>, String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardBgWhite,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth().testTag("gstin_health_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("GSTIN Format Validation", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)

                Surface(shape = RoundedCornerShape(10.dp), color = CanvasBg) {
                    Text(
                        text = "Syntax Check Only",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MutedSlate,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Validates statutory 15-character alphanumeric format and state codes. Verification Not Performed.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedSlate
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = LightGreen.copy(alpha = 0.5f),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text("Format Valid", style = MaterialTheme.typography.labelSmall, color = TrendGreen)
                        Text("${gstinHealth.formatValidCount}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = TrendGreen)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (gstinHealth.formatInvalidCount > 0) LightAmber else CanvasBg,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = gstinHealth.formatInvalidCount > 0) {
                            onDrillDown(gstinHealth.invalidGstinInvoices.map { "${it.first} (${it.second})" }, "Invalid GSTIN Invoices")
                        }
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text("Format Invalid", style = MaterialTheme.typography.labelSmall, color = if (gstinHealth.formatInvalidCount > 0) AmberWarn else MutedSlate)
                        Text("${gstinHealth.formatInvalidCount}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = if (gstinHealth.formatInvalidCount > 0) AmberWarn else DarkSlate)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (gstinHealth.missingGstinB2bCount > 0) LightAmber else CanvasBg,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = gstinHealth.missingGstinB2bCount > 0) {
                            onDrillDown(gstinHealth.missingGstinInvoices, "B2B Sales Missing GSTIN")
                        }
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text("Missing GSTIN", style = MaterialTheme.typography.labelSmall, color = if (gstinHealth.missingGstinB2bCount > 0) AmberWarn else MutedSlate)
                        Text("${gstinHealth.missingGstinB2bCount}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = if (gstinHealth.missingGstinB2bCount > 0) AmberWarn else DarkSlate)
                    }
                }
            }
        }
    }
}

/**
 * Place of Supply Health Card.
 */
@Composable
private fun PlaceOfSupplyHealthCard(
    posHealth: com.example.data.model.PlaceOfSupplyHealthData,
    onDrillDown: (List<String>, String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardBgWhite,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth().testTag("pos_health_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Place of Supply Health", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Checks statutory state codes for Table 3.2 and validates IGST vs CGST/SGST consistency.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedSlate
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Interstate Invoices", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    Text("${posHealth.interstateInvoicesCount}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = posHealth.missingPosCount > 0) {
                            onDrillDown(posHealth.missingPosInvoices, "Invoices Missing Place of Supply")
                        }
                ) {
                    Text("Missing State Code", style = MaterialTheme.typography.labelSmall, color = if (posHealth.missingPosCount > 0) AmberWarn else MutedSlate)
                    Text("${posHealth.missingPosCount}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = if (posHealth.missingPosCount > 0) AmberWarn else DarkSlate)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = posHealth.inconsistentSupplyTypeInvoices.isNotEmpty()) {
                            onDrillDown(posHealth.inconsistentSupplyTypeInvoices, "Supply Type & Tax Inconsistencies")
                        }
                ) {
                    Text("Inconsistent Tax", style = MaterialTheme.typography.labelSmall, color = if (posHealth.inconsistentSupplyTypeInvoices.isNotEmpty()) RedErr else MutedSlate)
                    Text("${posHealth.inconsistentSupplyTypeInvoices.size}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = if (posHealth.inconsistentSupplyTypeInvoices.isNotEmpty()) RedErr else DarkSlate)
                }
            }
        }
    }
}

/**
 * Purchase & Input Tax Credit Health Card.
 */
@Composable
private fun PurchaseItcHealthCard(
    data: com.example.data.model.PurchaseItcHealthData,
    currency: String,
    onOpenPurchaseSheet: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardBgWhite,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth().testTag("purchase_itc_health_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.ShoppingCart, contentDescription = null, tint = PrimaryIndigo, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Purchase & ITC Health", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (data.requiresReviewCount > 0) LightAmber else LightGreen,
                    modifier = Modifier.clickable { onOpenPurchaseSheet() }
                ) {
                    Text(
                        text = if (data.requiresReviewCount > 0) "${data.requiresReviewCount} Require Review >" else "All Reviewed >",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (data.requiresReviewCount > 0) AmberWarn else TrendGreen,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Total Purchases", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    Text("${data.totalPurchasesCount} bills", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Input GST", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    Text("$currency ${"%,.0f".format(data.inputGst)}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Eligible ITC", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    Text("$currency ${"%,.0f".format(data.netEligibleItc)}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = TrendGreen)
                }
            }
        }
    }
}

/**
 * Catalogue GST Readiness Card (Future Readiness).
 */
@Composable
private fun CatalogueReadinessCard(
    catalogue: com.example.data.model.CatalogueReadinessData,
    onOpenCatalogueSheet: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardBgWhite,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth().testTag("catalogue_readiness_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Catalogue GST Readiness", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (catalogue.attentionProductsCount == 0) LightGreen else LightAmber,
                    modifier = Modifier.clickable { onOpenCatalogueSheet() }
                ) {
                    Text(
                        text = if (catalogue.attentionProductsCount == 0) "100% Ready" else "${catalogue.attentionProductsCount} Items Need HSN >",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (catalogue.attentionProductsCount == 0) TrendGreen else AmberWarn,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Pre-configures active catalog products so upcoming sales automatically record valid GST and HSN data. (Historical invoice snapshots remain untouched).",
                style = MaterialTheme.typography.bodySmall,
                color = MutedSlate
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Catalogue Size", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    Text("${catalogue.totalCatalogueProducts} items", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Missing HSN", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    Text("${catalogue.missingHsnProducts.size}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = if (catalogue.missingHsnProducts.isNotEmpty()) AmberWarn else DarkSlate)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Missing Unit/UQC", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    Text("${catalogue.missingUqcProducts.size}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                }
            }
        }
    }
}

/**
 * GSTR-2B Informational Card.
 */
@Composable
private fun Gstr2bStatusCard(message: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CanvasBg,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Info, contentDescription = null, tint = MutedSlate, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MutedSlate
            )
        }
    }
}

/**
 * Legacy Data Health Card.
 */
@Composable
private fun LegacyDataHealthCard(
    legacySummary: com.example.data.model.LegacyGstDataSummary,
    currency: String,
    onOpenLegacySheet: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardBgWhite,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth().testTag("legacy_health_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.History, contentDescription = null, tint = PrimaryIndigo, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Legacy Tax Records", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = LightPurple,
                    modifier = Modifier.clickable { onOpenLegacySheet() }
                ) {
                    Text(
                        text = "Inspect ${legacySummary.legacyInvoiceCount} Invoices >",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = PrimaryIndigo,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Historical transactions created prior to V1_CENTRAL tax snapshots are preserved as recorded without artificial tax split.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedSlate
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Legacy Count", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    Text("${legacySummary.legacyInvoiceCount}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Total Sales", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    Text("$currency ${"%,.0f".format(legacySummary.originalSalesValue)}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Preserved Tax", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    Text("$currency ${"%,.0f".format(legacySummary.originalStoredTax)}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                }
            }
        }
    }
}

/**
 * Period Tax Position & Trends Summary Card.
 */
@Composable
private fun PeriodTaxPositionCard(
    trends: List<com.example.data.model.GstTrendItem>,
    currency: String
) {
    if (trends.isEmpty()) return

    val current = trends.first()
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardBgWhite,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth().testTag("period_tax_position_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.TrendingUp, contentDescription = null, tint = PrimaryIndigo, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Period Tax Summary & Net Position", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Taxable Sales", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    Text("$currency ${"%,.0f".format(current.taxableSales)}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Output GST", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    Text("$currency ${"%,.0f".format(current.outputGst)}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Input GST", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    Text("$currency ${"%,.0f".format(current.inputGst)}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkSlate)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Net GST", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    Text("$currency ${"%,.0f".format(current.estimatedNetGst)}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = if (current.estimatedNetGst > 0) PrimaryIndigo else TrendGreen)
                }
            }
        }
    }
}

/**
 * Diagnostic Drill-Down Sheet for viewing affected records.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IssueDrillDownSheet(
    issue: GstDataHealthIssue,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }

    val filteredRecords = remember(issue.affectedRecordIds, searchQuery) {
        if (searchQuery.isBlank()) issue.affectedRecordIds
        else issue.affectedRecordIds.filter { it.contains(searchQuery, ignoreCase = true) }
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = issue.title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Text(
                        text = "${issue.affectedRecordIds.size} affected ${issue.affectedRecordType.lowercase()} records",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CardBgWhite,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(text = issue.description, style = MaterialTheme.typography.bodySmall, color = DarkSlate)
                    if (issue.suggestedAction.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Suggested Action: ${issue.suggestedAction}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PrimaryIndigo
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search affected records...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MutedSlate) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredRecords) { recordId ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CardBgWhite,
                        border = BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Receipt, contentDescription = null, tint = PrimaryIndigo, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = recordId,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = DarkSlate
                                )
                            }

                            Surface(shape = RoundedCornerShape(6.dp), color = CanvasBg) {
                                Text(
                                    text = "Requires Review",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = AmberWarn,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
 * Modal Catalogue Readiness Sheet for inspecting catalog items missing GST metadata.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CatalogueReadinessSheet(
    catalogue: com.example.data.model.CatalogueReadinessData,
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
                    Text(
                        text = "Catalogue GST Configuration",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Text(
                        text = "${catalogue.attentionProductsCount} products need statutory HSN/SAC or rate",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = LightIndigoBg,
                border = BorderStroke(1.dp, PrimaryIndigo.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = PrimaryIndigo, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Adding HSN/SAC codes in the catalog ensures future POS transactions automatically include proper tax metadata. Existing finalized invoices remain untouched.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkSlate
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(catalogue.missingHsnProducts) { product ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CardBgWhite,
                        border = BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = product.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = DarkSlate
                                )
                                Text(
                                    text = "Category: ${product.category} • SKU: ${product.sku}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSlate
                                )
                            }

                            Surface(shape = RoundedCornerShape(6.dp), color = LightAmber) {
                                Text(
                                    text = "Missing HSN",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = AmberWarn,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val LightIndigoBg = Color(0xFFEEF2FF)

@Composable
private fun CompactAnalyticsCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconColor: Color,
    actionText: String = "View >",
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CardBgWhite,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = iconColor.copy(alpha = 0.1f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = actionText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = PrimaryIndigo,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StatutoryReportReconciliationSheet(
    reconciliationList: List<GstReconciliationItem>,
    isReconciled: Boolean,
    currency: String,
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isReconciled) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (isReconciled) TrendGreen else RedErr,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Report Reconciliation",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            StatutoryReportReconciliationCard(
                reconciliationList = reconciliationList,
                isReconciled = isReconciled,
                currency = currency
            )
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiagnosticsSheet(
    issues: List<GstDataHealthIssue>,
    selectedFilter: String,
    onSelectFilter: (String) -> Unit,
    onSelectIssue: (GstDataHealthIssue) -> Unit,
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
                Text(
                    text = "Compliance Checks & Diagnostics",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = DarkSlate
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "ALL" to "All",
                    "ERRORS" to "Errors",
                    "WARNINGS" to "Warnings",
                    "PASSED" to "Passed"
                ).forEach { (key, label) ->
                    val isSelected = selectedFilter == key
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isSelected) PrimaryIndigo else CardBgWhite,
                        border = BorderStroke(1.dp, if (isSelected) PrimaryIndigo else SubtleBorder),
                        modifier = Modifier.clickable { onSelectFilter(key) }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isSelected) Color.White else DarkSlate,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val filtered = remember(issues, selectedFilter) {
                when (selectedFilter) {
                    "ERRORS" -> issues.filter { it.severity == ComplianceSeverity.ERROR }
                    "WARNINGS" -> issues.filter { it.severity == ComplianceSeverity.WARNING }
                    "PASSED" -> issues.filter { it.severity == ComplianceSeverity.SUCCESS }
                    else -> issues
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered) { issue ->
                    HealthIssueCard(
                        issue = issue,
                        onClick = { onSelectIssue(issue) }
                    )
                }
            }
        }
    }
}
