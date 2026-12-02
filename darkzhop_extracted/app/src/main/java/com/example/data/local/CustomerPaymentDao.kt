package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.CustomerPaymentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerPaymentDao {
    @Query("SELECT * FROM customer_payments ORDER BY timestamp DESC")
    fun getAllPaymentsFlow(): Flow<List<CustomerPaymentEntity>>

    @Query("SELECT * FROM customer_payments ORDER BY timestamp DESC")
    suspend fun getAllPayments(): List<CustomerPaymentEntity>

    @Query("SELECT * FROM customer_payments WHERE customerName = :customerName ORDER BY timestamp ASC")
    fun getPaymentsForCustomerFlow(customerName: String): Flow<List<CustomerPaymentEntity>>

    @Query("SELECT * FROM customer_payments WHERE customerName = :customerName ORDER BY timestamp ASC")
    suspend fun getPaymentsForCustomer(customerName: String): List<CustomerPaymentEntity>

    @Query("""
        SELECT * FROM customer_payments 
        WHERE (:customerId != '' AND customerId = :customerId) 
           OR (:customerName != '' AND LOWER(customerName) = LOWER(:customerName))
        ORDER BY timestamp ASC
    """)
    fun getPaymentsForCustomerIdOrNameFlow(customerId: String, customerName: String): Flow<List<CustomerPaymentEntity>>

    @Query("""
        SELECT * FROM customer_payments 
        WHERE (:customerId != '' AND customerId = :customerId) 
           OR (:customerName != '' AND LOWER(customerName) = LOWER(:customerName))
        ORDER BY timestamp ASC
    """)
    suspend fun getPaymentsForCustomerIdOrName(customerId: String, customerName: String): List<CustomerPaymentEntity>

    @Query("SELECT * FROM customer_payments WHERE id = :paymentId LIMIT 1")
    suspend fun getPaymentById(paymentId: Long): CustomerPaymentEntity?

    @Query("SELECT * FROM customer_payments WHERE paymentNumber = :paymentNumber LIMIT 1")
    suspend fun getPaymentByNumber(paymentNumber: String): CustomerPaymentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: CustomerPaymentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayments(payments: List<CustomerPaymentEntity>)

    @Update
    suspend fun updatePayment(payment: CustomerPaymentEntity)

    @Query("""
        UPDATE customer_payments 
        SET isReversed = 1, 
            reversalTimestamp = :reversalTimestamp, 
            reversedBy = :reversedBy, 
            reversalReason = :reversalReason 
        WHERE id = :paymentId
    """)
    suspend fun reversePayment(
        paymentId: Long,
        reversalTimestamp: Long,
        reversedBy: String,
        reversalReason: String
    )

    @Query("DELETE FROM customer_payments")
    suspend fun clearAllPayments()
}
