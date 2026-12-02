package com.example.service

import android.app.job.JobParameters
import android.app.job.JobService
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * System JobService invoked by Android JobScheduler in the background.
 * Periodically or on-demand checks product inventory against threshold and fires local push notification.
 */
class LowStockJobService : JobService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val TAG = "LowStockJobService"

    override fun onStartJob(params: JobParameters?): Boolean {
        Log.d(TAG, "LowStockJobService background job triggered by JobScheduler")

        serviceScope.launch {
            try {
                LowStockNotificationHelper.checkAndNotify(applicationContext)
            } catch (e: Exception) {
                Log.e(TAG, "Error executing background low stock check in JobService", e)
            } finally {
                jobFinished(params, false)
            }
        }

        return true // Work is continuing asynchronously
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        Log.d(TAG, "LowStockJobService stopped prematurely by system")
        serviceScope.cancel()
        return true // Reschedule if system aborted
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
