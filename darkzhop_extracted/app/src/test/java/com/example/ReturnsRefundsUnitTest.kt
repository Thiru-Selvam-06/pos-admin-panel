package com.example

import com.example.data.model.InvoiceReturnState
import com.example.data.model.RefundRecordEntity
import com.example.data.model.RefundSettlementStatus
import com.example.data.model.ReturnItemCondition
import com.example.data.model.ReturnReasonOption
import com.example.data.model.SaleEntity
import com.example.data.model.SaleItemEntity
import com.example.data.model.SaleWithItems
import com.example.data.model.SalesReturnEntity
import com.example.data.model.SalesReturnItemEntity
import com.example.data.model.SalesReturnWithItems
import com.example.data.model.StockDisposition
import com.example.data.repository.ReturnsRefundsEngine
import com.example.ui.screens.reports.sales.SalesReportCalculationEngine
import com.example.ui.screens.reports.sales.SalesReportDateRange
import com.example.ui.theme.PosLanguage
import com.example.ui.theme.PosLocalizationRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM deterministic unit tests for the Returns & Refunds accounting engine,
 * quantity validation, discount/tax allocation, KPI reconciliation, and 6-language localization.
 */
class ReturnsRefundsUnitTest {

    private fun testSale(
        id: Long,
        receiptNumber: String,
        subtotal: Double,
        taxRate: Double = 0.0,
        taxAmount: Double = 0.0,
        discountAmount: Double = 0.0,
        totalAmount: Double,
        totalCost: Double = 0.0,
        paymentMethod: String = "CASH",
        amountTendered: Double = totalAmount,
        changeGiven: Double = 0.0,
        status: String = "COMPLETED",
        taxableAmount: Double = 0.0,
        totalTax: Double = taxAmount
    ): SaleEntity = SaleEntity(
        id = id,
        receiptNumber = receiptNumber,
        timestamp = System.currentTimeMillis(),
        subtotal = subtotal,
        taxRate = taxRate,
        taxAmount = taxAmount,
        discountAmount = discountAmount,
        totalAmount = totalAmount,
        totalCost = totalCost,
        paymentMethod = paymentMethod,
        amountTendered = amountTendered,
        changeGiven = changeGiven,
        status = status,
        taxableAmount = taxableAmount,
        totalTax = totalTax
    )

    private fun testSaleItem(
        id: Long,
        saleId: Long,
        productId: Long,
        productName: String,
        category: String = "General",
        quantity: Int,
        unitPrice: Double,
        unitCost: Double = 0.0,
        totalPrice: Double,
        itemDiscount: Double = 0.0,
        taxRate: Double = 0.0,
        pricingMode: String = "INCLUSIVE",
        taxableAmount: Double = 0.0,
        totalTax: Double = 0.0,
        lineTotal: Double = totalPrice
    ): SaleItemEntity = SaleItemEntity(
        id = id,
        saleId = saleId,
        productId = productId,
        productName = productName,
        category = category,
        quantity = quantity,
        unitPrice = unitPrice,
        unitCost = unitCost,
        totalPrice = totalPrice,
        itemDiscount = itemDiscount,
        taxRate = taxRate,
        pricingMode = pricingMode,
        taxableAmount = taxableAmount,
        totalTax = totalTax,
        lineTotal = lineTotal
    )

    private fun buildBill266(): SaleWithItems {
        val sale = testSale(
            id = 266L,
            receiptNumber = "266",
            subtotal = 225.0,
            totalAmount = 225.0,
            totalCost = 120.0,
            paymentMethod = "CASH",
            status = "COMPLETED"
        )
        val item = testSaleItem(
            id = 1001L,
            saleId = 266L,
            productId = 50L,
            productName = "Flower Pot",
            category = "Festive",
            quantity = 3,
            unitPrice = 75.0,
            unitCost = 40.0,
            totalPrice = 225.0,
            lineTotal = 225.0
        )
        return SaleWithItems(sale, listOf(item))
    }

    @Test
    fun `deterministic Bill 266 returning 1 of 3 items yields exact 75 return and 150 net sales`() {
        val bill = buildBill266()
        val computed = ReturnsRefundsEngine.calculateReturn(
            saleWithItems = bill,
            priorReturns = emptyList(),
            requests = listOf(
                ReturnsRefundsEngine.ReturnLineRequest(
                    saleItem = bill.items.first(),
                    returnQuantity = 1.0,
                    unit = "pcs",
                    reason = ReturnReasonOption.MANUFACTURING_DEFECT,
                    condition = ReturnItemCondition.DEFECTIVE,
                    stockDisposition = StockDisposition.NOT_RESTOCKED
                )
            )
        )

        assertEquals(75.0, computed.subtotalReturned, 0.001)
        assertEquals(0.0, computed.itemDiscountAdjustment, 0.001)
        assertEquals(0.0, computed.billDiscountAdjustment, 0.001)
        assertEquals(75.0, computed.totalReturnValue, 0.001)
        assertEquals(1.0, computed.totalReturnedUnits, 0.001)
        assertEquals(1.0, computed.defectiveUnits, 0.001)

        // Original invoice object remains completely untouched
        assertEquals(225.0, bill.sale.totalAmount, 0.001)
        assertEquals(3, bill.items.first().quantity)

        val retHeader = SalesReturnEntity(
            id = 1L,
            returnNumber = ReturnsRefundsEngine.formatReturnReference("266", 1),
            operationKey = "op_266_1",
            saleId = 266L,
            originalReceiptNumber = "266",
            totalReturnValue = computed.totalReturnValue,
            totalReturnedUnits = computed.totalReturnedUnits,
            defectiveUnits = computed.defectiveUnits
        )
        val refund = RefundRecordEntity(
            id = 1L,
            refundNumber = ReturnsRefundsEngine.formatRefundReference("266", 1),
            operationKey = "op_266_1_ref",
            saleId = 266L,
            originalReceiptNumber = "266",
            returnId = 1L,
            returnNumber = retHeader.returnNumber,
            approvedAmount = 75.0,
            paidAmount = 75.0,
            method = "CASH",
            status = RefundSettlementStatus.PAID.code
        )
        assertEquals("RET-266-01", retHeader.returnNumber)
        assertEquals("REF-266-01", refund.refundNumber)

        val invoiceSummary = ReturnsRefundsEngine.buildInvoiceReturnSummary(
            saleWithItems = bill,
            allReturnsForSale = listOf(SalesReturnWithItems(retHeader, emptyList())),
            allRefundsForSale = listOf(refund)
        )
        assertEquals(225.0, invoiceSummary.originalTotal, 0.001)
        assertEquals(75.0, invoiceSummary.returnedValue, 0.001)
        assertEquals(150.0, invoiceSummary.netSalesEffect, 0.001)
        assertEquals(InvoiceReturnState.PARTIALLY_RETURNED, invoiceSummary.returnState)
        assertEquals(75.0, invoiceSummary.paidRefundTotal, 0.001)
        assertEquals(0.0, invoiceSummary.pendingRefundTotal, 0.001)

        // SalesReportCalculationEngine must NOT double-subtract linked refund!
        val salesMetrics = SalesReportCalculationEngine.computeSummaryMetrics(
            sales = listOf(bill),
            payments = emptyList(),
            dateRange = SalesReportDateRange.TODAY,
            salesReturns = listOf(SalesReturnWithItems(retHeader, emptyList())),
            refundRecords = listOf(refund)
        )
        assertEquals(150.0, salesMetrics.totalSales, 0.001)
        assertEquals(150.0, salesMetrics.collectedAmount, 0.001)
    }

    @Test
    fun `item discount and proportional bill discount allocate accurately across multiple returns`() {
        // 3 x ₹75 = ₹225 with ₹15 bill-level discount -> net paid ₹210 (₹70/item)
        val sale = testSale(
            id = 300L,
            receiptNumber = "300",
            subtotal = 225.0,
            discountAmount = 15.0,
            totalAmount = 210.0,
            paymentMethod = "CASH",
            status = "COMPLETED"
        )
        val item = testSaleItem(
            id = 2001L,
            saleId = 300L,
            productId = 10L,
            productName = "Notebook",
            category = "Stationery",
            quantity = 3,
            unitPrice = 75.0,
            unitCost = 40.0,
            totalPrice = 225.0
        )
        val bill = SaleWithItems(sale, listOf(item))

        // First partial return of 1 unit -> ₹75 - ₹5 bill disc = ₹70
        val first = ReturnsRefundsEngine.calculateReturn(
            bill,
            emptyList(),
            listOf(
                ReturnsRefundsEngine.ReturnLineRequest(
                    item, 1.0, "pcs", ReturnReasonOption.CUSTOMER_RETURN,
                    ReturnItemCondition.RESALEABLE, StockDisposition.RESTOCKED
                )
            )
        )
        assertEquals(5.0, first.billDiscountAdjustment, 0.001)
        assertEquals(70.0, first.totalReturnValue, 0.001)

        // Second partial return of remaining 2 units -> ₹150 - ₹10 bill disc = ₹140; total == ₹210!
        val prior = listOf(
            SalesReturnWithItems(
                SalesReturnEntity(
                    id = 11L, returnNumber = "RET-300-01", operationKey = "k1",
                    saleId = 300L, originalReceiptNumber = "300",
                    totalReturnValue = 70.0, totalReturnedUnits = 1.0
                ),
                listOf(
                    SalesReturnItemEntity(
                        id = 1L, returnId = 11L, saleId = 300L, saleItemId = 2001L,
                        productId = 10L, productName = "Notebook", returnedQuantity = 1.0,
                        lineReturnValue = 70.0
                    )
                )
            )
        )
        val second = ReturnsRefundsEngine.calculateReturn(
            bill,
            prior,
            listOf(
                ReturnsRefundsEngine.ReturnLineRequest(
                    item, 2.0, "pcs", ReturnReasonOption.CUSTOMER_RETURN,
                    ReturnItemCondition.RESALEABLE, StockDisposition.RESTOCKED
                )
            )
        )
        assertEquals(10.0, second.billDiscountAdjustment, 0.001)
        assertEquals(140.0, second.totalReturnValue, 0.001)
        assertEquals(210.0, first.totalReturnValue + second.totalReturnValue, 0.001)
    }

    @Test
    fun `item-level discount and GST inclusive vs exclusive tax adjustments compute deterministically`() {
        // Exclusive 18% GST: 2 x ₹100 - ₹20 item discount = ₹180 taxable + ₹32.40 tax = ₹212.40
        val exclusiveSale = testSale(
            id = 401L,
            receiptNumber = "401",
            subtotal = 200.0,
            taxRate = 18.0,
            taxAmount = 32.40,
            discountAmount = 20.0,
            totalAmount = 212.40,
            taxableAmount = 180.0,
            totalTax = 32.40,
            status = "COMPLETED"
        )
        val exclusiveItem = testSaleItem(
            id = 3001L,
            saleId = 401L,
            productId = 20L,
            productName = "LED Bulb",
            category = "Electrical",
            quantity = 2,
            unitPrice = 100.0,
            unitCost = 60.0,
            itemDiscount = 20.0,
            taxRate = 18.0,
            pricingMode = "EXCLUSIVE",
            taxableAmount = 180.0,
            totalTax = 32.40,
            totalPrice = 212.40,
            lineTotal = 212.40
        )
        val exclResult = ReturnsRefundsEngine.calculateReturn(
            SaleWithItems(exclusiveSale, listOf(exclusiveItem)),
            emptyList(),
            listOf(
                ReturnsRefundsEngine.ReturnLineRequest(
                    exclusiveItem, 1.0, "pcs", ReturnReasonOption.DAMAGED_PRODUCT,
                    ReturnItemCondition.DEFECTIVE, StockDisposition.NOT_RESTOCKED
                )
            )
        )
        assertEquals(10.0, exclResult.itemDiscountAdjustment, 0.001)
        assertEquals(90.0, exclResult.taxableAdjustment, 0.001)
        assertEquals(16.20, exclResult.taxAdjustment, 0.001)
        assertEquals(106.20, exclResult.totalReturnValue, 0.001)

        // Inclusive 18% GST: 1 x ₹118 (₹100 taxable + ₹18 tax)
        val inclusiveSale = testSale(
            id = 402L,
            receiptNumber = "402",
            subtotal = 118.0,
            taxRate = 18.0,
            taxAmount = 18.0,
            totalAmount = 118.0,
            taxableAmount = 100.0,
            totalTax = 18.0,
            status = "COMPLETED"
        )
        val inclusiveItem = testSaleItem(
            id = 3002L,
            saleId = 402L,
            productId = 21L,
            productName = "Charger",
            category = "Accessories",
            quantity = 1,
            unitPrice = 118.0,
            unitCost = 70.0,
            taxRate = 18.0,
            pricingMode = "INCLUSIVE",
            taxableAmount = 100.0,
            totalTax = 18.0,
            totalPrice = 118.0,
            lineTotal = 118.0
        )
        val inclResult = ReturnsRefundsEngine.calculateReturn(
            SaleWithItems(inclusiveSale, listOf(inclusiveItem)),
            emptyList(),
            listOf(
                ReturnsRefundsEngine.ReturnLineRequest(
                    inclusiveItem, 1.0, "pcs", ReturnReasonOption.MANUFACTURING_DEFECT,
                    ReturnItemCondition.DEFECTIVE, StockDisposition.NOT_RESTOCKED
                )
            )
        )
        assertEquals(100.0, inclResult.taxableAdjustment, 0.001)
        assertEquals(18.0, inclResult.taxAdjustment, 0.001)
        assertEquals(118.0, inclResult.totalReturnValue, 0.001)
    }

    @Test
    fun `quantity validation enforces whole units, fractional weights, non-negative and remaining cap`() {
        assertTrue(ReturnsRefundsEngine.validateReturnQuantity("-1", "pcs", 3.0) is ReturnsRefundsEngine.QuantityCheckResult.Invalid)
        assertTrue(ReturnsRefundsEngine.validateReturnQuantity("1.5", "pcs", 3.0) is ReturnsRefundsEngine.QuantityCheckResult.Invalid)
        assertTrue(ReturnsRefundsEngine.validateReturnQuantity("4", "pcs", 3.0) is ReturnsRefundsEngine.QuantityCheckResult.Invalid)

        val validWhole = ReturnsRefundsEngine.validateReturnQuantity("2", "pcs", 3.0)
        assertTrue(validWhole is ReturnsRefundsEngine.QuantityCheckResult.Valid)
        assertEquals(2.0, (validWhole as ReturnsRefundsEngine.QuantityCheckResult.Valid).quantity, 0.001)

        val validKg = ReturnsRefundsEngine.validateReturnQuantity("0.75", "kg", 2.0)
        assertTrue(validKg is ReturnsRefundsEngine.QuantityCheckResult.Valid)
        assertEquals(0.75, (validKg as ReturnsRefundsEngine.QuantityCheckResult.Valid).quantity, 0.001)
    }

    @Test
    fun `KPIs distinguish return transactions vs bills affected and paid vs pending vs reversals`() {
        // 2 separate returns against the same Bill #266 -> returnTransactions=2, billsAffected=1
        val r1 = SalesReturnWithItems(
            SalesReturnEntity(id = 1L, returnNumber = "RET-266-01", operationKey = "k1", saleId = 266L, originalReceiptNumber = "266", totalReturnValue = 75.0, totalReturnedUnits = 1.0, defectiveUnits = 1.0),
            listOf(SalesReturnItemEntity(id = 1L, returnId = 1L, saleId = 266L, saleItemId = 1L, productId = 1L, productName = "Flower Pot", returnedQuantity = 1.0, itemCondition = ReturnItemCondition.DEFECTIVE.code, stockDisposition = StockDisposition.NOT_RESTOCKED.code))
        )
        val r2 = SalesReturnWithItems(
            SalesReturnEntity(id = 2L, returnNumber = "RET-266-02", operationKey = "k2", saleId = 266L, originalReceiptNumber = "266", totalReturnValue = 75.0, totalReturnedUnits = 1.0, defectiveUnits = 0.0),
            listOf(SalesReturnItemEntity(id = 2L, returnId = 2L, saleId = 266L, saleItemId = 1L, productId = 1L, productName = "Flower Pot", returnedQuantity = 1.0, itemCondition = ReturnItemCondition.RESALEABLE.code, stockDisposition = StockDisposition.RESTOCKED.code))
        )

        val retKpis = ReturnsRefundsEngine.computeReturnsMetrics(listOf(r1, r2))
        assertEquals(150.0, retKpis.totalReturnValue, 0.001)
        assertEquals(2, retKpis.returnTransactions)
        assertEquals(1, retKpis.billsAffected)
        assertEquals(2.0, retKpis.unitsReturned, 0.001)
        assertEquals(1.0, retKpis.defectiveUnits, 0.001)
        assertEquals(1.0, retKpis.restockedUnits, 0.001)

        val refunds = listOf(
            RefundRecordEntity(id = 1L, refundNumber = "REF-266-01", operationKey = "rf1", saleId = 266L, originalReceiptNumber = "266", returnId = 1L, approvedAmount = 75.0, paidAmount = 75.0, method = "CASH", status = RefundSettlementStatus.PAID.code),
            RefundRecordEntity(id = 2L, refundNumber = "REF-266-02", operationKey = "rf2", saleId = 266L, originalReceiptNumber = "266", returnId = 2L, approvedAmount = 75.0, paidAmount = 0.0, method = "UPI", status = RefundSettlementStatus.PENDING.code),
            RefundRecordEntity(id = 3L, refundNumber = "REF-267-01", operationKey = "rf3", saleId = 267L, originalReceiptNumber = "267", returnId = null, approvedAmount = 50.0, paidAmount = 50.0, method = "UPI", status = RefundSettlementStatus.PAID.code, isPaymentReversal = true)
        )
        val refKpis = ReturnsRefundsEngine.computeRefundsMetrics(refunds)
        assertEquals(125.0, refKpis.refundsPaid, 0.001)
        assertEquals(75.0, refKpis.refundsPending, 0.001)
        assertEquals(3, refKpis.refundTransactions)
        assertEquals(2, refKpis.billsRefunded)
        assertEquals(1, refKpis.paymentReversals)
        assertEquals(75.0, refKpis.cashRefundsPaid, 0.001)
        assertEquals(50.0, refKpis.upiBankRefundsPaid, 0.001)
    }

    @Test
    fun `currency formatting uses exact two decimals never three`() {
        assertEquals("₹75.00", ReturnsRefundsEngine.formatMoney(75.0))
        assertEquals("₹1,250.50", ReturnsRefundsEngine.formatMoney(1250.5))
    }

    @Test
    fun `all 6 languages provide complete Returns and Refunds translations`() {
        PosLanguage.entries.forEach { lang ->
            val s = PosLocalizationRepository.getStrings(lang.code)
            assertTrue("${lang.code} returnsAndRefunds blank", s.returnsAndRefunds.isNotBlank())
            assertTrue("${lang.code} returnsTab blank", s.returnsTab.isNotBlank())
            assertTrue("${lang.code} refundsTab blank", s.refundsTab.isNotBlank())
            assertTrue("${lang.code} processReturn blank", s.processReturn.isNotBlank())
            assertTrue("${lang.code} returnCreatedSuccess blank", s.returnCreatedSuccess.isNotBlank())
            assertTrue("${lang.code} recordRefundPayment blank", s.recordRefundPayment.isNotBlank())
        }
    }
}
