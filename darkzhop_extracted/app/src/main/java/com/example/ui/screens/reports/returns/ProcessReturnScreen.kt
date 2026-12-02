package com.example.ui.screens.reports.returns

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.AssignmentReturn
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.ProductEntity
import com.example.data.model.RefundRecordEntity
import com.example.data.model.RefundSettlementStatus
import com.example.data.model.ReturnItemCondition
import com.example.data.model.ReturnReasonOption
import com.example.data.model.ReturnResolutionType
import com.example.data.model.SaleWithItems
import com.example.data.model.SalesReturnWithItems
import com.example.data.model.StockDisposition
import com.example.data.repository.PosRepository
import com.example.data.repository.ReturnsRefundsEngine
import com.example.ui.screens.reports.sales.SalesReportCalculationEngine
import com.example.ui.theme.LocalPosStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Screen D — Process Return Screen.
 * Supports partial & multi-item returns, unit-aware qty validation, reason chips,
 * distinct item condition/stock disposition, financial resolution options,
 * single review/confirm modal, and session-scoped idempotency operationKey.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProcessReturnScreen(
    saleWithItems: SaleWithItems,
    priorReturns: List<SalesReturnWithItems>,
    customerPayments: List<CustomerPaymentEntity>,
    products: List<ProductEntity>,
    currencySymbol: String,
    onSubmitReturn: (
        lineRequests: List<ReturnsRefundsEngine.ReturnLineRequest>,
        resolutionType: ReturnResolutionType,
        refundMethod: String,
        paymentReference: String,
        notes: String,
        operationKey: String,
        onDone: (Result<PosRepository.ProcessReturnOutcome>) -> Unit
    ) -> Unit,
    onReturnSuccess: (PosRepository.ProcessReturnOutcome) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalPosStrings.current
    val sale = saleWithItems.sale
    val productMap = remember(products) { products.associateBy { it.id } }

    val remainingBySaleItem = remember(saleWithItems, priorReturns) {
        ReturnsRefundsEngine.remainingQuantitiesBySaleItem(saleWithItems, priorReturns)
    }
    val (_, unpaidCreditDue) = remember(saleWithItems, customerPayments) {
        SalesReportCalculationEngine.computeSalePaymentStatus(saleWithItems, customerPayments)
    }

    // Per-line quantity inputs (default 0 so cashier explicitly picks returned items)
    val qtyInputs = remember(sale.id) {
        mutableStateMapOf<Long, String>().apply {
            saleWithItems.items.forEach { item -> put(item.id, "0") }
        }
    }
    val qtyErrors = remember(sale.id) { mutableStateMapOf<Long, String?>() }

    var selectedReason by remember { mutableStateOf(ReturnReasonOption.MANUFACTURING_DEFECT) }
    var selectedCondition by remember { mutableStateOf(ReturnItemCondition.DEFECTIVE) }
    var selectedDisposition by remember { mutableStateOf(StockDisposition.NOT_RESTOCKED) }
    var selectedResolution by remember {
        mutableStateOf(
            if (unpaidCreditDue > 0.005) ReturnResolutionType.CREDIT_ADJUSTMENT
            else ReturnResolutionType.REFUND_CASH_NOW
        )
    }
    var manualRefundMethod by remember { mutableStateOf("UPI") }
    var paymentReference by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var showHelpTip by remember { mutableStateOf(false) }
    var showConfirmModal by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }

    // Stable operation key for this form session to prevent double-submission duplicates
    val operationKey = remember(sale.id) { "ret_${sale.id}_${UUID.randomUUID()}" }

    val lineRequests = saleWithItems.items.mapNotNull { item ->
        val raw = qtyInputs[item.id] ?: "0"
        val unit = productMap[item.productId]?.unit ?: "pcs"
        val remaining = remainingBySaleItem[item.id] ?: 0.0
        when (val check = ReturnsRefundsEngine.validateReturnQuantity(raw, unit, remaining)) {
            is ReturnsRefundsEngine.QuantityCheckResult.Valid -> {
                if (check.quantity > 1e-6) {
                    ReturnsRefundsEngine.ReturnLineRequest(
                        saleItem = item,
                        returnQuantity = check.quantity,
                        unit = unit,
                        reason = selectedReason,
                        condition = selectedCondition,
                        stockDisposition = selectedDisposition
                    )
                } else null
            }
            is ReturnsRefundsEngine.QuantityCheckResult.Invalid -> null
        }
    }

    val computedSummary = remember(saleWithItems, priorReturns, lineRequests) {
        ReturnsRefundsEngine.calculateReturn(saleWithItems, priorReturns, lineRequests)
    }

    val hasAnyQtyError = qtyErrors.values.any { !it.isNullOrBlank() }
    val requiresOtherNote = selectedReason == ReturnReasonOption.OTHER && notes.isBlank()
    val hasRecipeSelected = lineRequests.any { req ->
        val prod = productMap[req.saleItem.productId]
        (prod?.useRawMaterials == true) || req.saleItem.recipeSnapshot.isNotBlank()
    }
    val canReview = lineRequests.isNotEmpty() && !hasAnyQtyError && !requiresOtherNote && !isSubmitting

    val billDateFormatted = remember(sale.timestamp) {
        SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.US).format(Date(sale.timestamp))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ReturnsTheme.ScreenBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .testTag("process_return_screen")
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
                        .testTag("btn_process_return_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = strings.back,
                        tint = ReturnsTheme.TextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Return Products",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        ),
                        color = ReturnsTheme.TextPrimary
                    )
                    Text(
                        text = "Bill #${sale.receiptNumber}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ReturnsTheme.TextMuted
                    )
                }
                IconButton(
                    onClick = { showHelpTip = !showHelpTip },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_return_help_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.HelpOutline,
                        contentDescription = "Help",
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
                // Collapsible Compact Help Tip
                item {
                    AnimatedVisibility(visible = showHelpTip) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ReturnsTheme.IndigoSoftBg,
                            border = BorderStroke(1.dp, ReturnsTheme.PrimaryIndigo.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = ReturnsTheme.PrimaryIndigo,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Select quantities to return, choose reason and stock condition (defective items will not be restocked), then pick the refund settlement method.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ReturnsTheme.TextPrimary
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
                        modifier = Modifier.fillMaxWidth()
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
                                    text = "Original Bill #${sale.receiptNumber}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ReturnsTheme.TextPrimary
                                )
                                Text(
                                    text = "$billDateFormatted • ${sale.paymentMethod}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ReturnsTheme.TextMuted
                                )
                            }
                            Text(
                                text = ReturnsRefundsEngine.formatMoney(sale.totalAmount, currencySymbol),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = ReturnsTheme.PrimaryIndigo
                            )
                        }
                    }
                }

                // Products Selection Section
                item {
                    DetailCard(title = "Select Products to Return (${saleWithItems.items.size})") {
                        saleWithItems.items.forEachIndexed { idx, item ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    color = ReturnsTheme.CardBorder.copy(alpha = 0.7f),
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                            val unit = productMap[item.productId]?.unit ?: "pcs"
                            val remaining = remainingBySaleItem[item.id] ?: 0.0
                            val prevReturned = (item.quantity.toDouble() - remaining).coerceAtLeast(0.0)
                            val rawVal = qtyInputs[item.id] ?: "0"
                            val currentNumeric = rawVal.toDoubleOrNull() ?: 0.0
                            val lineError = qtyErrors[item.id]

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.productName,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = ReturnsTheme.TextPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Purchased: ${item.quantity} $unit • Price: ${ReturnsRefundsEngine.formatMoney(item.unitPrice, currencySymbol)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ReturnsTheme.TextMuted
                                        )
                                        Text(
                                            text = "Previously Returned: ${ReturnsRefundsEngine.formatQty(prevReturned)} • Available to Return: ${ReturnsRefundsEngine.formatQty(remaining)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (remaining > 1e-6) ReturnsTheme.PrimaryIndigo else ReturnsTheme.TextMuted
                                        )
                                        if (currentNumeric > 1e-6 && lineError.isNullOrBlank()) {
                                            val linePreviewVal = computedSummary.lines
                                                .firstOrNull { it.saleItem.id == item.id }
                                                ?.lineReturnValue
                                                ?: (currentNumeric * item.unitPrice)
                                            Text(
                                                text = "Return Value: ${ReturnsRefundsEngine.formatMoney(linePreviewVal, currencySymbol)}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = ReturnsTheme.Emerald
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    // Stepper + Direct Qty Input
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = ReturnsTheme.ScreenBg,
                                            border = BorderStroke(1.dp, ReturnsTheme.CardBorder),
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable(enabled = currentNumeric > 0.0 && remaining > 0.0) {
                                                    val nextVal = (currentNumeric - 1.0).coerceAtLeast(0.0)
                                                    val formatted = ReturnsRefundsEngine.formatQty(nextVal)
                                                    qtyInputs[item.id] = formatted
                                                    qtyErrors[item.id] = null
                                                }
                                                .testTag("btn_qty_dec_${item.id}")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Filled.Remove,
                                                    contentDescription = "Decrease quantity",
                                                    tint = ReturnsTheme.TextPrimary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }

                                        OutlinedTextField(
                                            value = rawVal,
                                            onValueChange = { updated ->
                                                qtyInputs[item.id] = updated
                                                when (val res = ReturnsRefundsEngine.validateReturnQuantity(updated, unit, remaining)) {
                                                    is ReturnsRefundsEngine.QuantityCheckResult.Valid -> qtyErrors[item.id] = null
                                                    is ReturnsRefundsEngine.QuantityCheckResult.Invalid -> qtyErrors[item.id] = res.errorMessage
                                                }
                                            },
                                            enabled = remaining > 1e-6,
                                            singleLine = true,
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center
                                            ),
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = if (ReturnsRefundsEngine.isFractionalUnit(unit)) KeyboardType.Decimal else KeyboardType.Number
                                            ),
                                            modifier = Modifier
                                                .width(64.dp)
                                                .testTag("input_qty_${item.id}")
                                        )

                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = ReturnsTheme.IndigoSoftBg,
                                            border = BorderStroke(1.dp, ReturnsTheme.PrimaryIndigo.copy(alpha = 0.4f)),
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable(enabled = currentNumeric + 1.0 <= remaining + 1e-6) {
                                                    val nextVal = (currentNumeric + 1.0).coerceAtMost(remaining)
                                                    val formatted = ReturnsRefundsEngine.formatQty(nextVal)
                                                    qtyInputs[item.id] = formatted
                                                    qtyErrors[item.id] = null
                                                }
                                                .testTag("btn_qty_inc_${item.id}")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Filled.Add,
                                                    contentDescription = "Increase quantity",
                                                    tint = ReturnsTheme.PrimaryIndigo,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (!lineError.isNullOrBlank()) {
                                    Text(
                                        text = lineError,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ReturnsTheme.Rose
                                    )
                                }
                            }
                        }
                    }
                }

                // Return Reason Chips
                item {
                    DetailCard(title = "Return Reason") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ReturnReasonOption.entries.forEach { reason ->
                                val selected = selectedReason == reason
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        selectedReason = reason
                                        selectedCondition = reason.defaultCondition
                                        selectedDisposition = StockDisposition.defaultForCondition(reason.defaultCondition)
                                    },
                                    label = { Text(reason.label, fontSize = 12.5.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ReturnsTheme.PrimaryIndigo,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("chip_reason_${reason.code.lowercase()}")
                                )
                            }
                        }
                    }
                }

                // Separate Item Condition & Stock Handling
                item {
                    DetailCard(title = "Item Condition & Stock Handling") {
                        ConditionRadioRow(
                            title = strings.markAsDamaged,
                            subtitle = "Write-off defective/expired unit. Does NOT add to saleable stock.",
                            selected = selectedCondition == ReturnItemCondition.DEFECTIVE,
                            onClick = {
                                selectedCondition = ReturnItemCondition.DEFECTIVE
                                selectedDisposition = StockDisposition.NOT_RESTOCKED
                            },
                            testTag = "radio_condition_defective"
                        )
                        ConditionRadioRow(
                            title = strings.restockToInventory,
                            subtitle = "Good resaleable condition. Restores stock using original sale cost.",
                            selected = selectedCondition == ReturnItemCondition.RESALEABLE,
                            onClick = {
                                selectedCondition = ReturnItemCondition.RESALEABLE
                                selectedDisposition = StockDisposition.RESTOCKED
                            },
                            testTag = "radio_condition_resaleable"
                        )
                        ConditionRadioRow(
                            title = strings.pendingInspection,
                            subtitle = "Quarantine returned goods. Review later before restocking.",
                            selected = selectedCondition == ReturnItemCondition.INSPECTION_PENDING,
                            onClick = {
                                selectedCondition = ReturnItemCondition.INSPECTION_PENDING
                                selectedDisposition = StockDisposition.QUARANTINE
                            },
                            testTag = "radio_condition_inspection"
                        )

                        if (hasRecipeSelected && selectedDisposition == StockDisposition.RESTOCKED) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ReturnsTheme.AmberSoftBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Note: Prepared/recipe items cannot restore raw ingredients back to inventory and will be recorded as non-restocked.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ReturnsTheme.Amber,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }

                // Return Resolution / Financial Settlement
                item {
                    DetailCard(title = "Refund / Settlement Method") {
                        if (unpaidCreditDue > 0.005) {
                            ConditionRadioRow(
                                title = "Reduce Unpaid Credit Balance",
                                subtitle = "Reduces due (${ReturnsRefundsEngine.formatMoney(unpaidCreditDue, currencySymbol)}) first without false cash payout.",
                                selected = selectedResolution == ReturnResolutionType.CREDIT_ADJUSTMENT,
                                onClick = { selectedResolution = ReturnResolutionType.CREDIT_ADJUSTMENT },
                                testTag = "radio_resolution_credit"
                            )
                        }
                        ConditionRadioRow(
                            title = "Cash Refund (Paid Now)",
                            subtitle = "Pays cash immediately and deducts from active cash drawer session.",
                            selected = selectedResolution == ReturnResolutionType.REFUND_CASH_NOW,
                            onClick = { selectedResolution = ReturnResolutionType.REFUND_CASH_NOW },
                            testTag = "radio_resolution_cash"
                        )
                        ConditionRadioRow(
                            title = "Refund Pending (Pay Later)",
                            subtitle = "Creates a Pending refund record without touching cash drawer yet.",
                            selected = selectedResolution == ReturnResolutionType.REFUND_PENDING,
                            onClick = { selectedResolution = ReturnResolutionType.REFUND_PENDING },
                            testTag = "radio_resolution_pending"
                        )
                        ConditionRadioRow(
                            title = "Manual UPI / Bank Transfer",
                            subtitle = "Manually recorded external transfer (not bank-verified). Does not affect cash drawer.",
                            selected = selectedResolution == ReturnResolutionType.REFUND_UPI_MANUAL,
                            onClick = { selectedResolution = ReturnResolutionType.REFUND_UPI_MANUAL },
                            testTag = "radio_resolution_upi"
                        )

                        if (selectedResolution == ReturnResolutionType.REFUND_UPI_MANUAL) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("UPI", "BANK", "CARD").forEach { m ->
                                    FilterChip(
                                        selected = manualRefundMethod == m,
                                        onClick = { manualRefundMethod = m },
                                        label = { Text(m) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = paymentReference,
                                onValueChange = { paymentReference = it },
                                label = { Text("UTR / Transfer Ref # (leave blank if still Pending)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Optional Notes (Required when reason == OTHER)
                item {
                    DetailCard(
                        title = if (selectedReason == ReturnReasonOption.OTHER) "Return Notes (Required)" else "Return Notes (Optional)"
                    ) {
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            placeholder = { Text("e.g., Cracked during transit, seal broken...") },
                            isError = requiresOtherNote,
                            supportingText = if (requiresOtherNote) {
                                { Text("Please specify the reason when 'Other' is selected.") }
                            } else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_return_notes")
                        )
                    }
                }

                // Live Valuation Breakdown
                if (computedSummary.lines.isNotEmpty()) {
                    item {
                        DetailCard(title = "Return Valuation Preview") {
                            DetailInfoRow("Returned Subtotal", ReturnsRefundsEngine.formatMoney(computedSummary.subtotalReturned, currencySymbol))
                            if (computedSummary.itemDiscountAdjustment > 0.005) {
                                DetailInfoRow("Item Discount Adjustment", "- ${ReturnsRefundsEngine.formatMoney(computedSummary.itemDiscountAdjustment, currencySymbol)}")
                            }
                            if (computedSummary.billDiscountAdjustment > 0.005) {
                                DetailInfoRow("Proportional Bill Discount", "- ${ReturnsRefundsEngine.formatMoney(computedSummary.billDiscountAdjustment, currencySymbol)}")
                            }
                            if (computedSummary.taxAdjustment > 0.005) {
                                DetailInfoRow("Tax / GST Adjustment", ReturnsRefundsEngine.formatMoney(computedSummary.taxAdjustment, currencySymbol))
                            }
                            HorizontalDivider(color = ReturnsTheme.CardBorder, modifier = Modifier.padding(vertical = 4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Total Return Value",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ReturnsTheme.TextPrimary
                                )
                                Text(
                                    text = ReturnsRefundsEngine.formatMoney(computedSummary.totalReturnValue, currencySymbol),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = ReturnsTheme.PrimaryIndigo
                                )
                            }
                        }
                    }
                }

                if (!submitError.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ReturnsTheme.RoseSoftBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = submitError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = ReturnsTheme.Rose,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(72.dp)) }
            }

            // Sticky Bottom CTA Bar
            Surface(
                color = ReturnsTheme.CardBg,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(0.45f)) {
                        Text(
                            text = "Return Value",
                            style = MaterialTheme.typography.labelSmall,
                            color = ReturnsTheme.TextMuted
                        )
                        Text(
                            text = ReturnsRefundsEngine.formatMoney(computedSummary.totalReturnValue, currencySymbol),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ReturnsTheme.TextPrimary
                        )
                    }
                    Button(
                        onClick = { showConfirmModal = true },
                        enabled = canReview,
                        colors = ButtonDefaults.buttonColors(containerColor = ReturnsTheme.PrimaryIndigo),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(0.55f)
                            .height(50.dp)
                            .testTag("btn_review_process_return")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AssignmentReturn,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.processReturn,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }

    // Single Review & Confirm Modal
    if (showConfirmModal) {
        AlertDialog(
            onDismissRequest = { if (!isSubmitting) showConfirmModal = false },
            title = { Text("Confirm Product Return", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Bill #${sale.receiptNumber} • ${ReturnsRefundsEngine.formatQty(computedSummary.totalReturnedUnits)} unit(s)",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = ReturnsTheme.TextPrimary
                    )
                    DetailInfoRow("Reason", selectedReason.label)
                    DetailInfoRow("Stock Action", selectedDisposition.label)
                    DetailInfoRow("Resolution", selectedResolution.label)
                    DetailInfoRow(
                        "Total Return Value",
                        ReturnsRefundsEngine.formatMoney(computedSummary.totalReturnValue, currencySymbol)
                    )
                    val cashNote = when (selectedResolution) {
                        ReturnResolutionType.REFUND_CASH_NOW ->
                            "Cash drawer session will be reduced by ${ReturnsRefundsEngine.formatMoney(computedSummary.totalReturnValue, currencySymbol)}."
                        ReturnResolutionType.REFUND_PENDING ->
                            "A Pending refund record will be created. Cash drawer will not be changed until settled."
                        ReturnResolutionType.CREDIT_ADJUSTMENT ->
                            "Customer's unpaid credit due will be reduced first before any cash payout."
                        else ->
                            "External transfer recorded manually. Cash drawer will not be affected."
                    }
                    Surface(shape = RoundedCornerShape(8.dp), color = ReturnsTheme.IndigoSoftBg) {
                        Text(
                            text = cashNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = ReturnsTheme.TextPrimary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSubmitting,
                    onClick = {
                        isSubmitting = true
                        submitError = null
                        val methodForCall = when (selectedResolution) {
                            ReturnResolutionType.REFUND_UPI_MANUAL -> manualRefundMethod
                            else -> "CASH"
                        }
                        onSubmitReturn(
                            lineRequests,
                            selectedResolution,
                            methodForCall,
                            paymentReference.trim(),
                            notes.trim(),
                            operationKey
                        ) { result ->
                            isSubmitting = false
                            showConfirmModal = false
                            result.onSuccess { outcome ->
                                onReturnSuccess(outcome)
                            }.onFailure { err ->
                                submitError = err.message ?: "Unable to process return."
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ReturnsTheme.PrimaryIndigo),
                    modifier = Modifier.testTag("btn_confirm_return_submit")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text("Confirm Return")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSubmitting,
                    onClick = { showConfirmModal = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ConditionRadioRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) ReturnsTheme.IndigoSoftBg.copy(alpha = 0.6f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = ReturnsTheme.PrimaryIndigo)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = ReturnsTheme.TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = ReturnsTheme.TextMuted
            )
        }
    }
}

/**
 * Screen E — Compact Return Success Confirmation.
 */
@Composable
fun ReturnSuccessScreen(
    outcome: PosRepository.ProcessReturnOutcome,
    currencySymbol: String,
    onViewReturnDetails: (Long) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalPosStrings.current
    val header = outcome.salesReturn.salesReturn
    val items = outcome.salesReturn.items
    val refund = outcome.refundRecord

    val stockSummaryLabel = remember(items) {
        val dispositions = items.map { StockDisposition.fromCode(it.stockDisposition) }.distinct()
        if (dispositions.size == 1) dispositions.first().label else "Mixed Stock Dispositions"
    }

    val financialOutcomeText = remember(header, refund, currencySymbol) {
        when {
            refund != null && refund.status == RefundSettlementStatus.PAID.code ->
                "${refund.method} Refund Paid: ${ReturnsRefundsEngine.formatMoney(refund.paidAmount, currencySymbol)}"
            refund != null && refund.remainingPayable > 0.005 ->
                "Refund Pending (${refund.method}): ${ReturnsRefundsEngine.formatMoney(refund.remainingPayable, currencySymbol)}"
            header.creditBalanceReduced > 0.005 ->
                "Credit Balance Reduced: ${ReturnsRefundsEngine.formatMoney(header.creditBalanceReduced, currencySymbol)}"
            else ->
                "Return recorded against Bill #${header.originalReceiptNumber}"
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ReturnsTheme.ScreenBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(20.dp)
                .testTag("return_success_screen"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(ReturnsTheme.Emerald),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Success",
                    tint = Color.White,
                    modifier = Modifier.size(40.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Return Recorded Successfully",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = ReturnsTheme.TextPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Return Reference", style = MaterialTheme.typography.bodySmall, color = ReturnsTheme.TextMuted)
                Surface(shape = RoundedCornerShape(8.dp), color = ReturnsTheme.IndigoSoftBg) {
                    Text(
                        text = header.returnNumber,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = ReturnsTheme.PrimaryIndigo,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            DetailCard(title = "Return Summary") {
                DetailInfoRow("Original Invoice", "#${header.originalReceiptNumber}")
                DetailInfoRow("Returned Subtotal", ReturnsRefundsEngine.formatMoney(header.subtotalReturned, currencySymbol))
                if (header.itemDiscountAdjustment + header.billDiscountAdjustment > 0.005) {
                    DetailInfoRow(
                        "Discount Adjustment",
                        "- ${ReturnsRefundsEngine.formatMoney(header.itemDiscountAdjustment + header.billDiscountAdjustment, currencySymbol)}"
                    )
                }
                if (header.taxAdjustment > 0.005) {
                    DetailInfoRow("Tax / GST Reversed", ReturnsRefundsEngine.formatMoney(header.taxAdjustment, currencySymbol))
                }
                val refundStatusLabel = when {
                    outcome.refundRecord != null ->
                        com.example.data.model.RefundSettlementStatus.fromCode(outcome.refundRecord.status).label
                    header.creditBalanceReduced > 0.005 -> "Credit Applied"
                    else -> "Recorded"
                }
                DetailInfoRow("Refund Status", refundStatusLabel)
                HorizontalDivider(color = ReturnsTheme.CardBorder, modifier = Modifier.padding(vertical = 4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Total Return Value", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    Text(
                        text = ReturnsRefundsEngine.formatMoney(header.totalReturnValue, currencySymbol),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ReturnsTheme.PrimaryIndigo
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ReturnsTheme.CardBg,
                border = BorderStroke(1.dp, ReturnsTheme.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Inventory2,
                            contentDescription = null,
                            tint = ReturnsTheme.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("Stock Action", style = MaterialTheme.typography.bodySmall, color = ReturnsTheme.TextMuted)
                    }
                    Text(
                        text = stockSummaryLabel,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = ReturnsTheme.TextPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ReturnsTheme.IndigoSoftBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = financialOutcomeText,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = ReturnsTheme.PrimaryIndigo,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            OutlinedButton(
                onClick = { onViewReturnDetails(header.id) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_success_view_return_detail")
            ) {
                Text("View Return Details", color = ReturnsTheme.PrimaryIndigo, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = onDone,
                colors = ButtonDefaults.buttonColors(containerColor = ReturnsTheme.PrimaryIndigo),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("btn_success_done")
            ) {
                Text("Done / Back to Original Invoice", fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Journey 5 — Standalone Refund Payment Dialog (without creating a fake product return).
 */
@Composable
fun StandaloneRefundDialog(
    saleWithItems: SaleWithItems,
    remainingRefundable: Double,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (
        amount: Double,
        method: String,
        reason: String,
        payImmediately: Boolean,
        paymentReference: String,
        isPaymentReversal: Boolean,
        notes: String,
        operationKey: String
    ) -> Unit
) {
    val sale = saleWithItems.sale
    var amountText by remember { mutableStateOf(String.format(Locale.US, "%.2f", remainingRefundable)) }
    var selectedMethod by remember { mutableStateOf("CASH") }
    var reasonText by remember { mutableStateOf("Price Adjustment / Goodwill Refund") }
    var payNow by remember { mutableStateOf(true) }
    var isReversal by remember { mutableStateOf(false) }
    var referenceText by remember { mutableStateOf("") }
    var notesText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val opKey = remember(sale.id) { "sref_${sale.id}_${UUID.randomUUID()}" }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Refund Payment (No Item Return)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Bill #${sale.receiptNumber} • Max refundable: ${ReturnsRefundsEngine.formatMoney(remainingRefundable, currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ReturnsTheme.TextMuted
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorMsg = null
                    },
                    label = { Text("Refund Amount ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_standalone_refund_amount")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("CASH", "UPI", "BANK").forEach { m ->
                        FilterChip(
                            selected = selectedMethod == m,
                            onClick = { selectedMethod = m },
                            label = { Text(m) }
                        )
                    }
                }

                OutlinedTextField(
                    value = reasonText,
                    onValueChange = { reasonText = it },
                    label = { Text("Reason") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedMethod != "CASH") {
                    OutlinedTextField(
                        value = referenceText,
                        onValueChange = { referenceText = it },
                        label = { Text("UTR / Reference # (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = payNow, onCheckedChange = { payNow = it })
                    Text("Paid immediately (uncheck to mark Pending)", style = MaterialTheme.typography.bodySmall)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isReversal, onCheckedChange = { isReversal = it })
                    Text("Mark as Payment Reversal", style = MaterialTheme.typography.bodySmall)
                }

                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text("Notes (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = ReturnsTheme.Rose)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = amountText.trim().toDoubleOrNull()
                    if (parsed == null || parsed <= 0.005) {
                        errorMsg = "Enter a valid positive amount"
                    } else if (parsed > remainingRefundable + 0.005) {
                        errorMsg = "Amount cannot exceed ${ReturnsRefundsEngine.formatMoney(remainingRefundable, currencySymbol)}"
                    } else {
                        onConfirm(
                            parsed,
                            selectedMethod,
                            reasonText.trim(),
                            payNow,
                            referenceText.trim(),
                            isReversal,
                            notesText.trim(),
                            opKey
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ReturnsTheme.PrimaryIndigo),
                modifier = Modifier.testTag("btn_confirm_standalone_refund")
            ) {
                Text("Record Refund")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
