package com.example.data.export

import com.example.data.model.*
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Standard RFC 4180 CSV Generator with UTF-8 BOM for GST & Tax Reports.
 */
object GstCsvExporter {

    private const val UTF8_BOM = "\uFEFF"

    fun generateGstSummaryCsv(
        data: GstSummaryData,
        profile: GstBusinessProfile,
        targetFile: File
    ) {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)

        appendBusinessHeader(sb, profile, "GST Summary Report", data.periodLabel, data.dateRangeLabel)

        sb.append("OUTWARD TAX BREAKDOWN (SALES)\n")
        sb.append(escape("Metric")).append(",").append(escape("Amount")).append("\n")
        sb.append(escape("Total Outward Supplies (Turnover)")).append(",").append(formatNum(data.totalSales)).append("\n")
        sb.append(escape("Taxable Sales (Net of Notes)")).append(",").append(formatNum(data.taxableSales)).append("\n")
        sb.append(escape("B2B Registered Sales")).append(",").append(formatNum(data.b2bSales)).append("\n")
        sb.append(escape("B2C Consumer Sales")).append(",").append(formatNum(data.b2cSales)).append("\n")
        sb.append(escape("Central Tax (CGST)")).append(",").append(formatNum(data.cgstAmount)).append("\n")
        sb.append(escape("State/UT Tax (SGST/UTGST)")).append(",").append(formatNum(data.sgstUtgstAmount)).append("\n")
        sb.append(escape("Integrated Tax (IGST)")).append(",").append(formatNum(data.igstAmount)).append("\n")
        sb.append(escape("Cess")).append(",").append(formatNum(data.cessAmount)).append("\n")
        sb.append(escape("Total Output GST")).append(",").append(formatNum(data.totalOutputGst)).append("\n\n")

        sb.append("INPUT TAX CREDIT (PURCHASES)\n")
        sb.append(escape("Metric")).append(",").append(escape("Amount")).append("\n")
        sb.append(escape("Total Purchases Recorded")).append(",").append(formatNum(data.totalPurchases)).append("\n")
        sb.append(escape("Total Input GST (Gross)")).append(",").append(formatNum(data.inputGst)).append("\n")
        sb.append(escape("Eligible ITC Claimed")).append(",").append(formatNum(data.eligibleItc)).append("\n")
        sb.append(escape("Ineligible / Blocked ITC Sec 17(5)")).append(",").append(formatNum(data.ineligibleItc)).append("\n")
        sb.append(escape("ITC Reversed")).append(",").append(formatNum(data.itcReversed)).append("\n")
        sb.append(escape("Net Eligible ITC Available")).append(",").append(formatNum(data.netEligibleItc)).append("\n\n")

        sb.append("NET ESTIMATED TAX POSITION\n")
        sb.append(escape("Estimated Net GST Payable (Cash)")).append(",").append(formatNum(data.estimatedNetGst)).append("\n\n")

        if (data.taxRateBreakdown.isNotEmpty()) {
            sb.append("TAX RATE BREAKDOWN\n")
            sb.append(escape("Rate %")).append(",")
                .append(escape("Invoices")).append(",")
                .append(escape("Taxable Value")).append(",")
                .append(escape("CGST")).append(",")
                .append(escape("SGST")).append(",")
                .append(escape("IGST")).append(",")
                .append(escape("Cess")).append(",")
                .append(escape("Total Tax")).append("\n")

            data.taxRateBreakdown.forEach { r ->
                sb.append(escape("${r.ratePercentage}%")).append(",")
                    .append(r.invoiceCount).append(",")
                    .append(formatNum(r.taxableValue)).append(",")
                    .append(formatNum(r.cgstAmount)).append(",")
                    .append(formatNum(r.sgstAmount)).append(",")
                    .append(formatNum(r.igstAmount)).append(",")
                    .append(formatNum(r.cessAmount)).append(",")
                    .append(formatNum(r.taxAmount)).append("\n")
            }
            sb.append("\n")
        }

        if (data.hsnSacSummary.isNotEmpty()) {
            sb.append("HSN/SAC SUMMARY\n")
            sb.append(escape("HSN/SAC")).append(",")
                .append(escape("Description")).append(",")
                .append(escape("UQC")).append(",")
                .append(escape("Total Qty")).append(",")
                .append(escape("Taxable Value")).append(",")
                .append(escape("Total GST")).append("\n")

            data.hsnSacSummary.forEach { h ->
                sb.append(escape(h.hsnSac)).append(",")
                    .append(escape(h.description)).append(",")
                    .append(escape(h.uqc)).append(",")
                    .append(h.totalQuantity).append(",")
                    .append(formatNum(h.taxableValue)).append(",")
                    .append(formatNum(h.totalGst)).append("\n")
            }
        }

        writeToFile(targetFile, sb.toString())
    }

    fun generateGstr1Csv(
        data: Gstr1Data,
        profile: GstBusinessProfile,
        targetFile: File
    ) {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)

        appendBusinessHeader(sb, profile, "GSTR-1 Outward Supplies Preparation", data.periodLabel, data.dateRangeLabel)

        sb.append("OVERVIEW & TOTALS\n")
        sb.append(escape("Total Outward Supplies")).append(",").append(formatNum(data.totalOutwardSupplies)).append("\n")
        sb.append(escape("Total Taxable Value")).append(",").append(formatNum(data.taxableValue)).append("\n")
        sb.append(escape("Total Output Tax")).append(",").append(formatNum(data.totalOutputGst)).append("\n")
        sb.append(escape("  - CGST")).append(",").append(formatNum(data.cgstAmount)).append("\n")
        sb.append(escape("  - SGST")).append(",").append(formatNum(data.sgstUtgstAmount)).append("\n")
        sb.append(escape("  - IGST")).append(",").append(formatNum(data.igstAmount)).append("\n")
        sb.append(escape("  - Cess")).append(",").append(formatNum(data.cessAmount)).append("\n")
        sb.append(escape("Total Finalized Invoices")).append(",").append(data.totalInvoices).append("\n\n")

        sb.append("TABLE 4A: B2B REGISTERED SUPPLIES\n")
        sb.append(escape("Customer Name")).append(",")
            .append(escape("Customer GSTIN")).append(",")
            .append(escape("Invoice Count")).append(",")
            .append(escape("Taxable Value")).append(",")
            .append(escape("Total GST")).append(",")
            .append(escape("Total Amount")).append("\n")

        data.b2bCustomers.forEach { c ->
            sb.append(escape(c.customerName)).append(",")
                .append(escape(c.customerGstin)).append(",")
                .append(c.invoiceCount).append(",")
                .append(formatNum(c.taxableValue)).append(",")
                .append(formatNum(c.totalGst)).append(",")
                .append(formatNum(c.totalAmount)).append("\n")
        }
        sb.append("\n")

        sb.append("TABLE 5: B2C LARGE SUPPLIES (> ₹${"%,.0f".format(data.b2cReportingRule.interStateLargeThreshold)})\n")
        sb.append(escape("Invoice Number")).append(",")
            .append(escape("Place of Supply")).append(",")
            .append(escape("Taxable Value")).append(",")
            .append(escape("IGST Amount")).append(",")
            .append(escape("Total Invoice Amount")).append("\n")

        data.b2cLargeInvoices.forEach { l ->
            sb.append(escape(l.invoiceNumber)).append(",")
                .append(escape(l.placeOfSupply)).append(",")
                .append(formatNum(l.taxableValue)).append(",")
                .append(formatNum(l.igstAmount)).append(",")
                .append(formatNum(l.totalAmount)).append("\n")
        }
        sb.append("\n")

        sb.append("TABLE 7: B2C OTHERS (INTRASTATE & SMALL INTERSTATE)\n")
        sb.append(escape("Place of Supply")).append(",")
            .append(escape("Supply Type")).append(",")
            .append(escape("Invoice Count")).append(",")
            .append(escape("Taxable Value")).append(",")
            .append(escape("Total GST")).append(",")
            .append(escape("Total Value")).append("\n")

        data.b2cOthersList.forEach { o ->
            sb.append(escape(o.placeOfSupply)).append(",")
                .append(escape(o.supplyType)).append(",")
                .append(o.invoiceCount).append(",")
                .append(formatNum(o.taxableValue)).append(",")
                .append(formatNum(o.totalGst)).append(",")
                .append(formatNum(o.totalAmount)).append("\n")
        }
        sb.append("\n")

        sb.append("TABLE 12: HSN/SAC SUMMARY\n")
        sb.append(escape("HSN/SAC")).append(",")
            .append(escape("Description")).append(",")
            .append(escape("UQC")).append(",")
            .append(escape("Total Qty")).append(",")
            .append(escape("Taxable Value")).append(",")
            .append(escape("CGST")).append(",")
            .append(escape("SGST")).append(",")
            .append(escape("IGST")).append(",")
            .append(escape("Cess")).append(",")
            .append(escape("Total Tax")).append("\n")

        data.allHsnSacRows.forEach { h ->
            sb.append(escape(h.hsnSac)).append(",")
                .append(escape(h.description)).append(",")
                .append(escape(h.uqc)).append(",")
                .append(h.totalQuantity).append(",")
                .append(formatNum(h.taxableValue)).append(",")
                .append(formatNum(h.cgstAmount)).append(",")
                .append(formatNum(h.sgstAmount)).append(",")
                .append(formatNum(h.igstAmount)).append(",")
                .append(formatNum(h.cessAmount)).append(",")
                .append(formatNum(h.totalTax)).append("\n")
        }
        sb.append("\n")

        sb.append("TABLE 13: DOCUMENTS ISSUED\n")
        sb.append(escape("Nature of Document")).append(",")
            .append(escape("Prefix")).append(",")
            .append(escape("From Serial")).append(",")
            .append(escape("To Serial")).append(",")
            .append(escape("Total Issued")).append(",")
            .append(escape("Cancelled")).append(",")
            .append(escape("Net Issued")).append("\n")

        data.documentSeriesList.forEach { d ->
            sb.append(escape(d.documentType)).append(",")
                .append(escape(d.seriesPrefix)).append(",")
                .append(escape(d.fromNumber)).append(",")
                .append(escape(d.toNumber)).append(",")
                .append(d.totalIssued).append(",")
                .append(d.cancelledCount).append(",")
                .append(d.netIssued).append("\n")
        }

        writeToFile(targetFile, sb.toString())
    }

    fun generateGstr3bCsv(
        data: Gstr3bData,
        profile: GstBusinessProfile,
        targetFile: File
    ) {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)

        appendBusinessHeader(sb, profile, "GSTR-3B Monthly Return Preparation", data.periodLabel, data.dateRangeLabel)

        sb.append("TABLE 3.1: DETAILS OF OUTWARD SUPPLIES\n")
        sb.append(escape("Nature of Supply")).append(",")
            .append(escape("Taxable Value")).append(",")
            .append(escape("IGST")).append(",")
            .append(escape("CGST")).append(",")
            .append(escape("SGST")).append(",")
            .append(escape("Cess")).append("\n")

        listOf(
            data.outwardTaxableSupplies,
            data.zeroRatedSupplies,
            data.nilExemptSupplies,
            data.reverseChargeInward,
            data.nonGstOutward
        ).forEach { row ->
            sb.append(escape(row.description)).append(",")
                .append(formatNum(row.taxableValue)).append(",")
                .append(formatNum(row.igstAmount)).append(",")
                .append(formatNum(row.cgstAmount)).append(",")
                .append(formatNum(row.sgstAmount)).append(",")
                .append(formatNum(row.cessAmount)).append("\n")
        }
        sb.append("\n")

        sb.append("TABLE 4: ELIGIBLE INPUT TAX CREDIT (ITC)\n")
        sb.append(escape("Details")).append(",")
            .append(escape("IGST")).append(",")
            .append(escape("CGST")).append(",")
            .append(escape("SGST")).append(",")
            .append(escape("Cess")).append("\n")

        sb.append(escape("(A) ITC Available - All Other ITC")).append(",")
            .append(formatNum(data.itcData.itcAvailableAllOther.igstAmount)).append(",")
            .append(formatNum(data.itcData.itcAvailableAllOther.cgstAmount)).append(",")
            .append(formatNum(data.itcData.itcAvailableAllOther.sgstAmount)).append(",")
            .append(formatNum(data.itcData.itcAvailableAllOther.cessAmount)).append("\n")

        sb.append(escape("(B) ITC Reversed - Rules 42 & 43")).append(",")
            .append(formatNum(data.itcData.itcReversedRules4243.igstAmount)).append(",")
            .append(formatNum(data.itcData.itcReversedRules4243.cgstAmount)).append(",")
            .append(formatNum(data.itcData.itcReversedRules4243.sgstAmount)).append(",")
            .append(formatNum(data.itcData.itcReversedRules4243.cessAmount)).append("\n")

        sb.append(escape("(C) Net ITC Available (A) - (B)")).append(",")
            .append(formatNum(data.itcData.netEligibleItc.igstAmount)).append(",")
            .append(formatNum(data.itcData.netEligibleItc.cgstAmount)).append(",")
            .append(formatNum(data.itcData.netEligibleItc.sgstAmount)).append(",")
            .append(formatNum(data.itcData.netEligibleItc.cessAmount)).append("\n")

        sb.append(escape("(D) Ineligible / Blocked ITC Sec 17(5)")).append(",")
            .append(formatNum(data.itcData.ineligibleBlockedItc.igstAmount)).append(",")
            .append(formatNum(data.itcData.ineligibleBlockedItc.cgstAmount)).append(",")
            .append(formatNum(data.itcData.ineligibleBlockedItc.sgstAmount)).append(",")
            .append(formatNum(data.itcData.ineligibleBlockedItc.cessAmount)).append("\n\n")

        sb.append("SECTION 6.1: PAYMENT OF TAX\n")
        sb.append(escape("Tax Component")).append(",")
            .append(escape("Output Tax Payable")).append(",")
            .append(escape("Paid Through ITC")).append(",")
            .append(escape("Adjustments")).append(",")
            .append(escape("Cash Payable")).append("\n")

        sb.append(escape("Integrated Tax (IGST)")).append(",")
            .append(formatNum(data.taxPosition.outputGst.igstAmount)).append(",")
            .append(formatNum(data.taxPosition.netEligibleItc.igstAmount)).append(",")
            .append(formatNum(data.taxPosition.netAdjustments.igstAmount)).append(",")
            .append(formatNum(kotlin.math.max(0.0, data.taxPosition.outputGst.igstAmount - data.taxPosition.netEligibleItc.igstAmount + data.taxPosition.netAdjustments.igstAmount))).append("\n")

        sb.append(escape("Central Tax (CGST)")).append(",")
            .append(formatNum(data.taxPosition.outputGst.cgstAmount)).append(",")
            .append(formatNum(data.taxPosition.netEligibleItc.cgstAmount)).append(",")
            .append(formatNum(data.taxPosition.netAdjustments.cgstAmount)).append(",")
            .append(formatNum(kotlin.math.max(0.0, data.taxPosition.outputGst.cgstAmount - data.taxPosition.netEligibleItc.cgstAmount + data.taxPosition.netAdjustments.cgstAmount))).append("\n")

        sb.append(escape("State/UT Tax (SGST)")).append(",")
            .append(formatNum(data.taxPosition.outputGst.sgstAmount)).append(",")
            .append(formatNum(data.taxPosition.netEligibleItc.sgstAmount)).append(",")
            .append(formatNum(data.taxPosition.netAdjustments.sgstAmount)).append(",")
            .append(formatNum(kotlin.math.max(0.0, data.taxPosition.outputGst.sgstAmount - data.taxPosition.netEligibleItc.sgstAmount + data.taxPosition.netAdjustments.sgstAmount))).append("\n")

        sb.append(escape("Cess")).append(",")
            .append(formatNum(data.taxPosition.outputGst.cessAmount)).append(",")
            .append(formatNum(data.taxPosition.netEligibleItc.cessAmount)).append(",")
            .append(formatNum(data.taxPosition.netAdjustments.cessAmount)).append(",")
            .append(formatNum(kotlin.math.max(0.0, data.taxPosition.outputGst.cessAmount - data.taxPosition.netEligibleItc.cessAmount + data.taxPosition.netAdjustments.cessAmount))).append("\n")

        writeToFile(targetFile, sb.toString())
    }

    fun generateComplianceHealthCsv(
        data: GstAnalyticsData,
        profile: GstBusinessProfile,
        targetFile: File
    ) {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)

        appendBusinessHeader(sb, profile, "GST Compliance & Data Health Report", data.periodLabel, data.dateRangeLabel)

        sb.append("DATA HEALTH STATUS\n")
        sb.append(escape("Overall Status")).append(",").append(escape(data.statusTitle)).append("\n")
        sb.append(escape("Errors")).append(",").append(data.errorCount).append("\n")
        sb.append(escape("Warnings")).append(",").append(data.warningCount).append("\n")
        sb.append(escape("Passed Checks")).append(",").append(data.passedCount).append("\n")
        sb.append(escape("Legacy Records")).append(",").append(data.legacyCount).append("\n\n")

        sb.append("REPORT RECONCILIATION\n")
        sb.append(escape("Metric Name")).append(",")
            .append(escape("GST Summary")).append(",")
            .append(escape("GSTR-1")).append(",")
            .append(escape("GSTR-3B")).append(",")
            .append(escape("Reconciliation Status")).append("\n")

        data.reconciliationList.forEach { r ->
            sb.append(escape(r.metricName)).append(",")
                .append(formatNum(r.summaryValue)).append(",")
                .append(formatNum(r.gstr1Value)).append(",")
                .append(formatNum(r.gstr3bValue)).append(",")
                .append(escape(if (r.isMatched) "MATCHED" else "MISMATCH")).append("\n")
        }
        sb.append("\n")

        sb.append("COMPLIANCE ISSUES LOG\n")
        sb.append(escape("Severity")).append(",")
            .append(escape("Category")).append(",")
            .append(escape("Title")).append(",")
            .append(escape("Description")).append(",")
            .append(escape("Suggested Action")).append(",")
            .append(escape("Affected Records")).append("\n")

        data.issues.forEach { issue ->
            sb.append(escape(issue.severity.name)).append(",")
                .append(escape(issue.category.label)).append(",")
                .append(escape(issue.title)).append(",")
                .append(escape(issue.description)).append(",")
                .append(escape(issue.suggestedAction)).append(",")
                .append(escape(issue.affectedRecordIds.joinToString("; "))).append("\n")
        }

        writeToFile(targetFile, sb.toString())
    }

    private fun appendBusinessHeader(
        sb: StringBuilder,
        profile: GstBusinessProfile,
        reportTitle: String,
        periodLabel: String,
        dateRangeLabel: String
    ) {
        sb.append(escape(profile.businessName)).append("\n")
        sb.append("GSTIN: ").append(escape(profile.gstin)).append("\n")
        sb.append(escape(reportTitle)).append("\n")
        sb.append("Period: ").append(escape(periodLabel)).append(" (").append(escape(dateRangeLabel)).append(")\n")
        sb.append("Prepared from POS records. Review before filing.\n\n")
    }

    /**
     * Standard RFC 4180 CSV escaping.
     */
    fun escape(value: String): String {
        val containsSpecial = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (containsSpecial) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
    }

    private fun formatNum(value: Double): String {
        return String.format(Locale.US, "%.2f", value)
    }

    private fun writeToFile(file: File, content: String) {
        FileOutputStream(file).use { fos ->
            fos.write(content.toByteArray(StandardCharsets.UTF_8))
        }
    }
}
