package com.example.ui.screens.reports.credit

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.LocalAtm
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CustomerCreditBill
import com.example.data.model.CustomerLedgerEngine
import com.example.data.model.CustomerPaymentEntity
import com.example.data.util.CurrencyFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PaymentDetailsScreen(
    payment: CustomerPaymentEntity,
    customerMobile: String,
    creditBills: List<CustomerCreditBill>,
    currencySymbol: String = "₹",
    onBack: () -> Unit,
    onReversePayment: (paymentId: Long, staffName: String, reason: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showReverseDialog by remember { mutableStateOf(false) }

    val dateText = remember(payment.timestamp) {
        val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
        fmt.format(Date(payment.timestamp))
    }

    val methodUpper = payment.paymentMethod.uppercase()
    val (tileBg, iconTint, iconVector) = when {
        payment.isReversed -> Triple(CreditTheme.AmberBg, CreditTheme.AmberWarn, Icons.Default.Replay)
        methodUpper.contains("UPI") || methodUpper.contains("QR") -> Triple(CreditTheme.PurpleBg, Color(0xFF7C3AED), Icons.Default.QrCode)
        methodUpper.contains("CARD") -> Triple(CreditTheme.BlueBg, Color(0xFF2563EB), Icons.Default.CreditCard)
        methodUpper.contains("BANK") -> Triple(CreditTheme.CyanBg, Color(0xFF0284C7), Icons.Default.AccountBalance)
        else -> Triple(CreditTheme.GreenBg, CreditTheme.AmountGreen, Icons.Default.LocalAtm)
    }

    // Parse applied allocations
    val parsedAllocations = remember(payment.allocatedBillsJson, payment.referenceBillNumber) {
        val map = CustomerLedgerEngine.parseAllocatedBillsJson(payment.allocatedBillsJson)
        if (map.isNotEmpty()) {
            map.map { (billId, amt) ->
                val match = creditBills.firstOrNull { it.billId == billId }
                Triple(match?.billNumber ?: billId.toString(), amt, match?.totalAmount ?: amt)
            }
        } else if (payment.referenceBillNumber.isNotBlank() && payment.referenceBillNumber != "-") {
            val match = creditBills.firstOrNull { it.billNumber == payment.referenceBillNumber }
            listOf(Triple(payment.referenceBillNumber, payment.amount, match?.totalAmount ?: payment.amount))
        } else {
            emptyList()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CreditTheme.ScreenBg)
    ) {
        // TOP APP BAR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("btn_payment_details_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = CreditTheme.TextDark
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = "Payment Details",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = CreditTheme.TextDark,
                modifier = Modifier.weight(1f)
            )

            // ACTIVE / REVERSED BADGE
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (payment.isReversed) CreditTheme.AmberBg else CreditTheme.GreenBg
            ) {
                Text(
                    text = if (payment.isReversed) "REVERSED" else "ACTIVE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (payment.isReversed) CreditTheme.AmberWarn else CreditTheme.AmountGreen,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // PRIMARY PAYMENT CARD
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CreditTheme.CardBg),
                    border = BorderStroke(1.dp, CreditTheme.CardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Left: Icon tile
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(tileBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconVector,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        // Column: Amount & Date/Time
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = CurrencyFormatter.formatInr(payment.amount, currencySymbol),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (payment.isReversed) CreditTheme.AmberWarn else CreditTheme.AmountGreen
                            )
                            Text(
                                text = dateText,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = CreditTheme.TextMuted
                            )
                        }
                    }
                }
            }

            // DETAILS CARD
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CreditTheme.CardBg),
                    border = BorderStroke(1.dp, CreditTheme.CardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DetailRow(
                            label = "Received From",
                            value = "${payment.customerName}${if (customerMobile.isNotBlank()) " ($customerMobile)" else ""}"
                        )
                        HorizontalDivider(color = CreditTheme.CardBorder)
                        DetailRow(
                            label = "Received By",
                            value = payment.receivedBy.ifBlank { "Owner" }
                        )
                        HorizontalDivider(color = CreditTheme.CardBorder)
                        DetailRow(
                            label = "Notes",
                            value = payment.notes.ifBlank { "—" }
                        )
                    }
                }
            }

            // APPLIED TO BILLS SECTION
            if (parsedAllocations.isNotEmpty()) {
                item {
                    Text(
                        text = "Applied To Bills",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = CreditTheme.TextDark
                    )
                }

                items(parsedAllocations) { (billNum, appliedAmt, totalAmt) ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = CreditTheme.CardBg),
                        border = BorderStroke(1.dp, CreditTheme.CardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(CreditTheme.RedBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ReceiptLong,
                                        contentDescription = null,
                                        tint = CreditTheme.AmountRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = "Bill #$billNum",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = CreditTheme.TextDark
                                )
                            }

                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = CurrencyFormatter.formatInr(appliedAmt, currencySymbol),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = CreditTheme.AmountGreen
                                )
                                Text(
                                    text = "Applied Amount",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = CreditTheme.TextMuted
                                )
                            }
                        }
                    }
                }
            }

            // SYSTEM INFO SECTION
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CreditTheme.CardBg),
                    border = BorderStroke(1.dp, CreditTheme.CardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "System Info",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = CreditTheme.TextDark
                        )

                        DetailRow(label = "Created At", value = dateText)
                        DetailRow(label = "Transaction ID", value = payment.paymentNumber)

                        if (payment.isReversed) {
                            HorizontalDivider(color = CreditTheme.CardBorder)
                            val revDate = remember(payment.reversalTimestamp) {
                                val t = payment.reversalTimestamp ?: payment.timestamp
                                SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(t))
                            }
                            DetailRow(label = "Reversed At", value = revDate)
                            DetailRow(label = "Reversed By", value = payment.reversedBy.ifBlank { "Manager" })
                            DetailRow(label = "Reversal Reason", value = payment.reversalReason.ifBlank { "Reversed by cashier" })
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        // BOTTOM ACTIONS: Share + Reverse Payment
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = CreditTheme.CardBg,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, CreditTheme.CardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        sharePaymentReceipt(context, payment, currencySymbol)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_share_payment"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CreditTheme.CardBorder)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        tint = CreditTheme.TextDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Share",
                        fontWeight = FontWeight.SemiBold,
                        color = CreditTheme.TextDark
                    )
                }

                OutlinedButton(
                    onClick = { showReverseDialog = true },
                    enabled = !payment.isReversed,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_reverse_payment"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (!payment.isReversed) CreditTheme.AmountRed else CreditTheme.CardBorder)
                ) {
                    Icon(
                        imageVector = Icons.Default.Replay,
                        contentDescription = null,
                        tint = if (!payment.isReversed) CreditTheme.AmountRed else CreditTheme.TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (payment.isReversed) "Reversed" else "Reverse Payment",
                        fontWeight = FontWeight.SemiBold,
                        color = if (!payment.isReversed) CreditTheme.AmountRed else CreditTheme.TextMuted
                    )
                }
            }
        }
    }

    // REVERSAL CONFIRMATION DIALOG
    if (showReverseDialog) {
        var reasonText by remember { mutableStateOf("Payment recorded by mistake") }
        var staffText by remember { mutableStateOf("Manager") }

        AlertDialog(
            onDismissRequest = { showReverseDialog = false },
            title = {
                Text(
                    text = "Reverse Payment?",
                    fontWeight = FontWeight.Bold,
                    color = CreditTheme.TextDark
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "This will restore the customer's outstanding balance of ${CurrencyFormatter.formatInr(payment.amount, currencySymbol)} and mark this payment as reversed. This cannot be undone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CreditTheme.TextMuted
                    )

                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        label = { Text("Reason for Reversal *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = staffText,
                        onValueChange = { staffText = it },
                        label = { Text("Authorized By Staff *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showReverseDialog = false
                        onReversePayment(payment.id, staffText, reasonText)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CreditTheme.AmountRed)
                ) {
                    Text("Confirm Reversal", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showReverseDialog = false }) {
                    Text("Cancel", color = CreditTheme.TextDark)
                }
            }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = CreditTheme.TextMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = CreditTheme.TextDark
        )
    }
}

private fun sharePaymentReceipt(
    context: Context,
    payment: CustomerPaymentEntity,
    currencySymbol: String
) {
    val dateText = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(payment.timestamp))
    val text = buildString {
        appendLine("===== PAYMENT RECEIPT =====")
        appendLine("Transaction ID: ${payment.paymentNumber}")
        appendLine("Customer: ${payment.customerName}")
        appendLine("Amount: ${CurrencyFormatter.formatInr(payment.amount, currencySymbol)}")
        appendLine("Method: ${payment.paymentMethod}")
        appendLine("Date: $dateText")
        appendLine("Received By: ${payment.receivedBy}")
        if (payment.isReversed) {
            appendLine("STATUS: REVERSED")
        } else {
            appendLine("STATUS: COMPLETED")
        }
        appendLine("===========================")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share Payment ${payment.paymentNumber}"))
}
