package com.qoder.climbcar.game

/**
 * Garage entry.  The three cars share the same chassis but differ in engine punch,
 * grip and paint job.  Prices are paid with coins collected on the track.
 */
enum class CarProfile(
    val id: String,
    val label: String,
    val price: Int,
    val engineScale: Float,
    val gripScale: Float,
    val bodyLight: Int,
    val body: Int,
    val bodyDark: Int,
    val bodyShadow: Int,
    val roof: Int,
    val accent: Int,
    val helmet: Int,
    val luggage: Int
) {
    CORAL(
        id = "coral",
        label = "مرجانی",
        price = 0,
        engineScale = 1f,
        gripScale = 1f,
        bodyLight = 0xFFFFB183.toInt(),
        body = 0xFFFF7043.toInt(),
        bodyDark = 0xFFD84315.toInt(),
        bodyShadow = 0xFFB8390F.toInt(),
        roof = 0xFFF1DFC2.toInt(),
        accent = 0xFF2AA198.toInt(),
        helmet = 0xFF2AA198.toInt(),
        luggage = 0xFF2F8F86.toInt()
    ),

    MINT(
        id = "mint",
        label = "نعنایی",
        price = 15,
        engineScale = 0.93f,
        gripScale = 1.14f,
        bodyLight = 0xFFA8F0CE.toInt(),
        body = 0xFF2BB673.toInt(),
        bodyDark = 0xFF0F7B54.toInt(),
        bodyShadow = 0xFF0A5C3F.toInt(),
        roof = 0xFFF6F1E1.toInt(),
        accent = 0xFFFF7A59.toInt(),
        helmet = 0xFFFF7A59.toInt(),
        luggage = 0xFFD9542F.toInt()
    ),

    MIDNIGHT(
        id = "midnight",
        label = "نیمه‌شب",
        price = 40,
        engineScale = 1.16f,
        gripScale = 0.94f,
        bodyLight = 0xFF8A9BF0.toInt(),
        body = 0xFF3949AB.toInt(),
        bodyDark = 0xFF1A237E.toInt(),
        bodyShadow = 0xFF121858.toInt(),
        roof = 0xFFFFD54F.toInt(),
        accent = 0xFFFFC107.toInt(),
        helmet = 0xFFFFC107.toInt(),
        luggage = 0xFFC58A00.toInt()
    ),

    SAND(
        id = "sand",
        label = "شن‌نشین",
        price = 70,
        engineScale = 1.08f,
        gripScale = 1.06f,
        bodyLight = 0xFFF4DCA6.toInt(),
        body = 0xFFD9A441.toInt(),
        bodyDark = 0xFFA9711F.toInt(),
        bodyShadow = 0xFF7A4E12.toInt(),
        roof = 0xFFF8F2E1.toInt(),
        accent = 0xFF2AA198.toInt(),
        helmet = 0xFF2AA198.toInt(),
        luggage = 0xFF2F8F86.toInt()
    ),

    GHOST(
        id = "ghost",
        label = "شبح",
        price = 120,
        engineScale = 1.28f,
        gripScale = 0.92f,
        bodyLight = 0xFFEDF3F8.toInt(),
        body = 0xFF9AA8B4.toInt(),
        bodyDark = 0xFF5C6B78.toInt(),
        bodyShadow = 0xFF3D4852.toInt(),
        roof = 0xFF1F2A35.toInt(),
        accent = 0xFF57D4FF.toInt(),
        helmet = 0xFF57D4FF.toInt(),
        luggage = 0xFF2A6F8A.toInt()
    );

    companion object {
        fun byId(id: String?): CarProfile = values().firstOrNull { it.id == id } ?: CORAL
    }
}
