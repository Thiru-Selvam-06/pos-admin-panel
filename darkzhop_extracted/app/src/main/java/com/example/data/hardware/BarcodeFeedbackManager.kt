package com.example.data.hardware

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log

/**
 * Feedback event type emitted for accepted vs rejected barcode scans (POS-008).
 */
enum class BarcodeFeedbackType {
    ACCEPTED_SCAN,
    ERROR_SCAN
}

/**
 * Pure policy helper determining whether audio/haptic feedback should fire.
 */
object BarcodeFeedbackPolicy {
    fun shouldPlayBeep(
        eventType: BarcodeFeedbackType,
        soundEnabled: Boolean
    ): Boolean = soundEnabled && (eventType == BarcodeFeedbackType.ACCEPTED_SCAN || eventType == BarcodeFeedbackType.ERROR_SCAN)

    fun shouldVibrate(
        eventType: BarcodeFeedbackType,
        vibrationEnabled: Boolean
    ): Boolean = vibrationEnabled && (eventType == BarcodeFeedbackType.ACCEPTED_SCAN || eventType == BarcodeFeedbackType.ERROR_SCAN)
}

/**
 * Hardware audio beep & optional haptic feedback controller for barcode scanning (POS-008).
 *
 * Guarantees:
 * - Plays exactly one crisp local beep per accepted scan (no network/remote audio).
 * - Uses a distinct lower error tone for unknown/inactive/out-of-stock barcodes so the cashier
 *   never mistakes a failed scan for a successful cart addition.
 * - Gracefully handles muted devices, missing audio hardware, or missing vibrator without crashing.
 * - Properly releases underlying [ToneGenerator] resources in [release].
 */
class BarcodeFeedbackManager(private val context: Context) {

    private var toneGenerator: ToneGenerator? = null

    private fun getOrCreateToneGenerator(): ToneGenerator? {
        if (toneGenerator != null) return toneGenerator
        return try {
            ToneGenerator(AudioManager.STREAM_MUSIC, 85).also { toneGenerator = it }
        } catch (e: Exception) {
            Log.w("BarcodeFeedback", "ToneGenerator unavailable: ${e.message}")
            null
        }
    }

    fun playAcceptedScan(enableSound: Boolean, enableVibration: Boolean) {
        if (BarcodeFeedbackPolicy.shouldPlayBeep(BarcodeFeedbackType.ACCEPTED_SCAN, enableSound)) {
            try {
                getOrCreateToneGenerator()?.startTone(ToneGenerator.TONE_PROP_BEEP, 95)
            } catch (e: Exception) {
                Log.w("BarcodeFeedback", "Success beep skipped: ${e.message}")
            }
        }
        if (BarcodeFeedbackPolicy.shouldVibrate(BarcodeFeedbackType.ACCEPTED_SCAN, enableVibration)) {
            vibrateOnce(35L)
        }
    }

    fun playErrorScan(enableSound: Boolean, enableVibration: Boolean) {
        if (BarcodeFeedbackPolicy.shouldPlayBeep(BarcodeFeedbackType.ERROR_SCAN, enableSound)) {
            try {
                getOrCreateToneGenerator()?.startTone(ToneGenerator.TONE_PROP_NACK, 140)
            } catch (e: Exception) {
                Log.w("BarcodeFeedback", "Error tone skipped: ${e.message}")
            }
        }
        if (BarcodeFeedbackPolicy.shouldVibrate(BarcodeFeedbackType.ERROR_SCAN, enableVibration)) {
            vibrateOnce(70L)
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrateOnce(durationMs: Long) {
        try {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                vibrator.vibrate(durationMs)
            }
        } catch (e: Exception) {
            Log.w("BarcodeFeedback", "Vibration skipped: ${e.message}")
        }
    }

    fun release() {
        try {
            toneGenerator?.release()
        } catch (_: Exception) {
        } finally {
            toneGenerator = null
        }
    }
}
