package com.example.ui.screens.reports.customer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CustomerEntity
import com.example.data.model.CustomerLedgerEngine
import com.example.data.model.SaleWithItems
import com.example.ui.screens.reports.credit.ReceivePaymentScreen
import com.example.ui.screens.reports.ordertype.CanonicalBillDetailsScreen
import com.example.ui.viewmodel.PosViewModel
import kotlinx.coroutines.launch

@Composable
fun CustomerDataReportScreen(
    viewModel: PosViewModel,
    currency: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()

    // Collect real state from PosViewModel
    val allCustomers by viewModel.allCustomers.collectAsStateWithLifecycle()
    val allSales by viewModel.sales.collectAsStateWithLifecycle()
    val customerPayments by viewModel.customerPayments.collectAsStateWithLifecycle()

    // Navigation and selection state
    var currentFlow by remember { mutableStateOf(CustomerReportFlow.CUSTOMER_LIST) }
    var selectedCustomerId by remember { mutableStateOf<String?>(null) }
    var selectedBill by remember { mutableStateOf<SaleWithItems?>(null) }
    var selectedTab by remember { mutableStateOf(CustomerDetailTab.OVERVIEW) }

    // Filter states
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(CustomerStatusFilter.ALL) }
    var sortOrder by remember { mutableStateOf(CustomerSortOrder.HIGHEST_PURCHASES) }
    var dateFilter by remember { mutableStateOf(CustomerReportDateFilter.ALL_TIME) }
    var purchasesDateFilter by remember { mutableStateOf(CustomerReportDateFilter.ALL_TIME) }

    // Intercept Back Press to navigate up the hierarchy
    BackHandler {
        when (currentFlow) {
            CustomerReportFlow.CANONICAL_BILL_DETAILS -> {
                selectedBill = null
                currentFlow = CustomerReportFlow.CUSTOMER_DETAIL
            }
            CustomerReportFlow.RECEIVE_PAYMENT -> {
                currentFlow = CustomerReportFlow.CUSTOMER_DETAIL
            }
            CustomerReportFlow.CUSTOMER_DETAIL -> {
                currentFlow = CustomerReportFlow.CUSTOMER_LIST
            }
            CustomerReportFlow.CUSTOMER_LIST -> {
                onBack()
            }
        }
    }

    // Calculate customer list and summary KPIs
    val customerListItems = remember(
        allCustomers,
        allSales,
        customerPayments,
        dateFilter,
        statusFilter,
        searchQuery,
        sortOrder
    ) {
        CustomerReportCalculationEngine.calculateCustomerList(
            customers = allCustomers,
            sales = allSales,
            payments = customerPayments,
            dateFilter = dateFilter,
            statusFilter = statusFilter,
            searchQuery = searchQuery,
            sortOrder = sortOrder
        )
    }

    val summaryMetrics = remember(customerListItems) {
        CustomerReportCalculationEngine.calculateSummaryMetrics(customerListItems)
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (currentFlow) {
            CustomerReportFlow.CUSTOMER_LIST -> {
                CustomerListScreen(
                    items = customerListItems,
                    summary = summaryMetrics,
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    statusFilter = statusFilter,
                    onStatusFilterChange = { statusFilter = it },
                    sortOrder = sortOrder,
                    onSortOrderChange = { sortOrder = it },
                    dateFilter = dateFilter,
                    onDateFilterChange = { dateFilter = it },
                    onSelectCustomer = { custId ->
                        selectedCustomerId = custId
                        selectedTab = CustomerDetailTab.OVERVIEW
                        currentFlow = CustomerReportFlow.CUSTOMER_DETAIL
                    },
                    onAddCustomer = { newCust ->
                        viewModel.insertCustomer(newCust)
                    },
                    onBack = onBack,
                    currencySymbol = currency
                )
            }

            CustomerReportFlow.CUSTOMER_DETAIL -> {
                val custId = selectedCustomerId ?: ""
                val customerOverview = remember(custId, allCustomers, allSales, customerPayments) {
                    CustomerReportCalculationEngine.calculateCustomerOverview(
                        customerId = custId,
                        customers = allCustomers,
                        sales = allSales,
                        payments = customerPayments
                    )
                }

                val monthlyPurchases = remember(custId, allCustomers, allSales, purchasesDateFilter) {
                    CustomerReportCalculationEngine.calculateMonthlyPurchases(
                        customerId = custId,
                        customers = allCustomers,
                        sales = allSales,
                        dateFilter = purchasesDateFilter
                    )
                }

                val paymentsList = remember(custId, allCustomers, customerPayments) {
                    CustomerReportCalculationEngine.calculateCustomerPayments(
                        customerId = custId,
                        customers = allCustomers,
                        payments = customerPayments
                    )
                }

                val insightsData = remember(custId, allCustomers, allSales, customerPayments) {
                    CustomerReportCalculationEngine.calculateCustomerInsights(
                        customerId = custId,
                        customers = allCustomers,
                        sales = allSales,
                        payments = customerPayments
                    )
                }

                CustomerDetailScreen(
                    metrics = customerOverview,
                    purchases = monthlyPurchases,
                    payments = paymentsList,
                    insights = insightsData,
                    selectedTab = selectedTab,
                    onTabSelected = { selectedTab = it },
                    purchasesDateFilter = purchasesDateFilter,
                    onPurchasesDateFilterChange = { purchasesDateFilter = it },
                    onSelectBill = { billWithItems ->
                        selectedBill = billWithItems
                        currentFlow = CustomerReportFlow.CANONICAL_BILL_DETAILS
                    },
                    onReceivePayment = {
                        currentFlow = CustomerReportFlow.RECEIVE_PAYMENT
                    },
                    onUpdateCustomer = { updated ->
                        viewModel.insertCustomer(updated)
                    },
                    onBack = {
                        currentFlow = CustomerReportFlow.CUSTOMER_LIST
                    },
                    currencySymbol = currency
                )
            }

            CustomerReportFlow.CANONICAL_BILL_DETAILS -> {
                selectedBill?.let { bill ->
                    CanonicalBillDetailsScreen(
                        saleWithItems = bill,
                        currencySymbol = currency,
                        onBack = {
                            selectedBill = null
                            currentFlow = CustomerReportFlow.CUSTOMER_DETAIL
                        },
                        onReturnItems = { viewModel.openSaleForReturn(bill) },
                        onRefundPayment = { viewModel.openSaleForRefund(bill) },
                        onVoidBill = { viewModel.voidSale(bill.sale.id) }
                    )
                } ?: run {
                    currentFlow = CustomerReportFlow.CUSTOMER_DETAIL
                }
            }

            CustomerReportFlow.RECEIVE_PAYMENT -> {
                val custId = selectedCustomerId ?: ""
                val targetCustomer = allCustomers.firstOrNull { it.id == custId }
                    ?: CustomerEntity(id = custId, name = "Customer $custId")

                val ledger = remember(custId, allCustomers, allSales, customerPayments) {
                    CustomerLedgerEngine.calculateCustomerLedger(
                        customerId = custId,
                        customerName = targetCustomer.name,
                        customerMobile = targetCustomer.phone,
                        sales = allSales,
                        payments = customerPayments
                    )
                }

                ReceivePaymentScreen(
                    customerName = targetCustomer.displayName(),
                    customerId = targetCustomer.id,
                    customerMobile = targetCustomer.phone,
                    outstandingBalance = ledger.outstandingBalance,
                    creditBills = ledger.creditBills,
                    initialAmount = ledger.outstandingBalance,
                    configuredStaffName = viewModel.settings.value.cashierName.ifBlank { "Owner" },
                    currencySymbol = currency,
                    onOpenSpecificBills = { /* Specific bill selection */ },
                    onBack = {
                        currentFlow = CustomerReportFlow.CUSTOMER_DETAIL
                    },
                    onSubmitPayment = { amount, method, receivedBy, notes, refBill, allocType, allocJson, isAuto ->
                        viewModel.receiveCustomerPayment(
                            customerName = targetCustomer.name.ifBlank { targetCustomer.phone },
                            amount = amount,
                            paymentMethod = method,
                            receivedBy = receivedBy,
                            notes = notes,
                            referenceBill = refBill,
                            customerId = targetCustomer.id,
                            allocationType = allocType,
                            allocatedBillsJson = allocJson
                        ) { success, _, _ ->
                            if (success) {
                                currentFlow = CustomerReportFlow.CUSTOMER_DETAIL
                            }
                        }
                    }
                )
            }
        }
    }
}
