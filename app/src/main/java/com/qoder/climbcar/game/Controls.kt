package com.qoder.climbcar.game

import kotlin.math.pow

/**
 * Pure mapping helpers for the drag pedals.  Kept out of the view so the exact same
 * math can be unit tested and reused by the renderer for the knob position.
 */
object Controls {

    /** 0.04 of travel is treated as a dead zone so the thumb can rest at the bottom. */
    const val DEAD_ZONE = 0.035f

    /**
     * Converts a touch Y into pedal travel in 0..1.  [exponent] below one makes the
     * pedal sharper, above one makes it softer around the middle.
     */
    fun pedalValue(y: Float, top: Float, bottom: Float, exponent: Float = 1f): Float {
        if (bottom <= top) return 0f
        val travel = ((bottom - y) / (bottom - top)).coerceIn(0f, 1f)
        if (travel <= DEAD_ZONE) return 0f
        return travel.pow(exponent.coerceIn(0.55f, 1.8f)).coerceIn(0f, 1f)
    }

    /** Soft / normal / sharp presets exposed in Settings. */
    fun exponentFor(index: Int): Float = when (index) {
        0 -> 1.35f
        2 -> 0.78f
        else -> 1f
    }

    /**
     * Throttle/brake ramp speed for the round hold pedals (1/s).  Soft takes a
     * moment to build, sharp snaps in quickly; both reach 100% under a held thumb.
     */
    fun responseRateFor(index: Int): Float = when (index) {
        0 -> 8f
        2 -> 42f
        else -> 20f
    }

    /** Number of 25 % notches crossed between two pedal values. */
    fun notchesCrossed(previous: Float, current: Float): Int {
        val a = (previous.coerceIn(0f, 1f) * 4f).toInt()
        val b = (current.coerceIn(0f, 1f) * 4f).toInt()
        return kotlin.math.abs(b - a)
    }
}
