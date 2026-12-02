package com.example.ui.screens.reports.expenses

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.export.ExpensesExporter
import com.example.data.model.ExpensePaymentEntity
import com.example.data.model.ExpensePaymentMethod
import com.example.data.model.ExpensePaymentStatus
import com.example.data.model.ExpenseRecordUiModel
import com.example.data.repository.ExpensesCalculationEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseDetailScreen(
    record: ExpenseRecordUiModel,
    storeName: String = "POS Store",
    currencySymbol: String = "₹",
    onBack: () -> Unit,
    onEditExpense: () -> Unit,
    onRecordPayment: (amount: Double, method: String, dateMillis: Long, notes: String) -> Unit,
    onReversePayment: (paymentId: Long, reason: String) -> Unit,
    onDeleteExpense: () -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    val context = LocalContext.current
    BackHandler(onBack = onBack)

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showRecordPaymentSheet by remember { mutableStateOf(false) }
    var prefilledSheetAmount by remember(record.remainingAmount) {
        mutableStateOf(String.format(Locale.US, "%.2f", record.remainingAmount))
    }
    var inlineQuickPayAmount by remember(record.remainingAmount) {
        mutableStateOf(String.format(Locale.US, "%.2f", record.remainingAmount))
    }
    var showFullSettleConfirmDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showAttachmentPreviewDialog by remember { mutableStateOf(false) }
    var paymentToReverse by remember { mutableStateOf<ExpensePaymentEntity?>(null) }

    val hasOutstandingBalance = record.remainingAmount > 0.005

    val shareExpenseVoucher = {
        val pdfFile = ExpensesExporter.generateSingleExpensePdfFile(
            context = context,
            record = record,
            storeName = storeName,
            currencySymbol = currencySymbol
        )
        ExpensesExporter.shareFile(
            context = context,
            file = pdfFile,
            mimeType = "application/pdf",
            chooserTitle = "Share Expense ${record.purchase.purchaseNumber}"
        ).onFailure {
            onShowSnackbar("Voucher saved to ${pdfFile.name}")
        }
    }

    Scaffold(
        containerColor = PvosExpenseColors.PageBackground,
        topBar = {
            Surface(
                color = PvosExpenseColors.CardBackground,
                shadowElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("expense_detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = PvosExpenseColors.TextPrimary
                        )
                    }

                    Text(
                        text = "Expense Detail",
                        color = PvosExpenseColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )

                    ExpenseStatusBadge(status = record.paymentStatus)

                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("expense_detail_overflow_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More Actions",
                                tint = PvosExpenseColors.TextPrimary
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Edit Expense") },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onEditExpense()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Share Voucher") },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    shareExpenseVoucher()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete Expense", color = PvosExpenseColors.DueRed) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = null,
                                        tint = PvosExpenseColors.DueRed
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    showDeleteConfirmDialog = true
                                }
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                color = PvosExpenseColors.CardBackground,
                shadowElevation = 8.dp
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    if (hasOutstandingBalance) {
                        // A7 Action Bar: Edit | Add Payment | Full Settle | Delete
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 640.dp)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DetailBottomActionTile(
                                label = "Edit",
                                icon = Icons.Default.Edit,
                                containerColor = PvosExpenseColors.PageBackground,
                                contentColor = PvosExpenseColors.IndigoPrimary,
                                borderColor = PvosExpenseColors.CardBorder,
                                onClick = onEditExpense,
                                modifier = Modifier
                                    .weight(0.9f)
                                    .testTag("detail_action_edit")
                            )

                            DetailBottomActionTile(
                                label = "Add Payment",
                                icon = Icons.Default.Add,
                                containerColor = PvosExpenseColors.PageBackground,
                                contentColor = PvosExpenseColors.IndigoPrimary,
                                borderColor = PvosExpenseColors.IndigoBorder,
                                onClick = {
                                    prefilledSheetAmount = String.format(Locale.US, "%.2f", record.remainingAmount)
                                    showRecordPaymentSheet = true
                                },
                                modifier = Modifier
                                    .weight(1.15f)
                                    .testTag("detail_action_add_payment")
                            )

                            DetailBottomActionTile(
                                label = "Full Settle",
                                icon = Icons.Default.Check,
                                containerColor = PvosExpenseColors.IndigoPrimary,
                                contentColor = Color.White,
                                borderColor = PvosExpenseColors.IndigoPrimary,
                                onClick = { showFullSettleConfirmDialog = true },
                                modifier = Modifier
                                    .weight(1.15f)
                                    .testTag("detail_action_full_settle")
                            )

                            DetailBottomActionTile(
                                label = "Delete",
                                icon = Icons.Default.DeleteOutline,
                                containerColor = PvosExpenseColors.DueRedBg,
                                contentColor = PvosExpenseColors.DueRed,
                                borderColor = PvosExpenseColors.DueRedBorder,
                                onClick = { showDeleteConfirmDialog = true },
                                modifier = Modifier
                                    .weight(0.9f)
                                    .testTag("detail_action_delete")
                            )
                        }
                    } else {
                        // B5 Fully Paid Action Bar: Edit | Share | Delete
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 640.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onEditExpense,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, PvosExpenseColors.IndigoBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .testTag("detail_action_edit")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = PvosExpenseColors.IndigoPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Edit",
                                    color = PvosExpenseColors.IndigoPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            OutlinedButton(
                                onClick = { shareExpenseVoucher() },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, PvosExpenseColors.IndigoBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .testTag("detail_action_share")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    tint = PvosExpenseColors.IndigoPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Share",
                                    color = PvosExpenseColors.IndigoPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Surface(
                                color = PvosExpenseColors.DueRedBg,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, PvosExpenseColors.DueRedBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .clickable { showDeleteConfirmDialog = true }
                                    .testTag("detail_action_delete")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = null,
                                        tint = PvosExpenseColors.DueRed,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Delete",
                                        color = PvosExpenseColors.DueRed,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Expense Identity Card (A7, B5, B6)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_detail_identity_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PvosExpenseColors.CardBackground),
                    border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExpenseCategoryIconBox(
                            category = record.primaryCategory,
                            size = 48.dp,
                            iconSize = 24.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = record.primaryCategory.displayName,
                                color = PvosExpenseColors.TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = record.vendorName,
                                color = PvosExpenseColors.TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Text(
                            text = formatIndianCurrency(record.totalAmount, currencySymbol),
                            color = PvosExpenseColors.TextPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                // 2. Payment Summary Card (Total | Paid | Remaining + Progress Bar)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_detail_payment_summary_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PvosExpenseColors.CardBackground),
                    border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Payment Summary",
                            color = PvosExpenseColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Total",
                                    color = PvosExpenseColors.TextMuted,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = formatIndianCurrency(record.totalAmount, currencySymbol),
                                    color = PvosExpenseColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Column {
                                Text(
                                    text = "Paid",
                                    color = PvosExpenseColors.TextMuted,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = formatIndianCurrency(record.paidAmount, currencySymbol),
                                    color = PvosExpenseColors.PaidGreen,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Remaining",
                                    color = PvosExpenseColors.TextMuted,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = formatIndianCurrency(record.remainingAmount, currencySymbol),
                                    color = if (hasOutstandingBalance) PvosExpenseColors.DueRed else PvosExpenseColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Progress Bar
                        val barColor = if (record.paymentStatus == ExpensePaymentStatus.PAID) {
                            PvosExpenseColors.PaidGreen
                        } else {
                            PvosExpenseColors.PaidGreen
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFFE2E8F0))
                            ) {
                                if (record.paymentProgress > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(record.paymentProgress.coerceIn(0.04f, 1f))
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(barColor)
                                    )
                                }
                            }
                            Text(
                                text = "${record.paymentProgressPercent}%",
                                color = PvosExpenseColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (record.paymentStatus == ExpensePaymentStatus.PARTIALLY_PAID) {
                            Text(
                                text = "${record.paymentProgressPercent}% completed",
                                color = PvosExpenseColors.TextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )
                        }
                    }
                }

                // 3. Quick Inline "Record Payment" Section (Screen B6) when Outstanding > 0
                if (hasOutstandingBalance) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("inline_record_payment_card"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PvosExpenseColors.CardBackground),
                        border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Record Payment",
                                color = PvosExpenseColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = inlineQuickPayAmount,
                                    onValueChange = { input ->
                                        if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                                            inlineQuickPayAmount = input
                                        }
                                    },
                                    prefix = {
                                        Text(
                                            text = "$currencySymbol ",
                                            fontWeight = FontWeight.Bold,
                                            color = PvosExpenseColors.TextSecondary
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = PvosExpenseColors.IndigoPrimary,
                                        unfocusedBorderColor = PvosExpenseColors.CardBorder,
                                        focusedContainerColor = PvosExpenseColors.PageBackground,
                                        unfocusedContainerColor = PvosExpenseColors.PageBackground
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("inline_record_payment_amount_input")
                                )

                                Button(
                                    onClick = {
                                        prefilledSheetAmount = inlineQuickPayAmount.ifBlank {
                                            String.format(Locale.US, "%.2f", record.remainingAmount)
                                        }
                                        showRecordPaymentSheet = true
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = PvosExpenseColors.IndigoPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(52.dp)
                                        .testTag("inline_record_payment_button")
                                ) {
                                    Text(
                                        text = "Record Payment",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Expense Information Card (A7, B5, B6)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_detail_information_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PvosExpenseColors.CardBackground),
                    border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = PvosExpenseColors.IndigoAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Expense Information",
                                color = PvosExpenseColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        InfoRow(
                            icon = Icons.Default.DateRange,
                            label = "Date",
                            value = record.formattedDate
                        )
                        InfoRow(
                            icon = Icons.Default.Layers,
                            label = "Category",
                            value = record.primaryCategory.displayName
                        )
                        InfoRow(
                            icon = Icons.Default.List,
                            label = "Subcategory",
                            value = record.subcategoryLabel
                        )
                        InfoRow(
                            icon = Icons.Default.Storefront,
                            label = "Vendor",
                            value = record.vendorName
                        )
                        InfoRow(
                            icon = Icons.Default.Description,
                            label = "Description",
                            value = record.descriptionText
                        )
                        InfoRow(
                            icon = Icons.Default.Payments,
                            label = "Payment Method",
                            value = record.primaryPaymentMethod
                        )

                        // Receipt Attachment Row (if present)
                        if (record.purchase.attachmentName.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(0.42f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AttachFile,
                                        contentDescription = null,
                                        tint = PvosExpenseColors.TextMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Receipt",
                                        color = PvosExpenseColors.TextSecondary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                Surface(
                                    color = PvosExpenseColors.PageBackground,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                                    modifier = Modifier
                                        .weight(0.58f)
                                        .clickable { showAttachmentPreviewDialog = true }
                                        .testTag("expense_detail_receipt_preview_card")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = record.purchase.attachmentName,
                                                color = PvosExpenseColors.TextPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = formatFileSizeKb(record.purchase.attachmentSize),
                                                color = PvosExpenseColors.TextMuted,
                                                fontSize = 10.sp
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Default.Visibility,
                                            contentDescription = "Preview Receipt",
                                            tint = PvosExpenseColors.IndigoPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Payment History Card (A7, B5, B6)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_detail_payment_history_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PvosExpenseColors.CardBackground),
                    border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Payment History",
                            color = PvosExpenseColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )

                        val dtFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }

                        if (record.validPayments.isEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = PvosExpenseColors.DueRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "No payments recorded yet",
                                            color = PvosExpenseColors.TextSecondary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Full balance is currently due",
                                            color = PvosExpenseColors.TextMuted,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                                Text(
                                    text = formatIndianCurrency(record.remainingAmount, currencySymbol),
                                    color = PvosExpenseColors.DueRed,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            record.validPayments.forEach { payment ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("payment_history_row_${payment.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Paid",
                                            tint = PvosExpenseColors.PaidGreen,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "Paid",
                                                    color = PvosExpenseColors.TextPrimary,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = formatIndianCurrency(payment.amount, currencySymbol),
                                                    color = PvosExpenseColors.TextPrimary,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                                Surface(
                                                    color = PvosExpenseColors.SubtleSurface,
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = payment.paymentMethod,
                                                        color = PvosExpenseColors.TextSecondary,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = dtFmt.format(Date(payment.paymentDate)),
                                                color = PvosExpenseColors.TextMuted,
                                                fontSize = 11.sp
                                            )
                                            if (payment.notes.isNotBlank()) {
                                                Text(
                                                    text = payment.notes,
                                                    color = PvosExpenseColors.TextSecondary,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }
                                    }

                                    IconButton(
                                        onClick = { paymentToReverse = payment },
                                        modifier = Modifier.testTag("reverse_payment_btn_${payment.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Undo,
                                            contentDescription = "Reverse Payment",
                                            tint = PvosExpenseColors.TextMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            if (hasOutstandingBalance) {
                                HorizontalDivider(color = PvosExpenseColors.SubtleSurface)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.RadioButtonUnchecked,
                                        contentDescription = "Remaining",
                                        tint = PvosExpenseColors.IndigoAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Remaining",
                                        color = PvosExpenseColors.TextSecondary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.weight(1f))
                                    Text(
                                        text = formatIndianCurrency(record.remainingAmount, currencySymbol),
                                        color = PvosExpenseColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // --- Screen B7: Record Payment / Settle Balance Bottom Sheet ---
    if (showRecordPaymentSheet) {
        RecordExpensePaymentBottomSheet(
            remainingBalance = record.remainingAmount,
            initialAmountInput = prefilledSheetAmount,
            defaultPaymentMethod = record.primaryPaymentMethod,
            currencySymbol = currencySymbol,
            onDismiss = { showRecordPaymentSheet = false },
            onSavePayment = { amount, method, dateMillis, notes ->
                showRecordPaymentSheet = false
                onRecordPayment(amount, method, dateMillis, notes)
            }
        )
    }

    // Full Settle Confirmation Dialog
    if (showFullSettleConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showFullSettleConfirmDialog = false },
            title = {
                Text(
                    text = "Full Settle Balance",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Settle the full remaining balance of ${formatIndianCurrency(record.remainingAmount, currencySymbol)} for ${record.vendorName} via ${record.primaryPaymentMethod}?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFullSettleConfirmDialog = false
                        onRecordPayment(
                            record.remainingAmount,
                            record.primaryPaymentMethod,
                            System.currentTimeMillis(),
                            "Full balance settlement"
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PvosExpenseColors.IndigoPrimary),
                    modifier = Modifier.testTag("confirm_full_settle_button")
                ) {
                    Text("Settle Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFullSettleConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Delete / Void Confirmation Dialog
    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = {
                Text(
                    text = "Delete Expense?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to remove ${record.primaryCategory.displayName} (${formatIndianCurrency(record.totalAmount, currencySymbol)}) for ${record.vendorName}? This record will be voided and excluded from active expense totals."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmDialog = false
                        onDeleteExpense()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PvosExpenseColors.DueRed),
                    modifier = Modifier.testTag("confirm_delete_expense_button")
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Reverse Payment Confirmation Dialog
    paymentToReverse?.let { targetPay ->
        AlertDialog(
            onDismissRequest = { paymentToReverse = null },
            title = {
                Text(
                    text = "Reverse Payment?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Reverse payment of ${formatIndianCurrency(targetPay.amount, currencySymbol)} (${targetPay.paymentMethod})? The remaining balance for this expense will increase accordingly."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        paymentToReverse = null
                        onReversePayment(targetPay.id, "Reversed from Expense Detail")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PvosExpenseColors.DueRed),
                    modifier = Modifier.testTag("confirm_reverse_payment_button")
                ) {
                    Text("Reverse Payment", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { paymentToReverse = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Receipt Preview Dialog
    if (showAttachmentPreviewDialog) {
        AlertDialog(
            onDismissRequest = { showAttachmentPreviewDialog = false },
            title = {
                Text(
                    text = record.purchase.attachmentName.ifBlank { "Attached Receipt" },
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(PvosExpenseColors.SubtleSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = "Receipt Preview",
                                tint = PvosExpenseColors.IndigoPrimary,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "${record.purchase.attachmentName} (${formatFileSizeKb(record.purchase.attachmentSize)})",
                                color = PvosExpenseColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Vendor: ${record.vendorName} • ${formatIndianCurrency(record.totalAmount, currencySymbol)}",
                                color = PvosExpenseColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAttachmentPreviewDialog = false
                        shareExpenseVoucher()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PvosExpenseColors.IndigoPrimary)
                ) {
                    Text("Share Voucher")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAttachmentPreviewDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(0.42f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = PvosExpenseColors.TextMuted,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                color = PvosExpenseColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Text(
            text = value,
            color = PvosExpenseColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(0.58f)
        )
    }
}

@Composable
private fun DetailBottomActionTile(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .height(52.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                color = contentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Screen B7 — Record Payment / Settle Balance Modal Bottom Sheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordExpensePaymentBottomSheet(
    remainingBalance: Double,
    initialAmountInput: String,
    defaultPaymentMethod: String,
    currencySymbol: String = "₹",
    onDismiss: () -> Unit,
    onSavePayment: (amount: Double, method: String, dateMillis: Long, notes: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var paymentDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var selectedMethod by remember {
        mutableStateOf(ExpensePaymentMethod.fromString(defaultPaymentMethod))
    }
    var amountInput by remember { mutableStateOf(initialAmountInput) }
    var notesInput by remember { mutableStateOf("Settle remaining balance.") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showMethodDropdown by remember { mutableStateOf(false) }

    val parsedAmount = amountInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val remainingAfterPayment = (remainingBalance - parsedAmount).coerceAtLeast(0.0)
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PvosExpenseColors.CardBackground,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("record_payment_modal_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Spacer(modifier = Modifier.width(24.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Record Payment",
                        color = PvosExpenseColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Settle remaining balance for this expense",
                        color = PvosExpenseColors.TextMuted,
                        fontSize = 12.sp
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = PvosExpenseColors.TextSecondary
                    )
                }
            }

            errorMessage?.let { err ->
                Surface(
                    color = PvosExpenseColors.DueRedBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, PvosExpenseColors.DueRedBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        color = PvosExpenseColors.DueRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Payment Date Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(0.45f)
                ) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = null,
                        tint = PvosExpenseColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Payment Date",
                        color = PvosExpenseColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Surface(
                    color = PvosExpenseColors.PageBackground,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                    modifier = Modifier
                        .weight(0.55f)
                        .clickable { showDatePicker = true }
                        .testTag("record_payment_date_selector")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = dateFormatter.format(Date(paymentDateMillis)),
                            color = PvosExpenseColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Select Date",
                            tint = PvosExpenseColors.TextMuted
                        )
                    }
                }
            }

            // Payment Method Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(0.45f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Payments,
                        contentDescription = null,
                        tint = PvosExpenseColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Payment Method",
                        color = PvosExpenseColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Box(modifier = Modifier.weight(0.55f)) {
                    Surface(
                        color = PvosExpenseColors.PageBackground,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showMethodDropdown = true }
                            .testTag("record_payment_method_selector")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = selectedMethod.iconVector(),
                                    contentDescription = null,
                                    tint = PvosExpenseColors.IndigoPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = selectedMethod.displayName,
                                    color = PvosExpenseColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Select Method",
                                tint = PvosExpenseColors.TextMuted
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showMethodDropdown,
                        onDismissRequest = { showMethodDropdown = false }
                    ) {
                        ExpensePaymentMethod.entries.forEach { method ->
                            DropdownMenuItem(
                                text = { Text(method.displayName) },
                                onClick = {
                                    selectedMethod = method
                                    showMethodDropdown = false
                                }
                            )
                        }
                    }
                }
            }

            // Amount Paid Now *
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Amount Paid Now",
                        color = PvosExpenseColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = " *",
                        color = PvosExpenseColors.DueRed,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { input ->
                        if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                            amountInput = input
                            errorMessage = null
                        }
                    },
                    prefix = {
                        Text(
                            text = "$currencySymbol  ",
                            fontWeight = FontWeight.Bold,
                            color = PvosExpenseColors.TextSecondary
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PvosExpenseColors.IndigoPrimary,
                        unfocusedBorderColor = PvosExpenseColors.CardBorder,
                        focusedContainerColor = PvosExpenseColors.PageBackground,
                        unfocusedContainerColor = PvosExpenseColors.PageBackground
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("record_payment_sheet_amount_input")
                )
            }

            // Remaining After Payment Live Banner (B7)
            Surface(
                color = PvosExpenseColors.PaidGreenBg.copy(alpha = 0.65f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, PvosExpenseColors.PaidGreenBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("remaining_after_payment_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.8f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = null,
                            tint = PvosExpenseColors.PaidGreen,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Remaining After Payment",
                            color = PvosExpenseColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = formatIndianCurrency(remainingAfterPayment, currencySymbol),
                            color = PvosExpenseColors.PaidGreen,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            // Notes (Optional)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Notes (Optional)",
                    color = PvosExpenseColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it },
                    placeholder = { Text("Settle remaining balance.") },
                    maxLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PvosExpenseColors.IndigoPrimary,
                        unfocusedBorderColor = PvosExpenseColors.CardBorder,
                        focusedContainerColor = PvosExpenseColors.PageBackground,
                        unfocusedContainerColor = PvosExpenseColors.PageBackground
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("record_payment_sheet_notes_input")
                )
            }

            // Cancel & Save Payment Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("record_payment_sheet_cancel_button")
                ) {
                    Text(
                        text = "Cancel",
                        color = PvosExpenseColors.TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = {
                        val check = ExpensesCalculationEngine.validateSettlementPayment(
                            paymentAmount = parsedAmount,
                            currentRemainingBalance = remainingBalance
                        )
                        if (!check.first) {
                            errorMessage = check.second
                            return@Button
                        }
                        onSavePayment(
                            parsedAmount,
                            selectedMethod.displayName,
                            paymentDateMillis,
                            notesInput.trim()
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PvosExpenseColors.IndigoPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("record_payment_sheet_save_button")
                ) {
                    Text(
                        text = "Save Payment",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = paymentDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { paymentDateMillis = it }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}
