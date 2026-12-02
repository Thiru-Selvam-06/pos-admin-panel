package com.example.data.cloud

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

/**
 * WorkManager infrastructure prepared for future offline-first delta sync phases.
 *
 * Phase 1 Guarantee:
 * - No periodic or one-time sync jobs are scheduled during Phase 1.
 * - Even if invoked directly in tests or future previews, this worker performs ZERO reads from
 *   Room merchant tables and ZERO uploads to Firestore or Cloud Storage while
 *   PHASE_1_UPLOADS_DISABLED is true.
 */
object CloudSyncWorkPolicy {
    const val UNIQUE_PERIODIC_SYNC_WORK = "mark_os_cloud_sync_periodic"
    const val UNIQUE_ONETIME_SYNC_WORK = "mark_os_cloud_sync_onetime"
    const val WORK_TAG_CLOUD_SYNC = "mark_os_cloud_sync"

    const val KEY_STATUS = "sync_status"
    const val KEY_ENVIRONMENT = "cloud_environment"
    const val STATUS_DEFERRED_PHASE_1 = "DEFERRED_PHASE_1_NO_UPLOAD"
    const val STATUS_CONFIG_INCOMPLETE = "CLOUD_CONFIG_INCOMPLETE"

    const val PHASE_1_UPLOADS_DISABLED: Boolean = true
    const val INITIAL_BACKOFF_SECONDS: Long = 30L

    fun defaultSyncConstraints(): Constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .setRequiresBatteryNotLow(true)
        .build()

    /**
     * Builds a constrained, exponentially backed-off one-time sync request for future Phase 2+
     * activation. Does NOT enqueue the request.
     */
    fun buildOneTimeSyncRequest(): OneTimeWorkRequest {
        return OneTimeWorkRequestBuilder<CloudSyncFoundationWorker>()
            .setConstraints(defaultSyncConstraints())
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                INITIAL_BACKOFF_SECONDS,
                TimeUnit.SECONDS
            )
            .addTag(WORK_TAG_CLOUD_SYNC)
            .build()
    }

    fun cancelAllScheduledSyncWork(context: Context) {
        runCatching {
            WorkManager.getInstance(context.applicationContext)
                .cancelAllWorkByTag(WORK_TAG_CLOUD_SYNC)
        }
    }
}

class CloudSyncFoundationWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val config = CloudEnvironmentResolver.inspectConfiguration(applicationContext)
        if (CloudSyncWorkPolicy.PHASE_1_UPLOADS_DISABLED) {
            return Result.success(
                workDataOf(
                    CloudSyncWorkPolicy.KEY_STATUS to CloudSyncWorkPolicy.STATUS_DEFERRED_PHASE_1,
                    CloudSyncWorkPolicy.KEY_ENVIRONMENT to config.environment.id
                )
            )
        }
        if (!config.isComplete) {
            return Result.success(
                workDataOf(
                    CloudSyncWorkPolicy.KEY_STATUS to CloudSyncWorkPolicy.STATUS_CONFIG_INCOMPLETE,
                    CloudSyncWorkPolicy.KEY_ENVIRONMENT to config.environment.id
                )
            )
        }
        return Result.success(
            workDataOf(
                CloudSyncWorkPolicy.KEY_STATUS to CloudSyncWorkPolicy.STATUS_DEFERRED_PHASE_1,
                CloudSyncWorkPolicy.KEY_ENVIRONMENT to config.environment.id
            )
        )
    }
}
