package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "customer_payments")
data class CustomerPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val paymentNumber: String, // e.g. "PAY-000128"
    val customerId: String = "",
    val customerName: String,
    val amount: Double,
    val paymentMethod: String, // CASH, UPI, CARD, BANK_TRANSFER, OTHER
    val timestamp: Long = System.currentTimeMillis(),
    val receivedBy: String = "Ravi",
    val notes: String = "",
    val referenceBillId: Long? = null,
    val referenceBillNumber: String = "", // e.g. "182" or "-"
    val allocationType: String = "AUTO", // AUTO, MANUAL, GENERAL
    val allocatedBillsJson: String = "", // JSON array of bill allocations
    val isReversed: Boolean = false,
    val reversalTimestamp: Long? = null,
    val reversedBy: String = "",
    val reversalReason: String = ""
)
