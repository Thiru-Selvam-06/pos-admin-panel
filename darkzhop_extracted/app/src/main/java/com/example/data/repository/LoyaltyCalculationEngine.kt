package com.example.data.repository

import com.example.data.model.LoyaltySettingsEntity
import kotlin.math.floor
import kotlin.math.max

/**
 * Pure, deterministic calculation engine for POS Customer Loyalty Program.
 * Implements currency-safe calculations, eligibility verification, and redemption validation.
 */
object LoyaltyCalculationEngine {

    /**
     * Calculates earned loyalty points for a fully settled bill.
     * Rules:
     * - Program must be enabled
     * - Bill amount must meet minEligibleBillAmount threshold
     * - Calculation based on net eligible spend (excluding GST and item discounts)
     * - Formula: floor(eligibleAmount / spendAmountForPoint) * pointsAwardedPerThreshold
     */
    fun calculateEarnedPoints(
        billTotal: Double,
        discountAmount: Double = 0.0,
        taxAmount: Double = 0.0,
        settings: LoyaltySettingsEntity = LoyaltySettingsEntity()
    ): Int {
        if (!settings.isEnabled) return 0

        // Net eligible spend
        val eligibleSpend = max(0.0, billTotal - discountAmount)
        if (eligibleSpend < settings.minEligibleBillAmount) return 0
        if (settings.spendAmountForPoint <= 0.0) return 0

        val baseThresholds = floor(eligibleSpend / settings.spendAmountForPoint).toInt()
        return max(0, baseThresholds * settings.pointsAwardedPerThreshold)
    }

    /**
     * Calculates the monetary discount equivalent for a given number of redeemed points.
     * Formula: points * (redemptionValuePerPoint / 1.0)
     */
    fun calculateDiscountForPoints(
        pointsToRedeem: Int,
        settings: LoyaltySettingsEntity = LoyaltySettingsEntity()
    ): Double {
        if (!settings.isEnabled || pointsToRedeem <= 0) return 0.0
        return pointsToRedeem * settings.redemptionValuePerPoint
    }

    /**
     * Calculates how many points are needed to achieve a target discount amount.
     */
    fun calculatePointsNeededForDiscount(
        targetDiscount: Double,
        settings: LoyaltySettingsEntity = LoyaltySettingsEntity()
    ): Int {
        if (!settings.isEnabled || targetDiscount <= 0.0 || settings.redemptionValuePerPoint <= 0.0) return 0
        return kotlin.math.ceil(targetDiscount / settings.redemptionValuePerPoint).toInt()
    }

    /**
     * Validates whether a customer can redeem the requested points against a bill.
     */
    fun canRedeemPoints(
        availablePoints: Int,
        pointsToRedeem: Int,
        billTotal: Double,
        settings: LoyaltySettingsEntity = LoyaltySettingsEntity()
    ): Boolean {
        if (!settings.isEnabled) return false
        if (pointsToRedeem <= 0) return false
        if (pointsToRedeem > availablePoints) return false
        val discount = calculateDiscountForPoints(pointsToRedeem, settings)
        return discount in 0.01..billTotal
    }
}
