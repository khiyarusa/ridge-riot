package com.qoder.climbcar.game

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Endless-ish procedural terrain. 1 world unit == 1 meter, y grows downwards.
 *
 * Every [Biome] gets its own hand-authored feature sequence plus a different noise
 * character, so the three courses feel distinct while staying deterministic for a
 * given seed.  A flat start area keeps the car from tumbling at spawn.
 */
class Terrain(val seed: Int = 2024, val biome: Biome = Biome.MEADOW) {

    class CoinSpot(val x: Float, val y: Float)

    private companion object {
        const val KIND_RAMP = 0
        const val KIND_HILL = 1
        const val KIND_WHOOPS = 2
        const val KIND_VALLEY = 3
        const val TWO_PI = 6.2831855f
        const val ONE_PI = 3.1415927f
    }

    private class Feature(
        val start: Float,
        val end: Float,
        val height: Float,
        val kind: Int,
        val bumps: Int = 0
    )

    private val features: List<Feature> = when (biome) {
        Biome.MEADOW -> listOf(
            Feature(95f, 114f, 2.4f, KIND_RAMP),
            Feature(150f, 186f, 0.5f, KIND_WHOOPS, 9),
            Feature(230f, 268f, 7.0f, KIND_HILL),
            Feature(310f, 326f, 0.9f, KIND_WHOOPS, 5),
            Feature(370f, 396f, 3.6f, KIND_RAMP),
            Feature(410f, 438f, -4.2f, KIND_VALLEY),
            Feature(480f, 522f, 7.6f, KIND_HILL),
            Feature(600f, 632f, 0.65f, KIND_WHOOPS, 6),
            Feature(700f, 728f, 3.2f, KIND_RAMP),
            Feature(800f, 840f, 6.8f, KIND_HILL),
            Feature(930f, 950f, 1.05f, KIND_WHOOPS, 5),
            Feature(1030f, 1062f, 3.0f, KIND_RAMP)
        )

        Biome.DESERT -> listOf(
            Feature(88f, 108f, 3.2f, KIND_RAMP),
            Feature(140f, 200f, 0.55f, KIND_WHOOPS, 8),
            Feature(235f, 300f, 6.4f, KIND_HILL),
            Feature(340f, 372f, 4.4f, KIND_RAMP),
            Feature(400f, 448f, -3.2f, KIND_VALLEY),
            Feature(490f, 545f, 8.2f, KIND_HILL),
            Feature(590f, 620f, 5.0f, KIND_RAMP),
            Feature(650f, 680f, 0.8f, KIND_WHOOPS, 4),
            Feature(720f, 790f, 7.4f, KIND_HILL),
            Feature(840f, 872f, 3.4f, KIND_RAMP),
            Feature(930f, 990f, 6.2f, KIND_HILL),
            Feature(1040f, 1090f, 5.2f, KIND_RAMP)
        )

        Biome.SNOW -> listOf(
            Feature(90f, 118f, 2.0f, KIND_RAMP),
            Feature(135f, 175f, 0.6f, KIND_WHOOPS, 7),
            Feature(210f, 280f, 8.0f, KIND_HILL),
            Feature(300f, 330f, 0.75f, KIND_WHOOPS, 5),
            Feature(360f, 410f, -5.5f, KIND_VALLEY),
            Feature(440f, 530f, 9.0f, KIND_HILL),
            Feature(560f, 590f, 0.9f, KIND_WHOOPS, 4),
            Feature(620f, 660f, 4.2f, KIND_RAMP),
            Feature(700f, 760f, -4.8f, KIND_VALLEY),
            Feature(800f, 900f, 9.6f, KIND_HILL),
            Feature(950f, 975f, 0.9f, KIND_WHOOPS, 4),
            Feature(1000f, 1045f, 4.8f, KIND_RAMP),
            Feature(1080f, 1140f, 7.5f, KIND_HILL)
        )
    }

    private val courseEnd: Float = features.maxOf { it.end } + 16f

    private val noiseScale: Float = when (biome) {
        Biome.MEADOW -> 1f
        Biome.DESERT -> 1.25f
        Biome.SNOW -> 1.35f
    }

    private val noiseWavelength: Float = when (biome) {
        Biome.MEADOW -> 34f
        Biome.DESERT -> 46f
        Biome.SNOW -> 29f
    }

    /** Coins laid out along the course, including little arcs over every ramp. */
    val coinSpots: List<CoinSpot> = buildCoinSpots().sortedBy { it.x }

    /** Height of the ground in world units at [x]. Negative values are uphill. */
    fun surfaceY(x: Float): Float = -elevationAt(x)

    /** Ground slope dy/dx at [x]. */
    fun slopeAt(x: Float): Float {
        val d = 0.12f
        return (surfaceY(x + d) - surfaceY(x - d)) / (2f * d)
    }

    /** Unit normal pointing away from the ground (upwards, so y is negative). */
    fun normalAt(x: Float): Vec2 = Vec2(slopeAt(x), -1f).normalized()

    fun elevationAt(x: Float): Float {
        // Blend in the procedural hills after the flat start area.
        val blend = smoothStep(8f, 30f, x)
        var elevation = blend * noiseScale * (
            1.85f * noise(x, noiseWavelength) +
                0.85f * noise(x + 17.3f, 13f) +
                0.32f * noise(x + 91.7f, 4.6f)
            )

        for (i in features.indices) {
            elevation += featureElevation(features[i], x)
        }

        // Gentle endless rolling hills after the designed course.
        if (x > courseEnd) {
            val t = (x - courseEnd) / 150f
            elevation += 2.0f * sin(t) * (0.4f + 0.6f * smoothStep(0f, 2f, t))
        }
        return elevation
    }

    private fun buildCoinSpots(): List<CoinSpot> {
        val spots = ArrayList<CoinSpot>(64)
        var x = 62f
        while (x < 1160f) {
            if (!insideWhoops(x)) {
                spots.add(CoinSpot(x, surfaceY(x) - 1.0f))
            }
            x += 26f
        }

        // A friendly arc of coins right after each ramp launch.
        for (feature in features) {
            if (feature.kind != KIND_RAMP) continue
            val lipX = feature.start + (feature.end - feature.start) * 0.72f
            for (i in 0 until 5) {
                val t = i / 4f
                val coinX = lipX + 1.6f + t * 7.4f
                val coinY = surfaceY(coinX) - (1.05f + 2.4f * sin(ONE_PI * t))
                spots.add(CoinSpot(coinX, coinY))
            }
        }
        return spots
    }

    private fun insideWhoops(x: Float): Boolean {
        for (feature in features) {
            if (feature.kind == KIND_WHOOPS && x > feature.start - 1.5f && x < feature.end + 1.5f) {
                return true
            }
        }
        return false
    }

    private fun featureElevation(feature: Feature, x: Float): Float {
        if (x <= feature.start || x >= feature.end) return 0f
        val t = (x - feature.start) / (feature.end - feature.start)
        return when (feature.kind) {
            KIND_RAMP -> {
                if (t < 0.74f) {
                    feature.height * smoothStep01(t / 0.74f)
                } else {
                    feature.height * (1f - smoothStep01((t - 0.74f) / 0.26f))
                }
            }

            KIND_HILL -> feature.height * 0.5f * (1f - cos(TWO_PI * t))

            KIND_WHOOPS -> {
                val envelope = sin(ONE_PI * t)
                feature.height * sin(TWO_PI * feature.bumps * t) * envelope
            }

            KIND_VALLEY -> feature.height * sin(ONE_PI * t) * sin(ONE_PI * t)

            else -> 0f
        }
    }

    private fun noise(x: Float, wavelength: Float): Float {
        val scaled = x / wavelength
        val cell = floor(scaled).toInt()
        val t = scaled - cell
        val smooth = t * t * (3f - 2f * t)
        val a = hash(cell)
        val b = hash(cell + 1)
        return a + (b - a) * smooth
    }

    private fun hash(value: Int): Float {
        var h = value * 374761393 + seed * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        // Map the 31 low bits to [-1, 1].
        return ((h and 0x7FFFFFFF).toFloat() / 1073741823.5f) - 1f
    }

    private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return smoothStep01(t)
    }

    private fun smoothStep01(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }
}
