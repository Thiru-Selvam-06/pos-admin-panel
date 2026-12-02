package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class MovementType {
    SALE,
    RETURN,
    PURCHASE,
    WASTAGE,
    MANUAL_ADJUSTMENT,
    CORRECTION,
    INITIAL_STOCK
}

@Entity(tableName = "inventory_movements")
data class InventoryMovementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entityId: String,
    val entityType: String, // "PRODUCT" or "RAW_MATERIAL"
    val entityName: String,
    val movementType: String, // from MovementType.name
    val quantityBefore: Double,
    val quantityChange: Double,
    val quantityAfter: Double,
    val unit: String,
    val referenceId: String = "", // e.g. "Bill #REC-12345"
    val reason: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val staffName: String = "Admin"
)
