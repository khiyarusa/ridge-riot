package com.qoder.climbcar.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameWorldTest {

    @Test
    fun drivingIntoACoinBanksIt() {
        val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL)
        var banked = 0
        var landings = 0
        world.listener = object : GameListener {
            override fun onCoinCollected(amount: Int) {
                banked += amount
            }

            override fun onLanding(impact: Float) {
                landings += 1
            }
        }
        world.startRun()

        val coin = world.coins.first()
        world.car.teleport(coin.x, coin.y - 0.1f, 0f, 3f, 0f)
        repeat(6) { world.update(1f / 120f, false, false, 18f, 8f) }

        assertTrue("banked=$banked", banked >= 1)
        assertTrue("runCoins=${world.runCoins}", world.runCoins >= 1)
        assertTrue(world.coins.first().collected)
    }

    @Test
    fun restartResetsCoinsAndDistance() {
        val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.MINT)
        world.startRun()
        val coin = world.coins.first()
        world.car.teleport(coin.x, coin.y - 0.1f, 0f, 3f, 0f)
        repeat(6) { world.update(1f / 120f, false, false, 18f, 8f) }
        assertTrue(world.runCoins > 0)

        world.restart()
        assertEquals(0, world.runCoins)
        assertEquals(0f, world.distance, 0.001f)
        assertFalse(world.coins.first().collected)
        assertEquals(GameState.RUNNING, world.state)
    }

    @Test
    fun pauseFreezesTheSimulation() {
        val world = GameWorld(Terrain(2024, Biome.SNOW), CarProfile.MIDNIGHT)
        world.startRun()
        repeat(60) { world.update(1f / 120f, true, false, 18f, 8f) }
        val x = world.car.x
        world.pause()
        repeat(60) { world.update(1f / 120f, true, false, 18f, 8f) }
        assertEquals(x, world.car.x, 0.0001f)
        world.resume()
        repeat(120) { world.update(1f / 120f, true, false, 18f, 8f) }
        assertTrue(world.car.x > x)
    }

    @Test
    fun worldKeepsCarOnCourseForTenSeconds() {
        val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL)
        world.startRun()
        repeat(120 * 10) { world.update(1f / 120f, true, false, 18f, 8f) }
        assertTrue("x=${world.car.x}", world.car.x > 20f)
        assertTrue("y=${world.car.y}", world.car.y.isFinite())
    }

    @Test
    fun crossingAHundredMetersBanksMilestoneCoins() {
        val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL)
        var milestoneCoins = 0
        var milestoneMeters = 0
        world.listener = object : GameListener {
            override fun onMilestone(meters: Int, coins: Int) {
                milestoneMeters = meters
                milestoneCoins += coins
            }
        }
        world.startRun()
        world.car.teleport(109f, world.terrain.surfaceY(109f) - 0.7f, 0f, 12f, 0f)
        world.update(1f / 120f, false, false, 18f, 8f)

        assertEquals(100, milestoneMeters)
        assertEquals(3, milestoneCoins)
        assertTrue("runCoins=${world.runCoins}", world.runCoins >= 3)
        assertTrue("distance=${world.distance}", world.distance >= 100f)
    }

    @Test
    fun reachingTheBiomeGoalAwardsTheBonusOnce() {
        val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL)
        var goalEvents = 0
        var goalCoins = 0
        world.listener = object : GameListener {
            override fun onGoalCompleted(coins: Int) {
                goalEvents += 1
                goalCoins += coins
            }
        }
        world.startRun()
        world.car.teleport(304f, world.terrain.surfaceY(304f) - 0.7f, 0f, 12f, 0f)
        world.update(1f / 120f, false, false, 18f, 8f)

        assertTrue(world.goalReached)
        assertEquals(1, goalEvents)
        assertEquals(Biome.MEADOW.goalReward, goalCoins)
        assertTrue("runCoins=${world.runCoins}", world.runCoins >= Biome.MEADOW.goalReward)
        assertEquals(1f, world.goalProgress, 0.0001f)

        repeat(120) { world.update(1f / 120f, false, false, 18f, 8f) }
        assertEquals("goal must not pay twice", 1, goalEvents)
    }

    @Test
    fun coinSpotsAreSortedForTheBinarySearchScan() {
        val world = GameWorld(Terrain(2024, Biome.SNOW), CarProfile.CORAL)
        val xs = world.coins.map { it.x }
        assertEquals(xs.sorted(), xs)
    }

    @Test
    fun coinsOutsideThePickupWindowStayUncollected() {
        val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL)
        world.startRun()
        val farCoin = world.coins.last()
        repeat(30) { world.update(1f / 120f, false, false, 18f, 8f) }

        assertFalse(farCoin.collected)
        assertEquals(0, world.runCoins)
    }

    @Test
    fun pauseAlsoFreezesElapsedTimeAndCamera() {
        val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL)
        world.startRun()
        repeat(120) { world.update(1f / 120f, true, false, 18f, 8f) }
        val elapsed = world.elapsed
        val cameraX = world.cameraX
        val cameraY = world.cameraY

        world.pause()
        repeat(120) { world.update(1f / 120f, true, false, 18f, 8f) }

        assertEquals(elapsed, world.elapsed, 0.0001f)
        assertEquals(cameraX, world.cameraX, 0.0001f)
        assertEquals(cameraY, world.cameraY, 0.0001f)
    }

    @Test
    fun milestoneEventFiresOnlyOnce() {
        val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL)
        var events = 0
        world.listener = object : GameListener {
            override fun onMilestone(meters: Int, coins: Int) {
                events += 1
            }
        }
        world.startRun()
        world.car.teleport(109f, world.terrain.surfaceY(109f) - 0.7f, 0f, 12f, 0f)
        world.update(1f / 120f, false, false, 18f, 8f)
        repeat(240) { world.update(1f / 120f, false, false, 18f, 8f) }

        assertEquals(1, events)
        assertEquals(100, world.lastMilestone)
    }

    @Test
    fun crashCauseIsCopiedFromTheCar() {
        val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL)
        world.startRun()
        val ground = world.terrain.surfaceY(4f)
        world.car.teleport(4f, ground - 0.4f, kotlin.math.PI.toFloat(), 0f, 0f)
        world.update(1f / 120f, false, false, 18f, 8f)

        assertEquals(GameState.CRASHED, world.state)
        assertEquals(CrashCause.ROOF, world.crashCause)
        assertTrue(world.crashAt >= 0f)
        assertTrue(world.shake > 0f)
    }
}
