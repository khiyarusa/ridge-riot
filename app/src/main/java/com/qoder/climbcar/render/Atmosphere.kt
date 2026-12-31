package com.qoder.climbcar.render

import com.qoder.climbcar.game.Biome
import com.qoder.climbcar.game.DayPhase
import kotlin.math.sin

/**
 * Cinematic colour scripting for all eight courses plus day/night phase grading.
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

    fun palette(biome: Biome, dayPhase: DayPhase = DayPhase.NOON): SkyPalette {
        val base = when (biome) {
            Biome.MEADOW -> SkyPalette(
                skyTop = 0xFF10365E.toInt(), skyUpper = 0xFF2F6E9C.toInt(),
                skyMid = 0xFF83C6D8.toInt(), skyLow = 0xFFF8E3B6.toInt(),
                haze = 0x66F8E8C8, sun = 0xFFFFF5CC.toInt(),
                cloudLight = 0xFFFFFFFF.toInt(), cloudShade = 0xFFB7C9D6.toInt(),
                ridgeFar = 0xFFA9C6D4.toInt(), ridgeMid = 0xFF7FA6AC.toInt(),
                ridgeNear = 0xFF4C796E.toInt(), gradeTop = 0x22FFD9A0, gradeBottom = 0x220B2438
            )
            Biome.DESERT -> SkyPalette(
                skyTop = 0xFF2A1E4B.toInt(), skyUpper = 0xFF6D3B64.toInt(),
                skyMid = 0xFFDB6C4F.toInt(), skyLow = 0xFFF8C76C.toInt(),
                haze = 0x66FFD9A0, sun = 0xFFFFE2A0.toInt(),
                cloudLight = 0xFFFFE9D2.toInt(), cloudShade = 0xFFB47C6E.toInt(),
                ridgeFar = 0xFFD89C88.toInt(), ridgeMid = 0xFFB06A63.toInt(),
                ridgeNear = 0xFF7C4447.toInt(), gradeTop = 0x2AFFB070, gradeBottom = 0x2A2A1436
            )
            Biome.SNOW -> SkyPalette(
                skyTop = 0xFF0B1F35.toInt(), skyUpper = 0xFF2A4F70.toInt(),
                skyMid = 0xFF6F9DBC.toInt(), skyLow = 0xFFDCEBF5.toInt(),
                haze = 0x55E8F5FF, sun = 0xFFFEF7E6.toInt(),
                cloudLight = 0xFFFFFFFF.toInt(), cloudShade = 0xFFA9BECF.toInt(),
                ridgeFar = 0xFFBDD5E3.toInt(), ridgeMid = 0xFF8FADBC.toInt(),
                ridgeNear = 0xFF5E7888.toInt(), gradeTop = 0x1FE8F6FF, gradeBottom = 0x3306121F
            )
            Biome.FOREST -> SkyPalette(
                skyTop = 0xFF0D2620.toInt(), skyUpper = 0xFF204B3A.toInt(),
                skyMid = 0xFF6B9B72.toInt(), skyLow = 0xFFC9DEA4.toInt(),
                haze = 0x557FB78A, sun = 0xFFF4F7C9.toInt(),
                cloudLight = 0xFFEFF5E3.toInt(), cloudShade = 0xFF9AAE9E.toInt(),
                ridgeFar = 0xFF7FA08C.toInt(), ridgeMid = 0xFF547764.toInt(),
                ridgeNear = 0xFF2F4B3D.toInt(), gradeTop = 0x224F8A5A, gradeBottom = 0x33101E18
            )
            Biome.CANYON -> SkyPalette(
                skyTop = 0xFF2D1B2E.toInt(), skyUpper = 0xFF6B3345.toInt(),
                skyMid = 0xFFC26A50.toInt(), skyLow = 0xFFF3B978.toInt(),
                haze = 0x66F5C294, sun = 0xFFFFD79C.toInt(),
                cloudLight = 0xFFFFDCC0.toInt(), cloudShade = 0xFFA86E62.toInt(),
                ridgeFar = 0xFFC08978.toInt(), ridgeMid = 0xFF925B4E.toInt(),
                ridgeNear = 0xFF5C3330.toInt(), gradeTop = 0x2AFFA36A, gradeBottom = 0x3324121C
            )
            Biome.COAST -> SkyPalette(
                skyTop = 0xFF0D3F66.toInt(), skyUpper = 0xFF2E7EAE.toInt(),
                skyMid = 0xFF7CCBE3.toInt(), skyLow = 0xFFFDEBC8.toInt(),
                haze = 0x66E6F6FF, sun = 0xFFFFF7D8.toInt(),
                cloudLight = 0xFFFFFFFF.toInt(), cloudShade = 0xFFA8C5D2.toInt(),
                ridgeFar = 0xFF9ACBD8.toInt(), ridgeMid = 0xFF619EAB.toInt(),
                ridgeNear = 0xFF2D6B78.toInt(), gradeTop = 0x22D6F2FF, gradeBottom = 0x22124A62
            )
            Biome.VOLCANO -> SkyPalette(
                skyTop = 0xFF120A10.toInt(), skyUpper = 0xFF35121C.toInt(),
                skyMid = 0xFF8A2E2A.toInt(), skyLow = 0xFFD96B38.toInt(),
                haze = 0x55E08A5A, sun = 0xFFFF9C5C.toInt(),
                cloudLight = 0xFFB08A82.toInt(), cloudShade = 0xFF5E4442.toInt(),
                ridgeFar = 0xFF7A5550.toInt(), ridgeMid = 0xFF4A3234.toInt(),
                ridgeNear = 0xFF241B1D.toInt(), gradeTop = 0x33FF7A3C, gradeBottom = 0x440C0709
            )
            Biome.NEON -> SkyPalette(
                skyTop = 0xFF050716.toInt(), skyUpper = 0xFF170B35.toInt(),
                skyMid = 0xFF431C6E.toInt(), skyLow = 0xFF9A3A9E.toInt(),
                haze = 0x558A5CFF, sun = 0xFF9BE7FF.toInt(),
                cloudLight = 0xFFC7A9FF.toInt(), cloudShade = 0xFF4B3A78.toInt(),
                ridgeFar = 0xFF544787.toInt(), ridgeMid = 0xFF342A5E.toInt(),
                ridgeNear = 0xFF1B1638.toInt(), gradeTop = 0x3331E6FF, gradeBottom = 0x44120A26
            )
        }
        return when (dayPhase) {
            DayPhase.NOON -> base
            DayPhase.DAWN -> base.copy(
                skyTop = mix(base.skyTop, 0xFF4C4A78.toInt(), 0.25f),
                skyMid = mix(base.skyMid, 0xFFFFB08A.toInt(), 0.28f),
                skyLow = mix(base.skyLow, 0xFFFFE0B0.toInt(), 0.32f),
                sun = mix(base.sun, 0xFFFFD0A0.toInt(), 0.35f)
            )
            DayPhase.DUSK -> base.copy(
                skyTop = mix(base.skyTop, 0xFF3B1E3A.toInt(), 0.32f),
                skyMid = mix(base.skyMid, 0xFFE76F51.toInt(), 0.34f),
                skyLow = mix(base.skyLow, 0xFFFFB45E.toInt(), 0.40f),
                sun = mix(base.sun, 0xFFFFB160.toInt(), 0.40f)
            )
            DayPhase.NIGHT -> base.copy(
                skyTop = darken(base.skyTop, 0.36f),
                skyUpper = darken(base.skyUpper, 0.34f),
                skyMid = darken(base.skyMid, 0.46f),
                skyLow = darken(base.skyLow, 0.52f),
                haze = mix(base.haze, 0x55102040, 0.55f),
                sun = mix(base.sun, 0xFFCAE6FF.toInt(), 0.45f),
                cloudLight = darken(base.cloudLight, 0.36f),
                cloudShade = darken(base.cloudShade, 0.40f),
                ridgeFar = darken(base.ridgeFar, 0.38f),
                ridgeMid = darken(base.ridgeMid, 0.42f),
                ridgeNear = darken(base.ridgeNear, 0.46f)
            )
        }
    }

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

    fun luminance(color: Int): Float {
        val r = ((color ushr 16) and 0xFF) / 255f
        val g = ((color ushr 8) and 0xFF) / 255f
        val b = (color and 0xFF) / 255f
        return r * 0.2126f + g * 0.7152f + b * 0.0722f
    }

    fun sunX(biome: Biome, width: Float, time: Float): Float {
        val base = 0.72f + (biome.ordinal % 4) * 0.025f
        return width * (base + sin(time * 0.009f) * 0.012f)
    }

    fun sunY(biome: Biome, height: Float, time: Float): Float {
        val base = 0.16f + (biome.ordinal % 3) * 0.038f
        return height * (base + sin(time * 0.007f + 1.2f) * 0.008f)
    }

    fun cloudColors(biome: Biome): Pair<Int, Int> {
        val p = palette(biome)
        return p.cloudLight to p.cloudShade
    }

    fun ridgeColor(palette: SkyPalette, layer: Int, layerCount: Int): Int {
        if (layerCount <= 1) return palette.ridgeNear
        val t = layer.toFloat() / (layerCount - 1).toFloat()
        return if (t < 0.5f) mix(palette.ridgeFar, palette.ridgeMid, t * 2f)
        else mix(palette.ridgeMid, palette.ridgeNear, (t - 0.5f) * 2f)
    }

    fun ridgeRim(palette: SkyPalette, layer: Int, layerCount: Int): Int {
        val near = (layer.toFloat() / (layerCount - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
        return lighten(palette.ridgeNear, 0.14f + near * 0.10f)
    }

    fun ambientAlpha(biome: Biome): Int = when (biome) {
        Biome.MEADOW -> 34
        Biome.DESERT -> 44
        Biome.SNOW -> 30
        Biome.FOREST -> 40
        Biome.CANYON -> 46
        Biome.COAST -> 36
        Biome.VOLCANO -> 50
        Biome.NEON -> 38
    }

    fun horizonFraction(biome: Biome): Float = when (biome) {
        Biome.MEADOW -> 0.56f
        Biome.DESERT -> 0.60f
        Biome.SNOW -> 0.54f
        Biome.FOREST -> 0.58f
        Biome.CANYON -> 0.62f
        Biome.COAST -> 0.57f
        Biome.VOLCANO -> 0.61f
        Biome.NEON -> 0.59f
    }
}
