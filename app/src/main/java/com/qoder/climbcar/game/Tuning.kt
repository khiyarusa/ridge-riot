package com.qoder.climbcar.game

/** Garage upgrade lines. Levels are 0..10 and persist in save v2 under `upgrades`. */
enum class UpgradePart(val id: String, val label: String, val maxLevel: Int = 10) {
    ENGINE("engine", "موتور"),
    GEARBOX("gearbox", "گیربکس"),
    TIRES("tires", "تایر"),
    SUSPENSION("suspension", "تعلیق"),
    AERO("aero", "آیرو / وزن"),
    FUEL("fuel", "باک سوخت");

    fun costFor(level: Int): Int {
        val l = level.coerceIn(0, maxLevel)
        val base = when (this) {
            ENGINE -> 14
            GEARBOX -> 12
            TIRES -> 12
            SUSPENSION -> 13
            AERO -> 16
            FUEL -> 10
        }
        return base + base * l * 3 / 4
    }

    fun labelEn(): String = when (this) {
        ENGINE -> "Engine"
        GEARBOX -> "Gearbox"
        TIRES -> "Tyres"
        SUSPENSION -> "Suspension"
        AERO -> "Aero / weight"
        FUEL -> "Fuel tank"
    }

    companion object {
        fun byId(id: String?): UpgradePart? = values().firstOrNull { it.id == id }
    }
}

/**
 * Effective per-car tuning derived from upgrade levels. Pure data so it can be
 * applied identically by gameplay physics, fuel logic and garage stats.
 * Six persistent lines (the five core 10-level lines plus the fuel tank) keep
 * v11 fuel parity while meeting the 5x10 tuning target.
 */
data class Tuning(
    val engine: Int = 0,
    val gearbox: Int = 0,
    val tires: Int = 0,
    val suspension: Int = 0,
    val aero: Int = 0,
    val fuel: Int = 0
) {
    val engineScale: Float get() = 1f + engine.coerceIn(0, 10) * 0.065f
    val gearboxScale: Float get() = 1f + gearbox.coerceIn(0, 10) * 0.030f
    val gripScale: Float get() = 1f + tires.coerceIn(0, 10) * 0.055f
    val suspensionScale: Float get() = 1f + suspension.coerceIn(0, 10) * 0.070f
    val aeroScale: Float get() = 1f + aero.coerceIn(0, 10) * 0.032f
    val fuelCapacity: Float get() = 100f * (1f + fuel.coerceIn(0, 10) * 0.12f)
    val fuelBurn: Float get() = (1f - fuel.coerceIn(0, 10) * 0.070f).coerceAtLeast(0.30f)

    /** Measured stat-bar summaries used by the garage and matrix tests. */
    val powerStat: Float get() = engineScale * gearboxScale
    val offroadStat: Float get() = gripScale
    val stabilityStat: Float get() = suspensionScale * aeroScale
    val rangeStat: Float get() = fuelCapacity / fuelBurn

    fun level(part: UpgradePart): Int = when (part) {
        UpgradePart.ENGINE -> engine
        UpgradePart.GEARBOX -> gearbox
        UpgradePart.TIRES -> tires
        UpgradePart.SUSPENSION -> suspension
        UpgradePart.AERO -> aero
        UpgradePart.FUEL -> fuel
    }

    fun with(part: UpgradePart, level: Int): Tuning {
        val v = level.coerceIn(0, part.maxLevel)
        return when (part) {
            UpgradePart.ENGINE -> copy(engine = v)
            UpgradePart.GEARBOX -> copy(gearbox = v)
            UpgradePart.TIRES -> copy(tires = v)
            UpgradePart.SUSPENSION -> copy(suspension = v)
            UpgradePart.AERO -> copy(aero = v)
            UpgradePart.FUEL -> copy(fuel = v)
        }
    }

    companion object {
        fun from(levels: Map<UpgradePart, Int>): Tuning = Tuning(
            engine = levels[UpgradePart.ENGINE] ?: 0,
            gearbox = levels[UpgradePart.GEARBOX] ?: 0,
            tires = levels[UpgradePart.TIRES] ?: 0,
            suspension = levels[UpgradePart.SUSPENSION] ?: 0,
            aero = levels[UpgradePart.AERO] ?: 0,
            fuel = levels[UpgradePart.FUEL] ?: 0
        )
    }
}
