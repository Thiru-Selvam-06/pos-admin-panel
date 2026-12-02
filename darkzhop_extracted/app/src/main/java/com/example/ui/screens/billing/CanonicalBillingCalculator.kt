package com.example.ui.screens.billing

import com.example.data.model.CartItem
import com.example.data.model.GstClassification
import com.example.data.model.SupplyType
import com.example.data.model.TaxCalculationInput
import com.example.data.model.TaxPricingMode
import com.example.data.util.GstCalculationEngine
import java.math.BigDecimal
import java.math.RoundingMode

object CanonicalBillingCalculator {

    /**
     * Centralized calculation engine for the entire checkout flow.
     * Computes Subtotal, Item-wise adjustments, Bill discounts, Charges, GST and Grand Total.
     */
    fun calculate(
        cartItems: List<CartItem>,
        itemDiscounts: Map<Long, Double> = emptyMap(), // productId to discount amount per unit or total
        itemAddOns: Map<Long, Double> = emptyMap(), // productId to add-on amount per line
        overallDiscountAmount: Double = 0.0,
        selectedCharges: List<BillChargeItem> = emptyList(),
        defaultGstRate: Double = 5.0,
        supplierStateCode: String = "27",
        recipientStateCode: String = "",
        placeOfSupplyStateCode: String = "27"
    ): CanonicalBillCalculationResult {
        if (cartItems.isEmpty()) {
            return CanonicalBillCalculationResult(
                subtotal = 0.0,
                itemDiscountsTotal = 0.0,
                overallDiscountTotal = 0.0,
                activeCharges = emptyList(),
                chargesTotal = 0.0,
                taxableAmount = 0.0,
                gstRatePercent = defaultGstRate,
                cgstAmount = 0.0,
                sgstAmount = 0.0,
                totalTax = 0.0,
                grandTotal = 0.0,
                lineItems = emptyList()
            )
        }

        val (supplyType, _) = GstCalculationEngine.determineSupplyType(
            supplierStateCode, recipientStateCode, placeOfSupplyStateCode
        )
        val isUnionTerritory = GstCalculationEngine.UNION_TERRITORIES_STATE_CODES.contains(placeOfSupplyStateCode)

        // 1. Raw Subtotal (Selling price * Quantity)
        var rawSubtotal = 0.0
        var totalItemDiscounts = 0.0

        cartItems.forEach { item ->
            val baseLineTotal = item.baseUnitSellingPrice * item.quantity
            rawSubtotal += baseLineTotal

            val customDisc = if (item.customDiscountPercent > 0.0) {
                baseLineTotal * (item.customDiscountPercent / 100.0)
            } else {
                itemDiscounts[item.product.id] ?: 0.0
            }
            val promoDisc = item.promoDiscountAmount.coerceIn(0.0, (baseLineTotal - customDisc).coerceAtLeast(0.0))
            totalItemDiscounts += customDisc + promoDisc
        }

        // 2. Distribute Overall Discount proportionally across lines after item discounts
        val netAfterItemDiscounts = (rawSubtotal - totalItemDiscounts).coerceAtLeast(0.0)
        val overallRatio = if (netAfterItemDiscounts > 0.001) {
            (overallDiscountAmount / netAfterItemDiscounts).coerceIn(0.0, 1.0)
        } else {
            0.0
        }

        val calculatedLines = mutableListOf<CanonicalLineCalculation>()
        var accumulatedTaxable = 0.0
        var accumulatedCgst = 0.0
        var accumulatedSgst = 0.0
        var accumulatedTotalTax = 0.0
        var accumulatedLineTotal = 0.0

        cartItems.forEach { item ->
            val qty = item.quantity
            val baseUnit = item.baseUnitSellingPrice
            val baseLine = baseUnit * qty
            val manualItemDisc = if (item.customDiscountPercent > 0.0) {
                baseLine * (item.customDiscountPercent / 100.0)
            } else {
                itemDiscounts[item.product.id] ?: 0.0
            }
            val promoDisc = item.promoDiscountAmount.coerceIn(0.0, (baseLine - manualItemDisc).coerceAtLeast(0.0))
            val itemDisc = manualItemDisc + promoDisc
            val addOnLine = itemAddOns[item.product.id] ?: 0.0
            val lineBeforeOverall = (baseLine - itemDisc + addOnLine).coerceAtLeast(0.0)
            val lineOverallDisc = lineBeforeOverall * overallRatio
            val totalLineDiscount = itemDisc + lineOverallDisc

            val effectiveGstRate = if (item.product.taxPercentage > 0.0) item.product.taxPercentage else defaultGstRate
            val pricingMode = if (item.product.isPriceInclusiveTax) TaxPricingMode.INCLUSIVE else TaxPricingMode.EXCLUSIVE

            val taxInput = TaxCalculationInput(
                quantity = qty,
                unitPrice = BigDecimal.valueOf(baseUnit + (addOnLine / qty)).setScale(2, RoundingMode.HALF_UP),
                discount = BigDecimal.valueOf(totalLineDiscount).setScale(2, RoundingMode.HALF_UP),
                pricingMode = pricingMode,
                gstClassification = GstClassification.TAXABLE,
                gstRatePercentage = BigDecimal.valueOf(effectiveGstRate),
                cessPercentage = BigDecimal.ZERO,
                supplyType = supplyType,
                isUnionTerritory = isUnionTerritory
            )

            val taxResult = GstCalculationEngine.calculateLineGst(taxInput)

            val lineTaxable = taxResult.taxableValue.toDouble()
            val lineCgst = taxResult.cgstAmount.toDouble()
            val lineSgst = taxResult.sgstAmount.toDouble()
            val lineTax = taxResult.totalTax.toDouble()
            val lineTotal = taxResult.lineTotal.toDouble()

            accumulatedTaxable += lineTaxable
            accumulatedCgst += lineCgst
            accumulatedSgst += lineSgst
            accumulatedTotalTax += lineTax
            accumulatedLineTotal += lineTotal

            calculatedLines.add(
                CanonicalLineCalculation(
                    item = item,
                    baseUnitPrice = baseUnit,
                    effectiveUnitPrice = if (qty > 0) lineTotal / qty else baseUnit,
                    lineGross = baseLine,
                    itemDiscountAmount = itemDisc,
                    itemAddOnAmount = addOnLine,
                    taxableAmount = lineTaxable,
                    taxRatePercent = effectiveGstRate,
                    cgstAmount = lineCgst,
                    sgstAmount = lineSgst,
                    totalTax = lineTax,
                    lineTotal = lineTotal
                )
            )
        }

        // 3. Charges Total
        val activeChargePairs = mutableListOf<Pair<String, Double>>()
        var chargesSum = 0.0
        selectedCharges.filter { it.isSelected && it.amount > 0.001 }.forEach { charge ->
            activeChargePairs.add(Pair(charge.name, charge.amount))
            chargesSum += charge.amount
        }

        // Grand Total: Line totals + active charges
        val grandTotal = (accumulatedLineTotal + chargesSum).coerceAtLeast(0.0)

        return CanonicalBillCalculationResult(
            subtotal = rawSubtotal,
            itemDiscountsTotal = totalItemDiscounts,
            overallDiscountTotal = overallDiscountAmount,
            activeCharges = activeChargePairs,
            chargesTotal = chargesSum,
            taxableAmount = accumulatedTaxable,
            gstRatePercent = defaultGstRate,
            cgstAmount = accumulatedCgst,
            sgstAmount = accumulatedSgst,
            totalTax = accumulatedTotalTax,
            grandTotal = grandTotal,
            lineItems = calculatedLines
        )
    }
}
