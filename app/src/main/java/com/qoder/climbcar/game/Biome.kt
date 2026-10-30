package com.qoder.climbcar.game

enum class Decoration {
    TREE,
    CACTUS,
    PINE
}

enum class Weather {
    POLLEN,
    DUST,
    SNOW
}

/**
 * Visual + physical theme of a course.  Colours are plain Ints so the terrain and
 * game packages stay free of Android dependencies.
 */
enum class Biome(
    val id: String,
    val label: String,
    val unlockDistance: Float,
    val goalDistance: Float,
    val goalReward: Int,
    val grip: Float,
    val seedOffset: Int,
    val skyTop: Int,
    val skyMid: Int,
    val skyLow: Int,
    val soilTop: Int,
    val soilMid: Int,
    val soilLow: Int,
    val grassDark: Int,
    val grass: Int,
    val grassLight: Int,
    val ridgeFar: Int,
    val ridgeNear: Int,
    val sunColor: Int,
    val cloudColor: Int,
    val decoration: Decoration,
    val weather: Weather,
    val tagline: String
) {
    MEADOW(
        id = "meadow",
        label = "چمن",
        unlockDistance = 0f,
        goalDistance = 300f,
        goalReward = 25,
        grip = 1f,
        seedOffset = 0,
        skyTop = 0xFF275D87.toInt(),
        skyMid = 0xFF7EC0D9.toInt(),
        skyLow = 0xFFF8E2B0.toInt(),
        soilTop = 0xFF8A6848.toInt(),
        soilMid = 0xFF654A32.toInt(),
        soilLow = 0xFF3B2A20.toInt(),
        grassDark = 0xFF2F4C1E.toInt(),
        grass = 0xFF5E9A36.toInt(),
        grassLight = 0xFF8ACB56.toInt(),
        ridgeFar = 0xFF87AEBE.toInt(),
        ridgeNear = 0xFF5F8C7D.toInt(),
        sunColor = 0xFFFFF6CC.toInt(),
        cloudColor = 0xCCFFFFFF.toInt(),
        decoration = Decoration.TREE,
        weather = Weather.POLLEN,
        tagline = "خاک نرم، تپه‌های شیطون"
    ),

    DESERT(
        id = "desert",
        label = "کویر",
        unlockDistance = 120f,
        goalDistance = 450f,
        goalReward = 40,
        grip = 0.95f,
        seedOffset = 101,
        skyTop = 0xFF3B2B63.toInt(),
        skyMid = 0xFFE76F51.toInt(),
        skyLow = 0xFFFFD166.toInt(),
        soilTop = 0xFFD9A066.toInt(),
        soilMid = 0xFFB5794B.toInt(),
        soilLow = 0xFF6B4A2F.toInt(),
        grassDark = 0xFF8A6A3A.toInt(),
        grass = 0xFFC9A15B.toInt(),
        grassLight = 0xFFE8C98A.toInt(),
        ridgeFar = 0xFFC98B7A.toInt(),
        ridgeNear = 0xFFA45E5A.toInt(),
        sunColor = 0xFFFFE29A.toInt(),
        cloudColor = 0x99FFE8D6.toInt(),
        decoration = Decoration.CACTUS,
        weather = Weather.DUST,
        tagline = "گرم و خشک، رمپ‌های کثیف"
    ),

    SNOW(
        id = "snow",
        label = "برف",
        unlockDistance = 350f,
        goalDistance = 600f,
        goalReward = 60,
        grip = 0.82f,
        seedOffset = 202,
        skyTop = 0xFF1E3A5F.toInt(),
        skyMid = 0xFF6A9EC4.toInt(),
        skyLow = 0xFFDCEBF5.toInt(),
        soilTop = 0xFF6B7C8C.toInt(),
        soilMid = 0xFF4A5A6A.toInt(),
        soilLow = 0xFF2E3B47.toInt(),
        grassDark = 0xFF5B7A8C.toInt(),
        grass = 0xFFDCEBF5.toInt(),
        grassLight = 0xFFFFFFFF.toInt(),
        ridgeFar = 0xFFA9C4D6.toInt(),
        ridgeNear = 0xFF7B9AAF.toInt(),
        sunColor = 0xFFFFF9E6.toInt(),
        cloudColor = 0xE6FFFFFF.toInt(),
        decoration = Decoration.PINE,
        weather = Weather.SNOW,
        tagline = "لیز و خائن، ترمز یادت نره"
    )
}
