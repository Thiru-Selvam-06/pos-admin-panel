package com.example.ui.screens.reports.expenses

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ExpensePaymentMethod
import com.example.data.model.ExpensePrimaryCategory
import com.example.data.model.ExpenseRecordUiModel
import com.example.data.model.ExpenseSubcategoryEntity
import com.example.data.model.ExpenseVendorEntity
import com.example.data.repository.ExpensesCalculationEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditExpenseScreen(
    existingRecord: ExpenseRecordUiModel?, // null = Add Expense (A5/A6), non-null = Edit Expense (B8)
    initialCategory: ExpensePrimaryCategory,
    vendors: List<ExpenseVendorEntity>,
    subcategories: List<ExpenseSubcategoryEntity>,
    currencySymbol: String = "₹",
    onBack: () -> Unit,
    onAddVendor: (String, String, (ExpenseVendorEntity?) -> Unit) -> Unit,
    onAddSubcategory: (String, String, (ExpenseSubcategoryEntity?) -> Unit) -> Unit,
    onSaveNewExpense: (
        dateMillis: Long,
        category: ExpensePrimaryCategory,
        subcategory: String,
        vendorName: String,
        description: String,
        paymentMethod: String,
        totalAmount: Double,
        paidNow: Double,
        notes: String,
        attachmentUri: String,
        attachmentName: String,
        attachmentSize: Long
    ) -> Unit,
    onSaveEditedExpense: (
        expenseId: Long,
        dateMillis: Long,
        category: ExpensePrimaryCategory,
        subcategory: String,
        vendorName: String,
        description: String,
        totalAmount: Double,
        paymentMethod: String,
        notes: String,
        attachmentUri: String,
        attachmentName: String,
        attachmentSize: Long
    ) -> Unit
) {
    val isEditMode = existingRecord != null
    val context = LocalContext.current

    BackHandler(onBack = onBack)

    var dateMillis by remember {
        mutableLongStateOf(existingRecord?.purchase?.invoiceDate ?: System.currentTimeMillis())
    }
    var selectedCategory by remember {
        mutableStateOf(existingRecord?.primaryCategory ?: initialCategory)
    }

    val availableSubcategoriesForCategory = remember(selectedCategory, subcategories) {
        val dbSubs = subcategories
            .filter { it.primaryCategory.equals(selectedCategory.displayName, ignoreCase = true) }
            .map { it.name }
        (selectedCategory.defaultSubcategories + dbSubs).distinctBy { it.lowercase(Locale.US) }
    }

    var selectedSubcategory by remember {
        mutableStateOf(
            existingRecord?.subcategoryLabel
                ?: availableSubcategoriesForCategory.firstOrNull().orEmpty()
        )
    }

    var vendorQuery by remember {
        mutableStateOf(existingRecord?.vendorName.orEmpty())
    }
    var description by remember {
        mutableStateOf(existingRecord?.descriptionText.orEmpty())
    }
    var selectedPaymentMethod by remember {
        mutableStateOf(
            ExpensePaymentMethod.fromString(existingRecord?.primaryPaymentMethod ?: "Cash")
        )
    }
    var totalAmountInput by remember {
        mutableStateOf(
            if (existingRecord != null) {
                String.format(Locale.US, "%.2f", existingRecord.totalAmount)
            } else {
                ""
            }
        )
    }
    var paidNowInput by remember {
        mutableStateOf(
            if (existingRecord != null) {
                String.format(Locale.US, "%.2f", existingRecord.paidAmount)
            } else {
                ""
            }
        )
    }
    var notesInput by remember {
        mutableStateOf(existingRecord?.purchase?.notes.orEmpty())
    }
    var attachmentUri by remember {
        mutableStateOf(existingRecord?.purchase?.attachmentUri.orEmpty())
    }
    var attachmentName by remember {
        mutableStateOf(existingRecord?.purchase?.attachmentName.orEmpty())
    }
    var attachmentSize by remember {
        mutableLongStateOf(existingRecord?.purchase?.attachmentSize ?: 0L)
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var showCategoryDropdown by remember { mutableStateOf(false) }
    var showSubcategoryList by remember { mutableStateOf(false) }
    var showVendorSuggestions by remember { mutableStateOf(false) }
    var showNewSubcategoryDialog by remember { mutableStateOf(false) }
    var newSubcategoryInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val parsedTotal = totalAmountInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val parsedPaid = if (isEditMode) {
        existingRecord?.paidAmount ?: 0.0
    } else {
        paidNowInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    }
    val calculatedRemaining = (parsedTotal - parsedPaid).coerceAtLeast(0.0)

    val matchingVendors = remember(vendorQuery, vendors) {
        if (vendorQuery.isBlank()) {
            vendors.take(6)
        } else {
            val q = vendorQuery.trim().lowercase(Locale.US)
            vendors.filter { it.name.lowercase(Locale.US).contains(q) }.take(6)
        }
    }
    val exactVendorMatch = remember(vendorQuery, vendors) {
        val q = vendorQuery.trim()
        q.isNotBlank() && vendors.any { it.name.equals(q, ignoreCase = true) }
    }

    // Zero-permission Document / Receipt Picker (PNG, JPG, PDF)
    val receiptPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            var displayName = "receipt_${System.currentTimeMillis()}.jpg"
            var fileSize = 245 * 1024L
            try {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) {
                            displayName = cursor.getString(nameIdx) ?: displayName
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            fileSize = cursor.getLong(sizeIdx)
                        }
                    }
                }
            } catch (_: Exception) {}

            if (fileSize > 5L * 1024L * 1024L) {
                errorMessage = "Attachment exceeds maximum size of 5 MB."
            } else {
                attachmentUri = uri.toString()
                attachmentName = displayName
                attachmentSize = fileSize
                errorMessage = null
            }
        }
    }

    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }

    Scaffold(
        containerColor = PvosExpenseColors.PageBackground,
        topBar = {
            Surface(
                color = PvosExpenseColors.CardBackground,
                shadowElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("add_edit_expense_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = PvosExpenseColors.TextPrimary
                        )
                    }
                    Text(
                        text = if (isEditMode) "Edit Expense" else "Add Expense",
                        color = PvosExpenseColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(modifier = Modifier.width(48.dp))
                }
            }
        },
        bottomBar = {
            Surface(
                color = PvosExpenseColors.CardBackground,
                shadowElevation = 8.dp
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!isEditMode) {
                            OutlinedButton(
                                onClick = onBack,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("add_expense_cancel_button")
                            ) {
                                Text(
                                    text = "Cancel",
                                    color = PvosExpenseColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (isEditMode && existingRecord != null) {
                                    val check = ExpensesCalculationEngine.validateEditExpense(
                                        newTotalAmount = parsedTotal,
                                        alreadyPaidAmount = existingRecord.paidAmount
                                    )
                                    if (!check.first) {
                                        errorMessage = check.second
                                        return@Button
                                    }
                                    onSaveEditedExpense(
                                        existingRecord.purchase.id,
                                        dateMillis,
                                        selectedCategory,
                                        selectedSubcategory.ifBlank { selectedCategory.defaultSubcategories.firstOrNull().orEmpty() },
                                        vendorQuery.trim().ifBlank { existingRecord.vendorName },
                                        description.trim(),
                                        parsedTotal,
                                        selectedPaymentMethod.displayName,
                                        notesInput.trim(),
                                        attachmentUri,
                                        attachmentName,
                                        attachmentSize
                                    )
                                } else {
                                    val check = ExpensesCalculationEngine.validateNewExpense(
                                        totalAmount = parsedTotal,
                                        paidNow = parsedPaid,
                                        vendorName = vendorQuery.trim().ifBlank { selectedSubcategory },
                                        subcategory = selectedSubcategory
                                    )
                                    if (!check.first) {
                                        errorMessage = check.second
                                        return@Button
                                    }
                                    onSaveNewExpense(
                                        dateMillis,
                                        selectedCategory,
                                        selectedSubcategory.ifBlank { selectedCategory.defaultSubcategories.firstOrNull().orEmpty() },
                                        vendorQuery.trim().ifBlank { "General Vendor" },
                                        description.trim(),
                                        selectedPaymentMethod.displayName,
                                        parsedTotal,
                                        parsedPaid,
                                        notesInput.trim(),
                                        attachmentUri,
                                        attachmentName,
                                        attachmentSize
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PvosExpenseColors.IndigoPrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("save_expense_button")
                        ) {
                            Text(
                                text = if (isEditMode) "Save Changes" else "Save",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                errorMessage?.let { err ->
                    Surface(
                        color = PvosExpenseColors.DueRedBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PvosExpenseColors.DueRedBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            color = PvosExpenseColors.DueRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // 1. Date Field
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    FieldLabel(text = "Date", required = isEditMode)
                    Surface(
                        color = PvosExpenseColors.CardBackground,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 16.dp)
                            .clickable { showDatePicker = true }
                            .testTag("expense_form_date_picker")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = "Date",
                                tint = PvosExpenseColors.IndigoAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = dateFormatter.format(Date(dateMillis)),
                                color = PvosExpenseColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // 2. Category *
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FieldLabel(text = "Category", required = true)
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            color = PvosExpenseColors.CardBackground,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showCategoryDropdown = true }
                                .testTag("expense_form_category_selector")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ExpenseCategoryIconBox(
                                        category = selectedCategory,
                                        size = 28.dp,
                                        iconSize = 16.dp
                                    )
                                    Text(
                                        text = selectedCategory.displayName,
                                        color = PvosExpenseColors.TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Select Category",
                                    tint = PvosExpenseColors.TextMuted
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showCategoryDropdown,
                            onDismissRequest = { showCategoryDropdown = false }
                        ) {
                            ExpensePrimaryCategory.entries.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.displayName, fontWeight = FontWeight.Medium) },
                                    onClick = {
                                        selectedCategory = cat
                                        selectedSubcategory = cat.defaultSubcategories.firstOrNull().orEmpty()
                                        showCategoryDropdown = false
                                    }
                                )
                            }
                        }
                    }
                }

                // 3. Subcategory (Expandable card list matching A6 with "+ Add new subcategory")
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FieldLabel(text = "Subcategory", required = false)
                    Surface(
                        color = PvosExpenseColors.CardBackground,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (showSubcategoryList) 1.5.dp else 1.dp,
                            color = if (showSubcategoryList) PvosExpenseColors.IndigoPrimary else PvosExpenseColors.CardBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showSubcategoryList = !showSubcategoryList }
                            .testTag("expense_form_subcategory_selector")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = selectedSubcategory.ifBlank { "Select subcategory" },
                                color = if (selectedSubcategory.isBlank()) PvosExpenseColors.TextMuted else PvosExpenseColors.IndigoPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(
                                imageVector = if (showSubcategoryList) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = "Toggle Subcategory List",
                                tint = PvosExpenseColors.TextMuted
                            )
                        }
                    }

                    if (showSubcategoryList) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("subcategory_dropdown_list_card"),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = PvosExpenseColors.CardBackground),
                            border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                availableSubcategoriesForCategory.forEach { sub ->
                                    val isSelected = sub.equals(selectedSubcategory, ignoreCase = true)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedSubcategory = sub
                                                showSubcategoryList = false
                                            }
                                            .padding(horizontal = 14.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = sub,
                                            color = PvosExpenseColors.TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected",
                                                tint = PvosExpenseColors.IndigoPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = PvosExpenseColors.SubtleSurface)
                                }

                                // "+ Add new subcategory" row (A6)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            newSubcategoryInput = ""
                                            showNewSubcategoryDialog = true
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                        .testTag("add_new_subcategory_button"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        tint = PvosExpenseColors.IndigoPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Add new subcategory",
                                        color = PvosExpenseColors.IndigoPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Vendor Autocomplete & Smart Creation (A6)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FieldLabel(text = "Vendor", required = isEditMode)
                    OutlinedTextField(
                        value = vendorQuery,
                        onValueChange = {
                            vendorQuery = it
                            showVendorSuggestions = true
                        },
                        placeholder = { Text("Type vendor name...", fontSize = 13.sp) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (showVendorSuggestions) Icons.Default.Search else Icons.Default.Storefront,
                                contentDescription = null,
                                tint = PvosExpenseColors.IndigoAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            IconButton(onClick = { showVendorSuggestions = !showVendorSuggestions }) {
                                Icon(
                                    imageVector = if (showVendorSuggestions) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Toggle Vendor Suggestions"
                                )
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PvosExpenseColors.IndigoPrimary,
                            unfocusedBorderColor = PvosExpenseColors.CardBorder,
                            focusedContainerColor = PvosExpenseColors.CardBackground,
                            unfocusedContainerColor = PvosExpenseColors.CardBackground
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_form_vendor_input")
                    )

                    if (showVendorSuggestions && (matchingVendors.isNotEmpty() || vendorQuery.isNotBlank())) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vendor_suggestions_card"),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = PvosExpenseColors.CardBackground),
                            border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                matchingVendors.forEach { vendor ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                vendorQuery = vendor.name
                                                showVendorSuggestions = false
                                            }
                                            .padding(horizontal = 14.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Storefront,
                                            contentDescription = null,
                                            tint = PvosExpenseColors.IndigoAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = vendor.name,
                                            color = PvosExpenseColors.TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = if (vendor.name.equals(vendorQuery.trim(), ignoreCase = true)) {
                                                FontWeight.Bold
                                            } else {
                                                FontWeight.Medium
                                            }
                                        )
                                    }
                                    HorizontalDivider(color = PvosExpenseColors.SubtleSurface)
                                }

                                if (vendorQuery.trim().isNotBlank() && !exactVendorMatch) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                val trimmedName = vendorQuery.trim()
                                                onAddVendor(trimmedName, selectedCategory.displayName) { created ->
                                                    vendorQuery = created?.name ?: trimmedName
                                                    showVendorSuggestions = false
                                                }
                                            }
                                            .padding(horizontal = 14.dp, vertical = 12.dp)
                                            .testTag("add_new_vendor_suggestion_button"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            tint = PvosExpenseColors.IndigoPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Add new vendor \"${vendorQuery.trim()}\"",
                                            color = PvosExpenseColors.IndigoPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Description
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FieldLabel(text = "Description", required = false)
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        placeholder = { Text("What's it for?", fontSize = 13.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PvosExpenseColors.IndigoPrimary,
                            unfocusedBorderColor = PvosExpenseColors.CardBorder,
                            focusedContainerColor = PvosExpenseColors.CardBackground,
                            unfocusedContainerColor = PvosExpenseColors.CardBackground
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_form_description_input")
                    )
                }

                // 6. Payment Method * (4 equal-width tiles: Cash | UPI | Card | Bank)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FieldLabel(text = "Payment Method", required = true)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExpensePaymentMethod.entries.forEach { method ->
                            val isSelected = selectedPaymentMethod == method
                            Surface(
                                color = if (isSelected) PvosExpenseColors.IndigoSoftBg else PvosExpenseColors.CardBackground,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) PvosExpenseColors.IndigoPrimary else PvosExpenseColors.CardBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { selectedPaymentMethod = method }
                                    .testTag("payment_method_tile_${method.name.lowercase()}")
                            ) {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    if (isSelected && isEditMode) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = PvosExpenseColors.IndigoPrimary,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(13.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = method.iconVector(),
                                            contentDescription = method.displayName,
                                            tint = if (isSelected) PvosExpenseColors.IndigoPrimary else PvosExpenseColors.TextSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = method.displayName,
                                            color = if (isSelected) PvosExpenseColors.IndigoPrimary else PvosExpenseColors.TextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 7. 3-Column Amount Row (Total Amount * | Paid Now / Paid Amount * | Remaining / Balance)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Column 1: Total Amount *
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FieldLabel(text = "Total Amount", required = true)
                        OutlinedTextField(
                            value = totalAmountInput,
                            onValueChange = { input ->
                                if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                                    totalAmountInput = input
                                    errorMessage = null
                                }
                            },
                            placeholder = { Text("${currencySymbol}0.00", fontSize = 13.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PvosExpenseColors.IndigoPrimary,
                                unfocusedBorderColor = PvosExpenseColors.CardBorder,
                                focusedContainerColor = PvosExpenseColors.CardBackground,
                                unfocusedContainerColor = PvosExpenseColors.CardBackground
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("expense_form_total_amount_input")
                        )
                    }

                    // Column 2: Paid Now (Add mode) or Paid Amount * (Read-only in Edit mode so history is preserved)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FieldLabel(
                            text = if (isEditMode) "Paid Amount" else "Paid Now",
                            required = isEditMode
                        )
                        OutlinedTextField(
                            value = if (isEditMode) {
                                formatIndianCurrency(parsedPaid, currencySymbol)
                            } else {
                                paidNowInput
                            },
                            onValueChange = { input ->
                                if (!isEditMode && (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$")))) {
                                    paidNowInput = input
                                    errorMessage = null
                                }
                            },
                            readOnly = isEditMode,
                            placeholder = { Text("${currencySymbol}0.00", fontSize = 13.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PvosExpenseColors.IndigoPrimary,
                                unfocusedBorderColor = PvosExpenseColors.CardBorder,
                                focusedContainerColor = if (isEditMode) PvosExpenseColors.SubtleSurface else PvosExpenseColors.CardBackground,
                                unfocusedContainerColor = if (isEditMode) PvosExpenseColors.SubtleSurface else PvosExpenseColors.CardBackground
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("expense_form_paid_now_input")
                        )
                    }

                    // Column 3: Auto-calculated Remaining / Balance
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FieldLabel(
                            text = if (isEditMode) "Balance" else "Remaining",
                            required = false
                        )
                        Surface(
                            color = PvosExpenseColors.SubtleSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("expense_form_remaining_display")
                        ) {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = formatIndianCurrency(calculatedRemaining, currencySymbol),
                                    color = if (calculatedRemaining > 0.005 && isEditMode) {
                                        PvosExpenseColors.DueRed
                                    } else {
                                        PvosExpenseColors.TextPrimary
                                    },
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // 8. Notes (Optional)
                if (!isEditMode) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Notes ",
                                color = PvosExpenseColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "(Optional)",
                                color = PvosExpenseColors.TextMuted,
                                fontSize = 12.sp
                            )
                        }
                        OutlinedTextField(
                            value = notesInput,
                            onValueChange = { notesInput = it },
                            placeholder = { Text("Add a note...", fontSize = 13.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PvosExpenseColors.IndigoPrimary,
                                unfocusedBorderColor = PvosExpenseColors.CardBorder,
                                focusedContainerColor = PvosExpenseColors.CardBackground,
                                unfocusedContainerColor = PvosExpenseColors.CardBackground
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("expense_form_notes_input")
                        )
                    }
                }

                // 9. Receipt / Attachment Section (A5 Dashed Box vs B8 Attached Receipt Card)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isEditMode || attachmentName.isNotBlank()) {
                        FieldLabel(text = "Attached Receipt", required = isEditMode)
                    }

                    if (attachmentName.isNotBlank()) {
                        // Attached file card + Replace / Remove buttons (matching B8)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("attached_receipt_card"),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = PvosExpenseColors.CardBackground),
                            border = BorderStroke(1.dp, PvosExpenseColors.CardBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(PvosExpenseColors.SubtleSurface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (attachmentName.endsWith(".pdf", ignoreCase = true)) {
                                            Icons.Default.Description
                                        } else {
                                            Icons.Default.Image
                                        },
                                        contentDescription = "Receipt",
                                        tint = PvosExpenseColors.IndigoAccent
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = attachmentName,
                                        color = PvosExpenseColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatFileSizeKb(attachmentSize),
                                        color = PvosExpenseColors.TextMuted,
                                        fontSize = 11.sp
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        attachmentUri = ""
                                        attachmentName = ""
                                        attachmentSize = 0L
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove Receipt",
                                        tint = PvosExpenseColors.TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    receiptPickerLauncher.launch(arrayOf("image/*", "application/pdf"))
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, PvosExpenseColors.IndigoBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("replace_attachment_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FileUpload,
                                    contentDescription = null,
                                    tint = PvosExpenseColors.IndigoPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Replace Attachment",
                                    color = PvosExpenseColors.IndigoPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Surface(
                                color = PvosExpenseColors.DueRedBg,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, PvosExpenseColors.DueRedBorder),
                                modifier = Modifier
                                    .clickable {
                                        attachmentUri = ""
                                        attachmentName = ""
                                        attachmentSize = 0L
                                    }
                                    .testTag("remove_attachment_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = null,
                                        tint = PvosExpenseColors.DueRed,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Remove",
                                        color = PvosExpenseColors.DueRed,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    } else {
                        // Dashed "Add Photo / Receipt" upload box (matching A5)
                        val strokeColor = PvosExpenseColors.IndigoBorder
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(PvosExpenseColors.IndigoSoftBg.copy(alpha = 0.35f))
                                .drawBehind {
                                    drawRoundRect(
                                        color = strokeColor,
                                        style = Stroke(
                                            width = 1.5.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                                        ),
                                        cornerRadius = CornerRadius(14.dp.toPx())
                                    )
                                }
                                .clickable {
                                    receiptPickerLauncher.launch(arrayOf("image/*", "application/pdf"))
                                }
                                .padding(vertical = 16.dp, horizontal = 16.dp)
                                .testTag("add_photo_receipt_box"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AttachFile,
                                    contentDescription = "Add Photo or Receipt",
                                    tint = PvosExpenseColors.IndigoPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Add Photo / Receipt",
                                        color = PvosExpenseColors.IndigoPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "PNG, JPG or PDF (Max 5 MB)",
                                        color = PvosExpenseColors.TextMuted,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { dateMillis = it }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (showNewSubcategoryDialog) {
        AlertDialog(
            onDismissRequest = { showNewSubcategoryDialog = false },
            title = {
                Text(
                    text = "Add Subcategory",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Create a custom subcategory under ${selectedCategory.displayName}:",
                        fontSize = 13.sp,
                        color = PvosExpenseColors.TextSecondary
                    )
                    OutlinedTextField(
                        value = newSubcategoryInput,
                        onValueChange = { newSubcategoryInput = it },
                        placeholder = { Text("e.g., Generator Fuel") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_subcategory_dialog_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newSubcategoryInput.trim()
                        if (trimmed.isNotBlank()) {
                            onAddSubcategory(selectedCategory.displayName, trimmed) { created ->
                                selectedSubcategory = created?.name ?: trimmed
                                showNewSubcategoryDialog = false
                                showSubcategoryList = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PvosExpenseColors.IndigoPrimary),
                    modifier = Modifier.testTag("new_subcategory_dialog_save")
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewSubcategoryDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun FieldLabel(
    text: String,
    required: Boolean
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
            color = PvosExpenseColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        if (required) {
            Text(
                text = " *",
                color = PvosExpenseColors.DueRed,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

fun formatFileSizeKb(bytes: Long): String {
    if (bytes <= 0L) return "245 KB"
    val kb = (bytes / 1024L).coerceAtLeast(1L)
    return if (kb >= 1024L) {
        String.format(Locale.US, "%.1f MB", kb / 1024.0)
    } else {
        "$kb KB"
    }
}
