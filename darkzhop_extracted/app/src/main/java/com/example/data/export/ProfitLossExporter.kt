package com.example.data.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.model.ProfitLossReportData
import com.example.data.util.CurrencyFormatter
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Exporter for the Profit & Loss Report.
 * Exports PDF, CSV / Excel, and Text Share files based strictly on the current on-screen ProfitLossReportData.
 */
object ProfitLossExporter {

    fun generateCsv(data: ProfitLossReportData): String {
        val sb = StringBuilder()
        val s = data.summary
        val cur = data.currencySymbol

        sb.append("PROFIT & LOSS STATEMENT\n")
        sb.append("Period,").append(escape(data.formattedDateRange)).append("\n\n")

        sb.append("FINANCIAL SUMMARY\n")
        sb.append("Metric,Amount ($cur)\n")
        sb.append("Gross Sales,").append(String.format(Locale.US, "%.2f", s.grossSales)).append("\n")
        sb.append("Discounts & Deductions,-").append(String.format(Locale.US, "%.2f", s.totalDiscounts)).append("\n")
        sb.append("Returns & Refunds,-").append(String.format(Locale.US, "%.2f", s.totalReturnsAndRefunds)).append("\n")
        sb.append("Net Revenue,").append(String.format(Locale.US, "%.2f", s.netRevenue)).append("\n")
        sb.append("Cost of Goods Sold (COGS),-").append(String.format(Locale.US, "%.2f", s.costOfGoodsSold)).append("\n")
        sb.append("Gross Profit,").append(String.format(Locale.US, "%.2f", s.grossProfit)).append("\n")
        sb.append("Operating Expenses,-").append(String.format(Locale.US, "%.2f", s.totalExpenses)).append("\n")
        sb.append("Net Profit,").append(String.format(Locale.US, "%.2f", s.netProfit)).append("\n")
        sb.append("Gross Margin,").append(String.format(Locale.US, "%.1f%%", s.grossMarginPct)).append("\n")
        sb.append("Net Margin,").append(String.format(Locale.US, "%.1f%%", s.netMarginPct)).append("\n\n")

        sb.append("PRODUCTS BREAKDOWN\n")
        sb.append("Product,Category,Units Sold,Revenue ($cur),Cost ($cur),Gross Profit ($cur),Margin (%)\n")
        for (p in data.products) {
            sb.append(escape(p.productName)).append(",")
                .append(escape(p.category)).append(",")
                .append(p.unitsSold).append(",")
                .append(String.format(Locale.US, "%.2f", p.revenue)).append(",")
                .append(String.format(Locale.US, "%.2f", p.totalCost)).append(",")
                .append(String.format(Locale.US, "%.2f", p.grossProfit)).append(",")
                .append(String.format(Locale.US, "%.1f%%", p.marginPct)).append("\n")
        }
        sb.append("\n")

        sb.append("CATEGORIES BREAKDOWN\n")
        sb.append("Category,Products,Units Sold,Revenue ($cur),Cost ($cur),Gross Profit ($cur),Margin (%)\n")
        for (c in data.categories) {
            sb.append(escape(c.categoryName)).append(",")
                .append(c.productCount).append(",")
                .append(c.unitsSold).append(",")
                .append(String.format(Locale.US, "%.2f", c.revenue)).append(",")
                .append(String.format(Locale.US, "%.2f", c.totalCost)).append(",")
                .append(String.format(Locale.US, "%.2f", c.grossProfit)).append(",")
                .append(String.format(Locale.US, "%.1f%%", c.marginPct)).append("\n")
        }
        sb.append("\n")

        sb.append("BILLS BREAKDOWN\n")
        sb.append("Bill #,Time,Customer,Payment,Revenue ($cur),Cost ($cur),Gross Profit ($cur),Margin (%)\n")
        for (b in data.bills) {
            sb.append(escape("Bill #${b.billNumber}")).append(",")
                .append(escape(b.formattedTime)).append(",")
                .append(escape(b.customerName)).append(",")
                .append(escape(b.paymentMethod)).append(",")
                .append(String.format(Locale.US, "%.2f", b.totalRevenue)).append(",")
                .append(String.format(Locale.US, "%.2f", b.totalCost)).append(",")
                .append(String.format(Locale.US, "%.2f", b.grossProfit)).append(",")
                .append(String.format(Locale.US, "%.1f%%", b.marginPct)).append("\n")
        }

        return sb.toString()
    }

    fun generateCsvFile(context: Context, data: ProfitLossReportData): File {
        val csvContent = generateCsv(data)
        val dir = File(context.cacheDir, "reports")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, "profit_loss_${System.currentTimeMillis()}.csv")
        file.writeText(csvContent)
        return file
    }

    fun generatePdf(context: Context, data: ProfitLossReportData): File {
        return generatePdfFile(context, data)
    }

    fun generatePdfFile(context: Context, data: ProfitLossReportData): File {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        var y = 40f

        // Title
        paint.color = Color.parseColor("#0F172A")
        paint.textSize = 18f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Profit & Loss Statement", 40f, y, paint)

        y += 18f
        paint.color = Color.parseColor("#64748B")
        paint.textSize = 11f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("Period: ${data.formattedDateRange}", 40f, y, paint)

        y += 24f
        paint.color = Color.parseColor("#CBD5E1")
        paint.strokeWidth = 1f
        canvas.drawLine(40f, y, 555f, y, paint)

        y += 20f

        // Financial Summary Box
        paint.color = Color.parseColor("#0F172A")
        paint.textSize = 13f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Executive Financial Summary", 40f, y, paint)

        y += 16f
        val summaryRows = listOf(
            Pair("Gross Sales", CurrencyFormatter.formatInr(data.summary.grossSales, data.currencySymbol)),
            Pair("Less: Discounts", "- ${CurrencyFormatter.formatInr(data.summary.totalDiscounts, data.currencySymbol)}"),
            Pair("Less: Returns & Refunds", "- ${CurrencyFormatter.formatInr(data.summary.totalReturnsAndRefunds, data.currencySymbol)}"),
            Pair("Net Revenue", CurrencyFormatter.formatInr(data.summary.netRevenue, data.currencySymbol)),
            Pair("Less: Cost of Goods Sold (COGS)", "- ${CurrencyFormatter.formatInr(data.summary.costOfGoodsSold, data.currencySymbol)}"),
            Pair("Gross Profit", CurrencyFormatter.formatInr(data.summary.grossProfit, data.currencySymbol)),
            Pair("Less: Operating Expenses", "- ${CurrencyFormatter.formatInr(data.summary.totalExpenses, data.currencySymbol)}"),
            Pair("Net Profit", CurrencyFormatter.formatInr(data.summary.netProfit, data.currencySymbol)),
            Pair("Net Margin", "${String.format(Locale.US, "%.1f", data.summary.netMarginPct)}%")
        )

        paint.textSize = 11f
        for ((label, value) in summaryRows) {
            val isBold = label == "Net Revenue" || label == "Gross Profit" || label == "Net Profit"
            paint.typeface = if (isBold) Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            paint.color = if (label == "Net Profit") Color.parseColor("#16A34A") else Color.parseColor("#1E293B")

            canvas.drawText(label, 40f, y, paint)
            val valWidth = paint.measureText(value)
            canvas.drawText(value, 555f - valWidth, y, paint)
            y += 18f
        }

        y += 16f
        paint.color = Color.parseColor("#CBD5E1")
        canvas.drawLine(40f, y, 555f, y, paint)

        y += 20f

        // Top Products table
        paint.color = Color.parseColor("#0F172A")
        paint.textSize = 13f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Top Products by Profitability", 40f, y, paint)

        y += 16f
        paint.color = Color.parseColor("#64748B")
        paint.textSize = 10f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Product", 40f, y, paint)
        canvas.drawText("Sold", 240f, y, paint)
        canvas.drawText("Revenue", 310f, y, paint)
        canvas.drawText("Cost", 390f, y, paint)
        canvas.drawText("Profit", 470f, y, paint)

        y += 12f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.color = Color.parseColor("#1E293B")

        for (p in data.products.take(15)) {
            val name = if (p.productName.length > 25) p.productName.take(23) + "…" else p.productName
            canvas.drawText(name, 40f, y, paint)
            canvas.drawText("${p.unitsSold}", 240f, y, paint)
            canvas.drawText(CurrencyFormatter.formatInr(p.revenue, data.currencySymbol), 310f, y, paint)
            canvas.drawText(CurrencyFormatter.formatInr(p.totalCost, data.currencySymbol), 390f, y, paint)
            canvas.drawText(CurrencyFormatter.formatInr(p.grossProfit, data.currencySymbol), 470f, y, paint)
            y += 15f
        }

        pdfDocument.finishPage(page)

        val dir = File(context.cacheDir, "reports")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, "profit_loss_${System.currentTimeMillis()}.pdf")
        val outputStream = FileOutputStream(file)
        pdfDocument.writeTo(outputStream)
        outputStream.close()
        pdfDocument.close()

        return file
    }

    fun generateShareSummaryText(data: ProfitLossReportData): String {
        val s = data.summary
        val cur = data.currencySymbol
        return """
            📊 Profit & Loss Summary
            Period: ${data.formattedDateRange}
            
            • Net Revenue: ${CurrencyFormatter.formatInr(s.netRevenue, cur)}
            • Cost of Goods: ${CurrencyFormatter.formatInr(s.costOfGoodsSold, cur)}
            • Gross Profit: ${CurrencyFormatter.formatInr(s.grossProfit, cur)} (${String.format(Locale.US, "%.1f", s.grossMarginPct)}%)
            • Operating Expenses: ${CurrencyFormatter.formatInr(s.totalExpenses, cur)}
            • Net Profit: ${CurrencyFormatter.formatInr(s.netProfit, cur)} (${String.format(Locale.US, "%.1f", s.netMarginPct)}%)
            
            Finalized Bills: ${data.totalBillsCount}
        """.trimIndent()
    }

    private fun escape(value: String): String {
        return if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
