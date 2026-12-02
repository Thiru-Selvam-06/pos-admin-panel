package com.example.ui.splash

import androidx.compose.ui.graphics.Color
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.pow

/**
 * Approved Mark OS brand palette tokens (Confidence Reveal V3).
 */
object MarkOsBrandColors {
    val PrimaryIndigo = Color(0xFF4F46E5)
    val SplashBackground = Color(0xFF3730A3)
    val Midnight = Color(0xFF141827)
    val LogoWhite = Color(0xFFFFFFFF)
    val Tagline = Color(0xFFE1E0FA)
    val TraceOutline = Color(0xFFC8C6FF)
}

/**
 * Source-of-truth SVG pathData strings from the supplied approved Mark OS vector assets.
 * Design viewport: 100 x 84 (must not be redrawn or distorted).
 */
object MarkOsLogoPaths {
    const val VIEWBOX_WIDTH = 100f
    const val VIEWBOX_HEIGHT = 84f

    const val BODY_PATH_DATA =
        "M 0,14 C 0,3 11,-3 21,3 L 48,20 Q 50,22 52,20 L 79,3 C 89,-3 100,3 100,14 " +
            "L 100,56 Q 100,65 93,70 L 80,80 Q 77,82 77,77 L 77,37 Q 77,33 73,36 " +
            "L 53,49 Q 50,51 47,49 L 27,36 Q 23,33 23,37 L 23,77 Q 23,82 20,80 " +
            "L 7,70 Q 0,65 0,56 Z"

    const val NOTCH_PATH_DATA =
        "M 50,60 Q 50,56 54,58 L 66,67 Q 69,70 66,73 L 54,81 Q 50,84 50,79 Z"
}

/**
 * Process-scoped guard ensuring the full cold-launch branding reveal plays once per cold
 * process launch and never replays on warm resume, activity recreation, or normal navigation.
 */
object MarkOsLaunchSessionState {
    private val coldLaunchCompleted = AtomicBoolean(false)

    val hasCompletedColdLaunch: Boolean
        get() = coldLaunchCompleted.get()

    fun markColdLaunchCompleted() {
        coldLaunchCompleted.set(true)
    }

    fun resetForTest() {
        coldLaunchCompleted.set(false)
    }
}

/**
 * Immutable evaluated frame of the Confidence Reveal V3 launch composition.
 */
data class ConfidenceRevealFrame(
    val markScale: Float,
    val markFillAlpha: Float,
    val markOutlineAlpha: Float,
    val traceProgress: Float,
    val traceAlpha: Float,
    val traceScale: Float,
    val wordmarkAlpha: Float,
    val wordmarkOffsetYDp: Float,
    val taglineAlpha: Float,
    val taglineOffsetYDp: Float,
    val overlayAlpha: Float
)

/**
 * Immutable step state for the readiness-driven Confidence Reveal V3 timeline controller.
 */
data class TimelineProgressState(
    val revealElapsedMs: Long = 0L,
    val exitFadeElapsedMs: Long = 0L,
    val isExiting: Boolean = false,
    val isFinished: Boolean = false
)

/**
 * Pure, deterministic evaluator for the approved Mark OS Confidence Reveal V3 timeline.
 *
 * Approved cold-launch sequence (~1,600 ms at full playback):
 * - 0 ms (Handoff): Clean Deep Indigo (#3730A3) backdrop with geometric M at 0.0 opacity.
 * - 0..600 ms:      Complete geometric M artwork fades smoothly 0.0 -> 1.0 with subtle scale 0.93 -> 1.00.
 *                   No separate outline stroke is drawn on the M itself.
 * - 100..970 ms:    Single thin luminous rounded-square protective outline (#C8C6FF) draws around the mark,
 *                   briefly holds, expands subtly, and disappears cleanly (no persistent border).
 * - 430..710 ms:    "Mark OS" wordmark fades in with a gentle upward settle.
 * - 580..860 ms:    "Clarity. Control. Confidence." tagline fades in with a gentle upward settle.
 * - 860..1370 ms:   Clean settled brand composition hold (no looping, no flashing).
 * - 1370..1600 ms:  230 ms smooth fade into the actual application destination once ready.
 *
 * Slow-init & accessibility behavior:
 * - If app initialization takes longer than 1,370 ms, the timeline holds calmly at the settled
 *   composition without looping until readiness resolves.
 * - When reduced motion is enabled, decorative stages are skipped and the overlay exits as soon
 *   as initialization is ready.
 */
object ConfidenceRevealTimeline {
    const val MARK_SETTLE_END_MS = 600L
    const val MARK_FILL_START_MS = 0L
    const val MARK_FILL_END_MS = 600L
    const val MARK_OUTLINE_END_MS = 0L

    const val TRACE_START_MS = 100L
    const val TRACE_DRAW_END_MS = 640L
    const val TRACE_FADE_IN_END_MS = 240L
    const val TRACE_HOLD_END_MS = 620L
    const val TRACE_FADE_END_MS = 970L

    const val WORDMARK_START_MS = 430L
    const val WORDMARK_END_MS = 710L

    const val TAGLINE_START_MS = 580L
    const val TAGLINE_END_MS = 860L

    const val SETTLED_HOLD_END_MS = 1370L
    const val EXIT_FADE_DURATION_MS = 230L
    const val FULL_REFERENCE_DURATION_MS = 1600L

    // True zero-opacity start on solid #3730A3 backdrop matching transparent markos_splash_icon.xml.
    const val HANDOFF_INITIAL_FILL_ALPHA = 0.0f
    const val HANDOFF_INITIAL_OUTLINE_ALPHA = 0.0f
    const val HANDOFF_INITIAL_SCALE = 0.93f

    /**
     * Evaluates visual properties at [revealMs] (0..1370 ms) and optional [exitFadeProgress] (0..1).
     */
    fun evaluateFrame(
        revealMs: Long,
        exitFadeProgress: Float = 0f
    ): ConfidenceRevealFrame {
        val t = revealMs.coerceIn(0L, SETTLED_HOLD_END_MS)

        // 0..600 ms: Geometric M settles gently from 0.93 -> 1.00
        val settleT = easeOutCubic(normalized(t, 0L, MARK_SETTLE_END_MS))
        val markScale = lerp(HANDOFF_INITIAL_SCALE, 1.0f, settleT)

        // 0..600 ms: Complete geometric M artwork fades smoothly from 0.0 -> 1.0 as one element
        val fillT = easeInOutSine(normalized(t, MARK_FILL_START_MS, MARK_FILL_END_MS))
        val markFillAlpha = lerp(HANDOFF_INITIAL_FILL_ALPHA, 1.0f, fillT)

        // No separate outline stroke drawn on the M itself (protective outline is the rounded square trace)
        val markOutlineAlpha = 0f

        // 100..970 ms: Single thin luminous rounded-square trace draws, expands subtly, and disappears
        val traceProgress = easeOutCubic(normalized(t, TRACE_START_MS, TRACE_DRAW_END_MS))
        val traceAlpha = when {
            t <= TRACE_START_MS || t >= TRACE_FADE_END_MS -> 0f
            t < TRACE_FADE_IN_END_MS -> lerp(0f, 0.54f, easeOutCubic(normalized(t, TRACE_START_MS, TRACE_FADE_IN_END_MS)))
            t < TRACE_HOLD_END_MS -> lerp(0.54f, 0.42f, normalized(t, TRACE_FADE_IN_END_MS, TRACE_HOLD_END_MS))
            else -> lerp(0.42f, 0f, easeInOutSine(normalized(t, TRACE_HOLD_END_MS, TRACE_FADE_END_MS)))
        }
        val traceScale = when {
            t <= TRACE_START_MS -> 0.985f
            t < MARK_SETTLE_END_MS -> lerp(0.985f, 1.00f, easeOutCubic(normalized(t, TRACE_START_MS, MARK_SETTLE_END_MS)))
            t < TRACE_FADE_END_MS -> lerp(1.00f, 1.055f, easeOutCubic(normalized(t, MARK_SETTLE_END_MS, TRACE_FADE_END_MS)))
            else -> 1.055f
        }

        // 430..710 ms: "Mark OS" fades in with subtle upward settle
        val wordmarkT = easeOutCubic(normalized(t, WORDMARK_START_MS, WORDMARK_END_MS))
        val wordmarkAlpha = wordmarkT
        val wordmarkOffsetYDp = lerp(10f, 0f, wordmarkT)

        // 580..860 ms: "Clarity. Control. Confidence." fades in with subtle upward settle
        val taglineT = easeOutCubic(normalized(t, TAGLINE_START_MS, TAGLINE_END_MS))
        val taglineAlpha = taglineT
        val taglineOffsetYDp = lerp(8f, 0f, taglineT)

        // Smooth 230 ms exit fade
        val clampedExit = exitFadeProgress.coerceIn(0f, 1f)
        val overlayAlpha = 1f - easeInOutSine(clampedExit)

        return ConfidenceRevealFrame(
            markScale = markScale,
            markFillAlpha = markFillAlpha,
            markOutlineAlpha = markOutlineAlpha,
            traceProgress = traceProgress,
            traceAlpha = traceAlpha,
            traceScale = traceScale,
            wordmarkAlpha = wordmarkAlpha,
            wordmarkOffsetYDp = wordmarkOffsetYDp,
            taglineAlpha = taglineAlpha,
            taglineOffsetYDp = taglineOffsetYDp,
            overlayAlpha = overlayAlpha
        )
    }

    /**
     * Clean static settled brand composition (used for reduced-motion or slow-loading hold).
     */
    fun settledStaticFrame(exitFadeProgress: Float = 0f): ConfidenceRevealFrame {
        return evaluateFrame(
            revealMs = SETTLED_HOLD_END_MS,
            exitFadeProgress = exitFadeProgress
        )
    }

    /**
     * Advances the cold-launch Confidence Reveal V3 timeline by [deltaMs].
     */
    fun advanceStep(
        state: TimelineProgressState,
        deltaMs: Long,
        isAppReady: Boolean,
        reducedMotion: Boolean
    ): TimelineProgressState {
        if (state.isFinished) return state
        val safeDelta = deltaMs.coerceAtLeast(0L)

        if (reducedMotion) {
            return if (isAppReady) {
                state.copy(
                    revealElapsedMs = SETTLED_HOLD_END_MS,
                    exitFadeElapsedMs = EXIT_FADE_DURATION_MS,
                    isExiting = true,
                    isFinished = true
                )
            } else {
                state.copy(
                    revealElapsedMs = SETTLED_HOLD_END_MS,
                    isExiting = false,
                    isFinished = false
                )
            }
        }

        if (state.isExiting) {
            val nextExit = (state.exitFadeElapsedMs + safeDelta).coerceAtMost(EXIT_FADE_DURATION_MS)
            return state.copy(
                exitFadeElapsedMs = nextExit,
                isFinished = nextExit >= EXIT_FADE_DURATION_MS
            )
        }

        // Advance smoothly at natural 1x cadence through the full reveal and settled hold (0..1370 ms)
        // so the 0.0 -> 1.0 M fade-in, protective outline, wordmark/tagline, and settled hold are always visible.
        if (state.revealElapsedMs < SETTLED_HOLD_END_MS) {
            val nextReveal = (state.revealElapsedMs + safeDelta).coerceAtMost(SETTLED_HOLD_END_MS)
            val overflowMs = (state.revealElapsedMs + safeDelta - SETTLED_HOLD_END_MS).coerceAtLeast(0L)
            return if (nextReveal >= SETTLED_HOLD_END_MS && isAppReady) {
                val exitElapsed = overflowMs.coerceAtMost(EXIT_FADE_DURATION_MS)
                state.copy(
                    revealElapsedMs = SETTLED_HOLD_END_MS,
                    isExiting = true,
                    exitFadeElapsedMs = exitElapsed,
                    isFinished = exitElapsed >= EXIT_FADE_DURATION_MS
                )
            } else {
                state.copy(revealElapsedMs = nextReveal)
            }
        }

        if (!isAppReady) {
            // Initialization still in progress: hold calmly at settled brand composition without looping.
            return state.copy(revealElapsedMs = SETTLED_HOLD_END_MS)
        }

        // Settled hold completed and app is ready: perform smooth 230 ms exit fade.
        val nextExit = (state.exitFadeElapsedMs + safeDelta).coerceAtMost(EXIT_FADE_DURATION_MS)
        return state.copy(
            isExiting = true,
            exitFadeElapsedMs = nextExit,
            isFinished = nextExit >= EXIT_FADE_DURATION_MS
        )
    }

    private fun normalized(value: Long, start: Long, end: Long): Float {
        if (end <= start) return if (value >= end) 1f else 0f
        return ((value - start).toFloat() / (end - start).toFloat()).coerceIn(0f, 1f)
    }

    private fun easeOutCubic(x: Float): Float {
        val clamped = x.coerceIn(0f, 1f)
        return 1f - (1f - clamped).pow(3)
    }

    private fun easeInOutSine(x: Float): Float {
        val clamped = x.coerceIn(0f, 1f)
        return (-(kotlin.math.cos(PI * clamped) - 1.0) / 2.0).toFloat()
    }

    private fun lerp(start: Float, end: Float, fraction: Float): Float {
        return start + (end - start) * fraction
    }
}
