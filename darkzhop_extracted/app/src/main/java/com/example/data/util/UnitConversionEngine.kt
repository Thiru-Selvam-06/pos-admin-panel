package com.example.data.util

import com.example.data.model.ProductIngredient
import com.example.data.model.RawMaterialEntity
import kotlin.math.floor

enum class UnitDimension {
    WEIGHT,
    VOLUME,
    COUNT,
    OTHER
}

object UnitConversionEngine {

    fun getDimension(unit: String): UnitDimension {
        val clean = unit.trim().lowercase()
        return when {
            clean in listOf("mg", "milligram", "milligrams") -> UnitDimension.WEIGHT
            clean in listOf("g", "gram", "grams", "gm") -> UnitDimension.WEIGHT
            clean in listOf("kg", "kilogram", "kilograms") -> UnitDimension.WEIGHT
            
            clean in listOf("ml", "milliliter", "milliliters", "millilitre", "millilitres") -> UnitDimension.VOLUME
            clean in listOf("l", "liter", "liters", "litre", "litres") -> UnitDimension.VOLUME
            clean in listOf("tbsp", "tablespoon", "tablespoons") -> UnitDimension.VOLUME
            clean in listOf("tsp", "teaspoon", "teaspoons") -> UnitDimension.VOLUME

            clean in listOf("pcs", "pc", "piece", "pieces", "unit", "units", "box", "boxes", "packet", "packets", "cup", "cups", "bottle", "bottles", "plate", "plates", "portion", "portions", "item", "items") -> UnitDimension.COUNT
            else -> UnitDimension.OTHER
        }
    }

    /**
     * Converts a quantity to its dimension's base unit.
     * Weight -> grams (g)
     * Volume -> milliliters (ml)
     * Count -> 1.0 unit count
     */
    fun toBaseUnit(quantity: Double, unit: String): Double {
        val clean = unit.trim().lowercase()
        return when (clean) {
            // Weight -> Base: g
            "mg", "milligram", "milligrams" -> quantity * 0.001
            "g", "gram", "grams", "gm" -> quantity
            "kg", "kilogram", "kilograms" -> quantity * 1000.0

            // Volume -> Base: ml
            "ml", "milliliter", "milliliters", "millilitre", "millilitres" -> quantity
            "l", "liter", "liters", "litre", "litres" -> quantity * 1000.0
            "tbsp", "tablespoon", "tablespoons" -> quantity * 15.0
            "tsp", "teaspoon", "teaspoons" -> quantity * 5.0

            // Count / Other -> Base: 1.0
            else -> quantity
        }
    }

    /**
     * Converts from base quantity to target unit.
     */
    fun fromBaseUnit(baseQuantity: Double, targetUnit: String): Double {
        val clean = targetUnit.trim().lowercase()
        return when (clean) {
            // Weight from g
            "mg", "milligram", "milligrams" -> baseQuantity / 0.001
            "g", "gram", "grams", "gm" -> baseQuantity
            "kg", "kilogram", "kilograms" -> baseQuantity / 1000.0

            // Volume from ml
            "ml", "milliliter", "milliliters", "millilitre", "millilitres" -> baseQuantity
            "l", "liter", "liters", "litre", "litres" -> baseQuantity / 1000.0
            "tbsp", "tablespoon", "tablespoons" -> baseQuantity / 15.0
            "tsp", "teaspoon", "teaspoons" -> baseQuantity / 5.0

            // Count / Other
            else -> baseQuantity
        }
    }

    fun areUnitsCompatible(unit1: String, unit2: String): Boolean {
        val dim1 = getDimension(unit1)
        val dim2 = getDimension(unit2)
        if (dim1 == UnitDimension.OTHER || dim2 == UnitDimension.OTHER) {
            return unit1.trim().equals(unit2.trim(), ignoreCase = true)
        }
        return dim1 == dim2
    }

    /**
     * Converts a quantity from one unit to another compatible unit.
     * Returns null if dimensions are incompatible.
     */
    fun convert(quantity: Double, fromUnit: String, toUnit: String): Double? {
        if (!areUnitsCompatible(fromUnit, toUnit)) return null
        val base = toBaseUnit(quantity, fromUnit)
        return fromBaseUnit(base, toUnit)
    }

    /**
     * Calculates producible units given recipe ingredients and current raw materials.
     * Formula: minOf(floor(availableBaseQty / requiredBaseQtyPerUnit)) across all ingredients.
     */
    fun calculateProducibleUnits(
        ingredients: List<ProductIngredient>,
        rawMaterials: List<RawMaterialEntity>
    ): Int {
        if (ingredients.isEmpty()) return 0
        var minUnits = Int.MAX_VALUE

        for (ingredient in ingredients) {
            val raw = rawMaterials.find { 
                it.id == ingredient.rawMaterialId || it.name.equals(ingredient.name, ignoreCase = true) 
            }
            if (raw == null || raw.currentStock <= 0.0 || ingredient.quantity <= 0.0) {
                return 0
            }

            val availableBase = toBaseUnit(raw.currentStock, raw.unit)
            val requiredBase = toBaseUnit(ingredient.quantity, ingredient.unit)

            if (requiredBase <= 0.0) continue

            val possible = floor(availableBase / requiredBase).toInt()
            if (possible < minUnits) {
                minUnits = possible
            }
        }

        return if (minUnits == Int.MAX_VALUE) 0 else minUnits.coerceAtLeast(0)
    }

    /**
     * Identifies the limiting raw material / ingredient name.
     */
    fun getLimitingIngredient(
        ingredients: List<ProductIngredient>,
        rawMaterials: List<RawMaterialEntity>
    ): String? {
        if (ingredients.isEmpty()) return null
        var minUnits = Double.MAX_VALUE
        var limitingName: String? = null

        for (ingredient in ingredients) {
            val raw = rawMaterials.find { 
                it.id == ingredient.rawMaterialId || it.name.equals(ingredient.name, ignoreCase = true) 
            }
            if (raw == null) {
                return ingredient.name
            }

            val availableBase = toBaseUnit(raw.currentStock, raw.unit)
            val requiredBase = toBaseUnit(ingredient.quantity, ingredient.unit)

            if (requiredBase <= 0.0) continue

            val possible = availableBase / requiredBase
            if (possible < minUnits) {
                minUnits = possible
                limitingName = raw.name
            }
        }

        return limitingName
    }

    /**
     * Calculates estimated ingredient cost per product unit from raw materials' purchase unit costs.
     */
    fun calculateEstimatedIngredientCost(
        ingredients: List<ProductIngredient>,
        rawMaterials: List<RawMaterialEntity>
    ): Double {
        if (ingredients.isEmpty()) return 0.0
        var totalCost = 0.0

        for (ingredient in ingredients) {
            val raw = rawMaterials.find { 
                it.id == ingredient.rawMaterialId || it.name.equals(ingredient.name, ignoreCase = true) 
            } ?: continue

            // Determine raw material unit cost per base unit
            val rawBaseUnitQuantity = toBaseUnit(1.0, raw.unit)
            val costPerBase = if (rawBaseUnitQuantity > 0) raw.unitCost / rawBaseUnitQuantity else 0.0

            // Ingredient base quantity required
            val ingredientBaseQuantity = toBaseUnit(ingredient.quantity, ingredient.unit)
            val itemCost = ingredientBaseQuantity * costPerBase
            totalCost += itemCost
        }

        return totalCost
    }
}
