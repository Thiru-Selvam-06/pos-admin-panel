package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.export.*
import com.example.data.model.*
import com.example.data.repository.GstReportEngine
import com.example.data.util.GstCalculationEngine
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.math.BigDecimal
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GstExportUnitTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private val testProfile = GstBusinessProfile(
        businessName = "Apex Retail Store",
        gstin = "27AABCU9603R1ZM",
        address = "100 Market Street, Suite 400, Mumbai, Maharashtra",
        phone = "+91 98765 43210",
        currencySymbol = "₹"
    )

    private lateinit var sampleSummary: GstSummaryData
    private lateinit var sampleGstr1: Gstr1Data
    private lateinit var sampleGstr3b: Gstr3bData
    private lateinit var sampleAnalytics: GstAnalyticsData

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()

        // 1. B2B Intrastate sale
        val item1 = SaleItemEntity(
            id = 1L,
            saleId = 1L,
            productId = 1L,
            productName = "Coffee Beans",
            category = "Beverages",
            quantity = 2,
            unitPrice = 500.0,
            unitCost = 300.0,
            totalPrice = 1180.0,
            hsnSac = "0901",
            uqc = "KGS",
            gstClassification = GstClassification.TAXABLE.name,
            taxRate = 18.0,
            pricingMode = "EXCLUSIVE",
            grossValue = 1000.0,
            itemDiscount = 0.0,
            taxableAmount = 1000.0,
            cgstAmount = 90.0,
            sgstAmount = 90.0,
            utgstAmount = 0.0,
            igstAmount = 0.0,
            cessAmount = 0.0,
            totalTax = 180.0,
            lineTotal = 1180.0
        )

        val sale1 = SaleWithItems(
            sale = SaleEntity(
                id = 1L,
                receiptNumber = "INV-2026-001",
                timestamp = 1726000000000L,
                subtotal = 1000.0,
                taxRate = 18.0,
                taxAmount = 180.0,
                discountAmount = 0.0,
                totalAmount = 1180.0,
                totalCost = 600.0,
                paymentMethod = "CASH",
                amountTendered = 1180.0,
                changeGiven = 0.0,
                status = "COMPLETED",
                customerName = "Raja Cafe Private Limited",
                invoiceNumber = "INV-2026-001",
                invoiceDate = 1726000000000L,
                customerGstin = "27AAACB2212M1Z5",
                customerRegistrationStatus = "REGISTERED",
                supplierStateCode = "27",
                recipientStateCode = "27",
                placeOfSupplyStateCode = "27",
                supplyType = "INTRASTATE",
                taxableAmount = 1000.0,
                cgstAmount = 90.0,
                sgstAmount = 90.0,
                totalTax = 180.0,
                invoiceClassification = "B2B",
                taxSnapshotVersion = "V1_CENTRAL",
                taxDataCompleteness = "COMPLETE"
            ),
            items = listOf(item1)
        )

        // 2. B2C Intrastate sale
        val item2 = SaleItemEntity(
            id = 2L,
            saleId = 2L,
            productId = 2L,
            productName = "Tea Leaves",
            category = "Beverages",
            quantity = 5,
            unitPrice = 200.0,
            unitCost = 120.0,
            totalPrice = 1050.0,
            hsnSac = "0902",
            uqc = "KGS",
            gstClassification = GstClassification.TAXABLE.name,
            taxRate = 5.0,
            pricingMode = "EXCLUSIVE",
            grossValue = 1000.0,
            itemDiscount = 0.0,
            taxableAmount = 1000.0,
            cgstAmount = 25.0,
            sgstAmount = 25.0,
            utgstAmount = 0.0,
            igstAmount = 0.0,
            cessAmount = 0.0,
            totalTax = 50.0,
            lineTotal = 1050.0
        )

        val sale2 = SaleWithItems(
            sale = SaleEntity(
                id = 2L,
                receiptNumber = "INV-2026-002",
                timestamp = 1726050000000L,
                subtotal = 1000.0,
                taxRate = 5.0,
                taxAmount = 50.0,
                discountAmount = 0.0,
                totalAmount = 1050.0,
                totalCost = 600.0,
                paymentMethod = "CARD",
                amountTendered = 1050.0,
                changeGiven = 0.0,
                status = "COMPLETED",
                customerName = "Retail Customer",
                invoiceNumber = "INV-2026-002",
                invoiceDate = 1726050000000L,
                customerGstin = "",
                customerRegistrationStatus = "UNREGISTERED",
                supplierStateCode = "27",
                recipientStateCode = "27",
                placeOfSupplyStateCode = "27",
                supplyType = "INTRASTATE",
                taxableAmount = 1000.0,
                cgstAmount = 25.0,
                sgstAmount = 25.0,
                totalTax = 50.0,
                invoiceClassification = "B2C_OTHERS",
                taxSnapshotVersion = "V1_CENTRAL",
                taxDataCompleteness = "COMPLETE"
            ),
            items = listOf(item2)
        )

        // 3. Purchase Entity
        val purchase = PurchaseEntity(
            id = 1L,
            purchaseNumber = "PUR-2026-88",
            supplierName = "Wholesale Beans Ltd",
            supplierGstin = "27AABCT3344K1ZZ",
            supplierStateCode = "27",
            invoiceDate = 1726000000000L,
            postingDate = 1726000000000L,
            financialYear = "2026-2027",
            placeOfSupplyStateCode = "27",
            taxableAmount = 800.0,
            cgstAmount = 72.0,
            sgstAmount = 72.0,
            utgstAmount = 0.0,
            igstAmount = 0.0,
            cessAmount = 0.0,
            totalTax = 144.0,
            totalAmount = 944.0,
            itcEligibility = ItcEligibilityCategory.ELIGIBLE.name,
            status = "FINALIZED"
        )

        val sales = listOf(sale1, sale2)
        val purchases = listOf(purchase)
        val notes = emptyList<CreditDebitNoteEntity>()

        sampleSummary = GstReportEngine.compileGstSummary(
            periodLabel = "September 2026",
            startTime = 1725148800000L,
            endTime = 1727740799000L,
            salesWithItems = sales,
            purchases = purchases,
            creditDebitNotes = notes
        )
        sampleGstr1 = GstReportEngine.compileGstr1(
            periodLabel = "September 2026",
            startTime = 1725148800000L,
            endTime = 1727740799000L,
            salesWithItems = sales,
            creditDebitNotes = notes
        )
        sampleGstr3b = GstReportEngine.compileGstr3b(
            periodLabel = "September 2026",
            startTime = 1725148800000L,
            endTime = 1727740799000L,
            salesWithItems = sales,
            purchases = purchases,
            creditDebitNotes = notes
        )
        sampleAnalytics = GstReportEngine.compileGstAnalytics(
            periodLabel = "September 2026",
            startTime = 1725148800000L,
            endTime = 1727740799000L,
            salesWithItems = sales,
            purchases = purchases,
            creditDebitNotes = notes
        )
    }

    // -------------------------------------------------------------------------
    // TEST 1: GST SUMMARY PDF GENERATION
    // -------------------------------------------------------------------------
    @Test
    fun test1_gstSummaryPdfGeneration() {
        val targetFile = tempFolder.newFile("GST_Summary_Test.pdf")
        GstPdfExporter.generateGstSummaryPdf(sampleSummary, testProfile, targetFile)

        assertTrue(targetFile.exists())
        assertTrue("PDF file size should be > 0 bytes", targetFile.length() > 500)
    }

    // -------------------------------------------------------------------------
    // TEST 2: GSTR-1 PDF GENERATION
    // -------------------------------------------------------------------------
    @Test
    fun test2_gstr1PdfGeneration() {
        val targetFile = tempFolder.newFile("GSTR1_Preparation_Test.pdf")
        GstPdfExporter.generateGstr1Pdf(sampleGstr1, testProfile, targetFile)

        assertTrue(targetFile.exists())
        assertTrue("PDF file size should be > 0 bytes", targetFile.length() > 500)
    }

    // -------------------------------------------------------------------------
    // TEST 3: GSTR-3B PDF GENERATION
    // -------------------------------------------------------------------------
    @Test
    fun test3_gstr3bPdfGeneration() {
        val targetFile = tempFolder.newFile("GSTR3B_Preparation_Test.pdf")
        GstPdfExporter.generateGstr3bPdf(sampleGstr3b, testProfile, targetFile)

        assertTrue(targetFile.exists())
        assertTrue("PDF file size should be > 0 bytes", targetFile.length() > 500)
    }

    // -------------------------------------------------------------------------
    // TEST 4: COMPLIANCE & DATA HEALTH PDF GENERATION
    // -------------------------------------------------------------------------
    @Test
    fun test4_complianceHealthPdfGeneration() {
        val targetFile = tempFolder.newFile("GST_Data_Health_Test.pdf")
        GstPdfExporter.generateComplianceHealthPdf(sampleAnalytics, testProfile, targetFile)

        assertTrue(targetFile.exists())
        assertTrue("PDF file size should be > 0 bytes", targetFile.length() > 500)
    }

    // -------------------------------------------------------------------------
    // TEST 5: GST SUMMARY XLSX WORKBOOK STRUCTURE
    // -------------------------------------------------------------------------
    @Test
    fun test5_gstSummaryXlsxWorkbookStructure() {
        val targetFile = tempFolder.newFile("GST_Summary_Test.xlsx")
        GstXlsxExporter.generateGstSummaryXlsx(sampleSummary, testProfile, targetFile)

        assertTrue(targetFile.exists())
        assertTrue("XLSX file size should be > 0 bytes", targetFile.length() > 1000)

        // Verify valid OpenXML ZIP package structure
        ZipFile(targetFile).use { zip ->
            assertNotNull(zip.getEntry("[Content_Types].xml"))
            assertNotNull(zip.getEntry("_rels/.rels"))
            assertNotNull(zip.getEntry("xl/workbook.xml"))
            assertNotNull(zip.getEntry("xl/styles.xml"))
            assertNotNull(zip.getEntry("xl/worksheets/sheet1.xml"))
            assertNotNull(zip.getEntry("xl/worksheets/sheet2.xml"))
        }
    }

    // -------------------------------------------------------------------------
    // TEST 6: GSTR-1 MULTI-SHEET XLSX WORKBOOK
    // -------------------------------------------------------------------------
    @Test
    fun test6_gstr1XlsxWorkbookMultiSheet() {
        val targetFile = tempFolder.newFile("GSTR1_Preparation_Test.xlsx")
        GstXlsxExporter.generateGstr1Xlsx(sampleGstr1, testProfile, targetFile)

        assertTrue(targetFile.exists())
        ZipFile(targetFile).use { zip ->
            // GSTR-1 must produce multiple statutory sheets (Overview, Table 4A B2B, Table 5 B2C Large, Table 7 B2C Others, Table 12 HSN, Table 13 Docs)
            assertNotNull(zip.getEntry("xl/worksheets/sheet1.xml"))
            assertNotNull(zip.getEntry("xl/worksheets/sheet2.xml"))
            assertNotNull(zip.getEntry("xl/worksheets/sheet3.xml"))
            assertNotNull(zip.getEntry("xl/worksheets/sheet4.xml"))
            assertNotNull(zip.getEntry("xl/worksheets/sheet5.xml"))
            assertNotNull(zip.getEntry("xl/worksheets/sheet6.xml"))
        }
    }

    // -------------------------------------------------------------------------
    // TEST 7: GSTR-3B MULTI-SHEET XLSX WORKBOOK
    // -------------------------------------------------------------------------
    @Test
    fun test7_gstr3bXlsxWorkbookMultiSheet() {
        val targetFile = tempFolder.newFile("GSTR3B_Preparation_Test.xlsx")
        GstXlsxExporter.generateGstr3bXlsx(sampleGstr3b, testProfile, targetFile)

        assertTrue(targetFile.exists())
        ZipFile(targetFile).use { zip ->
            assertNotNull(zip.getEntry("xl/worksheets/sheet1.xml"))
            assertNotNull(zip.getEntry("xl/worksheets/sheet2.xml"))
            assertNotNull(zip.getEntry("xl/worksheets/sheet3.xml"))
            assertNotNull(zip.getEntry("xl/worksheets/sheet4.xml"))
            assertNotNull(zip.getEntry("xl/worksheets/sheet5.xml"))
        }
    }

    // -------------------------------------------------------------------------
    // TEST 8: COMPLIANCE HEALTH XLSX WORKBOOK
    // -------------------------------------------------------------------------
    @Test
    fun test8_complianceHealthXlsxWorkbook() {
        val targetFile = tempFolder.newFile("GST_Data_Health_Test.xlsx")
        GstXlsxExporter.generateComplianceHealthXlsx(sampleAnalytics, testProfile, targetFile)

        assertTrue(targetFile.exists())
        ZipFile(targetFile).use { zip ->
            assertNotNull(zip.getEntry("xl/worksheets/sheet1.xml"))
            assertNotNull(zip.getEntry("xl/worksheets/sheet2.xml"))
            assertNotNull(zip.getEntry("xl/worksheets/sheet3.xml"))
        }
    }

    // -------------------------------------------------------------------------
    // TEST 9: GST SUMMARY CSV WITH UTF-8 BOM AND ESCAPING
    // -------------------------------------------------------------------------
    @Test
    fun test9_gstSummaryCsvUtf8BomAndEscaping() {
        val targetFile = tempFolder.newFile("GST_Summary_Test.csv")
        GstCsvExporter.generateGstSummaryCsv(sampleSummary, testProfile, targetFile)

        assertTrue(targetFile.exists())
        val content = targetFile.readText(Charsets.UTF_8)
        assertTrue("Must start with UTF-8 BOM for Excel compatibility", content.startsWith("\uFEFF"))
        assertTrue("Must contain business name", content.contains("Apex Retail Store"))
        assertTrue("Must contain GSTIN", content.contains("27AABCU9603R1ZM"))
        assertTrue("Must contain Total Outward Supplies", content.contains("Total Outward Supplies (Turnover)"))
        assertTrue("Must contain Total Taxable Sales", content.contains("Taxable Sales (Net of Notes)"))
    }

    // -------------------------------------------------------------------------
    // TEST 10: GSTR-1 CSV FORMAT AND VALUES
    // -------------------------------------------------------------------------
    @Test
    fun test10_gstr1CsvFormatAndValues() {
        val targetFile = tempFolder.newFile("GSTR1_Preparation_Test.csv")
        GstCsvExporter.generateGstr1Csv(sampleGstr1, testProfile, targetFile)

        val content = targetFile.readText(Charsets.UTF_8)
        assertTrue(content.contains("TABLE 4A: B2B REGISTERED SUPPLIES"))
        assertTrue(content.contains("Raja Cafe Private Limited"))
        assertTrue(content.contains("27AAACB2212M1Z5"))
        assertTrue(content.contains("TABLE 12: HSN/SAC SUMMARY"))
        assertTrue(content.contains("0901"))
    }

    // -------------------------------------------------------------------------
    // TEST 11: GSTR-3B CSV FORMAT AND VALUES
    // -------------------------------------------------------------------------
    @Test
    fun test11_gstr3bCsvFormatAndValues() {
        val targetFile = tempFolder.newFile("GSTR3B_Preparation_Test.csv")
        GstCsvExporter.generateGstr3bCsv(sampleGstr3b, testProfile, targetFile)

        val content = targetFile.readText(Charsets.UTF_8)
        assertTrue(content.contains("TABLE 3.1: DETAILS OF OUTWARD SUPPLIES"))
        assertTrue(content.contains("TABLE 4: ELIGIBLE INPUT TAX CREDIT (ITC)"))
        assertTrue(content.contains("SECTION 6.1: PAYMENT OF TAX"))
    }

    // -------------------------------------------------------------------------
    // TEST 12: COMPLIANCE HEALTH CSV
    // -------------------------------------------------------------------------
    @Test
    fun test12_complianceHealthCsv() {
        val targetFile = tempFolder.newFile("GST_Data_Health_Test.csv")
        GstCsvExporter.generateComplianceHealthCsv(sampleAnalytics, testProfile, targetFile)

        val content = targetFile.readText(Charsets.UTF_8)
        assertTrue(content.contains("DATA HEALTH STATUS"))
        assertTrue(content.contains("REPORT RECONCILIATION"))
        assertTrue(content.contains("COMPLIANCE ISSUES LOG"))
    }

    // -------------------------------------------------------------------------
    // TEST 13: GST SUMMARY JSON STRUCTURED DATA
    // -------------------------------------------------------------------------
    @Test
    fun test13_gstSummaryJsonStructuredData() {
        val targetFile = tempFolder.newFile("GST_Summary_Test.json")
        GstJsonExporter.generateGstSummaryJson(sampleSummary, testProfile, targetFile)

        val json = JSONObject(targetFile.readText(Charsets.UTF_8))
        assertEquals("GST_SUMMARY", json.getString("reportType"))
        assertEquals("27AABCU9603R1ZM", json.getJSONObject("businessProfile").getString("gstin"))
        assertEquals(2000.0, json.getJSONObject("sales").getDouble("taxableSales"), 0.01)
        assertEquals(230.0, json.getJSONObject("sales").getDouble("totalOutputGst"), 0.01)
        assertEquals(144.0, json.getJSONObject("purchases").getDouble("netEligibleItc"), 0.01)
    }

    // -------------------------------------------------------------------------
    // TEST 14: GSTR-1 JSON STRUCTURED DATA
    // -------------------------------------------------------------------------
    @Test
    fun test14_gstr1JsonStructuredData() {
        val targetFile = tempFolder.newFile("GSTR1_Preparation_Test.json")
        GstJsonExporter.generateGstr1Json(sampleGstr1, testProfile, targetFile)

        val json = JSONObject(targetFile.readText(Charsets.UTF_8))
        assertEquals("GSTR_1", json.getString("reportType"))
        assertTrue(json.has("table4A_B2B"))
        assertTrue(json.has("table5_B2CLarge"))
        assertTrue(json.has("table7_B2COthers"))
        assertTrue(json.has("table12_HsnSac"))

        val b2bArray = json.getJSONArray("table4A_B2B")
        assertEquals(1, b2bArray.length())
        assertEquals("Raja Cafe Private Limited", b2bArray.getJSONObject(0).getString("customerName"))
    }

    // -------------------------------------------------------------------------
    // TEST 15: GSTR-3B JSON STRUCTURED DATA
    // -------------------------------------------------------------------------
    @Test
    fun test15_gstr3bJsonStructuredData() {
        val targetFile = tempFolder.newFile("GSTR3B_Preparation_Test.json")
        GstJsonExporter.generateGstr3bJson(sampleGstr3b, testProfile, targetFile)

        val json = JSONObject(targetFile.readText(Charsets.UTF_8))
        assertEquals("GSTR_3B", json.getString("reportType"))
        assertEquals(2000.0, json.getJSONObject("overview").getDouble("outwardTaxableValue"), 0.01)
        assertEquals(230.0, json.getJSONObject("overview").getDouble("outputGst"), 0.01)
        assertEquals(144.0, json.getJSONObject("overview").getDouble("eligibleItc"), 0.01)
    }

    // -------------------------------------------------------------------------
    // TEST 16: COMPLIANCE HEALTH JSON STRUCTURED DATA
    // -------------------------------------------------------------------------
    @Test
    fun test16_complianceHealthJsonStructuredData() {
        val targetFile = tempFolder.newFile("GST_Data_Health_Test.json")
        GstJsonExporter.generateComplianceHealthJson(sampleAnalytics, testProfile, targetFile)

        val json = JSONObject(targetFile.readText(Charsets.UTF_8))
        assertEquals("GST_DATA_HEALTH", json.getString("reportType"))
        assertTrue(json.getJSONObject("summary").has("passedCount"))
        assertTrue(json.has("issues"))
    }

    // -------------------------------------------------------------------------
    // TEST 17: EXPORT EMPTY DATASETS
    // -------------------------------------------------------------------------
    @Test
    fun test17_exportEmptyDatasets() {
        val emptySummary = GstReportEngine.compileGstSummary("September 2026", 1725148800000L, 1727740799000L, emptyList(), emptyList(), emptyList())
        val emptyGstr1 = GstReportEngine.compileGstr1("September 2026", 1725148800000L, 1727740799000L, emptyList(), emptyList())
        val emptyGstr3b = GstReportEngine.compileGstr3b("September 2026", 1725148800000L, 1727740799000L, emptyList(), emptyList(), emptyList())
        val emptyAnalytics = GstReportEngine.compileGstAnalytics("September 2026", 1725148800000L, 1727740799000L, emptyList(), emptyList(), emptyList())

        // PDF on empty
        val pdfFile = tempFolder.newFile("Empty_Summary.pdf")
        GstPdfExporter.generateGstSummaryPdf(emptySummary, testProfile, pdfFile)
        assertTrue(pdfFile.length() > 0)

        // XLSX on empty
        val xlsxFile = tempFolder.newFile("Empty_GSTR1.xlsx")
        GstXlsxExporter.generateGstr1Xlsx(emptyGstr1, testProfile, xlsxFile)
        assertTrue(xlsxFile.length() > 0)

        // CSV on empty
        val csvFile = tempFolder.newFile("Empty_GSTR3B.csv")
        GstCsvExporter.generateGstr3bCsv(emptyGstr3b, testProfile, csvFile)
        assertTrue(csvFile.length() > 0)

        // JSON on empty
        val jsonFile = tempFolder.newFile("Empty_Analytics.json")
        GstJsonExporter.generateComplianceHealthJson(emptyAnalytics, testProfile, jsonFile)
        assertTrue(jsonFile.length() > 0)
    }

    // -------------------------------------------------------------------------
    // TEST 18: EXPORT LARGE DATASETS PAGINATION
    // -------------------------------------------------------------------------
    @Test
    fun test18_exportLargeDatasetsPagination() {
        val largeHsnList = (1..60).map { i ->
            Gstr1HsnSacRow(
                hsnSac = "09%02d".format(i),
                description = "Spice Grade Item $i",
                uqc = "KGS",
                totalQuantity = i * 10,
                invoiceCount = i,
                taxableValue = i * 1000.0,
                gstRate = 18.0,
                cgstAmount = i * 90.0,
                sgstAmount = i * 90.0,
                igstAmount = 0.0,
                cessAmount = 0.0,
                totalTax = i * 180.0
            )
        }

        val largeGstr1 = sampleGstr1.copy(allHsnSacRows = largeHsnList)
        val pdfFile = tempFolder.newFile("Large_GSTR1.pdf")
        GstPdfExporter.generateGstr1Pdf(largeGstr1, testProfile, pdfFile)
        assertTrue("PDF with large dataset should succeed", pdfFile.length() > 1000)

        val xlsxFile = tempFolder.newFile("Large_GSTR1.xlsx")
        GstXlsxExporter.generateGstr1Xlsx(largeGstr1, testProfile, xlsxFile)
        assertTrue("XLSX with large dataset should succeed", xlsxFile.length() > 1000)
    }

    // -------------------------------------------------------------------------
    // TEST 19: SANITIZED EXPORT FILENAMES VIA EXPORT MANAGER
    // -------------------------------------------------------------------------
    @Test
    fun test19_sanitizedExportFilenames() = runBlocking {
        val resultPdf = GstExportManager.exportReport(
            context = context,
            exportType = GstExportType.GSTR_1,
            exportFormat = GstExportFormat.PDF,
            profile = testProfile,
            summaryData = sampleSummary,
            gstr1Data = sampleGstr1,
            gstr3bData = sampleGstr3b,
            analyticsData = sampleAnalytics
        )

        assertFalse("Filename must not contain illegal slashes", resultPdf.fileName.contains("/"))
        assertFalse("Filename must not contain spaces", resultPdf.fileName.contains(" "))
        assertTrue("Filename must end with .pdf", resultPdf.fileName.endsWith(".pdf"))
        assertTrue("Result file must exist", resultPdf.file.exists())
        assertTrue("Result file size must be > 0", resultPdf.sizeBytes > 0)
    }

    // -------------------------------------------------------------------------
    // TEST 20: SINGLE SOURCE OF TRUTH VALUES MATCH UI MODELS
    // -------------------------------------------------------------------------
    @Test
    fun test20_singleSourceOfTruthExportValuesMatchUiModels() {
        val targetCsv = tempFolder.newFile("Reconciliation_Test.csv")
        GstCsvExporter.generateGstSummaryCsv(sampleSummary, testProfile, targetCsv)
        val csvContent = targetCsv.readText(Charsets.UTF_8)

        // Exact formatted numbers in CSV must match the domain models without alteration
        val expectedTaxable = String.format(java.util.Locale.US, "%.2f", sampleSummary.taxableSales)
        val expectedOutputGst = String.format(java.util.Locale.US, "%.2f", sampleSummary.totalOutputGst)
        val expectedItc = String.format(java.util.Locale.US, "%.2f", sampleSummary.netEligibleItc)

        assertTrue(csvContent.contains(expectedTaxable))
        assertTrue(csvContent.contains(expectedOutputGst))
        assertTrue(csvContent.contains(expectedItc))
    }
}
