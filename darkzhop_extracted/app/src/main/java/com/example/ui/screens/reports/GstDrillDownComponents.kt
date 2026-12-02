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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.example.data.export.GstExporter
import com.example.data.model.B2BCustomerSummaryRow
import com.example.data.model.B2CDailySummaryRow
import com.example.data.model.ComplianceCheckItem
import com.example.data.model.ComplianceSeverity
import com.example.data.model.GstAnalyticsData
import com.example.data.model.GstSummaryData
import com.example.data.model.Gstr1Data
import com.example.data.model.Gstr3bData
import com.example.data.model.HsnSacSummaryRow
import com.example.data.model.ItcEligibilityCategory
import com.example.data.model.PurchaseEntity
import com.example.data.model.SaleWithItems
import com.example.data.model.StoreSettingsEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
 * Screen 20: Export GST Report Modal Dialog
 */
@Composable
fun ExportGstReportDialog(
    dateRangeLabel: String,
    gstSummaryData: GstSummaryData? = null,
    gstr1Data: Gstr1Data? = null,
    gstr3bData: Gstr3bData? = null,
    gstAnalyticsData: GstAnalyticsData? = null,
    storeSettings: StoreSettingsEntity? = null,
    onDismiss: () -> Unit,
    onExportSuccess: (String) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var selectedReportType by remember { mutableStateOf("GSTR-1 Preparation Report") }
    var selectedFormat by remember { mutableStateOf("Excel (.xlsx)") }
    var isExporting by remember { mutableStateOf(false) }
    var exportResultState by remember { mutableStateOf<GstExporter.ExportResult?>(null) }

    val reportOptions = listOf(
        "GSTR-1 Preparation Report",
        "GST Summary Report",
        "GSTR-3B Preparation Report",
        "GST Compliance & Data Health Report",
        "HSN / SAC Tax Report"
    )

    val formatOptions = listOf("PDF", "Excel (.xlsx)", "CSV")

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = CardBgWhite,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("export_gst_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Icon
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(PrimaryIndigo.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.FileDownload,
                        contentDescription = "Export Report",
                        tint = PrimaryIndigo,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Export GST Report",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = DarkSlate
                )

                Text(
                    text = "Generate and export reports for filing or sharing with your accountant.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Report Type Selector
                Text(
                    text = "REPORT TYPE",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MutedSlate,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
                reportOptions.forEach { type ->
                    val isSelected = selectedReportType == type
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) PrimaryIndigo.copy(alpha = 0.08f) else CanvasBg)
                            .border(
                                1.dp,
                                if (isSelected) PrimaryIndigo else SubtleBorder,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { selectedReportType = type }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = type,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (isSelected) PrimaryIndigo else DarkSlate
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = PrimaryIndigo,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Date Range Label
                Text(
                    text = "DATE RANGE",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MutedSlate,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(CanvasBg)
                        .border(1.dp, SubtleBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(text = dateRangeLabel, style = MaterialTheme.typography.bodyMedium, color = DarkSlate)
                }

                Spacer(modifier = Modifier.height(12.dp))

                // File Format Selector
                Text(
                    text = "BUSINESS FORMAT",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MutedSlate,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    formatOptions.forEach { fmt ->
                        val isSelected = selectedFormat == fmt
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) PrimaryIndigo else CanvasBg)
                                .border(1.dp, if (isSelected) PrimaryIndigo else SubtleBorder, RoundedCornerShape(8.dp))
                                .clickable { selectedFormat = fmt }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = fmt,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isSelected) Color.White else DarkSlate
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Advanced Technical Export
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedFormat = "JSON (Technical)" },
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Advanced: JSON Export",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selectedFormat == "JSON (Technical)") FontWeight.Bold else FontWeight.Normal
                        ),
                        color = if (selectedFormat == "JSON (Technical)") PrimaryIndigo else MutedSlate
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (exportResultState != null) {
                    val result = exportResultState!!
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(TrendGreen.copy(alpha = 0.1f))
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Report Ready: ${result.fileName}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = TrendGreen
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    try {
                                        context.startActivity(GstExporter.createShareIntent(context, result))
                                    } catch (e: Exception) {
                                        onExportSuccess("Exported ${result.fileName}")
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo)
                            ) {
                                Text("Share", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = {
                                    try {
                                        context.startActivity(GstExporter.createOpenIntent(context, result))
                                    } catch (e: Exception) {
                                        onExportSuccess("Exported ${result.fileName}")
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Open", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Action Buttons
                Button(
                    onClick = {
                        isExporting = true
                        coroutineScope.launch(Dispatchers.IO) {
                            val store = GstExporter.StoreBusinessDetails.fromSettings(storeSettings)
                            val summary = gstSummaryData ?: com.example.data.repository.GstReportEngine.compileGstSummary(
                                periodLabel = dateRangeLabel,
                                startTime = 0L,
                                endTime = System.currentTimeMillis(),
                                salesWithItems = emptyList(),
                                purchases = emptyList(),
                                creditDebitNotes = emptyList()
                            )
                            val gstr1 = gstr1Data ?: com.example.data.repository.GstReportEngine.compileGstr1(
                                periodLabel = dateRangeLabel,
                                startTime = 0L,
                                endTime = System.currentTimeMillis(),
                                salesWithItems = emptyList(),
                                creditDebitNotes = emptyList()
                            )
                            val gstr3b = gstr3bData ?: com.example.data.repository.GstReportEngine.compileGstr3b(
                                periodLabel = dateRangeLabel,
                                startTime = 0L,
                                endTime = System.currentTimeMillis(),
                                salesWithItems = emptyList(),
                                purchases = emptyList(),
                                creditDebitNotes = emptyList()
                            )
                            val analytics = gstAnalyticsData ?: com.example.data.repository.GstReportEngine.compileGstAnalytics(
                                periodLabel = dateRangeLabel,
                                startTime = 0L,
                                endTime = System.currentTimeMillis(),
                                salesWithItems = emptyList(),
                                purchases = emptyList(),
                                creditDebitNotes = emptyList()
                            )

                            val res = when {
                                selectedReportType.contains("GSTR-1") -> when (selectedFormat) {
                                    "PDF" -> GstExporter.exportGstr1Pdf(context, gstr1, store)
                                    "CSV" -> GstExporter.exportGstr1CsvFile(context, gstr1)
                                    "JSON (Technical)" -> GstExporter.exportGstr1CsvFile(context, gstr1)
                                    else -> GstExporter.exportGstr1Xlsx(context, gstr1, store)
                                }
                                selectedReportType.contains("GSTR-3B") -> when (selectedFormat) {
                                    "PDF" -> GstExporter.exportGstr3bPdf(context, gstr3b, store)
                                    "CSV" -> GstExporter.exportGstr3bCsvFile(context, gstr3b)
                                    "JSON (Technical)" -> GstExporter.exportGstr3bCsvFile(context, gstr3b)
                                    else -> GstExporter.exportGstr3bXlsx(context, gstr3b, store)
                                }
                                selectedReportType.contains("Health") -> when (selectedFormat) {
                                    "PDF" -> GstExporter.exportDataHealthPdf(context, analytics, store)
                                    "CSV" -> GstExporter.exportDataHealthCsvFile(context, analytics)
                                    "JSON (Technical)" -> GstExporter.exportDataHealthJsonFile(context, analytics)
                                    else -> GstExporter.exportDataHealthXlsx(context, analytics, store)
                                }
                                selectedReportType.contains("HSN") -> when (selectedFormat) {
                                    "PDF" -> GstExporter.exportHsnSacPdf(context, gstr1, store)
                                    "CSV" -> GstExporter.exportGstr1CsvFile(context, gstr1)
                                    "JSON (Technical)" -> GstExporter.exportGstr1CsvFile(context, gstr1)
                                    else -> GstExporter.exportHsnSacXlsx(context, gstr1, store)
                                }
                                else -> when (selectedFormat) { // GST Summary
                                    "PDF" -> GstExporter.exportGstSummaryPdf(context, summary, store)
                                    "CSV" -> GstExporter.exportGstSummaryCsvFile(context, summary)
                                    "JSON (Technical)" -> GstExporter.exportGstSummaryCsvFile(context, summary)
                                    else -> GstExporter.exportSummaryXlsx(context, summary, store)
                                }
                            }

                            withContext(Dispatchers.Main) {
                                isExporting = false
                                exportResultState = res
                                onExportSuccess("${res.reportType.title} exported as ${res.fileName}")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("confirm_export_btn"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo),
                    enabled = !isExporting
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text(
                            text = "Generate Report (${selectedFormat.substringBefore(" ")})",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "Close", color = MutedSlate)
                }
            }
        }
    }
}


/**
 * Screen 11 & Screen 12: HSN/SAC Details Sheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HsnDetailSheet(
    currency: String,
    hsnRows: List<HsnSacSummaryRow>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var selectedRow by remember { mutableStateOf<HsnSacSummaryRow?>(null) }

    val filteredRows = hsnRows.filter {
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
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedRow != null) {
                        IconButton(onClick = { selectedRow = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                    Column {
                        Text(
                            text = if (selectedRow != null) "HSN: ${selectedRow!!.hsnSac}" else "HSN/SAC Details",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = DarkSlate
                        )
                        Text(
                            text = if (selectedRow != null) selectedRow!!.description else "${hsnRows.size} distinct tax classifications",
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

            if (selectedRow == null) {
                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search HSN/SAC or description...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MutedSlate) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredRows) { row ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CardBgWhite,
                            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedRow = row }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(
                                                    if (row.isMissingHsn) AmberWarn.copy(alpha = 0.15f)
                                                    else PrimaryIndigo.copy(alpha = 0.1f)
                                                )
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = row.hsnSac,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (row.isMissingHsn) AmberWarn else PrimaryIndigo
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "${row.gstRate}% GST",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedSlate
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = row.description,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = DarkSlate,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${row.totalQuantity} ${row.uqc} · ${row.invoiceCount} invoices",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedSlate
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "$currency ${"%,.2f".format(row.taxableValue)}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = DarkSlate
                                    )
                                    Text(
                                        text = "GST: $currency ${"%,.2f".format(row.totalGst)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TrendGreen
                                    )
                                }

                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MutedSlate
                                )
                            }
                        }
                    }
                }
            } else {
                // Screen 12: Specific HSN Details View
                val detail = selectedRow!!
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 16.dp)
                ) {
                    // Summary Card
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CardBgWhite,
                        border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Taxable Value", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                    Text(
                                        "$currency ${"%,.2f".format(detail.taxableValue)}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = DarkSlate
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("GST Amount", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                    Text(
                                        "$currency ${"%,.2f".format(detail.totalGst)}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = TrendGreen
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            androidx.compose.material3.HorizontalDivider(color = SubtleBorder)
                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Total Quantity", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                    Text("${detail.totalQuantity} ${detail.uqc}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                }
                                Column {
                                    Text("CGST", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                    Text("$currency ${"%,.2f".format(detail.cgstAmount)}", style = MaterialTheme.typography.bodyMedium)
                                }
                                Column {
                                    Text("SGST", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                    Text("$currency ${"%,.2f".format(detail.sgstAmount)}", style = MaterialTheme.typography.bodyMedium)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("IGST", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                                    Text("$currency ${"%,.2f".format(detail.igstAmount)}", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Transactions & Statutory Snapshot",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CardBgWhite,
                        border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Statutory Summary Prepared",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = DarkSlate
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Aggregated across ${detail.invoiceCount} finalized sales invoices in this reporting window. All values are immutable finalized ledger snapshots.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSlate
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Screen 13: B2B Customers Sheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun B2BCustomersSheet(
    currency: String,
    customerRows: List<B2BCustomerSummaryRow>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }

    val filtered = customerRows.filter {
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "B2B Customers",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Text(
                        text = "${customerRows.size} registered business recipients",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search customer or GSTIN...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MutedSlate) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No B2B invoices found for the current period.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSlate
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered) { row ->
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(PrimaryIndigo.copy(alpha = 0.1f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = row.customerName.take(1).uppercase(),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = PrimaryIndigo
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = row.customerName,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = DarkSlate
                                        )
                                        Text(
                                            text = row.customerGstin,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedSlate
                                        )
                                        Text(
                                            text = "${row.invoiceCount} invoices",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PrimaryIndigo
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "$currency ${"%,.2f".format(row.totalAmount)}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = DarkSlate
                                    )
                                    Text(
                                        text = "Tax: $currency ${"%,.2f".format(row.totalGst)}",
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
    }
}

/**
 * Screen 14: B2C Summary Sheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun B2CDailySheet(
    currency: String,
    dailyRows: List<B2CDailySummaryRow>,
    totalB2cSales: Double,
    totalB2cGst: Double,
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
                        text = "B2C Sales Summary",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Text(
                        text = "Unregistered retail customer transactions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Metrics Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CardBgWhite,
                border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Total B2C Sales", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                        Text(
                            "$currency ${"%,.2f".format(totalB2cSales)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = DarkSlate
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Output GST", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                        Text(
                            "$currency ${"%,.2f".format(totalB2cGst)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TrendGreen
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Daily Breakdown",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = DarkSlate
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(dailyRows) { row ->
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
                                    text = row.dateLabel,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = DarkSlate
                                )
                                Text(
                                    text = "${row.invoiceCount} retail sales",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedSlate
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
}

/**
 * Screen 15 & 16: Purchase Details & ITC Eligibility Sheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseItcSheet(
    currency: String,
    purchases: List<PurchaseEntity>,
    onDismiss: () -> Unit,
    onOpenRecordPurchase: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val validPurchases = purchases.filter { it.status != "CANCELLED" }
    val totalPurchases = validPurchases.sumOf { it.totalAmount }
    val totalTax = validPurchases.sumOf { it.totalTax }
    val eligibleItc = validPurchases.filter { it.itcEligibility == ItcEligibilityCategory.ELIGIBLE.name }.sumOf { it.totalTax }
    val ineligibleItc = validPurchases.filter { it.itcEligibility == ItcEligibilityCategory.INELIGIBLE.name }.sumOf { it.totalTax }
    val blockedItc = validPurchases.filter { it.itcEligibility == ItcEligibilityCategory.BLOCKED.name }.sumOf { it.totalTax }
    val reversedItc = validPurchases.filter { it.itcEligibility == ItcEligibilityCategory.REVERSED.name }.sumOf { it.totalTax }
    val reviewItc = validPurchases.filter { it.itcEligibility == ItcEligibilityCategory.REQUIRES_REVIEW.name }.sumOf { it.totalTax }
    val netEligibleItc = (eligibleItc - reversedItc).coerceAtLeast(0.0)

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Purchase Details & ITC",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Text(
                        text = "Input Tax Credit claims & supplier invoices",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Stat Cards Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CardBgWhite,
                    border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Total Purchases", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "$currency ${"%,.2f".format(totalPurchases)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = DarkSlate
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CardBgWhite,
                    border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Net Eligible ITC", style = MaterialTheme.typography.labelSmall, color = TrendGreen)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "$currency ${"%,.2f".format(netEligibleItc)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = TrendGreen
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ITC Classification Breakdown
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CardBgWhite,
                border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ITC ELIGIBILITY BREAKDOWN",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MutedSlate
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Gross Input Tax on Purchases", style = MaterialTheme.typography.bodySmall, color = DarkSlate)
                        Text("$currency ${"%,.2f".format(totalTax)}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Eligible ITC (Claimable)", style = MaterialTheme.typography.bodySmall, color = TrendGreen)
                        Text("$currency ${"%,.2f".format(eligibleItc)}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = TrendGreen)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Ineligible ITC", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                        Text("$currency ${"%,.2f".format(ineligibleItc)}", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Blocked ITC (Sec 17(5))", style = MaterialTheme.typography.bodySmall, color = RedErr)
                        Text("$currency ${"%,.2f".format(blockedItc)}", style = MaterialTheme.typography.bodySmall, color = RedErr)
                    }
                    if (reversedItc > 0) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("ITC Reversed (Rules 42/43)", style = MaterialTheme.typography.bodySmall, color = RedErr)
                            Text("- $currency ${"%,.2f".format(reversedItc)}", style = MaterialTheme.typography.bodySmall, color = RedErr)
                        }
                    }
                    if (reviewItc > 0) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Requires Review", style = MaterialTheme.typography.bodySmall, color = AmberWarn)
                            Text("$currency ${"%,.2f".format(reviewItc)}", style = MaterialTheme.typography.bodySmall, color = AmberWarn)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recorded Purchases (${validPurchases.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = DarkSlate
                )
                Button(
                    onClick = onOpenRecordPurchase,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Purchase", style = MaterialTheme.typography.labelSmall)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (validPurchases.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CardBgWhite,
                    border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No purchase records found",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = DarkSlate
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Record purchase invoices to claim Input Tax Credit and reconcile GSTR-3B.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(validPurchases) { p ->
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
                                        Text(
                                            text = p.supplierName,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = DarkSlate
                                        )
                                        Text(
                                            text = "Bill #${p.purchaseNumber} · ${p.supplierGstin}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedSlate
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "$currency ${"%,.2f".format(p.totalAmount)}",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = DarkSlate
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(
                                                    when (p.itcEligibility) {
                                                        ItcEligibilityCategory.ELIGIBLE.name -> TrendGreen.copy(alpha = 0.12f)
                                                        ItcEligibilityCategory.BLOCKED.name -> RedErr.copy(alpha = 0.12f)
                                                        else -> AmberWarn.copy(alpha = 0.12f)
                                                    }
                                                )
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = p.itcEligibility,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = when (p.itcEligibility) {
                                                    ItcEligibilityCategory.ELIGIBLE.name -> TrendGreen
                                                    ItcEligibilityCategory.BLOCKED.name -> RedErr
                                                    else -> AmberWarn
                                                }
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
    }
}

/**
 * Record Purchase Dialog for real purchase invoice entry
 */
@Composable
fun RecordPurchaseDialog(
    onDismiss: () -> Unit,
    onSavePurchase: (PurchaseEntity) -> Unit
) {
    var supplierName by remember { mutableStateOf("") }
    var supplierGstin by remember { mutableStateOf("") }
    var invoiceNumber by remember { mutableStateOf("") }
    var taxableAmountText by remember { mutableStateOf("") }
    var gstRateText by remember { mutableStateOf("5") }
    var selectedItc by remember { mutableStateOf(ItcEligibilityCategory.ELIGIBLE.name) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CardBgWhite,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Record Purchase Invoice",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DarkSlate
                )

                OutlinedTextField(
                    value = supplierName,
                    onValueChange = { supplierName = it },
                    label = { Text("Supplier Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = supplierGstin,
                    onValueChange = { supplierGstin = it.uppercase() },
                    label = { Text("Supplier GSTIN") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = invoiceNumber,
                    onValueChange = { invoiceNumber = it },
                    label = { Text("Supplier Invoice #") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = taxableAmountText,
                        onValueChange = { taxableAmountText = it },
                        label = { Text("Taxable Amount (₹)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = gstRateText,
                        onValueChange = { gstRateText = it },
                        label = { Text("GST Rate %") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }

                Text(
                    text = "ITC ELIGIBILITY",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MutedSlate
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        ItcEligibilityCategory.ELIGIBLE.name,
                        ItcEligibilityCategory.INELIGIBLE.name,
                        ItcEligibilityCategory.BLOCKED.name
                    ).forEach { cat ->
                        val isSelected = selectedItc == cat
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) PrimaryIndigo else CanvasBg)
                                .clickable { selectedItc = cat }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cat.take(4),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isSelected) Color.White else DarkSlate
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }

                    Button(
                        onClick = {
                            val taxable = taxableAmountText.toDoubleOrNull() ?: 0.0
                            val rate = gstRateText.toDoubleOrNull() ?: 5.0
                            val tax = taxable * (rate / 100.0)
                            val cgst = tax / 2.0
                            val sgst = tax / 2.0
                            val entity = PurchaseEntity(
                                purchaseNumber = invoiceNumber.ifBlank { "PUR-${System.currentTimeMillis() % 100000}" },
                                supplierName = supplierName.ifBlank { "Standard Vendor" },
                                supplierGstin = supplierGstin,
                                invoiceDate = System.currentTimeMillis(),
                                postingDate = System.currentTimeMillis(),
                                taxableAmount = taxable,
                                cgstAmount = cgst,
                                sgstAmount = sgst,
                                igstAmount = 0.0,
                                cessAmount = 0.0,
                                totalTax = tax,
                                totalAmount = taxable + tax,
                                itcEligibility = selectedItc,
                                status = "FINALIZED"
                            )
                            onSavePurchase(entity)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save Bill")
                    }
                }
            }
        }
    }
}

/**
 * Legacy Invoices Inspection Sheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegacyInvoicesSheet(
    currency: String,
    legacySales: List<SaleWithItems>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())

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
                        text = "Legacy Tax Invoices",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = DarkSlate
                    )
                    Text(
                        text = "${legacySales.size} historical invoices preserved without fabricated data",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = AmberWarn.copy(alpha = 0.1f),
                border = androidx.compose.foundation.BorderStroke(1.dp, AmberWarn.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = AmberWarn, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Detailed line-level GST classifications (HSN/SAC, CGST, SGST, IGST) are unavailable for these historical invoices. Original totals and tax amounts are preserved exactly as recorded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkSlate
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(legacySales) { item ->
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
                                    text = "${item.items.size} items · Status: ${item.sale.taxDataCompleteness}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberWarn
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "$currency ${"%,.2f".format(item.sale.totalAmount)}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = DarkSlate
                                )
                                Text(
                                    text = "Tax: $currency ${"%,.2f".format(item.sale.taxAmount)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSlate
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
