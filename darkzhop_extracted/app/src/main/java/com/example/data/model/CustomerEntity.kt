package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey val id: String, // e.g. "CUST-001"
    val name: String,
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val loyaltyEnrolled: Boolean = true,
    val availablePoints: Int = 0,
    val redeemedPoints: Int = 0,
    val totalVisits: Int = 0,
    val totalSpend: Double = 0.0,
    val notes: String = ""
)
