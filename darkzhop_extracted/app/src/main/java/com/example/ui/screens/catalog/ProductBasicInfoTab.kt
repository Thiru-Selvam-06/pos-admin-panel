package com.example.ui.screens.catalog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.CategoryEntity
import com.example.data.model.ProductVariantEntity
import com.example.data.model.StoreSettingsEntity
import com.example.ui.theme.LocalPosStrings

/**
 * Section 1: Basic Info — Centered compact Add Photo tile, Product Details
 * (Name, Brand & Product Code, Category/Subcategory, Selling Quantity & Unit,
 * SKU & Barcode + working scanner, Favorite, Active in Billing), and Multiple Variants.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductBasicInfoTab(
    settings: StoreSettingsEntity,
    imageUrlPath: String,
    onOpenPhotoPicker: () -> Unit,
    onRemovePhoto: () -> Unit,
    name: String,
    onNameChange: (String) -> Unit,
    nameError: String?,
    brand: String,
    onBrandChange: (String) -> Unit,
    parentCategories: List<CategoryEntity>,
    selectedParentCategoryId: String,
    selectedParentCategoryName: String,
    onSelectParentCategory: (CategoryEntity) -> Unit,
    onOpenCreateCategory: () -> Unit,
    availableSubcategories: List<CategoryEntity>,
    selectedSubcategoryName: String,
    onSelectSubcategory: (CategoryEntity?) -> Unit,
    onOpenCreateSubcategory: () -> Unit,
    unitValueText: String,
    onUnitValueChange: (String) -> Unit,
    unit: String,
    onUnitChange: (String) -> Unit,
    barcode: String,
    onBarcodeChange: (String) -> Unit,
    onOpenBarcodeScanner: () -> Unit,
    sku: String,
    onSkuChange: (String) -> Unit,
    productCode: String,
    onProductCodeChange: (String) -> Unit,
    isFavorite: Boolean,
    onFavoriteChange: (Boolean) -> Unit,
    isActive: Boolean,
    onIsActiveChange: (Boolean) -> Unit,
    hasVariants: Boolean,
    onHasVariantsChange: (Boolean) -> Unit,
    draftVariants: List<ProductVariantEntity>,
    defaultPrice: Double,
    defaultCost: Double,
    defaultUnit: String,
    currencySymbol: String,
    onAddOrUpdateVariant: (ProductVariantEntity, Int?) -> Unit,
    onDeleteVariant: (Int) -> Unit
) {
    val strings = LocalPosStrings.current
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var subcategoryMenuExpanded by remember { mutableStateOf(false) }
    var unitMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Compact centered Add Photo tile (no repeated headings or redundant Choose Photo button)
        if (settings.enableProductPhoto) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .border(1.2.dp, ModernFieldBorder, RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenPhotoPicker)
                        .testTag("product_photo_picker"),
                    contentAlignment = Alignment.Center
                ) {
                    if (imageUrlPath.isNotBlank()) {
                        AsyncImage(
                            model = if (imageUrlPath.startsWith("/")) java.io.File(imageUrlPath) else imageUrlPath,
                            contentDescription = "Product Photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = "Add Photo",
                                tint = ModernCharcoal,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Add Photo",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ModernTitle
                            )
                            Text(
                                text = "Optional",
                                fontSize = 10.5.sp,
                                color = ModernMuted
                            )
                        }
                    }
                }
                if (imageUrlPath.isNotBlank()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onOpenPhotoPicker,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("Change Photo", fontSize = 12.sp, color = ModernTitle, fontWeight = FontWeight.SemiBold)
                        }
                        TextButton(
                            onClick = onRemovePhoto,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("Remove", fontSize = 12.sp, color = ModernDanger, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }

        // Card 1: Product Details (no redundant subtitle)
        ModernSectionCard(
            title = "Product Details",
            icon = Icons.Outlined.Inventory2
        ) {
            ModernLabeledField(
                label = "Product Name",
                value = name,
                onValueChange = onNameChange,
                placeholder = "e.g., Masala Chai, Basmati Rice",
                required = true,
                isError = nameError != null,
                errorText = nameError,
                testTag = "product_name_input"
            )

            // Brand & Product Code side by side (no "Short Code")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (settings.enableBrand) {
                    ModernLabeledField(
                        label = "Brand",
                        value = brand,
                        onValueChange = onBrandChange,
                        placeholder = "Optional",
                        modifier = Modifier.weight(1f),
                        testTag = "product_brand_input"
                    )
                }
                ModernLabeledField(
                    label = "Product Code",
                    value = productCode,
                    onValueChange = onProductCodeChange,
                    placeholder = "e.g., MC01",
                    modifier = Modifier.weight(1f),
                    testTag = "product_code_input"
                )
            }

            // Category Dropdown + Inline Add
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row {
                    Text("Category", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ModernTitle)
                    Text(" *", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ModernDanger)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExposedDropdownMenuBox(
                        expanded = categoryMenuExpanded,
                        onExpandedChange = { categoryMenuExpanded = it },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = selectedParentCategoryName,
                            onValueChange = {},
                            readOnly = true,
                            singleLine = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryMenuExpanded) },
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
                                .testTag("product_category_selector")
                        )
                        ExposedDropdownMenu(
                            expanded = categoryMenuExpanded,
                            onDismissRequest = { categoryMenuExpanded = false }
                        ) {
                            parentCategories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.name) },
                                    onClick = {
                                        onSelectParentCategory(cat)
                                        categoryMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = onOpenCreateCategory,
                        shape = RoundedCornerShape(10.dp),
                        color = ModernFieldBg,
                        border = BorderStroke(1.dp, ModernBorder),
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("inline_add_category_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Add, contentDescription = "Add New Category", tint = ModernTitle)
                        }
                    }
                }
            }

            // Subcategory (when enabled in Product Settings)
            if (settings.enableSubcategories) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${strings.subcategory} (under $selectedParentCategoryName)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ModernTitle
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = subcategoryMenuExpanded,
                            onExpandedChange = { subcategoryMenuExpanded = it },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = selectedSubcategoryName.ifBlank { "None (Optional)" },
                                onValueChange = {},
                                readOnly = true,
                                singleLine = true,
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = subcategoryMenuExpanded) },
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
                                    .testTag("product_subcategory_selector")
                            )
                            ExposedDropdownMenu(
                                expanded = subcategoryMenuExpanded,
                                onDismissRequest = { subcategoryMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("None") },
                                    onClick = {
                                        onSelectSubcategory(null)
                                        subcategoryMenuExpanded = false
                                    }
                                )
                                availableSubcategories.forEach { sub ->
                                    DropdownMenuItem(
                                        text = { Text(sub.name) },
                                        onClick = {
                                            onSelectSubcategory(sub)
                                            subcategoryMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        Surface(
                            onClick = onOpenCreateSubcategory,
                            enabled = selectedParentCategoryId.isNotBlank(),
                            shape = RoundedCornerShape(10.dp),
                            color = ModernFieldBg,
                            border = BorderStroke(1.dp, ModernBorder),
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("inline_add_subcategory_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Add, contentDescription = "Add New Subcategory", tint = ModernTitle)
                            }
                        }
                    }
                }
            }

            // Selling Quantity & Unit side by side
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ModernLabeledField(
                    label = "Selling Quantity",
                    value = unitValueText,
                    onValueChange = { raw ->
                        onUnitValueChange(raw.filter { ch -> ch.isDigit() || ch == '.' })
                    },
                    placeholder = "1",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                    testTag = "product_selling_quantity_input"
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Unit",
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
                                .testTag("basic_unit_selector")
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
            }

            // SKU & Barcode + Scanner (when barcode/identification enabled)
            if (settings.enableBarcodeIdentification) {
                ModernLabeledField(
                    label = "SKU",
                    value = sku,
                    onValueChange = onSkuChange,
                    placeholder = "Auto if empty",
                    testTag = "product_sku_input"
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Barcode",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ModernTitle
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = barcode,
                            onValueChange = onBarcodeChange,
                            placeholder = { Text("Scan or enter barcode", fontSize = 13.sp, color = Color(0xFF9CA3AF)) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, color = ModernTitle),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = ModernFieldBg,
                                focusedBorderColor = ModernCharcoal,
                                unfocusedBorderColor = ModernBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("product_barcode_input")
                        )
                        Surface(
                            onClick = onOpenBarcodeScanner,
                            shape = RoundedCornerShape(10.dp),
                            color = ModernCharcoal,
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("scan_product_barcode_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Barcode", tint = Color.White)
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = ModernBorder, thickness = 0.8.dp)

            // Favorite & Active in Billing toggles
            if (settings.enableFavoritesQuickAccess) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Favorite",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ModernTitle
                        )
                        Text(
                            text = "Pin in Billing quick favorites",
                            fontSize = 11.5.sp,
                            color = ModernMuted
                        )
                    }
                    ModernGreenSwitch(
                        checked = isFavorite,
                        onCheckedChange = onFavoriteChange,
                        modifier = Modifier.testTag("switch_favorite_product")
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Active in Billing",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ModernTitle
                    )
                    Text(
                        text = if (isActive) "Visible and sellable at checkout" else "Hidden from billing screen",
                        fontSize = 11.5.sp,
                        color = ModernMuted
                    )
                }
                ModernGreenSwitch(
                    checked = isActive,
                    onCheckedChange = onIsActiveChange,
                    modifier = Modifier.testTag("switch_active_in_billing")
                )
            }
        }

        // Card 2: Multiple Variants (only when enabled in Product Settings)
        if (settings.enableMultipleVariants) {
            ProductVariantsSectionCard(
                hasVariants = hasVariants,
                onToggleHasVariants = onHasVariantsChange,
                variants = draftVariants,
                defaultPrice = defaultPrice,
                defaultCost = defaultCost,
                defaultUnit = defaultUnit,
                currencySymbol = currencySymbol,
                settings = settings,
                onAddOrUpdateVariant = onAddOrUpdateVariant,
                onDeleteVariant = onDeleteVariant
            )
        }
    }
}
