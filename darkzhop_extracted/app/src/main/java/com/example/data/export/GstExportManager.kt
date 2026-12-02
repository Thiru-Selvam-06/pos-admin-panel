package com.example.data.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Central orchestrator for GST business report exports.
 * Coordinates generation of PDF, Excel (.xlsx), CSV, and JSON formats from immutable domain models.
 */
object GstExportManager {

    /**
     * Executes report export in background thread and prepares shareable content URI.
     */
    suspend fun exportReport(
        context: Context,
        exportType: GstExportType,
        exportFormat: GstExportFormat,
        profile: GstBusinessProfile,
        summaryData: GstSummaryData?,
        gstr1Data: Gstr1Data?,
        gstr3bData: Gstr3bData?,
        analyticsData: GstAnalyticsData?
    ): GstExportResult = withContext(Dispatchers.IO) {
        val exportDir = File(context.cacheDir, "gst_exports").apply {
            if (!exists()) mkdirs()
        }

        val periodLabel = summaryData?.periodLabel
            ?: gstr1Data?.periodLabel
            ?: gstr3bData?.periodLabel
            ?: analyticsData?.periodLabel
            ?: "Current_Period"

        val sanitizedPeriod = periodLabel
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')

        val fileName = "${exportType.defaultPrefix}_$sanitizedPeriod.${exportFormat.extension}"
        val targetFile = File(exportDir, fileName)
        if (targetFile.exists()) {
            targetFile.delete()
        }

        var recordCount = 0

        when (exportType) {
            GstExportType.GST_SUMMARY -> {
                val data = summaryData ?: throw IllegalArgumentException("GST Summary data is not available")
                recordCount = data.b2bInvoiceCount + data.b2cInvoiceCount
                when (exportFormat) {
                    GstExportFormat.PDF -> GstPdfExporter.generateGstSummaryPdf(data, profile, targetFile)
                    GstExportFormat.EXCEL -> GstXlsxExporter.generateGstSummaryXlsx(data, profile, targetFile)
                    GstExportFormat.CSV -> GstCsvExporter.generateGstSummaryCsv(data, profile, targetFile)
                    GstExportFormat.JSON -> GstJsonExporter.generateGstSummaryJson(data, profile, targetFile)
                }
            }

            GstExportType.GSTR_1, GstExportType.HSN_SAC, GstExportType.B2B, GstExportType.B2C -> {
                val data = gstr1Data ?: throw IllegalArgumentException("GSTR-1 data is not available")
                recordCount = data.totalInvoices
                when (exportFormat) {
                    GstExportFormat.PDF -> GstPdfExporter.generateGstr1Pdf(data, profile, targetFile)
                    GstExportFormat.EXCEL -> GstXlsxExporter.generateGstr1Xlsx(data, profile, targetFile)
                    GstExportFormat.CSV -> GstCsvExporter.generateGstr1Csv(data, profile, targetFile)
                    GstExportFormat.JSON -> GstJsonExporter.generateGstr1Json(data, profile, targetFile)
                }
            }

            GstExportType.GSTR_3B, GstExportType.PURCHASE_ITC -> {
                val data = gstr3bData ?: throw IllegalArgumentException("GSTR-3B data is not available")
                recordCount = data.itcData.totalPurchaseRecordsCount
                when (exportFormat) {
                    GstExportFormat.PDF -> GstPdfExporter.generateGstr3bPdf(data, profile, targetFile)
                    GstExportFormat.EXCEL -> GstXlsxExporter.generateGstr3bXlsx(data, profile, targetFile)
                    GstExportFormat.CSV -> GstCsvExporter.generateGstr3bCsv(data, profile, targetFile)
                    GstExportFormat.JSON -> GstJsonExporter.generateGstr3bJson(data, profile, targetFile)
                }
            }

            GstExportType.COMPLIANCE_HEALTH -> {
                val data = analyticsData ?: throw IllegalArgumentException("Data Health data is not available")
                recordCount = data.issues.size
                when (exportFormat) {
                    GstExportFormat.PDF -> GstPdfExporter.generateComplianceHealthPdf(data, profile, targetFile)
                    GstExportFormat.EXCEL -> GstXlsxExporter.generateComplianceHealthXlsx(data, profile, targetFile)
                    GstExportFormat.CSV -> GstCsvExporter.generateComplianceHealthCsv(data, profile, targetFile)
                    GstExportFormat.JSON -> GstJsonExporter.generateComplianceHealthJson(data, profile, targetFile)
                }
            }
        }

        val uri = try {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                targetFile
            )
        } catch (e: Exception) {
            Uri.fromFile(targetFile)
        }

        GstExportResult(
            file = targetFile,
            uri = uri,
            fileName = fileName,
            mimeType = exportFormat.mimeType,
            sizeBytes = targetFile.length(),
            recordCount = recordCount,
            message = "Exported ${exportType.displayName} in ${exportFormat.label} successfully ($fileName)"
        )
    }

    /**
     * Creates an Android Share Intent with appropriate permissions.
     */
    fun createShareIntent(context: Context, result: GstExportResult): Intent {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = result.mimeType
            result.uri?.let { putExtra(Intent.EXTRA_STREAM, it) }
            putExtra(Intent.EXTRA_SUBJECT, result.fileName)
            putExtra(Intent.EXTRA_TEXT, "GST Business Report: ${result.fileName}\nPrepared from POS records.")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(shareIntent, "Share ${result.fileName}")
    }

    /**
     * Creates an Android View/Open Intent.
     */
    fun createViewIntent(context: Context, result: GstExportResult): Intent {
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(result.uri, result.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
