package com.example.ui.screens.catalog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ProductEntity
import com.example.data.model.ProductVariantEntity
import com.example.data.model.StoreSettingsEntity
import com.example.ui.components.BarcodeScannerModal

private val VarIndigo = Color(0xFF4F46E5)
private val VarSlate = Color(0xFF0F172A)
private val VarMuted = Color(0xFF64748B)
private val VarBorder = Color(0xFFE2E8F0)

/**
 * Modular Variants editor card shown inside Add/Edit Product when StoreSettings.enableMultipleVariants is ON.
 * Variant stock is owned per variant and never double-counted with parent stock.
 */
@Composable
fun ProductVariantsSectionCard(
    hasVariants: Boolean,
    onToggleHasVariants: (Boolean) -> Unit,
    variants: List<ProductVariantEntity>,
    defaultPrice: Double,
    defaultCost: Double,
    defaultUnit: String,
    currencySymbol: String,
    settings: StoreSettingsEntity,
    onAddOrUpdateVariant: (ProductVariantEntity, Int?) -> Unit,
    onDeleteVariant: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var showEditorDialog by remember { mutableStateOf(false) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, VarBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFEEF2FF)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Style,
                        contentDescription = "Product Variants",
                        tint = VarIndigo,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Product Variants",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = VarSlate
                    )
                    Text(
                        text = "Different sizes, colors, or packs with own price, barcode & stock",
                        style = MaterialTheme.typography.bodySmall,
                        color = VarMuted
                    )
                }
                Switch(
                    checked = hasVariants,
                    onCheckedChange = onToggleHasVariants,
                    modifier = Modifier.testTag("switch_has_variants"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = VarIndigo
                    )
                )
            }

            if (hasVariants) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    color = Color(0xFFF8FAFC),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, VarBorder)
                ) {
                    Text(
                        text = "Stock is managed individually for each variant (never double-counted with parent stock).",
                        style = MaterialTheme.typography.bodySmall,
                        color = VarMuted,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (variants.isEmpty()) {
                    Text(
                        text = "No variants added yet. Tap '+ Add Variant' below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VarMuted,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                } else {
                    variants.forEachIndexed { idx, variant ->
                        VariantSummaryRow(
                            variant = variant,
                            currencySymbol = currencySymbol,
                            onEdit = {
                                editingIndex = idx
                                showEditorDialog = true
                            },
                            onDelete = { onDeleteVariant(idx) }
                        )
                        if (idx < variants.lastIndex) {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = {
                        editingIndex = null
                        showEditorDialog = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("add_variant_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.2.dp, VarIndigo)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Variant", tint = VarIndigo)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Variant", color = VarIndigo, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (showEditorDialog) {
        val currentEditing = editingIndex?.let { variants.getOrNull(it) }
        AddEditVariantDialog(
            initial = currentEditing,
            defaultPrice = defaultPrice,
            defaultCost = defaultCost,
            defaultUnit = defaultUnit,
            currencySymbol = currencySymbol,
            settings = settings,
            onDismiss = { showEditorDialog = false },
            onSave = { savedVariant ->
                onAddOrUpdateVariant(savedVariant, editingIndex)
                showEditorDialog = false
            }
        )
    }
}

@Composable
private fun VariantSummaryRow(
    variant: ProductVariantEntity,
    currencySymbol: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, VarBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = variant.variantName,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    color = VarSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val metaParts = buildList {
                    add("$currencySymbol${"%.2f".format(variant.sellingPrice)}")
                    if (variant.trackInventory) add("Stock: ${variant.stockQuantity} ${variant.unit}")
                    if (variant.barcode.isNotBlank()) add("Code: ${variant.barcode}")
                    if (variant.attributesJson.isNotBlank()) add(variant.attributesJson)
                }
                Text(
                    text = metaParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = VarMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.Edit, contentDescription = "Edit Variant", tint = VarIndigo, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.Delete, contentDescription = "Delete Variant", tint = Color(0xFFDC2626), modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun AddEditVariantDialog(
    initial: ProductVariantEntity?,
    defaultPrice: Double,
    defaultCost: Double,
    defaultUnit: String,
    currencySymbol: String,
    settings: StoreSettingsEntity,
    onDismiss: () -> Unit,
    onSave: (ProductVariantEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.variantName ?: "") }
    var attributes by remember { mutableStateOf(initial?.attributesJson ?: "") }
    var sku by remember { mutableStateOf(initial?.sku ?: "") }
    var barcode by remember { mutableStateOf(initial?.barcode ?: "") }
    var sellingPriceText by remember {
        mutableStateOf(
            if (initial != null && initial.sellingPrice > 0.0) initial.sellingPrice.toString()
            else if (defaultPrice > 0.0) defaultPrice.toString() else ""
        )
    }
    var costPriceText by remember {
        mutableStateOf(
            if (initial != null && initial.costPrice > 0.0) initial.costPrice.toString()
            else if (defaultCost > 0.0) defaultCost.toString() else ""
        )
    }
    var mrpText by remember { mutableStateOf(if (initial != null && initial.mrp > 0.0) initial.mrp.toString() else "") }
    var unit by remember { mutableStateOf(initial?.unit?.ifBlank { defaultUnit } ?: defaultUnit) }
    var stockText by remember { mutableStateOf((initial?.stockQuantity ?: 0).toString()) }
    var minStockText by remember { mutableStateOf((initial?.minimumStock ?: 5).toString()) }
    var batchNo by remember { mutableStateOf(initial?.batchNo ?: "") }
    var expiryDate by remember { mutableStateOf(initial?.expiryDate ?: "") }
    var warranty by remember { mutableStateOf(initial?.warrantyTerms ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showScanner by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(20.dp),
            color = Color.White
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (initial == null) "Add Variant" else "Edit Variant",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = VarSlate,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = VarMuted)
                    }
                }

                errorMsg?.let { err ->
                    Surface(
                        color = Color(0xFFFEF2F2),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFFFECACA))
                    ) {
                        Text(
                            text = err,
                            color = Color(0xFFDC2626),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("Variant Name * (e.g., Large / 500g / Blue-M)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("variant_name_input")
                )

                OutlinedTextField(
                    value = attributes,
                    onValueChange = { attributes = it },
                    label = { Text("Attributes (optional, e.g., Size: M, Color: Blue)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = sellingPriceText,
                        onValueChange = { sellingPriceText = it; errorMsg = null },
                        label = { Text("Selling Price ($currencySymbol) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("variant_price_input")
                    )
                    OutlinedTextField(
                        value = costPriceText,
                        onValueChange = { costPriceText = it },
                        label = { Text("Cost Price ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (settings.enableMrp) {
                    OutlinedTextField(
                        value = mrpText,
                        onValueChange = { mrpText = it },
                        label = { Text("MRP ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (settings.enableBarcodeIdentification) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = barcode,
                            onValueChange = { barcode = it },
                            label = { Text("Variant Barcode") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("variant_barcode_input")
                        )
                        FilledTonalIconButton(
                            onClick = { showScanner = true },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Variant Barcode", tint = VarIndigo)
                        }
                    }
                    OutlinedTextField(
                        value = sku,
                        onValueChange = { sku = it },
                        label = { Text("Variant SKU") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (settings.trackProductStock) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = stockText,
                            onValueChange = { stockText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Opening Stock") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("variant_stock_input")
                        )
                        OutlinedTextField(
                            value = minStockText,
                            onValueChange = { minStockText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Min Stock Alert") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text("Unit (pcs, kg, g, L, pack)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (settings.enableExpiryTracking) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = batchNo,
                            onValueChange = { batchNo = it },
                            label = { Text("Batch No") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = expiryDate,
                            onValueChange = { expiryDate = it },
                            label = { Text("Expiry (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (settings.enableWarranty) {
                    OutlinedTextField(
                        value = warranty,
                        onValueChange = { warranty = it },
                        label = { Text("Variant Warranty (e.g., 12 Months)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val cleanName = name.trim()
                            val price = sellingPriceText.toDoubleOrNull() ?: -1.0
                            if (cleanName.isBlank()) {
                                errorMsg = "Variant name is required."
                                return@Button
                            }
                            if (price <= 0.0) {
                                errorMsg = "Enter a valid selling price greater than 0."
                                return@Button
                            }
                            val cost = costPriceText.toDoubleOrNull() ?: 0.0
                            onSave(
                                (initial ?: ProductVariantEntity(
                                    productId = 0L,
                                    variantName = cleanName
                                )).copy(
                                    variantName = cleanName,
                                    attributesJson = attributes.trim(),
                                    sku = sku.trim(),
                                    barcode = barcode.trim(),
                                    sellingPrice = price,
                                    costPrice = cost,
                                    averageCostPrice = initial?.averageCostPrice?.takeIf { it > 0.0 } ?: cost,
                                    mrp = mrpText.toDoubleOrNull() ?: 0.0,
                                    unit = unit.trim().ifBlank { "pcs" },
                                    stockQuantity = stockText.toIntOrNull() ?: 0,
                                    minimumStock = minStockText.toIntOrNull() ?: 5,
                                    batchNo = batchNo.trim(),
                                    expiryDate = expiryDate.trim(),
                                    hasWarranty = warranty.isNotBlank(),
                                    warrantyTerms = warranty.trim(),
                                    isActive = true
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VarIndigo),
                        modifier = Modifier.testTag("save_variant_button")
                    ) {
                        Text("Save Variant")
                    }
                }
            }
        }
    }

    if (showScanner) {
        BarcodeScannerModal(
            availableProducts = emptyList(),
            onBarcodeScanned = { code ->
                barcode = code
                showScanner = false
            },
            onDismiss = { showScanner = false }
        )
    }
}

/**
 * Billing Variant Picker Dialog/Sheet:
 * Appears when a cashier taps a product in Billing that has multiple active variants.
 */
@Composable
fun BillingVariantPickerDialog(
    product: ProductEntity,
    variants: List<ProductVariantEntity>,
    currencySymbol: String,
    allowOutOfStock: Boolean,
    onSelectVariant: (ProductVariantEntity) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp),
            shape = RoundedCornerShape(20.dp),
            color = Color.White
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = product.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = VarSlate
                        )
                        Text(
                            text = "Select a variant to add to cart",
                            style = MaterialTheme.typography.bodySmall,
                            color = VarMuted
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = VarMuted)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(variants, key = { it.id }) { variant ->
                        val isOut = variant.trackInventory && variant.stockQuantity <= 0 && !allowOutOfStock
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isOut) { onSelectVariant(variant) }
                                .testTag("billing_variant_option_${variant.id}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isOut) Color(0xFFF8FAFC) else Color(0xFFEEF2FF).copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, if (isOut) VarBorder else Color(0xFFC7D2FE))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = variant.variantName,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (isOut) VarMuted else VarSlate
                                    )
                                    val sub = buildList {
                                        if (variant.attributesJson.isNotBlank()) add(variant.attributesJson)
                                        if (variant.trackInventory) {
                                            add(if (variant.stockQuantity <= 0) "Out of Stock" else "Stock: ${variant.stockQuantity} ${variant.unit}")
                                        }
                                        if (variant.sku.isNotBlank()) add("SKU: ${variant.sku}")
                                    }.joinToString(" • ")
                                    if (sub.isNotBlank()) {
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isOut) Color(0xFFDC2626) else VarMuted
                                        )
                                    }
                                }
                                Text(
                                    text = "$currencySymbol${"%.2f".format(variant.sellingPrice)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (isOut) VarMuted else VarIndigo
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
