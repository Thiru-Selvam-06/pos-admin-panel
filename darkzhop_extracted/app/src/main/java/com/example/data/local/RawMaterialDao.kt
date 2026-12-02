package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.RawMaterialEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RawMaterialDao {

    @Query("SELECT * FROM raw_materials ORDER BY name ASC")
    fun getAllRawMaterialsFlow(): Flow<List<RawMaterialEntity>>

    @Query("SELECT * FROM raw_materials ORDER BY name ASC")
    suspend fun getAllRawMaterials(): List<RawMaterialEntity>

    @Query("SELECT * FROM raw_materials WHERE id = :id LIMIT 1")
    suspend fun getRawMaterialById(id: String): RawMaterialEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRawMaterial(rawMaterial: RawMaterialEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRawMaterials(rawMaterials: List<RawMaterialEntity>)

    @Update
    suspend fun updateRawMaterial(rawMaterial: RawMaterialEntity)

    @Query("UPDATE raw_materials SET currentStock = currentStock + :delta, updatedAt = :updatedAt WHERE id = :id")
    suspend fun adjustStock(id: String, delta: Double, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM raw_materials WHERE id = :id")
    suspend fun deleteRawMaterial(id: String)

    @Query("DELETE FROM raw_materials")
    suspend fun clearAll()
}
