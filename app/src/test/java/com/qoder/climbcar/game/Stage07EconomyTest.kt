package com.qoder.climbcar.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage07EconomyTest {

    @Test
    fun fortyPlusAchievementsAreUniqueAndComplete() {
        val all = Achievements.ALL
        assertTrue("badges=${all.size}", all.size >= 40)
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertEquals(all.size, all.map { it.title }.toSet().size)
        all.forEach { def ->
            assertTrue(def.id.isNotBlank())
            assertTrue(def.title.isNotBlank() && def.description.isNotBlank() && def.badge.isNotBlank())
            assertTrue("${def.id} target", def.target > 0f)
            assertTrue("${def.id} reward", def.reward > 0)
            assertTrue("${def.id} gems", def.gems > 0)
        }
        // Every originally shipped badge id is still present for save compatibility.
        listOf("best_100", "best_500", "best_1000", "best_2000", "runs_10", "runs_50",
            "coins_100", "coins_500", "air_60", "jumps_50", "flips_10", "cars_all", "goals_3", "speed_80")
            .forEach { id -> assertTrue("missing legacy badge $id", all.any { it.id == id }) }
    }

    @Test
    fun balanceSimulationBuysFirstCarEarlyHasTuningAndLateSinksWithoutDebt() {
        val early = Economy.simulate(10)
        assertTrue("first car run=${early.firstCarRun}", early.firstCarRun in 1..4)
        assertTrue("early tuning=${early.upgradesBought}", early.upgradesBought >= 2)
        assertTrue(early.noNegativeBalance)

        val long = Economy.simulate(60)
        assertTrue("first car run=${long.firstCarRun}", long.firstCarRun in 1..4)
        assertTrue("cars owned=${long.carsOwned}", long.carsOwned >= 6)
        assertTrue("upgrades=${long.upgradesBought}", long.upgradesBought >= 20)
        assertTrue("late cosmetic sink=${long.cosmeticsBought}", long.cosmeticsBought >= 10)
        assertTrue("gems should accrue=${long.gemsEarned}", long.gemsEarned > 0)
        assertTrue("no negative balance", long.noNegativeBalance)
        assertEquals(long.totalCoinsEarned, long.totalCoinsSpent + long.finalCoins)
        println("ECONOMY_SIM firstCarRun=${early.firstCarRun} earlyUpgrades=${early.upgradesBought} longCars=${long.carsOwned} longUpgrades=${long.upgradesBought} longCosmetics=${long.cosmeticsBought} earned=${long.totalCoinsEarned} spent=${long.totalCoinsSpent} final=${long.finalCoins} gems=${long.gemsEarned}")
    }

    @Test
    fun cosmeticsAndTuningPricesAreMonotonicSinks() {
        UpgradePart.values().forEach { part ->
            val costs = (0 until part.maxLevel).map { part.costFor(it) }
            assertTrue("${part.id} cost monotonic $costs", costs.zipWithNext().all { (a, b) -> b >= a })
            assertTrue("${part.id} max cost", costs.last() > costs.first())
        }
        val base = CarProfile.values().minByOrNull { it.price }!!
        assertEquals(0, base.price)
        val prices = CarProfile.values().map { it.price }
        assertTrue(prices.zipWithNext().all { (a, b) -> b > a })
        assertTrue(Cosmetics.PAINT_COLOURS.size >= 6)
        assertTrue(Cosmetics.TITLES.isNotEmpty())
    }
}
