package com.example.ui.screens.reports.returns

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AssignmentReturn
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RefundRecordEntity
import com.example.data.model.RefundSettlementStatus
import com.example.data.model.ReturnDocumentStatus
import com.example.data.model.ReturnReasonOption
import com.example.data.model.ReturnResolutionType
import com.example.data.model.SalesReturnItemEntity
import com.example.data.model.SalesReturnWithItems
import com.example.data.model.StockDisposition
import com.example.data.repository.ReturnsRefundsEngine
import com.example.ui.theme.LocalPosStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Screen B — Return Detail Page.
 * Displays canonical return metadata, original invoice link, item-level snapshot & stock disposition
 * (including inspection approval actions for quarantined items), financial summary, and linked refund.
 */
@Composable
fun ReturnDetailScreen(
    returnWithItems: SalesReturnWithItems,
    linkedRefunds: List<RefundRecordEntity>,
    currencySymbol: String,
    onOpenOriginalInvoice: (Long) -> Unit,
    onOpenRefundDetail: (Long) -> Unit,
    onApproveInspection: (returnItemId: Long, restockToSaleable: Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalPosStrings.current
    val header = returnWithItems.salesReturn
    val items = returnWithItems.items
    val statusObj = ReturnDocumentStatus.fromCode(header.status)
    val (statusBg, statusTint) = when (statusObj) {
        ReturnDocumentStatus.COMPLETED -> ReturnsTheme.EmeraldSoftBg to ReturnsTheme.Emerald
        ReturnDocumentStatus.PENDING_REVIEW -> ReturnsTheme.AmberSoftBg to ReturnsTheme.Amber
        ReturnDocumentStatus.REVERSED -> ReturnsTheme.RoseSoftBg to ReturnsTheme.Rose
        ReturnDocumentStatus.RECORDED -> ReturnsTheme.IndigoSoftBg to ReturnsTheme.PrimaryIndigo
    }

    val formattedDate = remember(header.timestamp) {
        SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.US).format(Date(header.timestamp))
    }

    val totalRefundPaid = remember(linkedRefunds) {
        linkedRefunds.filter {
            it.status != RefundSettlementStatus.REVERSED.code &&
                it.status != RefundSettlementStatus.FAILED.code
        }.sumOf { it.paidAmount }
    }
    val totalRefundPending = remember(linkedRefunds) {
        linkedRefunds.filter {
            it.status != RefundSettlementStatus.REVERSED.code &&
                it.status != RefundSettlementStatus.FAILED.code
        }.sumOf { it.remainingPayable }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ReturnsTheme.ScreenBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .testTag("return_detail_screen")
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ReturnsTheme.CardBg)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_return_detail_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = strings.back,
                        tint = ReturnsTheme.TextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.returnDetail,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        ),
                        color = ReturnsTheme.TextPrimary
                    )
                    Text(
                        text = header.returnNumber,
                        style = MaterialTheme.typography.bodySmall,
                        color = ReturnsTheme.TextMuted
                    )
                }
                Surface(shape = RoundedCornerShape(10.dp), color = statusBg) {
                    Text(
                        text = statusObj.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = statusTint,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                IconButton(
                    onClick = { shareReturnReceiptText(context, returnWithItems, linkedRefunds, currencySymbol) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_share_return_receipt")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = strings.share,
                        tint = ReturnsTheme.PrimaryIndigo
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Return Information Card
                item {
                    DetailCard(title = "Return Information") {
                        DetailInfoRow("Return ID", header.returnNumber)
                        DetailInfoRow("Return Date", formattedDate)
                        DetailInfoRow("Recorded By", header.operatorName.ifBlank { "Owner" })
                        DetailInfoRow("Return Reason", ReturnReasonOption.fromCode(header.primaryReason).label)
                        DetailInfoRow("Resolution", ReturnResolutionType.fromCode(header.resolutionType).label)
                        if (header.customerName.isNotBlank()) {
                            DetailInfoRow("Customer", header.customerName)
                        }
                        if (header.notes.isNotBlank()) {
                            DetailInfoRow("Notes", header.notes)
                        }
                    }
                }

                // Original Invoice Link Card
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ReturnsTheme.CardBg,
                        border = BorderStroke(1.dp, ReturnsTheme.CardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenOriginalInvoice(header.saleId) }
                            .testTag("card_open_original_invoice")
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
                                    .background(ReturnsTheme.IndigoSoftBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ReceiptLong,
                                    contentDescription = null,
                                    tint = ReturnsTheme.PrimaryIndigo
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Original Invoice (Sale)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ReturnsTheme.TextPrimary
                                )
                                Text(
                                    text = "Bill #${header.originalReceiptNumber}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ReturnsTheme.TextMuted
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Open Original Invoice",
                                tint = ReturnsTheme.PrimaryIndigo
                            )
                        }
                    }
                }

                // Returned Items List with Stock Disposition & Inspection Action
                item {
                    DetailCard(title = "Returned Items (${items.size})") {
                        items.forEachIndexed { idx, line ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    color = ReturnsTheme.CardBorder.copy(alpha = 0.7f),
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                            ReturnedItemRow(
                                item = line,
                                currencySymbol = currencySymbol,
                                onApproveInspection = onApproveInspection
                            )
                        }
                    }
                }

                // Return Financial Summary
                item {
                    DetailCard(title = "Return Summary") {
                        DetailInfoRow("Returned Subtotal", ReturnsRefundsEngine.formatMoney(header.subtotalReturned, currencySymbol))
                        if (header.itemDiscountAdjustment > 0.005) {
                            DetailInfoRow("Item Discount Adjustment", "- ${ReturnsRefundsEngine.formatMoney(header.itemDiscountAdjustment, currencySymbol)}")
                        }
                        if (header.billDiscountAdjustment > 0.005) {
                            DetailInfoRow("Bill Discount Allocation", "- ${ReturnsRefundsEngine.formatMoney(header.billDiscountAdjustment, currencySymbol)}")
                        }
                        if (header.taxAdjustment > 0.005) {
                            DetailInfoRow("Tax / GST Reversed", ReturnsRefundsEngine.formatMoney(header.taxAdjustment, currencySymbol))
                        }
                        HorizontalDivider(color = ReturnsTheme.CardBorder, modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Total Return Value",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = ReturnsTheme.TextPrimary
                            )
                            Text(
                                text = ReturnsRefundsEngine.formatMoney(header.totalReturnValue, currencySymbol),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = ReturnsTheme.PrimaryIndigo
                            )
                        }
                        if (header.creditBalanceReduced > 0.005) {
                            DetailInfoRow("Credit Balance Reduced", ReturnsRefundsEngine.formatMoney(header.creditBalanceReduced, currencySymbol))
                        }
                        if (totalRefundPaid > 0.005) {
                            DetailInfoRow("Refund Paid", ReturnsRefundsEngine.formatMoney(totalRefundPaid, currencySymbol))
                        }
                        if (totalRefundPending > 0.005) {
                            DetailInfoRow("Refund Pending", ReturnsRefundsEngine.formatMoney(totalRefundPending, currencySymbol))
                        }
                    }
                }

                // Linked Refund Cards
                if (linkedRefunds.isNotEmpty()) {
                    item {
                        DetailCard(title = "Linked Refund Records (${linkedRefunds.size})") {
                            linkedRefunds.forEachIndexed { idx, ref ->
                                if (idx > 0) HorizontalDivider(color = ReturnsTheme.CardBorder.copy(alpha = 0.6f))
                                val refStatus = RefundSettlementStatus.fromCode(ref.status)
                                val (bg, tint) = when (refStatus) {
                                    RefundSettlementStatus.PAID -> ReturnsTheme.EmeraldSoftBg to ReturnsTheme.Emerald
                                    RefundSettlementStatus.PENDING -> ReturnsTheme.AmberSoftBg to ReturnsTheme.Amber
                                    else -> ReturnsTheme.BlueSoftBg to ReturnsTheme.Blue
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onOpenRefundDetail(ref.id) }
                                        .padding(vertical = 8.dp)
                                        .testTag("linked_refund_${ref.refundNumber}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = ref.refundNumber,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                color = ReturnsTheme.TextPrimary
                                            )
                                            Surface(shape = RoundedCornerShape(6.dp), color = bg) {
                                                Text(
                                                    text = refStatus.label,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = tint,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Method: ${ref.method} • Paid: ${ReturnsRefundsEngine.formatMoney(ref.paidAmount, currencySymbol)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ReturnsTheme.TextMuted
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "Open Refund Detail",
                                        tint = ReturnsTheme.PrimaryIndigo
                                    )
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun ReturnedItemRow(
    item: SalesReturnItemEntity,
    currencySymbol: String,
    onApproveInspection: (returnItemId: Long, restockToSaleable: Boolean) -> Unit
) {
    val disposition = StockDisposition.fromCode(item.stockDisposition)
    val (dispBg, dispTint) = when (disposition) {
        StockDisposition.RESTOCKED -> ReturnsTheme.EmeraldSoftBg to ReturnsTheme.Emerald
        StockDisposition.NOT_RESTOCKED -> ReturnsTheme.RoseSoftBg to ReturnsTheme.Rose
        StockDisposition.QUARANTINE -> ReturnsTheme.AmberSoftBg to ReturnsTheme.Amber
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.productName,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = ReturnsTheme.TextPrimary
                )
                Text(
                    text = "${ReturnsRefundsEngine.formatQty(item.returnedQuantity)} ${item.unit} × ${ReturnsRefundsEngine.formatMoney(item.unitPriceSnapshot, currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ReturnsTheme.TextMuted
                )
            }
            Text(
                text = ReturnsRefundsEngine.formatMoney(item.lineReturnValue, currencySymbol),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = ReturnsTheme.TextPrimary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = RoundedCornerShape(8.dp), color = dispBg) {
                Text(
                    text = if (item.wasRecipeProduct && disposition == StockDisposition.NOT_RESTOCKED) {
                        "Prepared Item — Raw Stock Not Restocked"
                    } else {
                        disposition.label
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = dispTint,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            if (item.taxAdjustment > 0.005) {
                Text(
                    text = "GST: ${ReturnsRefundsEngine.formatMoney(item.taxAdjustment, currencySymbol)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ReturnsTheme.TextMuted
                )
            }
        }

        // Inspection approval controls for quarantined items
        if (disposition == StockDisposition.QUARANTINE) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!item.wasRecipeProduct) {
                    OutlinedButton(
                        onClick = { onApproveInspection(item.id, true) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_inspect_restock_${item.id}")
                    ) {
                        Text("Approve & Restock", fontSize = 12.sp, color = ReturnsTheme.Emerald)
                    }
                }
                OutlinedButton(
                    onClick = { onApproveInspection(item.id, false) },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_inspect_defective_${item.id}")
                ) {
                    Text("Mark Defective", fontSize = 12.sp, color = ReturnsTheme.Rose)
                }
            }
        }
    }
}

/**
 * Screen G — Refund Detail Page.
 * Displays financial refund status, method, settlement timestamps, linked return (if any),
 * linked original invoice, and "Record Refund Payment" action for Pending / Partially Paid refunds.
 */
@Composable
fun RefundDetailScreen(
    refund: RefundRecordEntity,
    linkedReturn: SalesReturnWithItems?,
    currencySymbol: String,
    onOpenLinkedReturn: (Long) -> Unit,
    onOpenOriginalInvoice: (Long) -> Unit,
    onSettleRefund: (amount: Double, method: String, reference: String, notes: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalPosStrings.current
    var showSettleDialog by remember { mutableStateOf(false) }

    val statusObj = RefundSettlementStatus.fromCode(refund.status)
    val (statusBg, statusTint) = when (statusObj) {
        RefundSettlementStatus.PAID -> ReturnsTheme.EmeraldSoftBg to ReturnsTheme.Emerald
        RefundSettlementStatus.PENDING -> ReturnsTheme.AmberSoftBg to ReturnsTheme.Amber
        RefundSettlementStatus.PARTIALLY_PAID -> ReturnsTheme.BlueSoftBg to ReturnsTheme.Blue
        RefundSettlementStatus.FAILED, RefundSettlementStatus.REVERSED -> ReturnsTheme.RoseSoftBg to ReturnsTheme.Rose
    }

    val createdDate = remember(refund.createdAt) {
        SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.US).format(Date(refund.createdAt))
    }
    val settledDate = remember(refund.settledAt) {
        refund.settledAt?.let { SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.US).format(Date(it)) }
    }

    val canSettle = refund.remainingPayable > 0.005 &&
        statusObj != RefundSettlementStatus.REVERSED &&
        statusObj != RefundSettlementStatus.FAILED

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ReturnsTheme.ScreenBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .testTag("refund_detail_screen")
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ReturnsTheme.CardBg)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_refund_detail_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = strings.back,
                        tint = ReturnsTheme.TextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.refundDetail,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        ),
                        color = ReturnsTheme.TextPrimary
                    )
                    Text(
                        text = refund.refundNumber,
                        style = MaterialTheme.typography.bodySmall,
                        color = ReturnsTheme.TextMuted
                    )
                }
                Surface(shape = RoundedCornerShape(10.dp), color = statusBg) {
                    Text(
                        text = statusObj.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = statusTint,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Refund Information Card
                item {
                    DetailCard(title = "Refund Information") {
                        DetailInfoRow("Refund ID", refund.refundNumber)
                        DetailInfoRow("Created", createdDate)
                        if (settledDate != null) {
                            DetailInfoRow("Paid / Settled", settledDate)
                        }
                        DetailInfoRow("Refund Method", refund.method)
                        DetailInfoRow("Reason", refund.reason.ifBlank { "Customer Refund" })
                        DetailInfoRow("Recorded By", refund.operatorName.ifBlank { "Owner" })
                        if (refund.paymentReference.isNotBlank()) {
                            DetailInfoRow("Reference #", refund.paymentReference)
                        }
                        if (refund.isPaymentReversal) {
                            DetailInfoRow("Type", "Payment Reversal")
                        }
                        if (refund.notes.isNotBlank()) {
                            DetailInfoRow("Notes", refund.notes)
                        }
                    }
                }

                // Linked Return Card (ONLY when linked to an actual return)
                if (refund.returnId != null && refund.returnNumber.isNotBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ReturnsTheme.CardBg,
                            border = BorderStroke(1.dp, ReturnsTheme.CardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onOpenLinkedReturn(refund.returnId) }
                                .testTag("card_open_linked_return")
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
                                        .background(ReturnsTheme.IndigoSoftBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AssignmentReturn,
                                        contentDescription = null,
                                        tint = ReturnsTheme.PrimaryIndigo
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Linked Return",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = ReturnsTheme.TextPrimary
                                    )
                                    Text(
                                        text = refund.returnNumber,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ReturnsTheme.TextMuted
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Open Linked Return",
                                    tint = ReturnsTheme.PrimaryIndigo
                                )
                            }
                        }
                    }
                }

                // Original Bill Card
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ReturnsTheme.CardBg,
                        border = BorderStroke(1.dp, ReturnsTheme.CardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenOriginalInvoice(refund.saleId) }
                            .testTag("card_refund_open_invoice")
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
                                    .background(ReturnsTheme.BlueSoftBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ReceiptLong,
                                    contentDescription = null,
                                    tint = ReturnsTheme.Blue
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Original Bill",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ReturnsTheme.TextPrimary
                                )
                                Text(
                                    text = "#${refund.originalReceiptNumber}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ReturnsTheme.TextMuted
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Open Original Bill",
                                tint = ReturnsTheme.PrimaryIndigo
                            )
                        }
                    }
                }

                // Refunded Items preview (when linked to a return)
                if (linkedReturn != null && linkedReturn.items.isNotEmpty()) {
                    item {
                        DetailCard(title = "Returned Items (from ${linkedReturn.salesReturn.returnNumber})") {
                            linkedReturn.items.forEachIndexed { idx, line ->
                                if (idx > 0) HorizontalDivider(color = ReturnsTheme.CardBorder.copy(alpha = 0.6f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = line.productName,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = ReturnsTheme.TextPrimary
                                        )
                                        Text(
                                            text = "${ReturnsRefundsEngine.formatQty(line.returnedQuantity)} ${line.unit} × ${ReturnsRefundsEngine.formatMoney(line.unitPriceSnapshot, currencySymbol)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ReturnsTheme.TextMuted
                                        )
                                    }
                                    Text(
                                        text = ReturnsRefundsEngine.formatMoney(line.lineReturnValue, currencySymbol),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = ReturnsTheme.TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                // Financial Summary Card
                item {
                    DetailCard(title = "Financial Summary") {
                        DetailInfoRow("Approved Refund Amount", ReturnsRefundsEngine.formatMoney(refund.approvedAmount, currencySymbol))
                        DetailInfoRow("Amount Paid", ReturnsRefundsEngine.formatMoney(refund.paidAmount, currencySymbol))
                        HorizontalDivider(color = ReturnsTheme.CardBorder, modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Remaining Payable",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = ReturnsTheme.TextPrimary
                            )
                            Text(
                                text = ReturnsRefundsEngine.formatMoney(refund.remainingPayable, currencySymbol),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (refund.remainingPayable > 0.005) ReturnsTheme.Amber else ReturnsTheme.Emerald
                            )
                        }
                    }
                }

                // Audit Note Banner
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ReturnsTheme.IndigoSoftBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = ReturnsTheme.PrimaryIndigo,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Returns and financial refunds are tracked in separate ledgers. External UPI/Bank payouts are recorded manually and are not bank-verified.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ReturnsTheme.TextPrimary
                            )
                        }
                    }
                }

                // Record Refund Payment CTA for Pending / Partially Paid
                if (canSettle) {
                    item {
                        Button(
                            onClick = { showSettleDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = ReturnsTheme.PrimaryIndigo),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("btn_record_refund_payment")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Payments,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.recordRefundPayment,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    if (showSettleDialog) {
        SettlePendingRefundDialog(
            refund = refund,
            currencySymbol = currencySymbol,
            onDismiss = { showSettleDialog = false },
            onConfirm = { amount, method, reference, notes ->
                showSettleDialog = false
                onSettleRefund(amount, method, reference, notes)
            }
        )
    }
}

@Composable
private fun SettlePendingRefundDialog(
    refund: RefundRecordEntity,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, method: String, reference: String, notes: String) -> Unit
) {
    var amountText by remember { mutableStateOf(String.format(Locale.US, "%.2f", refund.remainingPayable)) }
    var selectedMethod by remember { mutableStateOf(refund.method.ifBlank { "CASH" }) }
    var referenceText by remember { mutableStateOf("") }
    var notesText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Refund Payment", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Remaining payable for ${refund.refundNumber}: ${ReturnsRefundsEngine.formatMoney(refund.remainingPayable, currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ReturnsTheme.TextMuted
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorMsg = null
                    },
                    label = { Text("Amount ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_settle_refund_amount")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("CASH", "UPI", "BANK").forEach { method ->
                        FilterChip(
                            selected = selectedMethod == method,
                            onClick = { selectedMethod = method },
                            label = { Text(method) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ReturnsTheme.IndigoSoftBg,
                                selectedLabelColor = ReturnsTheme.PrimaryIndigo
                            )
                        )
                    }
                }

                if (selectedMethod != "CASH") {
                    OutlinedTextField(
                        value = referenceText,
                        onValueChange = { referenceText = it },
                        label = { Text("UTR / Reference # (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Manual confirmation only — no automated bank transfer is triggered.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ReturnsTheme.Amber
                    )
                }

                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text("Notes (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg != null) {
                    Text(text = errorMsg!!, style = MaterialTheme.typography.bodySmall, color = ReturnsTheme.Rose)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = amountText.trim().toDoubleOrNull()
                    if (parsed == null || parsed <= 0.0) {
                        errorMsg = "Enter a valid positive amount"
                    } else if (parsed > refund.remainingPayable + 0.005) {
                        errorMsg = "Amount cannot exceed ${ReturnsRefundsEngine.formatMoney(refund.remainingPayable, currencySymbol)}"
                    } else {
                        onConfirm(parsed, selectedMethod, referenceText.trim(), notesText.trim())
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ReturnsTheme.PrimaryIndigo),
                modifier = Modifier.testTag("btn_confirm_settle_refund")
            ) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Confirm Payout")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
internal fun DetailCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ReturnsTheme.CardBg,
        border = BorderStroke(1.dp, ReturnsTheme.CardBorder),
        shadowElevation = 0.5.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                ),
                color = ReturnsTheme.TextPrimary
            )
            HorizontalDivider(color = ReturnsTheme.CardBorder.copy(alpha = 0.7f))
            content()
        }
    }
}

@Composable
internal fun DetailInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = ReturnsTheme.TextMuted,
            modifier = Modifier.weight(0.45f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = ReturnsTheme.TextPrimary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun shareReturnReceiptText(
    context: Context,
    returnWithItems: SalesReturnWithItems,
    linkedRefunds: List<RefundRecordEntity>,
    currencySymbol: String
) {
    val h = returnWithItems.salesReturn
    val text = buildString {
        appendLine("=== RETURN RECEIPT ${h.returnNumber} ===")
        appendLine("Original Bill: #${h.originalReceiptNumber}")
        appendLine("Date: ${SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.US).format(Date(h.timestamp))}")
        appendLine("Reason: ${ReturnReasonOption.fromCode(h.primaryReason).label}")
        appendLine("Recorded By: ${h.operatorName}")
        appendLine("--------------------------------")
        returnWithItems.items.forEach { item ->
            val disp = StockDisposition.fromCode(item.stockDisposition).label
            appendLine("${item.productName} x ${ReturnsRefundsEngine.formatQty(item.returnedQuantity)} ${item.unit} = ${ReturnsRefundsEngine.formatMoney(item.lineReturnValue, currencySymbol)} [$disp]")
        }
        appendLine("--------------------------------")
        appendLine("Total Return Value: ${ReturnsRefundsEngine.formatMoney(h.totalReturnValue, currencySymbol)}")
        if (h.creditBalanceReduced > 0.005) {
            appendLine("Credit Reduced: ${ReturnsRefundsEngine.formatMoney(h.creditBalanceReduced, currencySymbol)}")
        }
        linkedRefunds.forEach { r ->
            appendLine("Refund ${r.refundNumber}: ${r.status} (${r.method}) Paid ${ReturnsRefundsEngine.formatMoney(r.paidAmount, currencySymbol)}")
        }
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Return Receipt ${h.returnNumber}")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share Return Receipt"))
}
