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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.LocalAtm
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.model.ActivityIconType
import com.example.data.model.CustomerActivityEvent
import com.example.data.model.CustomerCreditBill
import com.example.data.model.CustomerLedgerEngine
import com.example.data.model.CustomerLedgerSummary
import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.SaleWithItems
import com.example.data.util.CurrencyFormatter

@Composable
fun CustomerOverviewScreen(
    ledgerSummary: CustomerLedgerSummary,
    allSales: List<SaleWithItems>,
    allPayments: List<CustomerPaymentEntity>,
    currencySymbol: String,
    selectedTab: Int, // 0: Outstanding Bills, 1: Payments, 2: Activity
    onTabSelected: (Int) -> Unit,
    onBack: () -> Unit,
    onOpenReceivePayment: () -> Unit,
    onSelectBill: (CustomerCreditBill) -> Unit,
    onSelectPayment: (CustomerPaymentEntity) -> Unit,
    onOpenShareStatement: () -> Unit,
    onOpenAddBill: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    var showAllBillsToggle by remember { mutableStateOf(false) }
    var activityFilterType by remember { mutableStateOf("ALL") }

    val openBills = remember(ledgerSummary.creditBills) {
        ledgerSummary.creditBills.filter { !it.isFullyPaid }
    }
    val settledBillsCount = remember(ledgerSummary.creditBills) {
        ledgerSummary.creditBills.count { it.isFullyPaid }
    }
    val totalBillsCount = ledgerSummary.creditBills.size

    val customerPayments = remember(allPayments, ledgerSummary.customerId, ledgerSummary.customerName) {
        allPayments.filter { p ->
            (ledgerSummary.customerId.isNotBlank() && p.customerId == ledgerSummary.customerId) ||
                    (ledgerSummary.customerName.isNotBlank() && p.customerName.equals(ledgerSummary.customerName, ignoreCase = true))
        }
    }

    val customerActivities = remember(allSales, allPayments, ledgerSummary.customerId, ledgerSummary.customerName) {
        CustomerLedgerEngine.computeCustomerActivities(
            customerId = ledgerSummary.customerId,
            customerName = ledgerSummary.customerName,
            sales = allSales,
            payments = allPayments,
            customerMobile = ledgerSummary.customerMobile
        )
    }

    val filteredActivities = remember(customerActivities, activityFilterType) {
        when (activityFilterType) {
            "PAYMENTS" -> customerActivities.filter { it.iconType == ActivityIconType.PAYMENT_RECEIVED || it.iconType == ActivityIconType.PAYMENT_REVERSED }
            "BILLS" -> customerActivities.filter { it.iconType == ActivityIconType.BILL_CREATED || it.iconType == ActivityIconType.BILL_EDITED || it.iconType == ActivityIconType.BILL_DELETED }
            else -> customerActivities
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CreditTheme.ScreenBg)
    ) {
        // HEADER: Name, Mobile, + Receive Button, Three-dot Menu
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("btn_customer_overview_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = CreditTheme.TextDark
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = ledgerSummary.customerName,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = CreditTheme.TextDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = ledgerSummary.customerMobile.ifBlank { "No mobile" },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp
                    ),
                    color = CreditTheme.TextMuted,
                    maxLines = 1
                )
            }

            // + Receive Green Pill Button
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CreditTheme.AmountGreen,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onOpenReceivePayment() }
                    .testTag("btn_header_receive_payment")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Receive",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White
                    )
                }
            }

            // Three-dot Menu
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "More Options",
                        tint = CreditTheme.TextDark
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Receive Payment") },
                        onClick = {
                            showMenu = false
                            onOpenReceivePayment()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Add Credit Bill") },
                        onClick = {
                            showMenu = false
                            onOpenAddBill()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Share Statement") },
                        onClick = {
                            showMenu = false
                            onOpenShareStatement()
                        }
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // CUSTOMER CREDIT SUMMARY CARD
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_customer_credit_summary"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CreditTheme.CardBg),
                    border = BorderStroke(1.dp, CreditTheme.CardBorder),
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
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Avatar
                            val initial = ledgerSummary.customerName.trim().firstOrNull()?.uppercaseChar() ?: 'C'
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(CreditTheme.PrimaryIndigoLight),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initial.toString(),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 20.sp
                                    ),
                                    color = CreditTheme.PrimaryIndigo
                                )
                            }

                            // Amount Info
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Outstanding Amount",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = CreditTheme.TextMuted
                                )
                                Text(
                                    text = CurrencyFormatter.formatInr(ledgerSummary.outstandingBalance, currencySymbol),
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontSize = 26.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (ledgerSummary.outstandingBalance > 0.001) CreditTheme.AmountRed else CreditTheme.AmountGreen
                                )
                            }
                        }

                        // Bottom explicit summary wording: "X open bills • X settled • X total"
                        Text(
                            text = "${openBills.size} open bills • $settledBillsCount settled • $totalBillsCount total",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = CreditTheme.TextMuted
                        )
                    }
                }
            }

            // MAIN TABS: Outstanding Bills (X), Payments (X), Activity
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val tabs = listOf(
                        0 to "Outstanding Bills (${openBills.size})",
                        1 to "Payments (${customerPayments.size})",
                        2 to "Activity"
                    )
                    tabs.forEach { (index, title) ->
                        val isSel = selectedTab == index
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSel) CreditTheme.PrimaryIndigo else CreditTheme.CardBg,
                            border = BorderStroke(1.dp, if (isSel) CreditTheme.PrimaryIndigo else CreditTheme.CardBorder),
                            modifier = Modifier
                                .clickable { onTabSelected(index) }
                                .testTag("overview_tab_$index")
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSel) Color.White else CreditTheme.TextDark,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // TAB CONTENT
            when (selectedTab) {
                0 -> {
                    // SCREEN 2: OUTSTANDING BILLS TAB
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (showAllBillsToggle) "All Bills ($totalBillsCount)" else "Outstanding Bills",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = CreditTheme.TextDark
                            )
                        }
                    }

                    val billsToDisplay = if (showAllBillsToggle) ledgerSummary.creditBills else openBills

                    if (billsToDisplay.isEmpty()) {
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
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = CreditTheme.AmountGreen,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = "No outstanding bills",
                                        fontWeight = FontWeight.Bold,
                                        color = CreditTheme.TextDark
                                    )
                                    Text(
                                        text = "Customer is fully settled",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CreditTheme.TextMuted
                                    )
                                }
                            }
                        }
                    } else {
                        items(billsToDisplay, key = { it.billId }) { bill ->
                            OutstandingBillCardRow(
                                bill = bill,
                                currencySymbol = currencySymbol,
                                onClick = { onSelectBill(bill) }
                            )
                        }
                    }
                }

                1 -> {
                    // SCREEN 6: PAYMENTS TAB
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Payment History (${customerPayments.size})",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = CreditTheme.TextDark
                            )

                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = "Filter",
                                tint = CreditTheme.TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    if (customerPayments.isEmpty()) {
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
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "No payments recorded yet",
                                        fontWeight = FontWeight.Bold,
                                        color = CreditTheme.TextDark
                                    )
                                    Text(
                                        text = "Payments made by this customer will appear here",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CreditTheme.TextMuted
                                    )
                                }
                            }
                        }
                    } else {
                        items(customerPayments, key = { it.id }) { pay ->
                            PaymentHistoryCardRow(
                                payment = pay,
                                currencySymbol = currencySymbol,
                                onClick = { onSelectPayment(pay) }
                            )
                        }
                    }
                }

                2 -> {
                    // SCREEN 7: ACTIVITY / AUDIT TAB
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Recent Activity (${filteredActivities.size})",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = CreditTheme.TextDark
                            )

                            // App-themed filter chip
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf("ALL" to "All", "PAYMENTS" to "Payments", "BILLS" to "Bills").forEach { (type, label) ->
                                    val isCur = activityFilterType == type
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isCur) CreditTheme.PrimaryIndigoLight else CreditTheme.CardBg,
                                        border = BorderStroke(1.dp, if (isCur) CreditTheme.PrimaryIndigo else CreditTheme.CardBorder),
                                        modifier = Modifier.clickable { activityFilterType = type }
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.sp,
                                                fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = if (isCur) CreditTheme.PrimaryIndigo else CreditTheme.TextDark,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (filteredActivities.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = CreditTheme.CardBg),
                                border = BorderStroke(1.dp, CreditTheme.CardBorder)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(28.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No recent activity on file",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CreditTheme.TextMuted
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredActivities, key = { it.id }) { act ->
                            CustomerActivityRowCard(
                                event = act,
                                onClick = {
                                    if (act.rawBillId != null) {
                                        val match = ledgerSummary.creditBills.firstOrNull { it.billId == act.rawBillId }
                                        if (match != null) onSelectBill(match)
                                    } else if (act.rawPaymentId != null) {
                                        val match = customerPayments.firstOrNull { it.id == act.rawPaymentId }
                                        if (match != null) onSelectPayment(match)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        // BOTTOM ACTION BAR (When Tab 0 is selected)
        if (selectedTab == 0) {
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
                        onClick = { showAllBillsToggle = !showAllBillsToggle },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_view_all_bills"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CreditTheme.CardBorder)
                    ) {
                        Text(
                            text = if (showAllBillsToggle) "Only Due Bills" else "View All Bills",
                            fontWeight = FontWeight.SemiBold,
                            color = CreditTheme.TextDark
                        )
                    }

                    Button(
                        onClick = onOpenReceivePayment,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_receive_payment_bottom"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CreditTheme.PrimaryIndigo)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Receive Payment",
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

/**
 * SCREEN 2 ROW: Outstanding Bill Card
 */
@Composable
private fun OutstandingBillCardRow(
    bill: CustomerCreditBill,
    currencySymbol: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag("bill_row_${bill.billId}"),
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
                // Soft red/pink square icon tile on left
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (bill.isFullyPaid) CreditTheme.GreenBg else CreditTheme.RedBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ReceiptLong,
                        contentDescription = null,
                        tint = if (bill.isFullyPaid) CreditTheme.AmountGreen else CreditTheme.AmountRed,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Center: Bill #XXX, Date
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
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp
                        ),
                        color = CreditTheme.TextMuted
                    )
                }
            }

            // Right: Original (muted), Paid (green), Pending (strong red)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Original: ${CurrencyFormatter.formatInr(bill.totalAmount, currencySymbol)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.5.sp
                        ),
                        color = CreditTheme.TextMuted
                    )
                    Text(
                        text = "Paid: ${CurrencyFormatter.formatInr(bill.paidAmount, currencySymbol)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = CreditTheme.AmountGreen
                    )
                    Text(
                        text = "Pending: ${CurrencyFormatter.formatInr(bill.remainingAmount, currencySymbol)}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (bill.remainingAmount > 0.001) CreditTheme.AmountRed else CreditTheme.AmountGreen
                    )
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

/**
 * SCREEN 6 ROW: Payment History Card
 * CRITICAL REQUIREMENT: Payment-method icon inside tile is the primary identifier.
 * Does NOT redundantly repeat "Cash" or "UPI" text under the amount.
 */
@Composable
private fun PaymentHistoryCardRow(
    payment: CustomerPaymentEntity,
    currencySymbol: String,
    onClick: () -> Unit
) {
    val methodUpper = payment.paymentMethod.uppercase()
    val isRev = payment.isReversed

    val (tileBg, iconTint, iconVector) = when {
        isRev -> Triple(CreditTheme.AmberBg, CreditTheme.AmberWarn, Icons.Default.Replay)
        methodUpper.contains("UPI") || methodUpper.contains("QR") -> Triple(CreditTheme.PurpleBg, Color(0xFF7C3AED), Icons.Default.QrCode)
        methodUpper.contains("CARD") -> Triple(CreditTheme.BlueBg, Color(0xFF2563EB), Icons.Default.CreditCard)
        methodUpper.contains("BANK") -> Triple(CreditTheme.CyanBg, Color(0xFF0284C7), Icons.Default.AccountBalance)
        else -> Triple(CreditTheme.GreenBg, CreditTheme.AmountGreen, Icons.Default.LocalAtm)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag("payment_row_${payment.id}"),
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
                // LEFT: Method icon in colored rounded square tile
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tileBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = payment.paymentMethod,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // CENTER: Large amount, date/time, staff, applied bill reference
                // (NO redundant Cash/UPI text under the amount!)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = CurrencyFormatter.formatInr(payment.amount, currencySymbol),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (isRev) CreditTheme.AmberWarn else CreditTheme.AmountGreen
                    )

                    if (isRev) {
                        Text(
                            text = "Payment Reversed",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = CreditTheme.AmberWarn
                        )
                    }

                    val dateText = remember(payment.timestamp) {
                        val fmt = java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.US)
                        fmt.format(java.util.Date(payment.timestamp))
                    }
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = CreditTheme.TextMuted
                    )

                    Text(
                        text = "By: ${payment.receivedBy.ifBlank { "Owner" }}",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = CreditTheme.TextMuted
                    )

                    val appliedText = if (payment.referenceBillNumber.isNotBlank() && payment.referenceBillNumber != "-") {
                        "Applied to: Bill #${payment.referenceBillNumber}"
                    } else if (payment.allocatedBillsJson.isNotBlank()) {
                        "Applied to multiple bills"
                    } else {
                        "Applied to credit balance"
                    }
                    Text(
                        text = appliedText,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = CreditTheme.TextMuted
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

/**
 * SCREEN 7 ROW: Activity / Audit Event Card
 */
@Composable
private fun CustomerActivityRowCard(
    event: CustomerActivityEvent,
    onClick: () -> Unit
) {
    val (tileBg, iconTint, iconVector) = when (event.iconType) {
        ActivityIconType.PAYMENT_RECEIVED -> Triple(CreditTheme.GreenBg, CreditTheme.AmountGreen, Icons.Default.LocalAtm)
        ActivityIconType.BILL_CREATED -> Triple(CreditTheme.RedBg, CreditTheme.AmountRed, Icons.Outlined.ReceiptLong)
        ActivityIconType.PAYMENT_REVERSED -> Triple(CreditTheme.AmberBg, CreditTheme.AmberWarn, Icons.Default.Replay)
        ActivityIconType.BILL_EDITED -> Triple(CreditTheme.PurpleBg, Color(0xFF7C3AED), Icons.Default.Edit)
        ActivityIconType.BILL_DELETED -> Triple(CreditTheme.RedBg, CreditTheme.AmountRed, Icons.Default.Delete)
        ActivityIconType.NOTE_ADDED -> Triple(CreditTheme.BlueBg, Color(0xFF2563EB), Icons.Default.Description)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag("activity_row_${event.id}"),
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
                // Event icon tile
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tileBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Event info
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = CreditTheme.TextDark
                    )
                    Text(
                        text = event.subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp
                        ),
                        color = CreditTheme.TextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${event.formattedDateTime} • By: ${event.staffName}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.5.sp
                        ),
                        color = CreditTheme.TextMuted
                    )
                }
            }

            // Amount if present + chevron
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (event.amountText != null) {
                    Text(
                        text = event.amountText,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = when (event.amountIsPositive) {
                            true -> CreditTheme.AmountGreen
                            false -> CreditTheme.AmberWarn
                            else -> CreditTheme.TextDark
                        }
                    )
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
