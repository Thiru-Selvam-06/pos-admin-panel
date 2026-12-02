package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.ProductInventoryLotEntity
import com.example.data.model.ProductVariantEntity
import com.example.data.model.WholesalePriceTierEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductModernizationDao {

    // ==================== PRODUCT VARIANTS ====================

    @Query("SELECT * FROM product_variants ORDER BY productId ASC, id ASC")
    fun getAllVariantsFlow(): Flow<List<ProductVariantEntity>>

    @Query("SELECT * FROM product_variants ORDER BY productId ASC, id ASC")
    suspend fun getAllVariants(): List<ProductVariantEntity>

    @Query("SELECT * FROM product_variants WHERE productId = :productId ORDER BY id ASC")
    fun getVariantsForProductFlow(productId: Long): Flow<List<ProductVariantEntity>>

    @Query("SELECT * FROM product_variants WHERE productId = :productId ORDER BY id ASC")
    suspend fun getVariantsForProduct(productId: Long): List<ProductVariantEntity>

    @Query("SELECT * FROM product_variants WHERE id = :variantId LIMIT 1")
    suspend fun getVariantById(variantId: Long): ProductVariantEntity?

    @Query("SELECT * FROM product_variants WHERE isActive = 1 AND (LOWER(barcode) = LOWER(:code) OR LOWER(sku) = LOWER(:code)) LIMIT 1")
    suspend fun getVariantByBarcodeOrSku(code: String): ProductVariantEntity?

    @Query("SELECT * FROM product_variants WHERE LOWER(barcode) = LOWER(:barcode) AND barcode != '' LIMIT 1")
    suspend fun findVariantByBarcode(barcode: String): ProductVariantEntity?

    @Query("SELECT * FROM product_variants WHERE LOWER(sku) = LOWER(:sku) AND sku != '' LIMIT 1")
    suspend fun findVariantBySku(sku: String): ProductVariantEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVariant(variant: ProductVariantEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVariants(variants: List<ProductVariantEntity>): List<Long>

    @Update
    suspend fun updateVariant(variant: ProductVariantEntity)

    @Query("UPDATE product_variants SET stockQuantity = stockQuantity + :delta WHERE id = :variantId")
    suspend fun adjustVariantStock(variantId: Long, delta: Int)

    @Query("DELETE FROM product_variants WHERE id = :variantId")
    suspend fun deleteVariantById(variantId: Long)

    @Query("DELETE FROM product_variants WHERE productId = :productId")
    suspend fun deleteVariantsForProduct(productId: Long)

    @Query("SELECT COUNT(*) FROM product_variants WHERE isActive = 1")
    suspend fun getActiveVariantCount(): Int

    // ==================== WHOLESALE PRICE TIERS ====================

    @Query("SELECT * FROM wholesale_price_tiers ORDER BY productId ASC, minQuantity ASC")
    fun getAllWholesaleTiersFlow(): Flow<List<WholesalePriceTierEntity>>

    @Query("SELECT * FROM wholesale_price_tiers ORDER BY productId ASC, minQuantity ASC")
    suspend fun getAllWholesaleTiers(): List<WholesalePriceTierEntity>

    @Query("SELECT * FROM wholesale_price_tiers WHERE productId = :productId ORDER BY minQuantity ASC")
    suspend fun getWholesaleTiersForProduct(productId: Long): List<WholesalePriceTierEntity>

    @Query("SELECT * FROM wholesale_price_tiers WHERE productId = :productId ORDER BY minQuantity ASC")
    fun getWholesaleTiersForProductFlow(productId: Long): Flow<List<WholesalePriceTierEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWholesaleTier(tier: WholesalePriceTierEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWholesaleTiers(tiers: List<WholesalePriceTierEntity>): List<Long>

    @Update
    suspend fun updateWholesaleTier(tier: WholesalePriceTierEntity)

    @Query("DELETE FROM wholesale_price_tiers WHERE id = :tierId")
    suspend fun deleteWholesaleTierById(tierId: Long)

    @Query("DELETE FROM wholesale_price_tiers WHERE productId = :productId")
    suspend fun deleteWholesaleTiersForProduct(productId: Long)

    @Query("SELECT COUNT(*) FROM wholesale_price_tiers WHERE isActive = 1")
    suspend fun getActiveWholesaleTierCount(): Int

    // ==================== INVENTORY LOTS (BATCH & EXPIRY) ====================

    @Query("SELECT * FROM product_inventory_lots ORDER BY expiryDate ASC, id ASC")
    fun getAllInventoryLotsFlow(): Flow<List<ProductInventoryLotEntity>>

    @Query("SELECT * FROM product_inventory_lots ORDER BY expiryDate ASC, id ASC")
    suspend fun getAllInventoryLots(): List<ProductInventoryLotEntity>

    @Query("SELECT * FROM product_inventory_lots WHERE productId = :productId ORDER BY expiryDate ASC, id ASC")
    suspend fun getLotsForProduct(productId: Long): List<ProductInventoryLotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInventoryLot(lot: ProductInventoryLotEntity): Long

    @Update
    suspend fun updateInventoryLot(lot: ProductInventoryLotEntity)

    @Query("DELETE FROM product_inventory_lots WHERE productId = :productId")
    suspend fun deleteLotsForProduct(productId: Long)

    @Query("DELETE FROM product_variants")
    suspend fun clearAllVariants()

    @Query("DELETE FROM wholesale_price_tiers")
    suspend fun clearAllWholesaleTiers()

    @Query("DELETE FROM product_inventory_lots")
    suspend fun clearAllInventoryLots()

    // ==================== PRODUCT PROMOTIONS & VOUCHERS (v20) ====================

    @Query("SELECT * FROM product_promotions ORDER BY productId ASC, id ASC")
    fun getAllPromotionsFlow(): Flow<List<com.example.data.model.ProductPromotionEntity>>

    @Query("SELECT * FROM product_promotions ORDER BY productId ASC, id ASC")
    suspend fun getAllPromotions(): List<com.example.data.model.ProductPromotionEntity>

    @Query("SELECT * FROM product_promotions WHERE productId = :productId ORDER BY id ASC")
    suspend fun getPromotionsForProduct(productId: Long): List<com.example.data.model.ProductPromotionEntity>

    @Query("SELECT * FROM product_promotions WHERE UPPER(voucherCode) = UPPER(:code) AND voucherCode != '' LIMIT 1")
    suspend fun findPromotionByVoucherCode(code: String): com.example.data.model.ProductPromotionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPromotion(promotion: com.example.data.model.ProductPromotionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPromotions(promotions: List<com.example.data.model.ProductPromotionEntity>): List<Long>

    @Query("DELETE FROM product_promotions WHERE productId = :productId")
    suspend fun deletePromotionsForProduct(productId: Long)

    @Query("SELECT COUNT(*) FROM product_promotions WHERE isActive = 1")
    suspend fun getActivePromotionCount(): Int

    @Query("DELETE FROM product_promotions")
    suspend fun clearAllPromotions()
}
