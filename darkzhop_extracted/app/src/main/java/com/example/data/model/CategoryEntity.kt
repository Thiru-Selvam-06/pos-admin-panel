package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Persistent category entity for POS Catalogue and Billing product categorization.
 * Maintains stable category identity, user-defined sort order, and display properties.
 */
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val sortOrder: Int = 0,
    val colorHex: String = "#4F46E5",
    val iconName: String = "category",
    val isSystem: Boolean = false,
    val parentCategoryId: String? = null
) {
    val isSubcategory: Boolean
        get() = !parentCategoryId.isNullOrBlank()
}
