package com.qoder.climbcar.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackMarkTest {

    private fun world(limit: Int): GameWorld {
        val world = GameWorld(Terrain(seed = 11, biome = Biome.MEADOW), CarProfile.CORAL)
        world.trackLimit = limit
        world.startRun()
        return world
    }

    private fun drive(world: GameWorld, seconds: Float) {
        val dt = 1f / 60f
        var elapsed = 0f
        while (elapsed < seconds) {
            world.update(dt, 1f, 0f, 20f, 10f)
            elapsed += dt
        }
    }

    @Test
    fun startingARunClearsOldMarks() {
        val world = world(80)
        drive(world, 1.5f)
        assertTrue(world.trackMarks.isNotEmpty())
        world.startRun()
        assertTrue(world.trackMarks.isEmpty())
    }

    @Test
    fun drivingOnTheGroundLaysMarks() {
        val world = world(80)
        drive(world, 1.2f)
        assertTrue(world.trackMarks.isNotEmpty())
        assertTrue(world.trackMarks.size <= 80)
        world.trackMarks.forEach { mark ->
            assertTrue(mark.life > 0f)
            assertTrue(mark.strength in 0f..1f)
            assertEquals(world.terrain.surfaceY(mark.x), mark.y, 0.0001f)
        }
    }

    @Test
    fun lowPresetKeepsTheMapClean() {
        val world = world(0)
        drive(world, 1.2f)
        assertTrue(world.trackMarks.isEmpty())
    }

    @Test
    fun theRingBufferNeverExceedsItsBudget() {
        val world = world(6)
        drive(world, 2.5f)
        assertTrue(world.trackMarks.isNotEmpty())
        assertTrue(world.trackMarks.size <= 6)
    }
}
