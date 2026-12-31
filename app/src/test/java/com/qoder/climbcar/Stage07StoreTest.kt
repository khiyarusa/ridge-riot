package com.qoder.climbcar

import com.qoder.climbcar.game.Achievements
import com.qoder.climbcar.game.Biome
import com.qoder.climbcar.game.CarProfile
import com.qoder.climbcar.game.GameMode
import com.qoder.climbcar.game.UpgradePart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Stage07StoreTest {

    @Test
    fun coinsGemsLedgerAndRewardsAreExactlyOnce() {
        val store = ProgressStore(RuntimeEnvironment.getApplication())
        store.clearProgress()
        store.addCoins(60, "test-run")
        assertTrue(store.ledger().any { it == "c:+60:test-run" })
        assertTrue(store.purchase(CarProfile.MINT))
        assertEquals(45, store.coins)
        assertTrue(store.ledger().any { it.startsWith("c:-15:car:mint") })
        assertTrue(store.purchaseUpgrade(CarProfile.CORAL.id, UpgradePart.ENGINE))
        assertTrue(store.ledger().any { it.startsWith("c:-14:upgrade:coral:engine") })

        val beforeGems = store.gems
        store.addGems(3, "test")
        assertTrue(store.gems >= beforeGems + 3)
        assertTrue(store.spendGems(2, "test-spend"))
        assertTrue(store.ledger().any { it.startsWith("g:-2:test-spend") })
        assertFalse(store.spendGems(999999, "too-much"))

        // Earn badges once: first claim pays coins+gems, second claim pays nothing.
        store.recordRunEnd(150f, 2f, 1, 0, 55f, false, Biome.MEADOW, GameMode.ENDLESS, CarProfile.CORAL.id)
        val coinsBefore = store.coins
        val gemsBefore = store.gems
        val claimed = store.claimAchievements()
        assertTrue(claimed.isNotEmpty())
        val expectedCoins = claimed.sumOf { it.reward }
        val expectedGems = claimed.sumOf { it.gems }
        assertEquals(coinsBefore + expectedCoins, store.coins)
        assertEquals(gemsBefore + expectedGems, store.gems)
        assertTrue(store.claimAchievements().isEmpty())
        assertEquals(coinsBefore + expectedCoins, store.coins)
        assertEquals(Achievements.ALL.size, store.playerStats().let { Achievements.states(it, store.claimedAchievementIds()).size })

        // Daily reward exactly once for the same UTC day.
        val day = 20_482L
        val dailyCoins = store.coins
        var claimedOnce = false
        var first: Any? = null
        repeat(12) { i ->
            val result = store.recordDailyRun(day, 900f, 80, 30f, 120f)
            if (result != null) {
                if (first == null) first = result else claimedOnce = true
            }
        }
        assertTrue(first != null)
        assertTrue(!claimedOnce)
        assertTrue(store.coins > dailyCoins)
        assertTrue(store.gems > gemsBefore + expectedGems)
        assertTrue("ledger too long", store.ledger().size <= 40)
    }
}
