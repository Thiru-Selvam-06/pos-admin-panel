package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.model.CloudAppliedOperationEntity
import com.example.data.model.CloudOutboxOperation
import com.example.data.model.CloudOutboxStatus
import com.example.data.model.CloudRecordRevisionEntity
import com.example.data.model.CloudSyncCheckpointStateEntity
import com.example.data.model.CloudSyncOutboxEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncOutboxDao {

    // ==================== OUTBOX QUEUE ====================

    @Query(
        "SELECT * FROM cloud_sync_outbox WHERE status IN ('PENDING', 'FAILED', 'IN_FLIGHT') ORDER BY createdAtMs ASC, outboxId ASC"
    )
    suspend fun getActionableOutboxItems(): List<CloudSyncOutboxEntity>

    @Query("SELECT * FROM cloud_sync_outbox WHERE status IN ('PENDING', 'IN_FLIGHT', 'FAILED') ORDER BY createdAtMs ASC")
    fun getUnsyncedOutboxFlow(): Flow<List<CloudSyncOutboxEntity>>

    @Query("SELECT COUNT(*) FROM cloud_sync_outbox WHERE status IN ('PENDING', 'IN_FLIGHT')")
    fun getPendingOutboxCountFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM cloud_sync_outbox WHERE status = 'FAILED'")
    fun getFailedOutboxCountFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM cloud_sync_outbox WHERE status IN ('PENDING', 'IN_FLIGHT', 'FAILED')")
    suspend fun getUnsyncedOutboxCount(): Int

    @Query(
        "SELECT * FROM cloud_sync_outbox WHERE entityType = :entityType AND canonicalRecordId = :canonicalRecordId AND status IN ('PENDING', 'FAILED') ORDER BY outboxId DESC LIMIT 1"
    )
    suspend fun findCoalesciblePendingItem(
        entityType: String,
        canonicalRecordId: String
    ): CloudSyncOutboxEntity?

    @Query(
        "SELECT COUNT(*) FROM cloud_sync_outbox WHERE entityType = :entityType AND canonicalRecordId = :canonicalRecordId AND status IN ('PENDING', 'IN_FLIGHT', 'FAILED')"
    )
    suspend fun countUnsyncedForRecord(entityType: String, canonicalRecordId: String): Int

    @Query(
        "SELECT COALESCE(SUM(stockDelta), 0.0) FROM cloud_sync_outbox WHERE entityType = :entityType AND canonicalRecordId = :canonicalRecordId AND operationType = 'STOCK_DELTA' AND status IN ('PENDING', 'IN_FLIGHT', 'FAILED')"
    )
    suspend fun sumPendingStockDeltas(entityType: String, canonicalRecordId: String): Double

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOutboxItem(item: CloudSyncOutboxEntity): Long

    @Query("UPDATE cloud_sync_outbox SET status = :status, updatedAtMs = :updatedAtMs WHERE outboxId = :outboxId")
    suspend fun updateOutboxStatus(outboxId: Long, status: String, updatedAtMs: Long = System.currentTimeMillis())

    @Query(
        "UPDATE cloud_sync_outbox SET status = 'CONFIRMED', lastError = '', updatedAtMs = :updatedAtMs WHERE outboxId = :outboxId"
    )
    suspend fun markOutboxConfirmed(outboxId: Long, updatedAtMs: Long = System.currentTimeMillis())

    @Query(
        "UPDATE cloud_sync_outbox SET status = 'FAILED', retryCount = retryCount + 1, lastError = :error, updatedAtMs = :updatedAtMs WHERE outboxId = :outboxId"
    )
    suspend fun markOutboxFailed(
        outboxId: Long,
        error: String,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM cloud_sync_outbox WHERE status = 'CONFIRMED' AND updatedAtMs < :olderThanMs")
    suspend fun pruneConfirmedOutbox(olderThanMs: Long)

    @Query("UPDATE cloud_sync_outbox SET status = 'PENDING' WHERE status = 'IN_FLIGHT'")
    suspend fun resetInFlightOutboxToPending()

    @Transaction
    suspend fun enqueueCoalesced(item: CloudSyncOutboxEntity): Long {
        // Never coalesce distinct immutable stock delta ledger operations or financial creations
        if (item.operationType != CloudOutboxOperation.STOCK_DELTA) {
            val existing = findCoalesciblePendingItem(item.entityType, item.canonicalRecordId)
            if (existing != null && existing.operationType != CloudOutboxOperation.STOCK_DELTA) {
                return insertOutboxItem(
                    existing.copy(
                        localRecordKey = item.localRecordKey,
                        operationType = item.operationType,
                        payloadJson = item.payloadJson,
                        payloadHash = item.payloadHash,
                        status = CloudOutboxStatus.PENDING,
                        lastError = "",
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            }
        }
        return insertOutboxItem(item)
    }

    // ==================== REVISION & ID MAPPINGS ====================

    @Query("SELECT * FROM cloud_record_revisions WHERE canonicalRecordId = :canonicalRecordId LIMIT 1")
    suspend fun getRevisionByCanonicalId(canonicalRecordId: String): CloudRecordRevisionEntity?

    @Query(
        "SELECT * FROM cloud_record_revisions WHERE entityType = :entityType AND localRecordKey = :localRecordKey LIMIT 1"
    )
    suspend fun getRevisionByLocalKey(entityType: String, localRecordKey: String): CloudRecordRevisionEntity?

    @Query("SELECT * FROM cloud_record_revisions WHERE entityType = :entityType")
    suspend fun getRevisionsForType(entityType: String): List<CloudRecordRevisionEntity>

    @Query("SELECT COUNT(*) FROM cloud_record_revisions WHERE cloudRevision > 0")
    fun getSyncedRecordsCountFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM cloud_record_revisions WHERE cloudRevision > 0")
    suspend fun getSyncedRecordsCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRevision(revision: CloudRecordRevisionEntity)

    @Query("DELETE FROM cloud_record_revisions WHERE canonicalRecordId = :canonicalRecordId")
    suspend fun deleteRevision(canonicalRecordId: String)

    // ==================== CHECKPOINT STATE ====================

    @Query("SELECT * FROM cloud_sync_checkpoint_state WHERE checkpointKey = :key LIMIT 1")
    suspend fun getCheckpoint(key: String = CloudSyncCheckpointStateEntity.DEFAULT_CHECKPOINT_KEY): CloudSyncCheckpointStateEntity?

    @Query("SELECT * FROM cloud_sync_checkpoint_state WHERE checkpointKey = :key LIMIT 1")
    fun getCheckpointFlow(key: String = CloudSyncCheckpointStateEntity.DEFAULT_CHECKPOINT_KEY): Flow<CloudSyncCheckpointStateEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckpoint(state: CloudSyncCheckpointStateEntity)

    // ==================== IDEMPOTENT OPERATION DEDUPLICATION ====================

    @Query("SELECT EXISTS(SELECT 1 FROM cloud_applied_operations WHERE operationId = :operationId)")
    suspend fun isOperationApplied(operationId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun markOperationApplied(entity: CloudAppliedOperationEntity)
}
