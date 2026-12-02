package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "loyalty_settings")
data class LoyaltySettingsEntity(
    @PrimaryKey val id: Int = 1,
    val isEnabled: Boolean = true,
    val spendAmountForPoint: Double = 100.0, // ₹100 = 1 point
    val pointsAwardedPerThreshold: Int = 1,
    val minEligibleBillAmount: Double = 100.0,
    val redemptionValuePerPoint: Double = 10.0, // 1 point = ₹10
    val eligiblePaymentStatus: String = "Fully settled only",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "loyalty_transactions")
data class LoyaltyTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: String,
    val customerPhone: String = "",
    val saleId: Long? = null,
    val billNumber: String = "",
    val points: Int = 0, // positive for earned, negative for redeemed
    val type: String = "EARNED", // "EARNED", "REDEEMED", "MANUAL_ADJUSTMENT"
    val billAmount: Double = 0.0,
    val description: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
