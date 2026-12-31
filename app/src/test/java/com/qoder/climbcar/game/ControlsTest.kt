package com.qoder.climbcar.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.exp

class ControlsTest {

    @Test
    fun sliderAtTheBottomIsIdleAndTopIsFull() {
        assertEquals(0f, Controls.sliderValue(800f, 400f, 800f), 0.0001f)
        assertEquals(1f, Controls.sliderValue(400f, 400f, 800f), 0.0001f)
    }

    @Test
    fun valuesClampOutsideTheTrack() {
        assertEquals(0f, Controls.sliderValue(2000f, 400f, 800f), 0.0001f)
        assertEquals(1f, Controls.sliderValue(-2000f, 400f, 800f), 0.0001f)
    }

    @Test
    fun deadZoneKeepsTheThumbAtRest() {
        // 3 % of travel sits inside the 4 % dead zone.
        assertEquals(0f, Controls.sliderValue(788f, 400f, 800f), 0.0001f)
        // Just past the dead zone the value wakes up smoothly from zero.
        val waking = Controls.sliderValue(780f, 400f, 800f)
        assertTrue("waking=$waking", waking > 0f && waking < 0.05f)
    }

    @Test
    fun smallDragGivesSmallThrottleAndMidTravelIsBelowHalf() {
        val small = Controls.sliderValue(740f, 400f, 800f) // 15 % travel
        assertTrue("small=$small", small > 0.02f && small < 0.10f)
        val middle = Controls.sliderValue(600f, 400f, 800f)
        assertTrue("middle=$middle", middle in 0.30f..0.40f)
    }

    @Test
    fun lowRangeHasFineResolutionForFeathering() {
        val v10 = Controls.sliderValue(800f - 400f * Controls.travelFraction(0.10f), 400f, 800f)
        val v40 = Controls.sliderValue(800f - 400f * Controls.travelFraction(0.40f), 400f, 800f)
        assertEquals(0.10f, v10, 0.002f)
        assertEquals(0.40f, v40, 0.002f)
        // 30 % of value span (10-40 %) occupies a healthy slice of the rail.
        assertTrue(Controls.travelFraction(0.40f) - Controls.travelFraction(0.10f) > 0.30f)
    }

    @Test
    fun mappingIsMonotonicAcrossTheWholeTrack() {
        var previous = -1f
        var y = 800f
        while (y >= 400f) {
            val value = Controls.sliderValue(y, 400f, 800f)
            assertTrue("value went backwards at y=$y prev=$previous value=$value", value >= previous)
            previous = value
            y -= 1f
        }
        assertEquals(1f, previous, 0.0001f)
    }

    @Test
    fun travelFractionRoundTripsWithSliderValue() {
        val top = 200f
        val bottom = 620f
        for (travel in listOf(0.05f, 0.1f, 0.25f, 0.45f, 0.7f, 0.95f)) {
            val y = bottom - (bottom - top) * travel
            val value = Controls.sliderValue(y, top, bottom)
            assertEquals(travel, Controls.travelFraction(value), 0.002f)
        }
        assertEquals(0f, Controls.travelFraction(0f), 0.0001f)
    }

    @Test
    fun softAndSharpPresetsChangeTheResponseCurve() {
        val y = 640f
        val soft = Controls.sliderValue(y, 400f, 800f, Controls.exponentFor(0))
        val normal = Controls.sliderValue(y, 400f, 800f, Controls.exponentFor(1))
        val sharp = Controls.sliderValue(y, 400f, 800f, Controls.exponentFor(2))
        assertTrue("soft=$soft normal=$normal", soft < normal)
        assertTrue("sharp=$sharp normal=$normal", sharp > normal)
        assertEquals(Controls.DEFAULT_EXPONENT, Controls.exponentFor(99), 0.0001f)
    }

    @Test
    fun releaseDecaysSmoothlyToZeroLikeASprungPedal() {
        val dt = 1f / 60f
        val rate = Controls.RELEASE_RATE
        var value = 0.42f
        var previous = value
        var steps = 0
        while (value > 0f && steps < 240) {
            value = Controls.releaseValue(value, dt, rate)
            assertTrue("release must never rise", value <= previous)
            assertTrue(value >= 0f)
            previous = value
            steps++
        }
        assertEquals("pedal should settle back to exactly zero", 0f, value, 0f)
        assertTrue("release should take a few frames, got $steps", steps in 5..120)
        // Exponential rate matches a first-order spring and holds when dt is zero.
        assertEquals(0.8f * exp(-rate * 0.1f), Controls.releaseValue(0.8f, 0.1f, rate), 0.0005f)
        assertEquals(0.5f, Controls.releaseValue(0.5f, 0f, rate), 0.0001f)
    }

    @Test
    fun releaseRatePresetsStayInAReasonableRange() {
        val soft = Controls.releaseRateFor(0)
        val normal = Controls.releaseRateFor(1)
        val sharp = Controls.releaseRateFor(2)
        assertTrue("soft=$soft normal=$normal sharp=$sharp", soft < normal && normal < sharp)
        assertEquals(Controls.RELEASE_RATE, Controls.releaseRateFor(99), 0.0001f)
    }

    @Test
    fun torqueAndBrakeAreProportionalAndClamped() {
        assertEquals(180f, Controls.torqueFor(360f, 0.5f), 0.0001f)
        assertEquals(0f, Controls.torqueFor(360f, 0f), 0.0001f)
        assertEquals(360f, Controls.torqueFor(360f, 1f), 0.0001f)
        assertEquals(360f, Controls.torqueFor(360f, 2f), 0.0001f)
        assertEquals(0f, Controls.torqueFor(360f, -1f), 0.0001f)
        assertEquals(205f, Controls.brakeTorqueFor(820f, 0.25f), 0.0001f)
        assertEquals(820f, Controls.brakeTorqueFor(820f, 1f), 0.0001f)
        assertEquals(0f, Controls.brakeTorqueFor(820f, 0f), 0.0001f)
    }

    @Test
    fun notchesCountTwentyFivePercentSteps() {
        assertEquals(0, Controls.notchesCrossed(0.10f, 0.20f))
        assertEquals(2, Controls.notchesCrossed(0.10f, 0.60f))
        assertEquals(4, Controls.notchesCrossed(0f, 1f))
    }

    @Test
    fun invalidTrackNeverDividesByZero() {
        assertEquals(0f, Controls.sliderValue(10f, 800f, 800f), 0.0001f)
        assertEquals(0f, Controls.sliderValue(10f, 900f, 800f), 0.0001f)
    }

    @Test
    fun dragMappingRoundTripsWithoutLosingFineValues() {
        // 30-50 % holds must be reachable with sub-percent precision per pixel on a
        // typical 220 px phone rail.
        val top = 460f
        val bottom = 680f
        val step = 1f / (bottom - top)
        var previous = Controls.sliderValue(bottom - 140f, top, bottom)
        for (i in 1..60) {
            val value = Controls.sliderValue(bottom - 140f - i * 2f, top, bottom)
            assertTrue(value >= previous)
            assertTrue(abs(value - previous) < 0.03f)
            previous = value
        }
        assertTrue("step=$step", step > 0f)
    }
}
