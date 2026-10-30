package com.qoder.climbcar.audio

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Tiny haptics helper with API 21..34 compatible fallbacks. */
class Haptics(context: Context) {

    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (ignored: Throwable) {
        null
    }

    var enabled: Boolean = true

    fun tick(durationMs: Long = 8L, amplitude: Int = 60) {
        if (!enabled) return
        val device = vibrator ?: return
        try {
            if (!device.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = VibrationEffect.createOneShot(
                    durationMs,
                    amplitude.coerceIn(1, 255)
                )
                device.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                device.vibrate(durationMs)
            }
        } catch (ignored: Throwable) {
            // Some devices expose a vibrator but reject effects; ignore.
        }
    }

    fun coin() = tick(6L, 35)

    fun crash() = tick(90L, 220)

    fun land(impact: Float) = tick((18f + impact * 3f).toLong().coerceAtMost(55L), 120)
}
