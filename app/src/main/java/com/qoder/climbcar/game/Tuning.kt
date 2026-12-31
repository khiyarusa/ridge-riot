package com.qoder.climbcar.game

/** Garage upgrade lines. Levels are 0..4 and persist in save v2 under `upgrades`. */
enum class UpgradePart(val id: String, val label: String, val maxLevel: Int = 4) {
    ENGINE("engine", "موتور"),
    TIRES("tires", "تایر"),
    SUSPENSION("suspension", "تعلیق"),
    FUEL("fuel", "باک سوخت");

    fun costFor(level: Int): Int {
        val l = level.coerceIn(0, maxLevel)
        val base = when (this) {
            ENGINE -> 14
            TIRES -> 12
            SUSPENSION -> 13
            FUEL -> 10
        }
        return base * (l + 1)
    }

    companion object {
        fun byId(id: String?): UpgradePart? = values().firstOrNull { it.id == id }
    }
}

/**
 * Effective per-car tuning derived from upgrade levels. Pure data so it can be
 * applied identically by gameplay physics, fuel logic and garage stats.
 */
data class Tuning(
    val engine: Int = 0,
    val tires: Int = 0,
    val suspension: Int = 0,
    val fuel: Int = 0
) {
    val engineScale: Float get() = 1f + engine.coerceIn(0, 4) * 0.075f
    val gripScale: Float get() = 1f + tires.coerceIn(0, 4) * 0.055f
    val suspensionScale: Float get() = 1f + suspension.coerceIn(0, 4) * 0.07f
    val fuelCapacity: Float get() = 100f * (1f + fuel.coerceIn(0, 4) * 0.12f)
    val fuelBurn: Float get() = 1f - fuel.coerceIn(0, 4) * 0.07f

    fun level(part: UpgradePart): Int = when (part) {
        UpgradePart.ENGINE -> engine
        UpgradePart.TIRES -> tires
        UpgradePart.SUSPENSION -> suspension
        UpgradePart.FUEL -> fuel
    }

    companion object {
        fun from(levels: Map<UpgradePart, Int>): Tuning = Tuning(
            engine = levels[UpgradePart.ENGINE] ?: 0,
            tires = levels[UpgradePart.TIRES] ?: 0,
            suspension = levels[UpgradePart.SUSPENSION] ?: 0,
            fuel = levels[UpgradePart.FUEL] ?: 0
        )
    }
}
