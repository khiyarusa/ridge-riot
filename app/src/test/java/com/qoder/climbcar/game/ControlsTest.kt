package com.qoder.climbcar.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlsTest {

    @Test
    fun pedalAtTheBottomIsIdle() {
        assertEquals(0f, Controls.pedalValue(800f, 400f, 800f), 0.0001f)
    }

    @Test
    fun pedalAtTheTopIsFullThrottle() {
        assertEquals(1f, Controls.pedalValue(400f, 400f, 800f), 0.0001f)
    }

    @Test
    fun pedalInTheMiddleIsAboutHalf() {
        assertEquals(0.5f, Controls.pedalValue(600f, 400f, 800f), 0.01f)
    }

    @Test
    fun deadZoneKeepsTheThumbAtRest() {
        // 2 % of travel sits inside the dead zone.
        assertEquals(0f, Controls.pedalValue(792f, 400f, 800f), 0.0001f)
    }

    @Test
    fun valuesClampOutsideTheTrack() {
        assertEquals(0f, Controls.pedalValue(2000f, 400f, 800f), 0.0001f)
        assertEquals(1f, Controls.pedalValue(-2000f, 400f, 800f), 0.0001f)
    }

    @Test
    fun softAndSharpPresetsChangeTheResponseCurve() {
        val soft = Controls.pedalValue(600f, 400f, 800f, Controls.exponentFor(0))
        val normal = Controls.pedalValue(600f, 400f, 800f, Controls.exponentFor(1))
        val sharp = Controls.pedalValue(600f, 400f, 800f, Controls.exponentFor(2))
        assertTrue("soft=$soft normal=$normal", soft < normal)
        assertTrue("sharp=$sharp normal=$normal", sharp > normal)
    }

    @Test
    fun unknownSensitivityFallsBackToLinear() {
        assertEquals(1f, Controls.exponentFor(99), 0.0001f)
        assertEquals(1f, Controls.exponentFor(-3), 0.0001f)
    }

    @Test
    fun roundPedalResponseIsMonotonicAcrossPresets() {
        val soft = Controls.responseRateFor(0)
        val normal = Controls.responseRateFor(1)
        val sharp = Controls.responseRateFor(2)
        assertTrue("soft=$soft normal=$normal sharp=$sharp", soft < normal && normal < sharp)
        assertTrue(soft >= 4f && sharp <= 60f)
        assertEquals(normal, Controls.responseRateFor(99), 0.0001f)
    }

    @Test
    fun notchesCountTwentyFivePercentSteps() {
        assertEquals(0, Controls.notchesCrossed(0.10f, 0.20f))
        assertEquals(2, Controls.notchesCrossed(0.10f, 0.60f))
        assertEquals(4, Controls.notchesCrossed(0f, 1f))
    }

    @Test
    fun invalidTrackNeverDividesByZero() {
        assertEquals(0f, Controls.pedalValue(10f, 800f, 800f), 0.0001f)
        assertEquals(0f, Controls.pedalValue(10f, 900f, 800f), 0.0001f)
    }
}
