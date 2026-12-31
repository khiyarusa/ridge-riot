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
class Terrain(
    val seed: Int = 2024,
    val biome: Biome = Biome.MEADOW,
    dayPhaseOverride: DayPhase? = null,
    weatherOverride: Weather? = null,
    val customTrack: CustomTrack? = null
) {
    val environment: BiomeEnvironment = WeatherSystem.environmentFor(seed, biome, dayPhaseOverride, weatherOverride)
    val dayPhase: DayPhase get() = environment.dayPhase
    val weather: Weather get() = environment.weather
    val weatherGrip: Float get() = environment.gripMultiplier

    class CoinSpot(val x: Float, val y: Float)

    private companion object {
        const val KIND_RAMP = 0
        const val KIND_HILL = 1
        const val KIND_WHOOPS = 2
        const val KIND_VALLEY = 3
        const val KIND_BRIDGE = 4
        const val KIND_ICE = 5
        const val KIND_WATER = 6
        const val KIND_MUD = 7
        const val TWO_PI = 6.2831855f
        const val ONE_PI = 3.1415927f
    }

    /** A breakable roadside crate; [GameWorld] knocks it over on contact. */
    class Destructible(val x: Float, val y: Float) {
        var alive = true
    }

    private class Feature(
        val start: Float,
        val end: Float,
        val height: Float,
        val kind: Int,
        val bumps: Int = 0
    )

    private val features: List<Feature> = if (customTrack != null) {
        customTrack.points.drop(1).mapIndexed { i, p ->
            val prev = customTrack.points[i]
            Feature(prev.x, p.x, p.height - prev.height, KIND_HILL)
        }
    } else when (biome) {
        Biome.MEADOW -> listOf(
            Feature(46f, 62f, 0.55f, KIND_BRIDGE),
            Feature(95f, 114f, 2.4f, KIND_RAMP),
            Feature(150f, 186f, 0.5f, KIND_WHOOPS, 9),
            Feature(230f, 268f, 7.0f, KIND_HILL),
            Feature(276f, 300f, -0.35f, KIND_WATER),
            Feature(310f, 326f, 0.9f, KIND_WHOOPS, 5),
            Feature(336f, 358f, -0.3f, KIND_MUD),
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
            Feature(50f, 66f, 0.55f, KIND_BRIDGE),
            Feature(88f, 108f, 3.2f, KIND_RAMP),
            Feature(140f, 200f, 0.55f, KIND_WHOOPS, 8),
            Feature(235f, 300f, 6.4f, KIND_HILL),
            Feature(306f, 332f, -0.35f, KIND_WATER),
            Feature(340f, 372f, 4.4f, KIND_RAMP),
            Feature(378f, 396f, -0.3f, KIND_MUD),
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
            Feature(48f, 64f, 0.55f, KIND_BRIDGE),
            Feature(90f, 118f, 2.0f, KIND_RAMP),
            Feature(135f, 175f, 0.6f, KIND_WHOOPS, 7),
            Feature(182f, 206f, -0.12f, KIND_ICE),
            Feature(210f, 280f, 8.0f, KIND_HILL),
            Feature(300f, 330f, 0.75f, KIND_WHOOPS, 5),
            Feature(334f, 354f, -0.35f, KIND_WATER),
            Feature(360f, 410f, -5.5f, KIND_VALLEY),
            Feature(440f, 530f, 9.0f, KIND_HILL),
            Feature(560f, 590f, 0.9f, KIND_WHOOPS, 4),
            Feature(620f, 660f, 4.2f, KIND_RAMP),
            Feature(664f, 696f, -0.3f, KIND_MUD),
            Feature(700f, 760f, -4.8f, KIND_VALLEY),
            Feature(800f, 900f, 9.6f, KIND_HILL),
            Feature(950f, 975f, 0.9f, KIND_WHOOPS, 4),
            Feature(1000f, 1045f, 4.8f, KIND_RAMP),
            Feature(1080f, 1140f, 7.5f, KIND_HILL)
        )

        Biome.FOREST -> listOf(
            Feature(48f, 66f, 0.55f, KIND_BRIDGE),
            Feature(88f, 108f, 2.6f, KIND_RAMP),
            Feature(136f, 176f, 0.55f, KIND_WHOOPS, 8),
            Feature(186f, 214f, 0.60f, KIND_WHOOPS, 4),
            Feature(224f, 288f, -0.30f, KIND_MUD),
            Feature(300f, 340f, 5.8f, KIND_HILL),
            Feature(352f, 386f, 4.2f, KIND_RAMP),
            Feature(400f, 452f, -3.4f, KIND_VALLEY),
            Feature(486f, 548f, 8.4f, KIND_HILL),
            Feature(570f, 596f, -0.30f, KIND_WATER),
            Feature(620f, 666f, 4.6f, KIND_RAMP),
            Feature(704f, 754f, -0.32f, KIND_ICE),
            Feature(790f, 860f, 8.8f, KIND_HILL),
            Feature(910f, 944f, 3.8f, KIND_RAMP),
            Feature(1000f, 1058f, 7.0f, KIND_HILL)
        )

        Biome.CANYON -> listOf(
            Feature(50f, 64f, 0.55f, KIND_BRIDGE),
            Feature(84f, 108f, 4.2f, KIND_RAMP),
            Feature(126f, 170f, 0.45f, KIND_WHOOPS, 7),
            Feature(188f, 248f, 8.2f, KIND_HILL),
            Feature(262f, 300f, 5.6f, KIND_RAMP),
            Feature(316f, 378f, -5.8f, KIND_VALLEY),
            Feature(398f, 452f, 9.4f, KIND_HILL),
            Feature(468f, 496f, -0.30f, KIND_MUD),
            Feature(520f, 566f, 5.0f, KIND_RAMP),
            Feature(584f, 612f, -0.30f, KIND_WATER),
            Feature(650f, 720f, 8.6f, KIND_HILL),
            Feature(760f, 806f, 5.8f, KIND_RAMP),
            Feature(850f, 900f, -4.8f, KIND_VALLEY),
            Feature(940f, 1000f, 7.8f, KIND_HILL),
            Feature(1040f, 1090f, 5.4f, KIND_RAMP)
        )

        Biome.COAST -> listOf(
            Feature(46f, 68f, 0.55f, KIND_BRIDGE),
            Feature(90f, 116f, 2.4f, KIND_RAMP),
            Feature(132f, 166f, 0.50f, KIND_WHOOPS, 6),
            Feature(180f, 224f, -0.34f, KIND_WATER),
            Feature(240f, 292f, 6.2f, KIND_HILL),
            Feature(304f, 332f, 4.0f, KIND_RAMP),
            Feature(344f, 382f, -0.30f, KIND_MUD),
            Feature(396f, 452f, -4.2f, KIND_VALLEY),
            Feature(480f, 540f, 7.4f, KIND_HILL),
            Feature(560f, 596f, 4.8f, KIND_RAMP),
            Feature(620f, 676f, -0.32f, KIND_WATER),
            Feature(700f, 764f, 7.8f, KIND_HILL),
            Feature(800f, 836f, 4.4f, KIND_RAMP),
            Feature(880f, 936f, -3.8f, KIND_VALLEY),
            Feature(980f, 1040f, 8.0f, KIND_HILL)
        )

        Biome.VOLCANO -> listOf(
            Feature(48f, 64f, 0.55f, KIND_BRIDGE),
            Feature(84f, 112f, 3.8f, KIND_RAMP),
            Feature(128f, 176f, 0.60f, KIND_WHOOPS, 7),
            Feature(190f, 242f, 7.8f, KIND_HILL),
            Feature(256f, 290f, 5.4f, KIND_RAMP),
            Feature(304f, 360f, -4.6f, KIND_VALLEY),
            Feature(376f, 424f, -0.34f, KIND_MUD),
            Feature(442f, 506f, 9.0f, KIND_HILL),
            Feature(522f, 560f, 5.8f, KIND_RAMP),
            Feature(580f, 630f, -0.30f, KIND_WATER),
            Feature(650f, 716f, 8.6f, KIND_HILL),
            Feature(740f, 782f, 4.8f, KIND_RAMP),
            Feature(820f, 884f, 0.75f, KIND_WHOOPS, 5),
            Feature(910f, 976f, 9.4f, KIND_HILL),
            Feature(1020f, 1070f, 6.0f, KIND_RAMP)
        )

        Biome.NEON -> listOf(
            Feature(46f, 66f, 0.55f, KIND_BRIDGE),
            Feature(84f, 112f, 3.4f, KIND_RAMP),
            Feature(126f, 174f, 0.50f, KIND_WHOOPS, 7),
            Feature(190f, 244f, 6.6f, KIND_HILL),
            Feature(258f, 292f, 4.8f, KIND_RAMP),
            Feature(308f, 354f, -0.34f, KIND_WATER),
            Feature(372f, 422f, -4.0f, KIND_VALLEY),
            Feature(438f, 492f, 8.0f, KIND_HILL),
            Feature(508f, 542f, 4.6f, KIND_RAMP),
            Feature(556f, 604f, -0.30f, KIND_ICE),
            Feature(622f, 686f, 8.2f, KIND_HILL),
            Feature(706f, 744f, 5.2f, KIND_RAMP),
            Feature(764f, 812f, -0.30f, KIND_MUD),
            Feature(838f, 902f, 8.8f, KIND_HILL),
            Feature(940f, 990f, 5.4f, KIND_RAMP)
        )
    }

    private val courseEnd: Float = features.maxOf { it.end } + 16f

    private val noiseScale: Float = when (biome) {
        Biome.MEADOW -> 1f
        Biome.DESERT -> 1.25f
        Biome.SNOW -> 1.35f
        Biome.FOREST -> 1.15f
        Biome.CANYON -> 1.42f
        Biome.COAST -> 0.95f
        Biome.VOLCANO -> 1.48f
        Biome.NEON -> 1.10f
    }

    private val noiseWavelength: Float = when (biome) {
        Biome.MEADOW -> 34f
        Biome.DESERT -> 46f
        Biome.SNOW -> 29f
        Biome.FOREST -> 31f
        Biome.CANYON -> 40f
        Biome.COAST -> 52f
        Biome.VOLCANO -> 27f
        Biome.NEON -> 36f
    }

    /** Coins laid out along the course, including little arcs over every ramp. */
    val coinSpots: List<CoinSpot> = if (customTrack != null) {
        customTrack.coins.sorted().map { c -> CoinSpot(c, surfaceY(c) - 1.05f) }
    } else {
        buildCoinSpots().sortedBy { it.x }
    }

    /** Breakable crates placed deterministically beside every course feature mix. */
    val destructibles: List<Destructible> = buildDestructibles()

    /** Height of the ground in world units at [x]. Negative values are uphill. */
    fun surfaceY(x: Float): Float = -elevationAt(x)

    /** Ground material at [x]; hot loop calls this per wheel and allocates nothing. */
    fun surfaceKindAt(x: Float): SurfaceKind {
        for (i in features.indices) {
            val f = features[i]
            if (x > f.start && x < f.end) {
                return when (f.kind) {
                    KIND_BRIDGE -> SurfaceKind.BRIDGE
                    KIND_ICE -> SurfaceKind.ICE
                    KIND_WATER -> SurfaceKind.WATER
                    KIND_MUD -> SurfaceKind.MUD
                    else -> baseGroundKind(x)
                }
            }
        }
        return baseGroundKind(x)
    }

    /** Terrain surface varies with biome and deterministic 48 m patches. */
    private fun baseGroundKind(x: Float): SurfaceKind {
        if (x < 30f) return SurfaceKind.GROUND
        val patch = floor(x * 0.021f).toInt() and 3
        return when (biome) {
            Biome.MEADOW -> if (patch == 0) SurfaceKind.DIRT else SurfaceKind.GRASS
            Biome.DESERT -> if (patch == 0 || patch == 2) SurfaceKind.ROCK else SurfaceKind.SAND
            Biome.SNOW -> if (patch == 1) SurfaceKind.ROCK else SurfaceKind.GROUND
            Biome.FOREST -> if (patch == 1) SurfaceKind.MUD else SurfaceKind.DIRT
            Biome.CANYON -> if (patch == 0 || patch == 3) SurfaceKind.ROCK else SurfaceKind.DIRT
            Biome.COAST -> if (patch == 1) SurfaceKind.SAND else SurfaceKind.GRASS
            Biome.VOLCANO -> if (patch == 0 || patch == 2) SurfaceKind.ROCK else SurfaceKind.DIRT
            Biome.NEON -> if (patch == 2) SurfaceKind.BRIDGE else SurfaceKind.GROUND
        }
    }

    private fun buildDestructibles(): List<Destructible> {
        if (customTrack != null) {
            val end = customTrack.points.last().x
            return (1..5).map { i ->
                val x = customTrack.points.first().x + (end - customTrack.points.first().x) * i / 6f
                Destructible(x, surfaceY(x) - 0.42f)
            }
        }
        val xs = when (biome) {
            Biome.MEADOW -> floatArrayOf(76f, 128f, 214f, 292f, 348f, 404f, 574f)
            Biome.DESERT -> floatArrayOf(74f, 126f, 222f, 322f, 388f, 566f, 636f)
            Biome.SNOW -> floatArrayOf(72f, 124f, 198f, 292f, 348f, 602f, 684f)
            Biome.FOREST -> floatArrayOf(74f, 128f, 212f, 332f, 388f, 594f, 660f)
            Biome.CANYON -> floatArrayOf(72f, 124f, 230f, 332f, 402f, 580f, 650f)
            Biome.COAST -> floatArrayOf(74f, 126f, 208f, 300f, 366f, 570f, 654f)
            Biome.VOLCANO -> floatArrayOf(70f, 122f, 216f, 311f, 392f, 566f, 644f)
            Biome.NEON -> floatArrayOf(72f, 124f, 220f, 335f, 394f, 574f, 646f)
        }
        return xs.map { x -> Destructible(x, surfaceY(x) - 0.42f) }
    }

    /** Ground slope dy/dx at [x]. */
    fun slopeAt(x: Float): Float {
        val d = 0.12f
        return (surfaceY(x + d) - surfaceY(x - d)) / (2f * d)
    }

    /** Unit normal pointing away from the ground (upwards, so y is negative). */
    fun normalAt(x: Float): Vec2 = Vec2(slopeAt(x), -1f).normalized()

    fun elevationAt(x: Float): Float {
        if (customTrack != null) return customTrack.elevationAt(x)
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
        // Long rolling hills and a long tail of collectibles keep endless runs
        // rewarding after the hand-authored course ends.
        var x = 62f
        while (x < 2360f) {
            if (!insideWhoops(x) && x < 1160f) {
                spots.add(CoinSpot(x, surfaceY(x) - 1.0f))
            } else if (x >= 1160f && x % 52f < 26.5f) {
                spots.add(CoinSpot(x, surfaceY(x) - 1.05f - 0.15f * sin(x * 0.11f)))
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

            KIND_BRIDGE -> feature.height * sin(ONE_PI * t)
            KIND_ICE -> feature.height * sin(ONE_PI * t)
            KIND_WATER -> feature.height * sin(ONE_PI * t) * sin(ONE_PI * t)
            KIND_MUD -> feature.height * sin(ONE_PI * t) * sin(ONE_PI * t)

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
