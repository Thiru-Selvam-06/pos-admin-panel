package com.example.service

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.util.Log

/**
 * Manages periodic scheduling of LowStockJobService using Android's JobScheduler.
 */
object LowStockJobScheduler {
    const val JOB_ID = 2026
    private const val TAG = "LowStockJobScheduler"

    fun schedulePeriodicCheck(context: Context) {
        try {
            val jobScheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
            if (jobScheduler == null) {
                Log.w(TAG, "JobScheduler service not available")
                return
            }

            val componentName = ComponentName(context, LowStockJobService::class.java)

            // Minimum periodic interval supported by Android JobScheduler is 15 minutes
            val jobInfo = JobInfo.Builder(JOB_ID, componentName)
                .setPeriodic(15 * 60 * 1000L) // 15 mins
                .setPersisted(true)
                .build()

            val result = jobScheduler.schedule(jobInfo)
            Log.d(TAG, "Periodic low stock check scheduled successfully with result: $result")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to schedule periodic low stock check", e)
        }
    }

    fun cancelPeriodicCheck(context: Context) {
        try {
            val jobScheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
            jobScheduler?.cancel(JOB_ID)
            Log.d(TAG, "Cancelled periodic low stock check")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to cancel periodic low stock check", e)
        }
    }
}
