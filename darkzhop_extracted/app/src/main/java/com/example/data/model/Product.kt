package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sku: String,
    val barcode: String = "",
    val name: String,
    val category: String,
    val sellingPrice: Double,
    val purchasePrice: Double = 0.0,
    val taxPercentage: Double = 0.0,
    val stockQuantity: Int = 0,
    val minimumStock: Int = 5,
    val unit: String = "pcs",
    val isActive: Boolean = true,
    val colorHex: String = "#2563EB",
    val iconName: String = "category",
    val description: String = "",
    val brand: String = "",
    val hsnCode: String = "",
    val expiryDate: String = "",
    val batchNo: String = "",
    val isPriceInclusiveTax: Boolean = true,
    val imageUrl: String = "",
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
    val useRawMaterials: Boolean = false,
    val rawMaterialsJson: String = "",
    val inventoryStrategy: String = "MANUAL", // "MANUAL", "MANUAL_AND_RAW", "CALCULATED_FROM_RAW"
    val createdAt: Long = System.currentTimeMillis(),
    val averageCostPrice: Double = 0.0,
    // Product Management Modernization (v19) canonical fields
    val categoryId: String = "",
    val subcategoryId: String = "",
    val subcategoryName: String = "",
    val productCode: String = "",
    val mrp: Double = 0.0,
    val unitValue: Double = 1.0,
    val maxStock: Int = 0,
    val trackInventory: Boolean = true,
    val allowOutOfStockSale: Boolean = false,
    val hasVariants: Boolean = false,
    val wholesaleEnabled: Boolean = false,
    val expiryTrackingEnabled: Boolean = false,
    val shelfLifeValue: Int = 0,
    val shelfLifeUnit: String = "MONTHS", // "DAYS", "MONTHS"
    val hasWarranty: Boolean = false,
    val warrantyPeriod: Int = 0,
    val warrantyUnit: String = "MONTHS", // "MONTHS", "YEARS"
    val warrantyTerms: String = ""
) {
    val isCalculatedStock: Boolean
        get() = useRawMaterials && inventoryStrategy == "CALCULATED_FROM_RAW"

    val isManualAndRaw: Boolean
        get() = useRawMaterials && inventoryStrategy == "MANUAL_AND_RAW"

    val isNonStockItem: Boolean
        get() = !trackInventory && !useRawMaterials

    val effectiveCostPrice: Double
        get() = if (averageCostPrice > 0.0) averageCostPrice else purchasePrice

    // Backward compatibility aliases
    val costPrice: Double
        get() = effectiveCostPrice

    val lowStockThreshold: Int
        get() = minimumStock

    val isLowStock: Boolean
        get() = trackInventory && stockQuantity in 1..minimumStock

    val isOutOfStock: Boolean
        get() = trackInventory && stockQuantity <= 0

    val profitPerUnit: Double
        get() = (sellingPrice - effectiveCostPrice).coerceAtLeast(0.0)

    val profitMarginPercent: Double
        get() = if (sellingPrice > 0) ((sellingPrice - effectiveCostPrice) / sellingPrice) * 100.0 else 0.0

    val markupPercent: Double
        get() = if (effectiveCostPrice > 0) ((sellingPrice - effectiveCostPrice) / effectiveCostPrice) * 100.0 else 0.0

    val warrantyDisplaySummary: String
        get() = if (hasWarranty && warrantyPeriod > 0) {
            val unitLabel = if (warrantyUnit.equals("YEARS", ignoreCase = true)) {
                if (warrantyPeriod == 1) "Year" else "Years"
            } else {
                if (warrantyPeriod == 1) "Month" else "Months"
            }
            "$warrantyPeriod $unitLabel Warranty"
        } else ""
}

data class CartItem(
    val product: ProductEntity,
    val quantity: Int,
    val customDiscountPercent: Double = 0.0,
    val itemNote: String = "",
    val variantId: Long = 0L,
    val variantName: String = "",
    val variantSku: String = "",
    val resolvedUnitPrice: Double? = null,
    val resolvedUnitCost: Double? = null,
    val pricingRuleLabel: String = "",
    val warrantySnapshot: String = "",
    val promoDiscountAmount: Double = 0.0,
    val promoRuleLabel: String = "",
    val appliedVoucherCode: String = "",
    val freeBonusQuantity: Int = 0
) {
    val cartLineKey: String
        get() = "${product.id}_${variantId}"

    val displayName: String
        get() = if (variantName.isNotBlank()) "${product.name} ($variantName)" else product.name

    val baseUnitSellingPrice: Double
        get() = resolvedUnitPrice ?: product.sellingPrice

    val unitPrice: Double
        get() = baseUnitSellingPrice * (1.0 - (customDiscountPercent / 100.0))

    val totalPrice: Double
        get() = ((unitPrice * quantity) - promoDiscountAmount).coerceAtLeast(0.0)

    val effectiveUnitCost: Double
        get() = resolvedUnitCost ?: product.effectiveCostPrice

    val totalCost: Double
        get() = effectiveUnitCost * quantity
}
