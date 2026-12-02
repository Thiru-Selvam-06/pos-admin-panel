package com.example.androidkit.model

/**
 * A signed entitlement ticket issued by the backend.
 *
 * Fields correspond to the ticket payload in contract/vectors/ticket.json.
 * All timestamps are ISO-8601 strings (e.g. "2026-12-01T10:00:00Z").
 */
data class Ticket(
    val v: Int,
    val kid: String,
    val bid: String,
    val planId: String,
    val planVersion: Int,
    val state: TicketState,
    val capabilities: Map<String, Boolean>,
    val limits: TicketLimits,
    val issuedAt: String,
    val validUntil: String,
    val mustSyncBefore: String,
    val freezeAt: String?,
    val nonce: String,
    /** Raw signature bytes (ES256 / ECDSA P-256). Populated after decoding from Base64. */
    val signature: ByteArray,
    /** The signed payload as UTF-8 bytes, used for signature verification. */
    val signingPayload: ByteArray
) {
    /** Returns true if this ticket has a freeze date set. */
    val hasFreezeAt: Boolean get() = freezeAt != null && freezeAt.isNotEmpty()
}

/**
 * Operational limits attached to a ticket.
 */
data class TicketLimits(
    val deviceLimit: Int,
    val userLimit: Int
)
