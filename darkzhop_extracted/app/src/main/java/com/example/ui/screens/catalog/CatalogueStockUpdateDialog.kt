package com.example.ui.screens.catalog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.MovementType
import com.example.data.model.ProductEntity
import com.example.data.model.ProductVariantEntity
import com.example.data.model.StoreSettingsEntity
import com.example.data.repository.DynamicCostingEngine
import com.example.data.repository.PricingPolicyMode

private val StockIndigo = Color(0xFF4F46E5)
private val StockGreen = Color(0xFF16A34A)
private val StockSlate = Color(0xFF0F172A)
private val StockMuted = Color(0xFF64748B)
private val StockBorder = Color(0xFFE2E8F0)

/**
 * Catalogue Stock Update Modal (Phase 14):
 * Strictly separates:
 * - Stock Purchase Receipt (+qty @ unit cost -> weighted average cost updated, selling price invariant, creates PurchaseEntity + PURCHASE ledger)
 * - Stock Adjustment (audit count / damaged / shrinkage -> never creates a negative purchase, logs inventory ledger)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogueStockUpdateDialog(
    product: ProductEntity,
    variants: List<ProductVariantEntity>,
    settings: StoreSettingsEntity,
    onDismiss: () -> Unit,
    onSubmit: (
        variantId: Long,
        quantityChange: Int,
        isPurchaseReceipt: Boolean,
        purchaseUnitCost: Double,
        adjustmentType: MovementType,
        reason: String,
        supplierName: String,
        batchNo: String,
        expiryDate: String
    ) -> Unit
) {
    val activeVariants = remember(variants) { variants.filter { it.isActive } }
    var selectedVariant by remember { mutableStateOf(activeVariants.firstOrNull()) }
    var variantDropdownExpanded by remember { mutableStateOf(false) }

    var isPurchaseMode by remember { mutableStateOf(true) }
    var quantityText by remember { mutableStateOf("1") }
    var purchasePriceText by remember(selectedVariant) {
        val defaultCost = selectedVariant?.costPrice?.takeIf { it > 0.0 }
            ?: product.purchasePrice.takeIf { it > 0.0 }
            ?: 0.0
        mutableStateOf(if (defaultCost > 0.0) defaultCost.toString() else "")
    }
    var supplierName by remember { mutableStateOf("Direct Stock Receipt") }
    var selectedAdjustmentReason by remember { mutableStateOf("Audit Count") }
    var customReason by remember { mutableStateOf("") }
    var batchNo by remember { mutableStateOf("") }
    var expiryDate by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val currency = settings.currencySymbol
    val currentStock = selectedVariant?.stockQuantity ?: product.stockQuantity
    val currentAvgCost = selectedVariant?.let {
        if (it.averageCostPrice > 0.0) it.averageCostPrice else it.costPrice
    } ?: product.effectiveCostPrice
    val currentSellingPrice = selectedVariant?.sellingPrice ?: product.sellingPrice
    val unitLabel = selectedVariant?.unit?.ifBlank { product.unit } ?: product.unit

    val parsedQty = quantityText.toIntOrNull() ?: 0
    val parsedPurchaseCost = purchasePriceText.toDoubleOrNull() ?: 0.0

    val previewValuation = remember(currentStock, currentAvgCost, parsedQty, parsedPurchaseCost, isPurchaseMode, currentSellingPrice) {
        if (isPurchaseMode && parsedQty > 0 && parsedPurchaseCost > 0.0) {
            DynamicCostingEngine.calculatePurchaseReceiptValuation(
                existingQuantity = currentStock.toDouble(),
                existingAverageCost = currentAvgCost,
                receivedQuantity = parsedQty.toDouble(),
                grossUnitPurchaseCost = parsedPurchaseCost,
                currentSellingPrice = currentSellingPrice,
                pricingPolicyMode = PricingPolicyMode.MANUAL
            )
        } else null
    }

    Dialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 500.dp),
            shape = RoundedCornerShape(20.dp),
            color = Color.White
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFDCFCE7)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Inventory2,
                            contentDescription = "Update Stock",
                            tint = StockGreen,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Update Stock",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = StockSlate
                        )
                        Text(
                            text = product.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = StockMuted
                        )
                    }
                    IconButton(onClick = { if (!isSubmitting) onDismiss() }) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = StockMuted)
                    }
                }

                // Variant Picker when product has variants
                if (product.hasVariants && activeVariants.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = variantDropdownExpanded,
                        onExpandedChange = { variantDropdownExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedVariant?.let { "${it.variantName} (Stock: ${it.stockQuantity})" } ?: "Select Variant",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Variant") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = variantDropdownExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                        )
                        ExposedDropdownMenu(
                            expanded = variantDropdownExpanded,
                            onDismissRequest = { variantDropdownExpanded = false }
                        ) {
                            activeVariants.forEach { variant ->
                                DropdownMenuItem(
                                    text = { Text("${variant.variantName} — Stock: ${variant.stockQuantity} ${variant.unit}") },
                                    onClick = {
                                        selectedVariant = variant
                                        variantDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Current stock snapshot
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, StockBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Current Stock", style = MaterialTheme.typography.labelSmall, color = StockMuted)
                            Text(
                                text = "$currentStock $unitLabel",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = StockSlate
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Avg Cost / Sell Price", style = MaterialTheme.typography.labelSmall, color = StockMuted)
                            Text(
                                text = "$currency${"%.2f".format(currentAvgCost)} / $currency${"%.2f".format(currentSellingPrice)}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = StockIndigo
                            )
                        }
                    }
                }

                // Mode Switch: Purchase Receipt vs Stock Adjustment
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isPurchaseMode,
                        onClick = {
                            isPurchaseMode = true
                            if ((quantityText.toIntOrNull() ?: 0) < 0) quantityText = "1"
                            validationError = null
                        },
                        label = { Text("Purchase Receipt (+)", fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stock_mode_purchase")
                    )
                    FilterChip(
                        selected = !isPurchaseMode,
                        onClick = {
                            isPurchaseMode = false
                            validationError = null
                        },
                        label = { Text("Adjustment (+/-)", fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stock_mode_adjustment")
                    )
                }

                validationError?.let { err ->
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

                // Quantity Change with - / input / +
                Text(
                    text = if (isPurchaseMode) "Quantity Received *" else "Quantity Change (+/-) *",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = StockSlate
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            val current = quantityText.toIntOrNull() ?: 0
                            val next = if (isPurchaseMode) (current - 1).coerceAtLeast(1) else current - 1
                            quantityText = next.toString()
                            validationError = null
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Decrease Quantity")
                    }
                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = { raw ->
                            val filtered = if (isPurchaseMode) {
                                raw.filter { it.isDigit() }
                            } else {
                                raw.filterIndexed { idx, ch -> ch.isDigit() || (idx == 0 && ch == '-') }
                            }
                            quantityText = filtered
                            validationError = null
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stock_qty_change_input")
                    )
                    FilledTonalIconButton(
                        onClick = {
                            val current = quantityText.toIntOrNull() ?: 0
                            quantityText = (current + 1).toString()
                            validationError = null
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Increase Quantity")
                    }
                }

                if (isPurchaseMode) {
                    OutlinedTextField(
                        value = purchasePriceText,
                        onValueChange = { purchasePriceText = it; validationError = null },
                        label = { Text("Purchase Price per Unit ($currency) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stock_purchase_price_input")
                    )

                    OutlinedTextField(
                        value = supplierName,
                        onValueChange = { supplierName = it },
                        label = { Text("Supplier / Source (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (settings.enableExpiryTracking) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                label = { Text("Expiry Date") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Live Weighted Average Cost Preview
                    previewValuation?.let { valResult ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFEEF2FF),
                            border = BorderStroke(1.dp, Color(0xFFC7D2FE))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "Weighted-Average Cost Preview",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = StockIndigo
                                )
                                Text(
                                    text = "New Stock: ${currentStock + parsedQty} $unitLabel • New Avg Cost: $currency${"%.2f".format(valResult.newAverageCost)}/$unitLabel",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = StockSlate
                                )
                                Text(
                                    text = "Selling price remains unchanged at $currency${"%.2f".format(currentSellingPrice)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                    color = StockMuted
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Adjustment Reason",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = StockSlate
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Audit Count", "Damaged", "Shrinkage").forEach { reason ->
                            FilterChip(
                                selected = selectedAdjustmentReason == reason,
                                onClick = { selectedAdjustmentReason = reason },
                                label = { Text(reason, fontSize = 12.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customReason,
                        onValueChange = { customReason = it },
                        label = { Text("Notes / Reference (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Surface(
                        color = Color(0xFFF8FAFC),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, StockBorder)
                    ) {
                        Text(
                            text = "New Stock after adjustment: ${currentStock + parsedQty} $unitLabel (does not create a purchase bill).",
                            style = MaterialTheme.typography.bodySmall,
                            color = StockMuted,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isSubmitting
                    ) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = !isSubmitting,
                        onClick = {
                            val qty = quantityText.toIntOrNull() ?: 0
                            if (qty == 0) {
                                validationError = "Enter a non-zero quantity."
                                return@Button
                            }
                            if (isPurchaseMode) {
                                if (qty < 0) {
                                    validationError = "Purchase quantity must be positive."
                                    return@Button
                                }
                                val cost = purchasePriceText.toDoubleOrNull() ?: 0.0
                                if (cost <= 0.0) {
                                    validationError = "Enter a valid purchase price greater than 0."
                                    return@Button
                                }
                                isSubmitting = true
                                onSubmit(
                                    selectedVariant?.id ?: 0L,
                                    qty,
                                    true,
                                    cost,
                                    MovementType.PURCHASE,
                                    customReason.trim(),
                                    supplierName.trim(),
                                    batchNo.trim(),
                                    expiryDate.trim()
                                )
                            } else {
                                val allowNeg = settings.allowOutOfStockBilling || product.allowOutOfStockSale
                                if (!allowNeg && currentStock + qty < 0) {
                                    validationError = "Cannot reduce stock below 0 (current stock: $currentStock)."
                                    return@Button
                                }
                                val moveType = when (selectedAdjustmentReason) {
                                    "Damaged", "Shrinkage" -> MovementType.WASTAGE
                                    else -> MovementType.MANUAL_ADJUSTMENT
                                }
                                val finalReason = if (customReason.isNotBlank()) {
                                    "$selectedAdjustmentReason — ${customReason.trim()}"
                                } else selectedAdjustmentReason
                                isSubmitting = true
                                onSubmit(
                                    selectedVariant?.id ?: 0L,
                                    qty,
                                    false,
                                    0.0,
                                    moveType,
                                    finalReason,
                                    "",
                                    "",
                                    ""
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = if (isPurchaseMode) StockGreen else StockIndigo),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("confirm_stock_update_button")
                    ) {
                        Text("Update Stock", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
