package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.CreditDebitNoteEntity
import com.example.data.model.ExpensePaymentEntity
import com.example.data.model.ExpenseSubcategoryEntity
import com.example.data.model.ExpenseVendorEntity
import com.example.data.model.PurchaseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PurchaseDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchase(purchase: PurchaseEntity): Long

    @Update
    suspend fun updatePurchase(purchase: PurchaseEntity)

    @Query("SELECT * FROM purchases WHERE id = :id LIMIT 1")
    suspend fun getPurchaseById(id: Long): PurchaseEntity?

    @Query("SELECT * FROM purchases WHERE purchaseNumber = :purchaseNumber LIMIT 1")
    suspend fun getPurchaseByNumber(purchaseNumber: String): PurchaseEntity?

    @Query("SELECT * FROM purchases ORDER BY invoiceDate DESC, id DESC")
    suspend fun getAllPurchasesSync(): List<PurchaseEntity>

    @Query("UPDATE purchases SET itcEligibility = :itcEligibility WHERE id = :id")
    suspend fun updateItcEligibility(id: Long, itcEligibility: String)

    @Query("UPDATE purchases SET paidAmount = :paidAmount WHERE id = :id")
    suspend fun updatePurchasePaidAmount(id: Long, paidAmount: Double)

    @Query("UPDATE purchases SET status = :status WHERE id = :id")
    suspend fun updatePurchaseStatus(id: Long, status: String)

    @Query("DELETE FROM purchases WHERE id = :id")
    suspend fun deletePurchase(id: Long)

    @Query("SELECT * FROM purchases ORDER BY invoiceDate DESC, id DESC")
    fun getAllPurchases(): Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchases WHERE invoiceDate >= :startTime AND invoiceDate <= :endTime ORDER BY invoiceDate DESC, id DESC")
    fun getPurchasesBetween(startTime: Long, endTime: Long): Flow<List<PurchaseEntity>>

    // --- Expense Payments ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpensePayment(payment: ExpensePaymentEntity): Long

    @Update
    suspend fun updateExpensePayment(payment: ExpensePaymentEntity)

    @Query("SELECT * FROM expense_payments WHERE id = :paymentId LIMIT 1")
    suspend fun getExpensePaymentById(paymentId: Long): ExpensePaymentEntity?

    @Query("SELECT * FROM expense_payments WHERE expenseId = :expenseId ORDER BY paymentDate ASC, id ASC")
    suspend fun getPaymentsForExpenseSync(expenseId: Long): List<ExpensePaymentEntity>

    @Query("SELECT * FROM expense_payments WHERE expenseId = :expenseId ORDER BY paymentDate ASC, id ASC")
    fun getPaymentsForExpenseFlow(expenseId: Long): Flow<List<ExpensePaymentEntity>>

    @Query("SELECT * FROM expense_payments ORDER BY paymentDate DESC, id DESC")
    fun getAllExpensePaymentsFlow(): Flow<List<ExpensePaymentEntity>>

    @Query("SELECT * FROM expense_payments ORDER BY paymentDate DESC, id DESC")
    suspend fun getAllExpensePaymentsSync(): List<ExpensePaymentEntity>

    @Query("DELETE FROM expense_payments WHERE expenseId = :expenseId")
    suspend fun deletePaymentsForExpense(expenseId: Long)

    // --- Expense Vendors ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenseVendor(vendor: ExpenseVendorEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertExpenseVendors(vendors: List<ExpenseVendorEntity>)

    @Query("SELECT * FROM expense_vendors ORDER BY name COLLATE NOCASE ASC")
    fun getAllExpenseVendorsFlow(): Flow<List<ExpenseVendorEntity>>

    @Query("SELECT * FROM expense_vendors ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllExpenseVendorsSync(): List<ExpenseVendorEntity>

    // --- Expense Subcategories ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenseSubcategory(subcategory: ExpenseSubcategoryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertExpenseSubcategories(subcategories: List<ExpenseSubcategoryEntity>)

    @Query("SELECT * FROM expense_subcategories ORDER BY primaryCategory ASC, isDefault DESC, name COLLATE NOCASE ASC")
    fun getAllExpenseSubcategoriesFlow(): Flow<List<ExpenseSubcategoryEntity>>

    @Query("SELECT * FROM expense_subcategories ORDER BY primaryCategory ASC, isDefault DESC, name COLLATE NOCASE ASC")
    suspend fun getAllExpenseSubcategoriesSync(): List<ExpenseSubcategoryEntity>

    // --- Credit / Debit Notes ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCreditDebitNote(note: CreditDebitNoteEntity): Long

    @Query("SELECT * FROM credit_debit_notes ORDER BY timestamp DESC")
    fun getAllCreditDebitNotes(): Flow<List<CreditDebitNoteEntity>>

    @Query("SELECT * FROM credit_debit_notes ORDER BY timestamp DESC")
    suspend fun getAllCreditDebitNotesSync(): List<CreditDebitNoteEntity>

    @Query("SELECT * FROM credit_debit_notes WHERE noteNumber = :noteNumber LIMIT 1")
    suspend fun getCreditDebitNoteByNumber(noteNumber: String): CreditDebitNoteEntity?

    @Query("SELECT * FROM credit_debit_notes WHERE timestamp >= :startTime AND timestamp <= :endTime ORDER BY timestamp DESC")
    fun getCreditDebitNotesBetween(startTime: Long, endTime: Long): Flow<List<CreditDebitNoteEntity>>

    // --- Vendor Credit Transactions ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVendorCreditTransaction(tx: com.example.data.model.VendorCreditTransactionEntity): Long

    @Query("SELECT * FROM vendor_credit_transactions ORDER BY timestamp DESC, id DESC")
    fun getAllVendorCreditTransactionsFlow(): Flow<List<com.example.data.model.VendorCreditTransactionEntity>>

    @Query("SELECT * FROM vendor_credit_transactions ORDER BY timestamp DESC, id DESC")
    suspend fun getAllVendorCreditTransactionsSync(): List<com.example.data.model.VendorCreditTransactionEntity>

    @Query("SELECT * FROM vendor_credit_transactions WHERE vendorId = :vendorId ORDER BY timestamp DESC, id DESC")
    fun getVendorCreditTransactionsForVendorFlow(vendorId: String): Flow<List<com.example.data.model.VendorCreditTransactionEntity>>

    @Query("SELECT * FROM vendor_credit_transactions WHERE vendorId = :vendorId ORDER BY timestamp DESC, id DESC")
    suspend fun getVendorCreditTransactionsForVendorSync(vendorId: String): List<com.example.data.model.VendorCreditTransactionEntity>
}
