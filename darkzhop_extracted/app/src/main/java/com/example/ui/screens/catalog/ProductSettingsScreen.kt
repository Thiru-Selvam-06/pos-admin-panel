package com.example.ui.screens.catalog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.StoreSettingsEntity
import com.example.data.repository.PosRepository
import com.example.ui.theme.LocalPosStrings

private val SettingsIndigo = Color(0xFF4F46E5)
private val SettingsSlate = Color(0xFF0F172A)
private val SettingsMuted = Color(0xFF64748B)
private val SettingsCardBorder = Color(0xFFE2E8F0)
private val SettingsSurfaceBg = Color(0xFFF8FAFC)

/**
 * Account -> Store Settings -> Product Settings
 * Controls which optional fields & capabilities appear in Add/Edit Product and Billing.
 * Turning a feature OFF hides it from forms without deleting existing saved records.
 */
@Composable
fun ProductSettingsScreen(
    settings: StoreSettingsEntity,
    onUpdateSettings: ((StoreSettingsEntity) -> StoreSettingsEntity) -> Unit,
    onLoadDependencySummary: ((PosRepository.FeatureDependencySummary) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalPosStrings.current
    var dependencySummary by remember { mutableStateOf(PosRepository.FeatureDependencySummary()) }
    var pendingDisableWarning by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    LaunchedEffect(Unit) {
        onLoadDependencySummary { dependencySummary = it }
    }

    fun requestToggle(
        newValue: Boolean,
        warningMessage: String?,
        applyChange: () -> Unit
    ) {
        if (!newValue && !warningMessage.isNullOrBlank()) {
            pendingDisableWarning = warningMessage to applyChange
        } else {
            applyChange()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(SettingsSurfaceBg)
            .padding(horizontal = 16.dp)
            .testTag("product_settings_screen"),
        contentPadding = PaddingValues(top = 14.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header info card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFEEF2FF)),
                border = BorderStroke(1.dp, Color(0xFFC7D2FE))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SettingsIndigo),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = strings.productSettings,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.productSettings,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = SettingsSlate
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = strings.productSettingsSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF4338CA)
                        )
                    }
                }
            }
        }

        // GROUP 1: Product Basics
        item {
            SettingsGroupSection(title = "Product Basics") {
                ProductFeatureToggleRow(
                    icon = Icons.Outlined.PhotoCamera,
                    title = "Product Photo",
                    subtitle = "Attach camera or gallery photos to products",
                    checked = settings.enableProductPhoto,
                    testTag = "toggle_product_photo",
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(enableProductPhoto = enabled) }
                    }
                )
                HorizontalDivider(color = SettingsCardBorder, thickness = 0.7.dp)
                ProductFeatureToggleRow(
                    icon = Icons.Outlined.BrandingWatermark,
                    title = "Brand",
                    subtitle = "Track product brand name",
                    checked = settings.enableBrand,
                    testTag = "toggle_product_brand",
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(enableBrand = enabled) }
                    }
                )
                HorizontalDivider(color = SettingsCardBorder, thickness = 0.7.dp)
                ProductFeatureToggleRow(
                    icon = Icons.Outlined.QrCodeScanner,
                    title = "Barcode / SKU / Code",
                    subtitle = "Enable barcode scanning, SKU, and product code fields",
                    checked = settings.enableBarcodeIdentification,
                    testTag = "toggle_barcode_identification",
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(enableBarcodeIdentification = enabled) }
                    }
                )
                HorizontalDivider(color = SettingsCardBorder, thickness = 0.7.dp)
                ProductFeatureToggleRow(
                    icon = Icons.Outlined.AccountTree,
                    title = "Subcategories",
                    subtitle = "Group products into optional 1-level subcategories in Add Product & Billing",
                    checked = settings.enableSubcategories,
                    testTag = "toggle_subcategories",
                    onCheckedChange = { enabled ->
                        val warn = if (!enabled && dependencySummary.subcategoriesCount > 0) {
                            "${dependencySummary.subcategoriesCount} saved subcategory(ies) exist. Turning this off will hide the subcategory selector & Billing rail without deleting existing subcategory links."
                        } else null
                        requestToggle(enabled, warn) {
                            onUpdateSettings { it.copy(enableSubcategories = enabled) }
                        }
                    }
                )
                HorizontalDivider(color = SettingsCardBorder, thickness = 0.7.dp)
                ProductFeatureToggleRow(
                    icon = Icons.Outlined.StarOutline,
                    title = "Favorites & Quick Access",
                    subtitle = "Pin fast-moving products to Favorites in Billing",
                    checked = settings.enableFavoritesQuickAccess,
                    testTag = "toggle_favorites_quick_access",
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(enableFavoritesQuickAccess = enabled) }
                    }
                )
                HorizontalDivider(color = SettingsCardBorder, thickness = 0.7.dp)
                ProductFeatureToggleRow(
                    icon = Icons.Outlined.Style,
                    title = "Multiple Variants (Size / Color / Pack)",
                    subtitle = "Sell one product in multiple sizes, weights, or colors with separate prices & stock",
                    checked = settings.enableMultipleVariants,
                    testTag = "toggle_multiple_variants",
                    onCheckedChange = { enabled ->
                        val warn = if (!enabled && dependencySummary.activeVariantsCount > 0) {
                            "${dependencySummary.activeVariantsCount} active product variant(s) are already saved. Turning this off hides variant editing for new entries but preserves all saved variant data & history."
                        } else null
                        requestToggle(enabled, warn) {
                            onUpdateSettings { it.copy(enableMultipleVariants = enabled) }
                        }
                    }
                )
            }
        }

        // GROUP 2: Pricing
        item {
            SettingsGroupSection(title = "Pricing & Tax") {
                ProductFeatureToggleRow(
                    icon = Icons.Outlined.LocalOffer,
                    title = "MRP (Maximum Retail Price)",
                    subtitle = "Record printed MRP alongside selling price",
                    checked = settings.enableMrp,
                    testTag = "toggle_mrp",
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(enableMrp = enabled) }
                    }
                )
                HorizontalDivider(color = SettingsCardBorder, thickness = 0.7.dp)
                ProductFeatureToggleRow(
                    icon = Icons.Outlined.Groups,
                    title = "Wholesale Pricing",
                    subtitle = "Quantity slabs & customer-specific wholesale rates applied automatically in Billing",
                    checked = settings.enableWholesalePricing,
                    testTag = "toggle_wholesale_pricing",
                    onCheckedChange = { enabled ->
                        val warn = if (!enabled && dependencySummary.activeWholesaleTiersCount > 0) {
                            "${dependencySummary.activeWholesaleTiersCount} active wholesale tier(s) exist. Disabling hides wholesale editing without deleting saved price tiers."
                        } else null
                        requestToggle(enabled, warn) {
                            onUpdateSettings { it.copy(enableWholesalePricing = enabled) }
                        }
                    }
                )
                HorizontalDivider(color = SettingsCardBorder, thickness = 0.7.dp)
                ProductFeatureToggleRow(
                    icon = Icons.Outlined.ReceiptLong,
                    title = "Tax & GST / HSN Compliance",
                    subtitle = "Show GST rate, tax inclusive/exclusive toggle, and HSN/SAC code",
                    checked = settings.enableTaxCompliance,
                    testTag = "toggle_tax_compliance",
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(enableTaxCompliance = enabled) }
                    }
                )
                HorizontalDivider(color = SettingsCardBorder, thickness = 0.7.dp)
                ProductFeatureToggleRow(
                    icon = Icons.Outlined.Discount,
                    title = "Promotions, Discounts & Vouchers",
                    subtitle = "Configure Buy X Get Y deals, product discounts, and redeemable voucher codes",
                    checked = settings.enablePromotionsOffers,
                    testTag = "toggle_promotions_offers",
                    onCheckedChange = { enabled ->
                        val warn = if (!enabled && dependencySummary.activePromotionsCount > 0) {
                            "${dependencySummary.activePromotionsCount} active promotion/voucher rule(s) exist. Turning this off hides promotions from Add Product & Billing without deleting saved offers."
                        } else null
                        requestToggle(enabled, warn) {
                            onUpdateSettings { it.copy(enablePromotionsOffers = enabled) }
                        }
                    }
                )
            }
        }

        // GROUP 3: Inventory & Ingredients
        item {
            SettingsGroupSection(title = "Inventory & Ingredients") {
                ProductFeatureToggleRow(
                    icon = Icons.Outlined.Inventory2,
                    title = "Track Product Stock",
                    subtitle = "Track on-hand stock quantities and show Stock Update in Catalogue",
                    checked = settings.trackProductStock,
                    testTag = "toggle_track_product_stock",
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(trackProductStock = enabled) }
                    }
                )
                HorizontalDivider(color = SettingsCardBorder, thickness = 0.7.dp)
                ProductFeatureToggleRow(
                    icon = Icons.Outlined.Science,
                    title = "Raw Materials / Ingredients",
                    subtitle = "Link recipe ingredients for finished stock + materials or ingredient-calculated availability",
                    checked = settings.enableRawMaterial,
                    testTag = "toggle_raw_materials",
                    onCheckedChange = { enabled ->
                        val warn = if (!enabled && dependencySummary.recipeProductsCount > 0) {
                            "${dependencySummary.recipeProductsCount} product(s) use linked raw materials. Disabling hides the recipe editor without deleting existing recipes."
                        } else null
                        requestToggle(enabled, warn) {
                            onUpdateSettings { it.copy(enableRawMaterial = enabled) }
                        }
                    }
                )
                HorizontalDivider(color = SettingsCardBorder, thickness = 0.7.dp)
                ProductFeatureToggleRow(
                    icon = Icons.Outlined.SwapVert,
                    title = "Min / Max Stock Levels",
                    subtitle = "Configure low-stock alert thresholds and maximum stock targets",
                    checked = settings.enableMinMaxStock,
                    testTag = "toggle_min_max_stock",
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(enableMinMaxStock = enabled) }
                    }
                )
                HorizontalDivider(color = SettingsCardBorder, thickness = 0.7.dp)
                ProductFeatureToggleRow(
                    icon = Icons.Outlined.RemoveShoppingCart,
                    title = "Allow Out-of-Stock Billing",
                    subtitle = "Permit cashiers to sell items even when current stock is zero",
                    checked = settings.allowOutOfStockBilling,
                    testTag = "toggle_allow_out_of_stock",
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(allowOutOfStockBilling = enabled) }
                    }
                )
                HorizontalDivider(color = SettingsCardBorder, thickness = 0.7.dp)
                ProductFeatureToggleRow(
                    icon = Icons.Outlined.EventBusy,
                    title = "Batch, Expiry & Shelf-Life",
                    subtitle = "Track batch numbers, expiry dates, and shelf life for grocery & food items",
                    checked = settings.enableExpiryTracking,
                    testTag = "toggle_expiry_tracking",
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(enableExpiryTracking = enabled) }
                    }
                )
            }
        }

        // GROUP 4: Additional & Billing Workflow
        item {
            SettingsGroupSection(title = "Additional & Cashier Workflow") {
                ProductFeatureToggleRow(
                    icon = Icons.Outlined.VerifiedUser,
                    title = "Product Warranty",
                    subtitle = "Configure optional warranty duration and terms printed on receipts",
                    checked = settings.enableWarranty,
                    testTag = "toggle_warranty",
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(enableWarranty = enabled) }
                    }
                )
                HorizontalDivider(color = SettingsCardBorder, thickness = 0.7.dp)
                ProductFeatureToggleRow(
                    icon = Icons.Outlined.AddShoppingCart,
                    title = strings.cashierQuickAdd,
                    subtitle = "Show '+ Add New Product' in Billing when a searched item is not found (keeps active cart)",
                    checked = settings.enableCashierQuickAdd,
                    testTag = "toggle_cashier_quick_add",
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(enableCashierQuickAdd = enabled) }
                    }
                )
            }
        }
    }

    pendingDisableWarning?.let { (message, confirmAction) ->
        AlertDialog(
            onDismissRequest = { pendingDisableWarning = null },
            containerColor = Color.White,
            shape = RoundedCornerShape(18.dp),
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = "Feature notice",
                    tint = SettingsIndigo
                )
            },
            title = {
                Text(
                    text = "Hide Feature From Forms?",
                    fontWeight = FontWeight.Bold,
                    color = SettingsSlate
                )
            },
            text = {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SettingsMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmAction()
                        pendingDisableWarning = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SettingsIndigo)
                ) {
                    Text("Turn Off Safely")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDisableWarning = null }) {
                    Text("Keep Enabled")
                }
            }
        )
    }
}

@Composable
private fun SettingsGroupSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            ),
            color = SettingsMuted,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, SettingsCardBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}

@Composable
private fun ProductFeatureToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (checked) Color(0xFFEEF2FF) else Color(0xFFF1F5F9)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (checked) SettingsIndigo else SettingsMuted,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp
                ),
                color = SettingsSlate
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = SettingsMuted
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = SettingsIndigo,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0xFFCBD5E1),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

