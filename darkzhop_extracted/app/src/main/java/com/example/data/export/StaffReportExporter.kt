package com.example.data.export

import com.example.data.model.StaffReportData
import com.example.data.util.CurrencyFormatter
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets

object StaffReportExporter {

    private const val UTF8_BOM = "\uFEFF"

    fun generateStaffReportCsv(
        data: StaffReportData,
        storeName: String,
        storeGstin: String,
        targetFile: File
    ) {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)

        // Store and Report Header
        sb.append(escape(storeName)).append("\n")
        if (storeGstin.isNotBlank()) {
            sb.append(escape(storeGstin)).append("\n")
        }
        sb.append("STAFF REPORT\n")
        sb.append("Period:,").append(escape(data.periodLabel)).append(",Date Range:,").append(escape(data.formattedDateRange)).append("\n\n")

        // Overall KPIs
        sb.append("EXECUTIVE SUMMARY\n")
        sb.append("Total Revenue,").append(formatAmount(data.totalRevenue.toDouble())).append("\n")
        sb.append("Total Bills,").append(data.totalBills).append("\n")
        sb.append("Active Staff,").append(data.activeStaffCount).append("\n")
        sb.append("Average Bill Value,").append(formatAmount(data.avgBillValue.toDouble())).append("\n\n")

        // Staff Performance Table
        sb.append("STAFF SALES SUMMARY\n")
        sb.append("Staff Name,Bills Handled,Total Revenue,Avg Bill Value,Revenue Share %\n")
        for (staff in data.activeStaffList) {
            sb.append(escape(staff.staffName)).append(",")
                .append(staff.billCount).append(",")
                .append(formatAmount(staff.totalRevenue.toDouble())).append(",")
                .append(formatAmount(staff.avgBillValue.toDouble())).append(",")
                .append(String.format(java.util.Locale.US, "%.1f%%", staff.revenueSharePercentage))
                .append("\n")
        }
        sb.append("\n")

        // Itemized Bills Section
        val allBills = data.activeStaffList.flatMap { staff ->
            staff.bills.map { bill -> Pair(staff.staffName, bill) }
        }.sortedByDescending { it.second.timestamp }

        if (allBills.isNotEmpty()) {
            sb.append("ITEMIZED BILL DETAILS\n")
            sb.append("Bill Number,Date & Time,Billed By,Payment Method,Amount,Status\n")
            for ((staffName, bill) in allBills) {
                sb.append(escape(bill.receiptNumber)).append(",")
                    .append(escape("${bill.formattedDate} ${bill.formattedTime}")).append(",")
                    .append(escape(staffName)).append(",")
                    .append(escape(bill.paymentMethod)).append(",")
                    .append(formatAmount(bill.amount.toDouble())).append(",")
                    .append(escape(bill.status))
                    .append("\n")
            }
            sb.append("\n")
        }

        // Separate Credit Collections Received Section
        val allCreditCollections = data.activeStaffList.flatMap { staff ->
            staff.creditCollections.map { coll -> Pair(staff.staffName, coll) }
        }.sortedByDescending { it.second.timestamp }

        if (allCreditCollections.isNotEmpty()) {
            sb.append("CREDIT COLLECTIONS RECEIVED (SEPARATE FROM SALES REVENUE)\n")
            sb.append("Payment Number,Date & Time,Received By (Staff),Customer Name,Payment Method,Amount,Notes\n")
            for ((staffName, coll) in allCreditCollections) {
                sb.append(escape(coll.paymentNumber)).append(",")
                    .append(escape("${coll.formattedDate} ${coll.formattedTime}")).append(",")
                    .append(escape(staffName)).append(",")
                    .append(escape(coll.customerName)).append(",")
                    .append(escape(coll.paymentMethod)).append(",")
                    .append(formatAmount(coll.amount.toDouble())).append(",")
                    .append(escape(coll.notes))
                    .append("\n")
            }
        }

        FileOutputStream(targetFile).use { fos ->
            fos.write(sb.toString().toByteArray(StandardCharsets.UTF_8))
        }
    }

    private fun escape(text: String): String {
        return if (text.contains(",") || text.contains("\"") || text.contains("\n")) {
            "\"" + text.replace("\"", "\"\"") + "\""
        } else {
            text
        }
    }

    private fun formatAmount(amount: Double): String {
        return String.format(java.util.Locale.US, "%.2f", amount)
    }
}
