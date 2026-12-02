package com.example.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.data.local.PosDatabase
import com.example.data.model.ProductEntity

object LowStockNotificationHelper {
    const val CHANNEL_ID = "low_stock_inventory_alerts"
    const val CHANNEL_NAME = "Low Stock Inventory Alerts"
    const val NOTIFICATION_ID = 4001
    const val TEST_NOTIFICATION_ID = 4002
    private const val TAG = "LowStockNotifier"

    /**
     * Creates the NotificationChannel for low stock alerts on Android 8.0+ (API 26+).
     */
    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifies when any product inventory falls below user-defined threshold"
                enableLights(true)
                lightColor = android.graphics.Color.RED
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 350, 150, 350)
                setShowBadge(true)
            }

            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            notificationManager?.createNotificationChannel(channel)
            Log.d(TAG, "Notification channel created: $CHANNEL_ID")
        }
    }

    /**
     * Verifies if POST_NOTIFICATIONS permission is granted on Android 13+ (API 33+).
     */
    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * Inspects product stock in local Room database against user-defined threshold in StoreSettings.
     * Dispatches a local push notification if any active products are at or below threshold.
     */
    suspend fun checkAndNotify(context: Context) {
        try {
            if (PosDatabase.activeScopeKey == PosDatabase.SCOPE_AUTH_GATE) {
                return
            }
            createNotificationChannel(context)

            val database = PosDatabase.getInstance(context)
            val settings = database.settingsDao().getSettings()

            // Respect user toggle in Inventory Settings
            val isAlertEnabled = settings?.lowStockAlertEnabled ?: true
            if (!isAlertEnabled) {
                Log.d(TAG, "Low stock notifications disabled in Inventory Settings")
                return
            }

            val threshold = settings?.lowStockThreshold ?: 5
            val lowStockProducts = database.productDao().getLowStockProducts(threshold)

            if (lowStockProducts.isNotEmpty()) {
                Log.d(TAG, "Found ${lowStockProducts.size} products below threshold $threshold. Dispatching notification.")
                sendNotification(context, lowStockProducts, threshold)
            } else {
                Log.d(TAG, "All products have sufficient stock above threshold $threshold.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error checking low stock products", e)
        }
    }

    /**
     * Sends local push notification to device.
     */
    fun sendNotification(context: Context, lowStockProducts: List<ProductEntity>, threshold: Int) {
        createNotificationChannel(context)

        if (!hasNotificationPermission(context)) {
            Log.w(TAG, "POST_NOTIFICATIONS permission not granted. Cannot post notification.")
            return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("NAVIGATE_TO", "inventory")
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (lowStockProducts.size == 1) {
            "⚠️ Low Stock: ${lowStockProducts.first().name}"
        } else {
            "⚠️ Low Stock Alert: ${lowStockProducts.size} Items Below Threshold"
        }

        val summaryText = if (lowStockProducts.size == 1) {
            val prod = lowStockProducts.first()
            "Only ${prod.stockQuantity} ${prod.unit} left (Threshold: $threshold)"
        } else {
            val firstTwo = lowStockProducts.take(2).joinToString { "${it.name} (${it.stockQuantity})" }
            "$firstTwo... are at or below $threshold units"
        }

        val bigText = buildString {
            append("The following items have dropped to or below your threshold of $threshold units:\n\n")
            lowStockProducts.take(8).forEach { prod ->
                val status = if (prod.stockQuantity <= 0) "OUT OF STOCK" else "${prod.stockQuantity} ${prod.unit} left"
                append("• ${prod.name}: $status\n")
            }
            if (lowStockProducts.size > 8) {
                append("• ...and ${lowStockProducts.size - 8} more items\n")
            }
            append("\nTap to open Inventory & reorder stock.")
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle(title)
            .setContentText(summaryText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            Log.d(TAG, "Successfully dispatched low stock push notification")
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException while dispatching notification", e)
        } catch (e: Exception) {
            Log.e(TAG, "Exception while dispatching notification", e)
        }
    }

    /**
     * Sends a direct test notification so the user can verify push alerts work immediately.
     */
    fun sendTestNotification(context: Context, threshold: Int) {
        createNotificationChannel(context)

        if (!hasNotificationPermission(context)) {
            Log.w(TAG, "POST_NOTIFICATIONS permission not granted for test alert.")
            return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("NAVIGATE_TO", "inventory")
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            TEST_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("🔔 Low Stock Alert Test")
            .setContentText("Notification service active! Alert threshold is set to $threshold units.")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("✅ Low Stock Push Notifications are active and working!\n\nYou will automatically receive notifications whenever any product's stock drops to or below your defined threshold ($threshold units).")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(TEST_NOTIFICATION_ID, notification)
            Log.d(TAG, "Dispatched test low stock notification")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to post test notification", e)
        }
    }
}
