package com.example.data.hardware

/**
 * Scanner lifecycle state for preventing runaway duplicate reads while a barcode
 * stays continuously in the camera frame (POS-001).
 */
enum class BarcodeScanState {
    /** Ready to accept the next valid barcode immediately. */
    READY,
    /** Currently resolving/processing a detected barcode; ignores concurrent frames. */
    PROCESSING,
    /** A barcode was accepted and is still visible in the camera frame; never re-triggers. */
    ACCEPTED_PRESENT,
    /** The previously accepted barcode disappeared from the frame; waiting for stable absence. */
    REARMING
}

/**
 * Decision returned for each analyzed camera frame.
 */
sealed class ScanFrameDecision {
    /** Accept this normalized barcode once and perform lookup/cart mutation. */
    data class Accept(val normalizedCode: String) : ScanFrameDecision()
    /** Ignore this frame (stationary duplicate, empty frame while ready, or in-flight). */
    data object Ignore : ScanFrameDecision()
    /** Scanner cleanly re-armed after stable absence of the previous barcode. */
    data object Rearmed : ScanFrameDecision()
}

/**
 * Deterministic, thread-safe barcode scan acceptance state machine (POS-001).
 *
 * Guarantees:
 * - Holding the same barcode in front of the camera for any duration (e.g. 5–10+ seconds)
 *   emits exactly ONE [ScanFrameDecision.Accept] event and never repeatedly increments quantity.
 * - Scanning a DIFFERENT barcode immediately accepts the new barcode without waiting.
 * - Removing the same barcode from view for at least [requiredAbsenceFrames] consecutive empty
 *   frames AND at least [requiredAbsenceMs] milliseconds transitions back to [BarcodeScanState.READY]
 *   so an intentional repeat scan of the same product works smoothly.
 * - Concurrent/in-flight callbacks are strictly serialized.
 */
class BarcodeScanStateMachine(
    private val requiredAbsenceFrames: Int = DEFAULT_REQUIRED_ABSENCE_FRAMES,
    private val requiredAbsenceMs: Long = DEFAULT_REQUIRED_ABSENCE_MS
) {
    private val lock = Any()

    var state: BarcodeScanState = BarcodeScanState.READY
        private set

    var activeBarcode: String? = null
        private set

    private var consecutiveAbsentFrames: Int = 0
    private var absentSinceMs: Long? = null

    /**
     * Evaluates a single analyzed camera frame containing zero or more raw barcode strings.
     * MUST be called on EVERY analyzed frame (including empty frames when no barcode is visible)
     * so absence detection can accurately re-arm the scanner.
     */
    fun onFrame(detectedRawCodes: List<String>, timestampMs: Long): ScanFrameDecision = synchronized(lock) {
        if (state == BarcodeScanState.PROCESSING) {
            return ScanFrameDecision.Ignore
        }

        val primaryCode = detectedRawCodes
            .asSequence()
            .map { normalizeBarcode(it) }
            .firstOrNull { it.isNotEmpty() }

        if (primaryCode == null) {
            // No valid barcode visible in this frame
            return when (state) {
                BarcodeScanState.READY -> ScanFrameDecision.Ignore
                BarcodeScanState.PROCESSING -> ScanFrameDecision.Ignore
                BarcodeScanState.ACCEPTED_PRESENT -> {
                    state = BarcodeScanState.REARMING
                    consecutiveAbsentFrames = 1
                    absentSinceMs = timestampMs
                    checkRearmComplete(timestampMs)
                }
                BarcodeScanState.REARMING -> {
                    consecutiveAbsentFrames += 1
                    if (absentSinceMs == null) absentSinceMs = timestampMs
                    checkRearmComplete(timestampMs)
                }
            }
        }

        // A valid barcode is visible in this frame
        return when (state) {
            BarcodeScanState.READY -> {
                beginProcessing(primaryCode)
            }
            BarcodeScanState.ACCEPTED_PRESENT -> {
                if (primaryCode.equals(activeBarcode, ignoreCase = true)) {
                    // Same barcode still stationary in frame -> strictly ignore!
                    consecutiveAbsentFrames = 0
                    absentSinceMs = null
                    ScanFrameDecision.Ignore
                } else {
                    // Different product presented -> accept immediately for fast checkout
                    beginProcessing(primaryCode)
                }
            }
            BarcodeScanState.REARMING -> {
                if (primaryCode.equals(activeBarcode, ignoreCase = true)) {
                    // Same barcode returned before stable absence threshold -> treat as still present (camera jitter)
                    state = BarcodeScanState.ACCEPTED_PRESENT
                    consecutiveAbsentFrames = 0
                    absentSinceMs = null
                    ScanFrameDecision.Ignore
                } else {
                    // Different barcode appeared while rearming -> accept immediately
                    beginProcessing(primaryCode)
                }
            }
            BarcodeScanState.PROCESSING -> ScanFrameDecision.Ignore
        }
    }

    /**
     * Marks completion of processing the accepted barcode (whether matched or not found),
     * locking into [BarcodeScanState.ACCEPTED_PRESENT] until the barcode leaves the frame
     * or a different barcode appears.
     */
    fun onProcessingFinished(normalizedCode: String) = synchronized(lock) {
        activeBarcode = normalizedCode
        state = BarcodeScanState.ACCEPTED_PRESENT
        consecutiveAbsentFrames = 0
        absentSinceMs = null
    }

    /**
     * Accepts a manually typed barcode directly without requiring camera frame absence.
     */
    fun acceptManualInput(rawCode: String): String? = synchronized(lock) {
        val clean = normalizeBarcode(rawCode)
        if (clean.isEmpty()) return null
        activeBarcode = clean
        state = BarcodeScanState.ACCEPTED_PRESENT
        consecutiveAbsentFrames = 0
        absentSinceMs = null
        clean
    }

    /**
     * Explicitly resets the scanner to [BarcodeScanState.READY] (e.g., when user taps "Scan Next"
     * or closes/reopens the scanner).
     */
    fun reset() = synchronized(lock) {
        state = BarcodeScanState.READY
        activeBarcode = null
        consecutiveAbsentFrames = 0
        absentSinceMs = null
    }

    private fun beginProcessing(code: String): ScanFrameDecision.Accept {
        state = BarcodeScanState.PROCESSING
        activeBarcode = code
        consecutiveAbsentFrames = 0
        absentSinceMs = null
        return ScanFrameDecision.Accept(code)
    }

    private fun checkRearmComplete(timestampMs: Long): ScanFrameDecision {
        val start = absentSinceMs ?: timestampMs
        val elapsed = (timestampMs - start).coerceAtLeast(0L)
        return if (consecutiveAbsentFrames >= requiredAbsenceFrames && elapsed >= requiredAbsenceMs) {
            state = BarcodeScanState.READY
            activeBarcode = null
            consecutiveAbsentFrames = 0
            absentSinceMs = null
            ScanFrameDecision.Rearmed
        } else {
            ScanFrameDecision.Ignore
        }
    }

    companion object {
        const val DEFAULT_REQUIRED_ABSENCE_FRAMES = 5
        const val DEFAULT_REQUIRED_ABSENCE_MS = 450L

        fun normalizeBarcode(raw: String?): String {
            if (raw.isNullOrBlank()) return ""
            return raw.trim().replace(Regex("[\\r\\n\\t]+"), "")
        }
    }
}
