package com.example.data.export

import com.example.data.model.*
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure Kotlin OpenXML (.xlsx) Spreadsheet generator.
 * Generates genuine multi-sheet Excel workbooks conforming to ISO/IEC 29500-1 (Office Open XML).
 */
object GstXlsxExporter {

    /**
     * Internal representation of a worksheet.
     */
    class XlsxSheet(val name: String) {
        val rows = mutableListOf<List<XlsxCell>>()
        val colWidths = mutableMapOf<Int, Double>()

        fun addRow(cells: List<XlsxCell>) {
            rows.add(cells)
        }

        fun addStringRow(vararg values: String, isHeader: Boolean = false) {
            rows.add(values.map { XlsxCell.Text(it, isHeader) })
        }

        fun addMixedRow(vararg cells: XlsxCell) {
            rows.add(cells.toList())
        }

        fun setColumnWidth(colIndex: Int, width: Double) {
            colWidths[colIndex] = width
        }
    }

    sealed class XlsxCell {
        data class Text(val value: String, val isHeader: Boolean = false, val isBold: Boolean = false) : XlsxCell()
        data class Number(val value: Double, val isCurrency: Boolean = true, val isBold: Boolean = false) : XlsxCell()
        data class IntegerNumber(val value: Long, val isBold: Boolean = false) : XlsxCell()
    }

    class XlsxWorkbook {
        val sheets = mutableListOf<XlsxSheet>()

        fun createSheet(name: String): XlsxSheet {
            // Excel sheet names cannot exceed 31 chars and cannot contain []:*?/\
            val sanitized = name.replace(Regex("[\\[\\]:*?/\\\\]"), " ")
                .take(31)
                .ifBlank { "Sheet${sheets.size + 1}" }
            val sheet = XlsxSheet(sanitized)
            sheets.add(sheet)
            return sheet
        }

        fun writeTo(outputStream: OutputStream) {
            val zip = ZipOutputStream(outputStream)

            // 1. [Content_Types].xml
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(buildContentTypesXml().toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()

            // 2. _rels/.rels
            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(buildRootRelsXml().toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()

            // 3. xl/_rels/workbook.xml.rels
            zip.putNextEntry(ZipEntry("xl/_rels/workbook.xml.rels"))
            zip.write(buildWorkbookRelsXml().toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()

            // 4. xl/styles.xml
            zip.putNextEntry(ZipEntry("xl/styles.xml"))
            zip.write(buildStylesXml().toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()

            // 5. xl/workbook.xml
            zip.putNextEntry(ZipEntry("xl/workbook.xml"))
            zip.write(buildWorkbookXml().toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()

            // 6. xl/worksheets/sheetN.xml
            sheets.forEachIndexed { index, sheet ->
                zip.putNextEntry(ZipEntry("xl/worksheets/sheet${index + 1}.xml"))
                zip.write(buildWorksheetXml(sheet).toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
            }

            zip.finish()
            zip.flush()
        }

        private fun buildContentTypesXml(): String {
            val sb = StringBuilder()
            sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sb.append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
            sb.append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
            sb.append("""<Default Extension="xml" ContentType="application/xml"/>""")
            sb.append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
            sb.append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
            sheets.forEachIndexed { i, _ ->
                sb.append("""<Override PartName="/xl/worksheets/sheet${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
            }
            sb.append("""</Types>""")
            return sb.toString()
        }

        private fun buildRootRelsXml(): String {
            return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
        }

        private fun buildWorkbookRelsXml(): String {
            val sb = StringBuilder()
            sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sb.append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            sb.append("""<Relationship Id="rIdStyles" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
            sheets.forEachIndexed { i, _ ->
                sb.append("""<Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${i + 1}.xml"/>""")
            }
            sb.append("""</Relationships>""")
            return sb.toString()
        }

        private fun buildWorkbookXml(): String {
            val sb = StringBuilder()
            sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sb.append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
            sb.append("""<sheets>""")
            sheets.forEachIndexed { i, s ->
                val escapedName = escapeXml(s.name)
                sb.append("""<sheet name="$escapedName" sheetId="${i + 1}" r:id="rId${i + 1}"/>""")
            }
            sb.append("""</sheets>""")
            sb.append("""</workbook>""")
            return sb.toString()
        }

        private fun buildStylesXml(): String {
            return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="1">
    <numFmt numFmtId="164" formatCode="₹#,##0.00;[Red](₹#,##0.00);&quot;-&quot;"/>
  </numFmts>
  <fonts count="4">
    <font><sz val="11"/><name val="Segoe UI"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Segoe UI"/></font>
    <font><b/><sz val="11"/><color rgb="FF1E293B"/><name val="Segoe UI"/></font>
    <font><b/><sz val="13"/><color rgb="FF1E1B4B"/><name val="Segoe UI"/></font>
  </fonts>
  <fills count="4">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF3F51B5"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF1F5F9"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/></border>
    <border>
      <left style="thin"><color rgb="FFE2E8F0"/></left>
      <right style="thin"><color rgb="FFE2E8F0"/></right>
      <top style="thin"><color rgb="FFE2E8F0"/></top>
      <bottom style="thin"><color rgb="FFE2E8F0"/></bottom>
    </border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="6">
    <!-- 0: Standard normal text -->
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0"/>
    <!-- 1: Primary Header: Bold White on Indigo -->
    <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
    <!-- 2: Currency format -->
    <xf numFmtId="4" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1"/>
    <!-- 3: Bold Text -->
    <xf numFmtId="0" fontId="2" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1"/>
    <!-- 4: Bold Currency (Totals) -->
    <xf numFmtId="4" fontId="2" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1"/>
    <!-- 5: Title 13pt -->
    <xf numFmtId="0" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1"/>
  </cellXfs>
</styleSheet>"""
        }

        private fun buildWorksheetXml(sheet: XlsxSheet): String {
            val sb = StringBuilder()
            sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")

            // Column widths
            if (sheet.colWidths.isNotEmpty()) {
                sb.append("""<cols>""")
                sheet.colWidths.forEach { (colIdx, width) ->
                    val colNum = colIdx + 1
                    sb.append("""<col min="$colNum" max="$colNum" width="$width" customWidth="1"/>""")
                }
                sb.append("""</cols>""")
            }

            sb.append("""<sheetData>""")
            sheet.rows.forEachIndexed { rowIndex, rowCells ->
                val rNum = rowIndex + 1
                sb.append("""<row r="$rNum">""")
                rowCells.forEachIndexed { colIndex, cell ->
                    val colLetter = getColumnLetter(colIndex)
                    val cellRef = "$colLetter$rNum"
                    when (cell) {
                        is XlsxCell.Text -> {
                            val styleId = if (cell.isHeader) 1 else if (cell.isBold) 3 else 0
                            val escaped = escapeXml(cell.value)
                            sb.append("""<c r="$cellRef" s="$styleId" t="inlineStr"><is><t>$escaped</t></is></c>""")
                        }
                        is XlsxCell.Number -> {
                            val styleId = if (cell.isBold) 4 else 2
                            val formattedVal = String.format(Locale.US, "%.2f", cell.value)
                            sb.append("""<c r="$cellRef" s="$styleId"><v>$formattedVal</v></c>""")
                        }
                        is XlsxCell.IntegerNumber -> {
                            val styleId = if (cell.isBold) 3 else 0
                            sb.append("""<c r="$cellRef" s="$styleId"><v>${cell.value}</v></c>""")
                        }
                    }
                }
                sb.append("""</row>""")
            }
            sb.append("""</sheetData>""")
            sb.append("""</worksheet>""")
            return sb.toString()
        }

        private fun getColumnLetter(index: Int): String {
            var n = index
            val sb = StringBuilder()
            while (n >= 0) {
                sb.insert(0, ('A'.code + (n % 26)).toChar())
                n = (n / 26) - 1
            }
            return sb.toString()
        }

        private fun escapeXml(text: String): String {
            return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;")
        }
    }

    // =========================================================================
    // EXPORT WORKBOOK BUILDERS FOR EACH REPORT TYPE
    // =========================================================================

    fun generateGstSummaryXlsx(
        data: GstSummaryData,
        profile: GstBusinessProfile,
        targetFile: File
    ) {
        val wb = XlsxWorkbook()

        // 1. Overview Sheet
        val sOverview = wb.createSheet("Overview")
        sOverview.setColumnWidth(0, 30.0)
        sOverview.setColumnWidth(1, 22.0)
        sOverview.setColumnWidth(2, 22.0)

        addBusinessHeader(sOverview, profile, "GST Summary Report", data.periodLabel, data.dateRangeLabel)
        sOverview.addStringRow()

        sOverview.addStringRow("METRIC", "AMOUNT", isHeader = true)
        sOverview.addMixedRow(XlsxCell.Text("Total Outward Supplies (Turnover)"), XlsxCell.Number(data.totalSales))
        sOverview.addMixedRow(XlsxCell.Text("Taxable Sales (Net of Adjustments)"), XlsxCell.Number(data.taxableSales))
        sOverview.addMixedRow(XlsxCell.Text("B2B Registered Sales"), XlsxCell.Number(data.b2bSales))
        sOverview.addMixedRow(XlsxCell.Text("B2C Consumer Sales"), XlsxCell.Number(data.b2cSales))
        sOverview.addMixedRow(XlsxCell.Text("Total Output GST (Collected)"), XlsxCell.Number(data.totalOutputGst, isBold = true))
        sOverview.addMixedRow(XlsxCell.Text("  - Central Tax (CGST)"), XlsxCell.Number(data.cgstAmount))
        sOverview.addMixedRow(XlsxCell.Text("  - State/UT Tax (SGST/UTGST)"), XlsxCell.Number(data.sgstUtgstAmount))
        sOverview.addMixedRow(XlsxCell.Text("  - Integrated Tax (IGST)"), XlsxCell.Number(data.igstAmount))
        sOverview.addMixedRow(XlsxCell.Text("  - Cess"), XlsxCell.Number(data.cessAmount))
        sOverview.addStringRow()

        sOverview.addMixedRow(XlsxCell.Text("Total Purchases Recorded"), XlsxCell.Number(data.totalPurchases))
        sOverview.addMixedRow(XlsxCell.Text("Total Input GST (Gross)"), XlsxCell.Number(data.inputGst))
        sOverview.addMixedRow(XlsxCell.Text("Eligible Input Tax Credit (ITC)"), XlsxCell.Number(data.eligibleItc))
        sOverview.addMixedRow(XlsxCell.Text("Net Eligible ITC Available"), XlsxCell.Number(data.netEligibleItc, isBold = true))
        sOverview.addStringRow()

        sOverview.addMixedRow(XlsxCell.Text("Estimated Net GST Payable (Cash)", isBold = true), XlsxCell.Number(data.estimatedNetGst, isBold = true))

        // 2. Tax Rates Sheet
        val sRates = wb.createSheet("Tax Rates")
        sRates.setColumnWidth(0, 15.0)
        sRates.setColumnWidth(1, 15.0)
        sRates.setColumnWidth(2, 20.0)
        sRates.setColumnWidth(3, 18.0)
        sRates.setColumnWidth(4, 18.0)
        sRates.setColumnWidth(5, 18.0)
        sRates.setColumnWidth(6, 18.0)
        sRates.setColumnWidth(7, 20.0)

        sRates.addStringRow("GST Rate %", "Invoices", "Taxable Value", "CGST", "SGST/UTGST", "IGST", "Cess", "Total Tax", isHeader = true)
        data.taxRateBreakdown.forEach { r ->
            sRates.addMixedRow(
                XlsxCell.Text("${r.ratePercentage}%"),
                XlsxCell.IntegerNumber(r.invoiceCount.toLong()),
                XlsxCell.Number(r.taxableValue),
                XlsxCell.Number(r.cgstAmount),
                XlsxCell.Number(r.sgstAmount),
                XlsxCell.Number(r.igstAmount),
                XlsxCell.Number(r.cessAmount),
                XlsxCell.Number(r.taxAmount, isBold = true)
            )
        }

        // 3. HSN-SAC Sheet
        val sHsn = wb.createSheet("HSN-SAC")
        sHsn.setColumnWidth(0, 16.0)
        sHsn.setColumnWidth(1, 28.0)
        sHsn.setColumnWidth(2, 12.0)
        sHsn.setColumnWidth(3, 14.0)
        sHsn.setColumnWidth(4, 18.0)
        sHsn.setColumnWidth(5, 18.0)

        sHsn.addStringRow("HSN/SAC", "Description", "UQC", "Total Qty", "Taxable Value", "Total GST", isHeader = true)
        data.hsnSacSummary.forEach { h ->
            sHsn.addMixedRow(
                XlsxCell.Text(h.hsnSac),
                XlsxCell.Text(h.description),
                XlsxCell.Text(h.uqc),
                XlsxCell.IntegerNumber(h.totalQuantity.toLong()),
                XlsxCell.Number(h.taxableValue),
                XlsxCell.Number(h.totalGst, isBold = true)
            )
        }

        FileOutputStream(targetFile).use { fos ->
            wb.writeTo(fos)
        }
    }

    fun generateGstr1Xlsx(
        data: Gstr1Data,
        profile: GstBusinessProfile,
        targetFile: File
    ) {
        val wb = XlsxWorkbook()

        // 1. Overview Sheet
        val sOverview = wb.createSheet("Overview")
        sOverview.setColumnWidth(0, 32.0)
        sOverview.setColumnWidth(1, 24.0)
        addBusinessHeader(sOverview, profile, "GSTR-1 Preparation Report (Outward Supplies)", data.periodLabel, data.dateRangeLabel)
        sOverview.addStringRow()
        sOverview.addStringRow("SECTION / SUMMARY", "AMOUNT", isHeader = true)
        sOverview.addMixedRow(XlsxCell.Text("Total Outward Supplies"), XlsxCell.Number(data.totalOutwardSupplies, isBold = true))
        sOverview.addMixedRow(XlsxCell.Text("Total Taxable Value"), XlsxCell.Number(data.taxableValue))
        sOverview.addMixedRow(XlsxCell.Text("Total Output Tax"), XlsxCell.Number(data.totalOutputGst, isBold = true))
        sOverview.addMixedRow(XlsxCell.Text("  - CGST"), XlsxCell.Number(data.cgstAmount))
        sOverview.addMixedRow(XlsxCell.Text("  - SGST/UTGST"), XlsxCell.Number(data.sgstUtgstAmount))
        sOverview.addMixedRow(XlsxCell.Text("  - IGST"), XlsxCell.Number(data.igstAmount))
        sOverview.addMixedRow(XlsxCell.Text("  - Cess"), XlsxCell.Number(data.cessAmount))
        sOverview.addMixedRow(XlsxCell.Text("Total Invoices Count"), XlsxCell.IntegerNumber(data.totalInvoices.toLong()))
        sOverview.addMixedRow(XlsxCell.Text("B2C Large Threshold Rule"), XlsxCell.Text("${data.b2cReportingRule.version} (> ₹${"%,.0f".format(data.b2cReportingRule.interStateLargeThreshold)})"))

        // 2. Table 4A: B2B Registered
        val sB2b = wb.createSheet("Table 4A B2B")
        sB2b.setColumnWidth(0, 28.0)
        sB2b.setColumnWidth(1, 20.0)
        sB2b.setColumnWidth(2, 14.0)
        sB2b.setColumnWidth(3, 18.0)
        sB2b.setColumnWidth(4, 18.0)
        sB2b.setColumnWidth(5, 20.0)
        sB2b.addStringRow("Customer Name", "Customer GSTIN", "Invoices", "Taxable Value", "Total GST", "Total Value", isHeader = true)
        data.b2bCustomers.forEach { c ->
            sB2b.addMixedRow(
                XlsxCell.Text(c.customerName),
                XlsxCell.Text(c.customerGstin),
                XlsxCell.IntegerNumber(c.invoiceCount.toLong()),
                XlsxCell.Number(c.taxableValue),
                XlsxCell.Number(c.totalGst),
                XlsxCell.Number(c.totalAmount, isBold = true)
            )
        }

        // 3. Table 5: B2C Large
        val sB2cL = wb.createSheet("Table 5 B2C Large")
        sB2cL.setColumnWidth(0, 18.0)
        sB2cL.setColumnWidth(1, 16.0)
        sB2cL.setColumnWidth(2, 18.0)
        sB2cL.setColumnWidth(3, 18.0)
        sB2cL.setColumnWidth(4, 20.0)
        sB2cL.addStringRow("Invoice No", "Place of Supply", "Taxable Value", "IGST", "Invoice Total", isHeader = true)
        data.b2cLargeInvoices.forEach { row ->
            sB2cL.addMixedRow(
                XlsxCell.Text(row.invoiceNumber),
                XlsxCell.Text(row.placeOfSupply),
                XlsxCell.Number(row.taxableValue),
                XlsxCell.Number(row.igstAmount),
                XlsxCell.Number(row.totalAmount, isBold = true)
            )
        }

        // 4. Table 7: B2C Others
        val sB2cO = wb.createSheet("Table 7 B2C Others")
        sB2cO.setColumnWidth(0, 20.0)
        sB2cO.setColumnWidth(1, 18.0)
        sB2cO.setColumnWidth(2, 14.0)
        sB2cO.setColumnWidth(3, 18.0)
        sB2cO.setColumnWidth(4, 18.0)
        sB2cO.setColumnWidth(5, 20.0)
        sB2cO.addStringRow("Place of Supply", "Supply Type", "Invoices", "Taxable Value", "Total GST", "Total Value", isHeader = true)
        data.b2cOthersList.forEach { o ->
            sB2cO.addMixedRow(
                XlsxCell.Text(o.placeOfSupply),
                XlsxCell.Text(o.supplyType),
                XlsxCell.IntegerNumber(o.invoiceCount.toLong()),
                XlsxCell.Number(o.taxableValue),
                XlsxCell.Number(o.totalGst),
                XlsxCell.Number(o.totalAmount, isBold = true)
            )
        }

        // 5. Table 8: Nil, Exempt, Non-GST
        val sT8 = wb.createSheet("Table 8 Nil-Exempt")
        sT8.setColumnWidth(0, 30.0)
        sT8.setColumnWidth(1, 16.0)
        sT8.setColumnWidth(2, 20.0)
        sT8.addStringRow("Supply Category", "Line Items", "Total Value", isHeader = true)
        sT8.addMixedRow(XlsxCell.Text("0% Taxable Supplies"), XlsxCell.IntegerNumber(data.zeroPercentTaxableCount.toLong()), XlsxCell.Number(data.zeroPercentTaxableAmount))
        sT8.addMixedRow(XlsxCell.Text("Nil Rated Supplies"), XlsxCell.IntegerNumber(data.nilRatedCount.toLong()), XlsxCell.Number(data.nilRatedAmount))
        sT8.addMixedRow(XlsxCell.Text("Exempted Supplies"), XlsxCell.IntegerNumber(data.exemptCount.toLong()), XlsxCell.Number(data.exemptAmount))
        sT8.addMixedRow(XlsxCell.Text("Non-GST Outward Supplies"), XlsxCell.IntegerNumber(data.nonGstCount.toLong()), XlsxCell.Number(data.nonGstAmount))
        sT8.addMixedRow(XlsxCell.Text("Total Nil / Exempt / Non-GST", isBold = true), XlsxCell.IntegerNumber((data.zeroPercentTaxableCount + data.nilRatedCount + data.exemptCount + data.nonGstCount).toLong(), isBold = true), XlsxCell.Number(data.totalNilExemptNonGstAmount, isBold = true))

        // 6. Table 12: HSN/SAC Summary
        val sHsn = wb.createSheet("Table 12 HSN-SAC")
        sHsn.setColumnWidth(0, 16.0)
        sHsn.setColumnWidth(1, 26.0)
        sHsn.setColumnWidth(2, 10.0)
        sHsn.setColumnWidth(3, 12.0)
        sHsn.setColumnWidth(4, 18.0)
        sHsn.setColumnWidth(5, 16.0)
        sHsn.setColumnWidth(6, 16.0)
        sHsn.setColumnWidth(7, 16.0)
        sHsn.setColumnWidth(8, 16.0)
        sHsn.setColumnWidth(9, 18.0)
        sHsn.addStringRow("HSN/SAC", "Description", "UQC", "Total Qty", "Taxable Value", "CGST", "SGST/UTGST", "IGST", "Cess", "Total Tax", isHeader = true)
        data.allHsnSacRows.forEach { h ->
            sHsn.addMixedRow(
                XlsxCell.Text(h.hsnSac),
                XlsxCell.Text(h.description),
                XlsxCell.Text(h.uqc),
                XlsxCell.IntegerNumber(h.totalQuantity.toLong()),
                XlsxCell.Number(h.taxableValue),
                XlsxCell.Number(h.cgstAmount),
                XlsxCell.Number(h.sgstAmount),
                XlsxCell.Number(h.igstAmount),
                XlsxCell.Number(h.cessAmount),
                XlsxCell.Number(h.totalTax, isBold = true)
            )
        }

        // 7. Table 13: Documents Issued
        val sDocs = wb.createSheet("Table 13 Documents")
        sDocs.setColumnWidth(0, 24.0)
        sDocs.setColumnWidth(1, 14.0)
        sDocs.setColumnWidth(2, 16.0)
        sDocs.setColumnWidth(3, 16.0)
        sDocs.setColumnWidth(4, 14.0)
        sDocs.setColumnWidth(5, 14.0)
        sDocs.setColumnWidth(6, 14.0)
        sDocs.addStringRow("Nature of Document", "Prefix", "From Serial", "To Serial", "Total Issued", "Cancelled", "Net Issued", isHeader = true)
        data.documentSeriesList.forEach { doc ->
            sDocs.addMixedRow(
                XlsxCell.Text(doc.documentType),
                XlsxCell.Text(doc.seriesPrefix),
                XlsxCell.Text(doc.fromNumber),
                XlsxCell.Text(doc.toNumber),
                XlsxCell.IntegerNumber(doc.totalIssued.toLong()),
                XlsxCell.IntegerNumber(doc.cancelledCount.toLong()),
                XlsxCell.IntegerNumber(doc.netIssued.toLong(), isBold = true)
            )
        }

        FileOutputStream(targetFile).use { fos ->
            wb.writeTo(fos)
        }
    }

    fun generateGstr3bXlsx(
        data: Gstr3bData,
        profile: GstBusinessProfile,
        targetFile: File
    ) {
        val wb = XlsxWorkbook()

        // 1. Overview Sheet
        val sOverview = wb.createSheet("Overview")
        sOverview.setColumnWidth(0, 32.0)
        sOverview.setColumnWidth(1, 24.0)
        addBusinessHeader(sOverview, profile, "GSTR-3B Monthly Return Preparation", data.periodLabel, data.dateRangeLabel)
        sOverview.addStringRow()
        sOverview.addStringRow("RETURN SUMMARY", "AMOUNT", isHeader = true)
        sOverview.addMixedRow(XlsxCell.Text("Total Outward Taxable Value"), XlsxCell.Number(data.outwardTaxableValue))
        sOverview.addMixedRow(XlsxCell.Text("Total Output GST (Collected)"), XlsxCell.Number(data.outputGst, isBold = true))
        sOverview.addMixedRow(XlsxCell.Text("  - CGST"), XlsxCell.Number(data.outputCgst))
        sOverview.addMixedRow(XlsxCell.Text("  - SGST"), XlsxCell.Number(data.outputSgst))
        sOverview.addMixedRow(XlsxCell.Text("  - IGST"), XlsxCell.Number(data.outputIgst))
        sOverview.addMixedRow(XlsxCell.Text("  - Cess"), XlsxCell.Number(data.outputCess))
        sOverview.addMixedRow(XlsxCell.Text("Total Eligible ITC Available"), XlsxCell.Number(data.eligibleItc, isBold = true))
        sOverview.addMixedRow(XlsxCell.Text("Estimated Net GST Payable in Cash", isBold = true), XlsxCell.Number(data.estimatedNetGst, isBold = true))

        // 2. Table 3.1 Outward Supplies
        val sT31 = wb.createSheet("Table 3.1 Outward")
        sT31.setColumnWidth(0, 34.0)
        sT31.setColumnWidth(1, 18.0)
        sT31.setColumnWidth(2, 16.0)
        sT31.setColumnWidth(3, 16.0)
        sT31.setColumnWidth(4, 16.0)
        sT31.setColumnWidth(5, 16.0)
        sT31.addStringRow("Nature of Supply", "Taxable Value", "IGST", "CGST", "SGST", "Cess", isHeader = true)
        listOf(
            data.outwardTaxableSupplies,
            data.zeroRatedSupplies,
            data.nilExemptSupplies,
            data.reverseChargeInward,
            data.nonGstOutward
        ).forEach { row ->
            sT31.addMixedRow(
                XlsxCell.Text(row.description),
                XlsxCell.Number(row.taxableValue),
                XlsxCell.Number(row.igstAmount),
                XlsxCell.Number(row.cgstAmount),
                XlsxCell.Number(row.sgstAmount),
                XlsxCell.Number(row.cessAmount)
            )
        }

        // 3. Table 3.2 Interstate
        val sT32 = wb.createSheet("Table 3.2 Interstate")
        sT32.setColumnWidth(0, 24.0)
        sT32.setColumnWidth(1, 20.0)
        sT32.setColumnWidth(2, 20.0)
        sT32.addStringRow("Place of Supply (State)", "Taxable Value", "Integrated Tax (IGST)", isHeader = true)
        data.interstateSuppliesList.forEach { s ->
            sT32.addMixedRow(
                XlsxCell.Text("${s.placeOfSupplyCode} - ${s.placeOfSupplyName}"),
                XlsxCell.Number(s.taxableValue),
                XlsxCell.Number(s.igstAmount, isBold = true)
            )
        }

        // 4. Table 4 Eligible ITC
        val sT4 = wb.createSheet("Table 4 Eligible ITC")
        sT4.setColumnWidth(0, 32.0)
        sT4.setColumnWidth(1, 16.0)
        sT4.setColumnWidth(2, 16.0)
        sT4.setColumnWidth(3, 16.0)
        sT4.setColumnWidth(4, 16.0)
        sT4.addStringRow("Details", "IGST", "CGST", "SGST", "Cess", isHeader = true)
        sT4.addMixedRow(
            XlsxCell.Text("(A) ITC Available - All Other ITC"),
            XlsxCell.Number(data.itcData.itcAvailableAllOther.igstAmount),
            XlsxCell.Number(data.itcData.itcAvailableAllOther.cgstAmount),
            XlsxCell.Number(data.itcData.itcAvailableAllOther.sgstAmount),
            XlsxCell.Number(data.itcData.itcAvailableAllOther.cessAmount)
        )
        sT4.addMixedRow(
            XlsxCell.Text("(B) ITC Reversed - Rules 42 & 43"),
            XlsxCell.Number(data.itcData.itcReversedRules4243.igstAmount),
            XlsxCell.Number(data.itcData.itcReversedRules4243.cgstAmount),
            XlsxCell.Number(data.itcData.itcReversedRules4243.sgstAmount),
            XlsxCell.Number(data.itcData.itcReversedRules4243.cessAmount)
        )
        sT4.addMixedRow(
            XlsxCell.Text("(C) Net ITC Available (A) - (B)", isBold = true),
            XlsxCell.Number(data.itcData.netEligibleItc.igstAmount, isBold = true),
            XlsxCell.Number(data.itcData.netEligibleItc.cgstAmount, isBold = true),
            XlsxCell.Number(data.itcData.netEligibleItc.sgstAmount, isBold = true),
            XlsxCell.Number(data.itcData.netEligibleItc.cessAmount, isBold = true)
        )
        sT4.addMixedRow(
            XlsxCell.Text("(D) Ineligible / Blocked ITC Sec 17(5)"),
            XlsxCell.Number(data.itcData.ineligibleBlockedItc.igstAmount),
            XlsxCell.Number(data.itcData.ineligibleBlockedItc.cgstAmount),
            XlsxCell.Number(data.itcData.ineligibleBlockedItc.sgstAmount),
            XlsxCell.Number(data.itcData.ineligibleBlockedItc.cessAmount)
        )

        // 5. Payment of Tax
        val sT6 = wb.createSheet("Payment of Tax")
        sT6.setColumnWidth(0, 24.0)
        sT6.setColumnWidth(1, 18.0)
        sT6.setColumnWidth(2, 18.0)
        sT6.setColumnWidth(3, 18.0)
        sT6.setColumnWidth(4, 18.0)
        sT6.addStringRow("Tax Component", "Output Tax Payable", "Eligible ITC", "Adjustments", "Cash Payable", isHeader = true)
        sT6.addMixedRow(
            XlsxCell.Text("Integrated Tax (IGST)"),
            XlsxCell.Number(data.taxPosition.outputGst.igstAmount),
            XlsxCell.Number(data.taxPosition.netEligibleItc.igstAmount),
            XlsxCell.Number(data.taxPosition.netAdjustments.igstAmount),
            XlsxCell.Number(kotlin.math.max(0.0, data.taxPosition.outputGst.igstAmount - data.taxPosition.netEligibleItc.igstAmount + data.taxPosition.netAdjustments.igstAmount), isBold = true)
        )
        sT6.addMixedRow(
            XlsxCell.Text("Central Tax (CGST)"),
            XlsxCell.Number(data.taxPosition.outputGst.cgstAmount),
            XlsxCell.Number(data.taxPosition.netEligibleItc.cgstAmount),
            XlsxCell.Number(data.taxPosition.netAdjustments.cgstAmount),
            XlsxCell.Number(kotlin.math.max(0.0, data.taxPosition.outputGst.cgstAmount - data.taxPosition.netEligibleItc.cgstAmount + data.taxPosition.netAdjustments.cgstAmount), isBold = true)
        )
        sT6.addMixedRow(
            XlsxCell.Text("State/UT Tax (SGST)"),
            XlsxCell.Number(data.taxPosition.outputGst.sgstAmount),
            XlsxCell.Number(data.taxPosition.netEligibleItc.sgstAmount),
            XlsxCell.Number(data.taxPosition.netAdjustments.sgstAmount),
            XlsxCell.Number(kotlin.math.max(0.0, data.taxPosition.outputGst.sgstAmount - data.taxPosition.netEligibleItc.sgstAmount + data.taxPosition.netAdjustments.sgstAmount), isBold = true)
        )
        sT6.addMixedRow(
            XlsxCell.Text("Cess"),
            XlsxCell.Number(data.taxPosition.outputGst.cessAmount),
            XlsxCell.Number(data.taxPosition.netEligibleItc.cessAmount),
            XlsxCell.Number(data.taxPosition.netAdjustments.cessAmount),
            XlsxCell.Number(kotlin.math.max(0.0, data.taxPosition.outputGst.cessAmount - data.taxPosition.netEligibleItc.cessAmount + data.taxPosition.netAdjustments.cessAmount), isBold = true)
        )

        FileOutputStream(targetFile).use { fos ->
            wb.writeTo(fos)
        }
    }

    fun generateComplianceHealthXlsx(
        data: GstAnalyticsData,
        profile: GstBusinessProfile,
        targetFile: File
    ) {
        val wb = XlsxWorkbook()

        // 1. Overview Sheet
        val sOverview = wb.createSheet("Health Overview")
        sOverview.setColumnWidth(0, 32.0)
        sOverview.setColumnWidth(1, 24.0)
        addBusinessHeader(sOverview, profile, "GST Compliance & Data Health Diagnostic Report", data.periodLabel, data.dateRangeLabel)
        sOverview.addStringRow()
        sOverview.addStringRow("HEALTH METRIC", "STATUS", isHeader = true)
        sOverview.addMixedRow(XlsxCell.Text("Overall Health Status"), XlsxCell.Text(data.statusTitle, isBold = true))
        sOverview.addMixedRow(XlsxCell.Text("Errors (Blocks Reliable Filing)"), XlsxCell.IntegerNumber(data.errorCount.toLong()))
        sOverview.addMixedRow(XlsxCell.Text("Warnings (Items Requiring Review)"), XlsxCell.IntegerNumber(data.warningCount.toLong()))
        sOverview.addMixedRow(XlsxCell.Text("Passed Compliance Checks"), XlsxCell.IntegerNumber(data.passedCount.toLong()))
        sOverview.addMixedRow(XlsxCell.Text("Preserved Legacy Invoices"), XlsxCell.IntegerNumber(data.legacyCount.toLong()))

        // 2. Reconciliation Matrix
        val sRecon = wb.createSheet("Reconciliation Matrix")
        sRecon.setColumnWidth(0, 30.0)
        sRecon.setColumnWidth(1, 18.0)
        sRecon.setColumnWidth(2, 18.0)
        sRecon.setColumnWidth(3, 18.0)
        sRecon.setColumnWidth(4, 16.0)
        sRecon.addStringRow("Metric", "GST Summary", "GSTR-1", "GSTR-3B", "Status", isHeader = true)
        data.reconciliationList.forEach { r ->
            sRecon.addMixedRow(
                XlsxCell.Text(r.metricName),
                XlsxCell.Number(r.summaryValue),
                XlsxCell.Number(r.gstr1Value),
                XlsxCell.Number(r.gstr3bValue),
                XlsxCell.Text(if (r.isMatched) "MATCHED" else "MISMATCH", isBold = true)
            )
        }

        // 3. Issues Log
        val sIssues = wb.createSheet("Compliance Issues Log")
        sIssues.setColumnWidth(0, 14.0)
        sIssues.setColumnWidth(1, 22.0)
        sIssues.setColumnWidth(2, 28.0)
        sIssues.setColumnWidth(3, 40.0)
        sIssues.setColumnWidth(4, 30.0)
        sIssues.setColumnWidth(5, 30.0)
        sIssues.addStringRow("Severity", "Category", "Title", "Description", "Suggested Action", "Affected Record IDs", isHeader = true)
        data.issues.forEach { issue ->
            sIssues.addMixedRow(
                XlsxCell.Text(issue.severity.name),
                XlsxCell.Text(issue.category.label),
                XlsxCell.Text(issue.title),
                XlsxCell.Text(issue.description),
                XlsxCell.Text(issue.suggestedAction),
                XlsxCell.Text(issue.affectedRecordIds.joinToString(", "))
            )
        }

        FileOutputStream(targetFile).use { fos ->
            wb.writeTo(fos)
        }
    }

    private fun addBusinessHeader(
        sheet: XlsxSheet,
        profile: GstBusinessProfile,
        reportTitle: String,
        periodLabel: String,
        dateRangeLabel: String
    ) {
        sheet.addStringRow(profile.businessName)
        sheet.addStringRow("GSTIN: ${profile.gstin}")
        sheet.addStringRow(reportTitle)
        sheet.addStringRow("Period: $periodLabel ($dateRangeLabel)")
        sheet.addStringRow("Prepared from POS records. Review before filing.")
    }
}
