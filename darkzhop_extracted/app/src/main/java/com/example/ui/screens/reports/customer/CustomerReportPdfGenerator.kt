package com.example.ui.screens.reports.customer

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.util.CurrencyFormatter
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CustomerReportPdfGenerator {

    private val dateFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
    private val simpleDateFmt = SimpleDateFormat("dd/MM/yyyy", Locale.US)

    /**
     * Generates a formal A4 Customer Statement PDF and opens the system Share/View dialog.
     */
    fun generateAndShareCustomerStatement(
        context: Context,
        metrics: CustomerOverviewMetrics,
        purchases: List<CustomerMonthlyPurchases>,
        payments: List<CustomerPaymentItem>,
        businessName: String = "POS Store",
        businessPhone: String = "",
        businessGstin: String = ""
    ) {
        try {
            val pdfDoc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // Standard A4 (72 DPI)
            val page = pdfDoc.startPage(pageInfo)
            val canvas = page.canvas

            val paint = Paint(Paint.ANTI_ALIAS_FLAG)

            // Top Header Indigo Banner
            paint.color = AndroidColor.parseColor("#4F46E5")
            canvas.drawRect(20f, 20f, 575f, 90f, paint)

            paint.color = AndroidColor.WHITE
            paint.textSize = 20f
            paint.isFakeBoldText = true
            canvas.drawText(businessName.ifBlank { "POS Store" }, 36f, 52f, paint)

            paint.textSize = 10f
            paint.isFakeBoldText = false
            val subHeader = buildString {
                if (businessGstin.isNotBlank()) append("GSTIN: $businessGstin  |  ")
                if (businessPhone.isNotBlank()) append("Tel: $businessPhone  |  ")
                append("Customer Account Statement")
            }
            canvas.drawText(subHeader, 36f, 74f, paint)

            // Customer Profile Box
            var y = 115f
            paint.color = AndroidColor.parseColor("#0F172A")
            paint.textSize = 15f
            paint.isFakeBoldText = true
            canvas.drawText(metrics.customerName, 24f, y, paint)

            paint.color = AndroidColor.parseColor("#64748B")
            paint.textSize = 10f
            paint.isFakeBoldText = false
            y += 16f
            val phoneText = if (metrics.customerPhone.isNotBlank()) "Phone: ${metrics.customerPhone}" else "No phone"
            val gstinText = if (metrics.customerGstin.isNotBlank()) "  |  GSTIN: ${metrics.customerGstin}" else ""
            canvas.drawText("$phoneText$gstinText", 24f, y, paint)

            if (metrics.customerAddress.isNotBlank()) {
                y += 14f
                canvas.drawText("Address: ${metrics.customerAddress}", 24f, y, paint)
            }

            y += 14f
            canvas.drawText("Statement Generated: ${dateFmt.format(Date())}", 24f, y, paint)

            // Divider
            y += 12f
            paint.color = AndroidColor.parseColor("#E2E8F0")
            canvas.drawLine(20f, y, 575f, y, paint)

            // 4-Block KPI Summary Box
            y += 15f
            paint.color = AndroidColor.parseColor("#F8FAFC")
            canvas.drawRoundRect(20f, y, 575f, y + 65f, 8f, 8f, paint)

            paint.color = AndroidColor.parseColor("#64748B")
            paint.textSize = 9f
            paint.isFakeBoldText = false

            val colW = (575f - 20f) / 4f
            val c1 = 20f + 12f
            val c2 = 20f + colW + 12f
            val c3 = 20f + (colW * 2) + 12f
            val c4 = 20f + (colW * 3) + 12f

            canvas.drawText("Total Purchases", c1, y + 20f, paint)
            canvas.drawText("Payments Received", c2, y + 20f, paint)
            canvas.drawText("Pending Balance", c3, y + 20f, paint)
            canvas.drawText("Avg Bill Value", c4, y + 20f, paint)

            paint.textSize = 12f
            paint.isFakeBoldText = true
            paint.color = AndroidColor.parseColor("#0F172A")
            canvas.drawText("₹${String.format(Locale.US, "%,.2f", metrics.totalPurchases)}", c1, y + 42f, paint)

            paint.color = AndroidColor.parseColor("#10B981")
            canvas.drawText("₹${String.format(Locale.US, "%,.2f", metrics.paymentsReceived)}", c2, y + 42f, paint)

            paint.color = if (metrics.outstandingAmount > 0) AndroidColor.parseColor("#EF4444") else AndroidColor.parseColor("#10B981")
            canvas.drawText("₹${String.format(Locale.US, "%,.2f", metrics.outstandingAmount)}", c3, y + 42f, paint)

            paint.color = AndroidColor.parseColor("#0F172A")
            canvas.drawText("₹${String.format(Locale.US, "%,.2f", metrics.avgBillValue)}", c4, y + 42f, paint)

            paint.textSize = 8f
            paint.isFakeBoldText = false
            paint.color = AndroidColor.parseColor("#64748B")
            canvas.drawText("${metrics.totalBillsCount} bills", c1, y + 54f, paint)
            canvas.drawText("${metrics.totalPaymentsCount} payments", c2, y + 54f, paint)
            canvas.drawText(if (metrics.isCleared) "All cleared" else "${metrics.pendingBillsCount} bills due", c3, y + 54f, paint)

            y += 85f

            // Purchases Table Section
            paint.color = AndroidColor.parseColor("#0F172A")
            paint.textSize = 12f
            paint.isFakeBoldText = true
            canvas.drawText("Purchase History (Recent Bills)", 24f, y, paint)

            y += 14f
            // Table Header Bar
            paint.color = AndroidColor.parseColor("#EEF2FF")
            canvas.drawRect(20f, y, 575f, y + 22f, paint)

            paint.color = AndroidColor.parseColor("#4F46E5")
            paint.textSize = 9f
            paint.isFakeBoldText = true
            canvas.drawText("Bill #", 28f, y + 15f, paint)
            canvas.drawText("Date & Time", 100f, y + 15f, paint)
            canvas.drawText("Items", 260f, y + 15f, paint)
            canvas.drawText("Method", 340f, y + 15f, paint)
            canvas.drawText("Status", 430f, y + 15f, paint)
            canvas.drawText("Amount", 510f, y + 15f, paint)

            y += 24f
            val allBills = purchases.flatMap { it.bills }.take(10)
            paint.textSize = 9f

            for (bill in allBills) {
                if (y > 750f) break
                paint.color = AndroidColor.parseColor("#0F172A")
                paint.isFakeBoldText = true
                canvas.drawText("#${bill.receiptNumber}", 28f, y + 12f, paint)

                paint.isFakeBoldText = false
                paint.color = AndroidColor.parseColor("#475569")
                canvas.drawText(bill.formattedDateTime, 100f, y + 12f, paint)
                canvas.drawText("${bill.itemsCount} pcs", 260f, y + 12f, paint)
                canvas.drawText(bill.paymentMethod, 340f, y + 12f, paint)

                paint.color = when (bill.statusText) {
                    "Paid" -> AndroidColor.parseColor("#10B981")
                    "Pending", "Partial" -> AndroidColor.parseColor("#F59E0B")
                    else -> AndroidColor.parseColor("#64748B")
                }
                canvas.drawText(bill.statusText, 430f, y + 12f, paint)

                paint.color = AndroidColor.parseColor("#0F172A")
                paint.isFakeBoldText = true
                canvas.drawText("₹${String.format(Locale.US, "%,.2f", bill.totalAmount)}", 510f, y + 12f, paint)

                y += 18f
                paint.color = AndroidColor.parseColor("#F1F5F9")
                canvas.drawLine(20f, y, 575f, y, paint)
                y += 4f
            }

            // Payments Table Section
            if (y < 680f && payments.isNotEmpty()) {
                y += 15f
                paint.color = AndroidColor.parseColor("#0F172A")
                paint.textSize = 12f
                paint.isFakeBoldText = true
                canvas.drawText("Payment Collections", 24f, y, paint)

                y += 14f
                paint.color = AndroidColor.parseColor("#ECFDF5")
                canvas.drawRect(20f, y, 575f, y + 22f, paint)

                paint.color = AndroidColor.parseColor("#059669")
                paint.textSize = 9f
                paint.isFakeBoldText = true
                canvas.drawText("Pay Ref", 28f, y + 15f, paint)
                canvas.drawText("Date & Time", 120f, y + 15f, paint)
                canvas.drawText("Method", 260f, y + 15f, paint)
                canvas.drawText("Allocated To", 360f, y + 15f, paint)
                canvas.drawText("Amount", 510f, y + 15f, paint)

                y += 24f
                paint.textSize = 9f

                for (pay in payments.take(8)) {
                    if (y > 770f) break
                    paint.color = AndroidColor.parseColor("#0F172A")
                    paint.isFakeBoldText = true
                    canvas.drawText(pay.paymentNumber, 28f, y + 12f, paint)

                    paint.isFakeBoldText = false
                    paint.color = AndroidColor.parseColor("#475569")
                    canvas.drawText(pay.formattedDateTime, 120f, y + 12f, paint)
                    canvas.drawText(pay.paymentMethod, 260f, y + 12f, paint)
                    canvas.drawText(pay.referenceBillText, 360f, y + 12f, paint)

                    paint.color = AndroidColor.parseColor("#10B981")
                    paint.isFakeBoldText = true
                    canvas.drawText("₹${String.format(Locale.US, "%,.2f", pay.amount)}", 510f, y + 12f, paint)

                    y += 18f
                    paint.color = AndroidColor.parseColor("#F1F5F9")
                    canvas.drawLine(20f, y, 575f, y, paint)
                    y += 4f
                }
            }

            // Footer
            paint.color = AndroidColor.parseColor("#94A3B8")
            paint.textSize = 8f
            paint.isFakeBoldText = false
            canvas.drawText("This is a computer-generated account statement. Powered by POS Store.", 24f, 810f, paint)
            canvas.drawText("Page 1 of 1", 520f, 810f, paint)

            pdfDoc.finishPage(page)

            // Save PDF file in cache
            val cleanName = metrics.customerName.replace(Regex("[^a-zA-Z0-9]"), "_")
            val fileName = "Customer_Statement_${cleanName}_${System.currentTimeMillis()}.pdf"
            val file = File(context.cacheDir, fileName)
            val outputStream = FileOutputStream(file)
            pdfDoc.writeTo(outputStream)
            outputStream.flush()
            outputStream.close()
            pdfDoc.close()

            // Share file
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Customer Statement - ${metrics.customerName}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Customer Statement"))
        } catch (e: Exception) {
            Toast.makeText(context, "Error generating statement PDF: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Generates a CSV export of the customer directory report.
     */
    fun exportCustomerListCsv(
        context: Context,
        items: List<CustomerReportListItem>,
        summary: CustomerReportSummary
    ) {
        try {
            val sb = StringBuilder()
            sb.append("Customer ID,Name,Phone,Bills Count,Total Spent,Pending Amount,Status,Payments Count,Total Paid\n")

            for (c in items) {
                val status = if (c.isCleared) "Cleared" else "Outstanding"
                sb.append("\"${c.customerId}\",")
                sb.append("\"${c.displayName.replace("\"", "\"\"")}\",")
                sb.append("\"${c.displayPhone}\",")
                sb.append("${c.billsCount},")
                sb.append("${String.format(Locale.US, "%.2f", c.totalSpent)},")
                sb.append("${String.format(Locale.US, "%.2f", c.pendingAmount)},")
                sb.append("\"$status\",")
                sb.append("${c.paymentsCount},")
                sb.append("${String.format(Locale.US, "%.2f", c.totalPaid)}\n")
            }

            val fileName = "Customer_Report_${System.currentTimeMillis()}.csv"
            val file = File(context.cacheDir, fileName)
            file.writeText(sb.toString())

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Customer Data Report Export")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Export Customer Report CSV"))
        } catch (e: Exception) {
            Toast.makeText(context, "Error exporting CSV: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Sends a payment reminder via WhatsApp / SMS / Share with pre-formatted reminder text.
     */
    fun sendPaymentReminder(
        context: Context,
        customerName: String,
        customerPhone: String,
        pendingAmount: Double,
        pendingBillsCount: Int,
        businessName: String,
        destination: ReminderChannel = ReminderChannel.WHATSAPP
    ) {
        val amountStr = CurrencyFormatter.formatInr(pendingAmount)
        val message = "Dear $customerName,\n\nThis is a gentle reminder regarding your pending balance of $amountStr" +
                (if (pendingBillsCount > 0) " across $pendingBillsCount bill(s)" else "") +
                " at $businessName. Kindly arrange to clear this balance at your earliest convenience.\n\nThank you for your business!"

        val cleanPhone = customerPhone.replace(Regex("[^0-9+]"), "")

        try {
            when (destination) {
                ReminderChannel.WHATSAPP -> {
                    if (cleanPhone.isNotBlank()) {
                        val encoded = Uri.encode(message)
                        val uri = Uri.parse("https://api.whatsapp.com/send?phone=$cleanPhone&text=$encoded")
                        val intent = Intent(Intent.ACTION_VIEW, uri)
                        context.startActivity(intent)
                    } else {
                        // Fallback to general share
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, message)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Send Payment Reminder"))
                    }
                }
                ReminderChannel.SMS -> {
                    if (cleanPhone.isNotBlank()) {
                        val uri = Uri.parse("smsto:$cleanPhone")
                        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                            putExtra("sms_body", message)
                        }
                        context.startActivity(intent)
                    } else {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, message)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Send Payment Reminder"))
                    }
                }
                ReminderChannel.SHARE -> {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, message)
                        putExtra(Intent.EXTRA_SUBJECT, "Payment Reminder - $businessName")
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Send Payment Reminder"))
                }
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Could not open messaging: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    enum class ReminderChannel {
        WHATSAPP,
        SMS,
        SHARE
    }
}
