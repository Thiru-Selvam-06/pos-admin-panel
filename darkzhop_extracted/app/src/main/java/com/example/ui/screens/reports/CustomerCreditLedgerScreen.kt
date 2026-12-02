package com.example.ui.screens.reports

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.BillAllocationItem
import com.example.data.model.CustomerCreditBill
import com.example.data.model.CustomerEntity
import com.example.data.model.CustomerLedgerEngine
import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.PaymentBillAllocationResult
import com.example.data.model.PaymentSuccessData
import com.example.ui.screens.reports.credit.CreditBillDetailsScreen
import com.example.ui.screens.reports.credit.CreditReportFlowScreen
import com.example.ui.screens.reports.credit.CreditReportMainScreen
import com.example.ui.screens.reports.credit.CreditTheme
import com.example.ui.screens.reports.credit.CustomerOverviewScreen
import com.example.ui.screens.reports.credit.PaymentDetailsScreen
import com.example.ui.screens.reports.credit.PaymentSuccessScreen
import com.example.ui.screens.reports.credit.ReceivePaymentScreen
import com.example.ui.screens.reports.credit.SpecificBillAllocationScreen
import com.example.ui.viewmodel.PosViewModel
import kotlinx.coroutines.launch

@Composable
fun CustomerCreditLedgerScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Live State from ViewModel & Room
    val ledgerSummary by viewModel.customerLedgerState.collectAsStateWithLifecycle()
    val allOverviews by viewModel.allCreditOverviews.collectAsStateWithLifecycle()
    val allCustomers by viewModel.allCustomers.collectAsStateWithLifecycle()
    val allSales by viewModel.sales.collectAsStateWithLifecycle()
    val allPayments by viewModel.customerPayments.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val currency = settings.currencySymbol

    // 9-Screen Workflow Navigation State
    var currentScreen by remember { mutableStateOf(CreditReportFlowScreen.CUSTOMER_LIST) }
    var selectedCustomerId by remember { mutableStateOf("") }
    var selectedCustomerName by remember { mutableStateOf("") }
    var selectedCustomerMobile by remember { mutableStateOf("") }

    // Screen 2, 6, 7 Tab State (0=Outstanding Bills, 1=Payments, 2=Activity)
    var customerOverviewTab by remember { mutableIntStateOf(0) }

    // Screen 3: Selected Bill
    var selectedBillForDetails by remember { mutableStateOf<CustomerCreditBill?>(null) }

    // Screen 4 & 9: Receive Payment State
    var receivePaymentInitialAmount by remember { mutableDoubleStateOf(0.0) }
    var customAllocations by remember { mutableStateOf<List<BillAllocationItem>>(emptyList()) }

    // Screen 5: Payment Success Data
    var paymentSuccessData by remember { mutableStateOf<PaymentSuccessData?>(null) }

    // Screen 8: Selected Payment for Audit & Reversal
    var selectedPaymentForDetails by remember { mutableStateOf<CustomerPaymentEntity?>(null) }

    // Screen 1: Date Filter & Search State
    var searchQuery by remember { mutableStateOf("") }
    var filterStatus by remember { mutableStateOf("ALL") } // "ALL", "OUTSTANDING", "SETTLED"
    var selectedPeriodText by remember { mutableStateOf("This Month") }
    var selectedDateRangeText by remember { mutableStateOf("01 Sep 2026 – 30 Sep 2026") }

    // Dialogs
    var showAddBillDialog by remember { mutableStateOf(false) }
    var showShareStatementDialog by remember { mutableStateOf(false) }

    // Handle System / Hardware Back Button
    BackHandler {
        when (currentScreen) {
            CreditReportFlowScreen.SPECIFIC_BILL_ALLOCATION -> currentScreen = CreditReportFlowScreen.RECEIVE_PAYMENT
            CreditReportFlowScreen.PAYMENT_SUCCESS -> currentScreen = CreditReportFlowScreen.CUSTOMER_OVERVIEW
            CreditReportFlowScreen.RECEIVE_PAYMENT -> currentScreen = CreditReportFlowScreen.CUSTOMER_OVERVIEW
            CreditReportFlowScreen.BILL_DETAILS -> currentScreen = CreditReportFlowScreen.CUSTOMER_OVERVIEW
            CreditReportFlowScreen.PAYMENT_DETAILS -> {
                customerOverviewTab = 1
                currentScreen = CreditReportFlowScreen.CUSTOMER_OVERVIEW
            }
            CreditReportFlowScreen.CUSTOMER_OVERVIEW -> currentScreen = CreditReportFlowScreen.CUSTOMER_LIST
            CreditReportFlowScreen.CUSTOMER_LIST -> onBack()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (currentScreen) {
            CreditReportFlowScreen.CUSTOMER_LIST -> {
                // =============================================================
                // SCREEN 1: CREDIT REPORT (CUSTOMER LIST)
                // =============================================================
                CreditReportMainScreen(
                    allOverviews = allOverviews,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    filterStatus = filterStatus,
                    onFilterStatusChange = { filterStatus = it },
                    selectedPeriodText = selectedPeriodText,
                    selectedDateRangeText = selectedDateRangeText,
                    onSelectDatePeriod = { period, range ->
                        selectedPeriodText = period
                        selectedDateRangeText = range
                    },
                    currencySymbol = currency,
                    onBack = onBack,
                    onSelectCustomer = { overview ->
                        selectedCustomerId = overview.customerId
                        selectedCustomerName = overview.customerName
                        selectedCustomerMobile = overview.mobileNumber
                        viewModel.selectLedgerCustomer(overview.customerId, overview.customerName)
                        customerOverviewTab = 0
                        currentScreen = CreditReportFlowScreen.CUSTOMER_OVERVIEW
                    }
                )
            }

            CreditReportFlowScreen.CUSTOMER_OVERVIEW -> {
                // =============================================================
                // SCREEN 2 (TAB 0), SCREEN 6 (TAB 1), SCREEN 7 (TAB 2):
                // CUSTOMER OVERVIEW & SUB-TABS
                // =============================================================
                CustomerOverviewScreen(
                    ledgerSummary = ledgerSummary,
                    allSales = allSales,
                    allPayments = allPayments,
                    currencySymbol = currency,
                    selectedTab = customerOverviewTab,
                    onTabSelected = { customerOverviewTab = it },
                    onBack = { currentScreen = CreditReportFlowScreen.CUSTOMER_LIST },
                    onOpenReceivePayment = {
                        receivePaymentInitialAmount = 0.0
                        customAllocations = emptyList()
                        currentScreen = CreditReportFlowScreen.RECEIVE_PAYMENT
                    },
                    onSelectBill = { bill ->
                        selectedBillForDetails = bill
                        currentScreen = CreditReportFlowScreen.BILL_DETAILS
                    },
                    onSelectPayment = { payment ->
                        selectedPaymentForDetails = payment
                        currentScreen = CreditReportFlowScreen.PAYMENT_DETAILS
                    },
                    onOpenShareStatement = { showShareStatementDialog = true },
                    onOpenAddBill = { showAddBillDialog = true }
                )
            }

            CreditReportFlowScreen.BILL_DETAILS -> {
                // =============================================================
                // SCREEN 3: CREDIT BILL DETAILS
                // =============================================================
                val curBill = selectedBillForDetails
                if (curBill != null) {
                    val matchingSale = allSales.firstOrNull { it.sale.id == curBill.billId }
                    CreditBillDetailsScreen(
                        bill = curBill,
                        saleWithItems = matchingSale,
                        customerName = ledgerSummary.customerName.ifBlank { selectedCustomerName },
                        customerMobile = ledgerSummary.customerMobile.ifBlank { selectedCustomerMobile },
                        currencySymbol = currency,
                        onBack = { currentScreen = CreditReportFlowScreen.CUSTOMER_OVERVIEW },
                        onReceivePaymentForBill = { bill ->
                            receivePaymentInitialAmount = bill.remainingAmount
                            customAllocations = emptyList()
                            currentScreen = CreditReportFlowScreen.RECEIVE_PAYMENT
                        }
                    )
                } else {
                    currentScreen = CreditReportFlowScreen.CUSTOMER_OVERVIEW
                }
            }

            CreditReportFlowScreen.RECEIVE_PAYMENT -> {
                // =============================================================
                // SCREEN 4: RECEIVE PAYMENT
                // =============================================================
                ReceivePaymentScreen(
                    customerName = ledgerSummary.customerName.ifBlank { selectedCustomerName },
                    customerId = ledgerSummary.customerId.ifBlank { selectedCustomerId },
                    customerMobile = ledgerSummary.customerMobile.ifBlank { selectedCustomerMobile },
                    outstandingBalance = ledgerSummary.outstandingBalance,
                    creditBills = ledgerSummary.creditBills,
                    initialAmount = receivePaymentInitialAmount,
                    configuredStaffName = settings.cashierName,
                    currencySymbol = currency,
                    customAllocations = customAllocations,
                    onOpenSpecificBills = { _ ->
                        currentScreen = CreditReportFlowScreen.SPECIFIC_BILL_ALLOCATION
                    },
                    onBack = { currentScreen = CreditReportFlowScreen.CUSTOMER_OVERVIEW },
                    onSubmitPayment = { amount, method, receivedBy, notes, refBill, allocType, allocJson, onComplete ->
                        val currentCustName = ledgerSummary.customerName.ifBlank { selectedCustomerName }
                        val currentCustId = ledgerSummary.customerId.ifBlank { selectedCustomerId }
                        val currentCustMobile = ledgerSummary.customerMobile.ifBlank { selectedCustomerMobile }

                        viewModel.receiveCustomerPayment(
                            customerName = currentCustName,
                            amount = amount,
                            paymentMethod = method,
                            receivedBy = receivedBy,
                            notes = notes,
                            referenceBill = refBill,
                            customerId = currentCustId,
                            allocationType = allocType,
                            allocatedBillsJson = allocJson,
                            onResult = { success, paymentEntity, _ ->
                                if (success && paymentEntity != null) {
                                    // Parse allocations to build applied bill items
                                    val appliedBills = if (allocType == "MANUAL" && customAllocations.isNotEmpty()) {
                                        customAllocations.filter { it.allocatedAmount > 0.001 }.map { item ->
                                            PaymentBillAllocationResult(
                                                billId = item.billId,
                                                billNumber = item.billNumber,
                                                previousPending = item.remainingAmount,
                                                appliedAmount = item.allocatedAmount,
                                                remainingAmount = maxOf(0.0, item.remainingAmount - item.allocatedAmount)
                                            )
                                        }
                                    } else {
                                        val autoAlloc = CustomerLedgerEngine.computeAutoAllocations(
                                            amount,
                                            ledgerSummary.creditBills.filter { it.remainingAmount > 0.001 }
                                        )
                                        autoAlloc.filter { it.allocatedAmount > 0.001 }.map { item ->
                                            PaymentBillAllocationResult(
                                                billId = item.billId,
                                                billNumber = item.billNumber,
                                                previousPending = item.remainingAmount,
                                                appliedAmount = item.allocatedAmount,
                                                remainingAmount = maxOf(0.0, item.remainingAmount - item.allocatedAmount)
                                            )
                                        }
                                    }

                                    paymentSuccessData = PaymentSuccessData(
                                        paymentNumber = paymentEntity.paymentNumber,
                                        customerName = currentCustName,
                                        customerMobile = currentCustMobile,
                                        amount = amount,
                                        paymentMethod = method,
                                        timestamp = paymentEntity.timestamp,
                                        receivedBy = receivedBy,
                                        notes = notes,
                                        appliedBills = appliedBills
                                    )
                                    onComplete(paymentSuccessData!!)
                                    currentScreen = CreditReportFlowScreen.PAYMENT_SUCCESS
                                }
                            }
                        )
                    }
                )
            }

            CreditReportFlowScreen.PAYMENT_SUCCESS -> {
                // =============================================================
                // SCREEN 5: PAYMENT SUCCESS
                // =============================================================
                val successData = paymentSuccessData
                if (successData != null) {
                    PaymentSuccessScreen(
                        data = successData,
                        currencySymbol = currency,
                        onDone = {
                            customerOverviewTab = 0
                            currentScreen = CreditReportFlowScreen.CUSTOMER_OVERVIEW
                        },
                        onViewCustomer = {
                            customerOverviewTab = 0
                            currentScreen = CreditReportFlowScreen.CUSTOMER_OVERVIEW
                        }
                    )
                } else {
                    currentScreen = CreditReportFlowScreen.CUSTOMER_OVERVIEW
                }
            }

            CreditReportFlowScreen.PAYMENT_DETAILS -> {
                // =============================================================
                // SCREEN 8: PAYMENT DETAILS
                // =============================================================
                val curPayment = selectedPaymentForDetails
                if (curPayment != null) {
                    // Update from live allPayments if reversed in real time
                    val livePayment = allPayments.firstOrNull { it.id == curPayment.id } ?: curPayment
                    PaymentDetailsScreen(
                        payment = livePayment,
                        customerMobile = ledgerSummary.customerMobile.ifBlank { selectedCustomerMobile },
                        creditBills = ledgerSummary.creditBills,
                        currencySymbol = currency,
                        onBack = {
                            customerOverviewTab = 1
                            currentScreen = CreditReportFlowScreen.CUSTOMER_OVERVIEW
                        },
                        onReversePayment = { paymentId, staffName, reason ->
                            viewModel.reverseCustomerPayment(
                                paymentId = paymentId,
                                reversedBy = staffName,
                                reason = reason,
                                onResult = { success, _ ->
                                    if (success) {
                                        Toast.makeText(context, "Payment reversed successfully", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                    )
                } else {
                    customerOverviewTab = 1
                    currentScreen = CreditReportFlowScreen.CUSTOMER_OVERVIEW
                }
            }

            CreditReportFlowScreen.SPECIFIC_BILL_ALLOCATION -> {
                // =============================================================
                // SCREEN 9: ALLOCATE TO SPECIFIC BILLS
                // =============================================================
                val unpaid = ledgerSummary.creditBills.filter { it.remainingAmount > 0.001 }
                val targetAmount = receivePaymentInitialAmount.takeIf { it > 0.0 } ?: ledgerSummary.outstandingBalance
                SpecificBillAllocationScreen(
                    paymentAmount = targetAmount,
                    unpaidBills = unpaid,
                    initialAllocations = customAllocations,
                    currencySymbol = currency,
                    onBack = { currentScreen = CreditReportFlowScreen.RECEIVE_PAYMENT },
                    onApplyAllocations = { allocations ->
                        customAllocations = allocations
                        currentScreen = CreditReportFlowScreen.RECEIVE_PAYMENT
                    }
                )
            }
        }

        // =====================================================================
        // ADD CREDIT BILL DIALOG
        // =====================================================================
        if (showAddBillDialog) {
            AddCreditBillDialog(
                initialCustomerName = ledgerSummary.customerName.ifBlank { selectedCustomerName },
                currency = currency,
                customers = allCustomers,
                onDismiss = { showAddBillDialog = false },
                onConfirm = { name, amt, billNum, notes, cashier ->
                    showAddBillDialog = false
                    viewModel.recordDirectCreditBill(
                        customerName = name,
                        amount = amt,
                        billNumber = billNum,
                        notes = notes,
                        cashierName = cashier,
                        customerId = ledgerSummary.customerId.ifBlank { selectedCustomerId }
                    )
                }
            )
        }

        // =====================================================================
        // SHARE STATEMENT DIALOG
        // =====================================================================
        if (showShareStatementDialog) {
            val statementText = remember(ledgerSummary) {
                CustomerLedgerEngine.generateShareStatementText(
                    summary = ledgerSummary,
                    storeName = settings.storeName,
                    storePhone = settings.storePhone,
                    currencySymbol = currency
                )
            }

            AlertDialog(
                onDismissRequest = { showShareStatementDialog = false },
                title = { Text("Customer Statement", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "A complete statement has been generated for ${ledgerSummary.customerName}:",
                            style = MaterialTheme.typography.bodySmall,
                            color = CreditTheme.TextMuted
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFF1F5F9),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = statementText,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showShareStatementDialog = false
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, statementText)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Customer Statement"))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CreditTheme.PrimaryIndigo)
                    ) {
                        Text("Share via App", color = Color.White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showShareStatementDialog = false }) {
                        Text("Close", color = CreditTheme.TextDark)
                    }
                }
            )
        }
    }
}

@Composable
private fun AddCreditBillDialog(
    initialCustomerName: String = "",
    currency: String,
    customers: List<CustomerEntity> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (customerName: String, amount: Double, billNum: String, notes: String, cashier: String) -> Unit
) {
    var customerNameInput by remember { mutableStateOf(initialCustomerName) }
    var amountInput by remember { mutableStateOf("") }
    var billNumInput by remember { mutableStateOf("${System.currentTimeMillis() % 1000}") }
    var notesInput by remember { mutableStateOf("") }
    var cashierInput by remember { mutableStateOf("Owner") }

    val amountDouble = amountInput.toDoubleOrNull() ?: 0.0
    val isCustomerValid = customerNameInput.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialCustomerName.isNotBlank()) "Add Credit Bill for $initialCustomerName" else "Add New Credit Bill",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (initialCustomerName.isBlank()) {
                    OutlinedTextField(
                        value = customerNameInput,
                        onValueChange = { customerNameInput = it },
                        label = { Text("Customer Name *") },
                        placeholder = { Text("Enter customer name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (customers.isNotEmpty()) {
                        Text("Existing customers:", style = MaterialTheme.typography.labelSmall, color = CreditTheme.TextMuted)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            customers.take(6).forEach { cust ->
                                val isSel = customerNameInput.equals(cust.name, ignoreCase = true)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSel) CreditTheme.PrimaryIndigo else Color(0xFFF1F5F9),
                                    modifier = Modifier.clickable { customerNameInput = cust.name }
                                ) {
                                    Text(
                                        text = cust.name,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isSel) Color.White else CreditTheme.TextDark,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = { Text("Bill Amount ($currency) *") },
                    placeholder = { Text("0.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = billNumInput,
                    onValueChange = { billNumInput = it },
                    label = { Text("Bill / Invoice #") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it },
                    label = { Text("Notes / Reason") },
                    placeholder = { Text("e.g. Monthly grocery credit") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = cashierInput,
                    onValueChange = { cashierInput = it },
                    label = { Text("Cashier / Staff") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isCustomerValid && amountDouble > 0.0) {
                        onConfirm(customerNameInput.trim(), amountDouble, billNumInput.trim(), notesInput.trim(), cashierInput.trim())
                    }
                },
                enabled = isCustomerValid && amountDouble > 0.0,
                colors = ButtonDefaults.buttonColors(containerColor = CreditTheme.PrimaryIndigo)
            ) {
                Text("Add Credit Bill", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = CreditTheme.TextDark)
            }
        }
    )
}
