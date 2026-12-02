package com.example.ui.screens.reports.credit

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CustomerCreditOverview
import com.example.data.util.CurrencyFormatter

@Composable
fun CreditReportMainScreen(
    allOverviews: List<CustomerCreditOverview>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    filterStatus: String, // "ALL", "OUTSTANDING", "SETTLED"
    onFilterStatusChange: (String) -> Unit,
    selectedPeriodText: String,
    selectedDateRangeText: String,
    onSelectDatePeriod: (String, String) -> Unit,
    currencySymbol: String,
    onBack: () -> Unit,
    onSelectCustomer: (CustomerCreditOverview) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDatePickerDialog by remember { mutableStateOf(false) }
    var showFilterDialog by remember { mutableStateOf(false) }

    val filteredList = remember(allOverviews, filterStatus, searchQuery) {
        allOverviews.filter { cust ->
            val statusMatches = when (filterStatus) {
                "OUTSTANDING" -> cust.outstandingBalance > 0.001
                "SETTLED" -> cust.outstandingBalance <= 0.001
                else -> true
            }
            val queryMatches = searchQuery.isBlank() ||
                    cust.customerName.contains(searchQuery, ignoreCase = true) ||
                    cust.mobileNumber.contains(searchQuery, ignoreCase = true) ||
                    cust.customerId.contains(searchQuery, ignoreCase = true)
            statusMatches && queryMatches
        }
    }

    val totalOutstanding = remember(allOverviews) {
        allOverviews.sumOf { it.outstandingBalance }
    }
    val countWithCredit = remember(allOverviews) {
        allOverviews.count { it.outstandingBalance > 0.001 }
    }
    val allCount = allOverviews.size
    val outstandingCount = remember(allOverviews) { allOverviews.count { it.outstandingBalance > 0.001 } }
    val settledCount = remember(allOverviews) { allOverviews.count { it.outstandingBalance <= 0.001 } }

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
                    .testTag("btn_credit_report_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = CreditTheme.TextDark
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = "Credit Report",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = CreditTheme.TextDark,
                modifier = Modifier.weight(1f)
            )

            IconButton(
                onClick = { onSearchQueryChange(if (searchQuery.isNotEmpty()) "" else " ") },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = CreditTheme.TextDark
                )
            }

            IconButton(
                onClick = { showFilterDialog = true },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.FilterList,
                    contentDescription = "Filter",
                    tint = CreditTheme.TextDark
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // DATE RANGE SELECTOR
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showDatePickerDialog = true }
                        .testTag("card_date_range_selector"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CreditTheme.CardBg),
                    border = BorderStroke(1.dp, CreditTheme.CardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = null,
                                tint = CreditTheme.PrimaryIndigo,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = selectedPeriodText,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = CreditTheme.TextDark
                                )
                                Text(
                                    text = selectedDateRangeText,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 11.5.sp
                                    ),
                                    color = CreditTheme.TextMuted
                                )
                            }
                        }

                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Select Date",
                            tint = CreditTheme.TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // TOTAL OUTSTANDING CARD
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_total_outstanding"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CreditTheme.CardBg),
                    border = BorderStroke(1.dp, CreditTheme.CardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Total Outstanding",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = CreditTheme.TextMuted
                            )
                            Text(
                                text = CurrencyFormatter.formatInr(totalOutstanding, currencySymbol),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = CreditTheme.TextDark
                            )
                            Text(
                                text = "$countWithCredit customers with credit",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp
                                ),
                                color = CreditTheme.TextMuted
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(CreditTheme.PrimaryIndigoLight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AccountBalanceWallet,
                                contentDescription = null,
                                tint = CreditTheme.PrimaryIndigo,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }

            // STATUS FILTER TABS
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val tabs = listOf(
                        "ALL" to "All ($allCount)",
                        "OUTSTANDING" to "Outstanding ($outstandingCount)",
                        "SETTLED" to "Settled ($settledCount)"
                    )
                    tabs.forEach { (key, label) ->
                        val isSelected = filterStatus == key
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) CreditTheme.PrimaryIndigo else CreditTheme.CardBg,
                            border = BorderStroke(1.dp, if (isSelected) CreditTheme.PrimaryIndigo else CreditTheme.CardBorder),
                            modifier = Modifier
                                .clickable { onFilterStatusChange(key) }
                                .testTag("filter_tab_$key")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) Color.White else CreditTheme.TextDark,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // SEARCH FIELD
            item {
                OutlinedTextField(
                    value = searchQuery.trimStart(),
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = "Search customer name or mobile...",
                            fontSize = 13.5.sp,
                            color = CreditTheme.TextMuted
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = CreditTheme.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear",
                                    tint = CreditTheme.TextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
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
                        .testTag("input_search_customers")
                )
            }

            // CUSTOMER LIST ITEMS
            if (filteredList.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "No credit customers found",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = CreditTheme.TextDark
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Try changing search terms or filters",
                                style = MaterialTheme.typography.bodySmall,
                                color = CreditTheme.TextMuted
                            )
                        }
                    }
                }
            } else {
                items(filteredList, key = { it.customerId }) { cust ->
                    CustomerCardRow(
                        customer = cust,
                        currencySymbol = currencySymbol,
                        onClick = { onSelectCustomer(cust) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // DATE PICKER DIALOG
    if (showDatePickerDialog) {
        AlertDialog(
            onDismissRequest = { showDatePickerDialog = false },
            title = {
                Text(text = "Select Date Range", fontWeight = FontWeight.Bold, color = CreditTheme.TextDark)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val presets = listOf(
                        "Today" to "Today",
                        "Yesterday" to "Yesterday",
                        "This Week" to "01 Sep 2026 – 07 Sep 2026",
                        "This Month" to "01 Sep 2026 – 30 Sep 2026",
                        "Last Month" to "01 Aug 2026 – 31 Aug 2026",
                        "This Quarter" to "01 Jul 2026 – 30 Sep 2026",
                        "All Time" to "All Available Dates"
                    )
                    presets.forEach { (preset, range) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onSelectDatePeriod(preset, range)
                                    showDatePickerDialog = false
                                }
                                .padding(vertical = 10.dp, horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = preset,
                                fontWeight = if (selectedPeriodText == preset) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedPeriodText == preset) CreditTheme.PrimaryIndigo else CreditTheme.TextDark
                            )
                            Text(
                                text = range,
                                style = MaterialTheme.typography.labelSmall,
                                color = CreditTheme.TextMuted
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDatePickerDialog = false }) {
                    Text("Close", color = CreditTheme.PrimaryIndigo)
                }
            }
        )
    }

    // FILTER DIALOG
    if (showFilterDialog) {
        AlertDialog(
            onDismissRequest = { showFilterDialog = false },
            title = { Text("Filter Customers", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Status Filter:", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium)
                    listOf("ALL" to "All Customers", "OUTSTANDING" to "Only with Due Balance", "SETTLED" to "Fully Settled").forEach { (k, title) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onFilterStatusChange(k)
                                    showFilterDialog = false
                                }
                                .padding(vertical = 8.dp, horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = title,
                                fontWeight = if (filterStatus == k) FontWeight.Bold else FontWeight.Normal,
                                color = if (filterStatus == k) CreditTheme.PrimaryIndigo else CreditTheme.TextDark
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFilterDialog = false }) {
                    Text("OK", color = CreditTheme.PrimaryIndigo)
                }
            }
        )
    }
}

@Composable
private fun CustomerCardRow(
    customer: CustomerCreditOverview,
    currencySymbol: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag("customer_row_${customer.customerId}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CreditTheme.CardBg),
        border = BorderStroke(1.dp, CreditTheme.CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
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
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                // AVATAR
                val initial = customer.customerName.trim().firstOrNull()?.uppercaseChar() ?: 'C'
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(CreditTheme.PrimaryIndigoLight),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initial.toString(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        ),
                        color = CreditTheme.PrimaryIndigo
                    )
                }

                // NAME & MOBILE
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = customer.customerName,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = CreditTheme.TextDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = customer.mobileNumber.ifBlank { "No mobile" },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp
                        ),
                        color = CreditTheme.TextMuted,
                        maxLines = 1
                    )
                }
            }

            // RIGHT: AMOUNT & STATUS
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (customer.outstandingBalance > 0.001) {
                        Text(
                            text = CurrencyFormatter.formatInr(customer.outstandingBalance, currencySymbol),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = CreditTheme.AmountRed
                        )
                        val dueBills = (customer.totalBillsCount - customer.fullyPaidBillsCount).coerceAtLeast(1)
                        Text(
                            text = "$dueBills ${if (dueBills == 1) "bill due" else "bills due"}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.5.sp
                            ),
                            color = CreditTheme.TextMuted
                        )
                    } else {
                        Text(
                            text = CurrencyFormatter.formatInr(0.0, currencySymbol),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = CreditTheme.AmountGreen
                        )
                        Text(
                            text = "Settled",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = CreditTheme.AmountGreen
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = Color(0xFF94A3B8),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
