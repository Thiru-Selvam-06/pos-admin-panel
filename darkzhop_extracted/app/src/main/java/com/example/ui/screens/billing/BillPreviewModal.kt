package com.example.ui.screens.billing

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CartItem
import com.example.data.model.StoreSettingsEntity
import com.example.data.util.CurrencyFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BillPreviewModal(
    settings: StoreSettingsEntity,
    calculation: CanonicalBillCalculationResult,
    orderType: String,
    attendeeName: String,
    tableName: String,
    customerName: String,
    customerPhone: String,
    paymentMethod: String,
    amountTendered: Double,
    changeDue: Double,
    billNote: String,
    currencySymbol: String,
    onClose: () -> Unit,
    onCompleteAndPrint: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentDateTime = remember {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())
    }

    val storeDisplayName = settings.storeName.ifBlank { "RAJA CAFE" }
    val storeAddress = settings.storeAddress.ifBlank { "Plot 12, Food Boulevard, Gourmet Street" }
    val storePhone = settings.storePhone.ifBlank { "+91 8925624885" }
    val storeGstin = settings.taxId.ifBlank { "27AABCU9603R1ZM" }
    val receiptFooter = settings.receiptFooter.ifBlank { "Thank you for dining with $storeDisplayName!\nPlease visit again!" }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
    ) {
        // TOP APP BAR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(36.dp).testTag("btn_preview_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color(0xFF0F172A)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Bill Preview",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color(0xFF0F172A)
                )
            }

            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close",
                    tint = Color(0xFF64748B)
                )
            }
        }

        // SCROLLABLE RECEIPT CARD
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_bill_preview_receipt"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // STORE HEADER
                        Text(
                            text = storeDisplayName.uppercase(),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = storeAddress,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = Color(0xFF64748B),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Tel: $storePhone",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = Color(0xFF64748B)
                        )
                        Text(
                            text = "GSTIN: $storeGstin",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                            color = Color(0xFF334155)
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(color = Color(0xFFE2E8F0))
                        Spacer(modifier = Modifier.height(4.dp))

                        // METADATA
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            PreviewMetaRow(label = "Order Type", value = orderType)
                            if (attendeeName.isNotBlank()) {
                                PreviewMetaRow(label = "Attendee", value = attendeeName)
                            }
                            if (tableName.isNotBlank()) {
                                PreviewMetaRow(label = "Table", value = tableName)
                            }
                            PreviewMetaRow(label = "Date", value = currentDateTime)
                            if (customerName.isNotBlank() || customerPhone.isNotBlank()) {
                                val custDisplay = buildString {
                                    append(customerName.ifBlank { "Customer" })
                                    if (customerPhone.isNotBlank()) append(" ($customerPhone)")
                                }
                                PreviewMetaRow(label = "Customer", value = custDisplay)
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(color = Color(0xFFE2E8F0))
                        Spacer(modifier = Modifier.height(4.dp))

                        // LINE ITEMS
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            calculation.lineItems.forEach { line ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = line.item.product.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = Color(0xFF0F172A),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = CurrencyFormatter.formatInr(line.lineTotal, currencySymbol),
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = Color(0xFF0F172A)
                                        )
                                    }
                                    Text(
                                        text = "${line.item.quantity} × ${CurrencyFormatter.formatInr(line.baseUnitPrice, currencySymbol)}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                        color = Color(0xFF64748B)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(color = Color(0xFFE2E8F0))
                        Spacer(modifier = Modifier.height(4.dp))

                        // FINANCIAL TOTALS
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PreviewSummaryRow(label = "Subtotal", value = CurrencyFormatter.formatInr(calculation.subtotal, currencySymbol))

                            calculation.activeCharges.forEach { (name, amt) ->
                                PreviewSummaryRow(label = name, value = CurrencyFormatter.formatInr(amt, currencySymbol))
                            }

                            if (calculation.itemDiscountsTotal > 0.001) {
                                PreviewSummaryRow(
                                    label = "Item Discounts",
                                    value = "-${CurrencyFormatter.formatInr(calculation.itemDiscountsTotal, currencySymbol)}",
                                    valueColor = Color(0xFF16A34A)
                                )
                            }

                            if (calculation.overallDiscountTotal > 0.001) {
                                PreviewSummaryRow(
                                    label = "Discount",
                                    value = "-${CurrencyFormatter.formatInr(calculation.overallDiscountTotal, currencySymbol)}",
                                    valueColor = Color(0xFF16A34A)
                                )
                            }

                            if (calculation.totalTax > 0.001) {
                                val taxLabel = "GST (${calculation.gstRatePercent.toInt()}%)"
                                PreviewSummaryRow(label = taxLabel, value = CurrencyFormatter.formatInr(calculation.totalTax, currencySymbol))
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(color = Color(0xFF0F172A), thickness = 1.dp)
                        Spacer(modifier = Modifier.height(2.dp))

                        // GRAND TOTAL
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "TOTAL",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                text = CurrencyFormatter.formatInr(calculation.grandTotal, currencySymbol),
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color(0xFF0F172A)
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(color = Color(0xFFE2E8F0))
                        Spacer(modifier = Modifier.height(4.dp))

                        // PAYMENT DETAILS
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            PreviewMetaRow(label = "Payment Method", value = paymentMethod)
                            if (paymentMethod.equals("CASH", ignoreCase = true)) {
                                PreviewMetaRow(label = "Amount Tendered", value = CurrencyFormatter.formatInr(amountTendered, currencySymbol))
                                PreviewMetaRow(
                                    label = "Change Due",
                                    value = CurrencyFormatter.formatInr(changeDue, currencySymbol),
                                    valueColor = Color(0xFF16A34A)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // FOOTER NOTE
                        Text(
                            text = receiptFooter,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = Color(0xFF64748B),
                            textAlign = TextAlign.Center
                        )

                        if (billNote.isNotBlank()) {
                            Text(
                                text = "Note: $billNote",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic),
                                color = Color(0xFF64748B),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        // BOTTOM STICKY ACTION BUTTONS: Share + Print & Close
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color.White,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        sharePreviewBill(
                            context = context,
                            storeName = storeDisplayName,
                            calculation = calculation,
                            currencySymbol = currencySymbol,
                            orderType = orderType,
                            table = tableName,
                            customer = customerName
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_preview_share"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share",
                        tint = Color(0xFF0F172A),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Share",
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF0F172A)
                    )
                }

                Button(
                    onClick = onCompleteAndPrint,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_preview_print_close"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5))
                ) {
                    Icon(
                        imageVector = Icons.Default.Print,
                        contentDescription = "Print",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Print & Close",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewMetaRow(
    label: String,
    value: String,
    valueColor: Color = Color(0xFF0F172A)
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = Color(0xFF64748B)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            ),
            color = valueColor
        )
    }
}

@Composable
private fun PreviewSummaryRow(
    label: String,
    value: String,
    valueColor: Color = Color(0xFF0F172A)
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
            color = Color(0xFF475569)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = valueColor
        )
    }
}

private fun sharePreviewBill(
    context: Context,
    storeName: String,
    calculation: CanonicalBillCalculationResult,
    currencySymbol: String,
    orderType: String,
    table: String,
    customer: String
) {
    val text = buildString {
        appendLine("==== $storeName ====")
        appendLine("Order Type: $orderType | Table: $table")
        if (customer.isNotBlank()) appendLine("Customer: $customer")
        appendLine("-------------------------")
        calculation.lineItems.forEach { line ->
            appendLine("${line.item.product.name} x ${line.item.quantity}: ${CurrencyFormatter.formatInr(line.lineTotal, currencySymbol)}")
        }
        appendLine("-------------------------")
        appendLine("Total: ${CurrencyFormatter.formatInr(calculation.grandTotal, currencySymbol)}")
        appendLine("Thank you for your business!")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share Bill"))
}
