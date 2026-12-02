package com.example.androidkit.model

/**
 * Outcome of verifying a ticket's signature and validity windows.
 */
sealed class VerificationResult {
    data object Valid : VerificationResult()
    data class Invalid(val reason: String) : VerificationResult()
    data class SignatureInvalid(val reason: String) : VerificationResult()
    data class Expired(val validUntil: String) : VerificationResult()
    data class SyncRequired(val mustSyncBefore: String) : VerificationResult()
    data class NonceReuse(val nonce: String) : VerificationResult()
    data class NotYetValid(val issuedAt: String) : VerificationResult()
}

/**
 * Outcome of checking whether a POS operation is allowed under the current entitlement state.
 */
sealed class StateCheckResult {
    data object Allowed : StateCheckResult()
    data class BlockedFrozen(val message: String) : StateCheckResult()
    data class ExpiringWarning(val daysRemaining: Int, val message: String) : StateCheckResult()
    data class NotEntitled(val message: String) : StateCheckResult()
}
