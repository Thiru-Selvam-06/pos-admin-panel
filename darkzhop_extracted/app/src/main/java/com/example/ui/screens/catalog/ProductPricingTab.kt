package com.example.ui.screens.catalog

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CustomerEntity
import com.example.data.model.ProductVariantEntity
import com.example.data.model.StoreSettingsEntity
import com.example.data.model.WholesalePriceTierEntity

/**
 * Pure helper for tax and profitability preview calculations so JVM unit tests
 * can verify honest fallback behavior when cost or selling price is missing.
 */
object PricingPreviewCalculator {
    data class TaxPreview(
        val basePrice: Double,
        val gstAmount: Double,
        val customerPrice: Double
    )

    data class ProfitPreview(
        val hasValidCostAndPrice: Boolean,
        val profitPerUnit: Double,
        val marginPercent: Double
    )

    fun computeTax(sellingPrice: Double, taxPercent: Double, isWithTax: Boolean): TaxPreview {
        if (sellingPrice <= 0.0) return TaxPreview(0.0, 0.0, 0.0)
        if (taxPercent <= 0.0) return TaxPreview(sellingPrice, 0.0, sellingPrice)
        return if (isWithTax) {
            val base = sellingPrice / (1.0 + taxPercent / 100.0)
            TaxPreview(base, sellingPrice - base, sellingPrice)
        } else {
            val gst = sellingPrice * taxPercent / 100.0
            TaxPreview(sellingPrice, gst, sellingPrice + gst)
        }
    }

    fun computeProfit(basePrice: Double, costPrice: Double, sellingPrice: Double): ProfitPreview {
        if (costPrice <= 0.0 || sellingPrice <= 0.0 || basePrice <= 0.0) {
            return ProfitPreview(
                hasValidCostAndPrice = false,
                profitPerUnit = 0.0,
                marginPercent = 0.0
            )
        }
        val profit = basePrice - costPrice
        val margin = (profit / basePrice) * 100.0
        return ProfitPreview(
            hasValidCostAndPrice = true,
            profitPerUnit = profit,
            marginPercent = margin
        )
    }
}

/**
 * Section 2: Pricing — Responsive Cost/Selling/MRP row, Tax Details with Base/GST/Customer
 * strip + collapsible Profit Preview (collapsed by default, Margin % & Profit per Unit only),
 * and compact Wholesale Pricing (Bulk Tiers + Customer Rate).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductPricingTab(
    settings: StoreSettingsEntity,
    currencySymbol: String,
    hasVariants: Boolean,
    costPriceText: String,
    onCostPriceChange: (String) -> Unit,
    sellingPriceText: String,
    onSellingPriceChange: (String) -> Unit,
    priceError: String?,
    mrpText: String,
    onMrpChange: (String) -> Unit,
    isWithTax: Boolean,
    onIsWithTaxChange: (Boolean) -> Unit,
    taxPercentageText: String,
    onTaxPercentageChange: (String) -> Unit,
    hsnCode: String,
    onHsnCodeChange: (String) -> Unit,
    wholesaleEnabled: Boolean,
    onWholesaleEnabledChange: (Boolean) -> Unit,
    wholesaleTiers: List<WholesalePriceTierEntity>,
    allCustomers: List<CustomerEntity>,
    draftVariants: List<ProductVariantEntity>,
    onAddInlineTier: () -> Unit,
    onUpdateTier: (Int, WholesalePriceTierEntity) -> Unit,
    onDeleteTier: (Int) -> Unit,
    onAddCustomTier: (WholesalePriceTierEntity) -> Unit
) {
    var taxMenuExpanded by remember { mutableStateOf(false) }
    var profitPreviewExpanded by remember { mutableStateOf(false) }
    val fontScale = LocalDensity.current.fontScale

    val parsedCost = costPriceText.toDoubleOrNull() ?: 0.0
    val parsedSelling = sellingPriceText.toDoubleOrNull() ?: 0.0
    val parsedTax = if (settings.enableTaxCompliance) (taxPercentageText.toDoubleOrNull() ?: 0.0) else 0.0

    val taxPreview = remember(parsedSelling, parsedTax, isWithTax) {
        PricingPreviewCalculator.computeTax(parsedSelling, parsedTax, isWithTax)
    }
    val profitPreview = remember(taxPreview.basePrice, parsedCost, parsedSelling) {
        PricingPreviewCalculator.computeProfit(taxPreview.basePrice, parsedCost, parsedSelling)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Card 1: Pricing (no redundant subtitle)
        ModernSectionCard(
            title = "Pricing",
            icon = Icons.Outlined.LocalOffer
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val useSingleThreeColumnRow = !settings.enableMrp || (maxWidth >= 300.dp && fontScale < 1.3f)
                if (useSingleThreeColumnRow) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ModernLabeledField(
                            label = "Cost Price",
                            value = costPriceText,
                            onValueChange = onCostPriceChange,
                            placeholder = "0.00",
                            keyboardType = KeyboardType.Decimal,
                            modifier = Modifier.weight(1f),
                            testTag = "product_cost_price_input"
                        )
                        ModernLabeledField(
                            label = if (settings.enableMultipleVariants && hasVariants) "Base Price" else "Selling Price",
                            required = !(settings.enableMultipleVariants && hasVariants),
                            value = sellingPriceText,
                            onValueChange = onSellingPriceChange,
                            placeholder = "0.00",
                            isError = priceError != null,
                            errorText = priceError,
                            keyboardType = KeyboardType.Decimal,
                            modifier = Modifier.weight(1f),
                            testTag = "product_selling_price_input"
                        )
                        if (settings.enableMrp) {
                            ModernLabeledField(
                                label = "MRP",
                                value = mrpText,
                                onValueChange = onMrpChange,
                                placeholder = "Optional",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f),
                                testTag = "product_mrp_input"
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ModernLabeledField(
                                label = "Cost Price",
                                value = costPriceText,
                                onValueChange = onCostPriceChange,
                                placeholder = "0.00",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f),
                                testTag = "product_cost_price_input"
                            )
                            ModernLabeledField(
                                label = if (settings.enableMultipleVariants && hasVariants) "Base Price" else "Selling Price",
                                required = !(settings.enableMultipleVariants && hasVariants),
                                value = sellingPriceText,
                                onValueChange = onSellingPriceChange,
                                placeholder = "0.00",
                                isError = priceError != null,
                                errorText = priceError,
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f),
                                testTag = "product_selling_price_input"
                            )
                        }
                        if (settings.enableMrp) {
                            ModernLabeledField(
                                label = "MRP",
                                optionalHint = true,
                                value = mrpText,
                                onValueChange = onMrpChange,
                                placeholder = "Optional",
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "product_mrp_input"
                            )
                        }
                    }
                }
            }

            // If Tax Details is turned off in Product Settings, host collapsible Profit Preview here
            if (!settings.enableTaxCompliance) {
                CollapsibleProfitPreviewBlock(
                    expanded = profitPreviewExpanded,
                    onToggle = { profitPreviewExpanded = !profitPreviewExpanded },
                    profitPreview = profitPreview,
                    currencySymbol = currencySymbol
                )
            }
        }

        // Card 2: Tax Details (retains Base Price, GST Amount, Customer Price + collapsible Profit Preview)
        if (settings.enableTaxCompliance) {
            ModernSectionCard(
                title = "Tax Details",
                icon = Icons.Outlined.Layers
            ) {
                ModernSegmentedControl(
                    options = listOf(true to "GST Included", false to "GST Excluded"),
                    selected = isWithTax,
                    onSelect = onIsWithTaxChange,
                    testTagPrefix = "tax_mode"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "GST Rate",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ModernTitle
                        )
                        ExposedDropdownMenuBox(
                            expanded = taxMenuExpanded,
                            onExpandedChange = { taxMenuExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = if (taxPercentageText.isBlank()) "0% GST" else "$taxPercentageText% GST",
                                onValueChange = {},
                                readOnly = true,
                                singleLine = true,
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = taxMenuExpanded) },
                                shape = RoundedCornerShape(10.dp),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, color = ModernTitle),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = ModernFieldBg,
                                    focusedBorderColor = ModernCharcoal,
                                    unfocusedBorderColor = ModernBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor()
                                    .testTag("gst_rate_selector")
                            )
                            ExposedDropdownMenu(
                                expanded = taxMenuExpanded,
                                onDismissRequest = { taxMenuExpanded = false }
                            ) {
                                listOf("0", "5", "12", "18", "28").forEach { rate ->
                                    DropdownMenuItem(
                                        text = { Text("$rate% GST") },
                                        onClick = {
                                            onTaxPercentageChange(rate)
                                            taxMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    ModernLabeledField(
                        label = "HSN / SAC",
                        value = hsnCode,
                        onValueChange = onHsnCodeChange,
                        placeholder = "Enter HSN / SAC",
                        modifier = Modifier.weight(1f),
                        testTag = "product_hsn_input"
                    )
                }

                ModernMetricSummaryStrip(
                    items = listOf(
                        "Base Price" to "$currencySymbol${"%.2f".format(taxPreview.basePrice)}",
                        "GST Amount" to "$currencySymbol${"%.2f".format(taxPreview.gstAmount)}",
                        "Customer Price" to "$currencySymbol${"%.2f".format(taxPreview.customerPrice)}"
                    )
                )

                // Compact collapsible Profit Preview directly below Tax summary (collapsed by default)
                CollapsibleProfitPreviewBlock(
                    expanded = profitPreviewExpanded,
                    onToggle = { profitPreviewExpanded = !profitPreviewExpanded },
                    profitPreview = profitPreview,
                    currencySymbol = currencySymbol
                )
            }
        }

        // Card 3: Wholesale Pricing (compact until toggled ON; preserves Bulk Tiers + Customer Pricing)
        if (settings.enableWholesalePricing) {
            ModernWholesaleSectionCard(
                wholesaleEnabled = wholesaleEnabled,
                onToggleWholesale = onWholesaleEnabledChange,
                tiers = wholesaleTiers,
                customers = allCustomers,
                variants = draftVariants,
                currencySymbol = currencySymbol,
                onAddInlineTier = onAddInlineTier,
                onUpdateTier = onUpdateTier,
                onDeleteTier = onDeleteTier,
                onAddCustomTier = onAddCustomTier
            )
        }
    }
}

@Composable
private fun CollapsibleProfitPreviewBlock(
    expanded: Boolean,
    onToggle: () -> Unit,
    profitPreview: PricingPreviewCalculator.ProfitPreview,
    currencySymbol: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .testTag("profit_preview_toggle"),
        shape = RoundedCornerShape(10.dp),
        color = ModernSurfaceBg,
        border = BorderStroke(1.dp, ModernBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.BarChart,
                    contentDescription = "Profit Preview",
                    tint = ModernTitle,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Profit Preview",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ModernTitle,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse profit preview" else "Expand profit preview",
                    tint = ModernMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (profitPreview.hasValidCostAndPrice) {
                        ModernMetricSummaryStrip(
                            items = listOf(
                                "Margin %" to "${"%.1f".format(profitPreview.marginPercent)}%",
                                "Profit per Unit" to "$currencySymbol${"%.2f".format(profitPreview.profitPerUnit)}"
                            ),
                            highlightIndex = if (profitPreview.profitPerUnit > 0.0) 1 else -1,
                            modifier = Modifier.testTag("profit_preview_metrics")
                        )
                    } else {
                        ModernMetricSummaryStrip(
                            items = listOf(
                                "Margin %" to "—",
                                "Profit per Unit" to "—"
                            ),
                            modifier = Modifier.testTag("profit_preview_metrics")
                        )
                        Text(
                            text = "Enter both Cost Price and Selling Price to preview margin and profit.",
                            fontSize = 11.5.sp,
                            color = ModernMuted,
                            modifier = Modifier.padding(horizontal = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModernWholesaleSectionCard(
    wholesaleEnabled: Boolean,
    onToggleWholesale: (Boolean) -> Unit,
    tiers: List<WholesalePriceTierEntity>,
    customers: List<CustomerEntity>,
    variants: List<ProductVariantEntity>,
    currencySymbol: String,
    onAddInlineTier: () -> Unit,
    onUpdateTier: (Int, WholesalePriceTierEntity) -> Unit,
    onDeleteTier: (Int) -> Unit,
    onAddCustomTier: (WholesalePriceTierEntity) -> Unit
) {
    var showCustomerTierDialog by remember { mutableStateOf(false) }

    ModernSectionCard(
        title = "Wholesale Pricing",
        subtitle = "Bulk slabs and customer rates",
        icon = Icons.Outlined.Layers,
        trailing = {
            ModernGreenSwitch(
                checked = wholesaleEnabled,
                onCheckedChange = onToggleWholesale,
                modifier = Modifier.testTag("switch_wholesale_pricing")
            )
        }
    ) {
        if (wholesaleEnabled) {
            if (tiers.isEmpty()) {
                Text(
                    text = "Add quantity slabs (e.g., Retailer 10+, Distributor 50+) or customer-specific rates.",
                    fontSize = 12.sp,
                    color = ModernMuted
                )
            } else {
                tiers.forEachIndexed { idx, tier ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = ModernSurfaceBg,
                        border = BorderStroke(1.dp, ModernBorder)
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
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Tier ${idx + 1}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ModernTitle
                                    )
                                    if (tier.isCustomerAgreement) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color(0xFFEEF2FF)
                                        ) {
                                            Text(
                                                text = tier.customerNameSnapshot.ifBlank { "Customer Rate" },
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFF4338CA),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteTier(idx) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete Tier",
                                        tint = ModernDanger,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = tier.tierName,
                                    onValueChange = { onUpdateTier(idx, tier.copy(tierName = it)) },
                                    label = { Text("Tier Name", fontSize = 11.sp) },
                                    placeholder = { Text("Retailer", fontSize = 12.sp) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = Color.White,
                                        unfocusedContainerColor = Color.White,
                                        focusedBorderColor = ModernCharcoal,
                                        unfocusedBorderColor = ModernBorder
                                    ),
                                    modifier = Modifier.weight(1.25f)
                                )
                                OutlinedTextField(
                                    value = if (tier.minQuantity <= 0) "" else tier.minQuantity.toString(),
                                    onValueChange = { raw ->
                                        val parsed = raw.filter { it.isDigit() }.toIntOrNull() ?: 0
                                        onUpdateTier(idx, tier.copy(minQuantity = parsed))
                                    },
                                    label = { Text("Min Qty", fontSize = 11.sp) },
                                    placeholder = { Text("10", fontSize = 12.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = Color.White,
                                        unfocusedContainerColor = Color.White,
                                        focusedBorderColor = ModernCharcoal,
                                        unfocusedBorderColor = ModernBorder
                                    ),
                                    modifier = Modifier.weight(0.85f)
                                )
                                OutlinedTextField(
                                    value = if (tier.pricePerUnit <= 0.0) "" else {
                                        if (tier.pricePerUnit == tier.pricePerUnit.toInt().toDouble()) tier.pricePerUnit.toInt().toString()
                                        else "%.2f".format(tier.pricePerUnit)
                                    },
                                    onValueChange = { raw ->
                                        val cleaned = raw.filter { it.isDigit() || it == '.' }
                                        val parsed = cleaned.toDoubleOrNull() ?: 0.0
                                        onUpdateTier(idx, tier.copy(pricePerUnit = parsed))
                                    },
                                    label = { Text("Price ($currencySymbol)", fontSize = 11.sp) },
                                    placeholder = { Text("0.00", fontSize = 12.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = Color.White,
                                        unfocusedContainerColor = Color.White,
                                        focusedBorderColor = ModernCharcoal,
                                        unfocusedBorderColor = ModernBorder
                                    ),
                                    modifier = Modifier.weight(0.95f)
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onAddInlineTier,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .testTag("add_wholesale_tier_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ModernFieldBorder)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Tier", tint = ModernTitle, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Tier", color = ModernTitle, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                if (customers.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = { showCustomerTierDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("add_customer_wholesale_rate_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ModernFieldBg,
                            contentColor = ModernTitle
                        )
                    ) {
                        Icon(Icons.Outlined.PersonOutline, contentDescription = "Customer Rate", modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Customer Rate", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
        }
    }

    if (showCustomerTierDialog) {
        CustomerWholesaleRateDialog(
            customers = customers,
            variants = variants,
            currencySymbol = currencySymbol,
            onDismiss = { showCustomerTierDialog = false },
            onSave = { newTier ->
                onAddCustomTier(newTier)
                showCustomerTierDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerWholesaleRateDialog(
    customers: List<CustomerEntity>,
    variants: List<ProductVariantEntity>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (WholesalePriceTierEntity) -> Unit
) {
    var selectedCustomer by remember { mutableStateOf(customers.firstOrNull()) }
    var customerExpanded by remember { mutableStateOf(false) }
    var selectedVariant by remember { mutableStateOf<ProductVariantEntity?>(null) }
    var variantExpanded by remember { mutableStateOf(false) }
    var minQtyText by remember { mutableStateOf("1") }
    var priceText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Text(
                text = "Add Customer Wholesale Rate",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = ModernTitle
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExposedDropdownMenuBox(
                    expanded = customerExpanded,
                    onExpandedChange = { customerExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedCustomer?.name ?: "Select Customer",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Customer *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerExpanded) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor()
                    )
                    ExposedDropdownMenu(
                        expanded = customerExpanded,
                        onDismissRequest = { customerExpanded = false }
                    ) {
                        customers.forEach { cust ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(cust.name, fontWeight = FontWeight.SemiBold)
                                        if (cust.phone.isNotBlank()) {
                                            Text(cust.phone, fontSize = 11.sp, color = ModernMuted)
                                        }
                                    }
                                },
                                onClick = {
                                    selectedCustomer = cust
                                    customerExpanded = false
                                }
                            )
                        }
                    }
                }

                if (variants.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = variantExpanded,
                        onExpandedChange = { variantExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedVariant?.variantName ?: "All Variants / Base Product",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Applies To") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = variantExpanded) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                        )
                        ExposedDropdownMenu(
                            expanded = variantExpanded,
                            onDismissRequest = { variantExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("All Variants / Base Product") },
                                onClick = {
                                    selectedVariant = null
                                    variantExpanded = false
                                }
                            )
                            variants.forEach { variant ->
                                DropdownMenuItem(
                                    text = { Text(variant.variantName) },
                                    onClick = {
                                        selectedVariant = variant
                                        variantExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minQtyText,
                        onValueChange = { minQtyText = it.filter { ch -> ch.isDigit() }; errorText = null },
                        label = { Text("Min Qty *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter { ch -> ch.isDigit() || ch == '.' }; errorText = null },
                        label = { Text("Price ($currencySymbol) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                errorText?.let { err ->
                    Text(text = err, color = ModernDanger, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cust = selectedCustomer
                    val minQ = minQtyText.toIntOrNull() ?: 0
                    val price = priceText.toDoubleOrNull() ?: 0.0
                    when {
                        cust == null -> errorText = "Select a customer"
                        minQ <= 0 -> errorText = "Min quantity must be at least 1"
                        price <= 0.0 -> errorText = "Enter a valid unit price"
                        else -> onSave(
                            WholesalePriceTierEntity(
                                productId = 0L,
                                variantId = selectedVariant?.id ?: 0L,
                                tierName = "${cust.name} Rate",
                                customerId = cust.id,
                                customerNameSnapshot = cust.name,
                                minQuantity = minQ,
                                pricePerUnit = price,
                                isActive = true
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ModernCharcoal),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Add Rate", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = ModernMuted)
            }
        }
    )
}
