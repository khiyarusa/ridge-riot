package com.qoder.climbcar

import android.content.Context
import com.qoder.climbcar.game.AchievementDef
import com.qoder.climbcar.game.Achievements
import com.qoder.climbcar.game.Biome
import com.qoder.climbcar.game.CarProfile
import com.qoder.climbcar.game.Daily
import com.qoder.climbcar.game.DailyChallenge
import com.qoder.climbcar.game.DailySnapshot
import com.qoder.climbcar.game.PlayerStats
import kotlin.math.max

/**
 * Tiny SharedPreferences wrapper.  The v1 keys are preserved so existing players
 * keep their record, coins and garage after the update.  New in v4: profile name,
 * graphics/control presets, lifetime counters, achievements and the daily run.
 */
class ProgressStore(context: Context) {

    private companion object {
        const val FILE = "climb_car"
        const val KEY_BEST = "best_distance"
        const val KEY_COINS = "coins"
        const val KEY_SOUND = "sound_enabled"
        const val KEY_HAPTICS = "haptics_enabled"
        const val KEY_BIOME = "selected_biome"
        const val KEY_CAR = "selected_car"
        const val KEY_OWNED = "owned_cars"
        const val KEY_GOALS = "completed_goals"
        const val KEY_TUTORIAL = "tutorial_seen"
        const val KEY_RUNS = "runs_played"
        const val KEY_DRIVER = "driver_name"
        const val KEY_QUALITY = "quality_level"
        const val KEY_SENSITIVITY = "control_sensitivity"

        const val KEY_TOTAL_DISTANCE = "total_distance"
        const val KEY_TOTAL_COINS = "total_coins_earned"
        const val KEY_TOTAL_AIR = "total_air_time"
        const val KEY_TOTAL_JUMPS = "total_jumps"
        const val KEY_TOTAL_FLIPS = "total_flips"
        const val KEY_TOTAL_CRASHES = "total_crashes"
        const val KEY_TOP_SPEED = "top_speed_record"

        const val KEY_ACHIEVEMENTS = "achievements_claimed"
        const val KEY_DAILY_DAY = "daily_day"
        const val KEY_DAILY_BEST = "daily_best"
        const val KEY_DAILY_CLAIMED = "daily_claimed"
    }

    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var bestDistance: Float
        get() = prefs.getFloat(KEY_BEST, 0f)
        set(value) {
            if (value > bestDistance) {
                prefs.edit().putFloat(KEY_BEST, value).apply()
            }
        }

    var coins: Int
        get() = prefs.getInt(KEY_COINS, 0)
        set(value) {
            prefs.edit().putInt(KEY_COINS, max(0, value)).apply()
        }

    var soundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SOUND, value).apply()
        }

    var hapticsEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTICS, true)
        set(value) {
            prefs.edit().putBoolean(KEY_HAPTICS, value).apply()
        }

    /** -1 means "pick automatically on first launch". */
    var qualityId: Int
        get() = prefs.getInt(KEY_QUALITY, -1)
        set(value) {
            prefs.edit().putInt(KEY_QUALITY, value).apply()
        }

    /** 0 soft, 1 normal, 2 sharp. */
    var sensitivityIndex: Int
        get() = prefs.getInt(KEY_SENSITIVITY, 1).coerceIn(0, 2)
        set(value) {
            prefs.edit().putInt(KEY_SENSITIVITY, value.coerceIn(0, 2)).apply()
        }

    var driverName: String
        get() = prefs.getString(KEY_DRIVER, null)?.takeIf { it.isNotBlank() } ?: "راننده بی‌نام"
        set(value) {
            val clean = value.trim().take(18).ifBlank { "راننده بی‌نام" }
            prefs.edit().putString(KEY_DRIVER, clean).apply()
        }

    var selectedBiome: Biome
        get() {
            val id = prefs.getString(KEY_BIOME, null)
            return Biome.values().firstOrNull { it.id == id } ?: Biome.MEADOW
        }
        set(value) {
            prefs.edit().putString(KEY_BIOME, value.id).apply()
        }

    var selectedCar: CarProfile
        get() {
            val id = prefs.getString(KEY_CAR, null)
            val profile = CarProfile.byId(id)
            return if (isCarOwned(profile.id)) profile else CarProfile.CORAL
        }
        set(value) {
            prefs.edit().putString(KEY_CAR, value.id).apply()
        }

    fun ownedCarIds(): Set<String> {
        val stored = prefs.getStringSet(KEY_OWNED, null) ?: emptySet()
        return if (stored.contains(CarProfile.CORAL.id)) {
            stored.toSet()
        } else {
            stored + CarProfile.CORAL.id
        }
    }

    fun isCarOwned(id: String): Boolean = id == CarProfile.CORAL.id || ownedCarIds().contains(id)

    fun addCoins(amount: Int) {
        if (amount <= 0) return
        val total = totalCoinsEarned + amount
        prefs.edit()
            .putInt(KEY_COINS, coins + amount)
            .putInt(KEY_TOTAL_COINS, total)
            .apply()
    }

    /** Returns true when the car was bought (and coins were deducted). */
    fun purchase(profile: CarProfile): Boolean {
        if (isCarOwned(profile.id)) return true
        val current = coins
        if (current < profile.price) return false
        val updated = ownedCarIds() + profile.id
        prefs.edit()
            .putInt(KEY_COINS, current - profile.price)
            .putStringSet(KEY_OWNED, updated)
            .apply()
        return true
    }

    fun isBiomeUnlocked(biome: Biome): Boolean = bestDistance >= biome.unlockDistance

    var tutorialSeen: Boolean
        get() = prefs.getBoolean(KEY_TUTORIAL, false)
        set(value) {
            prefs.edit().putBoolean(KEY_TUTORIAL, value).apply()
        }

    var runsPlayed: Int
        get() = prefs.getInt(KEY_RUNS, 0)
        private set(value) {
            prefs.edit().putInt(KEY_RUNS, value).apply()
        }

    fun recordRun() {
        runsPlayed = runsPlayed + 1
    }

    var totalDistance: Float
        get() = prefs.getFloat(KEY_TOTAL_DISTANCE, 0f)
        private set(value) {
            prefs.edit().putFloat(KEY_TOTAL_DISTANCE, value).apply()
        }

    var totalCoinsEarned: Int
        get() = prefs.getInt(KEY_TOTAL_COINS, 0)
        private set(value) {
            prefs.edit().putInt(KEY_TOTAL_COINS, value).apply()
        }

    var totalAirTime: Float
        get() = prefs.getFloat(KEY_TOTAL_AIR, 0f)
        private set(value) {
            prefs.edit().putFloat(KEY_TOTAL_AIR, value).apply()
        }

    var totalJumps: Int
        get() = prefs.getInt(KEY_TOTAL_JUMPS, 0)
        private set(value) {
            prefs.edit().putInt(KEY_TOTAL_JUMPS, value).apply()
        }

    var totalFlips: Int
        get() = prefs.getInt(KEY_TOTAL_FLIPS, 0)
        private set(value) {
            prefs.edit().putInt(KEY_TOTAL_FLIPS, value).apply()
        }

    var totalCrashes: Int
        get() = prefs.getInt(KEY_TOTAL_CRASHES, 0)
        private set(value) {
            prefs.edit().putInt(KEY_TOTAL_CRASHES, value).apply()
        }

    var topSpeedRecord: Float
        get() = prefs.getFloat(KEY_TOP_SPEED, 0f)
        private set(value) {
            prefs.edit().putFloat(KEY_TOP_SPEED, value).apply()
        }

    fun completedGoalIds(): Set<String> =
        prefs.getStringSet(KEY_GOALS, null)?.toSet() ?: emptySet()

    fun isGoalCompleted(biome: Biome): Boolean = completedGoalIds().contains(biome.id)

    /** Marks the biome goal as completed; the reward itself is handled by the run. */
    fun markGoalCompleted(biome: Biome) {
        if (isGoalCompleted(biome)) return
        prefs.edit().putStringSet(KEY_GOALS, completedGoalIds() + biome.id).apply()
    }

    fun recordBest(distance: Float) {
        bestDistance = distance
    }

    /** One call per finished run, guarded by GameView so a run is never banked twice. */
    fun recordRunEnd(
        distance: Float,
        airTime: Float,
        jumps: Int,
        flips: Int,
        topSpeedKmh: Float,
        crashed: Boolean
    ) {
        prefs.edit()
            .putFloat(KEY_TOTAL_DISTANCE, totalDistance + max(0f, distance))
            .putFloat(KEY_TOTAL_AIR, totalAirTime + max(0f, airTime))
            .putInt(KEY_TOTAL_JUMPS, totalJumps + max(0, jumps))
            .putInt(KEY_TOTAL_FLIPS, totalFlips + max(0, flips))
            .putInt(KEY_TOTAL_CRASHES, totalCrashes + if (crashed) 1 else 0)
            .putFloat(KEY_TOP_SPEED, max(topSpeedRecord, topSpeedKmh))
            .apply()
    }

    fun playerStats(): PlayerStats = PlayerStats(
        best = bestDistance,
        runs = runsPlayed,
        coinsEarned = totalCoinsEarned,
        totalDistance = totalDistance,
        totalAirTime = totalAirTime,
        totalJumps = totalJumps,
        totalFlips = totalFlips,
        carsOwned = ownedCarIds().size,
        goalsCompleted = completedGoalIds().size,
        topSpeedKmh = topSpeedRecord
    )

    fun claimedAchievementIds(): Set<String> =
        prefs.getStringSet(KEY_ACHIEVEMENTS, null)?.toSet() ?: emptySet()

    /**
     * Grants every newly earned badge once.  Returns the badges so the caller can
     * show one short banner instead of a modal wall of popups.
     */
    fun claimAchievements(): List<AchievementDef> {
        val stats = playerStats()
        val claimed = claimedAchievementIds()
        val newly = Achievements.ALL.filter { !claimed.contains(it.id) && Achievements.isUnlocked(it, stats) }
        if (newly.isEmpty()) return emptyList()
        val reward = newly.sumOf { it.reward }
        prefs.edit()
            .putStringSet(KEY_ACHIEVEMENTS, claimed + newly.map { it.id })
            .putInt(KEY_COINS, coins + reward)
            .putInt(KEY_TOTAL_COINS, totalCoinsEarned + reward)
            .apply()
        return newly
    }

    fun dailySnapshot(day: Long = Daily.todayEpochDay()): DailySnapshot {
        val storedDay = prefs.getLong(KEY_DAILY_DAY, Long.MIN_VALUE)
        val challenge = Daily.of(day)
        return if (storedDay == day) {
            DailySnapshot(
                challenge = challenge,
                best = prefs.getFloat(KEY_DAILY_BEST, 0f),
                claimed = prefs.getBoolean(KEY_DAILY_CLAIMED, false)
            )
        } else {
            DailySnapshot(challenge = challenge, best = 0f, claimed = false)
        }
    }

    /**
     * Records the current run against today's challenge.  Returns the challenge when
     * this run just completed it (and the reward was paid), otherwise null.
     */
    fun recordDailyRun(
        day: Long,
        distance: Float,
        runCoins: Int,
        airTime: Float,
        topSpeedKmh: Float
    ): DailyChallenge? {
        val storedDay = prefs.getLong(KEY_DAILY_DAY, Long.MIN_VALUE)
        if (storedDay != day) {
            prefs.edit()
                .putLong(KEY_DAILY_DAY, day)
                .putFloat(KEY_DAILY_BEST, 0f)
                .putBoolean(KEY_DAILY_CLAIMED, false)
                .apply()
        }
        val challenge = Daily.of(day)
        val value = challenge.progressOf(distance, runCoins, airTime, topSpeedKmh)
        val best = max(prefs.getFloat(KEY_DAILY_BEST, 0f), value)
        val alreadyClaimed = prefs.getBoolean(KEY_DAILY_CLAIMED, false)
        if (best > prefs.getFloat(KEY_DAILY_BEST, 0f)) {
            prefs.edit().putFloat(KEY_DAILY_BEST, best).apply()
        }
        if (!alreadyClaimed && best >= challenge.target) {
            prefs.edit()
                .putBoolean(KEY_DAILY_CLAIMED, true)
                .putInt(KEY_COINS, coins + challenge.reward)
                .putInt(KEY_TOTAL_COINS, totalCoinsEarned + challenge.reward)
                .apply()
            return challenge
        }
        return null
    }

    /**
     * Wipes progress but keeps the player's name and display/control preferences.
     * Destructive, so the UI asks for confirmation first.
     */
    fun clearProgress() {
        val name = driverName
        prefs.edit()
            .remove(KEY_BEST)
            .remove(KEY_COINS)
            .remove(KEY_BIOME)
            .remove(KEY_CAR)
            .remove(KEY_OWNED)
            .remove(KEY_GOALS)
            .remove(KEY_TUTORIAL)
            .remove(KEY_RUNS)
            .remove(KEY_TOTAL_DISTANCE)
            .remove(KEY_TOTAL_COINS)
            .remove(KEY_TOTAL_AIR)
            .remove(KEY_TOTAL_JUMPS)
            .remove(KEY_TOTAL_FLIPS)
            .remove(KEY_TOTAL_CRASHES)
            .remove(KEY_TOP_SPEED)
            .remove(KEY_ACHIEVEMENTS)
            .remove(KEY_DAILY_DAY)
            .remove(KEY_DAILY_BEST)
            .remove(KEY_DAILY_CLAIMED)
            .putString(KEY_DRIVER, name)
            .apply()
    }

    /** Used by tests and the name dialog to keep a sensible fallback. */
    fun renameDriver(value: String) {
        driverName = value
    }
}
