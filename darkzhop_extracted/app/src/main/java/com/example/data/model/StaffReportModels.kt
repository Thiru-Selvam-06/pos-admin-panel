package com.example.data.model

import java.math.BigDecimal

data class StaffMember(
    val staffId: String,
    val displayName: String,
    val role: String = "Staff",
    val isActive: Boolean = true
)

data class StaffPaymentBreakdown(
    val method: String, // e.g. "Cash", "UPI", "Card", "Bank Transfer", "Other"
    val rawMethod: String,
    val amount: BigDecimal,
    val count: Int,
    val percentage: Double // 0.0 to 100.0
)

data class StaffBillItem(
    val saleId: Long,
    val receiptNumber: String,
    val timestamp: Long,
    val formattedDate: String,
    val formattedTime: String,
    val paymentMethod: String,
    val amount: BigDecimal,
    val status: String,
    val customerName: String,
    val originalSaleWithItems: SaleWithItems
)

data class StaffCreditCollectionItem(
    val paymentId: Long,
    val paymentNumber: String,
    val timestamp: Long,
    val formattedDate: String,
    val formattedTime: String,
    val amount: BigDecimal,
    val paymentMethod: String,
    val customerName: String,
    val notes: String
)

data class StaffActivityItem(
    val saleId: Long,
    val receiptNumber: String,
    val action: String, // e.g. "Cancelled", "Refunded", "Adjusted"
    val timestamp: Long,
    val formattedDate: String,
    val formattedTime: String,
    val amount: BigDecimal,
    val user: String,
    val reason: String
)

data class StaffReportItem(
    val staffId: String,
    val staffName: String,
    val displayName: String = staffName,
    val billCount: Int,
    val totalRevenue: BigDecimal,
    val avgBillValue: BigDecimal,
    val revenueSharePercentage: Double,
    val paymentBreakdown: List<StaffPaymentBreakdown>,
    val bills: List<StaffBillItem>,
    val creditCollections: List<StaffCreditCollectionItem>,
    val totalCreditCollectionsAmount: BigDecimal,
    val creditCollectionsCount: Int,
    val activityItems: List<StaffActivityItem>
)

data class StaffReportData(
    val periodLabel: String,
    val formattedDateRange: String,
    val totalRevenue: BigDecimal,
    val totalBills: Int,
    val activeStaffCount: Int,
    val avgBillValue: BigDecimal,
    val topRevenueStaffName: String?,
    val topRevenueStaffAmount: BigDecimal?,
    val mostBillsStaffName: String?,
    val mostBillsStaffCount: Int?,
    val activeStaffList: List<StaffReportItem>,
    val allStaffList: List<StaffReportItem>,
    val hasData: Boolean
)
