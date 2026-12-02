package com.example.data.cloud

/**
 * Server-authoritative subscription entitlement snapshot.
 *
 * Every field is derived from a trusted `getMyEntitlement` callable response. No client-supplied
 * phone number, tier, or subscription document is ever used to grant access. Any malformed or
 * incomplete response collapses to FREE / NO_SUBSCRIPTION / entitled=false.
 */
data class CloudEntitlement(
    val planTier: String,
    val status: String,
    val entitled: Boolean,
    val businessId: String?,
    val startsAtMs: Long?,
    val expiresAtMs: Long?,
    val checkedAtEpochMs: Long
) {
    /**
     * Final local access check. Server status AND server time window must both allow access;
     * a cached `entitled=true` flag alone can never keep an expired or suspended plan active.
     */
    fun isCurrentlyEntitled(nowEpochMs: Long): Boolean {
        val startsAt = startsAtMs ?: return false
        val expiresAt = expiresAtMs ?: return false
        return entitled &&
            status in ENTITLED_STATUSES &&
            planTier != FREE_TIER &&
            expiresAt > startsAt &&
            nowEpochMs >= startsAt &&
            nowEpochMs < expiresAt
    }

    companion object {
        const val FREE_TIER = "FREE"
        const val NO_SUBSCRIPTION_STATUS = "NO_SUBSCRIPTION"

        private val RECOGNIZED_STATUSES = setOf(
            "PENDING_CLAIM",
            "PENDING_BUSINESS",
            "TRIAL",
            "ACTIVE",
            "EXPIRED",
            "SUSPENDED",
            "CANCELLED",
            NO_SUBSCRIPTION_STATUS
        )
        private val ENTITLED_STATUSES = setOf("ACTIVE", "TRIAL")
        private val RECOGNIZED_TIERS = setOf(FREE_TIER, "TRIAL", "PRO", "ENTERPRISE")

        /** Fail-closed fallback used for logout, unauthenticated, offline, and malformed responses. */
        fun free(checkedAtEpochMs: Long): CloudEntitlement = CloudEntitlement(
            planTier = FREE_TIER,
            status = NO_SUBSCRIPTION_STATUS,
            entitled = false,
            businessId = null,
            startsAtMs = null,
            expiresAtMs = null,
            checkedAtEpochMs = checkedAtEpochMs
        )

        /**
         * Parses the trusted callable response. The `entitled` boolean is accepted only when it is
         * paired with a recognized entitled status, a paid tier, and a valid server time window.
         */
        fun fromCallableResult(
            map: Map<*, *>,
            checkedAtEpochMs: Long
        ): CloudEntitlement {
            fun failClosed(): CloudEntitlement = free(checkedAtEpochMs)

            val rawStatus = map.readUppercaseString("status") ?: return failClosed()
            if (rawStatus !in RECOGNIZED_STATUSES) return failClosed()
            if (rawStatus == NO_SUBSCRIPTION_STATUS) return failClosed()

            val rawEntitled = map["entitled"] as? Boolean ?: return failClosed()
            val rawTier = map.readUppercaseString("planTier") ?: return failClosed()
            if (rawTier !in RECOGNIZED_TIERS) return failClosed()

            val startsAtMs = map.readEpochMs("startsAtMs") ?: return failClosed()
            val expiresAtMs = map.readEpochMs("expiresAtMs") ?: return failClosed()
            if (expiresAtMs <= startsAtMs) return failClosed()

            val inServerWindow = checkedAtEpochMs >= startsAtMs && checkedAtEpochMs < expiresAtMs
            val granted = rawEntitled &&
                rawStatus in ENTITLED_STATUSES &&
                rawTier != FREE_TIER &&
                inServerWindow

            return CloudEntitlement(
                planTier = rawTier,
                status = rawStatus,
                entitled = granted,
                businessId = map.readNonBlankString("businessId"),
                startsAtMs = startsAtMs,
                expiresAtMs = expiresAtMs,
                checkedAtEpochMs = checkedAtEpochMs
            )
        }

        private fun Map<*, *>.readUppercaseString(key: String): String? =
            (this[key] as? String)?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }

        private fun Map<*, *>.readNonBlankString(key: String): String? =
            (this[key] as? String)?.trim()?.takeIf { it.isNotEmpty() }

        private fun Map<*, *>.readEpochMs(key: String): Long? {
            return when (val value = this[key]) {
                is Number -> {
                    val asDouble = value.toDouble()
                    if (asDouble.isNaN() || asDouble.isInfinite() || asDouble < 0) null else value.toLong()
                }
                is String -> value.trim().toLongOrNull()?.takeIf { it >= 0 }
                else -> null
            }
        }
    }
}
