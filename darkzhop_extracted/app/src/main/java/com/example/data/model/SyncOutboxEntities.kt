package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object CloudOutboxStatus {
    const val PENDING = "PENDING"
    const val IN_FLIGHT = "IN_FLIGHT"
    const val CONFIRMED = "CONFIRMED"
    const val FAILED = "FAILED"
}

object CloudOutboxOperation {
    const val UPSERT = "UPSERT"
    const val DELETE = "DELETE"
    const val STOCK_DELTA = "STOCK_DELTA"
}

/**
 * Persistent local sync outbox guaranteeing offline-first durability:
 * Every local Room write is committed immediately, and outbound cloud mutations survive
 * offline periods, app restarts, and network drops until confirmed by Firestore server ACK.
 */
@Entity(
    tableName = "cloud_sync_outbox",
    indices = [
        Index(value = ["status"]),
        Index(value = ["entityType", "canonicalRecordId"]),
        Index(value = ["createdAtMs"])
    ]
)
data class CloudSyncOutboxEntity(
    @PrimaryKey(autoGenerate = true) val outboxId: Long = 0,
    val entityType: String,
    val localRecordKey: String,
    val canonicalRecordId: String,
    val operationType: String = CloudOutboxOperation.UPSERT,
    val payloadJson: String = "",
    val payloadHash: String = "",
    val status: String = CloudOutboxStatus.PENDING,
    val retryCount: Int = 0,
    val lastError: String = "",
    val stockOperationId: String = "",
    val stockMovementType: String = "",
    val stockDelta: Double = 0.0,
    val stockUnitCost: Double = 0.0,
    val stockReferenceId: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Authoritative mapping between canonical cloud record IDs and device-local Room primary keys,
 * together with monotonic revision state and SHA-256 payload hashes for conflict & echo prevention.
 */
@Entity(
    tableName = "cloud_record_revisions",
    indices = [
        Index(value = ["entityType", "localRecordKey"], unique = true)
    ]
)
data class CloudRecordRevisionEntity(
    @PrimaryKey val canonicalRecordId: String,
    val entityType: String,
    val localRecordKey: String,
    val cloudRevision: Long = 0L,
    val lastPayloadHash: String = "",
    val isDeleted: Boolean = false,
    val lastUpdatedByUid: String = "",
    val lastDeviceId: String = "",
    val serverUpdatedAtMs: Long = 0L,
    val localUpdatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Incremental delta-sync cursor persisted per workspace Room database so app restarts resume
 * without re-fetching the entire outlet dataset.
 */
@Entity(tableName = "cloud_sync_checkpoint_state")
data class CloudSyncCheckpointStateEntity(
    @PrimaryKey val checkpointKey: String = DEFAULT_CHECKPOINT_KEY,
    val lastServerTimestampMs: Long = 0L,
    val lastSyncedRevision: Long = 0L,
    val lastConfirmedSyncAtMs: Long = 0L
) {
    companion object {
        const val DEFAULT_CHECKPOINT_KEY = "outlet_records_delta"
    }
}

/**
 * Idempotency guard for stock ledger delta operations and imported batches so re-delivered
 * snapshots or retried uploads never double-apply stock deductions or receipts.
 */
@Entity(
    tableName = "cloud_applied_operations",
    indices = [
        Index(value = ["canonicalRecordId"])
    ]
)
data class CloudAppliedOperationEntity(
    @PrimaryKey val operationId: String,
    val entityType: String,
    val canonicalRecordId: String,
    val appliedAtMs: Long = System.currentTimeMillis()
)
