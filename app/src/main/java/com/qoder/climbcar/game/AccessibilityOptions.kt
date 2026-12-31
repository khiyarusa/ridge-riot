package com.qoder.climbcar.game

import kotlin.math.abs

/** Color-vision simulation modes used by the accessibility palette filter. */
enum class ColorblindMode(val label: String, val labelEn: String) {
    OFF("عادی", "Off"),
    PROTANOPIA("قرمز کم‌رنگ", "Protanopia"),
    DEUTERANOPIA("سبز کم‌رنگ", "Deuteranopia"),
    TRITANOPIA("آبی کم‌رنگ", "Tritanopia")
}

/**
 * Accessibility options persisted in save v2. Kept Android-free so contrast,
 * palette filtering and hardware input math are unit-tested on the JVM.
 */
data class AccessibilityOptions(
    val colorblind: Int = 0,
    val highContrast: Boolean = false,
    val reducedMotion: Boolean = false,
    val leftHanded: Boolean = false,
    val largePedals: Boolean = false,
    val textScale: Int = 100
) {
    val colorblindMode: ColorblindMode
        get() = ColorblindMode.values()[colorblind.coerceIn(0, ColorblindMode.values().lastIndex)]
    val normalizedTextScale: Float get() = textScale.coerceIn(80, 140) / 100f
}

object AccessibilityFilter {
    private fun clamp(v: Int): Int = v.coerceIn(0, 255)

    /** Daltonization-inspired channel remap; keeps luminance readable. */
    fun adjustColor(color: Int, mode: Int): Int {
        if (mode <= 0) return color
        val a = (color ushr 24) and 0xFF
        val r = (color ushr 16) and 0xFF
        val g = (color ushr 8) and 0xFF
        val b = color and 0xFF
        val (nr, ng, nb) = when (mode) {
            1 -> Triple((r * 0.30f + g * 0.45f + b * 0.25f).toInt(), (g * 0.62f + b * 0.20f + r * 0.10f).toInt(), (b * 0.90f + r * 0.10f).toInt())
            2 -> Triple((r * 0.80f + g * 0.18f + b * 0.02f).toInt(), (r * 0.25f + g * 0.42f + b * 0.33f).toInt(), (b * 0.85f + g * 0.15f).toInt())
            else -> Triple((r * 0.92f + g * 0.08f).toInt(), (g * 0.72f + b * 0.20f + r * 0.08f).toInt(), (b * 0.55f + r * 0.25f + g * 0.20f).toInt())
        }
        return (a shl 24) or (clamp(nr) shl 16) or (clamp(ng) shl 8) or clamp(nb)
    }

    /** WCAG relative luminance (0..1) for contrast tests. */
    fun luminance(color: Int): Float {
        fun lin(c: Int): Float {
            val s = c / 255f
            return if (s <= 0.03928f) s / 12.92f else Math.pow(((s + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
        }
        val r = lin((color ushr 16) and 0xFF)
        val g = lin((color ushr 8) and 0xFF)
        val b = lin(color and 0xFF)
        return 0.2126f * r + 0.7152f * g + 0.0722f * b
    }

    fun contrastRatio(a: Int, b: Int): Float {
        val la = luminance(a)
        val lb = luminance(b)
        val hi = maxOf(la, lb)
        val lo = minOf(la, lb)
        return (hi + 0.05f) / (lo + 0.05f)
    }

    /** High-contrast palette: near-black glass + pure white ink/borders. */
    fun highContrastGlass(base: Int): Int =
        if (contrastRatio(base, 0xFFFFFFFF.toInt()) >= 4.5f) base else 0xFF05090D.toInt()

    fun highContrastInk(base: Int): Int =
        if (contrastRatio(base, 0xFF05090D.toInt()) >= 4.5f) base else 0xFFFFFFFF.toInt()

    /** 4x5 Android ColorMatrix rows for full-screen colorblind filters. */
    fun colorMatrix(mode: Int): FloatArray = when (mode) {
        1 -> floatArrayOf(
            0.567f, 0.433f, 0f, 0f, 0f,
            0.558f, 0.442f, 0f, 0f, 0f,
            0f, 0.242f, 0.758f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        2 -> floatArrayOf(
            0.625f, 0.375f, 0f, 0f, 0f,
            0.700f, 0.300f, 0f, 0f, 0f,
            0f, 0.300f, 0.700f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        3 -> floatArrayOf(
            0.950f, 0.050f, 0f, 0f, 0f,
            0f, 0.433f, 0.567f, 0f, 0f,
            0f, 0.475f, 0.525f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        else -> floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    }
}

/** Pure hardware input mapping for gamepad triggers/stick and keyboard. */
object HardwareInput {
    /** Android AXIS_Y is -1 at the top of the stick; invert for throttle. */
    fun gasFromAxis(raw: Float): Float = (-raw).coerceIn(0f, 1f)

    fun brakeFromAxis(raw: Float): Float = raw.coerceIn(0f, 1f)

    fun triggerToPedal(raw: Float): Float = raw.coerceIn(0f, 1f)

    /** Dead zone for analogue sticks so a resting pad never creeps. */
    fun applyDeadZone(value: Float, deadZone: Float = 0.12f): Float {
        if (abs(value) <= deadZone) return 0f
        val sign = if (value < 0f) -1f else 1f
        return sign * ((abs(value) - deadZone) / (1f - deadZone)).coerceIn(0f, 1f)
    }
}
