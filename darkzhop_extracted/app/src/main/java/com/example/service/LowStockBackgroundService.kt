package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Standard Android background Service that performs an immediate check
 * and posts push notification when any product's stock drops below the threshold.
 */
class LowStockBackgroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val TAG = "LowStockBgService"

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "LowStockBackgroundService started")

        serviceScope.launch {
            try {
                LowStockNotificationHelper.checkAndNotify(applicationContext)
            } catch (e: Exception) {
                Log.e(TAG, "Error during low stock check in LowStockBackgroundService", e)
            } finally {
                stopSelf(startId)
            }
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        /**
         * Triggers the background service or fallback coroutine execution immediately.
         */
        fun startService(context: Context) {
            try {
                val intent = Intent(context, LowStockBackgroundService::class.java)
                context.startService(intent)
            } catch (e: Exception) {
                Log.w("LowStockBgService", "Could not startService directly, checking in coroutine", e)
                CoroutineScope(Dispatchers.IO).launch {
                    LowStockNotificationHelper.checkAndNotify(context.applicationContext)
                }
            }
        }
    }
}
