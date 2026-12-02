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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Restaurant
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
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.example.data.model.SaleItemEntity
import com.example.data.model.SaleWithItems
import com.example.data.util.CurrencyFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CreditBillDetailsScreen(
    bill: CustomerCreditBill,
    saleWithItems: SaleWithItems?,
    customerName: String,
    customerMobile: String,
    currencySymbol: String,
    onBack: () -> Unit,
    onReceivePaymentForBill: (CustomerCreditBill) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sale = saleWithItems?.sale
    val isSettled = bill.isFullyPaid || bill.remainingAmount <= 0.001

    val formattedDateTime = remember(bill.timestamp) {
        val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
        fmt.format(Date(bill.timestamp))
    }

    val billedBy = remember(sale, bill) {
        sale?.cashierName?.ifBlank { bill.staffName } ?: bill.staffName.ifBlank { "Owner" }
    }

    val itemsList = saleWithItems?.items ?: emptyList()
    val subtotal = sale?.subtotal ?: bill.totalAmount
    val discount = sale?.discountAmount ?: 0.0
    val tax = sale?.taxAmount ?: 0.0
    val total = sale?.totalAmount ?: bill.totalAmount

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
                    .testTag("btn_bill_details_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = CreditTheme.TextDark
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = "Bill #${bill.billNumber}",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = CreditTheme.TextDark,
                modifier = Modifier.weight(1f)
            )

            // SEMANTIC STATUS BADGE
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isSettled) CreditTheme.GreenBg else CreditTheme.RedBg
            ) {
                Text(
                    text = if (isSettled) "PAID / SETTLED" else "CREDIT SALE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (isSettled) CreditTheme.AmountGreen else CreditTheme.AmountRed,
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
            // TOP 3-COLUMN AMOUNT STRIP
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_bill_amount_strip"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CreditTheme.CardBg),
                    border = BorderStroke(1.dp, CreditTheme.CardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Col 1: Bill Amount
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Bill Amount",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                color = CreditTheme.TextMuted
                            )
                            Text(
                                text = CurrencyFormatter.formatInr(bill.totalAmount, currencySymbol),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = CreditTheme.TextDark
                            )
                        }

                        VerticalDivider(
                            modifier = Modifier.height(32.dp),
                            color = CreditTheme.CardBorder
                        )

                        // Col 2: Paid Amount
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Paid Amount",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                color = CreditTheme.TextMuted
                            )
                            Text(
                                text = CurrencyFormatter.formatInr(bill.paidAmount, currencySymbol),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = CreditTheme.AmountGreen
                            )
                        }

                        VerticalDivider(
                            modifier = Modifier.height(32.dp),
                            color = CreditTheme.CardBorder
                        )

                        // Col 3: Pending Amount
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Pending Amount",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                color = CreditTheme.TextMuted
                            )
                            Text(
                                text = CurrencyFormatter.formatInr(bill.remainingAmount, currencySymbol),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (bill.remainingAmount > 0.001) CreditTheme.AmountRed else CreditTheme.AmountGreen
                            )
                        }
                    }
                }
            }

            // CUSTOMER DETAILS CARD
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
                        Text(
                            text = "Customer Details",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = CreditTheme.TextDark
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val initial = customerName.trim().firstOrNull()?.uppercaseChar() ?: 'C'
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(CreditTheme.PrimaryIndigoLight),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initial.toString(),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp
                                    ),
                                    color = CreditTheme.PrimaryIndigo
                                )
                            }
                            Column {
                                Text(
                                    text = customerName,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = CreditTheme.TextDark
                                )
                                Text(
                                    text = customerMobile.ifBlank { "No mobile" },
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = CreditTheme.TextMuted
                                )
                            }
                        }

                        HorizontalDivider(color = CreditTheme.CardBorder)

                        // Date & Time
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DateRange,
                                    contentDescription = null,
                                    tint = CreditTheme.TextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Date & Time",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CreditTheme.TextMuted
                                )
                            }
                            Text(
                                text = formattedDateTime,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = CreditTheme.TextDark
                            )
                        }

                        // Billed By
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = CreditTheme.TextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Billed By",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CreditTheme.TextMuted
                                )
                            }
                            Text(
                                text = billedBy,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = CreditTheme.TextDark
                            )
                        }
                    }
                }
            }

            // ITEMS SECTION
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
                        Text(
                            text = "Items (${if (itemsList.isEmpty()) 1 else itemsList.size})",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = CreditTheme.TextDark
                        )

                        if (itemsList.isEmpty()) {
                            // Direct Credit Bill default entry
                            BillItemRow(
                                name = "Credit Purchase / Service",
                                quantity = 1,
                                unitPrice = bill.totalAmount,
                                lineTotal = bill.totalAmount,
                                currencySymbol = currencySymbol
                            )
                        } else {
                            itemsList.forEach { item ->
                                BillItemRow(
                                    name = item.productName,
                                    quantity = item.quantity,
                                    unitPrice = item.unitPrice,
                                    lineTotal = item.totalPrice,
                                    currencySymbol = currencySymbol
                                )
                            }
                        }

                        HorizontalDivider(color = CreditTheme.CardBorder)

                        // BILL SUMMARY
                        SummaryRow("Subtotal", CurrencyFormatter.formatInr(subtotal, currencySymbol))
                        if (discount > 0.001) {
                            SummaryRow("Discount", "-${CurrencyFormatter.formatInr(discount, currencySymbol)}")
                        }
                        if (tax > 0.001) {
                            SummaryRow("Tax (if any)", CurrencyFormatter.formatInr(tax, currencySymbol))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Total",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = CreditTheme.TextDark
                            )
                            Text(
                                text = CurrencyFormatter.formatInr(total, currencySymbol),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = CreditTheme.TextDark
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        // BOTTOM ACTIONS: Print Bill + Receive Payment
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
                        shareBillText(context, bill, customerName, total, billedBy, currencySymbol)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_print_bill"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CreditTheme.CardBorder)
                ) {
                    Icon(
                        imageVector = Icons.Default.Print,
                        contentDescription = null,
                        tint = CreditTheme.TextDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Print Bill",
                        fontWeight = FontWeight.SemiBold,
                        color = CreditTheme.TextDark
                    )
                }

                Button(
                    onClick = { onReceivePaymentForBill(bill) },
                    enabled = !isSettled,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_receive_payment_for_bill"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CreditTheme.PrimaryIndigo)
                ) {
                    Text(
                        text = if (isSettled) "Fully Settled" else "Receive Payment",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun BillItemRow(
    name: String,
    quantity: Int,
    unitPrice: Double,
    lineTotal: Double,
    currencySymbol: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFF1F5F9)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Restaurant,
                    contentDescription = null,
                    tint = CreditTheme.PrimaryIndigo,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column {
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = CreditTheme.TextDark
                )
                Text(
                    text = "$quantity × ${CurrencyFormatter.formatInr(unitPrice, currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = CreditTheme.TextMuted
                )
            }
        }

        Text(
            text = CurrencyFormatter.formatInr(lineTotal, currencySymbol),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = CreditTheme.TextDark
        )
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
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
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = CreditTheme.TextDark
        )
    }
}

private fun shareBillText(
    context: Context,
    bill: CustomerCreditBill,
    customerName: String,
    total: Double,
    billedBy: String,
    currencySymbol: String
) {
    val text = buildString {
        appendLine("===== CREDIT BILL #${bill.billNumber} =====")
        appendLine("Customer: $customerName")
        appendLine("Date: ${bill.dateText}")
        appendLine("Billed By: $billedBy")
        appendLine("Total Amount: ${CurrencyFormatter.formatInr(total, currencySymbol)}")
        appendLine("Paid Amount: ${CurrencyFormatter.formatInr(bill.paidAmount, currencySymbol)}")
        appendLine("Pending Amount: ${CurrencyFormatter.formatInr(bill.remainingAmount, currencySymbol)}")
        appendLine("===============================")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share Bill #${bill.billNumber}"))
}
