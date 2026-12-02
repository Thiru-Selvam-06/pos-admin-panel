package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.LoyaltySettingsEntity
import com.example.data.model.LoyaltyTransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LoyaltyDao {
    @Query("SELECT * FROM loyalty_settings WHERE id = 1 LIMIT 1")
    fun getSettingsFlow(): Flow<LoyaltySettingsEntity?>

    @Query("SELECT * FROM loyalty_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettings(): LoyaltySettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSettings(settings: LoyaltySettingsEntity)

    @Query("SELECT * FROM loyalty_transactions WHERE customerId = :customerId ORDER BY timestamp DESC")
    fun getTransactionsForCustomerFlow(customerId: String): Flow<List<LoyaltyTransactionEntity>>

    @Query("SELECT * FROM loyalty_transactions WHERE customerId = :customerId ORDER BY timestamp DESC")
    suspend fun getTransactionsForCustomer(customerId: String): List<LoyaltyTransactionEntity>

    @Query("SELECT * FROM loyalty_transactions ORDER BY timestamp DESC")
    fun getAllTransactionsFlow(): Flow<List<LoyaltyTransactionEntity>>

    @Query("SELECT * FROM loyalty_transactions ORDER BY timestamp DESC")
    suspend fun getAllTransactionsSync(): List<LoyaltyTransactionEntity>

    @Query("SELECT * FROM loyalty_transactions WHERE saleId = :saleId")
    suspend fun getTransactionsForSale(saleId: Long): List<LoyaltyTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: LoyaltyTransactionEntity): Long

    @Query("DELETE FROM loyalty_transactions")
    suspend fun clearAllTransactions()
}
