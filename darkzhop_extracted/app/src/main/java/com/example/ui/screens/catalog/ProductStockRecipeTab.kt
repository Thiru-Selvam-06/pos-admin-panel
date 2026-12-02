package com.example.ui.screens.catalog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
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
import com.example.data.model.ProductIngredient
import com.example.data.model.RawMaterialEntity
import com.example.data.model.StoreSettingsEntity
import com.example.data.repository.ProductStockModeEngine
import com.example.data.util.UnitConversionEngine
import com.example.data.util.UnitDimension

/**
 * Section 3: Stock & Recipe — Stock Management (Track Stock, common Unit,
 * responsive 3-column Opening/Current Stock | Low Stock Alert | Maximum Stock row,
 * Sell When Out of Stock) and Raw Materials & Ingredients (Product + Materials vs
 * Calculate from Ingredients, inline qty/unit editing, separate Add/Create actions,
 * live material cost & available units).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductStockRecipeTab(
    isEditing: Boolean,
    settings: StoreSettingsEntity,
    currencySymbol: String,
    variantOwnsStock: Boolean,
    trackInventory: Boolean,
    onTrackInventoryChange: (Boolean) -> Unit,
    stockQuantityText: String,
    onStockQuantityChange: (String) -> Unit,
    unit: String,
    onUnitChange: (String) -> Unit,
    minStockText: String,
    onMinStockChange: (String) -> Unit,
    maxStockText: String,
    onMaxStockChange: (String) -> Unit,
    allowOutOfStockSale: Boolean,
    onAllowOutOfStockSaleChange: (Boolean) -> Unit,
    useRawMaterials: Boolean,
    onUseRawMaterialsChange: (Boolean) -> Unit,
    inventoryStrategy: String,
    onInventoryStrategyChange: (String) -> Unit,
    productIngredients: List<ProductIngredient>,
    rawMaterials: List<RawMaterialEntity>,
    onUpdateIngredient: (Int, ProductIngredient) -> Unit,
    onRemoveIngredient: (Int) -> Unit,
    onAddIngredientClick: () -> Unit,
    onCreateRawMaterialClick: () -> Unit
) {
    var unitMenuExpanded by remember { mutableStateOf(false) }
    val fontScale = LocalDensity.current.fontScale

    val estimatedMaterialCost = remember(productIngredients, rawMaterials) {
        UnitConversionEngine.calculateEstimatedIngredientCost(productIngredients, rawMaterials)
    }
    val availableToMakeUnits = remember(productIngredients, rawMaterials) {
        ProductStockModeEngine.calculateRecipePortions(productIngredients, rawMaterials)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Card 1: Stock Management (no redundant subtitle)
        ModernSectionCard(
            title = "Stock Management",
            icon = Icons.Outlined.Layers,
            trailing = {
                ModernGreenSwitch(
                    checked = trackInventory,
                    onCheckedChange = onTrackInventoryChange,
                    modifier = Modifier.testTag("switch_track_inventory")
                )
            }
        ) {
            if (!trackInventory) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = ModernFieldBg
                ) {
                    Text(
                        text = "Non-stock / service item. Stock will not be deducted during sales.",
                        fontSize = 12.sp,
                        color = ModernMuted,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            } else {
                // Common Unit Selector above stock fields
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Stock Unit",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ModernTitle
                    )
                    ExposedDropdownMenuBox(
                        expanded = unitMenuExpanded,
                        onExpandedChange = { unitMenuExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = unit.ifBlank { "pcs" },
                            onValueChange = {},
                            readOnly = true,
                            singleLine = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitMenuExpanded) },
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
                                .testTag("product_unit_selector")
                        )
                        ExposedDropdownMenu(
                            expanded = unitMenuExpanded,
                            onDismissRequest = { unitMenuExpanded = false }
                        ) {
                            listOf("pcs", "plate", "cup", "kg", "g", "L", "ml", "box", "pack", "bottle").forEach { u ->
                                DropdownMenuItem(
                                    text = { Text(u) },
                                    onClick = {
                                        onUnitChange(u)
                                        unitMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                val showDirectStockInputs = !variantOwnsStock &&
                    !(useRawMaterials && inventoryStrategy == ProductStockModeEngine.MODE_RECIPE_DRIVEN)

                if (variantOwnsStock) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = ModernFieldBg,
                        border = BorderStroke(1.dp, ModernBorder)
                    ) {
                        Text(
                            text = "Stock quantities are managed individually per variant in Basic Info.",
                            fontSize = 12.sp,
                            color = ModernMuted,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else if (showDirectStockInputs) {
                    val stockLabel = if (isEditing) "Current Stock" else "Opening Stock"
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val useSingleRow = !settings.enableMinMaxStock || (maxWidth >= 300.dp && fontScale < 1.3f)
                        if (useSingleRow) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ModernLabeledField(
                                    label = stockLabel,
                                    value = stockQuantityText,
                                    onValueChange = { onStockQuantityChange(it.filter { ch -> ch.isDigit() }) },
                                    placeholder = "0",
                                    keyboardType = KeyboardType.Number,
                                    modifier = Modifier.weight(1f),
                                    testTag = "product_stock_input"
                                )
                                if (settings.enableMinMaxStock) {
                                    ModernLabeledField(
                                        label = "Low Stock Alert",
                                        value = minStockText,
                                        onValueChange = { onMinStockChange(it.filter { ch -> ch.isDigit() }) },
                                        placeholder = "5",
                                        keyboardType = KeyboardType.Number,
                                        modifier = Modifier.weight(1f),
                                        testTag = "product_min_stock_input"
                                    )
                                    ModernLabeledField(
                                        label = "Maximum Stock",
                                        value = maxStockText,
                                        onValueChange = { onMaxStockChange(it.filter { ch -> ch.isDigit() }) },
                                        placeholder = "Optional",
                                        keyboardType = KeyboardType.Number,
                                        modifier = Modifier.weight(1f),
                                        testTag = "product_max_stock_input"
                                    )
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ModernLabeledField(
                                    label = stockLabel,
                                    value = stockQuantityText,
                                    onValueChange = { onStockQuantityChange(it.filter { ch -> ch.isDigit() }) },
                                    placeholder = "0",
                                    keyboardType = KeyboardType.Number,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "product_stock_input"
                                )
                                if (settings.enableMinMaxStock) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        ModernLabeledField(
                                            label = "Low Stock Alert",
                                            value = minStockText,
                                            onValueChange = { onMinStockChange(it.filter { ch -> ch.isDigit() }) },
                                            placeholder = "5",
                                            keyboardType = KeyboardType.Number,
                                            modifier = Modifier.weight(1f),
                                            testTag = "product_min_stock_input"
                                        )
                                        ModernLabeledField(
                                            label = "Maximum Stock",
                                            value = maxStockText,
                                            onValueChange = { onMaxStockChange(it.filter { ch -> ch.isDigit() }) },
                                            placeholder = "Optional",
                                            keyboardType = KeyboardType.Number,
                                            modifier = Modifier.weight(1f),
                                            testTag = "product_max_stock_input"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = ModernBorder, thickness = 0.8.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sell When Out of Stock",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ModernTitle
                        )
                        Text(
                            text = "Allow billing even when stock reaches zero.",
                            fontSize = 11.5.sp,
                            color = ModernMuted
                        )
                    }
                    ModernGreenSwitch(
                        checked = allowOutOfStockSale,
                        onCheckedChange = onAllowOutOfStockSaleChange,
                        modifier = Modifier.testTag("switch_allow_out_of_stock")
                    )
                }
            }
        }

        // Card 2: Raw Materials & Ingredients
        if (settings.enableRawMaterial && trackInventory) {
            ModernSectionCard(
                title = "Raw Materials & Ingredients",
                icon = Icons.Outlined.Science,
                trailing = {
                    ModernGreenSwitch(
                        checked = useRawMaterials,
                        onCheckedChange = onUseRawMaterialsChange,
                        modifier = Modifier.testTag("switch_use_raw_materials")
                    )
                }
            ) {
                if (useRawMaterials) {
                    RecipeModeRadioCard(
                        title = "Product + Materials",
                        subtitle = "Deduct both product and material stock.",
                        selected = inventoryStrategy != ProductStockModeEngine.MODE_RECIPE_DRIVEN,
                        testTag = "stock_mode_manual_and_raw",
                        onClick = { onInventoryStrategyChange(ProductStockModeEngine.MODE_FINISHED_AND_MATERIALS) }
                    )
                    RecipeModeRadioCard(
                        title = "Calculate from Ingredients",
                        subtitle = "Calculate how many items can be made.",
                        selected = inventoryStrategy == ProductStockModeEngine.MODE_RECIPE_DRIVEN,
                        testTag = "stock_mode_calculated_from_raw",
                        onClick = { onInventoryStrategyChange(ProductStockModeEngine.MODE_RECIPE_DRIVEN) }
                    )

                    HorizontalDivider(color = ModernBorder, thickness = 0.8.dp)

                    Text(
                        text = "Ingredients per 1 unit",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = ModernTitle
                    )

                    if (productIngredients.isEmpty()) {
                        Text(
                            text = "No ingredients linked yet. Add an existing raw material or create a new one.",
                            fontSize = 12.sp,
                            color = ModernMuted
                        )
                    } else {
                        productIngredients.forEachIndexed { idx, ing ->
                            val matchedRaw = rawMaterials.find {
                                it.id == ing.rawMaterialId || it.name.equals(ing.name, ignoreCase = true)
                            }
                            RecipeIngredientRow(
                                ingredient = ing,
                                compatibleUnits = getCompatibleUnitsFor(matchedRaw?.unit ?: ing.unit),
                                onUpdate = { updated -> onUpdateIngredient(idx, updated) },
                                onRemove = { onRemoveIngredient(idx) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onAddIngredientClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("add_raw_material_button"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ModernFieldBorder)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = ModernTitle, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Add Ingredient",
                                color = ModernTitle,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(
                            onClick = onCreateRawMaterialClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("create_raw_material_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = ModernFieldBg,
                                contentColor = ModernTitle
                            )
                        ) {
                            Icon(Icons.Outlined.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Create Raw Material",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recipe_live_summary_strip"),
                        shape = RoundedCornerShape(12.dp),
                        color = ModernFieldBg,
                        border = BorderStroke(1.dp, ModernBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Payments,
                                    contentDescription = "Estimated material cost",
                                    tint = ModernMuted,
                                    modifier = Modifier.size(19.dp)
                                )
                                Column {
                                    Text("Estimated material cost", fontSize = 11.sp, color = ModernMuted)
                                    Text(
                                        text = "$currencySymbol ${"%.2f".format(estimatedMaterialCost)}",
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ModernTitle
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(30.dp)
                                    .background(ModernBorder)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Inventory2,
                                    contentDescription = "Available to make",
                                    tint = ModernMuted,
                                    modifier = Modifier.size(19.dp)
                                )
                                Column {
                                    Text("Available to make", fontSize = 11.sp, color = ModernMuted)
                                    Text(
                                        text = "$availableToMakeUnits units",
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (availableToMakeUnits > 0) ModernTitle else ModernDanger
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
private fun RecipeModeRadioCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) ModernFieldBg else Color.White,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) ModernGreen else ModernBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (selected) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
                contentDescription = title,
                tint = if (selected) ModernGreen else ModernMuted,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = ModernTitle
                )
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = ModernMuted
                )
            }
        }
    }
}

@Composable
private fun RecipeIngredientRow(
    ingredient: ProductIngredient,
    compatibleUnits: List<String>,
    onUpdate: (ProductIngredient) -> Unit,
    onRemove: () -> Unit
) {
    var qtyText by remember(ingredient.rawMaterialId, ingredient.quantity) {
        mutableStateOf(
            if (ingredient.quantity == ingredient.quantity.toInt().toDouble()) ingredient.quantity.toInt().toString()
            else ingredient.quantity.toString()
        )
    }
    var unitExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = ModernSurfaceBg,
        border = BorderStroke(1.dp, ModernBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RawMaterialThumbnail(
                iconType = ingredient.iconType,
                name = ingredient.name,
                size = 32.dp
            )
            Text(
                text = ingredient.name,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = ModernTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = qtyText,
                onValueChange = { raw ->
                    val cleaned = raw.filter { it.isDigit() || it == '.' }
                    qtyText = cleaned
                    val parsed = cleaned.toDoubleOrNull()
                    if (parsed != null && parsed > 0.0) {
                        onUpdate(ingredient.copy(quantity = parsed))
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = ModernCharcoal,
                    unfocusedBorderColor = ModernBorder
                ),
                modifier = Modifier.width(66.dp)
            )
            Box {
                Surface(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { unitExpanded = true },
                    shape = RoundedCornerShape(8.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, ModernBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = ingredient.unit,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = ModernTitle
                        )
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = "Select unit",
                            tint = ModernMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                DropdownMenu(
                    expanded = unitExpanded,
                    onDismissRequest = { unitExpanded = false }
                ) {
                    compatibleUnits.forEach { u ->
                        DropdownMenuItem(
                            text = { Text(u) },
                            onClick = {
                                onUpdate(ingredient.copy(unit = u))
                                unitExpanded = false
                            }
                        )
                    }
                }
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove ${ingredient.name}",
                    tint = ModernMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun getCompatibleUnitsFor(baseUnit: String): List<String> {
    return when (UnitConversionEngine.getDimension(baseUnit)) {
        UnitDimension.WEIGHT -> listOf("g", "kg", "mg")
        UnitDimension.VOLUME -> listOf("ml", "L", "tsp", "tbsp")
        UnitDimension.COUNT -> listOf("pcs", "pc", "box", "pack", "cup", "bottle")
        UnitDimension.OTHER -> listOf(baseUnit.ifBlank { "pcs" })
    }
}
