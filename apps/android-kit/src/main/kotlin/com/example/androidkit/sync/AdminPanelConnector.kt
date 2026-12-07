package com.example.androidkit.sync

import com.example.androidkit.model.TicketState
import com.example.androidkit.state.StateEnforcer
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URI
import java.nio.charset.StandardCharsets

/**
 * Pure Kotlin/JVM HTTP client & enforcement helper connecting the Android POS
 * user app to the MarkOS Admin Panel Cloud Functions backend.
 *
 * Base URL (production):
 *   https://asia-south1-pos-development-7fa10.cloudfunctions.net/api
 *
 * All `/client/...` endpoints accept a standard Firebase Auth ID token for the
 * signed-in business owner or active business member.
 */
object AdminPanelRoutes {
    const val DEFAULT_BASE_URL = "https://asia-south1-pos-development-7fa10.cloudfunctions.net/api"
    const val HEALTH = "/health"
    const val POS_JWKS = "/pos/jwks"
    const val CLIENT_ME = "/client/me"
    const val CLIENT_ENTITLEMENTS = "/client/entitlements"
    const val CLIENT_TICKET = "/client/ticket"
    const val CLIENT_ACK = "/client/ack"
    const val CLIENT_NOTIFICATIONS = "/client/notifications"
    const val CLIENT_ERRORS = "/client/errors"
}

enum class AdminBusinessStatus {
    ACTIVE,
    SUSPENDED,
    ARCHIVED;

    companion object {
        fun fromWire(value: String?): AdminBusinessStatus {
            return when (value?.trim()?.uppercase()) {
                "SUSPENDED" -> SUSPENDED
                "ARCHIVED" -> ARCHIVED
                else -> ACTIVE
            }
        }
    }
}

enum class AdminAccessMode {
    FULL,
    EXPIRING_WARNING,
    READ_ONLY,
    BLOCKED
}

data class AdminControlSnapshot(
    val businessId: String,
    val businessName: String,
    val businessStatus: AdminBusinessStatus,
    val memberStatus: String,
    val planId: String,
    val planName: String,
    val planVersion: Int,
    val subscriptionState: TicketState,
    val isUnassignedTrial: Boolean,
    val freezeAtMillis: Long?,
    val capabilities: Map<String, Boolean>,
    val deviceLimit: Int,
    val userLimit: Int,
    val deviceRevoked: Boolean = false,
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String? = null,
    val forceUpdateRequired: Boolean = false,
    val minSupportedAppVersion: String? = null,
    val forceReauthAtMillis: Long? = null,
    val sessionSignedInAtMillis: Long? = null,
    val hasCustomOverrides: Boolean = false
)

data class AdminAccessDecision(
    val accessMode: AdminAccessMode,
    val canRead: Boolean,
    val canWrite: Boolean,
    val message: String?,
    val requiresReauth: Boolean = false,
    val requiresAppUpdate: Boolean = false
)

data class AdminAckPayload(
    val businessId: String,
    val deviceId: String,
    val appVersion: String,
    val acknowledgedPlanId: String?,
    val acknowledgedPlanVersion: Int?,
    val acknowledgedState: String?,
    val acknowledgedBusinessStatus: String?
)

data class AdminErrorPayload(
    val businessId: String,
    val message: String,
    val severity: String = "ERROR",
    val code: String? = null,
    val screen: String? = null,
    val deviceId: String? = null,
    val appVersion: String? = null,
    val stackTrace: String? = null
)

data class HttpResponsePayload(
    val statusCode: Int,
    val body: String
)

class AdminPanelConnector(
    private val baseUrl: String = AdminPanelRoutes.DEFAULT_BASE_URL,
    private val connectTimeoutMs: Int = 10_000,
    private val readTimeoutMs: Int = 15_000,
    private val appCheckTokenProvider: (() -> String?)? = null
) {
    private val normalizedBase = baseUrl.trimEnd('/')

    /** Fetch public ES256 JWKS for offline TicketVerifier initialization (`GET /pos/jwks`). */
    fun fetchPublicJwksJson(): HttpResponsePayload {
        return request("GET", "$normalizedBase${AdminPanelRoutes.POS_JWKS}", idToken = null, jsonBody = null)
    }

    /** Discover businesses and current plan/status summary (`GET /client/me`). */
    fun fetchUserBusinessesJson(idToken: String): HttpResponsePayload {
        return request("GET", "$normalizedBase${AdminPanelRoutes.CLIENT_ME}", idToken = idToken, jsonBody = null)
    }

    /** Fetch full authoritative admin entitlements, limits, policy state, and fresh ES256 ticket (`GET /client/entitlements`). */
    fun fetchEntitlementsJson(
        idToken: String,
        businessId: String,
        appVersion: String? = null,
        deviceId: String? = null
    ): HttpResponsePayload {
        val params = mutableListOf("businessId=${encodeParam(businessId)}")
        if (!appVersion.isNullOrBlank()) {
            params.add("appVersion=${encodeParam(appVersion)}")
        }
        if (!deviceId.isNullOrBlank()) {
            params.add("deviceId=${encodeParam(deviceId)}")
        }
        val url = "$normalizedBase${AdminPanelRoutes.CLIENT_ENTITLEMENTS}?${params.joinToString("&")}"
        return request("GET", url, idToken = idToken, jsonBody = null)
    }

    /** Refresh signed ES256 offline entitlement ticket (`POST /client/ticket`). */
    fun refreshOfflineTicketJson(idToken: String, businessId: String): HttpResponsePayload {
        val payload = "{\"businessId\":\"${escapeJson(businessId)}\"}"
        return request("POST", "$normalizedBase${AdminPanelRoutes.CLIENT_TICKET}", idToken = idToken, jsonBody = payload)
    }

    /** Acknowledge receipt and local enforcement of an admin change (`POST /client/ack`). */
    fun acknowledgeAdminState(idToken: String, ack: AdminAckPayload): HttpResponsePayload {
        val sb = StringBuilder("{")
        sb.append("\"businessId\":\"").append(escapeJson(ack.businessId)).append('"')
        sb.append(",\"deviceId\":\"").append(escapeJson(ack.deviceId)).append('"')
        sb.append(",\"appVersion\":\"").append(escapeJson(ack.appVersion)).append('"')
        if (ack.acknowledgedPlanId != null) {
            sb.append(",\"acknowledgedPlanId\":\"").append(escapeJson(ack.acknowledgedPlanId)).append('"')
        }
        if (ack.acknowledgedPlanVersion != null) {
            sb.append(",\"acknowledgedPlanVersion\":").append(ack.acknowledgedPlanVersion)
        }
        if (ack.acknowledgedState != null) {
            sb.append(",\"acknowledgedState\":\"").append(escapeJson(ack.acknowledgedState)).append('"')
        }
        if (ack.acknowledgedBusinessStatus != null) {
            sb.append(",\"acknowledgedBusinessStatus\":\"").append(escapeJson(ack.acknowledgedBusinessStatus)).append('"')
        }
        sb.append('}')
        return request("POST", "$normalizedBase${AdminPanelRoutes.CLIENT_ACK}", idToken = idToken, jsonBody = sb.toString())
    }

    /**
     * Fetches active (immediate or already-due scheduled) admin broadcast popups/banners
     * not yet dismissed by this Firebase Auth user.
     */
    fun fetchActiveBroadcastsJson(idToken: String, businessId: String? = null): HttpResponsePayload {
        val qs = if (businessId.isNullOrBlank()) "" else "?businessId=${encodeParam(businessId)}"
        return request("GET", "$normalizedBase${AdminPanelRoutes.CLIENT_NOTIFICATIONS}$qs", idToken = idToken, jsonBody = null)
    }

    /** Marks a broadcast popup notification as dismissed for the signed-in user. */
    fun dismissBroadcastJson(idToken: String, notificationId: String): HttpResponsePayload {
        return request(
            "POST",
            "$normalizedBase${AdminPanelRoutes.CLIENT_NOTIFICATIONS}/${encodeParam(notificationId)}/dismiss",
            idToken = idToken,
            jsonBody = "{}"
        )
    }

    /** Sends POS client crash/sync error telemetry to Admin Panel (`POST /client/errors`). */
    fun reportBusinessErrorJson(idToken: String, payload: AdminErrorPayload): HttpResponsePayload {
        val sb = StringBuilder()
        sb.append('{')
        sb.append("\"businessId\":\"${escapeJson(payload.businessId)}\"")
        sb.append(",\"message\":\"${escapeJson(payload.message)}\"")
        sb.append(",\"severity\":\"${escapeJson(payload.severity)}\"")
        payload.code?.let { sb.append(",\"code\":\"${escapeJson(it)}\"") }
        payload.screen?.let { sb.append(",\"screen\":\"${escapeJson(it)}\"") }
        payload.deviceId?.let { sb.append(",\"deviceId\":\"${escapeJson(it)}\"") }
        payload.appVersion?.let { sb.append(",\"appVersion\":\"${escapeJson(it)}\"") }
        payload.stackTrace?.let { sb.append(",\"stackTrace\":\"${escapeJson(it)}\"") }
        sb.append('}')
        return request("POST", "$normalizedBase${AdminPanelRoutes.CLIENT_ERRORS}", idToken = idToken, jsonBody = sb.toString())
    }

    companion object {
        /**
         * Combines Admin Business Status, Member Status, and Subscription State
         * into a single enforcement decision for the Android UI / write gate.
         */
        fun evaluateAccess(
            snapshot: AdminControlSnapshot,
            nowProvider: () -> Long = { System.currentTimeMillis() }
        ): AdminAccessDecision {
            if (snapshot.deviceRevoked) {
                return AdminAccessDecision(
                    accessMode = AdminAccessMode.BLOCKED,
                    canRead = false,
                    canWrite = false,
                    message = "This device has been revoked by administrator. Please sign in on an authorized device.",
                    requiresReauth = true
                )
            }
            if (snapshot.maintenanceMode) {
                return AdminAccessDecision(
                    accessMode = AdminAccessMode.BLOCKED,
                    canRead = false,
                    canWrite = false,
                    message = snapshot.maintenanceMessage?.takeIf { it.isNotBlank() }
                        ?: "System is currently under scheduled maintenance. Please check back shortly."
                )
            }
            if (snapshot.forceUpdateRequired) {
                val minVer = snapshot.minSupportedAppVersion?.takeIf { it.isNotBlank() }
                val verHint = if (minVer != null) " (minimum v$minVer)" else ""
                return AdminAccessDecision(
                    accessMode = AdminAccessMode.BLOCKED,
                    canRead = false,
                    canWrite = false,
                    message = "App update required$verHint. Please update to continue.",
                    requiresAppUpdate = true
                )
            }
            val reauthAt = snapshot.forceReauthAtMillis
            val signedInAt = snapshot.sessionSignedInAtMillis
            if (reauthAt != null && (signedInAt == null || reauthAt > signedInAt)) {
                return AdminAccessDecision(
                    accessMode = AdminAccessMode.BLOCKED,
                    canRead = false,
                    canWrite = false,
                    message = "Session was signed out by administrator. Please sign in again.",
                    requiresReauth = true
                )
            }
            if (snapshot.businessStatus == AdminBusinessStatus.SUSPENDED) {
                return AdminAccessDecision(
                    accessMode = AdminAccessMode.BLOCKED,
                    canRead = false,
                    canWrite = false,
                    message = "Business is suspended by administrator. Contact support."
                )
            }
            if (snapshot.businessStatus == AdminBusinessStatus.ARCHIVED) {
                return AdminAccessDecision(
                    accessMode = AdminAccessMode.BLOCKED,
                    canRead = false,
                    canWrite = false,
                    message = "Business has been archived."
                )
            }
            if (snapshot.memberStatus.uppercase() != "ACTIVE") {
                return AdminAccessDecision(
                    accessMode = AdminAccessMode.BLOCKED,
                    canRead = false,
                    canWrite = false,
                    message = "Your access to this business was revoked."
                )
            }

            val enforcer = StateEnforcer(
                freezeAtMillis = snapshot.freezeAtMillis,
                nowProvider = nowProvider
            )

            return when (snapshot.subscriptionState) {
                TicketState.TRIAL, TicketState.PAID -> AdminAccessDecision(
                    accessMode = AdminAccessMode.FULL,
                    canRead = true,
                    canWrite = true,
                    message = null
                )
                TicketState.EXPIRING -> {
                    val days = (enforcer.daysUntilFreeze() ?: 0).coerceAtLeast(0)
                    AdminAccessDecision(
                        accessMode = AdminAccessMode.EXPIRING_WARNING,
                        canRead = true,
                        canWrite = true,
                        message = "${snapshot.planName} expires in $days day(s). Renew to keep billing active."
                    )
                }
                TicketState.FROZEN -> AdminAccessDecision(
                    accessMode = AdminAccessMode.READ_ONLY,
                    canRead = true,
                    canWrite = false,
                    message = "Subscription expired or suspended. Read-only mode: pending pre-expiry sync only."
                )
                TicketState.FREE -> AdminAccessDecision(
                    accessMode = AdminAccessMode.FULL,
                    canRead = true,
                    canWrite = true,
                    message = null
                )
            }
        }

        /** Checks a specific plan/override capability key (e.g. "pos.billing", "pos.reports", "pos.offline"). */
        fun hasCapability(snapshot: AdminControlSnapshot, capabilityKey: String): Boolean {
            val decision = evaluateAccess(snapshot)
            if (!decision.canRead) return false
            if (!decision.canWrite && capabilityKey == "pos.billing") return false
            return snapshot.capabilities[capabilityKey] == true
        }

        /**
         * Returns a randomized jitter delay (0..maxJitterMs) so background syncs or
         * broadcast refreshes across many POS devices do not hit the backend in the same millisecond.
         */
        fun recommendedJitterDelayMs(maxJitterMs: Long = 45_000L): Long {
            if (maxJitterMs <= 0L) return 0L
            return kotlin.random.Random.nextLong(0L, maxJitterMs + 1L)
        }

        private fun escapeJson(value: String): String {
            return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
        }

        private fun encodeParam(value: String): String {
            return java.net.URLEncoder.encode(value, StandardCharsets.UTF_8.name())
        }
    }

    private fun request(
        method: String,
        urlString: String,
        idToken: String?,
        jsonBody: String?
    ): HttpResponsePayload {
        val conn = (URI.create(urlString).toURL().openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            setRequestProperty("Accept", "application/json")
            if (!idToken.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $idToken")
            }
            val appCheckToken = appCheckTokenProvider?.invoke()
            if (!appCheckToken.isNullOrBlank()) {
                setRequestProperty("X-Firebase-AppCheck", appCheckToken)
            }
            if (jsonBody != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }

        return try {
            if (jsonBody != null) {
                OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use { writer ->
                    writer.write(jsonBody)
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val body = if (stream != null) {
                BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
            } else {
                ""
            }
            HttpResponsePayload(statusCode = code, body = body)
        } finally {
            conn.disconnect()
        }
    }
}
