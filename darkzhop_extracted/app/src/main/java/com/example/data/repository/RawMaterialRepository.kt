package com.example.data.repository

import com.example.data.local.RawMaterialDao
import com.example.data.model.ProductIngredient
import com.example.data.model.RawMaterialEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object RawMaterialRepository {
    private var dao: RawMaterialDao? = null
    private val scope = CoroutineScope(Dispatchers.IO)

    private val _rawMaterials = MutableStateFlow<List<RawMaterialEntity>>(emptyList())
    val rawMaterials: StateFlow<List<RawMaterialEntity>> = _rawMaterials.asStateFlow()

    fun init(rawMaterialDao: RawMaterialDao) {
        dao = rawMaterialDao
        scope.launch {
            rawMaterialDao.getAllRawMaterialsFlow().collect { list ->
                _rawMaterials.value = list
            }
        }
    }

    fun getAllRawMaterials(): List<RawMaterialEntity> {
        return _rawMaterials.value
    }

    fun addRawMaterial(material: RawMaterialEntity): RawMaterialEntity {
        val currentList = _rawMaterials.value.toMutableList()
        val finalMaterial = if (material.id.isBlank() || material.id.startsWith("RM-TEMP")) {
            "RM-%02d".format(currentList.size + 1).let { material.copy(id = it) }
        } else {
            material
        }
        val existingIndex = currentList.indexOfFirst { it.id == finalMaterial.id || it.name.equals(finalMaterial.name, ignoreCase = true) }
        if (existingIndex >= 0) {
            currentList[existingIndex] = finalMaterial
        } else {
            currentList.add(finalMaterial)
        }
        _rawMaterials.value = currentList

        dao?.let { d ->
            scope.launch {
                d.insertRawMaterial(finalMaterial)
            }
        }
        return finalMaterial
    }

    fun findById(id: String): RawMaterialEntity? {
        return _rawMaterials.value.find { it.id == id }
    }

    fun deductStockForProductIngredients(ingredients: List<ProductIngredient>, multiplier: Int = 1) {
        val currentList = _rawMaterials.value.toMutableList()
        for (ingredient in ingredients) {
            val idx = currentList.indexOfFirst { it.id == ingredient.rawMaterialId || it.name.equals(ingredient.name, ignoreCase = true) }
            if (idx >= 0) {
                val current = currentList[idx]
                val convertedDeduction = com.example.data.util.UnitConversionEngine.convert(
                    quantity = ingredient.quantity * multiplier,
                    fromUnit = ingredient.unit,
                    toUnit = current.unit
                ) ?: (ingredient.quantity * multiplier)
                val newStock = (current.currentStock - convertedDeduction).coerceAtLeast(0.0)
                val updated = current.copy(currentStock = newStock)
                currentList[idx] = updated
                dao?.let { d ->
                    scope.launch {
                        d.updateRawMaterial(updated)
                    }
                }
            }
        }
        _rawMaterials.value = currentList
    }
}
