package com.qoder.climbcar.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class BiomeTest {

    @Test
    fun everyBiomeStartsFlat() {
        for (biome in Biome.values()) {
            val terrain = Terrain(seed = 2024 + biome.seedOffset, biome = biome)
            var x = 0f
            while (x <= 7f) {
                assertEquals("${biome.id} at $x", 0f, terrain.surfaceY(x), 0.0001f)
                x += 0.5f
            }
        }
    }

    @Test
    fun biomesProduceDifferentCourses() {
        val meadow = Terrain(2024, Biome.MEADOW)
        val desert = Terrain(2024, Biome.DESERT)
        val snow = Terrain(2024, Biome.SNOW)
        var meadowVsDesert = 0
        var desertVsSnow = 0
        var x = 100f
        while (x < 800f) {
            if (abs(meadow.surfaceY(x) - desert.surfaceY(x)) > 0.05f) meadowVsDesert++
            if (abs(desert.surfaceY(x) - snow.surfaceY(x)) > 0.05f) desertVsSnow++
            x += 5f
        }
        assertTrue(meadowVsDesert > 30)
        assertTrue(desertVsSnow > 30)
    }

    @Test
    fun terrainRemainsContinuousInEveryBiome() {
        for (biome in Biome.values()) {
            val terrain = Terrain(2024 + biome.seedOffset, biome)
            var x = 0f
            var previous = terrain.surfaceY(0f)
            while (x < 1000f) {
                x += 0.1f
                val y = terrain.surfaceY(x)
                assertTrue("${biome.id} jump at $x: ${abs(y - previous)}", abs(y - previous) < 0.8f)
                previous = y
            }
        }
    }

    @Test
    fun coinSpotsExistAndFloatAboveGround() {
        for (biome in Biome.values()) {
            val terrain = Terrain(2024 + biome.seedOffset, biome)
            val coins = terrain.coinSpots
            assertTrue("${biome.id} should have coins", coins.size > 20)
            for (coin in coins) {
                assertTrue(
                    "${biome.id} coin below ground at ${coin.x}",
                    coin.y < terrain.surfaceY(coin.x) - 0.8f
                )
            }
        }
    }

    @Test
    fun unlockDistancesAndGoalsAreOrdered() {
        assertTrue(Biome.DESERT.unlockDistance > Biome.MEADOW.unlockDistance)
        assertTrue(Biome.SNOW.unlockDistance > Biome.DESERT.unlockDistance)
        assertTrue(Biome.SNOW.grip < Biome.MEADOW.grip)
        assertTrue(Biome.DESERT.goalDistance > Biome.MEADOW.goalDistance)
        assertTrue(Biome.SNOW.goalDistance > Biome.DESERT.goalDistance)
        for (biome in Biome.values()) {
            assertTrue("${biome.id} goal must be reachable", biome.goalDistance > biome.unlockDistance)
            assertTrue("${biome.id} reward must be positive", biome.goalReward > 0)
        }
    }

    @Test
    fun carProfilesAreDistinctAndAffordableEntryExists() {
        val ids = CarProfile.values().map { it.id }.toSet()
        assertEquals(CarProfile.values().size, ids.size)
        assertEquals(0, CarProfile.CORAL.price)
        for (profile in CarProfile.values()) {
            assertTrue(profile.engineScale > 0f)
            assertTrue(profile.gripScale > 0f)
        }
        assertFalse(CarProfile.byId("nope") == CarProfile.MINT)
    }

    @Test
    fun strongerEngineAcceleratesFaster() {
        val terrain = Terrain(2024, Biome.MEADOW)
        val slow = Car(terrain, 4f, engineScale = 0.9f, gripScale = 1f)
        val fast = Car(terrain, 4f, engineScale = 1.16f, gripScale = 1f)
        // Compare during the initial grounded launch; once the car wheelies both
        // profiles are in the air and engine scaling no longer applies.
        repeat(120) {
            slow.update(1f / 120f, true, false)
            fast.update(1f / 120f, true, false)
        }
        assertTrue("fast=${fast.vx} slow=${slow.vx}", fast.vx > slow.vx + 0.8f)
    }
}
