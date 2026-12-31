package com.qoder.climbcar

import android.content.Context
import com.qoder.climbcar.game.AchievementDef
import com.qoder.climbcar.game.AccessibilityOptions
import com.qoder.climbcar.game.Achievements
import com.qoder.climbcar.game.Biome
import com.qoder.climbcar.game.CarCosmetics
import com.qoder.climbcar.game.CarProfile
import com.qoder.climbcar.game.Cosmetics
import com.qoder.climbcar.game.DriverCosmetics
import com.qoder.climbcar.game.GameMode
import com.qoder.climbcar.game.GhostCodec
import com.qoder.climbcar.game.GhostRun
import com.qoder.climbcar.game.Weekly
import com.qoder.climbcar.game.CustomTrack
import com.qoder.climbcar.game.Daily
import com.qoder.climbcar.game.DailyChallenge
import com.qoder.climbcar.game.DailySnapshot
import com.qoder.climbcar.game.PlayerStats
import com.qoder.climbcar.game.TrackCodec
import com.qoder.climbcar.game.Tuning
import com.qoder.climbcar.game.UpgradePart
import com.qoder.climbcar.save.SaveCodec
import com.qoder.climbcar.save.SaveData
import com.qoder.climbcar.save.SaveFiles
import com.qoder.climbcar.save.SaveMigration
import kotlin.math.max

/**
 * Versioned save v2 facade. The v5 SharedPreferences blob is migrated once into a
 * checksummed, atomically written file + backup; all mutations update memory and
 * persist the snapshot so coins, cars and records survive updates and corruption.
 */
class ProgressStore(context: Context) {

    private val dir = context.filesDir
    private val legacy = context.getSharedPreferences(LEGACY_FILE, Context.MODE_PRIVATE)
    private var data: SaveData

    init {
        val loaded = SaveFiles.load(dir)
        if (loaded != null) {
            data = loaded
        } else {
            data = SaveMigration.fromLegacy(legacy.all)
            // Keep the original prefs untouched as a fallback, but write v2 now.
            SaveFiles.save(dir, data)
        }
    }

    private companion object {
        const val LEGACY_FILE = "climb_car"
        const val DEFAULT_NAME = "راننده بی‌نام"
        const val COSMETIC_COST = 18
        const val DRIVER_COSMETIC_COST = 15
    }

    private fun persist() {
        SaveFiles.save(dir, data)
    }

    var bestDistance: Float
        get() = data.bestDistance
        set(value) {
            if (value > data.bestDistance) {
                data.bestDistance = value
                persist()
            }
        }

    var coins: Int
        get() = data.coins
        set(value) {
            data.coins = max(0, value)
            persist()
        }

    var soundEnabled: Boolean
        get() = data.soundEnabled
        set(value) {
            data.soundEnabled = value
            persist()
        }

    var musicEnabled: Boolean
        get() = data.musicEnabled
        set(value) {
            data.musicEnabled = value
            persist()
        }

    var accessibility: AccessibilityOptions
        get() = AccessibilityOptions(
            colorblind = data.colorblindMode.coerceIn(0, 3),
            highContrast = data.highContrast,
            reducedMotion = data.reducedMotion,
            leftHanded = data.leftHanded,
            largePedals = data.largePedals,
            textScale = data.textScale.coerceIn(80, 140)
        )
        set(value) {
            data.colorblindMode = value.colorblind.coerceIn(0, 3)
            data.highContrast = value.highContrast
            data.reducedMotion = value.reducedMotion
            data.leftHanded = value.leftHanded
            data.largePedals = value.largePedals
            data.textScale = value.textScale.coerceIn(80, 140)
            persist()
        }

    var hapticsEnabled: Boolean
        get() = data.hapticsEnabled
        set(value) {
            data.hapticsEnabled = value
            persist()
        }

    /** -1 means "pick automatically on first launch". */
    var qualityId: Int
        get() = data.qualityId
        set(value) {
            data.qualityId = value
            persist()
        }

    /** 0 soft, 1 normal, 2 sharp. */
    var sensitivityIndex: Int
        get() = data.sensitivityIndex.coerceIn(0, 2)
        set(value) {
            data.sensitivityIndex = value.coerceIn(0, 2)
            persist()
        }

    /** "fa" (default, Persian-first) or "en" (full English). */
    var locale: String
        get() = data.locale
        set(value) {
            data.locale = if (value == "en") "en" else "fa"
            persist()
        }

    var driverName: String
        get() = data.driverName.takeIf { it.isNotBlank() } ?: DEFAULT_NAME
        set(value) {
            data.driverName = value.trim().take(18).ifBlank { DEFAULT_NAME }
            persist()
        }

    var gems: Int
        get() = data.gems
        set(value) {
            data.gems = max(0, value)
            persist()
        }

    fun addGems(amount: Int, reason: String = "reward") {
        if (amount <= 0) return
        data.gems += amount
        logLedger(0, amount, reason)
        persist()
    }

    fun spendCoins(amount: Int, reason: String = "spend"): Boolean {
        if (amount <= 0) return true
        if (data.coins < amount) return false
        data.coins -= amount
        logLedger(-amount, 0, reason)
        persist()
        return true
    }

    fun spendGems(amount: Int, reason: String = "spend"): Boolean {
        if (amount <= 0) return true
        if (data.gems < amount) return false
        data.gems -= amount
        logLedger(0, -amount, reason)
        persist()
        return true
    }

    private fun logLedger(deltaCoins: Int, deltaGems: Int, reason: String) {
        if (deltaCoins == 0 && deltaGems == 0) return
        if (deltaCoins != 0) data.ledger.add("c:${if (deltaCoins > 0) "+" else ""}$deltaCoins:$reason")
        if (deltaGems != 0) data.ledger.add("g:${if (deltaGems > 0) "+" else ""}$deltaGems:$reason")
        while (data.ledger.size > 40) data.ledger.removeAt(0)
    }

    fun ledger(): List<String> = data.ledger.toList()

    /** Offline full save backup as checksummed text (v2 format). */
    fun exportSave(): String = SaveCodec.encode(data)

    /**
     * Imports a checksummed save backup. Invalid/corrupt input returns false and
     * leaves the current progress untouched; valid input replaces the snapshot
     * atomically (primary + rotated backup).
     */
    fun importSave(text: String?): Boolean {
        val decoded = SaveCodec.decode(text?.trim()) ?: return false
        data = decoded.copy(
            coins = max(0, decoded.coins),
            gems = max(0, decoded.gems),
            ownedCars = decoded.ownedCars.toMutableSet().also { it.add(CarProfile.CORAL.id) },
            selectedCar = decoded.selectedCar,
            upgrades = decoded.upgrades.mapValues { it.value.coerceIn(0, 10) }.toMutableMap(),
            stageStars = decoded.stageStars.mapValues { it.value.coerceIn(0, 5) }.toMutableMap(),
            cosmetics = decoded.cosmetics.toMutableMap(),
            history = decoded.history.takeLast(20).toMutableList(),
            ledger = decoded.ledger.takeLast(40).toMutableList(),
            customTracks = decoded.customTracks.takeLast(5).toMutableList()
        )
        if (!isCarOwned(data.selectedCar)) data.selectedCar = CarProfile.CORAL.id
        if (!isBiomeUnlocked(Biome.byId(data.selectedBiome))) data.selectedBiome = Biome.MEADOW.id
        persist()
        return true
    }

    fun customTracks(): List<CustomTrack> = data.customTracks.mapNotNull { TrackCodec.decode(it) }

    /** Persists an edited track (last 5 kept) and returns its share code. */
    fun saveCustomTrack(track: CustomTrack): String {
        val code = TrackCodec.encode(track)
        data.customTracks.remove(code)
        data.customTracks.add(code)
        while (data.customTracks.size > 5) data.customTracks.removeAt(0)
        persist()
        return code
    }

    var selectedMode: GameMode
        get() = GameMode.byId(data.selectedMode)
        set(value) {
            data.selectedMode = value.id
            persist()
        }

    var selectedBiome: Biome
        get() = Biome.values().firstOrNull { it.id == data.selectedBiome } ?: Biome.MEADOW
        set(value) {
            data.selectedBiome = value.id
            persist()
        }

    var selectedCar: CarProfile
        get() {
            val profile = CarProfile.byId(data.selectedCar)
            return if (isCarOwned(profile.id)) profile else CarProfile.CORAL
        }
        set(value) {
            data.selectedCar = value.id
            persist()
        }

    fun ownedCarIds(): Set<String> {
        val result = data.ownedCars.toMutableSet()
        result.add(CarProfile.CORAL.id)
        return result
    }

    fun isCarOwned(id: String): Boolean = id == CarProfile.CORAL.id || data.ownedCars.contains(id)

    fun addCoins(amount: Int, reason: String = "run") {
        if (amount <= 0) return
        data.totalCoinsEarned += amount
        data.coins += amount
        logLedger(amount, 0, reason)
        persist()
    }

    /** Returns true when the car was bought (and coins were deducted). */
    fun purchase(profile: CarProfile): Boolean {
        if (isCarOwned(profile.id)) return true
        if (data.coins < profile.price) return false
        data.coins -= profile.price
        data.ownedCars.add(profile.id)
        logLedger(-profile.price, 0, "car:${profile.id}")
        persist()
        return true
    }

    fun isBiomeUnlocked(biome: Biome): Boolean = data.bestDistance >= biome.unlockDistance

    fun stageStarsFor(biome: Biome): Int = (data.stageStars[biome.id] ?: 0).coerceIn(0, 5)

    /** Records the best star tier reached for a biome; monotonic, never lowers. */
    fun recordStageStars(biome: Biome, stars: Int) {
        val next = stars.coerceIn(0, 5)
        if (next <= stageStarsFor(biome)) return
        data.stageStars[biome.id] = next
        persist()
    }

    fun recordCupTrophy() {
        data.cupTrophies += 1
        data.gems += 2
        logLedger(0, 2, "cup")
        persist()
    }

    val cupTrophies: Int get() = data.cupTrophies

    fun weeklySnapshot(epochDay: Long = Daily.todayEpochDay()): DailySnapshot {
        val challenge = Weekly.of(epochDay)
        return if (data.weeklyWeek == challenge.day) {
            DailySnapshot(challenge, data.weeklyBest, data.weeklyClaimed)
        } else {
            DailySnapshot(challenge, 0f, false)
        }
    }

    fun recordWeeklyRun(
        epochDay: Long,
        distance: Float,
        runCoins: Int,
        airTime: Float,
        topSpeedKmh: Float
    ): DailyChallenge? {
        val challenge = Weekly.of(epochDay)
        if (data.weeklyWeek != challenge.day) {
            data.weeklyWeek = challenge.day
            data.weeklyBest = 0f
            data.weeklyClaimed = false
        }
        val value = challenge.progressOf(distance, runCoins, airTime, topSpeedKmh)
        data.weeklyBest = max(data.weeklyBest, value)
        var rewardClaimed: DailyChallenge? = null
        if (!data.weeklyClaimed && data.weeklyBest >= challenge.target) {
            data.weeklyClaimed = true
            data.coins += challenge.reward
            data.totalCoinsEarned += challenge.reward
            data.gems += 2
            logLedger(challenge.reward, 2, "weekly")
            rewardClaimed = challenge
        }
        persist()
        return rewardClaimed
    }

    private fun upgradeKey(carId: String, part: UpgradePart): String = "$carId:${part.id}"

    fun upgradeLevel(carId: String, part: UpgradePart): Int =
        (data.upgrades[upgradeKey(carId, part)] ?: 0).coerceIn(0, part.maxLevel)

    fun upgradesFor(carId: String): Map<UpgradePart, Int> =
        UpgradePart.values().associateWith { upgradeLevel(carId, it) }

    fun tuningFor(carId: String): Tuning = Tuning.from(upgradesFor(carId))

    /** Cosmetic selection for a car; absent/old saves return factory defaults. */
    fun cosmeticsFor(carId: String): CarCosmetics =
        Cosmetics.normalized(data.cosmetics[carId] ?: CarCosmetics())

    var driverCosmetics: DriverCosmetics
        get() = Cosmetics.normalized(data.driverCosmetics)
        private set(value) {
            data.driverCosmetics = Cosmetics.normalized(value)
            persist()
        }

    /**
     * Changes one cosmetic slot. Factory option 0 is free; other looks cost a
     * small coin fee so cosmetics act as a harmless late-game sink.
     */
    fun purchaseCosmetic(carId: String, slot: Int, value: Int): Boolean {
        if (!isCarOwned(carId)) return false
        val current = cosmeticsFor(carId)
        val cost = if (value == 0) 0 else COSMETIC_COST
        if (cost > 0 && data.coins < cost) return false
        val next = when (slot) {
            0 -> current.copy(paint = value)
            1 -> current.copy(roof = value)
            2 -> current.copy(accent = value)
            3 -> current.copy(decal = value)
            4 -> current.copy(wheel = value)
            5 -> current.copy(cargo = value)
            else -> return false
        }
        if (Cosmetics.normalized(next) == current) return true
        data.coins -= cost
        data.cosmetics[carId] = Cosmetics.normalized(next)
        logLedger(-cost, 0, "cosmetic:$carId:$slot")
        persist()
        return true
    }

    fun purchaseDriverCosmetic(slot: Int, value: Int): Boolean {
        val current = driverCosmetics
        val cost = if (value == 0) 0 else DRIVER_COSMETIC_COST
        if (cost > 0 && data.coins < cost) return false
        val next = when (slot) {
            0 -> current.copy(helmet = value)
            1 -> current.copy(outfit = value)
            2 -> current.copy(title = value)
            else -> return false
        }
        if (Cosmetics.normalized(next) == current) return true
        data.coins -= cost
        driverCosmetics = next
        logLedger(-cost, 0, "driver-cosmetic:$slot")
        return true
    }

    /** Buys one upgrade level for a car; returns true only when coins were spent. */
    fun purchaseUpgrade(carId: String, part: UpgradePart): Boolean {
        val level = upgradeLevel(carId, part)
        if (level >= part.maxLevel) return false
        if (!isCarOwned(carId)) return false
        val cost = part.costFor(level)
        if (data.coins < cost) return false
        data.coins -= cost
        data.upgrades[upgradeKey(carId, part)] = level + 1
        logLedger(-cost, 0, "upgrade:$carId:${part.id}")
        persist()
        return true
    }

    var tutorialSeen: Boolean
        get() = data.tutorialSeen
        set(value) {
            data.tutorialSeen = value
            persist()
        }

    var runsPlayed: Int
        get() = data.runsPlayed
        private set(value) {
            data.runsPlayed = value
            persist()
        }

    fun recordRun() {
        runsPlayed = data.runsPlayed + 1
    }

    var totalDistance: Float
        get() = data.totalDistance
        private set(value) {
            data.totalDistance = value
            persist()
        }

    var totalCoinsEarned: Int
        get() = data.totalCoinsEarned
        private set(value) {
            data.totalCoinsEarned = value
            persist()
        }

    var totalAirTime: Float
        get() = data.totalAirTime
        private set(value) {
            data.totalAirTime = value
            persist()
        }

    var totalJumps: Int
        get() = data.totalJumps
        private set(value) {
            data.totalJumps = value
            persist()
        }

    var totalFlips: Int
        get() = data.totalFlips
        private set(value) {
            data.totalFlips = value
            persist()
        }

    var totalCrashes: Int
        get() = data.totalCrashes
        private set(value) {
            data.totalCrashes = value
            persist()
        }

    var topSpeedRecord: Float
        get() = data.topSpeedRecord
        private set(value) {
            data.topSpeedRecord = value
            persist()
        }

    fun completedGoalIds(): Set<String> = data.goals.toSet()

    fun isGoalCompleted(biome: Biome): Boolean = data.goals.contains(biome.id)

    /** Marks the biome goal as completed; the reward itself is handled by the run. */
    fun markGoalCompleted(biome: Biome) {
        if (data.goals.contains(biome.id)) return
        data.goals.add(biome.id)
        persist()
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
        crashed: Boolean,
        biome: Biome = selectedBiome,
        mode: GameMode = selectedMode,
        carId: String = selectedCar.id,
        ghost: GhostRun? = null
    ): Boolean {
        data.totalDistance += max(0f, distance)
        data.totalAirTime += max(0f, airTime)
        data.totalJumps += max(0, jumps)
        data.totalFlips += max(0, flips)
        data.totalCrashes += if (crashed) 1 else 0
        data.topSpeedRecord = max(data.topSpeedRecord, topSpeedKmh)
        data.history.add(max(0f, distance))
        while (data.history.size > 20) data.history.removeAt(0)
        val key = recordKey(biome, mode, carId)
        val improved = distance > (data.records[key] ?: -1f)
        if (improved) {
            data.records[key] = distance
            if (ghost != null) data.ghosts[key] = GhostCodec.encode(ghost)
        }
        persist()
        return improved
    }

    fun recordKey(biome: Biome, mode: GameMode, carId: String): String = "${biome.id}/${mode.id}/$carId"

    fun bestRecord(biome: Biome, mode: GameMode, carId: String): Float =
        data.records[recordKey(biome, mode, carId)] ?: 0f

    fun ghostFor(biome: Biome, mode: GameMode, carId: String): GhostRun? =
        GhostCodec.decode(data.ghosts[recordKey(biome, mode, carId)])

    /** Local leaderboards sorted by distance, highest first. */
    fun leaderboard(limit: Int = 10): List<Triple<String, Float, Boolean>> =
        data.records.entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { Triple(it.key, it.value, data.ghosts.containsKey(it.key)) }

    fun history(): List<Float> = data.history.toList()

    /** Export a stored ghost as a share code (null when no ghost exists). */
    fun exportGhost(biome: Biome, mode: GameMode, carId: String): String? =
        data.ghosts[recordKey(biome, mode, carId)]

    /** Import a share code; verifies checksum and stores it for the matching key. */
    fun importGhost(code: String): GhostRun? {
        val run = GhostCodec.decode(code.trim()) ?: return null
        val key = recordKey(Biome.byId(run.biomeId), GameMode.byId(run.modeId), run.carId)
        data.ghosts[key] = GhostCodec.encode(run)
        if (run.distance > (data.records[key] ?: 0f)) data.records[key] = run.distance
        persist()
        return run
    }

    fun playerStats(): PlayerStats = PlayerStats(
        best = data.bestDistance,
        runs = data.runsPlayed,
        coinsEarned = data.totalCoinsEarned,
        totalDistance = data.totalDistance,
        totalAirTime = data.totalAirTime,
        totalJumps = data.totalJumps,
        totalFlips = data.totalFlips,
        carsOwned = ownedCarIds().size,
        goalsCompleted = data.goals.size,
        topSpeedKmh = data.topSpeedRecord,
        gemsEarned = data.gems,
        stageStars = data.stageStars.values.sum(),
        cupTrophies = data.cupTrophies
    )

    fun claimedAchievementIds(): Set<String> = data.achievements.toSet()

    /**
     * Grants every newly earned badge once. Returns the badges so the caller can
     * show one short banner instead of a modal wall of popups.
     */
    fun claimAchievements(): List<AchievementDef> {
        val stats = playerStats()
        val claimed = data.achievements
        val newly = Achievements.ALL.filter { !claimed.contains(it.id) && Achievements.isUnlocked(it, stats) }
        if (newly.isEmpty()) return emptyList()
        val reward = newly.sumOf { it.reward }
        val gemReward = newly.sumOf { it.gems }
        for (badge in newly) claimed.add(badge.id)
        data.coins += reward
        data.totalCoinsEarned += reward
        data.gems += gemReward
        logLedger(reward, gemReward, "badge")
        persist()
        return newly
    }

    fun dailySnapshot(day: Long = Daily.todayEpochDay()): DailySnapshot {
        val challenge = Daily.of(day)
        return if (data.dailyDay == day) {
            DailySnapshot(
                challenge = challenge,
                best = data.dailyBest,
                claimed = data.dailyClaimed
            )
        } else {
            DailySnapshot(challenge = challenge, best = 0f, claimed = false)
        }
    }

    /**
     * Records the current run against today's challenge. Returns the challenge when
     * this run just completed it (and the reward was paid), otherwise null.
     */
    fun recordDailyRun(
        day: Long,
        distance: Float,
        runCoins: Int,
        airTime: Float,
        topSpeedKmh: Float
    ): DailyChallenge? {
        if (data.dailyDay != day) {
            data.dailyDay = day
            data.dailyBest = 0f
            data.dailyClaimed = false
        }
        val challenge = Daily.of(day)
        val value = challenge.progressOf(distance, runCoins, airTime, topSpeedKmh)
        val previousBest = data.dailyBest
        val best = max(previousBest, value)
        val alreadyClaimed = data.dailyClaimed
        data.dailyBest = best
        var rewardClaimed: DailyChallenge? = null
        if (!alreadyClaimed && best >= challenge.target) {
            data.dailyClaimed = true
            data.coins += challenge.reward
            data.totalCoinsEarned += challenge.reward
            data.gems += 1
            logLedger(challenge.reward, 1, "daily")
            rewardClaimed = challenge
        }
        persist()
        return rewardClaimed
    }

    /**
     * Wipes progress but keeps the player's name and display/control preferences.
     * Destructive, so the UI asks for confirmation first.
     */
    fun clearProgress() {
        val name = driverName
        val fresh = SaveData(
            driverName = name,
            soundEnabled = data.soundEnabled,
            hapticsEnabled = data.hapticsEnabled,
            musicEnabled = data.musicEnabled,
            qualityId = data.qualityId,
            sensitivityIndex = data.sensitivityIndex,
            locale = data.locale,
            colorblindMode = data.colorblindMode,
            highContrast = data.highContrast,
            reducedMotion = data.reducedMotion,
            leftHanded = data.leftHanded,
            largePedals = data.largePedals,
            textScale = data.textScale
        )
        data.bestDistance = fresh.bestDistance
        data.coins = fresh.coins
        data.ownedCars = fresh.ownedCars
        data.selectedCar = fresh.selectedCar
        data.selectedBiome = fresh.selectedBiome
        data.driverName = fresh.driverName
        data.soundEnabled = fresh.soundEnabled
        data.hapticsEnabled = fresh.hapticsEnabled
        data.musicEnabled = fresh.musicEnabled
        data.colorblindMode = fresh.colorblindMode
        data.highContrast = fresh.highContrast
        data.reducedMotion = fresh.reducedMotion
        data.leftHanded = fresh.leftHanded
        data.largePedals = fresh.largePedals
        data.textScale = fresh.textScale
        data.qualityId = fresh.qualityId
        data.sensitivityIndex = fresh.sensitivityIndex
        data.tutorialSeen = fresh.tutorialSeen
        data.runsPlayed = fresh.runsPlayed
        data.totalDistance = fresh.totalDistance
        data.totalCoinsEarned = fresh.totalCoinsEarned
        data.totalAirTime = fresh.totalAirTime
        data.totalJumps = fresh.totalJumps
        data.totalFlips = fresh.totalFlips
        data.totalCrashes = fresh.totalCrashes
        data.topSpeedRecord = fresh.topSpeedRecord
        data.achievements = fresh.achievements
        data.goals = fresh.goals
        data.dailyDay = fresh.dailyDay
        data.dailyBest = fresh.dailyBest
        data.dailyClaimed = fresh.dailyClaimed
        data.locale = fresh.locale
        data.upgrades = fresh.upgrades
        data.cosmetics = fresh.cosmetics
        data.driverCosmetics = fresh.driverCosmetics
        data.selectedMode = fresh.selectedMode
        data.stageStars = fresh.stageStars
        data.cupTrophies = fresh.cupTrophies
        data.weeklyWeek = fresh.weeklyWeek
        data.weeklyBest = fresh.weeklyBest
        data.weeklyClaimed = fresh.weeklyClaimed
        data.records = fresh.records
        data.ghosts = fresh.ghosts
        data.history = fresh.history
        data.gems = fresh.gems
        data.ledger = fresh.ledger
        persist()
    }

    /** Used by tests and the name dialog to keep a sensible fallback. */
    fun renameDriver(value: String) {
        driverName = value
    }
}
