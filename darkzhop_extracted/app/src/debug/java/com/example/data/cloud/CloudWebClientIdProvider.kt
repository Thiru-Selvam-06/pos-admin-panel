package com.example.data.cloud

import android.content.Context
import com.example.R

/**
 * Debug-scoped resolver for the Google Services plugin generated `default_web_client_id`
 * derived directly from `app/src/debug/google-services.json` (no hardcoded OAuth client IDs).
 */
object CloudWebClientIdProvider {
    fun resolveDefaultWebClientId(context: Context): String? {
        return runCatching {
            context.applicationContext
                .getString(R.string.default_web_client_id)
                .trim()
                .takeIf { it.isNotEmpty() }
        }.getOrNull()
    }
}
