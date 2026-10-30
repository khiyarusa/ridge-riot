package com.qoder.climbcar.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyTest {

    @Test
    fun sameDayAlwaysProducesTheSameChallenge() {
        val a = Daily.of(20_000L)
        val b = Daily.of(20_000L)
        assertEquals(a, b)
    }

    @Test
    fun challengeTargetAndRewardAreAlwaysSane() {
        for (day in 19_000L..19_030L) {
            val challenge = Daily.of(day)
            assertTrue("target=${challenge.target}", challenge.target > 0f)
            assertTrue("reward=${challenge.reward}", challenge.reward in 1..200)
            assertTrue(challenge.title.isNotBlank())
            assertTrue(challenge.hint.isNotBlank())
        }
    }

    @Test
    fun differentDaysCoverSeveralChallengeTypes() {
        val types = (19_000L..19_020L).map { Daily.of(it).type }.toSet()
        assertTrue("types=$types", types.size >= 3)
    }

    @Test
    fun progressUsesTheMatchingMetric() {
        val challenge = DailyChallenge(
            day = 1L,
            type = DailyType.AIR,
            target = 10f,
            reward = 20,
            title = "t",
            hint = "h"
        )
        assertEquals(5f, challenge.progressOf(999f, 99, 5f, 200f), 0.0001f)
        assertEquals(10f, challenge.progressOf(0f, 0, 10f, 0f), 0.0001f)
    }

    @Test
    fun snapshotClampsProgressAndReportsCompletion() {
        val challenge = DailyChallenge(1L, DailyType.DISTANCE, 300f, 15, "t", "h")
        val half = DailySnapshot(challenge, 150f, claimed = false)
        assertEquals(0.5f, half.progress, 0.0001f)
        assertTrue(!half.done)

        val done = DailySnapshot(challenge, 900f, claimed = true)
        assertEquals(1f, done.progress, 0.0001f)
        assertTrue(done.done)
    }

    @Test
    fun faNumberAlwaysUsesPersianDigits() {
        assertEquals("۱۲٫۳", FaNumber.oneDecimal(12.34f))
        assertEquals("۰٫۰", FaNumber.oneDecimal(0f))
        assertEquals("۱۰٫۰", FaNumber.oneDecimal(9.96f))
    }
}
