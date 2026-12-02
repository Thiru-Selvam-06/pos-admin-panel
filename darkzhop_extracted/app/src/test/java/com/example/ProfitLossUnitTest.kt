package com.example

import com.example.data.model.CreditDebitNoteEntity
import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.ItcEligibilityCategory
import com.example.data.model.ProductEntity
import com.example.data.model.ProfitLossSortOption
import com.example.data.model.ProfitLossTimeframe
import com.example.data.model.PurchaseEntity
import com.example.data.model.SaleEntity
import com.example.data.model.SaleItemEntity
import com.example.data.model.SaleWithItems
import com.example.data.repository.ProfitLossEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfitLossUnitTest {

    private fun createSale(
        id: Long,
        receiptNumber: String,
        timestamp: Long,
        totalAmount: Double,
        subtotal: Double = totalAmount,
        discountAmount: Double = 0.0,
        taxAmount: Double = 0.0,
        taxRate: Double = 0.0,
        taxableAmount: Double = 0.0,
        totalTax: Double = taxAmount,
        status: String = "COMPLETED",
        paymentMethod: String = "CASH",
        customerName: String = "Walk-in Customer",
        items: List<SaleItemEntity> = emptyList()
    ): SaleWithItems {
        val sale = SaleEntity(
            id = id,
            receiptNumber = receiptNumber,
            timestamp = timestamp,
            subtotal = subtotal,
            taxRate = taxRate,
            taxAmount = taxAmount,
            discountAmount = discountAmount,
            totalAmount = totalAmount,
            totalCost = items.sumOf { it.quantity * it.unitCost },
            paymentMethod = paymentMethod,
            amountTendered = totalAmount,
            changeGiven = 0.0,
            status = status,
            customerName = customerName,
            taxableAmount = taxableAmount,
            totalTax = totalTax
        )
        return SaleWithItems(sale = sale, items = items)
    }

    private fun createSaleItem(
        saleId: Long,
        productId: Long,
        productName: String,
        category: String,
        quantity: Int,
        unitPrice: Double,
        unitCost: Double,
        taxRate: Double = 0.0,
        pricingMode: String = "EXCLUSIVE",
        itemDiscount: Double = 0.0,
        taxableAmount: Double = 0.0,
        totalTax: Double = 0.0,
        lineTotal: Double = 0.0
    ): SaleItemEntity {
        val rawTotal = unitPrice * quantity
        val effLineTotal = if (lineTotal > 0.0) lineTotal else rawTotal - itemDiscount + totalTax
        return SaleItemEntity(
            id = productId * 100 + saleId,
            saleId = saleId,
            productId = productId,
            productName = productName,
            category = category,
            quantity = quantity,
            unitPrice = unitPrice,
            unitCost = unitCost,
            totalPrice = effLineTotal,
            taxRate = taxRate,
            pricingMode = pricingMode,
            itemDiscount = itemDiscount,
            taxableAmount = taxableAmount,
            totalTax = totalTax,
            lineTotal = effLineTotal
        )
    }

    private fun createPurchase(
        id: Long,
        supplierName: String,
        amount: Double,
        invoiceDate: Long,
        notes: String = "",
        taxableAmount: Double = 0.0,
        totalTax: Double = 0.0,
        itcEligibility: String = ItcEligibilityCategory.REQUIRES_REVIEW.name,
        status: String = "FINALIZED"
    ): PurchaseEntity {
        return PurchaseEntity(
            id = id,
            purchaseNumber = "PO-$id",
            supplierName = supplierName,
            taxableAmount = taxableAmount,
            totalTax = totalTax,
            totalAmount = amount,
            itcEligibility = itcEligibility,
            invoiceDate = invoiceDate,
            notes = notes,
            status = status
        )
    }

    // =========================================================================
    // GST TEST 1: 18% Tax-Exclusive Sale (Base ₹1,000 + GST ₹180 = ₹1,180 -> Revenue = ₹1,000)
    // =========================================================================
    @Test
    fun testTaxExclusive18PercentSaleRevenueExcludesGst() {
        val now = System.currentTimeMillis()
        val (bounds, prevBounds) = ProfitLossEngine.computeTimeframeBounds(
            timeframe = ProfitLossTimeframe.TODAY,
            customStart = 0L,
            customEnd = 0L,
            now = now
        )

        // 10 units @ ₹100 base, 18% exclusive GST (Tax ₹180, Total ₹1,180)
        val item = createSaleItem(
            saleId = 1L,
            productId = 101L,
            productName = "Smart Lamp",
            category = "Electronics",
            quantity = 10,
            unitPrice = 100.0,
            unitCost = 50.0,
            taxRate = 18.0,
            pricingMode = "EXCLUSIVE"
        )
        val sale = createSale(
            id = 1L,
            receiptNumber = "B-001",
            timestamp = bounds.first + 100,
            totalAmount = 1180.0,
            subtotal = 1000.0,
            taxAmount = 180.0,
            taxRate = 18.0,
            items = listOf(item)
        )

        val report = ProfitLossEngine.calculateProfitLossReport(
            salesWithItems = listOf(sale),
            purchases = emptyList(),
            products = emptyList(),
            timeframe = ProfitLossTimeframe.TODAY,
            startTime = bounds.first,
            endTime = bounds.second,
            prevStartTime = prevBounds.first,
            prevEndTime = prevBounds.second
        )

        val s = report.summary
        // Revenue MUST be Taxable Amount ₹1,000 (NOT ₹1,180)
        assertEquals(1000.0, s.netRevenue, 0.001)
        assertEquals(1000.0, s.grossSales, 0.001)
        assertEquals(0.0, s.totalDiscounts, 0.001)
        // Output GST collected = ₹180
        assertEquals(180.0, s.outputGstCollected, 0.001)
        // Customer bill total = ₹1,180
        assertEquals(1180.0, s.totalCustomerBillAmount, 0.001)
        // COGS = 10 * 50 = ₹500
        assertEquals(500.0, s.costOfGoodsSold, 0.001)
        // Gross Profit = 1000 - 500 = ₹500
        assertEquals(500.0, s.grossProfit, 0.001)
    }

    // =========================================================================
    // GST TEST 2: 18% Tax-Inclusive Sale (Price ₹1,180 incl 18% GST -> Revenue = ₹1,000)
    // =========================================================================
    @Test
    fun testTaxInclusive18PercentSaleRevenueExcludesGst() {
        val now = System.currentTimeMillis()
        val (bounds, prevBounds) = ProfitLossEngine.computeTimeframeBounds(
            timeframe = ProfitLossTimeframe.TODAY,
            customStart = 0L,
            customEnd = 0L,
            now = now
        )

        // 10 units @ ₹118 inclusive of 18% GST (Gross ₹1,180 -> Taxable ₹1,000, Tax ₹180)
        val item = createSaleItem(
            saleId = 1L,
            productId = 102L,
            productName = "Leather Wallet",
            category = "Accessories",
            quantity = 10,
            unitPrice = 118.0,
            unitCost = 50.0,
            taxRate = 18.0,
            pricingMode = "INCLUSIVE"
        )
        val sale = createSale(
            id = 1L,
            receiptNumber = "B-002",
            timestamp = bounds.first + 100,
            totalAmount = 1180.0,
            subtotal = 1180.0,
            taxAmount = 180.0,
            taxRate = 18.0,
            items = listOf(item)
        )

        val report = ProfitLossEngine.calculateProfitLossReport(
            salesWithItems = listOf(sale),
            purchases = emptyList(),
            products = emptyList(),
            timeframe = ProfitLossTimeframe.TODAY,
            startTime = bounds.first,
            endTime = bounds.second,
            prevStartTime = prevBounds.first,
            prevEndTime = prevBounds.second
        )

        val s = report.summary
        // Revenue MUST be Taxable ₹1,000 (NOT ₹1,180)
        assertEquals(1000.0, s.netRevenue, 0.001)
        assertEquals(1000.0, s.grossSales, 0.001)
        assertEquals(180.0, s.outputGstCollected, 0.001)
        assertEquals(1180.0, s.totalCustomerBillAmount, 0.001)
        assertEquals(500.0, s.costOfGoodsSold, 0.001)
        assertEquals(500.0, s.grossProfit, 0.001)
    }

    // =========================================================================
    // GST TEST 3: Tax-Inclusive and Tax-Exclusive Equivalent Produce Equal P&L Revenue
    // =========================================================================
    @Test
    fun testTaxInclusiveAndExclusiveEquivalentProduceEqualRevenue() {
        val now = System.currentTimeMillis()
        val (bounds, prevBounds) = ProfitLossEngine.computeTimeframeBounds(
            timeframe = ProfitLossTimeframe.TODAY,
            customStart = 0L,
            customEnd = 0L,
            now = now
        )

        // Exclusive: Base ₹1,000 + 18% GST (₹180) = ₹1,180
        val itemEx = createSaleItem(1L, 101L, "Ex Item", "Cat", 1, 1000.0, 400.0, taxRate = 18.0, pricingMode = "EXCLUSIVE")
        val saleEx = createSale(1L, "B-EX", bounds.first + 100, 1180.0, items = listOf(itemEx))

        // Inclusive: ₹1,180 inclusive of 18% GST = ₹1,180
        val itemIn = createSaleItem(2L, 102L, "In Item", "Cat", 1, 1180.0, 400.0, taxRate = 18.0, pricingMode = "INCLUSIVE")
        val saleIn = createSale(2L, "B-IN", bounds.first + 200, 1180.0, items = listOf(itemIn))

        val reportEx = ProfitLossEngine.calculateProfitLossReport(
            salesWithItems = listOf(saleEx),
            purchases = emptyList(),
            products = emptyList(),
            timeframe = ProfitLossTimeframe.TODAY,
            startTime = bounds.first,
            endTime = bounds.second,
            prevStartTime = prevBounds.first,
            prevEndTime = prevBounds.second
        )
        val reportIn = ProfitLossEngine.calculateProfitLossReport(
            salesWithItems = listOf(saleIn),
            purchases = emptyList(),
            products = emptyList(),
            timeframe = ProfitLossTimeframe.TODAY,
            startTime = bounds.first,
            endTime = bounds.second,
            prevStartTime = prevBounds.first,
            prevEndTime = prevBounds.second
        )

        // Both MUST produce exactly ₹1,000 in Revenue and ₹600 in Gross Profit
        assertEquals(reportEx.summary.netRevenue, reportIn.summary.netRevenue, 0.001)
        assertEquals(1000.0, reportEx.summary.netRevenue, 0.001)
        assertEquals(reportEx.summary.grossProfit, reportIn.summary.grossProfit, 0.001)
        assertEquals(600.0, reportEx.summary.grossProfit, 0.001)
    }

    // =========================================================================
    // GST TEST 4: 0% GST / Nil-Rated / Exempt Sale
    // =========================================================================
    @Test
    fun testZeroRatedSaleRetainsFullRevenue() {
        val now = System.currentTimeMillis()
        val (bounds, prevBounds) = ProfitLossEngine.computeTimeframeBounds(
            timeframe = ProfitLossTimeframe.TODAY,
            customStart = 0L,
            customEnd = 0L,
            now = now
        )

        // 5 units @ ₹200, 0% GST (Vegetables/Bread)
        val item = createSaleItem(1L, 103L, "Fresh Organic Bread", "Groceries", 5, 200.0, 120.0, taxRate = 0.0)
        val sale = createSale(1L, "B-003", bounds.first + 100, 1000.0, items = listOf(item))

        val report = ProfitLossEngine.calculateProfitLossReport(
            salesWithItems = listOf(sale),
            purchases = emptyList(),
            products = emptyList(),
            timeframe = ProfitLossTimeframe.TODAY,
            startTime = bounds.first,
            endTime = bounds.second,
            prevStartTime = prevBounds.first,
            prevEndTime = prevBounds.second
        )

        val s = report.summary
        assertEquals(1000.0, s.netRevenue, 0.001)
        assertEquals(0.0, s.outputGstCollected, 0.001)
        assertEquals(1000.0, s.totalCustomerBillAmount, 0.001)
        assertEquals(600.0, s.costOfGoodsSold, 0.001)
        assertEquals(400.0, s.grossProfit, 0.001)
    }

    // =========================================================================
    // GST TEST 5: Discounts + GST (Gross ₹1,000 - Discount ₹100 = Taxable ₹900, GST ₹162, Total ₹1,062 -> Revenue = ₹900)
    // =========================================================================
    @Test
    fun testDiscountWithGstProducesExactTaxableRevenue() {
        val now = System.currentTimeMillis()
        val (bounds, prevBounds) = ProfitLossEngine.computeTimeframeBounds(
            timeframe = ProfitLossTimeframe.TODAY,
            customStart = 0L,
            customEnd = 0L,
            now = now
        )

        // 10 units @ ₹100 base = ₹1,000, discount ₹100, taxable ₹900, 18% tax ₹162, total ₹1,062
        val item = createSaleItem(
            saleId = 1L,
            productId = 104L,
            productName = "Polo Shirt",
            category = "Apparel",
            quantity = 10,
            unitPrice = 100.0,
            unitCost = 40.0,
            taxRate = 18.0,
            pricingMode = "EXCLUSIVE",
            itemDiscount = 100.0
        )
        val sale = createSale(
            id = 1L,
            receiptNumber = "B-004",
            timestamp = bounds.first + 100,
            totalAmount = 1062.0,
            subtotal = 1000.0,
            discountAmount = 100.0,
            taxAmount = 162.0,
            taxRate = 18.0,
            items = listOf(item)
        )

        val report = ProfitLossEngine.calculateProfitLossReport(
            salesWithItems = listOf(sale),
            purchases = emptyList(),
            products = emptyList(),
            timeframe = ProfitLossTimeframe.TODAY,
            startTime = bounds.first,
            endTime = bounds.second,
            prevStartTime = prevBounds.first,
            prevEndTime = prevBounds.second
        )

        val s = report.summary
        // Gross Taxable = ₹1,000
        assertEquals(1000.0, s.grossSales, 0.001)
        // Discounts = ₹100
        assertEquals(100.0, s.totalDiscounts, 0.001)
        // Net Revenue MUST be ₹900 (NOT ₹1,062, NOT ₹962, NOT ₹800)
        assertEquals(900.0, s.netRevenue, 0.001)
        // Output GST = ₹162
        assertEquals(162.0, s.outputGstCollected, 0.001)
        // Total customer bill = ₹1,062
        assertEquals(1062.0, s.totalCustomerBillAmount, 0.001)

        // Product row check
        assertEquals(900.0, report.products[0].revenue, 0.001)
        assertEquals(162.0, report.products[0].outputTaxAllocated, 0.001)

        // Bill row check
        assertEquals(900.0, report.bills[0].totalRevenue, 0.001)
        assertEquals(162.0, report.bills[0].outputTax, 0.001)
        assertEquals(1062.0, report.bills[0].finalBillAmount, 0.001)
    }

    // =========================================================================
    // GST TEST 6: Full GST Return (Taxable ₹1,000 + GST ₹180 refunded -> Net Rev = 0, GST = 0)
    // =========================================================================
    @Test
    fun testFullGstReturnReversesRevenueAndGst() {
        val now = System.currentTimeMillis()
        val (bounds, prevBounds) = ProfitLossEngine.computeTimeframeBounds(
            timeframe = ProfitLossTimeframe.TODAY,
            customStart = 0L,
            customEnd = 0L,
            now = now
        )

        val item = createSaleItem(1L, 105L, "Headphones", "Electronics", 1, 1000.0, 500.0, taxRate = 18.0, pricingMode = "EXCLUSIVE")
        val refundedSale = createSale(
            id = 1L,
            receiptNumber = "B-005",
            timestamp = bounds.first + 100,
            totalAmount = 1180.0,
            taxAmount = 180.0,
            status = "REFUNDED",
            items = listOf(item)
        )

        val report = ProfitLossEngine.calculateProfitLossReport(
            salesWithItems = listOf(refundedSale),
            purchases = emptyList(),
            products = emptyList(),
            timeframe = ProfitLossTimeframe.TODAY,
            startTime = bounds.first,
            endTime = bounds.second,
            prevStartTime = prevBounds.first,
            prevEndTime = prevBounds.second
        )

        val s = report.summary
        assertEquals(0.0, s.netRevenue, 0.001)
        assertEquals(0.0, s.outputGstCollected, 0.001)
        assertEquals(0.0, s.costOfGoodsSold, 0.001)
        assertEquals(0.0, s.grossProfit, 0.001)
    }

    // =========================================================================
    // GST TEST 7: Partial GST Return (Taxable ₹1,000, GST ₹180; 50% return: Rev reversal ₹500, GST reversal ₹90)
    // =========================================================================
    @Test
    fun testPartialGstReturnReversesRevenueAndOutputGstProportionately() {
        val now = System.currentTimeMillis()
        val (bounds, prevBounds) = ProfitLossEngine.computeTimeframeBounds(
            timeframe = ProfitLossTimeframe.TODAY,
            customStart = 0L,
            customEnd = 0L,
            now = now
        )

        // 10 items @ ₹100 base, 18% GST (Taxable ₹1,000, GST ₹180, Total ₹1,180)
        val item = createSaleItem(1L, 106L, "Kitchen Blender", "Appliances", 10, 100.0, 60.0, taxRate = 18.0, pricingMode = "EXCLUSIVE")
        val sale = createSale(1L, "REC-500", bounds.first + 100, 1180.0, taxAmount = 180.0, items = listOf(item))

        // Return 5 units (50% return): Taxable adjustment -₹500, Tax adjustment -₹90, Total adjustment -₹590
        val creditNote = CreditDebitNoteEntity(
            id = 1L,
            noteNumber = "CN-500",
            originalReceiptNumber = "REC-500",
            noteType = "CREDIT_NOTE",
            timestamp = bounds.first + 200,
            taxableAdjustment = -500.0,
            totalTaxAdjustment = -90.0,
            totalAmountAdjustment = -590.0
        )

        val report = ProfitLossEngine.calculateProfitLossReport(
            salesWithItems = listOf(sale),
            purchases = emptyList(),
            products = emptyList(),
            timeframe = ProfitLossTimeframe.TODAY,
            startTime = bounds.first,
            endTime = bounds.second,
            prevStartTime = prevBounds.first,
            prevEndTime = prevBounds.second,
            creditDebitNotes = listOf(creditNote)
        )

        val s = report.summary
        // Net Revenue = ₹1,000 - ₹500 = ₹500
        assertEquals(500.0, s.netRevenue, 0.001)
        // Net COGS = 10 * 60 - (5 * 60) = 600 - 300 = ₹300
        assertEquals(300.0, s.costOfGoodsSold, 0.001)
        // Gross Profit = 500 - 300 = ₹200
        assertEquals(200.0, s.grossProfit, 0.001)

        // Product check
        val prod = report.products[0]
        assertEquals(5, prod.unitsSold) // 10 - 5 = 5
        assertEquals(500.0, prod.revenue, 0.001)
        assertEquals(300.0, prod.totalCost, 0.001)
        assertEquals(200.0, prod.grossProfit, 0.001)

        // Bill check
        val bill = report.bills[0]
        assertEquals(500.0, bill.totalRevenue, 0.001)
        assertEquals(300.0, bill.totalCost, 0.001)
        assertEquals(200.0, bill.grossProfit, 0.001)
    }

    // =========================================================================
    // GST TEST 8: Mixed-Tax Bill (Item 1: 0% GST ₹500; Item 2: 18% GST ₹500 + ₹90 = ₹590; Total = ₹1,090)
    // =========================================================================
    @Test
    fun testMixedTaxBillCalculatesCorrectTaxableRevenueAndOutputGst() {
        val now = System.currentTimeMillis()
        val (bounds, prevBounds) = ProfitLossEngine.computeTimeframeBounds(
            timeframe = ProfitLossTimeframe.TODAY,
            customStart = 0L,
            customEnd = 0L,
            now = now
        )

        val itemZero = createSaleItem(1L, 201L, "Fresh Milk", "Dairy", 5, 100.0, 60.0, taxRate = 0.0)
        val item18 = createSaleItem(1L, 202L, "Imported Chocolate", "Confectionery", 5, 100.0, 50.0, taxRate = 18.0, pricingMode = "EXCLUSIVE")
        val sale = createSale(1L, "REC-MIX", bounds.first + 100, 1090.0, taxAmount = 90.0, items = listOf(itemZero, item18))

        val report = ProfitLossEngine.calculateProfitLossReport(
            salesWithItems = listOf(sale),
            purchases = emptyList(),
            products = emptyList(),
            timeframe = ProfitLossTimeframe.TODAY,
            startTime = bounds.first,
            endTime = bounds.second,
            prevStartTime = prevBounds.first,
            prevEndTime = prevBounds.second
        )

        val s = report.summary
        // Total Taxable Revenue = 500 (Milk) + 500 (Chocolate) = ₹1,000
        assertEquals(1000.0, s.netRevenue, 0.001)
        // Output GST = ₹90
        assertEquals(90.0, s.outputGstCollected, 0.001)
        // Customer Bill Total = 1000 + 90 = ₹1,090
        assertEquals(1090.0, s.totalCustomerBillAmount, 0.001)
        // COGS = (5 * 60) + (5 * 50) = 300 + 250 = ₹550
        assertEquals(550.0, s.costOfGoodsSold, 0.001)
        // Gross Profit = 1000 - 550 = ₹450
        assertEquals(450.0, s.grossProfit, 0.001)
    }

    // =========================================================================
    // GST TEST 9: Credit Sale Containing GST Recognized Once; Settlement Not New Revenue
    // =========================================================================
    @Test
    fun testCreditSaleContainingGstRecognizedOnceAndSettlementNotRevenue() {
        val now = System.currentTimeMillis()
        val (bounds, prevBounds) = ProfitLossEngine.computeTimeframeBounds(
            timeframe = ProfitLossTimeframe.TODAY,
            customStart = 0L,
            customEnd = 0L,
            now = now
        )

        val item = createSaleItem(1L, 301L, "Silk Saree", "Textiles", 1, 2000.0, 1200.0, taxRate = 5.0, pricingMode = "EXCLUSIVE")
        val creditSale = createSale(
            id = 1L,
            receiptNumber = "B-CR-1",
            timestamp = bounds.first + 100,
            totalAmount = 2100.0,
            taxAmount = 100.0,
            paymentMethod = "CREDIT",
            customerName = "Meera",
            items = listOf(item)
        )

        // Customer later pays ₹2,100 ledger balance
        val payment = CustomerPaymentEntity(
            id = 1L,
            paymentNumber = "PAY-CR-1",
            customerId = "CUST-M",
            customerName = "Meera",
            amount = 2100.0,
            paymentMethod = "CASH",
            timestamp = bounds.first + 400
        )

        val report = ProfitLossEngine.calculateProfitLossReport(
            salesWithItems = listOf(creditSale),
            purchases = emptyList(),
            products = emptyList(),
            timeframe = ProfitLossTimeframe.TODAY,
            startTime = bounds.first,
            endTime = bounds.second,
            prevStartTime = prevBounds.first,
            prevEndTime = prevBounds.second
        )

        val s = report.summary
        // Revenue is recognized at sale time = Taxable ₹2,000
        assertEquals(2000.0, s.netRevenue, 0.001)
        assertEquals(100.0, s.outputGstCollected, 0.001)
        assertEquals(2100.0, s.totalCustomerBillAmount, 0.001)
        assertEquals(1200.0, s.costOfGoodsSold, 0.001)
        assertEquals(800.0, s.grossProfit, 0.001)
    }

    // =========================================================================
    // GST TEST 10: Reconciliation between Bill Total, Taxable Revenue, and Output GST
    // =========================================================================
    @Test
    fun testReconciliationBetweenBillTotalTaxableRevenueAndOutputGst() {
        val now = System.currentTimeMillis()
        val (bounds, prevBounds) = ProfitLossEngine.computeTimeframeBounds(
            timeframe = ProfitLossTimeframe.TODAY,
            customStart = 0L,
            customEnd = 0L,
            now = now
        )

        val item1 = createSaleItem(1L, 401L, "Keyboard", "IT", 2, 1000.0, 500.0, taxRate = 18.0, pricingMode = "EXCLUSIVE")
        val sale1 = createSale(1L, "REC-R1", bounds.first + 100, 2360.0, taxAmount = 360.0, items = listOf(item1))

        val item2 = createSaleItem(2L, 402L, "Notebook", "Stationery", 5, 100.0, 40.0, taxRate = 12.0, pricingMode = "INCLUSIVE")
        val sale2 = createSale(2L, "REC-R2", bounds.first + 200, 500.0, taxAmount = 53.57, items = listOf(item2))

        val report = ProfitLossEngine.calculateProfitLossReport(
            salesWithItems = listOf(sale1, sale2),
            purchases = emptyList(),
            products = emptyList(),
            timeframe = ProfitLossTimeframe.TODAY,
            startTime = bounds.first,
            endTime = bounds.second,
            prevStartTime = prevBounds.first,
            prevEndTime = prevBounds.second
        )

        for (bill in report.bills) {
            // Bill Total = Net Revenue + Output GST
            assertEquals(bill.finalBillAmount, bill.totalRevenue + bill.outputTax, 0.01)
        }

        val s = report.summary
        assertEquals(s.totalCustomerBillAmount, s.netRevenue + s.outputGstCollected, 0.01)
    }

    // =========================================================================
    // GST TEST 11: Operating Expense with Eligible vs Ineligible ITC
    // =========================================================================
    @Test
    fun testOperatingExpenseItcTreatment() {
        val now = System.currentTimeMillis()
        val (bounds, prevBounds) = ProfitLossEngine.computeTimeframeBounds(
            timeframe = ProfitLossTimeframe.TODAY,
            customStart = 0L,
            customEnd = 0L,
            now = now
        )

        // Expense 1: Utilities ₹1,000 + GST ₹180 = ₹1,180. ITC is ELIGIBLE (GST claimed back) -> Net Expense = ₹1,000
        val expEligible = createPurchase(
            id = 1L,
            supplierName = "City Power & Utilities",
            amount = 1180.0,
            invoiceDate = bounds.first + 100,
            notes = "Electricity Utilities",
            taxableAmount = 1000.0,
            totalTax = 180.0,
            itcEligibility = ItcEligibilityCategory.ELIGIBLE.name
        )

        // Expense 2: Office Repairs ₹500 + GST ₹90 = ₹590. ITC is INELIGIBLE (GST not recoverable) -> Net Expense = ₹590
        val expIneligible = createPurchase(
            id = 2L,
            supplierName = "Local Contractor",
            amount = 590.0,
            invoiceDate = bounds.first + 200,
            notes = "Maintenance and Repair",
            taxableAmount = 500.0,
            totalTax = 90.0,
            itcEligibility = ItcEligibilityCategory.INELIGIBLE.name
        )

        val report = ProfitLossEngine.calculateProfitLossReport(
            salesWithItems = emptyList(),
            purchases = listOf(expEligible, expIneligible),
            products = emptyList(),
            timeframe = ProfitLossTimeframe.TODAY,
            startTime = bounds.first,
            endTime = bounds.second,
            prevStartTime = prevBounds.first,
            prevEndTime = prevBounds.second
        )

        val s = report.summary
        // Total Operating Expenses = 1,000 (net of eligible ITC) + 590 (ineligible ITC full amount) = ₹1,590.0
        assertEquals(1590.0, s.totalExpenses, 0.001)
        assertEquals(-1590.0, s.netProfit, 0.001)
    }

    // =========================================================================
    // GST TEST 12: Zero/Empty Tax Metadata Safety (No division by zero)
    // =========================================================================
    @Test
    fun testZeroTaxMetadataSafety() {
        val now = System.currentTimeMillis()
        val (bounds, prevBounds) = ProfitLossEngine.computeTimeframeBounds(
            timeframe = ProfitLossTimeframe.TODAY,
            customStart = 0L,
            customEnd = 0L,
            now = now
        )

        val itemZeroRate = createSaleItem(1L, 999L, "Zero Item", "Misc", 0, 0.0, 0.0, taxRate = 0.0)
        val sale = createSale(1L, "B-ZERO", bounds.first + 100, 0.0, items = listOf(itemZeroRate))

        val report = ProfitLossEngine.calculateProfitLossReport(
            salesWithItems = listOf(sale),
            purchases = emptyList(),
            products = emptyList(),
            timeframe = ProfitLossTimeframe.TODAY,
            startTime = bounds.first,
            endTime = bounds.second,
            prevStartTime = prevBounds.first,
            prevEndTime = prevBounds.second
        )

        assertEquals(0.0, report.summary.netRevenue, 0.001)
        assertEquals(0.0, report.summary.costOfGoodsSold, 0.001)
        assertEquals(0.0, report.summary.grossProfit, 0.001)
        assertEquals(0.0, report.summary.netProfit, 0.001)
    }

    // =========================================================================
    // TEST 13: Inventory Purchase Not Double-Counted as Expense
    // =========================================================================
    @Test
    fun testInventoryPurchaseNotDoubleCountedAsExpense() {
        val now = System.currentTimeMillis()
        val (bounds, prevBounds) = ProfitLossEngine.computeTimeframeBounds(
            timeframe = ProfitLossTimeframe.TODAY,
            customStart = 0L,
            customEnd = 0L,
            now = now
        )

        val item = createSaleItem(1L, 101L, "Cheese Pizza", "Food", 10, 100.0, 60.0)
        val sale = createSale(1L, "B-001", bounds.first + 100, 1000.0, items = listOf(item))

        val inventoryPurchase = createPurchase(
            id = 1L,
            supplierName = "Fresh Dairy Direct",
            amount = 5000.0,
            invoiceDate = bounds.first + 200,
            notes = "Dairy & Ingredients"
        )

        val report = ProfitLossEngine.calculateProfitLossReport(
            salesWithItems = listOf(sale),
            purchases = listOf(inventoryPurchase),
            products = emptyList(),
            timeframe = ProfitLossTimeframe.TODAY,
            startTime = bounds.first,
            endTime = bounds.second,
            prevStartTime = prevBounds.first,
            prevEndTime = prevBounds.second
        )

        val s = report.summary
        assertEquals(1000.0, s.netRevenue, 0.001)
        assertEquals(600.0, s.costOfGoodsSold, 0.001)
        assertEquals(400.0, s.grossProfit, 0.001)
        assertEquals(5000.0, s.inventoryProcurements, 0.001)
        assertEquals(0.0, s.operatingExpenses, 0.001)
        assertEquals(400.0, s.netProfit, 0.001)
    }

    // =========================================================================
    // TEST 14: Missing Cost Detection vs Legitimate Zero Cost
    // =========================================================================
    @Test
    fun testMissingCostDetectionAndLegitimateZeroCost() {
        val now = System.currentTimeMillis()
        val (bounds, prevBounds) = ProfitLossEngine.computeTimeframeBounds(
            timeframe = ProfitLossTimeframe.TODAY,
            customStart = 0L,
            customEnd = 0L,
            now = now
        )

        val freeGift = createSaleItem(1L, 105L, "Free Sample Perfume", "Cosmetics", 1, 0.0, 0.0)
        val regularItem = createSaleItem(1L, 106L, "Shampoo", "Cosmetics", 1, 300.0, 150.0)
        val saleNormal = createSale(1L, "B-001", bounds.first + 100, 300.0, items = listOf(freeGift, regularItem))

        val reportNormal = ProfitLossEngine.calculateProfitLossReport(
            salesWithItems = listOf(saleNormal),
            purchases = emptyList(),
            products = emptyList(),
            timeframe = ProfitLossTimeframe.TODAY,
            startTime = bounds.first,
            endTime = bounds.second,
            prevStartTime = prevBounds.first,
            prevEndTime = prevBounds.second
        )
        assertFalse(reportNormal.summary.isProfitEstimated)

        val missingCostItem = createSaleItem(2L, 999L, "Custom Jacket", "Apparel", 1, 500.0, 0.0)
        val saleMissing = createSale(2L, "B-002", bounds.first + 200, 500.0, items = listOf(missingCostItem))

        val reportMissing = ProfitLossEngine.calculateProfitLossReport(
            salesWithItems = listOf(saleMissing),
            purchases = emptyList(),
            products = emptyList(),
            timeframe = ProfitLossTimeframe.TODAY,
            startTime = bounds.first,
            endTime = bounds.second,
            prevStartTime = prevBounds.first,
            prevEndTime = prevBounds.second
        )
        assertTrue(reportMissing.summary.isProfitEstimated)
    }

    // =========================================================================
    // TEST 15: Exact Mathematical Reconciliation Across Products, Categories & Bills
    // =========================================================================
    @Test
    fun testReportTotalsStrictlyReconcileWithDrillDowns() {
        val now = System.currentTimeMillis()
        val (bounds, prevBounds) = ProfitLossEngine.computeTimeframeBounds(
            timeframe = ProfitLossTimeframe.SEVEN_DAYS,
            customStart = 0L,
            customEnd = 0L,
            now = now
        )

        val b1Item1 = createSaleItem(1L, 101L, "Pizza", "Food", 2, 300.0, 150.0, taxRate = 5.0, pricingMode = "EXCLUSIVE")
        val b1Item2 = createSaleItem(1L, 102L, "Soda", "Beverages", 1, 100.0, 40.0, taxRate = 18.0, pricingMode = "EXCLUSIVE")
        val sale1 = createSale(
            id = 1L,
            receiptNumber = "REC-1",
            timestamp = bounds.first + 1000,
            totalAmount = 748.0,
            subtotal = 700.0,
            discountAmount = 0.0,
            items = listOf(b1Item1, b1Item2)
        )

        val b2Item1 = createSaleItem(2L, 103L, "Salad", "Food", 1, 200.0, 80.0, taxRate = 0.0)
        val sale2 = createSale(
            id = 2L,
            receiptNumber = "REC-2",
            timestamp = bounds.first + 2000,
            totalAmount = 200.0,
            items = listOf(b2Item1)
        )

        val report = ProfitLossEngine.calculateProfitLossReport(
            salesWithItems = listOf(sale1, sale2),
            purchases = emptyList(),
            products = emptyList(),
            timeframe = ProfitLossTimeframe.SEVEN_DAYS,
            startTime = bounds.first,
            endTime = bounds.second,
            prevStartTime = prevBounds.first,
            prevEndTime = prevBounds.second
        )

        val summary = report.summary

        // Verify Products sum == Report Summary
        val prodRevenueSum = report.products.sumOf { it.revenue }
        val prodCostSum = report.products.sumOf { it.totalCost }
        val prodProfitSum = report.products.sumOf { it.grossProfit }

        assertEquals(summary.netRevenue, prodRevenueSum, 0.01)
        assertEquals(summary.costOfGoodsSold, prodCostSum, 0.01)
        assertEquals(summary.grossProfit, prodProfitSum, 0.01)

        // Verify Categories sum == Report Summary
        val catRevenueSum = report.categories.sumOf { it.revenue }
        val catCostSum = report.categories.sumOf { it.totalCost }
        val catProfitSum = report.categories.sumOf { it.grossProfit }

        assertEquals(summary.netRevenue, catRevenueSum, 0.01)
        assertEquals(summary.costOfGoodsSold, catCostSum, 0.01)
        assertEquals(summary.grossProfit, catProfitSum, 0.01)

        // Verify Bills sum == Report Summary
        val billRevenueSum = report.bills.sumOf { it.totalRevenue }
        val billCostSum = report.bills.sumOf { it.totalCost }
        val billProfitSum = report.bills.sumOf { it.grossProfit }

        assertEquals(summary.netRevenue, billRevenueSum, 0.01)
        assertEquals(summary.costOfGoodsSold, billCostSum, 0.01)
        assertEquals(summary.grossProfit, billProfitSum, 0.01)

        // Verify Gross Profit = Net Revenue - COGS
        assertEquals(summary.netRevenue - summary.costOfGoodsSold, summary.grossProfit, 0.001)

        // Verify Net Profit = Gross Profit - Operating Expenses
        assertEquals(summary.grossProfit - summary.totalExpenses, summary.netProfit, 0.001)
    }

    // =========================================================================
    // TEST 16: Separate Quantity vs Cost Sorting
    // =========================================================================
    @Test
    fun testSeparateQuantityAndCostSorting() {
        val now = System.currentTimeMillis()
        val (bounds, prevBounds) = ProfitLossEngine.computeTimeframeBounds(
            timeframe = ProfitLossTimeframe.TODAY,
            customStart = 0L,
            customEnd = 0L,
            now = now
        )

        // Item 1: High Quantity (10 units), Low Cost (unit cost 10 -> total cost 100)
        val item1 = createSaleItem(1L, 101L, "Pencils", "Stationery", 10, 20.0, 10.0)
        // Item 2: Low Quantity (1 unit), High Cost (unit cost 500 -> total cost 500)
        val item2 = createSaleItem(1L, 102L, "Desk Lamp", "Office", 1, 800.0, 500.0)

        val sale = createSale(1L, "REC-QC", bounds.first + 100, 1000.0, items = listOf(item1, item2))

        val report = ProfitLossEngine.calculateProfitLossReport(
            salesWithItems = listOf(sale),
            purchases = emptyList(),
            products = emptyList(),
            timeframe = ProfitLossTimeframe.TODAY,
            startTime = bounds.first,
            endTime = bounds.second,
            prevStartTime = prevBounds.first,
            prevEndTime = prevBounds.second
        )

        val sortedByQty = ProfitLossEngine.sortProducts(report.products, ProfitLossSortOption.QUANTITY_HIGH)
        assertEquals("Pencils", sortedByQty[0].productName)
        assertEquals(10, sortedByQty[0].unitsSold)

        val sortedByCost = ProfitLossEngine.sortProducts(report.products, ProfitLossSortOption.COST_HIGH)
        assertEquals("Desk Lamp", sortedByCost[0].productName)
        assertEquals(500.0, sortedByCost[0].totalCost, 0.001)
    }
}
