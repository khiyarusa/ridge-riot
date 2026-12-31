package com.qoder.climbcar.render

/**
 * Graphics presets.  Every visual system reads these knobs instead of hard-coding
 * particle counts or sampling density, so the same build scales from a 2014 phone
 * to a 120 Hz flagship without a second art path.
 *
 * The class is deliberately free of Android imports so it can be unit tested.
 */
enum class QualityLevel(
    val id: Int,
    val label: String,
    val description: String,
    val particleScale: Float,
    val weatherScale: Float,
    val terrainStep: Float,
    val backdropLayers: Int,
    val propScale: Float,
    val detailScale: Float,
    val trackLimit: Int,
    val gradeStrength: Float,
    val shadows: Boolean,
    val extraEffects: Boolean,
    val targetFrameMs: Long
) {
    ULTRA_LIGHT(
        id = 4,
        label = "فوق‌سبک",
        description = "فوق‌سبک؛ ۲ لایه آسمان، بدون ذره و بدون سایه.",
        particleScale = 0.18f,
        weatherScale = 0.18f,
        terrainStep = 0.82f,
        backdropLayers = 2,
        propScale = 0.35f,
        detailScale = 0.30f,
        trackLimit = 0,
        gradeStrength = 0.18f,
        shadows = false,
        extraEffects = false,
        targetFrameMs = 25L
    ),
    LOW(
        id = 0,
        label = "سبک",
        description = "سبک؛ آسمان ۳ لایه، بدون رد لاستیک.",
        particleScale = 0.35f,
        weatherScale = 0.35f,
        terrainStep = 0.62f,
        backdropLayers = 3,
        propScale = 0.55f,
        detailScale = 0.45f,
        trackLimit = 0,
        gradeStrength = 0.32f,
        shadows = false,
        extraEffects = false,
        targetFrameMs = 21L
    ),
    BALANCED(
        id = 1,
        label = "متعادل",
        description = "۴ لایه آسمان، رد لاستیک و جزئیات متوسط.",
        particleScale = 0.7f,
        weatherScale = 0.7f,
        terrainStep = 0.48f,
        backdropLayers = 4,
        propScale = 0.85f,
        detailScale = 0.75f,
        trackLimit = 70,
        gradeStrength = 0.52f,
        shadows = true,
        extraEffects = true,
        targetFrameMs = 17L
    ),
    HIGH(
        id = 2,
        label = "بالا",
        description = "۵ لایه، سایه، رد لاستیک و جزئیات کامل.",
        particleScale = 1f,
        weatherScale = 1f,
        terrainStep = 0.35f,
        backdropLayers = 5,
        propScale = 1f,
        detailScale = 1f,
        trackLimit = 120,
        gradeStrength = 0.72f,
        shadows = true,
        extraEffects = true,
        targetFrameMs = 16L
    ),
    ULTRA(
        id = 3,
        label = "فوق‌العاده",
        description = "۶ لایه، ریزترین جزئیات و حداکثر افکت.",
        particleScale = 1.45f,
        weatherScale = 1.4f,
        terrainStep = 0.28f,
        backdropLayers = 6,
        propScale = 1.35f,
        detailScale = 1.4f,
        trackLimit = 180,
        gradeStrength = 0.88f,
        shadows = true,
        extraEffects = true,
        targetFrameMs = 16L
    );

    companion object {
        fun fromId(id: Int, fallback: QualityLevel = HIGH): QualityLevel =
            values().firstOrNull { it.id == id } ?: fallback

        /**
         * Sensible first launch preset.  Low-RAM flags and the heap ceiling are the
         * best cheap signals available without pulling in a device database.
         */
        /** 120 Hz display path: HIGH/ULTRA can request 8.3 ms frame budget. */
        fun supports120(level: QualityLevel, displayHz: Float): Boolean =
            displayHz >= 110f && level.targetFrameMs <= 16L

        fun autoDetect(
            isLowRamDevice: Boolean,
            maxMemoryMb: Int,
            smallestScreenPx: Int
        ): QualityLevel = when {
            maxMemoryMb in 1..96 || smallestScreenPx in 1..479 -> ULTRA_LIGHT
            isLowRamDevice || maxMemoryMb in 1..150 || smallestScreenPx in 1..719 -> LOW
            maxMemoryMb in 1..235 || smallestScreenPx in 1..1079 -> BALANCED
            smallestScreenPx >= 1080 -> HIGH
            else -> BALANCED
        }
    }
}
