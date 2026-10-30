package com.qoder.climbcar.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RunGoalsTest {

    @Test
    fun milestonesPayOnceEach() {
        val goals = RunGoals(goalDistance = 450f, goalReward = 40)
        assertTrue(goals.collect(99f).isEmpty())

        val first = goals.collect(100f)
        assertEquals(1, first.size)
        assertEquals(100, first[0].meters)
        assertEquals(3, first[0].coins)
        assertFalse(first[0].isGoal)

        assertTrue(goals.collect(150f).isEmpty())
        val next = goals.collect(205f)
        assertEquals(1, next.size)
        assertEquals(200, next[0].meters)
        assertEquals(2, goals.milestoneCount)
        assertEquals(6, goals.coinsAwarded)
    }

    @Test
    fun goalPaysOnceAndReplacesMilestoneAtTheSameDistance() {
        val goals = RunGoals(goalDistance = 300f, goalReward = 25)
        val rewards = goals.collect(300f)

        // 100 m and 200 m milestones, then the goal instead of a third milestone.
        assertEquals(3, rewards.size)
        assertTrue(rewards.last().isGoal)
        assertEquals(25, rewards.last().coins)
        assertTrue(goals.goalReached)
        assertEquals(2, goals.milestoneCount)
        assertEquals(31, goals.coinsAwarded)

        assertTrue(goals.collect(360f).isEmpty())
        assertEquals(31, goals.coinsAwarded)
    }

    @Test
    fun nonRoundGoalIsAddedOnTopOfMilestones() {
        val goals = RunGoals(goalDistance = 450f, goalReward = 40)
        val rewards = goals.collect(470f)
        // 100, 200, 300, 400 m plus the goal at 450 m.
        assertEquals(5, rewards.size)
        assertEquals(3 + 3 + 3 + 3 + 40, goals.coinsAwarded)
        assertTrue(rewards.last().isGoal)
        assertTrue(goals.goalReached)
    }

    @Test
    fun pendingMatchesTheNextRewardWithoutAllocating() {
        val goals = RunGoals(goalDistance = 250f, goalReward = 20)
        assertFalse(goals.pending(99f))
        assertTrue(goals.pending(100f))
        assertEquals(1, goals.collect(100f).size)
        assertFalse(goals.pending(100f))
        assertTrue(goals.pending(200f))
        goals.collect(260f)
        assertFalse("next milestone is still 60 m away", goals.pending(260f))
    }

    @Test
    fun progressIsClampedAndReset() {
        val goals = RunGoals(goalDistance = 200f, goalReward = 10)
        assertEquals(0f, goals.progress(0f), 0.0001f)
        assertEquals(0.5f, goals.progress(100f), 0.0001f)
        assertEquals(1f, goals.progress(900f), 0.0001f)

        goals.collect(200f)
        goals.reset()
        assertFalse(goals.goalReached)
        assertEquals(0, goals.coinsAwarded)
        assertFalse(goals.collect(200f).isEmpty())
    }
}
