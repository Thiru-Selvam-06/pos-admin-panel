package com.example.ui.screens.catalog

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CategoryEntity
import com.example.data.model.ProductEntity
import com.example.data.util.CurrencyFormatter
import com.example.ui.components.CategoryOptionsBottomSheet
import com.example.ui.components.GridColumnToggleButton
import com.example.ui.components.RenameCategoryDialog
import com.example.ui.components.ReorderCategoriesModalSheet
import com.example.ui.viewmodel.PosViewModel

/**
 * Catalogue – Product List Screen strictly matching the visual design and layout of the reference image.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProductListScreen(
    viewModel: PosViewModel,
    onNavigateToAddProduct: () -> Unit,
    onNavigateToProductDetails: (ProductEntity) -> Unit,
    onNavigateToEditProduct: (ProductEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val products by viewModel.products.collectAsStateWithLifecycle()
    val categoryEntities by viewModel.categoryEntities.collectAsStateWithLifecycle()
    val allVariants by viewModel.productVariants.collectAsStateWithLifecycle()
    val rawMaterials by viewModel.rawMaterials.collectAsStateWithLifecycle()
    val searchQuery by viewModel.productSearchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.productCategoryFilter.collectAsStateWithLifecycle()
    val selectedStockFilter by viewModel.productStockFilter.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    val currency = settings.currencySymbol
    val haptic = LocalHapticFeedback.current

    // Category options state
    var categoryForOptions by remember { mutableStateOf<CategoryEntity?>(null) }
    var categoryToRename by remember { mutableStateOf<CategoryEntity?>(null) }
    var showReorderSheet by remember { mutableStateOf(false) }
    var productForStockUpdate by remember { mutableStateOf<ProductEntity?>(null) }

    // Grid layout columns preference (Default: 2 Columns, toggleable to 3 Columns)
    val context = LocalContext.current
    val sharedPrefs = remember(context) {
        context.getSharedPreferences("pos_catalogue_prefs", Context.MODE_PRIVATE)
    }
    var gridColumns by remember {
        mutableIntStateOf(sharedPrefs.getInt("catalogue_grid_columns", 2))
    }

    // Filter products based on search and category
    val filteredProducts = remember(products, searchQuery, selectedCategory, selectedStockFilter) {
        products.filter { product ->
            val matchesSearch = searchQuery.isBlank() ||
                product.name.contains(searchQuery, ignoreCase = true) ||
                product.sku.contains(searchQuery, ignoreCase = true) ||
                product.barcode.contains(searchQuery, ignoreCase = true) ||
                product.category.contains(searchQuery, ignoreCase = true)

            val matchesCategory = selectedCategory == "All" || product.category.equals(selectedCategory, ignoreCase = true)

            val matchesStock = when (selectedStockFilter) {
                "In Stock" -> product.stockQuantity > product.minimumStock
                "Low Stock" -> product.isLowStock
                "Out of Stock" -> product.isOutOfStock
                "Active" -> product.isActive
                "Inactive" -> !product.isActive
                else -> true
            }

            matchesSearch && matchesCategory && matchesStock
        }
    }

    // Canonical category options preserving user sort order with fixed system "All" filter
    val allCategoryOptions = remember(categoryEntities, products) {
        val systemAll = CategoryEntity(id = "system_all", name = "All", sortOrder = -1, isSystem = true)
        val businessCats = if (categoryEntities.isEmpty()) {
            val dbCats = products.map { it.category }.filter { it.isNotBlank() }.distinct()
            val list = if (dbCats.isEmpty()) {
                listOf("Veg Starters", "Starters", "Main Course", "Beverages", "Desserts")
            } else {
                dbCats
            }
            list.mapIndexed { idx, name ->
                CategoryEntity(id = "cat_${name.lowercase().replace(" ", "_")}", name = name, sortOrder = idx)
            }
        } else {
            categoryEntities.filterNot {
                it.isSubcategory ||
                    it.name.equals("All", ignoreCase = true) ||
                    it.name.equals("Favorites", ignoreCase = true)
            }
        }
        listOf(systemAll) + businessCats
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFFAFAFC))
            .testTag("product_list_screen")
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. Top Header: Title "Catalogue" (clean, no QR button)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                Text(
                    text = "Catalogue",
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp),
                    fontWeight = FontWeight.Bold,
                    color = DarkText
                )
            }

            // 2. Search Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.setProductSearchQuery(it) },
                    placeholder = {
                        Text(
                            "Search by name, SKU, or category...",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                            color = GrayText
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = GrayText,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(
                                onClick = { viewModel.setProductSearchQuery("") },
                                modifier = Modifier.testTag("clear_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear search",
                                    tint = GrayText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = BrandIndigo,
                        unfocusedBorderColor = CardBorderColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("product_catalog_search_bar")
                )
            }

            // 3. Category Filter Chips (Single horizontal scrollable row with Fixed Right 4-Square Grid Button)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(allCategoryOptions, key = { it.id }) { cat ->
                        val isSelected = selectedCategory.equals(cat.name, ignoreCase = true)
                        val isSystem = cat.isSystem || cat.name.equals("All", ignoreCase = true)

                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = if (isSelected) BrandIndigo else Color(0xFFF1F5F9),
                            border = if (isSelected) null else BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .combinedClickable(
                                    onClick = { viewModel.setProductCategoryFilter(cat.name) },
                                    onLongClick = {
                                        if (!isSystem) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            categoryForOptions = cat
                                        }
                                    }
                                )
                                .testTag("filter_category_${cat.name.lowercase().replace(" ", "_")}")
                        ) {
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else DarkText,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.5.dp)
                            )
                        }
                    }
                }

                // Minimalist 4-square grid toggle button fixed at the far right
                GridColumnToggleButton(
                    gridColumns = gridColumns,
                    onToggle = {
                        gridColumns = if (gridColumns == 2) 3 else 2
                        sharedPrefs.edit().putInt("catalogue_grid_columns", gridColumns).apply()
                    },
                    modifier = Modifier.padding(end = 16.dp),
                    testTag = "catalogue_grid_column_toggle"
                )
            }

            // 4. Simplified Compact Stock Summary
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                InventorySummaryHeader(
                    products = products,
                    currencySymbol = currency
                )
            }

            // 5. Product Grid (2 or 3 Columns)
            if (filteredProducts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Inventory2,
                            contentDescription = null,
                            tint = GrayText,
                            modifier = Modifier.size(52.dp)
                        )
                        Text(
                            text = "No Products Found",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = DarkText
                        )
                        Text(
                            text = if (searchQuery.isNotBlank()) "No products match '$searchQuery'" else "Add your first product using the button below",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GrayText
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(gridColumns),
                    contentPadding = PaddingValues(
                        start = if (gridColumns == 3) 12.dp else 16.dp,
                        end = if (gridColumns == 3) 12.dp else 16.dp,
                        top = 6.dp,
                        bottom = 84.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(if (gridColumns == 3) 8.dp else 12.dp),
                    verticalArrangement = Arrangement.spacedBy(if (gridColumns == 3) 8.dp else 12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredProducts, key = { it.id }) { product ->
                        val effectiveStock = remember(product, allVariants, rawMaterials) {
                            viewModel.getEffectiveStock(product, rawMaterials)
                        }
                        val canUpdateStock = settings.trackProductStock &&
                            product.trackInventory &&
                            !product.isCalculatedStock
                        val variantCount = remember(product.id, allVariants) {
                            if (product.hasVariants) allVariants.count { it.productId == product.id && it.isActive } else 0
                        }
                        ProductGridItemCard(
                            product = product,
                            currency = currency,
                            columns = gridColumns,
                            effectiveStock = effectiveStock,
                            variantCount = variantCount,
                            showStockAction = canUpdateStock,
                            onCardClick = { onNavigateToProductDetails(product) },
                            onEditClick = { onNavigateToEditProduct(product) },
                            onStockClick = { productForStockUpdate = product }
                        )
                    }
                }
            }
        }

        // Floating Sticky "Add Product" Button (Centered at bottom with elevation)
        Button(
            onClick = onNavigateToAddProduct,
            shape = RoundedCornerShape(100.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = BrandIndigo,
                contentColor = Color.White
            ),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp, pressedElevation = 2.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
                .testTag("add_product_fab")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add Product",
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Add Product",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp)
                )
            }
        }

        // Category Management Context Options & Dialogs
        categoryForOptions?.let { cat ->
            CategoryOptionsBottomSheet(
                category = cat,
                onDismiss = { categoryForOptions = null },
                onRenameClick = { target ->
                    categoryToRename = target
                },
                onReorderClick = {
                    showReorderSheet = true
                }
            )
        }

        categoryToRename?.let { cat ->
            RenameCategoryDialog(
                category = cat,
                existingCategories = categoryEntities,
                onDismiss = { categoryToRename = null },
                onConfirmRename = { newName ->
                    viewModel.renameCategory(cat.id, cat.name, newName)
                }
            )
        }

        if (showReorderSheet) {
            ReorderCategoriesModalSheet(
                categories = categoryEntities.filterNot { it.isSubcategory },
                onDismiss = { showReorderSheet = false },
                onSaveOrder = { orderedIds ->
                    viewModel.saveCategoryOrder(orderedIds)
                }
            )
        }

        // Canonical Catalogue Stock Update Modal (Purchase Receipt vs Stock Adjustment)
        productForStockUpdate?.let { targetProd ->
            val targetVariants = remember(targetProd.id, allVariants) {
                allVariants.filter { it.productId == targetProd.id && it.isActive }
            }
            CatalogueStockUpdateDialog(
                product = targetProd,
                variants = targetVariants,
                settings = settings,
                onDismiss = { productForStockUpdate = null },
                onSubmit = { variantId, qtyChange, isPurchase, purchaseCost, adjType, reason, supplier, batch, expiry ->
                    viewModel.recordCatalogueStockUpdate(
                        productId = targetProd.id,
                        variantId = variantId,
                        quantityChange = qtyChange,
                        isPurchaseReceipt = isPurchase,
                        purchaseUnitCost = purchaseCost,
                        adjustmentType = adjType,
                        reason = reason,
                        supplierName = supplier,
                        batchNo = batch,
                        expiryDate = expiry
                    ) { res ->
                        if (res.isSuccess) {
                            productForStockUpdate = null
                        }
                    }
                }
            )
        }
    }
}

/**
 * Product Information Card for Catalogue (supports 2-column & 3-column layouts cleanly):
 * - Product visual presentation (top)
 * - Complete card tappable to open Product Details
 * - Clean information hierarchy: Product Name, Selling Price, Unit, Stock Quantity, and Expiry Date (if enabled)
 */
@Composable
fun ProductGridItemCard(
    product: ProductEntity,
    currency: String,
    onCardClick: () -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 2,
    effectiveStock: Int = product.stockQuantity,
    variantCount: Int = 0,
    showStockAction: Boolean = false,
    onEditClick: (() -> Unit)? = null,
    onStockClick: (() -> Unit)? = null
) {
    val isThreeColumn = columns >= 3
    val cardRadius = if (isThreeColumn) 10.dp else 14.dp
    val mediaHeight = if (isThreeColumn) 88.dp else 122.dp

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(cardRadius))
            .clickable { onCardClick() }
            .testTag("product_item_card_${product.id}"),
        shape = RoundedCornerShape(cardRadius),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CardBorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            // Upper Card: Visual Media (No billing or favorite controls)
            ProductCardMedia(
                product = product,
                imageHeight = mediaHeight,
                topCornerRadius = cardRadius
            )

            // Lower Card: Product Information Hierarchy (Left: Name & Price, Right: Unit & Stock below Unit)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (isThreeColumn) 6.dp else 10.dp,
                        vertical = if (isThreeColumn) 6.dp else 8.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(if (isThreeColumn) 2.dp else 3.dp)
            ) {
                val formattedUnit = if (product.unit.isNotBlank()) {
                    val rawUnit = product.unit.trim()
                    if (rawUnit.matches(Regex("^\\d+.*"))) rawUnit else "1 $rawUnit"
                } else {
                    "1 pcs"
                }

                // ROW 1: Product Name (Left) + Unit / selling unit (Right)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = if (isThreeColumn) 11.5.sp else 13.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = DarkText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    Text(
                        text = formattedUnit,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = if (isThreeColumn) 9.5.sp else 10.5.sp
                        ),
                        fontWeight = FontWeight.Medium,
                        color = GrayText,
                        maxLines = 1
                    )
                }

                // ROW 2: Price (Left) + Stock badge directly BELOW Unit on the Right
                val formattedPrice = CurrencyFormatter.formatInr(product.sellingPrice, currency)

                val (stockColor, stockBg) = when {
                    !product.trackInventory -> Pair(BrandIndigo, Color(0xFFEEF2FF))
                    effectiveStock <= 0 -> Pair(RedDangerText, Color(0xFFFEE2E2))
                    effectiveStock <= product.minimumStock -> Pair(AmberWarningText, Color(0xFFFEF3C7))
                    else -> Pair(MintGreenText, Color(0xFFDCFCE7))
                }

                val unitLabel = if (product.unit.isNotBlank()) {
                    val raw = product.unit.trim()
                    if (raw.matches(Regex("^1\\s+.*"))) raw.substring(1).trim() else raw
                } else "pcs"

                val stockBadgeText = when {
                    !product.trackInventory -> "Service"
                    variantCount > 0 -> if (isThreeColumn) "$effectiveStock ($variantCount v)" else "$effectiveStock • $variantCount vars"
                    isThreeColumn -> "$effectiveStock $unitLabel"
                    else -> "Stock: $effectiveStock $unitLabel"
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formattedPrice,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = if (isThreeColumn) 11.5.sp else 13.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = DarkText,
                        maxLines = 1
                    )

                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = stockBg
                    ) {
                        Text(
                            text = stockBadgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = if (isThreeColumn) 9.sp else 10.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = stockColor,
                            modifier = Modifier.padding(
                                horizontal = if (isThreeColumn) 4.dp else 5.dp,
                                vertical = if (isThreeColumn) 1.5.dp else 2.dp
                            )
                        )
                    }
                }

                // ROW 3: Expiry Date (ONLY if enabled and valid date exists)
                val cleanExp = product.expiryDate.trim()
                val hasValidExpiry = cleanExp.isNotBlank() && cleanExp != "-" &&
                    !cleanExp.equals("no expiry", ignoreCase = true) &&
                    !cleanExp.equals("n/a", ignoreCase = true) &&
                    !cleanExp.equals("none", ignoreCase = true) &&
                    !cleanExp.equals("null", ignoreCase = true)

                if (hasValidExpiry) {
                    val formattedExpiry = cleanExp
                        .removePrefix("Exp:")
                        .removePrefix("EXP:")
                        .removePrefix("exp:")
                        .removePrefix("Exp")
                        .removePrefix("EXP")
                        .removePrefix("exp")
                        .trim()

                    Text(
                        text = formattedExpiry,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = if (isThreeColumn) 9.5.sp else 10.5.sp
                        ),
                        color = GrayText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // ROW 4: Compact Catalogue Actions (Edit + green Stock button)
                if (onEditClick != null || (showStockAction && onStockClick != null)) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onEditClick != null) {
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = Color(0xFFF1F5F9),
                                border = BorderStroke(0.8.dp, Color(0xFFCBD5E1)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable { onEditClick() }
                                    .testTag("catalogue_edit_btn_${product.id}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Edit",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = if (isThreeColumn) 10.sp else 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = DarkText
                                    )
                                }
                            }
                        }
                        if (showStockAction && onStockClick != null) {
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = Color(0xFF16A34A),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable { onStockClick() }
                                    .testTag("catalogue_stock_btn_${product.id}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Stock",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = if (isThreeColumn) 10.sp else 11.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White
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

