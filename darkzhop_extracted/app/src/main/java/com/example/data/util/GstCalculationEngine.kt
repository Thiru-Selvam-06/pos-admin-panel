package com.example.data.util

import com.example.data.model.GstClassification
import com.example.data.model.SupplyType
import com.example.data.model.TaxCalculationInput
import com.example.data.model.TaxCalculationResult
import com.example.data.model.TaxPricingMode
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Authoritative Central GST Calculation Engine for all POS billing, sales,
 * purchases, summaries, GSTR-1, GSTR-3B, rate reports and exports.
 *
 * Guaranteed precision using BigDecimal and RoundingMode.HALF_UP.
 * Never uses Float or Double for monetary math.
 */
object GstCalculationEngine {

    val ROUNDING_MODE = RoundingMode.HALF_UP
    const val MONETARY_SCALE = 2
    const val CALCULATION_SCALE = 6

    val HUNDRED = BigDecimal("100.00")
    val TWO = BigDecimal("2.00")

    // Union Territories without legislature where UTGST applies instead of SGST
    val UNION_TERRITORIES_STATE_CODES = setOf("04", "26", "31", "34", "35", "38")

    /**
     * Extracts 2-digit numeric State Code from standard 15-character Indian GSTIN.
     * Returns null if string is empty or does not begin with 2 numeric digits.
     */
    fun extractStateCodeFromGstin(gstin: String): String? {
        val cleaned = gstin.trim().uppercase()
        if (cleaned.length >= 2 && cleaned[0].isDigit() && cleaned[1].isDigit()) {
            return cleaned.substring(0, 2)
        }
        return null
    }

    /**
     * Determine Supply Type based on explicit tax context.
     * Supplier State Code vs Place of Supply State Code.
     *
     * Never guesses from free-form customer address strings.
     */
    fun determineSupplyType(
        supplierStateCode: String,
        recipientStateCode: String,
        placeOfSupplyStateCode: String
    ): Pair<SupplyType, Boolean> {
        val effectivePos = placeOfSupplyStateCode.ifBlank { recipientStateCode }.ifBlank { supplierStateCode }
        val isExplicit = placeOfSupplyStateCode.isNotBlank() || recipientStateCode.isNotBlank()

        if (supplierStateCode.isBlank()) {
            // Supplier state not configured; default to intrastate with explicit=false
            return Pair(SupplyType.INTRASTATE, false)
        }

        return if (effectivePos.isNotBlank() && effectivePos != supplierStateCode) {
            Pair(SupplyType.INTERSTATE, isExplicit)
        } else {
            Pair(SupplyType.INTRASTATE, isExplicit)
        }
    }

    /**
     * Line-level GST calculation for a single invoice item.
     */
    fun calculateLineGst(input: TaxCalculationInput): TaxCalculationResult {
        val qty = BigDecimal(input.quantity.coerceAtLeast(1))
        val rawTotal = input.unitPrice.multiply(qty).setScale(MONETARY_SCALE, ROUNDING_MODE)
        val grossValue = rawTotal.subtract(input.discount).max(BigDecimal.ZERO).setScale(MONETARY_SCALE, ROUNDING_MODE)

        // Non-taxable classifications have zero GST
        if (input.gstClassification != GstClassification.TAXABLE || input.gstRatePercentage <= BigDecimal.ZERO) {
            return TaxCalculationResult(
                grossValue = grossValue,
                discount = input.discount,
                taxableValue = grossValue,
                gstRatePercentage = input.gstRatePercentage,
                cgstRatePercentage = BigDecimal.ZERO,
                sgstRatePercentage = BigDecimal.ZERO,
                igstRatePercentage = BigDecimal.ZERO,
                cgstAmount = BigDecimal.ZERO,
                sgstAmount = BigDecimal.ZERO,
                utgstAmount = BigDecimal.ZERO,
                igstAmount = BigDecimal.ZERO,
                cessAmount = BigDecimal.ZERO,
                totalTax = BigDecimal.ZERO,
                lineTotal = grossValue,
                pricingMode = input.pricingMode,
                gstClassification = input.gstClassification,
                supplyType = input.supplyType
            )
        }

        val rate = input.gstRatePercentage
        val cessRate = input.cessPercentage
        val totalCombinedRate = rate.add(cessRate)

        val taxableValue: BigDecimal
        val cgstRate: BigDecimal
        val sgstRate: BigDecimal
        val igstRate: BigDecimal

        var cgstAmount = BigDecimal.ZERO
        var sgstAmount = BigDecimal.ZERO
        var utgstAmount = BigDecimal.ZERO
        var igstAmount = BigDecimal.ZERO
        var cessAmount = BigDecimal.ZERO

        when (input.pricingMode) {
            TaxPricingMode.INCLUSIVE -> {
                // Formula: TaxableValue = GrossValue / (1 + (Rate / 100))
                val rateDivisor = BigDecimal.ONE.add(
                    totalCombinedRate.divide(HUNDRED, CALCULATION_SCALE, ROUNDING_MODE)
                )
                taxableValue = grossValue.divide(rateDivisor, MONETARY_SCALE, ROUNDING_MODE)
                val totalTaxCalculated = grossValue.subtract(taxableValue)

                if (input.supplyType == SupplyType.INTERSTATE) {
                    igstRate = rate
                    cgstRate = BigDecimal.ZERO
                    sgstRate = BigDecimal.ZERO

                    igstAmount = taxableValue.multiply(igstRate)
                        .divide(HUNDRED, MONETARY_SCALE, ROUNDING_MODE)
                } else {
                    igstRate = BigDecimal.ZERO
                    cgstRate = rate.divide(TWO, 2, ROUNDING_MODE)
                    sgstRate = rate.divide(TWO, 2, ROUNDING_MODE)

                    val halfGst = taxableValue.multiply(cgstRate)
                        .divide(HUNDRED, MONETARY_SCALE, ROUNDING_MODE)
                    cgstAmount = halfGst
                    if (input.isUnionTerritory) {
                        utgstAmount = halfGst
                    } else {
                        sgstAmount = halfGst
                    }
                }

                if (cessRate > BigDecimal.ZERO) {
                    cessAmount = taxableValue.multiply(cessRate)
                        .divide(HUNDRED, MONETARY_SCALE, ROUNDING_MODE)
                }
            }

            TaxPricingMode.EXCLUSIVE -> {
                // Formula: TaxableValue = GrossValue; GST is added on top
                taxableValue = grossValue

                if (input.supplyType == SupplyType.INTERSTATE) {
                    igstRate = rate
                    cgstRate = BigDecimal.ZERO
                    sgstRate = BigDecimal.ZERO

                    igstAmount = taxableValue.multiply(igstRate)
                        .divide(HUNDRED, MONETARY_SCALE, ROUNDING_MODE)
                } else {
                    igstRate = BigDecimal.ZERO
                    cgstRate = rate.divide(TWO, 2, ROUNDING_MODE)
                    sgstRate = rate.divide(TWO, 2, ROUNDING_MODE)

                    val halfTax = taxableValue.multiply(cgstRate)
                        .divide(HUNDRED, MONETARY_SCALE, ROUNDING_MODE)
                    cgstAmount = halfTax
                    if (input.isUnionTerritory) {
                        utgstAmount = halfTax
                    } else {
                        sgstAmount = halfTax
                    }
                }

                if (cessRate > BigDecimal.ZERO) {
                    cessAmount = taxableValue.multiply(cessRate)
                        .divide(HUNDRED, MONETARY_SCALE, ROUNDING_MODE)
                }
            }
        }

        // Specific Cess per unit (e.g. tobacco/coal specific duties)
        if (input.cessSpecificAmountPerUnit > BigDecimal.ZERO) {
            val specificCess = input.cessSpecificAmountPerUnit.multiply(qty).setScale(MONETARY_SCALE, ROUNDING_MODE)
            cessAmount = cessAmount.add(specificCess)
        }

        val totalTax = cgstAmount.add(sgstAmount).add(utgstAmount).add(igstAmount).add(cessAmount)
        val lineTotal = taxableValue.add(totalTax)

        return TaxCalculationResult(
            grossValue = grossValue,
            discount = input.discount,
            taxableValue = taxableValue,
            gstRatePercentage = rate,
            cgstRatePercentage = cgstRate,
            sgstRatePercentage = sgstRate,
            igstRatePercentage = igstRate,
            cgstAmount = cgstAmount,
            sgstAmount = sgstAmount,
            utgstAmount = utgstAmount,
            igstAmount = igstAmount,
            cessAmount = cessAmount,
            totalTax = totalTax,
            lineTotal = lineTotal,
            pricingMode = input.pricingMode,
            gstClassification = input.gstClassification,
            supplyType = input.supplyType
        )
    }
}
