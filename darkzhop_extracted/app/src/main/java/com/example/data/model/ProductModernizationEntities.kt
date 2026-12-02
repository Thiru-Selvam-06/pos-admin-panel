package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Canonical product variant belonging to a parent ProductEntity.
 * Stock and pricing belong directly to the exact variant when a product uses variants;
 * parent stock is never double-counted with variant stock.
 */
@Entity(
    tableName = "product_variants",
    indices = [
        Index(value = ["productId"]),
        Index(value = ["sku"]),
        Index(value = ["barcode"])
    ]
)
data class ProductVariantEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val variantName: String,
    val attributesJson: String = "",
    val sku: String = "",
    val barcode: String = "",
    val sellingPrice: Double = 0.0,
    val costPrice: Double = 0.0,
    val averageCostPrice: Double = 0.0,
    val mrp: Double = 0.0,
    val unitValue: Double = 1.0,
    val unit: String = "pcs",
    val taxPercentage: Double = 0.0,
    val hsnCode: String = "",
    val trackInventory: Boolean = true,
    val stockQuantity: Int = 0,
    val minimumStock: Int = 5,
    val expiryDate: String = "",
    val batchNo: String = "",
    val hasWarranty: Boolean = false,
    val warrantyPeriod: Int = 0,
    val warrantyUnit: String = "MONTHS", // "MONTHS", "YEARS"
    val warrantyTerms: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    val effectiveCostPrice: Double
        get() = if (averageCostPrice > 0.0) averageCostPrice else costPrice

    val isLowStock: Boolean
        get() = trackInventory && stockQuantity in 1..minimumStock

    val isOutOfStock: Boolean
        get() = trackInventory && stockQuantity <= 0
}

/**
 * Canonical Wholesale Pricing rule supporting:
 * 1. General Quantity Tiers (customerId == "")
 * 2. Customer-Specific Price Agreements (customerId == canonical CustomerEntity.id)
 *
 * Variant-specific rules use variantId > 0L; product-wide rules use variantId == 0L.
 */
@Entity(
    tableName = "wholesale_price_tiers",
    indices = [
        Index(value = ["productId"]),
        Index(value = ["variantId"]),
        Index(value = ["customerId"])
    ]
)
data class WholesalePriceTierEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val variantId: Long = 0L,
    val tierName: String = "",
    val customerId: String = "", // Canonical CustomerEntity.id when customer-specific; blank for general tier
    val customerNameSnapshot: String = "",
    val minQuantity: Int = 1,
    val pricePerUnit: Double = 0.0,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    val isCustomerAgreement: Boolean
        get() = customerId.isNotBlank()
}

/**
 * Batch / Lot level inventory tracking supporting distinct expiry dates per lot.
 */
@Entity(
    tableName = "product_inventory_lots",
    indices = [
        Index(value = ["productId"]),
        Index(value = ["variantId"])
    ]
)
data class ProductInventoryLotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val variantId: Long = 0L,
    val batchNo: String = "",
    val expiryDate: String = "",
    val quantityRemaining: Int = 0,
    val unitCost: Double = 0.0,
    val isQuarantined: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Canonical Product Promotion / Offer / Voucher entity (Room v20).
 * Supports three promotion modes:
 * - "BUY_X_GET_Y": Buy X units, get Y units free
 * - "DISCOUNT": Percentage ("PERCENT") or flat rupee ("FLAT") product discount
 * - "VOUCHER": Code-redeemable or auto-applied voucher (% off or flat ₹ off)
 */
@Entity(
    tableName = "product_promotions",
    indices = [
        Index(value = ["productId"]),
        Index(value = ["voucherCode"])
    ]
)
data class ProductPromotionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val promotionType: String = "DISCOUNT", // "BUY_X_GET_Y", "DISCOUNT", "VOUCHER"
    val offerName: String = "",
    val voucherCode: String = "",
    val discountType: String = "PERCENT", // "PERCENT", "FLAT"
    val discountValue: Double = 0.0,
    val buyQuantity: Int = 1,
    val getQuantity: Int = 1,
    val minQuantity: Int = 1,
    val startDate: String = "", // YYYY-MM-DD (blank = no start restriction)
    val endDate: String = "",   // YYYY-MM-DD (blank = no expiry restriction)
    val autoApply: Boolean = true,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    val normalizedVoucherCode: String
        get() = voucherCode.trim().uppercase()
}

