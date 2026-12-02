package com.example.data.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CloudEntitlementFailClosedTest {

    @Test
    fun hostileClaimDoesNotOverrideNoSubscription() {
        val result = CloudEntitlement.fromCallableResult(
            mapOf(
                "status" to "NO_SUBSCRIPTION",
                "planTier" to "ENTERPRISE",
                "entitled" to true,
                "businessId" to "biz-forged",
                "startsAtMs" to 1L,
                "expiresAtMs" to 9_999_999L
            ),
            checkedAtEpochMs = 100L
        )

        assertEquals("FREE", result.planTier)
        assertFalse(result.entitled)
        assertFalse(result.isCurrentlyEntitled(100L))
    }

    @Test
    fun unknownStatusAndNonBooleanEntitledFlagNeverGrant() {
        val unknownStatus = CloudEntitlement.fromCallableResult(
            mapOf(
                "status" to "ADMIN_GRANTED",
                "planTier" to "PRO",
                "entitled" to true,
                "startsAtMs" to 1L,
                "expiresAtMs" to 9_000L
            ),
            checkedAtEpochMs = 5_000L
        )
        val stringFlag = CloudEntitlement.fromCallableResult(
            mapOf(
                "status" to "ACTIVE",
                "planTier" to "PRO",
                "entitled" to "true",
                "startsAtMs" to 1L,
                "expiresAtMs" to 9_000L
            ),
            checkedAtEpochMs = 5_000L
        )

        assertEquals("FREE", unknownStatus.planTier)
        assertFalse(unknownStatus.entitled)
        assertEquals("FREE", stringFlag.planTier)
        assertFalse(stringFlag.entitled)
    }

    @Test
    fun malformedTimestampsAndMissingFieldsNeverGrant() {
        val malformedStart = CloudEntitlement.fromCallableResult(
            mapOf(
                "status" to "ACTIVE",
                "planTier" to "PRO",
                "entitled" to true,
                "startsAtMs" to "tomorrow",
                "expiresAtMs" to 9_000L
            ),
            checkedAtEpochMs = 5_000L
        )
        val missingExpiry = CloudEntitlement.fromCallableResult(
            mapOf("status" to "ACTIVE", "planTier" to "PRO", "entitled" to true),
            checkedAtEpochMs = 5_000L
        )

        assertEquals("FREE", malformedStart.planTier)
        assertFalse(malformedStart.entitled)
        assertEquals("FREE", missingExpiry.planTier)
        assertFalse(missingExpiry.entitled)
    }

    @Test
    fun serverWindowIsEnforcedAtCheckTime() {
        val outsideWindow = CloudEntitlement.fromCallableResult(
            mapOf(
                "status" to "ACTIVE",
                "planTier" to "PRO",
                "entitled" to true,
                "startsAtMs" to 1_000L,
                "expiresAtMs" to 2_000L
            ),
            checkedAtEpochMs = 5_000L
        )

        assertFalse(outsideWindow.entitled)
        assertFalse(outsideWindow.isCurrentlyEntitled(1_500L))
        assertFalse(CloudEntitlement.free(1L).isCurrentlyEntitled(1L))
    }

    @Test
    fun unsupportedTierNeverGrants() {
        val result = CloudEntitlement.fromCallableResult(
            mapOf(
                "status" to "ACTIVE",
                "planTier" to "UNLIMITED",
                "entitled" to true,
                "startsAtMs" to 1L,
                "expiresAtMs" to 9_000L
            ),
            checkedAtEpochMs = 5_000L
        )

        assertEquals("FREE", result.planTier)
        assertFalse(result.entitled)
        assertFalse(result.isCurrentlyEntitled(5_000L))
    }
}
