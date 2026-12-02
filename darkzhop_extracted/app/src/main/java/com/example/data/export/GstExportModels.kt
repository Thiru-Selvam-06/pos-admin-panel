package com.example.data.export

import android.net.Uri
import java.io.File

/**
 * Supported GST report export formats.
 */
enum class GstExportFormat(
    val label: String,
    val extension: String,
    val mimeType: String,
    val isPrimary: Boolean = true
) {
    PDF(
        label = "PDF Document",
        extension = "pdf",
        mimeType = "application/pdf",
        isPrimary = true
    ),
    EXCEL(
        label = "Excel (.xlsx)",
        extension = "xlsx",
        mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        isPrimary = true
    ),
    CSV(
        label = "CSV File",
        extension = "csv",
        mimeType = "text/csv",
        isPrimary = true
    ),
    JSON(
        label = "JSON (Technical)",
        extension = "json",
        mimeType = "application/json",
        isPrimary = false
    );

    companion object {
        fun fromLabel(label: String): GstExportFormat {
            return entries.find { it.label.equals(label, ignoreCase = true) }
                ?: entries.find { label.contains(it.extension, ignoreCase = true) }
                ?: PDF
        }
    }
}

/**
 * Report types available for export.
 */
enum class GstExportType(
    val displayName: String,
    val defaultPrefix: String
) {
    GST_SUMMARY(
        displayName = "GST Summary Report",
        defaultPrefix = "GST_Summary"
    ),
    GSTR_1(
        displayName = "GSTR-1 Preparation Report",
        defaultPrefix = "GSTR1_Preparation"
    ),
    GSTR_3B(
        displayName = "GSTR-3B Preparation Report",
        defaultPrefix = "GSTR3B_Preparation"
    ),
    HSN_SAC(
        displayName = "HSN/SAC Detailed Report",
        defaultPrefix = "HSN_SAC_Report"
    ),
    B2B(
        displayName = "B2B Registered Supplies Report",
        defaultPrefix = "B2B_Supplies_Report"
    ),
    B2C(
        displayName = "B2C Supplies Report",
        defaultPrefix = "B2C_Supplies_Report"
    ),
    PURCHASE_ITC(
        displayName = "Purchase & ITC Ledger Report",
        defaultPrefix = "Purchase_ITC_Report"
    ),
    COMPLIANCE_HEALTH(
        displayName = "GST Compliance & Data Health Report",
        defaultPrefix = "GST_Data_Health"
    );

    companion object {
        fun fromDisplayName(name: String): GstExportType {
            return entries.find { it.displayName.equals(name, ignoreCase = true) }
                ?: entries.find { name.contains(it.name, ignoreCase = true) }
                ?: GST_SUMMARY
        }
    }
}

/**
 * Business details to embed in export headers.
 */
data class GstBusinessProfile(
    val businessName: String = "My POS Store",
    val gstin: String = "",
    val address: String = "",
    val phone: String = "",
    val currencySymbol: String = "₹"
)

/**
 * Export execution result metadata.
 */
data class GstExportResult(
    val file: File,
    val uri: Uri?,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val recordCount: Int,
    val message: String
)
