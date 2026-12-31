package com.qoder.climbcar.game

import com.qoder.climbcar.save.SaveCodec
import com.qoder.climbcar.save.SaveData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage03FoundationTest {

    @Test
    fun saveV2RoundTripsUpgradesAndOldSavesStayReadable() {
        val data = SaveData(coins = 33, bestDistance = 412f)
        data.upgrades["coral:engine"] = 2
        data.upgrades["midnight:fuel"] = 4
        val decoded = SaveCodec.decode(SaveCodec.encode(data))
        assertNotNull(decoded)
        assertEquals(2, decoded!!.upgrades["coral:engine"])
        assertEquals(4, decoded.upgrades["midnight:fuel"])

        val old = SaveCodec.encode(SaveData(coins = 9, bestDistance = 77f))
            .lineSequence().filterNot { it.startsWith("upgrades=") }.joinToString("\n")
        val oldBody = old.substringBefore("#sum:")
        val oldDecoded = SaveCodec.decode(oldBody + "#sum:" + SaveCodec.checksum(oldBody) + "\n")
        assertNotNull(oldDecoded)
        assertEquals(9, oldDecoded!!.coins)
        assertTrue(oldDecoded.upgrades.isEmpty())
    }

    @Test
    fun tuningBoostsScaleAndCostsRisePerLevel() {
        val t = Tuning(engine = 4, tires = 2, suspension = 1, fuel = 4)
        assertTrue(t.engineScale > 1.25f)
        assertTrue(t.gripScale > 1.1f)
        assertTrue(t.suspensionScale > 1.05f)
        assertTrue(t.fuelCapacity > 140f)
        assertTrue(t.fuelBurn < 0.75f)
        assertTrue(UpgradePart.ENGINE.costFor(1) > UpgradePart.ENGINE.costFor(0))
        assertFalse(UpgradePart.ENGINE.costFor(4) == 0)
    }

    @Test
    fun fuelDrainsWithThrottleAndRefuellingExtendsTheRun() {
        val idle = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL)
        idle.startRun()
        val start = idle.fuel
        repeat(120) { idle.update(1f / 120f, 0f, 0f, 18f, 8f) }
        val idleBurn = start - idle.fuel
        assertTrue("idle burn=$idleBurn", idleBurn > 0.2f)

        val full = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL)
        full.startRun()
        repeat(120) { full.update(1f / 120f, 1f, 0f, 18f, 8f) }
        val fullBurn = start - full.fuel
        assertTrue("full burn=$fullBurn idle=$idleBurn", fullBurn > idleBurn)

        val tuned = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL, Tuning(fuel = 4))
        tuned.startRun()
        assertTrue(tuned.fuel > start)
        assertEquals(tuned.maxFuel, tuned.fuel, 0.01f)
    }

    @Test
    fun emptyTankEndsTheRunAndRestartRefillsIt() {
        val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL)
        world.startRun()
        var emptyEvents = 0
        world.listener = object : GameListener {
            override fun onCrash(distance: Float, coins: Int, newRecord: Boolean) {
                if (world.crashCause == CrashCause.FUEL) emptyEvents++
            }
        }
        world.drainFuelForTest(world.fuel)
        world.update(1f / 120f, 0.4f, 0f, 18f, 8f)
        assertEquals(GameState.CRASHED, world.state)
        assertEquals(CrashCause.FUEL, world.crashCause)
        assertEquals(1, emptyEvents)
        world.restart()
        assertEquals(GameState.RUNNING, world.state)
        assertEquals(world.maxFuel, world.fuel, 0.01f)
    }

    @Test
    fun fuelCanPickupRefillsWithCap() {
        val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL)
        world.startRun()
        world.drainFuelForTest(40f)
        val can = world.fuelCans.first()
        world.car.teleport(can.x, world.terrain.surfaceY(can.x) - 0.8f, 0f, 4f, 0f)
        world.update(1f / 120f, 0.2f, 0f, 18f, 8f)
        assertTrue("can should be collected", can.collected)
        assertTrue("fuel=${world.fuel}", world.fuel > 90f)
    }
}
