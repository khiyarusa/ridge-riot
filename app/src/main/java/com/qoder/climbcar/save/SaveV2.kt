package com.qoder.climbcar.save

import com.qoder.climbcar.game.CarCosmetics
import com.qoder.climbcar.game.Cosmetics
import com.qoder.climbcar.game.DriverCosmetics
import java.io.File
import java.io.FileOutputStream

/** Versioned in-memory save model. v2 replaces the single unversioned prefs blob. */
data class SaveData(
    var bestDistance: Float = 0f,
    var coins: Int = 0,
    var ownedCars: MutableSet<String> = mutableSetOf("coral"),
    var selectedCar: String = "coral",
    var selectedBiome: String = "meadow",
    var driverName: String = "راننده بی‌نام",
    var soundEnabled: Boolean = true,
    var hapticsEnabled: Boolean = true,
    var qualityId: Int = -1,
    var sensitivityIndex: Int = 1,
    var tutorialSeen: Boolean = false,
    var runsPlayed: Int = 0,
    var totalDistance: Float = 0f,
    var totalCoinsEarned: Int = 0,
    var totalAirTime: Float = 0f,
    var totalJumps: Int = 0,
    var totalFlips: Int = 0,
    var totalCrashes: Int = 0,
    var topSpeedRecord: Float = 0f,
    var achievements: MutableSet<String> = mutableSetOf(),
    var goals: MutableSet<String> = mutableSetOf(),
    var dailyDay: Long = Long.MIN_VALUE,
    var dailyBest: Float = 0f,
    var dailyClaimed: Boolean = false,
    var locale: String = "fa",
    /** carId:partId -> level (0..10); absent keys are level 0 (backward compatible). */
    var upgrades: MutableMap<String, Int> = mutableMapOf(),
    /** carId -> cosmetic selection; absent keys are factory defaults. */
    var cosmetics: MutableMap<String, CarCosmetics> = mutableMapOf(),
    var driverCosmetics: DriverCosmetics = DriverCosmetics(),
    var selectedMode: String = "endless",
    /** biomeId -> best star tier (0..5); stage ladder progress. */
    var stageStars: MutableMap<String, Int> = mutableMapOf(),
    var cupTrophies: Int = 0,
    var weeklyWeek: Long = Long.MIN_VALUE,
    var weeklyBest: Float = 0f,
    var weeklyClaimed: Boolean = false,
    /** "biome/mode/car" -> best distance; local leaderboard. */
    var records: MutableMap<String, Float> = mutableMapOf(),
    /** "biome/mode/car" -> checksummed GhostCodec string. */
    var ghosts: MutableMap<String, String> = mutableMapOf(),
    /** Last 20 run distances for the profile stats graph. */
    var history: MutableList<Float> = mutableListOf(),
    /** Gem currency earned only from achievements/daily/weekly/cup. */
    var gems: Int = 0,
    /** Last 40 economy ledger entries ("c:+5:run", "g:+1:badge"). */
    var ledger: MutableList<String> = mutableListOf(),
    /** Separate music/ambience toggle (SFX uses soundEnabled). */
    var musicEnabled: Boolean = true,
    var colorblindMode: Int = 0,
    var highContrast: Boolean = false,
    var reducedMotion: Boolean = false,
    var leftHanded: Boolean = false,
    var largePedals: Boolean = false,
    var textScale: Int = 100,
    /** Up to 5 user-authored tracks encoded with TrackCodec. */
    var customTracks: MutableList<String> = mutableListOf()
)

/**
 * Deterministic line format + FNV-1a checksum. Pure Kotlin so the migration and
 * corruption-recovery contracts are exercised on the JVM without Android.
 */
object SaveCodec {
    const val MAGIC = "RR-SAVE-2"
    private const val SUM_PREFIX = "#sum:"

    fun encode(data: SaveData): String {
        val entries = sortedMapOf<String, String>()
        entries["best_distance"] = data.bestDistance.toString()
        entries["coins"] = data.coins.toString()
        entries["owned_cars"] = data.ownedCars.sorted().joinToString(",")
        entries["selected_car"] = data.selectedCar
        entries["selected_biome"] = data.selectedBiome
        entries["driver_name"] = data.driverName
        entries["sound_enabled"] = data.soundEnabled.toString()
        entries["haptics_enabled"] = data.hapticsEnabled.toString()
        entries["quality_level"] = data.qualityId.toString()
        entries["control_sensitivity"] = data.sensitivityIndex.toString()
        entries["tutorial_seen"] = data.tutorialSeen.toString()
        entries["runs_played"] = data.runsPlayed.toString()
        entries["total_distance"] = data.totalDistance.toString()
        entries["total_coins_earned"] = data.totalCoinsEarned.toString()
        entries["total_air_time"] = data.totalAirTime.toString()
        entries["total_jumps"] = data.totalJumps.toString()
        entries["total_flips"] = data.totalFlips.toString()
        entries["total_crashes"] = data.totalCrashes.toString()
        entries["top_speed_record"] = data.topSpeedRecord.toString()
        entries["achievements_claimed"] = data.achievements.sorted().joinToString(",")
        entries["completed_goals"] = data.goals.sorted().joinToString(",")
        entries["daily_day"] = data.dailyDay.toString()
        entries["daily_best"] = data.dailyBest.toString()
        entries["daily_claimed"] = data.dailyClaimed.toString()
        entries["locale"] = data.locale
        entries["upgrades"] = data.upgrades.entries
            .filter { it.value > 0 }
            .sortedBy { it.key }
            .joinToString(",") { "${it.key}:${it.value}" }
        entries["car_cosmetics"] = data.cosmetics.entries
            .sortedBy { it.key }
            .joinToString(";") { (id, c) ->
                val n = Cosmetics.normalized(c)
                "$id:${n.paint},${n.roof},${n.accent},${n.decal},${n.wheel},${n.cargo}"
            }
        val dc = Cosmetics.normalized(data.driverCosmetics)
        entries["driver_cosmetics"] = "${dc.helmet},${dc.outfit},${dc.title}"
        entries["selected_mode"] = data.selectedMode
        entries["stage_stars"] = data.stageStars.entries.sortedBy { it.key }
            .joinToString(",") { "${it.key}:${it.value}" }
        entries["cup_trophies"] = data.cupTrophies.toString()
        entries["weekly_week"] = data.weeklyWeek.toString()
        entries["weekly_best"] = data.weeklyBest.toString()
        entries["weekly_claimed"] = data.weeklyClaimed.toString()
        entries["records"] = data.records.entries.sortedBy { it.key }
            .joinToString(";") { "${it.key}:${it.value}" }
        entries["ghosts"] = data.ghosts.entries.sortedBy { it.key }
            .joinToString(";") { "${it.key}=${it.value}" }
        entries["history"] = data.history.takeLast(20).joinToString(",") { it.toString() }
        entries["gems"] = data.gems.toString()
        entries["ledger"] = data.ledger.takeLast(40).joinToString(",") { escape(it) }
        entries["music_enabled"] = data.musicEnabled.toString()
        entries["colorblind_mode"] = data.colorblindMode.coerceIn(0, 3).toString()
        entries["high_contrast"] = data.highContrast.toString()
        entries["reduced_motion"] = data.reducedMotion.toString()
        entries["left_handed"] = data.leftHanded.toString()
        entries["large_pedals"] = data.largePedals.toString()
        entries["text_scale"] = data.textScale.coerceIn(80, 140).toString()
        entries["custom_tracks"] = data.customTracks.takeLast(5).joinToString(";")
        val body = buildString {
            append(MAGIC).append('\n')
            for ((k, v) in entries) {
                append(k).append('=').append(escape(v)).append('\n')
            }
        }
        return body + SUM_PREFIX + checksum(body) + "\n"
    }

    fun decode(text: String?): SaveData? {
        if (text.isNullOrBlank()) return null
        val sumAt = text.lastIndexOf(SUM_PREFIX)
        if (sumAt <= 0) return null
        val body = text.substring(0, sumAt)
        val sumLine = text.substring(sumAt).trim()
        if (sumLine != SUM_PREFIX + checksum(body)) return null
        val lines = body.split('\n')
        if (lines.firstOrNull() != MAGIC) return null
        val map = HashMap<String, String>()
        for (i in 1 until lines.size) {
            val line = lines[i]
            if (line.isEmpty()) continue
            val eq = line.indexOf('=')
            if (eq <= 0) return null
            map[line.substring(0, eq)] = unescape(line.substring(eq + 1))
        }
        return try {
            SaveData(
                bestDistance = map["best_distance"]?.toFloat() ?: 0f,
                coins = map["coins"]?.toInt()?.coerceAtLeast(0) ?: 0,
                ownedCars = csv(map["owned_cars"]).toMutableSet().also { it.add("coral") },
                selectedCar = map["selected_car"] ?: "coral",
                selectedBiome = map["selected_biome"] ?: "meadow",
                driverName = map["driver_name"]?.takeIf { it.isNotBlank() } ?: "راننده بی‌نام",
                soundEnabled = map["sound_enabled"]?.toBooleanStrictOrNull() ?: true,
                hapticsEnabled = map["haptics_enabled"]?.toBooleanStrictOrNull() ?: true,
                qualityId = map["quality_level"]?.toInt() ?: -1,
                sensitivityIndex = (map["control_sensitivity"]?.toInt() ?: 1).coerceIn(0, 2),
                tutorialSeen = map["tutorial_seen"]?.toBooleanStrictOrNull() ?: false,
                runsPlayed = map["runs_played"]?.toInt()?.coerceAtLeast(0) ?: 0,
                totalDistance = map["total_distance"]?.toFloat() ?: 0f,
                totalCoinsEarned = map["total_coins_earned"]?.toInt()?.coerceAtLeast(0) ?: 0,
                totalAirTime = map["total_air_time"]?.toFloat() ?: 0f,
                totalJumps = map["total_jumps"]?.toInt()?.coerceAtLeast(0) ?: 0,
                totalFlips = map["total_flips"]?.toInt()?.coerceAtLeast(0) ?: 0,
                totalCrashes = map["total_crashes"]?.toInt()?.coerceAtLeast(0) ?: 0,
                topSpeedRecord = map["top_speed_record"]?.toFloat() ?: 0f,
                achievements = csv(map["achievements_claimed"]).toMutableSet(),
                goals = csv(map["completed_goals"]).toMutableSet(),
                dailyDay = map["daily_day"]?.toLong() ?: Long.MIN_VALUE,
                dailyBest = map["daily_best"]?.toFloat() ?: 0f,
                dailyClaimed = map["daily_claimed"]?.toBooleanStrictOrNull() ?: false,
                locale = map["locale"]?.takeIf { it == "en" || it == "fa" } ?: "fa",
                upgrades = csv(map["upgrades"]).mapNotNull { entry ->
                    val at = entry.lastIndexOf(':')
                    if (at <= 0) return@mapNotNull null
                    val key = entry.substring(0, at)
                    val level = entry.substring(at + 1).toIntOrNull()?.coerceIn(0, 10) ?: return@mapNotNull null
                    if (level <= 0) null else key to level
                }.toMap().toMutableMap(),
                cosmetics = map["car_cosmetics"]?.split(';')?.mapNotNull { entry ->
                    val at = entry.lastIndexOf(':')
                    if (at <= 0) return@mapNotNull null
                    val id = entry.substring(0, at)
                    val nums = entry.substring(at + 1).split(',').mapNotNull { it.trim().toIntOrNull() }
                    if (nums.size < 6) return@mapNotNull null
                    id to Cosmetics.normalized(CarCosmetics(nums[0], nums[1], nums[2], nums[3], nums[4], nums[5]))
                }?.toMap()?.toMutableMap() ?: mutableMapOf(),
                driverCosmetics = map["driver_cosmetics"]?.split(',')?.mapNotNull { it.trim().toIntOrNull() }
                    ?.let { if (it.size >= 3) Cosmetics.normalized(DriverCosmetics(it[0], it[1], it[2])) else DriverCosmetics() }
                    ?: DriverCosmetics(),
                selectedMode = map["selected_mode"] ?: "endless",
                stageStars = csv(map["stage_stars"]).mapNotNull { entry ->
                    val at = entry.lastIndexOf(':')
                    if (at <= 0) return@mapNotNull null
                    val key = entry.substring(0, at)
                    val stars = entry.substring(at + 1).toIntOrNull()?.coerceIn(0, 5) ?: return@mapNotNull null
                    if (stars <= 0) null else key to stars
                }.toMap().toMutableMap(),
                cupTrophies = map["cup_trophies"]?.toInt()?.coerceAtLeast(0) ?: 0,
                weeklyWeek = map["weekly_week"]?.toLong() ?: Long.MIN_VALUE,
                weeklyBest = map["weekly_best"]?.toFloat() ?: 0f,
                weeklyClaimed = map["weekly_claimed"]?.toBooleanStrictOrNull() ?: false,
                records = map["records"]?.split(';')?.mapNotNull { entry ->
                    val at = entry.lastIndexOf(':')
                    if (at <= 0) return@mapNotNull null
                    val value = entry.substring(at + 1).toFloatOrNull() ?: return@mapNotNull null
                    entry.substring(0, at) to value
                }?.toMap()?.toMutableMap() ?: mutableMapOf(),
                ghosts = map["ghosts"]?.split(';')?.mapNotNull { entry ->
                    val at = entry.indexOf('=')
                    if (at <= 0) return@mapNotNull null
                    entry.substring(0, at) to entry.substring(at + 1)
                }?.toMap()?.toMutableMap() ?: mutableMapOf(),
                history = csv(map["history"]).mapNotNull { it.toFloatOrNull() }.takeLast(20).toMutableList(),
                gems = map["gems"]?.toInt()?.coerceAtLeast(0) ?: 0,
                ledger = csv(map["ledger"]).takeLast(40).toMutableList(),
                musicEnabled = map["music_enabled"]?.toBooleanStrictOrNull() ?: true,
                colorblindMode = (map["colorblind_mode"]?.toInt() ?: 0).coerceIn(0, 3),
                highContrast = map["high_contrast"]?.toBooleanStrictOrNull() ?: false,
                reducedMotion = map["reduced_motion"]?.toBooleanStrictOrNull() ?: false,
                leftHanded = map["left_handed"]?.toBooleanStrictOrNull() ?: false,
                largePedals = map["large_pedals"]?.toBooleanStrictOrNull() ?: false,
                textScale = (map["text_scale"]?.toInt() ?: 100).coerceIn(80, 140),
                customTracks = (map["custom_tracks"] ?: "").split(';')
                    .filter { it.isNotBlank() }.takeLast(5).toMutableList()
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun csv(value: String?): List<String> =
        value?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()

    private fun escape(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                else -> append(ch)
            }
        }
    }

    private fun unescape(value: String): String {
        if (!value.contains('\\')) return value
        val out = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length) {
                when (value[i + 1]) {
                    'n' -> out.append('\n')
                    'r' -> out.append('\r')
                    else -> out.append(value[i + 1])
                }
                i += 2
            } else {
                out.append(ch)
                i++
            }
        }
        return out.toString()
    }

    fun checksum(text: String): String {
        var hash = 0xcbf29ce484222325uL
        for (b in text.toByteArray(Charsets.UTF_8)) {
            hash = hash xor b.toUByte().toULong()
            hash *= 0x100000001b3uL
        }
        return hash.toString(16).padStart(16, '0')
    }
}

/** Maps the v5 SharedPreferences dump (all 24 legacy keys) into SaveData. */
object SaveMigration {

    fun fromLegacy(legacy: Map<String, Any?>): SaveData {
        val data = SaveData()
        data.bestDistance = float(legacy["best_distance"], 0f).coerceAtLeast(0f)
        data.coins = int(legacy["coins"], 0).coerceAtLeast(0)
        data.ownedCars = strings(legacy["owned_cars"]).toMutableSet()
        data.ownedCars.add("coral")
        data.selectedCar = string(legacy["selected_car"], "coral")
        if (data.selectedCar !in data.ownedCars) data.selectedCar = "coral"
        data.selectedBiome = string(legacy["selected_biome"], "meadow")
        data.driverName = string(legacy["driver_name"], data.driverName)
            .trim().take(18).ifBlank { data.driverName }
        data.soundEnabled = bool(legacy["sound_enabled"], true)
        data.hapticsEnabled = bool(legacy["haptics_enabled"], true)
        data.qualityId = int(legacy["quality_level"], -1)
        data.sensitivityIndex = int(legacy["control_sensitivity"], 1).coerceIn(0, 2)
        data.tutorialSeen = bool(legacy["tutorial_seen"], false)
        data.runsPlayed = int(legacy["runs_played"], 0).coerceAtLeast(0)
        data.totalDistance = float(legacy["total_distance"], 0f).coerceAtLeast(0f)
        data.totalCoinsEarned = int(legacy["total_coins_earned"], 0).coerceAtLeast(0)
        data.totalAirTime = float(legacy["total_air_time"], 0f).coerceAtLeast(0f)
        data.totalJumps = int(legacy["total_jumps"], 0).coerceAtLeast(0)
        data.totalFlips = int(legacy["total_flips"], 0).coerceAtLeast(0)
        data.totalCrashes = int(legacy["total_crashes"], 0).coerceAtLeast(0)
        data.topSpeedRecord = float(legacy["top_speed_record"], 0f).coerceAtLeast(0f)
        data.achievements = strings(legacy["achievements_claimed"]).toMutableSet()
        data.goals = strings(legacy["completed_goals"]).toMutableSet()
        data.dailyDay = long(legacy["daily_day"], Long.MIN_VALUE)
        data.dailyBest = float(legacy["daily_best"], 0f).coerceAtLeast(0f)
        data.dailyClaimed = bool(legacy["daily_claimed"], false)
        return data
    }

    private fun string(v: Any?, d: String): String = v as? String ?: d
    private fun bool(v: Any?, d: Boolean): Boolean = v as? Boolean ?: d
    private fun int(v: Any?, d: Int): Int = when (v) {
        is Int -> v
        is Long -> v.toInt()
        is Float -> v.toInt()
        is String -> v.toIntOrNull() ?: d
        else -> d
    }
    private fun long(v: Any?, d: Long): Long = when (v) {
        is Long -> v
        is Int -> v.toLong()
        is String -> v.toLongOrNull() ?: d
        else -> d
    }
    private fun float(v: Any?, d: Float): Float = when (v) {
        is Float -> v
        is Int -> v.toFloat()
        is Long -> v.toFloat()
        is Double -> v.toFloat()
        is String -> v.toFloatOrNull() ?: d
        else -> d
    }
    private fun strings(v: Any?): List<String> = when (v) {
        is Set<*> -> v.mapNotNull { it as? String }
        is Collection<*> -> v.mapNotNull { it as? String }
        is String -> v.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        else -> emptyList()
    }
}

/**
 * Atomic save file with a checksummed backup. Write = temp + fsync + rotate backup
 * + rename. Load = primary, then backup, then null so the caller can migrate v5.
 */
object SaveFiles {
    const val PRIMARY = "save_v2.txt"
    const val BACKUP = "save_v2.bak.txt"
    private const val TEMP = "save_v2.tmp"

    fun load(dir: File): SaveData? {
        val primary = File(dir, PRIMARY)
        val backup = File(dir, BACKUP)
        return SaveCodec.decode(primary.takeIf { it.exists() }?.readText())
            ?: SaveCodec.decode(backup.takeIf { it.exists() }?.readText())
    }

    fun save(dir: File, data: SaveData) {
        if (!dir.exists()) dir.mkdirs()
        val primary = File(dir, PRIMARY)
        val backup = File(dir, BACKUP)
        val temp = File(dir, TEMP)
        val encoded = SaveCodec.encode(data)
        FileOutputStream(temp).use { out ->
            out.write(encoded.toByteArray(Charsets.UTF_8))
            out.flush()
            try {
                out.fd.sync()
            } catch (_: Exception) {
                // Some JVM unit-test filesystems do not support fsync; data is already written.
            }
        }
        if (primary.exists() && SaveCodec.decode(primary.readText()) != null) {
            primary.copyTo(backup, overwrite = true)
        }
        if (!temp.renameTo(primary)) {
            temp.copyTo(primary, overwrite = true)
            temp.delete()
        }
        if (!backup.exists()) primary.copyTo(backup, overwrite = true)
    }
}
