package com.example.data.model

import java.math.BigDecimal

/**
 * Tax pricing modes.
 */
enum class TaxPricingMode {
    INCLUSIVE,
    EXCLUSIVE
}

/**
 * Statutory GST classification types.
 * Keep distinct: 0% Taxable != Nil-Rated != Exempt != Non-GST.
 */
enum class GstClassification(val label: String) {
    TAXABLE("Taxable"),
    NIL_RATED("Nil-Rated"),
    EXEMPT("Exempt"),
    NON_GST("Non-GST")
}

/**
 * Transaction Supply Types.
 */
enum class SupplyType(val label: String) {
    INTRASTATE("Intrastate (CGST + SGST)"),
    INTERSTATE("Interstate (IGST)")
}

/**
 * Invoice Classification.
 */
enum class InvoiceClassification(val label: String) {
    B2B("B2B"),
    B2C("B2C"),
    EXPORT("Export"),
    DEEMED_EXPORT("Deemed Export")
}

/**
 * Tax Snapshot Versioning.
 */
enum class TaxSnapshotVersion {
    V1_CENTRAL,
    LEGACY
}

enum class TaxDataCompleteness {
    COMPLETE,
    PARTIAL,
    LEGACY
}

/**
 * Overall GST Status for selected period.
 */
enum class GstReportStatus(val label: String) {
    READY("Ready"),
    NEEDS_ATTENTION("Needs Attention"),
    ERROR("Error");

    val displayName: String get() = label
}

/**
 * Comprehensive input for line-level GST calculation.
 */
data class TaxCalculationInput(
    val quantity: Int,
    val unitPrice: BigDecimal,
    val discount: BigDecimal = BigDecimal.ZERO,
    val pricingMode: TaxPricingMode = TaxPricingMode.INCLUSIVE,
    val gstClassification: GstClassification = GstClassification.TAXABLE,
    val gstRatePercentage: BigDecimal = BigDecimal.ZERO, // e.g. 5, 12, 18, 28
    val cessPercentage: BigDecimal = BigDecimal.ZERO,
    val cessSpecificAmountPerUnit: BigDecimal = BigDecimal.ZERO,
    val supplyType: SupplyType = SupplyType.INTRASTATE,
    val isUnionTerritory: Boolean = false
)

/**
 * Immutable output result from the Central GST Calculation Engine.
 */
data class TaxCalculationResult(
    val grossValue: BigDecimal,
    val discount: BigDecimal,
    val taxableValue: BigDecimal,
    val gstRatePercentage: BigDecimal,
    val cgstRatePercentage: BigDecimal,
    val sgstRatePercentage: BigDecimal,
    val igstRatePercentage: BigDecimal,
    val cgstAmount: BigDecimal,
    val sgstAmount: BigDecimal,
    val utgstAmount: BigDecimal,
    val igstAmount: BigDecimal,
    val cessAmount: BigDecimal,
    val totalTax: BigDecimal,
    val lineTotal: BigDecimal,
    val pricingMode: TaxPricingMode,
    val gstClassification: GstClassification,
    val supplyType: SupplyType
)

/**
 * Aggregated Tax Rate Summary Row for the selected period.
 */
data class TaxRateSummaryRow(
    val ratePercentage: Double,
    val taxableValue: Double,
    val taxAmount: Double,
    val invoiceCount: Int,
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val igstAmount: Double = 0.0,
    val cessAmount: Double = 0.0
)

/**
 * Aggregated HSN/SAC Summary Row for the selected period.
 */
data class HsnSacSummaryRow(
    val hsnSac: String,
    val description: String,
    val uqc: String = "NOS",
    val totalQuantity: Int,
    val invoiceCount: Int,
    val taxableValue: Double,
    val totalGst: Double,
    val gstRate: Double = 0.0,
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val igstAmount: Double = 0.0,
    val isMissingHsn: Boolean = false
)

/**
 * B2B Customer summary row for reports.
 */
data class B2BCustomerSummaryRow(
    val customerName: String,
    val customerGstin: String,
    val invoiceCount: Int,
    val taxableValue: Double,
    val totalGst: Double,
    val totalAmount: Double
)

/**
 * B2C daily summary row.
 */
data class B2CDailySummaryRow(
    val dateLabel: String,
    val invoiceCount: Int,
    val taxableValue: Double,
    val totalGst: Double,
    val totalAmount: Double
)

/**
 * Compliance check entry.
 */
data class ComplianceCheckItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val severity: ComplianceSeverity, // SUCCESS, WARNING, ERROR
    val count: Int = 0,
    val isTappable: Boolean = false
)

enum class ComplianceSeverity {
    SUCCESS,
    WARNING,
    ERROR,
    INFO
}

/**
 * Complete GST Summary State for the UI.
 */
data class GstSummaryData(
    val periodLabel: String,
    val dateRangeLabel: String,
    val status: GstReportStatus,
    val statusSubtitle: String,
    
    // Sales & Output GST
    val totalSales: Double,
    val taxableSales: Double,
    val totalOutputGst: Double,
    val cgstAmount: Double,
    val sgstUtgstAmount: Double,
    val igstAmount: Double,
    val cessAmount: Double,
    
    // Legacy unclassified sales
    val legacySalesAmount: Double = 0.0,
    val legacySalesCount: Int = 0,
    
    // Purchases & Input GST
    val totalPurchases: Double,
    val inputGst: Double,
    val potentialItc: Double,
    val eligibleItc: Double,
    val ineligibleItc: Double,
    val itcReversed: Double,
    val netEligibleItc: Double,
    val itcRequiresReview: Boolean,
    
    // Estimated GST Position
    val estimatedNetGst: Double,
    
    // Sales Classification
    val b2bSales: Double,
    val b2bInvoiceCount: Int,
    val b2cSales: Double,
    val b2cInvoiceCount: Int,
    val nilRatedSales: Double,
    val exemptSales: Double,
    val nonGstSales: Double,
    val zeroPercentTaxableSales: Double,
    
    // Rate-wise summary
    val taxRateBreakdown: List<TaxRateSummaryRow>,
    
    // HSN/SAC summary
    val hsnSacSummary: List<HsnSacSummaryRow>,
    val missingHsnCount: Int,
    
    // Invoice Summary
    val totalInvoices: Int,
    val b2bInvoices: Int,
    val b2cInvoices: Int,
    val creditNotesCount: Int,
    val debitNotesCount: Int,
    val cancelledInvoicesCount: Int,
    val adjustedInvoicesCount: Int,
    
    // Compliance & Health
    val complianceItems: List<ComplianceCheckItem>
)

/**
 * Configurable reporting rules for B2C supplies (e.g. Table 5 vs Table 7).
 * Versioned by return period (e.g. historical July 2024 > ₹2.5L vs August 2024 onward > ₹1L).
 */
data class Gstr1B2cReportingRule(
    val version: String = "GSTR1_V2_AUG_2024_ONWARD",
    val description: String = "Statutory rule: Inter-state B2C Large threshold > ₹1 Lakh",
    val interStateLargeThreshold: Double = 100000.0,
    val requireInvoiceLevelForB2CL: Boolean = true
)

/**
 * Breakdown row for B2C Large invoices (GSTR-1 Table 5).
 * Invoice-wise reporting of interstate supplies to unregistered persons exceeding the applicable threshold.
 */
data class B2CLargeInvoiceRow(
    val saleId: Long,
    val invoiceNumber: String,
    val timestamp: Long,
    val recipientStateCode: String,
    val placeOfSupply: String,
    val taxableValue: Double,
    val igstAmount: Double,
    val totalAmount: Double,
    val applicableThreshold: Double
)

/**
 * Breakdown row for B2C Others supplies (GSTR-1 Table 7).
 * Consolidated place of supply-wise and rate-wise reporting of:
 * 1. Intra-state supplies to unregistered persons (any value)
 * 2. Inter-state supplies to unregistered persons within the applicable threshold
 */
data class B2COthersSummaryRow(
    val placeOfSupply: String,
    val supplyType: String, // "INTRASTATE" or "INTERSTATE_SMALL"
    val invoiceCount: Int,
    val taxableValue: Double,
    val totalGst: Double,
    val totalAmount: Double
)

/**
 * GSTR-1 Document summary for Table 13 (Documents Issued).
 */
data class Gstr1DocumentSeriesSummary(
    val documentType: String,
    val seriesPrefix: String,
    val fromNumber: String,
    val toNumber: String,
    val totalIssued: Int,
    val cancelledCount: Int,
    val netIssued: Int,
    val isLegacyOrIncomplete: Boolean = false
)

/**
 * HSN/SAC row supporting separate B2B vs B2C views as required by current GST Portal reporting.
 */
data class Gstr1HsnSacRow(
    val hsnSac: String,
    val description: String,
    val uqc: String = "NOS",
    val totalQuantity: Int,
    val invoiceCount: Int,
    val taxableValue: Double,
    val gstRate: Double,
    val cgstAmount: Double,
    val sgstAmount: Double,
    val igstAmount: Double,
    val cessAmount: Double = 0.0,
    val totalTax: Double,
    val supplyCategory: String = "ALL", // "ALL", "B2B", "B2C"
    val isMissingHsn: Boolean = false
)

/**
 * Complete GSTR-1 Preparation Domain State Model.
 * Prepared directly from immutable POS transaction snapshots.
 */
data class Gstr1Data(
    val periodLabel: String,
    val dateRangeLabel: String,
    val status: GstReportStatus,
    val statusSubtitle: String,
    
    // Overall Outward Supplies Summary (100% reconciled with GST Summary)
    val totalOutwardSupplies: Double,
    val taxableValue: Double,
    val totalOutputGst: Double,
    val cgstAmount: Double,
    val sgstUtgstAmount: Double,
    val igstAmount: Double,
    val cessAmount: Double,
    val totalInvoices: Int,
    
    // Table 4A: B2B Registered
    val b2bTotalAmount: Double,
    val b2bTaxableValue: Double,
    val b2bTotalGst: Double,
    val b2bInvoiceCount: Int,
    val b2bCustomerCount: Int,
    val b2bCustomers: List<B2BCustomerSummaryRow>,
    
    // B2C Supplies (Overall + Statutory Table 5 & Table 7 Separation)
    val b2cTotalAmount: Double,
    val b2cTaxableValue: Double,
    val b2cTotalGst: Double,
    val b2cInvoiceCount: Int,
    val b2cAverageInvoice: Double,
    val b2cDailyList: List<B2CDailySummaryRow>,
    val b2cReportingRule: Gstr1B2cReportingRule = Gstr1B2cReportingRule(),
    // Table 5: B2C Large (Inter-state unregistered with invoice value > applicable period threshold)
    val b2cLargeTotalAmount: Double = 0.0,
    val b2cLargeTaxableValue: Double = 0.0,
    val b2cLargeIgstAmount: Double = 0.0,
    val b2cLargeInvoiceCount: Int = 0,
    val b2cLargeInvoices: List<B2CLargeInvoiceRow> = emptyList(),
    // Table 7: B2C Others (Intra-state + Inter-state within applicable period threshold)
    val b2cOthersTotalAmount: Double = 0.0,
    val b2cOthersTaxableValue: Double = 0.0,
    val b2cOthersTotalGst: Double = 0.0,
    val b2cOthersInvoiceCount: Int = 0,
    val b2cOthersList: List<B2COthersSummaryRow> = emptyList(),
    
    // Table 8: Nil-Rated, Exempt & Non-GST Supplies (Strictly separate categories)
    val zeroPercentTaxableAmount: Double,
    val zeroPercentTaxableCount: Int,
    val nilRatedAmount: Double,
    val nilRatedCount: Int,
    val exemptAmount: Double,
    val exemptCount: Int,
    val nonGstAmount: Double,
    val nonGstCount: Int,
    val totalNilExemptNonGstAmount: Double,
    
    // Table 12: HSN/SAC Summary (supports ALL, B2B, B2C)
    val allHsnSacRows: List<Gstr1HsnSacRow>,
    val b2bHsnSacRows: List<Gstr1HsnSacRow>,
    val b2cHsnSacRows: List<Gstr1HsnSacRow>,
    val missingHsnCount: Int,
    
    // Table 9B: Credit / Debit Notes
    val creditNotes: List<CreditDebitNoteEntity>,
    val debitNotes: List<CreditDebitNoteEntity>,
    val totalCreditNoteTaxable: Double,
    val totalDebitNoteTaxable: Double,
    val totalCreditNoteTax: Double,
    val totalDebitNoteTax: Double,
    val totalCreditNoteAmount: Double,
    val totalDebitNoteAmount: Double,
    
    // Table 13: Documents Issued
    val totalInvoicesCount: Int,
    val finalizedInvoicesCount: Int,
    val cancelledInvoicesCount: Int,
    val creditNotesCount: Int,
    val debitNotesCount: Int,
    val documentSeriesList: List<Gstr1DocumentSeriesSummary>,
    
    // Dynamic Rate-wise Breakdown
    val taxRateBreakdown: List<TaxRateSummaryRow>,
    
    // Compliance & Data Health Checks
    val complianceItems: List<ComplianceCheckItem>,
    
    // Historical / Legacy tracking
    val legacySalesCount: Int,
    val legacySalesAmount: Double
)

/**
 * Standard Indian GST State Code mappings for statutory reporting (Table 3.2, etc.)
 */
object GstStateCodes {
    val STATE_MAP = mapOf(
        "01" to "Jammu & Kashmir",
        "02" to "Himachal Pradesh",
        "03" to "Punjab",
        "04" to "Chandigarh",
        "05" to "Uttarakhand",
        "06" to "Haryana",
        "07" to "Delhi",
        "08" to "Rajasthan",
        "09" to "Uttar Pradesh",
        "10" to "Bihar",
        "11" to "Sikkim",
        "12" to "Arunachal Pradesh",
        "13" to "Nagaland",
        "14" to "Manipur",
        "15" to "Mizoram",
        "16" to "Tripura",
        "17" to "Meghalaya",
        "18" to "Assam",
        "19" to "West Bengal",
        "20" to "Jharkhand",
        "21" to "Odisha",
        "22" to "Chhattisgarh",
        "23" to "Madhya Pradesh",
        "24" to "Gujarat",
        "26" to "Dadra & Nagar Haveli and Daman & Diu",
        "27" to "Maharashtra",
        "28" to "Andhra Pradesh (Old)",
        "29" to "Karnataka",
        "30" to "Goa",
        "31" to "Lakshadweep",
        "32" to "Kerala",
        "33" to "Tamil Nadu",
        "34" to "Puducherry",
        "35" to "Andaman & Nicobar Islands",
        "36" to "Telangana",
        "37" to "Andhra Pradesh",
        "38" to "Ladakh",
        "97" to "Other Territory"
    )

    fun getStateName(code: String): String {
        val trimmed = code.trim()
        val padded = if (trimmed.length == 1) "0$trimmed" else trimmed
        return STATE_MAP[padded] ?: if (trimmed.isNotBlank()) "State ($trimmed)" else "Unspecified State"
    }
}

/**
 * GSTR-3B Table 3.1 Outward & Reverse Charge row
 */
data class Gstr3bSupplyRow(
    val categoryCode: String, // "3.1(a)", "3.1(b)", "3.1(c)", "3.1(d)", "3.1(e)"
    val description: String,
    val taxableValue: Double,
    val igstAmount: Double,
    val cgstAmount: Double,
    val sgstAmount: Double,
    val cessAmount: Double,
    val totalTax: Double = igstAmount + cgstAmount + sgstAmount + cessAmount,
    val requiresAdditionalData: Boolean = false,
    val statusNote: String = ""
)

/**
 * GSTR-3B Table 3.2 Interstate Supplies row
 */
data class Gstr3bInterstateSupplyRow(
    val placeOfSupplyCode: String,
    val placeOfSupplyName: String,
    val recipientType: String, // "UNREGISTERED", "COMPOSITION", "UIN"
    val taxableValue: Double,
    val igstAmount: Double,
    val hasValidPlaceOfSupply: Boolean = true
)

/**
 * GSTR-3B Table 4 Eligible ITC component breakdown
 */
data class Gstr3bItcComponent(
    val igstAmount: Double = 0.0,
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val cessAmount: Double = 0.0,
    val totalTax: Double = igstAmount + cgstAmount + sgstAmount + cessAmount
)

/**
 * GSTR-3B Table 4 Eligible ITC section
 */
data class Gstr3bEligibleItcData(
    val grossInputTax: Double,
    val itcAvailableAllOther: Gstr3bItcComponent,
    val itcReversedRules4243: Gstr3bItcComponent,
    val itcReversedOther: Gstr3bItcComponent,
    val totalItcReversed: Gstr3bItcComponent,
    val netEligibleItc: Gstr3bItcComponent,
    val ineligibleBlockedItc: Gstr3bItcComponent,
    val itcRequiringReview: Gstr3bItcComponent,
    val totalPurchaseRecordsCount: Int,
    val eligiblePurchaseCount: Int,
    val ineligiblePurchaseCount: Int,
    val reversedPurchaseCount: Int,
    val reviewPurchaseCount: Int
)

/**
 * GSTR-3B Table 5 Inward Supplies Exempt / Nil / Non-GST
 */
data class Gstr3bInwardSupplyRow(
    val natureOfSupply: String,
    val interStateSupplies: Double = 0.0,
    val intraStateSupplies: Double = 0.0,
    val totalAmount: Double = interStateSupplies + intraStateSupplies,
    val isAvailableFromBooks: Boolean = false
)

/**
 * GSTR-3B Estimated Tax Position (Payment of Tax section)
 */
data class Gstr3bTaxPosition(
    val outputGst: Gstr3bItcComponent,
    val netEligibleItc: Gstr3bItcComponent,
    val netAdjustments: Gstr3bItcComponent,
    val estimatedNetGst: Double, // Estimated payable in cash
    val itcRequiringReviewAmount: Double,
    val legacyTaxAmount: Double
)

/**
 * Complete GSTR-3B Domain Model for Preparation and Reporting
 */
data class Gstr3bData(
    val periodLabel: String,
    val dateRangeLabel: String,
    val status: GstReportStatus, // READY, NEEDS_ATTENTION, ERROR
    val statusTitle: String,
    val statusSubtitle: String,
    
    // Overview KPIs
    val outwardTaxableValue: Double,
    val outputGst: Double,
    val outputCgst: Double,
    val outputSgst: Double,
    val outputIgst: Double,
    val outputCess: Double,
    val eligibleItc: Double,
    val estimatedNetGst: Double,
    
    // Table 3.1
    val outwardTaxableSupplies: Gstr3bSupplyRow, // 3.1(a)
    val zeroRatedSupplies: Gstr3bSupplyRow,       // 3.1(b)
    val nilExemptSupplies: Gstr3bSupplyRow,       // 3.1(c)
    val reverseChargeInward: Gstr3bSupplyRow,     // 3.1(d)
    val nonGstOutward: Gstr3bSupplyRow,           // 3.1(e)
    val totalOutwardSuppliesTaxable: Double,
    val totalOutwardSuppliesTax: Double,
    
    // Table 3.2 Interstate Supplies
    val interstateSuppliesList: List<Gstr3bInterstateSupplyRow>,
    val interstateUnregisteredTaxable: Double,
    val interstateUnregisteredIgst: Double,
    val interstateCompositionTaxable: Double,
    val interstateCompositionIgst: Double,
    val interstateUinTaxable: Double,
    val interstateUinIgst: Double,
    val missingPosCount: Int,
    
    // Table 4 Eligible ITC
    val itcData: Gstr3bEligibleItcData,
    
    // Table 5 Inward Exempt / Nil / Non-GST
    val inwardExemptNilNonGstList: List<Gstr3bInwardSupplyRow>,
    val detailedInwardClassificationAvailable: Boolean,
    
    // Section 6 Estimated Tax Position
    val taxPosition: Gstr3bTaxPosition,
    
    // Adjustments
    val creditDebitNotesCount: Int,
    val creditNotesTaxableAdjustment: Double,
    val creditNotesTaxAdjustment: Double,
    val debitNotesTaxableAdjustment: Double,
    val debitNotesTaxAdjustment: Double,
    val netAdjustmentTaxable: Double,
    val netAdjustmentTax: Double,
    
    // Legacy Transactions
    val legacyInvoicesCount: Int,
    val legacyInvoicesTotalAmount: Double,
    val legacyInvoicesTaxAmount: Double,
    
    // Contributing Invoices for Drill-downs
    val contributingSales: List<SaleWithItems> = emptyList(),
    val contributingPurchases: List<PurchaseEntity> = emptyList(),
    val contributingNotes: List<CreditDebitNoteEntity> = emptyList(),
    
    // Data Health
    val complianceItems: List<ComplianceCheckItem>,
    val isReconciled: Boolean,
    val reconciliationError: String? = null
)

/**
 * Categorization of GST Compliance & Data Health validation checks.
 */
enum class GstIssueCategory(val label: String) {
    INVOICE_INTEGRITY("Invoice Integrity"),
    GST_CONFIGURATION("GST Configuration"),
    HSN_SAC("HSN/SAC Health"),
    GSTIN("GSTIN Validation"),
    PLACE_OF_SUPPLY("Place of Supply"),
    TAX_CALCULATION("Tax Calculation Integrity"),
    REPORT_RECONCILIATION("Report Reconciliation"),
    B2B_B2C("B2B / B2C Classification"),
    ADJUSTMENTS("Credit / Debit Adjustments"),
    PURCHASE_ITC("Purchase & ITC Health"),
    LEGACY_DATA("Legacy GST Data"),
    CATALOGUE_READINESS("Catalogue GST Readiness")
}

/**
 * Individual data health issue item for diagnostic drill-downs.
 */
data class GstDataHealthIssue(
    val id: String,
    val category: GstIssueCategory,
    val severity: ComplianceSeverity, // ERROR, WARNING, INFO, SUCCESS
    val title: String,
    val description: String,
    val affectedRecordType: String = "INVOICE", // "INVOICE", "PRODUCT", "PURCHASE", "NOTE", "GENERAL"
    val affectedRecordIds: List<String> = emptyList(), // Human-readable identifiers (e.g. invoice numbers, product names)
    val suggestedAction: String = "",
    val count: Int = affectedRecordIds.size,
    val isTappable: Boolean = affectedRecordIds.isNotEmpty()
)

/**
 * Statutory report reconciliation line item (comparing Summary, GSTR-1, GSTR-3B).
 */
data class GstReconciliationItem(
    val metricName: String,
    val summaryValue: Double,
    val gstr1Value: Double,
    val gstr3bValue: Double,
    val difference: Double = 0.0,
    val isMatched: Boolean = true,
    val discrepancyDescription: String? = null
)

/**
 * Dedicated HSN/SAC Data Health Metrics.
 */
data class HsnSacHealthData(
    val totalProductsMapped: Int,
    val missingHsnProductsCount: Int,
    val missingHsnProducts: List<String> = emptyList(),
    val totalInvoiceLines: Int,
    val missingHsnInvoiceLinesCount: Int,
    val missingHsnInvoiceNumbers: List<String> = emptyList(),
    val missingUqcCount: Int = 0,
    val codesUsedCount: Int = 0
)

/**
 * GSTIN Format Validation Metrics.
 */
data class GstinHealthData(
    val totalB2bInvoices: Int,
    val formatValidCount: Int,
    val formatInvalidCount: Int,
    val missingGstinB2bCount: Int,
    val invalidGstinInvoices: List<Pair<String, String>> = emptyList(), // InvoiceNo -> Invalid GSTIN
    val missingGstinInvoices: List<String> = emptyList(),
    val supplierFormatInvalidPurchases: List<Pair<String, String>> = emptyList() // PurchaseNo -> Invalid GSTIN
)

/**
 * Place of Supply Health Metrics.
 */
data class PlaceOfSupplyHealthData(
    val interstateInvoicesCount: Int,
    val validPosCount: Int,
    val missingPosCount: Int,
    val missingPosInvoices: List<String> = emptyList(),
    val inconsistentSupplyTypeInvoices: List<String> = emptyList() // Intrastate with IGST or Interstate with CGST/SGST
)

/**
 * Catalogue GST Readiness for future transactions.
 */
data class CatalogueReadinessData(
    val totalCatalogueProducts: Int,
    val readyProductsCount: Int,
    val attentionProductsCount: Int,
    val missingHsnProducts: List<ProductEntity> = emptyList(),
    val missingClassificationProducts: List<ProductEntity> = emptyList(),
    val missingRateProducts: List<ProductEntity> = emptyList(),
    val missingUqcProducts: List<ProductEntity> = emptyList()
)

/**
 * Purchase and Input Tax Credit (ITC) Health Metrics.
 */
data class PurchaseItcHealthData(
    val totalPurchasesCount: Int,
    val inputGst: Double,
    val eligibleItc: Double,
    val ineligibleBlockedItc: Double,
    val itcReversed: Double,
    val netEligibleItc: Double,
    val requiresReviewCount: Int,
    val requiresReviewPurchases: List<PurchaseEntity> = emptyList(),
    val missingSupplierGstinCount: Int = 0,
    val missingInvoiceNumberCount: Int = 0,
    val duplicatePurchasesCount: Int = 0
)

/**
 * Historical Legacy GST Data Summary.
 */
data class LegacyGstDataSummary(
    val legacyInvoiceCount: Int,
    val originalSalesValue: Double,
    val originalStoredTax: Double,
    val legacyInvoices: List<SaleWithItems> = emptyList()
)

/**
 * Tax trend item for period-wise overview.
 */
data class GstTrendItem(
    val periodLabel: String,
    val taxableSales: Double,
    val outputGst: Double,
    val inputGst: Double,
    val estimatedNetGst: Double
)

/**
 * Complete GST Analytics / Compliance & Data Health Domain Model.
 * Answers: "Is the GST data recorded in this POS complete, consistent and ready for review?"
 */
data class GstAnalyticsData(
    val periodLabel: String,
    val dateRangeLabel: String,
    val status: GstReportStatus, // READY, NEEDS_ATTENTION, ERROR
    val statusTitle: String,
    val statusSubtitle: String,
    
    // Concrete Health Summary Issue Counts
    val errorCount: Int,
    val warningCount: Int,
    val passedCount: Int,
    val legacyCount: Int,
    val reviewedCount: Int = 0,
    
    // Complete Issue Breakdown List
    val issues: List<GstDataHealthIssue>,
    
    // Statutory Report Reconciliation (Summary <-> GSTR-1 <-> GSTR-3B)
    val reconciliationList: List<GstReconciliationItem>,
    val isReconciled: Boolean,
    val reconciliationErrorCount: Int = 0,
    
    // Detailed Dimension Health States
    val hsnSacHealth: HsnSacHealthData,
    val gstinHealth: GstinHealthData,
    val posHealth: PlaceOfSupplyHealthData,
    val catalogueReadiness: CatalogueReadinessData,
    val purchaseItcHealth: PurchaseItcHealthData,
    val legacySummary: LegacyGstDataSummary,
    
    // GSTR-2B Integration Status (Informational)
    val gstr2bConnected: Boolean = false,
    val gstr2bStatusMessage: String = "GSTR-2B not connected. ITC prepared from local purchase ledger.",
    
    // Trend Insights
    val taxTrends: List<GstTrendItem> = emptyList(),
    val previousPeriodComparison: String? = null,
    
    // Contributing Records for Drill-Down
    val contributingSales: List<SaleWithItems> = emptyList(),
    val contributingPurchases: List<PurchaseEntity> = emptyList(),
    val contributingNotes: List<CreditDebitNoteEntity> = emptyList()
)

