package com.qoder.climbcar.game

/** Driven axle layout; affects which wheels can put engine torque on the ground. */
enum class Drivetrain(val label: String) {
    FWD("FWD"),
    RWD("RWD"),
    AWD("AWD")
}

/** Tyre compound: a small, readable trade-off per surface rather than a flat buff. */
enum class TireType(val label: String) {
    ALL_TERRAIN("All-terrain"),
    SPORT("Sport"),
    OFFROAD("Off-road");

    fun gripFactor(surface: SurfaceKind): Float = when (this) {
        ALL_TERRAIN -> 1f
        SPORT -> when (surface) {
            SurfaceKind.BRIDGE, SurfaceKind.GROUND, SurfaceKind.ROCK -> 1.05f
            SurfaceKind.GRASS -> 1.02f
            SurfaceKind.DIRT -> 0.92f
            SurfaceKind.ICE -> 0.72f
            SurfaceKind.WATER, SurfaceKind.MUD -> 0.88f
            SurfaceKind.SAND -> 0.84f
        }
        OFFROAD -> when (surface) {
            SurfaceKind.MUD, SurfaceKind.WATER, SurfaceKind.SAND -> 1.15f
            SurfaceKind.GRASS -> 1.08f
            SurfaceKind.DIRT -> 1.06f
            SurfaceKind.ICE -> 0.95f
            SurfaceKind.BRIDGE, SurfaceKind.ROCK -> 0.94f
            SurfaceKind.GROUND -> 1f
        }
    }
}

/**
 * Garage entry. Each profile carries its own chassis physics (mass, inertia, axle
 * spacing, drivetrain, suspension and tyre compound) in addition to engine punch
 * and paint. Prices are paid with coins collected on the track.
 */
enum class CarProfile(
    val id: String,
    val label: String,
    val price: Int,
    val engineScale: Float,
    val gripScale: Float,
    val mass: Float,
    val inertia: Float,
    val frontAxle: Float,
    val rearAxle: Float,
    val drivetrain: Drivetrain,
    val frontDriveShare: Float,
    val suspensionScale: Float,
    val dragScale: Float,
    val tireType: TireType,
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
        mass = 130f,
        inertia = 58f,
        frontAxle = 0.72f,
        rearAxle = 0.72f,
        drivetrain = Drivetrain.AWD,
        frontDriveShare = 0.36f,
        suspensionScale = 1f,
        dragScale = 1f,
        tireType = TireType.ALL_TERRAIN,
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
        mass = 116f,
        inertia = 49f,
        frontAxle = 0.69f,
        rearAxle = 0.69f,
        drivetrain = Drivetrain.FWD,
        frontDriveShare = 0.88f,
        suspensionScale = 0.95f,
        dragScale = 0.92f,
        tireType = TireType.SPORT,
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
        mass = 144f,
        inertia = 66f,
        frontAxle = 0.75f,
        rearAxle = 0.76f,
        drivetrain = Drivetrain.RWD,
        frontDriveShare = 0.08f,
        suspensionScale = 1.12f,
        dragScale = 0.86f,
        tireType = TireType.SPORT,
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
        mass = 138f,
        inertia = 61f,
        frontAxle = 0.74f,
        rearAxle = 0.74f,
        drivetrain = Drivetrain.AWD,
        frontDriveShare = 0.44f,
        suspensionScale = 1.18f,
        dragScale = 1.08f,
        tireType = TireType.OFFROAD,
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
        mass = 124f,
        inertia = 52f,
        frontAxle = 0.80f,
        rearAxle = 0.78f,
        drivetrain = Drivetrain.RWD,
        frontDriveShare = 0.05f,
        suspensionScale = 1.24f,
        dragScale = 0.78f,
        tireType = TireType.SPORT,
        bodyLight = 0xFFEDF3F8.toInt(),
        body = 0xFF9AA8B4.toInt(),
        bodyDark = 0xFF5C6B78.toInt(),
        bodyShadow = 0xFF3D4852.toInt(),
        roof = 0xFF1F2A35.toInt(),
        accent = 0xFF57D4FF.toInt(),
        helmet = 0xFF57D4FF.toInt(),
        luggage = 0xFF2A6F8A.toInt()
    );

    val rearDriveShare: Float get() = 1f - frontDriveShare

    companion object {
        fun byId(id: String?): CarProfile = values().firstOrNull { it.id == id } ?: CORAL
    }
}
