package com.example.data.util

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.room.withTransaction
import com.example.data.local.PosDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Full-database AES-256-GCM Backup & Atomic Transactional Restore Engine (POS-013).
 *
 * Design guarantees:
 * 1. Captures all 26 canonical Room tables (v17) plus an image file metadata manifest.
 * 2. Enforces >= 8-character passphrase on new backups via LocalBackupManager.encryptFullBackupPayload.
 * 3. Decrypts and validates backup structure & schema version BEFORE modifying live Room data.
 *    Wrong passphrases or corrupted envelopes NEVER alter the live database.
 * 4. Executes clear-and-restore atomically inside PosDatabase.withTransaction { ... };
 *    any SQL error automatically rolls back all tables.
 * 5. Maintains up to 14 rolling encrypted local backup snapshots inside filesDir/backups/.
 */
object PosBackupRestoreEngine {

    const val BACKUP_FORMAT_VERSION = 2
    const val MAX_LOCAL_HISTORY_SNAPSHOTS = 14
    private const val BACKUPS_SUBDIR = "backups"

    /**
     * Canonical table ordering (parent tables before child tables for foreign-key safety).
     */
    val CANONICAL_TABLES: List<String> = listOf(
        "store_settings",
        "categories",
        "products",
        "product_variants",
        "wholesale_price_tiers",
        "product_inventory_lots",
        "product_promotions",
        "raw_materials",
        "inventory_movements",
        "customers",
        "customer_payments",
        "sales",
        "sale_items",
        "sales_returns",
        "sales_return_items",
        "refund_records",
        "purchases",
        "expense_payments",
        "expense_vendors",
        "expense_subcategories",
        "vendor_credit_transactions",
        "credit_debit_notes",
        "staff",
        "staff_attendance",
        "staff_payroll",
        "loyalty_settings",
        "loyalty_transactions",
        "cash_sessions",
        "cash_drawer_movements",
        "tutorial_progress",
        "support_feedback",
        "problem_reports",
        "print_jobs"
    )

    data class BackupSummary(
        val fileName: String,
        val absolutePath: String,
        val createdAt: Long,
        val schemaVersion: Int,
        val totalRecords: Int,
        val encryptedEnvelope: String
    )

    data class RestoreSummary(
        val schemaVersion: Int,
        val restoredTables: Int,
        val restoredRecords: Int,
        val createdAt: Long
    )

    data class LocalBackupSnapshotInfo(
        val fileName: String,
        val absolutePath: String,
        val sizeBytes: Long,
        val lastModified: Long
    )

    /**
     * Exports all canonical Room tables into a versioned JSON payload and encrypts it with AES-256-GCM.
     * Optionally persists the encrypted snapshot to filesDir/backups/ (pruning beyond 14 rolling snapshots).
     */
    suspend fun createEncryptedBackup(
        posDatabase: PosDatabase,
        passphrase: String,
        context: Context? = null
    ): Result<BackupSummary> = withContext(Dispatchers.IO) {
        try {
            require(passphrase.length >= LocalBackupManager.MIN_NEW_BACKUP_PASSPHRASE_LENGTH) {
                "Passphrase must be at least ${LocalBackupManager.MIN_NEW_BACKUP_PASSPHRASE_LENGTH} characters."
            }

            val now = System.currentTimeMillis()
            val db = posDatabase.openHelper.readableDatabase
            val tablesObj = JSONObject()
            val imagePaths = mutableSetOf<String>()
            var totalRecords = 0

            for (tableName in CANONICAL_TABLES) {
                if (!tableExists(db, tableName)) continue
                val rowsArray = JSONArray()
                db.query("SELECT * FROM $tableName").use { cursor ->
                    val colCount = cursor.columnCount
                    val colNames = (0 until colCount).map { cursor.getColumnName(it) }
                    while (cursor.moveToNext()) {
                        val rowObj = JSONObject()
                        for (i in 0 until colCount) {
                            val colName = colNames[i]
                            when (cursor.getType(i)) {
                                Cursor.FIELD_TYPE_NULL -> rowObj.put(colName, JSONObject.NULL)
                                Cursor.FIELD_TYPE_INTEGER -> rowObj.put(colName, cursor.getLong(i))
                                Cursor.FIELD_TYPE_FLOAT -> rowObj.put(colName, cursor.getDouble(i))
                                Cursor.FIELD_TYPE_STRING -> {
                                    val value = cursor.getString(i)
                                    rowObj.put(colName, value)
                                    if ((colName == "imageUrl" || colName == "photoUri") && !value.isNullOrBlank()) {
                                        imagePaths.add(value)
                                    }
                                }
                                Cursor.FIELD_TYPE_BLOB -> {
                                    val blob = cursor.getBlob(i)
                                    rowObj.put(colName, android.util.Base64.encodeToString(blob, android.util.Base64.NO_WRAP))
                                }
                            }
                        }
                        rowsArray.put(rowObj)
                        totalRecords++
                    }
                }
                tablesObj.put(tableName, rowsArray)
            }

            val imageManifest = JSONArray()
            imagePaths.forEach { path ->
                val f = File(path)
                imageManifest.put(
                    JSONObject().apply {
                        put("path", path)
                        put("exists", f.exists() && f.isFile)
                        put("sizeBytes", if (f.exists()) f.length() else 0L)
                    }
                )
            }

            val rootPayload = JSONObject().apply {
                put("backupFormatVersion", BACKUP_FORMAT_VERSION)
                put("schemaVersion", LocalBackupManager.BACKUP_SCHEMA_VERSION)
                put("createdAt", now)
                put("totalRecords", totalRecords)
                put("tables", tablesObj)
                put("imageManifest", imageManifest)
            }

            val encryptedEnvelope = LocalBackupManager.encryptFullBackupPayload(
                payloadJson = rootPayload.toString(),
                passphrase = passphrase
            )

            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(now))
            val fileName = "pos_backup_$stamp.posbak"
            var savedPath = ""

            if (context != null) {
                val backupDir = File(context.filesDir, BACKUPS_SUBDIR).apply { mkdirs() }
                val outFile = File(backupDir, fileName)
                outFile.writeText(encryptedEnvelope, Charsets.UTF_8)
                savedPath = outFile.absolutePath
                pruneOldLocalSnapshots(backupDir)
            }

            Result.success(
                BackupSummary(
                    fileName = fileName,
                    absolutePath = savedPath,
                    createdAt = now,
                    schemaVersion = LocalBackupManager.BACKUP_SCHEMA_VERSION,
                    totalRecords = totalRecords,
                    encryptedEnvelope = encryptedEnvelope
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Decrypts, validates, and atomically restores a full encrypted backup into Room.
     * - Invalid passphrases, tampered ciphertexts, or malformed JSON fail BEFORE opening a write transaction.
     * - Live Room tables remain 100% untouched on any failure or exception.
     */
    suspend fun restoreEncryptedBackup(
        posDatabase: PosDatabase,
        encryptedEnvelope: String,
        passphrase: String
    ): Result<RestoreSummary> = withContext(Dispatchers.IO) {
        try {
            // 1. Decrypt first (fails immediately on wrong passphrase or corrupted envelope)
            val decryptedJson = LocalBackupManager.decryptBackupPayload(encryptedEnvelope, passphrase)

            // 2. Parse & validate schema BEFORE touching live DB
            val rootObj = JSONObject(decryptedJson)
            val schemaVersion = rootObj.optInt("schemaVersion", -1)
            require(schemaVersion in 1..LocalBackupManager.BACKUP_SCHEMA_VERSION) {
                "Unsupported backup schema version: $schemaVersion (app supports up to v${LocalBackupManager.BACKUP_SCHEMA_VERSION})."
            }
            val tablesObj = rootObj.optJSONObject("tables")
                ?: throw IllegalArgumentException("Backup payload missing canonical 'tables' section.")
            val createdAt = rootObj.optLong("createdAt", System.currentTimeMillis())

            // Pre-validate every table array structure before starting transaction
            val parsedTables = LinkedHashMap<String, JSONArray>()
            for (tableName in CANONICAL_TABLES) {
                if (tablesObj.has(tableName)) {
                    parsedTables[tableName] = tablesObj.getJSONArray(tableName)
                }
            }
            require(parsedTables.isNotEmpty()) {
                "Backup contains no recognized POS tables."
            }

            // 3. Atomic transactional restore (full rollback on any SQL error)
            var restoredTables = 0
            var restoredRecords = 0

            posDatabase.withTransaction {
                val db = posDatabase.openHelper.writableDatabase
                // Clear child tables first, then parent tables
                for (tableName in CANONICAL_TABLES.reversed()) {
                    if (parsedTables.containsKey(tableName) && tableExists(db, tableName)) {
                        db.execSQL("DELETE FROM $tableName")
                    }
                }

                // Restore parent tables before child tables
                for ((tableName, rowsArray) in parsedTables) {
                    if (!tableExists(db, tableName)) continue
                    val validColumns = getTableColumns(db, tableName)
                    if (validColumns.isEmpty()) continue

                    for (idx in 0 until rowsArray.length()) {
                        val rowObj = rowsArray.getJSONObject(idx)
                        val values = ContentValues()
                        val keys = rowObj.keys()
                        while (keys.hasNext()) {
                            val col = keys.next()
                            if (col !in validColumns) continue
                            if (rowObj.isNull(col)) {
                                values.putNull(col)
                            } else {
                                when (val raw = rowObj.get(col)) {
                                    is Int -> values.put(col, raw)
                                    is Long -> values.put(col, raw)
                                    is Double -> values.put(col, raw)
                                    is Float -> values.put(col, raw.toDouble())
                                    is Boolean -> values.put(col, if (raw) 1 else 0)
                                    is String -> values.put(col, raw)
                                    else -> values.put(col, raw.toString())
                                }
                            }
                        }
                        if (values.size() > 0) {
                            val rowId = db.insert(tableName, SQLiteDatabase.CONFLICT_REPLACE, values)
                            if (rowId == -1L) {
                                throw IllegalStateException("Failed to insert row $idx into table $tableName")
                            }
                            restoredRecords++
                        }
                    }
                    restoredTables++
                }
            }

            // Notify Room InvalidationTracker so all active UI Flows refresh immediately
            posDatabase.invalidationTracker.refreshVersionsAsync()

            Result.success(
                RestoreSummary(
                    schemaVersion = schemaVersion,
                    restoredTables = restoredTables,
                    restoredRecords = restoredRecords,
                    createdAt = createdAt
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Lists locally stored encrypted backup snapshots in descending chronological order.
     */
    fun listLocalBackupSnapshots(context: Context): List<LocalBackupSnapshotInfo> {
        val backupDir = File(context.filesDir, BACKUPS_SUBDIR)
        if (!backupDir.exists() || !backupDir.isDirectory) return emptyList()
        return backupDir.listFiles { file -> file.isFile && file.name.endsWith(".posbak") }
            ?.sortedByDescending { it.lastModified() }
            ?.map {
                LocalBackupSnapshotInfo(
                    fileName = it.name,
                    absolutePath = it.absolutePath,
                    sizeBytes = it.length(),
                    lastModified = it.lastModified()
                )
            } ?: emptyList()
    }

    private fun pruneOldLocalSnapshots(backupDir: File) {
        val files = backupDir.listFiles { file -> file.isFile && file.name.endsWith(".posbak") }
            ?.sortedByDescending { it.lastModified() } ?: return
        if (files.size > MAX_LOCAL_HISTORY_SNAPSHOTS) {
            files.drop(MAX_LOCAL_HISTORY_SNAPSHOTS).forEach { oldFile ->
                try {
                    oldFile.delete()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun tableExists(db: androidx.sqlite.db.SupportSQLiteDatabase, tableName: String): Boolean {
        return db.query(
            "SELECT name FROM sqlite_master WHERE type='table' AND name=?",
            arrayOf(tableName)
        ).use { cursor -> cursor.moveToFirst() }
    }

    private fun getTableColumns(db: androidx.sqlite.db.SupportSQLiteDatabase, tableName: String): Set<String> {
        val cols = mutableSetOf<String>()
        db.query("PRAGMA table_info($tableName)").use { cursor ->
            val nameIdx = cursor.getColumnIndex("name")
            if (nameIdx >= 0) {
                while (cursor.moveToNext()) {
                    cols.add(cursor.getString(nameIdx))
                }
            }
        }
        return cols
    }
}
