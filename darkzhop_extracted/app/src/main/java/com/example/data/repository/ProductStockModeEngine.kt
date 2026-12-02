package com.example.data.repository

import com.example.data.model.ProductEntity
import com.example.data.model.ProductIngredient
import com.example.data.model.RawMaterialEntity
import com.example.data.util.UnitConversionEngine
import kotlin.math.floor

/**
 * Pure, deterministic stock calculation and validation engine for the two approved
 * Raw Materials / Ingredients stock modes (Phase 12):
 *
 * - MODE A ("MANUAL_AND_RAW"): Track Finished Stock + Materials
 *   Deducts BOTH finished product stock AND linked consumables on sale.
 *   Primary availability is finished product stock; checks linked consumable sufficiency
 *   against shortage policy (preventing silent negative material stock).
 *
 * - MODE B ("CALCULATED_FROM_RAW"): Calculate Availability from Ingredients
 *   Available portions = floor(min(usable ingredient qty / required qty per portion))
 *   using UnitConversionEngine. On sale, deducts ONLY ingredients (never finished stock).
 */
object ProductStockModeEngine {

    const val MODE_MANUAL = "MANUAL"
    const val MODE_FINISHED_AND_MATERIALS = "MANUAL_AND_RAW"
    const val MODE_RECIPE_DRIVEN = "CALCULATED_FROM_RAW"

    data class IngredientValidationResult(
        val isValid: Boolean,
        val errorMessage: String? = null
    )

    data class SaleAvailabilityCheck(
        val canSell: Boolean,
        val availableUnits: Int,
        val limitingIngredientName: String? = null,
        val warningMessage: String? = null
    )

    fun parseIngredients(rawMaterialsJson: String): List<ProductIngredient> {
        if (rawMaterialsJson.isBlank()) return emptyList()
        return try {
            rawMaterialsJson.split(";;").mapNotNull { entry ->
                val parts = entry.split("||")
                if (parts.size >= 4) {
                    val qty = parts[2].toDoubleOrNull() ?: 0.0
                    if (qty > 0.0) {
                        ProductIngredient(
                            rawMaterialId = parts[0],
                            name = parts[1],
                            quantity = qty,
                            unit = parts[3],
                            iconType = if (parts.size > 4) parts[4] else "powder",
                            colorHex = if (parts.size > 5) parts[5] else "#92400E"
                        )
                    } else null
                } else null
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun validateIngredients(
        ingredients: List<ProductIngredient>,
        availableMaterials: List<RawMaterialEntity>
    ): IngredientValidationResult {
        val seenIds = mutableSetOf<String>()
        for (ing in ingredients) {
            if (ing.quantity <= 0.0) {
                return IngredientValidationResult(false, "Quantity for '${ing.name}' must be greater than zero.")
            }
            if (ing.unit.isBlank()) {
                return IngredientValidationResult(false, "Please select a valid unit for '${ing.name}'.")
            }
            val key = ing.rawMaterialId.ifBlank { ing.name.lowercase() }
            if (!seenIds.add(key)) {
                return IngredientValidationResult(false, "Duplicate ingredient '${ing.name}' is not allowed.")
            }
            val matchedRaw = availableMaterials.find {
                it.id == ing.rawMaterialId || it.name.equals(ing.name, ignoreCase = true)
            }
            if (matchedRaw != null && !UnitConversionEngine.areUnitsCompatible(ing.unit, matchedRaw.unit)) {
                return IngredientValidationResult(
                    false,
                    "Unit '${ing.unit}' for '${ing.name}' is incompatible with inventory unit '${matchedRaw.unit}'."
                )
            }
        }
        return IngredientValidationResult(true)
    }

    /**
     * Calculates producible portions for Mode B (Recipe-Driven Availability):
     * floor(min(usableIngredientQty / requiredQtyPerPortion)) with unit conversion.
     */
    fun calculateRecipePortions(
        ingredients: List<ProductIngredient>,
        rawMaterials: List<RawMaterialEntity>
    ): Int {
        if (ingredients.isEmpty()) return 0
        var minPortions = Int.MAX_VALUE
        for (ing in ingredients) {
            if (ing.quantity <= 0.0) return 0
            val raw = rawMaterials.find {
                it.id == ing.rawMaterialId || it.name.equals(ing.name, ignoreCase = true)
            } ?: return 0
            if (raw.currentStock <= 0.0) return 0
            val convertedRequired = UnitConversionEngine.convert(ing.quantity, ing.unit, raw.unit)
                ?: return 0 // Incompatible unit cannot produce valid portions
            if (convertedRequired <= 0.0) continue
            val portions = floor(raw.currentStock / convertedRequired).toInt()
            if (portions < minPortions) {
                minPortions = portions
            }
        }
        return if (minPortions == Int.MAX_VALUE) 0 else minPortions.coerceAtLeast(0)
    }

    /**
     * Evaluates sellable availability respecting Product Type, Stock Calculation Mode,
     * Track Inventory flag, and Allow Out-of-Stock policy.
     */
    fun evaluateAvailability(
        product: ProductEntity,
        rawMaterials: List<RawMaterialEntity>,
        storeTrackStock: Boolean,
        storeAllowOutOfStock: Boolean,
        requestedQuantity: Int = 1
    ): SaleAvailabilityCheck {
        // Non-stock items do not require physical inventory
        if (!storeTrackStock || !product.trackInventory) {
            return SaleAvailabilityCheck(canSell = true, availableUnits = Int.MAX_VALUE)
        }

        val allowOversell = storeAllowOutOfStock || product.allowOutOfStockSale

        return when {
            product.isCalculatedStock -> {
                val ingredients = parseIngredients(product.rawMaterialsJson)
                val portions = calculateRecipePortions(ingredients, rawMaterials)
                val limiting = UnitConversionEngine.getLimitingIngredient(ingredients, rawMaterials)
                val canSell = allowOversell || portions >= requestedQuantity
                val warning = if (portions < requestedQuantity) {
                    if (limiting != null) "Insufficient ingredient stock: low on $limiting (available: $portions)."
                    else "Insufficient ingredient stock (available: $portions)."
                } else null
                SaleAvailabilityCheck(
                    canSell = canSell,
                    availableUnits = portions,
                    limitingIngredientName = limiting,
                    warningMessage = warning
                )
            }
            product.isManualAndRaw -> {
                // Mode A: Finished stock is primary; linked consumables checked against shortage policy
                val finishedStock = product.stockQuantity.coerceAtLeast(0)
                val ingredients = parseIngredients(product.rawMaterialsJson)
                val consumablePortions = if (ingredients.isNotEmpty()) {
                    calculateRecipePortions(ingredients, rawMaterials)
                } else finishedStock
                val limiting = if (ingredients.isNotEmpty()) {
                    UnitConversionEngine.getLimitingIngredient(ingredients, rawMaterials)
                } else null

                val hasFinished = finishedStock >= requestedQuantity
                val hasConsumables = ingredients.isEmpty() || consumablePortions >= requestedQuantity
                val canSell = allowOversell || (hasFinished && hasConsumables)
                val warning = when {
                    !hasFinished -> "${product.name} has only $finishedStock ${product.unit} in finished stock."
                    !hasConsumables -> "Linked material '${limiting ?: "consumable"}' supports only $consumablePortions units."
                    else -> null
                }
                SaleAvailabilityCheck(
                    canSell = canSell,
                    availableUnits = finishedStock,
                    limitingIngredientName = if (!hasConsumables) limiting else null,
                    warningMessage = warning
                )
            }
            else -> {
                val stock = product.stockQuantity.coerceAtLeast(0)
                SaleAvailabilityCheck(
                    canSell = allowOversell || stock >= requestedQuantity,
                    availableUnits = stock,
                    warningMessage = if (stock < requestedQuantity) "${product.name} is out of stock (available: $stock)." else null
                )
            }
        }
    }
}
