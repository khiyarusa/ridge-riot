package com.qoder.climbcar.render

import com.qoder.climbcar.game.Biome
import kotlin.math.sin

/**
 * Cinematic colour scripting for the three courses.  The base [Biome] palette still
 * drives physics-facing colours (grass, soil, UI accent); this object supplies the
 * extra stops the layered backdrop, haze, lighting grade and ridge shading need.
 *
 * Pure Kotlin on purpose: the whole grade can be unit tested without a device.
 */
data class SkyPalette(
    val skyTop: Int,
    val skyUpper: Int,
    val skyMid: Int,
    val skyLow: Int,
    val haze: Int,
    val sun: Int,
    val cloudLight: Int,
    val cloudShade: Int,
    val ridgeFar: Int,
    val ridgeMid: Int,
    val ridgeNear: Int,
    val gradeTop: Int,
    val gradeBottom: Int
)

object Atmosphere {

    fun palette(biome: Biome): SkyPalette = when (biome) {
        Biome.MEADOW -> SkyPalette(
            skyTop = 0xFF10365E.toInt(),
            skyUpper = 0xFF2F6E9C.toInt(),
            skyMid = 0xFF83C6D8.toInt(),
            skyLow = 0xFFF8E3B6.toInt(),
            haze = 0x66F8E8C8,
            sun = 0xFFFFF5CC.toInt(),
            cloudLight = 0xFFFFFFFF.toInt(),
            cloudShade = 0xFFB7C9D6.toInt(),
            ridgeFar = 0xFFA9C6D4.toInt(),
            ridgeMid = 0xFF7FA6AC.toInt(),
            ridgeNear = 0xFF4C796E.toInt(),
            gradeTop = 0x22FFD9A0,
            gradeBottom = 0x220B2438
        )

        Biome.DESERT -> SkyPalette(
            skyTop = 0xFF2A1E4B.toInt(),
            skyUpper = 0xFF6D3B64.toInt(),
            skyMid = 0xFFDB6C4F.toInt(),
            skyLow = 0xFFF8C76C.toInt(),
            haze = 0x66FFD9A0,
            sun = 0xFFFFE2A0.toInt(),
            cloudLight = 0xFFFFE9D2.toInt(),
            cloudShade = 0xFFB47C6E.toInt(),
            ridgeFar = 0xFFD89C88.toInt(),
            ridgeMid = 0xFFB06A63.toInt(),
            ridgeNear = 0xFF7C4447.toInt(),
            gradeTop = 0x2AFFB070,
            gradeBottom = 0x2A2A1436
        )

        Biome.SNOW -> SkyPalette(
            skyTop = 0xFF0B1F35.toInt(),
            skyUpper = 0xFF2A4F70.toInt(),
            skyMid = 0xFF6F9DBC.toInt(),
            skyLow = 0xFFDCEBF5.toInt(),
            haze = 0x55E8F5FF,
            sun = 0xFFFEF7E6.toInt(),
            cloudLight = 0xFFFFFFFF.toInt(),
            cloudShade = 0xFFA9BECF.toInt(),
            ridgeFar = 0xFFBDD5E3.toInt(),
            ridgeMid = 0xFF8FADBC.toInt(),
            ridgeNear = 0xFF5E7888.toInt(),
            gradeTop = 0x1FE8F6FF,
            gradeBottom = 0x3306121F
        )
    }

    /** Linear RGB mix; alpha is preserved from [from] so gradients stay opaque. */
    fun mix(from: Int, to: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        val a = ((from ushr 24) and 0xFF)
        val r = (((from ushr 16) and 0xFF) + (((to ushr 16) and 0xFF) - ((from ushr 16) and 0xFF)) * f).toInt()
        val g = (((from ushr 8) and 0xFF) + (((to ushr 8) and 0xFF) - ((from ushr 8) and 0xFF)) * f).toInt()
        val b = ((from and 0xFF) + ((to and 0xFF) - (from and 0xFF)) * f).toInt()
        return (a shl 24) or (r.coerceIn(0, 255) shl 16) or
            (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)
    }

    fun lighten(color: Int, amount: Float): Int = mix(color, 0xFFFFFFFF.toInt(), amount)

    fun darken(color: Int, amount: Float): Int = mix(color, 0xFF000000.toInt(), amount)

    /** Rec. 709 luminance in 0..1. */
    fun luminance(color: Int): Float {
        val r = ((color ushr 16) and 0xFF) / 255f
        val g = ((color ushr 8) and 0xFF) / 255f
        val b = (color and 0xFF) / 255f
        return r * 0.2126f + g * 0.7152f + b * 0.0722f
    }

    /** Sun drifts a hair over a run so the sky never looks frozen. */
    fun sunX(biome: Biome, width: Float, time: Float): Float {
        val base = when (biome) {
            Biome.MEADOW -> 0.78f
            Biome.DESERT -> 0.72f
            Biome.SNOW -> 0.82f
        }
        return width * (base + sin(time * 0.009f) * 0.012f)
    }

    fun sunY(biome: Biome, height: Float, time: Float): Float {
        val base = when (biome) {
            Biome.MEADOW -> 0.185f
            Biome.DESERT -> 0.255f
            Biome.SNOW -> 0.16f
        }
        return height * (base + sin(time * 0.007f + 1.2f) * 0.008f)
    }

    fun cloudColors(biome: Biome): Pair<Int, Int> {
        val p = palette(biome)
        return p.cloudLight to p.cloudShade
    }

    /**
     * Ridges fade into the horizon with distance.  [layer] is 0 for the farthest band.
     * A sun-side rim light is added on the near layers so silhouettes read at a glance.
     */
    fun ridgeColor(palette: SkyPalette, layer: Int, layerCount: Int): Int {
        if (layerCount <= 1) return palette.ridgeNear
        val t = layer.toFloat() / (layerCount - 1).toFloat()
        return if (t < 0.5f) {
            mix(palette.ridgeFar, palette.ridgeMid, t * 2f)
        } else {
            mix(palette.ridgeMid, palette.ridgeNear, (t - 0.5f) * 2f)
        }
    }

    /** Light spill on top of the nearest silhouette, stronger on the sun side. */
    fun ridgeRim(palette: SkyPalette, layer: Int, layerCount: Int): Int {
        val near = (layer.toFloat() / (layerCount - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
        return lighten(palette.ridgeNear, 0.14f + near * 0.10f)
    }

    fun ambientAlpha(biome: Biome): Int = when (biome) {
        Biome.MEADOW -> 34
        Biome.DESERT -> 44
        Biome.SNOW -> 30
    }

    /** Height of the horizon as a fraction of screen height; used by fog and ridges. */
    fun horizonFraction(biome: Biome): Float = when (biome) {
        Biome.MEADOW -> 0.56f
        Biome.DESERT -> 0.60f
        Biome.SNOW -> 0.54f
    }
}
