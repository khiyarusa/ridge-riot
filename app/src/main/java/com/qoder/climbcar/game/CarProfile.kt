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

/** Visual chassis family used by CarArtist to draw distinct silhouettes. */
enum class CarSilhouette(val label: String) {
    HATCH("هاچ‌بک"),
    CITY("شهری"),
    COUPE("کوپه"),
    SANDRAIL("شن‌رو"),
    GHOST("شبح"),
    PICKUP("وانت"),
    JEEP("جیپ"),
    BUGGY("باگی"),
    MONSTER("هیولا"),
    RALLY("رالی"),
    SNOW("برف‌رو"),
    MOON("ماه‌نورد")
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
    val luggage: Int,
    val silhouette: CarSilhouette = CarSilhouette.HATCH,
    val wheelVisualScale: Float = 1f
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
        luggage = 0xFF2F8F86.toInt(),
        silhouette = CarSilhouette.HATCH,
        wheelVisualScale = 1f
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
        luggage = 0xFFD9542F.toInt(),
        silhouette = CarSilhouette.CITY,
        wheelVisualScale = 0.98f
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
        luggage = 0xFFC58A00.toInt(),
        silhouette = CarSilhouette.COUPE,
        wheelVisualScale = 1.02f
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
        luggage = 0xFF2F8F86.toInt(),
        silhouette = CarSilhouette.SANDRAIL,
        wheelVisualScale = 1.08f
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
        luggage = 0xFF2A6F8A.toInt(),
        silhouette = CarSilhouette.GHOST,
        wheelVisualScale = 1.0f
    ),

    PICKUP(
        id = "pickup", label = "وانت", price = 160,
        engineScale = 1.04f, gripScale = 1.04f, mass = 156f, inertia = 74f,
        frontAxle = 0.78f, rearAxle = 0.86f, drivetrain = Drivetrain.RWD, frontDriveShare = 0.10f,
        suspensionScale = 1.10f, dragScale = 1.12f, tireType = TireType.ALL_TERRAIN,
        bodyLight = 0xFFB7D9C4.toInt(), body = 0xFF3D8B6E.toInt(), bodyDark = 0xFF1E5A45.toInt(),
        bodyShadow = 0xFF123D2F.toInt(), roof = 0xFFEDE4CE.toInt(), accent = 0xFFF6C453.toInt(),
        helmet = 0xFFF6C453.toInt(), luggage = 0xFFB37B2C.toInt(),
        silhouette = CarSilhouette.PICKUP, wheelVisualScale = 1.05f
    ),

    JEEP(
        id = "jeep", label = "جیپ", price = 200,
        engineScale = 1.08f, gripScale = 1.12f, mass = 148f, inertia = 68f,
        frontAxle = 0.84f, rearAxle = 0.84f, drivetrain = Drivetrain.AWD, frontDriveShare = 0.42f,
        suspensionScale = 1.30f, dragScale = 1.18f, tireType = TireType.OFFROAD,
        bodyLight = 0xFFB9D48B.toInt(), body = 0xFF5B8F2E.toInt(), bodyDark = 0xFF365E18.toInt(),
        bodyShadow = 0xFF203D0D.toInt(), roof = 0xFFD9D2BC.toInt(), accent = 0xFFFFB300.toInt(),
        helmet = 0xFFFFB300.toInt(), luggage = 0xFF8A6A1A.toInt(),
        silhouette = CarSilhouette.JEEP, wheelVisualScale = 1.12f
    ),

    BUGGY(
        id = "buggy", label = "باگی", price = 240,
        engineScale = 1.14f, gripScale = 1.08f, mass = 104f, inertia = 40f,
        frontAxle = 0.78f, rearAxle = 0.82f, drivetrain = Drivetrain.RWD, frontDriveShare = 0.06f,
        suspensionScale = 1.34f, dragScale = 0.92f, tireType = TireType.OFFROAD,
        bodyLight = 0xFFFFE08A.toInt(), body = 0xFFFFA000.toInt(), bodyDark = 0xFFC67100.toInt(),
        bodyShadow = 0xFF7A4300.toInt(), roof = 0xFF2B2F33.toInt(), accent = 0xFFFF5252.toInt(),
        helmet = 0xFFFF5252.toInt(), luggage = 0xFFB33A3A.toInt(),
        silhouette = CarSilhouette.BUGGY, wheelVisualScale = 1.16f
    ),

    MONSTER(
        id = "monster", label = "هیولا", price = 290,
        engineScale = 1.20f, gripScale = 1.16f, mass = 210f, inertia = 112f,
        frontAxle = 0.92f, rearAxle = 0.92f, drivetrain = Drivetrain.AWD, frontDriveShare = 0.46f,
        suspensionScale = 1.55f, dragScale = 1.32f, tireType = TireType.OFFROAD,
        bodyLight = 0xFFFFB0A0.toInt(), body = 0xFFE53935.toInt(), bodyDark = 0xFF9E1B18.toInt(),
        bodyShadow = 0xFF67100E.toInt(), roof = 0xFFECEFF1.toInt(), accent = 0xFFB0BEC5.toInt(),
        helmet = 0xFFB0BEC5.toInt(), luggage = 0xFF78909C.toInt(),
        silhouette = CarSilhouette.MONSTER, wheelVisualScale = 1.38f
    ),

    RALLY(
        id = "rally", label = "رالی", price = 340,
        engineScale = 1.24f, gripScale = 1.10f, mass = 122f, inertia = 50f,
        frontAxle = 0.80f, rearAxle = 0.78f, drivetrain = Drivetrain.AWD, frontDriveShare = 0.44f,
        suspensionScale = 1.18f, dragScale = 0.84f, tireType = TireType.SPORT,
        bodyLight = 0xFFD6E8FF.toInt(), body = 0xFF1E88E5.toInt(), bodyDark = 0xFF0D47A1.toInt(),
        bodyShadow = 0xFF062B63.toInt(), roof = 0xFFF5F5F5.toInt(), accent = 0xFFE53935.toInt(),
        helmet = 0xFFE53935.toInt(), luggage = 0xFF9E1B18.toInt(),
        silhouette = CarSilhouette.RALLY, wheelVisualScale = 1.04f
    ),

    SNOWMOBILE(
        id = "snowmobile", label = "برف‌رو", price = 440,
        engineScale = 1.18f, gripScale = 1.18f, mass = 118f, inertia = 48f,
        frontAxle = 0.86f, rearAxle = 0.72f, drivetrain = Drivetrain.RWD, frontDriveShare = 0.04f,
        suspensionScale = 1.22f, dragScale = 0.98f, tireType = TireType.OFFROAD,
        bodyLight = 0xFFD8ECFA.toInt(), body = 0xFF4FA3D1.toInt(), bodyDark = 0xFF1F6A94.toInt(),
        bodyShadow = 0xFF11405C.toInt(), roof = 0xFF181C20.toInt(), accent = 0xFF7CFFB2.toInt(),
        helmet = 0xFF7CFFB2.toInt(), luggage = 0xFF3D8A64.toInt(),
        silhouette = CarSilhouette.SNOW, wheelVisualScale = 1.06f
    ),

    MOONBUGGY(
        id = "moonbuggy", label = "ماه‌نورد", price = 520,
        engineScale = 1.30f, gripScale = 0.98f, mass = 96f, inertia = 38f,
        frontAxle = 0.88f, rearAxle = 0.88f, drivetrain = Drivetrain.AWD, frontDriveShare = 0.40f,
        suspensionScale = 1.48f, dragScale = 0.76f, tireType = TireType.OFFROAD,
        bodyLight = 0xFFF0F4F8.toInt(), body = 0xFFCFD8DC.toInt(), bodyDark = 0xFF90A4AE.toInt(),
        bodyShadow = 0xFF546E7A.toInt(), roof = 0xFF263238.toInt(), accent = 0xFF7C4DFF.toInt(),
        helmet = 0xFF7C4DFF.toInt(), luggage = 0xFF512DA8.toInt(),
        silhouette = CarSilhouette.MOON, wheelVisualScale = 1.30f
    );

    val rearDriveShare: Float get() = 1f - frontDriveShare

    companion object {
        fun byId(id: String?): CarProfile = values().firstOrNull { it.id == id } ?: CORAL
    }
}
