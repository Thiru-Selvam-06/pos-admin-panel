package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.hardware.HardwareManager
import com.example.data.model.CashDrawerMovementEntity
import com.example.data.model.CashSessionEntity
import com.example.data.model.StructuredPosError
import com.example.data.util.LocalBackupManager
import com.example.ui.viewmodel.PosViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val IndigoPrimary = Color(0xFF4338CA)
private val IndigoBg = Color(0xFFEEF2FF)
private val SlateDark = Color(0xFF0F172A)
private val SlateMuted = Color(0xFF64748B)
private val EmeraldGreen = Color(0xFF15803D)

/**
 * Cash Drawer Financial Management & Session Reconciliation Dialog.
 * Distinct from operational Expenses: tracks Opening Float, Cash Sales, Cash Deposits,
 * Authorized Cash Withdrawals (Safe drop / Bank deposit / Petty cash), and Closing Variance.
 * Also provides a direct button to fire the physical RJ11 Cash Drawer Kick pulse (`ESC p m t1 t2`).
 */
@Composable
fun CashDrawerManagementDialog(
    viewModel: PosViewModel,
    currencySymbol: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val hardwareManager = remember { HardwareManager.getInstance(context) }
    val activeSession by viewModel.activeCashSession.collectAsStateWithLifecycle()
    val allMovements by viewModel.allCashMovements.collectAsStateWithLifecycle()

    var selectedActionTab by remember { mutableStateOf("OVERVIEW") } // OVERVIEW, DEPOSIT, WITHDRAW, RECONCILE
    var amountInput by remember { mutableStateOf("") }
    var reasonInput by remember { mutableStateOf("Bank deposit") }
    var approvalRefInput by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("cash_drawer_management_dialog"),
            color = Color(0xFFF8FAFC)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Surface(color = Color.White, shadowElevation = 2.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = SlateDark)
                            }
                            Column {
                                Text(
                                    text = "Cash Drawer & Session",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = SlateDark
                                )
                                Text(
                                    text = "RJ11 Kick (ATPOS/ELCONS/LACMO/RETSOL) & Cash Reconciliation",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateMuted
                                )
                            }
                        }

                        // Physical RJ11 Kick Button (POS-002/POS-015: honest connection verification)
                        Button(
                            onClick = {
                                val result = hardwareManager.kickCashDrawer()
                                statusMessage = if (result) {
                                    "RJ11 Cash Drawer Kick pulse sent to connected thermal printer."
                                } else {
                                    "No thermal printer is connected. Connect a Bluetooth RJ11 printer in Printer Customization first."
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .testTag("cash_drawer_kick_btn")
                        ) {
                            Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Kick Drawer", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (statusMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = IndigoBg,
                            border = BorderStroke(1.dp, Color(0xFFC7D2FE)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = statusMessage ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = IndigoPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { statusMessage = null }, modifier = Modifier.size(24.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = IndigoPrimary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    // Active Session Summary Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (activeSession != null) "Active Cash Session #${activeSession!!.id}" else "No Open Cash Session",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateDark
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (activeSession != null) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)
                                ) {
                                    Text(
                                        text = if (activeSession != null) "OPEN" else "CLOSED",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (activeSession != null) EmeraldGreen else Color(0xFFDC2626)
                                    )
                                }
                            }

                            if (activeSession == null) {
                                Text(
                                    text = "Start a cash drawer session by entering your opening float.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMuted
                                )
                                OutlinedTextField(
                                    value = amountInput,
                                    onValueChange = { amountInput = it },
                                    label = { Text("Opening Cash Float ($currencySymbol)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("input_opening_cash_float")
                                )
                                Button(
                                    onClick = {
                                        val opening = amountInput.toDoubleOrNull() ?: 0.0
                                        viewModel.openCashSession(opening, "Owner", "Shift Opening Float")
                                        amountInput = ""
                                        statusMessage = "Cash session opened with $currencySymbol${"%.2f".format(Locale.US, opening)}"
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("btn_open_cash_session"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
                                ) {
                                    Text("Open Cash Session", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                val s = activeSession!!
                                HorizontalDivider(color = Color(0xFFF1F5F9))
                                CashMetricRow("Opening Cash Float", s.openingCash, currencySymbol)
                                CashMetricRow("+ Cash Sales", s.cashSales, currencySymbol, EmeraldGreen)
                                CashMetricRow("+ Cash Deposits / Top-Ups", s.cashDeposits, currencySymbol, IndigoPrimary)
                                CashMetricRow("- Cash Withdrawals / Safe Drops", s.cashWithdrawals, currencySymbol, Color(0xFFDC2626))
                                HorizontalDivider(color = Color(0xFFE2E8F0))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Expected Cash in Drawer", fontWeight = FontWeight.ExtraBold, color = SlateDark)
                                    Text(
                                        text = "$currencySymbol${"%.2f".format(Locale.US, s.expectedClosingCash)}",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 18.sp,
                                        color = IndigoPrimary
                                    )
                                }
                            }
                        }
                    }

                    // Action Tabs when session is open
                    if (activeSession != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "DEPOSIT" to "Cash Deposit",
                                "WITHDRAW" to "Cash Withdrawal",
                                "RECONCILE" to "Close & Reconcile"
                            ).forEach { (key, label) ->
                                val selected = selectedActionTab == key
                                OutlinedButton(
                                    onClick = { selectedActionTab = key },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (selected) IndigoPrimary else Color.White,
                                        contentColor = if (selected) Color.White else SlateDark
                                    )
                                ) {
                                    Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }

                        if (selectedActionTab in listOf("DEPOSIT", "WITHDRAW", "RECONCILE")) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = when (selectedActionTab) {
                                            "DEPOSIT" -> "Record Cash Deposit / Float Top-Up"
                                            "WITHDRAW" -> "Record Authorized Cash Withdrawal"
                                            else -> "Close & Reconcile Cash Drawer"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = SlateDark
                                    )

                                    OutlinedTextField(
                                        value = amountInput,
                                        onValueChange = { amountInput = it },
                                        label = {
                                            Text(
                                                if (selectedActionTab == "RECONCILE") "Physical Counted Cash ($currencySymbol) *"
                                                else "Amount ($currencySymbol) *"
                                            )
                                        },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    if (selectedActionTab == "WITHDRAW") {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            listOf("Bank deposit", "Safe drop", "Petty cash", "Owner withdrawal").forEach { preset ->
                                                FilterChip(
                                                    selected = reasonInput == preset,
                                                    onClick = { reasonInput = preset },
                                                    label = { Text(preset, fontSize = 11.sp) }
                                                )
                                            }
                                        }
                                        OutlinedTextField(
                                            value = reasonInput,
                                            onValueChange = { reasonInput = it },
                                            label = { Text("Reason *") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = approvalRefInput,
                                            onValueChange = { approvalRefInput = it },
                                            label = { Text("Authorized By / Reference (Optional)") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    } else {
                                        OutlinedTextField(
                                            value = notesInput,
                                            onValueChange = { notesInput = it },
                                            label = { Text("Notes / Remarks") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }

                                    Button(
                                        onClick = {
                                            val amt = amountInput.toDoubleOrNull()
                                            if (amt == null || amt < 0.0) {
                                                statusMessage = "Please enter a valid amount."
                                                return@Button
                                            }
                                            when (selectedActionTab) {
                                                "DEPOSIT" -> {
                                                    viewModel.recordCashDeposit(amt, notesInput.ifBlank { "Cash float top-up" }, "Owner")
                                                    statusMessage = "Recorded cash deposit of $currencySymbol${"%.2f".format(Locale.US, amt)}"
                                                }
                                                "WITHDRAW" -> {
                                                    viewModel.recordCashWithdrawal(amt, reasonInput, "Owner", approvalRefInput, notesInput)
                                                    statusMessage = "Recorded cash withdrawal of $currencySymbol${"%.2f".format(Locale.US, amt)} ($reasonInput)"
                                                }
                                                "RECONCILE" -> {
                                                    val expected = activeSession?.expectedClosingCash ?: 0.0
                                                    val variance = amt - expected
                                                    viewModel.closeAndReconcileCashSession(amt, "Owner", notesInput)
                                                    statusMessage = "Session closed. Counted: $currencySymbol${"%.2f".format(Locale.US, amt)} | Variance: $currencySymbol${"%.2f".format(Locale.US, variance)}"
                                                }
                                            }
                                            amountInput = ""
                                            notesInput = ""
                                            selectedActionTab = "OVERVIEW"
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
                                    ) {
                                        Text(
                                            text = when (selectedActionTab) {
                                                "DEPOSIT" -> "Save Cash Deposit"
                                                "WITHDRAW" -> "Confirm Cash Withdrawal"
                                                else -> "Complete Reconciliation & Close Session"
                                            },
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Movement History
                    Text(
                        text = "Recent Cash Drawer Movements (${allMovements.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = SlateDark
                    )

                    allMovements.take(15).forEach { mov ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${mov.movementType} • ${mov.reason}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = SlateDark
                                    )
                                    Text(
                                        text = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(mov.timestamp)),
                                        fontSize = 11.sp,
                                        color = SlateMuted
                                    )
                                }
                                Text(
                                    text = "${if (mov.movementType == "WITHDRAWAL") "-" else "+"}$currencySymbol${"%.2f".format(Locale.US, mov.amount)}",
                                    fontWeight = FontWeight.Bold,
                                    color = if (mov.movementType == "WITHDRAWAL") Color(0xFFDC2626) else EmeraldGreen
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

@Composable
private fun CashMetricRow(label: String, amount: Double, currencySymbol: String, valueColor: Color = SlateDark) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
        Text(
            text = "$currencySymbol${"%.2f".format(Locale.US, amount)}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

/**
 * Help, Guided Tutorials, Feedback, Problem Reporting & Local Encrypted Backup Dialog.
 */
@Composable
fun HelpAndSupportCenterDialog(
    viewModel: PosViewModel,
    onStartGuidedTutorial: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.storeSettings.collectAsStateWithLifecycle()
    val feedbackList by viewModel.allFeedback.collectAsStateWithLifecycle()
    val problemList by viewModel.allProblemReports.collectAsStateWithLifecycle()

    var activeSection by remember { mutableStateOf("TUTORIALS") } // TUTORIALS, GUIDE, FEEDBACK, BUG_REPORT, BACKUP
    var guideSearchQuery by remember { mutableStateOf("") }
    var expandedGuideId by remember { mutableStateOf<String?>(PosGuideContent.sections.firstOrNull()?.id) }

    var feedbackRating by remember { mutableIntStateOf(5) }
    var feedbackCategory by remember { mutableStateOf("Billing") }
    var feedbackComment by remember { mutableStateOf("") }

    var bugSection by remember { mutableStateOf("Printer / Cash Drawer") }
    var bugErrorCode by remember { mutableStateOf(StructuredPosError.PRINTER_CONNECTION_TIMEOUT.code) }
    var bugDescription by remember { mutableStateOf("") }

    var backupPassphrase by remember { mutableStateOf("") }
    var restorePassphrase by remember { mutableStateOf("") }
    var restorePayloadInput by remember { mutableStateOf("") }
    var encryptedOutput by remember { mutableStateOf("") }
    var localSnapshots by remember {
        mutableStateOf(com.example.data.util.PosBackupRestoreEngine.listLocalBackupSnapshots(context))
    }
    var isBackupBusy by remember { mutableStateOf(false) }
    var bannerNotice by remember { mutableStateOf<String?>(null) }
    var isBannerError by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("help_and_support_dialog"),
            color = Color(0xFFF8FAFC)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Surface(color = Color.White, shadowElevation = 2.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = SlateDark)
                        }
                        Column {
                            Text(
                                text = "Help, Tutorials & Support Center",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = SlateDark
                            )
                            Text(
                                text = "Guided tours, 9-section manual, feedback, bug reports & encrypted backup",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateMuted
                            )
                        }
                    }
                }

                // Section Selector Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .align(Alignment.CenterHorizontally)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    listOf(
                        "TUTORIALS" to "Tour",
                        "GUIDE" to "Guide",
                        "FEEDBACK" to "Feedback",
                        "BUG_REPORT" to "Bug",
                        "BACKUP" to "Backup"
                    ).forEach { (id, label) ->
                        val selected = activeSection == id
                        OutlinedButton(
                            onClick = {
                                activeSection = id
                                bannerNotice = null
                                isBannerError = false
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) IndigoPrimary else Color.White,
                                contentColor = if (selected) Color.White else SlateDark
                            )
                        ) {
                            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (bannerNotice != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isBannerError) Color(0xFFFEF2F2) else Color(0xFFDCFCE7),
                            border = BorderStroke(1.dp, if (isBannerError) Color(0xFFFECACA) else Color(0xFFBBF7D0)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = bannerNotice ?: "",
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isBannerError) Color(0xFFDC2626) else EmeraldGreen
                            )
                        }
                    }

                    when (activeSection) {
                        "TUTORIALS" -> {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Interactive Guided Product Tours",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = SlateDark
                                    )
                                    Text(
                                        text = "Replay any contextual tutorial or reset tutorial progress without affecting your products, bills, or business data.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateMuted
                                    )

                                    listOf(
                                        Triple(1, "Step 1: Add First Product & Photo Tour", "Learn how to add products with Camera/Gallery photos & stock."),
                                        Triple(2, "Step 2: Fast Billing & Live Barcode Tour", "Scan barcodes directly into the cart and settle payments."),
                                        Triple(3, "Step 3: Dynamic Weighted-Average Inventory", "Understand purchase receipts, weighted-average cost & margins."),
                                        Triple(5, "Step 5: Thermal Printer & Cash Drawer Hub", "Configure 58mm/80mm ESC/POS printing and RJ11 drawer kicks.")
                                    ).forEach { (stepIdx, title, subtitle) ->
                                        OutlinedCard(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    onDismiss()
                                                    onStartGuidedTutorial(stepIdx)
                                                },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = CardDefaults.outlinedCardColors(containerColor = Color(0xFFF8FAFC))
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(title, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = SlateDark)
                                                    Text(subtitle, fontSize = 11.5.sp, color = SlateMuted)
                                                }
                                                Icon(Icons.Default.PlayCircleFilled, contentDescription = "Start", tint = IndigoPrimary)
                                            }
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            viewModel.resetAllTutorials()
                                            isBannerError = false
                                            bannerNotice = "All tutorial completion flags reset. Your store data is untouched."
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("btn_reset_all_tutorials"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Reset All Tutorials (Replay Welcome Tour)", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        "GUIDE" -> {
                            OutlinedTextField(
                                value = guideSearchQuery,
                                onValueChange = { guideSearchQuery = it },
                                label = { Text("Search 9-section store guide...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("guide_search_input")
                            )

                            val filteredSections = remember(guideSearchQuery) {
                                if (guideSearchQuery.isBlank()) {
                                    PosGuideContent.sections
                                } else {
                                    val q = guideSearchQuery.trim()
                                    PosGuideContent.sections.filter { sec ->
                                        sec.title.contains(q, ignoreCase = true) ||
                                            sec.summary.contains(q, ignoreCase = true) ||
                                            sec.steps.any { it.contains(q, ignoreCase = true) }
                                    }
                                }
                            }

                            filteredSections.forEach { section ->
                                val isExpanded = expandedGuideId == section.id
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            expandedGuideId = if (isExpanded) null else section.id
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    border = BorderStroke(1.dp, if (isExpanded) IndigoPrimary else Color(0xFFE2E8F0))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .background(IndigoBg),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "${section.number}",
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 12.sp,
                                                        color = IndigoPrimary
                                                    )
                                                }
                                                Column {
                                                    Text(
                                                        text = section.title,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 14.sp,
                                                        color = SlateDark
                                                    )
                                                    Text(
                                                        text = section.summary,
                                                        fontSize = 11.5.sp,
                                                        color = SlateMuted
                                                    )
                                                }
                                            }
                                            Icon(
                                                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                contentDescription = if (isExpanded) "Collapse" else "Expand",
                                                tint = SlateMuted
                                            )
                                        }

                                        if (isExpanded) {
                                            HorizontalDivider(color = Color(0xFFF1F5F9))
                                            section.steps.forEachIndexed { idx, stepText ->
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.Top
                                                ) {
                                                    Text(
                                                        text = "${idx + 1}.",
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.5.sp,
                                                        color = IndigoPrimary
                                                    )
                                                    Text(
                                                        text = stepText,
                                                        fontSize = 12.5.sp,
                                                        lineHeight = 18.sp,
                                                        color = SlateDark
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        "FEEDBACK" -> {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text("Share Product Feedback", fontWeight = FontWeight.Bold, color = SlateDark)
                                    Text(
                                        text = "Status: LOCAL FEEDBACK STORAGE & EXPORT FUNCTIONAL (Remote support server not configured).",
                                        fontSize = 11.sp,
                                        color = IndigoPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )

                                    // 1-5 Star Rating (Optional)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text("Rating:", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        (1..5).forEach { star ->
                                            IconButton(
                                                onClick = { feedbackRating = star },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (star <= feedbackRating) Icons.Default.Star else Icons.Outlined.StarOutline,
                                                    contentDescription = "$star stars",
                                                    tint = if (star <= feedbackRating) Color(0xFFF59E0B) else SlateMuted
                                                )
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = feedbackCategory,
                                        onValueChange = { feedbackCategory = it },
                                        label = { Text("Feature Area (Billing, Inventory, Printer, etc.)") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    OutlinedTextField(
                                        value = feedbackComment,
                                        onValueChange = { feedbackComment = it },
                                        label = { Text("Your Feedback or Suggestion *") },
                                        minLines = 3,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("input_feedback_comment")
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                if (feedbackComment.isBlank()) {
                                                    bannerNotice = "Please enter your feedback comment."
                                                    return@Button
                                                }
                                                viewModel.submitFeedback(feedbackRating, feedbackCategory, feedbackComment)
                                                feedbackComment = ""
                                                bannerNotice = "Feedback saved locally in Room database (SAVED_LOCALLY)."
                                            },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
                                        ) {
                                            Text("Save Locally", fontWeight = FontWeight.Bold)
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                if (feedbackComment.isBlank()) {
                                                    bannerNotice = "Enter feedback text before sharing."
                                                    return@OutlinedButton
                                                }
                                                viewModel.submitFeedback(feedbackRating, feedbackCategory, feedbackComment)
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_SUBJECT, "Mark OS Feedback [$feedbackCategory]")
                                                    putExtra(Intent.EXTRA_TEXT, "Rating: $feedbackRating/5\nCategory: $feedbackCategory\nComment: $feedbackComment")
                                                }
                                                context.startActivity(Intent.createChooser(shareIntent, "Export Feedback"))
                                                feedbackComment = ""
                                            },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Share / Export", fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    if (feedbackList.isNotEmpty()) {
                                        HorizontalDivider()
                                        Text("Saved Feedback (${feedbackList.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        feedbackList.take(5).forEach { item ->
                                            Text(
                                                text = "• [${item.referenceId}] (${item.status}) ${item.category}: ${item.comment}",
                                                fontSize = 12.sp,
                                                color = SlateMuted
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        "BUG_REPORT" -> {
                            val diagnosticPreview = remember(bugSection, bugErrorCode, settings) {
                                LocalBackupManager.buildSanitizedDiagnosticsJson(
                                    affectedSection = bugSection,
                                    errorCode = bugErrorCode,
                                    languageCode = settings?.languageCode ?: "en",
                                    printerStatus = "DISCONNECTED",
                                    paperWidthMm = settings?.paperWidthMm ?: 58,
                                    activeCashSessionOpen = false
                                )
                            }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("Report a Problem (With Sanitized Diagnostics)", fontWeight = FontWeight.Bold, color = SlateDark)
                                    Text(
                                        text = "Status: LOCAL BUG REPORT FUNCTIONAL; REMOTE ADMIN SUBMISSION NOT CONFIGURED",
                                        fontSize = 11.sp,
                                        color = Color(0xFFB45309),
                                        fontWeight = FontWeight.SemiBold
                                    )

                                    OutlinedTextField(
                                        value = bugSection,
                                        onValueChange = { bugSection = it },
                                        label = { Text("Affected Module") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    OutlinedTextField(
                                        value = bugDescription,
                                        onValueChange = { bugDescription = it },
                                        label = { Text("Describe what happened *") },
                                        minLines = 3,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("input_bug_description")
                                    )

                                    Text(
                                        text = "Sanitized Diagnostic Payload (PINs, OTPs & phones excluded):",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SlateMuted
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFF1F5F9),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = diagnosticPreview,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            color = SlateDark,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                if (bugDescription.isBlank()) {
                                                    bannerNotice = "Please describe the problem."
                                                    return@Button
                                                }
                                                viewModel.submitProblemReport(
                                                    affectedSection = bugSection,
                                                    description = bugDescription,
                                                    errorCode = bugErrorCode,
                                                    diagnosticJson = diagnosticPreview
                                                )
                                                bugDescription = ""
                                                bannerNotice = "Problem report saved locally (SAVED_LOCALLY)."
                                            },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
                                        ) {
                                            Text("Save Report", fontWeight = FontWeight.Bold)
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                if (bugDescription.isBlank()) {
                                                    bannerNotice = "Enter problem description before exporting."
                                                    return@OutlinedButton
                                                }
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_SUBJECT, "Mark OS Diagnostic Bug Report [$bugSection]")
                                                    putExtra(Intent.EXTRA_TEXT, "Description:\n$bugDescription\n\nDiagnostics:\n$diagnosticPreview")
                                                }
                                                context.startActivity(Intent.createChooser(shareIntent, "Export Diagnostic Report"))
                                            },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text("Export Bundle", fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    if (problemList.isNotEmpty()) {
                                        HorizontalDivider()
                                        Text("Saved Problem Reports (${problemList.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        problemList.take(5).forEach { rep ->
                                            Text(
                                                text = "• [${rep.referenceId}] (${rep.status}) ${rep.affectedSection}: ${rep.description}",
                                                fontSize = 12.sp,
                                                color = SlateMuted
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        "BACKUP" -> {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Encrypted Local Backup & Restore (AES-256-GCM)",
                                        fontWeight = FontWeight.Bold,
                                        color = SlateDark
                                    )
                                    Text(
                                        text = "Exports ALL 26 store tables (products, sales, customers, inventory, staff, payroll, loyalty, settings & image manifest). Local offline storage only — automatic cloud backup is not configured in this release.",
                                        fontSize = 12.sp,
                                        color = SlateMuted
                                    )

                                    OutlinedTextField(
                                        value = backupPassphrase,
                                        onValueChange = { backupPassphrase = it },
                                        label = { Text("New Backup Passphrase (min 8 chars) *") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("input_backup_passphrase")
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            enabled = !isBackupBusy,
                                            onClick = {
                                                if (backupPassphrase.length < LocalBackupManager.MIN_NEW_BACKUP_PASSPHRASE_LENGTH) {
                                                    isBannerError = true
                                                    bannerNotice = "Passphrase must be at least ${LocalBackupManager.MIN_NEW_BACKUP_PASSPHRASE_LENGTH} characters."
                                                    return@Button
                                                }
                                                isBackupBusy = true
                                                viewModel.createEncryptedBackup(backupPassphrase, context) { res ->
                                                    isBackupBusy = false
                                                    res.onSuccess { summary ->
                                                        encryptedOutput = summary.encryptedEnvelope
                                                        localSnapshots = com.example.data.util.PosBackupRestoreEngine.listLocalBackupSnapshots(context)
                                                        isBannerError = false
                                                        bannerNotice = "Saved ${summary.fileName} (${summary.totalRecords} records, AES-256-GCM). Up to 14 local snapshots retained."
                                                    }.onFailure { err ->
                                                        isBannerError = true
                                                        bannerNotice = err.message ?: "Backup failed."
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("btn_create_encrypted_backup"),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
                                        ) {
                                            Text(if (isBackupBusy) "Working..." else "Create Backup", fontWeight = FontWeight.Bold)
                                        }

                                        if (encryptedOutput.isNotBlank()) {
                                            OutlinedButton(
                                                onClick = {
                                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"
                                                        putExtra(Intent.EXTRA_SUBJECT, "POS Encrypted Backup (AES-256-GCM)")
                                                        putExtra(Intent.EXTRA_TEXT, encryptedOutput)
                                                    }
                                                    context.startActivity(Intent.createChooser(shareIntent, "Export Encrypted Backup"))
                                                },
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Export", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    if (localSnapshots.isNotEmpty()) {
                                        HorizontalDivider(color = Color(0xFFF1F5F9))
                                        Text(
                                            text = "Saved Local Snapshots (${localSnapshots.size} / 14 max)",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = SlateDark
                                        )
                                        localSnapshots.take(5).forEach { snap ->
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = Color(0xFFF8FAFC),
                                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(10.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(snap.fileName, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SlateDark)
                                                        Text(
                                                            text = "${snap.sizeBytes / 1024} KB • ${SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(snap.lastModified))}",
                                                            fontSize = 11.sp,
                                                            color = SlateMuted
                                                        )
                                                    }
                                                    TextButton(
                                                        onClick = {
                                                            try {
                                                                restorePayloadInput = java.io.File(snap.absolutePath).readText(Charsets.UTF_8)
                                                                isBannerError = false
                                                                bannerNotice = "Loaded ${snap.fileName} into Restore box below. Enter passphrase to restore."
                                                            } catch (e: Exception) {
                                                                isBannerError = true
                                                                bannerNotice = "Unable to read snapshot file."
                                                            }
                                                        }
                                                    ) {
                                                        Text("Load", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = Color(0xFFE2E8F0))
                                    Text(
                                        text = "Atomic Transactional Restore",
                                        fontWeight = FontWeight.Bold,
                                        color = SlateDark
                                    )
                                    Text(
                                        text = "Passphrase & payload integrity are verified BEFORE live data is modified. Wrong passphrase or corrupted files never alter your existing database.",
                                        fontSize = 11.5.sp,
                                        color = SlateMuted
                                    )

                                    OutlinedTextField(
                                        value = restorePassphrase,
                                        onValueChange = { restorePassphrase = it },
                                        label = { Text("Backup Passphrase *") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("input_restore_passphrase")
                                    )

                                    OutlinedTextField(
                                        value = restorePayloadInput,
                                        onValueChange = { restorePayloadInput = it },
                                        label = { Text("Encrypted Backup Payload (or tap Load above)") },
                                        minLines = 3,
                                        maxLines = 5,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("input_restore_payload")
                                    )

                                    Button(
                                        enabled = !isBackupBusy && restorePayloadInput.isNotBlank(),
                                        onClick = {
                                            if (restorePassphrase.isBlank()) {
                                                isBannerError = true
                                                bannerNotice = "Enter the backup passphrase before restoring."
                                                return@Button
                                            }
                                            isBackupBusy = true
                                            viewModel.restoreEncryptedBackup(restorePayloadInput.trim(), restorePassphrase) { res ->
                                                isBackupBusy = false
                                                res.onSuccess { summary ->
                                                    isBannerError = false
                                                    bannerNotice = "Restore complete: ${summary.restoredRecords} records restored across ${summary.restoredTables} tables."
                                                    restorePassphrase = ""
                                                }.onFailure { err ->
                                                    isBannerError = true
                                                    bannerNotice = "Restore rejected: ${err.message ?: "Invalid passphrase or corrupted backup"}. Live store data was NOT modified."
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("btn_restore_encrypted_backup"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E))
                                    ) {
                                        Text("Verify & Restore Database", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }
}
