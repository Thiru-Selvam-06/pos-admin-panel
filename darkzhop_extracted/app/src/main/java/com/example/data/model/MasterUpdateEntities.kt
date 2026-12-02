package com.example.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Cash drawer shift session tracking opening float, net cash sales,
 * refunds, credit collections, deposits, withdrawals, and reconciliation variance.
 */
@Entity(tableName = "cash_sessions")
data class CashSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(defaultValue = "0")
    val openedAt: Long = System.currentTimeMillis(),
    val closedAt: Long? = null,
    @ColumnInfo(defaultValue = "0.0")
    val openingCash: Double = 0.0,
    @ColumnInfo(defaultValue = "0.0")
    val cashSales: Double = 0.0,
    @ColumnInfo(defaultValue = "0.0")
    val cashRefunds: Double = 0.0,
    @ColumnInfo(defaultValue = "0.0")
    val cashCreditCollections: Double = 0.0,
    @ColumnInfo(defaultValue = "0.0")
    val cashDeposits: Double = 0.0,
    @ColumnInfo(defaultValue = "0.0")
    val cashWithdrawals: Double = 0.0,
    @ColumnInfo(defaultValue = "0.0")
    val expectedClosingCash: Double = 0.0,
    val countedClosingCash: Double? = null,
    val cashVariance: Double? = null,
    @ColumnInfo(defaultValue = "'OPEN'")
    val status: String = "OPEN",
    @ColumnInfo(defaultValue = "'Owner'")
    val operatorName: String = "Owner",
    @ColumnInfo(defaultValue = "''")
    val notes: String = ""
)

/**
 * Individual audited movement inside a cash drawer session (opening float, deposit, withdrawal, reconciliation).
 */
@Entity(tableName = "cash_drawer_movements")
data class CashDrawerMovementEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val sessionId: Long,
    val movementType: String,
    val amount: Double,
    val reason: String,
    @ColumnInfo(defaultValue = "'Owner'")
    val operatorName: String = "Owner",
    @ColumnInfo(defaultValue = "''")
    val approvalRef: String = "",
    @ColumnInfo(defaultValue = "''")
    val notes: String = "",
    @ColumnInfo(defaultValue = "0")
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Persisted progress per guided tutorial flow so tutorials survive app restarts and can be replayed or reset.
 */
@Entity(tableName = "tutorial_progress")
data class TutorialProgressEntity(
    @PrimaryKey
    val tutorialId: String,
    @ColumnInfo(defaultValue = "1")
    val version: Int = 1,
    @ColumnInfo(defaultValue = "0")
    val isCompleted: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val isSkipped: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val lastStep: Int = 0,
    @ColumnInfo(defaultValue = "0")
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Locally persisted merchant feedback submission (supports share/export).
 */
@Entity(tableName = "support_feedback")
data class FeedbackEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val referenceId: String,
    val rating: Int? = null,
    val category: String,
    val comment: String,
    @ColumnInfo(defaultValue = "''")
    val screenshotUri: String = "",
    @ColumnInfo(defaultValue = "'SAVED_LOCALLY'")
    val status: String = "SAVED_LOCALLY",
    @ColumnInfo(defaultValue = "0")
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Locally persisted problem/bug report with sanitized diagnostics (excluding PINs, OTPs, and phone numbers).
 */
@Entity(tableName = "problem_reports")
data class ProblemReportEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val referenceId: String,
    val affectedSection: String,
    val description: String,
    @ColumnInfo(defaultValue = "''")
    val screenshotUri: String = "",
    @ColumnInfo(defaultValue = "''")
    val errorCode: String = "",
    @ColumnInfo(defaultValue = "''")
    val diagnosticJson: String = "",
    @ColumnInfo(defaultValue = "'SAVED_LOCALLY'")
    val status: String = "SAVED_LOCALLY",
    @ColumnInfo(defaultValue = "0")
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Audit trail of receipt/test print jobs for retry and troubleshooting.
 */
@Entity(tableName = "print_jobs")
data class PrintJobEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val saleId: Long? = null,
    @ColumnInfo(defaultValue = "''")
    val invoiceNumber: String = "",
    @ColumnInfo(defaultValue = "''")
    val printerName: String = "",
    @ColumnInfo(defaultValue = "80")
    val paperWidthMm: Int = 80,
    @ColumnInfo(defaultValue = "'QUEUED'")
    val status: String = "QUEUED",
    @ColumnInfo(defaultValue = "''")
    val errorMessage: String = "",
    @ColumnInfo(defaultValue = "1")
    val attempts: Int = 1,
    @ColumnInfo(defaultValue = "0")
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Standardized diagnostic error codes for structured support reports and operational telemetry.
 */
enum class StructuredPosError(val code: String, val label: String) {
    PRINTER_CONNECTION_TIMEOUT("ERR_PRN_001", "Printer connection timed out"),
    PRINTER_PERMISSION_DENIED("ERR_PRN_002", "Bluetooth printer permission required"),
    PRINTER_BLUETOOTH_DISABLED("ERR_PRN_003", "Bluetooth adapter is turned off"),
    PRINTER_WRITE_FAILED("ERR_PRN_004", "Receipt transmission failed"),
    BARCODE_CAMERA_UNAVAILABLE("ERR_BAR_001", "Camera unavailable for barcode scan"),
    BARCODE_UNKNOWN_PRODUCT("ERR_BAR_002", "Barcode not linked to any product"),
    BILLING_UNDERPAID_CASH("ERR_BIL_001", "Cash tendered is less than amount due"),
    BILLING_DUPLICATE_SUBMIT("ERR_BIL_002", "Duplicate checkout submission prevented"),
    BACKUP_DECRYPT_FAILED("ERR_BKP_001", "Encrypted backup decryption or validation failed"),
    DATABASE_MIGRATION_ERROR("ERR_DB_001", "Local database schema verification error")
}
