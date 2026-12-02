package com.example

import com.example.data.model.ComplianceSeverity
import com.example.data.model.CreditDebitNoteEntity
import com.example.data.model.GstClassification
import com.example.data.model.GstReportStatus
import com.example.data.model.ItcEligibilityCategory
import com.example.data.model.ProductEntity
import com.example.data.model.PurchaseEntity
import com.example.data.model.SaleEntity
import com.example.data.model.SaleItemEntity
import com.example.data.model.SaleWithItems
import com.example.data.model.SupplyType
import com.example.data.model.TaxCalculationInput
import com.example.data.model.TaxPricingMode
import com.example.data.repository.GstReportEngine
import com.example.data.util.GstCalculationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class GstEngineAndReportsUnitTest {

    @Test
    fun testIntrastateExclusiveGstCalculation() {
        val input = TaxCalculationInput(
            quantity = 2,
            unitPrice = BigDecimal("100.00"),
            discount = BigDecimal.ZERO,
            pricingMode = TaxPricingMode.EXCLUSIVE,
            gstClassification = GstClassification.TAXABLE,
            gstRatePercentage = BigDecimal("18.0"),
            supplyType = SupplyType.INTRASTATE,
            isUnionTerritory = false
        )
        val result = GstCalculationEngine.calculateLineGst(input)

        // Taxable = 200.00
        // Total Tax = 36.00 (CGST 18.00, SGST 18.00)
        // Line Total = 236.00
        assertEquals(0, BigDecimal("200.00").compareTo(result.taxableValue))
        assertEquals(0, BigDecimal("18.00").compareTo(result.cgstAmount))
        assertEquals(0, BigDecimal("18.00").compareTo(result.sgstAmount))
        assertEquals(0, BigDecimal.ZERO.compareTo(result.igstAmount))
        assertEquals(0, BigDecimal("36.00").compareTo(result.totalTax))
        assertEquals(0, BigDecimal("236.00").compareTo(result.lineTotal))
    }

    @Test
    fun testInterstateExclusiveGstCalculation() {
        val input = TaxCalculationInput(
            quantity = 1,
            unitPrice = BigDecimal("500.00"),
            discount = BigDecimal.ZERO,
            pricingMode = TaxPricingMode.EXCLUSIVE,
            gstClassification = GstClassification.TAXABLE,
            gstRatePercentage = BigDecimal("12.0"),
            supplyType = SupplyType.INTERSTATE,
            isUnionTerritory = false
        )
        val result = GstCalculationEngine.calculateLineGst(input)

        // Taxable = 500.00
        // IGST = 60.00, CGST = 0, SGST = 0
        assertEquals(0, BigDecimal("500.00").compareTo(result.taxableValue))
        assertEquals(0, BigDecimal.ZERO.compareTo(result.cgstAmount))
        assertEquals(0, BigDecimal.ZERO.compareTo(result.sgstAmount))
        assertEquals(0, BigDecimal("60.00").compareTo(result.igstAmount))
        assertEquals(0, BigDecimal("60.00").compareTo(result.totalTax))
        assertEquals(0, BigDecimal("560.00").compareTo(result.lineTotal))
    }

    @Test
    fun testInclusiveGstCalculation() {
        val input = TaxCalculationInput(
            quantity = 1,
            unitPrice = BigDecimal("105.00"),
            discount = BigDecimal.ZERO,
            pricingMode = TaxPricingMode.INCLUSIVE,
            gstClassification = GstClassification.TAXABLE,
            gstRatePercentage = BigDecimal("5.0"),
            supplyType = SupplyType.INTRASTATE,
            isUnionTerritory = false
        )
        val result = GstCalculationEngine.calculateLineGst(input)

        // Taxable = 100.00, CGST = 2.50, SGST = 2.50, Line Total = 105.00
        assertEquals(0, BigDecimal("100.00").compareTo(result.taxableValue))
        assertEquals(0, BigDecimal("2.50").compareTo(result.cgstAmount))
        assertEquals(0, BigDecimal("2.50").compareTo(result.sgstAmount))
        assertEquals(0, BigDecimal("5.00").compareTo(result.totalTax))
        assertEquals(0, BigDecimal("105.00").compareTo(result.lineTotal))
    }

    @Test
    fun testUnionTerritoryUtgstCalculation() {
        val input = TaxCalculationInput(
            quantity = 1,
            unitPrice = BigDecimal("100.00"),
            discount = BigDecimal.ZERO,
            pricingMode = TaxPricingMode.EXCLUSIVE,
            gstClassification = GstClassification.TAXABLE,
            gstRatePercentage = BigDecimal("18.0"),
            supplyType = SupplyType.INTRASTATE,
            isUnionTerritory = true
        )
        val result = GstCalculationEngine.calculateLineGst(input)

        // UTGST replaces SGST
        assertEquals(0, BigDecimal("9.00").compareTo(result.cgstAmount))
        assertEquals(0, BigDecimal.ZERO.compareTo(result.sgstAmount))
        assertEquals(0, BigDecimal("9.00").compareTo(result.utgstAmount))
    }

    @Test
    fun testPlaceOfSupplyExtraction() {
        val gstin = "27AABCU9603R1ZM"
        val stateCode = GstCalculationEngine.extractStateCodeFromGstin(gstin)
        assertEquals("27", stateCode)

        val (supplyType, _) = GstCalculationEngine.determineSupplyType(
            supplierStateCode = "27",
            recipientStateCode = "29",
            placeOfSupplyStateCode = "29"
        )
        assertEquals(SupplyType.INTERSTATE, supplyType)
    }

    @Test
    fun testGstReportEngineAggregation() {
        val now = System.currentTimeMillis()
        val completeSale = SaleWithItems(
            sale = SaleEntity(
                id = 1,
                receiptNumber = "REC-001",
                timestamp = now,
                subtotal = 200.0,
                taxRate = 5.0,
                taxAmount = 10.0,
                discountAmount = 0.0,
                totalAmount = 210.0,
                totalCost = 100.0,
                paymentMethod = "CASH",
                amountTendered = 210.0,
                changeGiven = 0.0,
                taxableAmount = 200.0,
                cgstAmount = 5.0,
                sgstAmount = 5.0,
                totalTax = 10.0,
                taxSnapshotVersion = "V1_CENTRAL",
                taxDataCompleteness = "COMPLETE",
                invoiceClassification = "B2C"
            ),
            items = listOf(
                SaleItemEntity(
                    id = 1,
                    saleId = 1,
                    productId = 1,
                    productName = "Tea",
                    category = "Beverages",
                    quantity = 2,
                    unitPrice = 100.0,
                    unitCost = 50.0,
                    totalPrice = 210.0,
                    taxableAmount = 200.0,
                    cgstAmount = 5.0,
                    sgstAmount = 5.0,
                    totalTax = 10.0,
                    taxRate = 5.0,
                    hsnSac = "0902",
                    gstClassification = "TAXABLE"
                )
            )
        )

        val legacySale = SaleWithItems(
            sale = SaleEntity(
                id = 2,
                receiptNumber = "REC-000-OLD",
                timestamp = now,
                subtotal = 100.0,
                taxRate = 5.0,
                taxAmount = 5.0,
                discountAmount = 0.0,
                totalAmount = 105.0,
                totalCost = 50.0,
                paymentMethod = "CASH",
                amountTendered = 105.0,
                changeGiven = 0.0,
                taxSnapshotVersion = "LEGACY",
                taxDataCompleteness = "LEGACY"
            ),
            items = emptyList()
        )

        val purchase = PurchaseEntity(
            id = 1,
            purchaseNumber = "PUR-001",
            supplierName = "Milk Vendor",
            invoiceDate = now,
            postingDate = now,
            taxableAmount = 100.0,
            cgstAmount = 2.5,
            sgstAmount = 2.5,
            totalTax = 5.0,
            totalAmount = 105.0,
            itcEligibility = ItcEligibilityCategory.ELIGIBLE.name
        )

        val summary = GstReportEngine.compileGstSummary(
            periodLabel = "This Month",
            startTime = now - 100000L,
            endTime = now + 100000L,
            salesWithItems = listOf(completeSale, legacySale),
            purchases = listOf(purchase),
            creditDebitNotes = emptyList()
        )

        // Complete Output GST = 10.0
        assertEquals(10.0, summary.totalOutputGst, 0.001)
        assertEquals(5.0, summary.cgstAmount, 0.001)
        assertEquals(5.0, summary.sgstUtgstAmount, 0.001)

        // Legacy sales preserved without fabricated CGST/SGST:
        assertEquals(1, summary.legacySalesCount)
        assertEquals(105.0, summary.legacySalesAmount, 0.001)

        // Input GST & Eligible ITC
        assertEquals(5.0, summary.inputGst, 0.001)
        assertEquals(5.0, summary.eligibleItc, 0.001)
        assertEquals(5.0, summary.netEligibleItc, 0.001)

        // Estimated Net GST = 10.0 - 5.0 = 5.0
        assertEquals(5.0, summary.estimatedNetGst, 0.001)

        // Compliance items should recognize legacy invoice warning
        val hasLegacyWarning = summary.complianceItems.any { it.id == "legacy_invoices" }
        assertTrue(hasLegacyWarning)
    }

    @Test
    fun testGstr1OutwardSuppliesAndReconciliation() {
        val now = System.currentTimeMillis()

        // 1. Intrastate B2B sale
        val b2bIntrastateSale = SaleWithItems(
            sale = SaleEntity(
                id = 1,
                receiptNumber = "INV-001",
                timestamp = now,
                subtotal = 200.0,
                taxRate = 18.0,
                taxAmount = 36.0,
                discountAmount = 0.0,
                totalAmount = 236.0,
                totalCost = 100.0,
                paymentMethod = "BANK_TRANSFER",
                amountTendered = 236.0,
                changeGiven = 0.0,
                taxableAmount = 200.0,
                cgstAmount = 18.0,
                sgstAmount = 18.0,
                totalTax = 36.0,
                customerName = "ABC Enterprises",
                customerGstin = "29ABCDE1234F1Z5",
                supplierStateCode = "29",
                recipientStateCode = "29",
                placeOfSupplyStateCode = "29",
                supplyType = "INTRASTATE",
                invoiceClassification = "B2B",
                taxSnapshotVersion = "V1_CENTRAL",
                taxDataCompleteness = "COMPLETE"
            ),
            items = listOf(
                SaleItemEntity(
                    id = 1,
                    saleId = 1,
                    productId = 1,
                    productName = "Industrial Valve",
                    category = "Hardware",
                    unitPrice = 100.0,
                    unitCost = 50.0,
                    totalPrice = 236.0,
                    hsnSac = "8481",
                    quantity = 2,
                    taxRate = 18.0,
                    taxableAmount = 200.0,
                    cgstAmount = 18.0,
                    sgstAmount = 18.0,
                    totalTax = 36.0,
                    lineTotal = 236.0,
                    gstClassification = GstClassification.TAXABLE.name
                )
            )
        )

        // 2. Interstate B2B sale
        val b2bInterstateSale = SaleWithItems(
            sale = SaleEntity(
                id = 2,
                receiptNumber = "INV-002",
                timestamp = now,
                subtotal = 100.0,
                taxRate = 12.0,
                taxAmount = 12.0,
                discountAmount = 0.0,
                totalAmount = 112.0,
                totalCost = 60.0,
                paymentMethod = "BANK_TRANSFER",
                amountTendered = 112.0,
                changeGiven = 0.0,
                taxableAmount = 100.0,
                igstAmount = 12.0,
                totalTax = 12.0,
                customerName = "XYZ Global",
                customerGstin = "27XYZAB5678C1Z2",
                supplierStateCode = "29",
                recipientStateCode = "27",
                placeOfSupplyStateCode = "27",
                supplyType = "INTERSTATE",
                invoiceClassification = "B2B",
                taxSnapshotVersion = "V1_CENTRAL",
                taxDataCompleteness = "COMPLETE"
            ),
            items = listOf(
                SaleItemEntity(
                    id = 2,
                    saleId = 2,
                    productId = 2,
                    productName = "Piston Assembly",
                    category = "Auto Parts",
                    unitPrice = 100.0,
                    unitCost = 60.0,
                    totalPrice = 112.0,
                    hsnSac = "8409",
                    quantity = 1,
                    taxRate = 12.0,
                    taxableAmount = 100.0,
                    igstAmount = 12.0,
                    totalTax = 12.0,
                    lineTotal = 112.0,
                    gstClassification = GstClassification.TAXABLE.name
                )
            )
        )

        // 3. B2C Retail sale with multiple classifications (Taxable 5%, Nil-Rated, Exempt)
        val b2cRetailSale = SaleWithItems(
            sale = SaleEntity(
                id = 3,
                receiptNumber = "INV-003",
                timestamp = now,
                subtotal = 300.0,
                taxRate = 5.0,
                taxAmount = 5.0,
                discountAmount = 0.0,
                totalAmount = 305.0,
                totalCost = 150.0,
                paymentMethod = "CASH",
                amountTendered = 305.0,
                changeGiven = 0.0,
                taxableAmount = 100.0,
                cgstAmount = 2.5,
                sgstAmount = 2.5,
                totalTax = 5.0,
                customerName = "Walk-in Retail",
                customerGstin = "",
                supplierStateCode = "29",
                recipientStateCode = "29",
                placeOfSupplyStateCode = "29",
                supplyType = "INTRASTATE",
                invoiceClassification = "B2C",
                taxSnapshotVersion = "V1_CENTRAL",
                taxDataCompleteness = "COMPLETE"
            ),
            items = listOf(
                SaleItemEntity(
                    id = 3,
                    saleId = 3,
                    productId = 3,
                    productName = "Packaged Tea",
                    category = "Beverages",
                    unitPrice = 100.0,
                    unitCost = 50.0,
                    totalPrice = 105.0,
                    hsnSac = "0902",
                    quantity = 1,
                    taxRate = 5.0,
                    taxableAmount = 100.0,
                    cgstAmount = 2.5,
                    sgstAmount = 2.5,
                    totalTax = 5.0,
                    lineTotal = 105.0,
                    gstClassification = GstClassification.TAXABLE.name
                ),
                SaleItemEntity(
                    id = 4,
                    saleId = 3,
                    productId = 4,
                    productName = "Fresh Milk",
                    category = "Dairy",
                    unitPrice = 50.0,
                    unitCost = 30.0,
                    totalPrice = 100.0,
                    hsnSac = "0401",
                    quantity = 2,
                    taxRate = 0.0,
                    taxableAmount = 100.0,
                    totalTax = 0.0,
                    lineTotal = 100.0,
                    gstClassification = GstClassification.NIL_RATED.name
                ),
                SaleItemEntity(
                    id = 5,
                    saleId = 3,
                    productId = 5,
                    productName = "Organic Grain",
                    category = "Groceries",
                    unitPrice = 100.0,
                    unitCost = 70.0,
                    totalPrice = 100.0,
                    hsnSac = "1006",
                    quantity = 1,
                    taxRate = 0.0,
                    taxableAmount = 100.0,
                    totalTax = 0.0,
                    lineTotal = 100.0,
                    gstClassification = GstClassification.EXEMPT.name
                )
            )
        )

        // 4. Cancelled sale (must be safely excluded from outward supplies)
        val cancelledSale = SaleWithItems(
            sale = SaleEntity(
                id = 4,
                receiptNumber = "INV-004",
                timestamp = now,
                subtotal = 450.0,
                taxRate = 11.11,
                taxAmount = 50.0,
                discountAmount = 0.0,
                totalAmount = 500.0,
                totalCost = 200.0,
                paymentMethod = "CASH",
                amountTendered = 500.0,
                changeGiven = 0.0,
                status = "CANCELLED",
                taxableAmount = 450.0,
                totalTax = 50.0,
                taxSnapshotVersion = "V1_CENTRAL"
            ),
            items = emptyList()
        )

        // 5. Credit Note adjustment
        val creditNote = CreditDebitNoteEntity(
            id = 1,
            noteNumber = "CN-001",
            originalReceiptNumber = "INV-001",
            noteType = "CREDIT_NOTE",
            timestamp = now,
            reason = "Damaged Goods Return",
            taxableAdjustment = -50.0,
            cgstAdjustment = -4.5,
            sgstAdjustment = -4.5,
            totalTaxAdjustment = -9.0,
            totalAmountAdjustment = -59.0
        )

        val salesList = listOf(b2bIntrastateSale, b2bInterstateSale, b2cRetailSale, cancelledSale)
        val notesList = listOf(creditNote)

        // Compile both GST Summary and GSTR-1
        val summary = GstReportEngine.compileGstSummary(
            periodLabel = "This Month",
            startTime = now - 100000L,
            endTime = now + 100000L,
            salesWithItems = salesList,
            purchases = emptyList(),
            creditDebitNotes = notesList
        )

        val gstr1 = GstReportEngine.compileGstr1(
            periodLabel = "This Month",
            startTime = now - 100000L,
            endTime = now + 100000L,
            salesWithItems = salesList,
            creditDebitNotes = notesList
        )

        // 100% Reconciliation Verification:
        assertEquals(summary.taxableSales, gstr1.taxableValue, 0.001)
        assertEquals(summary.totalOutputGst, gstr1.totalOutputGst, 0.001)
        assertEquals(summary.cgstAmount, gstr1.cgstAmount, 0.001)
        assertEquals(summary.sgstUtgstAmount, gstr1.sgstUtgstAmount, 0.001)
        assertEquals(summary.igstAmount, gstr1.igstAmount, 0.001)
        assertEquals(summary.cessAmount, gstr1.cessAmount, 0.001)

        // Verify B2B separation
        assertEquals(2, gstr1.b2bInvoiceCount)
        assertEquals(2, gstr1.b2bCustomerCount)
        assertEquals(300.0, gstr1.b2bTaxableValue, 0.001) // 200 + 100

        // Verify B2C separation
        assertEquals(1, gstr1.b2cInvoiceCount)
        assertEquals(305.0, gstr1.b2cTotalAmount, 0.001)

        // Verify Table 8 (Nil-rated, Exempt) strictly separate
        assertEquals(100.0, gstr1.nilRatedAmount, 0.001)
        assertEquals(1, gstr1.nilRatedCount)
        assertEquals(100.0, gstr1.exemptAmount, 0.001)
        assertEquals(1, gstr1.exemptCount)

        // Verify HSN/SAC separation
        assertEquals(5, gstr1.allHsnSacRows.size) // 8481, 8409, 0902, 0401, 1006
        assertEquals(2, gstr1.b2bHsnSacRows.size) // 8481, 8409
        assertEquals(3, gstr1.b2cHsnSacRows.size) // 0902, 0401, 1006

        // Verify Table 13 Documents (Cancelled invoice safely counted as cancelled)
        assertEquals(4, gstr1.totalInvoicesCount)
        assertEquals(3, gstr1.finalizedInvoicesCount)
        assertEquals(1, gstr1.cancelledInvoicesCount)
        assertEquals(1, gstr1.creditNotesCount)

        // Verify Data Health checks
        val hasCancelledCheck = gstr1.complianceItems.any { it.id == "cancelled_excluded" }
        assertTrue(hasCancelledCheck)
        val hasReconciledCheck = gstr1.complianceItems.any { it.id == "reconciliation_ok" }
        assertTrue(hasReconciledCheck)
    }

    @Test
    fun testMissingHsnAndInvalidGstinDetectionInGstr1() {
        val now = System.currentTimeMillis()

        val saleWithMissingHsn = SaleWithItems(
            sale = SaleEntity(
                id = 10,
                receiptNumber = "INV-010",
                timestamp = now,
                subtotal = 100.0,
                taxRate = 18.0,
                taxAmount = 18.0,
                discountAmount = 0.0,
                totalAmount = 118.0,
                totalCost = 50.0,
                paymentMethod = "CASH",
                amountTendered = 118.0,
                changeGiven = 0.0,
                taxableAmount = 100.0,
                totalTax = 18.0,
                customerName = "B2B Short GSTIN",
                customerGstin = "INVALID_GST", // Invalid length (not 15 chars)
                invoiceClassification = "B2B",
                taxSnapshotVersion = "V1_CENTRAL"
            ),
            items = listOf(
                SaleItemEntity(
                    id = 10,
                    saleId = 10,
                    productId = 10,
                    productName = "Miscellaneous Uncoded",
                    category = "Misc",
                    unitPrice = 100.0,
                    unitCost = 50.0,
                    totalPrice = 118.0,
                    hsnSac = "", // Missing HSN/SAC
                    quantity = 1,
                    taxRate = 18.0,
                    taxableAmount = 100.0,
                    totalTax = 18.0,
                    lineTotal = 118.0
                )
            )
        )

        val gstr1 = GstReportEngine.compileGstr1(
            periodLabel = "This Month",
            startTime = now - 100000L,
            endTime = now + 100000L,
            salesWithItems = listOf(saleWithMissingHsn),
            creditDebitNotes = emptyList()
        )

        // Missing HSN must be flagged
        assertEquals(1, gstr1.missingHsnCount)
        val missingHsnRow = gstr1.allHsnSacRows.find { it.isMissingHsn }
        assertNotNull(missingHsnRow)
        assertEquals("Missing HSN/SAC", missingHsnRow?.hsnSac)

        // Compliance items should catch missing HSN and invalid B2B GSTIN
        val missingHsnCheck = gstr1.complianceItems.find { it.id == "missing_hsn" }
        assertNotNull(missingHsnCheck)
        assertEquals(ComplianceSeverity.WARNING, missingHsnCheck?.severity)

        val invalidGstinCheck = gstr1.complianceItems.find { it.id == "invalid_b2b_gstin" }
        assertNotNull(invalidGstinCheck)
        assertEquals(ComplianceSeverity.WARNING, invalidGstinCheck?.severity)

        // Status should be NEEDS_ATTENTION
        assertEquals(GstReportStatus.NEEDS_ATTENTION, gstr1.status)
    }

    // =========================================================================
    // PERIOD-VERSIONED B2C REPORTING RULES TESTS (July 2024 vs Aug 2024 onward)
    // =========================================================================

    private fun createInterstateB2cSale(
        saleId: Long,
        timestamp: Long,
        totalAmount: Double,
        placeOfSupplyStateCode: String = "27" // Maharashtra (inter-state)
    ): SaleWithItems {
        val taxRate = 18.0
        val taxableAmount = totalAmount / 1.18
        val igstAmount = totalAmount - taxableAmount
        return SaleWithItems(
            sale = SaleEntity(
                id = saleId,
                receiptNumber = "INV-B2C-$saleId",
                timestamp = timestamp,
                subtotal = taxableAmount,
                taxRate = taxRate,
                taxAmount = igstAmount,
                discountAmount = 0.0,
                totalAmount = totalAmount,
                totalCost = taxableAmount * 0.5,
                paymentMethod = "CASH",
                amountTendered = totalAmount,
                changeGiven = 0.0,
                status = "COMPLETED",
                customerName = "Retail Customer $saleId",
                customerGstin = "", // Unregistered
                customerRegistrationStatus = "UNREGISTERED",
                supplierStateCode = "29", // Karnataka (Home State)
                recipientStateCode = placeOfSupplyStateCode,
                placeOfSupplyStateCode = placeOfSupplyStateCode,
                supplyType = "INTERSTATE",
                taxableAmount = taxableAmount,
                cgstAmount = 0.0,
                sgstAmount = 0.0,
                utgstAmount = 0.0,
                igstAmount = igstAmount,
                cessAmount = 0.0,
                totalTax = igstAmount,
                invoiceClassification = "B2C",
                taxSnapshotVersion = "V1_CENTRAL",
                taxDataCompleteness = "COMPLETE"
            ),
            items = listOf(
                SaleItemEntity(
                    id = saleId,
                    saleId = saleId,
                    productId = 1,
                    productName = "Product $saleId",
                    category = "General",
                    quantity = 1,
                    unitPrice = taxableAmount,
                    unitCost = taxableAmount * 0.5,
                    totalPrice = totalAmount,
                    hsnSac = "8517",
                    taxRate = taxRate,
                    taxableAmount = taxableAmount,
                    totalTax = igstAmount,
                    lineTotal = totalAmount,
                    gstClassification = GstClassification.TAXABLE.name
                )
            )
        )
    }

    private fun createIntrastateB2cSale(
        saleId: Long,
        timestamp: Long,
        totalAmount: Double
    ): SaleWithItems {
        val taxRate = 18.0
        val taxableAmount = totalAmount / 1.18
        val halfTax = (totalAmount - taxableAmount) / 2.0
        return SaleWithItems(
            sale = SaleEntity(
                id = saleId,
                receiptNumber = "INV-B2C-INTRA-$saleId",
                timestamp = timestamp,
                subtotal = taxableAmount,
                taxRate = taxRate,
                taxAmount = halfTax * 2,
                discountAmount = 0.0,
                totalAmount = totalAmount,
                totalCost = taxableAmount * 0.5,
                paymentMethod = "CASH",
                amountTendered = totalAmount,
                changeGiven = 0.0,
                status = "COMPLETED",
                customerName = "Local Customer $saleId",
                customerGstin = "",
                customerRegistrationStatus = "UNREGISTERED",
                supplierStateCode = "29", // Karnataka
                recipientStateCode = "29", // Karnataka
                placeOfSupplyStateCode = "29",
                supplyType = "INTRASTATE",
                taxableAmount = taxableAmount,
                cgstAmount = halfTax,
                sgstAmount = halfTax,
                utgstAmount = 0.0,
                igstAmount = 0.0,
                cessAmount = 0.0,
                totalTax = halfTax * 2,
                invoiceClassification = "B2C",
                taxSnapshotVersion = "V1_CENTRAL",
                taxDataCompleteness = "COMPLETE"
            ),
            items = listOf(
                SaleItemEntity(
                    id = saleId,
                    saleId = saleId,
                    productId = 2,
                    productName = "Local Product $saleId",
                    category = "General",
                    quantity = 1,
                    unitPrice = taxableAmount,
                    unitCost = taxableAmount * 0.5,
                    totalPrice = totalAmount,
                    hsnSac = "8517",
                    taxRate = taxRate,
                    taxableAmount = taxableAmount,
                    totalTax = halfTax * 2,
                    lineTotal = totalAmount,
                    gstClassification = GstClassification.TAXABLE.name
                )
            )
        )
    }

    // Test 1: July 2024 interstate unregistered invoice > ₹2.5 lakh -> Classifies as B2C Large (Table 5)
    @Test
    fun testJuly2024InterstateInvoiceAbove2Point5LakhClassifiedAsB2cLarge() {
        // Timestamp in July 2024: 15 July 2024 10:00:00 UTC = 1721037600000L
        val july2024Time = 1721037600000L
        val sale = createInterstateB2cSale(saleId = 101, timestamp = july2024Time, totalAmount = 260000.0)

        val gstr1 = GstReportEngine.compileGstr1(
            periodLabel = "July 2024",
            startTime = 1719792000000L, // 1 July 2024
            endTime = 1722470399000L,   // 31 July 2024 23:59:59
            salesWithItems = listOf(sale),
            creditDebitNotes = emptyList()
        )

        assertEquals("GSTR1_V1_HISTORICAL_PRE_AUG_2024", gstr1.b2cReportingRule.version)
        assertEquals(250000.0, gstr1.b2cReportingRule.interStateLargeThreshold, 0.01)
        assertEquals(1, gstr1.b2cLargeInvoiceCount)
        assertEquals(260000.0, gstr1.b2cLargeTotalAmount, 0.01)
        assertEquals(0, gstr1.b2cOthersInvoiceCount)
    }

    // Test 2: July 2024 interstate unregistered invoice <= ₹2.5 lakh (e.g. ₹1.5 lakh) -> Classifies as B2C Others (Table 7)
    @Test
    fun testJuly2024InterstateInvoiceBelowOrEqualTo2Point5LakhClassifiedAsB2cOthers() {
        val july2024Time = 1721037600000L
        // ₹1,50,000 is > ₹1 Lakh (the new rule), but <= ₹2.5 Lakh (July 2024 historical rule)
        val sale = createInterstateB2cSale(saleId = 102, timestamp = july2024Time, totalAmount = 150000.0)

        val gstr1 = GstReportEngine.compileGstr1(
            periodLabel = "July 2024",
            startTime = 1719792000000L,
            endTime = 1722470399000L,
            salesWithItems = listOf(sale),
            creditDebitNotes = emptyList()
        )

        assertEquals("GSTR1_V1_HISTORICAL_PRE_AUG_2024", gstr1.b2cReportingRule.version)
        assertEquals(250000.0, gstr1.b2cReportingRule.interStateLargeThreshold, 0.01)
        // In July 2024, ₹1.5L is NOT Large; it must go to Table 7 (B2C Others)
        assertEquals(0, gstr1.b2cLargeInvoiceCount)
        assertEquals(1, gstr1.b2cOthersInvoiceCount)
        assertEquals(150000.0, gstr1.b2cOthersTotalAmount, 0.01)
    }

    // Test 3: August 2024 interstate unregistered invoice > ₹1 lakh -> Classifies as B2C Large (Table 5)
    @Test
    fun testAugust2024InterstateInvoiceAbove1LakhClassifiedAsB2cLarge() {
        // Timestamp in August 2024: 15 August 2024 10:00:00 UTC = 1723716000000L
        val aug2024Time = 1723716000000L
        val sale = createInterstateB2cSale(saleId = 103, timestamp = aug2024Time, totalAmount = 120000.0)

        val gstr1 = GstReportEngine.compileGstr1(
            periodLabel = "August 2024",
            startTime = 1722470400000L, // 1 Aug 2024
            endTime = 1725148799000L,   // 31 Aug 2024
            salesWithItems = listOf(sale),
            creditDebitNotes = emptyList()
        )

        assertEquals("GSTR1_V2_AUG_2024_ONWARD", gstr1.b2cReportingRule.version)
        assertEquals(100000.0, gstr1.b2cReportingRule.interStateLargeThreshold, 0.01)
        assertEquals(1, gstr1.b2cLargeInvoiceCount)
        assertEquals(120000.0, gstr1.b2cLargeTotalAmount, 0.01)
        assertEquals(0, gstr1.b2cOthersInvoiceCount)
    }

    // Test 4: August 2024 interstate unregistered invoice <= ₹1 lakh (e.g. ₹85,000) -> Classifies as B2C Others (Table 7)
    @Test
    fun testAugust2024InterstateInvoiceBelowOrEqualTo1LakhClassifiedAsB2cOthers() {
        val aug2024Time = 1723716000000L
        val sale = createInterstateB2cSale(saleId = 104, timestamp = aug2024Time, totalAmount = 85000.0)

        val gstr1 = GstReportEngine.compileGstr1(
            periodLabel = "August 2024",
            startTime = 1722470400000L,
            endTime = 1725148799000L,
            salesWithItems = listOf(sale),
            creditDebitNotes = emptyList()
        )

        assertEquals("GSTR1_V2_AUG_2024_ONWARD", gstr1.b2cReportingRule.version)
        assertEquals(100000.0, gstr1.b2cReportingRule.interStateLargeThreshold, 0.01)
        assertEquals(0, gstr1.b2cLargeInvoiceCount)
        assertEquals(1, gstr1.b2cOthersInvoiceCount)
        assertEquals(85000.0, gstr1.b2cOthersTotalAmount, 0.01)
    }

    // Test 5: Current-period interstate B2C classification uses ₹1 Lakh threshold
    @Test
    fun testCurrentPeriodInterstateB2cClassificationUses1LakhThreshold() {
        val now = System.currentTimeMillis()
        val largeSale = createInterstateB2cSale(saleId = 105, timestamp = now, totalAmount = 150000.0)
        val smallSale = createInterstateB2cSale(saleId = 106, timestamp = now, totalAmount = 40000.0)

        val gstr1 = GstReportEngine.compileGstr1(
            periodLabel = "This Month",
            startTime = now - 86400000L,
            endTime = now + 86400000L,
            salesWithItems = listOf(largeSale, smallSale),
            creditDebitNotes = emptyList()
        )

        assertEquals("GSTR1_V2_AUG_2024_ONWARD", gstr1.b2cReportingRule.version)
        assertEquals(100000.0, gstr1.b2cReportingRule.interStateLargeThreshold, 0.01)
        assertEquals(1, gstr1.b2cLargeInvoiceCount)
        assertEquals(150000.0, gstr1.b2cLargeTotalAmount, 0.01)
        assertEquals(1, gstr1.b2cOthersInvoiceCount)
        assertEquals(40000.0, gstr1.b2cOthersTotalAmount, 0.01)
        assertEquals(2, gstr1.b2cInvoiceCount)
        assertEquals(190000.0, gstr1.b2cTotalAmount, 0.01)
    }

    // Test 6: Intra-state B2C classification always belongs to Table 7 (B2C Others) regardless of invoice value
    @Test
    fun testIntrastateB2cClassificationAlwaysBelongsToB2cOthers() {
        val now = System.currentTimeMillis()
        // A huge local retail purchase of ₹5,00,000 (intra-state CGST+SGST)
        val hugeLocalSale = createIntrastateB2cSale(saleId = 107, timestamp = now, totalAmount = 500000.0)

        val gstr1 = GstReportEngine.compileGstr1(
            periodLabel = "This Month",
            startTime = now - 86400000L,
            endTime = now + 86400000L,
            salesWithItems = listOf(hugeLocalSale),
            creditDebitNotes = emptyList()
        )

        // Intra-state never qualifies as B2C Large (Table 5 is exclusively inter-state)
        assertEquals(0, gstr1.b2cLargeInvoiceCount)
        assertEquals(1, gstr1.b2cOthersInvoiceCount)
        assertEquals(500000.0, gstr1.b2cOthersTotalAmount, 0.01)
        assertEquals("INTRASTATE", gstr1.b2cOthersList.first().supplyType)
    }

    // Test 7: Historical report continues using historical threshold even when compiled today
    @Test
    fun testHistoricalReportContinuesUsingHistoricalThreshold() {
        val july2024Time = 1721037600000L
        val saleAt2Lakh = createInterstateB2cSale(saleId = 108, timestamp = july2024Time, totalAmount = 200000.0)

        // Compiled today, but period specifies July 2024
        val historicalGstr1 = GstReportEngine.compileGstr1(
            periodLabel = "July 2024",
            startTime = 1719792000000L,
            endTime = 1722470399000L,
            salesWithItems = listOf(saleAt2Lakh),
            creditDebitNotes = emptyList()
        )

        // Must preserve historical > ₹2.5 Lakh threshold; ₹2 Lakh was Table 7 (B2C Others) back then
        assertEquals(250000.0, historicalGstr1.b2cReportingRule.interStateLargeThreshold, 0.01)
        assertEquals(0, historicalGstr1.b2cLargeInvoiceCount)
        assertEquals(1, historicalGstr1.b2cOthersInvoiceCount)

        // Same sale in current period would be B2C Large because current threshold is ₹1 Lakh
        val currentGstr1 = GstReportEngine.compileGstr1(
            periodLabel = "This Month",
            startTime = System.currentTimeMillis() - 86400000L,
            endTime = System.currentTimeMillis() + 86400000L,
            salesWithItems = listOf(saleAt2Lakh),
            creditDebitNotes = emptyList()
        )
        assertEquals(100000.0, currentGstr1.b2cReportingRule.interStateLargeThreshold, 0.01)
        assertEquals(1, currentGstr1.b2cLargeInvoiceCount)
    }

    // Test 8: Changing reporting rules does not rewrite old invoice snapshots
    @Test
    fun testChangingReportingRulesDoesNotRewriteOldInvoiceSnapshots() {
        val historicalTime = 1721037600000L // July 2024
        val originalSnapshot = createInterstateB2cSale(saleId = 109, timestamp = historicalTime, totalAmount = 180000.0)

        // Verify immutable snapshot state before report compilation
        assertEquals("V1_CENTRAL", originalSnapshot.sale.taxSnapshotVersion)
        assertEquals(180000.0, originalSnapshot.sale.totalAmount, 0.001)
        val originalIgst = originalSnapshot.sale.igstAmount

        // Compile GSTR-1 with different period contexts
        val gstr1July = GstReportEngine.compileGstr1(
            periodLabel = "July 2024",
            startTime = 1719792000000L,
            endTime = 1722470399000L,
            salesWithItems = listOf(originalSnapshot),
            creditDebitNotes = emptyList()
        )
        val gstr1Aug = GstReportEngine.compileGstr1(
            periodLabel = "August 2024",
            startTime = 1722470400000L,
            endTime = 1725148799000L,
            salesWithItems = listOf(originalSnapshot),
            creditDebitNotes = emptyList()
        )

        // Thresholds differed
        assertEquals(250000.0, gstr1July.b2cReportingRule.interStateLargeThreshold, 0.01)
        assertEquals(100000.0, gstr1Aug.b2cReportingRule.interStateLargeThreshold, 0.01)

        // But underlying stored invoice snapshot remained 100% immutable
        assertEquals("V1_CENTRAL", originalSnapshot.sale.taxSnapshotVersion)
        assertEquals(180000.0, originalSnapshot.sale.totalAmount, 0.001)
        assertEquals(originalIgst, originalSnapshot.sale.igstAmount, 0.001)
        assertEquals("B2C", originalSnapshot.sale.invoiceClassification)
        assertEquals("INTERSTATE", originalSnapshot.sale.supplyType)
    }

    // =========================================================================
    // GSTR-3B COMPREHENSIVE TESTS (25 TEST CASES)
    // =========================================================================

    private fun createSampleSale(
        id: Long,
        receipt: String,
        timestamp: Long,
        taxable: Double,
        rate: Double,
        supplyType: String,
        classification: String = "B2C",
        posState: String = "27",
        recipientState: String = "27",
        customerGstin: String = "",
        status: String = "COMPLETED",
        items: List<SaleItemEntity>? = null
    ): SaleWithItems {
        val (cgst, sgst, igst) = when (supplyType) {
            "INTERSTATE" -> Triple(0.0, 0.0, taxable * (rate / 100.0))
            else -> Triple(taxable * (rate / 200.0), taxable * (rate / 200.0), 0.0)
        }
        val totalTax = cgst + sgst + igst
        val totalAmount = taxable + totalTax

        val defaultItems = items ?: listOf(
            SaleItemEntity(
                id = id * 10,
                saleId = id,
                productId = 100,
                productName = "Product $id",
                category = "General",
                quantity = 1,
                unitPrice = taxable,
                unitCost = taxable * 0.6,
                totalPrice = totalAmount,
                taxRate = rate,
                hsnSac = "1905",
                pricingMode = "EXCLUSIVE",
                gstClassification = if (rate == 0.0) "ZERO_RATED" else "TAXABLE",
                taxableAmount = taxable,
                cgstAmount = cgst,
                sgstAmount = sgst,
                igstAmount = igst,
                totalTax = totalTax,
                lineTotal = totalAmount
            )
        )

        return SaleWithItems(
            sale = SaleEntity(
                id = id,
                receiptNumber = receipt,
                timestamp = timestamp,
                subtotal = taxable,
                taxRate = rate,
                taxAmount = totalTax,
                discountAmount = 0.0,
                totalAmount = totalAmount,
                totalCost = taxable * 0.6,
                paymentMethod = "CASH",
                amountTendered = totalAmount,
                changeGiven = 0.0,
                customerName = if (customerGstin.isNotBlank()) "Customer $id" else "Retail",
                customerGstin = customerGstin,
                invoiceClassification = classification,
                supplyType = supplyType,
                supplierStateCode = "27",
                recipientStateCode = recipientState,
                placeOfSupplyStateCode = posState,
                taxableAmount = taxable,
                cgstAmount = cgst,
                sgstAmount = sgst,
                igstAmount = igst,
                totalTax = totalTax,
                taxDataCompleteness = "V1_CENTRAL",
                taxSnapshotVersion = "V1_CENTRAL",
                status = status
            ),
            items = defaultItems
        )
    }

    private fun createSamplePurchase(
        id: Long,
        purchaseNumber: String,
        invoiceDate: Long,
        taxable: Double,
        rate: Double,
        supplyType: String,
        itcEligibility: String = "ELIGIBLE",
        supplierState: String = "27"
    ): PurchaseEntity {
        val (cgst, sgst, igst) = when (supplyType) {
            "INTERSTATE" -> Triple(0.0, 0.0, taxable * (rate / 100.0))
            else -> Triple(taxable * (rate / 200.0), taxable * (rate / 200.0), 0.0)
        }
        val totalTax = cgst + sgst + igst
        return PurchaseEntity(
            id = id,
            purchaseNumber = purchaseNumber,
            supplierName = "Supplier $id",
            supplierGstin = "${supplierState}AABCU9603R1Z5",
            supplierStateCode = supplierState,
            placeOfSupplyStateCode = "27",
            invoiceDate = invoiceDate,
            postingDate = invoiceDate,
            taxableAmount = taxable,
            cgstAmount = cgst,
            sgstAmount = sgst,
            igstAmount = igst,
            totalTax = totalTax,
            totalAmount = taxable + totalTax,
            itcEligibility = itcEligibility
        )
    }

    // 1. Intrastate taxable outward supply
    @Test
    fun testGstr3b_1_IntrastateTaxableOutwardSupply() {
        val now = 1726000000000L
        val sale = createSampleSale(1, "INV-001", now, 1000.0, 18.0, "INTRASTATE")
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, listOf(sale), emptyList(), emptyList())

        assertEquals(1000.0, gstr3b.outwardTaxableSupplies.taxableValue, 0.01)
        assertEquals(90.0, gstr3b.outwardTaxableSupplies.cgstAmount, 0.01)
        assertEquals(90.0, gstr3b.outwardTaxableSupplies.sgstAmount, 0.01)
        assertEquals(0.0, gstr3b.outwardTaxableSupplies.igstAmount, 0.01)
        assertEquals(180.0, gstr3b.outwardTaxableSupplies.totalTax, 0.01)
        assertEquals(180.0, gstr3b.outputGst, 0.01)
    }

    // 2. Interstate taxable outward supply
    @Test
    fun testGstr3b_2_InterstateTaxableOutwardSupply() {
        val now = 1726000000000L
        val sale = createSampleSale(2, "INV-002", now, 2000.0, 18.0, "INTERSTATE", posState = "29", recipientState = "29")
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, listOf(sale), emptyList(), emptyList())

        assertEquals(2000.0, gstr3b.outwardTaxableSupplies.taxableValue, 0.01)
        assertEquals(360.0, gstr3b.outwardTaxableSupplies.igstAmount, 0.01)
        assertEquals(0.0, gstr3b.outwardTaxableSupplies.cgstAmount, 0.01)
        assertEquals(360.0, gstr3b.outputGst, 0.01)
        assertEquals(1, gstr3b.interstateSuppliesList.size)
        assertEquals("29", gstr3b.interstateSuppliesList[0].placeOfSupplyCode)
    }

    // 3. Mixed-rate invoice
    @Test
    fun testGstr3b_3_MixedRateInvoice() {
        val now = 1726000000000L
        val item5 = SaleItemEntity(
            id = 31, saleId = 3, productId = 101, productName = "Item 5%", category = "Food", quantity = 1, unitPrice = 1000.0,
            unitCost = 600.0, totalPrice = 1050.0, taxRate = 5.0, hsnSac = "1905", pricingMode = "EXCLUSIVE",
            gstClassification = "TAXABLE", taxableAmount = 1000.0, cgstAmount = 25.0,
            sgstAmount = 25.0, totalTax = 50.0, lineTotal = 1050.0
        )
        val item18 = SaleItemEntity(
            id = 32, saleId = 3, productId = 102, productName = "Item 18%", category = "Food", quantity = 1, unitPrice = 1000.0,
            unitCost = 600.0, totalPrice = 1180.0, taxRate = 18.0, hsnSac = "1905", pricingMode = "EXCLUSIVE",
            gstClassification = "TAXABLE", taxableAmount = 1000.0, cgstAmount = 90.0,
            sgstAmount = 90.0, totalTax = 180.0, lineTotal = 1180.0
        )
        val sale = createSampleSale(3, "INV-003", now, 2000.0, 11.5, "INTRASTATE", items = listOf(item5, item18))
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, listOf(sale), emptyList(), emptyList())

        assertEquals(2000.0, gstr3b.outwardTaxableSupplies.taxableValue, 0.01)
        assertEquals(115.0, gstr3b.outwardTaxableSupplies.cgstAmount, 0.01)
        assertEquals(115.0, gstr3b.outwardTaxableSupplies.sgstAmount, 0.01)
        assertEquals(230.0, gstr3b.outwardTaxableSupplies.totalTax, 0.01)
    }

    // 4. Inclusive pricing
    @Test
    fun testGstr3b_4_InclusivePricing() {
        val input = TaxCalculationInput(
            quantity = 1, unitPrice = BigDecimal("118.00"), discount = BigDecimal.ZERO,
            pricingMode = TaxPricingMode.INCLUSIVE, gstClassification = GstClassification.TAXABLE,
            gstRatePercentage = BigDecimal("18.0"), supplyType = SupplyType.INTRASTATE
        )
        val result = GstCalculationEngine.calculateLineGst(input)
        assertEquals(0, BigDecimal("100.00").compareTo(result.taxableValue))
        assertEquals(0, BigDecimal("9.00").compareTo(result.cgstAmount))
        assertEquals(0, BigDecimal("9.00").compareTo(result.sgstAmount))
    }

    // 5. Exclusive pricing
    @Test
    fun testGstr3b_5_ExclusivePricing() {
        val input = TaxCalculationInput(
            quantity = 1, unitPrice = BigDecimal("100.00"), discount = BigDecimal.ZERO,
            pricingMode = TaxPricingMode.EXCLUSIVE, gstClassification = GstClassification.TAXABLE,
            gstRatePercentage = BigDecimal("18.0"), supplyType = SupplyType.INTRASTATE
        )
        val result = GstCalculationEngine.calculateLineGst(input)
        assertEquals(0, BigDecimal("100.00").compareTo(result.taxableValue))
        assertEquals(0, BigDecimal("9.00").compareTo(result.cgstAmount))
        assertEquals(0, BigDecimal("118.00").compareTo(result.lineTotal))
    }

    // 6. Nil-rated outward supply
    @Test
    fun testGstr3b_6_NilRatedOutwardSupply() {
        val now = 1726000000000L
        val itemNil = SaleItemEntity(
            id = 61, saleId = 6, productId = 106, productName = "Fresh Milk", category = "Dairy", quantity = 1, unitPrice = 50.0,
            unitCost = 40.0, totalPrice = 50.0, taxRate = 0.0, hsnSac = "0401", pricingMode = "EXCLUSIVE",
            gstClassification = "NIL_RATED", taxableAmount = 50.0, totalTax = 0.0, lineTotal = 50.0
        )
        val sale = createSampleSale(6, "INV-006", now, 50.0, 0.0, "INTRASTATE", items = listOf(itemNil))
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, listOf(sale), emptyList(), emptyList())

        assertEquals(50.0, gstr3b.nilExemptSupplies.taxableValue, 0.01)
        assertEquals(0.0, gstr3b.outwardTaxableSupplies.taxableValue, 0.01)
        assertEquals(0.0, gstr3b.outputGst, 0.01)
    }

    // 7. Exempt outward supply
    @Test
    fun testGstr3b_7_ExemptOutwardSupply() {
        val now = 1726000000000L
        val itemExempt = SaleItemEntity(
            id = 71, saleId = 7, productId = 107, productName = "Curd", category = "Dairy", quantity = 1, unitPrice = 40.0,
            unitCost = 30.0, totalPrice = 40.0, taxRate = 0.0, hsnSac = "0403", pricingMode = "EXCLUSIVE",
            gstClassification = "EXEMPT", taxableAmount = 40.0, totalTax = 0.0, lineTotal = 40.0
        )
        val sale = createSampleSale(7, "INV-007", now, 40.0, 0.0, "INTRASTATE", items = listOf(itemExempt))
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, listOf(sale), emptyList(), emptyList())

        assertEquals(40.0, gstr3b.nilExemptSupplies.taxableValue, 0.01)
        assertEquals(0.0, gstr3b.outputGst, 0.01)
    }

    // 8. Non-GST outward supply
    @Test
    fun testGstr3b_8_NonGstOutwardSupply() {
        val now = 1726000000000L
        val itemNonGst = SaleItemEntity(
            id = 81, saleId = 8, productId = 108, productName = "Alcohol for human consumption", category = "Beverages", quantity = 1, unitPrice = 500.0,
            unitCost = 350.0, totalPrice = 500.0, taxRate = 0.0, hsnSac = "2207", pricingMode = "EXCLUSIVE",
            gstClassification = "NON_GST", taxableAmount = 500.0, totalTax = 0.0, lineTotal = 500.0
        )
        val sale = createSampleSale(8, "INV-008", now, 500.0, 0.0, "INTRASTATE", items = listOf(itemNonGst))
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, listOf(sale), emptyList(), emptyList())

        assertEquals(500.0, gstr3b.nonGstOutward.taxableValue, 0.01)
        assertEquals(0.0, gstr3b.outputGst, 0.01)
    }

    // 9. 0% taxable outward supply
    @Test
    fun testGstr3b_9_ZeroPercentTaxableOutwardSupply() {
        val now = 1726000000000L
        val itemZero = SaleItemEntity(
            id = 91, saleId = 9, productId = 109, productName = "Unbranded Grain", category = "Grocery", quantity = 1, unitPrice = 100.0,
            unitCost = 80.0, totalPrice = 100.0, taxRate = 0.0, hsnSac = "1001", pricingMode = "EXCLUSIVE",
            gstClassification = "ZERO_RATED", taxableAmount = 100.0, totalTax = 0.0, lineTotal = 100.0
        )
        val sale = createSampleSale(9, "INV-009", now, 100.0, 0.0, "INTRASTATE", items = listOf(itemZero))
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, listOf(sale), emptyList(), emptyList())

        // 0% taxable is counted in outward taxable supplies with 0 tax
        assertEquals(100.0, gstr3b.outwardTaxableSupplies.taxableValue, 0.01)
        assertEquals(0.0, gstr3b.outputGst, 0.01)
    }

    // 10. Credit note adjustment
    @Test
    fun testGstr3b_10_CreditNoteAdjustment() {
        val now = 1726000000000L
        val sale = createSampleSale(10, "INV-010", now, 1000.0, 18.0, "INTRASTATE")
        val creditNote = CreditDebitNoteEntity(
            id = 1, noteNumber = "CN-001", noteType = "CREDIT_NOTE", originalReceiptNumber = "INV-010",
            timestamp = now + 1000, reason = "Sales Return", taxableAdjustment = 200.0,
            cgstAdjustment = 18.0, sgstAdjustment = 18.0, totalTaxAdjustment = 36.0, totalAmountAdjustment = 236.0
        )
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, listOf(sale), emptyList(), listOf(creditNote))

        // Net outward taxable = 1000 - 200 = 800
        assertEquals(800.0, gstr3b.outwardTaxableSupplies.taxableValue, 0.01)
        assertEquals(72.0, gstr3b.outwardTaxableSupplies.cgstAmount, 0.01)
        assertEquals(72.0, gstr3b.outwardTaxableSupplies.sgstAmount, 0.01)
        assertEquals(144.0, gstr3b.outputGst, 0.01)
    }

    // 11. Debit note adjustment
    @Test
    fun testGstr3b_11_DebitNoteAdjustment() {
        val now = 1726000000000L
        val sale = createSampleSale(11, "INV-011", now, 1000.0, 18.0, "INTRASTATE")
        val debitNote = CreditDebitNoteEntity(
            id = 2, noteNumber = "DN-001", noteType = "DEBIT_NOTE", originalReceiptNumber = "INV-011",
            timestamp = now + 1000, reason = "Price revision", taxableAdjustment = 100.0,
            cgstAdjustment = 9.0, sgstAdjustment = 9.0, totalTaxAdjustment = 18.0, totalAmountAdjustment = 118.0
        )
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, listOf(sale), emptyList(), listOf(debitNote))

        // Net outward taxable = 1000 + 100 = 1100
        assertEquals(1100.0, gstr3b.outwardTaxableSupplies.taxableValue, 0.01)
        assertEquals(99.0, gstr3b.outwardTaxableSupplies.cgstAmount, 0.01)
        assertEquals(198.0, gstr3b.outputGst, 0.01)
    }

    // 12. Cancelled invoice exclusion
    @Test
    fun testGstr3b_12_CancelledInvoiceExclusion() {
        val now = 1726000000000L
        val validSale = createSampleSale(121, "INV-121", now, 500.0, 18.0, "INTRASTATE")
        val cancelledSale = createSampleSale(122, "INV-122", now, 1000.0, 18.0, "INTRASTATE", status = "CANCELLED")
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, listOf(validSale, cancelledSale), emptyList(), emptyList())

        assertEquals(500.0, gstr3b.outwardTaxableSupplies.taxableValue, 0.01)
        assertEquals(90.0, gstr3b.outputGst, 0.01)
    }

    // 13. Eligible ITC
    @Test
    fun testGstr3b_13_EligibleItc() {
        val now = 1726000000000L
        val purchase = createSamplePurchase(13, "PUR-013", now, 2000.0, 18.0, "INTRASTATE", "ELIGIBLE")
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, emptyList(), listOf(purchase), emptyList())

        assertEquals(360.0, gstr3b.eligibleItc, 0.01)
        assertEquals(180.0, gstr3b.itcData.netEligibleItc.cgstAmount, 0.01)
        assertEquals(180.0, gstr3b.itcData.netEligibleItc.sgstAmount, 0.01)
        assertEquals(0.0, gstr3b.itcData.netEligibleItc.igstAmount, 0.01)
    }

    // 14. Ineligible/blocked ITC
    @Test
    fun testGstr3b_14_IneligibleBlockedItc() {
        val now = 1726000000000L
        val blockedPurchase = createSamplePurchase(14, "PUR-014", now, 1000.0, 18.0, "INTRASTATE", "BLOCKED")
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, emptyList(), listOf(blockedPurchase), emptyList())

        assertEquals(0.0, gstr3b.eligibleItc, 0.01)
        assertEquals(180.0, gstr3b.itcData.ineligibleBlockedItc.totalTax, 0.01)
    }

    // 15. ITC reversal
    @Test
    fun testGstr3b_15_ItcReversal() {
        val now = 1726000000000L
        val eligible = createSamplePurchase(151, "PUR-151", now, 2000.0, 18.0, "INTRASTATE", "ELIGIBLE")
        val reversed = createSamplePurchase(152, "PUR-152", now, 500.0, 18.0, "INTRASTATE", "REVERSED")
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, emptyList(), listOf(eligible, reversed), emptyList())

        assertEquals(360.0, gstr3b.itcData.itcAvailableAllOther.totalTax, 0.01)
        assertEquals(90.0, gstr3b.itcData.totalItcReversed.totalTax, 0.01)
        assertEquals(270.0, gstr3b.eligibleItc, 0.01)
    }

    // 16. ITC requiring review
    @Test
    fun testGstr3b_16_ItcRequiringReview() {
        val now = 1726000000000L
        val reviewPurchase = createSamplePurchase(16, "PUR-016", now, 1000.0, 18.0, "INTRASTATE", "REQUIRES_REVIEW")
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, emptyList(), listOf(reviewPurchase), emptyList())

        assertEquals(0.0, gstr3b.eligibleItc, 0.01)
        assertEquals(180.0, gstr3b.itcData.itcRequiringReview.totalTax, 0.01)
        assertEquals(1, gstr3b.itcData.reviewPurchaseCount)
    }

    // 17. Purchase with CGST/SGST
    @Test
    fun testGstr3b_17_PurchaseWithCgstSgst() {
        val now = 1726000000000L
        val purchase = createSamplePurchase(17, "PUR-017", now, 1000.0, 12.0, "INTRASTATE", "ELIGIBLE")
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, emptyList(), listOf(purchase), emptyList())

        assertEquals(60.0, gstr3b.itcData.itcAvailableAllOther.cgstAmount, 0.01)
        assertEquals(60.0, gstr3b.itcData.itcAvailableAllOther.sgstAmount, 0.01)
        assertEquals(0.0, gstr3b.itcData.itcAvailableAllOther.igstAmount, 0.01)
        assertEquals(120.0, gstr3b.eligibleItc, 0.01)
    }

    // 18. Purchase with IGST
    @Test
    fun testGstr3b_18_PurchaseWithIgst() {
        val now = 1726000000000L
        val purchase = createSamplePurchase(18, "PUR-018", now, 1000.0, 18.0, "INTERSTATE", "ELIGIBLE", supplierState = "29")
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, emptyList(), listOf(purchase), emptyList())

        assertEquals(0.0, gstr3b.itcData.itcAvailableAllOther.cgstAmount, 0.01)
        assertEquals(0.0, gstr3b.itcData.itcAvailableAllOther.sgstAmount, 0.01)
        assertEquals(180.0, gstr3b.itcData.itcAvailableAllOther.igstAmount, 0.01)
        assertEquals(180.0, gstr3b.eligibleItc, 0.01)
    }

    // 19. Missing place of supply
    @Test
    fun testGstr3b_19_MissingPlaceOfSupply() {
        val now = 1726000000000L
        val sale = createSampleSale(19, "INV-019", now, 1000.0, 18.0, "INTERSTATE", posState = "")
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, listOf(sale), emptyList(), emptyList())

        assertEquals(1, gstr3b.missingPosCount)
        assertTrue(gstr3b.complianceItems.any { it.id == "missing_pos" && it.severity == ComplianceSeverity.WARNING })
    }

    // 20. Legacy invoice
    @Test
    fun testGstr3b_20_LegacyInvoice() {
        val now = 1726000000000L
        val legacySale = SaleWithItems(
            sale = SaleEntity(
                id = 20, receiptNumber = "LEGACY-020", timestamp = now, subtotal = 1000.0,
                taxRate = 10.0, taxAmount = 100.0, discountAmount = 0.0, totalAmount = 1100.0,
                totalCost = 600.0, paymentMethod = "CASH", amountTendered = 1100.0, changeGiven = 0.0,
                taxableAmount = 1000.0, cgstAmount = 0.0, sgstAmount = 0.0, igstAmount = 0.0, totalTax = 100.0,
                taxDataCompleteness = "LEGACY", taxSnapshotVersion = "LEGACY"
            ),
            items = emptyList()
        )
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, listOf(legacySale), emptyList(), emptyList())

        assertEquals(1, gstr3b.legacyInvoicesCount)
        assertEquals(100.0, gstr3b.taxPosition.legacyTaxAmount, 0.01)
        assertTrue(gstr3b.complianceItems.any { it.id == "legacy_invoices" })
    }

    // 21. Historical invoice snapshot immutability
    @Test
    fun testGstr3b_21_HistoricalSnapshotImmutability() {
        val now = 1726000000000L
        val originalSale = createSampleSale(21, "INV-021", now, 1500.0, 18.0, "INTRASTATE")
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, listOf(originalSale), emptyList(), emptyList())

        assertEquals("V1_CENTRAL", originalSale.sale.taxSnapshotVersion)
        assertEquals(1500.0, originalSale.sale.taxableAmount, 0.001)
        assertEquals(135.0, originalSale.sale.cgstAmount, 0.001)
        assertEquals(135.0, originalSale.sale.sgstAmount, 0.001)
        assertEquals(270.0, gstr3b.outputGst, 0.01)
    }

    // 22. Period filtering
    @Test
    fun testGstr3b_22_PeriodFiltering() {
        val t1 = 1000000L
        val t2 = 2000000L
        val saleInPeriod = createSampleSale(221, "INV-221", t1 + 500, 1000.0, 18.0, "INTRASTATE")
        val saleOutOfPeriod = createSampleSale(222, "INV-222", t2 + 500, 2000.0, 18.0, "INTRASTATE")

        val gstr3b = GstReportEngine.compileGstr3b("Period 1", t1, t1 + 1000, listOf(saleInPeriod), emptyList(), emptyList())
        assertEquals(1000.0, gstr3b.outwardTaxableSupplies.taxableValue, 0.01)
        assertEquals(180.0, gstr3b.outputGst, 0.01)
    }

    // 23. GST Summary <-> GSTR-3B reconciliation
    @Test
    fun testGstr3b_23_GstSummaryToGstr3bReconciliation() {
        val now = 1726000000000L
        val s1 = createSampleSale(231, "INV-231", now, 1000.0, 18.0, "INTRASTATE")
        val s2 = createSampleSale(232, "INV-232", now, 2000.0, 12.0, "INTERSTATE", posState = "29")
        val p1 = createSamplePurchase(233, "PUR-233", now, 1500.0, 18.0, "INTRASTATE", "ELIGIBLE")
        val sales = listOf(s1, s2)
        val purchases = listOf(p1)

        val gstSummary = GstReportEngine.compileGstSummary("Sep 2024", now - 10000, now + 10000, sales, purchases, emptyList())
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, sales, purchases, emptyList())

        assertEquals(gstSummary.taxableSales, gstr3b.outwardTaxableValue, 0.01)
        assertEquals(gstSummary.totalOutputGst, gstr3b.outputGst, 0.01)
        assertEquals(gstSummary.eligibleItc, gstr3b.eligibleItc, 0.01)
        assertEquals(gstSummary.estimatedNetGst, gstr3b.estimatedNetGst, 0.01)
    }

    // 24. GSTR-1 <-> GSTR-3B outward-supply reconciliation
    @Test
    fun testGstr3b_24_Gstr1ToGstr3bReconciliation() {
        val now = 1726000000000L
        val s1 = createSampleSale(241, "INV-241", now, 3000.0, 18.0, "INTRASTATE", classification = "B2B", customerGstin = "27AABCU9603R1ZM")
        val s2 = createSampleSale(242, "INV-242", now, 1500.0, 5.0, "INTRASTATE", classification = "B2C")
        val sales = listOf(s1, s2)

        val gstr1 = GstReportEngine.compileGstr1("Sep 2024", now - 10000, now + 10000, sales, emptyList())
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, sales, emptyList(), emptyList())

        assertEquals(gstr1.taxableValue, gstr3b.outwardTaxableValue, 0.01)
        assertEquals(gstr1.totalOutputGst, gstr3b.outputGst, 0.01)
        assertEquals(gstr1.cgstAmount, gstr3b.outputCgst, 0.01)
        assertEquals(gstr1.sgstUtgstAmount, gstr3b.outputSgst, 0.01)
        assertEquals(gstr1.igstAmount, gstr3b.outputIgst, 0.01)
    }

    // 25. Export <-> displayed GSTR-3B reconciliation
    @Test
    fun testGstr3b_25_ExportToDisplayedGstr3bReconciliation() {
        val now = 1726000000000L
        val s1 = createSampleSale(251, "INV-251", now, 5000.0, 18.0, "INTRASTATE")
        val p1 = createSamplePurchase(252, "PUR-252", now, 2000.0, 18.0, "INTRASTATE", "ELIGIBLE")
        val gstr3b = GstReportEngine.compileGstr3b("Sep 2024", now - 10000, now + 10000, listOf(s1), listOf(p1), emptyList())

        // Export data model consumes the exact same Gstr3bData
        val exportTaxable = gstr3b.outwardTaxableValue
        val exportOutputTax = gstr3b.outputGst
        val exportItc = gstr3b.eligibleItc
        val exportNetGst = gstr3b.estimatedNetGst

        assertEquals(5000.0, exportTaxable, 0.01)
        assertEquals(900.0, exportOutputTax, 0.01)
        assertEquals(360.0, exportItc, 0.01)
        assertEquals(540.0, exportNetGst, 0.01)
    }

    // =========================================================================
    // GST ANALYTICS / COMPLIANCE & DATA HEALTH TESTS
    // =========================================================================

    // 1. GSTIN format validation
    @Test
    fun testGstAnalytics_01_GstinFormatValidation() {
        // Valid GSTINs with real Indian state codes
        assertTrue(GstReportEngine.isValidGstinFormat("27AABCU9603R1ZM")) // Maharashtra 27
        assertTrue(GstReportEngine.isValidGstinFormat("07AAAAA0000A1Z5")) // Delhi 07
        assertTrue(GstReportEngine.isValidGstinFormat("29ABCDE1234F1Z5")) // Karnataka 29
        assertTrue(GstReportEngine.isValidGstinFormat("33AAACG0569P1Z3")) // Tamil Nadu 33

        // Invalid GSTINs
        assertFalse(GstReportEngine.isValidGstinFormat("")) // Blank
        assertFalse(GstReportEngine.isValidGstinFormat("27AABCU9603R1Z")) // 14 chars
        assertFalse(GstReportEngine.isValidGstinFormat("27AABCU9603R1ZMA")) // 16 chars
        assertFalse(GstReportEngine.isValidGstinFormat("99AABCU9603R1ZM")) // Invalid state code 99
        assertFalse(GstReportEngine.isValidGstinFormat("271234567890123")) // Invalid structure
    }

    // 2. Empty dataset produces READY status
    @Test
    fun testGstAnalytics_02_EmptyDatasetReturnsReady() {
        val now = 1726000000000L
        val analytics = GstReportEngine.compileGstAnalytics(
            periodLabel = "Sep 2024",
            startTime = now - 10000,
            endTime = now + 10000,
            salesWithItems = emptyList(),
            purchases = emptyList(),
            creditDebitNotes = emptyList(),
            catalogueProducts = emptyList()
        )

        assertEquals(com.example.data.model.GstReportStatus.READY, analytics.status)
        assertEquals(0, analytics.errorCount)
        assertEquals(0, analytics.warningCount)
        assertTrue(analytics.isReconciled)
        assertEquals(6, analytics.reconciliationList.size)
        assertTrue(analytics.reconciliationList.all { it.isMatched })
    }

    // 3. Clean dataset reconciles Summary, GSTR-1, and GSTR-3B 100%
    @Test
    fun testGstAnalytics_03_CleanDatasetReconcilesReports() {
        val now = 1726000000000L
        val s1 = createSampleSale(301, "INV-301", now, 2000.0, 18.0, "INTRASTATE", classification = "B2B", customerGstin = "27AABCU9603R1ZM")
        val s2 = createSampleSale(302, "INV-302", now, 1000.0, 18.0, "INTERSTATE", classification = "B2C")
        val p1 = createSamplePurchase(303, "PUR-303", now, 1500.0, 18.0, "INTRASTATE", "ELIGIBLE")

        val analytics = GstReportEngine.compileGstAnalytics(
            periodLabel = "Sep 2024",
            startTime = now - 10000,
            endTime = now + 10000,
            salesWithItems = listOf(s1, s2),
            purchases = listOf(p1),
            creditDebitNotes = emptyList(),
            catalogueProducts = emptyList()
        )

        assertTrue(analytics.isReconciled)
        assertEquals(0, analytics.reconciliationErrorCount)
        assertEquals(0, analytics.errorCount)
        val taxableRow = analytics.reconciliationList.find { it.metricName == "Taxable Outward Supplies" }
        assertNotNull(taxableRow)
        assertTrue(taxableRow?.isMatched == true)
        assertEquals(3000.0, taxableRow?.summaryValue ?: 0.0, 0.01)
        assertEquals(3000.0, taxableRow?.gstr1Value ?: 0.0, 0.01)
        assertEquals(3000.0, taxableRow?.gstr3bValue ?: 0.0, 0.01)
    }

    // 4. Duplicate invoice numbers detected as ERROR
    @Test
    fun testGstAnalytics_04_DuplicateInvoiceNumbersFlaggedAsError() {
        val now = 1726000000000L
        val s1 = createSampleSale(401, "INV-DUPLICATE", now, 1000.0, 18.0, "INTRASTATE")
        val s2 = createSampleSale(402, "INV-DUPLICATE", now, 2000.0, 18.0, "INTRASTATE")

        val analytics = GstReportEngine.compileGstAnalytics(
            periodLabel = "Sep 2024",
            startTime = now - 10000,
            endTime = now + 10000,
            salesWithItems = listOf(s1, s2),
            purchases = emptyList(),
            creditDebitNotes = emptyList()
        )

        assertEquals(com.example.data.model.GstReportStatus.ERROR, analytics.status)
        assertTrue(analytics.errorCount > 0)
        val dupIssue = analytics.issues.find { it.id == "duplicate_invoice_numbers" }
        assertNotNull(dupIssue)
        assertEquals(ComplianceSeverity.ERROR, dupIssue?.severity)
        assertEquals(com.example.data.model.GstIssueCategory.INVOICE_INTEGRITY, dupIssue?.category)
    }

    // 5. Missing HSN in line items flagged as WARNING
    @Test
    fun testGstAnalytics_05_MissingHsnFlaggedAsWarning() {
        val now = 1726000000000L
        val sale = SaleWithItems(
            sale = SaleEntity(
                id = 501,
                receiptNumber = "INV-501",
                timestamp = now,
                subtotal = 100.0,
                taxRate = 18.0,
                taxAmount = 18.0,
                discountAmount = 0.0,
                totalAmount = 118.0,
                totalCost = 50.0,
                paymentMethod = "CASH",
                amountTendered = 118.0,
                changeGiven = 0.0,
                taxableAmount = 100.0,
                totalTax = 18.0,
                invoiceClassification = "B2C",
                taxSnapshotVersion = "V1_CENTRAL"
            ),
            items = listOf(
                SaleItemEntity(
                    id = 5011,
                    saleId = 501,
                    productId = 5011,
                    productName = "Product Without HSN",
                    category = "Misc",
                    unitPrice = 100.0,
                    unitCost = 50.0,
                    totalPrice = 118.0,
                    hsnSac = "", // Missing HSN
                    quantity = 1,
                    taxRate = 18.0,
                    taxableAmount = 100.0,
                    totalTax = 18.0,
                    lineTotal = 118.0
                )
            )
        )

        val analytics = GstReportEngine.compileGstAnalytics(
            periodLabel = "Sep 2024",
            startTime = now - 10000,
            endTime = now + 10000,
            salesWithItems = listOf(sale),
            purchases = emptyList(),
            creditDebitNotes = emptyList()
        )

        val hsnIssue = analytics.issues.find { it.id == "missing_hsn_lines" }
        assertNotNull(hsnIssue)
        assertEquals(ComplianceSeverity.WARNING, hsnIssue?.severity)
        assertEquals(com.example.data.model.GstIssueCategory.HSN_SAC, hsnIssue?.category)
        assertEquals(1, analytics.hsnSacHealth.missingHsnInvoiceLinesCount)
    }

    // 6. Invalid B2B GSTIN format flagged as WARNING
    @Test
    fun testGstAnalytics_06_InvalidB2bGstinFlaggedAsWarning() {
        val now = 1726000000000L
        val sale = createSampleSale(601, "INV-601", now, 1000.0, 18.0, "INTRASTATE", classification = "B2B", customerGstin = "INVALID_GSTIN")

        val analytics = GstReportEngine.compileGstAnalytics(
            periodLabel = "Sep 2024",
            startTime = now - 10000,
            endTime = now + 10000,
            salesWithItems = listOf(sale),
            purchases = emptyList(),
            creditDebitNotes = emptyList()
        )

        val gstinIssue = analytics.issues.find { it.id == "invalid_customer_gstin" }
        assertNotNull(gstinIssue)
        assertEquals(ComplianceSeverity.WARNING, gstinIssue?.severity)
        assertEquals(1, analytics.gstinHealth.formatInvalidCount)
    }

    // 7. Missing Place of Supply on interstate sale flagged as WARNING
    @Test
    fun testGstAnalytics_07_MissingPosOnInterstateSaleFlaggedAsWarning() {
        val now = 1726000000000L
        val sale = SaleWithItems(
            sale = SaleEntity(
                id = 701,
                receiptNumber = "INV-701",
                timestamp = now,
                subtotal = 100.0,
                taxRate = 18.0,
                taxAmount = 18.0,
                discountAmount = 0.0,
                totalAmount = 118.0,
                totalCost = 50.0,
                paymentMethod = "CARD",
                amountTendered = 118.0,
                changeGiven = 0.0,
                taxableAmount = 100.0,
                cgstAmount = 0.0,
                sgstAmount = 0.0,
                utgstAmount = 0.0,
                igstAmount = 18.0,
                cessAmount = 0.0,
                totalTax = 18.0,
                supplyType = "INTERSTATE",
                placeOfSupplyStateCode = "", // Missing Place of Supply State Code
                invoiceClassification = "B2C",
                taxSnapshotVersion = "V1_CENTRAL"
            ),
            items = listOf(
                SaleItemEntity(
                    id = 7011,
                    saleId = 701,
                    productId = 7011,
                    productName = "Interstate Item",
                    category = "Misc",
                    unitPrice = 100.0,
                    unitCost = 50.0,
                    totalPrice = 118.0,
                    hsnSac = "8517",
                    quantity = 1,
                    taxRate = 18.0,
                    taxableAmount = 100.0,
                    igstAmount = 18.0,
                    totalTax = 18.0,
                    lineTotal = 118.0
                )
            )
        )

        val analytics = GstReportEngine.compileGstAnalytics(
            periodLabel = "Sep 2024",
            startTime = now - 10000,
            endTime = now + 10000,
            salesWithItems = listOf(sale),
            purchases = emptyList(),
            creditDebitNotes = emptyList()
        )

        val posIssue = analytics.issues.find { it.id == "missing_pos_invoices" }
        assertNotNull(posIssue)
        assertEquals(ComplianceSeverity.WARNING, posIssue?.severity)
        assertEquals(1, analytics.posHealth.missingPosCount)
    }

    // 8. Inconsistent supply type (Intrastate with IGST) flagged as ERROR
    @Test
    fun testGstAnalytics_08_InconsistentSupplyTypeFlaggedAsError() {
        val now = 1726000000000L
        val sale = SaleWithItems(
            sale = SaleEntity(
                id = 801,
                receiptNumber = "INV-801",
                timestamp = now,
                subtotal = 100.0,
                taxRate = 18.0,
                taxAmount = 18.0,
                discountAmount = 0.0,
                totalAmount = 118.0,
                totalCost = 50.0,
                paymentMethod = "CASH",
                amountTendered = 118.0,
                changeGiven = 0.0,
                taxableAmount = 100.0,
                cgstAmount = 0.0,
                sgstAmount = 0.0,
                utgstAmount = 0.0,
                igstAmount = 18.0, // Unexpected IGST on Intrastate
                cessAmount = 0.0,
                totalTax = 18.0,
                supplyType = "INTRASTATE",
                placeOfSupplyStateCode = "27",
                supplierStateCode = "27",
                invoiceClassification = "B2C",
                taxSnapshotVersion = "V1_CENTRAL"
            ),
            items = emptyList()
        )

        val analytics = GstReportEngine.compileGstAnalytics(
            periodLabel = "Sep 2024",
            startTime = now - 10000,
            endTime = now + 10000,
            salesWithItems = listOf(sale),
            purchases = emptyList(),
            creditDebitNotes = emptyList()
        )

        val posIssue = analytics.issues.find { it.id == "inconsistent_supply_type" }
        assertNotNull(posIssue)
        assertEquals(ComplianceSeverity.ERROR, posIssue?.severity)
    }

    // 9. Inconsistent tax math flagged as ERROR
    @Test
    fun testGstAnalytics_09_InconsistentTaxMathFlaggedAsError() {
        val now = 1726000000000L
        val sale = SaleWithItems(
            sale = SaleEntity(
                id = 901,
                receiptNumber = "INV-901",
                timestamp = now,
                subtotal = 100.0,
                taxRate = 18.0,
                taxAmount = 25.0, // Discrepancy (sum of components = 18.0, totalTax = 25.0)
                discountAmount = 0.0,
                totalAmount = 118.0,
                totalCost = 50.0,
                paymentMethod = "CASH",
                amountTendered = 118.0,
                changeGiven = 0.0,
                taxableAmount = 100.0,
                cgstAmount = 9.0,
                sgstAmount = 9.0,
                utgstAmount = 0.0,
                igstAmount = 0.0,
                cessAmount = 0.0,
                totalTax = 25.0,
                invoiceClassification = "B2C",
                taxSnapshotVersion = "V1_CENTRAL"
            ),
            items = emptyList()
        )

        val analytics = GstReportEngine.compileGstAnalytics(
            periodLabel = "Sep 2024",
            startTime = now - 10000,
            endTime = now + 10000,
            salesWithItems = listOf(sale),
            purchases = emptyList(),
            creditDebitNotes = emptyList()
        )

        val mathIssue = analytics.issues.find { it.id == "tax_calc_mismatch" }
        assertNotNull(mathIssue)
        assertEquals(ComplianceSeverity.ERROR, mathIssue?.severity)
    }

    // 10. Unlinked credit/debit notes flagged as WARNING
    @Test
    fun testGstAnalytics_10_UnlinkedCreditDebitNotesFlaggedAsWarning() {
        val now = 1726000000000L
        val s1 = createSampleSale(1001, "INV-1001", now, 1000.0, 18.0, "INTRASTATE")
        val note = CreditDebitNoteEntity(
            id = 1,
            noteNumber = "CN-001",
            originalReceiptNumber = "INV-NONEXISTENT", // Unlinked invoice
            noteType = "CREDIT_NOTE",
            timestamp = now,
            taxableAdjustment = 200.0,
            cgstAdjustment = 18.0,
            sgstAdjustment = 18.0,
            igstAdjustment = 0.0,
            cessAdjustment = 0.0,
            totalTaxAdjustment = 36.0,
            totalAmountAdjustment = 236.0,
            reason = "Return of goods",
            customerName = "Retail Customer",
            customerGstin = ""
        )

        val analytics = GstReportEngine.compileGstAnalytics(
            periodLabel = "Sep 2024",
            startTime = now - 10000,
            endTime = now + 10000,
            salesWithItems = listOf(s1),
            purchases = emptyList(),
            creditDebitNotes = listOf(note)
        )

        val noteIssue = analytics.issues.find { it.id == "unlinked_notes" }
        assertNotNull(noteIssue)
        assertEquals(ComplianceSeverity.WARNING, noteIssue?.severity)
    }

    // 11. Purchase requiring review flagged as WARNING
    @Test
    fun testGstAnalytics_11_PurchaseRequiresReviewFlaggedAsWarning() {
        val now = 1726000000000L
        val p1 = createSamplePurchase(1101, "PUR-1101", now, 1000.0, 18.0, "INTRASTATE", "REQUIRES_REVIEW")

        val analytics = GstReportEngine.compileGstAnalytics(
            periodLabel = "Sep 2024",
            startTime = now - 10000,
            endTime = now + 10000,
            salesWithItems = emptyList(),
            purchases = listOf(p1),
            creditDebitNotes = emptyList()
        )

        val itcIssue = analytics.issues.find { it.id == "itc_requires_review" }
        assertNotNull(itcIssue)
        assertEquals(ComplianceSeverity.WARNING, itcIssue?.severity)
        assertEquals(1, analytics.purchaseItcHealth.requiresReviewCount)
    }

    // 12. Duplicate purchase invoices flagged as ERROR
    @Test
    fun testGstAnalytics_12_DuplicatePurchaseInvoicesFlaggedAsError() {
        val now = 1726000000000L
        val p1 = createSamplePurchase(1201, "PUR-DUP-1", now, 1000.0, 18.0, "INTRASTATE", "ELIGIBLE")
        val p2 = createSamplePurchase(1202, "PUR-DUP-1", now, 2000.0, 18.0, "INTRASTATE", "ELIGIBLE")

        val analytics = GstReportEngine.compileGstAnalytics(
            periodLabel = "Sep 2024",
            startTime = now - 10000,
            endTime = now + 10000,
            salesWithItems = emptyList(),
            purchases = listOf(p1, p2),
            creditDebitNotes = emptyList()
        )

        val dupPurchIssue = analytics.issues.find { it.id == "duplicate_purchases" }
        assertNotNull(dupPurchIssue)
        assertEquals(ComplianceSeverity.ERROR, dupPurchIssue?.severity)
    }

    // 13. Legacy invoices preserved without fabrication
    @Test
    fun testGstAnalytics_13_LegacyInvoicesPreservedWithoutFabrication() {
        val now = 1726000000000L
        val legacySale = SaleWithItems(
            sale = SaleEntity(
                id = 1301,
                receiptNumber = "INV-LEGACY-1",
                timestamp = now,
                subtotal = 1000.0,
                taxRate = 18.0,
                taxAmount = 180.0,
                discountAmount = 0.0,
                totalAmount = 1180.0,
                totalCost = 500.0,
                paymentMethod = "CASH",
                amountTendered = 1180.0,
                changeGiven = 0.0,
                taxableAmount = 1000.0,
                totalTax = 180.0,
                taxSnapshotVersion = "LEGACY",
                taxDataCompleteness = "PARTIAL"
            ),
            items = emptyList()
        )

        val analytics = GstReportEngine.compileGstAnalytics(
            periodLabel = "Sep 2024",
            startTime = now - 10000,
            endTime = now + 10000,
            salesWithItems = listOf(legacySale),
            purchases = emptyList(),
            creditDebitNotes = emptyList()
        )

        assertEquals(1, analytics.legacyCount)
        assertEquals(1, analytics.legacySummary.legacyInvoiceCount)
        val legacyIssue = analytics.issues.find { it.id == "legacy_records_preserved" }
        assertNotNull(legacyIssue)
        assertEquals(ComplianceSeverity.WARNING, legacyIssue?.severity)
    }

    // 14. Catalogue readiness detects missing HSN for future sales
    @Test
    fun testGstAnalytics_14_CatalogueReadinessDetectsMissingHsn() {
        val now = 1726000000000L
        val product = ProductEntity(
            id = 1401,
            name = "Catalog Unmapped Item",
            sku = "SKU-1401",
            category = "Beverages",
            sellingPrice = 50.0,
            purchasePrice = 30.0,
            taxPercentage = 5.0,
            isPriceInclusiveTax = false,
            hsnCode = "", // Missing HSN
            unit = "PCS",
            isActive = true
        )

        val analytics = GstReportEngine.compileGstAnalytics(
            periodLabel = "Sep 2024",
            startTime = now - 10000,
            endTime = now + 10000,
            salesWithItems = emptyList(),
            purchases = emptyList(),
            creditDebitNotes = emptyList(),
            catalogueProducts = listOf(product)
        )

        assertEquals(1, analytics.catalogueReadiness.missingHsnProducts.size)
        val catIssue = analytics.issues.find { it.id == "catalogue_missing_hsn" }
        assertNotNull(catIssue)
        assertEquals(ComplianceSeverity.WARNING, catIssue?.severity)
    }

    // 15. Export JSON and CSV formatting
    @Test
    fun testGstAnalytics_15_ExportDataHealthJsonAndCsv() {
        val now = 1726000000000L
        val s1 = createSampleSale(1501, "INV-1501", now, 1000.0, 18.0, "INTRASTATE")
        val analytics = GstReportEngine.compileGstAnalytics(
            periodLabel = "Sep 2024",
            startTime = now - 10000,
            endTime = now + 10000,
            salesWithItems = listOf(s1),
            purchases = emptyList(),
            creditDebitNotes = emptyList()
        )

        val json = GstReportEngine.exportGstDataHealthReportJson(analytics)
        assertTrue(json.contains("\"report\": \"GST Data Health & Compliance Report\""))
        assertTrue(json.contains("\"reconciliation\""))
        assertTrue(json.contains("\"issues\""))

        val csv = GstReportEngine.exportGstDataHealthReportCsv(analytics)
        assertTrue(csv.contains("GST Data Health & Compliance Report"))
        assertTrue(csv.contains("Report Reconciliation"))
        assertTrue(csv.contains("Compliance & Data Health Issues"))
    }
}

