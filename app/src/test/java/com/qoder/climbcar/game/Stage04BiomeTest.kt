package com.qoder.climbcar.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class Stage04BiomeTest {

    @Test
    fun eightBiomesHaveCompleteDistinctMatrices() {
        val biomes = Biome.values()
        assertEquals(8, biomes.size)
        assertEquals(8, biomes.map { it.id }.toSet().size)
        assertEquals(8, biomes.map { it.palette13().toList() }.toSet().size)
        assertTrue(biomes.map { it.decoration }.toSet().size >= 6)
        assertEquals(8, biomes.map { it.ambientTrack }.toSet().size)
        biomes.forEach { biome ->
            assertEquals("${biome.id} palette 13", 13, biome.palette13().size)
            assertTrue("${biome.id} grip", biome.grip in 0.75f..1.05f)
            assertTrue("${biome.id} goal", biome.goalDistance > biome.unlockDistance)
            assertTrue("${biome.id} reward", biome.goalReward > 0)
            assertTrue("${biome.id} weather set", biome.weatherVariants.isNotEmpty())
            val ladder = biome.goalLadder()
            assertEquals(5, ladder.size)
            assertTrue(ladder.zipWithNext().all { (a, b) -> b.distance > a.distance })
            assertTrue(ladder.all { it.reward > 0 && it.stars in 1..3 })
            assertEquals(5, ladder.map { it.id }.toSet().size)
        }
        assertTrue(biomes.map { it.unlockDistance }.zipWithNext().all { (a, b) -> b > a })
        assertTrue(biomes.any { it.weather == Weather.RAIN })
        assertTrue(biomes.any { it.weather == Weather.FOG })
        assertTrue(biomes.any { it.weather == Weather.ASH })
        assertTrue(biomes.any { it.weather == Weather.NEON })
    }

    @Test
    fun weatherAndDayPhaseChangeGripVisibilityAndRenderingInputs() {
        val noon = Terrain(2024, Biome.MEADOW, dayPhaseOverride = DayPhase.NOON, weatherOverride = Weather.POLLEN)
        val night = Terrain(2024, Biome.MEADOW, dayPhaseOverride = DayPhase.NIGHT, weatherOverride = Weather.RAIN)
        assertEquals(DayPhase.NOON, noon.dayPhase)
        assertEquals(DayPhase.NIGHT, night.dayPhase)
        assertEquals(Weather.RAIN, night.weather)
        assertTrue(night.weatherGrip < noon.weatherGrip)
        assertTrue(night.environment.visibility < noon.environment.visibility)
        val phases = (3000..3012).map { WeatherSystem.environmentFor(it, Biome.MEADOW).dayPhase }.toSet()
        assertEquals(4, phases.size)
        val winds = (0..8).map { WeatherSystem.windAccel(Hazard.WIND, Biome.CANYON, it * 0.5f) }
        assertTrue(winds.any { it > 0.1f } && winds.any { it < 0.1f })
    }

    @Test
    fun goalLadderTiersAdvanceAcrossTheRun() {
        val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL)
        world.startRun()
        assertEquals(0, world.goalTier)
        val goals = world.goalLadder
        val tx = goals[1].distance + GameWorld.START_X + 3f
        world.car.teleport(tx, world.terrain.surfaceY(tx) - 0.8f, 0f, 8f, 0f)
        world.update(1f / 120f, 0.5f, 0f, 18f, 8f)
        assertTrue("tier=${world.goalTier} distance=${world.distance}", world.goalTier >= 2)
        assertTrue(world.starsEarned in 2..3)
    }

    @Test
    fun everyBiomeTerrainIsTraversableAndDeterministic() {
        for (biome in Biome.values()) {
            val a = Terrain(2024 + biome.seedOffset, biome)
            val b = Terrain(2024 + biome.seedOffset, biome)
            var previous = a.surfaceY(0f)
            var x = 0f
            while (x < 1000f) {
                x += 0.2f
                val y = a.surfaceY(x)
                assertTrue("${biome.id} continuity at $x", abs(y - previous) < 1.0f)
                assertEquals("${biome.id} determinism at $x", y, b.surfaceY(x), 0f)
                previous = y
            }
            val world = GameWorld(a, CarProfile.CORAL)
            world.startRun()
            repeat(240) { if (world.state == GameState.RUNNING) world.update(1f / 120f, 0.7f, 0f, 18f, 8f) }
            assertTrue("${biome.id} car should leave start x=${world.car.x}", world.car.x > 7f)
            assertTrue("${biome.id} finite", world.car.x.isFinite() && world.car.y.isFinite())
        }
    }
}
