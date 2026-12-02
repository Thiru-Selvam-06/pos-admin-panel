package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "staff")
data class StaffEntity(
    @PrimaryKey val id: String, // e.g. "STAFF-001"
    val name: String,
    val phone: String = "",
    val role: String = "Cashier", // "Owner", "Manager", "Cashier"
    val status: String = "Active", // "Active", "On Break", "Inactive"
    val permissionsJson: String = "[\"CREATE_BILL\",\"MANAGE_LOYALTY\",\"VIEW_OWN_REPORTS\"]",
    val pinHash: String = "", // Hashed 4-digit PIN for access
    val monthlySalary: Double = 24000.0,
    val createdAt: Long = System.currentTimeMillis(),
    val photoUri: String = ""
)

@Entity(tableName = "staff_attendance")
data class StaffAttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val staffId: String,
    val staffName: String,
    val role: String = "Cashier",
    val date: String, // e.g. "11 Nov 2026" or "2026-11-11"
    val checkInTime: Long = System.currentTimeMillis(),
    val checkOutTime: Long? = null,
    val status: String = "PRESENT", // "PRESENT", "LATE", "ABSENT", "ON_BREAK"
    val notes: String = ""
)

@Entity(tableName = "staff_payroll")
data class StaffPayrollEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val staffId: String,
    val staffName: String,
    val month: String, // e.g. "November 2026"
    val baseSalary: Double = 24000.0,
    val paidSalary: Double = 24000.0,
    val pendingSalary: Double = 0.0,
    val advanceAmount: Double = 0.0,
    val incentiveAmount: Double = 0.0,
    val deductionAmount: Double = 0.0,
    val expenseId: Long? = null, // Linked to Expenses -> Staff Payment
    val updatedAt: Long = System.currentTimeMillis()
)
