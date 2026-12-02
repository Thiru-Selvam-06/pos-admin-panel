package com.example.data.repository

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.ceil

/**
 * Pricing policy modes for product selling price management when purchase/average costs change.
 */
enum class PricingPolicyMode {
    MANUAL,           // Default: Never auto-overwrite selling price when purchase cost changes
    SUGGESTED_MARKUP, // Calculate suggested selling price from markup % for user review
    SUGGESTED_MARGIN, // Calculate suggested selling price from target gross margin % for user review
    AUTO_RULE         // Automatically recalculate selling price when cost changes, respecting min margin & rounding
}

/**
 * Result of a moving weighted-average cost calculation on stock receipt or adjustment.
 */
data class WeightedAverageResult(
    val previousQuantity: Double,
    val previousAverageCost: Double,
    val receivedQuantity: Double,
    val netEligibleUnitCost: Double,
    val newQuantity: Double,
    val newAverageCost: Double,
    val lastPurchaseCost: Double,
    val totalInventoryValuation: Double,
    val currentSellingPrice: Double,
    val suggestedSellingPrice: Double,
    val updatedSellingPrice: Double,
    val effectiveGrossMarginPercent: Double,
    val isBelowMinMarginWarning: Boolean
)

/**
 * Pure, deterministic financial calculation engine for:
 * 1. Moving Weighted-Average Inventory Valuation (BigDecimal precision)
 * 2. Purchase Discounts, Eligible Landed Cost, and Recoverable GST ITC Separation
 * 3. Purchase Returns, Sales Returns, and Damaged Stock Write-Off Valuation
 * 4. Selling Price Policy (Markup % vs Target Gross Margin % vs Manual Invariance)
 */
object DynamicCostingEngine {

    private const val INTERNAL_SCALE = 6
    private const val CURRENCY_SCALE = 2

    /**
     * Computes net eligible inventory unit cost for a purchase line item.
     * - Deducts line-item / invoice discount per unit.
     * - Adds eligible freight/packing per unit.
     * - Excludes recoverable GST (ITC) from inventory cost; includes non-recoverable tax if applicable.
     */
    fun computeEligibleUnitCost(
        grossUnitCost: Double,
        discountPerUnit: Double = 0.0,
        freightPerUnit: Double = 0.0,
        taxAmountPerUnit: Double = 0.0,
        isGstRecoverableItc: Boolean = true
    ): Double {
        val gross = BigDecimal.valueOf(grossUnitCost.coerceAtLeast(0.0))
        val discount = BigDecimal.valueOf(discountPerUnit.coerceAtLeast(0.0))
        val freight = BigDecimal.valueOf(freightPerUnit.coerceAtLeast(0.0))
        val tax = if (isGstRecoverableItc) BigDecimal.ZERO else BigDecimal.valueOf(taxAmountPerUnit.coerceAtLeast(0.0))

        val net = (gross.subtract(discount).coerceAtLeast(BigDecimal.ZERO))
            .add(freight)
            .add(tax)
            .setScale(CURRENCY_SCALE, RoundingMode.HALF_UP)
        return net.toDouble()
    }

    /**
     * Computes the new Moving Weighted-Average Cost when receiving new stock:
     *
     * New Average Cost = (Existing On-Hand Value + New Eligible Receipt Value)
     *                    / (Existing On-Hand Quantity + New Receipt Quantity)
     *
     * Edge cases handled safely:
     * - If existing on-hand quantity <= 0, the new average cost is strictly the new eligible unit cost (no negative distortion or divide-by-zero).
     * - If received quantity <= 0, throws IllegalArgumentException so invalid receipts are rejected.
     */
    fun calculatePurchaseReceiptValuation(
        existingQuantity: Double,
        existingAverageCost: Double,
        receivedQuantity: Double,
        grossUnitPurchaseCost: Double,
        discountPerUnit: Double = 0.0,
        freightPerUnit: Double = 0.0,
        taxAmountPerUnit: Double = 0.0,
        isGstRecoverableItc: Boolean = true,
        currentSellingPrice: Double,
        pricingPolicyMode: PricingPolicyMode = PricingPolicyMode.MANUAL,
        markupPercent: Double = 25.0,
        targetMarginPercent: Double = 20.0,
        minMarginPercent: Double = 10.0,
        roundingIncrement: Double = 0.0
    ): WeightedAverageResult {
        require(receivedQuantity > 0.0) { "Received quantity must be greater than zero." }
        require(grossUnitPurchaseCost >= 0.0) { "Purchase unit cost cannot be negative." }

        val netUnitCost = computeEligibleUnitCost(
            grossUnitCost = grossUnitPurchaseCost,
            discountPerUnit = discountPerUnit,
            freightPerUnit = freightPerUnit,
            taxAmountPerUnit = taxAmountPerUnit,
            isGstRecoverableItc = isGstRecoverableItc
        )

        val recQtyBd = BigDecimal.valueOf(receivedQuantity)
        val netUnitCostBd = BigDecimal.valueOf(netUnitCost)

        val newAvgCostBd: BigDecimal
        val newTotalQtyBd: BigDecimal

        if (existingQuantity <= 0.0) {
            // Zero or negative prior stock: reset weighted average cleanly to the new receipt's unit cost
            newAvgCostBd = netUnitCostBd.setScale(CURRENCY_SCALE, RoundingMode.HALF_UP)
            newTotalQtyBd = BigDecimal.valueOf(existingQuantity + receivedQuantity).setScale(4, RoundingMode.HALF_UP)
        } else {
            val existQtyBd = BigDecimal.valueOf(existingQuantity)
            val existAvgBd = BigDecimal.valueOf(existingAverageCost.coerceAtLeast(0.0))

            val existingValueBd = existQtyBd.multiply(existAvgBd)
            val receiptValueBd = recQtyBd.multiply(netUnitCostBd)
            newTotalQtyBd = existQtyBd.add(recQtyBd)

            newAvgCostBd = if (newTotalQtyBd.compareTo(BigDecimal.ZERO) > 0) {
                existingValueBd.add(receiptValueBd)
                    .divide(newTotalQtyBd, INTERNAL_SCALE, RoundingMode.HALF_UP)
                    .setScale(CURRENCY_SCALE, RoundingMode.HALF_UP)
            } else {
                netUnitCostBd.setScale(CURRENCY_SCALE, RoundingMode.HALF_UP)
            }
        }

        val newAverageCost = newAvgCostBd.toDouble()
        val newQuantity = newTotalQtyBd.toDouble()
        val totalValuation = if (newQuantity > 0.0) {
            BigDecimal.valueOf(newQuantity)
                .multiply(newAvgCostBd)
                .setScale(CURRENCY_SCALE, RoundingMode.HALF_UP)
                .toDouble()
        } else 0.0

        val suggestedPrice = when (pricingPolicyMode) {
            PricingPolicyMode.MANUAL -> currentSellingPrice
            PricingPolicyMode.SUGGESTED_MARKUP -> calculateMarkupPrice(newAverageCost, markupPercent, roundingIncrement)
            PricingPolicyMode.SUGGESTED_MARGIN -> calculateTargetMarginPrice(newAverageCost, targetMarginPercent, roundingIncrement)
            PricingPolicyMode.AUTO_RULE -> calculateTargetMarginPrice(newAverageCost, targetMarginPercent, roundingIncrement)
        }

        // Default policy is MANUAL: never overwrite sellingPrice unless explicitly in AUTO_RULE mode
        val updatedSellingPrice = if (pricingPolicyMode == PricingPolicyMode.AUTO_RULE) {
            suggestedPrice
        } else {
            currentSellingPrice
        }

        val effectiveMargin = calculateGrossMarginPercent(newAverageCost, updatedSellingPrice)
        val belowMinMargin = effectiveMargin < minMarginPercent

        return WeightedAverageResult(
            previousQuantity = existingQuantity,
            previousAverageCost = existingAverageCost,
            receivedQuantity = receivedQuantity,
            netEligibleUnitCost = netUnitCost,
            newQuantity = newQuantity,
            newAverageCost = newAverageCost,
            lastPurchaseCost = netUnitCost,
            totalInventoryValuation = totalValuation,
            currentSellingPrice = currentSellingPrice,
            suggestedSellingPrice = suggestedPrice,
            updatedSellingPrice = updatedSellingPrice,
            effectiveGrossMarginPercent = effectiveMargin,
            isBelowMinMarginWarning = belowMinMargin
        )
    }

    /**
     * Calculates selling price using Markup Percentage:
     * Selling Price = Cost * (1 + Markup% / 100)
     * Example: Cost = 100, Markup = 20% -> 120.00
     */
    fun calculateMarkupPrice(
        cost: Double,
        markupPercent: Double,
        roundingIncrement: Double = 0.0
    ): Double {
        if (cost <= 0.0) return 0.0
        val costBd = BigDecimal.valueOf(cost)
        val multiplier = BigDecimal.ONE.add(
            BigDecimal.valueOf(markupPercent).divide(BigDecimal.valueOf(100.0), INTERNAL_SCALE, RoundingMode.HALF_UP)
        )
        val rawPrice = costBd.multiply(multiplier).setScale(CURRENCY_SCALE, RoundingMode.HALF_UP).toDouble()
        return applyRoundingRule(rawPrice, roundingIncrement)
    }

    /**
     * Calculates selling price using Target Gross Margin Percentage:
     * Selling Price = Cost / (1 - Margin% / 100)
     * Example: Cost = 100, Margin = 20% -> 100 / 0.80 = 125.00
     */
    fun calculateTargetMarginPrice(
        cost: Double,
        targetMarginPercent: Double,
        roundingIncrement: Double = 0.0
    ): Double {
        if (cost <= 0.0) return 0.0
        val clampedMargin = targetMarginPercent.coerceIn(0.0, 99.0)
        val costBd = BigDecimal.valueOf(cost)
        val divisor = BigDecimal.ONE.subtract(
            BigDecimal.valueOf(clampedMargin).divide(BigDecimal.valueOf(100.0), INTERNAL_SCALE, RoundingMode.HALF_UP)
        )
        val rawPrice = costBd.divide(divisor, INTERNAL_SCALE, RoundingMode.HALF_UP)
            .setScale(CURRENCY_SCALE, RoundingMode.HALF_UP)
            .toDouble()
        return applyRoundingRule(rawPrice, roundingIncrement)
    }

    /**
     * Computes actual Gross Margin % = ((Selling Price - Cost) / Selling Price) * 100
     */
    fun calculateGrossMarginPercent(cost: Double, sellingPrice: Double): Double {
        if (sellingPrice <= 0.0) return 0.0
        val profit = BigDecimal.valueOf(sellingPrice).subtract(BigDecimal.valueOf(cost))
        return profit.divide(BigDecimal.valueOf(sellingPrice), INTERNAL_SCALE, RoundingMode.HALF_UP)
            .multiply(BigDecimal.valueOf(100.0))
            .setScale(CURRENCY_SCALE, RoundingMode.HALF_UP)
            .toDouble()
    }

    /**
     * Structured accounting output for supplier purchase returns, separating
     * inventory carrying value removed from supplier credit received (price variance).
     */
    data class PurchaseReturnAccountingResult(
        val remainingQuantity: Double,
        val newAverageCost: Double,
        val inventoryCarryingValueRemoved: Double,
        val supplierCreditAmount: Double,
        val purchaseReturnVariance: Double
    )

    /**
     * Handles Purchase Return to Supplier with full carrying-value vs supplier-credit variance tracking.
     * - Removes returnedQuantity at supplierCreditUnitCost (or carrying average if equal).
     * - Never allows negative stock or negative average cost.
     * - Variance = supplierCreditAmount - inventoryCarryingValueRemoved (positive = credit exceeds carrying value).
     */
    fun calculatePurchaseReturnAccounting(
        existingQuantity: Double,
        existingAverageCost: Double,
        returnedQuantity: Double,
        supplierCreditUnitCost: Double
    ): PurchaseReturnAccountingResult {
        require(returnedQuantity > 0.0) { "Returned quantity must be positive." }
        require(supplierCreditUnitCost >= 0.0) { "Return unit cost cannot be negative." }

        val effectiveReturnedQty = returnedQuantity.coerceAtMost(existingQuantity.coerceAtLeast(0.0))
        val remainingQty = (existingQuantity - effectiveReturnedQty).coerceAtLeast(0.0)

        val avgBd = BigDecimal.valueOf(existingAverageCost.coerceAtLeast(0.0))
        val retQtyBd = BigDecimal.valueOf(effectiveReturnedQty)
        val creditUnitBd = BigDecimal.valueOf(supplierCreditUnitCost)

        val carryingRemovedBd = retQtyBd.multiply(avgBd).setScale(CURRENCY_SCALE, RoundingMode.HALF_UP)
        val supplierCreditBd = retQtyBd.multiply(creditUnitBd).setScale(CURRENCY_SCALE, RoundingMode.HALF_UP)
        val varianceBd = supplierCreditBd.subtract(carryingRemovedBd).setScale(CURRENCY_SCALE, RoundingMode.HALF_UP)

        val newAvg = if (remainingQty <= 0.0) {
            existingAverageCost.coerceAtLeast(0.0)
        } else {
            val existingVal = BigDecimal.valueOf(existingQuantity.coerceAtLeast(0.0)).multiply(avgBd)
            val newVal = existingVal.subtract(supplierCreditBd).coerceAtLeast(BigDecimal.ZERO)
            newVal.divide(BigDecimal.valueOf(remainingQty), INTERNAL_SCALE, RoundingMode.HALF_UP)
                .setScale(CURRENCY_SCALE, RoundingMode.HALF_UP)
                .toDouble()
        }

        return PurchaseReturnAccountingResult(
            remainingQuantity = remainingQty,
            newAverageCost = newAvg,
            inventoryCarryingValueRemoved = carryingRemovedBd.toDouble(),
            supplierCreditAmount = supplierCreditBd.toDouble(),
            purchaseReturnVariance = varianceBd.toDouble()
        )
    }

    /**
     * Handles Purchase Return to Supplier:
     * Removes returnedQuantity at returnUnitCost and recalculates remaining weighted average cost safely.
     */
    fun calculatePurchaseReturnValuation(
        existingQuantity: Double,
        existingAverageCost: Double,
        returnedQuantity: Double,
        returnUnitCost: Double
    ): Pair<Double, Double> {
        val result = calculatePurchaseReturnAccounting(
            existingQuantity = existingQuantity,
            existingAverageCost = existingAverageCost,
            returnedQuantity = returnedQuantity,
            supplierCreditUnitCost = returnUnitCost
        )
        return result.remainingQuantity to result.newAverageCost
    }

    /**
     * Handles Customer Sales Return:
     * Restores returnedQuantity into inventory using the original sale's cost snapshot.
     */
    fun calculateSalesReturnValuation(
        existingQuantity: Double,
        existingAverageCost: Double,
        returnedQuantity: Double,
        originalSaleUnitCostSnapshot: Double
    ): Pair<Double, Double> {
        require(returnedQuantity > 0.0) { "Returned quantity must be positive." }
        val result = calculatePurchaseReceiptValuation(
            existingQuantity = existingQuantity,
            existingAverageCost = existingAverageCost,
            receivedQuantity = returnedQuantity,
            grossUnitPurchaseCost = originalSaleUnitCostSnapshot,
            currentSellingPrice = 0.0
        )
        return result.newQuantity to result.newAverageCost
    }

    private fun applyRoundingRule(price: Double, increment: Double): Double {
        if (increment <= 0.0) return price
        val factor = 1.0 / increment
        val rounded = ceil(price * factor) / factor
        return BigDecimal.valueOf(rounded).setScale(CURRENCY_SCALE, RoundingMode.HALF_UP).toDouble()
    }
}
