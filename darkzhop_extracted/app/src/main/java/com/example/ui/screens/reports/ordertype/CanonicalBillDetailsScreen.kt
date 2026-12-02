package com.example.ui.screens.reports.ordertype

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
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
import android.widget.Toast
import androidx.compose.material.icons.outlined.AssignmentReturn
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import com.example.data.model.SaleWithItems
import com.example.data.model.resolveOrderType
import com.example.data.util.CurrencyFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CanonicalBillDetailsScreen(
    saleWithItems: SaleWithItems,
    currencySymbol: String,
    onBack: () -> Unit,
    onPrint: (SaleWithItems) -> Unit = {},
    onReturnItems: (() -> Unit)? = null,
    onRefundPayment: (() -> Unit)? = null,
    onVoidBill: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sale = saleWithItems.sale
    val items = saleWithItems.items
    var showMoreSheet by remember { mutableStateOf(false) }

    BackHandler {
        onBack()
    }

    val dateTimeFormatted = remember(sale.timestamp) {
        val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
        fmt.format(Date(sale.timestamp))
    }

    val orderTypeDisplay = remember(sale) {
        sale.resolveOrderType()
    }

    val customerDisplay = remember(sale) {
        val name = sale.customerName.ifBlank { "Walk-in" }
        if (sale.customerPhone.isNotBlank()) "$name (${sale.customerPhone})" else name
    }

    val billedBy = remember(sale) {
        sale.cashierName.ifBlank { "Owner" }
    }

    val attendee = remember(sale) {
        sale.attendeeName.ifBlank { "—" }
    }

    val table = remember(sale) {
        sale.tableName.ifBlank { "—" }
    }

    var isGstExpanded by remember { mutableStateOf(false) }

    val statusUpper = sale.status.trim().uppercase()
    val isPaid = statusUpper == "COMPLETED" || statusUpper == "PAID"
    val isCredit = sale.paymentMethod.contains("CREDIT", ignoreCase = true) || statusUpper == "CREDIT"
    val isRefunded = statusUpper == "REFUNDED" || statusUpper == "CANCELLED"

    val (statusLabel, statusBg, statusColor) = when {
        isRefunded -> Triple(statusUpper, OrderTypeTheme.DangerRedBg, OrderTypeTheme.DangerRed)
        isCredit -> Triple("CREDIT", OrderTypeTheme.WarningAmberBg, OrderTypeTheme.WarningAmber)
        else -> Triple("PAID", OrderTypeTheme.PositiveGreenBg, OrderTypeTheme.PositiveGreen)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OrderTypeTheme.ScreenBg)
            .navigationBarsPadding()
    ) {
        // =====================================================================
        // HEADER: Back Arrow, Bill #, Date & Time, Status Badge
        // =====================================================================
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
                    tint = OrderTypeTheme.TextDark
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Bill #${sale.receiptNumber}",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = OrderTypeTheme.TextDark
                )
                Text(
                    text = dateTimeFormatted,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = OrderTypeTheme.TextMuted
                )
            }

            // Status Badge
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = statusBg,
                modifier = Modifier.padding(start = 8.dp)
            ) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = statusColor,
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
            // =================================================================
            // BILL ACTIONS: Edit, Print, PDF, More
            // =================================================================
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BillActionButton(
                        icon = Icons.Default.Edit,
                        label = "Edit",
                        modifier = Modifier.weight(1f),
                        onClick = { /* Authorized edit flow */ }
                    )
                    BillActionButton(
                        icon = Icons.Default.Print,
                        label = "Print",
                        modifier = Modifier.weight(1f),
                        onClick = { onPrint(saleWithItems) }
                    )
                    BillActionButton(
                        icon = Icons.Default.PictureAsPdf,
                        label = "PDF",
                        modifier = Modifier.weight(1f),
                        onClick = { shareReceiptPdf(context, saleWithItems) }
                    )
                    BillActionButton(
                        icon = Icons.Default.MoreVert,
                        label = "More",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_canonical_bill_more"),
                        onClick = { showMoreSheet = true }
                    )
                }
            }

            // =================================================================
            // BILL INFORMATION CARD
            // =================================================================
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = OrderTypeTheme.CardBg),
                    border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Bill Information",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = OrderTypeTheme.TextDark
                        )

                        HorizontalDivider(color = OrderTypeTheme.CardBorder)

                        BillInfoRow("Order Type", orderTypeDisplay)
                        BillInfoRow("Date & Time", dateTimeFormatted)
                        BillInfoRow("Payment Method", sale.paymentMethod.replace("_", " "))
                        BillInfoRow("Customer", customerDisplay)
                        BillInfoRow("Billed By", billedBy)
                        BillInfoRow("Attendee", attendee)
                        if (table.isNotBlank()) {
                            BillInfoRow("Table", table)
                        }
                    }
                }
            }

            // =================================================================
            // ITEMS LIST
            // =================================================================
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = OrderTypeTheme.CardBg),
                    border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Items (${items.size})",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = OrderTypeTheme.TextDark
                        )

                        HorizontalDivider(color = OrderTypeTheme.CardBorder)

                        items.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFFF1F5F9)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = item.productName.take(1).uppercase(),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = OrderTypeTheme.PrimaryIndigo
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    Column {
                                        Text(
                                            text = item.productName,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = OrderTypeTheme.TextDark
                                        )
                                        Text(
                                            text = "Tax ${item.taxRate.toInt()}%",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                            color = Color(0xFFD97706)
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Text(
                                        text = "${item.quantity}",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = OrderTypeTheme.TextDark
                                    )
                                    Text(
                                        text = CurrencyFormatter.formatInr(item.unitPrice, currencySymbol),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 13.sp,
                                            color = OrderTypeTheme.TextMuted
                                        )
                                    )
                                    Text(
                                        text = CurrencyFormatter.formatInr(item.totalPrice, currencySymbol),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = OrderTypeTheme.TextDark
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // =================================================================
            // ADDITIONAL CHARGES (ONLY IF PRESENT)
            // =================================================================
            val hasServiceCharge = sale.taxAmount > 0.0 && sale.subtotal + sale.taxAmount < sale.totalAmount
            val additionalChargeAmt = (sale.totalAmount - (sale.subtotal + sale.taxAmount - sale.discountAmount)).coerceAtLeast(0.0)

            if (additionalChargeAmt > 0.01) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = OrderTypeTheme.CardBg),
                        border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Additional Charges",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = OrderTypeTheme.TextDark
                            )

                            HorizontalDivider(color = OrderTypeTheme.CardBorder)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Service Charge",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                    color = OrderTypeTheme.TextMuted
                                )
                                Text(
                                    text = CurrencyFormatter.formatInr(additionalChargeAmt, currencySymbol),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = OrderTypeTheme.TextDark
                                )
                            }
                        }
                    }
                }
            }

            // =================================================================
            // GST BREAKDOWN (INTERACTIVE ACCORDION)
            // =================================================================
            if (sale.taxAmount > 0.001) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { isGstExpanded = !isGstExpanded },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = OrderTypeTheme.CardBg),
                        border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "GST Breakdown",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = OrderTypeTheme.TextDark
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = CurrencyFormatter.formatInr(sale.taxAmount, currencySymbol),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color(0xFFD97706)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = if (isGstExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Toggle GST",
                                        tint = OrderTypeTheme.TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            if (isGstExpanded) {
                                HorizontalDivider(color = OrderTypeTheme.CardBorder, modifier = Modifier.padding(vertical = 4.dp))

                                val cgst = if (sale.cgstAmount > 0.0) sale.cgstAmount else sale.taxAmount / 2.0
                                val sgst = if (sale.sgstAmount > 0.0) sale.sgstAmount else sale.taxAmount / 2.0

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("CGST @${sale.taxRate / 2}%", style = MaterialTheme.typography.bodySmall, color = OrderTypeTheme.TextMuted)
                                    Text(CurrencyFormatter.formatInr(cgst, currencySymbol), style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = OrderTypeTheme.TextDark)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("SGST @${sale.taxRate / 2}%", style = MaterialTheme.typography.bodySmall, color = OrderTypeTheme.TextMuted)
                                    Text(CurrencyFormatter.formatInr(sgst, currencySymbol), style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = OrderTypeTheme.TextDark)
                                }
                            }
                        }
                    }
                }
            }

            // =================================================================
            // BILL SUMMARY
            // =================================================================
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = OrderTypeTheme.CardBg),
                    border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Bill Summary",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = OrderTypeTheme.TextDark
                        )

                        HorizontalDivider(color = OrderTypeTheme.CardBorder)

                        BillInfoRow("Subtotal", CurrencyFormatter.formatInr(sale.subtotal, currencySymbol))

                        if (additionalChargeAmt > 0.01) {
                            BillInfoRow("Service Charge", CurrencyFormatter.formatInr(additionalChargeAmt, currencySymbol))
                        }

                        if (sale.discountAmount > 0.01) {
                            BillInfoRow("Discount", "- ${CurrencyFormatter.formatInr(sale.discountAmount, currencySymbol)}")
                        }

                        if (sale.taxAmount > 0.01) {
                            BillInfoRow("GST (${sale.taxRate.toInt()}%)", CurrencyFormatter.formatInr(sale.taxAmount, currencySymbol))
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Grand Total in Indigo Banner
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = OrderTypeTheme.PrimaryIndigo,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Grand Total",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White
                                )
                                Text(
                                    text = CurrencyFormatter.formatInr(sale.totalAmount, currencySymbol),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // =================================================================
            // BILL NOTE (IF PRESENT)
            // =================================================================
            if (sale.customerNote.isNotBlank()) {
                val cleanNote = sale.customerNote.replace(Regex("\\[OrderType:[^\\]]+\\]"), "").trim()
                if (cleanNote.isNotBlank()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF9C3)),
                            border = BorderStroke(1.dp, Color(0xFFFEF08A))
                        ) {
                            Text(
                                text = "💛 $cleanNote",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = Color(0xFF854D0E),
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    if (showMoreSheet) {
        val statusUp = sale.status.trim().uppercase()
        val isFinalVoid = statusUp == "VOIDED" || statusUp == "CANCELLED" || statusUp == "REFUNDED"
        ModalBottomSheet(
            onDismissRequest = { showMoreSheet = false },
            containerColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "More Actions",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = OrderTypeTheme.TextDark
                )
                if (!isFinalVoid && onReturnItems != null) {
                    OutlinedButton(
                        onClick = {
                            showMoreSheet = false
                            onReturnItems()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("canonical_action_return_items"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.AssignmentReturn, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Return Items")
                    }
                }
                if (!isFinalVoid && onRefundPayment != null) {
                    OutlinedButton(
                        onClick = {
                            showMoreSheet = false
                            onRefundPayment()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("canonical_action_refund_payment"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Refund Payment")
                    }
                }
                if (!isFinalVoid && onVoidBill != null) {
                    OutlinedButton(
                        onClick = {
                            showMoreSheet = false
                            onVoidBill()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("canonical_action_void_bill"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.Block, contentDescription = null, tint = OrderTypeTheme.DangerRed, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Void Bill", color = OrderTypeTheme.DangerRed)
                    }
                }
                OutlinedButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Receipt Number", sale.receiptNumber))
                        Toast.makeText(context, "Copied #${sale.receiptNumber}", Toast.LENGTH_SHORT).show()
                        showMoreSheet = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("canonical_action_copy_receipt"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Copy Receipt #")
                }
            }
        }
    }
}

@Composable
private fun BillActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(15.dp),
            tint = OrderTypeTheme.TextDark
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = OrderTypeTheme.TextDark
        )
    }
}

@Composable
private fun BillInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            color = OrderTypeTheme.TextMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = OrderTypeTheme.TextDark
        )
    }
}

private fun shareReceiptPdf(context: Context, saleWithItems: SaleWithItems) {
    val s = saleWithItems.sale
    val text = buildString {
        appendLine("===== BILL #${s.receiptNumber} =====")
        appendLine("Date: ${SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(s.timestamp))}")
        appendLine("Customer: ${s.customerName.ifBlank { "Walk-in" }}")
        appendLine("Order Type: ${s.resolveOrderType()}")
        appendLine("--------------------------------")
        for (item in saleWithItems.items) {
            appendLine("${item.productName} x ${item.quantity} = ₹${item.totalPrice}")
        }
        appendLine("--------------------------------")
        appendLine("Subtotal: ₹${s.subtotal}")
        appendLine("GST: ₹${s.taxAmount}")
        appendLine("Total: ₹${s.totalAmount}")
        appendLine("================================")
    }

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Bill #${s.receiptNumber}")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share Bill"))
}
