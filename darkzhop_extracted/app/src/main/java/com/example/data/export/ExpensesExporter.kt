package com.example.data.export

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.ExpenseRecordUiModel
import com.example.data.model.ExpensesOverviewData
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Exporter for the POS Expenses Management Module.
 * Generates reconciled PDF and CSV reports and triggers Android Share sheets via FileProvider.
 */
object ExpensesExporter {

    private const val UTF8_BOM = "\uFEFF"

    fun generateCsv(
        overviewData: ExpensesOverviewData,
        storeName: String = "POS Store",
        currencySymbol: String = "₹"
    ): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.append(escape(storeName)).append("\n")
        sb.append("EXPENSES REPORT\n")
        sb.append("Period,").append(escape(overviewData.formattedDateRange)).append("\n")
        sb.append("Status Tab,").append(escape(overviewData.filterState.statusTab.label)).append("\n\n")

        sb.append("SUMMARY KPIs\n")
        sb.append("Metric,Value\n")
        sb.append("Total Expenses ($currencySymbol),").append(formatAmount(overviewData.totalExpenses)).append("\n")
        sb.append("Paid ($currencySymbol),").append(formatAmount(overviewData.totalPaid)).append("\n")
        sb.append("Due ($currencySymbol),").append(formatAmount(overviewData.totalDue)).append("\n")
        sb.append("Outstanding Expenses Count,").append(overviewData.outstandingCount).append("\n")
        sb.append("Active Categories Count,").append(overviewData.activeCategoriesCount).append("\n\n")

        sb.append("CATEGORY BREAKDOWN\n")
        sb.append("Category,Records,Amount ($currencySymbol),Share (%)\n")
        for (cat in overviewData.categoryBreakdown) {
            sb.append(escape(cat.category.displayName)).append(",")
                .append(cat.recordCount).append(",")
                .append(formatAmount(cat.amount)).append(",")
                .append(String.format(Locale.US, "%.1f%%", cat.percentage)).append("\n")
        }
        sb.append("\n")

        sb.append("EXPENSE RECORDS (${overviewData.filterState.statusTab.label.uppercase(Locale.US)})\n")
        sb.append("Ref #,Date,Category,Subcategory,Vendor,Description,Payment Method,Total ($currencySymbol),Paid ($currencySymbol),Remaining ($currencySymbol),Status,Progress (%)\n")
        for (rec in overviewData.tabFilteredRecords) {
            sb.append(escape(rec.purchase.purchaseNumber)).append(",")
                .append(escape(rec.formattedDate)).append(",")
                .append(escape(rec.primaryCategory.displayName)).append(",")
                .append(escape(rec.subcategoryLabel)).append(",")
                .append(escape(rec.vendorName)).append(",")
                .append(escape(rec.descriptionText)).append(",")
                .append(escape(rec.primaryPaymentMethod)).append(",")
                .append(formatAmount(rec.totalAmount)).append(",")
                .append(formatAmount(rec.paidAmount)).append(",")
                .append(formatAmount(rec.remainingAmount)).append(",")
                .append(escape(rec.paymentStatus.displayLabel)).append(",")
                .append("${rec.paymentProgressPercent}%").append("\n")
        }

        return sb.toString()
    }

    fun generateCsvFile(
        context: Context,
        overviewData: ExpensesOverviewData,
        storeName: String = "POS Store",
        currencySymbol: String = "₹"
    ): File {
        val csvContent = generateCsv(overviewData, storeName, currencySymbol)
        val dir = File(context.cacheDir, "reports")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, "expenses_report_${System.currentTimeMillis()}.csv")
        FileOutputStream(file).use { fos ->
            fos.write(csvContent.toByteArray(StandardCharsets.UTF_8))
        }
        return file
    }

    fun generatePdfFile(
        context: Context,
        overviewData: ExpensesOverviewData,
        storeName: String = "POS Store",
        currencySymbol: String = "₹"
    ): File {
        val pdfDocument = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = pdfDocument.startPage(pageInfo)
        var canvas: Canvas = page.canvas
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        var y = 44f

        // Header
        paint.color = Color.parseColor("#4F46E5")
        paint.textSize = 11f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(storeName.uppercase(Locale.US), 40f, y, paint)

        y += 20f
        paint.color = Color.parseColor("#0F172A")
        paint.textSize = 18f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Expenses Report", 40f, y, paint)

        y += 16f
        paint.color = Color.parseColor("#64748B")
        paint.textSize = 10f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText(
            "Period: ${overviewData.formattedDateRange}  |  View: ${overviewData.filterState.statusTab.label}",
            40f,
            y,
            paint
        )

        y += 16f
        paint.color = Color.parseColor("#E2E8F0")
        paint.strokeWidth = 1f
        canvas.drawLine(40f, y, 555f, y, paint)

        // KPI Summary Row
        y += 22f
        paint.color = Color.parseColor("#0F172A")
        paint.textSize = 11f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Total: $currencySymbol${formatAmount(overviewData.totalExpenses)}", 40f, y, paint)

        paint.color = Color.parseColor("#16A34A")
        canvas.drawText("Paid: $currencySymbol${formatAmount(overviewData.totalPaid)}", 190f, y, paint)

        paint.color = Color.parseColor("#DC2626")
        canvas.drawText("Due: $currencySymbol${formatAmount(overviewData.totalDue)}", 340f, y, paint)

        paint.color = Color.parseColor("#4F46E5")
        canvas.drawText("Outstanding: ${overviewData.outstandingCount}", 465f, y, paint)

        // Category Breakdown
        y += 24f
        paint.color = Color.parseColor("#0F172A")
        paint.textSize = 12f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Category Breakdown", 40f, y, paint)

        y += 16f
        paint.textSize = 9.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.color = Color.parseColor("#334155")
        overviewData.categoryBreakdown.forEach { item ->
            val pctStr = String.format(Locale.US, "%.1f%%", item.percentage)
            canvas.drawText(
                "• ${item.category.displayName}: $currencySymbol${formatAmount(item.amount)} ($pctStr, ${item.recordCount} records)",
                48f,
                y,
                paint
            )
            y += 14f
        }

        y += 10f
        paint.color = Color.parseColor("#E2E8F0")
        canvas.drawLine(40f, y, 555f, y, paint)

        // Table Header
        y += 20f
        paint.color = Color.parseColor("#0F172A")
        paint.textSize = 9.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Date", 40f, y, paint)
        canvas.drawText("Category / Sub", 105f, y, paint)
        canvas.drawText("Vendor", 225f, y, paint)
        canvas.drawText("Total", 345f, y, paint)
        canvas.drawText("Paid", 415f, y, paint)
        canvas.drawText("Balance", 480f, y, paint)

        y += 8f
        paint.color = Color.parseColor("#CBD5E1")
        canvas.drawLine(40f, y, 555f, y, paint)
        y += 14f

        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.textSize = 9f

        for (rec in overviewData.tabFilteredRecords) {
            if (y > 780f) {
                pdfDocument.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                page = pdfDocument.startPage(pageInfo)
                canvas = page.canvas
                y = 44f
            }
            paint.color = Color.parseColor("#0F172A")
            canvas.drawText(rec.formattedDate, 40f, y, paint)
            canvas.drawText(
                "${rec.primaryCategory.shortLabel} • ${rec.subcategoryLabel}".take(22),
                105f,
                y,
                paint
            )
            canvas.drawText(rec.vendorName.take(20), 225f, y, paint)
            canvas.drawText("$currencySymbol${formatAmount(rec.totalAmount)}", 345f, y, paint)

            paint.color = Color.parseColor("#16A34A")
            canvas.drawText("$currencySymbol${formatAmount(rec.paidAmount)}", 415f, y, paint)

            paint.color = if (rec.remainingAmount > 0.005) Color.parseColor("#DC2626") else Color.parseColor("#64748B")
            canvas.drawText("$currencySymbol${formatAmount(rec.remainingAmount)}", 480f, y, paint)

            y += 16f
        }

        pdfDocument.finishPage(page)

        val dir = File(context.cacheDir, "reports")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, "expenses_report_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { fos ->
            pdfDocument.writeTo(fos)
        }
        pdfDocument.close()
        return file
    }

    fun generateSingleExpensePdfFile(
        context: Context,
        record: ExpenseRecordUiModel,
        storeName: String = "POS Store",
        currencySymbol: String = "₹"
    ): File {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        var y = 48f
        paint.color = Color.parseColor("#4F46E5")
        paint.textSize = 11f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(storeName.uppercase(Locale.US), 40f, y, paint)

        y += 22f
        paint.color = Color.parseColor("#0F172A")
        paint.textSize = 18f
        canvas.drawText("Expense Voucher — ${record.purchase.purchaseNumber}", 40f, y, paint)

        y += 18f
        paint.color = Color.parseColor("#64748B")
        paint.textSize = 11f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("Status: ${record.paymentStatus.displayLabel}  |  Date: ${record.formattedDate}", 40f, y, paint)

        y += 18f
        paint.color = Color.parseColor("#E2E8F0")
        canvas.drawLine(40f, y, 555f, y, paint)

        y += 24f
        paint.color = Color.parseColor("#0F172A")
        paint.textSize = 11f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Category: ${record.primaryCategory.displayName} (${record.subcategoryLabel})", 40f, y, paint)
        y += 18f
        canvas.drawText("Vendor: ${record.vendorName}", 40f, y, paint)
        y += 18f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("Description: ${record.descriptionText}", 40f, y, paint)
        y += 18f
        canvas.drawText("Payment Method: ${record.primaryPaymentMethod}", 40f, y, paint)

        y += 24f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Total Amount: $currencySymbol${formatAmount(record.totalAmount)}", 40f, y, paint)
        y += 16f
        paint.color = Color.parseColor("#16A34A")
        canvas.drawText("Paid Amount: $currencySymbol${formatAmount(record.paidAmount)}", 40f, y, paint)
        y += 16f
        paint.color = Color.parseColor("#DC2626")
        canvas.drawText("Remaining Balance: $currencySymbol${formatAmount(record.remainingAmount)}", 40f, y, paint)

        if (record.validPayments.isNotEmpty()) {
            y += 28f
            paint.color = Color.parseColor("#0F172A")
            canvas.drawText("Payment History", 40f, y, paint)
            y += 16f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            paint.textSize = 10f
            val dtFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
            for (pay in record.validPayments) {
                canvas.drawText(
                    "• ${dtFmt.format(Date(pay.paymentDate))} — $currencySymbol${formatAmount(pay.amount)} via ${pay.paymentMethod} (${pay.notes})",
                    48f,
                    y,
                    paint
                )
                y += 15f
            }
        }

        pdfDocument.finishPage(page)

        val dir = File(context.cacheDir, "reports")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, "expense_${record.purchase.purchaseNumber}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { fos ->
            pdfDocument.writeTo(fos)
        }
        pdfDocument.close()
        return file
    }

    fun shareFile(
        context: Context,
        file: File,
        mimeType: String,
        chooserTitle: String = "Share Expenses Report"
    ): Result<Unit> {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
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
        return String.format(Locale.US, "%.2f", amount)
    }
}
