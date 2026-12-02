package com.example.androidkit.model

/**
 * Outcome of a clock rollback check.
 *
 * The check compares the current device reading (wall clock, elapsed realtime, boot count)
 * against a previously anchored reading and a high-water mark, following the contract in
 * contract/vectors/ticket.json (clockRollbackTests).
 */
sealed class ClockCheckResult {
    data object Accept : ClockCheckResult()
    data class Reject(val reason: String) : ClockCheckResult()
}

/**
 * A snapshot of the device clock used for rollback detection.
 */
data class ClockSnapshot(
    val wallTimeMillis: Long,      // System.currentTimeMillis() equivalent
    val elapsedRealtimeMillis: Long, // SystemClock.elapsedRealtime() equivalent
    val bootCount: Int             // Increments on each reboot
)
