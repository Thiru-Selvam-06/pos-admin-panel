package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.CategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    fun getAllCategoriesFlow(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    suspend fun getAllCategories(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getCategoryById(id: String): CategoryEntity?

    @Query("SELECT * FROM categories WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getCategoryByName(name: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Update
    suspend fun updateCategory(category: CategoryEntity)

    @Query("UPDATE categories SET name = :newName WHERE id = :id")
    suspend fun updateCategoryName(id: String, newName: String)

    @Query("UPDATE categories SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateCategorySortOrder(id: String, sortOrder: Int)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategory(id: String)

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun getCategoryCount(): Int

    @Query("SELECT * FROM categories WHERE parentCategoryId IS NULL OR parentCategoryId = '' ORDER BY sortOrder ASC, name ASC")
    fun getParentCategoriesFlow(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE parentCategoryId = :parentId ORDER BY sortOrder ASC, name ASC")
    fun getSubcategoriesFlow(parentId: String): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE parentCategoryId = :parentId ORDER BY sortOrder ASC, name ASC")
    suspend fun getSubcategories(parentId: String): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE parentCategoryId = :parentId AND LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getSubcategoryByName(parentId: String, name: String): CategoryEntity?

    @Query("SELECT COUNT(*) FROM products WHERE isArchived = 0 AND (categoryId = :categoryId OR LOWER(category) = LOWER(:categoryName))")
    suspend fun countProductsInCategory(categoryId: String, categoryName: String): Int

    @Query("SELECT COUNT(*) FROM products WHERE isArchived = 0 AND subcategoryId = :subcategoryId")
    suspend fun countProductsInSubcategory(subcategoryId: String): Int

    @Query("UPDATE products SET category = :newName WHERE category = :oldName")
    suspend fun updateProductsCategoryName(oldName: String, newName: String)

    @Query("UPDATE products SET category = :newName WHERE categoryId = :categoryId")
    suspend fun updateProductsCategoryNameById(categoryId: String, newName: String)

    @Query("UPDATE products SET subcategoryName = :newName WHERE subcategoryId = :subcategoryId")
    suspend fun updateProductsSubcategoryNameById(subcategoryId: String, newName: String)

    @Query("UPDATE sale_items SET category = :newName WHERE category = :oldName")
    suspend fun updateSaleItemsCategoryName(oldName: String, newName: String)
}
