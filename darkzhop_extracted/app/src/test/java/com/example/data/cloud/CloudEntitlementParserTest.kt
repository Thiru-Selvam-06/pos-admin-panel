package com.example.data.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudEntitlementParserTest {

    @Test
    fun parsesTrustedEntitlementResponse() {
        val result = CloudEntitlement.fromCallableResult(
            mapOf(
                "status" to "ACTIVE",
                "planTier" to "PRO",
                "entitled" to true,
                "businessId" to "biz-1",
                "startsAtMs" to 1_000L,
                "expiresAtMs" to 9_000L
            ),
            checkedAtEpochMs = 5_000L
        )

        assertEquals("PRO", result.planTier)
        assertEquals("ACTIVE", result.status)
        assertEquals("biz-1", result.businessId)
        assertTrue(result.entitled)
        assertEquals(5_000L, result.checkedAtEpochMs)
    }

    @Test
    fun preservesFreeDefaultWhenNoSubscriptionIsAssigned() {
        val result = CloudEntitlement.fromCallableResult(
            mapOf("status" to "NO_SUBSCRIPTION", "entitled" to false),
            checkedAtEpochMs = 1L
        )

        assertEquals("FREE", result.planTier)
        assertEquals("NO_SUBSCRIPTION", result.status)
        assertFalse(result.entitled)
    }

    @Test
    fun malformedResponseNeverGrantsEntitlement() {
        val result = CloudEntitlement.fromCallableResult(
            mapOf("planTier" to "PRO", "entitled" to true, "expiresAtMs" to "not-a-number"),
            checkedAtEpochMs = 1L
        )

        assertEquals("FREE", result.planTier)
        assertFalse(result.entitled)
    }

    @Test
    fun expiryIsCheckedAgainstServerTimeWindow() {
        val active = CloudEntitlement(
            planTier = "PRO",
            status = "ACTIVE",
            entitled = true,
            businessId = null,
            startsAtMs = 1_000L,
            expiresAtMs = 9_000L,
            checkedAtEpochMs = 2_000L
        )
        assertTrue(active.isCurrentlyEntitled(5_000L))
        assertFalse(active.isCurrentlyEntitled(9_000L))

        val suspended = active.copy(status = "SUSPENDED")
        assertFalse(suspended.isCurrentlyEntitled(5_000L))
    }
}
