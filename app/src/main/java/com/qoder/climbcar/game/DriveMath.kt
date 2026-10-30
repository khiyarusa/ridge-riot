package com.qoder.climbcar.game

import kotlin.math.PI
import kotlin.math.abs

/**
 * Shared drivetrain math.  The car simulation, the audio mixer and the HUD all read
 * the same gear table, so the gear you hear is the gear you see and the torque the
 * player feels matches the rev counter.
 */
object DriveMath {

    const val IDLE_RPM = 900f
    const val REDLINE_RPM = 6800f
    const val UPSHIFT_RPM = 6250f
    const val DOWNSHIFT_RPM = 1550f
    const val FINAL_DRIVE = 3.90f

    /** Simulated automatic gearbox, first to last. */
    val GEAR_RATIOS = floatArrayOf(3.55f, 2.30f, 1.70f, 1.30f, 1.05f, 0.86f, 0.72f)

    /** Upper speed of each gear in km/h, used by the HUD and audio only. */
    val GEAR_TOPS = floatArrayOf(17f, 30f, 44f, 58f, 72f, 86f, 100f)

    fun gearFor(speedKmh: Float): Int {
        val speed = speedKmh.coerceIn(0f, GEAR_TOPS.last())
        var gear = 0
        while (gear < GEAR_TOPS.size - 1 && speed > GEAR_TOPS[gear]) gear++
        return gear
    }

    fun gearLow(gear: Int): Float = if (gear <= 0) 0f else GEAR_TOPS[gear.coerceIn(0, GEAR_TOPS.lastIndex) - 1]

    fun withinGear(speedKmh: Float, gear: Int = gearFor(speedKmh)): Float {
        val low = gearLow(gear)
        val top = GEAR_TOPS[gear.coerceIn(0, GEAR_TOPS.lastIndex)]
        return ((speedKmh - low) / (top - low).coerceAtLeast(1f)).coerceIn(0f, 1f)
    }

    /** Playback rate for the engine loop: rises inside a gear, snaps back on a shift. */
    fun engineRate(speedKmh: Float, gas: Boolean): Float {
        val within = withinGear(speedKmh)
        return (0.80f + within * 0.62f + if (gas) 0.03f else 0f).coerceIn(0.72f, 1.65f)
    }

    /** Engine speed for a wheel angular velocity in the selected gear. */
    fun rpmForWheelOmega(
        wheelOmega: Float,
        gear: Int,
        wheelRadius: Float = 0.33f,
        finalDrive: Float = FINAL_DRIVE
    ): Float {
        if (wheelRadius <= 0f) return IDLE_RPM
        val ratio = GEAR_RATIOS[gear.coerceIn(0, GEAR_RATIOS.lastIndex)]
        val rpm = abs(wheelOmega) / (2f * PI.toFloat()) * ratio * finalDrive * 60f
        return rpm.coerceIn(0f, REDLINE_RPM * 1.08f)
    }

    /** Speed-derived engine speed, handy for the HUD before the first step. */
    fun rpmForSpeed(speedKmh: Float, gear: Int, wheelRadius: Float = 0.33f): Float =
        rpmForWheelOmega((speedKmh / 3.6f) / wheelRadius, gear, wheelRadius)

    /**
     * First gear is strong and tall gears trade punch for top speed.  A 1.0 value
     * means "the old single-gear torque", so handling stays predictable.
     */
    fun gearFactor(gear: Int): Float {
        val ratio = GEAR_RATIOS[gear.coerceIn(0, GEAR_RATIOS.lastIndex)]
        return 0.45f + 0.55f * (ratio / GEAR_RATIOS[0])
    }

    /** Soft torque curve: broad mid-range, gentle fall-off near the limiter. */
    fun torqueFactor(rpm: Float): Float {
        val t = ((rpm - IDLE_RPM) / (REDLINE_RPM - IDLE_RPM)).coerceIn(0f, 1.2f)
        return (0.62f + 0.75f * t - 0.52f * t * t).coerceIn(0.45f, 1f)
    }

    /** 0..1 tachometer needle. */
    fun rpmFraction(rpm: Float): Float =
        ((rpm - IDLE_RPM) / (REDLINE_RPM - IDLE_RPM)).coerceIn(0f, 1f)
}
