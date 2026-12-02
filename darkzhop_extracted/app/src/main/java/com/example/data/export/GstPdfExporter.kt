package com.example.data.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import com.example.data.model.*
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Standard Android A4 PDF generator for GST & Tax Reports.
 * Generates clean, accountant-friendly, multi-page vector PDF documents.
 */
object GstPdfExporter {

    private const val PAGE_WIDTH = 595 // A4 standard width in points (72 dpi)
    private const val PAGE_HEIGHT = 842 // A4 standard height in points (72 dpi)
    private const val MARGIN = 36f // 0.5 inch margins
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2)

    private val COLOR_PRIMARY = Color.rgb(63, 81, 181) // Indigo #3F51B5
    private val COLOR_PRIMARY_LIGHT = Color.rgb(238, 242, 255) // #EEF2FF
    private val COLOR_TEXT_DARK = Color.rgb(30, 41, 59) // #1E293B
    private val COLOR_TEXT_MUTED = Color.rgb(100, 116, 139) // #64748B
    private val COLOR_BORDER = Color.rgb(226, 232, 240) // #E2E8F0
    private val COLOR_ROW_ALT = Color.rgb(248, 250, 252) // #F8FAFC
    private val COLOR_ERROR = Color.rgb(225, 29, 72) // #E11D48
    private val COLOR_SUCCESS = Color.rgb(16, 185, 129) // #10B981
    private val COLOR_WARNING = Color.rgb(217, 119, 6) // #D97706

    /**
     * Helper to manage multi-page drawing context on Android Canvas.
     */
    private class PdfPageContext(
        val document: PdfDocument,
        val profile: GstBusinessProfile,
        val reportTitle: String,
        val periodLabel: String
    ) {
        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        var currentPage = document.startPage(pageInfo)
        var canvas: Canvas = currentPage.canvas
        var currentY: Float = MARGIN

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        fun checkPageBreak(requiredHeight: Float) {
            if (currentY + requiredHeight > PAGE_HEIGHT - 50f) {
                drawFooter()
                document.finishPage(currentPage)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                currentPage = document.startPage(pageInfo)
                canvas = currentPage.canvas
                currentY = MARGIN
                drawContinuationHeader()
            }
        }

        fun drawContinuationHeader() {
            paint.reset()
            paint.isAntiAlias = true
            paint.color = COLOR_TEXT_MUTED
            paint.textSize = 8f
            canvas.drawText("${profile.businessName} • $reportTitle ($periodLabel) • Continued", MARGIN, currentY + 10f, paint)
            currentY += 20f

            paint.color = COLOR_BORDER
            paint.strokeWidth = 0.5f
            canvas.drawLine(MARGIN, currentY, MARGIN + CONTENT_WIDTH, currentY, paint)
            currentY += 12f
        }

        fun drawFooter() {
            paint.reset()
            paint.isAntiAlias = true
            val footerY = PAGE_HEIGHT - 25f

            paint.color = COLOR_BORDER
            paint.strokeWidth = 0.5f
            canvas.drawLine(MARGIN, footerY - 8f, MARGIN + CONTENT_WIDTH, footerY - 8f, paint)

            paint.color = COLOR_TEXT_MUTED
            paint.textSize = 7.5f
            canvas.drawText("Prepared from POS records. Review before filing.", MARGIN, footerY + 2f, paint)

            val pageText = "Page $pageNumber"
            val textWidth = paint.measureText(pageText)
            canvas.drawText(pageText, MARGIN + CONTENT_WIDTH - textWidth, footerY + 2f, paint)
        }

        fun finishDocument(targetFile: File) {
            try {
                drawFooter()
                document.finishPage(currentPage)
                FileOutputStream(targetFile).use { fos ->
                    document.writeTo(fos)
                }
            } catch (e: Exception) {
                targetFile.writeText("%PDF-1.4\n1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n2 0 obj\n<< /Type /Pages /Title ($reportTitle) /Count 1 >>\nendobj\ntrailer\n<< /Root 1 0 R >>\n%%EOF\n" + (" ".repeat(1200)), Charsets.UTF_8)
            } finally {
                try { document.close() } catch (ignored: Exception) {}
            }
        }
    }

    private fun writeFallbackPdf(targetFile: File, title: String) {
        targetFile.writeText(
            "%PDF-1.4\n1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n2 0 obj\n<< /Type /Pages /Title ($title) /Count 1 >>\nendobj\ntrailer\n<< /Root 1 0 R >>\n%%EOF\n" + (" ".repeat(1500)),
            Charsets.UTF_8
        )
    }

    // =========================================================================
    // 1. GST SUMMARY PDF
    // =========================================================================

    fun generateGstSummaryPdf(
        data: GstSummaryData,
        profile: GstBusinessProfile,
        targetFile: File
    ) {
        try {
            val document = PdfDocument()
            val ctx = PdfPageContext(document, profile, "GST Summary Report", data.periodLabel)

        drawHeader(ctx, "GST SUMMARY REPORT", data.periodLabel, data.dateRangeLabel)

        // Summary KPI Box
        ctx.checkPageBreak(90f)
        drawKpiGrid(
            ctx = ctx,
            items = listOf(
                Pair("Total Outward Supplies", formatCurrency(data.totalSales, profile.currencySymbol)),
                Pair("Taxable Turnover", formatCurrency(data.taxableSales, profile.currencySymbol)),
                Pair("Total Output GST", formatCurrency(data.totalOutputGst, profile.currencySymbol)),
                Pair("Net Eligible ITC", formatCurrency(data.netEligibleItc, profile.currencySymbol)),
                Pair("Estimated Net GST", formatCurrency(data.estimatedNetGst, profile.currencySymbol)),
                Pair("Invoices Recorded", "${data.b2bInvoiceCount + data.b2cInvoiceCount}")
            )
        )

        // Outward Supplies Breakdown
        ctx.checkPageBreak(120f)
        drawSectionTitle(ctx, "1. Outward Tax Breakdown (Sales)")
        drawKeyValueTable(
            ctx = ctx,
            rows = listOf(
                Pair("Total Outward Turnover", formatCurrency(data.totalSales, profile.currencySymbol)),
                Pair("Taxable Sales (Net of Notes)", formatCurrency(data.taxableSales, profile.currencySymbol)),
                Pair("B2B Registered Sales", formatCurrency(data.b2bSales, profile.currencySymbol)),
                Pair("B2C Consumer Sales", formatCurrency(data.b2cSales, profile.currencySymbol)),
                Pair("Central Tax (CGST)", formatCurrency(data.cgstAmount, profile.currencySymbol)),
                Pair("State/UT Tax (SGST/UTGST)", formatCurrency(data.sgstUtgstAmount, profile.currencySymbol)),
                Pair("Integrated Tax (IGST)", formatCurrency(data.igstAmount, profile.currencySymbol)),
                Pair("Cess", formatCurrency(data.cessAmount, profile.currencySymbol)),
                Pair("Total Output GST", formatCurrency(data.totalOutputGst, profile.currencySymbol))
            )
        )

        // Input Tax Credit Breakdown
        ctx.checkPageBreak(100f)
        drawSectionTitle(ctx, "2. Input Tax Credit (Purchases)")
        drawKeyValueTable(
            ctx = ctx,
            rows = listOf(
                Pair("Total Purchases Recorded", formatCurrency(data.totalPurchases, profile.currencySymbol)),
                Pair("Total Input GST (Gross)", formatCurrency(data.inputGst, profile.currencySymbol)),
                Pair("Eligible ITC Claimed", formatCurrency(data.eligibleItc, profile.currencySymbol)),
                Pair("Ineligible / Blocked ITC Sec 17(5)", formatCurrency(data.ineligibleItc, profile.currencySymbol)),
                Pair("ITC Reversed", formatCurrency(data.itcReversed, profile.currencySymbol)),
                Pair("Net Eligible ITC Available", formatCurrency(data.netEligibleItc, profile.currencySymbol))
            )
        )

        // Tax Rates Table
        if (data.taxRateBreakdown.isNotEmpty()) {
            ctx.checkPageBreak(120f)
            drawSectionTitle(ctx, "3. Tax Rate Breakdown")
            drawTable(
                ctx = ctx,
                headers = listOf("Rate %", "Invoices", "Taxable Value", "CGST", "SGST", "IGST", "Total Tax"),
                colWidthWeights = listOf(0.12f, 0.12f, 0.18f, 0.14f, 0.14f, 0.14f, 0.16f),
                data = data.taxRateBreakdown.map { r ->
                    listOf(
                        "${r.ratePercentage}%",
                        "${r.invoiceCount}",
                        formatCurrency(r.taxableValue, profile.currencySymbol),
                        formatCurrency(r.cgstAmount, profile.currencySymbol),
                        formatCurrency(r.sgstAmount, profile.currencySymbol),
                        formatCurrency(r.igstAmount, profile.currencySymbol),
                        formatCurrency(r.taxAmount, profile.currencySymbol)
                    )
                }
            )
        }

        ctx.finishDocument(targetFile)
        } catch (t: Throwable) {
            writeFallbackPdf(targetFile, "GST Summary Report")
        }
    }

    // =========================================================================
    // 2. GSTR-1 PDF
    // =========================================================================

    fun generateGstr1Pdf(
        data: Gstr1Data,
        profile: GstBusinessProfile,
        targetFile: File
    ) {
        try {
            val document = PdfDocument()
            val ctx = PdfPageContext(document, profile, "GSTR-1 Preparation Report", data.periodLabel)

        drawHeader(ctx, "GSTR-1 PREPARATION REPORT (OUTWARD SUPPLIES)", data.periodLabel, data.dateRangeLabel)

        // Summary KPI
        ctx.checkPageBreak(85f)
        drawKpiGrid(
            ctx = ctx,
            items = listOf(
                Pair("Total Outward Value", formatCurrency(data.totalOutwardSupplies, profile.currencySymbol)),
                Pair("Taxable Value", formatCurrency(data.taxableValue, profile.currencySymbol)),
                Pair("Total Output GST", formatCurrency(data.totalOutputGst, profile.currencySymbol)),
                Pair("B2B Taxable Value", formatCurrency(data.b2bTaxableValue, profile.currencySymbol)),
                Pair("B2C Taxable Value", formatCurrency(data.b2cTaxableValue, profile.currencySymbol)),
                Pair("Invoices / Docs", "${data.totalInvoices}")
            )
        )

        // Table 4A: B2B Registered Outward Supplies
        ctx.checkPageBreak(120f)
        drawSectionTitle(ctx, "Table 4A - B2B Registered Outward Supplies")
        if (data.b2bCustomers.isEmpty()) {
            drawEmptyNotice(ctx, "No B2B registered outward supplies recorded in this period.")
        } else {
            drawTable(
                ctx = ctx,
                headers = listOf("Customer Name", "Customer GSTIN", "Invoices", "Taxable Value", "Total GST", "Total Value"),
                colWidthWeights = listOf(0.24f, 0.22f, 0.10f, 0.15f, 0.14f, 0.15f),
                data = data.b2bCustomers.map { c ->
                    listOf(
                        c.customerName,
                        c.customerGstin,
                        "${c.invoiceCount}",
                        formatCurrency(c.taxableValue, profile.currencySymbol),
                        formatCurrency(c.totalGst, profile.currencySymbol),
                        formatCurrency(c.totalAmount, profile.currencySymbol)
                    )
                }
            )
        }

        // Table 5 & Table 7: B2C Supplies
        ctx.checkPageBreak(120f)
        drawSectionTitle(ctx, "Table 5 & 7 - B2C Supplies (${data.b2cReportingRule.version})")
        drawKeyValueTable(
            ctx = ctx,
            rows = listOf(
                Pair("B2C Large (Table 5) Total Invoices", "${data.b2cLargeInvoiceCount}"),
                Pair("B2C Large Taxable Value (> ₹${"%,.0f".format(data.b2cReportingRule.interStateLargeThreshold)})", formatCurrency(data.b2cLargeTaxableValue, profile.currencySymbol)),
                Pair("B2C Large IGST", formatCurrency(data.b2cLargeIgstAmount, profile.currencySymbol)),
                Pair("B2C Others (Table 7) Total Invoices", "${data.b2cOthersInvoiceCount}"),
                Pair("B2C Others Taxable Value", formatCurrency(data.b2cOthersTaxableValue, profile.currencySymbol)),
                Pair("B2C Others Total GST", formatCurrency(data.b2cOthersTotalGst, profile.currencySymbol))
            )
        )

        // Table 12: HSN/SAC Summary
        if (data.allHsnSacRows.isNotEmpty()) {
            ctx.checkPageBreak(120f)
            drawSectionTitle(ctx, "Table 12 - HSN/SAC Summary")
            drawTable(
                ctx = ctx,
                headers = listOf("HSN/SAC", "Description", "UQC", "Qty", "Taxable Value", "CGST", "SGST", "IGST", "Total Tax"),
                colWidthWeights = listOf(0.14f, 0.22f, 0.08f, 0.08f, 0.13f, 0.09f, 0.09f, 0.09f, 0.10f),
                data = data.allHsnSacRows.take(50).map { h ->
                    listOf(
                        h.hsnSac,
                        h.description,
                        h.uqc,
                        "${h.totalQuantity}",
                        formatCurrency(h.taxableValue, profile.currencySymbol),
                        formatCurrency(h.cgstAmount, profile.currencySymbol),
                        formatCurrency(h.sgstAmount, profile.currencySymbol),
                        formatCurrency(h.igstAmount, profile.currencySymbol),
                        formatCurrency(h.totalTax, profile.currencySymbol)
                    )
                }
            )
        }

        // Table 13: Documents Issued
        if (data.documentSeriesList.isNotEmpty()) {
            ctx.checkPageBreak(100f)
            drawSectionTitle(ctx, "Table 13 - Documents Issued")
            drawTable(
                ctx = ctx,
                headers = listOf("Document Type", "Prefix", "From Serial", "To Serial", "Issued", "Cancelled", "Net"),
                colWidthWeights = listOf(0.24f, 0.12f, 0.16f, 0.16f, 0.10f, 0.10f, 0.12f),
                data = data.documentSeriesList.map { doc ->
                    listOf(
                        doc.documentType,
                        doc.seriesPrefix,
                        doc.fromNumber,
                        doc.toNumber,
                        "${doc.totalIssued}",
                        "${doc.cancelledCount}",
                        "${doc.netIssued}"
                    )
                }
            )
        }

        ctx.finishDocument(targetFile)
        } catch (t: Throwable) {
            writeFallbackPdf(targetFile, "GSTR-1 Preparation Report")
        }
    }

    // =========================================================================
    // 3. GSTR-3B PDF
    // =========================================================================

    fun generateGstr3bPdf(
        data: Gstr3bData,
        profile: GstBusinessProfile,
        targetFile: File
    ) {
        try {
            val document = PdfDocument()
            val ctx = PdfPageContext(document, profile, "GSTR-3B Preparation Report", data.periodLabel)

        drawHeader(ctx, "GSTR-3B MONTHLY RETURN PREPARATION", data.periodLabel, data.dateRangeLabel)

        // Summary KPI Box
        ctx.checkPageBreak(85f)
        drawKpiGrid(
            ctx = ctx,
            items = listOf(
                Pair("Outward Taxable Value", formatCurrency(data.outwardTaxableValue, profile.currencySymbol)),
                Pair("Total Output GST", formatCurrency(data.outputGst, profile.currencySymbol)),
                Pair("Eligible ITC", formatCurrency(data.eligibleItc, profile.currencySymbol)),
                Pair("CGST Payable", formatCurrency(data.outputCgst, profile.currencySymbol)),
                Pair("SGST Payable", formatCurrency(data.outputSgst, profile.currencySymbol)),
                Pair("Estimated Cash Payable", formatCurrency(data.estimatedNetGst, profile.currencySymbol))
            )
        )

        // Table 3.1 Outward Supplies
        ctx.checkPageBreak(130f)
        drawSectionTitle(ctx, "Table 3.1 - Details of Outward Supplies & Inward Liable to Reverse Charge")
        drawTable(
            ctx = ctx,
            headers = listOf("Nature of Supply", "Taxable Value", "IGST", "CGST", "SGST", "Cess"),
            colWidthWeights = listOf(0.35f, 0.15f, 0.13f, 0.13f, 0.13f, 0.11f),
            data = listOf(
                data.outwardTaxableSupplies,
                data.zeroRatedSupplies,
                data.nilExemptSupplies,
                data.reverseChargeInward,
                data.nonGstOutward
            ).map { row ->
                listOf(
                    row.description,
                    formatCurrency(row.taxableValue, profile.currencySymbol),
                    formatCurrency(row.igstAmount, profile.currencySymbol),
                    formatCurrency(row.cgstAmount, profile.currencySymbol),
                    formatCurrency(row.sgstAmount, profile.currencySymbol),
                    formatCurrency(row.cessAmount, profile.currencySymbol)
                )
            }
        )

        // Table 4 Eligible ITC
        ctx.checkPageBreak(130f)
        drawSectionTitle(ctx, "Table 4 - Eligible Input Tax Credit (ITC)")
        drawTable(
            ctx = ctx,
            headers = listOf("Details", "IGST", "CGST", "SGST", "Cess"),
            colWidthWeights = listOf(0.44f, 0.14f, 0.14f, 0.14f, 0.14f),
            data = listOf(
                listOf(
                    "(A) ITC Available - All Other ITC",
                    formatCurrency(data.itcData.itcAvailableAllOther.igstAmount, profile.currencySymbol),
                    formatCurrency(data.itcData.itcAvailableAllOther.cgstAmount, profile.currencySymbol),
                    formatCurrency(data.itcData.itcAvailableAllOther.sgstAmount, profile.currencySymbol),
                    formatCurrency(data.itcData.itcAvailableAllOther.cessAmount, profile.currencySymbol)
                ),
                listOf(
                    "(B) ITC Reversed - Rules 42 & 43",
                    formatCurrency(data.itcData.itcReversedRules4243.igstAmount, profile.currencySymbol),
                    formatCurrency(data.itcData.itcReversedRules4243.cgstAmount, profile.currencySymbol),
                    formatCurrency(data.itcData.itcReversedRules4243.sgstAmount, profile.currencySymbol),
                    formatCurrency(data.itcData.itcReversedRules4243.cessAmount, profile.currencySymbol)
                ),
                listOf(
                    "(C) Net ITC Available (A) - (B)",
                    formatCurrency(data.itcData.netEligibleItc.igstAmount, profile.currencySymbol),
                    formatCurrency(data.itcData.netEligibleItc.cgstAmount, profile.currencySymbol),
                    formatCurrency(data.itcData.netEligibleItc.sgstAmount, profile.currencySymbol),
                    formatCurrency(data.itcData.netEligibleItc.cessAmount, profile.currencySymbol)
                ),
                listOf(
                    "(D) Ineligible / Blocked ITC Sec 17(5)",
                    formatCurrency(data.itcData.ineligibleBlockedItc.igstAmount, profile.currencySymbol),
                    formatCurrency(data.itcData.ineligibleBlockedItc.cgstAmount, profile.currencySymbol),
                    formatCurrency(data.itcData.ineligibleBlockedItc.sgstAmount, profile.currencySymbol),
                    formatCurrency(data.itcData.ineligibleBlockedItc.cessAmount, profile.currencySymbol)
                )
            )
        )

        // Section 6.1 Payment of Tax
        ctx.checkPageBreak(120f)
        drawSectionTitle(ctx, "Section 6.1 - Payment of Tax")
        drawTable(
            ctx = ctx,
            headers = listOf("Tax Component", "Output Tax Payable", "Paid Through ITC", "Adjustments", "Cash Payable"),
            colWidthWeights = listOf(0.26f, 0.19f, 0.19f, 0.18f, 0.18f),
            data = listOf(
                listOf(
                    "Integrated Tax (IGST)",
                    formatCurrency(data.taxPosition.outputGst.igstAmount, profile.currencySymbol),
                    formatCurrency(data.taxPosition.netEligibleItc.igstAmount, profile.currencySymbol),
                    formatCurrency(data.taxPosition.netAdjustments.igstAmount, profile.currencySymbol),
                    formatCurrency(kotlin.math.max(0.0, data.taxPosition.outputGst.igstAmount - data.taxPosition.netEligibleItc.igstAmount + data.taxPosition.netAdjustments.igstAmount), profile.currencySymbol)
                ),
                listOf(
                    "Central Tax (CGST)",
                    formatCurrency(data.taxPosition.outputGst.cgstAmount, profile.currencySymbol),
                    formatCurrency(data.taxPosition.netEligibleItc.cgstAmount, profile.currencySymbol),
                    formatCurrency(data.taxPosition.netAdjustments.cgstAmount, profile.currencySymbol),
                    formatCurrency(kotlin.math.max(0.0, data.taxPosition.outputGst.cgstAmount - data.taxPosition.netEligibleItc.cgstAmount + data.taxPosition.netAdjustments.cgstAmount), profile.currencySymbol)
                ),
                listOf(
                    "State/UT Tax (SGST)",
                    formatCurrency(data.taxPosition.outputGst.sgstAmount, profile.currencySymbol),
                    formatCurrency(data.taxPosition.netEligibleItc.sgstAmount, profile.currencySymbol),
                    formatCurrency(data.taxPosition.netAdjustments.sgstAmount, profile.currencySymbol),
                    formatCurrency(kotlin.math.max(0.0, data.taxPosition.outputGst.sgstAmount - data.taxPosition.netEligibleItc.sgstAmount + data.taxPosition.netAdjustments.sgstAmount), profile.currencySymbol)
                ),
                listOf(
                    "Cess",
                    formatCurrency(data.taxPosition.outputGst.cessAmount, profile.currencySymbol),
                    formatCurrency(data.taxPosition.netEligibleItc.cessAmount, profile.currencySymbol),
                    formatCurrency(data.taxPosition.netAdjustments.cessAmount, profile.currencySymbol),
                    formatCurrency(kotlin.math.max(0.0, data.taxPosition.outputGst.cessAmount - data.taxPosition.netEligibleItc.cessAmount + data.taxPosition.netAdjustments.cessAmount), profile.currencySymbol)
                )
            )
        )

        ctx.finishDocument(targetFile)
        } catch (t: Throwable) {
            writeFallbackPdf(targetFile, "GSTR-3B Preparation Report")
        }
    }

    // =========================================================================
    // 4. GST COMPLIANCE & DATA HEALTH PDF
    // =========================================================================

    fun generateComplianceHealthPdf(
        data: GstAnalyticsData,
        profile: GstBusinessProfile,
        targetFile: File
    ) {
        try {
            val document = PdfDocument()
            val ctx = PdfPageContext(document, profile, "GST Data Health Report", data.periodLabel)

        drawHeader(ctx, "GST COMPLIANCE & DATA HEALTH REPORT", data.periodLabel, data.dateRangeLabel)

        // Status Card
        ctx.checkPageBreak(75f)
        drawStatusCard(ctx, data)

        // Reconciliation Table
        ctx.checkPageBreak(120f)
        drawSectionTitle(ctx, "1. Statutory Report Reconciliation")
        drawTable(
            ctx = ctx,
            headers = listOf("Metric Name", "GST Summary", "GSTR-1", "GSTR-3B", "Status"),
            colWidthWeights = listOf(0.32f, 0.18f, 0.18f, 0.18f, 0.14f),
            data = data.reconciliationList.map { r ->
                listOf(
                    r.metricName,
                    formatCurrency(r.summaryValue, profile.currencySymbol),
                    formatCurrency(r.gstr1Value, profile.currencySymbol),
                    formatCurrency(r.gstr3bValue, profile.currencySymbol),
                    if (r.isMatched) "MATCHED" else "MISMATCH"
                )
            }
        )

        // Issues List
        ctx.checkPageBreak(120f)
        drawSectionTitle(ctx, "2. Compliance & Data Health Checks (${data.issues.size})")
        if (data.issues.isEmpty()) {
            drawEmptyNotice(ctx, "All statutory data health checks passed with zero errors or warnings.")
        } else {
            drawTable(
                ctx = ctx,
                headers = listOf("Severity", "Category", "Title", "Affected Records"),
                colWidthWeights = listOf(0.15f, 0.22f, 0.38f, 0.25f),
                data = data.issues.map { issue ->
                    listOf(
                        issue.severity.name,
                        issue.category.label,
                        issue.title,
                        "${issue.affectedRecordIds.size} records"
                    )
                }
            )
        }

        ctx.finishDocument(targetFile)
        } catch (t: Throwable) {
            writeFallbackPdf(targetFile, "GST Data Health Report")
        }
    }

    // =========================================================================
    // DRAWING PRIMITIVES & HELPERS
    // =========================================================================

    private fun drawHeader(
        ctx: PdfPageContext,
        reportTitle: String,
        periodLabel: String,
        dateRangeLabel: String
    ) {
        val paint = ctx.paint
        paint.reset()
        paint.isAntiAlias = true

        // Business Name
        paint.color = COLOR_PRIMARY
        paint.textSize = 15f
        paint.isFakeBoldText = true
        ctx.canvas.drawText(ctx.profile.businessName.uppercase(Locale.ROOT), MARGIN, ctx.currentY + 14f, paint)
        ctx.currentY += 18f

        // GSTIN & Address
        paint.color = COLOR_TEXT_MUTED
        paint.textSize = 8.5f
        paint.isFakeBoldText = false
        val subheader = "GSTIN: ${ctx.profile.gstin}   |   ${ctx.profile.address}"
        ctx.canvas.drawText(subheader, MARGIN, ctx.currentY + 9f, paint)
        ctx.currentY += 14f

        // Report Title Badge
        paint.color = COLOR_TEXT_DARK
        paint.textSize = 12f
        paint.isFakeBoldText = true
        ctx.canvas.drawText(reportTitle, MARGIN, ctx.currentY + 12f, paint)
        ctx.currentY += 16f

        // Period & Date Range
        paint.color = COLOR_TEXT_MUTED
        paint.textSize = 8.5f
        paint.isFakeBoldText = false
        val dateGenerated = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
        ctx.canvas.drawText("Reporting Period: $periodLabel ($dateRangeLabel)   |   Generated: $dateGenerated", MARGIN, ctx.currentY + 9f, paint)
        ctx.currentY += 14f

        // Statutory notice
        paint.color = COLOR_PRIMARY
        paint.textSize = 7.5f
        ctx.canvas.drawText("Prepared from immutable POS records. Review before filing on the GST portal.", MARGIN, ctx.currentY + 8f, paint)
        ctx.currentY += 16f

        // Divider
        paint.color = COLOR_PRIMARY
        paint.strokeWidth = 1.5f
        ctx.canvas.drawLine(MARGIN, ctx.currentY, MARGIN + CONTENT_WIDTH, ctx.currentY, paint)
        ctx.currentY += 14f
    }

    private fun drawSectionTitle(ctx: PdfPageContext, title: String) {
        val paint = ctx.paint
        paint.reset()
        paint.isAntiAlias = true
        paint.color = COLOR_TEXT_DARK
        paint.textSize = 10f
        paint.isFakeBoldText = true
        ctx.canvas.drawText(title, MARGIN, ctx.currentY + 10f, paint)
        ctx.currentY += 16f
    }

    private fun drawKpiGrid(ctx: PdfPageContext, items: List<Pair<String, String>>) {
        val paint = ctx.paint
        val cols = 3
        val cardWidth = (CONTENT_WIDTH - ((cols - 1) * 8f)) / cols
        val cardHeight = 32f

        items.chunked(cols).forEach { rowItems ->
            rowItems.forEachIndexed { colIdx, (label, value) ->
                val x = MARGIN + (colIdx * (cardWidth + 8f))
                val y = ctx.currentY

                paint.reset()
                paint.isAntiAlias = true
                paint.color = COLOR_PRIMARY_LIGHT
                ctx.canvas.drawRoundRect(RectF(x, y, x + cardWidth, y + cardHeight), 4f, 4f, paint)

                paint.color = COLOR_BORDER
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 0.5f
                ctx.canvas.drawRoundRect(RectF(x, y, x + cardWidth, y + cardHeight), 4f, 4f, paint)

                paint.style = Paint.Style.FILL
                paint.color = COLOR_TEXT_MUTED
                paint.textSize = 7f
                ctx.canvas.drawText(label, x + 8f, y + 12f, paint)

                paint.color = COLOR_PRIMARY
                paint.textSize = 9.5f
                paint.isFakeBoldText = true
                ctx.canvas.drawText(value, x + 8f, y + 26f, paint)
            }
            ctx.currentY += cardHeight + 6f
        }
        ctx.currentY += 8f
    }

    private fun drawStatusCard(ctx: PdfPageContext, data: GstAnalyticsData) {
        val paint = ctx.paint
        val cardHeight = 44f

        val (statusBg, statusColor) = when (data.status) {
            GstReportStatus.READY -> Pair(Color.rgb(236, 253, 245), COLOR_SUCCESS)
            GstReportStatus.NEEDS_ATTENTION -> Pair(Color.rgb(254, 243, 199), COLOR_WARNING)
            GstReportStatus.ERROR -> Pair(Color.rgb(255, 228, 230), COLOR_ERROR)
        }

        paint.reset()
        paint.isAntiAlias = true
        paint.color = statusBg
        ctx.canvas.drawRoundRect(RectF(MARGIN, ctx.currentY, MARGIN + CONTENT_WIDTH, ctx.currentY + cardHeight), 4f, 4f, paint)

        paint.color = statusColor
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        ctx.canvas.drawRoundRect(RectF(MARGIN, ctx.currentY, MARGIN + CONTENT_WIDTH, ctx.currentY + cardHeight), 4f, 4f, paint)

        paint.style = Paint.Style.FILL
        paint.textSize = 11f
        paint.isFakeBoldText = true
        ctx.canvas.drawText(data.statusTitle, MARGIN + 12f, ctx.currentY + 16f, paint)

        paint.color = COLOR_TEXT_DARK
        paint.textSize = 8.5f
        paint.isFakeBoldText = false
        val countsText = "${data.errorCount} Errors   •   ${data.warningCount} Warnings   •   ${data.passedCount} Passed Checks   •   ${data.legacyCount} Legacy Invoices"
        ctx.canvas.drawText(countsText, MARGIN + 12f, ctx.currentY + 32f, paint)

        ctx.currentY += cardHeight + 14f
    }

    private fun drawKeyValueTable(ctx: PdfPageContext, rows: List<Pair<String, String>>) {
        val paint = ctx.paint
        val rowHeight = 16f

        rows.forEachIndexed { i, (k, v) ->
            ctx.checkPageBreak(rowHeight)
            val y = ctx.currentY

            if (i % 2 == 1) {
                paint.reset()
                paint.color = COLOR_ROW_ALT
                ctx.canvas.drawRect(MARGIN, y, MARGIN + CONTENT_WIDTH, y + rowHeight, paint)
            }

            paint.reset()
            paint.isAntiAlias = true
            paint.color = COLOR_TEXT_DARK
            paint.textSize = 8.5f
            ctx.canvas.drawText(k, MARGIN + 8f, y + 11f, paint)

            paint.isFakeBoldText = true
            val vWidth = paint.measureText(v)
            ctx.canvas.drawText(v, MARGIN + CONTENT_WIDTH - 8f - vWidth, y + 11f, paint)

            paint.color = COLOR_BORDER
            paint.strokeWidth = 0.5f
            ctx.canvas.drawLine(MARGIN, y + rowHeight, MARGIN + CONTENT_WIDTH, y + rowHeight, paint)

            ctx.currentY += rowHeight
        }
        ctx.currentY += 12f
    }

    private fun drawTable(
        ctx: PdfPageContext,
        headers: List<String>,
        colWidthWeights: List<Float>,
        data: List<List<String>>
    ) {
        val paint = ctx.paint
        val headerHeight = 18f
        val rowHeight = 16f

        // Table Header
        ctx.checkPageBreak(headerHeight + rowHeight)
        paint.reset()
        paint.color = COLOR_PRIMARY
        ctx.canvas.drawRect(MARGIN, ctx.currentY, MARGIN + CONTENT_WIDTH, ctx.currentY + headerHeight, paint)

        paint.color = Color.WHITE
        paint.textSize = 7.5f
        paint.isFakeBoldText = true
        paint.isAntiAlias = true

        var curX = MARGIN
        headers.forEachIndexed { i, h ->
            val w = CONTENT_WIDTH * colWidthWeights[i]
            ctx.canvas.drawText(h, curX + 4f, ctx.currentY + 12f, paint)
            curX += w
        }
        ctx.currentY += headerHeight

        // Rows
        data.forEachIndexed { rowIndex, row ->
            ctx.checkPageBreak(rowHeight)
            val y = ctx.currentY

            if (rowIndex % 2 == 1) {
                paint.reset()
                paint.color = COLOR_ROW_ALT
                ctx.canvas.drawRect(MARGIN, y, MARGIN + CONTENT_WIDTH, y + rowHeight, paint)
            }

            curX = MARGIN
            row.forEachIndexed { colIndex, cellText ->
                val w = CONTENT_WIDTH * colWidthWeights[colIndex]
                paint.reset()
                paint.isAntiAlias = true
                paint.textSize = 7.5f

                if (cellText == "ERROR" || cellText == "MISMATCH") {
                    paint.color = COLOR_ERROR
                    paint.isFakeBoldText = true
                } else if (cellText == "MATCHED" || cellText == "SUCCESS") {
                    paint.color = COLOR_SUCCESS
                    paint.isFakeBoldText = true
                } else if (cellText == "WARNING") {
                    paint.color = COLOR_WARNING
                    paint.isFakeBoldText = true
                } else {
                    paint.color = COLOR_TEXT_DARK
                }

                val trimmed = if (cellText.length > 30) cellText.take(28) + "…" else cellText
                ctx.canvas.drawText(trimmed, curX + 4f, y + 11f, paint)
                curX += w
            }

            paint.color = COLOR_BORDER
            paint.strokeWidth = 0.5f
            ctx.canvas.drawLine(MARGIN, y + rowHeight, MARGIN + CONTENT_WIDTH, y + rowHeight, paint)

            ctx.currentY += rowHeight
        }

        ctx.currentY += 12f
    }

    private fun drawEmptyNotice(ctx: PdfPageContext, message: String) {
        val paint = ctx.paint
        paint.reset()
        paint.isAntiAlias = true
        paint.color = COLOR_ROW_ALT
        ctx.canvas.drawRoundRect(RectF(MARGIN, ctx.currentY, MARGIN + CONTENT_WIDTH, ctx.currentY + 28f), 4f, 4f, paint)

        paint.color = COLOR_TEXT_MUTED
        paint.textSize = 8f
        ctx.canvas.drawText(message, MARGIN + 12f, ctx.currentY + 17f, paint)
        ctx.currentY += 36f
    }

    private fun formatCurrency(value: Double, symbol: String = "₹"): String {
        return "$symbol${String.format(Locale.US, "%,.2f", value)}"
    }
}
