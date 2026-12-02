package com.example.androidkit.clock

import com.example.androidkit.model.ClockCheckResult
import com.example.androidkit.model.ClockSnapshot

/**
 * Detects device clock rollback attacks.
 *
 * Uses three signals captured at each sync:
 *  - wallTime: System.currentTimeMillis() (can be changed by user)
 *  - elapsedRealtime: SystemClock.elapsedRealtime() (monotonic since boot)
 *  - bootCount: persists across reboots, increments on each boot
 *
 * Rules (from contract/vectors/ticket.json clockRollbackTests):
 *  - If bootCount changed (device rebooted): skip elapsed-time consistency check,
 *    but wall time must not be more than [wallToleranceMs] below the high-water mark.
 *  - Same boot: wall time must not regress more than [wallToleranceMs] below high-water mark,
 *    AND elapsed-time delta must track wall-time delta within [elapsedToleranceMs].
 *
 * This class is pure Kotlin/JVM (no Android SDK). On Android, elapsedRealtime comes from
 * SystemClock.elapsedRealtime() and bootCount is persisted in EncryptedSharedPreferences/DataStore.
 */
class ClockDefense(
    /** Wall-clock tolerance: a clock set back by more than this many ms is rejected. Default 2 minutes. */
    private val wallToleranceMs: Long = 2 * 60 * 1000,
    /** Elapsed-time tolerance: wall vs elapsed delta mismatch beyond this is rejected. Default 10 minutes. */
    private val elapsedToleranceMs: Long = 10 * 60 * 1000,
    private val nowProvider: () -> Long = { System.currentTimeMillis() }
) {
    /** Last accepted high-water mark for wall time. Null until first successful check. */
    private var highWaterMarkMillis: Long? = null
    /** Last accepted snapshot. */
    private var lastSnapshot: ClockSnapshot? = null

    /**
     * Checks the current clock reading against the anchored state.
     *
     * Returns [ClockCheckResult.Accept] and updates the high-water mark if the reading is consistent,
     * or [ClockCheckResult.Reject] with a reason if a rollback or inconsistency is detected.
     */
    fun check(snapshot: ClockSnapshot): ClockCheckResult {
        val now = nowProvider()

        // First ever reading: anchor and accept (sanity bound: not in the far future).
        if (highWaterMarkMillis == null) {
            if (snapshot.wallTimeMillis > now + 24 * 60 * 60 * 1000) {
                return ClockCheckResult.Reject("Wall time is more than 24 hours in the future")
            }
            highWaterMarkMillis = snapshot.wallTimeMillis
            lastSnapshot = snapshot
            return ClockCheckResult.Accept
        }

        val hwm = highWaterMarkMillis!!

        // 1. Wall time must not be rolled back beyond tolerance.
        val wallDelta = snapshot.wallTimeMillis - hwm
        if (wallDelta < -wallToleranceMs) {
            return ClockCheckResult.Reject(
                "Wall time rolled back ${-wallDelta / 1000}s below high-water mark " +
                    "(tolerance ${wallToleranceMs / 1000}s)"
            )
        }

        // 2. If device rebooted (bootCount changed), skip elapsed-time consistency check.
        val rebooted = lastSnapshot != null && snapshot.bootCount != lastSnapshot!!.bootCount
        if (!rebooted && lastSnapshot != null) {
            val last = lastSnapshot!!
            val wallElapsed = snapshot.wallTimeMillis - last.wallTimeMillis
            val monoElapsed = snapshot.elapsedRealtimeMillis - last.elapsedRealtimeMillis
            val drift = Math.abs(wallElapsed - monoElapsed)
            if (drift > elapsedToleranceMs) {
                return ClockCheckResult.Reject(
                    "Elapsed-time mismatch ${drift / 1000}s exceeds tolerance " +
                        "${elapsedToleranceMs / 1000}s (wall: ${wallElapsed / 1000}s, " +
                        "monotonic: ${monoElapsed / 1000}s)"
                )
            }
        }

        // Accept: advance high-water mark (only forward).
        if (snapshot.wallTimeMillis > hwm) {
            highWaterMarkMillis = snapshot.wallTimeMillis
        }
        lastSnapshot = snapshot
        return ClockCheckResult.Accept
    }

    /**
     * Returns the current high-water mark in epoch milliseconds, or null if no check has passed yet.
     */
    fun highWaterMark(): Long? = highWaterMarkMillis

    /** Resets all state (mainly for testing). */
    fun reset() {
        highWaterMarkMillis = null
        lastSnapshot = null
    }
}
