package com.example.data.repository

import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.SaleWithItems
import com.example.data.model.StaffActivityItem
import com.example.data.model.StaffBillItem
import com.example.data.model.StaffCreditCollectionItem
import com.example.data.model.StaffMember
import com.example.data.model.StaffPaymentBreakdown
import com.example.data.model.StaffReportData
import com.example.data.model.StaffReportItem
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object StaffReportEngine {

    fun generateStaffReport(
        salesWithItems: List<SaleWithItems>,
        customerPayments: List<CustomerPaymentEntity>,
        startTime: Long,
        endTime: Long,
        periodLabel: String,
        formattedDateRange: String,
        configuredStaff: List<StaffMember> = emptyList(),
        knownStaffNames: List<String> = emptyList()
    ): StaffReportData {
        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)
        val timeFormat = SimpleDateFormat("hh:mm a", Locale.US)

        // Resolve staff directory
        val staffDirectory = mutableListOf<StaffMember>()
        staffDirectory.addAll(configuredStaff)
        for (known in knownStaffNames) {
            val trimmed = known.trim()
            if (trimmed.isNotBlank() && staffDirectory.none { it.displayName.equals(trimmed, ignoreCase = true) }) {
                staffDirectory.add(
                    StaffMember(
                        staffId = "staff_${trimmed.lowercase().replace(" ", "_").filter { it.isLetterOrDigit() || it == '_' }}",
                        displayName = trimmed
                    )
                )
            }
        }

        // Helper to resolve stable staffId and displayName
        fun resolveStaffInfo(rawName: String): Pair<String, String> {
            val trimmed = rawName.trim()
            if (trimmed.isBlank()) {
                return Pair("staff_unassigned", "Unassigned")
            }
            val match = staffDirectory.find {
                it.displayName.equals(trimmed, ignoreCase = true) || it.staffId.equals(trimmed, ignoreCase = true)
            }
            return if (match != null) {
                Pair(match.staffId, match.displayName)
            } else {
                val cleanId = "staff_${trimmed.lowercase().replace(" ", "_").filter { it.isLetterOrDigit() || it == '_' }}"
                Pair(cleanId, trimmed)
            }
        }

        // Filter sales within timeframe (both boundaries inclusive)
        val salesInPeriod = salesWithItems.filter { it.sale.timestamp in startTime..endTime }

        // Finalized sales: exclude CANCELLED and DRAFT
        val finalizedSales = salesInPeriod.filter {
            val status = it.sale.status.uppercase(Locale.US).trim()
            status !in listOf("CANCELLED", "DRAFT")
        }

        // Cancelled / Activity sales in timeframe
        val cancelledSales = salesInPeriod.filter {
            it.sale.status.uppercase(Locale.US).trim() == "CANCELLED"
        }

        // Calculate total revenue and bills using BigDecimal
        var totalRevenue = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        for (item in finalizedSales) {
            val amt = BigDecimal.valueOf(item.sale.totalAmount).setScale(2, RoundingMode.HALF_UP)
            totalRevenue = totalRevenue.add(amt)
        }

        val totalBills = finalizedSales.size
        val avgBillValue = if (totalBills > 0) {
            totalRevenue.divide(BigDecimal.valueOf(totalBills.toLong()), 2, RoundingMode.HALF_UP)
        } else {
            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        }

        // Credit payments in timeframe
        val validCreditPayments = customerPayments.filter {
            it.timestamp in startTime..endTime && !it.isReversed
        }

        // Group finalized sales by staff identifier
        val groupedByStaff = finalizedSales.groupBy {
            resolveStaffInfo(it.sale.cashierName)
        }

        // Group cancelled sales by staff identifier
        val cancelledByStaff = cancelledSales.groupBy {
            resolveStaffInfo(it.sale.cashierName)
        }

        // Build active staff items (only staff who handled >= 1 finalized bill)
        val activeStaffList = mutableListOf<StaffReportItem>()

        for ((staffInfo, staffSales) in groupedByStaff) {
            val (staffId, staffName) = staffInfo
            var staffRevenue = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            val billItems = mutableListOf<StaffBillItem>()

            for (saleItem in staffSales.sortedByDescending { it.sale.timestamp }) {
                val amt = BigDecimal.valueOf(saleItem.sale.totalAmount).setScale(2, RoundingMode.HALF_UP)
                staffRevenue = staffRevenue.add(amt)

                val displayReceipt = if (saleItem.sale.receiptNumber.startsWith("#")) {
                    saleItem.sale.receiptNumber
                } else {
                    "#${saleItem.sale.receiptNumber}"
                }

                billItems.add(
                    StaffBillItem(
                        saleId = saleItem.sale.id,
                        receiptNumber = displayReceipt,
                        timestamp = saleItem.sale.timestamp,
                        formattedDate = dateFormat.format(Date(saleItem.sale.timestamp)),
                        formattedTime = timeFormat.format(Date(saleItem.sale.timestamp)),
                        paymentMethod = normalizePaymentMethod(saleItem.sale.paymentMethod),
                        amount = amt,
                        status = saleItem.sale.status,
                        customerName = saleItem.sale.customerName,
                        originalSaleWithItems = saleItem
                    )
                )
            }

            val billCount = billItems.size
            val staffAvgBill = if (billCount > 0) {
                staffRevenue.divide(BigDecimal.valueOf(billCount.toLong()), 2, RoundingMode.HALF_UP)
            } else {
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            }

            val revenueShare = if (totalRevenue > BigDecimal.ZERO) {
                staffRevenue.multiply(BigDecimal.valueOf(100))
                    .divide(totalRevenue, 2, RoundingMode.HALF_UP)
                    .toDouble()
            } else {
                0.0
            }

            // Payment breakdown for this staff
            val paymentGroups = staffSales.groupBy { normalizePaymentMethod(it.sale.paymentMethod) }
            val paymentBreakdown = paymentGroups.map { (method, sales) ->
                var methodAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                for (s in sales) {
                    methodAmount = methodAmount.add(
                        BigDecimal.valueOf(s.sale.totalAmount).setScale(2, RoundingMode.HALF_UP)
                    )
                }
                val pct = if (staffRevenue > BigDecimal.ZERO) {
                    methodAmount.multiply(BigDecimal.valueOf(100))
                        .divide(staffRevenue, 2, RoundingMode.HALF_UP)
                        .toDouble()
                } else {
                    0.0
                }
                StaffPaymentBreakdown(
                    method = method,
                    rawMethod = sales.firstOrNull()?.sale?.paymentMethod ?: method,
                    amount = methodAmount,
                    count = sales.size,
                    percentage = pct
                )
            }.sortedByDescending { it.amount }

            // Credit collections received by this staff (Received By, NOT Billed By)
            val staffCreditCollections = validCreditPayments
                .filter {
                    val pStaff = resolveStaffInfo(it.receivedBy)
                    pStaff.first == staffId || pStaff.second.equals(staffName, ignoreCase = true)
                }
                .map { payment ->
                    val amt = BigDecimal.valueOf(payment.amount).setScale(2, RoundingMode.HALF_UP)
                    StaffCreditCollectionItem(
                        paymentId = payment.id,
                        paymentNumber = payment.paymentNumber,
                        timestamp = payment.timestamp,
                        formattedDate = dateFormat.format(Date(payment.timestamp)),
                        formattedTime = timeFormat.format(Date(payment.timestamp)),
                        amount = amt,
                        paymentMethod = normalizePaymentMethod(payment.paymentMethod),
                        customerName = payment.customerName,
                        notes = payment.notes
                    )
                }.sortedByDescending { it.timestamp }

            var totalCreditReceived = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            for (c in staffCreditCollections) {
                totalCreditReceived = totalCreditReceived.add(c.amount)
            }

            // Activity (cancelled bills handled by this staff)
            val staffCancelled = cancelledByStaff[staffInfo] ?: emptyList()
            val activityItems = staffCancelled.map { saleItem ->
                val amt = BigDecimal.valueOf(saleItem.sale.totalAmount).setScale(2, RoundingMode.HALF_UP)
                val displayReceipt = if (saleItem.sale.receiptNumber.startsWith("#")) {
                    saleItem.sale.receiptNumber
                } else {
                    "#${saleItem.sale.receiptNumber}"
                }
                StaffActivityItem(
                    saleId = saleItem.sale.id,
                    receiptNumber = displayReceipt,
                    action = "Cancelled",
                    timestamp = saleItem.sale.timestamp,
                    formattedDate = dateFormat.format(Date(saleItem.sale.timestamp)),
                    formattedTime = timeFormat.format(Date(saleItem.sale.timestamp)),
                    amount = amt,
                    user = staffName,
                    reason = saleItem.sale.customerNote.ifBlank { "Bill marked as cancelled" }
                )
            }.sortedByDescending { it.timestamp }

            activeStaffList.add(
                StaffReportItem(
                    staffId = staffId,
                    staffName = staffName,
                    displayName = staffName,
                    billCount = billCount,
                    totalRevenue = staffRevenue,
                    avgBillValue = staffAvgBill,
                    revenueSharePercentage = revenueShare,
                    paymentBreakdown = paymentBreakdown,
                    bills = billItems,
                    creditCollections = staffCreditCollections,
                    totalCreditCollectionsAmount = totalCreditReceived,
                    creditCollectionsCount = staffCreditCollections.size,
                    activityItems = activityItems
                )
            )
        }

        // Sort active staff by revenue descending, then bill count descending
        activeStaffList.sortWith(
            compareByDescending<StaffReportItem> { it.totalRevenue }.thenByDescending { it.billCount }
        )

        val activeStaffCount = activeStaffList.size

        // Build allStaffList (includes configured staff with 0 bills in period)
        val allStaffMap = activeStaffList.associateBy { it.staffId }.toMutableMap()

        for (member in staffDirectory) {
            if (!allStaffMap.containsKey(member.staffId)) {
                // Check if this inactive staff received any credit collections
                val staffCreditCollections = validCreditPayments
                    .filter {
                        val pStaff = resolveStaffInfo(it.receivedBy)
                        pStaff.first == member.staffId || pStaff.second.equals(member.displayName, ignoreCase = true)
                    }
                    .map { payment ->
                        val amt = BigDecimal.valueOf(payment.amount).setScale(2, RoundingMode.HALF_UP)
                        StaffCreditCollectionItem(
                            paymentId = payment.id,
                            paymentNumber = payment.paymentNumber,
                            timestamp = payment.timestamp,
                            formattedDate = dateFormat.format(Date(payment.timestamp)),
                            formattedTime = timeFormat.format(Date(payment.timestamp)),
                            amount = amt,
                            paymentMethod = normalizePaymentMethod(payment.paymentMethod),
                            customerName = payment.customerName,
                            notes = payment.notes
                        )
                    }.sortedByDescending { it.timestamp }

                var totalCreditReceived = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                for (c in staffCreditCollections) {
                    totalCreditReceived = totalCreditReceived.add(c.amount)
                }

                allStaffMap[member.staffId] = StaffReportItem(
                    staffId = member.staffId,
                    staffName = member.displayName,
                    displayName = member.displayName,
                    billCount = 0,
                    totalRevenue = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    avgBillValue = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    revenueSharePercentage = 0.0,
                    paymentBreakdown = emptyList(),
                    bills = emptyList(),
                    creditCollections = staffCreditCollections,
                    totalCreditCollectionsAmount = totalCreditReceived,
                    creditCollectionsCount = staffCreditCollections.size,
                    activityItems = emptyList()
                )
            }
        }

        val allStaffList = allStaffMap.values.sortedWith(
            compareByDescending<StaffReportItem> { it.totalRevenue }.thenBy { it.staffName }
        )

        // Compact insights
        val topRevenueStaff = activeStaffList.maxByOrNull { it.totalRevenue }
        val mostBillsStaff = activeStaffList.maxByOrNull { it.billCount }

        return StaffReportData(
            periodLabel = periodLabel,
            formattedDateRange = formattedDateRange,
            totalRevenue = totalRevenue,
            totalBills = totalBills,
            activeStaffCount = activeStaffCount,
            avgBillValue = avgBillValue,
            topRevenueStaffName = if (topRevenueStaff != null && topRevenueStaff.totalRevenue > BigDecimal.ZERO) topRevenueStaff.displayName else null,
            topRevenueStaffAmount = if (topRevenueStaff != null && topRevenueStaff.totalRevenue > BigDecimal.ZERO) topRevenueStaff.totalRevenue else null,
            mostBillsStaffName = if (mostBillsStaff != null && mostBillsStaff.billCount > 0) mostBillsStaff.displayName else null,
            mostBillsStaffCount = if (mostBillsStaff != null && mostBillsStaff.billCount > 0) mostBillsStaff.billCount else null,
            activeStaffList = activeStaffList,
            allStaffList = allStaffList,
            hasData = totalBills > 0
        )
    }

    fun normalizePaymentMethod(rawMethod: String): String {
        return when (rawMethod.uppercase(Locale.US).trim()) {
            "CASH" -> "Cash"
            "CARD" -> "Card"
            "QR_UPI", "UPI" -> "UPI"
            "BANK_TRANSFER", "BANK" -> "Bank Transfer"
            "CREDIT" -> "Credit"
            "GIFT_CARD" -> "Gift Card"
            else -> rawMethod.replace("_", " ").lowercase(Locale.US).replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
            }
        }
    }
}
