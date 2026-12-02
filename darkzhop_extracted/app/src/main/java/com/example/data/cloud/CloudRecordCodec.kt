package com.example.data.cloud

import com.example.data.model.CashDrawerMovementEntity
import com.example.data.model.CashSessionEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.CreditDebitNoteEntity
import com.example.data.model.CustomerEntity
import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.ExpensePaymentEntity
import com.example.data.model.ExpenseSubcategoryEntity
import com.example.data.model.ExpenseVendorEntity
import com.example.data.model.InventoryMovementEntity
import com.example.data.model.LoyaltySettingsEntity
import com.example.data.model.LoyaltyTransactionEntity
import com.example.data.model.ProductEntity
import com.example.data.model.ProductInventoryLotEntity
import com.example.data.model.ProductPromotionEntity
import com.example.data.model.ProductVariantEntity
import com.example.data.model.PurchaseEntity
import com.example.data.model.RawMaterialEntity
import com.example.data.model.RefundRecordEntity
import com.example.data.model.SaleEntity
import com.example.data.model.SaleItemEntity
import com.example.data.model.SalesReturnEntity
import com.example.data.model.SalesReturnItemEntity
import com.example.data.model.StaffAttendanceEntity
import com.example.data.model.StaffEntity
import com.example.data.model.StaffPayrollEntity
import com.example.data.model.StoreSettingsEntity
import com.example.data.model.VendorCreditTransactionEntity
import com.example.data.model.WholesalePriceTierEntity
import com.example.data.repository.DynamicCostingEngine
import com.example.data.repository.PricingPolicyMode
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Pure deterministic JSON codec & canonical ID mapper for Mark OS multi-device synchronization.
 *
 * Guarantees:
 * - Zero base64 / `data:image/` blobs or local `content://` / `file://` URIs leave the device.
 * - Device-local hardware & UI settings (printer, paper width, cash drawer kick, language, sound,
 *   onboarding/tutorial flags) are strictly preserved locally and excluded from remote overwrites.
 * - Topological ordering ensures parent entities (`CATEGORY`, `PRODUCT`, `PRODUCT_VARIANT`, etc.)
 *   are committed locally before child references resolve local auto-increment IDs.
 */
object CloudRecordCodec {

    const val SCHEMA_VERSION: Long = 1L

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun sanitizeIdSegment(raw: String, maxLen: Int = 64): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
        return cleaned.take(maxLen).ifBlank { "id" }
    }

    /**
     * Resolves a canonical Firestore `/records/{recordId}` document ID.
     * Natural-key entities use deterministic IDs so two offline devices editing settings/categories/customers
     * converge cleanly; auto-increment Room entities preserve their mapped ID or generate a collision-free global ID.
     */
    fun resolveCanonicalId(
        entityType: CloudRecordEntityType,
        localRecordKey: String,
        existingCanonicalId: String?,
        deviceId: String
    ): String {
        if (!existingCanonicalId.isNullOrBlank() && CloudPaths.isValidDocumentId(existingCanonicalId)) {
            return existingCanonicalId
        }
        val safeKey = sanitizeIdSegment(localRecordKey, 72)
        val devShort = CloudDeviceIdentity.shortPrefix(deviceId)
        val rawId = when (entityType) {
            CloudRecordEntityType.SETTINGS -> "SETTINGS_1"
            CloudRecordEntityType.LOYALTY_SETTINGS -> "LOYALTY_SETTINGS_1"
            CloudRecordEntityType.CATEGORY -> "CAT_$safeKey"
            CloudRecordEntityType.CUSTOMER -> "CUST_$safeKey"
            CloudRecordEntityType.RAW_MATERIAL -> "RM_$safeKey"
            CloudRecordEntityType.STAFF -> "STAFF_$safeKey"
            CloudRecordEntityType.EXPENSE_VENDOR -> "EVEND_$safeKey"
            CloudRecordEntityType.EXPENSE_SUBCATEGORY -> "ESUB_$safeKey"
            CloudRecordEntityType.PRODUCT -> "PROD_${devShort}_${safeKey}_${randomSuffix6()}"
            CloudRecordEntityType.PRODUCT_VARIANT -> "VAR_${devShort}_${safeKey}_${randomSuffix6()}"
            CloudRecordEntityType.WHOLESALE_TIER -> "WTIER_${devShort}_${safeKey}_${randomSuffix6()}"
            CloudRecordEntityType.PRODUCT_LOT -> "LOT_${devShort}_${safeKey}_${randomSuffix6()}"
            CloudRecordEntityType.PRODUCT_PROMOTION -> "PROMO_${devShort}_${safeKey}_${randomSuffix6()}"
            CloudRecordEntityType.SALE -> "SALE_${devShort}_${safeKey}_${randomSuffix6()}"
            CloudRecordEntityType.CUSTOMER_PAYMENT -> "CPAY_${devShort}_${safeKey}_${randomSuffix6()}"
            CloudRecordEntityType.SALES_RETURN -> "SRET_${devShort}_${safeKey}_${randomSuffix6()}"
            CloudRecordEntityType.REFUND_RECORD -> "REF_${devShort}_${safeKey}_${randomSuffix6()}"
            CloudRecordEntityType.EXPENSE -> "EXP_${devShort}_${safeKey}_${randomSuffix6()}"
            CloudRecordEntityType.EXPENSE_PAYMENT -> "EPAY_${devShort}_${safeKey}_${randomSuffix6()}"
            CloudRecordEntityType.VENDOR_CREDIT -> "VCRED_${devShort}_${safeKey}_${randomSuffix6()}"
            CloudRecordEntityType.PURCHASE -> "PUR_${devShort}_${safeKey}_${randomSuffix6()}"
            CloudRecordEntityType.CREDIT_DEBIT_NOTE -> "CDN_${devShort}_${safeKey}_${randomSuffix6()}"
            CloudRecordEntityType.INVENTORY_MOVEMENT -> "IMOV_${devShort}_${safeKey}_${randomSuffix6()}"
            CloudRecordEntityType.STAFF_ATTENDANCE -> "ATT_${devShort}_${safeKey}_${randomSuffix6()}"
            CloudRecordEntityType.STAFF_PAYROLL -> "PAYR_${devShort}_${safeKey}_${randomSuffix6()}"
            CloudRecordEntityType.CASH_SESSION -> "CSES_${devShort}_${safeKey}_${randomSuffix6()}"
            CloudRecordEntityType.CASH_MOVEMENT -> "CMOV_${devShort}_${safeKey}_${randomSuffix6()}"
            CloudRecordEntityType.LOYALTY_TRANSACTION -> "LOYTX_${devShort}_${safeKey}_${randomSuffix6()}"
        }
        return rawId.take(128)
    }

    private fun randomSuffix6(): String =
        UUID.randomUUID().toString().replace("-", "").take(6)

    /**
     * Strips inline data URIs and device-private file/content URIs before cloud serialization.
     */
    fun sanitizeCloudImageUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        val lower = trimmed.lowercase()
        if (lower.startsWith("data:image/") ||
            lower.startsWith("content://") ||
            lower.startsWith("file://") ||
            lower.startsWith("/data/") ||
            lower.startsWith("/storage/")
        ) {
            return ""
        }
        return if (lower.startsWith("https://") || lower.startsWith("http://")) {
            trimmed.take(500)
        } else {
            ""
        }
    }

    fun dependencyApplyPriority(record: CloudOutletRecord): Int {
        val type = CloudRecordEntityType.parseOrDefault(record.entityType)
        return when (type) {
            CloudRecordEntityType.SETTINGS,
            CloudRecordEntityType.LOYALTY_SETTINGS -> 10
            CloudRecordEntityType.CATEGORY -> {
                val hasParent = runCatching {
                    val parentId = JSONObject(record.payloadJson.orEmpty()).optString("parentCategoryId", "")
                    parentId.isNotBlank()
                }.getOrDefault(false)
                if (hasParent) 25 else 20
            }
            CloudRecordEntityType.CUSTOMER -> 30
            CloudRecordEntityType.EXPENSE_VENDOR -> 31
            CloudRecordEntityType.EXPENSE_SUBCATEGORY -> 32
            CloudRecordEntityType.RAW_MATERIAL -> 35
            CloudRecordEntityType.STAFF -> 36
            CloudRecordEntityType.PRODUCT -> 40
            CloudRecordEntityType.PRODUCT_VARIANT -> 50
            CloudRecordEntityType.WHOLESALE_TIER,
            CloudRecordEntityType.PRODUCT_LOT,
            CloudRecordEntityType.PRODUCT_PROMOTION -> 60
            CloudRecordEntityType.PURCHASE,
            CloudRecordEntityType.EXPENSE,
            CloudRecordEntityType.CASH_SESSION -> 70
            CloudRecordEntityType.SALE -> 80
            CloudRecordEntityType.SALES_RETURN,
            CloudRecordEntityType.REFUND_RECORD,
            CloudRecordEntityType.CUSTOMER_PAYMENT,
            CloudRecordEntityType.EXPENSE_PAYMENT,
            CloudRecordEntityType.VENDOR_CREDIT,
            CloudRecordEntityType.CREDIT_DEBIT_NOTE,
            CloudRecordEntityType.INVENTORY_MOVEMENT,
            CloudRecordEntityType.STAFF_ATTENDANCE,
            CloudRecordEntityType.STAFF_PAYROLL,
            CloudRecordEntityType.CASH_MOVEMENT,
            CloudRecordEntityType.LOYALTY_TRANSACTION -> 90
            null -> 99
        }
    }

    // =========================================================================
    // PHASE 5A: BUSINESS / STORE SETTINGS (LOCAL HARDWARE FIELDS EXCLUDED)
    // =========================================================================

    fun encodeStoreSettings(settings: StoreSettingsEntity): String = JSONObject().apply {
        put("id", 1)
        put("storeName", settings.storeName)
        put("storeAddress", settings.storeAddress)
        put("storePhone", settings.storePhone)
        put("storeEmail", settings.storeEmail)
        put("taxId", settings.taxId)
        put("currencySymbol", settings.currencySymbol)
        put("defaultTaxRate", settings.defaultTaxRate)
        put("receiptHeader", settings.receiptHeader)
        put("receiptFooter", settings.receiptFooter)
        put("cashierName", settings.cashierName)
        put("trackProductStock", settings.trackProductStock)
        put("enableRawMaterial", settings.enableRawMaterial)
        put("lowStockThreshold", settings.lowStockThreshold)
        put("lowStockAlertEnabled", settings.lowStockAlertEnabled)
        put("orderManagementEnabled", settings.orderManagementEnabled)
        put("defaultFirstSlotName", settings.defaultFirstSlotName)
        put("slotBehaviourAfterBilling", settings.slotBehaviourAfterBilling)
        put("allowRenamingSlots", settings.allowRenamingSlots)
        put("allowDeleteSlot", settings.allowDeleteSlot)
        put("lockSlotsByDefault", settings.lockSlotsByDefault)
        put("autoApplyVendorCredit", settings.autoApplyVendorCredit)
        put("pricingPolicyMode", settings.pricingPolicyMode)
        put("defaultMarkupPercent", settings.defaultMarkupPercent)
        put("defaultTargetMarginPercent", settings.defaultTargetMarginPercent)
        put("minMarginPercent", settings.minMarginPercent)
        put("roundingIncrement", settings.roundingIncrement)
        put("enableProductPhoto", settings.enableProductPhoto)
        put("enableBrand", settings.enableBrand)
        put("enableBarcodeIdentification", settings.enableBarcodeIdentification)
        put("enableFavoritesQuickAccess", settings.enableFavoritesQuickAccess)
        put("enableMultipleVariants", settings.enableMultipleVariants)
        put("enableSubcategories", settings.enableSubcategories)
        put("enableMrp", settings.enableMrp)
        put("enableWholesalePricing", settings.enableWholesalePricing)
        put("enableTaxCompliance", settings.enableTaxCompliance)
        put("enableMinMaxStock", settings.enableMinMaxStock)
        put("allowOutOfStockBilling", settings.allowOutOfStockBilling)
        put("enableExpiryTracking", settings.enableExpiryTracking)
        put("enableWarranty", settings.enableWarranty)
        put("enableCashierQuickAdd", settings.enableCashierQuickAdd)
        put("enablePromotionsOffers", settings.enablePromotionsOffers)
    }.toString()

    fun mergeRemoteStoreSettings(json: String, existingLocal: StoreSettingsEntity?): StoreSettingsEntity {
        val obj = JSONObject(json)
        val base = existingLocal ?: StoreSettingsEntity(id = 1)
        return base.copy(
            id = 1,
            storeName = obj.optString("storeName", base.storeName),
            storeAddress = obj.optString("storeAddress", base.storeAddress),
            storePhone = obj.optString("storePhone", base.storePhone),
            storeEmail = obj.optString("storeEmail", base.storeEmail),
            taxId = obj.optString("taxId", base.taxId),
            currencySymbol = obj.optString("currencySymbol", base.currencySymbol),
            defaultTaxRate = obj.optDouble("defaultTaxRate", base.defaultTaxRate),
            receiptHeader = obj.optString("receiptHeader", base.receiptHeader),
            receiptFooter = obj.optString("receiptFooter", base.receiptFooter),
            cashierName = obj.optString("cashierName", base.cashierName),
            trackProductStock = obj.optBoolean("trackProductStock", base.trackProductStock),
            enableRawMaterial = obj.optBoolean("enableRawMaterial", base.enableRawMaterial),
            lowStockThreshold = obj.optInt("lowStockThreshold", base.lowStockThreshold),
            lowStockAlertEnabled = obj.optBoolean("lowStockAlertEnabled", base.lowStockAlertEnabled),
            orderManagementEnabled = obj.optBoolean("orderManagementEnabled", base.orderManagementEnabled),
            defaultFirstSlotName = obj.optString("defaultFirstSlotName", base.defaultFirstSlotName),
            slotBehaviourAfterBilling = obj.optString("slotBehaviourAfterBilling", base.slotBehaviourAfterBilling),
            allowRenamingSlots = obj.optBoolean("allowRenamingSlots", base.allowRenamingSlots),
            allowDeleteSlot = obj.optBoolean("allowDeleteSlot", base.allowDeleteSlot),
            lockSlotsByDefault = obj.optBoolean("lockSlotsByDefault", base.lockSlotsByDefault),
            autoApplyVendorCredit = obj.optBoolean("autoApplyVendorCredit", base.autoApplyVendorCredit),
            pricingPolicyMode = obj.optString("pricingPolicyMode", base.pricingPolicyMode),
            defaultMarkupPercent = obj.optDouble("defaultMarkupPercent", base.defaultMarkupPercent),
            defaultTargetMarginPercent = obj.optDouble("defaultTargetMarginPercent", base.defaultTargetMarginPercent),
            minMarginPercent = obj.optDouble("minMarginPercent", base.minMarginPercent),
            roundingIncrement = obj.optDouble("roundingIncrement", base.roundingIncrement),
            enableProductPhoto = obj.optBoolean("enableProductPhoto", base.enableProductPhoto),
            enableBrand = obj.optBoolean("enableBrand", base.enableBrand),
            enableBarcodeIdentification = obj.optBoolean("enableBarcodeIdentification", base.enableBarcodeIdentification),
            enableFavoritesQuickAccess = obj.optBoolean("enableFavoritesQuickAccess", base.enableFavoritesQuickAccess),
            enableMultipleVariants = obj.optBoolean("enableMultipleVariants", base.enableMultipleVariants),
            enableSubcategories = obj.optBoolean("enableSubcategories", base.enableSubcategories),
            enableMrp = obj.optBoolean("enableMrp", base.enableMrp),
            enableWholesalePricing = obj.optBoolean("enableWholesalePricing", base.enableWholesalePricing),
            enableTaxCompliance = obj.optBoolean("enableTaxCompliance", base.enableTaxCompliance),
            enableMinMaxStock = obj.optBoolean("enableMinMaxStock", base.enableMinMaxStock),
            allowOutOfStockBilling = obj.optBoolean("allowOutOfStockBilling", base.allowOutOfStockBilling),
            enableExpiryTracking = obj.optBoolean("enableExpiryTracking", base.enableExpiryTracking),
            enableWarranty = obj.optBoolean("enableWarranty", base.enableWarranty),
            enableCashierQuickAdd = obj.optBoolean("enableCashierQuickAdd", base.enableCashierQuickAdd),
            enablePromotionsOffers = obj.optBoolean("enablePromotionsOffers", base.enablePromotionsOffers)
        )
    }

    // =========================================================================
    // PHASE 5B: CATEGORIES & SUBCATEGORIES
    // =========================================================================

    fun encodeCategory(category: CategoryEntity): String = JSONObject().apply {
        put("id", category.id)
        put("name", category.name)
        put("sortOrder", category.sortOrder)
        put("colorHex", category.colorHex)
        put("iconName", category.iconName)
        put("isSystem", category.isSystem)
        if (category.parentCategoryId != null) {
            put("parentCategoryId", category.parentCategoryId)
        } else {
            put("parentCategoryId", JSONObject.NULL)
        }
    }.toString()

    fun decodeCategory(json: String): CategoryEntity {
        val obj = JSONObject(json)
        val rawParent = if (obj.isNull("parentCategoryId")) null else obj.optString("parentCategoryId", "")
            .takeIf { it.isNotBlank() }
        return CategoryEntity(
            id = obj.getString("id"),
            name = obj.getString("name"),
            sortOrder = obj.optInt("sortOrder", 0),
            colorHex = obj.optString("colorHex", "#4F46E5"),
            iconName = obj.optString("iconName", "category"),
            isSystem = obj.optBoolean("isSystem", false),
            parentCategoryId = rawParent
        )
    }

    // =========================================================================
    // PHASE 5C: PRODUCT CATALOGUE, VARIANTS, WHOLESALE TIERS, LOTS, PROMOTIONS
    // =========================================================================

    fun encodeProduct(product: ProductEntity): String = JSONObject().apply {
        put("localId", product.id)
        put("sku", product.sku)
        put("barcode", product.barcode)
        put("name", product.name)
        put("category", product.category)
        put("sellingPrice", product.sellingPrice)
        put("purchasePrice", product.purchasePrice)
        put("taxPercentage", product.taxPercentage)
        put("stockQuantity", product.stockQuantity)
        put("minimumStock", product.minimumStock)
        put("unit", product.unit)
        put("isActive", product.isActive)
        put("colorHex", product.colorHex)
        put("iconName", product.iconName)
        put("description", product.description)
        put("brand", product.brand)
        put("hsnCode", product.hsnCode)
        put("expiryDate", product.expiryDate)
        put("batchNo", product.batchNo)
        put("isPriceInclusiveTax", product.isPriceInclusiveTax)
        put("imageUrl", sanitizeCloudImageUrl(product.imageUrl))
        put("isFavorite", product.isFavorite)
        put("isArchived", product.isArchived)
        put("useRawMaterials", product.useRawMaterials)
        put("rawMaterialsJson", product.rawMaterialsJson)
        put("inventoryStrategy", product.inventoryStrategy)
        put("createdAt", product.createdAt)
        put("averageCostPrice", product.averageCostPrice)
        put("categoryId", product.categoryId)
        put("subcategoryId", product.subcategoryId)
        put("subcategoryName", product.subcategoryName)
        put("productCode", product.productCode)
        put("mrp", product.mrp)
        put("unitValue", product.unitValue)
        put("maxStock", product.maxStock)
        put("trackInventory", product.trackInventory)
        put("allowOutOfStockSale", product.allowOutOfStockSale)
        put("hasVariants", product.hasVariants)
        put("wholesaleEnabled", product.wholesaleEnabled)
        put("expiryTrackingEnabled", product.expiryTrackingEnabled)
        put("shelfLifeValue", product.shelfLifeValue)
        put("shelfLifeUnit", product.shelfLifeUnit)
        put("hasWarranty", product.hasWarranty)
        put("warrantyPeriod", product.warrantyPeriod)
        put("warrantyUnit", product.warrantyUnit)
        put("warrantyTerms", product.warrantyTerms)
    }.toString()

    fun decodeProduct(
        json: String,
        targetLocalId: Long,
        existingLocalProduct: ProductEntity?
    ): ProductEntity {
        val obj = JSONObject(json)
        val remoteImageUrl = sanitizeCloudImageUrl(obj.optString("imageUrl", ""))
        val preservedImageUrl = remoteImageUrl.ifBlank { existingLocalProduct?.imageUrl ?: "" }
        return ProductEntity(
            id = targetLocalId,
            sku = obj.optString("sku", ""),
            barcode = obj.optString("barcode", ""),
            name = obj.getString("name"),
            category = obj.optString("category", "General"),
            sellingPrice = obj.optDouble("sellingPrice", 0.0),
            purchasePrice = obj.optDouble("purchasePrice", 0.0),
            taxPercentage = obj.optDouble("taxPercentage", 0.0),
            stockQuantity = obj.optInt("stockQuantity", 0),
            minimumStock = obj.optInt("minimumStock", 5),
            unit = obj.optString("unit", "pcs"),
            isActive = obj.optBoolean("isActive", true),
            colorHex = obj.optString("colorHex", "#2563EB"),
            iconName = obj.optString("iconName", "category"),
            description = obj.optString("description", ""),
            brand = obj.optString("brand", ""),
            hsnCode = obj.optString("hsnCode", ""),
            expiryDate = obj.optString("expiryDate", ""),
            batchNo = obj.optString("batchNo", ""),
            isPriceInclusiveTax = obj.optBoolean("isPriceInclusiveTax", true),
            imageUrl = preservedImageUrl,
            isFavorite = obj.optBoolean("isFavorite", false),
            isArchived = obj.optBoolean("isArchived", false),
            useRawMaterials = obj.optBoolean("useRawMaterials", false),
            rawMaterialsJson = obj.optString("rawMaterialsJson", ""),
            inventoryStrategy = obj.optString("inventoryStrategy", "MANUAL"),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            averageCostPrice = obj.optDouble("averageCostPrice", 0.0),
            categoryId = obj.optString("categoryId", ""),
            subcategoryId = obj.optString("subcategoryId", ""),
            subcategoryName = obj.optString("subcategoryName", ""),
            productCode = obj.optString("productCode", ""),
            mrp = obj.optDouble("mrp", 0.0),
            unitValue = obj.optDouble("unitValue", 1.0),
            maxStock = obj.optInt("maxStock", 0),
            trackInventory = obj.optBoolean("trackInventory", true),
            allowOutOfStockSale = obj.optBoolean("allowOutOfStockSale", false),
            hasVariants = obj.optBoolean("hasVariants", false),
            wholesaleEnabled = obj.optBoolean("wholesaleEnabled", false),
            expiryTrackingEnabled = obj.optBoolean("expiryTrackingEnabled", false),
            shelfLifeValue = obj.optInt("shelfLifeValue", 0),
            shelfLifeUnit = obj.optString("shelfLifeUnit", "MONTHS"),
            hasWarranty = obj.optBoolean("hasWarranty", false),
            warrantyPeriod = obj.optInt("warrantyPeriod", 0),
            warrantyUnit = obj.optString("warrantyUnit", "MONTHS"),
            warrantyTerms = obj.optString("warrantyTerms", "")
        )
    }

    fun encodeProductVariant(
        variant: ProductVariantEntity,
        productCanonicalId: String
    ): String = JSONObject().apply {
        put("localId", variant.id)
        put("localProductId", variant.productId)
        put("productCanonicalId", productCanonicalId)
        put("variantName", variant.variantName)
        put("attributesJson", variant.attributesJson)
        put("sku", variant.sku)
        put("barcode", variant.barcode)
        put("sellingPrice", variant.sellingPrice)
        put("costPrice", variant.costPrice)
        put("averageCostPrice", variant.averageCostPrice)
        put("mrp", variant.mrp)
        put("unitValue", variant.unitValue)
        put("unit", variant.unit)
        put("taxPercentage", variant.taxPercentage)
        put("hsnCode", variant.hsnCode)
        put("trackInventory", variant.trackInventory)
        put("stockQuantity", variant.stockQuantity)
        put("minimumStock", variant.minimumStock)
        put("expiryDate", variant.expiryDate)
        put("batchNo", variant.batchNo)
        put("hasWarranty", variant.hasWarranty)
        put("warrantyPeriod", variant.warrantyPeriod)
        put("warrantyUnit", variant.warrantyUnit)
        put("warrantyTerms", variant.warrantyTerms)
        put("isActive", variant.isActive)
        put("createdAt", variant.createdAt)
    }.toString()

    fun decodeProductVariant(
        json: String,
        targetLocalId: Long,
        resolvedLocalProductId: Long
    ): ProductVariantEntity {
        val obj = JSONObject(json)
        return ProductVariantEntity(
            id = targetLocalId,
            productId = resolvedLocalProductId,
            variantName = obj.getString("variantName"),
            attributesJson = obj.optString("attributesJson", ""),
            sku = obj.optString("sku", ""),
            barcode = obj.optString("barcode", ""),
            sellingPrice = obj.optDouble("sellingPrice", 0.0),
            costPrice = obj.optDouble("costPrice", 0.0),
            averageCostPrice = obj.optDouble("averageCostPrice", 0.0),
            mrp = obj.optDouble("mrp", 0.0),
            unitValue = obj.optDouble("unitValue", 1.0),
            unit = obj.optString("unit", "pcs"),
            taxPercentage = obj.optDouble("taxPercentage", 0.0),
            hsnCode = obj.optString("hsnCode", ""),
            trackInventory = obj.optBoolean("trackInventory", true),
            stockQuantity = obj.optInt("stockQuantity", 0),
            minimumStock = obj.optInt("minimumStock", 5),
            expiryDate = obj.optString("expiryDate", ""),
            batchNo = obj.optString("batchNo", ""),
            hasWarranty = obj.optBoolean("hasWarranty", false),
            warrantyPeriod = obj.optInt("warrantyPeriod", 0),
            warrantyUnit = obj.optString("warrantyUnit", "MONTHS"),
            warrantyTerms = obj.optString("warrantyTerms", ""),
            isActive = obj.optBoolean("isActive", true),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
        )
    }

    fun encodeWholesaleTier(
        tier: WholesalePriceTierEntity,
        productCanonicalId: String,
        variantCanonicalId: String?
    ): String = JSONObject().apply {
        put("localId", tier.id)
        put("localProductId", tier.productId)
        put("localVariantId", tier.variantId)
        put("productCanonicalId", productCanonicalId)
        put("variantCanonicalId", variantCanonicalId ?: "")
        put("tierName", tier.tierName)
        put("customerId", tier.customerId)
        put("customerNameSnapshot", tier.customerNameSnapshot)
        put("minQuantity", tier.minQuantity)
        put("pricePerUnit", tier.pricePerUnit)
        put("isActive", tier.isActive)
        put("createdAt", tier.createdAt)
    }.toString()

    fun decodeWholesaleTier(
        json: String,
        targetLocalId: Long,
        resolvedLocalProductId: Long,
        resolvedLocalVariantId: Long
    ): WholesalePriceTierEntity {
        val obj = JSONObject(json)
        return WholesalePriceTierEntity(
            id = targetLocalId,
            productId = resolvedLocalProductId,
            variantId = resolvedLocalVariantId,
            tierName = obj.optString("tierName", ""),
            customerId = obj.optString("customerId", ""),
            customerNameSnapshot = obj.optString("customerNameSnapshot", ""),
            minQuantity = obj.optInt("minQuantity", 1),
            pricePerUnit = obj.optDouble("pricePerUnit", 0.0),
            isActive = obj.optBoolean("isActive", true),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
        )
    }

    fun encodeProductLot(
        lot: ProductInventoryLotEntity,
        productCanonicalId: String,
        variantCanonicalId: String?
    ): String = JSONObject().apply {
        put("localId", lot.id)
        put("localProductId", lot.productId)
        put("localVariantId", lot.variantId)
        put("productCanonicalId", productCanonicalId)
        put("variantCanonicalId", variantCanonicalId ?: "")
        put("batchNo", lot.batchNo)
        put("expiryDate", lot.expiryDate)
        put("quantityRemaining", lot.quantityRemaining)
        put("unitCost", lot.unitCost)
        put("isQuarantined", lot.isQuarantined)
        put("createdAt", lot.createdAt)
    }.toString()

    fun decodeProductLot(
        json: String,
        targetLocalId: Long,
        resolvedLocalProductId: Long,
        resolvedLocalVariantId: Long
    ): ProductInventoryLotEntity {
        val obj = JSONObject(json)
        return ProductInventoryLotEntity(
            id = targetLocalId,
            productId = resolvedLocalProductId,
            variantId = resolvedLocalVariantId,
            batchNo = obj.optString("batchNo", ""),
            expiryDate = obj.optString("expiryDate", ""),
            quantityRemaining = obj.optInt("quantityRemaining", 0),
            unitCost = obj.optDouble("unitCost", 0.0),
            isQuarantined = obj.optBoolean("isQuarantined", false),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
        )
    }

    fun encodeProductPromotion(
        promo: ProductPromotionEntity,
        productCanonicalId: String
    ): String = JSONObject().apply {
        put("localId", promo.id)
        put("localProductId", promo.productId)
        put("productCanonicalId", productCanonicalId)
        put("promotionType", promo.promotionType)
        put("offerName", promo.offerName)
        put("voucherCode", promo.voucherCode)
        put("discountType", promo.discountType)
        put("discountValue", promo.discountValue)
        put("buyQuantity", promo.buyQuantity)
        put("getQuantity", promo.getQuantity)
        put("minQuantity", promo.minQuantity)
        put("startDate", promo.startDate)
        put("endDate", promo.endDate)
        put("autoApply", promo.autoApply)
        put("isActive", promo.isActive)
        put("createdAt", promo.createdAt)
    }.toString()

    fun decodeProductPromotion(
        json: String,
        targetLocalId: Long,
        resolvedLocalProductId: Long
    ): ProductPromotionEntity {
        val obj = JSONObject(json)
        return ProductPromotionEntity(
            id = targetLocalId,
            productId = resolvedLocalProductId,
            promotionType = obj.optString("promotionType", "DISCOUNT"),
            offerName = obj.optString("offerName", ""),
            voucherCode = obj.optString("voucherCode", ""),
            discountType = obj.optString("discountType", "PERCENT"),
            discountValue = obj.optDouble("discountValue", 0.0),
            buyQuantity = obj.optInt("buyQuantity", 1),
            getQuantity = obj.optInt("getQuantity", 1),
            minQuantity = obj.optInt("minQuantity", 1),
            startDate = obj.optString("startDate", ""),
            endDate = obj.optString("endDate", ""),
            autoApply = obj.optBoolean("autoApply", true),
            isActive = obj.optBoolean("isActive", true),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
        )
    }

    // =========================================================================
    // PHASE 5D: CUSTOMERS
    // =========================================================================

    fun encodeCustomer(customer: CustomerEntity): String = JSONObject().apply {
        put("id", customer.id)
        put("name", customer.name)
        put("phone", customer.phone)
        put("email", customer.email)
        put("address", customer.address)
        put("createdAt", customer.createdAt)
        put("loyaltyEnrolled", customer.loyaltyEnrolled)
        put("availablePoints", customer.availablePoints)
        put("redeemedPoints", customer.redeemedPoints)
        put("totalVisits", customer.totalVisits)
        put("totalSpend", customer.totalSpend)
        put("notes", customer.notes)
    }.toString()

    fun decodeCustomer(json: String): CustomerEntity {
        val obj = JSONObject(json)
        return CustomerEntity(
            id = obj.getString("id"),
            name = obj.getString("name"),
            phone = obj.optString("phone", ""),
            email = obj.optString("email", ""),
            address = obj.optString("address", ""),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            loyaltyEnrolled = obj.optBoolean("loyaltyEnrolled", true),
            availablePoints = obj.optInt("availablePoints", 0),
            redeemedPoints = obj.optInt("redeemedPoints", 0),
            totalVisits = obj.optInt("totalVisits", 0),
            totalSpend = obj.optDouble("totalSpend", 0.0),
            notes = obj.optString("notes", "")
        )
    }

    // =========================================================================
    // PHASE 6A: RAW MATERIALS
    // =========================================================================

    fun encodeRawMaterial(rm: RawMaterialEntity): String = JSONObject().apply {
        put("id", rm.id)
        put("name", rm.name)
        put("category", rm.category)
        put("currentStock", rm.currentStock)
        put("unit", rm.unit)
        put("minStock", rm.minStock)
        put("unitCost", rm.unitCost)
        put("batchNo", rm.batchNo)
        put("iconType", rm.iconType)
        put("colorHex", rm.colorHex)
        put("supplier", rm.supplier)
        put("notes", rm.notes)
        if (rm.emoji != null) put("emoji", rm.emoji) else put("emoji", JSONObject.NULL)
        put("updatedAt", rm.updatedAt)
    }.toString()

    fun decodeRawMaterial(json: String): RawMaterialEntity {
        val obj = JSONObject(json)
        val rawEmoji = if (obj.isNull("emoji")) null else obj.optString("emoji", "").takeIf { it.isNotBlank() }
        return RawMaterialEntity(
            id = obj.getString("id"),
            name = obj.getString("name"),
            category = obj.optString("category", "Ingredients"),
            currentStock = obj.optDouble("currentStock", 0.0),
            unit = obj.optString("unit", "g"),
            minStock = obj.optDouble("minStock", 500.0),
            unitCost = obj.optDouble("unitCost", 0.0),
            batchNo = obj.optString("batchNo", "RM001"),
            iconType = obj.optString("iconType", "powder"),
            colorHex = obj.optString("colorHex", "#92400E"),
            supplier = obj.optString("supplier", ""),
            notes = obj.optString("notes", ""),
            emoji = rawEmoji,
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
        )
    }

    // =========================================================================
    // PHASE 6B: INVENTORY MOVEMENTS AUDIT LEDGER
    // =========================================================================

    fun encodeInventoryMovement(
        movement: InventoryMovementEntity,
        targetCanonicalId: String? = null
    ): String = JSONObject().apply {
        put("localId", movement.id)
        put("entityId", movement.entityId)
        put("entityType", movement.entityType)
        put("targetCanonicalId", targetCanonicalId ?: "")
        put("entityName", movement.entityName)
        put("movementType", movement.movementType)
        put("quantityBefore", movement.quantityBefore)
        put("quantityChange", movement.quantityChange)
        put("quantityAfter", movement.quantityAfter)
        put("unit", movement.unit)
        put("referenceId", movement.referenceId)
        put("reason", movement.reason)
        put("timestamp", movement.timestamp)
        put("staffName", movement.staffName)
    }.toString()

    fun decodeInventoryMovement(
        json: String,
        resolvedEntityId: String
    ): InventoryMovementEntity {
        val obj = JSONObject(json)
        return InventoryMovementEntity(
            id = 0L,
            entityId = resolvedEntityId.ifBlank { obj.optString("entityId", "") },
            entityType = obj.optString("entityType", "PRODUCT"),
            entityName = obj.optString("entityName", ""),
            movementType = obj.optString("movementType", "MANUAL_ADJUSTMENT"),
            quantityBefore = obj.optDouble("quantityBefore", 0.0),
            quantityChange = obj.optDouble("quantityChange", 0.0),
            quantityAfter = obj.optDouble("quantityAfter", 0.0),
            unit = obj.optString("unit", "pcs"),
            referenceId = obj.optString("referenceId", ""),
            reason = obj.optString("reason", ""),
            timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
            staffName = obj.optString("staffName", "Admin")
        )
    }

    // =========================================================================
    // PHASE 6C: IMMUTABLE SALE SNAPSHOTS & INLINE LINE ITEMS
    // =========================================================================

    data class DecodedSaleSnapshot(
        val operationId: String,
        val sale: SaleEntity,
        val items: List<SaleItemEntity>,
        val itemProductCanonicalIds: List<String>,
        val itemVariantCanonicalIds: List<String>
    )

    fun encodeSaleWithItems(
        sale: SaleEntity,
        items: List<SaleItemEntity>,
        operationId: String,
        productCanonicalById: Map<Long, String> = emptyMap(),
        variantCanonicalById: Map<Long, String> = emptyMap()
    ): String = JSONObject().apply {
        put("operationId", operationId)
        put("localSaleId", sale.id)
        put("receiptNumber", sale.receiptNumber)
        put("timestamp", sale.timestamp)
        put("subtotal", sale.subtotal)
        put("taxRate", sale.taxRate)
        put("taxAmount", sale.taxAmount)
        put("discountAmount", sale.discountAmount)
        put("totalAmount", sale.totalAmount)
        put("totalCost", sale.totalCost)
        put("paymentMethod", sale.paymentMethod)
        put("amountTendered", sale.amountTendered)
        put("changeGiven", sale.changeGiven)
        put("status", sale.status)
        put("customerId", sale.customerId)
        put("customerName", sale.customerName)
        put("customerPhone", sale.customerPhone)
        put("customerNote", sale.customerNote)
        put("cashierName", sale.cashierName)
        put("invoiceNumber", sale.invoiceNumber)
        put("invoiceDate", sale.invoiceDate)
        put("postingDate", sale.postingDate)
        put("financialYear", sale.financialYear)
        put("customerGstin", sale.customerGstin)
        put("customerRegistrationStatus", sale.customerRegistrationStatus)
        put("supplierStateCode", sale.supplierStateCode)
        put("recipientStateCode", sale.recipientStateCode)
        put("placeOfSupplyStateCode", sale.placeOfSupplyStateCode)
        put("supplyType", sale.supplyType)
        put("taxableAmount", sale.taxableAmount)
        put("cgstAmount", sale.cgstAmount)
        put("sgstAmount", sale.sgstAmount)
        put("utgstAmount", sale.utgstAmount)
        put("igstAmount", sale.igstAmount)
        put("cessAmount", sale.cessAmount)
        put("totalTax", sale.totalTax)
        put("invoiceClassification", sale.invoiceClassification)
        put("taxSnapshotVersion", sale.taxSnapshotVersion)
        put("taxDataCompleteness", sale.taxDataCompleteness)
        put("orderType", sale.orderType)
        put("attendeeName", sale.attendeeName)
        put("tableName", sale.tableName)

        val itemsArray = JSONArray()
        items.forEach { item ->
            itemsArray.put(
                JSONObject().apply {
                    put("localItemId", item.id)
                    put("productId", item.productId)
                    put("productCanonicalId", productCanonicalById[item.productId] ?: "")
                    put("productName", item.productName)
                    put("category", item.category)
                    put("quantity", item.quantity)
                    put("unitPrice", item.unitPrice)
                    put("unitCost", item.unitCost)
                    put("totalPrice", item.totalPrice)
                    put("recipeSnapshot", item.recipeSnapshot)
                    put("hsnSac", item.hsnSac)
                    put("uqc", item.uqc)
                    put("gstClassification", item.gstClassification)
                    put("taxRate", item.taxRate)
                    put("pricingMode", item.pricingMode)
                    put("grossValue", item.grossValue)
                    put("itemDiscount", item.itemDiscount)
                    put("taxableAmount", item.taxableAmount)
                    put("cgstAmount", item.cgstAmount)
                    put("sgstAmount", item.sgstAmount)
                    put("utgstAmount", item.utgstAmount)
                    put("igstAmount", item.igstAmount)
                    put("cessAmount", item.cessAmount)
                    put("totalTax", item.totalTax)
                    put("lineTotal", item.lineTotal)
                    put("variantId", item.variantId)
                    put("variantCanonicalId", variantCanonicalById[item.variantId] ?: "")
                    put("variantName", item.variantName)
                    put("pricingRuleApplied", item.pricingRuleApplied)
                    put("warrantySummarySnapshot", item.warrantySummarySnapshot)
                }
            )
        }
        put("items", itemsArray)
    }.toString()

    fun decodeSaleWithItems(
        json: String,
        resolvedProductIdByCanonical: Map<String, Long> = emptyMap(),
        resolvedVariantIdByCanonical: Map<String, Long> = emptyMap()
    ): DecodedSaleSnapshot {
        val obj = JSONObject(json)
        val receipt = obj.getString("receiptNumber")
        val opId = obj.optString("operationId", "").ifBlank { "SALE_OP_${sanitizeIdSegment(receipt, 64)}" }
        val sale = SaleEntity(
            id = 0L,
            receiptNumber = receipt,
            timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
            subtotal = obj.optDouble("subtotal", 0.0),
            taxRate = obj.optDouble("taxRate", 0.0),
            taxAmount = obj.optDouble("taxAmount", 0.0),
            discountAmount = obj.optDouble("discountAmount", 0.0),
            totalAmount = obj.optDouble("totalAmount", 0.0),
            totalCost = obj.optDouble("totalCost", 0.0),
            paymentMethod = obj.optString("paymentMethod", "CASH"),
            amountTendered = obj.optDouble("amountTendered", 0.0),
            changeGiven = obj.optDouble("changeGiven", 0.0),
            status = obj.optString("status", "COMPLETED"),
            customerId = obj.optString("customerId", ""),
            customerName = obj.optString("customerName", ""),
            customerPhone = obj.optString("customerPhone", ""),
            customerNote = obj.optString("customerNote", ""),
            cashierName = obj.optString("cashierName", "Cashier 01"),
            invoiceNumber = obj.optString("invoiceNumber", ""),
            invoiceDate = obj.optLong("invoiceDate", 0L),
            postingDate = obj.optLong("postingDate", 0L),
            financialYear = obj.optString("financialYear", "2026-2027"),
            customerGstin = obj.optString("customerGstin", ""),
            customerRegistrationStatus = obj.optString("customerRegistrationStatus", "UNREGISTERED"),
            supplierStateCode = obj.optString("supplierStateCode", ""),
            recipientStateCode = obj.optString("recipientStateCode", ""),
            placeOfSupplyStateCode = obj.optString("placeOfSupplyStateCode", ""),
            supplyType = obj.optString("supplyType", "INTRASTATE"),
            taxableAmount = obj.optDouble("taxableAmount", 0.0),
            cgstAmount = obj.optDouble("cgstAmount", 0.0),
            sgstAmount = obj.optDouble("sgstAmount", 0.0),
            utgstAmount = obj.optDouble("utgstAmount", 0.0),
            igstAmount = obj.optDouble("igstAmount", 0.0),
            cessAmount = obj.optDouble("cessAmount", 0.0),
            totalTax = obj.optDouble("totalTax", 0.0),
            invoiceClassification = obj.optString("invoiceClassification", "B2C"),
            taxSnapshotVersion = obj.optString("taxSnapshotVersion", "LEGACY"),
            taxDataCompleteness = obj.optString("taxDataCompleteness", "LEGACY"),
            orderType = obj.optString("orderType", ""),
            attendeeName = obj.optString("attendeeName", ""),
            tableName = obj.optString("tableName", "")
        )

        val arr = obj.optJSONArray("items") ?: JSONArray()
        val parsedItems = mutableListOf<SaleItemEntity>()
        val prodCanonIds = mutableListOf<String>()
        val varCanonIds = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val itemObj = arr.getJSONObject(i)
            val prodCanon = itemObj.optString("productCanonicalId", "")
            val varCanon = itemObj.optString("variantCanonicalId", "")
            prodCanonIds.add(prodCanon)
            varCanonIds.add(varCanon)

            val resolvedProdId = resolvedProductIdByCanonical[prodCanon]
                ?: itemObj.optLong("productId", 0L)
            val resolvedVarId = if (varCanon.isNotBlank()) {
                resolvedVariantIdByCanonical[varCanon] ?: 0L
            } else {
                0L
            }

            parsedItems.add(
                SaleItemEntity(
                    id = 0L,
                    saleId = 0L,
                    productId = resolvedProdId,
                    productName = itemObj.optString("productName", ""),
                    category = itemObj.optString("category", ""),
                    quantity = itemObj.optInt("quantity", 1),
                    unitPrice = itemObj.optDouble("unitPrice", 0.0),
                    unitCost = itemObj.optDouble("unitCost", 0.0),
                    totalPrice = itemObj.optDouble("totalPrice", 0.0),
                    recipeSnapshot = itemObj.optString("recipeSnapshot", ""),
                    hsnSac = itemObj.optString("hsnSac", ""),
                    uqc = itemObj.optString("uqc", "NOS"),
                    gstClassification = itemObj.optString("gstClassification", "TAXABLE"),
                    taxRate = itemObj.optDouble("taxRate", 0.0),
                    pricingMode = itemObj.optString("pricingMode", "INCLUSIVE"),
                    grossValue = itemObj.optDouble("grossValue", 0.0),
                    itemDiscount = itemObj.optDouble("itemDiscount", 0.0),
                    taxableAmount = itemObj.optDouble("taxableAmount", 0.0),
                    cgstAmount = itemObj.optDouble("cgstAmount", 0.0),
                    sgstAmount = itemObj.optDouble("sgstAmount", 0.0),
                    utgstAmount = itemObj.optDouble("utgstAmount", 0.0),
                    igstAmount = itemObj.optDouble("igstAmount", 0.0),
                    cessAmount = itemObj.optDouble("cessAmount", 0.0),
                    totalTax = itemObj.optDouble("totalTax", 0.0),
                    lineTotal = itemObj.optDouble("lineTotal", 0.0),
                    variantId = resolvedVarId,
                    variantName = itemObj.optString("variantName", ""),
                    pricingRuleApplied = itemObj.optString("pricingRuleApplied", ""),
                    warrantySummarySnapshot = itemObj.optString("warrantySummarySnapshot", "")
                )
            )
        }

        return DecodedSaleSnapshot(
            operationId = opId,
            sale = sale,
            items = parsedItems,
            itemProductCanonicalIds = prodCanonIds,
            itemVariantCanonicalIds = varCanonIds
        )
    }

    // =========================================================================
    // PHASE 6D: ATOMIC TRANSACTIONAL STOCK DELTA PAYLOAD MUTATOR
    // =========================================================================

    data class StockDeltaPayloadResult(
        val updatedPayloadJson: String,
        val updatedPayloadHash: String,
        val previousStock: Double,
        val newStock: Double,
        val newAverageCost: Double
    )

    /**
     * Pure deterministic stock-delta applier executed inside Firestore `runTransaction`
     * against the latest server document JSON so concurrent devices accumulate stock
     * changes safely (and recalculate weighted-average cost on positive receipts).
     */
    fun applyStockDeltaToPayloadJson(
        targetEntityType: CloudRecordEntityType,
        existingPayloadJson: String,
        delta: Double,
        unitCost: Double = 0.0,
        movementType: String = "SALE",
        updatedAtMs: Long = System.currentTimeMillis()
    ): StockDeltaPayloadResult {
        val obj = JSONObject(existingPayloadJson)
        return when (targetEntityType) {
            CloudRecordEntityType.PRODUCT -> {
                val oldQty = obj.optInt("stockQuantity", 0)
                val deltaInt = delta.roundToInt()
                val allowNeg = obj.optBoolean("allowOutOfStockSale", false)
                val rawNew = oldQty + deltaInt
                val newQty = if (allowNeg) rawNew else rawNew.coerceAtLeast(0)
                obj.put("stockQuantity", newQty)

                val oldPurchase = obj.optDouble("purchasePrice", 0.0)
                val oldAvg = obj.optDouble("averageCostPrice", 0.0).takeIf { it > 0.0 } ?: oldPurchase
                var newAvg = oldAvg
                if ((movementType == "PURCHASE" || movementType == "RETURN") && delta > 0.0 && unitCost > 0.0) {
                    val sellingPrice = obj.optDouble("sellingPrice", 0.0)
                    if (movementType == "PURCHASE") {
                        val valuation = DynamicCostingEngine.calculatePurchaseReceiptValuation(
                            existingQuantity = oldQty.toDouble(),
                            existingAverageCost = oldAvg,
                            receivedQuantity = delta,
                            grossUnitPurchaseCost = unitCost,
                            currentSellingPrice = sellingPrice,
                            pricingPolicyMode = PricingPolicyMode.MANUAL
                        )
                        newAvg = valuation.newAverageCost
                        obj.put("purchasePrice", valuation.lastPurchaseCost)
                    } else {
                        val (_, returnAvg) = DynamicCostingEngine.calculateSalesReturnValuation(
                            existingQuantity = oldQty.toDouble(),
                            existingAverageCost = oldAvg,
                            returnedQuantity = delta,
                            originalSaleUnitCostSnapshot = unitCost
                        )
                        newAvg = returnAvg
                    }
                    obj.put("averageCostPrice", newAvg)
                }
                val jsonOut = obj.toString()
                StockDeltaPayloadResult(
                    updatedPayloadJson = jsonOut,
                    updatedPayloadHash = sha256Hex(jsonOut),
                    previousStock = oldQty.toDouble(),
                    newStock = newQty.toDouble(),
                    newAverageCost = newAvg
                )
            }

            CloudRecordEntityType.PRODUCT_VARIANT -> {
                val oldQty = obj.optInt("stockQuantity", 0)
                val deltaInt = delta.roundToInt()
                val newQty = (oldQty + deltaInt).coerceAtLeast(0)
                obj.put("stockQuantity", newQty)

                val oldCost = obj.optDouble("costPrice", 0.0)
                val oldAvg = obj.optDouble("averageCostPrice", 0.0).takeIf { it > 0.0 } ?: oldCost
                var newAvg = oldAvg
                if (movementType == "PURCHASE" && delta > 0.0 && unitCost > 0.0) {
                    val sellingPrice = obj.optDouble("sellingPrice", 0.0)
                    val valuation = DynamicCostingEngine.calculatePurchaseReceiptValuation(
                        existingQuantity = oldQty.toDouble(),
                        existingAverageCost = oldAvg,
                        receivedQuantity = delta,
                        grossUnitPurchaseCost = unitCost,
                        currentSellingPrice = sellingPrice,
                        pricingPolicyMode = PricingPolicyMode.MANUAL
                    )
                    newAvg = valuation.newAverageCost
                    obj.put("costPrice", valuation.lastPurchaseCost)
                    obj.put("averageCostPrice", newAvg)
                }
                val jsonOut = obj.toString()
                StockDeltaPayloadResult(
                    updatedPayloadJson = jsonOut,
                    updatedPayloadHash = sha256Hex(jsonOut),
                    previousStock = oldQty.toDouble(),
                    newStock = newQty.toDouble(),
                    newAverageCost = newAvg
                )
            }

            CloudRecordEntityType.PRODUCT_LOT -> {
                val oldQty = obj.optInt("quantityRemaining", 0)
                val newQty = (oldQty + delta.roundToInt()).coerceAtLeast(0)
                obj.put("quantityRemaining", newQty)
                val curCost = obj.optDouble("unitCost", 0.0)
                val jsonOut = obj.toString()
                StockDeltaPayloadResult(
                    updatedPayloadJson = jsonOut,
                    updatedPayloadHash = sha256Hex(jsonOut),
                    previousStock = oldQty.toDouble(),
                    newStock = newQty.toDouble(),
                    newAverageCost = curCost
                )
            }

            CloudRecordEntityType.RAW_MATERIAL -> {
                val oldStock = obj.optDouble("currentStock", 0.0)
                val newStock = (oldStock + delta).coerceAtLeast(0.0)
                obj.put("currentStock", newStock)
                obj.put("updatedAt", updatedAtMs)

                val oldCost = obj.optDouble("unitCost", 0.0)
                var newAvg = oldCost
                if (movementType == "PURCHASE" && delta > 0.0 && unitCost > 0.0) {
                    val safePrev = oldStock.coerceAtLeast(0.0)
                    val totalQty = safePrev + delta
                    newAvg = if (totalQty > 0.0) ((safePrev * oldCost) + (delta * unitCost)) / totalQty else unitCost
                    obj.put("unitCost", newAvg)
                }
                val jsonOut = obj.toString()
                StockDeltaPayloadResult(
                    updatedPayloadJson = jsonOut,
                    updatedPayloadHash = sha256Hex(jsonOut),
                    previousStock = oldStock,
                    newStock = newStock,
                    newAverageCost = newAvg
                )
            }

            else -> throw IllegalArgumentException("Unsupported STOCK_DELTA target: $targetEntityType")
        }
    }

    // =========================================================================
    // PHASE 7A: PURCHASES, EXPENSES, VENDORS, SUBCATEGORIES, VENDOR CREDIT, C/D NOTES
    // =========================================================================

    fun classifyPurchaseOrExpenseType(purchase: PurchaseEntity): CloudRecordEntityType {
        val cat = purchase.expenseCategory.trim()
        return if (purchase.productId > 0L ||
            purchase.isRawMaterialPurchase ||
            cat.equals("Stock Purchases", ignoreCase = true) ||
            cat.equals("Purchase Invoice", ignoreCase = true)
        ) {
            CloudRecordEntityType.PURCHASE
        } else {
            CloudRecordEntityType.EXPENSE
        }
    }

    fun encodeExpenseVendor(vendor: ExpenseVendorEntity): String = JSONObject().apply {
        put("id", vendor.id)
        put("name", vendor.name)
        put("phone", vendor.phone)
        put("gstin", vendor.gstin)
        put("defaultCategory", vendor.defaultCategory)
        put("address", vendor.address)
        put("createdAt", vendor.createdAt)
    }.toString()

    fun decodeExpenseVendor(json: String): ExpenseVendorEntity {
        val obj = JSONObject(json)
        return ExpenseVendorEntity(
            id = obj.getString("id"),
            name = obj.getString("name"),
            phone = obj.optString("phone", ""),
            gstin = obj.optString("gstin", ""),
            defaultCategory = obj.optString("defaultCategory", ""),
            address = obj.optString("address", ""),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
        )
    }

    fun encodeExpenseSubcategory(sub: ExpenseSubcategoryEntity): String = JSONObject().apply {
        put("id", sub.id)
        put("primaryCategory", sub.primaryCategory)
        put("name", sub.name)
        put("isDefault", sub.isDefault)
        put("createdAt", sub.createdAt)
    }.toString()

    fun decodeExpenseSubcategory(json: String): ExpenseSubcategoryEntity {
        val obj = JSONObject(json)
        return ExpenseSubcategoryEntity(
            id = obj.getString("id"),
            primaryCategory = obj.optString("primaryCategory", ""),
            name = obj.getString("name"),
            isDefault = obj.optBoolean("isDefault", false),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
        )
    }

    fun encodePurchaseOrExpense(
        purchase: PurchaseEntity,
        operationId: String,
        productCanonicalId: String = ""
    ): String = JSONObject().apply {
        put("operationId", operationId)
        put("localId", purchase.id)
        put("purchaseNumber", purchase.purchaseNumber)
        put("supplierName", purchase.supplierName)
        put("supplierGstin", purchase.supplierGstin)
        put("supplierStateCode", purchase.supplierStateCode)
        put("invoiceDate", purchase.invoiceDate)
        put("postingDate", purchase.postingDate)
        put("financialYear", purchase.financialYear)
        put("placeOfSupplyStateCode", purchase.placeOfSupplyStateCode)
        put("taxableAmount", purchase.taxableAmount)
        put("cgstAmount", purchase.cgstAmount)
        put("sgstAmount", purchase.sgstAmount)
        put("utgstAmount", purchase.utgstAmount)
        put("igstAmount", purchase.igstAmount)
        put("cessAmount", purchase.cessAmount)
        put("totalTax", purchase.totalTax)
        put("totalAmount", purchase.totalAmount)
        put("itcEligibility", purchase.itcEligibility)
        put("itcReversalReason", purchase.itcReversalReason)
        put("notes", purchase.notes)
        put("status", purchase.status)
        put("createdAt", purchase.createdAt)
        put("expenseCategory", purchase.expenseCategory)
        put("subcategory", purchase.subcategory)
        put("vendorId", purchase.vendorId)
        put("description", purchase.description)
        put("paidAmount", purchase.paidAmount)
        put("paymentMethod", purchase.paymentMethod)
        put("attachmentUri", sanitizeCloudImageUrl(purchase.attachmentUri))
        put("attachmentName", purchase.attachmentName)
        put("attachmentSize", purchase.attachmentSize)
        put("operatorName", purchase.operatorName)
        put("productId", purchase.productId)
        put("productCanonicalId", productCanonicalId)
        put("productName", purchase.productName)
        put("purchasedQuantity", purchase.purchasedQuantity)
        put("itemUnitCost", purchase.itemUnitCost)
        put("isRawMaterialPurchase", purchase.isRawMaterialPurchase)
        put("rawMaterialId", purchase.rawMaterialId)
        put("vendorCreditApplied", purchase.vendorCreditApplied)
        put("vendorCreditCreated", purchase.vendorCreditCreated)
    }.toString()

    fun decodePurchaseOrExpense(
        json: String,
        targetLocalId: Long,
        resolvedProductId: Long,
        existingLocal: PurchaseEntity? = null
    ): Pair<String, PurchaseEntity> {
        val obj = JSONObject(json)
        val purchaseNumber = obj.getString("purchaseNumber")
        val opId = obj.optString("operationId", "").ifBlank { "PUR_OP_${sanitizeIdSegment(purchaseNumber, 48)}" }
        val remoteAttachment = sanitizeCloudImageUrl(obj.optString("attachmentUri", ""))
        val preservedAttachment = remoteAttachment.ifBlank { existingLocal?.attachmentUri ?: "" }
        val entity = PurchaseEntity(
            id = targetLocalId,
            purchaseNumber = purchaseNumber,
            supplierName = obj.optString("supplierName", ""),
            supplierGstin = obj.optString("supplierGstin", ""),
            supplierStateCode = obj.optString("supplierStateCode", ""),
            invoiceDate = obj.optLong("invoiceDate", System.currentTimeMillis()),
            postingDate = obj.optLong("postingDate", System.currentTimeMillis()),
            financialYear = obj.optString("financialYear", "2026-2027"),
            placeOfSupplyStateCode = obj.optString("placeOfSupplyStateCode", ""),
            taxableAmount = obj.optDouble("taxableAmount", 0.0),
            cgstAmount = obj.optDouble("cgstAmount", 0.0),
            sgstAmount = obj.optDouble("sgstAmount", 0.0),
            utgstAmount = obj.optDouble("utgstAmount", 0.0),
            igstAmount = obj.optDouble("igstAmount", 0.0),
            cessAmount = obj.optDouble("cessAmount", 0.0),
            totalTax = obj.optDouble("totalTax", 0.0),
            totalAmount = obj.optDouble("totalAmount", 0.0),
            itcEligibility = obj.optString("itcEligibility", "REQUIRES_REVIEW"),
            itcReversalReason = obj.optString("itcReversalReason", ""),
            notes = obj.optString("notes", ""),
            status = obj.optString("status", "FINALIZED"),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            expenseCategory = obj.optString("expenseCategory", ""),
            subcategory = obj.optString("subcategory", ""),
            vendorId = obj.optString("vendorId", ""),
            description = obj.optString("description", ""),
            paidAmount = obj.optDouble("paidAmount", 0.0),
            paymentMethod = obj.optString("paymentMethod", "Cash"),
            attachmentUri = preservedAttachment,
            attachmentName = obj.optString("attachmentName", ""),
            attachmentSize = obj.optLong("attachmentSize", 0L),
            operatorName = obj.optString("operatorName", "Admin"),
            productId = resolvedProductId,
            productName = obj.optString("productName", ""),
            purchasedQuantity = obj.optDouble("purchasedQuantity", 0.0),
            itemUnitCost = obj.optDouble("itemUnitCost", 0.0),
            isRawMaterialPurchase = obj.optBoolean("isRawMaterialPurchase", false),
            rawMaterialId = obj.optString("rawMaterialId", ""),
            vendorCreditApplied = obj.optDouble("vendorCreditApplied", 0.0),
            vendorCreditCreated = obj.optDouble("vendorCreditCreated", 0.0)
        )
        return opId to entity
    }

    fun encodeExpensePayment(
        payment: ExpensePaymentEntity,
        expenseCanonicalId: String,
        operationId: String
    ): String = JSONObject().apply {
        put("operationId", operationId)
        put("localId", payment.id)
        put("expenseId", payment.expenseId)
        put("expenseCanonicalId", expenseCanonicalId)
        put("paymentNumber", payment.paymentNumber)
        put("amount", payment.amount)
        put("paymentMethod", payment.paymentMethod)
        put("paymentDate", payment.paymentDate)
        put("notes", payment.notes)
        put("recordedBy", payment.recordedBy)
        put("isReversed", payment.isReversed)
        if (payment.reversedAt != null) put("reversedAt", payment.reversedAt) else put("reversedAt", JSONObject.NULL)
        put("reversalReason", payment.reversalReason)
        put("createdAt", payment.createdAt)
    }.toString()

    fun decodeExpensePayment(
        json: String,
        targetLocalId: Long,
        resolvedExpenseId: Long
    ): Pair<String, ExpensePaymentEntity> {
        val obj = JSONObject(json)
        val opId = obj.optString("operationId", "").ifBlank { "EPAY_${sanitizeIdSegment(obj.optString("paymentNumber"), 48)}" }
        val reversedAtVal = if (obj.isNull("reversedAt")) null else obj.optLong("reversedAt")
        val entity = ExpensePaymentEntity(
            id = targetLocalId,
            expenseId = resolvedExpenseId,
            paymentNumber = obj.optString("paymentNumber", ""),
            amount = obj.optDouble("amount", 0.0),
            paymentMethod = obj.optString("paymentMethod", "Cash"),
            paymentDate = obj.optLong("paymentDate", System.currentTimeMillis()),
            notes = obj.optString("notes", ""),
            recordedBy = obj.optString("recordedBy", "Admin"),
            isReversed = obj.optBoolean("isReversed", false),
            reversedAt = reversedAtVal,
            reversalReason = obj.optString("reversalReason", ""),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
        )
        return opId to entity
    }

    fun encodeVendorCreditTransaction(
        tx: VendorCreditTransactionEntity,
        referenceInvoiceCanonicalId: String = "",
        operationId: String
    ): String = JSONObject().apply {
        put("operationId", operationId)
        put("localId", tx.id)
        put("vendorId", tx.vendorId)
        put("vendorName", tx.vendorName)
        put("amount", tx.amount)
        put("transactionType", tx.transactionType)
        if (tx.referenceInvoiceId != null) put("referenceInvoiceId", tx.referenceInvoiceId) else put("referenceInvoiceId", JSONObject.NULL)
        put("referenceInvoiceCanonicalId", referenceInvoiceCanonicalId)
        put("referenceInvoiceNumber", tx.referenceInvoiceNumber)
        put("notes", tx.notes)
        put("recordedBy", tx.recordedBy)
        put("timestamp", tx.timestamp)
    }.toString()

    fun decodeVendorCreditTransaction(
        json: String,
        resolvedReferenceInvoiceId: Long?
    ): Pair<String, VendorCreditTransactionEntity> {
        val obj = JSONObject(json)
        val opId = obj.optString("operationId", "").ifBlank { "VCRED_${obj.optLong("timestamp", 0L)}" }
        val entity = VendorCreditTransactionEntity(
            id = 0L,
            vendorId = obj.optString("vendorId", ""),
            vendorName = obj.optString("vendorName", ""),
            amount = obj.optDouble("amount", 0.0),
            transactionType = obj.optString("transactionType", ""),
            referenceInvoiceId = resolvedReferenceInvoiceId,
            referenceInvoiceNumber = obj.optString("referenceInvoiceNumber", ""),
            notes = obj.optString("notes", ""),
            recordedBy = obj.optString("recordedBy", "Admin"),
            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
        )
        return opId to entity
    }

    fun encodeCreditDebitNote(
        note: CreditDebitNoteEntity,
        operationId: String
    ): String = JSONObject().apply {
        put("operationId", operationId)
        put("localId", note.id)
        put("noteNumber", note.noteNumber)
        put("originalReceiptNumber", note.originalReceiptNumber)
        put("noteType", note.noteType)
        put("timestamp", note.timestamp)
        put("reason", note.reason)
        put("taxableAdjustment", note.taxableAdjustment)
        put("cgstAdjustment", note.cgstAdjustment)
        put("sgstAdjustment", note.sgstAdjustment)
        put("utgstAdjustment", note.utgstAdjustment)
        put("igstAdjustment", note.igstAdjustment)
        put("cessAdjustment", note.cessAdjustment)
        put("totalTaxAdjustment", note.totalTaxAdjustment)
        put("totalAmountAdjustment", note.totalAmountAdjustment)
        put("customerName", note.customerName)
        put("customerGstin", note.customerGstin)
        put("staffName", note.staffName)
    }.toString()

    fun decodeCreditDebitNote(json: String): Pair<String, CreditDebitNoteEntity> {
        val obj = JSONObject(json)
        val noteNumber = obj.getString("noteNumber")
        val opId = obj.optString("operationId", "").ifBlank { "CDN_${sanitizeIdSegment(noteNumber, 48)}" }
        val entity = CreditDebitNoteEntity(
            id = 0L,
            noteNumber = noteNumber,
            originalReceiptNumber = obj.optString("originalReceiptNumber", ""),
            noteType = obj.optString("noteType", "CREDIT_NOTE"),
            timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
            reason = obj.optString("reason", "Sales Return"),
            taxableAdjustment = obj.optDouble("taxableAdjustment", 0.0),
            cgstAdjustment = obj.optDouble("cgstAdjustment", 0.0),
            sgstAdjustment = obj.optDouble("sgstAdjustment", 0.0),
            utgstAdjustment = obj.optDouble("utgstAdjustment", 0.0),
            igstAdjustment = obj.optDouble("igstAdjustment", 0.0),
            cessAdjustment = obj.optDouble("cessAdjustment", 0.0),
            totalTaxAdjustment = obj.optDouble("totalTaxAdjustment", 0.0),
            totalAmountAdjustment = obj.optDouble("totalAmountAdjustment", 0.0),
            customerName = obj.optString("customerName", ""),
            customerGstin = obj.optString("customerGstin", ""),
            staffName = obj.optString("staffName", "Admin")
        )
        return opId to entity
    }

    // =========================================================================
    // PHASE 7B: CUSTOMER CREDIT PAYMENTS
    // =========================================================================

    fun encodeCustomerPayment(
        payment: CustomerPaymentEntity,
        referenceBillCanonicalId: String = "",
        operationId: String
    ): String = JSONObject().apply {
        put("operationId", operationId)
        put("localId", payment.id)
        put("paymentNumber", payment.paymentNumber)
        put("customerId", payment.customerId)
        put("customerName", payment.customerName)
        put("amount", payment.amount)
        put("paymentMethod", payment.paymentMethod)
        put("timestamp", payment.timestamp)
        put("receivedBy", payment.receivedBy)
        put("notes", payment.notes)
        if (payment.referenceBillId != null) put("referenceBillId", payment.referenceBillId) else put("referenceBillId", JSONObject.NULL)
        put("referenceBillCanonicalId", referenceBillCanonicalId)
        put("referenceBillNumber", payment.referenceBillNumber)
        put("allocationType", payment.allocationType)
        put("allocatedBillsJson", payment.allocatedBillsJson)
        put("isReversed", payment.isReversed)
        if (payment.reversalTimestamp != null) put("reversalTimestamp", payment.reversalTimestamp) else put("reversalTimestamp", JSONObject.NULL)
        put("reversedBy", payment.reversedBy)
        put("reversalReason", payment.reversalReason)
    }.toString()

    fun decodeCustomerPayment(
        json: String,
        targetLocalId: Long,
        resolvedReferenceBillId: Long?
    ): Pair<String, CustomerPaymentEntity> {
        val obj = JSONObject(json)
        val payNum = obj.getString("paymentNumber")
        val opId = obj.optString("operationId", "").ifBlank { "CPAY_${sanitizeIdSegment(payNum, 48)}" }
        val revTs = if (obj.isNull("reversalTimestamp")) null else obj.optLong("reversalTimestamp")
        val entity = CustomerPaymentEntity(
            id = targetLocalId,
            paymentNumber = payNum,
            customerId = obj.optString("customerId", ""),
            customerName = obj.optString("customerName", ""),
            amount = obj.optDouble("amount", 0.0),
            paymentMethod = obj.optString("paymentMethod", "CASH"),
            timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
            receivedBy = obj.optString("receivedBy", "Ravi"),
            notes = obj.optString("notes", ""),
            referenceBillId = resolvedReferenceBillId,
            referenceBillNumber = obj.optString("referenceBillNumber", ""),
            allocationType = obj.optString("allocationType", "AUTO"),
            allocatedBillsJson = obj.optString("allocatedBillsJson", ""),
            isReversed = obj.optBoolean("isReversed", false),
            reversalTimestamp = revTs,
            reversedBy = obj.optString("reversedBy", ""),
            reversalReason = obj.optString("reversalReason", "")
        )
        return opId to entity
    }

    // =========================================================================
    // PHASE 7C: SALES RETURNS & REFUND RECORDS
    // =========================================================================

    data class DecodedReturnLineMeta(
        val item: SalesReturnItemEntity,
        val productCanonicalId: String,
        val saleItemIndex: Int
    )

    data class DecodedSalesReturnSnapshot(
        val operationId: String,
        val saleCanonicalId: String,
        val salesReturn: SalesReturnEntity,
        val items: List<DecodedReturnLineMeta>
    )

    fun encodeSalesReturnWithItems(
        salesReturn: SalesReturnEntity,
        items: List<SalesReturnItemEntity>,
        saleCanonicalId: String,
        productCanonicalById: Map<Long, String> = emptyMap(),
        saleItemIndexById: Map<Long, Int> = emptyMap()
    ): String = JSONObject().apply {
        put("operationId", salesReturn.operationKey)
        put("localReturnId", salesReturn.id)
        put("returnNumber", salesReturn.returnNumber)
        put("operationKey", salesReturn.operationKey)
        put("saleId", salesReturn.saleId)
        put("saleCanonicalId", saleCanonicalId)
        put("originalReceiptNumber", salesReturn.originalReceiptNumber)
        put("customerId", salesReturn.customerId)
        put("customerName", salesReturn.customerName)
        put("customerPhone", salesReturn.customerPhone)
        put("timestamp", salesReturn.timestamp)
        put("status", salesReturn.status)
        put("primaryReason", salesReturn.primaryReason)
        put("notes", salesReturn.notes)
        put("operatorName", salesReturn.operatorName)
        put("subtotalReturned", salesReturn.subtotalReturned)
        put("itemDiscountAdjustment", salesReturn.itemDiscountAdjustment)
        put("billDiscountAdjustment", salesReturn.billDiscountAdjustment)
        put("taxAdjustment", salesReturn.taxAdjustment)
        put("totalReturnValue", salesReturn.totalReturnValue)
        put("totalReturnedUnits", salesReturn.totalReturnedUnits)
        put("defectiveUnits", salesReturn.defectiveUnits)
        put("resolutionType", salesReturn.resolutionType)
        put("creditBalanceReduced", salesReturn.creditBalanceReduced)

        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("localReturnItemId", item.id)
                    put("saleItemId", item.saleItemId)
                    put("saleItemIndex", saleItemIndexById[item.saleItemId] ?: -1)
                    put("productId", item.productId)
                    put("productCanonicalId", productCanonicalById[item.productId] ?: "")
                    put("productName", item.productName)
                    put("category", item.category)
                    put("unit", item.unit)
                    put("originalQuantity", item.originalQuantity)
                    put("returnedQuantity", item.returnedQuantity)
                    put("unitPriceSnapshot", item.unitPriceSnapshot)
                    put("unitCostSnapshot", item.unitCostSnapshot)
                    put("itemDiscountAllocated", item.itemDiscountAllocated)
                    put("billDiscountAllocated", item.billDiscountAllocated)
                    put("taxRateSnapshot", item.taxRateSnapshot)
                    put("pricingModeSnapshot", item.pricingModeSnapshot)
                    put("taxAdjustment", item.taxAdjustment)
                    put("lineReturnValue", item.lineReturnValue)
                    put("reason", item.reason)
                    put("itemCondition", item.itemCondition)
                    put("stockDisposition", item.stockDisposition)
                    put("wasRecipeProduct", item.wasRecipeProduct)
                }
            )
        }
        put("items", arr)
    }.toString()

    fun decodeSalesReturnWithItems(json: String): DecodedSalesReturnSnapshot {
        val obj = JSONObject(json)
        val opKey = obj.optString("operationKey", obj.optString("operationId", obj.getString("returnNumber")))
        val header = SalesReturnEntity(
            id = 0L,
            returnNumber = obj.getString("returnNumber"),
            operationKey = opKey,
            saleId = obj.optLong("saleId", 0L),
            originalReceiptNumber = obj.optString("originalReceiptNumber", ""),
            customerId = obj.optString("customerId", ""),
            customerName = obj.optString("customerName", ""),
            customerPhone = obj.optString("customerPhone", ""),
            timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
            status = obj.optString("status", "COMPLETED"),
            primaryReason = obj.optString("primaryReason", "CUSTOMER_RETURN"),
            notes = obj.optString("notes", ""),
            operatorName = obj.optString("operatorName", "Owner"),
            subtotalReturned = obj.optDouble("subtotalReturned", 0.0),
            itemDiscountAdjustment = obj.optDouble("itemDiscountAdjustment", 0.0),
            billDiscountAdjustment = obj.optDouble("billDiscountAdjustment", 0.0),
            taxAdjustment = obj.optDouble("taxAdjustment", 0.0),
            totalReturnValue = obj.optDouble("totalReturnValue", 0.0),
            totalReturnedUnits = obj.optDouble("totalReturnedUnits", 0.0),
            defectiveUnits = obj.optDouble("defectiveUnits", 0.0),
            resolutionType = obj.optString("resolutionType", "REFUND_CASH_NOW"),
            creditBalanceReduced = obj.optDouble("creditBalanceReduced", 0.0)
        )
        val arr = obj.optJSONArray("items") ?: JSONArray()
        val lines = mutableListOf<DecodedReturnLineMeta>()
        for (i in 0 until arr.length()) {
            val l = arr.getJSONObject(i)
            lines.add(
                DecodedReturnLineMeta(
                    item = SalesReturnItemEntity(
                        id = 0L,
                        returnId = 0L,
                        saleId = 0L,
                        saleItemId = l.optLong("saleItemId", 0L),
                        productId = l.optLong("productId", 0L),
                        productName = l.optString("productName", ""),
                        category = l.optString("category", ""),
                        unit = l.optString("unit", "pcs"),
                        originalQuantity = l.optDouble("originalQuantity", 0.0),
                        returnedQuantity = l.optDouble("returnedQuantity", 0.0),
                        unitPriceSnapshot = l.optDouble("unitPriceSnapshot", 0.0),
                        unitCostSnapshot = l.optDouble("unitCostSnapshot", 0.0),
                        itemDiscountAllocated = l.optDouble("itemDiscountAllocated", 0.0),
                        billDiscountAllocated = l.optDouble("billDiscountAllocated", 0.0),
                        taxRateSnapshot = l.optDouble("taxRateSnapshot", 0.0),
                        pricingModeSnapshot = l.optString("pricingModeSnapshot", "INCLUSIVE"),
                        taxAdjustment = l.optDouble("taxAdjustment", 0.0),
                        lineReturnValue = l.optDouble("lineReturnValue", 0.0),
                        reason = l.optString("reason", "CUSTOMER_RETURN"),
                        itemCondition = l.optString("itemCondition", "DEFECTIVE"),
                        stockDisposition = l.optString("stockDisposition", "NOT_RESTOCKED"),
                        wasRecipeProduct = l.optBoolean("wasRecipeProduct", false)
                    ),
                    productCanonicalId = l.optString("productCanonicalId", ""),
                    saleItemIndex = l.optInt("saleItemIndex", -1)
                )
            )
        }
        return DecodedSalesReturnSnapshot(
            operationId = opKey,
            saleCanonicalId = obj.optString("saleCanonicalId", ""),
            salesReturn = header,
            items = lines
        )
    }

    fun encodeRefundRecord(
        refund: RefundRecordEntity,
        saleCanonicalId: String,
        returnCanonicalId: String = ""
    ): String = JSONObject().apply {
        put("operationId", refund.operationKey)
        put("localId", refund.id)
        put("refundNumber", refund.refundNumber)
        put("operationKey", refund.operationKey)
        put("saleId", refund.saleId)
        put("saleCanonicalId", saleCanonicalId)
        put("originalReceiptNumber", refund.originalReceiptNumber)
        if (refund.returnId != null) put("returnId", refund.returnId) else put("returnId", JSONObject.NULL)
        put("returnCanonicalId", returnCanonicalId)
        put("returnNumber", refund.returnNumber)
        put("customerId", refund.customerId)
        put("customerName", refund.customerName)
        put("approvedAmount", refund.approvedAmount)
        put("paidAmount", refund.paidAmount)
        put("method", refund.method)
        put("status", refund.status)
        put("reason", refund.reason)
        put("paymentReference", refund.paymentReference)
        put("operatorName", refund.operatorName)
        put("approvedBy", refund.approvedBy)
        put("settledBy", refund.settledBy)
        put("createdAt", refund.createdAt)
        if (refund.settledAt != null) put("settledAt", refund.settledAt) else put("settledAt", JSONObject.NULL)
        put("isPaymentReversal", refund.isPaymentReversal)
        put("notes", refund.notes)
    }.toString()

    fun decodeRefundRecord(
        json: String,
        targetLocalId: Long,
        resolvedSaleId: Long,
        resolvedReturnId: Long?
    ): RefundRecordEntity {
        val obj = JSONObject(json)
        val settledAtVal = if (obj.isNull("settledAt")) null else obj.optLong("settledAt")
        return RefundRecordEntity(
            id = targetLocalId,
            refundNumber = obj.getString("refundNumber"),
            operationKey = obj.optString("operationKey", obj.optString("operationId", obj.getString("refundNumber"))),
            saleId = resolvedSaleId,
            originalReceiptNumber = obj.optString("originalReceiptNumber", ""),
            returnId = resolvedReturnId,
            returnNumber = obj.optString("returnNumber", ""),
            customerId = obj.optString("customerId", ""),
            customerName = obj.optString("customerName", ""),
            approvedAmount = obj.optDouble("approvedAmount", 0.0),
            paidAmount = obj.optDouble("paidAmount", 0.0),
            method = obj.optString("method", "CASH"),
            status = obj.optString("status", "PENDING"),
            reason = obj.optString("reason", ""),
            paymentReference = obj.optString("paymentReference", ""),
            operatorName = obj.optString("operatorName", "Owner"),
            approvedBy = obj.optString("approvedBy", "Owner"),
            settledBy = obj.optString("settledBy", ""),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            settledAt = settledAtVal,
            isPaymentReversal = obj.optBoolean("isPaymentReversal", false),
            notes = obj.optString("notes", "")
        )
    }

    // =========================================================================
    // PHASE 7D: STAFF, ATTENDANCE, PAYROLL (OWNER-CONTROLLED MASTER/PAYROLL)
    // =========================================================================

    fun encodeStaff(staff: StaffEntity): String = JSONObject().apply {
        put("id", staff.id)
        put("name", staff.name)
        put("phone", staff.phone)
        put("role", staff.role)
        put("status", staff.status)
        put("permissionsJson", staff.permissionsJson)
        // Never transmit plaintext PINs; only opaque hash if present
        put("pinHash", if (staff.pinHash.length >= 16) staff.pinHash else "")
        put("monthlySalary", staff.monthlySalary)
        put("createdAt", staff.createdAt)
        put("photoUri", sanitizeCloudImageUrl(staff.photoUri))
    }.toString()

    fun decodeStaff(json: String, existingLocal: StaffEntity? = null): StaffEntity {
        val obj = JSONObject(json)
        val remotePhoto = sanitizeCloudImageUrl(obj.optString("photoUri", ""))
        val preservedPhoto = remotePhoto.ifBlank { existingLocal?.photoUri ?: "" }
        val remotePinHash = obj.optString("pinHash", "").ifBlank { existingLocal?.pinHash ?: "" }
        return StaffEntity(
            id = obj.getString("id"),
            name = obj.getString("name"),
            phone = obj.optString("phone", ""),
            role = obj.optString("role", "Cashier"),
            status = obj.optString("status", "Active"),
            permissionsJson = obj.optString("permissionsJson", "[\"CREATE_BILL\",\"MANAGE_LOYALTY\",\"VIEW_OWN_REPORTS\"]"),
            pinHash = remotePinHash,
            monthlySalary = obj.optDouble("monthlySalary", 24000.0),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            photoUri = preservedPhoto
        )
    }

    fun encodeStaffAttendance(att: StaffAttendanceEntity): String = JSONObject().apply {
        put("localId", att.id)
        put("staffId", att.staffId)
        put("staffName", att.staffName)
        put("role", att.role)
        put("date", att.date)
        put("checkInTime", att.checkInTime)
        if (att.checkOutTime != null) put("checkOutTime", att.checkOutTime) else put("checkOutTime", JSONObject.NULL)
        put("status", att.status)
        put("notes", att.notes)
    }.toString()

    fun decodeStaffAttendance(json: String, targetLocalId: Long): StaffAttendanceEntity {
        val obj = JSONObject(json)
        val checkOutVal = if (obj.isNull("checkOutTime")) null else obj.optLong("checkOutTime")
        return StaffAttendanceEntity(
            id = targetLocalId,
            staffId = obj.getString("staffId"),
            staffName = obj.optString("staffName", ""),
            role = obj.optString("role", "Cashier"),
            date = obj.optString("date", ""),
            checkInTime = obj.optLong("checkInTime", System.currentTimeMillis()),
            checkOutTime = checkOutVal,
            status = obj.optString("status", "PRESENT"),
            notes = obj.optString("notes", "")
        )
    }

    fun encodeStaffPayroll(
        payroll: StaffPayrollEntity,
        expenseCanonicalId: String = "",
        operationId: String
    ): String = JSONObject().apply {
        put("operationId", operationId)
        put("localId", payroll.id)
        put("staffId", payroll.staffId)
        put("staffName", payroll.staffName)
        put("month", payroll.month)
        put("baseSalary", payroll.baseSalary)
        put("paidSalary", payroll.paidSalary)
        put("pendingSalary", payroll.pendingSalary)
        put("advanceAmount", payroll.advanceAmount)
        put("incentiveAmount", payroll.incentiveAmount)
        put("deductionAmount", payroll.deductionAmount)
        if (payroll.expenseId != null) put("expenseId", payroll.expenseId) else put("expenseId", JSONObject.NULL)
        put("expenseCanonicalId", expenseCanonicalId)
        put("updatedAt", payroll.updatedAt)
    }.toString()

    fun decodeStaffPayroll(
        json: String,
        targetLocalId: Long,
        resolvedExpenseId: Long?
    ): Pair<String, StaffPayrollEntity> {
        val obj = JSONObject(json)
        val opId = obj.optString("operationId", "").ifBlank {
            "PAYR_${sanitizeIdSegment(obj.optString("staffId"))}_${sanitizeIdSegment(obj.optString("month"))}"
        }
        val entity = StaffPayrollEntity(
            id = targetLocalId,
            staffId = obj.getString("staffId"),
            staffName = obj.optString("staffName", ""),
            month = obj.optString("month", ""),
            baseSalary = obj.optDouble("baseSalary", 0.0),
            paidSalary = obj.optDouble("paidSalary", 0.0),
            pendingSalary = obj.optDouble("pendingSalary", 0.0),
            advanceAmount = obj.optDouble("advanceAmount", 0.0),
            incentiveAmount = obj.optDouble("incentiveAmount", 0.0),
            deductionAmount = obj.optDouble("deductionAmount", 0.0),
            expenseId = resolvedExpenseId,
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
        )
        return opId to entity
    }

    // =========================================================================
    // PHASE 7E: CASH DRAWER SESSIONS & MOVEMENTS (DEVICE-ATTRIBUTED)
    // =========================================================================

    fun encodeCashSession(
        session: CashSessionEntity,
        originDeviceId: String
    ): String = JSONObject().apply {
        put("localId", session.id)
        put("originDeviceId", originDeviceId)
        put("openedAt", session.openedAt)
        if (session.closedAt != null) put("closedAt", session.closedAt) else put("closedAt", JSONObject.NULL)
        put("openingCash", session.openingCash)
        put("cashSales", session.cashSales)
        put("cashRefunds", session.cashRefunds)
        put("cashCreditCollections", session.cashCreditCollections)
        put("cashDeposits", session.cashDeposits)
        put("cashWithdrawals", session.cashWithdrawals)
        put("expectedClosingCash", session.expectedClosingCash)
        if (session.countedClosingCash != null) put("countedClosingCash", session.countedClosingCash) else put("countedClosingCash", JSONObject.NULL)
        if (session.cashVariance != null) put("cashVariance", session.cashVariance) else put("cashVariance", JSONObject.NULL)
        put("status", session.status)
        put("operatorName", session.operatorName)
        put("notes", session.notes)
    }.toString()

    fun decodeCashSession(json: String, targetLocalId: Long): CashSessionEntity {
        val obj = JSONObject(json)
        val closedAtVal = if (obj.isNull("closedAt")) null else obj.optLong("closedAt")
        val countedVal = if (obj.isNull("countedClosingCash")) null else obj.optDouble("countedClosingCash")
        val varianceVal = if (obj.isNull("cashVariance")) null else obj.optDouble("cashVariance")
        return CashSessionEntity(
            id = targetLocalId,
            openedAt = obj.optLong("openedAt", System.currentTimeMillis()),
            closedAt = closedAtVal,
            openingCash = obj.optDouble("openingCash", 0.0),
            cashSales = obj.optDouble("cashSales", 0.0),
            cashRefunds = obj.optDouble("cashRefunds", 0.0),
            cashCreditCollections = obj.optDouble("cashCreditCollections", 0.0),
            cashDeposits = obj.optDouble("cashDeposits", 0.0),
            cashWithdrawals = obj.optDouble("cashWithdrawals", 0.0),
            expectedClosingCash = obj.optDouble("expectedClosingCash", 0.0),
            countedClosingCash = countedVal,
            cashVariance = varianceVal,
            status = obj.optString("status", "OPEN"),
            operatorName = obj.optString("operatorName", "Owner"),
            notes = obj.optString("notes", "")
        )
    }

    fun encodeCashMovement(
        movement: CashDrawerMovementEntity,
        sessionCanonicalId: String,
        originDeviceId: String,
        operationId: String
    ): String = JSONObject().apply {
        put("operationId", operationId)
        put("localId", movement.id)
        put("sessionId", movement.sessionId)
        put("sessionCanonicalId", sessionCanonicalId)
        put("originDeviceId", originDeviceId)
        put("movementType", movement.movementType)
        put("amount", movement.amount)
        put("reason", movement.reason)
        put("operatorName", movement.operatorName)
        put("approvalRef", movement.approvalRef)
        put("notes", movement.notes)
        put("timestamp", movement.timestamp)
    }.toString()

    fun decodeCashMovement(
        json: String,
        resolvedSessionId: Long
    ): Pair<String, CashDrawerMovementEntity> {
        val obj = JSONObject(json)
        val opId = obj.optString("operationId", "").ifBlank {
            "CMOV_${obj.optLong("timestamp", 0L)}_${sanitizeIdSegment(obj.optString("movementType"))}"
        }
        val entity = CashDrawerMovementEntity(
            id = 0L,
            sessionId = resolvedSessionId,
            movementType = obj.optString("movementType", "OPENING"),
            amount = obj.optDouble("amount", 0.0),
            reason = obj.optString("reason", ""),
            operatorName = obj.optString("operatorName", "Owner"),
            approvalRef = obj.optString("approvalRef", ""),
            notes = obj.optString("notes", ""),
            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
        )
        return opId to entity
    }

    // =========================================================================
    // PHASE 7F: LOYALTY SETTINGS & LEDGER
    // =========================================================================

    fun encodeLoyaltySettings(settings: LoyaltySettingsEntity): String = JSONObject().apply {
        put("id", 1)
        put("isEnabled", settings.isEnabled)
        put("spendAmountForPoint", settings.spendAmountForPoint)
        put("pointsAwardedPerThreshold", settings.pointsAwardedPerThreshold)
        put("minEligibleBillAmount", settings.minEligibleBillAmount)
        put("redemptionValuePerPoint", settings.redemptionValuePerPoint)
        put("eligiblePaymentStatus", settings.eligiblePaymentStatus)
        put("updatedAt", settings.updatedAt)
    }.toString()

    fun decodeLoyaltySettings(json: String): LoyaltySettingsEntity {
        val obj = JSONObject(json)
        return LoyaltySettingsEntity(
            id = 1,
            isEnabled = obj.optBoolean("isEnabled", true),
            spendAmountForPoint = obj.optDouble("spendAmountForPoint", 100.0),
            pointsAwardedPerThreshold = obj.optInt("pointsAwardedPerThreshold", 1),
            minEligibleBillAmount = obj.optDouble("minEligibleBillAmount", 100.0),
            redemptionValuePerPoint = obj.optDouble("redemptionValuePerPoint", 10.0),
            eligiblePaymentStatus = obj.optString("eligiblePaymentStatus", "Fully settled only"),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
        )
    }

    fun encodeLoyaltyTransaction(
        tx: LoyaltyTransactionEntity,
        saleCanonicalId: String = "",
        operationId: String
    ): String = JSONObject().apply {
        put("operationId", operationId)
        put("localId", tx.id)
        put("customerId", tx.customerId)
        put("customerPhone", tx.customerPhone)
        if (tx.saleId != null) put("saleId", tx.saleId) else put("saleId", JSONObject.NULL)
        put("saleCanonicalId", saleCanonicalId)
        put("billNumber", tx.billNumber)
        put("points", tx.points)
        put("type", tx.type)
        put("billAmount", tx.billAmount)
        put("description", tx.description)
        put("timestamp", tx.timestamp)
    }.toString()

    fun decodeLoyaltyTransaction(
        json: String,
        resolvedSaleId: Long?
    ): Pair<String, LoyaltyTransactionEntity> {
        val obj = JSONObject(json)
        val opId = obj.optString("operationId", "").ifBlank {
            "LOY_${sanitizeIdSegment(obj.optString("customerId"))}_${obj.optLong("timestamp", 0L)}"
        }
        val entity = LoyaltyTransactionEntity(
            id = 0L,
            customerId = obj.optString("customerId", ""),
            customerPhone = obj.optString("customerPhone", ""),
            saleId = resolvedSaleId,
            billNumber = obj.optString("billNumber", ""),
            points = obj.optInt("points", 0),
            type = obj.optString("type", "EARNED"),
            billAmount = obj.optDouble("billAmount", 0.0),
            description = obj.optString("description", ""),
            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
        )
        return opId to entity
    }
}
