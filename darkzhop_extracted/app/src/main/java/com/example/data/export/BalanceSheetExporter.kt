package com.example.data.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.BalanceSheetReportData
import com.example.data.util.CurrencyFormatter
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.Date
import java.util.Locale

object BalanceSheetExporter {

    private const val UTF8_BOM = "\uFEFF"

    fun generateBalanceSheetCsv(
        data: BalanceSheetReportData,
        storeName: String,
        storeGstin: String,
        targetFile: File
    ) {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)

        // Store & Report Header
        sb.append(escape(storeName)).append("\n")
        if (storeGstin.isNotBlank()) {
            sb.append("GSTIN: ").append(escape(storeGstin)).append("\n")
        }
        sb.append("BALANCE SHEET REPORT\n")
        sb.append("Period:,").append(escape(data.periodLabel)).append(",Date Range:,").append(escape(data.formattedDateRange)).append("\n\n")

        // 1. Executive KPI Summary
        sb.append("EXECUTIVE SUMMARY (Net Position = Sales - Expenses)\n")
        sb.append("Metric,Amount\n")
        sb.append("Sales,").append(formatAmount(data.kpi.sales.toDouble())).append("\n")
        sb.append("Expenses,").append(formatAmount(data.kpi.expenses.toDouble())).append("\n")
        sb.append("Cash Collected,").append(formatAmount(data.kpi.cashCollected.toDouble())).append("\n")
        sb.append("Net Position,").append(formatAmount(data.kpi.netPosition.toDouble())).append("\n\n")

        // 2. Secondary Metrics
        sb.append("SECONDARY SUMMARY\n")
        sb.append("Total Finalized Bills,").append(data.secondary.billCount).append("\n")
        sb.append("Outstanding Credit,").append(formatAmount(data.secondary.outstandingCredit.toDouble())).append("\n")
        sb.append("Credit Sales Amount,").append(formatAmount(data.secondary.creditSalesAmount.toDouble())).append("\n")
        sb.append("Credit Collected,").append(formatAmount(data.secondary.creditCollectedAmount.toDouble())).append("\n")
        sb.append("Total Discounts,").append(formatAmount(data.secondary.totalDiscounts.toDouble())).append("\n\n")

        // 3. Collection Mix
        sb.append("SALES COLLECTION MIX\n")
        sb.append("Immediate Sales (Cash/Card/UPI),").append(formatAmount(data.collectionMix.immediateSalesAmount.toDouble()))
            .append(",").append(String.format(Locale.US, "%.1f%%", data.collectionMix.immediatePercentage)).append("\n")
        sb.append("Credit Sales,").append(formatAmount(data.collectionMix.creditSalesAmount.toDouble()))
            .append(",").append(String.format(Locale.US, "%.1f%%", data.collectionMix.creditPercentage)).append("\n")
        sb.append("Outstanding at Period End,").append(formatAmount(data.collectionMix.outstandingAtPeriodEnd.toDouble())).append("\n\n")

        // 4. Daily / Monthly breakdown
        if (data.dailyItems.isNotEmpty()) {
            sb.append("DAILY BREAKDOWN\n")
            sb.append("Date,Sales,Expenses,Net Position,Bills,Credit Sales,Credit Collected,Discounts\n")
            for (day in data.dailyItems) {
                sb.append(escape(day.formattedDate)).append(",")
                    .append(formatAmount(day.sales.toDouble())).append(",")
                    .append(formatAmount(day.expenses.toDouble())).append(",")
                    .append(formatAmount(day.netPosition.toDouble())).append(",")
                    .append(day.billCount).append(",")
                    .append(formatAmount(day.creditSales.toDouble())).append(",")
                    .append(formatAmount(day.creditCollected.toDouble())).append(",")
                    .append(formatAmount(day.discounts.toDouble())).append("\n")
            }
            sb.append("\n")
        }

        if (data.monthlyItems.isNotEmpty()) {
            sb.append("MONTHLY BREAKDOWN\n")
            sb.append("Month,Sales,Expenses,Net Position,Bills,Cash Collected,Credit Collected,Outstanding Credit\n")
            for (m in data.monthlyItems) {
                sb.append(escape(m.monthName)).append(",")
                    .append(formatAmount(m.sales.toDouble())).append(",")
                    .append(formatAmount(m.expenses.toDouble())).append(",")
                    .append(formatAmount(m.netPosition.toDouble())).append(",")
                    .append(m.billCount).append(",")
                    .append(formatAmount(m.cashCollected.toDouble())).append(",")
                    .append(formatAmount(m.creditCollected.toDouble())).append(",")
                    .append(formatAmount(m.outstandingCredit.toDouble())).append("\n")
            }
            sb.append("\n")
        }

        // 5. Itemized Transactions
        if (data.transactions.isNotEmpty()) {
            sb.append("DETAILED TRANSACTIONS\n")
            sb.append("Type,Title,Date,Details,Staff/Party,Amount\n")
            for (tx in data.transactions) {
                val party = when {
                    tx.customerName.isNotBlank() && tx.staffName.isNotBlank() -> "${tx.customerName} (${tx.staffName})"
                    tx.customerName.isNotBlank() -> tx.customerName
                    tx.staffName.isNotBlank() -> tx.staffName
                    else -> "-"
                }
                val signedAmt = if (tx.isPositive) "+${formatAmount(tx.amount.toDouble())}" else "-${formatAmount(tx.amount.toDouble())}"
                sb.append(escape(tx.type.label)).append(",")
                    .append(escape(tx.title)).append(",")
                    .append(escape(tx.formattedDate)).append(",")
                    .append(escape(tx.categoryOrMethod)).append(",")
                    .append(escape(party)).append(",")
                    .append(signedAmt).append("\n")
            }
        }

        FileOutputStream(targetFile).use { fos ->
            fos.write(sb.toString().toByteArray(StandardCharsets.UTF_8))
        }
    }

    fun generateBalanceSheetPdf(
        data: BalanceSheetReportData,
        storeName: String,
        storeGstin: String,
        targetFile: File
    ) {
        val pdfDoc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdfDoc.startPage(pageInfo)
        val canvas = page.canvas

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Indigo Top Banner
        paint.color = Color.parseColor("#4F46E5")
        canvas.drawRect(20f, 20f, 575f, 85f, paint)

        paint.color = Color.WHITE
        paint.textSize = 18f
        paint.isFakeBoldText = true
        canvas.drawText(storeName.ifBlank { "POS Store" }, 35f, 48f, paint)

        paint.textSize = 10f
        paint.isFakeBoldText = false
        val gstinStr = if (storeGstin.isNotBlank()) "GSTIN: $storeGstin  |  " else ""
        canvas.drawText("${gstinStr}Balance Sheet Financial Summary", 35f, 68f, paint)

        // Subtitle
        paint.color = Color.parseColor("#0F172A")
        paint.textSize = 15f
        paint.isFakeBoldText = true
        canvas.drawText("Balance Sheet Report", 20f, 115f, paint)

        paint.color = Color.parseColor("#64748B")
        paint.textSize = 10f
        paint.isFakeBoldText = false
        canvas.drawText("Period: ${data.periodLabel} (${data.formattedDateRange})", 20f, 132f, paint)
        canvas.drawText("Net Position = Sales - Expenses. Data sourced from finalized POS transactions.", 20f, 146f, paint)

        paint.color = Color.parseColor("#E2E8F0")
        canvas.drawLine(20f, 156f, 575f, 156f, paint)

        var y = 175f

        // 2x2 KPI Box
        paint.color = Color.parseColor("#F8FAFC")
        canvas.drawRoundRect(20f, y, 575f, y + 100f, 12f, 12f, paint)

        // Divider
        paint.color = Color.parseColor("#E2E8F0")
        canvas.drawLine(297f, y + 8f, 297f, y + 92f, paint)
        canvas.drawLine(30f, y + 50f, 565f, y + 50f, paint)

        // KPI 1: Sales
        paint.color = Color.parseColor("#64748B")
        paint.textSize = 10f
        canvas.drawText("Total Sales", 35f, y + 22f, paint)
        paint.color = Color.parseColor("#0F172A")
        paint.textSize = 14f
        paint.isFakeBoldText = true
        canvas.drawText(CurrencyFormatter.formatInr(data.kpi.sales.toDouble()), 35f, y + 40f, paint)

        // KPI 2: Expenses
        paint.isFakeBoldText = false
        paint.color = Color.parseColor("#64748B")
        paint.textSize = 10f
        canvas.drawText("Total Expenses", 310f, y + 22f, paint)
        paint.color = Color.parseColor("#DC2626")
        paint.textSize = 14f
        paint.isFakeBoldText = true
        canvas.drawText(CurrencyFormatter.formatInr(data.kpi.expenses.toDouble()), 310f, y + 40f, paint)

        // KPI 3: Cash Collected
        paint.isFakeBoldText = false
        paint.color = Color.parseColor("#64748B")
        paint.textSize = 10f
        canvas.drawText("Cash Collected", 35f, y + 72f, paint)
        paint.color = Color.parseColor("#16A34A")
        paint.textSize = 14f
        paint.isFakeBoldText = true
        canvas.drawText(CurrencyFormatter.formatInr(data.kpi.cashCollected.toDouble()), 35f, y + 90f, paint)

        // KPI 4: Net Position
        paint.isFakeBoldText = false
        paint.color = Color.parseColor("#64748B")
        paint.textSize = 10f
        canvas.drawText("Net Position (Sales - Expenses)", 310f, y + 72f, paint)
        paint.color = Color.parseColor("#4F46E5")
        paint.textSize = 14f
        paint.isFakeBoldText = true
        canvas.drawText(CurrencyFormatter.formatInr(data.kpi.netPosition.toDouble()), 310f, y + 90f, paint)

        y += 120f

        // Secondary Metrics Strip
        paint.isFakeBoldText = false
        paint.color = Color.parseColor("#1E293B")
        paint.textSize = 11f
        paint.isFakeBoldText = true
        canvas.drawText("Operational Metrics", 20f, y, paint)
        y += 16f

        paint.isFakeBoldText = false
        paint.color = Color.parseColor("#334155")
        paint.textSize = 10f
        val secText = "${data.secondary.billCount} Bills  •  Outstanding Credit: ${CurrencyFormatter.formatInr(data.secondary.outstandingCredit.toDouble())}  •  Credit Collected: ${CurrencyFormatter.formatInr(data.secondary.creditCollectedAmount.toDouble())}  •  Discounts: ${CurrencyFormatter.formatInr(data.secondary.totalDiscounts.toDouble())}"
        canvas.drawText(secText, 20f, y, paint)
        y += 24f

        // Recent Activity / Transactions Section
        paint.color = Color.parseColor("#1E293B")
        paint.textSize = 11f
        paint.isFakeBoldText = true
        canvas.drawText("Activity Snapshot (Up to 15 transactions)", 20f, y, paint)
        y += 16f

        paint.color = Color.parseColor("#F1F5F9")
        canvas.drawRect(20f, y - 10f, 575f, y + 10f, paint)
        paint.color = Color.parseColor("#64748B")
        paint.textSize = 9f
        paint.isFakeBoldText = true
        canvas.drawText("Type", 25f, y + 3f, paint)
        canvas.drawText("Title", 80f, y + 3f, paint)
        canvas.drawText("Date & Time", 250f, y + 3f, paint)
        canvas.drawText("Party / Staff", 380f, y + 3f, paint)
        canvas.drawText("Amount", 510f, y + 3f, paint)
        y += 18f

        paint.isFakeBoldText = false
        paint.textSize = 9f

        val displayTxs = data.transactions.take(15)
        for (tx in displayTxs) {
            paint.color = when (tx.type) {
                com.example.data.model.BalanceSheetTransactionType.SALES -> Color.parseColor("#16A34A")
                com.example.data.model.BalanceSheetTransactionType.EXPENSES -> Color.parseColor("#DC2626")
                com.example.data.model.BalanceSheetTransactionType.CREDIT -> Color.parseColor("#4F46E5")
                com.example.data.model.BalanceSheetTransactionType.COLLECTIONS -> Color.parseColor("#0284C7")
                else -> Color.parseColor("#334155")
            }
            canvas.drawText(tx.type.label, 25f, y, paint)

            paint.color = Color.parseColor("#0F172A")
            val cleanTitle = if (tx.title.length > 28) tx.title.take(26) + ".." else tx.title
            canvas.drawText(cleanTitle, 80f, y, paint)

            paint.color = Color.parseColor("#64748B")
            canvas.drawText(tx.subtitle.take(24), 250f, y, paint)

            val party = (tx.customerName.ifBlank { tx.staffName }).take(18)
            canvas.drawText(party.ifBlank { "-" }, 380f, y, paint)

            paint.color = if (tx.isPositive) Color.parseColor("#16A34A") else Color.parseColor("#DC2626")
            val amtStr = if (tx.isPositive) "+${CurrencyFormatter.formatInr(tx.amount.toDouble())}" else "-${CurrencyFormatter.formatInr(tx.amount.toDouble())}"
            canvas.drawText(amtStr, 510f, y, paint)

            y += 18f
            if (y > 800f) break
        }

        // Footer
        paint.color = Color.parseColor("#94A3B8")
        paint.textSize = 8f
        canvas.drawText("Generated on ${java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())} • POS Balance Sheet System", 20f, 825f, paint)

        pdfDoc.finishPage(page)

        try {
            FileOutputStream(targetFile).use { fos ->
                pdfDoc.writeTo(fos)
            }
        } finally {
            try { pdfDoc.close() } catch (_: Exception) {}
        }
    }

    fun createShareIntent(context: Context, file: File, mimeType: String, subject: String): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun formatSummaryTextForPrint(data: BalanceSheetReportData, storeName: String): String {
        val sb = StringBuilder()
        sb.append(storeName.ifBlank { "POS Store" }).append("\n")
        sb.append("BALANCE SHEET REPORT\n")
        sb.append("Period: ").append(data.periodLabel).append("\n")
        sb.append("Date: ").append(data.formattedDateRange).append("\n")
        sb.append("--------------------------------\n")
        sb.append("Sales:        ").append(CurrencyFormatter.formatInr(data.kpi.sales.toDouble())).append("\n")
        sb.append("Expenses:     ").append(CurrencyFormatter.formatInr(data.kpi.expenses.toDouble())).append("\n")
        sb.append("Cash In:      ").append(CurrencyFormatter.formatInr(data.kpi.cashCollected.toDouble())).append("\n")
        sb.append("Net Position: ").append(CurrencyFormatter.formatInr(data.kpi.netPosition.toDouble())).append("\n")
        sb.append("--------------------------------\n")
        sb.append("Bills:        ").append(data.secondary.billCount).append("\n")
        sb.append("Outstanding:  ").append(CurrencyFormatter.formatInr(data.secondary.outstandingCredit.toDouble())).append("\n")
        sb.append("Collected:    ").append(CurrencyFormatter.formatInr(data.secondary.creditCollectedAmount.toDouble())).append("\n")
        sb.append("Discounts:    ").append(CurrencyFormatter.formatInr(data.secondary.totalDiscounts.toDouble())).append("\n")
        sb.append("================================\n")
        return sb.toString()
    }

    private fun escape(s: String): String {
        return if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
            "\"${s.replace("\"", "\"\"")}\""
        } else {
            s
        }
    }

    private fun formatAmount(amount: Double): String {
        return String.format(Locale.US, "%.2f", amount)
    }
}
