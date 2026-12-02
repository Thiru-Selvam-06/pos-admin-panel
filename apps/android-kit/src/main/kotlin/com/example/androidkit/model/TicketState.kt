package com.example.androidkit.model

/**
 * Subscription entitlement states for the POS ticket.
 *
 * These mirror the `state` field in the signed entitlement ticket contract
 * (see contract/vectors/ticket.json).
 */
enum class TicketState {
    TRIAL,
    PAID,
    FROZEN,
    EXPIRING,
    FREE
}
