package com.example.androidkit.state

import com.example.androidkit.model.StateCheckResult
import com.example.androidkit.model.TicketState

/**
 * Enforces POS access behavior based on the ticket's subscription state.
 *
 * Rules:
 *  - TRIAL / PAID: full access.
 *  - EXPIRING: within the 7-day window before freezeAt — full access but a warning is returned
 *    so the UI can show an expiry banner.
 *  - FROZEN: read-only — write operations are blocked; reads are allowed.
 *  - FREE / unknown: no access.
 *
 * This class is pure Kotlin/JVM (no Android SDK). The POS UI layer calls `canPerform`
 * before every write operation and displays the warning/block message accordingly.
 */
class StateEnforcer(
    /** The moment the ticket transitions to FROZEN (from ticket.freezeAt, epoch ms). Null means no freeze. */
    private val freezeAtMillis: Long?,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
    /** How many days before freezeAt the ticket is considered EXPIRING. Default 7 days. */
    private val expiringWindowDays: Int = 7
) {
    /** Type of POS operation being attempted. */
    enum class OperationType { READ, WRITE }

    /**
     * Evaluates whether [operation] is allowed given the ticket [state].
     *
     * Returns:
     *  - [StateCheckResult.Allowed] when the operation may proceed.
     *  - [StateCheckResult.ExpiringWarning] when allowed but expiry warning should be shown.
     *  - [StateCheckResult.BlockedFrozen] when the state is FROZEN and the operation is a write.
     *  - [StateCheckResult.NotEntitled] when there is no valid subscription.
     */
    fun canPerform(state: TicketState, operation: OperationType): StateCheckResult {
        val now = nowProvider()

        return when (state) {
            TicketState.PAID, TicketState.TRIAL -> {
                StateCheckResult.Allowed
            }
            TicketState.EXPIRING -> {
                val daysRemaining = daysUntilFreeze() ?: 0
                StateCheckResult.ExpiringWarning(
                    daysRemaining = daysRemaining.coerceAtLeast(0),
                    message = "Subscription expires in $daysRemaining day(s). " +
                        "Renew now to avoid losing write access."
                )
            }
            TicketState.FROZEN -> {
                if (operation == OperationType.WRITE) {
                    StateCheckResult.BlockedFrozen(
                        message = "Subscription is frozen. Read-only access only — " +
                            "new sales, products, and settings cannot be created or modified."
                    )
                } else {
                    StateCheckResult.Allowed
                }
            }
            TicketState.FREE -> {
                StateCheckResult.NotEntitled(
                    message = "No active subscription. Please claim or link a subscription."
                )
            }
        }
    }

    /**
     * Convenience: checks a write operation. Most POS actions (sales, inventory, settings) are writes.
     */
    fun canWrite(state: TicketState): StateCheckResult = canPerform(state, OperationType.WRITE)

    /** Convenience: checks a read operation. */
    fun canRead(state: TicketState): StateCheckResult = canPerform(state, OperationType.READ)

    /** Returns true if the ticket is currently in the EXPIRING window (freezeAt within N days). */
    fun isExpiring(): Boolean {
        val freeze = freezeAtMillis ?: return false
        val now = nowProvider()
        val windowMs = expiringWindowDays.toLong() * 24 * 60 * 60 * 1000
        return now < freeze && (freeze - now) <= windowMs
    }

    /** Returns true if the ticket is FROZEN (now >= freezeAt). */
    fun isFrozen(): Boolean {
        val freeze = freezeAtMillis ?: return false
        return nowProvider() >= freeze
    }

    /** Days remaining until freezeAt. Null if no freeze date. Negative if already frozen. */
    fun daysUntilFreeze(): Int? {
        val freeze = freezeAtMillis ?: return null
        val now = nowProvider()
        val diffMs = freeze - now
        return (diffMs / (24 * 60 * 60 * 1000.0)).toInt()
    }
}
