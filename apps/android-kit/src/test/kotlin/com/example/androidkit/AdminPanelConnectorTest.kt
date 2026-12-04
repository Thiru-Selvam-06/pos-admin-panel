package com.example.androidkit

import com.example.androidkit.model.TicketState
import com.example.androidkit.sync.AdminAccessMode
import com.example.androidkit.sync.AdminBusinessStatus
import com.example.androidkit.sync.AdminControlSnapshot
import com.example.androidkit.sync.AdminPanelConnector
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AdminPanelConnectorTest {

    private fun baseSnapshot(
        businessStatus: AdminBusinessStatus = AdminBusinessStatus.ACTIVE,
        memberStatus: String = "ACTIVE",
        subscriptionState: TicketState = TicketState.PAID,
        capabilities: Map<String, Boolean> = mapOf("pos.billing" to true, "pos.offline" to true, "pos.reports" to false)
    ): AdminControlSnapshot {
        return AdminControlSnapshot(
            businessId = "biz_123",
            businessName = "First Cry",
            businessStatus = businessStatus,
            memberStatus = memberStatus,
            planId = "PRO_MONTHLY",
            planName = "Pro Monthly",
            planVersion = 1,
            subscriptionState = subscriptionState,
            isUnassignedTrial = false,
            freezeAtMillis = System.currentTimeMillis() + 3L * 24 * 60 * 60 * 1000,
            capabilities = capabilities,
            deviceLimit = 2,
            userLimit = 5
        )
    }

    @Test
    fun `blocks all access when administrator suspends business`() {
        val snap = baseSnapshot(businessStatus = AdminBusinessStatus.SUSPENDED)
        val decision = AdminPanelConnector.evaluateAccess(snap)
        assertEquals(AdminAccessMode.BLOCKED, decision.accessMode)
        assertFalse(decision.canRead)
        assertFalse(decision.canWrite)
        assertFalse(AdminPanelConnector.hasCapability(snap, "pos.billing"))
    }

    @Test
    fun `blocks access when member status is revoked`() {
        val snap = baseSnapshot(memberStatus = "REVOKED")
        val decision = AdminPanelConnector.evaluateAccess(snap)
        assertEquals(AdminAccessMode.BLOCKED, decision.accessMode)
        assertFalse(decision.canRead)
        assertFalse(decision.canWrite)
    }

    @Test
    fun `switches to read-only when subscription is frozen`() {
        val snap = baseSnapshot(subscriptionState = TicketState.FROZEN)
        val decision = AdminPanelConnector.evaluateAccess(snap)
        assertEquals(AdminAccessMode.READ_ONLY, decision.accessMode)
        assertTrue(decision.canRead)
        assertFalse(decision.canWrite)
        assertFalse(AdminPanelConnector.hasCapability(snap, "pos.billing"))
    }

    @Test
    fun `enforces plan capabilities dynamically when admin assigns or changes plan`() {
        val snap = baseSnapshot(
            subscriptionState = TicketState.PAID,
            capabilities = mapOf("pos.billing" to true, "pos.reports" to true)
        )
        val decision = AdminPanelConnector.evaluateAccess(snap)
        assertEquals(AdminAccessMode.FULL, decision.accessMode)
        assertTrue(AdminPanelConnector.hasCapability(snap, "pos.billing"))
        assertTrue(AdminPanelConnector.hasCapability(snap, "pos.reports"))
    }
}
