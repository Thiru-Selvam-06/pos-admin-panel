package com.example.ui.screens.reports.credit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalAtm
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BillAllocationItem
import com.example.data.model.CustomerCreditBill
import com.example.data.model.CustomerLedgerEngine
import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.PaymentBillAllocationResult
import com.example.data.model.PaymentSuccessData
import com.example.data.util.CurrencyFormatter

/**
 * SCREEN 4: RECEIVE PAYMENT
 */
@Composable
fun ReceivePaymentScreen(
    customerName: String,
    customerId: String,
    customerMobile: String,
    outstandingBalance: Double,
    creditBills: List<CustomerCreditBill>,
    initialAmount: Double = 0.0,
    configuredStaffName: String = "Owner",
    currencySymbol: String = "₹",
    customAllocations: List<BillAllocationItem> = emptyList(),
    onOpenSpecificBills: (Double) -> Unit,
    onBack: () -> Unit,
    onSubmitPayment: (
        amount: Double,
        method: String,
        receivedBy: String,
        notes: String,
        refBill: String,
        allocType: String,
        allocJson: String,
        onSuccess: (PaymentSuccessData) -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val unpaidBills = remember(creditBills) { creditBills.filter { it.remainingAmount > 0.001 } }
    var amountInput by remember {
        mutableStateOf(if (initialAmount > 0.0) CurrencyFormatter.formatInrNumber(initialAmount).replace(",", "") else "")
    }
    var selectedMethod by remember { mutableStateOf("CASH") } // CASH, UPI, CARD, BANK
    var applyMethod by remember { mutableStateOf(if (customAllocations.isNotEmpty()) "SPECIFIC" else "AUTO") }
    var receivedBy by remember { mutableStateOf(configuredStaffName.ifBlank { "Owner" }) }
    var notesInput by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }

    val amountDouble = amountInput.toDoubleOrNull() ?: 0.0
    val isAmountValid = amountDouble > 0.0 && (outstandingBalance <= 0.001 || amountDouble <= outstandingBalance + 0.50)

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
                    .testTag("btn_receive_payment_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = CreditTheme.TextDark
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Receive Payment",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = CreditTheme.TextDark
                )
                Text(
                    text = "Customer: $customerName",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = CreditTheme.TextMuted
                )
            }

            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close",
                    tint = CreditTheme.TextDark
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
            // OUTSTANDING SUMMARY CARD (Soft red card with warning icon)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CreditTheme.RedBg),
                    border = BorderStroke(1.dp, Color(0xFFFCA5A5))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = CreditTheme.AmountRed,
                            modifier = Modifier.size(24.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Outstanding Amount",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                color = Color(0xFF991B1B)
                            )
                            Text(
                                text = CurrencyFormatter.formatInr(outstandingBalance, currencySymbol),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = CreditTheme.AmountRed
                            )
                        }
                    }
                }
            }

            // PAYMENT AMOUNT
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Payment Amount",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = CreditTheme.TextDark
                    )

                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { input ->
                            // Allow numbers and dot
                            if (input.all { it.isDigit() || it == '.' }) {
                                amountInput = input
                            }
                        },
                        leadingIcon = {
                            Text(
                                text = currencySymbol,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = CreditTheme.TextDark
                            )
                        },
                        placeholder = { Text("0.00", fontSize = 18.sp, color = CreditTheme.TextMuted) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = CreditTheme.CardBg,
                            unfocusedContainerColor = CreditTheme.CardBg,
                            focusedBorderColor = CreditTheme.PrimaryIndigo,
                            unfocusedBorderColor = CreditTheme.CardBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_receive_payment_amount")
                    )
                }
            }

            // QUICK AMOUNT BUTTONS
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val quickOptions = mutableListOf<Pair<String, Double>>()
                    if (outstandingBalance > 0.001) {
                        quickOptions.add("Full (${CurrencyFormatter.formatInr(outstandingBalance, currencySymbol)})" to outstandingBalance)
                    }
                    listOf(500.0, 1000.0, 2000.0).forEach { amt ->
                        if (amt <= outstandingBalance || outstandingBalance <= 0.0) {
                            quickOptions.add("₹${amt.toInt()}" to amt)
                        }
                    }

                    quickOptions.forEach { (label, amt) ->
                        val isSel = Math.abs(amountDouble - amt) < 0.01
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSel) CreditTheme.PrimaryIndigo else CreditTheme.CardBg,
                            border = BorderStroke(1.dp, if (isSel) CreditTheme.PrimaryIndigo else CreditTheme.CardBorder),
                            modifier = Modifier
                                .clickable {
                                    amountInput = CurrencyFormatter.formatInrNumber(amt).replace(",", "")
                                }
                                .testTag("quick_amount_${amt.toInt()}")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSel) Color.White else CreditTheme.TextDark,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    // Custom chip
                    val isCustom = quickOptions.none { Math.abs(it.second - amountDouble) < 0.01 } && amountDouble > 0.0
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isCustom) CreditTheme.PrimaryIndigo else CreditTheme.CardBg,
                        border = BorderStroke(1.dp, if (isCustom) CreditTheme.PrimaryIndigo else CreditTheme.CardBorder),
                        modifier = Modifier.clickable { /* keeps focus on input */ }
                    ) {
                        Text(
                            text = "Custom",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = if (isCustom) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isCustom) Color.White else CreditTheme.TextDark,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // PAYMENT METHOD
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Payment Method",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = CreditTheme.TextDark
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val methods = listOf(
                            Triple("CASH", "Cash", Icons.Default.LocalAtm),
                            Triple("UPI", "UPI", Icons.Default.QrCode),
                            Triple("CARD", "Card", Icons.Default.CreditCard),
                            Triple("BANK", "Bank", Icons.Default.AccountBalance)
                        )
                        methods.forEach { (code, label, icon) ->
                            val isSel = selectedMethod == code
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSel) CreditTheme.PrimaryIndigo else CreditTheme.CardBg,
                                border = BorderStroke(1.dp, if (isSel) CreditTheme.PrimaryIndigo else CreditTheme.CardBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { selectedMethod = code }
                                    .testTag("method_option_$code")
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (isSel) Color.White else CreditTheme.TextDark,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 12.5.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isSel) Color.White else CreditTheme.TextDark
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // APPLY PAYMENT TO (Oldest bills first vs Select specific bills)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Apply Payment To",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = CreditTheme.TextDark
                    )

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = CreditTheme.CardBg),
                        border = BorderStroke(1.dp, CreditTheme.CardBorder)
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            // Option 1: Oldest bills first (Automatic)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { applyMethod = "AUTO" }
                                    .padding(vertical = 6.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = applyMethod == "AUTO",
                                    onClick = { applyMethod = "AUTO" },
                                    colors = RadioButtonDefaults.colors(selectedColor = CreditTheme.PrimaryIndigo)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = "Oldest bills first (Automatic)",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = CreditTheme.TextDark
                                    )
                                    Text(
                                        text = "Applies payment to unpaid bills in chronological order",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                        color = CreditTheme.TextMuted
                                    )
                                }
                            }

                            // Option 2: Select specific bills
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        applyMethod = "SPECIFIC"
                                        onOpenSpecificBills(amountDouble)
                                    }
                                    .padding(vertical = 6.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = applyMethod == "SPECIFIC",
                                    onClick = {
                                        applyMethod = "SPECIFIC"
                                        onOpenSpecificBills(amountDouble)
                                    },
                                    colors = RadioButtonDefaults.colors(selectedColor = CreditTheme.PrimaryIndigo)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Select specific bills",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = CreditTheme.TextDark
                                    )
                                    if (customAllocations.isNotEmpty()) {
                                        val appliedCount = customAllocations.count { it.allocatedAmount > 0.001 }
                                        val totalAlloc = customAllocations.sumOf { it.allocatedAmount }
                                        Text(
                                            text = "Configured: $appliedCount bills selected (${CurrencyFormatter.formatInr(totalAlloc, currencySymbol)}) - tap to change",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                            color = CreditTheme.PrimaryIndigo
                                        )
                                    } else {
                                        Text(
                                            text = "Manually choose which bills to settle",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                            color = CreditTheme.TextMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // RECEIVED BY
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Received By",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = CreditTheme.TextDark
                    )

                    OutlinedTextField(
                        value = receivedBy,
                        onValueChange = { receivedBy = it },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = CreditTheme.TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = CreditTheme.TextMuted
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = CreditTheme.CardBg,
                            unfocusedContainerColor = CreditTheme.CardBg,
                            focusedBorderColor = CreditTheme.PrimaryIndigo,
                            unfocusedBorderColor = CreditTheme.CardBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // NOTES (OPTIONAL)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Notes (optional)",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = CreditTheme.TextDark
                    )

                    OutlinedTextField(
                        value = notesInput,
                        onValueChange = { notesInput = it },
                        placeholder = { Text("Add notes...", fontSize = 13.5.sp, color = CreditTheme.TextMuted) },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = CreditTheme.CardBg,
                            unfocusedContainerColor = CreditTheme.CardBg,
                            focusedBorderColor = CreditTheme.PrimaryIndigo,
                            unfocusedBorderColor = CreditTheme.CardBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        // BOTTOM BUTTONS: Cancel + Receive ₹X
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
                    onClick = onBack,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_cancel_receive_payment"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CreditTheme.CardBorder)
                ) {
                    Text(
                        text = "Cancel",
                        fontWeight = FontWeight.SemiBold,
                        color = CreditTheme.TextDark
                    )
                }

                Button(
                    onClick = {
                        if (isAmountValid && !isSubmitting) {
                            isSubmitting = true
                            // Compute allocation data
                            val allocType = if (applyMethod == "SPECIFIC" && customAllocations.isNotEmpty()) "MANUAL" else "AUTO"
                            val allocItems = if (allocType == "MANUAL") {
                                customAllocations
                            } else {
                                CustomerLedgerEngine.computeAutoAllocations(amountDouble, unpaidBills)
                            }
                            val allocJson = CustomerLedgerEngine.serializeAllocatedBillsJson(allocItems)
                            val refBill = allocItems.firstOrNull { it.allocatedAmount > 0.001 }?.billNumber ?: "-"

                            // Prepare success model
                            val appliedBillResults = allocItems.filter { it.allocatedAmount > 0.001 }.map { item ->
                                PaymentBillAllocationResult(
                                    billId = item.billId,
                                    billNumber = item.billNumber,
                                    previousPending = item.remainingAmount,
                                    appliedAmount = item.allocatedAmount,
                                    remainingAmount = maxOf(0.0, item.remainingAmount - item.allocatedAmount)
                                )
                            }

                            onSubmitPayment(
                                amountDouble,
                                selectedMethod,
                                receivedBy,
                                notesInput,
                                refBill,
                                allocType,
                                allocJson
                            ) { successData ->
                                isSubmitting = false
                            }
                        }
                    },
                    enabled = isAmountValid && !isSubmitting,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_confirm_receive_payment"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CreditTheme.PrimaryIndigo)
                ) {
                    Text(
                        text = if (amountDouble > 0.0) "Receive ${CurrencyFormatter.formatInr(amountDouble, currencySymbol)}" else "Receive",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

/**
 * SCREEN 9: ALLOCATE TO SPECIFIC BILLS
 */
@Composable
fun SpecificBillAllocationScreen(
    paymentAmount: Double,
    unpaidBills: List<CustomerCreditBill>,
    initialAllocations: List<BillAllocationItem>,
    currencySymbol: String = "₹",
    onBack: () -> Unit,
    onApplyAllocations: (List<BillAllocationItem>) -> Unit,
    modifier: Modifier = Modifier
) {
    // Map of billId to allocated amount
    val allocationsMap = remember {
        mutableStateMapOf<Long, Double>().apply {
            if (initialAllocations.isNotEmpty()) {
                initialAllocations.forEach { put(it.billId, it.allocatedAmount) }
            } else {
                // Smart default: oldest bills first
                var rem = paymentAmount
                unpaidBills.sortedBy { it.timestamp }.forEach { bill ->
                    val toApply = minOf(bill.remainingAmount, rem)
                    if (toApply > 0.001) {
                        put(bill.billId, toApply)
                        rem -= toApply
                    } else {
                        put(bill.billId, 0.0)
                    }
                }
            }
        }
    }

    val totalAllocated = allocationsMap.values.sum()
    val isValid = totalAllocated > 0.001 && totalAllocated <= paymentAmount + 0.05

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
                    .testTag("btn_specific_bills_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = CreditTheme.TextDark
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Apply Payment to Bills",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = CreditTheme.TextDark
                )
                Text(
                    text = "Select bills to apply this payment.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = CreditTheme.TextMuted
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
            // PAYMENT AMOUNT SUMMARY CARD
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CreditTheme.CardBg),
                    border = BorderStroke(1.dp, CreditTheme.CardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Payment Amount",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                            color = CreditTheme.TextMuted
                        )
                        Text(
                            text = CurrencyFormatter.formatInr(paymentAmount, currencySymbol),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = CreditTheme.TextDark
                        )
                    }
                }
            }

            // OUTSTANDING BILL ROWS
            items(unpaidBills, key = { it.billId }) { bill ->
                val currentAlloc = allocationsMap[bill.billId] ?: 0.0
                val isChecked = currentAlloc > 0.001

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
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        val currentTotal = allocationsMap.values.sum()
                                        val remainingToAlloc = maxOf(0.0, paymentAmount - currentTotal)
                                        val autoAmt = minOf(bill.remainingAmount, remainingToAlloc)
                                        allocationsMap[bill.billId] = if (autoAmt > 0.0) autoAmt else bill.remainingAmount
                                    } else {
                                        allocationsMap[bill.billId] = 0.0
                                    }
                                },
                                colors = CheckboxDefaults.colors(checkedColor = CreditTheme.PrimaryIndigo)
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Bill #${bill.billNumber}",
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = CreditTheme.TextDark
                                )
                                Text(
                                    text = bill.dateText,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                    color = CreditTheme.TextMuted
                                )
                                Text(
                                    text = "Pending: ${CurrencyFormatter.formatInr(bill.remainingAmount, currencySymbol)}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = CreditTheme.AmountRed
                                )
                            }
                        }

                        // Right: editable input amount
                        OutlinedTextField(
                            value = if (currentAlloc > 0.0) CurrencyFormatter.formatInrNumber(currentAlloc).replace(",", "") else "0.00",
                            onValueChange = { str ->
                                val parsed = str.toDoubleOrNull() ?: 0.0
                                val clamped = minOf(bill.remainingAmount, parsed)
                                allocationsMap[bill.billId] = clamped
                            },
                            prefix = { Text(currencySymbol, fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = CreditTheme.CardBg,
                                unfocusedContainerColor = CreditTheme.CardBg,
                                focusedBorderColor = CreditTheme.PrimaryIndigo,
                                unfocusedBorderColor = CreditTheme.CardBorder
                            ),
                            modifier = Modifier
                                .width(120.dp)
                                .height(52.dp)
                        )
                    }
                }
            }

            // TOTAL ALLOCATED SUMMARY CARD
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = if (isValid) Color(0xFFF0FDF4) else CreditTheme.AmberBg),
                    border = BorderStroke(1.dp, if (isValid) Color(0xFFBBF7D0) else Color(0xFFFDE68A))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = if (isValid) CreditTheme.AmountGreen else CreditTheme.AmberWarn,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Total Allocated",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = CreditTheme.TextDark
                            )
                        }

                        Text(
                            text = CurrencyFormatter.formatInr(totalAllocated, currencySymbol),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isValid) CreditTheme.AmountGreen else CreditTheme.AmberWarn
                        )
                    }
                }
            }

            // INFO CALLOUT
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
                    border = BorderStroke(1.dp, Color(0xFFBFDBFE))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = Color(0xFF2563EB),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "You can select one or multiple bills. Amount will be applied to the selected bills.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = Color(0xFF1E40AF)
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        // BOTTOM ACTION BUTTON
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = CreditTheme.CardBg,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, CreditTheme.CardBorder)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Button(
                    onClick = {
                        val resultItems = unpaidBills.map { bill ->
                            val amt = allocationsMap[bill.billId] ?: 0.0
                            BillAllocationItem(
                                billId = bill.billId,
                                billNumber = bill.billNumber,
                                billDate = bill.dateText,
                                totalAmount = bill.totalAmount,
                                remainingAmount = bill.remainingAmount,
                                allocatedAmount = amt,
                                isSelected = amt > 0.001
                            )
                        }
                        onApplyAllocations(resultItems)
                    },
                    enabled = isValid,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("btn_apply_bill_allocations"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CreditTheme.PrimaryIndigo)
                ) {
                    Text(
                        text = "Apply Payment",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}
