package com.example.data.repository

import com.example.data.model.InvoiceReturnState
import com.example.data.model.RefundRecordEntity
import com.example.data.model.RefundSettlementStatus
import com.example.data.model.ReturnItemCondition
import com.example.data.model.ReturnReasonOption
import com.example.data.model.SaleEntity
import com.example.data.model.SaleItemEntity
import com.example.data.model.SaleWithItems
import com.example.data.model.SalesReturnWithItems
import com.example.data.model.StockDisposition
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.round

/**
 * Pure, deterministic accounting and validation engine for Customer Returns & Refunds.
 *
 * Accounting invariants enforced:
 * 1. Original invoice totals and sold quantities are NEVER overwritten.
 * 2. Return consideration is computed strictly from original [SaleEntity] and [SaleItemEntity]
 *    snapshots — never from today's product price.
 * 3. Both item-level discounts and proportional bill-level discounts are allocated accurately
 *    across partial and multiple returns, preventing over-refunding.
 * 4. GST/tax adjustments follow original line pricingMode (INCLUSIVE vs EXCLUSIVE) and taxRate,
 *    or fall back proportionally to bill-level taxAmount on legacy bills.
 * 5. Cumulative returns across multiple events are capped against the invoice's net payable total
 *    so rounding can never cause cumulative returns to exceed original paid consideration.
 */
object ReturnsRefundsEngine {

    private const val EPS = 0.005

    data class ReturnLineRequest(
        val saleItem: SaleItemEntity,
        val returnQuantity: Double,
        val unit: String = "pcs",
        val reason: ReturnReasonOption,
        val condition: ReturnItemCondition,
        val stockDisposition: StockDisposition
    )

    data class ComputedReturnLine(
        val saleItem: SaleItemEntity,
        val unit: String,
        val returnQuantity: Double,
        val grossAmount: Double,
        val itemDiscountAllocated: Double,
        val billDiscountAllocated: Double,
        val taxableAdjustment: Double,
        val taxAdjustment: Double,
        val lineReturnValue: Double,
        val reason: ReturnReasonOption,
        val condition: ReturnItemCondition,
        val stockDisposition: StockDisposition
    )

    data class ComputedReturnSummary(
        val lines: List<ComputedReturnLine>,
        val subtotalReturned: Double,
        val itemDiscountAdjustment: Double,
        val billDiscountAdjustment: Double,
        val taxableAdjustment: Double,
        val taxAdjustment: Double,
        val totalReturnValue: Double,
        val totalReturnedUnits: Double,
        val defectiveUnits: Double
    )

    data class InvoiceReturnSummary(
        val saleId: Long,
        val originalTotal: Double,
        val originalUnitsSold: Double,
        val returnedUnits: Double,
        val returnedValue: Double,
        val netSalesEffect: Double,
        val returnState: InvoiceReturnState,
        val approvedRefundTotal: Double,
        val paidRefundTotal: Double,
        val pendingRefundTotal: Double,
        val returns: List<SalesReturnWithItems>,
        val refunds: List<RefundRecordEntity>
    ) {
        val hasReturns: Boolean get() = returns.isNotEmpty()
        val hasRefunds: Boolean get() = refunds.isNotEmpty()
        val remainingRefundableAmount: Double get() = round2((originalTotal - approvedRefundTotal).coerceAtLeast(0.0))
    }

    data class ReturnsTabMetrics(
        val totalReturnValue: Double,
        val returnTransactions: Int,
        val billsAffected: Int,
        val unitsReturned: Double,
        val defectiveUnits: Double,
        val restockedUnits: Double,
        val quarantineUnits: Double
    )

    data class RefundsTabMetrics(
        val refundsPaid: Double,
        val refundsPending: Double,
        val refundTransactions: Int,
        val billsRefunded: Int,
        val paymentReversals: Int,
        val cashRefundsPaid: Double,
        val upiBankRefundsPaid: Double
    )

    sealed class QuantityCheckResult {
        data class Valid(val quantity: Double) : QuantityCheckResult()
        data class Invalid(val errorMessage: String) : QuantityCheckResult()
    }

    fun isFractionalUnit(unit: String): Boolean {
        val u = unit.trim().lowercase(Locale.US)
        return u in setOf("kg", "kgs", "g", "gm", "gms", "gram", "grams", "l", "lt", "ltr", "litre", "liter", "ml", "m", "mtr", "meter")
    }

    fun validateReturnQuantity(
        rawInput: String,
        unit: String,
        remainingQty: Double
    ): QuantityCheckResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty() || trimmed == "0" || trimmed == "0.0") {
            return QuantityCheckResult.Valid(0.0)
        }
        if (trimmed.startsWith("-")) {
            return QuantityCheckResult.Invalid("Return quantity cannot be negative")
        }
        val allowFraction = isFractionalUnit(unit)
        if (!allowFraction && trimmed.contains(".")) {
            return QuantityCheckResult.Invalid("Whole numbers only for ${unit.ifBlank { "pcs" }}")
        }
        val parsed = trimmed.toDoubleOrNull()
            ?: return QuantityCheckResult.Invalid("Enter a valid quantity")
        if (parsed < 0.0) {
            return QuantityCheckResult.Invalid("Return quantity cannot be negative")
        }
        if (!allowFraction && abs(parsed - floor(parsed)) > 1e-6) {
            return QuantityCheckResult.Invalid("Whole numbers only for ${unit.ifBlank { "pcs" }}")
        }
        if (parsed > remainingQty + 1e-6) {
            val formattedMax = formatQty(remainingQty)
            return QuantityCheckResult.Invalid("Cannot return more than available ($formattedMax)")
        }
        return QuantityCheckResult.Valid(if (allowFraction) round3(parsed) else floor(parsed))
    }

    /**
     * Computes exact return valuation from the original [SaleWithItems] snapshot and any prior
     * committed returns on the same bill.
     */
    fun calculateReturn(
        saleWithItems: SaleWithItems,
        priorReturns: List<SalesReturnWithItems>,
        requests: List<ReturnLineRequest>
    ): ComputedReturnSummary {
        val sale = saleWithItems.sale
        val allItems = saleWithItems.items
        val activeRequests = requests.filter { it.returnQuantity > 1e-6 }
        if (activeRequests.isEmpty()) {
            return ComputedReturnSummary(
                lines = emptyList(),
                subtotalReturned = 0.0,
                itemDiscountAdjustment = 0.0,
                billDiscountAdjustment = 0.0,
                taxableAdjustment = 0.0,
                taxAdjustment = 0.0,
                totalReturnValue = 0.0,
                totalReturnedUnits = 0.0,
                defectiveUnits = 0.0
            )
        }

        // Compute each original line's net pre-bill-discount basis so bill-level discount allocates proportionally
        val lineBaseMap: Map<Long, Double> = allItems.associate { item ->
            val gross = item.unitPrice * item.quantity
            val afterItemDisc = (gross - item.itemDiscount).coerceAtLeast(0.0)
            item.id to afterItemDisc
        }
        val totalBasisAfterItemDiscount = lineBaseMap.values.sum()

        // Total bill-level discount: guard against double-counting if SaleEntity.discountAmount includes item discounts
        val sumItemDiscounts = allItems.sumOf { it.itemDiscount }
        val effectiveBillDiscount = when {
            sale.discountAmount <= 0.0 -> 0.0
            sumItemDiscounts > 0.0 && sale.discountAmount >= sumItemDiscounts - EPS ->
                (sale.discountAmount - sumItemDiscounts).coerceAtLeast(0.0)
            else -> sale.discountAmount
        }

        // Bill-level tax fallback ratio for legacy bills where line-level tax fields weren't populated
        val hasLineLevelTax = allItems.any { it.totalTax > 0.0 || it.taxRate > 0.0 }
        val billNetBeforeTax = (totalBasisAfterItemDiscount - effectiveBillDiscount).coerceAtLeast(0.0)

        val computedLines = activeRequests.map { req ->
            val item = req.saleItem
            val origQty = item.quantity.toDouble().coerceAtLeast(1.0)
            val qtyRatio = (req.returnQuantity / origQty).coerceIn(0.0, 1.0)

            val grossForReturned = round2(item.unitPrice * req.returnQuantity)
            val itemDiscAllocated = round2(item.itemDiscount * qtyRatio)
            val lineNetAfterItemDisc = (grossForReturned - itemDiscAllocated).coerceAtLeast(0.0)

            // Allocate bill-level discount proportionally by original line share
            val origLineShare = if (totalBasisAfterItemDiscount > 0.0) {
                (lineBaseMap[item.id] ?: 0.0) / totalBasisAfterItemDiscount
            } else 0.0
            val origLineBillDiscount = effectiveBillDiscount * origLineShare
            val billDiscAllocated = round2(origLineBillDiscount * qtyRatio)

            val considerationAfterDiscounts = (lineNetAfterItemDisc - billDiscAllocated).coerceAtLeast(0.0)

            val (taxableAdj, taxAdj, lineTotal) = if (hasLineLevelTax) {
                if (item.totalTax > 0.0 && billDiscAllocated <= EPS) {
                    // Use exact stored line snapshot scaled by return qty ratio
                    val tAdj = round2(item.totalTax * qtyRatio)
                    val baseAdj = if (item.taxableAmount > 0.0) {
                        round2(item.taxableAmount * qtyRatio)
                    } else {
                        round2((considerationAfterDiscounts - tAdj).coerceAtLeast(0.0))
                    }
                    val total = if (item.lineTotal > 0.0) {
                        round2(item.lineTotal * qtyRatio)
                    } else {
                        round2(baseAdj + tAdj)
                    }
                    Triple(baseAdj, tAdj, total)
                } else if (item.taxRate > 0.0) {
                    val isInclusive = item.pricingMode.equals("INCLUSIVE", ignoreCase = true)
                    val rate = item.taxRate / 100.0
                    if (isInclusive) {
                        val taxable = round2(considerationAfterDiscounts / (1.0 + rate))
                        val tax = round2(considerationAfterDiscounts - taxable)
                        Triple(taxable, tax, round2(considerationAfterDiscounts))
                    } else {
                        val taxable = round2(considerationAfterDiscounts)
                        val tax = round2(taxable * rate)
                        Triple(taxable, tax, round2(taxable + tax))
                    }
                } else {
                    Triple(round2(considerationAfterDiscounts), 0.0, round2(considerationAfterDiscounts))
                }
            } else {
                // Legacy bill-level tax calculation
                val billTax = maxOf(sale.totalTax, sale.taxAmount)
                if (billTax > 0.0 && billNetBeforeTax > 0.0) {
                    val isExclusiveBill = abs((billNetBeforeTax + billTax) - sale.totalAmount) <= 0.5
                    if (isExclusiveBill) {
                        val taxShare = round2(billTax * (considerationAfterDiscounts / billNetBeforeTax))
                        Triple(round2(considerationAfterDiscounts), taxShare, round2(considerationAfterDiscounts + taxShare))
                    } else {
                        val taxShare = round2(billTax * (considerationAfterDiscounts / sale.totalAmount.coerceAtLeast(1.0)))
                        Triple(round2((considerationAfterDiscounts - taxShare).coerceAtLeast(0.0)), taxShare, round2(considerationAfterDiscounts))
                    }
                } else {
                    Triple(round2(considerationAfterDiscounts), 0.0, round2(considerationAfterDiscounts))
                }
            }

            ComputedReturnLine(
                saleItem = item,
                unit = req.unit.ifBlank { "pcs" },
                returnQuantity = req.returnQuantity,
                grossAmount = grossForReturned,
                itemDiscountAllocated = itemDiscAllocated,
                billDiscountAllocated = billDiscAllocated,
                taxableAdjustment = taxableAdj,
                taxAdjustment = taxAdj,
                lineReturnValue = lineTotal,
                reason = req.reason,
                condition = req.condition,
                stockDisposition = req.stockDisposition
            )
        }

        val activePriorReturns = priorReturns.filter { it.salesReturn.status != "REVERSED" }
        val previouslyReturnedTotal = activePriorReturns.sumOf { it.salesReturn.totalReturnValue }
        val maxRemainingReturnValue = round2((sale.totalAmount - previouslyReturnedTotal).coerceAtLeast(0.0))

        val rawSubtotal = round2(computedLines.sumOf { it.grossAmount })
        val rawItemDisc = round2(computedLines.sumOf { it.itemDiscountAllocated })
        val rawBillDisc = round2(computedLines.sumOf { it.billDiscountAllocated })
        val rawTaxable = round2(computedLines.sumOf { it.taxableAdjustment })
        val rawTax = round2(computedLines.sumOf { it.taxAdjustment })
        val rawTotal = round2(computedLines.sumOf { it.lineReturnValue })

        // Cap totalReturnValue strictly at remaining invoice total to prevent paise rounding over-refund
        val cappedTotal = rawTotal.coerceAtMost(maxRemainingReturnValue)
        val totalUnits = round3(computedLines.sumOf { it.returnQuantity })
        val defectiveUnits = round3(
            computedLines
                .filter { it.condition == ReturnItemCondition.DEFECTIVE || it.stockDisposition == StockDisposition.NOT_RESTOCKED }
                .sumOf { it.returnQuantity }
        )

        return ComputedReturnSummary(
            lines = computedLines,
            subtotalReturned = rawSubtotal,
            itemDiscountAdjustment = rawItemDisc,
            billDiscountAdjustment = rawBillDisc,
            taxableAdjustment = rawTaxable,
            taxAdjustment = rawTax,
            totalReturnValue = cappedTotal,
            totalReturnedUnits = totalUnits,
            defectiveUnits = defectiveUnits
        )
    }

    /**
     * Derives the non-destructive return & refund summary attached to an original invoice.
     */
    fun buildInvoiceReturnSummary(
        saleWithItems: SaleWithItems,
        allReturnsForSale: List<SalesReturnWithItems>,
        allRefundsForSale: List<RefundRecordEntity>
    ): InvoiceReturnSummary {
        val sale = saleWithItems.sale
        val activeReturns = allReturnsForSale.filter { it.salesReturn.status != "REVERSED" }
        val activeRefunds = allRefundsForSale.filter {
            it.status != RefundSettlementStatus.REVERSED.code &&
                it.status != RefundSettlementStatus.FAILED.code
        }

        val origUnits = saleWithItems.items.sumOf { it.quantity.toDouble() }
        val returnedUnits = round3(activeReturns.sumOf { it.salesReturn.totalReturnedUnits })
        val returnedValue = round2(activeReturns.sumOf { it.salesReturn.totalReturnValue }.coerceAtMost(sale.totalAmount))

        val returnState = when {
            activeReturns.isEmpty() || returnedUnits <= 1e-6 -> InvoiceReturnState.NO_RETURNS
            origUnits > 0.0 && returnedUnits >= origUnits - 1e-6 -> InvoiceReturnState.FULLY_RETURNED
            else -> InvoiceReturnState.PARTIALLY_RETURNED
        }

        val approvedRefund = round2(activeRefunds.sumOf { it.approvedAmount })
        val paidRefund = round2(activeRefunds.sumOf { it.paidAmount })
        val pendingRefund = round2(activeRefunds.sumOf { it.remainingPayable })

        // Net sales effect = original invoice total minus accepted return value (or standalone refund-only adjustments)
        val standaloneRefundReduction = round2(
            activeRefunds.filter { it.returnId == null }.sumOf { it.paidAmount }
        )
        val totalRevenueReduction = (returnedValue + standaloneRefundReduction).coerceAtMost(sale.totalAmount)
        val netSales = round2((sale.totalAmount - totalRevenueReduction).coerceAtLeast(0.0))

        return InvoiceReturnSummary(
            saleId = sale.id,
            originalTotal = sale.totalAmount,
            originalUnitsSold = origUnits,
            returnedUnits = returnedUnits,
            returnedValue = returnedValue,
            netSalesEffect = netSales,
            returnState = returnState,
            approvedRefundTotal = approvedRefund,
            paidRefundTotal = paidRefund,
            pendingRefundTotal = pendingRefund,
            returns = allReturnsForSale,
            refunds = allRefundsForSale
        )
    }

    /**
     * Computes remaining returnable quantity for each line item on a saved bill.
     */
    fun remainingQuantitiesBySaleItem(
        saleWithItems: SaleWithItems,
        priorReturns: List<SalesReturnWithItems>
    ): Map<Long, Double> {
        val returnedByLine = mutableMapOf<Long, Double>()
        priorReturns
            .filter { it.salesReturn.status != "REVERSED" }
            .flatMap { it.items }
            .forEach { line ->
                returnedByLine[line.saleItemId] = (returnedByLine[line.saleItemId] ?: 0.0) + line.returnedQuantity
            }
        return saleWithItems.items.associate { item ->
            val prev = returnedByLine[item.id] ?: 0.0
            item.id to (item.quantity.toDouble() - prev).coerceAtLeast(0.0)
        }
    }

    /**
     * Computes Returns Tab KPI metrics strictly from canonical [SalesReturnWithItems] records.
     */
    fun computeReturnsMetrics(returns: List<SalesReturnWithItems>): ReturnsTabMetrics {
        val active = returns.filter { it.salesReturn.status != "REVERSED" }
        val totalValue = round2(active.sumOf { it.salesReturn.totalReturnValue })
        val billsAffected = active.map { it.salesReturn.saleId }.distinct().size
        val allLines = active.flatMap { it.items }
        val totalUnits = round3(allLines.sumOf { it.returnedQuantity })
        val defectiveUnits = round3(
            allLines.filter {
                it.itemCondition == ReturnItemCondition.DEFECTIVE.code ||
                    it.stockDisposition == StockDisposition.NOT_RESTOCKED.code
            }.sumOf { it.returnedQuantity }
        )
        val restockedUnits = round3(
            allLines.filter { it.stockDisposition == StockDisposition.RESTOCKED.code }.sumOf { it.returnedQuantity }
        )
        val quarantineUnits = round3(
            allLines.filter { it.stockDisposition == StockDisposition.QUARANTINE.code }.sumOf { it.returnedQuantity }
        )
        return ReturnsTabMetrics(
            totalReturnValue = totalValue,
            returnTransactions = active.size,
            billsAffected = billsAffected,
            unitsReturned = totalUnits,
            defectiveUnits = defectiveUnits,
            restockedUnits = restockedUnits,
            quarantineUnits = quarantineUnits
        )
    }

    /**
     * Computes Refunds Tab KPI metrics strictly from canonical [RefundRecordEntity] records.
     */
    fun computeRefundsMetrics(refunds: List<RefundRecordEntity>): RefundsTabMetrics {
        val valid = refunds.filter {
            it.status != RefundSettlementStatus.REVERSED.code &&
                it.status != RefundSettlementStatus.FAILED.code
        }
        val paidTotal = round2(valid.sumOf { it.paidAmount })
        val pendingTotal = round2(valid.sumOf { it.remainingPayable })
        val billsRefunded = valid.map { it.saleId }.distinct().size
        val reversals = refunds.count { it.isPaymentReversal || it.status == RefundSettlementStatus.REVERSED.code }
        val cashPaid = round2(valid.filter { it.method.equals("CASH", ignoreCase = true) }.sumOf { it.paidAmount })
        val upiBankPaid = round2(
            valid.filter {
                it.method.contains("UPI", ignoreCase = true) ||
                    it.method.contains("BANK", ignoreCase = true) ||
                    it.method.contains("CARD", ignoreCase = true)
            }.sumOf { it.paidAmount }
        )
        return RefundsTabMetrics(
            refundsPaid = paidTotal,
            refundsPending = pendingTotal,
            refundTransactions = valid.size,
            billsRefunded = billsRefunded,
            paymentReversals = reversals,
            cashRefundsPaid = cashPaid,
            upiBankRefundsPaid = upiBankPaid
        )
    }

    /**
     * Generates clean human-readable unique references such as RET-266-01 / REF-266-01.
     */
    fun formatReturnReference(receiptNumber: String, sequenceForBill: Int): String {
        val billToken = extractBillToken(receiptNumber)
        return "RET-$billToken-${String.format(Locale.US, "%02d", sequenceForBill.coerceAtLeast(1))}"
    }

    fun formatRefundReference(receiptNumber: String, sequenceForBill: Int): String {
        val billToken = extractBillToken(receiptNumber)
        return "REF-$billToken-${String.format(Locale.US, "%02d", sequenceForBill.coerceAtLeast(1))}"
    }

    fun extractBillToken(receiptNumber: String): String {
        val cleaned = receiptNumber.trim()
            .removePrefix("INV-2026-")
            .removePrefix("INV-2025-")
            .removePrefix("INV-")
            .removePrefix("REC-")
            .removePrefix("#")
            .replace(Regex("[^A-Za-z0-9]"), "")
        return cleaned.ifBlank { "BILL" }.takeLast(8)
    }

    fun formatQty(qty: Double): String {
        return if (abs(qty - floor(qty)) < 1e-4) {
            qty.toInt().toString()
        } else {
            String.format(Locale.US, "%.2f", qty).trimEnd('0').trimEnd('.')
        }
    }

    fun formatMoney(amount: Double, currencySymbol: String = "₹"): String {
        return "$currencySymbol${String.format(Locale.US, "%,.2f", amount)}"
    }

    fun round2(value: Double): Double = round(value * 100.0) / 100.0
    fun round3(value: Double): Double = round(value * 1000.0) / 1000.0
}
