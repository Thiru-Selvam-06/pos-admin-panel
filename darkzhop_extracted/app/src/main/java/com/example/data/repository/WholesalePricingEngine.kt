package com.example.data.repository

import com.example.data.model.ProductEntity
import com.example.data.model.ProductVariantEntity
import com.example.data.model.WholesalePriceTierEntity
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Result of deterministic pricing resolution for a product or variant in Billing.
 */
data class ResolvedUnitPrice(
    val unitPrice: Double,
    val regularUnitPrice: Double,
    val isWholesaleApplied: Boolean,
    val isCustomerAgreement: Boolean,
    val appliedTierId: Long? = null,
    val ruleLabel: String = ""
)

/**
 * Pure, deterministic Wholesale Pricing Engine (Phase 10).
 *
 * Precedence order:
 * 1. Exact (productId, variantId) Customer-Specific Price Agreement matching canonical customerId (highest minQuantity <= qty).
 * 2. Product-wide (productId, variantId = 0) Customer-Specific Price Agreement matching canonical customerId.
 * 3. Exact (productId, variantId) General Quantity Tier (customerId blank, highest minQuantity <= qty).
 * 4. Product-wide (productId, variantId = 0) General Quantity Tier.
 * 5. Ordinary selling price (variant sellingPrice when variant != null, else product sellingPrice).
 */
object WholesalePricingEngine {

    fun resolvePrice(
        product: ProductEntity,
        variant: ProductVariantEntity? = null,
        quantity: Int,
        customerId: String = "",
        customerName: String = "",
        allTiers: List<WholesalePriceTierEntity>,
        storeWholesaleEnabled: Boolean = true
    ): ResolvedUnitPrice {
        val regularPrice = BigDecimal.valueOf(
            (variant?.sellingPrice?.takeIf { it > 0.0 } ?: product.sellingPrice).coerceAtLeast(0.0)
        ).setScale(2, RoundingMode.HALF_UP).toDouble()

        if (!storeWholesaleEnabled || !product.wholesaleEnabled || quantity <= 0) {
            return ResolvedUnitPrice(
                unitPrice = regularPrice,
                regularUnitPrice = regularPrice,
                isWholesaleApplied = false,
                isCustomerAgreement = false,
                ruleLabel = ""
            )
        }

        val targetVariantId = variant?.id ?: 0L
        val eligibleProductTiers = allTiers.filter { tier ->
            tier.isActive &&
                tier.productId == product.id &&
                tier.minQuantity > 0 &&
                tier.pricePerUnit > 0.0 &&
                quantity >= tier.minQuantity
        }

        if (eligibleProductTiers.isEmpty()) {
            return ResolvedUnitPrice(
                unitPrice = regularPrice,
                regularUnitPrice = regularPrice,
                isWholesaleApplied = false,
                isCustomerAgreement = false,
                ruleLabel = ""
            )
        }

        val cleanCustomerId = customerId.trim()

        // 1 & 2. Customer-specific agreement (exact variant first, then parent product)
        if (cleanCustomerId.isNotBlank()) {
            val customerExactVariant = if (targetVariantId > 0L) {
                eligibleProductTiers
                    .filter { it.customerId == cleanCustomerId && it.variantId == targetVariantId }
                    .maxByOrNull { it.minQuantity }
            } else null

            val customerParent = eligibleProductTiers
                .filter { it.customerId == cleanCustomerId && it.variantId == 0L }
                .maxByOrNull { it.minQuantity }

            val matchedCustomerTier = customerExactVariant ?: customerParent
            if (matchedCustomerTier != null) {
                val resolved = BigDecimal.valueOf(matchedCustomerTier.pricePerUnit)
                    .setScale(2, RoundingMode.HALF_UP)
                    .toDouble()
                val labelName = customerName.ifBlank {
                    matchedCustomerTier.customerNameSnapshot.ifBlank { matchedCustomerTier.tierName.ifBlank { "Customer" } }
                }
                return ResolvedUnitPrice(
                    unitPrice = resolved,
                    regularUnitPrice = regularPrice,
                    isWholesaleApplied = true,
                    isCustomerAgreement = true,
                    appliedTierId = matchedCustomerTier.id,
                    ruleLabel = "Wholesale Price Applied — $labelName"
                )
            }
        }

        // 3 & 4. General quantity tier (exact variant first, then parent product)
        val generalExactVariant = if (targetVariantId > 0L) {
            eligibleProductTiers
                .filter { it.customerId.isBlank() && it.variantId == targetVariantId }
                .maxByOrNull { it.minQuantity }
        } else null

        val generalParent = eligibleProductTiers
            .filter { it.customerId.isBlank() && it.variantId == 0L }
            .maxByOrNull { it.minQuantity }

        val matchedGeneralTier = generalExactVariant ?: generalParent
        if (matchedGeneralTier != null) {
            val resolved = BigDecimal.valueOf(matchedGeneralTier.pricePerUnit)
                .setScale(2, RoundingMode.HALF_UP)
                .toDouble()
            val tierDesc = matchedGeneralTier.tierName.ifBlank { "${matchedGeneralTier.minQuantity}+ units" }
            return ResolvedUnitPrice(
                unitPrice = resolved,
                regularUnitPrice = regularPrice,
                isWholesaleApplied = true,
                isCustomerAgreement = false,
                appliedTierId = matchedGeneralTier.id,
                ruleLabel = "Wholesale Price Applied — $tierDesc"
            )
        }

        // 5. Fallback to ordinary selling price
        return ResolvedUnitPrice(
            unitPrice = regularPrice,
            regularUnitPrice = regularPrice,
            isWholesaleApplied = false,
            isCustomerAgreement = false,
            ruleLabel = ""
        )
    }

    /**
     * Validates a candidate list of wholesale tiers for duplicate or conflicting equal-priority thresholds.
     * Returns an error message string if invalid, or null if valid.
     */
    fun validateTiers(tiers: List<WholesalePriceTierEntity>): String? {
        val seenKeys = mutableSetOf<String>()
        for (tier in tiers) {
            if (tier.minQuantity <= 0) {
                return "Minimum quantity must be at least 1 for ${tier.tierName.ifBlank { "tier" }}."
            }
            if (tier.pricePerUnit <= 0.0) {
                return "Wholesale price must be greater than zero for ${tier.tierName.ifBlank { "tier" }}."
            }
            val key = "${tier.variantId}|${tier.customerId.trim().lowercase()}|${tier.minQuantity}"
            if (!seenKeys.add(key)) {
                val scope = if (tier.customerId.isNotBlank()) {
                    "customer '${tier.customerNameSnapshot.ifBlank { tier.customerId }}'"
                } else {
                    "general quantity tier"
                }
                return "Duplicate minimum quantity (${tier.minQuantity}) for $scope."
            }
        }
        return null
    }
}
