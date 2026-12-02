package com.example.ui.screens.catalog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.Groups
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
import androidx.compose.ui.window.Dialog
import com.example.data.model.CustomerEntity
import com.example.data.model.ProductVariantEntity
import com.example.data.model.WholesalePriceTierEntity
import com.example.data.repository.WholesalePricingEngine

private val WholesaleIndigo = Color(0xFF4F46E5)
private val WholesaleSlate = Color(0xFF0F172A)
private val WholesaleMuted = Color(0xFF64748B)
private val WholesaleBorder = Color(0xFFE2E8F0)

/**
 * Wholesale Pricing Section Card inside Add/Edit Product.
 * Supports:
 * 1. General Quantity Tiers (e.g., 10+ pcs -> lower rate)
 * 2. Customer-Specific Price Agreements linked to canonical CustomerEntity.id
 */
@Composable
fun WholesalePricingSectionCard(
    wholesaleEnabled: Boolean,
    onToggleWholesale: (Boolean) -> Unit,
    tiers: List<WholesalePriceTierEntity>,
    customers: List<CustomerEntity>,
    variants: List<ProductVariantEntity>,
    currencySymbol: String,
    onAddTier: (WholesalePriceTierEntity) -> Unit,
    onDeleteTier: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddTierDialog by remember { mutableStateOf(false) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, WholesaleBorder),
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
                        imageVector = Icons.Outlined.Groups,
                        contentDescription = "Wholesale Pricing",
                        tint = WholesaleIndigo,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Wholesale Pricing",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = WholesaleSlate
                    )
                    Text(
                        text = "Quantity slabs & customer-specific rates applied in Billing",
                        style = MaterialTheme.typography.bodySmall,
                        color = WholesaleMuted
                    )
                }
                Switch(
                    checked = wholesaleEnabled,
                    onCheckedChange = onToggleWholesale,
                    modifier = Modifier.testTag("switch_wholesale_pricing"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = WholesaleIndigo
                    )
                )
            }

            if (wholesaleEnabled) {
                Spacer(modifier = Modifier.height(12.dp))

                if (tiers.isEmpty()) {
                    Text(
                        text = "No wholesale tiers configured. Add quantity slabs or customer price agreements.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WholesaleMuted,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                } else {
                    tiers.forEachIndexed { idx, tier ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFF8FAFC),
                            border = BorderStroke(1.dp, WholesaleBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val badge = if (tier.isCustomerAgreement) {
                                        "Customer: ${tier.customerNameSnapshot.ifBlank { tier.customerId }}"
                                    } else {
                                        "General Wholesale"
                                    }
                                    Text(
                                        text = tier.tierName.ifBlank { badge },
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = WholesaleSlate
                                    )
                                    val qtyRange = "${tier.minQuantity}+ qty"
                                    val variantInfo = if (tier.variantId > 0L) {
                                        variants.firstOrNull { it.id == tier.variantId }?.variantName?.let { " • $it" } ?: ""
                                    } else ""
                                    Text(
                                        text = "$badge • $qtyRange • $currencySymbol${"%.2f".format(tier.pricePerUnit)}/unit$variantInfo",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WholesaleIndigo
                                    )
                                }
                                IconButton(onClick = { onDeleteTier(idx) }, modifier = Modifier.size(40.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Tier", tint = Color(0xFFDC2626), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        if (idx < tiers.lastIndex) Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = { showAddTierDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("add_wholesale_tier_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.2.dp, WholesaleIndigo)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Wholesale Tier", tint = WholesaleIndigo)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Wholesale Tier / Customer Rate", color = WholesaleIndigo, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (showAddTierDialog) {
        AddWholesaleTierDialog(
            existingTiers = tiers,
            customers = customers,
            variants = variants,
            currencySymbol = currencySymbol,
            onDismiss = { showAddTierDialog = false },
            onSave = { newTier ->
                onAddTier(newTier)
                showAddTierDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddWholesaleTierDialog(
    existingTiers: List<WholesalePriceTierEntity>,
    customers: List<CustomerEntity>,
    variants: List<ProductVariantEntity>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (WholesalePriceTierEntity) -> Unit
) {
    var isCustomerSpecific by remember { mutableStateOf(false) }
    var selectedCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var customerMenuExpanded by remember { mutableStateOf(false) }
    var selectedVariantId by remember { mutableStateOf(0L) }
    var variantMenuExpanded by remember { mutableStateOf(false) }
    var tierName by remember { mutableStateOf("") }
    var minQtyText by remember { mutableStateOf("10") }
    var unitPriceText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = Color.White
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Add Wholesale Tier",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = WholesaleSlate,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = WholesaleMuted)
                    }
                }

                errorMsg?.let { err ->
                    Text(text = err, color = Color(0xFFDC2626), style = MaterialTheme.typography.bodySmall)
                }

                // General vs Customer-Specific selector
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isCustomerSpecific,
                        onClick = { isCustomerSpecific = false; errorMsg = null },
                        label = { Text("Quantity Tier") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = isCustomerSpecific,
                        onClick = { isCustomerSpecific = true; errorMsg = null },
                        label = { Text("Customer Rate") },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (isCustomerSpecific) {
                    ExposedDropdownMenuBox(
                        expanded = customerMenuExpanded,
                        onExpandedChange = { customerMenuExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedCustomer?.let { "${it.name}${if (it.phone.isNotBlank()) " (${it.phone})" else ""}" }
                                ?: "Select Customer *",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Customer Account") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerMenuExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                        )
                        ExposedDropdownMenu(
                            expanded = customerMenuExpanded,
                            onDismissRequest = { customerMenuExpanded = false }
                        ) {
                            if (customers.isEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("No customers saved yet") },
                                    onClick = { customerMenuExpanded = false }
                                )
                            } else {
                                customers.forEach { cust ->
                                    DropdownMenuItem(
                                        text = { Text("${cust.name} ${if (cust.phone.isNotBlank()) "• ${cust.phone}" else ""}") },
                                        onClick = {
                                            selectedCustomer = cust
                                            if (tierName.isBlank()) tierName = "${cust.name} Rate"
                                            customerMenuExpanded = false
                                            errorMsg = null
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                if (variants.any { it.id > 0L }) {
                    val savedVars = variants.filter { it.id > 0L }
                    val selectedVarName = savedVars.firstOrNull { it.id == selectedVariantId }?.variantName ?: "All Variants"
                    ExposedDropdownMenuBox(
                        expanded = variantMenuExpanded,
                        onExpandedChange = { variantMenuExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedVarName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Applies To Variant") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = variantMenuExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                        )
                        ExposedDropdownMenu(
                            expanded = variantMenuExpanded,
                            onDismissRequest = { variantMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("All Variants (Product-wide)") },
                                onClick = { selectedVariantId = 0L; variantMenuExpanded = false }
                            )
                            savedVars.forEach { v ->
                                DropdownMenuItem(
                                    text = { Text(v.variantName) },
                                    onClick = { selectedVariantId = v.id; variantMenuExpanded = false }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = tierName,
                    onValueChange = { tierName = it },
                    label = { Text("Tier Label (e.g., Carton Rate, Dealer Rate)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = minQtyText,
                        onValueChange = { minQtyText = it.filter { ch -> ch.isDigit() }; errorMsg = null },
                        label = { Text("Min Qty *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wholesale_min_qty_input")
                    )
                    OutlinedTextField(
                        value = unitPriceText,
                        onValueChange = { unitPriceText = it; errorMsg = null },
                        label = { Text("Price ($currencySymbol) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("wholesale_unit_price_input")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (isCustomerSpecific && selectedCustomer == null) {
                                errorMsg = "Select a customer account for customer-specific pricing."
                                return@Button
                            }
                            val minQty = minQtyText.toIntOrNull() ?: 0
                            val price = unitPriceText.toDoubleOrNull() ?: -1.0
                            val candidate = WholesalePriceTierEntity(
                                productId = 0L,
                                variantId = selectedVariantId,
                                customerId = if (isCustomerSpecific) selectedCustomer?.id ?: "" else "",
                                customerNameSnapshot = if (isCustomerSpecific) selectedCustomer?.name ?: "" else "",
                                tierName = tierName.trim().ifBlank {
                                    if (isCustomerSpecific) "${selectedCustomer?.name ?: "Customer"} Wholesale" else "$minQty+ Qty Tier"
                                },
                                minQuantity = minQty,
                                pricePerUnit = price,
                                isActive = true
                            )
                            val err = WholesalePricingEngine.validateTiers(existingTiers + candidate)
                            if (err != null) {
                                errorMsg = err
                                return@Button
                            }
                            onSave(candidate)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WholesaleIndigo),
                        modifier = Modifier.testTag("save_wholesale_tier_button")
                    ) {
                        Text("Add Tier")
                    }
                }
            }
        }
    }
}
