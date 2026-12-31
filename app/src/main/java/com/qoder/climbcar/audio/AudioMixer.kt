package com.qoder.climbcar.audio

import com.qoder.climbcar.game.Biome
import com.qoder.climbcar.game.DriveMath
import kotlin.math.abs
import kotlin.math.min

/** Immutable mix recipe for an ambience/music loop layer. */
data class LoopSpec(
    val sample: String,
    val rate: Float,
    val volume: Float,
    val priority: Int,
    val loop: Int = -1
)

/** Engine layer recipe derived from RPM + load; unit-testable without Android. */
data class EngineLayers(
    val lowRate: Float,
    val lowVolume: Float,
    val highRate: Float,
    val highVolume: Float,
    val windVolume: Float,
    val skidVolume: Float
)

/** Pure audio rules shared by SoundManager and the JVM audio budget tests. */
object AudioMixer {
    const val MAX_AUDIO_BYTES = 450 * 1024
    const val TWO_PI = 6.2831855f

    fun ambientFor(biome: Biome): LoopSpec = when (biome) {
        Biome.MEADOW -> LoopSpec("wind_loop", 0.86f, 0.075f, 0)
        Biome.DESERT -> LoopSpec("wind_loop", 0.74f, 0.090f, 0)
        Biome.SNOW -> LoopSpec("wind_loop", 0.96f, 0.080f, 0)
        Biome.FOREST -> LoopSpec("wind_loop", 0.68f, 0.070f, 0)
        Biome.CANYON -> LoopSpec("wind_loop", 0.62f, 0.105f, 0)
        Biome.COAST -> LoopSpec("wind_loop", 0.80f, 0.095f, 0)
        Biome.VOLCANO -> LoopSpec("wind_loop", 0.56f, 0.110f, 0)
        Biome.NEON -> LoopSpec("wind_loop", 1.04f, 0.060f, 0)
    }

    fun musicFor(biome: Biome): LoopSpec = when (biome) {
        Biome.MEADOW -> LoopSpec("engine_hi", 0.46f, 0.028f, 0)
        Biome.DESERT -> LoopSpec("engine_hi", 0.42f, 0.026f, 0)
        Biome.SNOW -> LoopSpec("engine_hi", 0.52f, 0.024f, 0)
        Biome.FOREST -> LoopSpec("engine_hi", 0.44f, 0.026f, 0)
        Biome.CANYON -> LoopSpec("engine_hi", 0.40f, 0.030f, 0)
        Biome.COAST -> LoopSpec("engine_hi", 0.50f, 0.028f, 0)
        Biome.VOLCANO -> LoopSpec("engine_hi", 0.36f, 0.032f, 0)
        Biome.NEON -> LoopSpec("engine_hi", 0.58f, 0.030f, 0)
    }

    /** Menu theme runs slightly brighter than the in-run music pad. */
    fun menuThemeFor(biome: Biome): LoopSpec {
        val run = musicFor(biome)
        return run.copy(rate = (run.rate + 0.06f).coerceAtMost(1.2f), volume = run.volume * 0.78f)
    }

    fun engineLayers(rpm: Float, throttle: Float, speedKmh: Float, grounded: Boolean, slip: Float): EngineLayers {
        val t = throttle.coerceIn(0f, 1f)
        val rf = DriveMath.rpmFraction(rpm)
        val lowRate = (0.70f + rf * 0.92f + t * 0.06f).coerceIn(0.68f, 1.68f)
        val lowVol = (0.16f + t * 0.20f + rf * 0.12f).coerceAtMost(0.52f)
        val highRate = (0.82f + rf * 0.78f).coerceIn(0.78f, 1.62f)
        val highVol = (rf * rf * 0.20f).coerceAtMost(0.20f)
        val wind = min(0.32f, speedKmh.coerceIn(0f, DriveMath.GEAR_TOPS.last()) / 150f)
        val skid = if (grounded && slip > 3f) min(0.34f, 0.05f + slip * 0.020f) else 0f
        return EngineLayers(lowRate, lowVol, highRate, highVol, wind, skid)
    }

    fun duckFactor(ducked: Boolean): Float = if (ducked) 0.22f else 1f
    fun duckedVolume(base: Float, ducked: Boolean): Float = (base * duckFactor(ducked)).coerceIn(0f, 1f)

    /** Short per-event haptic pulse recipes (durations ms / amplitudes 1..255). */
    fun hapticPulse(event: String): Pair<Long, Int> = when (event) {
        "coin" -> 6L to 35
        "shift" -> 12L to 55
        "land_soft" -> 18L to 95
        "land_hard" -> 36L to 150
        "crash" -> 90L to 220
        "badge" -> 30L to 160
        "fuel" -> 16L to 80
        else -> 8L to 60
    }

    /** Waveform pattern for multi-pulse events; returns durations/amplitudes arrays. */
    fun hapticPattern(event: String): Pair<LongArray, IntArray> = when (event) {
        "crash" -> longArrayOf(0, 35, 30, 55) to intArrayOf(0, 210, 0, 150)
        "badge" -> longArrayOf(0, 20, 40, 30) to intArrayOf(0, 140, 0, 200)
        "land_hard" -> longArrayOf(0, 25, 20, 35) to intArrayOf(0, 150, 0, 190)
        else -> {
            val (d, a) = hapticPulse(event)
            longArrayOf(0, d) to intArrayOf(0, a)
        }
    }
}
