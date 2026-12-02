package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.cloud.CloudAppSessionMode
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import com.example.data.model.CategoryEntity
import com.example.data.model.CreditDebitNoteEntity
import com.example.data.model.CustomerEntity
import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.ExpensePaymentEntity
import com.example.data.model.ExpenseSubcategoryEntity
import com.example.data.model.ExpenseVendorEntity
import com.example.data.model.InventoryMovementEntity
import com.example.data.model.ProductEntity
import com.example.data.model.PurchaseEntity
import com.example.data.model.RawMaterialEntity
import com.example.data.model.SaleEntity
import com.example.data.model.SaleItemEntity
import com.example.data.model.StoreSettingsEntity
import com.example.data.model.StaffEntity
import com.example.data.model.StaffAttendanceEntity
import com.example.data.model.StaffPayrollEntity
import com.example.data.model.LoyaltySettingsEntity
import com.example.data.model.LoyaltyTransactionEntity
import com.example.data.model.CashSessionEntity
import com.example.data.model.CashDrawerMovementEntity
import com.example.data.model.TutorialProgressEntity
import com.example.data.model.FeedbackEntity
import com.example.data.model.ProblemReportEntity
import com.example.data.model.PrintJobEntity
import com.example.data.model.RefundRecordEntity
import com.example.data.model.SalesReturnEntity
import com.example.data.model.SalesReturnItemEntity
import com.example.data.model.ProductVariantEntity
import com.example.data.model.WholesalePriceTierEntity
import com.example.data.model.ProductInventoryLotEntity
import com.example.data.model.ProductPromotionEntity
import com.example.data.model.CloudSyncOutboxEntity
import com.example.data.model.CloudRecordRevisionEntity
import com.example.data.model.CloudSyncCheckpointStateEntity
import com.example.data.model.CloudAppliedOperationEntity

@Database(
    entities = [
        ProductEntity::class,
        SaleEntity::class,
        SaleItemEntity::class,
        StoreSettingsEntity::class,
        RawMaterialEntity::class,
        InventoryMovementEntity::class,
        PurchaseEntity::class,
        CreditDebitNoteEntity::class,
        CustomerPaymentEntity::class,
        CustomerEntity::class,
        CategoryEntity::class,
        ExpensePaymentEntity::class,
        ExpenseVendorEntity::class,
        ExpenseSubcategoryEntity::class,
        com.example.data.model.VendorCreditTransactionEntity::class,
        StaffEntity::class,
        StaffAttendanceEntity::class,
        StaffPayrollEntity::class,
        LoyaltySettingsEntity::class,
        LoyaltyTransactionEntity::class,
        CashSessionEntity::class,
        CashDrawerMovementEntity::class,
        TutorialProgressEntity::class,
        FeedbackEntity::class,
        ProblemReportEntity::class,
        PrintJobEntity::class,
        SalesReturnEntity::class,
        SalesReturnItemEntity::class,
        RefundRecordEntity::class,
        ProductVariantEntity::class,
        WholesalePriceTierEntity::class,
        ProductInventoryLotEntity::class,
        ProductPromotionEntity::class,
        CloudSyncOutboxEntity::class,
        CloudRecordRevisionEntity::class,
        CloudSyncCheckpointStateEntity::class,
        CloudAppliedOperationEntity::class
    ],
    version = 21,
    exportSchema = false
)
abstract class PosDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun saleDao(): SaleDao
    abstract fun settingsDao(): SettingsDao
    abstract fun rawMaterialDao(): RawMaterialDao
    abstract fun inventoryMovementDao(): InventoryMovementDao
    abstract fun purchaseDao(): PurchaseDao
    abstract fun customerPaymentDao(): CustomerPaymentDao
    abstract fun customerDao(): CustomerDao
    abstract fun categoryDao(): CategoryDao
    abstract fun staffDao(): StaffDao
    abstract fun loyaltyDao(): LoyaltyDao
    abstract fun masterUpdateDao(): MasterUpdateDao
    abstract fun returnsRefundsDao(): ReturnsRefundsDao
    abstract fun productModernizationDao(): ProductModernizationDao
    abstract fun syncOutboxDao(): SyncOutboxDao

    companion object {
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try {
                    db.execSQL("ALTER TABLE store_settings ADD COLUMN lowStockThreshold INTEGER NOT NULL DEFAULT 5")
                } catch (_: Exception) {}
                try {
                    db.execSQL("ALTER TABLE store_settings ADD COLUMN lowStockAlertEnabled INTEGER NOT NULL DEFAULT 1")
                } catch (_: Exception) {}
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try {
                    db.execSQL("ALTER TABLE products ADD COLUMN useRawMaterials INTEGER NOT NULL DEFAULT 0")
                } catch (_: Exception) {}
                try {
                    db.execSQL("ALTER TABLE products ADD COLUMN rawMaterialsJson TEXT NOT NULL DEFAULT ''")
                } catch (_: Exception) {}
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try {
                    db.execSQL("ALTER TABLE products ADD COLUMN inventoryStrategy TEXT NOT NULL DEFAULT 'MANUAL'")
                } catch (_: Exception) {}
                try {
                    db.execSQL("UPDATE products SET inventoryStrategy = CASE WHEN useRawMaterials = 1 THEN 'MANUAL_AND_RAW' ELSE 'MANUAL' END")
                } catch (_: Exception) {}
                try {
                    db.execSQL("ALTER TABLE sale_items ADD COLUMN recipeSnapshot TEXT NOT NULL DEFAULT ''")
                } catch (_: Exception) {}
                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS raw_materials (
                            id TEXT NOT NULL PRIMARY KEY,
                            name TEXT NOT NULL,
                            category TEXT NOT NULL DEFAULT 'Ingredients',
                            currentStock REAL NOT NULL DEFAULT 0.0,
                            unit TEXT NOT NULL DEFAULT 'g',
                            minStock REAL NOT NULL DEFAULT 500.0,
                            unitCost REAL NOT NULL DEFAULT 0.0,
                            batchNo TEXT NOT NULL DEFAULT 'RM001',
                            iconType TEXT NOT NULL DEFAULT 'powder',
                            colorHex TEXT NOT NULL DEFAULT '#92400E',
                            supplier TEXT NOT NULL DEFAULT '',
                            notes TEXT NOT NULL DEFAULT '',
                            emoji TEXT,
                            updatedAt INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}
                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS inventory_movements (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            entityId TEXT NOT NULL,
                            entityType TEXT NOT NULL,
                            entityName TEXT NOT NULL,
                            movementType TEXT NOT NULL,
                            quantityBefore REAL NOT NULL,
                            quantityChange REAL NOT NULL,
                            quantityAfter REAL NOT NULL,
                            unit TEXT NOT NULL,
                            referenceId TEXT NOT NULL DEFAULT '',
                            reason TEXT NOT NULL DEFAULT '',
                            timestamp INTEGER NOT NULL DEFAULT 0,
                            staffName TEXT NOT NULL DEFAULT 'Admin'
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Extend sales table with GST Snapshot columns (Legacy safe defaults)
                try { db.execSQL("ALTER TABLE sales ADD COLUMN invoiceNumber TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN invoiceDate INTEGER NOT NULL DEFAULT 0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN postingDate INTEGER NOT NULL DEFAULT 0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN financialYear TEXT NOT NULL DEFAULT '2026-2027'") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN customerGstin TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN customerRegistrationStatus TEXT NOT NULL DEFAULT 'UNREGISTERED'") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN supplierStateCode TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN recipientStateCode TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN placeOfSupplyStateCode TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN supplyType TEXT NOT NULL DEFAULT 'INTRASTATE'") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN taxableAmount REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN cgstAmount REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN sgstAmount REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN utgstAmount REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN igstAmount REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN cessAmount REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN totalTax REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN invoiceClassification TEXT NOT NULL DEFAULT 'B2C'") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN taxSnapshotVersion TEXT NOT NULL DEFAULT 'LEGACY'") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN taxDataCompleteness TEXT NOT NULL DEFAULT 'LEGACY'") } catch (_: Exception) {}

                // Default legacy sales invoiceNumber to receiptNumber and invoiceDate to timestamp without inventing tax breakdown
                try {
                    db.execSQL("UPDATE sales SET invoiceNumber = receiptNumber, invoiceDate = timestamp, postingDate = timestamp WHERE invoiceNumber = ''")
                } catch (_: Exception) {}

                // 2. Extend sale_items table with GST line-level snapshot columns
                try { db.execSQL("ALTER TABLE sale_items ADD COLUMN hsnSac TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sale_items ADD COLUMN uqc TEXT NOT NULL DEFAULT 'NOS'") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sale_items ADD COLUMN gstClassification TEXT NOT NULL DEFAULT 'TAXABLE'") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sale_items ADD COLUMN taxRate REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sale_items ADD COLUMN pricingMode TEXT NOT NULL DEFAULT 'INCLUSIVE'") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sale_items ADD COLUMN grossValue REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sale_items ADD COLUMN itemDiscount REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sale_items ADD COLUMN taxableAmount REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sale_items ADD COLUMN cgstAmount REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sale_items ADD COLUMN sgstAmount REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sale_items ADD COLUMN utgstAmount REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sale_items ADD COLUMN igstAmount REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sale_items ADD COLUMN cessAmount REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sale_items ADD COLUMN totalTax REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sale_items ADD COLUMN lineTotal REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}

                // 3. Create purchases table
                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS purchases (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            purchaseNumber TEXT NOT NULL,
                            supplierName TEXT NOT NULL,
                            supplierGstin TEXT NOT NULL DEFAULT '',
                            supplierStateCode TEXT NOT NULL DEFAULT '',
                            invoiceDate INTEGER NOT NULL DEFAULT 0,
                            postingDate INTEGER NOT NULL DEFAULT 0,
                            financialYear TEXT NOT NULL DEFAULT '2026-2027',
                            placeOfSupplyStateCode TEXT NOT NULL DEFAULT '',
                            taxableAmount REAL NOT NULL DEFAULT 0.0,
                            cgstAmount REAL NOT NULL DEFAULT 0.0,
                            sgstAmount REAL NOT NULL DEFAULT 0.0,
                            utgstAmount REAL NOT NULL DEFAULT 0.0,
                            igstAmount REAL NOT NULL DEFAULT 0.0,
                            cessAmount REAL NOT NULL DEFAULT 0.0,
                            totalTax REAL NOT NULL DEFAULT 0.0,
                            totalAmount REAL NOT NULL DEFAULT 0.0,
                            itcEligibility TEXT NOT NULL DEFAULT 'REQUIRES_REVIEW',
                            itcReversalReason TEXT NOT NULL DEFAULT '',
                            notes TEXT NOT NULL DEFAULT '',
                            status TEXT NOT NULL DEFAULT 'FINALIZED',
                            createdAt INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}

                // 4. Create credit_debit_notes table
                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS credit_debit_notes (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            noteNumber TEXT NOT NULL,
                            originalReceiptNumber TEXT NOT NULL,
                            noteType TEXT NOT NULL DEFAULT 'CREDIT_NOTE',
                            timestamp INTEGER NOT NULL DEFAULT 0,
                            reason TEXT NOT NULL DEFAULT 'Sales Return',
                            taxableAdjustment REAL NOT NULL DEFAULT 0.0,
                            cgstAdjustment REAL NOT NULL DEFAULT 0.0,
                            sgstAdjustment REAL NOT NULL DEFAULT 0.0,
                            utgstAdjustment REAL NOT NULL DEFAULT 0.0,
                            igstAdjustment REAL NOT NULL DEFAULT 0.0,
                            cessAdjustment REAL NOT NULL DEFAULT 0.0,
                            totalTaxAdjustment REAL NOT NULL DEFAULT 0.0,
                            totalAmountAdjustment REAL NOT NULL DEFAULT 0.0,
                            customerName TEXT NOT NULL DEFAULT '',
                            customerGstin TEXT NOT NULL DEFAULT '',
                            staffName TEXT NOT NULL DEFAULT 'Admin'
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS customer_payments (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            paymentNumber TEXT NOT NULL,
                            customerName TEXT NOT NULL,
                            amount REAL NOT NULL,
                            paymentMethod TEXT NOT NULL,
                            timestamp INTEGER NOT NULL DEFAULT 0,
                            receivedBy TEXT NOT NULL DEFAULT 'Alex Rivera',
                            notes TEXT NOT NULL DEFAULT '',
                            referenceBillId INTEGER,
                            referenceBillNumber TEXT NOT NULL DEFAULT '',
                            isReversed INTEGER NOT NULL DEFAULT 0,
                            reversalTimestamp INTEGER,
                            reversedBy TEXT NOT NULL DEFAULT '',
                            reversalReason TEXT NOT NULL DEFAULT ''
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS customers (
                            id TEXT PRIMARY KEY NOT NULL,
                            name TEXT NOT NULL,
                            phone TEXT NOT NULL DEFAULT '',
                            email TEXT NOT NULL DEFAULT '',
                            address TEXT NOT NULL DEFAULT '',
                            createdAt INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN customerId TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN customerPhone TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE customer_payments ADD COLUMN customerId TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE customer_payments ADD COLUMN allocationType TEXT NOT NULL DEFAULT 'AUTO'") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE customer_payments ADD COLUMN allocatedBillsJson TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN orderManagementEnabled INTEGER NOT NULL DEFAULT 1") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN defaultFirstSlotName TEXT NOT NULL DEFAULT 'T1'") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN slotBehaviourAfterBilling TEXT NOT NULL DEFAULT 'LOCKED'") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN allowRenamingSlots INTEGER NOT NULL DEFAULT 1") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN allowDeleteSlot INTEGER NOT NULL DEFAULT 1") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN lockSlotsByDefault INTEGER NOT NULL DEFAULT 0") } catch (_: Exception) {}
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS categories (
                            id TEXT PRIMARY KEY NOT NULL,
                            name TEXT NOT NULL,
                            sortOrder INTEGER NOT NULL DEFAULT 0,
                            colorHex TEXT NOT NULL DEFAULT '#4F46E5',
                            iconName TEXT NOT NULL DEFAULT 'category',
                            isSystem INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}

                try {
                    db.execSQL(
                        """
                        INSERT OR IGNORE INTO categories (id, name, sortOrder, colorHex, iconName, isSystem)
                        SELECT 
                            'cat_' || LOWER(REPLACE(category, ' ', '_')) as id,
                            category as name,
                            0 as sortOrder,
                            '#4F46E5' as colorHex,
                            'category' as iconName,
                            0 as isSystem
                        FROM products 
                        WHERE isArchived = 0 AND category IS NOT NULL AND TRIM(category) != ''
                        GROUP BY category
                        """.trimIndent()
                    )
                } catch (_: Exception) {}
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try { db.execSQL("ALTER TABLE sales ADD COLUMN orderType TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN attendeeName TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE sales ADD COLUMN tableName TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try { db.execSQL("ALTER TABLE purchases ADD COLUMN expenseCategory TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE purchases ADD COLUMN subcategory TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE purchases ADD COLUMN vendorId TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE purchases ADD COLUMN description TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE purchases ADD COLUMN paidAmount REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE purchases ADD COLUMN paymentMethod TEXT NOT NULL DEFAULT 'Cash'") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE purchases ADD COLUMN attachmentUri TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE purchases ADD COLUMN attachmentName TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE purchases ADD COLUMN attachmentSize INTEGER NOT NULL DEFAULT 0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE purchases ADD COLUMN operatorName TEXT NOT NULL DEFAULT 'Admin'") } catch (_: Exception) {}

                try {
                    db.execSQL("UPDATE purchases SET paidAmount = totalAmount WHERE paidAmount = 0.0 AND status = 'FINALIZED'")
                } catch (_: Exception) {}

                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS expense_payments (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            expenseId INTEGER NOT NULL,
                            paymentNumber TEXT NOT NULL DEFAULT '',
                            amount REAL NOT NULL,
                            paymentMethod TEXT NOT NULL DEFAULT 'Cash',
                            paymentDate INTEGER NOT NULL DEFAULT 0,
                            notes TEXT NOT NULL DEFAULT '',
                            recordedBy TEXT NOT NULL DEFAULT 'Admin',
                            isReversed INTEGER NOT NULL DEFAULT 0,
                            reversedAt INTEGER,
                            reversalReason TEXT NOT NULL DEFAULT '',
                            createdAt INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}

                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS expense_vendors (
                            id TEXT NOT NULL PRIMARY KEY,
                            name TEXT NOT NULL,
                            phone TEXT NOT NULL DEFAULT '',
                            gstin TEXT NOT NULL DEFAULT '',
                            defaultCategory TEXT NOT NULL DEFAULT '',
                            address TEXT NOT NULL DEFAULT '',
                            createdAt INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}

                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS expense_subcategories (
                            id TEXT NOT NULL PRIMARY KEY,
                            primaryCategory TEXT NOT NULL,
                            name TEXT NOT NULL,
                            isDefault INTEGER NOT NULL DEFAULT 0,
                            createdAt INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try { db.execSQL("ALTER TABLE products ADD COLUMN averageCostPrice REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN autoApplyVendorCredit INTEGER NOT NULL DEFAULT 1") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE purchases ADD COLUMN productId INTEGER NOT NULL DEFAULT 0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE purchases ADD COLUMN productName TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE purchases ADD COLUMN purchasedQuantity REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE purchases ADD COLUMN itemUnitCost REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE purchases ADD COLUMN isRawMaterialPurchase INTEGER NOT NULL DEFAULT 0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE purchases ADD COLUMN rawMaterialId TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE purchases ADD COLUMN vendorCreditApplied REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE purchases ADD COLUMN vendorCreditCreated REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}

                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS vendor_credit_transactions (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            vendorId TEXT NOT NULL,
                            vendorName TEXT NOT NULL,
                            amount REAL NOT NULL,
                            transactionType TEXT NOT NULL,
                            referenceInvoiceId INTEGER,
                            referenceInvoiceNumber TEXT NOT NULL DEFAULT '',
                            notes TEXT NOT NULL DEFAULT '',
                            recordedBy TEXT NOT NULL DEFAULT 'Admin',
                            timestamp INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Extend customers table with loyalty fields
                try { db.execSQL("ALTER TABLE customers ADD COLUMN loyaltyEnrolled INTEGER NOT NULL DEFAULT 1") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE customers ADD COLUMN availablePoints INTEGER NOT NULL DEFAULT 0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE customers ADD COLUMN redeemedPoints INTEGER NOT NULL DEFAULT 0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE customers ADD COLUMN totalVisits INTEGER NOT NULL DEFAULT 0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE customers ADD COLUMN totalSpend REAL NOT NULL DEFAULT 0.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE customers ADD COLUMN notes TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}

                // 2. Create staff table
                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS staff (
                            id TEXT PRIMARY KEY NOT NULL,
                            name TEXT NOT NULL,
                            phone TEXT NOT NULL DEFAULT '',
                            role TEXT NOT NULL DEFAULT 'Cashier',
                            status TEXT NOT NULL DEFAULT 'Active',
                            permissionsJson TEXT NOT NULL DEFAULT '["CREATE_BILL","MANAGE_LOYALTY","VIEW_OWN_REPORTS"]',
                            pinHash TEXT NOT NULL DEFAULT '',
                            monthlySalary REAL NOT NULL DEFAULT 24000.0,
                            createdAt INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}

                // 3. Create staff_attendance table
                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS staff_attendance (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            staffId TEXT NOT NULL,
                            staffName TEXT NOT NULL,
                            role TEXT NOT NULL DEFAULT 'Cashier',
                            date TEXT NOT NULL,
                            checkInTime INTEGER NOT NULL DEFAULT 0,
                            checkOutTime INTEGER,
                            status TEXT NOT NULL DEFAULT 'PRESENT',
                            notes TEXT NOT NULL DEFAULT ''
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}

                // 4. Create staff_payroll table
                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS staff_payroll (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            staffId TEXT NOT NULL,
                            staffName TEXT NOT NULL,
                            month TEXT NOT NULL,
                            baseSalary REAL NOT NULL DEFAULT 0.0,
                            paidSalary REAL NOT NULL DEFAULT 0.0,
                            pendingSalary REAL NOT NULL DEFAULT 0.0,
                            advanceAmount REAL NOT NULL DEFAULT 0.0,
                            incentiveAmount REAL NOT NULL DEFAULT 0.0,
                            deductionAmount REAL NOT NULL DEFAULT 0.0,
                            expenseId INTEGER,
                            updatedAt INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}

                // 5. Create loyalty_settings table
                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS loyalty_settings (
                            id INTEGER PRIMARY KEY NOT NULL,
                            isEnabled INTEGER NOT NULL DEFAULT 1,
                            spendAmountForPoint REAL NOT NULL DEFAULT 100.0,
                            pointsAwardedPerThreshold INTEGER NOT NULL DEFAULT 1,
                            minEligibleBillAmount REAL NOT NULL DEFAULT 100.0,
                            redemptionValuePerPoint REAL NOT NULL DEFAULT 10.0,
                            eligiblePaymentStatus TEXT NOT NULL DEFAULT 'Fully settled only',
                            updatedAt INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}

                // 6. Create loyalty_transactions table
                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS loyalty_transactions (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            customerId TEXT NOT NULL,
                            customerPhone TEXT NOT NULL DEFAULT '',
                            saleId INTEGER,
                            billNumber TEXT NOT NULL DEFAULT '',
                            points INTEGER NOT NULL DEFAULT 0,
                            type TEXT NOT NULL DEFAULT 'EARNED',
                            billAmount REAL NOT NULL DEFAULT 0.0,
                            description TEXT NOT NULL DEFAULT '',
                            timestamp INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Extend store_settings with language, onboarding, pricing policy, and printer persistence
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN languageCode TEXT NOT NULL DEFAULT 'en'") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN receiptLanguageCode TEXT NOT NULL DEFAULT 'en'") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN onboardingCompleted INTEGER NOT NULL DEFAULT 0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN tutorialSeen INTEGER NOT NULL DEFAULT 0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN pricingPolicyMode TEXT NOT NULL DEFAULT 'MANUAL'") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN defaultMarkupPercent REAL NOT NULL DEFAULT 25.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN defaultTargetMarginPercent REAL NOT NULL DEFAULT 20.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN minMarginPercent REAL NOT NULL DEFAULT 10.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN roundingIncrement REAL NOT NULL DEFAULT 1.0") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN savedPrinterName TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN savedPrinterAddress TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN savedPrinterType TEXT NOT NULL DEFAULT 'BLUETOOTH'") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN paperWidthMm INTEGER NOT NULL DEFAULT 58") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN autoPrintOnCheckout INTEGER NOT NULL DEFAULT 1") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN autoKickCashDrawer INTEGER NOT NULL DEFAULT 1") } catch (_: Exception) {}
                try { db.execSQL("ALTER TABLE store_settings ADD COLUMN hasAutoCutter INTEGER NOT NULL DEFAULT 1") } catch (_: Exception) {}

                // 2. Extend staff table with photoUri
                try { db.execSQL("ALTER TABLE staff ADD COLUMN photoUri TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}

                // 3. Create cash_sessions table
                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS cash_sessions (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            openedAt INTEGER NOT NULL DEFAULT 0,
                            closedAt INTEGER,
                            openingCash REAL NOT NULL DEFAULT 0.0,
                            cashSales REAL NOT NULL DEFAULT 0.0,
                            cashRefunds REAL NOT NULL DEFAULT 0.0,
                            cashCreditCollections REAL NOT NULL DEFAULT 0.0,
                            cashDeposits REAL NOT NULL DEFAULT 0.0,
                            cashWithdrawals REAL NOT NULL DEFAULT 0.0,
                            expectedClosingCash REAL NOT NULL DEFAULT 0.0,
                            countedClosingCash REAL,
                            cashVariance REAL,
                            status TEXT NOT NULL DEFAULT 'OPEN',
                            operatorName TEXT NOT NULL DEFAULT 'Owner',
                            notes TEXT NOT NULL DEFAULT ''
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}

                // 4. Create cash_drawer_movements table
                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS cash_drawer_movements (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            sessionId INTEGER NOT NULL,
                            movementType TEXT NOT NULL,
                            amount REAL NOT NULL,
                            reason TEXT NOT NULL,
                            operatorName TEXT NOT NULL DEFAULT 'Owner',
                            approvalRef TEXT NOT NULL DEFAULT '',
                            notes TEXT NOT NULL DEFAULT '',
                            timestamp INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}

                // 5. Create tutorial_progress table
                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS tutorial_progress (
                            tutorialId TEXT PRIMARY KEY NOT NULL,
                            version INTEGER NOT NULL DEFAULT 1,
                            isCompleted INTEGER NOT NULL DEFAULT 0,
                            isSkipped INTEGER NOT NULL DEFAULT 0,
                            lastStep INTEGER NOT NULL DEFAULT 0,
                            updatedAt INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}

                // 6. Create support_feedback table
                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS support_feedback (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            referenceId TEXT NOT NULL,
                            rating INTEGER,
                            category TEXT NOT NULL,
                            comment TEXT NOT NULL,
                            screenshotUri TEXT NOT NULL DEFAULT '',
                            status TEXT NOT NULL DEFAULT 'SAVED_LOCALLY',
                            timestamp INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}

                // 7. Create problem_reports table
                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS problem_reports (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            referenceId TEXT NOT NULL,
                            affectedSection TEXT NOT NULL,
                            description TEXT NOT NULL,
                            screenshotUri TEXT NOT NULL DEFAULT '',
                            errorCode TEXT NOT NULL DEFAULT '',
                            diagnosticJson TEXT NOT NULL DEFAULT '',
                            status TEXT NOT NULL DEFAULT 'SAVED_LOCALLY',
                            timestamp INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}

                // 8. Create print_jobs table
                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS print_jobs (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            saleId INTEGER,
                            invoiceNumber TEXT NOT NULL DEFAULT '',
                            printerName TEXT NOT NULL DEFAULT '',
                            paperWidthMm INTEGER NOT NULL DEFAULT 80,
                            status TEXT NOT NULL DEFAULT 'QUEUED',
                            errorMessage TEXT NOT NULL DEFAULT '',
                            attempts INTEGER NOT NULL DEFAULT 1,
                            timestamp INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                } catch (_: Exception) {}
            }
        }

        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sales_returns (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        returnNumber TEXT NOT NULL,
                        operationKey TEXT NOT NULL,
                        saleId INTEGER NOT NULL,
                        originalReceiptNumber TEXT NOT NULL,
                        customerId TEXT NOT NULL,
                        customerName TEXT NOT NULL,
                        customerPhone TEXT NOT NULL,
                        timestamp INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        primaryReason TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        operatorName TEXT NOT NULL,
                        subtotalReturned REAL NOT NULL,
                        itemDiscountAdjustment REAL NOT NULL,
                        billDiscountAdjustment REAL NOT NULL,
                        taxAdjustment REAL NOT NULL,
                        totalReturnValue REAL NOT NULL,
                        totalReturnedUnits REAL NOT NULL,
                        defectiveUnits REAL NOT NULL,
                        resolutionType TEXT NOT NULL,
                        creditBalanceReduced REAL NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_sales_returns_returnNumber ON sales_returns (returnNumber)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_sales_returns_operationKey ON sales_returns (operationKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sales_returns_saleId ON sales_returns (saleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sales_returns_timestamp ON sales_returns (timestamp)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sales_return_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        returnId INTEGER NOT NULL,
                        saleId INTEGER NOT NULL,
                        saleItemId INTEGER NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        category TEXT NOT NULL,
                        unit TEXT NOT NULL,
                        originalQuantity REAL NOT NULL,
                        returnedQuantity REAL NOT NULL,
                        unitPriceSnapshot REAL NOT NULL,
                        unitCostSnapshot REAL NOT NULL,
                        itemDiscountAllocated REAL NOT NULL,
                        billDiscountAllocated REAL NOT NULL,
                        taxRateSnapshot REAL NOT NULL,
                        pricingModeSnapshot TEXT NOT NULL,
                        taxAdjustment REAL NOT NULL,
                        lineReturnValue REAL NOT NULL,
                        reason TEXT NOT NULL,
                        itemCondition TEXT NOT NULL,
                        stockDisposition TEXT NOT NULL,
                        wasRecipeProduct INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sales_return_items_returnId ON sales_return_items (returnId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sales_return_items_saleId ON sales_return_items (saleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sales_return_items_saleItemId ON sales_return_items (saleItemId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sales_return_items_productId ON sales_return_items (productId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS refund_records (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        refundNumber TEXT NOT NULL,
                        operationKey TEXT NOT NULL,
                        saleId INTEGER NOT NULL,
                        originalReceiptNumber TEXT NOT NULL,
                        returnId INTEGER,
                        returnNumber TEXT NOT NULL,
                        customerId TEXT NOT NULL,
                        customerName TEXT NOT NULL,
                        approvedAmount REAL NOT NULL,
                        paidAmount REAL NOT NULL,
                        method TEXT NOT NULL,
                        status TEXT NOT NULL,
                        reason TEXT NOT NULL,
                        paymentReference TEXT NOT NULL,
                        operatorName TEXT NOT NULL,
                        approvedBy TEXT NOT NULL,
                        settledBy TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        settledAt INTEGER,
                        isPaymentReversal INTEGER NOT NULL,
                        notes TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_refund_records_refundNumber ON refund_records (refundNumber)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_refund_records_operationKey ON refund_records (operationKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_refund_records_saleId ON refund_records (saleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_refund_records_returnId ON refund_records (returnId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_refund_records_createdAt ON refund_records (createdAt)")
            }
        }

        val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. StoreSettings Product Settings flags
                val settingsAlterations = listOf(
                    "ALTER TABLE store_settings ADD COLUMN enableProductPhoto INTEGER NOT NULL DEFAULT 1",
                    "ALTER TABLE store_settings ADD COLUMN enableBrand INTEGER NOT NULL DEFAULT 1",
                    "ALTER TABLE store_settings ADD COLUMN enableBarcodeIdentification INTEGER NOT NULL DEFAULT 1",
                    "ALTER TABLE store_settings ADD COLUMN enableFavoritesQuickAccess INTEGER NOT NULL DEFAULT 1",
                    "ALTER TABLE store_settings ADD COLUMN enableMultipleVariants INTEGER NOT NULL DEFAULT 0",
                    "ALTER TABLE store_settings ADD COLUMN enableSubcategories INTEGER NOT NULL DEFAULT 0",
                    "ALTER TABLE store_settings ADD COLUMN enableMrp INTEGER NOT NULL DEFAULT 0",
                    "ALTER TABLE store_settings ADD COLUMN enableWholesalePricing INTEGER NOT NULL DEFAULT 0",
                    "ALTER TABLE store_settings ADD COLUMN enableTaxCompliance INTEGER NOT NULL DEFAULT 1",
                    "ALTER TABLE store_settings ADD COLUMN enableMinMaxStock INTEGER NOT NULL DEFAULT 1",
                    "ALTER TABLE store_settings ADD COLUMN allowOutOfStockBilling INTEGER NOT NULL DEFAULT 0",
                    "ALTER TABLE store_settings ADD COLUMN enableExpiryTracking INTEGER NOT NULL DEFAULT 1",
                    "ALTER TABLE store_settings ADD COLUMN enableWarranty INTEGER NOT NULL DEFAULT 0",
                    "ALTER TABLE store_settings ADD COLUMN enableCashierQuickAdd INTEGER NOT NULL DEFAULT 1"
                )
                settingsAlterations.forEach { sql -> try { db.execSQL(sql) } catch (_: Exception) {} }

                // 2. Category hierarchy parent reference
                try {
                    db.execSQL("ALTER TABLE categories ADD COLUMN parentCategoryId TEXT")
                } catch (_: Exception) {}

                // 3. Product canonical modernization columns
                val productAlterations = listOf(
                    "ALTER TABLE products ADD COLUMN categoryId TEXT NOT NULL DEFAULT ''",
                    "ALTER TABLE products ADD COLUMN subcategoryId TEXT NOT NULL DEFAULT ''",
                    "ALTER TABLE products ADD COLUMN subcategoryName TEXT NOT NULL DEFAULT ''",
                    "ALTER TABLE products ADD COLUMN productCode TEXT NOT NULL DEFAULT ''",
                    "ALTER TABLE products ADD COLUMN mrp REAL NOT NULL DEFAULT 0.0",
                    "ALTER TABLE products ADD COLUMN unitValue REAL NOT NULL DEFAULT 1.0",
                    "ALTER TABLE products ADD COLUMN maxStock INTEGER NOT NULL DEFAULT 0",
                    "ALTER TABLE products ADD COLUMN trackInventory INTEGER NOT NULL DEFAULT 1",
                    "ALTER TABLE products ADD COLUMN allowOutOfStockSale INTEGER NOT NULL DEFAULT 0",
                    "ALTER TABLE products ADD COLUMN hasVariants INTEGER NOT NULL DEFAULT 0",
                    "ALTER TABLE products ADD COLUMN wholesaleEnabled INTEGER NOT NULL DEFAULT 0",
                    "ALTER TABLE products ADD COLUMN expiryTrackingEnabled INTEGER NOT NULL DEFAULT 0",
                    "ALTER TABLE products ADD COLUMN shelfLifeValue INTEGER NOT NULL DEFAULT 0",
                    "ALTER TABLE products ADD COLUMN shelfLifeUnit TEXT NOT NULL DEFAULT 'MONTHS'",
                    "ALTER TABLE products ADD COLUMN hasWarranty INTEGER NOT NULL DEFAULT 0",
                    "ALTER TABLE products ADD COLUMN warrantyPeriod INTEGER NOT NULL DEFAULT 0",
                    "ALTER TABLE products ADD COLUMN warrantyUnit TEXT NOT NULL DEFAULT 'MONTHS'",
                    "ALTER TABLE products ADD COLUMN warrantyTerms TEXT NOT NULL DEFAULT ''"
                )
                productAlterations.forEach { sql -> try { db.execSQL(sql) } catch (_: Exception) {} }

                // Backfill stable categoryId for existing products without altering names or IDs
                try {
                    db.execSQL(
                        """
                        UPDATE products
                        SET categoryId = COALESCE(
                            (SELECT c.id FROM categories c WHERE LOWER(c.name) = LOWER(products.category) AND c.parentCategoryId IS NULL LIMIT 1),
                            ''
                        )
                        WHERE categoryId = ''
                        """.trimIndent()
                    )
                } catch (_: Exception) {}

                // Preserve existing expiry tracking intent for products that already had expiry dates
                try {
                    db.execSQL("UPDATE products SET expiryTrackingEnabled = 1 WHERE expiryDate != ''")
                } catch (_: Exception) {}

                // 4. SaleItem historical snapshot columns
                val saleItemAlterations = listOf(
                    "ALTER TABLE sale_items ADD COLUMN variantId INTEGER NOT NULL DEFAULT 0",
                    "ALTER TABLE sale_items ADD COLUMN variantName TEXT NOT NULL DEFAULT ''",
                    "ALTER TABLE sale_items ADD COLUMN pricingRuleApplied TEXT NOT NULL DEFAULT ''",
                    "ALTER TABLE sale_items ADD COLUMN warrantySummarySnapshot TEXT NOT NULL DEFAULT ''"
                )
                saleItemAlterations.forEach { sql -> try { db.execSQL(sql) } catch (_: Exception) {} }

                // 5. Product Variants table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS product_variants (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        productId INTEGER NOT NULL,
                        variantName TEXT NOT NULL,
                        attributesJson TEXT NOT NULL DEFAULT '',
                        sku TEXT NOT NULL DEFAULT '',
                        barcode TEXT NOT NULL DEFAULT '',
                        sellingPrice REAL NOT NULL DEFAULT 0.0,
                        costPrice REAL NOT NULL DEFAULT 0.0,
                        averageCostPrice REAL NOT NULL DEFAULT 0.0,
                        mrp REAL NOT NULL DEFAULT 0.0,
                        unitValue REAL NOT NULL DEFAULT 1.0,
                        unit TEXT NOT NULL DEFAULT 'pcs',
                        taxPercentage REAL NOT NULL DEFAULT 0.0,
                        hsnCode TEXT NOT NULL DEFAULT '',
                        trackInventory INTEGER NOT NULL DEFAULT 1,
                        stockQuantity INTEGER NOT NULL DEFAULT 0,
                        minimumStock INTEGER NOT NULL DEFAULT 5,
                        expiryDate TEXT NOT NULL DEFAULT '',
                        batchNo TEXT NOT NULL DEFAULT '',
                        hasWarranty INTEGER NOT NULL DEFAULT 0,
                        warrantyPeriod INTEGER NOT NULL DEFAULT 0,
                        warrantyUnit TEXT NOT NULL DEFAULT 'MONTHS',
                        warrantyTerms TEXT NOT NULL DEFAULT '',
                        isActive INTEGER NOT NULL DEFAULT 1,
                        createdAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_product_variants_productId ON product_variants (productId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_product_variants_sku ON product_variants (sku)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_product_variants_barcode ON product_variants (barcode)")

                // 6. Wholesale Price Tiers & Customer Agreements table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS wholesale_price_tiers (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        productId INTEGER NOT NULL,
                        variantId INTEGER NOT NULL DEFAULT 0,
                        tierName TEXT NOT NULL DEFAULT '',
                        customerId TEXT NOT NULL DEFAULT '',
                        customerNameSnapshot TEXT NOT NULL DEFAULT '',
                        minQuantity INTEGER NOT NULL DEFAULT 1,
                        pricePerUnit REAL NOT NULL DEFAULT 0.0,
                        isActive INTEGER NOT NULL DEFAULT 1,
                        createdAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_wholesale_price_tiers_productId ON wholesale_price_tiers (productId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_wholesale_price_tiers_variantId ON wholesale_price_tiers (variantId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_wholesale_price_tiers_customerId ON wholesale_price_tiers (customerId)")

                // 7. Inventory Lots table (Batch & Expiry)
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS product_inventory_lots (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        productId INTEGER NOT NULL,
                        variantId INTEGER NOT NULL DEFAULT 0,
                        batchNo TEXT NOT NULL DEFAULT '',
                        expiryDate TEXT NOT NULL DEFAULT '',
                        quantityRemaining INTEGER NOT NULL DEFAULT 0,
                        unitCost REAL NOT NULL DEFAULT 0.0,
                        isQuarantined INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_product_inventory_lots_productId ON product_inventory_lots (productId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_product_inventory_lots_variantId ON product_inventory_lots (variantId)")
            }
        }

        val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try {
                    db.execSQL("ALTER TABLE store_settings ADD COLUMN enablePromotionsOffers INTEGER NOT NULL DEFAULT 1")
                } catch (_: Exception) {}

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS product_promotions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        productId INTEGER NOT NULL,
                        promotionType TEXT NOT NULL DEFAULT 'DISCOUNT',
                        offerName TEXT NOT NULL DEFAULT '',
                        voucherCode TEXT NOT NULL DEFAULT '',
                        discountType TEXT NOT NULL DEFAULT 'PERCENT',
                        discountValue REAL NOT NULL DEFAULT 0.0,
                        buyQuantity INTEGER NOT NULL DEFAULT 1,
                        getQuantity INTEGER NOT NULL DEFAULT 1,
                        minQuantity INTEGER NOT NULL DEFAULT 1,
                        startDate TEXT NOT NULL DEFAULT '',
                        endDate TEXT NOT NULL DEFAULT '',
                        autoApply INTEGER NOT NULL DEFAULT 1,
                        isActive INTEGER NOT NULL DEFAULT 1,
                        createdAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_product_promotions_productId ON product_promotions (productId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_product_promotions_voucherCode ON product_promotions (voucherCode)")
            }
        }

        val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS cloud_sync_outbox (
                        outboxId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        entityType TEXT NOT NULL,
                        localRecordKey TEXT NOT NULL,
                        canonicalRecordId TEXT NOT NULL,
                        operationType TEXT NOT NULL DEFAULT 'UPSERT',
                        payloadJson TEXT NOT NULL DEFAULT '',
                        payloadHash TEXT NOT NULL DEFAULT '',
                        status TEXT NOT NULL DEFAULT 'PENDING',
                        retryCount INTEGER NOT NULL DEFAULT 0,
                        lastError TEXT NOT NULL DEFAULT '',
                        stockOperationId TEXT NOT NULL DEFAULT '',
                        stockMovementType TEXT NOT NULL DEFAULT '',
                        stockDelta REAL NOT NULL DEFAULT 0.0,
                        stockUnitCost REAL NOT NULL DEFAULT 0.0,
                        stockReferenceId TEXT NOT NULL DEFAULT '',
                        createdAtMs INTEGER NOT NULL DEFAULT 0,
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cloud_sync_outbox_status ON cloud_sync_outbox (status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cloud_sync_outbox_entityType_canonicalRecordId ON cloud_sync_outbox (entityType, canonicalRecordId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cloud_sync_outbox_createdAtMs ON cloud_sync_outbox (createdAtMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS cloud_record_revisions (
                        canonicalRecordId TEXT PRIMARY KEY NOT NULL,
                        entityType TEXT NOT NULL,
                        localRecordKey TEXT NOT NULL,
                        cloudRevision INTEGER NOT NULL DEFAULT 0,
                        lastPayloadHash TEXT NOT NULL DEFAULT '',
                        isDeleted INTEGER NOT NULL DEFAULT 0,
                        lastUpdatedByUid TEXT NOT NULL DEFAULT '',
                        lastDeviceId TEXT NOT NULL DEFAULT '',
                        serverUpdatedAtMs INTEGER NOT NULL DEFAULT 0,
                        localUpdatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_cloud_record_revisions_entityType_localRecordKey ON cloud_record_revisions (entityType, localRecordKey)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS cloud_sync_checkpoint_state (
                        checkpointKey TEXT PRIMARY KEY NOT NULL,
                        lastServerTimestampMs INTEGER NOT NULL DEFAULT 0,
                        lastSyncedRevision INTEGER NOT NULL DEFAULT 0,
                        lastConfirmedSyncAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS cloud_applied_operations (
                        operationId TEXT PRIMARY KEY NOT NULL,
                        entityType TEXT NOT NULL,
                        canonicalRecordId TEXT NOT NULL,
                        appliedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cloud_applied_operations_canonicalRecordId ON cloud_applied_operations (canonicalRecordId)")
            }
        }

        const val SCOPE_LOCAL_ONLY = "local_only"
        const val SCOPE_AUTH_GATE = "auth_gate"
        const val LOCAL_ONLY_DB_NAME = "pos_foodie_restaurant_v3_db"
        const val AUTH_GATE_DB_NAME = "markos_auth_gate_empty_db"

        @Volatile
        private var INSTANCE: PosDatabase? = null

        @Volatile
        var activeScopeKey: String = SCOPE_LOCAL_ONLY
            private set

        private val scopedInstances = ConcurrentHashMap<String, PosDatabase>()
        private val scopeLock = Any()

        /**
         * Resolves deterministic local Room workspace scope key so Local-Only mode,
         * different signed-in UIDs, different cloud businesses, and different outlets
         * NEVER share or leak SQLite rows.
         */
        fun resolveWorkspaceScopeKey(
            sessionMode: CloudAppSessionMode,
            uid: String?,
            businessId: String?,
            outletId: String?
        ): String {
            return when (sessionMode) {
                CloudAppSessionMode.AUTH_REQUIRED -> SCOPE_AUTH_GATE
                CloudAppSessionMode.LOCAL_ONLY -> SCOPE_LOCAL_ONLY
                CloudAppSessionMode.AUTHENTICATED -> {
                    val safeUid = uid?.trim()?.takeIf { it.isNotEmpty() } ?: return SCOPE_AUTH_GATE
                    val safeBiz = businessId?.trim()?.takeIf { it.isNotEmpty() } ?: "unassigned"
                    val safeOutlet = outletId?.trim()?.takeIf { it.isNotEmpty() } ?: "default"
                    "cloud:$safeUid:$safeBiz:$safeOutlet"
                }
            }
        }

        fun resolveDatabaseNameForScope(scopeKey: String): String {
            return when (scopeKey) {
                SCOPE_LOCAL_ONLY -> LOCAL_ONLY_DB_NAME
                SCOPE_AUTH_GATE -> AUTH_GATE_DB_NAME
                else -> "markos_cloud_${sha256Prefix16(scopeKey)}_db"
            }
        }

        private fun sha256Prefix16(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return digest.take(8).joinToString("") { "%02x".format(it) }
        }

        fun setActiveWorkspaceScope(context: Context, scopeKey: String): PosDatabase {
            activeScopeKey = scopeKey
            return getDatabaseForScope(context, scopeKey).also {
                INSTANCE = it
            }
        }

        fun getDatabaseForScope(context: Context, scopeKey: String): PosDatabase {
            scopedInstances[scopeKey]?.takeIf { it.isOpen }?.let { return it }
            return synchronized(scopeLock) {
                scopedInstances[scopeKey]?.takeIf { it.isOpen }?.let { return it }
                val dbName = resolveDatabaseNameForScope(scopeKey)
                val built = buildRoomDatabase(context.applicationContext, dbName)
                scopedInstances[scopeKey] = built
                if (scopeKey == activeScopeKey) {
                    INSTANCE = built
                }
                built
            }
        }

        fun closeInactiveDatabasesExcept(activeScope: String) {
            synchronized(scopeLock) {
                val keysToClose = scopedInstances.keys.filter { it != activeScope }
                keysToClose.forEach { key ->
                    val db = scopedInstances.remove(key)
                    if (db != null && db.isOpen) {
                        runCatching { db.close() }
                    }
                }
            }
        }

        fun getInstance(context: Context): PosDatabase {
            val currentScope = activeScopeKey
            if (currentScope == SCOPE_LOCAL_ONLY) {
                INSTANCE?.takeIf { it.isOpen }?.let { existing ->
                    scopedInstances.putIfAbsent(SCOPE_LOCAL_ONLY, existing)
                    return existing
                }
            }
            return getDatabaseForScope(context, currentScope).also {
                INSTANCE = it
            }
        }

        private fun buildRoomDatabase(appContext: Context, dbName: String): PosDatabase {
            return Room.databaseBuilder(
                appContext,
                PosDatabase::class.java,
                dbName
            )
                .addMigrations(
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9,
                    MIGRATION_9_10,
                    MIGRATION_10_11,
                    MIGRATION_11_12,
                    MIGRATION_12_13,
                    MIGRATION_13_14,
                    MIGRATION_14_15,
                    MIGRATION_15_16,
                    MIGRATION_16_17,
                    MIGRATION_17_18,
                    MIGRATION_18_19,
                    MIGRATION_19_20,
                    MIGRATION_20_21
                )
                .fallbackToDestructiveMigration(false)
                .build()
        }
    }
}
