package com.qoder.climbcar.game

/**
 * Stage 03 cosmetic catalog. Everything here is purely visual: paint, decals,
 * wheels, roof cargo, helmet and outfit never change the physics model.
 * Options are stored as small indices in save v2 so old saves stay valid.
 */
enum class DecalStyle(val label: String) {
    NONE("بدون طرح"),
    STRIPE("نوار مسابقه"),
    FLAMES("شعله"),
    CHEVRON("شطرنجی"),
    CAMO("استتار"),
    NUMBER("شماره")
}

enum class WheelStyle(val label: String) {
    FACTORY("کارخانه"),
    STEEL("فولادی"),
    RALLY("رالی"),
    GOLD("طلایی"),
    OFFROAD("آفرود"),
    NEON("نئون")
}

enum class RoofCargoStyle(val label: String) {
    NONE("خالی"),
    JERRY("قوطی سوخت"),
    SPARE("زاپاس"),
    ROOFBOX("جادونی"),
    LIGHTS("چراغ سقفی"),
    FLAG("پرچم")
}

enum class HelmetStyle(val label: String) {
    CLASSIC("کلاسیک"),
    STRIPE("خط‌دار"),
    VIPER("افعی"),
    GOLD("طلایی"),
    VISOR("ویزور")
}

enum class OutfitStyle(val label: String) {
    RALLY("رالی"),
    MECHANIC("مکانیک"),
    DESERT("کویری"),
    RACER("مسابقه‌ای")
}

/** Per-car cosmetic selection. Indices are clamped by [Cosmetics]. */
data class CarCosmetics(
    val paint: Int = 0,
    val roof: Int = 0,
    val accent: Int = 0,
    val decal: Int = 0,
    val wheel: Int = 0,
    val cargo: Int = 0
)

/** Per-driver cosmetic selection. */
data class DriverCosmetics(
    val helmet: Int = 0,
    val outfit: Int = 0,
    val title: Int = 0
)

object Cosmetics {
    val PAINT_COLOURS = intArrayOf(
        0, // 0 keeps the car's factory paint
        0xFFC62828.toInt(), // crimson
        0xFF1565C0.toInt(), // cobalt
        0xFF2E7D32.toInt(), // forest
        0xFFF9A825.toInt(), // sunburst
        0xFF6A1B9A.toInt(), // violet
        0xFFECEFF1.toInt(), // pearl
        0xFF263238.toInt()  // graphite
    )
    val ROOF_COLOURS = intArrayOf(
        0,
        0xFFF5F5F5.toInt(),
        0xFF212121.toInt(),
        0xFF8D6E63.toInt(),
        0xFFC62828.toInt()
    )
    val ACCENT_COLOURS = intArrayOf(
        0,
        0xFF26C6DA.toInt(),
        0xFFFF7043.toInt(),
        0xFFFFCA28.toInt(),
        0xFF7CFFB2.toInt(),
        0xFFE040FB.toInt()
    )
    val TITLES = arrayOf("تازه‌کار", "کوه‌پیما", "راننده", "افسانه", "دیوانه")

    fun clampPaint(v: Int): Int = v.coerceIn(0, PAINT_COLOURS.size - 1)
    fun clampRoof(v: Int): Int = v.coerceIn(0, ROOF_COLOURS.size - 1)
    fun clampAccent(v: Int): Int = v.coerceIn(0, ACCENT_COLOURS.size - 1)
    fun clampDecal(v: Int): Int = v.coerceIn(0, DecalStyle.values().size - 1)
    fun clampWheel(v: Int): Int = v.coerceIn(0, WheelStyle.values().size - 1)
    fun clampCargo(v: Int): Int = v.coerceIn(0, RoofCargoStyle.values().size - 1)
    fun clampHelmet(v: Int): Int = v.coerceIn(0, HelmetStyle.values().size - 1)
    fun clampOutfit(v: Int): Int = v.coerceIn(0, OutfitStyle.values().size - 1)
    fun clampTitle(v: Int): Int = v.coerceIn(0, TITLES.size - 1)

    fun normalized(c: CarCosmetics): CarCosmetics = CarCosmetics(
        paint = clampPaint(c.paint),
        roof = clampRoof(c.roof),
        accent = clampAccent(c.accent),
        decal = clampDecal(c.decal),
        wheel = clampWheel(c.wheel),
        cargo = clampCargo(c.cargo)
    )

    fun normalized(d: DriverCosmetics): DriverCosmetics = DriverCosmetics(
        helmet = clampHelmet(d.helmet),
        outfit = clampOutfit(d.outfit),
        title = clampTitle(d.title)
    )
}
