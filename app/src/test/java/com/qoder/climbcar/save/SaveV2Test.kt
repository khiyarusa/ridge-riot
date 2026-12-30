package com.qoder.climbcar.save

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class SaveV2Test {

    @Test
    fun roundTripPreservesEveryField() {
        val source = SaveData(
            bestDistance = 812.5f,
            coins = 347,
            ownedCars = mutableSetOf("coral", "mint", "ghost"),
            selectedCar = "ghost",
            selectedBiome = "snow",
            driverName = "آرش = کوه‌پیما",
            soundEnabled = false,
            hapticsEnabled = false,
            qualityId = 3,
            sensitivityIndex = 2,
            tutorialSeen = true,
            runsPlayed = 55,
            totalDistance = 12345.5f,
            totalCoinsEarned = 1402,
            totalAirTime = 42.25f,
            totalJumps = 19,
            totalFlips = 7,
            totalCrashes = 4,
            topSpeedRecord = 97.3f,
            achievements = mutableSetOf("first_100", "collector"),
            goals = mutableSetOf("meadow", "desert"),
            dailyDay = 20483L,
            dailyBest = 0.8f,
            dailyClaimed = true,
            locale = "en"
        )
        val encoded = SaveCodec.encode(source)
        assertTrue(encoded.startsWith(SaveCodec.MAGIC))
        val decoded = SaveCodec.decode(encoded)
        assertEquals(source, decoded)
    }

    @Test
    fun corruptionIsRejectedByChecksum() {
        val encoded = SaveCodec.encode(SaveData(coins = 100, bestDistance = 300f))
        val corrupted = encoded.replace("coins=100", "coins=999")
        assertNull(SaveCodec.decode(corrupted))
    }

    @Test
    fun legacyV5FixtureMigratesWithoutLosingProgress() {
        val legacy = mapOf<String, Any?>(
            "best_distance" to 612.5f,
            "coins" to 184,
            "owned_cars" to setOf("coral", "mint", "sand"),
            "selected_car" to "sand",
            "selected_biome" to "desert",
            "driver_name" to "  کاوه  ",
            "achievements_claimed" to setOf("first_100", "mile"),
            "completed_goals" to setOf("meadow"),
            "daily_day" to 20480L,
            "daily_best" to 0.6f,
            "daily_claimed" to true,
            "runs_played" to 37,
            "total_distance" to 9876.5f,
            "total_coins_earned" to 903,
            "total_air_time" to 33.5f,
            "total_jumps" to 12,
            "total_flips" to 3,
            "total_crashes" to 2,
            "top_speed_record" to 88.8f,
            "quality_level" to 2,
            "control_sensitivity" to 0,
            "sound_enabled" to false,
            "haptics_enabled" to false,
            "tutorial_seen" to true,
            "some_future_unknown_key" to "ignored"
        )
        val data = SaveMigration.fromLegacy(legacy)
        assertEquals(612.5f, data.bestDistance, 0f)
        assertEquals(184, data.coins)
        assertEquals(setOf("coral", "mint", "sand"), data.ownedCars)
        assertEquals("sand", data.selectedCar)
        assertEquals("desert", data.selectedBiome)
        assertEquals("کاوه", data.driverName)
        assertEquals(setOf("first_100", "mile"), data.achievements)
        assertEquals(setOf("meadow"), data.goals)
        assertEquals(37, data.runsPlayed)
        assertEquals(9876.5f, data.totalDistance, 0f)
        assertEquals(903, data.totalCoinsEarned)
        assertEquals(33.5f, data.totalAirTime, 0f)
        assertEquals(12, data.totalJumps)
        assertEquals(3, data.totalFlips)
        assertEquals(2, data.totalCrashes)
        assertEquals(88.8f, data.topSpeedRecord, 0f)
        assertEquals(2, data.qualityId)
        assertEquals(0, data.sensitivityIndex)
        assertFalse(data.soundEnabled)
        assertFalse(data.hapticsEnabled)
        assertTrue(data.tutorialSeen)
        assertEquals(20480L, data.dailyDay)
        assertEquals(0.6f, data.dailyBest, 0f)
        assertTrue(data.dailyClaimed)
    }

    @Test
    fun legacyEmptySaveGetsDefaultsAndCoral() {
        val data = SaveMigration.fromLegacy(emptyMap())
        assertEquals(0, data.coins)
        assertTrue(data.ownedCars.contains("coral"))
        assertEquals("coral", data.selectedCar)
        assertEquals("meadow", data.selectedBiome)
        assertEquals("fa", data.locale)
    }

    @Test
    fun legacySelectedCarNotOwnedFallsBackToCoral() {
        val data = SaveMigration.fromLegacy(
            mapOf("selected_car" to "ghost", "owned_cars" to setOf("coral", "mint"), "coins" to 0)
        )
        assertEquals("coral", data.selectedCar)
    }

    @Test
    fun filesRoundTripAndRecoverFromCorruptPrimaryViaBackup() {
        val dir = Files.createTempDirectory("ridge-save-test").toFile()
        try {
            val first = SaveData(coins = 50, bestDistance = 120f, driverName = "A")
            val second = SaveData(coins = 90, bestDistance = 240f, driverName = "A")
            SaveFiles.save(dir, first)
            SaveFiles.save(dir, second)
            assertEquals(second, SaveFiles.load(dir))

            // Simulate a torn/corrupt primary write: backup must restore, never lose progress.
            File(dir, SaveFiles.PRIMARY).writeText("garbage")
            val recovered = SaveFiles.load(dir)
            assertNotNull(recovered)
            assertEquals(first.coins, recovered!!.coins)
            assertEquals(first.bestDistance, recovered.bestDistance, 0f)
        } finally {
            dir.deleteRecursively()
        }
    }
}
