package com.example.ui.screens.catalog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ProductEntity
import com.example.data.model.ProductIngredient
import com.example.ui.viewmodel.PosViewModel

/**
 * 05. Product Details View with dynamic, conditional tabs:
 * - Details | Inventory (when Raw Material Tracking is OFF)
 * - Details | Inventory | Ingredients (when Raw Material Tracking is ON)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductDetailsScreen(
    product: ProductEntity,
    viewModel: PosViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToEdit: (ProductEntity) -> Unit,
    onNavigateToBill: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val effectivePermissions by viewModel.effectivePermissions.collectAsStateWithLifecycle()
    val canViewCostPrices = com.example.data.model.MarkOsPermission.VIEW_COST_PRICES.key in effectivePermissions
    val canManageStock = com.example.data.model.MarkOsPermission.MANAGE_STOCK.key in effectivePermissions
    val canCreateBill = com.example.data.model.MarkOsPermission.CREATE_BILL.key in effectivePermissions
    val allVariants by viewModel.productVariants.collectAsStateWithLifecycle()
    val productVariants = remember(product.id, allVariants) {
        allVariants.filter { it.productId == product.id && it.isActive }
    }
    var showStockUpdateDialog by remember { androidx.compose.runtime.mutableStateOf(false) }
    val canUpdateStock = canManageStock && settings.trackProductStock && product.trackInventory && !product.isCalculatedStock
    val currency = settings.currencySymbol
    val scrollState = rememberScrollState()

    val totalStockValue = product.sellingPrice * product.stockQuantity

    // Parse ingredients from rawMaterialsJson if raw materials are enabled
    val ingredients = remember(product.rawMaterialsJson, product.useRawMaterials) {
        if (product.useRawMaterials) {
            parseProductIngredients(product.rawMaterialsJson)
        } else {
            emptyList()
        }
    }

    // Dynamic tabs list based on raw materials tracking flag
    val availableTabs = remember(product.useRawMaterials) {
        if (product.useRawMaterials) {
            listOf("Details", "Inventory", "Ingredients")
        } else {
            listOf("Details", "Inventory")
        }
    }

    var selectedTabIndex by remember(product.id, availableTabs.size) { mutableIntStateOf(0) }
    val currentTabIndex = selectedTabIndex.coerceIn(0, availableTabs.size - 1)

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "Product Details",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = DarkText
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("product_details_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = DarkText
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color.White
                )
            )
        },
        bottomBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color.White,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, CardBorderColor)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { onNavigateToEdit(product) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CardBorderColor),
                        modifier = Modifier
                            .weight(0.32f)
                            .height(52.dp)
                            .testTag("edit_product_detail_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = DarkText,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Edit",
                                fontWeight = FontWeight.Bold,
                                color = DarkText,
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }

                    if (canUpdateStock) {
                        Button(
                            onClick = { showStockUpdateDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF16A34A),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(0.33f)
                                .height(52.dp)
                                .testTag("update_stock_detail_button")
                        ) {
                            Text(
                                text = "Stock",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (!canCreateBill) {
                                viewModel.showCustomSnackbar("Access restricted: Create Bill permission is disabled")
                                return@Button
                            }
                            if (product.hasVariants && productVariants.isNotEmpty()) {
                                viewModel.addToCart(product, productVariants.first())
                            } else {
                                viewModel.addToCart(product)
                            }
                            onNavigateToBill()
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandIndigo,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(0.45f)
                            .height(52.dp)
                            .testTag("add_to_bill_detail_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddShoppingCart,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Add to Bill",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }
                }
            }
            if (showStockUpdateDialog) {
                CatalogueStockUpdateDialog(
                    product = product,
                    variants = productVariants,
                    settings = settings,
                    onDismiss = { showStockUpdateDialog = false },
                    onSubmit = { variantId, qtyChange, isPurchase, purchaseCost, adjType, reason, supplier, batch, expiry ->
                        viewModel.recordCatalogueStockUpdate(
                            productId = product.id,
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
                            if (res.isSuccess) showStockUpdateDialog = false
                        }
                    }
                )
            }
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("product_details_screen")
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFFFAFAFC))
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // =========================================================================
            // 1. Hero Product Card
            // =========================================================================
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_product_details_hero"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, CardBorderColor)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Top Row: Graphic Box & Active Badge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        ProductGraphicBox(
                            product = product,
                            size = 80.dp
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (product.useRawMaterials) {
                                Surface(
                                    shape = RoundedCornerShape(100.dp),
                                    color = Color(0xFFEEF2FF),
                                    border = BorderStroke(1.dp, Color(0xFFC7D2FE))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(text = "🧪", fontSize = 10.sp)
                                        Text(
                                            text = "Raw Materials",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = BrandIndigo
                                        )
                                    }
                                }
                            }
                            ActiveStatusPill(isActive = product.isActive)
                        }
                    }

                    // Product Name
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = DarkText
                    )

                    // SKU and Barcode
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "SKU: ${product.sku}",
                            style = MaterialTheme.typography.labelMedium,
                            color = GrayText,
                            fontFamily = FontFamily.Monospace
                        )
                        if (product.barcode.isNotBlank()) {
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.labelMedium,
                                color = GrayText
                            )
                            Text(
                                text = "Barcode: ${product.barcode}",
                                style = MaterialTheme.typography.labelMedium,
                                color = GrayText,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    // Selling Price with Tax notice
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "$currency%.2f".format(product.sellingPrice),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = DarkText
                        )
                        Text(
                            text = "(Incl. Tax)",
                            style = MaterialTheme.typography.labelMedium,
                            color = GrayText,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }

                    // Stock Alert Pill
                    StockStatusBadge(
                        stockQuantity = product.stockQuantity,
                        minimumStock = product.minimumStock,
                        unit = product.unit
                    )
                }
            }

            // =========================================================================
            // 2. Tab Navigation (Details | Inventory | Ingredients (conditional))
            // =========================================================================
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_details_tab_row"),
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(1.dp, CardBorderColor)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    availableTabs.forEachIndexed { index, tabTitle ->
                        val isSelected = currentTabIndex == index
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedTabIndex = index }
                                .testTag("tab_${tabTitle.lowercase()}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) BrandIndigo else Color.Transparent
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tabTitle,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.5.sp
                                    ),
                                    color = if (isSelected) Color.White else DarkText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                if (tabTitle == "Ingredients" && ingredients.isNotEmpty()) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isSelected) Color.White.copy(alpha = 0.25f) else Color(0xFFEEF2FF)
                                    ) {
                                        Text(
                                            text = "${ingredients.size}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.5.sp
                                            ),
                                            color = if (isSelected) Color.White else BrandIndigo,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // 3. Tab Content
            // =========================================================================
            when (availableTabs[currentTabIndex]) {
                "Details" -> {
                    DetailsTabContent(
                        product = product,
                        currency = currency,
                        canViewCostPrices = canViewCostPrices
                    )
                }
                "Inventory" -> {
                    InventoryTabContent(
                        product = product,
                        currency = currency,
                        totalStockValue = totalStockValue
                    )
                }
                "Ingredients" -> {
                    IngredientsTabContent(
                        product = product,
                        ingredients = ingredients,
                        onNavigateToEdit = { onNavigateToEdit(product) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

// =========================================================================
// DETAILS TAB CONTENT
// =========================================================================
@Composable
private fun DetailsTabContent(
    product: ProductEntity,
    currency: String,
    canViewCostPrices: Boolean = true,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Three Pricing/Tax Metric Tiles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Cost Price (hidden/masked when VIEW_COST_PRICES is disabled)
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, CardBorderColor)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = if (product.averageCostPrice > 0.0) "Avg Cost Price" else "Cost Price",
                        style = MaterialTheme.typography.labelSmall,
                        color = GrayText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (canViewCostPrices) "$currency%.2f".format(product.costPrice) else "Restricted",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (canViewCostPrices) DarkText else GrayText
                    )
                }
            }

            // Tax
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, CardBorderColor)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Tax",
                        style = MaterialTheme.typography.labelSmall,
                        color = GrayText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "%.0f%%".format(product.taxPercentage),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = DarkText
                    )
                }
            }

            // HSN Code
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, CardBorderColor)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "HSN Code",
                        style = MaterialTheme.typography.labelSmall,
                        color = GrayText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = product.hsnCode.ifBlank { "3926" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = DarkText
                    )
                }
            }
        }

        // Product Details Information Table
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, CardBorderColor)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Information",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = DarkText
                )

                HorizontalDivider(color = Color(0xFFF1F5F9))

                DetailRowItem(label = "Category", value = product.category)
                DetailRowItem(label = "Brand", value = product.brand.ifBlank { "House Special" })
                DetailRowItem(label = "Expiry Date", value = product.expiryDate.ifBlank { "N/A (No Expiry)" })
                DetailRowItem(label = "Batch No.", value = product.batchNo.ifBlank { "BATCH-250826" })
                DetailRowItem(
                    label = "Raw Materials",
                    value = if (product.useRawMaterials) "Tracked (Auto Deduct)" else "Not Tracked"
                )
                DetailRowItem(
                    label = "Description",
                    value = product.description.ifBlank { "Delicious item prepared fresh to order." }
                )
            }
        }

        // Barcode Line Display
        BarcodeDisplayView(barcode = product.barcode, sku = product.sku)
    }
}

// =========================================================================
// INVENTORY TAB CONTENT
// =========================================================================
@Composable
private fun InventoryTabContent(
    product: ProductEntity,
    currency: String,
    totalStockValue: Double,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Three Inventory Stat Tiles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Stock Status Tile
            val (stockBg, stockFg, stockLabel) = when {
                product.stockQuantity < 5 -> Triple(RedDangerBg, RedDangerText, if (product.stockQuantity <= 0) "Out of Stock" else "Critical Stock")
                product.stockQuantity in 5..19 -> Triple(OrangeWarningBg, OrangeWarningText, "Low Stock")
                else -> Triple(MintGreenBg, MintGreenText, "In Stock")
            }
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = stockBg)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = stockLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = stockFg
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${product.stockQuantity} ${product.unit}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = stockFg
                    )
                }
            }

            // Reserved
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F5F9))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Reserved",
                        style = MaterialTheme.typography.labelSmall,
                        color = GrayText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "0 ${product.unit}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = DarkText
                    )
                }
            }

            // Stock Value
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F5F9))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Stock Value",
                        style = MaterialTheme.typography.labelSmall,
                        color = GrayText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$currency%,.0f".format(totalStockValue),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = DarkText
                    )
                }
            }
        }

        // Inventory Management & Reorder Info
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, CardBorderColor)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Inventory Control",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = DarkText
                    )

                    StockStatusBadge(
                        stockQuantity = product.stockQuantity,
                        minimumStock = product.minimumStock,
                        unit = product.unit
                    )
                }

                HorizontalDivider(color = Color(0xFFF1F5F9))

                DetailRowItem(label = "Current Stock", value = "${product.stockQuantity} ${product.unit}")
                DetailRowItem(label = "Low Stock Alert Threshold", value = "${product.minimumStock} ${product.unit}")
                DetailRowItem(label = "Unit of Measurement", value = product.unit)
                DetailRowItem(label = "Stock Tracking", value = "Active")
                DetailRowItem(
                    label = "Stock Status",
                    value = when {
                        product.stockQuantity <= 0 -> "Out of Stock"
                        product.stockQuantity < 5 -> "Critical"
                        product.stockQuantity in 5..19 -> "Low"
                        else -> "Optimal"
                    }
                )
            }
        }
    }
}

// =========================================================================
// INGREDIENTS TAB CONTENT (Shown only when useRawMaterials == true)
// =========================================================================
@Composable
private fun IngredientsTabContent(
    product: ProductEntity,
    ingredients: List<ProductIngredient>,
    onNavigateToEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val unitLabel = product.unit.ifBlank { "unit" }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Ingredients Header Banner
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("card_ingredients_header"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
            border = BorderStroke(1.dp, CardBorderColor)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(BrandIndigoLight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Layers,
                                contentDescription = null,
                                tint = BrandIndigo,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Text(
                            text = "Raw Materials (per 1 $unitLabel)",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            ),
                            color = DarkText
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = Color(0xFFEEF2FF)
                    ) {
                        Text(
                            text = "${ingredients.size} linked",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = BrandIndigo,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = "The ingredients listed below are consumed and automatically deducted from raw material inventory when this item is sold.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp
                    ),
                    color = GrayText
                )
            }
        }

        // 2. Ingredients List Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("card_ingredients_list_details"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, CardBorderColor)
        ) {
            if (ingredients.isEmpty()) {
                // Empty state when flag is on but no ingredients have been added yet
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF1F5F9)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Inventory2,
                            contentDescription = null,
                            tint = GrayText,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = "No Raw Materials Linked",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DarkText
                    )
                    Text(
                        text = "No ingredients have been configured for this product yet. Tap Edit below to link raw materials.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GrayText,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
                Column {
                    ingredients.forEachIndexed { index, ingredient ->
                        val qtyFormatted = if (ingredient.quantity == ingredient.quantity.toLong().toDouble()) {
                            ingredient.quantity.toLong().toString()
                        } else {
                            "%.2f".format(ingredient.quantity).trimEnd('0').trimEnd('.')
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 13.dp)
                                .testTag("ingredient_detail_row_${ingredient.name}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Thumbnail icon
                            RawMaterialThumbnail(
                                iconType = ingredient.iconType,
                                name = ingredient.name,
                                size = 44.dp
                            )

                            Spacer(modifier = Modifier.width(14.dp))

                            // Name & Material ID
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = ingredient.name,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    ),
                                    color = DarkText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Text(
                                    text = ingredient.rawMaterialId.ifBlank { "Ingredient" },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.5.sp,
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    color = GrayText
                                )
                            }

                            // Quantity & Unit badge
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFEEF2FF),
                                border = BorderStroke(1.dp, Color(0xFFC7D2FE))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "$qtyFormatted ${ingredient.unit}",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        ),
                                        color = BrandIndigo
                                    )
                                }
                            }
                        }

                        if (index < ingredients.size - 1) {
                            HorizontalDivider(
                                color = Color(0xFFF1F5F9),
                                thickness = 1.dp,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }
        }

        // 3. Billing & Real-Time Stock Deduction Formula Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF0FDF4)),
            border = BorderStroke(1.dp, Color(0xFFBBF7D0))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF16A34A),
                    modifier = Modifier.size(22.dp)
                )

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Automatic Stock Deduction: Active",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        ),
                        color = Color(0xFF15803D)
                    )
                    Text(
                        text = "Formula: Quantity Consumed = Qty per $unitLabel × Qty Sold. Deducted in real time during checkout.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        ),
                        color = Color(0xFF166534)
                    )
                }
            }
        }

        // 4. Quick Action to Edit Ingredients
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color.White,
            border = BorderStroke(1.dp, CardBorderColor),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { onNavigateToEdit() }
                .testTag("card_edit_ingredients_quick_action")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(BrandIndigoLight),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = BrandIndigo,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Modify Ingredients or Quantities",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = DarkText
                    )
                    Text(
                        text = "Tap to open the product editor and update recipe formulas.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = GrayText
                    )
                }
            }
        }
    }
}

// =========================================================================
// HELPER COMPOSABLES & FUNCTIONS
// =========================================================================
@Composable
private fun DetailRowItem(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = GrayText
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = DarkText
        )
    }
}

/**
 * Helper to safely parse raw materials JSON formatted as id||name||qty||unit||iconType||colorHex
 */
private fun parseProductIngredients(rawMaterialsJson: String): List<ProductIngredient> {
    if (rawMaterialsJson.isBlank()) return emptyList()
    return try {
        rawMaterialsJson.split(";;").mapNotNull { entry ->
            val parts = entry.split("||")
            if (parts.size >= 4) {
                ProductIngredient(
                    rawMaterialId = parts[0],
                    name = parts[1],
                    quantity = parts[2].toDoubleOrNull() ?: 1.0,
                    unit = parts[3],
                    iconType = if (parts.size > 4) parts[4] else "default",
                    colorHex = if (parts.size > 5) parts[5] else "#64748B"
                )
            } else null
        }
    } catch (e: Exception) {
        emptyList()
    }
}
