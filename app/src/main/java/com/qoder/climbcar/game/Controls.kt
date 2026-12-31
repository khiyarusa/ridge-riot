package com.qoder.climbcar.game

import kotlin.math.exp
import kotlin.math.pow

/**
 * Pure mapping helpers for the vertical analogue gas/brake sliders.
 *
 * The slider is a physical control: the drag position maps to an exact 0..1
 * value (no smoothing while the finger is held), a small dead zone keeps the
 * resting thumb at zero, and a smooth power curve gives fine resolution in the
 * low-throttle range where hill climbing needs feathering.  Release decays the
 * value back to zero like a sprung pedal.  Everything here is allocation-free
 * and unit-tested independently from the Android view.
 */
object Controls {

    /** 4 % of travel is treated as a resting dead zone so the thumb can sit at 0. */
    const val DEAD_ZONE = 0.04f

    /** Normal response curve: slightly gentle at the bottom, full travel at the top. */
    const val DEFAULT_EXPONENT = 1.45f
    const val MIN_EXPONENT = 0.9f
    const val MAX_EXPONENT = 2.1f

    /** Exponential spring-back rate (1/s) when a finger releases a slider. */
    const val RELEASE_RATE = 10f

    /**
     * Converts a touch Y into a slider value in 0..1.
     *
     * [top] is the full-throttle end (smallest Y) and [bottom] is the idle end
     * (largest Y).  Travel above the dead zone is reshaped with [exponent]:
     * values below 1 are sharper near the top, values above 1 are finer near the
     * bottom so 10-40 % throttle is easy to hold on an uphill.
     */
    fun sliderValue(
        y: Float,
        top: Float,
        bottom: Float,
        exponent: Float = DEFAULT_EXPONENT
    ): Float {
        if (bottom <= top) return 0f
        val travel = ((bottom - y) / (bottom - top)).coerceIn(0f, 1f)
        if (travel <= DEAD_ZONE) return 0f
        val active = ((travel - DEAD_ZONE) / (1f - DEAD_ZONE)).coerceIn(0f, 1f)
        return active.pow(exponent.coerceIn(MIN_EXPONENT, MAX_EXPONENT)).coerceIn(0f, 1f)
    }

    /** Backwards-compatible name for older call sites. */
    fun pedalValue(y: Float, top: Float, bottom: Float, exponent: Float = DEFAULT_EXPONENT): Float =
        sliderValue(y, top, bottom, exponent)

    /**
     * Inverse of [sliderValue]: the 0..1 travel fraction (0 = bottom, 1 = top)
     * that draws the thumb and fill directly under the finger for [value].
     */
    fun travelFraction(value: Float, exponent: Float = DEFAULT_EXPONENT): Float {
        val v = value.coerceIn(0f, 1f)
        if (v <= 0f) return 0f
        val safeExponent = exponent.coerceIn(MIN_EXPONENT, MAX_EXPONENT)
        val active = v.pow(1f / safeExponent)
        return (DEAD_ZONE + active * (1f - DEAD_ZONE)).coerceIn(0f, 1f)
    }

    /**
     * Sprung release: while a slider is held the caller writes the exact mapped
     * value; once the finger lifts this decays it smoothly toward zero.
     */
    fun releaseValue(current: Float, dt: Float, rate: Float = RELEASE_RATE): Float {
        val v = current.coerceIn(0f, 1f)
        if (v <= 0f || dt <= 0f) return v
        val decayed = v * exp(-rate.coerceAtLeast(0f) * dt)
        return if (decayed < 0.002f) 0f else decayed
    }

    /** Soft / normal / sharp presets exposed in Settings. */
    fun exponentFor(index: Int): Float = when (index) {
        0 -> 1.75f
        2 -> 1.18f
        else -> DEFAULT_EXPONENT
    }

    /** Legacy alias kept while the view migrates to direct slider input. */
    fun responseRateFor(index: Int): Float = releaseRateFor(index)

    /** Spring-back speed for each preset (1/s). */
    fun releaseRateFor(index: Int): Float = when (index) {
        0 -> 8f
        2 -> 13f
        else -> RELEASE_RATE
    }

    /** Engine torque is directly proportional to the analogue throttle value. */
    fun torqueFor(baseTorque: Float, throttle: Float): Float =
        baseTorque * throttle.coerceIn(0f, 1f)

    /** Brake torque is directly proportional to the analogue brake value. */
    fun brakeTorqueFor(baseBrakeTorque: Float, brake: Float): Float =
        baseBrakeTorque * brake.coerceIn(0f, 1f)

    /** Number of 25 % notches crossed between two pedal values. */
    fun notchesCrossed(previous: Float, current: Float): Int {
        val a = (previous.coerceIn(0f, 1f) * 4f).toInt()
        val b = (current.coerceIn(0f, 1f) * 4f).toInt()
        return kotlin.math.abs(b - a)
    }
}
