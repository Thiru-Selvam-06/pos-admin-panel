package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.InventoryMovementEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface InventoryMovementDao {

    @Query("SELECT * FROM inventory_movements ORDER BY timestamp DESC")
    fun getAllMovementsFlow(): Flow<List<InventoryMovementEntity>>

    @Query("SELECT * FROM inventory_movements ORDER BY timestamp DESC")
    suspend fun getAllMovementsSync(): List<InventoryMovementEntity>

    @Query("SELECT * FROM inventory_movements WHERE entityId = :entityId ORDER BY timestamp DESC")
    fun getMovementsByEntity(entityId: String): Flow<List<InventoryMovementEntity>>

    @Query("SELECT * FROM inventory_movements WHERE entityType = :entityType ORDER BY timestamp DESC")
    fun getMovementsByEntityType(entityType: String): Flow<List<InventoryMovementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovement(movement: InventoryMovementEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovements(movements: List<InventoryMovementEntity>)

    @Query("DELETE FROM inventory_movements")
    suspend fun clearAll()
}
