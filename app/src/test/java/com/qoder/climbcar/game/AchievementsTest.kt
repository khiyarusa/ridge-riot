package com.qoder.climbcar.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementsTest {

    @Test
    fun everyBadgeHasAUsefulDefinition() {
        assertTrue("STAGE07: 40+ badges required, got ${Achievements.ALL.size}", Achievements.ALL.size >= 40)
        assertEquals(55, Achievements.ALL.size)
        assertEquals(Achievements.ALL.size, Achievements.ALL.map { it.id }.toSet().size)
        Achievements.ALL.forEach { def ->
            assertTrue(def.title.isNotBlank())
            assertTrue(def.description.isNotBlank())
            assertTrue("target for ${def.id}", def.target > 0f)
            assertTrue("reward for ${def.id}", def.reward > 0)
            assertTrue(def.badge.isNotBlank())
        }
    }

    @Test
    fun emptyProfileUnlocksNothing() {
        val states = Achievements.states(PlayerStats(), emptySet())
        assertEquals(Achievements.ALL.size, states.size)
        assertTrue(states.none { it.unlocked })
        assertEquals(0, Achievements.unlockedCount(PlayerStats()))
    }

    @Test
    fun progressTracksTheRightMetric() {
        val stats = PlayerStats(
            best = 120f,
            runs = 12,
            coinsEarned = 140,
            totalAirTime = 61f,
            totalJumps = 52,
            totalFlips = 11,
            carsOwned = 12,
            goalsCompleted = 3,
            topSpeedKmh = 81f
        )
        val byId = Achievements.states(stats, emptySet()).associateBy { it.def.id }
        assertTrue(byId.getValue("best_100").unlocked)
        assertFalse(byId.getValue("best_500").unlocked)
        assertTrue(byId.getValue("runs_10").unlocked)
        assertTrue(byId.getValue("coins_100").unlocked)
        assertTrue(byId.getValue("air_60").unlocked)
        assertTrue(byId.getValue("jumps_50").unlocked)
        assertTrue(byId.getValue("flips_10").unlocked)
        assertTrue(byId.getValue("cars_all").unlocked)
        assertTrue(byId.getValue("goals_3").unlocked)
        assertTrue(byId.getValue("speed_80").unlocked)
        assertTrue("expected many badges unlocked, got ${Achievements.unlockedCount(stats)}", Achievements.unlockedCount(stats) >= 20)
    }

    @Test
    fun claimedFlagOnlyFollowsTheClaimedSet() {
        val states = Achievements.states(PlayerStats(best = 600f), setOf("best_100"))
        val first = states.first { it.def.id == "best_100" }
        val second = states.first { it.def.id == "best_500" }
        assertTrue(first.unlocked)
        assertTrue(first.claimed)
        assertTrue(second.unlocked)
        assertFalse(second.claimed)
    }

    @Test
    fun progressIsClampedToZeroOne() {
        val state = AchievementState(
            def = Achievements.ALL.first(),
            value = 50_000f,
            unlocked = true,
            claimed = false
        )
        assertEquals(1f, state.progress, 0.0001f)
        val empty = state.copy(value = -10f, unlocked = false)
        assertEquals(0f, empty.progress, 0.0001f)
    }

    @Test
    fun zeroTargetBadgeIsAlwaysComplete() {
        val def = AchievementDef("zero", "z", "z", AchievementMetric.RUNS, 0f, 1, "z")
        val state = AchievementState(def, value = 0f, unlocked = true, claimed = false)
        assertEquals(1f, state.progress, 0.0001f)
    }
}
