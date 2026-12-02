package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.model.RefundRecordEntity
import com.example.data.model.SalesReturnEntity
import com.example.data.model.SalesReturnItemEntity
import com.example.data.model.SalesReturnWithItems
import kotlinx.coroutines.flow.Flow

@Dao
interface ReturnsRefundsDao {

    // =========================================================================
    // SALES RETURNS (Goods / Inventory Return Ledger)
    // =========================================================================

    @Transaction
    @Query("SELECT * FROM sales_returns ORDER BY timestamp DESC, id DESC")
    fun getAllReturnsWithItemsFlow(): Flow<List<SalesReturnWithItems>>

    @Transaction
    @Query("SELECT * FROM sales_returns ORDER BY timestamp DESC, id DESC")
    suspend fun getAllReturnsWithItemsSync(): List<SalesReturnWithItems>

    @Transaction
    @Query("SELECT * FROM sales_returns WHERE saleId = :saleId ORDER BY timestamp DESC, id DESC")
    fun getReturnsForSaleFlow(saleId: Long): Flow<List<SalesReturnWithItems>>

    @Transaction
    @Query("SELECT * FROM sales_returns WHERE saleId = :saleId ORDER BY timestamp ASC, id ASC")
    suspend fun getReturnsForSaleSync(saleId: Long): List<SalesReturnWithItems>

    @Transaction
    @Query("SELECT * FROM sales_returns WHERE id = :returnId LIMIT 1")
    suspend fun getReturnWithItemsById(returnId: Long): SalesReturnWithItems?

    @Query("SELECT * FROM sales_returns WHERE operationKey = :operationKey LIMIT 1")
    suspend fun getReturnByOperationKey(operationKey: String): SalesReturnEntity?

    @Query("SELECT COUNT(*) FROM sales_returns WHERE saleId = :saleId")
    suspend fun countReturnsForSale(saleId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReturnHeader(entity: SalesReturnEntity): Long

    @Update
    suspend fun updateReturnHeader(entity: SalesReturnEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReturnItems(items: List<SalesReturnItemEntity>)

    @Query("SELECT * FROM sales_return_items WHERE id = :itemId LIMIT 1")
    suspend fun getReturnItemById(itemId: Long): SalesReturnItemEntity?

    @Update
    suspend fun updateReturnItem(item: SalesReturnItemEntity)

    @Query(
        """
        SELECT COALESCE(SUM(sri.returnedQuantity), 0.0)
        FROM sales_return_items sri
        INNER JOIN sales_returns sr ON sr.id = sri.returnId
        WHERE sri.saleItemId = :saleItemId AND sr.status != 'REVERSED'
        """
    )
    suspend fun getTotalReturnedQtyForSaleItem(saleItemId: Long): Double

    @Query("DELETE FROM sales_return_items")
    suspend fun clearAllReturnItems()

    @Query("DELETE FROM sales_returns")
    suspend fun clearAllReturns()

    // =========================================================================
    // FINANCIAL REFUND RECORDS (Money Payable / Disbursed Ledger)
    // =========================================================================

    @Query("SELECT * FROM refund_records ORDER BY createdAt DESC, id DESC")
    fun getAllRefundsFlow(): Flow<List<RefundRecordEntity>>

    @Query("SELECT * FROM refund_records ORDER BY createdAt DESC, id DESC")
    suspend fun getAllRefundsSync(): List<RefundRecordEntity>

    @Query("SELECT * FROM refund_records WHERE saleId = :saleId ORDER BY createdAt DESC, id DESC")
    fun getRefundsForSaleFlow(saleId: Long): Flow<List<RefundRecordEntity>>

    @Query("SELECT * FROM refund_records WHERE saleId = :saleId ORDER BY createdAt ASC, id ASC")
    suspend fun getRefundsForSaleSync(saleId: Long): List<RefundRecordEntity>

    @Query("SELECT * FROM refund_records WHERE returnId = :returnId ORDER BY createdAt ASC, id ASC")
    suspend fun getRefundsForReturnSync(returnId: Long): List<RefundRecordEntity>

    @Query("SELECT * FROM refund_records WHERE id = :refundId LIMIT 1")
    suspend fun getRefundById(refundId: Long): RefundRecordEntity?

    @Query("SELECT * FROM refund_records WHERE operationKey = :operationKey LIMIT 1")
    suspend fun getRefundByOperationKey(operationKey: String): RefundRecordEntity?

    @Query("SELECT COUNT(*) FROM refund_records WHERE saleId = :saleId")
    suspend fun countRefundsForSale(saleId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRefundRecord(record: RefundRecordEntity): Long

    @Update
    suspend fun updateRefundRecord(record: RefundRecordEntity)

    @Query("DELETE FROM refund_records")
    suspend fun clearAllRefunds()
}
