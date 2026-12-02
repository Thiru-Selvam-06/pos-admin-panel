package com.example.data.repository

import com.example.data.model.BillProfitItem
import com.example.data.model.CategoryProfitItem
import com.example.data.model.CreditDebitNoteEntity
import com.example.data.model.ExpenseBreakdownItem
import com.example.data.model.ItcEligibilityCategory
import com.example.data.model.ProductEntity
import com.example.data.model.ProductProfitItem
import com.example.data.model.ProfitLossReportData
import com.example.data.model.ProfitLossSortOption
import com.example.data.model.ProfitLossSummary
import com.example.data.model.ProfitLossTimeframe
import com.example.data.model.PurchaseEntity
import com.example.data.model.SaleItemEntity
import com.example.data.model.SaleWithItems
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Robust, accounting-compliant computation engine for the Profit & Loss Report.
 *
 * Tax / GST Accounting Treatment:
 *
 * 1. Revenue Excludes Output GST:
 *   Output GST collected from customers is a statutory tax liability, NOT operating revenue.
 *   Tax-exclusive and tax-inclusive sales are normalized to true Taxable Revenue.
 *   Example: Taxable ₹1,000 + GST 18% (₹180) = Customer Total ₹1,180.
 *   P&L Revenue is ₹1,000 (NOT ₹1,180).
 *
 * 2. Tax-Inclusive Pricing:
 *   For tax-inclusive items (e.g. ₹1,180 with 18% GST), Taxable Revenue is derived as:
 *   Taxable = Gross / (1 + Rate / 100) = ₹1,000. Output GST = ₹180.
 *
 * 3. Tax-Exclusive Pricing:
 *   For tax-exclusive items (Base ₹1,000 + GST ₹180 = ₹1,180), Taxable Revenue = ₹1,000.
 *   Tax-inclusive and tax-exclusive pricing produce equivalent P&L Revenue.
 *
 * 4. 0% GST / Nil-Rated / Exempt:
 *   Zero-rated products generate 100% operating revenue without tax deduction.
 *
 * 5. Discounts & GST:
 *   Gross Taxable ₹1,000 - Discount ₹100 = Net Taxable Revenue ₹900.
 *   GST 18% = ₹162, Total = ₹1,062. P&L Net Revenue is ₹900.
 *
 * 6. Returns & Credit Notes:
 *   Reverses both Taxable Revenue and Output GST proportionately. Reversing GST does NOT
 *   inflate P&L revenue.
 *
 * 7. COGS & Input Tax Credit:
 *   COGS is computed from sold product costs. In this application, ProductEntity.costPrice
 *   and SaleItemEntity.unitCost do not separate input tax breakdowns. Recoverable ITC is preserved
 *   from purchase invoices where applicable without fabricating unrecorded item adjustments.
 *
 * 8. Operating Expense GST:
 *   For genuine operating expenses, if ITC is ELIGIBLE, the recoverable GST is excluded from
 *   the expense (since it is recovered from output tax). If ITC is INELIGIBLE/BLOCKED,
 *   the full invoice amount is treated as business expense.
 */
object ProfitLossEngine {

    data class LineTaxBreakdown(
        val taxableBeforeDiscount: Double,
        val taxableDiscount: Double,
        val taxableAfterDiscount: Double,
        val outputGst: Double,
        val lineTotal: Double
    )

    /**
     * Computes canonical taxable revenue and output GST for a line item.
     * Adheres to the exact GstCalculationEngine pricing mode formulas.
     */
    fun computeLineTax(item: SaleItemEntity): LineTaxBreakdown {
        val qty = item.quantity
        val unitPrice = item.unitPrice
        val rawGross = qty * unitPrice
        val discount = item.itemDiscount

        // 1. If explicit central snapshot fields exist (V1_CENTRAL)
        if (item.taxableAmount > 0.0 || (item.totalTax > 0.0 && item.pricingMode.isNotBlank())) {
            val tax = item.totalTax
            val taxableAfter = if (item.taxableAmount > 0.0) item.taxableAmount else maxOf(0.0, item.lineTotal - tax)
            val taxableBefore = taxableAfter + discount
            val lineTotal = if (item.lineTotal > 0.0) item.lineTotal else taxableAfter + tax
            return LineTaxBreakdown(
                taxableBeforeDiscount = taxableBefore,
                taxableDiscount = discount,
                taxableAfterDiscount = taxableAfter,
                outputGst = tax,
                lineTotal = lineTotal
            )
        }

        // 2. If taxRate is zero or non-taxable
        if (item.taxRate <= 0.0) {
            val netVal = maxOf(0.0, rawGross - discount)
            return LineTaxBreakdown(
                taxableBeforeDiscount = rawGross,
                taxableDiscount = discount,
                taxableAfterDiscount = netVal,
                outputGst = 0.0,
                lineTotal = netVal
            )
        }

        // 3. Taxable with rate > 0
        val isInclusive = item.pricingMode.equals("INCLUSIVE", ignoreCase = true)
        val rate = item.taxRate
        val rateDivisor = 1.0 + (rate / 100.0)

        return if (isInclusive) {
            val netGross = maxOf(0.0, rawGross - discount)
            val taxableAfter = netGross / rateDivisor
            val taxableBefore = rawGross / rateDivisor
            val taxableDisc = taxableBefore - taxableAfter
            val tax = netGross - taxableAfter
            LineTaxBreakdown(
                taxableBeforeDiscount = taxableBefore,
                taxableDiscount = taxableDisc,
                taxableAfterDiscount = taxableAfter,
                outputGst = tax,
                lineTotal = netGross
            )
        } else {
            // Exclusive: unitPrice is base taxable price
            val taxableBefore = rawGross
            val taxableDisc = discount
            val taxableAfter = maxOf(0.0, rawGross - discount)
            val tax = taxableAfter * (rate / 100.0)
            LineTaxBreakdown(
                taxableBeforeDiscount = taxableBefore,
                taxableDiscount = taxableDisc,
                taxableAfterDiscount = taxableAfter,
                outputGst = tax,
                lineTotal = taxableAfter + tax
            )
        }
    }

    /**
     * Determines whether a purchase represents an operating/business expense
     * (e.g. utilities, rent, maintenance, advertising, packaging, services).
     * Explicitly excludes "Purchase Invoice" (inventory/stock procurement) and
     * "Staff Payment" with subcategory "Advance" to prevent P&L double-counting.
     */
    fun isOperatingExpense(purchase: PurchaseEntity): Boolean {
        if (purchase.expenseCategory.isNotBlank()) {
            val cat = purchase.expenseCategory.trim()
            if (cat.equals("Purchase Invoice", ignoreCase = true) || cat.equals("Purchase", ignoreCase = true)) {
                return false
            }
            if (cat.equals("Staff Payment", ignoreCase = true) && purchase.subcategory.trim().equals("Advance", ignoreCase = true)) {
                return false
            }
            if (cat.equals("Shop Expense", ignoreCase = true) ||
                cat.equals("Other Expense", ignoreCase = true) ||
                cat.equals("Staff Payment", ignoreCase = true)
            ) {
                return true
            }
        }

        val text = "${purchase.supplierName} ${purchase.subcategory} ${purchase.description} ${purchase.notes}".lowercase(Locale.US)

        val isExplicitOpex = text.contains("utility") ||
                text.contains("utilities") ||
                text.contains("electricity") ||
                text.contains("power") ||
                text.contains("water") ||
                text.contains("rent") ||
                text.contains("internet") ||
                text.contains("phone") ||
                text.contains("telecom") ||
                text.contains("bill") ||
                text.contains("salary") ||
                text.contains("wage") ||
                text.contains("maintenance") ||
                text.contains("repair") ||
                text.contains("marketing") ||
                text.contains("advertising") ||
                text.contains("office") ||
                text.contains("packaging") ||
                text.contains("stationery") ||
                text.contains("service") ||
                text.contains("cleaning") ||
                text.contains("software") ||
                text.contains("consulting") ||
                text.contains("transport") ||
                text.contains("freight") ||
                text.contains("delivery expense") ||
                text.contains("operating")

        val isExplicitInventory = text.contains("inventory") ||
                text.contains("stock") ||
                text.contains("raw material") ||
                text.contains("ingredient") ||
                text.contains("dairy") ||
                text.contains("produce") ||
                text.contains("resale") ||
                text.contains("goods") ||
                text.contains("procurement")

        return isExplicitOpex && !isExplicitInventory
    }

    /**
     * Determines whether a purchase represents an inventory/stock procurement.
     */
    fun isInventoryProcurement(purchase: PurchaseEntity): Boolean {
        return !isOperatingExpense(purchase)
    }

    /**
     * Computes the net operating expense amount after accounting for Input Tax Credit (ITC).
     * If ITC is ELIGIBLE, the recoverable GST is not an expense of the business.
     * If ITC is INELIGIBLE/BLOCKED, the total amount paid is an expense.
     */
    fun computeEffectiveOperatingExpense(purchase: PurchaseEntity): Double {
        if (!isOperatingExpense(purchase)) return 0.0

        return if (purchase.itcEligibility == ItcEligibilityCategory.ELIGIBLE.name) {
            if (purchase.taxableAmount > 0.0) {
                purchase.taxableAmount
            } else if (purchase.totalTax > 0.0) {
                maxOf(0.0, purchase.totalAmount - purchase.totalTax)
            } else {
                purchase.totalAmount
            }
        } else {
            purchase.totalAmount
        }
    }

    /**
     * Determines whether an item with zero unit cost is a legitimate zero-cost product.
     */
    fun isLegitimateZeroCost(productName: String, category: String, unitPrice: Double): Boolean {
        val lowerName = productName.lowercase(Locale.US)
        val lowerCat = category.lowercase(Locale.US)
        return unitPrice <= 0.0 ||
                lowerName.contains("free") ||
                lowerName.contains("gift") ||
                lowerName.contains("sample") ||
                lowerName.contains("complimentary") ||
                lowerCat.contains("service") ||
                lowerCat.contains("fee") ||
                lowerCat.contains("charge")
    }

    /**
     * Resolves epoch millisecond bounds for selected timeframe presets.
     */
    fun computeTimeframeBounds(
        timeframe: ProfitLossTimeframe,
        customStart: Long,
        customEnd: Long,
        now: Long = System.currentTimeMillis()
    ): Pair<Pair<Long, Long>, Pair<Long, Long>> {
        val cal = Calendar.getInstance().apply { timeInMillis = now }

        val (currentStart, currentEnd) = when (timeframe) {
            ProfitLossTimeframe.TODAY -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val s = cal.timeInMillis
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val e = cal.timeInMillis
                Pair(s, e)
            }
            ProfitLossTimeframe.SEVEN_DAYS -> {
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val e = cal.timeInMillis

                val startCal = (cal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, -6)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val s = startCal.timeInMillis
                Pair(s, e)
            }
            ProfitLossTimeframe.THIRTY_DAYS -> {
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val e = cal.timeInMillis

                val startCal = (cal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, -29)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val s = startCal.timeInMillis
                Pair(s, e)
            }
            ProfitLossTimeframe.CUSTOM -> {
                Pair(customStart, customEnd)
            }
        }

        val duration = currentEnd - currentStart
        val prevEnd = currentStart - 1
        val prevStart = prevEnd - duration

        return Pair(Pair(currentStart, currentEnd), Pair(prevStart, prevEnd))
    }

    /**
     * Primary computation for Profit & Loss report data.
     */
    fun calculateProfitLossReport(
        salesWithItems: List<SaleWithItems>,
        purchases: List<PurchaseEntity>,
        products: List<ProductEntity>,
        timeframe: ProfitLossTimeframe,
        startTime: Long,
        endTime: Long,
        prevStartTime: Long,
        prevEndTime: Long,
        creditDebitNotes: List<CreditDebitNoteEntity> = emptyList(),
        currencySymbol: String = "₹"
    ): ProfitLossReportData {
        val productCostMap = products.associate { it.id to it.costPrice }

        val currentPeriodSales = salesWithItems.filter { it.sale.timestamp in startTime..endTime }
        val currentPeriodPurchases = purchases.filter {
            it.status != "CANCELLED" && it.status != "DRAFT" && it.invoiceDate in startTime..endTime
        }
        val currentPeriodCreditNotes = creditDebitNotes.filter {
            it.timestamp in startTime..endTime && it.noteType == "CREDIT_NOTE"
        }

        val summary = computeSummary(
            sales = currentPeriodSales,
            purchases = currentPeriodPurchases,
            creditNotes = currentPeriodCreditNotes,
            productCostMap = productCostMap,
            salesAllTime = salesWithItems,
            purchasesAllTime = purchases,
            creditNotesAllTime = creditDebitNotes,
            prevStartTime = prevStartTime,
            prevEndTime = prevEndTime
        )

        val (productRows, categoryRows, billRows) = computeReconciledBreakdowns(
            sales = currentPeriodSales,
            creditNotes = currentPeriodCreditNotes,
            productCostMap = productCostMap
        )

        val expenseRows = computeExpenseBreakdown(currentPeriodPurchases)

        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
        val formattedRange = "${dateFormat.format(Date(startTime))} – ${dateFormat.format(Date(endTime))}"

        return ProfitLossReportData(
            timeframe = timeframe,
            startTime = startTime,
            endTime = endTime,
            formattedDateRange = formattedRange,
            summary = summary,
            products = productRows,
            categories = categoryRows,
            bills = billRows,
            expenseBreakdown = expenseRows,
            totalBillsCount = billRows.size,
            currencySymbol = currencySymbol
        )
    }

    private fun computeSummary(
        sales: List<SaleWithItems>,
        purchases: List<PurchaseEntity>,
        creditNotes: List<CreditDebitNoteEntity>,
        productCostMap: Map<Long, Double>,
        salesAllTime: List<SaleWithItems>,
        purchasesAllTime: List<PurchaseEntity>,
        creditNotesAllTime: List<CreditDebitNoteEntity>,
        prevStartTime: Long,
        prevEndTime: Long
    ): ProfitLossSummary {
        val activeSales = sales.filter { it.sale.status != "CANCELLED" && it.sale.status != "DRAFT" && it.sale.status != "VOIDED" }
        val completedSales = activeSales.filter { it.sale.status != "REFUNDED" }
        val refundedSales = activeSales.filter { it.sale.status == "REFUNDED" }

        val creditNotesByReceipt = creditNotes.groupBy { it.originalReceiptNumber }
        val refundedReceiptNumbers = refundedSales.map { it.sale.receiptNumber }.toSet()

        // 1. REVENUE CALCULATION: Taxable Gross, Taxable Discounts, Taxable Returns
        var totalTaxableGrossSales = 0.0
        var totalTaxableDiscounts = 0.0
        var totalOutputGstCollected = 0.0
        var grossCogs = 0.0
        var totalLinkedReturnCogsReversal = 0.0
        val missingCostProductSet = mutableSetOf<String>()

        for (saleItem in completedSales) {
            val s = saleItem.sale

            var billTaxableBeforeDiscount = 0.0
            var billTaxableDiscount = 0.0
            var billOutputGst = 0.0
            var billGrossCost = 0.0

            if (saleItem.items.isNotEmpty()) {
                for (item in saleItem.items) {
                    val lineTax = computeLineTax(item)
                    billTaxableBeforeDiscount += lineTax.taxableBeforeDiscount
                    billTaxableDiscount += lineTax.taxableDiscount
                    billOutputGst += lineTax.outputGst

                    val effCost = if (item.unitCost > 0.0) item.unitCost else (productCostMap[item.productId] ?: 0.0)
                    val isZeroCostValid = isLegitimateZeroCost(item.productName, item.category, item.unitPrice)
                    if (effCost <= 0.0 && !isZeroCostValid) {
                        missingCostProductSet.add(item.productName)
                    }
                    billGrossCost += (item.quantity * effCost)
                }
            } else {
                // Header-only fallback
                val gst = if (s.totalTax > 0.0) s.totalTax else s.taxAmount
                val taxableAfter = if (s.taxableAmount > 0.0) s.taxableAmount else maxOf(0.0, s.totalAmount - gst)
                billTaxableDiscount = s.discountAmount
                billTaxableBeforeDiscount = taxableAfter + billTaxableDiscount
                billOutputGst = gst
            }

            totalTaxableGrossSales += billTaxableBeforeDiscount
            totalTaxableDiscounts += billTaxableDiscount
            totalOutputGstCollected += billOutputGst
            grossCogs += billGrossCost

            // Linked returns for this bill
            val linkedNotes = creditNotesByReceipt[s.receiptNumber] ?: emptyList()
            val billTaxableReturn = linkedNotes.sumOf { note ->
                val taxAdj = abs(note.totalTaxAdjustment)
                val totalAdj = abs(note.totalAmountAdjustment)
                if (note.taxableAdjustment != 0.0) {
                    abs(note.taxableAdjustment)
                } else if (totalAdj > 0.0) {
                    maxOf(0.0, totalAdj - taxAdj)
                } else 0.0
            }

            val billTaxableNet = maxOf(0.0, billTaxableBeforeDiscount - billTaxableDiscount)
            if (billTaxableNet > 0.001 && billTaxableReturn > 0.001) {
                val reversalRatio = (billTaxableReturn / billTaxableNet).coerceAtMost(1.0)
                totalLinkedReturnCogsReversal += (reversalRatio * billGrossCost)
            }
        }

        // Full bill refunds (Taxable amount reversed)
        val fullRefundsTaxableAmount = refundedSales.sumOf { saleItem ->
            val s = saleItem.sale
            if (saleItem.items.isNotEmpty()) {
                saleItem.items.sumOf { computeLineTax(it).taxableAfterDiscount }
            } else {
                val gst = if (s.totalTax > 0.0) s.totalTax else s.taxAmount
                if (s.taxableAmount > 0.0) s.taxableAmount else maxOf(0.0, s.totalAmount - gst)
            }
        }

        // Standalone or unlinked credit notes in period
        val standaloneCreditNotes = creditNotes.filter { !refundedReceiptNumbers.contains(it.originalReceiptNumber) }
        val standaloneTaxableReturns = standaloneCreditNotes.sumOf { note ->
            val taxAdj = abs(note.totalTaxAdjustment)
            val totalAdj = abs(note.totalAmountAdjustment)
            if (note.taxableAdjustment != 0.0) {
                abs(note.taxableAdjustment)
            } else if (totalAdj > 0.0) {
                maxOf(0.0, totalAdj - taxAdj)
            } else 0.0
        }

        val totalReturnsAndRefunds = fullRefundsTaxableAmount + standaloneTaxableReturns
        val netRevenue = maxOf(0.0, totalTaxableGrossSales - totalTaxableDiscounts - totalReturnsAndRefunds)

        // Net COGS: Deduct return cost reversals
        val netCogs = maxOf(0.0, grossCogs - totalLinkedReturnCogsReversal)

        // 3. GROSS PROFIT = Net Taxable Revenue - Net COGS
        val grossProfit = netRevenue - netCogs

        // 4. OPERATING EXPENSES VS INVENTORY PROCUREMENT
        // Net operating expenses after recoverable ITC deduction
        val operatingExpenses = purchases
            .filter { isOperatingExpense(it) }
            .sumOf { computeEffectiveOperatingExpense(it) }

        val inventoryProcurements = purchases
            .filter { isInventoryProcurement(it) }
            .sumOf { it.totalAmount }

        // 5. NET PROFIT = Gross Profit - Operating Expenses
        val netProfit = grossProfit - operatingExpenses

        val grossMarginPct = if (netRevenue > 0.001) (grossProfit / netRevenue) * 100.0 else 0.0
        val netMarginPct = if (netRevenue > 0.001) (netProfit / netRevenue) * 100.0 else 0.0

        // =====================================================================
        // PREVIOUS PERIOD COMPARISON
        // =====================================================================
        val prevPeriodSales = salesAllTime.filter { it.sale.timestamp in prevStartTime..prevEndTime }
        val prevActiveSales = prevPeriodSales.filter { it.sale.status != "CANCELLED" && it.sale.status != "DRAFT" && it.sale.status != "VOIDED" }
        val prevCompleted = prevActiveSales.filter { it.sale.status != "REFUNDED" }
        val prevRefunded = prevActiveSales.filter { it.sale.status == "REFUNDED" }

        var prevGrossTaxable = 0.0
        var prevTaxableDisc = 0.0
        var prevCogs = 0.0

        for (saleItem in prevCompleted) {
            val s = saleItem.sale
            if (saleItem.items.isNotEmpty()) {
                for (item in saleItem.items) {
                    val lineTax = computeLineTax(item)
                    prevGrossTaxable += lineTax.taxableBeforeDiscount
                    prevTaxableDisc += lineTax.taxableDiscount
                    val effCost = if (item.unitCost > 0.0) item.unitCost else (productCostMap[item.productId] ?: 0.0)
                    prevCogs += (item.quantity * effCost)
                }
            } else {
                val gst = if (s.totalTax > 0.0) s.totalTax else s.taxAmount
                val taxableAfter = if (s.taxableAmount > 0.0) s.taxableAmount else maxOf(0.0, s.totalAmount - gst)
                prevTaxableDisc += s.discountAmount
                prevGrossTaxable += (taxableAfter + s.discountAmount)
            }
        }

        val prevRetTaxable = prevRefunded.sumOf { saleItem ->
            val s = saleItem.sale
            if (saleItem.items.isNotEmpty()) {
                saleItem.items.sumOf { computeLineTax(it).taxableAfterDiscount }
            } else {
                val gst = if (s.totalTax > 0.0) s.totalTax else s.taxAmount
                if (s.taxableAmount > 0.0) s.taxableAmount else maxOf(0.0, s.totalAmount - gst)
            }
        }

        val prevNetRevenue = maxOf(0.0, prevGrossTaxable - prevTaxableDisc - prevRetTaxable)
        val prevGrossProfit = prevNetRevenue - prevCogs

        val prevPurchases = purchasesAllTime.filter {
            it.status != "CANCELLED" && it.status != "DRAFT" && it.invoiceDate in prevStartTime..prevEndTime
        }
        val prevOpex = prevPurchases.filter { isOperatingExpense(it) }.sumOf { computeEffectiveOperatingExpense(it) }
        val prevNetProfit = prevGrossProfit - prevOpex

        val (revenueGrowthPct, hasRevenueGrowth) = computeGrowth(netRevenue, prevNetRevenue)
        val (grossProfitGrowthPct, hasGrossProfitGrowth) = computeGrowth(grossProfit, prevGrossProfit)
        val (netProfitGrowthPct, hasNetProfitGrowth) = computeGrowth(netProfit, prevNetProfit)

        return ProfitLossSummary(
            grossSales = totalTaxableGrossSales,
            totalDiscounts = totalTaxableDiscounts,
            totalReturnsAndRefunds = totalReturnsAndRefunds,
            netRevenue = netRevenue,
            costOfGoodsSold = netCogs,
            grossProfit = grossProfit,
            operatingExpenses = operatingExpenses,
            inventoryProcurements = inventoryProcurements,
            totalExpenses = operatingExpenses,
            netProfit = netProfit,
            grossMarginPct = grossMarginPct,
            netMarginPct = netMarginPct,

            prevNetRevenue = prevNetRevenue,
            prevGrossProfit = prevGrossProfit,
            prevExpenses = prevOpex,
            prevNetProfit = prevNetProfit,
            revenueGrowthPct = revenueGrowthPct,
            hasRevenueGrowth = hasRevenueGrowth,
            grossProfitGrowthPct = grossProfitGrowthPct,
            hasGrossProfitGrowth = hasGrossProfitGrowth,
            netProfitGrowthPct = netProfitGrowthPct,
            hasNetProfitGrowth = hasNetProfitGrowth,

            missingCostProductCount = missingCostProductSet.size,
            missingCostProductNames = missingCostProductSet.toList(),
            isProfitEstimated = missingCostProductSet.isNotEmpty(),
            hasNoRecordedOperatingExpenses = operatingExpenses <= 0.001,
            outputGstCollected = totalOutputGstCollected,
            totalCustomerBillAmount = netRevenue + totalOutputGstCollected
        )
    }

    private fun computeGrowth(current: Double, previous: Double): Pair<Double, Boolean> {
        return when {
            previous > 0.001 -> {
                val pct = ((current - previous) / previous) * 100.0
                Pair(pct, true)
            }
            previous < -0.001 -> {
                val pct = ((current - previous) / abs(previous)) * 100.0
                Pair(pct, true)
            }
            current > 0.001 -> Pair(100.0, true)
            current < -0.001 -> Pair(-100.0, true)
            else -> Pair(0.0, false)
        }
    }

    /**
     * Computes drill-downs for Products, Categories, and Bills with strict mathematical reconciliation:
     * sum(products.revenue) == netRevenue (Taxable)
     * sum(products.totalCost) == costOfGoodsSold
     * sum(products.grossProfit) == grossProfit
     */
    private fun computeReconciledBreakdowns(
        sales: List<SaleWithItems>,
        creditNotes: List<CreditDebitNoteEntity>,
        productCostMap: Map<Long, Double>
    ): Triple<List<ProductProfitItem>, List<CategoryProfitItem>, List<BillProfitItem>> {
        val completedSales = sales.filter { it.sale.status != "CANCELLED" && it.sale.status != "DRAFT" && it.sale.status != "REFUNDED" && it.sale.status != "VOIDED" }
        val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())

        val creditNotesByReceipt = creditNotes.groupBy { it.originalReceiptNumber }

        data class ProductAcc(
            val productId: Long,
            val productName: String,
            val category: String,
            var unitsSold: Int = 0,
            var returnedUnits: Int = 0,
            var grossTaxableRevenue: Double = 0.0,
            var discountAllocated: Double = 0.0,
            var returnAllocated: Double = 0.0,
            var unitCost: Double = 0.0,
            var grossCost: Double = 0.0,
            var costReversal: Double = 0.0,
            var hasMissingCost: Boolean = false,
            var isLegitimateZeroCost: Boolean = false,
            val billIds: MutableSet<Long> = mutableSetOf(),
            var outputTaxAllocated: Double = 0.0
        )

        val productMap = mutableMapOf<Long, ProductAcc>()
        val billRows = mutableListOf<BillProfitItem>()

        for (saleItem in completedSales) {
            val s = saleItem.sale
            val rawNum = s.receiptNumber
            val cleanNum = if (rawNum.startsWith("REC-") || rawNum.startsWith("INV-")) {
                rawNum.substringAfterLast("-")
            } else {
                rawNum
            }

            var billTaxableBeforeDiscount = 0.0
            var billTaxableDiscount = 0.0
            var billOutputGst = 0.0
            var billGrossCost = 0.0
            var billMissingCost = false

            // Process line items with canonical tax breakdowns
            val lineBreakdowns = mutableListOf<Pair<SaleItemEntity, LineTaxBreakdown>>()

            if (saleItem.items.isNotEmpty()) {
                for (item in saleItem.items) {
                    val lineTax = computeLineTax(item)
                    lineBreakdowns.add(Pair(item, lineTax))

                    billTaxableBeforeDiscount += lineTax.taxableBeforeDiscount
                    billTaxableDiscount += lineTax.taxableDiscount
                    billOutputGst += lineTax.outputGst

                    val effCost = if (item.unitCost > 0.0) item.unitCost else (productCostMap[item.productId] ?: 0.0)
                    val isZeroCostValid = isLegitimateZeroCost(item.productName, item.category, item.unitPrice)
                    if (effCost <= 0.0 && !isZeroCostValid) billMissingCost = true
                    billGrossCost += (item.quantity * effCost)
                }
            } else {
                val gst = if (s.totalTax > 0.0) s.totalTax else s.taxAmount
                val taxableAfter = if (s.taxableAmount > 0.0) s.taxableAmount else maxOf(0.0, s.totalAmount - gst)
                billTaxableDiscount = s.discountAmount
                billTaxableBeforeDiscount = taxableAfter + billTaxableDiscount
                billOutputGst = gst
            }

            // Linked credit notes
            val linkedNotes = creditNotesByReceipt[s.receiptNumber] ?: emptyList()
            val billTaxableReturn = linkedNotes.sumOf { note ->
                val taxAdj = abs(note.totalTaxAdjustment)
                val totalAdj = abs(note.totalAmountAdjustment)
                if (note.taxableAdjustment != 0.0) {
                    abs(note.taxableAdjustment)
                } else if (totalAdj > 0.0) {
                    maxOf(0.0, totalAdj - taxAdj)
                } else 0.0
            }

            val billTaxableNet = maxOf(0.0, billTaxableBeforeDiscount - billTaxableDiscount)
            val billNetRevenue = maxOf(0.0, billTaxableNet - billTaxableReturn)

            // Proportional cost reversal for bill return
            val billReturnCostReversal = if (billTaxableNet > 0.001 && billTaxableReturn > 0.001) {
                val ratio = (billTaxableReturn / billTaxableNet).coerceAtMost(1.0)
                ratio * billGrossCost
            } else 0.0

            val billNetCost = maxOf(0.0, billGrossCost - billReturnCostReversal)
            val billGrossProfit = billNetRevenue - billNetCost
            val billMargin = if (billNetRevenue > 0.001) (billGrossProfit / billNetRevenue) * 100.0 else 0.0

            for ((item, lineTax) in lineBreakdowns) {
                val effCost = if (item.unitCost > 0.0) item.unitCost else (productCostMap[item.productId] ?: 0.0)
                val isZeroCostValid = isLegitimateZeroCost(item.productName, item.category, item.unitPrice)

                val itemGrossTaxable = lineTax.taxableBeforeDiscount
                val itemTaxableDiscount = lineTax.taxableDiscount
                val itemNetTaxableBeforeReturn = lineTax.taxableAfterDiscount

                val itemReturnProportion = if (billTaxableNet > 0.001) itemNetTaxableBeforeReturn / billTaxableNet else 0.0
                val itemTaxableReturn = billTaxableReturn * itemReturnProportion

                val itemReturnedUnits = if (itemNetTaxableBeforeReturn > 0.001 && itemTaxableReturn > 0.001) {
                    ((itemTaxableReturn / itemNetTaxableBeforeReturn) * item.quantity).toInt()
                } else 0

                val itemCostReversal = if (itemNetTaxableBeforeReturn > 0.001 && itemTaxableReturn > 0.001) {
                    (itemTaxableReturn / itemNetTaxableBeforeReturn) * (item.quantity * effCost)
                } else 0.0

                val acc = productMap.getOrPut(item.productId) {
                    ProductAcc(
                        productId = item.productId,
                        productName = item.productName,
                        category = item.category.ifBlank { "General" },
                        unitCost = effCost,
                        hasMissingCost = effCost <= 0.0 && !isZeroCostValid,
                        isLegitimateZeroCost = isZeroCostValid
                    )
                }

                if (effCost <= 0.0 && !isZeroCostValid) acc.hasMissingCost = true
                if (effCost > 0.0 && acc.unitCost <= 0.0) acc.unitCost = effCost

                acc.unitsSold += item.quantity
                acc.returnedUnits += itemReturnedUnits
                acc.grossTaxableRevenue += itemGrossTaxable
                acc.discountAllocated += itemTaxableDiscount
                acc.returnAllocated += itemTaxableReturn
                acc.grossCost += (item.quantity * effCost)
                acc.costReversal += itemCostReversal
                acc.outputTaxAllocated += lineTax.outputGst
                acc.billIds.add(s.id)
            }

            val customerDisplay = when {
                s.customerName.isNotBlank() && !s.customerName.equals("Walk-in Customer", ignoreCase = true) -> s.customerName
                else -> "Walk-in"
            }

            billRows.add(
                BillProfitItem(
                    billId = s.id,
                    billNumber = cleanNum,
                    timestamp = s.timestamp,
                    formattedTime = timeFormat.format(Date(s.timestamp)),
                    customerName = customerDisplay,
                    cashierName = s.cashierName.ifBlank { "Admin" },
                    paymentMethod = s.paymentMethod,
                    grossSubtotal = billTaxableBeforeDiscount,
                    discountAmount = billTaxableDiscount,
                    returnAmount = billTaxableReturn,
                    totalRevenue = billNetRevenue,
                    totalCost = billNetCost,
                    grossProfit = billGrossProfit,
                    marginPct = billMargin,
                    hasMissingCost = billMissingCost,
                    originalSaleWithItems = saleItem,
                    outputTax = billOutputGst,
                    finalBillAmount = billNetRevenue + billOutputGst
                )
            )
        }

        // Finalize Product rows
        val productRows = productMap.values.map { acc ->
            val netRevenue = maxOf(0.0, acc.grossTaxableRevenue - acc.discountAllocated - acc.returnAllocated)
            val netCost = maxOf(0.0, acc.grossCost - acc.costReversal)
            val netUnits = maxOf(0, acc.unitsSold - acc.returnedUnits)
            val grossProfit = netRevenue - netCost
            val margin = if (netRevenue > 0.001) (grossProfit / netRevenue) * 100.0 else 0.0

            ProductProfitItem(
                productId = acc.productId,
                productName = acc.productName,
                category = acc.category,
                unitsSold = netUnits,
                grossRevenue = acc.grossTaxableRevenue,
                discountAllocated = acc.discountAllocated,
                returnAllocated = acc.returnAllocated,
                revenue = netRevenue,
                unitCost = acc.unitCost,
                totalCost = netCost,
                grossProfit = grossProfit,
                marginPct = margin,
                isCostMissing = acc.hasMissingCost,
                isLegitimateZeroCost = acc.isLegitimateZeroCost,
                billIds = acc.billIds.toList(),
                outputTaxAllocated = acc.outputTaxAllocated
            )
        }.sortedByDescending { it.grossProfit }

        // Finalize Category rows
        val categoryRows = productRows.groupBy { it.category }
            .map { (catName, items) ->
                val revenue = items.sumOf { it.revenue }
                val cost = items.sumOf { it.totalCost }
                val grossProfit = revenue - cost
                val margin = if (revenue > 0.001) (grossProfit / revenue) * 100.0 else 0.0
                val missing = items.any { it.isCostMissing }
                val outputTax = items.sumOf { it.outputTaxAllocated }

                CategoryProfitItem(
                    categoryName = catName,
                    productCount = items.size,
                    unitsSold = items.sumOf { it.unitsSold },
                    revenue = revenue,
                    totalCost = cost,
                    grossProfit = grossProfit,
                    marginPct = margin,
                    hasMissingCosts = missing,
                    outputTaxAllocated = outputTax
                )
            }.sortedByDescending { it.grossProfit }

        return Triple(productRows, categoryRows, billRows.sortedByDescending { it.timestamp })
    }

    private fun computeExpenseBreakdown(purchases: List<PurchaseEntity>): List<ExpenseBreakdownItem> {
        val total = purchases.sumOf { it.totalAmount }

        return purchases.groupBy { it.supplierName.ifBlank { "General Expense" } }
            .map { (supplier, list) ->
                val amount = list.sumOf { it.totalAmount }
                val isInv = list.all { isInventoryProcurement(it) }
                val pct = if (total > 0.001) (amount / total) * 100.0 else 0.0
                ExpenseBreakdownItem(
                    categoryName = supplier,
                    totalAmount = amount,
                    expenseCount = list.size,
                    percentageOfTotal = pct,
                    isInventoryProcurement = isInv
                )
            }.sortedByDescending { it.totalAmount }
    }

    private fun Double.ifZero(other: Double): Double = if (this != 0.0) this else other

    // =========================================================================
    // SORTING UTILITIES
    // =========================================================================
    fun sortProducts(
        items: List<ProductProfitItem>,
        sort: ProfitLossSortOption
    ): List<ProductProfitItem> {
        return when (sort) {
            ProfitLossSortOption.PROFIT_HIGH -> items.sortedByDescending { it.grossProfit }
            ProfitLossSortOption.PROFIT_LOW -> items.sortedBy { it.grossProfit }
            ProfitLossSortOption.REVENUE_HIGH -> items.sortedByDescending { it.revenue }
            ProfitLossSortOption.MARGIN_HIGH -> items.sortedByDescending { it.marginPct }
            ProfitLossSortOption.QUANTITY_HIGH -> items.sortedByDescending { it.unitsSold }
            ProfitLossSortOption.COST_HIGH -> items.sortedByDescending { it.totalCost }
        }
    }

    fun sortCategories(
        items: List<CategoryProfitItem>,
        sort: ProfitLossSortOption
    ): List<CategoryProfitItem> {
        return when (sort) {
            ProfitLossSortOption.PROFIT_HIGH -> items.sortedByDescending { it.grossProfit }
            ProfitLossSortOption.PROFIT_LOW -> items.sortedBy { it.grossProfit }
            ProfitLossSortOption.REVENUE_HIGH -> items.sortedByDescending { it.revenue }
            ProfitLossSortOption.MARGIN_HIGH -> items.sortedByDescending { it.marginPct }
            ProfitLossSortOption.QUANTITY_HIGH -> items.sortedByDescending { it.unitsSold }
            ProfitLossSortOption.COST_HIGH -> items.sortedByDescending { it.totalCost }
        }
    }

    fun sortBills(
        items: List<BillProfitItem>,
        sort: ProfitLossSortOption
    ): List<BillProfitItem> {
        return when (sort) {
            ProfitLossSortOption.PROFIT_HIGH -> items.sortedByDescending { it.grossProfit }
            ProfitLossSortOption.PROFIT_LOW -> items.sortedBy { it.grossProfit }
            ProfitLossSortOption.REVENUE_HIGH -> items.sortedByDescending { it.totalRevenue }
            ProfitLossSortOption.MARGIN_HIGH -> items.sortedByDescending { it.marginPct }
            ProfitLossSortOption.QUANTITY_HIGH -> items.sortedByDescending { it.grossSubtotal }
            ProfitLossSortOption.COST_HIGH -> items.sortedByDescending { it.totalCost }
        }
    }
}
