package com.example.data.cloud

import android.content.Context
import java.util.UUID

/**
 * Provides a persistent, stable, non-sensitive terminal device identifier per installation,
 * strictly conforming to Firestore ID validation (`^[a-zA-Z0-9_\-]{1,128}$`).
 */
object CloudDeviceIdentity {
    private const val PREFS_NAME = "markos_cloud_device_identity"
    private const val KEY_DEVICE_ID = "terminal_device_id"

    @Volatile
    private var cachedDeviceId: String? = null

    fun getOrCreateDeviceId(context: Context): String {
        cachedDeviceId?.let { return it }
        synchronized(this) {
            cachedDeviceId?.let { return it }
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val existing = prefs.getString(KEY_DEVICE_ID, null)?.trim()
            if (!existing.isNullOrBlank() && CloudPaths.isValidDocumentId(existing)) {
                cachedDeviceId = existing
                return existing
            }
            val generated = "pos_" + UUID.randomUUID().toString().replace("-", "").take(16)
            prefs.edit().putString(KEY_DEVICE_ID, generated).apply()
            cachedDeviceId = generated
            return generated
        }
    }

    fun shortPrefix(deviceId: String): String {
        val cleaned = deviceId.replace(Regex("[^a-zA-Z0-9]"), "")
        return cleaned.takeLast(6).ifBlank { "dev001" }
    }
}
