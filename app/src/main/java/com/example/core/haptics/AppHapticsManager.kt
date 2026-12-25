package com.example.core.haptics

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

enum class HapticPattern {
    CLICK,
    TICK,
    HEAVY,
    SUCCESS,
    WARNING,
    SOS_PULSE,
    CELEBRATE,

    /** Glass that runs together, softly. */
    DROP,

    /** Glass that tears apart. */
    TEAR
}

/**
 * Hardware-backed Android Vibrator / VibratorManager haptic feedback controller.
 * Respects user preference toggle and degrades safely on headless/Robolectric environments.
 */
object AppHapticsManager {
    @Volatile
    var isEnabled: Boolean = true

    fun syncEnabled(enabled: Boolean) {
        isEnabled = enabled
    }

    fun play(context: Context, pattern: HapticPattern) {
        if (!isEnabled) return
        runCatching {
            val vibrator = resolveVibrator(context) ?: return
            if (!vibrator.hasVibrator()) return
            val effect = createEffect(vibrator, pattern)
            vibrator.vibrate(effect)
        }
    }

    fun cancel(context: Context) {
        runCatching {
            resolveVibrator(context)?.cancel()
        }
    }

    private fun resolveVibrator(context: Context): Vibrator? {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        return manager?.defaultVibrator
    }

    private fun createEffect(vibrator: Vibrator, pattern: HapticPattern): VibrationEffect {
        return when (pattern) {
            HapticPattern.CLICK -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
            HapticPattern.TICK -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
            HapticPattern.DROP -> glass(vibrator, VibrationEffect.Composition.PRIMITIVE_LOW_TICK to 0.55f)
            HapticPattern.TEAR -> glass(
                vibrator,
                VibrationEffect.Composition.PRIMITIVE_LOW_TICK to 0.40f,
                VibrationEffect.Composition.PRIMITIVE_TICK to 0.70f
            )
            HapticPattern.HEAVY -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
            HapticPattern.SUCCESS -> VibrationEffect.createWaveform(
                longArrayOf(0L, 28L, 45L, 42L),
                intArrayOf(0, 140, 0, 220),
                -1
            )
            HapticPattern.WARNING -> VibrationEffect.createWaveform(
                longArrayOf(0L, 65L, 55L, 85L),
                intArrayOf(0, 200, 0, 240),
                -1
            )
            HapticPattern.SOS_PULSE -> VibrationEffect.createWaveform(
                longArrayOf(0L, 90L, 60L, 90L, 60L, 200L),
                intArrayOf(0, 255, 0, 255, 0, 255),
                -1
            )
            HapticPattern.CELEBRATE -> VibrationEffect.createWaveform(
                longArrayOf(0L, 25L, 35L, 35L, 35L, 70L),
                intArrayOf(0, 120, 0, 180, 0, 255),
                -1
            )
        }
    }

    /** Fine strokes where the phone can make them, otherwise its lightest click. */
    private fun glass(vibrator: Vibrator, vararg strokes: Pair<Int, Float>): VibrationEffect {
        val fine = vibrator.areAllPrimitivesSupported(*strokes.map { it.first }.toIntArray())
        if (!fine) return VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
        return VibrationEffect.startComposition().apply { strokes.forEach { (stroke, strength) -> addPrimitive(stroke, strength, 0) } }.compose()
    }
}
