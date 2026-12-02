package com.example.ui.screens.reports.purchaseexpense

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.export.ExpensesExporter
import com.example.data.model.ExpenseDatePreset
import com.example.data.model.ExpensePaymentEntity
import com.example.data.model.ExpensePaymentMethod
import com.example.data.model.ExpensePaymentStatus
import com.example.data.model.ExpensePrimaryCategory
import com.example.data.model.PurchaseEntity
import com.example.data.model.VendorCreditActionType
import com.example.data.model.VendorCreditSummary
import com.example.data.model.VendorCreditTransactionEntity
import com.example.data.model.VendorSettlementPreview
import com.example.data.repository.InventoryCostingEngine
import com.example.ui.screens.reports.expenses.PosExpenseColors
import com.example.ui.viewmodel.PosViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private sealed interface PurchaseExpenseSubRoute {
    data object Overview : PurchaseExpenseSubRoute
    data class VendorDetail(val vendorId: String, val vendorName: String) : PurchaseExpenseSubRoute
}

private enum class InvoiceTab(val label: String) {
    ALL("All"),
    PAID("Paid"),
    DUE("Due")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseExpenseReportScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit
) {
    val purchases by viewModel.purchases.collectAsStateWithLifecycle()
    val expensePayments by viewModel.expensePayments.collectAsStateWithLifecycle()
    val vendors by viewModel.expenseVendors.collectAsStateWithLifecycle()
    val vendorCreditTransactions by viewModel.vendorCreditTransactions.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Sub-route navigation state
    var currentSubRoute by remember { mutableStateOf<PurchaseExpenseSubRoute>(PurchaseExpenseSubRoute.Overview) }

    // Date range filter state
    var selectedDatePreset by remember { mutableStateOf(ExpenseDatePreset.THIRTY_DAYS) }
    var startDateMillis by remember {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -30)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        mutableStateOf(cal.timeInMillis)
    }
    var endDateMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    // Bottom Sheet states
    var showDateFilterSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showBusinessSettingSheet by remember { mutableStateOf(false) }

    // Active Vendor In-Memory state for selection mode and sheets
    var isSelectionMode by remember { mutableStateOf(false) }
    val selectedInvoiceIds = remember { mutableStateListOf<Long>() }
    var showAllocatePaymentSheet by remember { mutableStateOf(false) }
    var showAllocationPreviewSheet by remember { mutableStateOf(false) }
    var showConfirmSettlementSheet by remember { mutableStateOf(false) }
    var showVendorCreditActionsSheet by remember { mutableStateOf(false) }
    var showVendorLedgerSheet by remember { mutableStateOf(false) }

    var settlementEnteredAmount by remember { mutableDoubleStateOf(0.0) }
    var settlementSelectedMethod by remember { mutableStateOf(ExpensePaymentMethod.BANK) }
    var settlementCreditUsedInput by remember { mutableDoubleStateOf(0.0) }
    var currentSettlementPreview by remember { mutableStateOf<VendorSettlementPreview?>(null) }
    var postSettlementSuccessMessage by remember { mutableStateOf<String?>(null) }

    // Filter purchases strictly to Purchase Invoice category or procurement
    val purchaseInvoices = remember(purchases, startDateMillis, endDateMillis) {
        purchases.filter { p ->
            !p.status.equals("CANCELLED", ignoreCase = true) &&
                (p.expenseCategory.isBlank() ||
                    p.expenseCategory.contains("Purchase", ignoreCase = true) ||
                    p.expenseCategory.contains("Inventory", ignoreCase = true) ||
                    p.productId > 0L ||
                    p.isRawMaterialPurchase) &&
                p.invoiceDate in startDateMillis..endDateMillis
        }
    }

    // All-time purchase invoices for vendor detail history
    val allVendorPurchaseInvoices = remember(purchases) {
        purchases.filter { p ->
            !p.status.equals("CANCELLED", ignoreCase = true) &&
                (p.expenseCategory.isBlank() ||
                    p.expenseCategory.contains("Purchase", ignoreCase = true) ||
                    p.expenseCategory.contains("Inventory", ignoreCase = true) ||
                    p.productId > 0L ||
                    p.isRawMaterialPurchase)
        }
    }

    // Compile period KPI metrics
    val periodTotalPurchase = purchaseInvoices.sumOf { it.totalAmount }
    val periodTotalPaid = purchaseInvoices.sumOf { it.paidAmount }
    val periodTotalDue = (periodTotalPurchase - periodTotalPaid).coerceAtLeast(0.0)

    // Build summaries for all distinct vendors
    val distinctVendorNames = remember(allVendorPurchaseInvoices, vendors) {
        val namesFromPurchases = allVendorPurchaseInvoices.map { it.supplierName.trim() }.filter { it.isNotBlank() }
        val namesFromVendors = vendors.map { it.name.trim() }.filter { it.isNotBlank() }
        (namesFromPurchases + namesFromVendors).distinctBy { it.lowercase(Locale.US) }
    }

    val vendorSummaries = remember(distinctVendorNames, allVendorPurchaseInvoices, vendorCreditTransactions) {
        distinctVendorNames.map { vName ->
            val vEntity = vendors.firstOrNull { it.name.equals(vName, ignoreCase = true) }
            val vId = vEntity?.id ?: "VEND-$vName"
            InventoryCostingEngine.buildVendorSummary(
                vendorId = vId,
                vendorName = vName,
                purchases = allVendorPurchaseInvoices,
                transactions = vendorCreditTransactions
            )
        }.sortedWith(
            compareByDescending<VendorCreditSummary> { it.totalDue }
                .thenByDescending { it.availableCredit }
                .thenByDescending { it.totalPurchases }
        )
    }

    val totalAvailableCreditAcrossVendors = remember(vendorSummaries) {
        vendorSummaries.sumOf { it.availableCredit }
    }

    val formattedDateRange = remember(startDateMillis, endDateMillis) {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.US)
        "${sdf.format(Date(startDateMillis))} - ${sdf.format(Date(endDateMillis))}"
    }

    // Date Presets handler
    fun applyPreset(preset: ExpenseDatePreset) {
        selectedDatePreset = preset
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        endDateMillis = cal.timeInMillis

        when (preset) {
            ExpenseDatePreset.TODAY -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                startDateMillis = cal.timeInMillis
            }
            ExpenseDatePreset.SEVEN_DAYS -> {
                cal.add(Calendar.DAY_OF_YEAR, -7)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                startDateMillis = cal.timeInMillis
            }
            ExpenseDatePreset.THIRTY_DAYS -> {
                cal.add(Calendar.DAY_OF_YEAR, -30)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                startDateMillis = cal.timeInMillis
            }
            ExpenseDatePreset.THIS_MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                startDateMillis = cal.timeInMillis
            }
            ExpenseDatePreset.CUSTOM -> {}
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("purchase_expense_root"),
        color = PosExpenseColors.PageBackground,
        contentColor = PosExpenseColors.TextPrimary
    ) {
        when (val route = currentSubRoute) {
            is PurchaseExpenseSubRoute.Overview -> {
                BackHandler(enabled = true) {
                    onBack()
                }

                var isFullViewMode by remember { mutableStateOf(false) }
                var vendorSearchQuery by remember { mutableStateOf("") }

                val filteredVendors = remember(vendorSummaries, vendorSearchQuery) {
                    if (vendorSearchQuery.isBlank()) vendorSummaries
                    else vendorSummaries.filter { it.vendorName.contains(vendorSearchQuery, ignoreCase = true) }
                }

                val displayedVendors = if (isFullViewMode || vendorSearchQuery.isNotBlank()) {
                    filteredVendors
                } else {
                    filteredVendors.take(3)
                }

                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("purchase_expense_overview_screen"),
                    containerColor = PosExpenseColors.PageBackground,
                    contentColor = PosExpenseColors.TextPrimary,
                    topBar = {
                        Surface(
                            color = Color.White,
                            contentColor = PosExpenseColors.TextPrimary,
                            shadowElevation = 1.dp
                        ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                IconButton(
                                    onClick = onBack,
                                    modifier = Modifier.testTag("purchase_expense_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back",
                                        tint = PosExpenseColors.TextPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Purchase Expense",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PosExpenseColors.TextPrimary
                                    )
                                    Text(
                                        text = "Vendor purchases and payments",
                                        fontSize = 12.sp,
                                        color = PosExpenseColors.TextMuted
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { showExportSheet = true },
                                    modifier = Modifier.testTag("purchase_expense_export_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FileDownload,
                                        contentDescription = "Export Report",
                                        tint = PosExpenseColors.IndigoPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            ) { padding ->
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(PosExpenseColors.PageBackground)
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Date Filter Pill
                    item {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, PosExpenseColors.CardBorder),
                            modifier = Modifier
                                .clickable { showDateFilterSheet = true }
                                .testTag("purchase_expense_date_filter_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = PosExpenseColors.IndigoPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = formattedDateRange,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = PosExpenseColors.TextPrimary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = PosExpenseColors.TextMuted
                                )
                            }
                        }
                    }

                    // Period Overview Card (A2)
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, PosExpenseColors.CardBorder),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth().testTag("period_overview_card")
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Period Overview",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PosExpenseColors.TextPrimary
                                    )
                                    Icon(
                                        imageVector = Icons.Default.TrendingUp,
                                        contentDescription = null,
                                        tint = PosExpenseColors.IndigoAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${settings.currencySymbol}%.2f".format(periodTotalPurchase),
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PosExpenseColors.TextPrimary
                                        )
                                        Text(
                                            text = "Total Purchase",
                                            fontSize = 12.sp,
                                            color = PosExpenseColors.TextMuted
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${settings.currencySymbol}%.2f".format(periodTotalPaid),
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PosExpenseColors.PaidGreen
                                        )
                                        Text(
                                            text = "Paid",
                                            fontSize = 12.sp,
                                            color = PosExpenseColors.TextMuted
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${settings.currencySymbol}%.2f".format(periodTotalDue),
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (periodTotalDue > 0.005) PosExpenseColors.DueRed else PosExpenseColors.TextPrimary
                                        )
                                        Text(
                                            text = "Outstanding",
                                            fontSize = 12.sp,
                                            color = PosExpenseColors.TextMuted
                                        )
                                    }
                                }

                                if (totalAvailableCreditAcrossVendors > 0.005) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFF0FDF4),
                                        border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.CreditCard,
                                                    contentDescription = null,
                                                    tint = Color(0xFF16A34A),
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Available Vendor Credit:",
                                                    fontSize = 12.sp,
                                                    color = Color(0xFF15803D),
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                            Text(
                                                text = "${settings.currencySymbol}%.2f".format(totalAvailableCreditAcrossVendors),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF16A34A)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Vendors Header & View All Toggle
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Vendors (${vendorSummaries.size})",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = PosExpenseColors.TextPrimary
                            )
                            TextButton(
                                onClick = { isFullViewMode = !isFullViewMode },
                                modifier = Modifier.testTag("toggle_view_all_vendors_button")
                            ) {
                                Text(
                                    text = if (isFullViewMode) "Compact View" else "View All",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PosExpenseColors.IndigoAccent
                                )
                            }
                        }
                    }

                    // Search field in Full View mode
                    if (isFullViewMode) {
                        item {
                            OutlinedTextField(
                                value = vendorSearchQuery,
                                onValueChange = { vendorSearchQuery = it },
                                placeholder = { Text("Search vendor by name...") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = null,
                                        tint = PosExpenseColors.TextMuted
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = Color.White,
                                    focusedBorderColor = PosExpenseColors.IndigoPrimary,
                                    unfocusedBorderColor = PosExpenseColors.CardBorder
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("vendor_search_field")
                            )
                        }
                    }

                    // Vendor Cards List
                    if (displayedVendors.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, PosExpenseColors.CardBorder),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "No vendor records found for this period",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = PosExpenseColors.TextMuted,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        items(displayedVendors, key = { it.vendorId + it.vendorName }) { vendor ->
                            VendorSummaryCard(
                                summary = vendor,
                                currency = settings.currencySymbol,
                                onClick = {
                                    currentSubRoute = PurchaseExpenseSubRoute.VendorDetail(
                                        vendorId = vendor.vendorId,
                                        vendorName = vendor.vendorName
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        is PurchaseExpenseSubRoute.VendorDetail -> {
            val vendorName = route.vendorName
            val vendorId = route.vendorId

            // Filter purchases and credit transactions for this vendor
            val vendorPurchases = remember(allVendorPurchaseInvoices, vendorId, vendorName) {
                allVendorPurchaseInvoices.filter {
                    it.vendorId == vendorId || it.supplierName.equals(vendorName, ignoreCase = true)
                }.sortedWith(compareByDescending<PurchaseEntity> { it.invoiceDate }.thenByDescending { it.id })
            }

            val vendorTxs = remember(vendorCreditTransactions, vendorId, vendorName) {
                vendorCreditTransactions.filter {
                    it.vendorId == vendorId || it.vendorName.equals(vendorName, ignoreCase = true)
                }
            }

            val vendorSummary = remember(vendorPurchases, vendorTxs, vendorId, vendorName) {
                InventoryCostingEngine.buildVendorSummary(
                    vendorId = vendorId,
                    vendorName = vendorName,
                    purchases = vendorPurchases,
                    transactions = vendorTxs
                )
            }

            var selectedTab by remember { mutableStateOf(InvoiceTab.ALL) }

            val filteredInvoices = remember(vendorPurchases, selectedTab) {
                when (selectedTab) {
                    InvoiceTab.ALL -> vendorPurchases
                    InvoiceTab.PAID -> vendorPurchases.filter { (it.totalAmount - it.paidAmount) <= 0.005 }
                    InvoiceTab.DUE -> vendorPurchases.filter { (it.totalAmount - it.paidAmount) > 0.005 }
                }
            }

            val pendingInvoices = remember(vendorPurchases) {
                vendorPurchases.filter { (it.totalAmount - it.paidAmount) > 0.005 }
            }

            val totalSelectedDue = remember(selectedInvoiceIds, vendorPurchases) {
                vendorPurchases.filter { selectedInvoiceIds.contains(it.id) }
                    .sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0.0) }
            }

            BackHandler(enabled = true) {
                if (isSelectionMode) {
                    isSelectionMode = false
                    selectedInvoiceIds.clear()
                } else {
                    currentSubRoute = PurchaseExpenseSubRoute.Overview
                }
            }

            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("vendor_detail_screen"),
                containerColor = PosExpenseColors.PageBackground,
                contentColor = PosExpenseColors.TextPrimary,
                topBar = {
                    Surface(
                        color = Color.White,
                        contentColor = PosExpenseColors.TextPrimary,
                        shadowElevation = 1.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                IconButton(
                                    onClick = {
                                        if (isSelectionMode) {
                                            isSelectionMode = false
                                            selectedInvoiceIds.clear()
                                        } else {
                                            currentSubRoute = PurchaseExpenseSubRoute.Overview
                                        }
                                    },
                                    modifier = Modifier.testTag("vendor_detail_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back",
                                        tint = PosExpenseColors.TextPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = vendorName,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PosExpenseColors.TextPrimary
                                    )
                                    Text(
                                        text = "${vendorPurchases.size} purchases",
                                        fontSize = 12.sp,
                                        color = PosExpenseColors.TextMuted
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { showVendorLedgerSheet = true },
                                    modifier = Modifier.testTag("vendor_ledger_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = "Settlement History & Ledger",
                                        tint = PosExpenseColors.IndigoPrimary
                                    )
                                }
                                IconButton(
                                    onClick = { showBusinessSettingSheet = true },
                                    modifier = Modifier.testTag("business_setting_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = "Business Settings",
                                        tint = PosExpenseColors.TextMuted
                                    )
                                }
                            }
                        }
                    }
                },
                bottomBar = {
                    if (isSelectionMode) {
                        Surface(
                            color = Color.White,
                            contentColor = PosExpenseColors.TextPrimary,
                            shadowElevation = 8.dp,
                            border = BorderStroke(1.dp, PosExpenseColors.CardBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${selectedInvoiceIds.size} item(s) selected",
                                        fontSize = 13.sp,
                                        color = PosExpenseColors.TextMuted
                                    )
                                    Text(
                                        text = "Total Selected Due: ${settings.currencySymbol}%.2f".format(totalSelectedDue),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PosExpenseColors.TextPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        settlementEnteredAmount = totalSelectedDue
                                        settlementCreditUsedInput = 0.0
                                        showAllocatePaymentSheet = true
                                    },
                                    enabled = selectedInvoiceIds.isNotEmpty() && totalSelectedDue > 0.005,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PosExpenseColors.IndigoPrimary),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mark_as_paid_button")
                                ) {
                                    Text(
                                        text = "Mark as Paid (${selectedInvoiceIds.size})",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            ) { padding ->
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(PosExpenseColors.PageBackground)
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Success Banner if post settlement
                    if (postSettlementSuccessMessage != null) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFDCFCE7),
                                border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
                                modifier = Modifier.fillMaxWidth().testTag("post_settlement_success_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = Color(0xFF16A34A),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = postSettlementSuccessMessage ?: "",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color(0xFF15803D)
                                        )
                                    }
                                    IconButton(
                                        onClick = { postSettlementSuccessMessage = null },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Dismiss",
                                            tint = Color(0xFF15803D),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Payment Overview Card (A6)
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, PosExpenseColors.CardBorder),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth().testTag("vendor_payment_overview_card")
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Payment Overview",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PosExpenseColors.TextPrimary
                                    )
                                    if (vendorSummary.availableCredit > 0.005) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color(0xFFD1FAE5),
                                            border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
                                            modifier = Modifier
                                                .clickable { showVendorCreditActionsSheet = true }
                                                .testTag("manage_credit_chip")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Credit: ${settings.currencySymbol}%.2f".format(vendorSummary.availableCredit),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF047857)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Icon(
                                                    imageVector = Icons.Default.KeyboardArrowRight,
                                                    contentDescription = null,
                                                    tint = Color(0xFF047857),
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${settings.currencySymbol}%.2f".format(vendorSummary.totalPurchases),
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PosExpenseColors.TextPrimary
                                        )
                                        Text(
                                            text = "Total Amount",
                                            fontSize = 12.sp,
                                            color = PosExpenseColors.TextMuted
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${settings.currencySymbol}%.2f".format(vendorSummary.totalPaid),
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PosExpenseColors.PaidGreen
                                        )
                                        Text(
                                            text = "Amount Paid",
                                            fontSize = 12.sp,
                                            color = PosExpenseColors.TextMuted
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${settings.currencySymbol}%.2f".format(vendorSummary.totalDue),
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (vendorSummary.totalDue > 0.005) PosExpenseColors.DueRed else PosExpenseColors.TextPrimary
                                        )
                                        Text(
                                            text = "Outstanding",
                                            fontSize = 12.sp,
                                            color = PosExpenseColors.TextMuted
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Payment Progress",
                                        fontSize = 12.sp,
                                        color = PosExpenseColors.TextMuted
                                    )
                                    Text(
                                        text = "${(vendorSummary.paymentProgress * 100).toInt()}%",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PosExpenseColors.TextPrimary
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                LinearProgressIndicator(
                                    progress = { vendorSummary.paymentProgress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = PosExpenseColors.PaidGreen,
                                    trackColor = PosExpenseColors.SubtleSurface
                                )

                                if (vendorSummary.totalDue > 0.005) {
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Button(
                                        onClick = {
                                            selectedInvoiceIds.clear()
                                            selectedInvoiceIds.addAll(pendingInvoices.map { it.id })
                                            settlementEnteredAmount = vendorSummary.totalDue
                                            settlementCreditUsedInput = if (settings.autoApplyVendorCredit) {
                                                vendorSummary.availableCredit.coerceAtMost(vendorSummary.totalDue)
                                            } else 0.0
                                            showAllocatePaymentSheet = true
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PosExpenseColors.IndigoSoftBg),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp)
                                            .testTag("settle_all_outstanding_button")
                                    ) {
                                        Text(
                                            text = "Settle All Outstanding (${settings.currencySymbol}%.2f)".format(vendorSummary.totalDue),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = PosExpenseColors.IndigoPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Purchase History Header & Selection Controls (B1 / B2)
                    item {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Purchase History",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PosExpenseColors.TextPrimary
                                    )
                                    Text(
                                        text = "View your purchase history below",
                                        fontSize = 12.sp,
                                        color = PosExpenseColors.TextMuted
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isSelectionMode) {
                                        TextButton(
                                            onClick = {
                                                selectedInvoiceIds.clear()
                                                selectedInvoiceIds.addAll(pendingInvoices.map { it.id })
                                            },
                                            modifier = Modifier.testTag("select_all_invoices_button")
                                        ) {
                                            Text("Select All", fontSize = 12.sp, color = PosExpenseColors.IndigoPrimary)
                                        }
                                        TextButton(
                                            onClick = { selectedInvoiceIds.clear() },
                                            modifier = Modifier.testTag("clear_selection_button")
                                        ) {
                                            Text("Clear", fontSize = 12.sp, color = PosExpenseColors.TextMuted)
                                        }
                                    } else {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.White,
                                            border = BorderStroke(1.dp, PosExpenseColors.CardBorder),
                                            modifier = Modifier
                                                .clickable { isSelectionMode = true }
                                                .testTag("enter_selection_mode_button")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp),
                                                    tint = PosExpenseColors.TextPrimary
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "Select",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = PosExpenseColors.TextPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Filter Tabs (All | Paid | Due)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                InvoiceTab.entries.forEach { tab ->
                                    val isSelected = selectedTab == tab
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { selectedTab = tab },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                fontSize = 13.sp,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                        },
                                        shape = RoundedCornerShape(20.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = PosExpenseColors.IndigoPrimary,
                                            selectedLabelColor = Color.White,
                                            containerColor = Color.White,
                                            labelColor = PosExpenseColors.TextSecondary
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = isSelected,
                                            borderColor = PosExpenseColors.CardBorder,
                                            selectedBorderColor = PosExpenseColors.IndigoPrimary
                                        ),
                                        modifier = Modifier.testTag("invoice_tab_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    // Invoices List
                    if (filteredInvoices.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, PosExpenseColors.CardBorder),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "No invoices found in this view",
                                        fontSize = 14.sp,
                                        color = PosExpenseColors.TextMuted
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredInvoices, key = { it.id }) { invoice ->
                            val remainingDue = (invoice.totalAmount - invoice.paidAmount).coerceAtLeast(0.0)
                            val isPaid = remainingDue <= 0.005
                            val isSelected = selectedInvoiceIds.contains(invoice.id)

                            VendorInvoiceRowCard(
                                invoice = invoice,
                                remainingDue = remainingDue,
                                isPaid = isPaid,
                                isSelectionMode = isSelectionMode,
                                isSelected = isSelected,
                                currency = settings.currencySymbol,
                                onToggleSelect = {
                                    if (isSelected) selectedInvoiceIds.remove(invoice.id)
                                    else selectedInvoiceIds.add(invoice.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // =========================================================================
    // MODAL BOTTOM SHEETS
    // =========================================================================

    // A3: Filter Dates Sheet
    if (showDateFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDateFilterSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("date_filter_sheet")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Filter Dates",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = PosExpenseColors.TextPrimary
                    )
                    IconButton(onClick = { showDateFilterSheet = false }) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Quick Range",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PosExpenseColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        ExpenseDatePreset.TODAY,
                        ExpenseDatePreset.SEVEN_DAYS,
                        ExpenseDatePreset.THIRTY_DAYS,
                        ExpenseDatePreset.THIS_MONTH
                    ).forEach { preset ->
                        FilterChip(
                            selected = selectedDatePreset == preset,
                            onClick = { applyPreset(preset) },
                            label = { Text(preset.label, fontSize = 12.sp) },
                            shape = RoundedCornerShape(8.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PosExpenseColors.IndigoSoftBg,
                                selectedLabelColor = PosExpenseColors.IndigoPrimary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Selected Date Range",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PosExpenseColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = PosExpenseColors.SubtleSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = formattedDateRange,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = PosExpenseColors.TextPrimary,
                        modifier = Modifier.padding(14.dp)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = { showDateFilterSheet = false },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PosExpenseColors.IndigoPrimary),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("apply_date_filter_button")
                ) {
                    Text("Apply", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // A4: Export Options Sheet
    if (showExportSheet) {
        ModalBottomSheet(
            onDismissRequest = { showExportSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("export_options_sheet")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Export Options",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = PosExpenseColors.TextPrimary
                    )
                    IconButton(onClick = { showExportSheet = false }) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                ExportActionItem(
                    title = "Export PDF",
                    subtitle = "Download purchase report as formatted PDF",
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    onClick = {
                        showExportSheet = false
                        coroutineScope.launch {
                            val dummyOverview = com.example.data.repository.ExpensesCalculationEngine.compileOverviewData(
                                allPurchases = purchaseInvoices,
                                allExpensePayments = expensePayments,
                                filterState = com.example.data.model.ExpenseFilterState(
                                    selectedCategory = ExpensePrimaryCategory.PURCHASE_INVOICE
                                )
                            )
                            val file = ExpensesExporter.generatePdfFile(context, dummyOverview, settings.storeName, settings.currencySymbol)
                            ExpensesExporter.shareFile(context, file, "application/pdf")
                        }
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))

                ExportActionItem(
                    title = "Export CSV",
                    subtitle = "Download report data as CSV spreadsheet",
                    icon = Icons.Default.FileDownload,
                    onClick = {
                        showExportSheet = false
                        coroutineScope.launch {
                            val dummyOverview = com.example.data.repository.ExpensesCalculationEngine.compileOverviewData(
                                allPurchases = purchaseInvoices,
                                allExpensePayments = expensePayments,
                                filterState = com.example.data.model.ExpenseFilterState(
                                    selectedCategory = ExpensePrimaryCategory.PURCHASE_INVOICE
                                )
                            )
                            val file = ExpensesExporter.generateCsvFile(context, dummyOverview, settings.storeName, settings.currencySymbol)
                            ExpensesExporter.shareFile(context, file, "text/csv")
                        }
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))

                ExportActionItem(
                    title = "Share Report",
                    subtitle = "Share summary via messaging apps or email",
                    icon = Icons.Default.Share,
                    onClick = {
                        showExportSheet = false
                        coroutineScope.launch {
                            val summaryText = buildString {
                                append("Purchase Expense Report - ${settings.storeName}\n")
                                append("Period: $formattedDateRange\n")
                                append("Total Purchase: ${settings.currencySymbol}%.2f\n".format(periodTotalPurchase))
                                append("Paid: ${settings.currencySymbol}%.2f\n".format(periodTotalPaid))
                                append("Outstanding Due: ${settings.currencySymbol}%.2f\n".format(periodTotalDue))
                                append("Total Available Vendor Credit: ${settings.currencySymbol}%.2f\n".format(totalAvailableCreditAcrossVendors))
                            }
                            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_SUBJECT, "Purchase Expense Summary")
                                putExtra(android.content.Intent.EXTRA_TEXT, summaryText)
                            }
                            context.startActivity(android.content.Intent.createChooser(intent, "Share Report Summary"))
                        }
                    }
                )

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    // A8: Business Setting Sheet
    if (showBusinessSettingSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBusinessSettingSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("business_setting_sheet")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Business Setting",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = PosExpenseColors.TextPrimary
                        )
                        Text(
                            text = "Manage business rules and preferences",
                            fontSize = 12.sp,
                            color = PosExpenseColors.TextMuted
                        )
                    }
                    IconButton(onClick = { showBusinessSettingSheet = false }) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CreditCard,
                        contentDescription = null,
                        tint = PosExpenseColors.IndigoPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Vendor Credit Application",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = PosExpenseColors.TextPrimary
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Choose how to apply available vendor credit when recording payments or settling dues.",
                    fontSize = 13.sp,
                    color = PosExpenseColors.TextMuted
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Radio 1: Automatically apply vendor credit
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (settings.autoApplyVendorCredit) PosExpenseColors.IndigoSoftBg else Color.White,
                    border = BorderStroke(
                        1.dp,
                        if (settings.autoApplyVendorCredit) PosExpenseColors.IndigoPrimary else PosExpenseColors.CardBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.setAutoApplyVendorCredit(true) }
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = settings.autoApplyVendorCredit,
                            onClick = { viewModel.setAutoApplyVendorCredit(true) },
                            colors = RadioButtonDefaults.colors(selectedColor = PosExpenseColors.IndigoPrimary)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Automatically apply vendor credit",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PosExpenseColors.TextPrimary
                            )
                            Text(
                                text = "Use available vendor credit to settle outstanding invoices automatically.",
                                fontSize = 12.sp,
                                color = PosExpenseColors.TextMuted
                            )
                        }
                    }
                }

                // Radio 2: Do not apply automatically
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (!settings.autoApplyVendorCredit) PosExpenseColors.IndigoSoftBg else Color.White,
                    border = BorderStroke(
                        1.dp,
                        if (!settings.autoApplyVendorCredit) PosExpenseColors.IndigoPrimary else PosExpenseColors.CardBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.setAutoApplyVendorCredit(false) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = !settings.autoApplyVendorCredit,
                            onClick = { viewModel.setAutoApplyVendorCredit(false) },
                            colors = RadioButtonDefaults.colors(selectedColor = PosExpenseColors.IndigoPrimary)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Do not apply automatically",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PosExpenseColors.TextPrimary
                            )
                            Text(
                                text = "Keep vendor credit as a balance and apply manually when needed.",
                                fontSize = 12.sp,
                                color = PosExpenseColors.TextMuted
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFF1F5F9),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = PosExpenseColors.IndigoAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Payment allocation order: Oldest outstanding invoice first.",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = PosExpenseColors.TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    // B4: Allocate Payment Sheet
    if (showAllocatePaymentSheet) {
        val currentVendor = (currentSubRoute as? PurchaseExpenseSubRoute.VendorDetail)
        val vendorName = currentVendor?.vendorName ?: ""
        val vendorId = currentVendor?.vendorId ?: ""
        var paymentAmountText by remember { mutableStateOf("%.2f".format(settlementEnteredAmount)) }

        ModalBottomSheet(
            onDismissRequest = { showAllocatePaymentSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("allocate_payment_sheet")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Allocate Payment",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = PosExpenseColors.TextPrimary
                    )
                    IconButton(onClick = { showAllocatePaymentSheet = false }) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Payment Amount *",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PosExpenseColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = paymentAmountText,
                    onValueChange = { paymentAmountText = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    prefix = { Text(settings.currencySymbol) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PosExpenseColors.IndigoPrimary,
                        unfocusedBorderColor = PosExpenseColors.CardBorder
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("settlement_payment_amount_input")
                )

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PosExpenseColors.IndigoSoftBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = PosExpenseColors.IndigoPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Funds are distributed to pending purchases using the approved rule: Oldest outstanding invoice first.",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = PosExpenseColors.IndigoPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showAllocatePaymentSheet = false },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val parsed = paymentAmountText.toDoubleOrNull() ?: 0.0
                            if (parsed > 0.0) {
                                settlementEnteredAmount = parsed
                                val targetInvoices = allVendorPurchaseInvoices.filter {
                                    (it.vendorId == vendorId || it.supplierName.equals(vendorName, ignoreCase = true)) &&
                                        (selectedInvoiceIds.isEmpty() || selectedInvoiceIds.contains(it.id)) &&
                                        (it.totalAmount - it.paidAmount) > 0.005
                                }
                                currentSettlementPreview = InventoryCostingEngine.computeSettlementAllocation(
                                    vendorId = vendorId,
                                    vendorName = vendorName,
                                    pendingInvoices = targetInvoices,
                                    paymentAmount = parsed,
                                    vendorCreditUsed = settlementCreditUsedInput
                                )
                                showAllocatePaymentSheet = false
                                showAllocationPreviewSheet = true
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PosExpenseColors.IndigoPrimary),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("allocate_payment_continue_button")
                    ) {
                        Text("Continue", fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // B5: Allocation Preview Sheet
    if (showAllocationPreviewSheet && currentSettlementPreview != null) {
        val preview = currentSettlementPreview!!

        ModalBottomSheet(
            onDismissRequest = { showAllocationPreviewSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("allocation_preview_sheet")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Allocation Preview",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = PosExpenseColors.TextPrimary
                    )
                    IconButton(onClick = { showAllocationPreviewSheet = false }) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Text(
                    text = "The amount will be allocated to pending purchases in oldest outstanding invoice first order.",
                    fontSize = 12.sp,
                    color = PosExpenseColors.TextMuted
                )

                Spacer(modifier = Modifier.height(14.dp))

                preview.allocations.forEachIndexed { index, alloc ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, PosExpenseColors.CardBorder),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = PosExpenseColors.IndigoSoftBg,
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "${index + 1}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PosExpenseColors.IndigoPrimary
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "${alloc.invoiceNumber} (${settings.currencySymbol}%.2f)".format(alloc.totalAmount),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PosExpenseColors.TextPrimary
                                    )
                                    Text(
                                        text = "Due: ${settings.currencySymbol}%.2f".format(alloc.currentDue),
                                        fontSize = 12.sp,
                                        color = PosExpenseColors.DueRed
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Allocate",
                                    fontSize = 11.sp,
                                    color = PosExpenseColors.TextMuted
                                )
                                Text(
                                    text = "${settings.currencySymbol}%.2f".format(alloc.allocatedAmount),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PosExpenseColors.PaidGreen
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PosExpenseColors.SubtleSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Entered Amount", fontSize = 12.sp, color = PosExpenseColors.TextMuted)
                            Text("${settings.currencySymbol}%.2f".format(preview.paymentAmount), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Allocated Amount", fontSize = 12.sp, color = PosExpenseColors.TextMuted)
                            Text("${settings.currencySymbol}%.2f".format(preview.totalApplied), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PosExpenseColors.PaidGreen)
                        }
                        if (preview.unallocatedRemaining > 0.005) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Remaining (Becomes Vendor Credit)", fontSize = 12.sp, color = Color(0xFF15803D))
                                Text("${settings.currencySymbol}%.2f".format(preview.unallocatedRemaining), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF16A34A))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showAllocationPreviewSheet = false },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            showAllocationPreviewSheet = false
                            showConfirmSettlementSheet = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PosExpenseColors.IndigoPrimary),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("apply_allocation_button")
                    ) {
                        Text("Apply Allocation", fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // B6: Confirm Settlement Sheet
    if (showConfirmSettlementSheet && currentSettlementPreview != null) {
        val preview = currentSettlementPreview!!
        val currentVendor = (currentSubRoute as? PurchaseExpenseSubRoute.VendorDetail)
        val vendorName = currentVendor?.vendorName ?: ""
        val vendorId = currentVendor?.vendorId ?: ""

        val vendorSummary = vendorSummaries.firstOrNull { it.vendorName.equals(vendorName, ignoreCase = true) }
        val maxAvailableCredit = vendorSummary?.availableCredit ?: 0.0

        var creditUsedInputText by remember { mutableStateOf(if (settlementCreditUsedInput > 0.0) "%.2f".format(settlementCreditUsedInput) else "0.00") }

        ModalBottomSheet(
            onDismissRequest = { showConfirmSettlementSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("confirm_settlement_sheet")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Confirm Settlement",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = PosExpenseColors.TextPrimary
                    )
                    IconButton(onClick = { showConfirmSettlementSheet = false }) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "${preview.allocations.count { it.allocatedAmount > 0.005 }}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = PosExpenseColors.TextPrimary
                        )
                        Text("Invoices Selected", fontSize = 12.sp, color = PosExpenseColors.TextMuted)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${settings.currencySymbol}%.2f".format(preview.totalApplied),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = PosExpenseColors.PaidGreen
                        )
                        Text("Allocated Settlement Amount", fontSize = 12.sp, color = PosExpenseColors.TextMuted)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text("Payment Method *", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PosExpenseColors.TextSecondary)
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExpensePaymentMethod.entries.forEach { method ->
                        val isSelected = settlementSelectedMethod == method
                        FilterChip(
                            selected = isSelected,
                            onClick = { settlementSelectedMethod = method },
                            label = { Text(method.displayName, fontSize = 12.sp) },
                            shape = RoundedCornerShape(8.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PosExpenseColors.IndigoSoftBg,
                                selectedLabelColor = PosExpenseColors.IndigoPrimary
                            )
                        )
                    }
                }

                if (maxAvailableCredit > 0.005) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Vendor Credit Used (Optional - Available: ${settings.currencySymbol}%.2f)".format(maxAvailableCredit),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF15803D)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = creditUsedInputText,
                        onValueChange = { creditUsedInputText = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        prefix = { Text(settings.currencySymbol) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF16A34A),
                            unfocusedBorderColor = Color(0xFFBBF7D0)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("settlement_credit_used_input")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PosExpenseColors.IndigoSoftBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = PosExpenseColors.IndigoPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "This will record a settlement of ${settings.currencySymbol}%.2f against ${preview.allocations.count { it.allocatedAmount > 0.005 }} purchase invoice(s).".format(preview.totalApplied),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = PosExpenseColors.IndigoPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showConfirmSettlementSheet = false },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val creditToUse = creditUsedInputText.toDoubleOrNull()?.coerceIn(0.0, maxAvailableCredit) ?: 0.0
                            viewModel.recordVendorSettlement(
                                vendorId = vendorId,
                                vendorName = vendorName,
                                selectedInvoiceIds = selectedInvoiceIds.toList(),
                                paymentAmount = preview.paymentAmount,
                                paymentMethod = settlementSelectedMethod.displayName,
                                settlementDateMillis = System.currentTimeMillis(),
                                vendorCreditUsed = creditToUse,
                                notes = "Batch settlement for $vendorName"
                            ) { success, _, msg ->
                                if (success) {
                                    postSettlementSuccessMessage = "Payment of ${settings.currencySymbol}%.2f recorded successfully.".format(preview.paymentAmount)
                                    showConfirmSettlementSheet = false
                                    isSelectionMode = false
                                    selectedInvoiceIds.clear()
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PosExpenseColors.IndigoPrimary),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("confirm_settlement_confirm_button")
                    ) {
                        Text("Confirm", fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // C7: Vendor Credit Actions Sheet
    if (showVendorCreditActionsSheet) {
        val currentVendor = (currentSubRoute as? PurchaseExpenseSubRoute.VendorDetail)
        val vendorName = currentVendor?.vendorName ?: ""
        val vendorId = currentVendor?.vendorId ?: ""
        val summary = vendorSummaries.firstOrNull { it.vendorName.equals(vendorName, ignoreCase = true) }
        val availCredit = summary?.availableCredit ?: 0.0

        var selectedCreditAction by remember { mutableStateOf(1) } // 1: Apply to next, 2: Keep, 3: Refund
        var refundAmountText by remember { mutableStateOf("%.2f".format(availCredit)) }

        ModalBottomSheet(
            onDismissRequest = { showVendorCreditActionsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("vendor_credit_actions_sheet")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Vendor Credit",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = PosExpenseColors.TextPrimary
                        )
                        Text(
                            text = vendorName,
                            fontSize = 13.sp,
                            color = PosExpenseColors.IndigoPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(onClick = { showVendorCreditActionsSheet = false }) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFF0FDF4),
                    border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Available Credit", fontSize = 12.sp, color = Color(0xFF15803D))
                            Text(
                                text = "${settings.currencySymbol}%.2f".format(availCredit),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF16A34A)
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Net Position", fontSize = 12.sp, color = PosExpenseColors.TextMuted)
                            Text(
                                text = if (availCredit > 0.005) "Credit Available" else "Settled",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (availCredit > 0.005) Color(0xFF16A34A) else PosExpenseColors.TextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text("Credit Actions", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = PosExpenseColors.TextPrimary)
                Spacer(modifier = Modifier.height(10.dp))

                // Action 1: Apply to next purchase
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selectedCreditAction == 1) PosExpenseColors.IndigoSoftBg else Color.White,
                    border = BorderStroke(1.dp, if (selectedCreditAction == 1) PosExpenseColors.IndigoPrimary else PosExpenseColors.CardBorder),
                    modifier = Modifier.fillMaxWidth().clickable { selectedCreditAction = 1 }.padding(bottom = 8.dp)
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selectedCreditAction == 1, onClick = { selectedCreditAction = 1 })
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Apply to next purchase", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("Automatically use credit on your next purchase from this vendor", fontSize = 11.sp, color = PosExpenseColors.TextMuted)
                        }
                    }
                }

                // Action 2: Keep as vendor credit
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selectedCreditAction == 2) PosExpenseColors.IndigoSoftBg else Color.White,
                    border = BorderStroke(1.dp, if (selectedCreditAction == 2) PosExpenseColors.IndigoPrimary else PosExpenseColors.CardBorder),
                    modifier = Modifier.fillMaxWidth().clickable { selectedCreditAction = 2 }.padding(bottom = 8.dp)
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selectedCreditAction == 2, onClick = { selectedCreditAction = 2 })
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Keep as vendor credit", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("Keep as available credit balance for future purchases", fontSize = 11.sp, color = PosExpenseColors.TextMuted)
                        }
                    }
                }

                // Action 3: Request refund / Record refund received
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selectedCreditAction == 3) PosExpenseColors.IndigoSoftBg else Color.White,
                    border = BorderStroke(1.dp, if (selectedCreditAction == 3) PosExpenseColors.IndigoPrimary else PosExpenseColors.CardBorder),
                    modifier = Modifier.fillMaxWidth().clickable { selectedCreditAction = 3 }
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selectedCreditAction == 3, onClick = { selectedCreditAction = 3 })
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Request refund / Record refund received", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("Record actual cash/bank refund received from vendor", fontSize = 11.sp, color = PosExpenseColors.TextMuted)
                        }
                    }
                }

                if (selectedCreditAction == 3 && availCredit > 0.005) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = refundAmountText,
                        onValueChange = { refundAmountText = it },
                        label = { Text("Refund Amount Received") },
                        prefix = { Text(settings.currencySymbol) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("refund_amount_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val refundAmt = refundAmountText.toDoubleOrNull()?.coerceIn(0.0, availCredit) ?: 0.0
                            if (refundAmt > 0.005) {
                                viewModel.recordVendorCreditAction(
                                    vendorId = vendorId,
                                    vendorName = vendorName,
                                    amount = refundAmt,
                                    transactionType = VendorCreditActionType.REFUND_RECEIVED,
                                    notes = "Refund received from vendor $vendorName"
                                ) { success, _ ->
                                    if (success) {
                                        showVendorCreditActionsSheet = false
                                    }
                                }
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PosExpenseColors.IndigoPrimary),
                        modifier = Modifier.fillMaxWidth().height(44.dp).testTag("record_refund_received_button")
                    ) {
                        Text("Record Refund Received", fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    // B8 / C8: Vendor Ledger Sheet
    if (showVendorLedgerSheet) {
        val currentVendor = (currentSubRoute as? PurchaseExpenseSubRoute.VendorDetail)
        val vendorName = currentVendor?.vendorName ?: ""
        val vendorId = currentVendor?.vendorId ?: ""

        val vendorPurchases = remember(allVendorPurchaseInvoices, vendorId, vendorName) {
            allVendorPurchaseInvoices.filter {
                it.vendorId == vendorId || it.supplierName.equals(vendorName, ignoreCase = true)
            }
        }

        val vendorPayments = remember(expensePayments, vendorPurchases) {
            val purchaseIds = vendorPurchases.map { it.id }.toSet()
            expensePayments.filter { purchaseIds.contains(it.expenseId) && !it.isReversed }
        }

        val vendorTxs = remember(vendorCreditTransactions, vendorId, vendorName) {
            vendorCreditTransactions.filter {
                it.vendorId == vendorId || it.vendorName.equals(vendorName, ignoreCase = true)
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showVendorLedgerSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("vendor_ledger_sheet")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Vendor Ledger",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = PosExpenseColors.TextPrimary
                        )
                        Text(
                            text = "$vendorName - Transaction history and balance",
                            fontSize = 12.sp,
                            color = PosExpenseColors.TextMuted
                        )
                    }
                    IconButton(onClick = { showVendorLedgerSheet = false }) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(vendorPurchases, key = { "PURCH_${it.id}" }) { p ->
                        LedgerItemRow(
                            title = "Purchase Created (${p.purchaseNumber})",
                            subtitle = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(p.invoiceDate)),
                            amount = "+${settings.currencySymbol}%.2f".format(p.totalAmount),
                            amountColor = PosExpenseColors.TextPrimary,
                            badge = "PURCHASE",
                            badgeBg = PosExpenseColors.IndigoSoftBg,
                            badgeColor = PosExpenseColors.IndigoPrimary
                        )
                    }

                    items(vendorPayments, key = { "PAY_${it.id}" }) { pay ->
                        LedgerItemRow(
                            title = "Payment Recorded (${pay.paymentNumber})",
                            subtitle = "${pay.paymentMethod} • ${SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(pay.paymentDate))}",
                            amount = "-${settings.currencySymbol}%.2f".format(pay.amount),
                            amountColor = PosExpenseColors.PaidGreen,
                            badge = "PAID",
                            badgeBg = Color(0xFFDCFCE7),
                            badgeColor = Color(0xFF16A34A)
                        )
                    }

                    items(vendorTxs, key = { "TX_${it.id}" }) { tx ->
                        val isPositive = tx.transactionType == VendorCreditActionType.CREATED_EXCESS_PAYMENT
                        LedgerItemRow(
                            title = when (tx.transactionType) {
                                VendorCreditActionType.CREATED_EXCESS_PAYMENT -> "Extra Payment (Created Credit)"
                                VendorCreditActionType.APPLIED_TO_INVOICE -> "Credit Applied to Invoice"
                                VendorCreditActionType.REFUND_REQUESTED -> "Refund Requested"
                                VendorCreditActionType.REFUND_RECEIVED -> "Refund Received"
                                else -> tx.transactionType
                            },
                            subtitle = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(tx.timestamp)),
                            amount = "${if (isPositive) "+" else "-"}${settings.currencySymbol}%.2f".format(tx.amount),
                            amountColor = if (isPositive) Color(0xFF16A34A) else PosExpenseColors.TextSecondary,
                            badge = when (tx.transactionType) {
                                VendorCreditActionType.CREATED_EXCESS_PAYMENT -> "CREDIT"
                                VendorCreditActionType.APPLIED_TO_INVOICE -> "APPLIED"
                                VendorCreditActionType.REFUND_RECEIVED -> "REFUNDED"
                                else -> "INFO"
                            },
                            badgeBg = Color(0xFFF1F5F9),
                            badgeColor = PosExpenseColors.TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
    }
}

@Composable
private fun VendorSummaryCard(
    summary: VendorCreditSummary,
    currency: String,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, PosExpenseColors.CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("vendor_card_${summary.vendorName.replace(" ", "_")}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = summary.vendorName,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = PosExpenseColors.TextPrimary
                )

                if (summary.totalDue > 0.005) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFFEF3C7)
                    ) {
                        Text(
                            text = "PENDING",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFD97706),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                } else if (summary.availableCredit > 0.005) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFD1FAE5)
                    ) {
                        Text(
                            text = "CREDIT AVAILABLE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF047857),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFDCFCE7)
                    ) {
                        Text(
                            text = "PAID",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF16A34A),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (summary.totalPurchases > 0.005) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${(summary.paymentProgress * 100).toInt()}% paid",
                        fontSize = 12.sp,
                        color = PosExpenseColors.TextMuted
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowRight,
                        contentDescription = null,
                        tint = PosExpenseColors.TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                LinearProgressIndicator(
                    progress = { summary.paymentProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = PosExpenseColors.PaidGreen,
                    trackColor = PosExpenseColors.SubtleSurface
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Total: $currency%.2f".format(summary.totalPurchases), fontSize = 12.sp, color = PosExpenseColors.TextSecondary)
                    Text("Paid: $currency%.2f".format(summary.totalPaid), fontSize = 12.sp, color = PosExpenseColors.PaidGreen, fontWeight = FontWeight.Medium)
                    Text("Due: $currency%.2f".format(summary.totalDue), fontSize = 12.sp, color = if (summary.totalDue > 0.005) PosExpenseColors.DueRed else PosExpenseColors.TextSecondary, fontWeight = FontWeight.Bold)
                }
            }

            if (summary.availableCredit > 0.005) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Credit Available: $currency%.2f".format(summary.availableCredit),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF16A34A)
                )
            }
        }
    }
}

@Composable
private fun VendorInvoiceRowCard(
    invoice: PurchaseEntity,
    remainingDue: Double,
    isPaid: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    currency: String,
    onToggleSelect: () -> Unit
) {
    val sdf = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(
            1.dp,
            if (isSelected) PosExpenseColors.IndigoPrimary else PosExpenseColors.CardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                if (isSelectionMode && !isPaid) {
                    onToggleSelect()
                }
            }
            .testTag("invoice_row_${invoice.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { if (!isPaid) onToggleSelect() },
                    enabled = !isPaid,
                    colors = CheckboxDefaults.colors(checkedColor = PosExpenseColors.IndigoPrimary)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }

            Surface(
                shape = CircleShape,
                color = if (isPaid) Color(0xFFDCFCE7) else Color(0xFFFEF3C7),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPaid) Icons.Default.CheckCircle else Icons.Default.Payments,
                        contentDescription = null,
                        tint = if (isPaid) Color(0xFF16A34A) else Color(0xFFD97706),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = sdf.format(Date(invoice.invoiceDate)),
                    fontSize = 12.sp,
                    color = PosExpenseColors.TextMuted
                )
                Text(
                    text = "$currency%.2f".format(invoice.totalAmount),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PosExpenseColors.TextPrimary
                )
                if (!isPaid) {
                    Text(
                        text = "Due: $currency%.2f".format(remainingDue),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PosExpenseColors.DueRed
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (isPaid) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)
            ) {
                Text(
                    text = if (isPaid) "PAID" else "PENDING",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isPaid) Color(0xFF16A34A) else Color(0xFFDC2626),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun ExportActionItem(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, PosExpenseColors.CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = PosExpenseColors.IndigoSoftBg,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(imageVector = icon, contentDescription = null, tint = PosExpenseColors.IndigoPrimary, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PosExpenseColors.TextPrimary)
                Text(text = subtitle, fontSize = 12.sp, color = PosExpenseColors.TextMuted)
            }
            Icon(imageVector = Icons.Default.KeyboardArrowRight, contentDescription = null, tint = PosExpenseColors.TextMuted)
        }
    }
}

@Composable
private fun LedgerItemRow(
    title: String,
    subtitle: String,
    amount: String,
    amountColor: Color,
    badge: String,
    badgeBg: Color,
    badgeColor: Color
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, PosExpenseColors.CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PosExpenseColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(shape = RoundedCornerShape(4.dp), color = badgeBg) {
                        Text(
                            text = badge,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = PosExpenseColors.TextMuted
                )
            }
            Text(
                text = amount,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = amountColor
            )
        }
    }
}
