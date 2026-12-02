package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "raw_materials")
data class RawMaterialEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String = "Ingredients",
    val currentStock: Double,
    val unit: String,
    val minStock: Double = 500.0,
    val unitCost: Double = 0.0,
    val batchNo: String = "RM001",
    val iconType: String = "powder",
    val colorHex: String = "#92400E",
    val supplier: String = "",
    val notes: String = "",
    val emoji: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

typealias RawMaterial = RawMaterialEntity

data class ProductIngredient(
    val rawMaterialId: String,
    val name: String,
    val quantity: Double,
    val unit: String,
    val iconType: String = "powder",
    val colorHex: String = "#92400E"
)
