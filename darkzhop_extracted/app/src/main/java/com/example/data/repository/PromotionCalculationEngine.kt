package com.example.data.repository

import com.example.data.model.CartItem
import com.example.data.model.ProductPromotionEntity
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Result of resolving promotions/offers/vouchers for a single cart line.
 */
data class ResolvedLinePromotion(
    val discountAmount: Double = 0.0,
    val freeBonusQuantity: Int = 0,
    val promotionId: Long? = null,
    val ruleLabel: String = "",
    val appliedVoucherCode: String = ""
)

/**
 * Result of validating an operator-entered voucher code against the active cart.
 */
data class VoucherValidationResult(
    val isValid: Boolean,
    val normalizedCode: String = "",
    val message: String,
    val estimatedSavings: Double = 0.0,
    val matchedOfferName: String = ""
)

/**
 * Pure, deterministic Promotions, Discounts & Vouchers Engine (Room v20).
 *
 * Supported offer types:
 * 1. BUY_X_GET_Y (BOGO): For quantity Q, grants floor(Q / (buyQty + getQty)) * getQty free units.
 * 2. DISCOUNT: Percentage (0..100%) or Flat (₹ per qualifying line/unit) when qty >= minQuantity.
 * 3. VOUCHER: Code-based (or auto-applied when autoApply=true) percentage or flat discount.
 *
 * Precedence:
 * - If a valid voucher code is entered and matches an active in-date voucher for the product,
 *   the best qualifying discount between the voucher and auto-applied offers is selected
 *   (no uncontrolled stacking that could produce negative prices).
 */
object PromotionCalculationEngine {

    const val TYPE_BUY_X_GET_Y = "BUY_X_GET_Y"
    const val TYPE_DISCOUNT = "DISCOUNT"
    const val TYPE_VOUCHER = "VOUCHER"

    const val DISCOUNT_PERCENT = "PERCENT"
    const val DISCOUNT_FLAT = "FLAT"

    fun todayIsoDate(nowMillis: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
    }

    /**
     * Checks whether a promotion is valid on [referenceDateIso] (YYYY-MM-DD).
     * Blank startDate / endDate mean open-ended bounds.
     */
    fun isWithinDateRange(
        promotion: ProductPromotionEntity,
        referenceDateIso: String = todayIsoDate()
    ): Boolean {
        val start = promotion.startDate.trim()
        val end = promotion.endDate.trim()
        if (start.isNotBlank() && referenceDateIso < start) return false
        if (end.isNotBlank() && referenceDateIso > end) return false
        return true
    }

    /**
     * Validates a candidate promotion before saving to Room.
     * Returns null when valid, or an actionable error message when invalid.
     */
    fun validatePromotion(promotion: ProductPromotionEntity): String? {
        if (!promotion.isActive) return null
        if (promotion.offerName.trim().isBlank()) {
            return "Offer name is required for an active promotion."
        }
        val start = promotion.startDate.trim()
        val end = promotion.endDate.trim()
        if (start.isNotBlank() && end.isNotBlank() && end < start) {
            return "Promotion end date cannot be earlier than start date."
        }

        return when (promotion.promotionType.uppercase()) {
            TYPE_BUY_X_GET_Y -> {
                when {
                    promotion.buyQuantity <= 0 -> "Buy quantity must be at least 1."
                    promotion.getQuantity <= 0 -> "Get free quantity must be at least 1."
                    else -> null
                }
            }
            TYPE_DISCOUNT -> {
                validateDiscountValue(promotion.discountType, promotion.discountValue)
            }
            TYPE_VOUCHER -> {
                if (promotion.normalizedVoucherCode.length < 2) {
                    "Voucher code must be at least 2 characters."
                } else {
                    validateDiscountValue(promotion.discountType, promotion.discountValue)
                }
            }
            else -> "Unsupported promotion type: ${promotion.promotionType}"
        }
    }

    private fun validateDiscountValue(discountType: String, value: Double): String? {
        if (value <= 0.0) return "Discount value must be greater than zero."
        if (discountType.equals(DISCOUNT_PERCENT, ignoreCase = true) && value > 100.0) {
            return "Percentage discount cannot exceed 100%."
        }
        return null
    }

    /**
     * Computes the exact monetary discount for a single promotion against a line's unit price & quantity.
     */
    fun evaluateSinglePromotion(
        promotion: ProductPromotionEntity,
        unitPrice: Double,
        quantity: Int,
        referenceDateIso: String = todayIsoDate()
    ): ResolvedLinePromotion {
        if (!promotion.isActive || unitPrice <= 0.0 || quantity <= 0) {
            return ResolvedLinePromotion()
        }
        if (!isWithinDateRange(promotion, referenceDateIso)) {
            return ResolvedLinePromotion()
        }

        val lineGross = unitPrice * quantity
        return when (promotion.promotionType.uppercase()) {
            TYPE_BUY_X_GET_Y -> {
                val buyQty = promotion.buyQuantity.coerceAtLeast(1)
                val getQty = promotion.getQuantity.coerceAtLeast(1)
                val bundleSize = buyQty + getQty
                val fullSets = quantity / bundleSize
                val freeUnits = fullSets * getQty
                if (freeUnits <= 0) {
                    ResolvedLinePromotion()
                } else {
                    val discount = round2((freeUnits * unitPrice).coerceAtMost(lineGross))
                    val title = promotion.offerName.ifBlank { "Buy $buyQty Get $getQty Free" }
                    ResolvedLinePromotion(
                        discountAmount = discount,
                        freeBonusQuantity = freeUnits,
                        promotionId = promotion.id,
                        ruleLabel = "$title ($freeUnits free)"
                    )
                }
            }
            TYPE_DISCOUNT -> {
                val minQty = promotion.minQuantity.coerceAtLeast(1)
                if (quantity < minQty) return ResolvedLinePromotion()
                val rawDiscount = if (promotion.discountType.equals(DISCOUNT_PERCENT, ignoreCase = true)) {
                    lineGross * (promotion.discountValue.coerceIn(0.0, 100.0) / 100.0)
                } else {
                    promotion.discountValue.coerceAtLeast(0.0) * quantity
                }
                val discount = round2(rawDiscount.coerceIn(0.0, lineGross))
                if (discount <= 0.0) return ResolvedLinePromotion()
                val tag = if (promotion.discountType.equals(DISCOUNT_PERCENT, ignoreCase = true)) {
                    "${formatCompactNumber(promotion.discountValue)}% Off"
                } else {
                    "Flat Off"
                }
                val label = promotion.offerName.ifBlank { tag }
                ResolvedLinePromotion(
                    discountAmount = discount,
                    promotionId = promotion.id,
                    ruleLabel = "$label ($tag)"
                )
            }
            TYPE_VOUCHER -> {
                val minQty = promotion.minQuantity.coerceAtLeast(1)
                if (quantity < minQty) return ResolvedLinePromotion()
                val rawDiscount = if (promotion.discountType.equals(DISCOUNT_PERCENT, ignoreCase = true)) {
                    lineGross * (promotion.discountValue.coerceIn(0.0, 100.0) / 100.0)
                } else {
                    promotion.discountValue.coerceAtLeast(0.0)
                }
                val discount = round2(rawDiscount.coerceIn(0.0, lineGross))
                if (discount <= 0.0) return ResolvedLinePromotion()
                val code = promotion.normalizedVoucherCode
                val label = promotion.offerName.ifBlank { "Voucher $code" }
                ResolvedLinePromotion(
                    discountAmount = discount,
                    promotionId = promotion.id,
                    ruleLabel = "$label [$code]",
                    appliedVoucherCode = code
                )
            }
            else -> ResolvedLinePromotion()
        }
    }

    /**
     * Resolves the best eligible promotion for a product line given all store promotions,
     * optional operator-entered voucher code, and the store-level feature flag.
     */
    fun resolveLinePromotion(
        productId: Long,
        unitPrice: Double,
        quantity: Int,
        allPromotions: List<ProductPromotionEntity>,
        enteredVoucherCode: String = "",
        storePromotionsEnabled: Boolean = true,
        referenceDateIso: String = todayIsoDate()
    ): ResolvedLinePromotion {
        if (!storePromotionsEnabled || unitPrice <= 0.0 || quantity <= 0) {
            return ResolvedLinePromotion()
        }
        val cleanCode = enteredVoucherCode.trim().uppercase()
        val productPromos = allPromotions.filter {
            it.isActive && (it.productId == productId || it.productId == 0L) && isWithinDateRange(it, referenceDateIso)
        }
        if (productPromos.isEmpty()) return ResolvedLinePromotion()

        val candidates = productPromos.mapNotNull { promo ->
            val eligible = when (promo.promotionType.uppercase()) {
                TYPE_VOUCHER -> {
                    val codeMatches = cleanCode.isNotBlank() && promo.normalizedVoucherCode == cleanCode
                    codeMatches || promo.autoApply
                }
                else -> promo.autoApply
            }
            if (!eligible) null
            else evaluateSinglePromotion(promo, unitPrice, quantity, referenceDateIso)
                .takeIf { it.discountAmount > 0.0 }
        }

        // If user explicitly entered a matching voucher code, prefer it when tied or higher
        val explicitVoucher = if (cleanCode.isNotBlank()) {
            candidates.filter { it.appliedVoucherCode == cleanCode }.maxByOrNull { it.discountAmount }
        } else null

        val bestOverall = candidates.maxByOrNull { it.discountAmount }
        return when {
            explicitVoucher != null && bestOverall != null && explicitVoucher.discountAmount >= bestOverall.discountAmount -> explicitVoucher
            else -> bestOverall ?: ResolvedLinePromotion()
        }
    }

    /**
     * Validates an operator-entered voucher code against the current cart and returns
     * either the calculated savings or a clear explanation of why the code cannot be applied.
     */
    fun validateVoucherForCart(
        rawCode: String,
        cartItems: List<CartItem>,
        allPromotions: List<ProductPromotionEntity>,
        storePromotionsEnabled: Boolean = true,
        referenceDateIso: String = todayIsoDate()
    ): VoucherValidationResult {
        if (!storePromotionsEnabled) {
            return VoucherValidationResult(false, message = "Promotions & vouchers are disabled in Product Settings.")
        }
        val code = rawCode.trim().uppercase()
        if (code.isBlank()) {
            return VoucherValidationResult(false, message = "Enter a voucher code to apply.")
        }
        val matching = allPromotions.filter {
            it.promotionType.equals(TYPE_VOUCHER, ignoreCase = true) && it.normalizedVoucherCode == code
        }
        if (matching.isEmpty()) {
            return VoucherValidationResult(false, normalizedCode = code, message = "Voucher code '$code' was not found.")
        }
        val activePromos = matching.filter { it.isActive }
        if (activePromos.isEmpty()) {
            return VoucherValidationResult(false, normalizedCode = code, message = "Voucher '$code' is currently inactive.")
        }
        val inDate = activePromos.filter { isWithinDateRange(it, referenceDateIso) }
        if (inDate.isEmpty()) {
            val sample = activePromos.first()
            val reason = when {
                sample.startDate.isNotBlank() && referenceDateIso < sample.startDate ->
                    "Voucher '$code' starts on ${sample.startDate}."
                sample.endDate.isNotBlank() && referenceDateIso > sample.endDate ->
                    "Voucher '$code' expired on ${sample.endDate}."
                else -> "Voucher '$code' is not valid today."
            }
            return VoucherValidationResult(false, normalizedCode = code, message = reason)
        }

        var totalSavings = 0.0
        var matchedName = inDate.first().offerName.ifBlank { code }
        for (item in cartItems) {
            val promo = inDate.firstOrNull { it.productId == item.product.id || it.productId == 0L } ?: continue
            val evaluated = evaluateSinglePromotion(
                promotion = promo,
                unitPrice = item.baseUnitSellingPrice,
                quantity = item.quantity,
                referenceDateIso = referenceDateIso
            )
            if (evaluated.discountAmount > 0.0) {
                totalSavings += evaluated.discountAmount
                matchedName = promo.offerName.ifBlank { code }
            }
        }

        if (totalSavings <= 0.0) {
            return VoucherValidationResult(
                isValid = false,
                normalizedCode = code,
                message = "Voucher '$code' does not match any eligible product in the current cart."
            )
        }

        return VoucherValidationResult(
            isValid = true,
            normalizedCode = code,
            message = "Voucher '$code' applied ($matchedName)",
            estimatedSavings = round2(totalSavings),
            matchedOfferName = matchedName
        )
    }

    private fun round2(value: Double): Double =
        BigDecimal.valueOf(value.coerceAtLeast(0.0)).setScale(2, RoundingMode.HALF_UP).toDouble()

    private fun formatCompactNumber(value: Double): String =
        if (value == value.toInt().toDouble()) value.toInt().toString() else "%.1f".format(value)
}
