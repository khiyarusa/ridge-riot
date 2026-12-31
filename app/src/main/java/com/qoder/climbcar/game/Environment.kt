package com.qoder.climbcar.game

/** Time-of-day lighting/grip phase. Each run seed picks a deterministic phase. */
enum class DayPhase(val label: String, val labelEn: String, val ambientDarken: Float) {
    DAWN("سپیده", "Dawn", 0.10f),
    NOON("روز", "Noon", 0.0f),
    DUSK("غروب", "Dusk", 0.20f),
    NIGHT("شب", "Night", 0.46f)
}

/** Per-biome hazard class, surfaced on the biome card and HUD chip. */
enum class Hazard(val label: String, val labelEn: String) {
    NONE("بدون خطر", "Clear"),
    ICE("یخ لیز", "Black ice"),
    WATER("آب‌گذر", "Water crossing"),
    MUD("چاله گِل", "Mud pit"),
    ROCKFALL("ریزش سنگ", "Rockfall"),
    WIND("باد کناری", "Crosswind"),
    LAVA("خاکستر داغ", "Hot ash"),
    NEON("پیچ شهری", "City chicane")
}

/** Deterministic environment for a run, kept Android-free for JVM tests. */
data class BiomeEnvironment(
    val biome: Biome,
    val dayPhase: DayPhase,
    val weather: Weather,
    val gripMultiplier: Float,
    val visibility: Float,
    val ambientTrack: String,
    val windAccel: Float,
    val weatherSet: List<Weather>
) {
    val hazard: Hazard get() = biome.hazard
}

object WeatherSystem {
    fun dayPhaseFor(seed: Int, biome: Biome): DayPhase {
        // Newer/custom seeds cycle through all four phases; the hand-authored
        // stage 04 seeds keep each biome's hero lighting for the matrix shots.
        if (seed >= 3000) {
            val idx = kotlin.math.abs(seed + biome.ordinal) % DayPhase.values().size
            return DayPhase.values()[idx]
        }
        return biome.defaultPhase
    }

    fun weatherFor(seed: Int, biome: Biome): Weather {
        val alt = biome.weatherAlt
        if (alt != null && seed < 3000 && (kotlin.math.abs(seed) / 3) % 2 == 1) return alt
        if (seed >= 3000 && biome.weatherVariants.isNotEmpty()) {
            val idx = kotlin.math.abs(seed / 29) % biome.weatherVariants.size
            return biome.weatherVariants[idx]
        }
        return biome.weather
    }

    fun gripMultiplier(weather: Weather): Float = when (weather) {
        Weather.POLLEN -> 1f
        Weather.DUST -> 0.98f
        Weather.SNOW -> 0.94f
        Weather.RAIN -> 0.88f
        Weather.FOG -> 0.97f
        Weather.ASH -> 0.91f
        Weather.NEON -> 0.96f
    }

    fun visibility(weather: Weather): Float = when (weather) {
        Weather.POLLEN -> 1f
        Weather.DUST -> 0.82f
        Weather.SNOW -> 0.78f
        Weather.RAIN -> 0.76f
        Weather.FOG -> 0.62f
        Weather.ASH -> 0.68f
        Weather.NEON -> 0.86f
    }

    fun windAccel(hazard: Hazard, biome: Biome, time: Float): Float = when (hazard) {
        Hazard.WIND -> (0.35f + 0.30f * kotlin.math.sin(time * 0.7f + biome.ordinal)) *
            if (biome == Biome.COAST) 1f else 0.7f
        else -> 0f
    }

    fun environmentFor(
        seed: Int,
        biome: Biome,
        dayPhase: DayPhase? = null,
        weather: Weather? = null
    ): BiomeEnvironment {
        val phase = dayPhase ?: dayPhaseFor(seed, biome)
        val w = weather ?: weatherFor(seed, biome)
        val dayGrip = when (phase) {
            DayPhase.DAWN -> 0.97f
            DayPhase.NOON -> 1f
            DayPhase.DUSK -> 0.96f
            DayPhase.NIGHT -> 0.93f
        }
        return BiomeEnvironment(
            biome = biome,
            dayPhase = phase,
            weather = w,
            gripMultiplier = gripMultiplier(w) * dayGrip,
            visibility = visibility(w) * (1f - phase.ambientDarken * 0.45f),
            ambientTrack = biome.ambientTrack,
            windAccel = windAccel(biome.hazard, biome, 0f),
            weatherSet = (listOf(biome.weather) + biome.weatherVariants).distinct()
        )
    }
}

/** Five ladders/goals per biome, each paying coins and a star rating. */
data class BiomeGoal(val distance: Float, val reward: Int, val stars: Int, val id: String)

object BiomeGoalLadder {
    const val TIERS = 5
    fun forBiome(biome: Biome): List<BiomeGoal> = (1..TIERS).map { tier ->
        val distance = biome.goalDistance * (0.25f * tier)
        val reward = biome.goalReward * tier / 2
        BiomeGoal(
            distance = distance,
            reward = reward,
            stars = tier.coerceAtMost(3),
            id = "${biome.id}:t$tier"
        )
    }

    fun tierFor(biome: Biome, distance: Float): Int {
        val goals = forBiome(biome)
        return goals.count { distance >= it.distance }
    }
}
