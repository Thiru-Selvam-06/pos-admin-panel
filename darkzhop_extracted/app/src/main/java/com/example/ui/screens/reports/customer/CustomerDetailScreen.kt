package com.example.ui.screens.reports.customer

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CustomerEntity
import com.example.data.model.SaleWithItems
import com.example.data.util.CurrencyFormatter
import java.util.Locale

@Composable
fun CustomerDetailScreen(
    metrics: CustomerOverviewMetrics,
    purchases: List<CustomerMonthlyPurchases>,
    payments: List<CustomerPaymentItem>,
    insights: CustomerInsightsData,
    selectedTab: CustomerDetailTab,
    onTabSelected: (CustomerDetailTab) -> Unit,
    purchasesDateFilter: CustomerReportDateFilter,
    onPurchasesDateFilterChange: (CustomerReportDateFilter) -> Unit,
    onSelectBill: (SaleWithItems) -> Unit,
    onReceivePayment: () -> Unit,
    onUpdateCustomer: (CustomerEntity) -> Unit,
    onBack: () -> Unit,
    currencySymbol: String = "₹",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    BackHandler {
        onBack()
    }

    var showEditDialog by remember { mutableStateOf(false) }
    var showPurchasesDateMenu by remember { mutableStateOf(false) }
    var showReminderMenu by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CustomerPageBg)
            .testTag("customer_detail_screen")
    ) {
        // TOP APP BAR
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
                        modifier = Modifier.testTag("btn_customer_detail_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = CustomerTextPrimary
                        )
                    }
                    Text(
                        text = "Customer Details",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = CustomerTextPrimary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            CustomerReportPdfGenerator.generateAndShareCustomerStatement(
                                context = context,
                                metrics = metrics,
                                purchases = purchases,
                                payments = payments
                            )
                        },
                        modifier = Modifier.testTag("btn_customer_detail_pdf_header")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PictureAsPdf,
                            contentDescription = "PDF Statement",
                            tint = CustomerPrimaryIndigo
                        )
                    }

                    IconButton(
                        onClick = { showEditDialog = true },
                        modifier = Modifier.testTag("btn_customer_detail_edit_header")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Customer",
                            tint = CustomerTextMuted
                        )
                    }
                }
            }
        }

        // TABS NAVIGATION (Overview, Purchases, Payments, Insights)
        Surface(
            color = CustomerCardBg,
            border = BorderStroke(1.dp, CustomerBorderColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            TabRow(
                selectedTabIndex = selectedTab.ordinal,
                containerColor = CustomerCardBg,
                contentColor = CustomerPrimaryIndigo,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedTab.ordinal]),
                        color = CustomerPrimaryIndigo,
                        height = 3.dp
                    )
                }
            ) {
                CustomerDetailTab.values().forEach { tab ->
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { onTabSelected(tab) },
                        text = {
                            Text(
                                text = tab.title,
                                fontSize = 14.sp,
                                fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Medium,
                                color = if (selectedTab == tab) CustomerPrimaryIndigo else CustomerTextMuted
                            )
                        },
                        modifier = Modifier.testTag("tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        // TAB CONTENT
        Box(modifier = Modifier.fillMaxSize()) {
            when (selectedTab) {
                CustomerDetailTab.OVERVIEW -> {
                    OverviewTabContent(
                        metrics = metrics,
                        currencySymbol = currencySymbol,
                        onEdit = { showEditDialog = true },
                        onCall = { launchPhoneCall(context, metrics.customerPhone) },
                        onWhatsApp = { launchWhatsApp(context, metrics.customerPhone, metrics.customerName) },
                        onMessage = { launchSms(context, metrics.customerPhone) },
                        onPdf = {
                            CustomerReportPdfGenerator.generateAndShareCustomerStatement(
                                context = context,
                                metrics = metrics,
                                purchases = purchases,
                                payments = payments
                            )
                        },
                        onSelectBill = onSelectBill,
                        onNavigatePurchases = { onTabSelected(CustomerDetailTab.PURCHASES) }
                    )
                }
                CustomerDetailTab.PURCHASES -> {
                    PurchasesTabContent(
                        purchases = purchases,
                        dateFilter = purchasesDateFilter,
                        onDateFilterChange = onPurchasesDateFilterChange,
                        currencySymbol = currencySymbol,
                        onSelectBill = onSelectBill
                    )
                }
                CustomerDetailTab.PAYMENTS -> {
                    PaymentsTabContent(
                        metrics = metrics,
                        payments = payments,
                        currencySymbol = currencySymbol,
                        onReceivePayment = onReceivePayment,
                        onSendReminder = { showReminderMenu = true }
                    )
                }
                CustomerDetailTab.INSIGHTS -> {
                    InsightsTabContent(
                        insights = insights,
                        currencySymbol = currencySymbol,
                        onSelectBill = onSelectBill
                    )
                }
            }
        }
    }

    // EDIT CUSTOMER DIALOG
    if (showEditDialog) {
        EditCustomerDialog(
            customer = CustomerEntity(
                id = metrics.customerId,
                name = metrics.customerName,
                phone = metrics.customerPhone,
                address = metrics.customerAddress
            ),
            onDismiss = { showEditDialog = false },
            onSave = { updated ->
                onUpdateCustomer(updated)
                showEditDialog = false
            }
        )
    }

    // REMINDER DESTINATION BOTTOM SHEET / DIALOG
    if (showReminderMenu) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showReminderMenu = false },
            title = {
                Text("Send Payment Reminder", fontWeight = FontWeight.Bold, color = CustomerTextPrimary)
            },
            text = {
                Text(
                    "Send a gentle reminder to ${metrics.customerName} for the pending balance of $currencySymbol${String.format(Locale.US, "%,.2f", metrics.outstandingAmount)}.",
                    color = CustomerTextMuted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            CustomerReportPdfGenerator.sendPaymentReminder(
                                context = context,
                                customerName = metrics.customerName,
                                customerPhone = metrics.customerPhone,
                                pendingAmount = metrics.outstandingAmount,
                                pendingBillsCount = metrics.pendingBillsCount,
                                businessName = "POS Store",
                                destination = CustomerReportPdfGenerator.ReminderChannel.WHATSAPP
                            )
                            showReminderMenu = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CustomerSuccessGreen),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Outlined.Chat, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Send via WhatsApp")
                    }

                    OutlinedButton(
                        onClick = {
                            CustomerReportPdfGenerator.sendPaymentReminder(
                                context = context,
                                customerName = metrics.customerName,
                                customerPhone = metrics.customerPhone,
                                pendingAmount = metrics.outstandingAmount,
                                pendingBillsCount = metrics.pendingBillsCount,
                                businessName = "POS Store",
                                destination = CustomerReportPdfGenerator.ReminderChannel.SMS
                            )
                            showReminderMenu = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Outlined.Email, contentDescription = null, tint = CustomerPrimaryIndigo)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Send via SMS", color = CustomerPrimaryIndigo)
                    }

                    OutlinedButton(
                        onClick = {
                            CustomerReportPdfGenerator.sendPaymentReminder(
                                context = context,
                                customerName = metrics.customerName,
                                customerPhone = metrics.customerPhone,
                                pendingAmount = metrics.outstandingAmount,
                                pendingBillsCount = metrics.pendingBillsCount,
                                businessName = "POS Store",
                                destination = CustomerReportPdfGenerator.ReminderChannel.SHARE
                            )
                            showReminderMenu = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Outlined.Send, contentDescription = null, tint = CustomerTextMuted)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Share Statement Text", color = CustomerTextMuted)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showReminderMenu = false }) {
                    Text("Cancel", color = CustomerTextMuted)
                }
            }
        )
    }
}

// ==========================================
// TAB 1: OVERVIEW CONTENT
// ==========================================
@Composable
private fun OverviewTabContent(
    metrics: CustomerOverviewMetrics,
    currencySymbol: String,
    onEdit: () -> Unit,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit,
    onMessage: () -> Unit,
    onPdf: () -> Unit,
    onSelectBill: (SaleWithItems) -> Unit,
    onNavigatePurchases: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(modifier = Modifier.height(2.dp)) }

        // 1. CUSTOMER PROFILE CARD
        item {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("card_customer_profile"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CustomerCardBg),
                border = BorderStroke(1.dp, CustomerBorderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Avatar circle
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E1B4B)), // Deep indigo
                        contentAlignment = Alignment.Center
                    ) {
                        val init = metrics.customerName.trim().firstOrNull()?.uppercase() ?: "C"
                        Text(
                            text = init,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = metrics.customerName,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = CustomerTextPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            // Status tag
                            Surface(
                                color = if (metrics.isCleared) CustomerSuccessGreenBg else CustomerWarningAmberBg,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = if (metrics.isCleared) "Settled" else "Active Credit",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (metrics.isCleared) CustomerSuccessGreen else CustomerWarningAmber,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        if (metrics.customerPhone.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Phone,
                                    contentDescription = null,
                                    tint = CustomerTextMuted,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = metrics.customerPhone,
                                    fontSize = 13.sp,
                                    color = CustomerTextMuted
                                )
                            }
                        }

                        if (metrics.customerAddress.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = CustomerTextMuted,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = metrics.customerAddress,
                                    fontSize = 12.sp,
                                    color = CustomerTextMuted
                                )
                            }
                        }

                        if (metrics.customerGstin.isNotBlank()) {
                            Text(
                                text = "GSTIN: ${metrics.customerGstin}",
                                fontSize = 11.sp,
                                color = CustomerPrimaryIndigo,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }

                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Profile",
                            tint = CustomerTextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // 2. CONTACT ACTION BUTTONS (Call, WhatsApp, Message, PDF)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ContactActionButton(
                    title = "Call",
                    icon = Icons.Default.Call,
                    tint = CustomerPrimaryIndigo,
                    bg = CustomerPaleIndigoBg,
                    onClick = onCall,
                    modifier = Modifier.weight(1f),
                    enabled = metrics.customerPhone.isNotBlank(),
                    testTag = "btn_contact_call"
                )
                ContactActionButton(
                    title = "WhatsApp",
                    icon = Icons.Outlined.Chat,
                    tint = CustomerSuccessGreen,
                    bg = CustomerSuccessGreenBg,
                    onClick = onWhatsApp,
                    modifier = Modifier.weight(1f),
                    enabled = metrics.customerPhone.isNotBlank(),
                    testTag = "btn_contact_whatsapp"
                )
                ContactActionButton(
                    title = "Message",
                    icon = Icons.Outlined.Email,
                    tint = Color(0xFF0284C7),
                    bg = Color(0xFFE0F2FE),
                    onClick = onMessage,
                    modifier = Modifier.weight(1f),
                    enabled = metrics.customerPhone.isNotBlank(),
                    testTag = "btn_contact_message"
                )
                ContactActionButton(
                    title = "PDF",
                    icon = Icons.Outlined.PictureAsPdf,
                    tint = Color(0xFFDC2626),
                    bg = Color(0xFFFEE2E2),
                    onClick = onPdf,
                    modifier = Modifier.weight(1f),
                    testTag = "btn_contact_pdf"
                )
            }
        }

        // 3. BALANCE STATUS BANNER (Cleared vs Outstanding)
        item {
            if (metrics.isCleared) {
                // CLEARED BANNER
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("banner_status_cleared"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CustomerCardBg),
                    border = BorderStroke(1.dp, CustomerSuccessGreen.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = CustomerSuccessGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "CLEARED",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = CustomerSuccessGreen,
                                letterSpacing = 1.sp
                            )
                        }

                        Text(
                            text = "$currencySymbol 0.00",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = CustomerTextPrimary
                        )

                        Text(
                            text = "All settled up! No outstanding balance.",
                            fontSize = 12.sp,
                            color = CustomerTextMuted
                        )
                    }
                }
            } else {
                // OUTSTANDING BANNER
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("banner_status_outstanding"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CustomerCardBg),
                    border = BorderStroke(1.dp, CustomerAlertRed.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = CustomerAlertRed,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "OUTSTANDING",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = CustomerAlertRed,
                                letterSpacing = 1.sp
                            )
                        }

                        Text(
                            text = "$currencySymbol${String.format(Locale.US, "%,.2f", metrics.outstandingAmount)}",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = CustomerAlertRed
                        )

                        Text(
                            text = "${metrics.pendingBillsCount} bill(s) pending clearance",
                            fontSize = 12.sp,
                            color = CustomerTextMuted
                        )
                    }
                }
            }
        }

        // 4. OVERVIEW 2x2 KPI GRID
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Total Purchases
                    DetailKpiBox(
                        title = "Total Purchases",
                        value = "$currencySymbol${formatAmountCompact(metrics.totalPurchases)}",
                        subtitle = "${metrics.totalBillsCount} transactions",
                        icon = Icons.Outlined.ShoppingBag,
                        iconTint = CustomerPrimaryIndigo,
                        iconBg = CustomerPaleIndigoBg,
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_overview_total_purchases"
                    )

                    // Payments Received
                    DetailKpiBox(
                        title = "Payments Received",
                        value = "$currencySymbol${formatAmountCompact(metrics.paymentsReceived)}",
                        subtitle = "${metrics.totalPaymentsCount} transactions",
                        icon = Icons.Outlined.Payments,
                        iconTint = CustomerSuccessGreen,
                        iconBg = CustomerSuccessGreenBg,
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_overview_payments_received"
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Pending Amount
                    DetailKpiBox(
                        title = "Pending Amount",
                        value = "$currencySymbol${formatAmountCompact(metrics.outstandingAmount)}",
                        subtitle = if (metrics.isCleared) "0 bills due" else "${metrics.pendingBillsCount} bills due",
                        icon = Icons.Default.Warning,
                        iconTint = if (metrics.isCleared) CustomerSuccessGreen else CustomerAlertRed,
                        iconBg = if (metrics.isCleared) CustomerSuccessGreenBg else CustomerAlertRedBg,
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_overview_pending_amount"
                    )

                    // Avg Bill Value
                    DetailKpiBox(
                        title = "Avg. Bill Value",
                        value = "$currencySymbol${formatAmountCompact(metrics.avgBillValue)}",
                        subtitle = "Per transaction",
                        icon = Icons.Outlined.Timeline,
                        iconTint = Color(0xFF7E22CE),
                        iconBg = Color(0xFFF3E8FF),
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_overview_avg_bill"
                    )
                }
            }
        }

        // 5. LAST PURCHASE CARD
        item {
            metrics.lastPurchaseBill?.let { lastBill ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectBill(lastBill.saleWithItems) }
                        .testTag("card_last_purchase"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CustomerCardBg),
                    border = BorderStroke(1.dp, CustomerBorderColor)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(CustomerPaleIndigoBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ReceiptLong,
                                contentDescription = null,
                                tint = CustomerPrimaryIndigo,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Last Purchase",
                                fontSize = 11.sp,
                                color = CustomerTextMuted,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Bill #${lastBill.receiptNumber}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = CustomerTextPrimary
                            )
                            Text(
                                text = lastBill.formattedDateTime,
                                fontSize = 11.sp,
                                color = CustomerTextMuted
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "$currencySymbol${String.format(Locale.US, "%,.2f", lastBill.totalAmount)}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = CustomerTextPrimary
                            )
                            Surface(
                                color = if (lastBill.statusText == "Paid") CustomerSuccessGreenBg else CustomerWarningAmberBg,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = lastBill.statusText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (lastBill.statusText == "Paid") CustomerSuccessGreen else CustomerWarningAmber,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = CustomerTextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // 6. RECENT ACTIVITY SECTION
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Activity",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = CustomerTextPrimary
                    )
                    TextButton(onClick = onNavigatePurchases) {
                        Text(
                            "View All",
                            color = CustomerPrimaryIndigo,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (metrics.recentActivities.isEmpty()) {
                    Text(
                        "No recent activity recorded yet.",
                        fontSize = 12.sp,
                        color = CustomerTextMuted,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = CustomerCardBg),
                        border = BorderStroke(1.dp, CustomerBorderColor)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            metrics.recentActivities.forEachIndexed { index, act ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(if (act.isPayment) CustomerSuccessGreenBg else CustomerPaleIndigoBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (act.isPayment) Icons.Outlined.Payments else Icons.Outlined.ReceiptLong,
                                            contentDescription = null,
                                            tint = if (act.isPayment) CustomerSuccessGreen else CustomerPrimaryIndigo,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = act.title,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = CustomerTextPrimary
                                        )
                                        Text(
                                            text = act.subtitle,
                                            fontSize = 11.sp,
                                            color = CustomerTextMuted
                                        )
                                    }

                                    Text(
                                        text = act.amountText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (act.isPayment) CustomerSuccessGreen else CustomerTextPrimary
                                    )
                                }

                                if (index < metrics.recentActivities.size - 1) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(1.dp)
                                            .background(Color(0xFFF1F5F9))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

// ==========================================
// TAB 2: PURCHASES CONTENT
// ==========================================
@Composable
private fun PurchasesTabContent(
    purchases: List<CustomerMonthlyPurchases>,
    dateFilter: CustomerReportDateFilter,
    onDateFilterChange: (CustomerReportDateFilter) -> Unit,
    currencySymbol: String,
    onSelectBill: (SaleWithItems) -> Unit
) {
    var showDateMenu by remember { mutableStateOf(false) }

    val totalBills = remember(purchases) { purchases.sumOf { it.bills.size } }
    val totalPurchasesAmt = remember(purchases) { purchases.sumOf { m -> m.bills.sumOf { it.totalAmount } } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(modifier = Modifier.height(2.dp)) }

        // Date selector
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showDateMenu = true },
                        color = CustomerCardBg,
                        border = BorderStroke(1.dp, CustomerBorderColor),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = dateFilter.displayName,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = CustomerTextPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = CustomerTextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showDateMenu,
                        onDismissRequest = { showDateMenu = false }
                    ) {
                        CustomerReportDateFilter.values().forEach { dFilter ->
                            DropdownMenuItem(
                                text = { Text(dFilter.displayName) },
                                onClick = {
                                    onDateFilterChange(dFilter)
                                    showDateMenu = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // Summary KPI cards (2 cards)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Card 1: Total Bills
                DetailKpiBox(
                    title = "Total Bills",
                    value = "$totalBills",
                    subtitle = "In selected period",
                    icon = Icons.Outlined.ReceiptLong,
                    iconTint = CustomerPrimaryIndigo,
                    iconBg = CustomerPaleIndigoBg,
                    modifier = Modifier.weight(1f),
                    testTag = "kpi_purchases_total_bills"
                )

                // Card 2: Total Purchases
                DetailKpiBox(
                    title = "Total Purchases",
                    value = "$currencySymbol${formatAmountCompact(totalPurchasesAmt)}",
                    subtitle = "Billed amount",
                    icon = Icons.Outlined.ShoppingBag,
                    iconTint = CustomerSuccessGreen,
                    iconBg = CustomerSuccessGreenBg,
                    modifier = Modifier.weight(1f),
                    testTag = "kpi_purchases_total_amount"
                )
            }
        }

        // Grouped Month List
        if (purchases.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "No purchases found for this customer.",
                        fontSize = 14.sp,
                        color = CustomerTextMuted
                    )
                }
            }
        } else {
            purchases.forEach { monthlyGroup ->
                item {
                    Text(
                        text = monthlyGroup.monthYearText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = CustomerTextMuted,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                items(monthlyGroup.bills, key = { it.billId }) { bill ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectBill(bill.saleWithItems) }
                            .testTag("purchase_bill_row_${bill.receiptNumber}"),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = CustomerCardBg),
                        border = BorderStroke(1.dp, CustomerBorderColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CustomerPaleIndigoBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ReceiptLong,
                                    contentDescription = null,
                                    tint = CustomerPrimaryIndigo,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Bill #${bill.receiptNumber}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CustomerTextPrimary
                                )
                                Text(
                                    text = bill.formattedDateTime,
                                    fontSize = 11.sp,
                                    color = CustomerTextMuted
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "$currencySymbol${String.format(Locale.US, "%,.2f", bill.totalAmount)}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CustomerTextPrimary
                                )

                                Surface(
                                    color = when (bill.statusText) {
                                        "Paid" -> CustomerSuccessGreenBg
                                        "Pending", "Credit" -> CustomerAlertRedBg
                                        "Partial" -> CustomerWarningAmberBg
                                        else -> Color(0xFFF1F5F9)
                                    },
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = bill.statusText,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = when (bill.statusText) {
                                            "Paid" -> CustomerSuccessGreen
                                            "Pending", "Credit" -> CustomerAlertRed
                                            "Partial" -> CustomerWarningAmber
                                            else -> CustomerTextMuted
                                        },
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = CustomerTextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

// ==========================================
// TAB 3: PAYMENTS CONTENT
// ==========================================
@Composable
private fun PaymentsTabContent(
    metrics: CustomerOverviewMetrics,
    payments: List<CustomerPaymentItem>,
    currencySymbol: String,
    onReceivePayment: () -> Unit,
    onSendReminder: () -> Unit
) {
    val totalReceived = remember(payments) { payments.filter { !it.isReversed }.sumOf { it.amount } }
    val lastPaymentDate = remember(payments) {
        payments.firstOrNull { !it.isReversed }?.formattedDateTime?.split(" ")?.firstOrNull() ?: "-"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(modifier = Modifier.height(2.dp)) }

        // 4 KPI Cards (2x2)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DetailKpiBox(
                        title = "Total Received",
                        value = "$currencySymbol${formatAmountCompact(totalReceived)}",
                        subtitle = "Settled payments",
                        icon = Icons.Outlined.Payments,
                        iconTint = CustomerSuccessGreen,
                        iconBg = CustomerSuccessGreenBg,
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_payments_total_received"
                    )

                    DetailKpiBox(
                        title = "Outstanding",
                        value = "$currencySymbol${formatAmountCompact(metrics.outstandingAmount)}",
                        subtitle = if (metrics.isCleared) "All settled" else "${metrics.pendingBillsCount} bills due",
                        icon = Icons.Default.Warning,
                        iconTint = if (metrics.isCleared) CustomerSuccessGreen else CustomerAlertRed,
                        iconBg = if (metrics.isCleared) CustomerSuccessGreenBg else CustomerAlertRedBg,
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_payments_outstanding"
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DetailKpiBox(
                        title = "Last Payment",
                        value = lastPaymentDate,
                        subtitle = "Recent settlement",
                        icon = Icons.Outlined.History,
                        iconTint = CustomerPrimaryIndigo,
                        iconBg = CustomerPaleIndigoBg,
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_payments_last_date"
                    )

                    DetailKpiBox(
                        title = "Payments Count",
                        value = "${payments.count { !it.isReversed }}",
                        subtitle = "Total collections",
                        icon = Icons.Outlined.ReceiptLong,
                        iconTint = Color(0xFF7E22CE),
                        iconBg = Color(0xFFF3E8FF),
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_payments_count"
                    )
                }
            }
        }

        // Receive Payment Action Button & Send Reminder (if outstanding > 0)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onReceivePayment,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("btn_receive_payment"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CustomerPrimaryIndigo)
                ) {
                    Icon(imageVector = Icons.Outlined.Payments, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "+ Receive Payment",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }

                if (metrics.outstandingAmount > 0.001) {
                    OutlinedButton(
                        onClick = onSendReminder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("btn_send_payment_reminder"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CustomerWarningAmber)
                    ) {
                        Icon(imageVector = Icons.Outlined.Chat, contentDescription = null, tint = CustomerWarningAmber)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Send Payment Reminder",
                            color = CustomerWarningAmber,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // Payment History Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Payment History",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = CustomerTextPrimary
                )
            }
        }

        // Payment Rows
        if (payments.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "No payments received yet for this customer.",
                        fontSize = 14.sp,
                        color = CustomerTextMuted
                    )
                }
            }
        } else {
            items(payments, key = { it.paymentId }) { pay ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_row_${pay.paymentNumber}"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CustomerCardBg),
                    border = BorderStroke(1.dp, CustomerBorderColor)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Payment Method Icon
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(CustomerSuccessGreenBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when {
                                    pay.paymentMethod.contains("UPI", ignoreCase = true) -> Icons.Outlined.QrCode
                                    pay.paymentMethod.contains("CARD", ignoreCase = true) -> Icons.Outlined.CreditCard
                                    else -> Icons.Outlined.Payments
                                },
                                contentDescription = pay.paymentMethod,
                                tint = CustomerSuccessGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$currencySymbol${String.format(Locale.US, "%,.2f", pay.amount)}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = CustomerTextPrimary
                            )
                            Text(
                                text = pay.formattedDateTime,
                                fontSize = 11.sp,
                                color = CustomerTextMuted
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = pay.paymentMethod,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CustomerTextPrimary
                                )
                                if (pay.referenceBillText.isNotBlank()) {
                                    Text(
                                        text = " · ${pay.referenceBillText}",
                                        fontSize = 11.sp,
                                        color = CustomerTextMuted
                                    )
                                }
                            }

                            Surface(
                                color = if (pay.isReversed) CustomerAlertRedBg else CustomerSuccessGreenBg,
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                Text(
                                    text = if (pay.isReversed) "Reversed" else "Received",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (pay.isReversed) CustomerAlertRed else CustomerSuccessGreen,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

// ==========================================
// TAB 4: INSIGHTS CONTENT
// ==========================================
@Composable
private fun InsightsTabContent(
    insights: CustomerInsightsData,
    currencySymbol: String,
    onSelectBill: (SaleWithItems) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(modifier = Modifier.height(2.dp)) }

        // 4 KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DetailKpiBox(
                        title = "Total Spent",
                        value = "$currencySymbol${formatAmountCompact(insights.totalSpent)}",
                        subtitle = "Lifetime value",
                        icon = Icons.Outlined.ShoppingBag,
                        iconTint = CustomerPrimaryIndigo,
                        iconBg = CustomerPaleIndigoBg,
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_insights_total_spent"
                    )

                    DetailKpiBox(
                        title = "Total Bills",
                        value = "${insights.totalBills}",
                        subtitle = "Visits completed",
                        icon = Icons.Outlined.ReceiptLong,
                        iconTint = CustomerSuccessGreen,
                        iconBg = CustomerSuccessGreenBg,
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_insights_total_bills"
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DetailKpiBox(
                        title = "Avg. Bill Value",
                        value = "$currencySymbol${formatAmountCompact(insights.avgBillValue)}",
                        subtitle = "Per order",
                        icon = Icons.Outlined.Timeline,
                        iconTint = Color(0xFF0284C7),
                        iconBg = Color(0xFFE0F2FE),
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_insights_avg_bill"
                    )

                    DetailKpiBox(
                        title = "Visit Frequency",
                        value = "${insights.visitFrequencyPerMonth}",
                        subtitle = "Visits / month",
                        icon = Icons.Outlined.History,
                        iconTint = Color(0xFF7E22CE),
                        iconBg = Color(0xFFF3E8FF),
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_insights_visit_frequency"
                    )
                }
            }
        }

        // SPENDING TREND LINE CHART CARD
        item {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("card_spending_trend"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CustomerCardBg),
                border = BorderStroke(1.dp, CustomerBorderColor)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Spending Trend",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = CustomerTextPrimary
                        )

                        Surface(
                            color = CustomerPaleIndigoBg,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "Monthly",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CustomerPrimaryIndigo,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Render Canvas Line Chart
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    ) {
                        SpendingTrendChart(points = insights.spendingTrend)
                    }
                }
            }
        }

        // TOP ITEMS & PAYMENT METHOD CARDS ROW
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Top Items Card
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("card_top_items"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CustomerCardBg),
                    border = BorderStroke(1.dp, CustomerBorderColor)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Top Items Purchased",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = CustomerTextPrimary
                        )

                        if (insights.topProducts.isEmpty()) {
                            Text("No items purchased yet.", fontSize = 12.sp, color = CustomerTextMuted)
                        } else {
                            insights.topProducts.forEach { item ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.productName,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = CustomerTextPrimary
                                        )
                                        Text(
                                            text = "${item.quantitySold} pcs",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = CustomerPrimaryIndigo
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { (item.percentageOfTotal / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp)),
                                        color = CustomerPrimaryIndigo,
                                        trackColor = CustomerPaleIndigoBg
                                    )
                                }
                            }
                        }
                    }
                }

                // Payment Method Distribution Card
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("card_payment_methods"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CustomerCardBg),
                    border = BorderStroke(1.dp, CustomerBorderColor)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Payment Method Share",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = CustomerTextPrimary
                        )

                        if (insights.paymentDistribution.isEmpty()) {
                            Text("No payment methods recorded yet.", fontSize = 12.sp, color = CustomerTextMuted)
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Donut Chart in Box
                                Box(
                                    modifier = Modifier.size(90.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    PaymentDonutChart(shares = insights.paymentDistribution)
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "${insights.totalBills}",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = CustomerTextPrimary
                                        )
                                        Text(
                                            text = "Bills",
                                            fontSize = 10.sp,
                                            color = CustomerTextMuted
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(16.dp))

                                // Legend
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    insights.paymentDistribution.forEach { share ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .clip(CircleShape)
                                                        .background(share.color)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = share.methodName,
                                                    fontSize = 12.sp,
                                                    color = CustomerTextPrimary
                                                )
                                            }
                                            Text(
                                                text = "${share.percentage}%",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = CustomerTextPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // PURCHASE BEHAVIOR: Days Between Visits & Highest Bill
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Avg Days Between Visits
                insights.avgDaysBetweenPurchases?.let { days ->
                    DetailKpiBox(
                        title = "Purchase Frequency",
                        value = "$days days",
                        subtitle = "Avg. between orders",
                        icon = Icons.Outlined.History,
                        iconTint = Color(0xFF0D9488),
                        iconBg = Color(0xFFCCFBF1),
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_insights_purchase_frequency"
                    )
                }

                // Highest Bill Card
                insights.highestBill?.let { highest ->
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSelectBill(highest.saleWithItems) }
                            .testTag("card_highest_bill"),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = CustomerCardBg),
                        border = BorderStroke(1.dp, CustomerBorderColor)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Highest Bill",
                                fontSize = 11.sp,
                                color = CustomerTextMuted
                            )
                            Text(
                                text = "$currencySymbol${String.format(Locale.US, "%,.2f", highest.totalAmount)}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = CustomerTextPrimary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Bill #${highest.receiptNumber}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CustomerPrimaryIndigo
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = CustomerTextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

// ==========================================
// REUSABLE COMPONENTS
// ==========================================

@Composable
private fun DetailKpiBox(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    Card(
        modifier = modifier.testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CustomerCardBg),
        border = BorderStroke(1.dp, CustomerBorderColor)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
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
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = CustomerTextPrimary
                )
                Text(
                    text = title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = CustomerTextPrimary
                )
                Text(
                    text = subtitle,
                    fontSize = 10.sp,
                    color = CustomerTextMuted
                )
            }
        }
    }
}

@Composable
private fun ContactActionButton(
    title: String,
    icon: ImageVector,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String = ""
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        color = if (enabled) bg else Color(0xFFF1F5F9),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (enabled) tint else CustomerTextMuted.copy(alpha = 0.5f),
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) CustomerTextPrimary else CustomerTextMuted.copy(alpha = 0.5f)
            )
        }
    }
}

@Composable
private fun SpendingTrendChart(points: List<CustomerSpendingTrendPoint>) {
    if (points.isEmpty()) return

    val maxAmount = remember(points) {
        val m = points.maxOfOrNull { it.amount } ?: 1.0
        if (m > 0) m else 1000.0
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height - 25f // leave space for bottom labels
        val stepX = w / (points.size - 1).coerceAtLeast(1)

        val path = Path()
        val fillPath = Path()

        points.forEachIndexed { index, pt ->
            val x = index * stepX
            val ratio = (pt.amount / maxAmount).toFloat().coerceIn(0f, 1f)
            val y = h - (ratio * (h - 20f))

            if (index == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }

        fillPath.lineTo((points.size - 1) * stepX, h)
        fillPath.close()

        // Draw gradient fill under line
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(CustomerPrimaryIndigo.copy(alpha = 0.25f), Color.Transparent)
            )
        )

        // Draw line
        drawPath(
            path = path,
            color = CustomerPrimaryIndigo,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )

        // Draw point dots
        points.forEachIndexed { index, pt ->
            val x = index * stepX
            val ratio = (pt.amount / maxAmount).toFloat().coerceIn(0f, 1f)
            val y = h - (ratio * (h - 20f))

            drawCircle(
                color = Color.White,
                radius = 5.dp.toPx(),
                center = Offset(x, y)
            )
            drawCircle(
                color = CustomerPrimaryIndigo,
                radius = 3.dp.toPx(),
                center = Offset(x, y)
            )
        }
    }

    // Bottom Labels
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 115.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        points.forEach { pt ->
            Text(
                text = pt.periodLabel,
                fontSize = 10.sp,
                color = CustomerTextMuted,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun PaymentDonutChart(shares: List<CustomerPaymentMethodShare>) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val strokeWidth = 14.dp.toPx()
        val radius = (size.minDimension - strokeWidth) / 2f
        val center = Offset(size.width / 2f, size.height / 2f)

        var startAngle = -90f
        shares.forEach { share ->
            val sweepAngle = (share.percentage / 100f) * 360f
            if (sweepAngle > 0f) {
                drawArc(
                    color = share.color,
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                )
                startAngle += sweepAngle
            }
        }
    }
}

@Composable
private fun EditCustomerDialog(
    customer: CustomerEntity,
    onDismiss: () -> Unit,
    onSave: (CustomerEntity) -> Unit
) {
    var name by remember { mutableStateOf(customer.name) }
    var phone by remember { mutableStateOf(customer.phone) }
    var address by remember { mutableStateOf(customer.address) }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Customer", fontWeight = FontWeight.Bold, color = CustomerTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Customer Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_edit_cust_name")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_edit_cust_phone")
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address / City") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        customer.copy(
                            name = name.trim(),
                            phone = phone.trim(),
                            address = address.trim()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = CustomerPrimaryIndigo)
            ) {
                Text("Save Changes")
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

private fun launchSms(context: Context, phone: String) {
    if (phone.isBlank()) return
    try {
        val cleanPhone = phone.replace(Regex("[^0-9+]"), "")
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$cleanPhone"))
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "Cannot open messaging app: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
    }
}

private fun formatAmountCompact(amount: Double): String {
    return if (amount >= 100000) {
        String.format(Locale.US, "%,.0f", amount)
    } else {
        String.format(Locale.US, "%,.2f", amount)
    }
}
