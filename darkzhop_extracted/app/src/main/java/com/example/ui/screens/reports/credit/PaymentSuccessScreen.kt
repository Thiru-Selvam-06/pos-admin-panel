package com.example.ui.screens.reports.credit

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PaymentBillAllocationResult
import com.example.data.model.PaymentSuccessData
import com.example.data.util.CurrencyFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PaymentSuccessScreen(
    data: PaymentSuccessData,
    currencySymbol: String = "₹",
    onDone: () -> Unit,
    onViewCustomer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateText = remember(data.timestamp) {
        val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
        fmt.format(Date(data.timestamp))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CreditTheme.ScreenBg)
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // SUCCESS VISUAL: Large Green Circle with Check
            item {
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE8F5E9)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(CreditTheme.AmountGreen),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }

            // TITLE & AMOUNT
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Payment Received",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = CreditTheme.TextDark
                    )
                    Text(
                        text = CurrencyFormatter.formatInr(data.amount, currencySymbol),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = CreditTheme.AmountGreen
                    )
                    Text(
                        text = "Payment has been recorded successfully.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                        color = CreditTheme.TextMuted
                    )
                }
            }

            // PAYMENT SUMMARY CARD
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
                        SuccessDetailRow(
                            label = "Customer",
                            primary = data.customerName,
                            secondary = data.customerMobile
                        )
                        HorizontalDivider(color = CreditTheme.CardBorder)
                        SuccessDetailRow(
                            label = "Payment Method",
                            primary = data.paymentMethod.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }
                        )
                        HorizontalDivider(color = CreditTheme.CardBorder)
                        SuccessDetailRow(
                            label = "Date & Time",
                            primary = dateText
                        )
                        HorizontalDivider(color = CreditTheme.CardBorder)
                        SuccessDetailRow(
                            label = "Received By",
                            primary = data.receivedBy.ifBlank { "Owner" }
                        )
                    }
                }
            }

            // APPLIED TO BILLS SECTION
            if (data.appliedBills.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Applied To Bills",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = CreditTheme.TextDark,
                            modifier = Modifier.align(Alignment.Start)
                        )
                    }
                }

                items(data.appliedBills, key = { it.billId }) { billAlloc ->
                    AppliedBillResultCard(billAlloc = billAlloc, currencySymbol = currencySymbol)
                }
            }
        }

        // BOTTOM BUTTONS: Done + View Customer
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = CreditTheme.CardBg,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, CreditTheme.CardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onDone,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("btn_payment_success_done"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CreditTheme.PrimaryIndigo)
                ) {
                    Text(
                        text = "Done",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                OutlinedButton(
                    onClick = onViewCustomer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("btn_payment_success_view_customer"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CreditTheme.CardBorder)
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = CreditTheme.TextDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "View Customer",
                        fontWeight = FontWeight.SemiBold,
                        color = CreditTheme.TextDark
                    )
                }
            }
        }
    }
}

@Composable
private fun SuccessDetailRow(
    label: String,
    primary: String,
    secondary: String? = null
) {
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
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = primary,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = CreditTheme.TextDark
            )
            if (!secondary.isNullOrBlank()) {
                Text(
                    text = secondary,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = CreditTheme.TextMuted
                )
            }
        }
    }
}

@Composable
private fun AppliedBillResultCard(
    billAlloc: PaymentBillAllocationResult,
    currencySymbol: String
) {
    val isSettled = billAlloc.remainingAmount <= 0.001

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
                        .background(if (isSettled) CreditTheme.GreenBg else CreditTheme.RedBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ReceiptLong,
                        contentDescription = null,
                        tint = if (isSettled) CreditTheme.AmountGreen else CreditTheme.AmountRed,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Text(
                    text = "Bill #${billAlloc.billNumber}",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = CreditTheme.TextDark
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Previous Pending: ${CurrencyFormatter.formatInr(billAlloc.previousPending, currencySymbol)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = CreditTheme.TextMuted
                )
                Text(
                    text = "Applied Amount: -${CurrencyFormatter.formatInr(billAlloc.appliedAmount, currencySymbol)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = CreditTheme.AmountGreen
                )
                Text(
                    text = if (isSettled) "Remaining: Settled" else "Remaining: ${CurrencyFormatter.formatInr(billAlloc.remainingAmount, currencySymbol)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = if (isSettled) CreditTheme.AmountGreen else CreditTheme.AmountRed
                )
            }
        }
    }
}
