package com.example.ui.screens.catalog

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.CategoryEntity
import com.example.data.model.CustomerEntity
import com.example.data.model.ProductEntity
import com.example.data.model.ProductIngredient
import com.example.data.model.ProductPromotionEntity
import com.example.data.model.ProductVariantEntity
import com.example.data.model.RawMaterialEntity
import com.example.data.model.StoreSettingsEntity
import com.example.data.model.WholesalePriceTierEntity
import com.example.data.repository.ProductStockModeEngine
import com.example.data.repository.PromotionCalculationEngine
import com.example.data.repository.WholesalePricingEngine
import com.example.data.util.ImageStorageManager
import com.example.ui.components.BarcodeScannerModal
import kotlinx.coroutines.launch

/**
 * Continuous Full-Screen Vertically Scrollable Add / Edit Product Form (Room v20):
 * - All 4 sections (Basic Info, Pricing, Stock & Recipe, Advanced) live in ONE continuous LazyColumn
 *   so users can scroll smoothly from top to bottom and back up without getting stuck in isolated tabs.
 * - The compact 4-section shortcut bar tracks the currently visible section and smoothly scrolls to
 *   any tapped section.
 * - Preserves all existing integrations: Camera/Gallery photo flow, working BarcodeScannerModal,
 *   SelectRawMaterialScreen, CreateRawMaterialScreen, inline Category/Subcategory creation,
 *   and unsaved-changes BackHandler protection.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductFormContent(
    initialProduct: ProductEntity? = null,
    categoriesList: List<String>,
    currencySymbol: String,
    onSave: (ProductEntity) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    settings: StoreSettingsEntity = StoreSettingsEntity(),
    allCategories: List<CategoryEntity> = emptyList(),
    allCustomers: List<CustomerEntity> = emptyList(),
    rawMaterials: List<RawMaterialEntity> = emptyList(),
    initialVariants: List<ProductVariantEntity> = emptyList(),
    initialWholesaleTiers: List<WholesalePriceTierEntity> = emptyList(),
    initialPromotions: List<ProductPromotionEntity> = emptyList(),
    initialPrefillName: String = "",
    onCreateCategory: (String, (Result<CategoryEntity>) -> Unit) -> Unit = { _, cb ->
        cb(Result.failure(UnsupportedOperationException("Not wired")))
    },
    onCreateSubcategory: (String, String, (Result<CategoryEntity>) -> Unit) -> Unit = { _, _, cb ->
        cb(Result.failure(UnsupportedOperationException("Not wired")))
    },
    onSaveWithExtensions: ((ProductEntity, List<ProductVariantEntity>, List<WholesalePriceTierEntity>, (Result<ProductEntity>) -> Unit) -> Unit)? = null,
    onSaveWithAllExtensions: ((ProductEntity, List<ProductVariantEntity>, List<WholesalePriceTierEntity>, List<ProductPromotionEntity>?, (Result<ProductEntity>) -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val activeTab by remember {
        derivedStateOf {
            when (listState.firstVisibleItemIndex) {
                0 -> ProductFormTab.BASIC_INFO
                1 -> ProductFormTab.PRICING
                2 -> ProductFormTab.STOCK_RECIPE
                else -> ProductFormTab.ADVANCED
            }
        }
    }

    // Parent categories derived from CategoryEntity (fallback to string names if empty)
    val parentCategories = remember(allCategories, categoriesList) {
        val entities = allCategories.filter { !it.isSubcategory }.sortedBy { it.sortOrder }
        if (entities.isNotEmpty()) entities
        else categoriesList.distinct().mapIndexed { idx, catName ->
            CategoryEntity(id = "cat_$idx", name = catName, sortOrder = idx, parentCategoryId = null)
        }
    }

    // --- Section 1: Basic Info State ---
    var imageUrlPath by remember { mutableStateOf(initialProduct?.imageUrl ?: "") }
    var showAddPhotoSheet by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    var name by remember { mutableStateOf(initialProduct?.name ?: initialPrefillName) }
    var brand by remember { mutableStateOf(initialProduct?.brand ?: "") }
    var sku by remember { mutableStateOf(initialProduct?.sku ?: "") }
    var barcode by remember { mutableStateOf(initialProduct?.barcode ?: "") }
    var productCode by remember { mutableStateOf(initialProduct?.productCode ?: "") }
    var showBarcodeScannerModal by remember { mutableStateOf(false) }

    val initialParentCat = remember(initialProduct, parentCategories) {
        parentCategories.firstOrNull {
            (initialProduct?.categoryId?.isNotBlank() == true && it.id == initialProduct.categoryId) ||
                (initialProduct?.category?.isNotBlank() == true && it.name.equals(initialProduct.category, ignoreCase = true))
        } ?: parentCategories.firstOrNull()
    }
    var selectedParentCategoryId by remember { mutableStateOf(initialParentCat?.id ?: initialProduct?.categoryId ?: "") }
    var selectedParentCategoryName by remember {
        mutableStateOf(initialParentCat?.name ?: initialProduct?.category ?: (categoriesList.firstOrNull() ?: "General"))
    }
    var selectedSubcategoryId by remember { mutableStateOf(initialProduct?.subcategoryId ?: "") }
    var selectedSubcategoryName by remember { mutableStateOf(initialProduct?.subcategoryName ?: "") }

    val availableSubcategories = remember(allCategories, selectedParentCategoryId) {
        if (selectedParentCategoryId.isBlank()) emptyList()
        else allCategories.filter { it.parentCategoryId == selectedParentCategoryId }.sortedBy { it.sortOrder }
    }

    var isFavorite by remember { mutableStateOf(initialProduct?.isFavorite ?: false) }
    var isActive by remember { mutableStateOf(initialProduct?.isActive ?: true) }
    var hasVariants by remember { mutableStateOf(initialProduct?.hasVariants ?: initialVariants.isNotEmpty()) }
    val draftVariants = remember {
        mutableStateListOf<ProductVariantEntity>().apply { addAll(initialVariants) }
    }
    LaunchedEffect(initialVariants) {
        if (initialProduct != null && draftVariants.isEmpty() && initialVariants.isNotEmpty()) {
            draftVariants.addAll(initialVariants)
            hasVariants = true
        }
    }

    var showNewCategoryDialog by remember { mutableStateOf(false) }
    var showNewSubcategoryDialog by remember { mutableStateOf(false) }

    // --- Section 2: Pricing State ---
    var isWithTax by remember { mutableStateOf(initialProduct?.isPriceInclusiveTax ?: true) }
    var sellingPriceText by remember {
        mutableStateOf(initialProduct?.sellingPrice?.let { if (it == 0.0) "" else "%.2f".format(it) } ?: "")
    }
    var costPriceText by remember {
        mutableStateOf(initialProduct?.purchasePrice?.let { if (it == 0.0) "" else "%.2f".format(it) } ?: "")
    }
    var mrpText by remember {
        mutableStateOf(initialProduct?.mrp?.let { if (it == 0.0) "" else "%.2f".format(it) } ?: "")
    }
    var taxPercentageText by remember {
        mutableStateOf(initialProduct?.taxPercentage?.let { "%.0f".format(it) } ?: "5")
    }
    var hsnCode by remember { mutableStateOf(initialProduct?.hsnCode ?: "") }
    var wholesaleEnabled by remember {
        mutableStateOf(initialProduct?.wholesaleEnabled ?: initialWholesaleTiers.isNotEmpty())
    }
    val draftWholesaleTiers = remember {
        mutableStateListOf<WholesalePriceTierEntity>().apply { addAll(initialWholesaleTiers) }
    }
    LaunchedEffect(initialWholesaleTiers) {
        if (initialProduct != null && draftWholesaleTiers.isEmpty() && initialWholesaleTiers.isNotEmpty()) {
            draftWholesaleTiers.addAll(initialWholesaleTiers)
            wholesaleEnabled = true
        }
    }

    // --- Section 3: Stock & Recipe State ---
    var trackInventory by remember { mutableStateOf(initialProduct?.trackInventory ?: settings.trackProductStock) }
    var stockQuantityText by remember { mutableStateOf(initialProduct?.stockQuantity?.toString() ?: "0") }
    var unit by remember { mutableStateOf(initialProduct?.unit ?: "pcs") }
    var unitValueText by remember {
        mutableStateOf(
            initialProduct?.unitValue?.let { v ->
                if (v <= 0.0) ""
                else if (v == v.toInt().toDouble()) v.toInt().toString()
                else v.toString()
            } ?: ""
        )
    }
    var minStockText by remember { mutableStateOf(initialProduct?.minimumStock?.toString() ?: "5") }
    var maxStockText by remember {
        mutableStateOf(initialProduct?.maxStock?.let { if (it <= 0) "" else it.toString() } ?: "")
    }
    var allowOutOfStockSale by remember {
        mutableStateOf(initialProduct?.allowOutOfStockSale ?: settings.allowOutOfStockBilling)
    }

    var useRawMaterials by remember { mutableStateOf(initialProduct?.useRawMaterials ?: false) }
    var inventoryStrategy by remember {
        mutableStateOf(
            initialProduct?.inventoryStrategy ?: (
                if (initialProduct?.useRawMaterials == true) ProductStockModeEngine.MODE_FINISHED_AND_MATERIALS
                else ProductStockModeEngine.MODE_MANUAL
            )
        )
    }
    val productIngredients = remember {
        mutableStateListOf<ProductIngredient>().apply {
            if (initialProduct?.rawMaterialsJson?.isNotBlank() == true) {
                try {
                    val items = initialProduct.rawMaterialsJson.split(";;").mapNotNull { entry ->
                        val parts = entry.split("||")
                        if (parts.size >= 4) {
                            ProductIngredient(
                                rawMaterialId = parts[0],
                                name = parts[1],
                                quantity = parts[2].toDoubleOrNull() ?: 1.0,
                                unit = parts[3],
                                iconType = if (parts.size > 4) parts[4] else "powder",
                                colorHex = if (parts.size > 5) parts[5] else "#92400E"
                            )
                        } else null
                    }
                    addAll(items)
                } catch (_: Exception) {}
            }
        }
    }
    var showSelectMaterialScreen by remember { mutableStateOf(false) }
    var showCreateMaterialScreen by remember { mutableStateOf(false) }

    // --- Section 4: Advanced State ---
    val firstPromo = remember(initialPromotions) { initialPromotions.firstOrNull { it.isActive } ?: initialPromotions.firstOrNull() }
    var promoInitialized by remember { mutableStateOf(firstPromo != null) }
    var promoEnabled by remember { mutableStateOf(firstPromo != null && firstPromo.isActive) }
    var promoId by remember { mutableStateOf(firstPromo?.id ?: 0L) }
    var promoType by remember { mutableStateOf(firstPromo?.promotionType ?: PromotionCalculationEngine.TYPE_DISCOUNT) }
    var promoOfferName by remember { mutableStateOf(firstPromo?.offerName ?: "") }
    var promoVoucherCode by remember { mutableStateOf(firstPromo?.voucherCode ?: "") }
    var promoDiscountType by remember { mutableStateOf(firstPromo?.discountType ?: PromotionCalculationEngine.DISCOUNT_PERCENT) }
    var promoDiscountValueText by remember {
        mutableStateOf(
            firstPromo?.discountValue?.takeIf { it > 0.0 }?.let {
                if (it == it.toInt().toDouble()) it.toInt().toString() else "%.2f".format(it)
            } ?: ""
        )
    }
    var promoBuyQtyText by remember {
        mutableStateOf(firstPromo?.buyQuantity?.takeIf { it > 0 }?.toString() ?: "")
    }
    var promoGetQtyText by remember {
        mutableStateOf(firstPromo?.getQuantity?.takeIf { it > 0 }?.toString() ?: "")
    }
    var promoMinQtyText by remember {
        mutableStateOf(firstPromo?.minQuantity?.takeIf { it > 1 }?.toString() ?: "")
    }
    var promoStartDate by remember { mutableStateOf(firstPromo?.startDate ?: "") }
    var promoEndDate by remember { mutableStateOf(firstPromo?.endDate ?: "") }
    var promoAutoApply by remember { mutableStateOf(firstPromo?.autoApply ?: true) }
    var promoError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialPromotions) {
        if (initialProduct != null && !promoInitialized && initialPromotions.isNotEmpty()) {
            val loaded = initialPromotions.firstOrNull { it.isActive } ?: initialPromotions.first()
            promoInitialized = true
            promoId = loaded.id
            promoEnabled = loaded.isActive
            promoType = loaded.promotionType
            promoOfferName = loaded.offerName
            promoVoucherCode = loaded.voucherCode
            promoDiscountType = loaded.discountType
            promoDiscountValueText = loaded.discountValue.takeIf { it > 0.0 }?.let {
                if (it == it.toInt().toDouble()) it.toInt().toString() else "%.2f".format(it)
            } ?: ""
            promoBuyQtyText = loaded.buyQuantity.takeIf { it > 0 }?.toString() ?: ""
            promoGetQtyText = loaded.getQuantity.takeIf { it > 0 }?.toString() ?: ""
            promoMinQtyText = loaded.minQuantity.takeIf { it > 1 }?.toString() ?: ""
            promoStartDate = loaded.startDate
            promoEndDate = loaded.endDate
            promoAutoApply = loaded.autoApply
        }
    }

    // Honest ACTIVE badge computation — only true when toggle is ON AND offer passes validation
    val isPromoValidAndActive = remember(
        promoEnabled, promoType, promoOfferName, promoVoucherCode,
        promoDiscountType, promoDiscountValueText, promoBuyQtyText,
        promoGetQtyText, promoMinQtyText, promoStartDate, promoEndDate, promoAutoApply
    ) {
        if (!promoEnabled) false
        else {
            val candidate = ProductPromotionEntity(
                id = promoId,
                productId = initialProduct?.id ?: 0L,
                promotionType = promoType,
                offerName = promoOfferName.trim(),
                voucherCode = if (promoType == PromotionCalculationEngine.TYPE_VOUCHER) promoVoucherCode.trim().uppercase() else "",
                discountType = promoDiscountType,
                discountValue = promoDiscountValueText.toDoubleOrNull() ?: 0.0,
                buyQuantity = promoBuyQtyText.toIntOrNull() ?: 0,
                getQuantity = promoGetQtyText.toIntOrNull() ?: 0,
                minQuantity = (promoMinQtyText.toIntOrNull() ?: 1).coerceAtLeast(1),
                startDate = promoStartDate.trim(),
                endDate = promoEndDate.trim(),
                autoApply = promoAutoApply,
                isActive = true
            )
            PromotionCalculationEngine.validatePromotion(candidate) == null
        }
    }

    var expiryTrackingEnabled by remember {
        mutableStateOf(initialProduct?.expiryTrackingEnabled ?: !initialProduct?.expiryDate.isNullOrBlank())
    }
    var batchNo by remember { mutableStateOf(initialProduct?.batchNo ?: "") }
    var expiryDate by remember { mutableStateOf(initialProduct?.expiryDate ?: "") }
    var shelfLifeValueText by remember {
        mutableStateOf(initialProduct?.shelfLifeValue?.let { if (it <= 0) "" else it.toString() } ?: "")
    }
    var shelfLifeUnit by remember { mutableStateOf(initialProduct?.shelfLifeUnit ?: "DAYS") }

    var hasWarranty by remember { mutableStateOf(initialProduct?.hasWarranty ?: false) }
    var warrantyPeriodText by remember {
        mutableStateOf(initialProduct?.warrantyPeriod?.let { if (it <= 0) "" else it.toString() } ?: "")
    }
    var warrantyUnit by remember { mutableStateOf(initialProduct?.warrantyUnit ?: "MONTHS") }
    var warrantyTerms by remember { mutableStateOf(initialProduct?.warrantyTerms ?: "") }
    var description by remember { mutableStateOf(initialProduct?.description ?: "") }

    // Validation & Save State (only surfaced after interaction or attempted save)
    var nameError by remember { mutableStateOf<String?>(null) }
    var priceError by remember { mutableStateOf<String?>(null) }
    var globalError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val hasUnsavedChanges by remember(
        name, sellingPriceText, costPriceText, barcode, brand, description,
        draftVariants.size, draftWholesaleTiers.size, productIngredients.size, promoEnabled, promoOfferName
    ) {
        derivedStateOf {
            if (initialProduct == null) {
                (name.isNotBlank() && name != initialPrefillName) ||
                    sellingPriceText.isNotBlank() ||
                    draftVariants.isNotEmpty() ||
                    productIngredients.isNotEmpty() ||
                    promoOfferName.isNotBlank()
            } else {
                name != initialProduct.name ||
                    barcode != initialProduct.barcode ||
                    description != initialProduct.description ||
                    brand != initialProduct.brand
            }
        }
    }

    BackHandler(enabled = !showSelectMaterialScreen && !showCreateMaterialScreen) {
        if (hasUnsavedChanges) showDiscardDialog = true else onCancel()
    }

    // Gallery & Camera Launchers (preserved)
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { selectedUri: Uri? ->
        if (selectedUri != null) {
            coroutineScope.launch {
                val savedPath = ImageStorageManager.importAndPersistImage(
                    context = context,
                    sourceUri = selectedUri,
                    isStaffPhoto = false,
                    previousFilePathToCleanup = imageUrlPath
                )
                if (savedPath != null) imageUrlPath = savedPath
                else Toast.makeText(context, "Could not import selected image.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { captured: Boolean ->
        val captureUri = pendingCameraUri
        if (captured && captureUri != null) {
            coroutineScope.launch {
                val savedPath = ImageStorageManager.importAndPersistImage(
                    context = context,
                    sourceUri = captureUri,
                    isStaffPhoto = false,
                    previousFilePathToCleanup = imageUrlPath
                )
                if (savedPath != null) imageUrlPath = savedPath
                else Toast.makeText(context, "Could not save captured photo.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted: Boolean ->
        if (granted) {
            try {
                val (_, uri) = ImageStorageManager.createTempCameraCaptureUri(context)
                pendingCameraUri = uri
                cameraLauncher.launch(uri)
            } catch (e: Exception) {
                Toast.makeText(context, "Camera launch failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(
                context,
                "Camera permission required to take photo. You can still Choose from Gallery.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // Preserved Raw Materials Picker & Creator full-screen sub-flows
    if (showSelectMaterialScreen) {
        SelectRawMaterialScreen(
            onBack = { showSelectMaterialScreen = false },
            onSelect = { material ->
                val existing = productIngredients.find {
                    it.rawMaterialId == material.id || it.name.equals(material.name, ignoreCase = true)
                }
                if (existing == null) {
                    val defaultQty = when {
                        material.unit.equals("l", ignoreCase = true) -> 100.0
                        material.unit.equals("kg", ignoreCase = true) -> 10.0
                        else -> 1.0
                    }
                    val defaultUnit = when {
                        material.unit.equals("l", ignoreCase = true) -> "ml"
                        material.unit.equals("kg", ignoreCase = true) -> "g"
                        else -> material.unit
                    }
                    productIngredients.add(
                        ProductIngredient(
                            rawMaterialId = material.id,
                            name = material.name,
                            quantity = defaultQty,
                            unit = defaultUnit,
                            iconType = material.iconType,
                            colorHex = material.colorHex
                        )
                    )
                }
                showSelectMaterialScreen = false
            },
            onCreateNew = {
                showSelectMaterialScreen = false
                showCreateMaterialScreen = true
            }
        )
        return
    }

    if (showCreateMaterialScreen) {
        CreateRawMaterialScreen(
            currencySymbol = currencySymbol,
            onBack = { showCreateMaterialScreen = false },
            onCreated = { newMaterial ->
                val defaultQty = when {
                    newMaterial.unit.equals("l", ignoreCase = true) -> 100.0
                    newMaterial.unit.equals("kg", ignoreCase = true) -> 10.0
                    else -> 1.0
                }
                val defaultUnit = when {
                    newMaterial.unit.equals("l", ignoreCase = true) -> "ml"
                    newMaterial.unit.equals("kg", ignoreCase = true) -> "g"
                    else -> newMaterial.unit
                }
                productIngredients.add(
                    ProductIngredient(
                        rawMaterialId = newMaterial.id,
                        name = newMaterial.name,
                        quantity = defaultQty,
                        unit = defaultUnit,
                        iconType = newMaterial.iconType,
                        colorHex = newMaterial.colorHex
                    )
                )
                showCreateMaterialScreen = false
            }
        )
        return
    }

    fun jumpToSection(tab: ProductFormTab) {
        coroutineScope.launch {
            listState.animateScrollToItem(tab.index)
        }
    }

    fun triggerSave() {
        val cleanName = name.trim()
        val parsedPrice = sellingPriceText.toDoubleOrNull() ?: 0.0
        val effectiveHasVariants = settings.enableMultipleVariants && hasVariants && draftVariants.isNotEmpty()

        if (cleanName.isBlank()) {
            nameError = "Product name is required"
            globalError = "Please enter a product name in Basic Info."
            jumpToSection(ProductFormTab.BASIC_INFO)
            return
        }
        if (settings.enableMultipleVariants && hasVariants && draftVariants.isEmpty()) {
            globalError = "Add at least one variant or turn off Multiple Variants."
            jumpToSection(ProductFormTab.BASIC_INFO)
            return
        }
        if (!effectiveHasVariants && parsedPrice <= 0.0) {
            priceError = "Enter a valid selling price"
            globalError = "Please enter a valid selling price in Pricing."
            jumpToSection(ProductFormTab.PRICING)
            return
        }

        // Validate Wholesale Tiers if enabled
        val effectiveWholesale = settings.enableWholesalePricing && wholesaleEnabled
        if (effectiveWholesale && draftWholesaleTiers.isNotEmpty()) {
            val tierErr = WholesalePricingEngine.validateTiers(draftWholesaleTiers)
            if (tierErr != null) {
                globalError = tierErr
                jumpToSection(ProductFormTab.PRICING)
                return
            }
        }

        // Validate & build Promotions if enabled in Product Settings
        val promotionsToSave: List<ProductPromotionEntity>? = if (!settings.enablePromotionsOffers) {
            null
        } else if (!promoEnabled) {
            emptyList()
        } else {
            val draftPromo = ProductPromotionEntity(
                id = promoId,
                productId = initialProduct?.id ?: 0L,
                promotionType = promoType,
                offerName = promoOfferName.trim(),
                voucherCode = if (promoType == PromotionCalculationEngine.TYPE_VOUCHER) promoVoucherCode.trim().uppercase() else "",
                discountType = promoDiscountType,
                discountValue = promoDiscountValueText.toDoubleOrNull() ?: 0.0,
                buyQuantity = promoBuyQtyText.toIntOrNull() ?: 0,
                getQuantity = promoGetQtyText.toIntOrNull() ?: 0,
                minQuantity = (promoMinQtyText.toIntOrNull() ?: 1).coerceAtLeast(1),
                startDate = promoStartDate.trim(),
                endDate = promoEndDate.trim(),
                autoApply = promoAutoApply,
                isActive = true
            )
            val err = PromotionCalculationEngine.validatePromotion(draftPromo)
            if (err != null) {
                promoError = err
                globalError = err
                jumpToSection(ProductFormTab.ADVANCED)
                return
            }
            listOf(draftPromo)
        }

        val preservedHasVariants = if (settings.enableMultipleVariants) effectiveHasVariants else (initialProduct?.hasVariants ?: false)
        val preservedWholesale = if (settings.enableWholesalePricing) effectiveWholesale else (initialProduct?.wholesaleEnabled ?: false)

        val serializedIngredients = if (!settings.enableRawMaterial) {
            initialProduct?.rawMaterialsJson ?: ""
        } else if (useRawMaterials && productIngredients.isNotEmpty()) {
            productIngredients.joinToString(";;") { ing ->
                "${ing.rawMaterialId}||${ing.name}||${ing.quantity}||${ing.unit}||${ing.iconType}||${ing.colorHex}"
            }
        } else ""

        val effectiveStrategy = when {
            !settings.enableRawMaterial -> initialProduct?.inventoryStrategy ?: ProductStockModeEngine.MODE_MANUAL
            !trackInventory -> ProductStockModeEngine.MODE_MANUAL
            useRawMaterials && productIngredients.isNotEmpty() -> {
                if (inventoryStrategy == ProductStockModeEngine.MODE_RECIPE_DRIVEN) {
                    ProductStockModeEngine.MODE_RECIPE_DRIVEN
                } else {
                    ProductStockModeEngine.MODE_FINISHED_AND_MATERIALS
                }
            }
            else -> ProductStockModeEngine.MODE_MANUAL
        }

        val parsedCost = costPriceText.toDoubleOrNull() ?: 0.0
        val finalProduct = (initialProduct ?: ProductEntity(
            sku = "",
            name = cleanName,
            category = selectedParentCategoryName,
            sellingPrice = parsedPrice
        )).copy(
            sku = sku.trim().ifBlank { initialProduct?.sku ?: "SKU-${System.currentTimeMillis() % 100000}" },
            barcode = if (settings.enableBarcodeIdentification) barcode.trim() else (initialProduct?.barcode ?: ""),
            productCode = productCode.trim(),
            name = cleanName,
            category = selectedParentCategoryName.trim().ifBlank { "General" },
            categoryId = selectedParentCategoryId,
            subcategoryId = if (settings.enableSubcategories) selectedSubcategoryId else (initialProduct?.subcategoryId ?: ""),
            subcategoryName = if (settings.enableSubcategories) selectedSubcategoryName else (initialProduct?.subcategoryName ?: ""),
            brand = if (settings.enableBrand) brand.trim() else (initialProduct?.brand ?: ""),
            sellingPrice = if (parsedPrice > 0.0) parsedPrice else (draftVariants.firstOrNull()?.sellingPrice ?: 0.0),
            purchasePrice = parsedCost,
            averageCostPrice = initialProduct?.averageCostPrice?.takeIf { it > 0.0 } ?: parsedCost,
            mrp = if (settings.enableMrp) (mrpText.toDoubleOrNull() ?: 0.0) else (initialProduct?.mrp ?: 0.0),
            taxPercentage = if (settings.enableTaxCompliance) (taxPercentageText.toDoubleOrNull() ?: 0.0) else (initialProduct?.taxPercentage ?: 0.0),
            isPriceInclusiveTax = if (settings.enableTaxCompliance) isWithTax else (initialProduct?.isPriceInclusiveTax ?: true),
            hsnCode = if (settings.enableTaxCompliance) hsnCode.trim() else (initialProduct?.hsnCode ?: ""),
            stockQuantity = if (preservedHasVariants) 0 else (stockQuantityText.toIntOrNull() ?: 0),
            minimumStock = minStockText.toIntOrNull() ?: 5,
            maxStock = maxStockText.toIntOrNull() ?: 0,
            unit = unit.trim().ifBlank { "pcs" },
            unitValue = unitValueText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 1.0,
            trackInventory = trackInventory,
            allowOutOfStockSale = allowOutOfStockSale,
            hasVariants = preservedHasVariants,
            wholesaleEnabled = preservedWholesale,
            expiryTrackingEnabled = if (settings.enableExpiryTracking) expiryTrackingEnabled else (initialProduct?.expiryTrackingEnabled ?: false),
            expiryDate = if (!settings.enableExpiryTracking) (initialProduct?.expiryDate ?: "") else if (expiryTrackingEnabled) expiryDate.trim() else "",
            batchNo = if (!settings.enableExpiryTracking) (initialProduct?.batchNo ?: "") else if (expiryTrackingEnabled) batchNo.trim() else "",
            shelfLifeValue = if (!settings.enableExpiryTracking) (initialProduct?.shelfLifeValue ?: 0) else if (expiryTrackingEnabled) (shelfLifeValueText.toIntOrNull() ?: 0) else 0,
            shelfLifeUnit = if (settings.enableExpiryTracking) shelfLifeUnit else (initialProduct?.shelfLifeUnit ?: shelfLifeUnit),
            hasWarranty = if (settings.enableWarranty) hasWarranty else (initialProduct?.hasWarranty ?: false),
            warrantyPeriod = if (!settings.enableWarranty) (initialProduct?.warrantyPeriod ?: 0) else if (hasWarranty) (warrantyPeriodText.toIntOrNull() ?: 0) else 0,
            warrantyUnit = if (settings.enableWarranty) warrantyUnit else (initialProduct?.warrantyUnit ?: warrantyUnit),
            warrantyTerms = if (!settings.enableWarranty) (initialProduct?.warrantyTerms ?: "") else if (hasWarranty) warrantyTerms.trim() else "",
            description = description.trim(),
            imageUrl = imageUrlPath,
            isActive = isActive,
            isFavorite = if (settings.enableFavoritesQuickAccess) isFavorite else (initialProduct?.isFavorite ?: false),
            useRawMaterials = if (settings.enableRawMaterial) (useRawMaterials && productIngredients.isNotEmpty()) else (initialProduct?.useRawMaterials ?: false),
            inventoryStrategy = effectiveStrategy,
            rawMaterialsJson = serializedIngredients
        )

        globalError = null
        promoError = null
        val variantsToSave = if (preservedHasVariants) draftVariants.toList() else emptyList()
        val tiersToSave = if (preservedWholesale) draftWholesaleTiers.toList() else emptyList()

        if (onSaveWithAllExtensions != null) {
            isSaving = true
            onSaveWithAllExtensions(finalProduct, variantsToSave, tiersToSave, promotionsToSave) { result ->
                isSaving = false
                result.onFailure { err ->
                    globalError = err.message ?: "Could not save product"
                }
            }
        } else if (onSaveWithExtensions != null) {
            isSaving = true
            onSaveWithExtensions(finalProduct, variantsToSave, tiersToSave) { result ->
                isSaving = false
                result.onFailure { err ->
                    globalError = err.message ?: "Could not save product"
                }
            }
        } else {
            onSave(finalProduct)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ModernSurfaceBg)
            .testTag("continuous_product_form")
    ) {
        // Compact 4-Section Shortcut Bar synchronized with continuous LazyColumn scroll
        ProductFormTabBar(
            selectedTab = activeTab,
            onSelectTab = { tab -> jumpToSection(tab) }
        )
        HorizontalDivider(color = ModernBorder, thickness = 0.8.dp)

        // Global validation / DB error banner (only shown after save attempt failure)
        globalError?.let { err ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                color = Color(0xFFFEF2F2),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, Color(0xFFFECACA))
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Error",
                        tint = ModernDanger,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = err,
                        color = ModernDanger,
                        fontSize = 12.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // ONE Continuous Vertically Scrollable Form (Basic Info -> Pricing -> Stock & Recipe -> Advanced)
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("product_form_lazy_column"),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Section 0: Basic Info
            item(key = "section_basic_info") {
                ProductBasicInfoTab(
                    settings = settings,
                    imageUrlPath = imageUrlPath,
                    onOpenPhotoPicker = { showAddPhotoSheet = true },
                    onRemovePhoto = { imageUrlPath = "" },
                    name = name,
                    onNameChange = { name = it; nameError = null; globalError = null },
                    nameError = nameError,
                    brand = brand,
                    onBrandChange = { brand = it },
                    parentCategories = parentCategories,
                    selectedParentCategoryId = selectedParentCategoryId,
                    selectedParentCategoryName = selectedParentCategoryName,
                    onSelectParentCategory = { cat ->
                        if (selectedParentCategoryId != cat.id) {
                            selectedParentCategoryId = cat.id
                            selectedParentCategoryName = cat.name
                            selectedSubcategoryId = ""
                            selectedSubcategoryName = ""
                        }
                    },
                    onOpenCreateCategory = { showNewCategoryDialog = true },
                    availableSubcategories = availableSubcategories,
                    selectedSubcategoryName = selectedSubcategoryName,
                    onSelectSubcategory = { sub ->
                        selectedSubcategoryId = sub?.id ?: ""
                        selectedSubcategoryName = sub?.name ?: ""
                    },
                    onOpenCreateSubcategory = { showNewSubcategoryDialog = true },
                    unitValueText = unitValueText,
                    onUnitValueChange = { unitValueText = it },
                    unit = unit,
                    onUnitChange = { unit = it },
                    barcode = barcode,
                    onBarcodeChange = { barcode = it; globalError = null },
                    onOpenBarcodeScanner = { showBarcodeScannerModal = true },
                    sku = sku,
                    onSkuChange = { sku = it },
                    productCode = productCode,
                    onProductCodeChange = { productCode = it },
                    isFavorite = isFavorite,
                    onFavoriteChange = { isFavorite = it },
                    isActive = isActive,
                    onIsActiveChange = { isActive = it },
                    hasVariants = hasVariants,
                    onHasVariantsChange = { hasVariants = it; globalError = null },
                    draftVariants = draftVariants,
                    defaultPrice = sellingPriceText.toDoubleOrNull() ?: 0.0,
                    defaultCost = costPriceText.toDoubleOrNull() ?: 0.0,
                    defaultUnit = unit,
                    currencySymbol = currencySymbol,
                    onAddOrUpdateVariant = { variant, editIdx ->
                        if (editIdx != null && editIdx in draftVariants.indices) {
                            draftVariants[editIdx] = variant
                        } else {
                            draftVariants.add(variant)
                        }
                    },
                    onDeleteVariant = { idx ->
                        if (idx in draftVariants.indices) draftVariants.removeAt(idx)
                    }
                )
            }

            // Section 1: Pricing
            item(key = "section_pricing") {
                ProductPricingTab(
                    settings = settings,
                    currencySymbol = currencySymbol,
                    hasVariants = hasVariants,
                    costPriceText = costPriceText,
                    onCostPriceChange = { costPriceText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    sellingPriceText = sellingPriceText,
                    onSellingPriceChange = {
                        sellingPriceText = it.filter { ch -> ch.isDigit() || ch == '.' }
                        priceError = null
                        globalError = null
                    },
                    priceError = priceError,
                    mrpText = mrpText,
                    onMrpChange = { mrpText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    isWithTax = isWithTax,
                    onIsWithTaxChange = { isWithTax = it },
                    taxPercentageText = taxPercentageText,
                    onTaxPercentageChange = { taxPercentageText = it },
                    hsnCode = hsnCode,
                    onHsnCodeChange = { hsnCode = it },
                    wholesaleEnabled = wholesaleEnabled,
                    onWholesaleEnabledChange = { wholesaleEnabled = it; globalError = null },
                    wholesaleTiers = draftWholesaleTiers,
                    allCustomers = allCustomers,
                    draftVariants = draftVariants,
                    onAddInlineTier = {
                        val nextIndex = draftWholesaleTiers.size + 1
                        val suggestedQty = when (nextIndex) {
                            1 -> 10
                            2 -> 50
                            else -> nextIndex * 25
                        }
                        val suggestedName = when (nextIndex) {
                            1 -> "Retailer"
                            2 -> "Distributor"
                            else -> "Tier $nextIndex"
                        }
                        draftWholesaleTiers.add(
                            WholesalePriceTierEntity(
                                productId = initialProduct?.id ?: 0L,
                                tierName = suggestedName,
                                minQuantity = suggestedQty,
                                pricePerUnit = 0.0,
                                isActive = true
                            )
                        )
                    },
                    onUpdateTier = { idx, updated ->
                        if (idx in draftWholesaleTiers.indices) {
                            draftWholesaleTiers[idx] = updated
                            globalError = null
                        }
                    },
                    onDeleteTier = { idx ->
                        if (idx in draftWholesaleTiers.indices) {
                            draftWholesaleTiers.removeAt(idx)
                            globalError = null
                        }
                    },
                    onAddCustomTier = { customTier ->
                        draftWholesaleTiers.add(customTier.copy(productId = initialProduct?.id ?: 0L))
                        globalError = null
                    }
                )
            }

            // Section 2: Stock & Recipe
            item(key = "section_stock_recipe") {
                val effectiveVariantOwnsStock = settings.enableMultipleVariants && hasVariants && draftVariants.isNotEmpty()
                ProductStockRecipeTab(
                    isEditing = initialProduct != null,
                    settings = settings,
                    currencySymbol = currencySymbol,
                    variantOwnsStock = effectiveVariantOwnsStock,
                    trackInventory = trackInventory,
                    onTrackInventoryChange = { trackInventory = it },
                    stockQuantityText = stockQuantityText,
                    onStockQuantityChange = { stockQuantityText = it },
                    unit = unit,
                    onUnitChange = { unit = it },
                    minStockText = minStockText,
                    onMinStockChange = { minStockText = it },
                    maxStockText = maxStockText,
                    onMaxStockChange = { maxStockText = it },
                    allowOutOfStockSale = allowOutOfStockSale,
                    onAllowOutOfStockSaleChange = { allowOutOfStockSale = it },
                    useRawMaterials = useRawMaterials,
                    onUseRawMaterialsChange = { enabled ->
                        useRawMaterials = enabled
                        if (enabled && inventoryStrategy == ProductStockModeEngine.MODE_MANUAL) {
                            inventoryStrategy = ProductStockModeEngine.MODE_FINISHED_AND_MATERIALS
                        }
                    },
                    inventoryStrategy = inventoryStrategy,
                    onInventoryStrategyChange = { inventoryStrategy = it },
                    productIngredients = productIngredients,
                    rawMaterials = rawMaterials,
                    onUpdateIngredient = { idx, updated ->
                        if (idx in productIngredients.indices) productIngredients[idx] = updated
                    },
                    onRemoveIngredient = { idx ->
                        if (idx in productIngredients.indices) productIngredients.removeAt(idx)
                    },
                    onAddIngredientClick = { showSelectMaterialScreen = true },
                    onCreateRawMaterialClick = { showCreateMaterialScreen = true }
                )
            }

            // Section 3: Advanced
            item(key = "section_advanced") {
                ProductAdvancedTab(
                    settings = settings,
                    currencySymbol = currencySymbol,
                    promoEnabled = promoEnabled,
                    isPromoValidAndActive = isPromoValidAndActive,
                    onPromoEnabledChange = { promoEnabled = it; promoError = null; globalError = null },
                    promoType = promoType,
                    onPromoTypeChange = { promoType = it; promoError = null; globalError = null },
                    promoOfferName = promoOfferName,
                    onPromoOfferNameChange = { promoOfferName = it; promoError = null; globalError = null },
                    promoVoucherCode = promoVoucherCode,
                    onPromoVoucherCodeChange = { promoVoucherCode = it; promoError = null; globalError = null },
                    promoDiscountType = promoDiscountType,
                    onPromoDiscountTypeChange = { promoDiscountType = it; promoError = null },
                    promoDiscountValueText = promoDiscountValueText,
                    onPromoDiscountValueChange = { promoDiscountValueText = it; promoError = null },
                    promoBuyQtyText = promoBuyQtyText,
                    onPromoBuyQtyChange = { promoBuyQtyText = it; promoError = null },
                    promoGetQtyText = promoGetQtyText,
                    onPromoGetQtyChange = { promoGetQtyText = it; promoError = null },
                    promoMinQtyText = promoMinQtyText,
                    onPromoMinQtyChange = { promoMinQtyText = it; promoError = null },
                    promoStartDate = promoStartDate,
                    onPromoStartDateChange = { promoStartDate = it; promoError = null },
                    promoEndDate = promoEndDate,
                    onPromoEndDateChange = { promoEndDate = it; promoError = null },
                    promoAutoApply = promoAutoApply,
                    onPromoAutoApplyChange = { promoAutoApply = it },
                    promoError = promoError,
                    expiryTrackingEnabled = expiryTrackingEnabled,
                    onExpiryTrackingEnabledChange = { expiryTrackingEnabled = it },
                    shelfLifeValueText = shelfLifeValueText,
                    onShelfLifeValueChange = { shelfLifeValueText = it },
                    shelfLifeUnit = shelfLifeUnit,
                    onShelfLifeUnitChange = { shelfLifeUnit = it },
                    batchNo = batchNo,
                    onBatchNoChange = { batchNo = it },
                    expiryDate = expiryDate,
                    onExpiryDateChange = { expiryDate = it },
                    hasWarranty = hasWarranty,
                    onHasWarrantyChange = { hasWarranty = it },
                    warrantyPeriodText = warrantyPeriodText,
                    onWarrantyPeriodChange = { warrantyPeriodText = it },
                    warrantyUnit = warrantyUnit,
                    onWarrantyUnitChange = { warrantyUnit = it },
                    warrantyTerms = warrantyTerms,
                    onWarrantyTermsChange = { warrantyTerms = it },
                    description = description,
                    onDescriptionChange = { description = it }
                )
            }
        }

        // Compact Fixed Bottom Action Bar (NO duplicate navigationBarsPadding — parent Scaffold owns system insets)
        HorizontalDivider(color = ModernBorder, thickness = 0.8.dp)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color.White,
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        if (hasUnsavedChanges) showDiscardDialog = true else onCancel()
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ModernFieldBorder),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                    modifier = Modifier
                        .weight(0.36f)
                        .height(46.dp)
                        .testTag("product_form_cancel_button")
                ) {
                    Text(
                        text = "Cancel",
                        color = ModernTitle,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp
                    )
                }
                Button(
                    onClick = { triggerSave() },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ModernCharcoal,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(0.64f)
                        .height(46.dp)
                        .testTag("product_form_save_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(17.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = if (initialProduct != null) "Update Product" else "Save Product",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp
                    )
                }
            }
        }
    }

    // Inline Create Category Dialog (preserves unsaved form draft)
    if (showNewCategoryDialog) {
        InlineCreateNameDialog(
            title = "New Category",
            label = "Category Name",
            onDismiss = { showNewCategoryDialog = false },
            onConfirm = { catName ->
                onCreateCategory(catName) { res ->
                    res.onSuccess { created ->
                        selectedParentCategoryId = created.id
                        selectedParentCategoryName = created.name
                        selectedSubcategoryId = ""
                        selectedSubcategoryName = ""
                        showNewCategoryDialog = false
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Could not create category", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    // Inline Create Subcategory Dialog
    if (showNewSubcategoryDialog) {
        InlineCreateNameDialog(
            title = "New Subcategory",
            label = "Subcategory under $selectedParentCategoryName",
            onDismiss = { showNewSubcategoryDialog = false },
            onConfirm = { subName ->
                onCreateSubcategory(selectedParentCategoryId, subName) { res ->
                    res.onSuccess { created ->
                        selectedSubcategoryId = created.id
                        selectedSubcategoryName = created.name
                        showNewSubcategoryDialog = false
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Could not create subcategory", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    // Barcode Scanner Modal (preserved untouched)
    if (showBarcodeScannerModal) {
        BarcodeScannerModal(
            availableProducts = emptyList(),
            mode = com.example.ui.components.BarcodeScannerMode.CAPTURE_ONLY,
            onBarcodeScanned = { scannedCode ->
                barcode = scannedCode
                showBarcodeScannerModal = false
            },
            onDismiss = { showBarcodeScannerModal = false }
        )
    }

    // Photo Picker Modal Sheet (preserved)
    if (showAddPhotoSheet) {
        AddPhotoModalSheet(
            onTakePhoto = {
                showAddPhotoSheet = false
                val hasPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (hasPermission) {
                    try {
                        val (_, uri) = ImageStorageManager.createTempCameraCaptureUri(context)
                        pendingCameraUri = uri
                        cameraLauncher.launch(uri)
                    } catch (e: Exception) {
                        Toast.makeText(context, "Camera error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onChooseFromGallery = {
                showAddPhotoSheet = false
                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onDismiss = { showAddPhotoSheet = false }
        )
    }

    // Unsaved Changes Confirmation Dialog
    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = Color.White,
            title = { Text("Discard Changes?", fontWeight = FontWeight.Bold) },
            text = { Text("You have unsaved product changes. Are you sure you want to leave?") },
            confirmButton = {
                TextButton(
                    onClick = { showDiscardDialog = false; onCancel() },
                    colors = ButtonDefaults.textButtonColors(contentColor = ModernDanger)
                ) {
                    Text("Discard", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Continue Editing")
                }
            }
        )
    }
}

@Composable
private fun InlineCreateNameDialog(
    title: String,
    label: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inline_create_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { if (input.isNotBlank()) onConfirm(input.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = ModernCharcoal)
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPhotoModalSheet(
    onTakePhoto: () -> Unit,
    onChooseFromGallery: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("add_photo_bottom_sheet"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Add Photo",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = DarkText,
                modifier = Modifier.padding(bottom = 6.dp)
            )

            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onTakePhoto() }
                    .testTag("take_photo_camera_option"),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color(0xFFF8FAFC)),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CameraAlt,
                        contentDescription = null,
                        tint = BrandIndigo,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Take Photo (Camera)",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = DarkText
                    )
                }
            }

            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onChooseFromGallery() }
                    .testTag("choose_from_gallery_option"),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color(0xFFF8FAFC)),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        tint = BrandIndigo,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Choose from Gallery",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = DarkText
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("cancel_add_photo_button"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFFCBD5E1))
            ) {
                Text(
                    text = "Cancel",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = DarkText
                )
            }
        }
    }
}
