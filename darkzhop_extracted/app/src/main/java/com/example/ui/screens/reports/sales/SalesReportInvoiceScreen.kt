package com.example.ui.screens.reports.sales

import android.content.Context
import android.content.Intent
import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AssignmentReturn
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.InvoiceReturnState
import com.example.data.model.RefundSettlementStatus
import com.example.data.model.SaleWithItems
import com.example.data.repository.ReturnsRefundsEngine

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesReportInvoiceScreen(
    saleWithItems: SaleWithItems,
    customerPayments: List<CustomerPaymentEntity>,
    currencySymbol: String,
    onBack: () -> Unit,
    onPrint: (SaleWithItems) -> Unit = {},
    invoiceReturnSummary: ReturnsRefundsEngine.InvoiceReturnSummary? = null,
    onReturnItems: (() -> Unit)? = null,
    onRefundPayment: (() -> Unit)? = null,
    onVoidBill: ((String) -> Unit)? = null,
    onOpenReturnDetail: ((Long) -> Unit)? = null,
    onOpenRefundDetail: ((Long) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sale = saleWithItems.sale
    val items = saleWithItems.items

    var showMoreSheet by remember { mutableStateOf(false) }
    var showVoidDialog by remember { mutableStateOf(false) }
    var voidReason by remember { mutableStateOf("Cancelled / Voided Bill") }

    val statusUpper = sale.status.trim().uppercase()
    val isCredit = sale.paymentMethod.contains("CREDIT", ignoreCase = true) || statusUpper == "CREDIT"
    val isVoidedOrCancelled = statusUpper == "REFUNDED" || statusUpper == "CANCELLED" || statusUpper == "VOIDED"

    val (collectedAmount, dueAmount) = remember(saleWithItems, customerPayments) {
        SalesReportCalculationEngine.computeSalePaymentStatus(saleWithItems, customerPayments)
    }

    val (badgeText, badgeBg, badgeColor) = when {
        isVoidedOrCancelled -> Triple(statusUpper, Color(0xFFFEE2E2), Color(0xFFDC2626))
        invoiceReturnSummary?.returnState == InvoiceReturnState.FULLY_RETURNED ->
            Triple("RETURNED", Color(0xFFFEE2E2), Color(0xFFDC2626))
        invoiceReturnSummary?.returnState == InvoiceReturnState.PARTIALLY_RETURNED ->
            Triple("PART RETURNED", SalesReportTheme.DueAmberBg, SalesReportTheme.DueAmber)
        isCredit && dueAmount > 0 -> Triple("PART PAID", SalesReportTheme.DueAmberBg, SalesReportTheme.DueAmber)
        else -> Triple("PAID", SalesReportTheme.CollectedGreenBg, SalesReportTheme.CollectedGreen)
    }

    val dateFormatted = remember(sale.timestamp) {
        SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.US).format(Date(sale.timestamp))
    }

    val timeOnlyFormatted = remember(sale.timestamp) {
        SimpleDateFormat("h:mm a", Locale.US).format(Date(sale.timestamp))
    }

    val paymentMethodDisplay = remember(sale.paymentMethod) {
        when {
            sale.paymentMethod.contains("UPI", ignoreCase = true) -> "UPI"
            sale.paymentMethod.contains("CARD", ignoreCase = true) -> "Card"
            sale.paymentMethod.contains("CASH", ignoreCase = true) -> "Cash"
            sale.paymentMethod.contains("CREDIT", ignoreCase = true) -> "Credit / Pay Later"
            else -> sale.paymentMethod
        }
    }

    val orderTypeDisplay = remember(sale.orderType) {
        if (sale.orderType.isNotBlank()) sale.orderType else "Sale"
    }

    val cleanReceiptNum = remember(sale.receiptNumber) {
        sale.receiptNumber.replace("INV-2025-", "").replace("INV-", "")
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SalesReportTheme.Background)
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("sales_report_invoice_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // =====================================================================
        // HEADER: Back Arrow, Title "Invoice", Receipt #, Status Badge
        // =====================================================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("btn_invoice_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = SalesReportTheme.TextNavy
                    )
                }

                Column {
                    Text(
                        text = "Invoice",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ),
                        color = SalesReportTheme.TextNavy
                    )
                    Text(
                        text = "#$cleanReceiptNum",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = SalesReportTheme.TextMuted
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = badgeBg
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    ),
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // =====================================================================
        // ACTION BUTTONS: Share, Print, More
        // =====================================================================
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Share Button
            OutlinedButton(
                onClick = {
                    shareInvoiceText(context, saleWithItems, currencySymbol)
                },
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .testTag("btn_invoice_share"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SalesReportTheme.CardBorder)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "Share",
                        tint = SalesReportTheme.PrimaryBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Share",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        ),
                        color = SalesReportTheme.PrimaryBlue
                    )
                }
            }

            // Print Button
            OutlinedButton(
                onClick = {
                    onPrint(saleWithItems)
                    Toast.makeText(context, "Printing invoice #$cleanReceiptNum...", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .testTag("btn_invoice_print"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SalesReportTheme.CardBorder)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Print,
                        contentDescription = "Print",
                        tint = SalesReportTheme.PrimaryBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Print",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        ),
                        color = SalesReportTheme.PrimaryBlue
                    )
                }
            }

            // More Options Sheet Trigger
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SalesReportTheme.SurfaceWhite,
                border = BorderStroke(1.dp, SalesReportTheme.CardBorder),
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showMoreSheet = true }
                    .testTag("btn_invoice_more"),
                shadowElevation = 0.5.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "More Actions",
                        tint = SalesReportTheme.TextNavy,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // =====================================================================
        // CUSTOMER CARD
        // =====================================================================
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = SalesReportTheme.SurfaceWhite,
            border = BorderStroke(1.dp, SalesReportTheme.CardBorder),
            shadowElevation = 0.5.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Black avatar with brand/customer text
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1E293B)),
                    contentAlignment = Alignment.Center
                ) {
                    val initials = if (sale.customerName.isNotBlank()) {
                        sale.customerName.take(2).uppercase()
                    } else "WK"
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        ),
                        color = Color.White
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val customerName = if (sale.customerName.isNotBlank()) sale.customerName else "Walk-in Customer"
                    Text(
                        text = customerName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        ),
                        color = SalesReportTheme.TextNavy
                    )

                    if (sale.customerPhone.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Call,
                                contentDescription = null,
                                tint = SalesReportTheme.TextMuted,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = sale.customerPhone,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = SalesReportTheme.TextMuted
                            )
                        }
                    }

                    if (sale.customerGstin.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Badge,
                                contentDescription = null,
                                tint = SalesReportTheme.TextMuted,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (sale.customerGstin.startsWith("GSTIN", ignoreCase = true)) sale.customerGstin else "GSTIN: ${sale.customerGstin}",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = SalesReportTheme.TextMuted
                            )
                        }
                    }
                }
            }
        }

        // =====================================================================
        // INVOICE DETAILS CARD (2 Columns)
        // =====================================================================
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = SalesReportTheme.SurfaceWhite,
            border = BorderStroke(1.dp, SalesReportTheme.CardBorder),
            shadowElevation = 0.5.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Invoice Details",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    ),
                    color = SalesReportTheme.TextNavy
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Left Column
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column {
                            Text(
                                text = "Date & Time",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = SalesReportTheme.TextMuted
                            )
                            Text(
                                text = dateFormatted,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                ),
                                color = SalesReportTheme.TextNavy
                            )
                        }

                        Column {
                            Text(
                                text = "Order Type",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = SalesReportTheme.TextMuted
                            )
                            Text(
                                text = orderTypeDisplay,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                ),
                                color = SalesReportTheme.TextNavy
                            )
                        }
                    }

                    // Right Column
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column {
                            Text(
                                text = "Payment Method",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = SalesReportTheme.TextMuted
                            )
                            Text(
                                text = paymentMethodDisplay,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                ),
                                color = SalesReportTheme.TextNavy
                            )
                        }

                        Column {
                            Text(
                                text = "Bill Status",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = SalesReportTheme.TextMuted
                            )
                            Text(
                                text = badgeText.lowercase().replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                ),
                                color = badgeColor
                            )
                        }
                    }
                }
            }
        }

        // =====================================================================
        // ITEMS TABLE
        // =====================================================================
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = SalesReportTheme.SurfaceWhite,
            border = BorderStroke(1.dp, SalesReportTheme.CardBorder),
            shadowElevation = 0.5.dp
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Items (${items.size})",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    ),
                    color = SalesReportTheme.TextNavy,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                // Table Header Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PRODUCT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = SalesReportTheme.TextMuted,
                        modifier = Modifier.weight(1.8f)
                    )
                    Text(
                        text = "QTY",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = SalesReportTheme.TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(0.7f)
                    )
                    Text(
                        text = "PRICE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = SalesReportTheme.TextMuted,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "TOTAL",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = SalesReportTheme.TextMuted,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1.2f)
                    )
                }

                HorizontalDivider(color = SalesReportTheme.CardBorder.copy(alpha = 0.8f))

                // Items Rows
                items.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.productName,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            ),
                            color = SalesReportTheme.TextNavy,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1.8f)
                        )

                        // QTY in rounded yellow badge
                        Box(
                            modifier = Modifier.weight(0.7f),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFFEF3C7),
                                modifier = Modifier.size(24.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${item.quantity}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        ),
                                        color = Color(0xFFD97706)
                                    )
                                }
                            }
                        }

                        Text(
                            text = formatSalesAmount(item.unitPrice, currencySymbol),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            color = SalesReportTheme.TextMuted,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f)
                        )

                        Text(
                            text = formatSalesAmount(item.totalPrice, currencySymbol),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            ),
                            color = SalesReportTheme.TextNavy,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1.2f)
                        )
                    }
                    HorizontalDivider(color = SalesReportTheme.CardBorder.copy(alpha = 0.4f))
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Subtotal
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Subtotal",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = SalesReportTheme.TextMuted
                    )
                    Text(
                        text = formatSalesAmount(sale.subtotal, currencySymbol),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        ),
                        color = SalesReportTheme.TextNavy
                    )
                }

                // Highlighted Total Row (Blue background row)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFEFF6FF),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = SalesReportTheme.PrimaryBlue
                        )
                        Text(
                            text = formatSalesAmount(sale.totalAmount, currencySymbol),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            ),
                            color = SalesReportTheme.PrimaryBlue
                        )
                    }
                }

                // Collected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Collected",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        ),
                        color = SalesReportTheme.CollectedGreen
                    )
                    Text(
                        text = formatSalesAmount(collectedAmount, currencySymbol),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        ),
                        color = SalesReportTheme.CollectedGreen
                    )
                }

                // Due
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Due",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        ),
                        color = SalesReportTheme.DueAmber
                    )
                    Text(
                        text = formatSalesAmount(dueAmount, currencySymbol),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        ),
                        color = SalesReportTheme.DueAmber
                    )
                }
            }
        }

        // =====================================================================
        // PAYMENT HISTORY SECTION
        // =====================================================================
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = SalesReportTheme.SurfaceWhite,
            border = BorderStroke(1.dp, SalesReportTheme.CardBorder),
            shadowElevation = 0.5.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Payment history",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    ),
                    color = SalesReportTheme.TextNavy
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(SalesReportTheme.PaleBlueBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Receipt,
                                contentDescription = null,
                                tint = SalesReportTheme.PrimaryBlue,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Text(
                            text = "$timeOnlyFormatted  •  $paymentMethodDisplay",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            color = SalesReportTheme.TextMuted
                        )
                    }

                    Text(
                        text = formatSalesAmount(collectedAmount, currencySymbol),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        color = SalesReportTheme.CollectedGreen
                    )
                }
            }
        }

        // =====================================================================
        // LINKED RETURN & REFUND HISTORY (SHOWN ONLY WHEN RETURNS/REFUNDS EXIST)
        // =====================================================================
        if (invoiceReturnSummary != null && (invoiceReturnSummary.hasReturns || invoiceReturnSummary.hasRefunds)) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("invoice_return_history_card"),
                shape = RoundedCornerShape(16.dp),
                color = SalesReportTheme.SurfaceWhite,
                border = BorderStroke(1.dp, SalesReportTheme.CardBorder),
                shadowElevation = 0.5.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Return & Refund History",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = SalesReportTheme.TextNavy
                        )
                        if (invoiceReturnSummary.returnState != InvoiceReturnState.NO_RETURNS) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (invoiceReturnSummary.returnState == InvoiceReturnState.FULLY_RETURNED) {
                                    Color(0xFFFEE2E2)
                                } else {
                                    SalesReportTheme.DueAmberBg
                                }
                            ) {
                                Text(
                                    text = invoiceReturnSummary.returnState.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (invoiceReturnSummary.returnState == InvoiceReturnState.FULLY_RETURNED) {
                                        Color(0xFFDC2626)
                                    } else {
                                        SalesReportTheme.DueAmber
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = SalesReportTheme.CardBorder.copy(alpha = 0.7f))

                    InvoiceReturnRow(
                        "Original Invoice Total",
                        ReturnsRefundsEngine.formatMoney(invoiceReturnSummary.originalTotal, currencySymbol)
                    )
                    if (invoiceReturnSummary.returnedValue > 0.005) {
                        InvoiceReturnRow(
                            "Returned Value (${ReturnsRefundsEngine.formatQty(invoiceReturnSummary.returnedUnits)} unit)",
                            "- ${ReturnsRefundsEngine.formatMoney(invoiceReturnSummary.returnedValue, currencySymbol)}",
                            valueColor = Color(0xFFDC2626)
                        )
                    }
                    InvoiceReturnRow(
                        "Net Sales Effect",
                        ReturnsRefundsEngine.formatMoney(invoiceReturnSummary.netSalesEffect, currencySymbol),
                        valueColor = SalesReportTheme.PrimaryBlue
                    )
                    if (invoiceReturnSummary.paidRefundTotal > 0.005) {
                        InvoiceReturnRow(
                            "Refund Paid",
                            ReturnsRefundsEngine.formatMoney(invoiceReturnSummary.paidRefundTotal, currencySymbol),
                            valueColor = SalesReportTheme.CollectedGreen
                        )
                    }
                    if (invoiceReturnSummary.pendingRefundTotal > 0.005) {
                        InvoiceReturnRow(
                            "Refund Pending",
                            ReturnsRefundsEngine.formatMoney(invoiceReturnSummary.pendingRefundTotal, currencySymbol),
                            valueColor = SalesReportTheme.DueAmber
                        )
                    }

                    if (invoiceReturnSummary.returns.isNotEmpty()) {
                        HorizontalDivider(color = SalesReportTheme.CardBorder.copy(alpha = 0.6f))
                        invoiceReturnSummary.returns.forEach { ret ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = onOpenReturnDetail != null) {
                                        onOpenReturnDetail?.invoke(ret.salesReturn.id)
                                    }
                                    .padding(vertical = 6.dp)
                                    .testTag("invoice_link_return_${ret.salesReturn.returnNumber}"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = ret.salesReturn.returnNumber,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFF4F46E5)
                                    )
                                    Text(
                                        text = "${ReturnsRefundsEngine.formatQty(ret.salesReturn.totalReturnedUnits)} unit(s) returned",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SalesReportTheme.TextMuted
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = ReturnsRefundsEngine.formatMoney(ret.salesReturn.totalReturnValue, currencySymbol),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = SalesReportTheme.TextNavy
                                    )
                                    if (onOpenReturnDetail != null) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = "Open Return",
                                            tint = Color(0xFF4F46E5),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (invoiceReturnSummary.refunds.isNotEmpty()) {
                        HorizontalDivider(color = SalesReportTheme.CardBorder.copy(alpha = 0.6f))
                        invoiceReturnSummary.refunds.forEach { ref ->
                            val st = RefundSettlementStatus.fromCode(ref.status)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = onOpenRefundDetail != null) {
                                        onOpenRefundDetail?.invoke(ref.id)
                                    }
                                    .padding(vertical = 6.dp)
                                    .testTag("invoice_link_refund_${ref.refundNumber}"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${ref.refundNumber} • ${st.label}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = SalesReportTheme.TextNavy
                                    )
                                    Text(
                                        text = "Method: ${ref.method}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SalesReportTheme.TextMuted
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = ReturnsRefundsEngine.formatMoney(ref.approvedAmount, currencySymbol),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = SalesReportTheme.TextNavy
                                    )
                                    if (onOpenRefundDetail != null) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = "Open Refund",
                                            tint = Color(0xFF4F46E5),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    // More Actions Modal Bottom Sheet (Reference Screen 4)
    if (showMoreSheet) {
        val canReturnItems = !isVoidedOrCancelled &&
            onReturnItems != null &&
            (invoiceReturnSummary == null || invoiceReturnSummary.returnState != InvoiceReturnState.FULLY_RETURNED)
        val canRefundPayment = !isVoidedOrCancelled &&
            onRefundPayment != null &&
            (invoiceReturnSummary == null || invoiceReturnSummary.remainingRefundableAmount > 0.005)
        val canVoidBill = !isVoidedOrCancelled &&
            onVoidBill != null &&
            (invoiceReturnSummary == null || (!invoiceReturnSummary.hasReturns && !invoiceReturnSummary.hasRefunds))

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
                    color = SalesReportTheme.TextNavy,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )

                if (onReturnItems != null) {
                    if (canReturnItems) {
                        InvoiceMoreActionTile(
                            title = "Return Items",
                            subtitle = "Create a product return from this bill",
                            icon = Icons.Outlined.AssignmentReturn,
                            iconBg = Color(0xFFEEF2FF),
                            iconTint = Color(0xFF4F46E5),
                            testTag = "action_return_items",
                            enabled = true,
                            onClick = {
                                showMoreSheet = false
                                onReturnItems.invoke()
                            }
                        )
                    } else {
                        val ineligibleReason = when {
                            isVoidedOrCancelled -> "Unavailable — this bill is already ${statusUpper.lowercase()}"
                            invoiceReturnSummary?.returnState == InvoiceReturnState.FULLY_RETURNED ->
                                "Unavailable — all purchased items have already been returned"
                            else -> "Unavailable for this bill"
                        }
                        InvoiceMoreActionTile(
                            title = "Return Items",
                            subtitle = ineligibleReason,
                            icon = Icons.Outlined.AssignmentReturn,
                            iconBg = Color(0xFFF1F5F9),
                            iconTint = SalesReportTheme.TextMuted,
                            testTag = "action_return_items_unavailable",
                            enabled = false,
                            onClick = {}
                        )
                    }
                }

                if (canRefundPayment) {
                    InvoiceMoreActionTile(
                        title = "Refund Payment",
                        subtitle = "Record a payment refund without item return",
                        icon = Icons.Outlined.Payments,
                        iconBg = Color(0xFFEFF6FF),
                        iconTint = Color(0xFF2563EB),
                        testTag = "action_refund_payment",
                        onClick = {
                            showMoreSheet = false
                            onRefundPayment?.invoke()
                        }
                    )
                }

                if (canVoidBill) {
                    InvoiceMoreActionTile(
                        title = "Void Bill",
                        subtitle = "Cancel this bill (full auditable void)",
                        icon = Icons.Outlined.Block,
                        iconBg = Color(0xFFFEF2F2),
                        iconTint = Color(0xFFDC2626),
                        testTag = "action_void_bill",
                        onClick = {
                            showMoreSheet = false
                            showVoidDialog = true
                        }
                    )
                }

                InvoiceMoreActionTile(
                    title = "Copy Receipt #",
                    subtitle = "Copy ${sale.receiptNumber} to clipboard",
                    icon = Icons.Outlined.ContentCopy,
                    iconBg = Color(0xFFF1F5F9),
                    iconTint = SalesReportTheme.TextNavy,
                    testTag = "action_copy_receipt",
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        val clip = android.content.ClipData.newPlainText("Receipt Number", sale.receiptNumber)
                        clipboard.setPrimaryClip(clip)
                        Toast.makeText(context, "Copied #${sale.receiptNumber}", Toast.LENGTH_SHORT).show()
                        showMoreSheet = false
                    }
                )
            }
        }
    }

    if (showVoidDialog) {
        AlertDialog(
            onDismissRequest = { showVoidDialog = false },
            title = { Text("Void Bill #${sale.receiptNumber}?", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Voiding cancels the entire invoice in an auditable manner, restores stock, and reverses cash/loyalty effects. This cannot be undone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SalesReportTheme.TextMuted
                    )
                    OutlinedTextField(
                        value = voidReason,
                        onValueChange = { voidReason = it },
                        label = { Text("Reason for Void") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showVoidDialog = false
                        onVoidBill?.invoke(voidReason.trim().ifBlank { "Cancelled / Voided Bill" })
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    modifier = Modifier.testTag("btn_confirm_void_bill")
                ) {
                    Text("Confirm Void")
                }
            },
            dismissButton = {
                TextButton(onClick = { showVoidDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun InvoiceMoreActionTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconBg: Color,
    iconTint: Color,
    testTag: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (enabled) Color.White else Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, SalesReportTheme.CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (enabled) SalesReportTheme.TextNavy else SalesReportTheme.TextMuted
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SalesReportTheme.TextMuted
                )
            }
            if (enabled) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = SalesReportTheme.TextMuted
                )
            }
        }
    }
}

@Composable
private fun InvoiceReturnRow(
    label: String,
    value: String,
    valueColor: Color = SalesReportTheme.TextNavy
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = SalesReportTheme.TextMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = valueColor
        )
    }
}

private fun shareInvoiceText(
    context: Context,
    saleWithItems: SaleWithItems,
    currencySymbol: String
) {
    val sale = saleWithItems.sale
    val text = buildString {
        appendLine("=== INVOICE #${sale.receiptNumber} ===")
        appendLine("Customer: ${sale.customerName.ifBlank { "Walk-in" }}")
        appendLine("Date: ${SimpleDateFormat("dd/MM/yyyy h:mm a", Locale.US).format(Date(sale.timestamp))}")
        appendLine("Payment Method: ${sale.paymentMethod}")
        appendLine("--------------------------------")
        saleWithItems.items.forEach { item ->
            appendLine("${item.productName} x ${item.quantity} = ${formatSalesAmount(item.totalPrice, currencySymbol)}")
        }
        appendLine("--------------------------------")
        appendLine("Total: ${formatSalesAmount(sale.totalAmount, currencySymbol)}")
        appendLine("Thank you for your business!")
    }

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Invoice #${sale.receiptNumber}")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share Invoice via"))
}
