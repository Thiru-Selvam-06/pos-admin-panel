package com.example.data.export

import com.example.data.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Clean structured JSON Exporter for advanced/technical reporting.
 */
object GstJsonExporter {

    fun generateGstSummaryJson(
        data: GstSummaryData,
        profile: GstBusinessProfile,
        targetFile: File
    ) {
        val root = JSONObject()
        root.put("reportType", "GST_SUMMARY")
        root.put("reportTitle", "GST Summary Report")
        root.put("disclaimer", "Prepared from POS records. Review before filing.")
        root.put("generatedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()))
        root.put("businessProfile", createProfileJson(profile))
        root.put("period", JSONObject().apply {
            put("periodLabel", data.periodLabel)
            put("dateRangeLabel", data.dateRangeLabel)
        })

        val salesJson = JSONObject().apply {
            put("totalSales", data.totalSales)
            put("taxableSales", data.taxableSales)
            put("b2bSales", data.b2bSales)
            put("b2cSales", data.b2cSales)
            put("cgstAmount", data.cgstAmount)
            put("sgstUtgstAmount", data.sgstUtgstAmount)
            put("igstAmount", data.igstAmount)
            put("cessAmount", data.cessAmount)
            put("totalOutputGst", data.totalOutputGst)
        }
        root.put("sales", salesJson)

        val purchasesJson = JSONObject().apply {
            put("totalPurchases", data.totalPurchases)
            put("inputGst", data.inputGst)
            put("eligibleItc", data.eligibleItc)
            put("ineligibleItc", data.ineligibleItc)
            put("itcReversed", data.itcReversed)
            put("netEligibleItc", data.netEligibleItc)
        }
        root.put("purchases", purchasesJson)

        root.put("estimatedNetGst", data.estimatedNetGst)

        val taxRatesArray = JSONArray()
        data.taxRateBreakdown.forEach { r ->
            taxRatesArray.put(JSONObject().apply {
                put("ratePercentage", r.ratePercentage)
                put("invoiceCount", r.invoiceCount)
                put("taxableValue", r.taxableValue)
                put("cgstAmount", r.cgstAmount)
                put("sgstAmount", r.sgstAmount)
                put("igstAmount", r.igstAmount)
                put("cessAmount", r.cessAmount)
                put("taxAmount", r.taxAmount)
            })
        }
        root.put("taxRateBreakdown", taxRatesArray)

        val hsnArray = JSONArray()
        data.hsnSacSummary.forEach { h ->
            hsnArray.put(JSONObject().apply {
                put("hsnSac", h.hsnSac)
                put("description", h.description)
                put("uqc", h.uqc)
                put("totalQuantity", h.totalQuantity)
                put("invoiceCount", h.invoiceCount)
                put("taxableValue", h.taxableValue)
                put("totalGst", h.totalGst)
            })
        }
        root.put("hsnSacSummary", hsnArray)

        writeToFile(targetFile, root.toString(2))
    }

    fun generateGstr1Json(
        data: Gstr1Data,
        profile: GstBusinessProfile,
        targetFile: File
    ) {
        val root = JSONObject()
        root.put("reportType", "GSTR_1")
        root.put("reportTitle", "GSTR-1 Outward Supplies Preparation")
        root.put("disclaimer", "Prepared from POS records. Review before filing.")
        root.put("generatedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()))
        root.put("businessProfile", createProfileJson(profile))
        root.put("period", JSONObject().apply {
            put("periodLabel", data.periodLabel)
            put("dateRangeLabel", data.dateRangeLabel)
            put("status", data.status.name)
            put("statusSubtitle", data.statusSubtitle)
            put("b2cRuleVersion", data.b2cReportingRule.version)
            put("b2cLargeThreshold", data.b2cReportingRule.interStateLargeThreshold)
        })

        root.put("totals", JSONObject().apply {
            put("totalOutwardSupplies", data.totalOutwardSupplies)
            put("taxableValue", data.taxableValue)
            put("totalOutputGst", data.totalOutputGst)
            put("cgstAmount", data.cgstAmount)
            put("sgstUtgstAmount", data.sgstUtgstAmount)
            put("igstAmount", data.igstAmount)
            put("cessAmount", data.cessAmount)
            put("totalInvoices", data.totalInvoices)
        })

        val b2bArray = JSONArray()
        data.b2bCustomers.forEach { c ->
            b2bArray.put(JSONObject().apply {
                put("customerName", c.customerName)
                put("customerGstin", c.customerGstin)
                put("invoiceCount", c.invoiceCount)
                put("taxableValue", c.taxableValue)
                put("totalGst", c.totalGst)
                put("totalAmount", c.totalAmount)
            })
        }
        root.put("table4A_B2B", b2bArray)

        val b2cLargeArray = JSONArray()
        data.b2cLargeInvoices.forEach { l ->
            b2cLargeArray.put(JSONObject().apply {
                put("saleId", l.saleId)
                put("invoiceNumber", l.invoiceNumber)
                put("placeOfSupply", l.placeOfSupply)
                put("taxableValue", l.taxableValue)
                put("igstAmount", l.igstAmount)
                put("totalAmount", l.totalAmount)
            })
        }
        root.put("table5_B2CLarge", b2cLargeArray)

        val b2cOthersArray = JSONArray()
        data.b2cOthersList.forEach { o ->
            b2cOthersArray.put(JSONObject().apply {
                put("placeOfSupply", o.placeOfSupply)
                put("supplyType", o.supplyType)
                put("invoiceCount", o.invoiceCount)
                put("taxableValue", o.taxableValue)
                put("totalGst", o.totalGst)
                put("totalAmount", o.totalAmount)
            })
        }
        root.put("table7_B2COthers", b2cOthersArray)

        val hsnArray = JSONArray()
        data.allHsnSacRows.forEach { h ->
            hsnArray.put(JSONObject().apply {
                put("hsnSac", h.hsnSac)
                put("description", h.description)
                put("uqc", h.uqc)
                put("totalQuantity", h.totalQuantity)
                put("taxableValue", h.taxableValue)
                put("cgstAmount", h.cgstAmount)
                put("sgstAmount", h.sgstAmount)
                put("igstAmount", h.igstAmount)
                put("cessAmount", h.cessAmount)
                put("totalTax", h.totalTax)
            })
        }
        root.put("table12_HsnSac", hsnArray)

        writeToFile(targetFile, root.toString(2))
    }

    fun generateGstr3bJson(
        data: Gstr3bData,
        profile: GstBusinessProfile,
        targetFile: File
    ) {
        val root = JSONObject()
        root.put("reportType", "GSTR_3B")
        root.put("reportTitle", "GSTR-3B Monthly Return Preparation")
        root.put("disclaimer", "Prepared from POS records. Review before filing.")
        root.put("generatedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()))
        root.put("businessProfile", createProfileJson(profile))
        root.put("period", JSONObject().apply {
            put("periodLabel", data.periodLabel)
            put("dateRangeLabel", data.dateRangeLabel)
            put("status", data.status.name)
        })

        root.put("overview", JSONObject().apply {
            put("outwardTaxableValue", data.outwardTaxableValue)
            put("outputGst", data.outputGst)
            put("outputCgst", data.outputCgst)
            put("outputSgst", data.outputSgst)
            put("outputIgst", data.outputIgst)
            put("outputCess", data.outputCess)
            put("eligibleItc", data.eligibleItc)
            put("estimatedNetGst", data.estimatedNetGst)
        })

        writeToFile(targetFile, root.toString(2))
    }

    fun generateComplianceHealthJson(
        data: GstAnalyticsData,
        profile: GstBusinessProfile,
        targetFile: File
    ) {
        val root = JSONObject()
        root.put("reportType", "GST_DATA_HEALTH")
        root.put("reportTitle", "GST Compliance & Data Health Diagnostic Report")
        root.put("disclaimer", "Prepared from POS records. Review before filing.")
        root.put("generatedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()))
        root.put("businessProfile", createProfileJson(profile))
        root.put("period", JSONObject().apply {
            put("periodLabel", data.periodLabel)
            put("dateRangeLabel", data.dateRangeLabel)
        })

        root.put("summary", JSONObject().apply {
            put("status", data.status.name)
            put("statusTitle", data.statusTitle)
            put("errorCount", data.errorCount)
            put("warningCount", data.warningCount)
            put("passedCount", data.passedCount)
            put("legacyCount", data.legacyCount)
        })

        val issuesArray = JSONArray()
        data.issues.forEach { issue ->
            issuesArray.put(JSONObject().apply {
                put("id", issue.id)
                put("category", issue.category.name)
                put("severity", issue.severity.name)
                put("title", issue.title)
                put("description", issue.description)
                put("suggestedAction", issue.suggestedAction)
                put("affectedRecordIds", JSONArray(issue.affectedRecordIds))
            })
        }
        root.put("issues", issuesArray)

        writeToFile(targetFile, root.toString(2))
    }

    private fun createProfileJson(profile: GstBusinessProfile): JSONObject {
        return JSONObject().apply {
            put("businessName", profile.businessName)
            put("gstin", profile.gstin)
            put("address", profile.address)
            put("phone", profile.phone)
        }
    }

    private fun writeToFile(file: File, content: String) {
        FileOutputStream(file).use { fos ->
            fos.write(content.toByteArray(StandardCharsets.UTF_8))
        }
    }
}
