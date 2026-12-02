package com.example.ui.screens.billing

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.LocalAtm
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.data.model.CartItem
import com.example.data.model.CustomerEntity
import com.example.data.model.StoreSettingsEntity
import com.example.data.repository.VoucherValidationResult
import com.example.data.util.CurrencyFormatter

private val PrimaryIndigo = Color(0xFF4F46E5)
private val PrimaryIndigoLight = Color(0xFFEEF2FF)
private val BorderColor = Color(0xFFE2E8F0)
private val TextDark = Color(0xFF0F172A)
private val TextMuted = Color(0xFF64748B)
private val GreenColor = Color(0xFF16A34A)
private val GreenBg = Color(0xFFDCFCE7)
private val RedColor = Color(0xFFDC2626)
private val RedBg = Color(0xFFFEE2E2)
private val AmberColor = Color(0xFFD97706)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedCheckoutScreen(
    cartItems: List<CartItem>,
    settings: StoreSettingsEntity,
    tableName: String,
    allCustomers: List<CustomerEntity>,
    currencySymbol: String,
    onBackToProducts: () -> Unit,
    onClearCart: () -> Unit,
    onQuantityChange: (Long, Int) -> Unit,
    onSetQuantity: (Long, Int) -> Unit = { _, _ -> },
    onRemoveItem: (Long) -> Unit,
    onVariantQuantityChange: ((Long, Long, Int) -> Unit)? = null,
    onVariantSetQuantity: ((Long, Long, Int) -> Unit)? = null,
    onVariantRemoveItem: ((Long, Long) -> Unit)? = null,
    onCustomerChanged: (String, String) -> Unit = { _, _ -> },
    appliedVoucherCode: String = "",
    onApplyVoucherCode: (String) -> VoucherValidationResult = {
        VoucherValidationResult(false, message = "Vouchers not available")
    },
    onClearVoucherCode: () -> Unit = {},
    onCompleteAndPrint: (
        orderType: String,
        attendee: String,
        customerName: String,
        customerPhone: String,
        customerId: String,
        paymentMethod: String,
        amountTendered: Double,
        changeGiven: Double,
        calculation: CanonicalBillCalculationResult,
        billNote: String,
        splitAllocations: List<SplitAllocationItem>
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Back button returns to product selection with state preserved
    BackHandler {
        onBackToProducts()
    }

    // 1. ORDER TYPES
    val orderTypes = remember(context) {
        BillingConfigManager.getOrderTypes(context).filter { it.isEnabled }
    }
    var selectedOrderType by remember(orderTypes) {
        mutableStateOf(orderTypes.firstOrNull()?.name ?: "Dine-In")
    }

    // 2. ATTENDEE
    val attendeeConfig = remember(context) {
        BillingConfigManager.getAttendeeConfig(context)
    }
    var selectedAttendee by remember(attendeeConfig) {
        mutableStateOf(if (attendeeConfig.isEnabled) attendeeConfig.attendees.firstOrNull() ?: "Ravi" else "")
    }
    var showAttendeeDropdown by remember { mutableStateOf(false) }

    // 3. CUSTOMER DETAILS & LOYALTY (Board L Screen 3, 4, 5, 6)
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var selectedCustomerId by remember { mutableStateOf("") }
    var showCustomerSuggestions by remember { mutableStateOf(false) }
    var customerErrorText by remember { mutableStateOf<String?>(null) }
    var showLoyaltySearchModal by remember { mutableStateOf(false) }
    var showLoyaltyJoinModal by remember { mutableStateOf(false) }

    val linkedCustomer = remember(selectedCustomerId, customerName, customerPhone, allCustomers) {
        if (selectedCustomerId.isNotBlank()) {
            allCustomers.find { it.id == selectedCustomerId }
        } else if (customerPhone.isNotBlank()) {
            allCustomers.find { it.phone.trim() == customerPhone.trim() }
        } else if (customerName.isNotBlank() && !customerName.equals("Walk-in Customer", ignoreCase = true)) {
            allCustomers.find { it.name.trim().equals(customerName.trim(), ignoreCase = true) }
        } else null
    }

    // Live Wholesale Pricing Recalculation whenever the selected customer changes
    LaunchedEffect(linkedCustomer?.id, linkedCustomer?.name) {
        onCustomerChanged(linkedCustomer?.id ?: "", linkedCustomer?.name ?: "")
    }

    val matchingCustomers = remember(customerName, customerPhone, allCustomers) {
        if (customerName.isBlank() && customerPhone.isBlank()) {
            emptyList()
        } else {
            allCustomers.filter { c ->
                (customerPhone.isNotBlank() && c.phone.contains(customerPhone.trim(), ignoreCase = true)) ||
                        (customerName.isNotBlank() && c.name.contains(customerName.trim(), ignoreCase = true))
            }.take(4)
        }
    }

    // 4. CHARGES
    val availableCharges = remember {
        mutableStateListOf<BillChargeItem>().apply {
            addAll(BillingConfigManager.getAvailableCharges())
        }
    }

    // Auto-apply charge based on selected Order Type
    LaunchedEffect(selectedOrderType) {
        for (i in availableCharges.indices) {
            val charge = availableCharges[i]
            if (charge.autoApply && charge.applicableOrderTypes.any { it.equals(selectedOrderType, ignoreCase = true) }) {
                availableCharges[i] = charge.copy(isSelected = true)
            }
        }
    }

    var showSelectChargesSheet by remember { mutableStateOf(false) }

    // 5. DISCOUNTS
    var showAddDiscountSheet by remember { mutableStateOf(false) }
    var overallDiscountAmount by remember { mutableDoubleStateOf(0.0) }
    var overallDiscountPercent by remember { mutableDoubleStateOf(0.0) }
    val itemDiscountsMap = remember { mutableStateMapOf<Long, Double>() } // productId -> discount amt
    val itemAddOnsMap = remember { mutableStateMapOf<Long, Double>() } // productId -> addOn amt

    // 5b. VOUCHER CODE STATE
    var voucherCodeInput by remember(appliedVoucherCode) { mutableStateOf(appliedVoucherCode) }
    var voucherFeedbackText by remember { mutableStateOf<String?>(null) }
    var voucherFeedbackIsError by remember { mutableStateOf(false) }

    // 6. ITEM OPTIONS MODAL
    var itemForOptions by remember { mutableStateOf<CartItem?>(null) }

    // 7. BILL NOTE
    var billNote by remember { mutableStateOf(settings.receiptHeader.ifBlank { "Thank you. Visit Again!" }) }

    // 8. PAYMENT SECTIONS
    var paymentMode by remember { mutableStateOf("SINGLE") } // SINGLE or SPLIT
    var selectedSingleMethod by remember { mutableStateOf(PaymentMethodType.CASH) }
    var amountTenderedText by remember { mutableStateOf("") }
    var creditReceivedText by remember { mutableStateOf("0") }

    // Split Allocations
    val splitAllocations = remember {
        mutableStateListOf<SplitAllocationItem>()
    }

    // 9. LIVE BILL CALCULATION
    val calculation = remember(
        cartItems,
        itemDiscountsMap.toMap(),
        itemAddOnsMap.toMap(),
        overallDiscountAmount,
        availableCharges.map { it.copy() },
        settings.defaultTaxRate
    ) {
        CanonicalBillingCalculator.calculate(
            cartItems = cartItems,
            itemDiscounts = itemDiscountsMap,
            itemAddOns = itemAddOnsMap,
            overallDiscountAmount = overallDiscountAmount,
            selectedCharges = availableCharges.toList(),
            defaultGstRate = settings.defaultTaxRate
        )
    }

    val grandTotal = calculation.grandTotal
    val totalCartItemsCount = cartItems.sumOf { it.quantity }

    // POS-009: Accurate Cash Tendered & Change Due calculation
    val amountTenderedDouble = amountTenderedText.toDoubleOrNull() ?: 0.0
    val hasExplicitCashInput = amountTenderedText.isNotBlank()
    val effectiveCashTendered = if (hasExplicitCashInput) amountTenderedDouble else grandTotal
    val cashComputation = remember(effectiveCashTendered, grandTotal) {
        com.example.ui.components.CashTenderCalculator.calculate(
            amountDue = grandTotal,
            amountTendered = effectiveCashTendered
        )
    }
    val cashChangeDue = cashComputation.changeDue
    val isCashUnderpaid = paymentMode == "SINGLE" &&
        selectedSingleMethod == PaymentMethodType.CASH &&
        hasExplicitCashInput &&
        cashComputation.isUnderpaid

    // Check if any credit is used (Single CREDIT or split containing CREDIT)
    val hasCreditAllocation = (paymentMode == "SINGLE" && selectedSingleMethod == PaymentMethodType.CREDIT) ||
            (paymentMode == "SPLIT" && splitAllocations.any { it.method == PaymentMethodType.CREDIT && it.amount > 0.001 })

    // Modals
    var showPreviewModal by remember { mutableStateOf(false) }
    var showClearConfirmation by remember { mutableStateOf(false) }
    var itemForManualQty by remember { mutableStateOf<CartItem?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .navigationBarsPadding()
            .imePadding()
    ) {
        // =====================================================================
        // SECTION 1: CHECKOUT HEADER
        // =====================================================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBackToProducts,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("btn_checkout_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = TextDark
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Column {
                    Text(
                        text = "View Cart / New Bill",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = TextDark
                    )
                    Text(
                        text = "${tableName.ifBlank { "Table 1" }} • $totalCartItemsCount items",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = TextMuted
                    )
                }
            }

            // Clear All Button (Red text + Trash icon)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = RedBg,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showClearConfirmation = true }
                    .testTag("btn_clear_all_cart")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Clear All",
                        tint = RedColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Clear All",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = RedColor
                    )
                }
            }
        }

        // =====================================================================
        // UNIFIED SCROLLABLE CHECKOUT BODY
        // =====================================================================
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // -----------------------------------------------------------------
            // SECTION 2: ORDER TYPE CHIPS
            // -----------------------------------------------------------------
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    orderTypes.forEach { type ->
                        val isSelected = selectedOrderType.equals(type.name, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) PrimaryIndigo else Color.White,
                            border = BorderStroke(1.dp, if (isSelected) PrimaryIndigo else BorderColor),
                            modifier = Modifier
                                .clickable { selectedOrderType = type.name }
                                .testTag("order_type_${type.id}")
                        ) {
                            Text(
                                text = type.name,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) Color.White else TextDark,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // -----------------------------------------------------------------
            // SECTION 3: ATTENDEE (ONLY IF ENABLED)
            // -----------------------------------------------------------------
            if (attendeeConfig.isEnabled) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (attendeeConfig.isRequired) "Attendee *" else "Attendee (Optional)",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = TextMuted
                        )

                        Box {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, BorderColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showAttendeeDropdown = true }
                                    .testTag("selector_attendee")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = selectedAttendee.ifBlank { "Select Attendee" },
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                        color = if (selectedAttendee.isNotBlank()) TextDark else TextMuted
                                    )
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Dropdown",
                                        tint = TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = showAttendeeDropdown,
                                onDismissRequest = { showAttendeeDropdown = false }
                            ) {
                                attendeeConfig.attendees.forEach { att ->
                                    DropdownMenuItem(
                                        text = { Text(att, color = TextDark) },
                                        onClick = {
                                            selectedAttendee = att
                                            showAttendeeDropdown = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // -----------------------------------------------------------------
            // SECTION 4: CUSTOMER DETAILS & LOYALTY (Board L Screen 3 & 6)
            // -----------------------------------------------------------------
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val eligibleLoyaltyPoints = if (grandTotal >= 100.0) {
                        (grandTotal / 100.0).toInt()
                    } else 0

                    com.example.ui.components.CustomerLoyaltyCheckoutCard(
                        linkedCustomer = linkedCustomer,
                        eligiblePoints = eligibleLoyaltyPoints,
                        onOpenSearch = { showLoyaltySearchModal = true },
                        onClearCustomer = {
                            selectedCustomerId = ""
                            customerName = ""
                            customerPhone = ""
                        }
                    )

                    if (linkedCustomer == null) {
                        Text(
                            text = if (hasCreditAllocation) "Customer (Required for Credit) *" else "Customer (Optional unless Credit)",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (hasCreditAllocation) RedColor else TextMuted
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Customer Name Field
                            OutlinedTextField(
                                value = customerName,
                                onValueChange = {
                                    customerName = it
                                    showCustomerSuggestions = true
                                    customerErrorText = null
                                },
                            placeholder = { Text("Customer Name", fontSize = 13.5.sp, color = TextMuted) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = PrimaryIndigo,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                if (customerName.isNotBlank()) {
                                    IconButton(onClick = {
                                        customerName = ""
                                        selectedCustomerId = ""
                                    }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear", modifier = Modifier.size(16.dp), tint = TextMuted)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White,
                                focusedBorderColor = PrimaryIndigo,
                                unfocusedBorderColor = BorderColor
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_customer_name")
                        )

                        // Mobile Number Field
                        OutlinedTextField(
                            value = customerPhone,
                            onValueChange = {
                                customerPhone = it
                                showCustomerSuggestions = true
                                customerErrorText = null
                            },
                            placeholder = { Text("Mobile Number", fontSize = 13.5.sp, color = TextMuted) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Phone,
                                    contentDescription = null,
                                    tint = PrimaryIndigo,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                if (customerPhone.isNotBlank()) {
                                    IconButton(onClick = {
                                        customerPhone = ""
                                        selectedCustomerId = ""
                                    }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear", modifier = Modifier.size(16.dp), tint = TextMuted)
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White,
                                focusedBorderColor = PrimaryIndigo,
                                unfocusedBorderColor = BorderColor
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_customer_phone")
                        )
                    }

                    // Autocomplete Suggestions Dropdown Card
                    if (showCustomerSuggestions && matchingCustomers.isNotEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, BorderColor),
                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                        ) {
                            Column(modifier = Modifier.padding(6.dp)) {
                                Text(
                                    text = "Matching Existing Customers:",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = TextMuted,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                                matchingCustomers.forEach { cust ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                customerName = cust.name
                                                customerPhone = cust.phone
                                                selectedCustomerId = cust.id
                                                showCustomerSuggestions = false
                                            }
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = cust.name,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                                                color = TextDark
                                            )
                                            if (cust.phone.isNotBlank()) {
                                                Text(
                                                    text = cust.phone,
                                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                                    color = TextMuted
                                                )
                                            }
                                        }
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Select",
                                            tint = PrimaryIndigo,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }

                    // Validation Message for Credit
                    if (customerErrorText != null) {
                        Text(
                            text = customerErrorText!!,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                            color = RedColor
                        )
                    }
                }
            }

            // -----------------------------------------------------------------
            // SECTION 5: ORDER ITEMS & QUANTITY CONTROLS
            // -----------------------------------------------------------------
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Items ($totalCartItemsCount)",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = TextDark
                    )

                    // + Add More Action
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, PrimaryIndigo),
                        modifier = Modifier
                            .clickable { onBackToProducts() }
                            .testTag("btn_add_more_items")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = PrimaryIndigo,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Add More",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = PrimaryIndigo
                            )
                        }
                    }
                }
            }

            // LIST OF ITEMS IN CART (keyed by cartLineKey to support multiple variants of the same product)
            items(cartItems, key = { it.cartLineKey }) { item ->
                val lineCalc = calculation.lineItems.firstOrNull { it.item.cartLineKey == item.cartLineKey }
                val lineTotal = lineCalc?.lineTotal ?: (item.unitPrice * item.quantity)

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { itemForOptions = item }
                        .testTag("cart_item_${item.cartLineKey}"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, BorderColor),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Left: Icon / Thumbnail + Name, Variant, Wholesale Badge & Price
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(PrimaryIndigoLight),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Fastfood,
                                    contentDescription = null,
                                    tint = PrimaryIndigo,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = item.displayName,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = TextDark,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = CurrencyFormatter.formatInr(item.baseUnitSellingPrice, currencySymbol),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = TextMuted
                                )
                                if (item.pricingRuleLabel.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = PrimaryIndigoLight,
                                        modifier = Modifier.testTag("wholesale_badge_${item.cartLineKey}")
                                    ) {
                                        Text(
                                            text = "Wholesale Price Applied — ${item.pricingRuleLabel}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = PrimaryIndigo,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (item.promoRuleLabel.isNotBlank() && item.promoDiscountAmount > 0.001) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = GreenBg,
                                        modifier = Modifier.testTag("promo_badge_${item.cartLineKey}")
                                    ) {
                                        val bonusSuffix = if (item.freeBonusQuantity > 0) " • ${item.freeBonusQuantity} free" else ""
                                        Text(
                                            text = "${item.promoRuleLabel}$bonusSuffix (-${CurrencyFormatter.formatInr(item.promoDiscountAmount, currencySymbol)})",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = GreenColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Right: Quantity Stepper + Line Total + Trash
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Stepper: [ - ]  quantity  [ + ]
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFF1F5F9))
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .clickable {
                                            if (onVariantQuantityChange != null) {
                                                onVariantQuantityChange(item.product.id, item.variantId, -1)
                                            } else {
                                                onQuantityChange(item.product.id, -1)
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Remove,
                                        contentDescription = "Decrease",
                                        tint = TextDark,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }

                                Text(
                                    text = "${item.quantity}",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = PrimaryIndigo,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { itemForManualQty = item }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("checkout_qty_tap_${item.cartLineKey}")
                                )

                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .clickable {
                                            if (onVariantQuantityChange != null) {
                                                onVariantQuantityChange(item.product.id, item.variantId, 1)
                                            } else {
                                                onQuantityChange(item.product.id, 1)
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Increase",
                                        tint = TextDark,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            // Line Total
                            Text(
                                text = CurrencyFormatter.formatInr(lineTotal, currencySymbol),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = TextDark
                            )

                            // Red Delete Icon
                            IconButton(
                                onClick = {
                                    if (onVariantRemoveItem != null) {
                                        onVariantRemoveItem(item.product.id, item.variantId)
                                    } else {
                                        onRemoveItem(item.product.id)
                                    }
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Remove",
                                    tint = RedColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // -----------------------------------------------------------------
            // SECTION 6: CHARGES + DISCOUNT ACTION ROW
            // -----------------------------------------------------------------
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val activeChargesCount = availableCharges.count { it.isSelected && it.amount > 0.001 }

                    // LEFT: Select Charges
                    OutlinedButton(
                        onClick = { showSelectChargesSheet = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("btn_select_charges"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BorderColor),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Select Charges",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = TextDark
                            )
                            if (activeChargesCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = PrimaryIndigoLight
                                ) {
                                    Text(
                                        text = "$activeChargesCount selected",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = PrimaryIndigo,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    // RIGHT: Add Discount
                    OutlinedButton(
                        onClick = { showAddDiscountSheet = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("btn_add_discount"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BorderColor),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Add Discount",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = TextDark
                            )
                            if (overallDiscountAmount > 0.001) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = GreenBg
                                ) {
                                    Text(
                                        text = "-${CurrencyFormatter.formatInr(overallDiscountAmount, currencySymbol)}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = GreenColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // -----------------------------------------------------------------
            // SECTION 6B: PROMO / VOUCHER CODE (when enabled in Product Settings)
            // -----------------------------------------------------------------
            if (settings.enablePromotionsOffers) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_voucher_redemption"),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, BorderColor),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocalOffer,
                                        contentDescription = "Voucher Code",
                                        tint = AmberColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Promo / Voucher Code",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = TextDark
                                    )
                                }
                                if (appliedVoucherCode.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = GreenBg
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = appliedVoucherCode,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = GreenColor
                                            )
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove voucher",
                                                tint = GreenColor,
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clickable {
                                                        onClearVoucherCode()
                                                        voucherCodeInput = ""
                                                        voucherFeedbackText = null
                                                    }
                                                    .testTag("btn_clear_voucher")
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = voucherCodeInput,
                                    onValueChange = {
                                        voucherCodeInput = it.uppercase().filter { ch -> ch.isLetterOrDigit() || ch == '-' || ch == '_' }
                                        voucherFeedbackText = null
                                    },
                                    placeholder = { Text("Enter voucher code", fontSize = 13.sp, color = TextMuted) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = Color.White,
                                        unfocusedContainerColor = Color(0xFFF8FAFC),
                                        focusedBorderColor = PrimaryIndigo,
                                        unfocusedBorderColor = BorderColor
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("input_voucher_code")
                                )
                                Button(
                                    onClick = {
                                        val res = onApplyVoucherCode(voucherCodeInput)
                                        voucherFeedbackText = res.message
                                        voucherFeedbackIsError = !res.isValid
                                    },
                                    enabled = voucherCodeInput.isNotBlank(),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo),
                                    modifier = Modifier
                                        .height(50.dp)
                                        .testTag("btn_apply_voucher")
                                ) {
                                    Text("Apply", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }

                            voucherFeedbackText?.let { feedback ->
                                Text(
                                    text = feedback,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (voucherFeedbackIsError) RedColor else GreenColor,
                                    modifier = Modifier.testTag("voucher_feedback_text")
                                )
                            }
                        }
                    }
                }
            }

            // -----------------------------------------------------------------
            // SECTION 7: LIVE BILL SUMMARY
            // -----------------------------------------------------------------
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_live_bill_summary"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, BorderColor),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryLineRow("Subtotal", CurrencyFormatter.formatInr(calculation.subtotal, currencySymbol))

                        // Active charges
                        calculation.activeCharges.forEach { (name, amt) ->
                            SummaryLineRow(name, CurrencyFormatter.formatInr(amt, currencySymbol))
                        }

                        // Item Discounts if > 0
                        if (calculation.itemDiscountsTotal > 0.001) {
                            SummaryLineRow(
                                "Item Discounts",
                                "-${CurrencyFormatter.formatInr(calculation.itemDiscountsTotal, currencySymbol)}",
                                valueColor = GreenColor
                            )
                        }

                        // Overall Discount if > 0
                        if (calculation.overallDiscountTotal > 0.001) {
                            SummaryLineRow(
                                "Discount",
                                "(${CurrencyFormatter.formatInr(calculation.overallDiscountTotal, currencySymbol)})",
                                valueColor = GreenColor
                            )
                        }

                        // GST (5%)
                        if (calculation.totalTax > 0.001) {
                            SummaryLineRow(
                                "GST (${calculation.gstRatePercent.toInt()}%)",
                                CurrencyFormatter.formatInr(calculation.totalTax, currencySymbol)
                            )
                        }

                        Spacer(modifier = Modifier.height(2.dp))
                        HorizontalDivider(color = BorderColor)
                        Spacer(modifier = Modifier.height(2.dp))

                        // Grand Total (Prominent, Bold, Large)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Grand Total",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = TextDark
                            )
                            Text(
                                text = CurrencyFormatter.formatInr(grandTotal, currencySymbol),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = PrimaryIndigo
                            )
                        }
                    }
                }
            }

            // -----------------------------------------------------------------
            // SECTION 8: PAYMENT SECTION (SAME CHECKOUT SCREEN!)
            // -----------------------------------------------------------------
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Payment",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = TextDark
                    )

                    // Single vs Split Segmented Selector
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF1F5F9),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(4.dp)) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (paymentMode == "SINGLE") PrimaryIndigo else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { paymentMode = "SINGLE" }
                                    .testTag("tab_payment_single")
                            ) {
                                Text(
                                    text = "Single",
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 13.5.sp,
                                        fontWeight = if (paymentMode == "SINGLE") FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (paymentMode == "SINGLE") Color.White else TextDark,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (paymentMode == "SPLIT") PrimaryIndigo else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        paymentMode = "SPLIT"
                                        if (splitAllocations.isEmpty()) {
                                            splitAllocations.add(
                                                SplitAllocationItem(
                                                    id = "split_1",
                                                    method = PaymentMethodType.CASH,
                                                    amount = grandTotal
                                                )
                                            )
                                        }
                                    }
                                    .testTag("tab_payment_split")
                            ) {
                                Text(
                                    text = "Split",
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 13.5.sp,
                                        fontWeight = if (paymentMode == "SPLIT") FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (paymentMode == "SPLIT") Color.White else TextDark,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    }

                    if (paymentMode == "SINGLE") {
                        // 4 PAYMENT METHOD CARDS (Cash, UPI, Card, Credit)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PaymentMethodType.values().forEach { method ->
                                val isSel = selectedSingleMethod == method
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSel) PrimaryIndigo else Color.White,
                                    border = BorderStroke(1.dp, if (isSel) PrimaryIndigo else BorderColor),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { selectedSingleMethod = method }
                                        .testTag("method_${method.name}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = when (method) {
                                                PaymentMethodType.CASH -> Icons.Default.LocalAtm
                                                PaymentMethodType.UPI -> Icons.Default.QrCode
                                                PaymentMethodType.CARD -> Icons.Default.CreditCard
                                                PaymentMethodType.CREDIT -> Icons.Outlined.ReceiptLong
                                            },
                                            contentDescription = method.displayName,
                                            tint = if (isSel) Color.White else TextDark,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = method.displayName,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.5.sp,
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (isSel) Color.White else TextDark
                                        )
                                    }
                                }
                            }
                        }

                        // METHOD SPECIFIC DETAILS
                        when (selectedSingleMethod) {
                            PaymentMethodType.CASH -> {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Amount Tendered (Cash Received)",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                        color = TextMuted
                                    )

                                    OutlinedTextField(
                                        value = amountTenderedText,
                                        onValueChange = { str ->
                                            if (str.all { it.isDigit() || it == '.' }) {
                                                amountTenderedText = str
                                            }
                                        },
                                        leadingIcon = {
                                            Text(currencySymbol, fontWeight = FontWeight.Bold, color = TextDark)
                                        },
                                        placeholder = { Text(CurrencyFormatter.formatInrNumber(grandTotal).replace(",", "")) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = Color.White,
                                            unfocusedContainerColor = Color.White,
                                            focusedBorderColor = PrimaryIndigo,
                                            unfocusedBorderColor = BorderColor
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("input_amount_tendered")
                                    )

                                    // POS-009: Truthful Change Due vs Shortfall Callout Card
                                    if (hasExplicitCashInput) {
                                        Card(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("cash_tender_callout"),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = CardDefaults.cardColors(
                                                containerColor = if (cashComputation.isUnderpaid) RedBg else GreenBg
                                            ),
                                            border = BorderStroke(
                                                1.dp,
                                                if (cashComputation.isUnderpaid) Color(0xFFFCA5A5) else Color(0xFF86EFAC)
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = when {
                                                        cashComputation.isUnderpaid -> "Short by (Insufficient Cash):"
                                                        cashComputation.isExact -> "Exact Cash Received:"
                                                        else -> "Change Due to Customer:"
                                                    },
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (cashComputation.isUnderpaid) RedColor else Color(0xFF166534)
                                                )
                                                Text(
                                                    text = CurrencyFormatter.formatInr(
                                                        if (cashComputation.isUnderpaid) cashComputation.shortfall else cashComputation.changeDue,
                                                        currencySymbol
                                                    ),
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontSize = 16.sp,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = if (cashComputation.isUnderpaid) RedColor else GreenColor,
                                                    modifier = Modifier.testTag("cash_tender_callout_amount")
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            PaymentMethodType.UPI -> {
                                Text(
                                    text = "Full amount of ${CurrencyFormatter.formatInr(grandTotal, currencySymbol)} will be received via UPI / QR.",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = TextMuted
                                )
                            }

                            PaymentMethodType.CARD -> {
                                Text(
                                    text = "Full amount of ${CurrencyFormatter.formatInr(grandTotal, currencySymbol)} will be processed via Card swipe/tap.",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = TextMuted
                                )
                            }

                            PaymentMethodType.CREDIT -> {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(text = "Grand Total:", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                        Text(text = CurrencyFormatter.formatInr(grandTotal, currencySymbol), fontWeight = FontWeight.Bold, color = TextDark)
                                    }

                                    OutlinedTextField(
                                        value = creditReceivedText,
                                        onValueChange = { str ->
                                            if (str.all { it.isDigit() || it == '.' }) {
                                                creditReceivedText = str
                                            }
                                        },
                                        label = { Text("Received Upfront ($currencySymbol)") },
                                        placeholder = { Text("0.00") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    val upfrontAmt = creditReceivedText.toDoubleOrNull() ?: 0.0
                                    val pendingCreditAmt = maxOf(0.0, grandTotal - upfrontAmt)

                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = RedBg),
                                        border = BorderStroke(1.dp, Color(0xFFFCA5A5))
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(text = "Pending Credit Balance:", color = Color(0xFF991B1B), style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                text = CurrencyFormatter.formatInr(pendingCreditAmt, currencySymbol),
                                                color = RedColor,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // SPLIT PAYMENT SECTION
                        val allocatedSum = splitAllocations.sumOf { it.amount }
                        val remainingToAllocate = maxOf(0.0, grandTotal - allocatedSum)
                        val isBalanced = Math.abs(allocatedSum - grandTotal) < 0.01

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            splitAllocations.forEachIndexed { index, item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Method Chip
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = PrimaryIndigoLight,
                                        border = BorderStroke(1.dp, PrimaryIndigo)
                                    ) {
                                        Text(
                                            text = item.method.displayName,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = PrimaryIndigo,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }

                                    // Amount Field
                                    OutlinedTextField(
                                        value = if (item.amount > 0.0) CurrencyFormatter.formatInrNumber(item.amount).replace(",", "") else "",
                                        onValueChange = { str ->
                                            val parsed = str.toDoubleOrNull() ?: 0.0
                                            splitAllocations[index] = item.copy(amount = parsed)
                                        },
                                        leadingIcon = { Text(currencySymbol, fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f)
                                    )

                                    // Remove Allocation
                                    IconButton(
                                        onClick = { splitAllocations.removeAt(index) },
                                        enabled = splitAllocations.size > 1
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Remove", tint = TextMuted)
                                    }
                                }
                            }

                            // Add Payment Method Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(PaymentMethodType.CASH, PaymentMethodType.UPI, PaymentMethodType.CARD, PaymentMethodType.CREDIT).forEach { m ->
                                    val alreadyHas = splitAllocations.any { it.method == m }
                                    if (!alreadyHas) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.White,
                                            border = BorderStroke(1.dp, BorderColor),
                                            modifier = Modifier
                                                .clickable {
                                                    splitAllocations.add(
                                                        SplitAllocationItem(
                                                            id = "split_${System.currentTimeMillis()}",
                                                            method = m,
                                                            amount = remainingToAllocate
                                                        )
                                                    )
                                                }
                                        ) {
                                            Text(
                                                text = "+ ${m.displayName}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                                color = TextDark,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Allocation status banner
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = if (isBalanced) GreenBg else Color(0xFFFEF3C7))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Allocated: ${CurrencyFormatter.formatInr(allocatedSum, currencySymbol)}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = if (isBalanced) Color(0xFF166534) else AmberColor
                                    )
                                    Text(
                                        text = if (isBalanced) "Balanced ✓" else "Remaining: ${CurrencyFormatter.formatInr(remainingToAllocate, currencySymbol)}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isBalanced) GreenColor else AmberColor
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // -----------------------------------------------------------------
            // SECTION 9: BILL NOTE
            // -----------------------------------------------------------------
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Note (Optional)",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = TextMuted
                    )

                    OutlinedTextField(
                        value = billNote,
                        onValueChange = { billNote = it },
                        placeholder = { Text("Thank you. Visit Again!", color = TextMuted) },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = PrimaryIndigo,
                            unfocusedBorderColor = BorderColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_bill_note")
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        // =====================================================================
        // SECTION 10: STICKY BOTTOM ACTION BAR (PREVIEW BILL + COMPLETE & PRINT)
        // =====================================================================
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color.White,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, BorderColor)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Secondary Action: Preview Bill
                OutlinedButton(
                    onClick = { showPreviewModal = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_preview_bill"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BorderColor)
                ) {
                    Icon(
                        imageVector = Icons.Default.Visibility,
                        contentDescription = "Preview",
                        tint = TextDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Preview Bill",
                        fontWeight = FontWeight.SemiBold,
                        color = TextDark
                    )
                }

                // Primary Action: Complete & Print
                Button(
                    onClick = {
                        // 0. POS-009: Block underpaid full Cash settlement
                        if (isCashUnderpaid) {
                            customerErrorText = "Cash tendered is short by ${CurrencyFormatter.formatInr(cashComputation.shortfall, currencySymbol)}. Enter full cash or use Split / Credit."
                            return@Button
                        }

                        // 1. Validate customer if credit exists
                        if (hasCreditAllocation) {
                            if (customerName.isBlank() || customerPhone.isBlank()) {
                                customerErrorText = "Customer details required for Credit"
                                return@Button
                            }
                        }

                        // 2. Validate attendee if required
                        if (attendeeConfig.isEnabled && attendeeConfig.isRequired && selectedAttendee.isBlank()) {
                            customerErrorText = "Attendee selection is required"
                            return@Button
                        }

                        // Determine primary payment method name
                        val resolvedMethod = if (paymentMode == "SINGLE") {
                            selectedSingleMethod.name
                        } else {
                            if (splitAllocations.any { it.method == PaymentMethodType.CREDIT }) "SPLIT_CREDIT" else "SPLIT"
                        }

                        val tendered = if (paymentMode == "SINGLE" && selectedSingleMethod == PaymentMethodType.CASH) {
                            effectiveCashTendered
                        } else grandTotal

                        onCompleteAndPrint(
                            selectedOrderType,
                            selectedAttendee,
                            customerName,
                            customerPhone,
                            selectedCustomerId,
                            resolvedMethod,
                            tendered,
                            cashChangeDue,
                            calculation,
                            billNote,
                            splitAllocations.toList()
                        )
                    },
                    enabled = !isCashUnderpaid,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_complete_and_print"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo)
                ) {
                    Icon(
                        imageVector = Icons.Default.Print,
                        contentDescription = "Print",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Complete & Print",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }

    // =========================================================================
    // MODAL: MANUAL QUANTITY ENTRY (POS-007)
    // =========================================================================
    itemForManualQty?.let { targetItem ->
        com.example.ui.components.ManualQuantityDialog(
            productName = targetItem.displayName,
            currentQuantity = targetItem.quantity,
            unit = targetItem.product.unit,
            availableStock = targetItem.product.stockQuantity.coerceAtLeast(targetItem.quantity),
            unitPrice = targetItem.unitPrice,
            currencySymbol = currencySymbol,
            onConfirmQuantity = { newQty ->
                if (newQty == 0) {
                    if (onVariantRemoveItem != null) {
                        onVariantRemoveItem(targetItem.product.id, targetItem.variantId)
                    } else {
                        onRemoveItem(targetItem.product.id)
                    }
                } else {
                    if (onVariantSetQuantity != null) {
                        onVariantSetQuantity(targetItem.product.id, targetItem.variantId, newQty)
                    } else {
                        onSetQuantity(targetItem.product.id, newQty)
                    }
                }
            },
            onDismiss = { itemForManualQty = null }
        )
    }

    // =========================================================================
    // MODAL: SELECT CHARGES
    // =========================================================================
    if (showSelectChargesSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSelectChargesSheet = false },
            sheetState = sheetState,
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Select Charges",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                        color = TextDark
                    )
                    IconButton(onClick = { showSelectChargesSheet = false }) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                HorizontalDivider(color = BorderColor)

                availableCharges.forEachIndexed { idx, charge ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Checkbox(
                                checked = charge.isSelected,
                                onCheckedChange = { checked ->
                                    availableCharges[idx] = charge.copy(isSelected = checked)
                                },
                                colors = CheckboxDefaults.colors(checkedColor = PrimaryIndigo)
                            )
                            Column {
                                Text(
                                    text = charge.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                                    color = TextDark
                                )
                                if (charge.autoApply) {
                                    Text(
                                        text = "Auto-applied for ${charge.applicableOrderTypes.joinToString()}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                        color = TextMuted
                                    )
                                }
                            }
                        }

                        // Editable Amount
                        OutlinedTextField(
                            value = if (charge.amount > 0.0) CurrencyFormatter.formatInrNumber(charge.amount).replace(",", "") else "0",
                            onValueChange = { str ->
                                val parsed = str.toDoubleOrNull() ?: 0.0
                                availableCharges[idx] = charge.copy(amount = parsed, isSelected = parsed > 0.0)
                            },
                            prefix = { Text(currencySymbol, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .width(90.dp)
                                .height(50.dp)
                        )

                        // Clear Button
                        IconButton(onClick = {
                            availableCharges[idx] = charge.copy(isSelected = false, amount = 0.0)
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Remove", tint = RedColor, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Button(
                    onClick = { showSelectChargesSheet = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo)
                ) {
                    Text("Apply Charges", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // =========================================================================
    // MODAL: ADD DISCOUNT
    // =========================================================================
    if (showAddDiscountSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAddDiscountSheet = false },
            sheetState = sheetState,
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
        ) {
            var discountType by remember { mutableStateOf("AMOUNT") } // AMOUNT or PERCENT
            var discountInput by remember { mutableStateOf(if (overallDiscountAmount > 0.0) CurrencyFormatter.formatInrNumber(overallDiscountAmount).replace(",", "") else "") }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Add Discount",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                        color = TextDark
                    )
                    IconButton(onClick = { showAddDiscountSheet = false }) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                // Toggle: ₹ Amount vs % Percentage
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFF1F5F9),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(4.dp)) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (discountType == "AMOUNT") PrimaryIndigo else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { discountType = "AMOUNT" }
                        ) {
                            Text(
                                text = "₹ Amount",
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (discountType == "AMOUNT") FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (discountType == "AMOUNT") Color.White else TextDark,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (discountType == "PERCENT") PrimaryIndigo else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { discountType = "PERCENT" }
                        ) {
                            Text(
                                text = "% Percentage",
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (discountType == "PERCENT") FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (discountType == "PERCENT") Color.White else TextDark,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }

                // Discount Input Field
                OutlinedTextField(
                    value = discountInput,
                    onValueChange = { str ->
                        if (str.all { it.isDigit() || it == '.' }) {
                            discountInput = str
                        }
                    },
                    leadingIcon = {
                        Text(if (discountType == "AMOUNT") currencySymbol else "%", fontWeight = FontWeight.Bold, color = TextDark)
                    },
                    placeholder = { Text(if (discountType == "AMOUNT") "100" else "10") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val chips = if (discountType == "AMOUNT") listOf("50", "100", "200", "500") else listOf("5%", "10%", "15%", "20%")
                    chips.forEach { chipVal ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFF1F5F9),
                            border = BorderStroke(1.dp, BorderColor),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    discountInput = chipVal.replace("%", "")
                                }
                        ) {
                            Text(
                                text = chipVal,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = TextDark,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }

                // Cashier limit / warning
                val numVal = discountInput.toDoubleOrNull() ?: 0.0
                val calculatedDiscount = if (discountType == "PERCENT") {
                    calculation.subtotal * (numVal / 100.0)
                } else {
                    numVal
                }
                val percentEquiv = if (calculation.subtotal > 0) (calculatedDiscount / calculation.subtotal) * 100.0 else 0.0

                if (percentEquiv > 15.0) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7))
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = AmberColor, modifier = Modifier.size(16.dp))
                            Text(
                                text = "High discount (${percentEquiv.toInt()}%). Authorized by staff / manager.",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                color = Color(0xFF92400E)
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        overallDiscountAmount = calculatedDiscount
                        showAddDiscountSheet = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo)
                ) {
                    Text("Apply Discount", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // =========================================================================
    // MODAL: ITEM OPTIONS (Change Quantity, Item Discount, Add-on, Notes)
    // =========================================================================
    if (itemForOptions != null) {
        val targetItem = itemForOptions!!
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { itemForOptions = null },
            sheetState = sheetState,
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
        ) {
            var itemDiscInput by remember { mutableStateOf("") }
            var itemAddOnInput by remember { mutableStateOf("") }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Item Options: ${targetItem.product.name}",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    color = TextDark
                )

                HorizontalDivider(color = BorderColor)

                // Item-wise Discount
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Item Discount ($currencySymbol)", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    OutlinedTextField(
                        value = itemDiscInput,
                        onValueChange = { itemDiscInput = it },
                        placeholder = { Text("e.g. 10.00") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Item Add-on / Charge
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Add-on / Item Charge ($currencySymbol) (Extra Cheese, Packing, etc.)", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    OutlinedTextField(
                        value = itemAddOnInput,
                        onValueChange = { itemAddOnInput = it },
                        placeholder = { Text("e.g. 20.00") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Button(
                    onClick = {
                        val disc = itemDiscInput.toDoubleOrNull() ?: 0.0
                        val addOn = itemAddOnInput.toDoubleOrNull() ?: 0.0
                        if (disc > 0.0) itemDiscountsMap[targetItem.product.id] = disc
                        if (addOn > 0.0) itemAddOnsMap[targetItem.product.id] = addOn
                        itemForOptions = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo)
                ) {
                    Text("Save Item Adjustments", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // =========================================================================
    // MODAL: BILL PREVIEW (OPTIONAL)
    // =========================================================================
    if (showPreviewModal) {
        val resolvedMethod = if (paymentMode == "SINGLE") selectedSingleMethod.displayName else "Split Payment"
        BillPreviewModal(
            settings = settings,
            calculation = calculation,
            orderType = selectedOrderType,
            attendeeName = selectedAttendee,
            tableName = tableName,
            customerName = customerName,
            customerPhone = customerPhone,
            paymentMethod = resolvedMethod,
            amountTendered = amountTenderedDouble.takeIf { it > 0.0 } ?: grandTotal,
            changeDue = cashChangeDue,
            billNote = billNote,
            currencySymbol = currencySymbol,
            onClose = { showPreviewModal = false },
            onCompleteAndPrint = {
                showPreviewModal = false
                val method = if (paymentMode == "SINGLE") selectedSingleMethod.name else "SPLIT"
                onCompleteAndPrint(
                    selectedOrderType,
                    selectedAttendee,
                    customerName,
                    customerPhone,
                    selectedCustomerId,
                    method,
                    amountTenderedDouble.takeIf { it > 0.0 } ?: grandTotal,
                    cashChangeDue,
                    calculation,
                    billNote,
                    splitAllocations.toList()
                )
            }
        )
    }

    // =========================================================================
    // CONFIRMATION DIALOG: CLEAR CART
    // =========================================================================
    if (showClearConfirmation) {
        AlertDialog(
            onDismissRequest = { showClearConfirmation = false },
            title = { Text("Clear All Items?", fontWeight = FontWeight.Bold) },
            text = { Text("This will remove all items from this order cart.") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirmation = false
                        onClearCart()
                        onBackToProducts()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedColor)
                ) {
                    Text("Clear All", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmation = false }) {
                    Text("Cancel", color = TextDark)
                }
            }
        )
    }

    // Modal: Customer Search Dialog (Board L Screen 4)
    if (showLoyaltySearchModal) {
        com.example.ui.components.CustomerSearchDialog(
            allCustomers = allCustomers,
            onCustomerSelected = { cust ->
                selectedCustomerId = cust.id
                customerName = cust.name
                customerPhone = cust.phone
                showLoyaltySearchModal = false
            },
            onAddNewCustomer = {
                showLoyaltySearchModal = false
                showLoyaltyJoinModal = true
            },
            onDismiss = { showLoyaltySearchModal = false }
        )
    }

    // Modal: Join Loyalty Program Dialog (Board L Screen 5)
    if (showLoyaltyJoinModal) {
        com.example.ui.components.JoinLoyaltyProgramDialog(
            onDismiss = { showLoyaltyJoinModal = false },
            onSaveCustomer = { name, phone, notes, enrollInLoyalty ->
                selectedCustomerId = "CUST-${System.currentTimeMillis() % 100000}"
                customerName = name
                customerPhone = phone
                showLoyaltyJoinModal = false
            }
        )
    }
}

@Composable
private fun SummaryLineRow(
    label: String,
    value: String,
    valueColor: Color = TextDark
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
            color = TextMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = valueColor
        )
    }
}
