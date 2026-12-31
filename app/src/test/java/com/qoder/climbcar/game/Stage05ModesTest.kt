package com.qoder.climbcar.game

import com.qoder.climbcar.save.SaveCodec
import com.qoder.climbcar.save.SaveData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage05ModesTest {

    @Test
    fun eightModesHaveDistinctRulesAndCupHasFourRounds() {
        val modes = GameMode.values()
        assertEquals(8, modes.size)
        assertEquals(8, modes.map { it.id }.toSet().size)
        modes.forEach { mode ->
            val cfg = ModeRules.config(mode)
            assertEquals(mode, cfg.mode)
            assertTrue(cfg.description.isNotBlank() && cfg.descriptionEn.isNotBlank())
            assertTrue(cfg.rewardMultiplier >= 1f)
            assertTrue(cfg.fuelEnabled || cfg.timeLimit > 0f || cfg.nitroEnabled)
        }
        assertEquals(35f, ModeRules.config(GameMode.COIN_RUSH).timeLimit, 0f)
        assertEquals(2f, ModeRules.config(GameMode.COIN_RUSH).rewardMultiplier, 0f)
        assertTrue(ModeRules.config(GameMode.FUEL_NITRO).nitroEnabled)
        assertTrue(ModeRules.config(GameMode.STAGE).starLadder)
        assertEquals(4, Cup.ROUNDS.size)
        assertTrue(Cup.ROUNDS.zipWithNext().all { (a, b) -> b.target > a.target && b.reward > a.reward })
        assertEquals("meadow", Cup.roundFor(0).biomeId)
        assertTrue(Cup.passed(0, 421f))
        assertFalse(Cup.passed(0, 419f))
    }

    @Test
    fun weeklyChallengeIsStableInsideAWeekAndChangesNextWeek() {
        val monday = 20_482L
        val a = Weekly.of(monday)
        val b = Weekly.of(monday + 6)
        val c = Weekly.of(monday + 7)
        assertEquals(a, b)
        assertEquals(a.day, Weekly.weekIndex(monday))
        assertTrue(a.reward > 0 && a.target > 0f)
        assertTrue(a != c)
        assertEquals(Daily.of((Weekly.weekIndex(monday) and 0x7FFFFFFFL) * 7L + 41L).reward * 2, a.reward)
    }

    @Test
    fun coinRushDoublesCoinsAndEndsAtTimeLimit() {
        val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL, mode = GameMode.COIN_RUSH)
        world.startRun()
        assertEquals(ModeRules.COIN_RUSH_SECONDS, world.timeLeft, 0f)
        val coin = world.coins.first()
        world.car.teleport(coin.x, coin.y + 0.1f, 0f, 0.5f, 0f)
        world.update(1f / 120f, 0.2f, 0f, 18f, 8f)
        assertTrue("coin x=${coin.x} collected=${coin.collected}", coin.collected)
        assertEquals(2, world.runCoins)
        val timer = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL, mode = GameMode.COIN_RUSH)
        timer.startRun()
        var guard = 0
        while (timer.state == GameState.RUNNING && guard < 120 * 50) {
            timer.update(1f / 60f, 0f, 0f, 18f, 8f)
            guard++
        }
        assertEquals(GameState.CRASHED, timer.state)
        assertEquals(CrashCause.TIME, timer.crashCause)
        assertTrue(timer.timeLeft <= 0f)
    }

    @Test
    fun fuelAndNitroModeRefillsCansAndBoostsAcceleration() {
        val base = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL, mode = GameMode.ENDLESS)
        val nitro = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL, mode = GameMode.FUEL_NITRO)
        base.startRun()
        nitro.startRun()
        assertTrue(nitro.nitroCans.isNotEmpty())
        assertTrue(nitro.nitro > 0f)
        repeat(120) {
            base.update(1f / 120f, 0.9f, 0f, 18f, 8f)
            nitro.update(1f / 120f, 0.9f, 0f, 18f, 8f)
        }
        assertTrue("nitro should boost acceleration base=${base.car.vx} nitro=${nitro.car.vx}",
            nitro.car.vx > base.car.vx + 0.2f)
        assertTrue("nitro should drain while boosting: ${nitro.nitro}", nitro.nitro < 80f)
        nitro.drainFuelForTest(0f)
        val before = nitro.nitro
        val can = nitro.nitroCans[1]
        nitro.car.teleport(can.x, can.y + 0.1f, 0f, 3f, 0f)
        nitro.update(1f / 120f, 0.2f, 0f, 18f, 8f)
        assertTrue("nitro can collected", can.collected)
        assertTrue("nitro refilled ${nitro.nitro} before=$before", nitro.nitro > before)
        assertTrue(nitro.nitro <= nitro.maxNitro)
    }

    @Test
    fun cupSurvivalAndStageProgressFieldsPersist() {
        val cup = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL, mode = GameMode.CUP)
        cup.startRun()
        val x = ModeRules.CUP_TARGET + GameWorld.START_X + 4f
        cup.car.teleport(x, cup.terrain.surfaceY(x) - 0.8f, 0f, 8f, 0f)
        cup.update(1f / 120f, 0.4f, 0f, 18f, 8f)
        assertTrue("cup target distance=${cup.distance}", cup.cupPassed)

        val data = SaveData(
            selectedMode = "weekly",
            cupTrophies = 2,
            weeklyWeek = 1234L,
            weeklyBest = 88f,
            weeklyClaimed = true
        )
        data.stageStars["meadow"] = 4
        val decoded = SaveCodec.decode(SaveCodec.encode(data))
        assertNotNull(decoded)
        assertEquals(data, decoded)
        assertEquals(4, decoded!!.stageStars["meadow"])
        assertEquals("weekly", decoded.selectedMode)
    }
}
