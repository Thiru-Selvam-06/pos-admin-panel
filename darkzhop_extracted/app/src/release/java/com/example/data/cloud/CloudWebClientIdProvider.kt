package com.example.data.cloud

import android.content.Context

/**
 * Release-scoped resolver for `default_web_client_id`.
 * Production Firebase configuration is intentionally absent in Phase 2, so this safely returns null
 * without failing release compilation or hardcoding development OAuth client identifiers.
 */
object CloudWebClientIdProvider {
    fun resolveDefaultWebClientId(context: Context): String? = null
}
