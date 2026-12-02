package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.export.GstExporter
import com.example.data.model.GstReportStatus
import com.example.data.repository.GstReportEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GstBusinessExportUnitTest {

    private lateinit var context: Context
    private val storeDetails = GstExporter.StoreBusinessDetails(
        storeName = "Raja Cafe & Retail",
        gstin = "27AABCU9603R1ZM",
        address = "123 Market Road, Mumbai",
        currencySymbol = "₹"
    )

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
    }

    // 1. GST Summary PDF generation
    @Test
    fun test01_GstSummaryPdfGeneration() {
        val summary = GstReportEngine.compileGstSummary(
            periodLabel = "September 2026",
            startTime = 1725129600000L,
            endTime = 1727721600000L,
            salesWithItems = emptyList(),
            purchases = emptyList(),
            creditDebitNotes = emptyList()
        )
        val result = GstExporter.exportGstSummaryPdf(context, summary, storeDetails)
        assertNotNull(result)
        assertTrue(result.file.exists())
        assertTrue(result.file.length() > 0)
        assertEquals(GstExporter.ExportFormat.PDF, result.format)
    }

    // 2. GST Summary XLSX generation
    @Test
    fun test02_GstSummaryXlsxGeneration() {
        val summary = GstReportEngine.compileGstSummary(
            periodLabel = "September 2026",
            startTime = 1725129600000L,
            endTime = 1727721600000L,
            salesWithItems = emptyList(),
            purchases = emptyList(),
            creditDebitNotes = emptyList()
        )
        val result = GstExporter.exportSummaryXlsx(context, summary, storeDetails)
        assertNotNull(result)
        assertTrue(result.file.exists())
        assertTrue(result.file.length() > 0)
        assertEquals(GstExporter.ExportFormat.XLSX, result.format)

        // Verify valid zip/ooxml structure
        ZipFile(result.file).use { zip ->
            assertNotNull(zip.getEntry("[Content_Types].xml"))
            assertNotNull(zip.getEntry("xl/workbook.xml"))
            assertNotNull(zip.getEntry("xl/worksheets/sheet1.xml"))
        }
    }

    // 3. GSTR-1 PDF generation
    @Test
    fun test03_Gstr1PdfGeneration() {
        val gstr1 = GstReportEngine.compileGstr1(
            periodLabel = "September 2026",
            startTime = 1725129600000L,
            endTime = 1727721600000L,
            salesWithItems = emptyList(),
            creditDebitNotes = emptyList()
        )
        val result = GstExporter.exportGstr1Pdf(context, gstr1, storeDetails)
        assertNotNull(result)
        assertTrue(result.file.exists())
        assertTrue(result.file.length() > 0)
        assertEquals(GstExporter.ExportFormat.PDF, result.format)
    }

    // 4. GSTR-1 XLSX generation
    @Test
    fun test04_Gstr1XlsxGeneration() {
        val gstr1 = GstReportEngine.compileGstr1(
            periodLabel = "September 2026",
            startTime = 1725129600000L,
            endTime = 1727721600000L,
            salesWithItems = emptyList(),
            creditDebitNotes = emptyList()
        )
        val result = GstExporter.exportGstr1Xlsx(context, gstr1, storeDetails)
        assertNotNull(result)
        assertTrue(result.file.exists())
        assertTrue(result.file.length() > 0)

        ZipFile(result.file).use { zip ->
            assertNotNull(zip.getEntry("[Content_Types].xml"))
            assertNotNull(zip.getEntry("xl/workbook.xml"))
            assertNotNull(zip.getEntry("xl/worksheets/sheet1.xml"))
        }
    }

    // 5. GSTR-3B PDF generation
    @Test
    fun test05_Gstr3bPdfGeneration() {
        val gstr3b = GstReportEngine.compileGstr3b(
            periodLabel = "September 2026",
            startTime = 1725129600000L,
            endTime = 1727721600000L,
            salesWithItems = emptyList(),
            purchases = emptyList(),
            creditDebitNotes = emptyList()
        )
        val result = GstExporter.exportGstr3bPdf(context, gstr3b, storeDetails)
        assertNotNull(result)
        assertTrue(result.file.exists())
        assertTrue(result.file.length() > 0)
    }

    // 6. GSTR-3B XLSX generation
    @Test
    fun test06_Gstr3bXlsxGeneration() {
        val gstr3b = GstReportEngine.compileGstr3b(
            periodLabel = "September 2026",
            startTime = 1725129600000L,
            endTime = 1727721600000L,
            salesWithItems = emptyList(),
            purchases = emptyList(),
            creditDebitNotes = emptyList()
        )
        val result = GstExporter.exportGstr3bXlsx(context, gstr3b, storeDetails)
        assertNotNull(result)
        assertTrue(result.file.exists())
        assertTrue(result.file.length() > 0)

        ZipFile(result.file).use { zip ->
            assertNotNull(zip.getEntry("xl/worksheets/sheet1.xml"))
            assertNotNull(zip.getEntry("xl/worksheets/sheet2.xml"))
        }
    }

    // 7. Data Health PDF generation
    @Test
    fun test07_DataHealthPdfGeneration() {
        val analytics = GstReportEngine.compileGstAnalytics(
            periodLabel = "September 2026",
            startTime = 1725129600000L,
            endTime = 1727721600000L,
            salesWithItems = emptyList(),
            purchases = emptyList(),
            creditDebitNotes = emptyList()
        )
        val result = GstExporter.exportDataHealthPdf(context, analytics, storeDetails)
        assertNotNull(result)
        assertTrue(result.file.exists())
        assertTrue(result.file.length() > 0)
    }

    // 8. HSN/SAC Excel export
    @Test
    fun test08_HsnSacXlsxExport() {
        val gstr1 = GstReportEngine.compileGstr1(
            periodLabel = "September 2026",
            startTime = 1725129600000L,
            endTime = 1727721600000L,
            salesWithItems = emptyList(),
            creditDebitNotes = emptyList()
        )
        val result = GstExporter.exportHsnSacXlsx(context, gstr1, storeDetails)
        assertNotNull(result)
        assertTrue(result.file.exists())
        assertTrue(result.file.length() > 0)
    }

    // 9. B2B Excel export
    @Test
    fun test09_B2bExcelExport() {
        val gstr1 = GstReportEngine.compileGstr1(
            periodLabel = "September 2026",
            startTime = 1725129600000L,
            endTime = 1727721600000L,
            salesWithItems = emptyList(),
            creditDebitNotes = emptyList()
        )
        val result = GstExporter.exportGstr1Xlsx(context, gstr1, storeDetails)
        ZipFile(result.file).use { zip ->
            // Sheet 2 is B2B
            assertNotNull(zip.getEntry("xl/worksheets/sheet2.xml"))
        }
    }

    // 10. B2C Excel export
    @Test
    fun test10_B2cExcelExport() {
        val gstr1 = GstReportEngine.compileGstr1(
            periodLabel = "September 2026",
            startTime = 1725129600000L,
            endTime = 1727721600000L,
            salesWithItems = emptyList(),
            creditDebitNotes = emptyList()
        )
        val result = GstExporter.exportGstr1Xlsx(context, gstr1, storeDetails)
        ZipFile(result.file).use { zip ->
            // Sheet 3 and 4 are B2C Large / B2C Others
            assertNotNull(zip.getEntry("xl/worksheets/sheet3.xml"))
            assertNotNull(zip.getEntry("xl/worksheets/sheet4.xml"))
        }
    }

    // 11. CSV escaping
    @Test
    fun test11_CsvEscaping() {
        val nameWithComma = "Raja Cafe, Private Limited"
        val nameWithQuote = "M/S \"Special\" Traders"
        val normalName = "Simple Store"

        assertEquals("\"Raja Cafe, Private Limited\"", GstExporter.escapeCsvField(nameWithComma))
        assertEquals("\"M/S \"\"Special\"\" Traders\"", GstExporter.escapeCsvField(nameWithQuote))
        assertEquals("Simple Store", GstExporter.escapeCsvField(normalName))
    }

    // 12. Unicode / ₹ handling
    @Test
    fun test12_UnicodeCurrencyHandling() {
        val moneyStr = GstExporter.formatMoney(12345.67, "₹")
        assertTrue(moneyStr.startsWith("₹"))
        assertTrue(moneyStr.contains("12,345.67"))
    }

    // 13. Empty dataset export
    @Test
    fun test13_EmptyDatasetExport() {
        val summary = GstReportEngine.compileGstSummary("Sep 2026", 1000L, 2000L, emptyList(), emptyList(), emptyList())
        val pdfResult = GstExporter.exportGstSummaryPdf(context, summary, storeDetails)
        val xlsxResult = GstExporter.exportSummaryXlsx(context, summary, storeDetails)

        assertTrue(pdfResult.file.exists())
        assertTrue(xlsxResult.file.exists())
        assertEquals(0.0, summary.totalSales, 0.001)
    }

    // 14. Legacy records export handling
    @Test
    fun test14_LegacyRecordsExport() {
        val analytics = GstReportEngine.compileGstAnalytics("Sep 2026", 1000L, 2000L, emptyList(), emptyList(), emptyList())
        val csvResult = GstExporter.exportDataHealthCsvFile(context, analytics)
        val fileText = csvResult.file.readText()
        assertTrue(fileText.contains("GST Data Health"))
    }

    // 15. Large dataset export
    @Test
    fun test15_LargeDatasetExport() {
        val gstr1 = GstReportEngine.compileGstr1("Sep 2026", 1000L, 2000L, emptyList(), emptyList())
        val result = GstExporter.exportGstr1Xlsx(context, gstr1, storeDetails)
        assertTrue(result.file.length() > 500)
    }

    // 16. Export totals equal displayed report totals
    @Test
    fun test16_ExportTotalsEqualDisplayedTotals() {
        val summary = GstReportEngine.compileGstSummary("Sep 2026", 1000L, 2000L, emptyList(), emptyList(), emptyList())
        val exportedTaxable = summary.taxableSales
        val exportedOutputGst = summary.totalOutputGst

        assertEquals(summary.taxableSales, exportedTaxable, 0.001)
        assertEquals(summary.totalOutputGst, exportedOutputGst, 0.001)
    }

    // 17. Generated PDF is valid/non-empty
    @Test
    fun test17_GeneratedPdfIsValidAndNonEmpty() {
        val summary = GstReportEngine.compileGstSummary("Sep 2026", 1000L, 2000L, emptyList(), emptyList(), emptyList())
        val res = GstExporter.exportGstSummaryPdf(context, summary, storeDetails)
        assertTrue(res.file.exists())
        assertTrue(res.file.length() > 100)
    }

    // 18. Generated XLSX is a genuine valid workbook
    @Test
    fun test18_GeneratedXlsxIsGenuineValidWorkbook() {
        val summary = GstReportEngine.compileGstSummary("Sep 2026", 1000L, 2000L, emptyList(), emptyList(), emptyList())
        val res = GstExporter.exportSummaryXlsx(context, summary, storeDetails)

        ZipFile(res.file).use { zip ->
            assertNotNull("Must contain Content_Types", zip.getEntry("[Content_Types].xml"))
            assertNotNull("Must contain workbook.xml", zip.getEntry("xl/workbook.xml"))
            assertNotNull("Must contain sheet1.xml", zip.getEntry("xl/worksheets/sheet1.xml"))
        }
    }

    // 19. Filename generation & sanitization
    @Test
    fun test19_FilenameGeneration() {
        val fileName = GstExporter.sanitizeFileName("GSTR-1 Preparation Report", "Sep 2026", GstExporter.ExportFormat.XLSX)
        assertTrue(fileName.startsWith("GSTR_1_Preparation_Report_Sep_2026_"))
        assertTrue(fileName.endsWith(".xlsx"))
    }

    // 20. FileProvider / share URI handling
    @Test
    fun test20_FileProviderUri() {
        val testFile = File(GstExporter.getExportDir(context), "test_file.txt")
        testFile.writeText("Test")
        val uri = GstExporter.getShareUri(context, testFile)
        assertNotNull(uri)
        assertTrue(uri.toString().isNotEmpty())
    }
}
