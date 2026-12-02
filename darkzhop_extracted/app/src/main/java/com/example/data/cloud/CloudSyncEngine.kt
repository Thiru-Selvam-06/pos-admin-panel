package com.example.data.cloud

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.data.local.PosDatabase
import com.example.data.model.CloudAppliedOperationEntity
import com.example.data.model.CloudOutboxOperation
import com.example.data.model.CloudOutboxStatus
import com.example.data.model.CloudRecordRevisionEntity
import com.example.data.model.CloudSyncCheckpointStateEntity
import com.example.data.model.CloudSyncOutboxEntity
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.UUID

data class CloudSyncContext(
    val scopeKey: String,
    val uid: String,
    val businessId: String,
    val outletId: String,
    val ownerUserId: String,
    val authorizedMemberUids: List<String>,
    val role: CloudBusinessRole,
    val syncEnabled: Boolean,
    val effectivePermissions: Set<String> = com.example.data.model.MarkOsPermissionRegistry.defaultPermissionsForRole(role),
    val permissionsCustomized: Boolean = false
) {
    val isReadyForNetworkSync: Boolean
        get() = syncEnabled &&
            uid.isNotBlank() &&
            businessId.isNotBlank() &&
            outletId.isNotBlank() &&
            ownerUserId.isNotBlank() &&
            scopeKey != PosDatabase.SCOPE_LOCAL_ONLY &&
            scopeKey != PosDatabase.SCOPE_AUTH_GATE
}

data class CloudSyncTelemetry(
    val scopeKey: String = PosDatabase.SCOPE_AUTH_GATE,
    val syncEnabledForWorkspace: Boolean = false,
    val pendingCount: Int = 0,
    val failedCount: Int = 0,
    val syncedRecordsCount: Int = 0,
    val lastSyncedEpochMs: Long? = null,
    val isSyncing: Boolean = false,
    val isRealtimeActive: Boolean = false,
    val hasPermissionError: Boolean = false,
    val statusDetail: String? = null
)

/**
 * Offline-first multi-device synchronization engine backed by Room (`cloud_sync_outbox`,
 * `cloud_record_revisions`, `cloud_sync_checkpoint_state`, `cloud_applied_operations`) and
 * Firestore `/businesses/{businessId}/outlets/{outletId}/records`.
 */
class CloudSyncEngine private constructor(appContext: Context) {

    private val context = appContext.applicationContext
    private val deviceId: String = CloudDeviceIdentity.getOrCreateDeviceId(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val flushMutex = Mutex()
    private val stateMutex = Mutex()

    private val _telemetry = MutableStateFlow(CloudSyncTelemetry())
    val telemetry: StateFlow<CloudSyncTelemetry> = _telemetry.asStateFlow()

    @Volatile
    private var activeSyncContext: CloudSyncContext? = null

    @Volatile
    private var activeDatabase: PosDatabase? = null

    private var telemetryObserverJob: Job? = null
    private var flushTriggerJob: Job? = null
    private var recordsListener: ListenerRegistration? = null

    fun currentDeviceId(): String = deviceId

    fun configureWorkspace(syncContext: CloudSyncContext?, database: PosDatabase?) {
        scope.launch {
            stateMutex.withLock {
                val previousScope = activeSyncContext?.scopeKey
                val previousSyncEnabled = activeSyncContext?.syncEnabled
                val newScope = syncContext?.scopeKey

                val sameContext = syncContext != null &&
                    previousScope == newScope &&
                    previousSyncEnabled == syncContext.syncEnabled &&
                    activeSyncContext?.role == syncContext.role &&
                    activeSyncContext?.effectivePermissions == syncContext.effectivePermissions &&
                    activeSyncContext?.permissionsCustomized == syncContext.permissionsCustomized &&
                    activeSyncContext?.ownerUserId == syncContext.ownerUserId &&
                    activeSyncContext?.authorizedMemberUids == syncContext.authorizedMemberUids &&
                    activeDatabase === database

                if (sameContext) return@withLock

                tearDownListenersLocked()
                activeSyncContext = syncContext
                activeDatabase = database

                if (syncContext == null || database == null ||
                    syncContext.scopeKey == PosDatabase.SCOPE_AUTH_GATE
                ) {
                    _telemetry.value = CloudSyncTelemetry()
                    return@withLock
                }

                // Sanitize local cache immediately if member has restricted permissions
                if (syncContext.role != CloudBusinessRole.OWNER) {
                    CloudSyncApplicator(
                        posDatabase = database,
                        localDeviceId = deviceId,
                        role = syncContext.role,
                        effectivePermissions = syncContext.effectivePermissions
                    ).sanitizeLocalCacheForPermissions()
                }

                database.syncOutboxDao().resetInFlightOutboxToPending()
                startTelemetryCollectionLocked(syncContext, database)

                if (syncContext.isReadyForNetworkSync) {
                    attachRealtimeListenerLocked(syncContext, database)
                    triggerFlushInternal(syncContext, database)
                }
            }
        }
    }

    fun stop() {
        scope.launch {
            stateMutex.withLock {
                tearDownListenersLocked()
                activeSyncContext = null
                activeDatabase = null
                _telemetry.value = CloudSyncTelemetry()
            }
        }
    }

    fun requestSyncNow() {
        val ctx = activeSyncContext ?: return
        val db = activeDatabase ?: return
        if (!ctx.isReadyForNetworkSync) return
        scope.launch {
            flushOutbox(ctx, db)
            pullDeltasOnce(ctx, db)
        }
    }

    private fun tearDownListenersLocked() {
        telemetryObserverJob?.cancel()
        telemetryObserverJob = null
        flushTriggerJob?.cancel()
        flushTriggerJob = null
        recordsListener?.remove()
        recordsListener = null
    }

    private fun startTelemetryCollectionLocked(syncContext: CloudSyncContext, db: PosDatabase) {
        val dao = db.syncOutboxDao()
        telemetryObserverJob = scope.launch {
            combine(
                dao.getPendingOutboxCountFlow(),
                dao.getFailedOutboxCountFlow(),
                dao.getSyncedRecordsCountFlow(),
                dao.getCheckpointFlow()
            ) { pending, failed, synced, checkpoint ->
                val cur = _telemetry.value
                cur.copy(
                    scopeKey = syncContext.scopeKey,
                    syncEnabledForWorkspace = syncContext.isReadyForNetworkSync,
                    pendingCount = pending,
                    failedCount = failed,
                    syncedRecordsCount = synced,
                    lastSyncedEpochMs = checkpoint?.lastConfirmedSyncAtMs?.takeIf { it > 0L },
                    statusDetail = buildStatusDetail(syncContext, pending, failed, cur.statusDetail, cur.hasPermissionError)
                )
            }.collectLatest { next ->
                _telemetry.value = next
            }
        }
    }

    private fun buildStatusDetail(
        ctx: CloudSyncContext,
        pending: Int,
        failed: Int,
        rawError: String?,
        hasPermError: Boolean
    ): String? {
        if (!ctx.syncEnabled) return "Auto-sync disabled in Sync & Devices preferences."
        if (hasPermError) return "Sync paused: workspace permission or outlet assignment issue."
        if (failed > 0 && !rawError.isNullOrBlank()) return rawError
        if (pending > 0) return "$pending local change(s) queued for cloud sync."
        return rawError
    }

    private fun attachRealtimeListenerLocked(ctx: CloudSyncContext, db: PosDatabase) {
        val firestore = MarkOsCloudFoundation.getActiveFirestoreOrNull(context) ?: return
        val applicator = CloudSyncApplicator(
            posDatabase = db,
            localDeviceId = deviceId,
            role = ctx.role,
            effectivePermissions = ctx.effectivePermissions
        )

        scope.launch {
            val checkpoint = db.syncOutboxDao().getCheckpoint()
            val cursorMs = checkpoint?.lastServerTimestampMs ?: 0L
            val collectionRef = firestore.collection(CloudCollections.BUSINESSES)
                .document(ctx.businessId)
                .collection(CloudCollections.OUTLETS)
                .document(ctx.outletId)
                .collection(CloudCollections.RECORDS)

            val readableTypes = com.example.data.model.MarkOsPermissionRegistry.authorizedReadableEntityTypes(
                role = ctx.role,
                effectivePermissions = ctx.effectivePermissions
            )
            val isRestrictedEntitySet = ctx.role != CloudBusinessRole.OWNER &&
                readableTypes.size < CloudRecordEntityType.entries.size

            val query: Query = if (isRestrictedEntitySet) {
                val allowedNames = readableTypes.map { it.name }.ifEmpty { listOf("SETTINGS") }
                // Single-field whereIn requires zero extra composite indexes on pos-development-7fa10
                collectionRef.whereIn("entityType", allowedNames)
            } else if (cursorMs > 2_500L) {
                collectionRef
                    .whereGreaterThan("updatedAt", Timestamp(Date(cursorMs - 2_000L)))
                    .orderBy("updatedAt", Query.Direction.ASCENDING)
            } else {
                collectionRef.orderBy("updatedAt", Query.Direction.ASCENDING)
            }

            // First server pull ensures genuine Source.SERVER convergence on session attach
            pullDeltasOnce(ctx, db)

            stateMutex.withLock {
                if (activeSyncContext?.scopeKey != ctx.scopeKey || !ctx.isReadyForNetworkSync) {
                    return@withLock
                }
                recordsListener?.remove()
                recordsListener = query.addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        val isPerm = error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                        _telemetry.value = _telemetry.value.copy(
                            isRealtimeActive = false,
                            hasPermissionError = isPerm,
                            statusDetail = error.localizedMessage ?: "Realtime sync listener paused"
                        )
                        Log.w(TAG, "Realtime listener error on ${ctx.businessId}/${ctx.outletId}", error)
                        return@addSnapshotListener
                    }

                    if (snapshot == null) return@addSnapshotListener
                    val isServerBacked = !snapshot.metadata.isFromCache
                    val records = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(CloudOutletRecord::class.java)?.copy(id = doc.id)
                    }

                    _telemetry.value = _telemetry.value.copy(
                        isRealtimeActive = true,
                        hasPermissionError = false
                    )

                    if (records.isNotEmpty()) {
                        scope.launch {
                            val result = applicator.applyRemoteRecords(records)
                            if (result.appliedCount > 0 || result.maxServerUpdatedAtMs > 0L) {
                                advanceLocalCheckpoint(
                                    db = db,
                                    serverTsMs = result.maxServerUpdatedAtMs,
                                    maxRevision = result.maxRevisionSeen,
                                    confirmedNow = isServerBacked
                                )
                            }
                            if (isServerBacked && result.maxRevisionSeen > 0L) {
                                pushRemoteSyncCheckpoint(ctx, firestore, result.maxRevisionSeen)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun triggerFlushInternal(ctx: CloudSyncContext, db: PosDatabase) {
        flushTriggerJob?.cancel()
        flushTriggerJob = scope.launch {
            flushOutbox(ctx, db)
        }
    }

    /**
     * Explicit notification called after a local Room mutation enqueues into `cloud_sync_outbox`.
     */
    fun notifyLocalMutationQueued(scopeKey: String) {
        val ctx = activeSyncContext ?: return
        val db = activeDatabase ?: return
        if (ctx.scopeKey != scopeKey || !ctx.isReadyForNetworkSync) return
        triggerFlushInternal(ctx, db)
    }

    suspend fun pullDeltasOnce(
        ctx: CloudSyncContext,
        db: PosDatabase
    ): Result<Int> = withContext(Dispatchers.IO) {
        if (!ctx.isReadyForNetworkSync) return@withContext Result.success(0)
        val firestore = MarkOsCloudFoundation.getActiveFirestoreOrNull(context)
            ?: return@withContext Result.failure(IllegalStateException("Cloud Firestore unavailable"))

        try {
            _telemetry.value = _telemetry.value.copy(isSyncing = true)
            val checkpoint = db.syncOutboxDao().getCheckpoint()
            val cursorMs = checkpoint?.lastServerTimestampMs ?: 0L
            val collectionRef = firestore.collection(CloudCollections.BUSINESSES)
                .document(ctx.businessId)
                .collection(CloudCollections.OUTLETS)
                .document(ctx.outletId)
                .collection(CloudCollections.RECORDS)

            val readableTypes = com.example.data.model.MarkOsPermissionRegistry.authorizedReadableEntityTypes(
                role = ctx.role,
                effectivePermissions = ctx.effectivePermissions
            )
            val isRestrictedEntitySet = ctx.role != CloudBusinessRole.OWNER &&
                readableTypes.size < CloudRecordEntityType.entries.size

            val query = if (isRestrictedEntitySet) {
                val allowedNames = readableTypes.map { it.name }.ifEmpty { listOf("SETTINGS") }
                collectionRef.whereIn("entityType", allowedNames)
            } else if (cursorMs > 2_500L) {
                collectionRef
                    .whereGreaterThan("updatedAt", Timestamp(Date(cursorMs - 2_000L)))
                    .orderBy("updatedAt", Query.Direction.ASCENDING)
            } else {
                collectionRef.orderBy("updatedAt", Query.Direction.ASCENDING)
            }

            val snapshot = query.get(Source.SERVER).await()
            val records = snapshot.documents.mapNotNull { doc ->
                doc.toObject(CloudOutletRecord::class.java)?.copy(id = doc.id)
            }
            val applicator = CloudSyncApplicator(
                posDatabase = db,
                localDeviceId = deviceId,
                role = ctx.role,
                effectivePermissions = ctx.effectivePermissions
            )
            val result = applicator.applyRemoteRecords(records)
            val nowMs = System.currentTimeMillis()
            advanceLocalCheckpoint(
                db = db,
                serverTsMs = maxOf(cursorMs, result.maxServerUpdatedAtMs),
                maxRevision = result.maxRevisionSeen,
                confirmedNow = true,
                confirmedAtMs = nowMs
            )
            if (result.maxRevisionSeen > 0L) {
                pushRemoteSyncCheckpoint(ctx, firestore, result.maxRevisionSeen)
            }
            _telemetry.value = _telemetry.value.copy(
                isSyncing = false,
                isRealtimeActive = true,
                hasPermissionError = false,
                lastSyncedEpochMs = nowMs,
                statusDetail = null
            )
            Result.success(result.appliedCount)
        } catch (e: Exception) {
            val isPerm = (e as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
            _telemetry.value = _telemetry.value.copy(
                isSyncing = false,
                hasPermissionError = isPerm,
                statusDetail = e.localizedMessage ?: "Cloud pull failed"
            )
            Result.failure(e)
        }
    }

    suspend fun flushOutbox(
        ctx: CloudSyncContext,
        db: PosDatabase
    ): Result<Int> = flushMutex.withLock {
        withContext(Dispatchers.IO) {
            if (!ctx.isReadyForNetworkSync) return@withContext Result.success(0)
            val firestore = MarkOsCloudFoundation.getActiveFirestoreOrNull(context)
                ?: return@withContext Result.failure(IllegalStateException("Cloud Firestore unavailable"))

            val outboxDao = db.syncOutboxDao()
            val pendingItems = outboxDao.getActionableOutboxItems()
            if (pendingItems.isEmpty()) return@withContext Result.success(0)

            _telemetry.value = _telemetry.value.copy(isSyncing = true)
            var flushedCount = 0
            var maxRevConfirmed = 0L
            val failedCanonicalIds = mutableSetOf<String>()

            try {
                for (item in pendingItems) {
                    if (item.canonicalRecordId in failedCanonicalIds) {
                        continue
                    }
                    val entityType = CloudRecordEntityType.parseOrDefault(item.entityType)
                    if (entityType == null) {
                        outboxDao.markOutboxFailed(item.outboxId, "Unknown entityType: ${item.entityType}")
                        failedCanonicalIds.add(item.canonicalRecordId)
                        continue
                    }

                    val isDelete = item.operationType == CloudOutboxOperation.DELETE
                    val isStockDelta = item.operationType == CloudOutboxOperation.STOCK_DELTA
                    val existingRev = outboxDao.getRevisionByCanonicalId(item.canonicalRecordId)
                    val isUpdate = isStockDelta || (existingRev != null && existingRev.cloudRevision > 0L)
                    val allowed = if (isUpdate) {
                        com.example.data.model.MarkOsPermissionRegistry.canUpdateEntityType(
                            role = ctx.role,
                            effectivePermissions = ctx.effectivePermissions,
                            entityType = entityType,
                            isAtomicStockDelta = isStockDelta,
                            stockMovementType = item.stockMovementType,
                            isSoftDelete = isDelete
                        )
                    } else {
                        com.example.data.model.MarkOsPermissionRegistry.canCreateEntityType(
                            role = ctx.role,
                            effectivePermissions = ctx.effectivePermissions,
                            entityType = entityType
                        )
                    }

                    if (!allowed || (isDelete && entityType.isFinancialImmutable)) {
                        outboxDao.markOutboxFailed(
                            item.outboxId,
                            "Permission denied for ${ctx.role.name} on ${entityType.name}"
                        )
                        failedCanonicalIds.add(item.canonicalRecordId)
                        continue
                    }

                    outboxDao.updateOutboxStatus(item.outboxId, CloudOutboxStatus.IN_FLIGHT)

                    val docRef = firestore.collection(CloudCollections.BUSINESSES)
                        .document(ctx.businessId)
                        .collection(CloudCollections.OUTLETS)
                        .document(ctx.outletId)
                        .collection(CloudCollections.RECORDS)
                        .document(item.canonicalRecordId)

                    try {
                        val confirmedPair = if (isStockDelta) {
                            executeStockDeltaTransaction(
                                ctx = ctx,
                                firestore = firestore,
                                docRef = docRef,
                                item = item,
                                entityType = entityType
                            )
                        } else {
                            val rev = uploadOutboxItemWithConflictRecovery(
                                ctx = ctx,
                                docRef = docRef,
                                item = item,
                                entityType = entityType,
                                existingRev = existingRev,
                                isDelete = isDelete
                            )
                            rev to item.payloadHash
                        }

                        outboxDao.upsertRevision(
                            CloudRecordRevisionEntity(
                                canonicalRecordId = item.canonicalRecordId,
                                entityType = entityType.name,
                                localRecordKey = item.localRecordKey,
                                cloudRevision = confirmedPair.first,
                                lastPayloadHash = confirmedPair.second,
                                isDeleted = isDelete,
                                lastUpdatedByUid = ctx.uid,
                                lastDeviceId = deviceId,
                                serverUpdatedAtMs = System.currentTimeMillis(),
                                localUpdatedAtMs = item.updatedAtMs
                            )
                        )
                        outboxDao.markOutboxConfirmed(item.outboxId)
                        flushedCount++
                        if (confirmedPair.first > maxRevConfirmed) {
                            maxRevConfirmed = confirmedPair.first
                        }
                    } catch (e: Exception) {
                        val msg = e.localizedMessage ?: "Sync upload failed"
                        outboxDao.markOutboxFailed(item.outboxId, msg)
                        failedCanonicalIds.add(item.canonicalRecordId)
                        val isPerm = (e as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                        _telemetry.value = _telemetry.value.copy(
                            hasPermissionError = isPerm,
                            statusDetail = msg
                        )
                    }
                }

                if (flushedCount > 0) {
                    val nowMs = System.currentTimeMillis()
                    advanceLocalCheckpoint(
                        db = db,
                        serverTsMs = 0L,
                        maxRevision = maxRevConfirmed,
                        confirmedNow = true,
                        confirmedAtMs = nowMs
                    )
                    if (maxRevConfirmed > 0L) {
                        pushRemoteSyncCheckpoint(ctx, firestore, maxRevConfirmed)
                    }
                    outboxDao.pruneConfirmedOutbox(nowMs - 7L * 24L * 60L * 60L * 1000L)
                    _telemetry.value = _telemetry.value.copy(
                        lastSyncedEpochMs = nowMs,
                        hasPermissionError = false,
                        statusDetail = null
                    )
                }

                _telemetry.value = _telemetry.value.copy(isSyncing = false)
                Result.success(flushedCount)
            } catch (e: Exception) {
                _telemetry.value = _telemetry.value.copy(
                    isSyncing = false,
                    statusDetail = e.localizedMessage ?: "Sync flush error"
                )
                Result.failure(e)
            }
        }
    }

    private suspend fun executeStockDeltaTransaction(
        ctx: CloudSyncContext,
        firestore: FirebaseFirestore,
        docRef: com.google.firebase.firestore.DocumentReference,
        item: CloudSyncOutboxEntity,
        entityType: CloudRecordEntityType
    ): Pair<Long, String> {
        val opId = item.stockOperationId.ifBlank {
            "OP_${CloudDeviceIdentity.shortPrefix(deviceId)}_${item.outboxId}"
        }
        val ledgerRef = firestore.collection(CloudCollections.BUSINESSES)
            .document(ctx.businessId)
            .collection(CloudCollections.OUTLETS)
            .document(ctx.outletId)
            .collection(CloudCollections.STOCK_LEDGER)
            .document(opId)

        return firestore.runTransaction { tx ->
            val recordSnap = tx.get(docRef)
            if (!recordSnap.exists()) {
                throw IllegalStateException("Target stock document ${item.canonicalRecordId} does not exist on server yet.")
            }
            val ledgerSnap = tx.get(ledgerRef)
            val serverRev = (recordSnap.getLong("revision") ?: 1L).coerceAtLeast(1L)
            if (ledgerSnap.exists()) {
                val existingHash = recordSnap.getString("payloadHash") ?: item.payloadHash
                return@runTransaction serverRev to existingHash
            }

            val basePayloadJson = recordSnap.getString("payloadJson")
                ?.takeIf { it.isNotBlank() }
                ?: item.payloadJson
            val mutated = CloudRecordCodec.applyStockDeltaToPayloadJson(
                targetEntityType = entityType,
                existingPayloadJson = basePayloadJson,
                delta = item.stockDelta,
                unitCost = item.stockUnitCost,
                movementType = item.stockMovementType.ifBlank { "SALE" },
                updatedAtMs = item.updatedAtMs
            )
            val nextRev = serverRev + 1L

            val ledgerEntry = CloudStockLedgerEntry(
                id = opId,
                businessId = ctx.businessId,
                outletId = ctx.outletId,
                ownerUserId = ctx.ownerUserId,
                operationId = opId,
                targetEntityType = entityType.name,
                targetRecordId = item.canonicalRecordId,
                targetLocalKey = item.localRecordKey.take(128),
                movementType = item.stockMovementType.ifBlank { "SALE" },
                delta = item.stockDelta,
                unitCost = item.stockUnitCost.takeIf { it > 0.0 },
                referenceId = item.stockReferenceId.take(128),
                actorUserId = ctx.uid,
                deviceId = deviceId
            )
            tx.set(ledgerRef, ledgerEntry.toCreateMap())
            tx.update(
                docRef,
                mapOf(
                    "revision" to nextRev,
                    "updatedByUserId" to ctx.uid,
                    "deviceId" to deviceId,
                    "payloadJson" to mutated.updatedPayloadJson,
                    "payloadHash" to mutated.updatedPayloadHash,
                    "clientUpdatedAtMs" to item.updatedAtMs,
                    "stockLedgerOperationId" to opId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            nextRev to mutated.updatedPayloadHash
        }.await()
    }

    private suspend fun uploadOutboxItemWithConflictRecovery(
        ctx: CloudSyncContext,
        docRef: com.google.firebase.firestore.DocumentReference,
        item: CloudSyncOutboxEntity,
        entityType: CloudRecordEntityType,
        existingRev: CloudRecordRevisionEntity?,
        isDelete: Boolean
    ): Long {
        val members = ctx.authorizedMemberUids.ifEmpty { listOf(ctx.ownerUserId, ctx.uid) }.distinct()
        val knownRev = existingRev?.cloudRevision ?: 0L

        if (knownRev <= 0L) {
            val createModel = CloudOutletRecord(
                id = item.canonicalRecordId,
                businessId = ctx.businessId,
                outletId = ctx.outletId,
                ownerUserId = ctx.ownerUserId,
                authorizedMemberUids = members,
                entityType = entityType.name,
                localRecordKey = item.localRecordKey.take(128),
                schemaVersion = CloudRecordCodec.SCHEMA_VERSION,
                revision = 1L,
                deletedFlag = false,
                updatedByUserId = ctx.uid,
                deviceId = deviceId,
                payloadJson = item.payloadJson,
                payloadHash = item.payloadHash,
                clientUpdatedAtMs = item.updatedAtMs
            )
            try {
                docRef.set(createModel.toCreateMap()).await()
                return 1L
            } catch (e: FirebaseFirestoreException) {
                // If another device already created this canonical document (e.g., SETTINGS_1 or CAT_...), rebase & update!
                if (e.code == FirebaseFirestoreException.Code.ALREADY_EXISTS ||
                    e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                ) {
                    val serverSnap = docRef.get(Source.SERVER).await()
                    if (serverSnap.exists()) {
                        val serverRev = (serverSnap.getLong("revision") ?: 1L).coerceAtLeast(1L)
                        val nextRev = serverRev + 1L
                        val updateModel = createModel.copy(
                            revision = nextRev,
                            deletedFlag = isDelete
                        )
                        docRef.update(updateModel.toUpdateMap(includeAuthorizedMembers = false)).await()
                        return nextRev
                    }
                }
                throw e
            }
        } else {
            val nextRev = knownRev + 1L
            val updateModel = CloudOutletRecord(
                id = item.canonicalRecordId,
                businessId = ctx.businessId,
                outletId = ctx.outletId,
                ownerUserId = ctx.ownerUserId,
                authorizedMemberUids = members,
                entityType = entityType.name,
                localRecordKey = item.localRecordKey.take(128),
                schemaVersion = CloudRecordCodec.SCHEMA_VERSION,
                revision = nextRev,
                deletedFlag = isDelete,
                updatedByUserId = ctx.uid,
                deviceId = deviceId,
                payloadJson = if (isDelete && item.payloadJson.isBlank()) null else item.payloadJson,
                payloadHash = item.payloadHash.ifBlank { null },
                clientUpdatedAtMs = item.updatedAtMs
            )
            try {
                docRef.update(updateModel.toUpdateMap(includeAuthorizedMembers = false)).await()
                return nextRev
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                    e.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION
                ) {
                    // Fetch latest server revision in case another device updated first
                    val serverSnap = docRef.get(Source.SERVER).await()
                    if (serverSnap.exists()) {
                        val serverRev = (serverSnap.getLong("revision") ?: knownRev).coerceAtLeast(1L)
                        if (serverRev >= nextRev) {
                            val rebasedNext = serverRev + 1L
                            val rebased = updateModel.copy(revision = rebasedNext)
                            docRef.update(rebased.toUpdateMap(includeAuthorizedMembers = false)).await()
                            return rebasedNext
                        }
                    }
                }
                throw e
            }
        }
    }

    private suspend fun advanceLocalCheckpoint(
        db: PosDatabase,
        serverTsMs: Long,
        maxRevision: Long,
        confirmedNow: Boolean,
        confirmedAtMs: Long = System.currentTimeMillis()
    ) {
        val dao = db.syncOutboxDao()
        val existing = dao.getCheckpoint()
        dao.upsertCheckpoint(
            CloudSyncCheckpointStateEntity(
                checkpointKey = CloudSyncCheckpointStateEntity.DEFAULT_CHECKPOINT_KEY,
                lastServerTimestampMs = maxOf(existing?.lastServerTimestampMs ?: 0L, serverTsMs),
                lastSyncedRevision = maxOf(existing?.lastSyncedRevision ?: 0L, maxRevision),
                lastConfirmedSyncAtMs = if (confirmedNow) {
                    maxOf(existing?.lastConfirmedSyncAtMs ?: 0L, confirmedAtMs)
                } else {
                    existing?.lastConfirmedSyncAtMs ?: 0L
                }
            )
        )
    }

    private suspend fun pushRemoteSyncCheckpoint(
        ctx: CloudSyncContext,
        firestore: FirebaseFirestore,
        lastRevision: Long
    ) {
        if (ctx.role == CloudBusinessRole.ACCOUNTANT) return // Accountant is read-only
        runCatching {
            val cpRef = firestore.collection(CloudCollections.BUSINESSES)
                .document(ctx.businessId)
                .collection(CloudCollections.OUTLETS)
                .document(ctx.outletId)
                .collection(CloudCollections.SYNC_CHECKPOINTS)
                .document(deviceId)
            val snap = cpRef.get(Source.SERVER).await()
            val members = ctx.authorizedMemberUids.ifEmpty { listOf(ctx.ownerUserId, ctx.uid) }.distinct()
            val appVer = BuildConfig.VERSION_NAME.take(32).ifBlank { "1.0" }
            if (!snap.exists()) {
                val model = CloudOutletSyncCheckpoint(
                    businessId = ctx.businessId,
                    outletId = ctx.outletId,
                    ownerUserId = ctx.ownerUserId,
                    authorizedMemberUids = members,
                    deviceId = deviceId,
                    lastActorUserId = ctx.uid,
                    lastSyncedRevision = lastRevision.coerceAtLeast(0L),
                    appVersion = appVer
                )
                cpRef.set(model.toCreateMap()).await()
            } else {
                val existingRev = snap.getLong("lastSyncedRevision") ?: 0L
                val safeRev = maxOf(existingRev, lastRevision)
                cpRef.update(
                    mapOf(
                        "lastActorUserId" to ctx.uid,
                        "lastSyncedRevision" to safeRev,
                        "appVersion" to appVer,
                        "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    companion object {
        private const val TAG = "CloudSyncEngine"

        @Volatile
        private var INSTANCE: CloudSyncEngine? = null

        fun getInstance(context: Context): CloudSyncEngine {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: CloudSyncEngine(context.applicationContext).also { INSTANCE = it }
            }
        }

        /**
         * Resolves or allocates a persistent canonical record ID inside `posDatabase.syncOutboxDao()`
         * so offline child mutations can reference their parent `canonicalRecordId` immediately.
         */
        suspend fun resolveOrAllocateCanonicalId(
            posDatabase: PosDatabase,
            deviceId: String,
            entityType: CloudRecordEntityType,
            localRecordKey: String
        ): String = withContext(Dispatchers.IO) {
            val dao = posDatabase.syncOutboxDao()
            val existing = dao.getRevisionByLocalKey(entityType.name, localRecordKey)
            if (existing != null) return@withContext existing.canonicalRecordId
            val allocated = CloudRecordCodec.resolveCanonicalId(
                entityType = entityType,
                localRecordKey = localRecordKey,
                existingCanonicalId = null,
                deviceId = deviceId
            )
            dao.upsertRevision(
                CloudRecordRevisionEntity(
                    canonicalRecordId = allocated,
                    entityType = entityType.name,
                    localRecordKey = localRecordKey,
                    cloudRevision = 0L,
                    lastPayloadHash = "",
                    isDeleted = false,
                    lastDeviceId = deviceId,
                    localUpdatedAtMs = System.currentTimeMillis()
                )
            )
            allocated
        }

        /**
         * Enqueues a local mutation cleanly into the workspace's `cloud_sync_outbox` (for cloud
         * workspaces only — strictly no-op in `LOCAL_ONLY` or `AUTH_GATE` scopes!) and notifies
         * the active [CloudSyncEngine] if running.
         */
        suspend fun enqueueLocalUpsert(
            context: Context?,
            posDatabase: PosDatabase,
            entityType: CloudRecordEntityType,
            localRecordKey: String,
            payloadJson: String
        ) = withContext(Dispatchers.IO) {
            val currentScope = PosDatabase.activeScopeKey
            if (!shouldEnqueueForScope(currentScope)) return@withContext

            val deviceId = context?.let { CloudDeviceIdentity.getOrCreateDeviceId(it) } ?: "pos_local"
            val canonicalId = resolveOrAllocateCanonicalId(
                posDatabase = posDatabase,
                deviceId = deviceId,
                entityType = entityType,
                localRecordKey = localRecordKey
            )
            val hash = CloudRecordCodec.sha256Hex(payloadJson)
            val now = System.currentTimeMillis()
            posDatabase.syncOutboxDao().enqueueCoalesced(
                CloudSyncOutboxEntity(
                    entityType = entityType.name,
                    localRecordKey = localRecordKey,
                    canonicalRecordId = canonicalId,
                    operationType = CloudOutboxOperation.UPSERT,
                    payloadJson = payloadJson,
                    payloadHash = hash,
                    status = CloudOutboxStatus.PENDING,
                    createdAtMs = now,
                    updatedAtMs = now
                )
            )
            context?.let { getInstance(it).notifyLocalMutationQueued(currentScope) }
        }

        suspend fun enqueueLocalDelete(
            context: Context?,
            posDatabase: PosDatabase,
            entityType: CloudRecordEntityType,
            localRecordKey: String
        ) = withContext(Dispatchers.IO) {
            val currentScope = PosDatabase.activeScopeKey
            if (!shouldEnqueueForScope(currentScope)) return@withContext
            if (entityType.isFinancialImmutable) return@withContext

            val deviceId = context?.let { CloudDeviceIdentity.getOrCreateDeviceId(it) } ?: "pos_local"
            val canonicalId = resolveOrAllocateCanonicalId(
                posDatabase = posDatabase,
                deviceId = deviceId,
                entityType = entityType,
                localRecordKey = localRecordKey
            )
            val now = System.currentTimeMillis()
            posDatabase.syncOutboxDao().enqueueCoalesced(
                CloudSyncOutboxEntity(
                    entityType = entityType.name,
                    localRecordKey = localRecordKey,
                    canonicalRecordId = canonicalId,
                    operationType = CloudOutboxOperation.DELETE,
                    payloadJson = "",
                    payloadHash = "DELETED",
                    status = CloudOutboxStatus.PENDING,
                    createdAtMs = now,
                    updatedAtMs = now
                )
            )
            context?.let { getInstance(it).notifyLocalMutationQueued(currentScope) }
        }

        /**
         * Enqueues a non-coalesced, idempotent atomic stock delta (`STOCK_DELTA`) against an
         * inventory-tracked entity (`PRODUCT`, `PRODUCT_VARIANT`, `RAW_MATERIAL`, `PRODUCT_LOT`).
         */
        suspend fun enqueueStockDelta(
            context: Context?,
            posDatabase: PosDatabase,
            targetEntityType: CloudRecordEntityType,
            targetLocalKey: String,
            delta: Double,
            movementType: String,
            unitCost: Double = 0.0,
            referenceId: String = "",
            fallbackPayloadJson: String = ""
        ) = withContext(Dispatchers.IO) {
            val currentScope = PosDatabase.activeScopeKey
            if (!shouldEnqueueForScope(currentScope)) return@withContext
            if (delta == 0.0) return@withContext

            val deviceId = context?.let { CloudDeviceIdentity.getOrCreateDeviceId(it) } ?: "pos_local"
            val canonicalId = resolveOrAllocateCanonicalId(
                posDatabase = posDatabase,
                deviceId = deviceId,
                entityType = targetEntityType,
                localRecordKey = targetLocalKey
            )
            val opId = "OP_${CloudDeviceIdentity.shortPrefix(deviceId)}_" +
                "${CloudRecordCodec.sanitizeIdSegment(movementType, 16)}_" +
                UUID.randomUUID().toString().replace("-", "").take(12)

            val outboxDao = posDatabase.syncOutboxDao()
            // Local Room DB already applied this delta, so record opId to prevent double-application on remote echo
            outboxDao.markOperationApplied(
                CloudAppliedOperationEntity(
                    operationId = opId,
                    entityType = targetEntityType.name,
                    canonicalRecordId = canonicalId
                )
            )
            val now = System.currentTimeMillis()
            outboxDao.enqueueCoalesced(
                CloudSyncOutboxEntity(
                    entityType = targetEntityType.name,
                    localRecordKey = targetLocalKey,
                    canonicalRecordId = canonicalId,
                    operationType = CloudOutboxOperation.STOCK_DELTA,
                    payloadJson = fallbackPayloadJson,
                    payloadHash = if (fallbackPayloadJson.isNotBlank()) CloudRecordCodec.sha256Hex(fallbackPayloadJson) else "",
                    status = CloudOutboxStatus.PENDING,
                    stockOperationId = opId,
                    stockMovementType = movementType,
                    stockDelta = delta,
                    stockUnitCost = unitCost,
                    stockReferenceId = referenceId,
                    createdAtMs = now,
                    updatedAtMs = now
                )
            )
            context?.let { getInstance(it).notifyLocalMutationQueued(currentScope) }
        }

        fun shouldEnqueueForScope(scopeKey: String): Boolean {
            return scopeKey.startsWith("cloud:")
        }
    }
}
