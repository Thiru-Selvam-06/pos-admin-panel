package com.example.ui.screens.reports.customer

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CustomerEntity
import com.example.data.util.CurrencyFormatter
import java.util.Locale

// Design Tokens for Customer Report
val CustomerPrimaryIndigo = Color(0xFF4F46E5)
val CustomerPrimaryDark = Color(0xFF3730A3)
val CustomerPaleIndigoBg = Color(0xFFEEF2FF)
val CustomerPageBg = Color(0xFFF8FAFC)
val CustomerCardBg = Color(0xFFFFFFFF)
val CustomerBorderColor = Color(0xFFE2E8F0)
val CustomerTextPrimary = Color(0xFF0F172A)
val CustomerTextMuted = Color(0xFF64748B)

val CustomerSuccessGreen = Color(0xFF10B981)
val CustomerSuccessGreenBg = Color(0xFFECFDF5)
val CustomerWarningAmber = Color(0xFFF59E0B)
val CustomerWarningAmberBg = Color(0xFFFFFBEB)
val CustomerAlertRed = Color(0xFFEF4444)
val CustomerAlertRedBg = Color(0xFFFEF2F2)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerListScreen(
    items: List<CustomerReportListItem>,
    summary: CustomerReportSummary,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    statusFilter: CustomerStatusFilter,
    onStatusFilterChange: (CustomerStatusFilter) -> Unit,
    sortOrder: CustomerSortOrder,
    onSortOrderChange: (CustomerSortOrder) -> Unit,
    dateFilter: CustomerReportDateFilter,
    onDateFilterChange: (CustomerReportDateFilter) -> Unit,
    onSelectCustomer: (String) -> Unit,
    onAddCustomer: (CustomerEntity) -> Unit,
    onBack: () -> Unit,
    currencySymbol: String = "₹",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    BackHandler {
        onBack()
    }

    var showSortMenu by remember { mutableStateOf(false) }
    var showDateMenu by remember { mutableStateOf(false) }
    var showAdvancedFilters by remember { mutableStateOf(false) }
    var showAddCustomerDialog by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }

    // Counts for status chips
    val allCount = remember(items) { items.size }
    val clearedCount = remember(items) { items.count { it.isCleared } }
    val outstandingCount = remember(items) { items.count { !it.isCleared } }
    val creditCount = remember(items) { items.count { it.hasCreditHistory } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CustomerPageBg)
            .testTag("customer_report_list_screen")
    ) {
        // 1. TOP APP BAR
        Surface(
            color = CustomerCardBg,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("btn_customer_report_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = CustomerTextPrimary
                        )
                    }
                    Column(modifier = Modifier.padding(start = 4.dp)) {
                        Text(
                            text = "Customers",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = CustomerTextPrimary
                        )
                        Text(
                            text = "Customer Report",
                            fontSize = 12.sp,
                            color = CustomerTextMuted
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Add Customer Button
                    IconButton(
                        onClick = { showAddCustomerDialog = true },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(CustomerPaleIndigoBg)
                            .testTag("btn_add_customer")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonAdd,
                            contentDescription = "Add Customer",
                            tint = CustomerPrimaryIndigo,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Export Report Button
                    IconButton(
                        onClick = { showExportSheet = true },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(CustomerPaleIndigoBg)
                            .testTag("btn_export_customer_report")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileDownload,
                            contentDescription = "Export Report",
                            tint = CustomerPrimaryIndigo,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { Spacer(modifier = Modifier.height(2.dp)) }

            // 2. SEARCH BAR
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_customer_search"),
                    placeholder = {
                        Text(
                            "Search customer name or mobile...",
                            color = CustomerTextMuted,
                            fontSize = 14.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = CustomerTextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear search",
                                    tint = CustomerTextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = CustomerCardBg,
                        unfocusedContainerColor = CustomerCardBg,
                        focusedBorderColor = CustomerPrimaryIndigo,
                        unfocusedBorderColor = CustomerBorderColor
                    )
                )
            }

            // 3. COMPACT FILTER ROW (Sort, Date, Advanced Filter)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Sort Dropdown Button
                    Box(modifier = Modifier.weight(1f)) {
                        FilterDropdownChip(
                            label = "Sort: ${sortOrder.displayName}",
                            icon = Icons.Default.KeyboardArrowDown,
                            onClick = { showSortMenu = true },
                            modifier = Modifier.fillMaxWidth().testTag("chip_sort_dropdown")
                        )
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            CustomerSortOrder.values().forEach { order ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            order.displayName,
                                            fontWeight = if (order == sortOrder) FontWeight.Bold else FontWeight.Normal,
                                            color = if (order == sortOrder) CustomerPrimaryIndigo else CustomerTextPrimary
                                        )
                                    },
                                    onClick = {
                                        onSortOrderChange(order)
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // Date Dropdown Button
                    Box(modifier = Modifier.weight(1f)) {
                        FilterDropdownChip(
                            label = "Date: ${dateFilter.displayName}",
                            icon = Icons.Default.KeyboardArrowDown,
                            onClick = { showDateMenu = true },
                            modifier = Modifier.fillMaxWidth().testTag("chip_date_dropdown")
                        )
                        DropdownMenu(
                            expanded = showDateMenu,
                            onDismissRequest = { showDateMenu = false }
                        ) {
                            CustomerReportDateFilter.values().forEach { dFilter ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            dFilter.displayName,
                                            fontWeight = if (dFilter == dateFilter) FontWeight.Bold else FontWeight.Normal,
                                            color = if (dFilter == dateFilter) CustomerPrimaryIndigo else CustomerTextPrimary
                                        )
                                    },
                                    onClick = {
                                        onDateFilterChange(dFilter)
                                        showDateMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // Advanced Filter Button
                    IconButton(
                        onClick = { showAdvancedFilters = true },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CustomerCardBg)
                            .testTag("btn_advanced_filters")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = "Advanced Filters",
                            tint = CustomerPrimaryIndigo,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // 4. STATUS QUICK FILTER CHIPS (All, Cleared, Outstanding, Credit)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusQuickChip(
                        title = "All ($allCount)",
                        isSelected = statusFilter == CustomerStatusFilter.ALL,
                        onClick = { onStatusFilterChange(CustomerStatusFilter.ALL) },
                        testTag = "chip_status_all"
                    )
                    StatusQuickChip(
                        title = "Cleared ($clearedCount)",
                        isSelected = statusFilter == CustomerStatusFilter.CLEARED,
                        onClick = { onStatusFilterChange(CustomerStatusFilter.CLEARED) },
                        testTag = "chip_status_cleared"
                    )
                    StatusQuickChip(
                        title = "Outstanding ($outstandingCount)",
                        isSelected = statusFilter == CustomerStatusFilter.OUTSTANDING,
                        onClick = { onStatusFilterChange(CustomerStatusFilter.OUTSTANDING) },
                        testTag = "chip_status_outstanding"
                    )
                    StatusQuickChip(
                        title = "Credit ($creditCount)",
                        isSelected = statusFilter == CustomerStatusFilter.CREDIT,
                        onClick = { onStatusFilterChange(CustomerStatusFilter.CREDIT) },
                        testTag = "chip_status_credit"
                    )
                }
            }

            // 5. SUMMARY KPI SECTION (Compact cards matching reference layout)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Card 1: Total Customers
                    SummaryKpiCard(
                        title = "Customers",
                        value = "${summary.totalCustomers}",
                        icon = Icons.Outlined.People,
                        iconBg = CustomerPaleIndigoBg,
                        iconTint = CustomerPrimaryIndigo,
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_total_customers"
                    )

                    // Card 2: Total Purchases
                    SummaryKpiCard(
                        title = "Total Purchases",
                        value = "₹${formatAmountCompact(summary.totalPurchases)}",
                        icon = Icons.Outlined.ReceiptLong,
                        iconBg = CustomerSuccessGreenBg,
                        iconTint = CustomerSuccessGreen,
                        modifier = Modifier.weight(1.3f),
                        testTag = "kpi_total_purchases"
                    )

                    // Card 3: Total Pending / Outstanding
                    SummaryKpiCard(
                        title = "Total Pending",
                        value = "₹${formatAmountCompact(summary.outstandingAmount)}",
                        icon = Icons.Default.Warning,
                        iconBg = if (summary.outstandingAmount > 0) CustomerAlertRedBg else CustomerSuccessGreenBg,
                        iconTint = if (summary.outstandingAmount > 0) CustomerAlertRed else CustomerSuccessGreen,
                        modifier = Modifier.weight(1.1f),
                        testTag = "kpi_total_pending"
                    )
                }
            }

            // 6. CUSTOMER CARDS LIST
            if (items.isEmpty()) {
                item {
                    EmptyCustomerState(
                        isFiltered = searchQuery.isNotEmpty() || statusFilter != CustomerStatusFilter.ALL,
                        onClearFilters = {
                            onSearchChange("")
                            onStatusFilterChange(CustomerStatusFilter.ALL)
                        }
                    )
                }
            } else {
                items(items, key = { it.customerId }) { customer ->
                    CustomerCard(
                        customer = customer,
                        currencySymbol = currencySymbol,
                        onClick = { onSelectCustomer(customer.customerId) },
                        onCall = { launchPhoneCall(context, customer.phone) },
                        onWhatsApp = { launchWhatsApp(context, customer.phone, customer.displayName) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    // ADD CUSTOMER DIALOG
    if (showAddCustomerDialog) {
        AddCustomerDialog(
            onDismiss = { showAddCustomerDialog = false },
            onAddCustomer = { newCust ->
                onAddCustomer(newCust)
                showAddCustomerDialog = false
            }
        )
    }

    // EXPORT BOTTOM SHEET
    if (showExportSheet) {
        ModalBottomSheet(
            onDismissRequest = { showExportSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = CustomerCardBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Export Customer Data Report",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = CustomerTextPrimary
                )
                Text(
                    text = "Exports ${items.size} customers matching the selected filters.",
                    fontSize = 13.sp,
                    color = CustomerTextMuted
                )

                // Export CSV / Excel
                Button(
                    onClick = {
                        CustomerReportPdfGenerator.exportCustomerListCsv(context, items, summary)
                        showExportSheet = false
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CustomerPrimaryIndigo)
                ) {
                    Icon(imageVector = Icons.Outlined.FileDownload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Export CSV / Excel Table", fontWeight = FontWeight.SemiBold)
                }

                // Share Summary Text
                OutlinedButton(
                    onClick = {
                        val shareText = buildString {
                            appendLine("📊 *Customer Data Report Summary*")
                            appendLine("Total Customers: ${summary.totalCustomers}")
                            appendLine("Total Purchases: ₹${String.format(Locale.US, "%,.2f", summary.totalPurchases)}")
                            appendLine("Payments Received: ₹${String.format(Locale.US, "%,.2f", summary.paymentsReceived)}")
                            appendLine("Outstanding Pending: ₹${String.format(Locale.US, "%,.2f", summary.outstandingAmount)}")
                        }
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share Summary"))
                        showExportSheet = false
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CustomerPrimaryIndigo)
                ) {
                    Icon(imageVector = Icons.Outlined.Chat, contentDescription = null, tint = CustomerPrimaryIndigo)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Share Summary Text", color = CustomerPrimaryIndigo, fontWeight = FontWeight.SemiBold)
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // ADVANCED FILTERS MODAL
    if (showAdvancedFilters) {
        ModalBottomSheet(
            onDismissRequest = { showAdvancedFilters = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = CustomerCardBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Filter Customers",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = CustomerTextPrimary
                )

                Text(
                    "Customer Status",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CustomerTextPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CustomerStatusFilter.values().forEach { sFilter ->
                        FilterChipSmall(
                            label = sFilter.name.lowercase().replaceFirstChar { it.uppercase() },
                            isSelected = statusFilter == sFilter,
                            onClick = { onStatusFilterChange(sFilter) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { showAdvancedFilters = false },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CustomerPrimaryIndigo)
                ) {
                    Text("Apply Filters")
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun CustomerCard(
    customer: CustomerReportListItem,
    currencySymbol: String,
    onClick: () -> Unit,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("customer_card_${customer.customerId}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CustomerCardBg),
        border = BorderStroke(1.dp, CustomerBorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Row: Avatar + Name/Phone + Quick Actions + Status / Chevron
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Circle Avatar with Initial
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(CustomerPaleIndigoBg),
                    contentAlignment = Alignment.Center
                ) {
                    if (customer.name.trim().isNotEmpty()) {
                        Text(
                            text = customer.initialLetter,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = CustomerPrimaryIndigo
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = CustomerPrimaryIndigo,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Name & Phone
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = customer.displayName,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = CustomerTextPrimary
                    )
                    if (customer.displayPhone.isNotBlank() && customer.name.trim().isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text(
                                text = customer.displayPhone,
                                fontSize = 12.sp,
                                color = CustomerTextMuted
                            )
                        }
                    }
                }

                // Quick Call & WhatsApp Icons (Only if phone available)
                if (customer.displayPhone.isNotBlank()) {
                    IconButton(
                        onClick = onCall,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(CustomerPaleIndigoBg)
                            .testTag("btn_call_${customer.customerId}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Call,
                            contentDescription = "Call",
                            tint = CustomerPrimaryIndigo,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    IconButton(
                        onClick = onWhatsApp,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(CustomerSuccessGreenBg)
                            .testTag("btn_whatsapp_${customer.customerId}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Chat,
                            contentDescription = "WhatsApp",
                            tint = CustomerSuccessGreen,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))
                }

                // Chevron
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = CustomerTextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Divider line
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(0xFFF1F5F9))
            )

            // Bottom Metrics: Bills count | Total Spent | Pending Amount
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Bills count
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.ShoppingBag,
                        contentDescription = null,
                        tint = CustomerTextMuted,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${customer.billsCount} Bills",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = CustomerTextMuted
                    )
                }

                // Total Spent
                Text(
                    text = "$currencySymbol${String.format(Locale.US, "%,.0f", customer.totalSpent)} Total Spent",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CustomerTextPrimary
                )

                // Pending balance
                if (customer.pendingAmount > 0.001) {
                    Surface(
                        color = CustomerAlertRedBg,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "$currencySymbol${String.format(Locale.US, "%,.0f", customer.pendingAmount)} Pending",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = CustomerAlertRed,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                } else {
                    Surface(
                        color = CustomerSuccessGreenBg,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "$currencySymbol 0 Pending",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = CustomerSuccessGreen,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryKpiCard(
    title: String,
    value: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    Card(
        modifier = modifier.testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CustomerCardBg),
        border = BorderStroke(1.dp, CustomerBorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column {
                Text(
                    text = value,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = CustomerTextPrimary
                )
                Text(
                    text = title,
                    fontSize = 11.sp,
                    color = CustomerTextMuted,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun FilterDropdownChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        color = CustomerCardBg,
        border = BorderStroke(1.dp, CustomerBorderColor),
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = CustomerTextPrimary,
                maxLines = 1,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = CustomerTextMuted,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun StatusQuickChip(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String = ""
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = if (isSelected) CustomerPrimaryIndigo else CustomerCardBg,
        border = BorderStroke(
            1.dp,
            if (isSelected) CustomerPrimaryIndigo else CustomerBorderColor
        ),
        shape = RoundedCornerShape(20.dp)
    ) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) Color.White else CustomerTextPrimary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun FilterChipSmall(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        color = if (isSelected) CustomerPaleIndigoBg else CustomerCardBg,
        border = BorderStroke(1.dp, if (isSelected) CustomerPrimaryIndigo else CustomerBorderColor),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = if (isSelected) CustomerPrimaryIndigo else CustomerTextPrimary,
            modifier = Modifier.padding(vertical = 8.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun EmptyCustomerState(
    isFiltered: Boolean,
    onClearFilters: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(CustomerPaleIndigoBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.People,
                contentDescription = null,
                tint = CustomerPrimaryIndigo,
                modifier = Modifier.size(32.dp)
            )
        }
        Text(
            text = if (isFiltered) "No customers found for this filter" else "No customers found",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = CustomerTextPrimary
        )
        Text(
            text = if (isFiltered) "Try adjusting your search terms or status filter." else "Add your first customer to start tracking purchase history.",
            fontSize = 13.sp,
            color = CustomerTextMuted,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        if (isFiltered) {
            TextButton(onClick = onClearFilters) {
                Text("Reset Filters", color = CustomerPrimaryIndigo, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun AddCustomerDialog(
    onDismiss: () -> Unit,
    onAddCustomer: (CustomerEntity) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var gstin by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Add New Customer", fontWeight = FontWeight.Bold, color = CustomerTextPrimary)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (errorMessage != null) {
                    Text(errorMessage!!, color = CustomerAlertRed, fontSize = 12.sp)
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Customer Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_new_cust_name")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth().testTag("input_new_cust_phone")
                )

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address / City (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = gstin,
                    onValueChange = { gstin = it.uppercase() },
                    label = { Text("GSTIN (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank() && phone.isBlank()) {
                        errorMessage = "Please enter either a customer name or phone number."
                        return@Button
                    }
                    val newId = "CUST-${System.currentTimeMillis() % 100000}"
                    val entity = CustomerEntity(
                        id = newId,
                        name = name.trim(),
                        phone = phone.trim(),
                        email = email.trim(),
                        address = address.trim(),
                        createdAt = System.currentTimeMillis()
                    )
                    onAddCustomer(entity)
                },
                colors = ButtonDefaults.buttonColors(containerColor = CustomerPrimaryIndigo),
                modifier = Modifier.testTag("btn_save_new_customer")
            ) {
                Text("Save Customer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = CustomerTextMuted)
            }
        }
    )
}

private fun launchPhoneCall(context: Context, phone: String) {
    if (phone.isBlank()) return
    try {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${phone.trim()}"))
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "Cannot open dialer: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
    }
}

private fun launchWhatsApp(context: Context, phone: String, name: String) {
    if (phone.isBlank()) return
    try {
        val cleanPhone = phone.replace(Regex("[^0-9+]"), "")
        val uri = Uri.parse("https://api.whatsapp.com/send?phone=$cleanPhone")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "Cannot open WhatsApp: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
    }
}

private fun formatAmountCompact(amount: Double): String {
    return if (amount >= 100000) {
        String.format(Locale.US, "%,.0f", amount)
    } else {
        String.format(Locale.US, "%,.2f", amount)
    }
}
