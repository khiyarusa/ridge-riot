package com.qoder.climbcar.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveMathTest {

    @Test
    fun gearBoundariesAreInclusiveAtTheTop() {
        assertEquals(0, DriveMath.gearFor(0f))
        assertEquals(0, DriveMath.gearFor(17f))
        assertEquals(1, DriveMath.gearFor(17.01f))
        assertEquals(1, DriveMath.gearFor(30f))
        assertEquals(2, DriveMath.gearFor(31f))
        assertEquals(6, DriveMath.gearFor(100f))
    }

    @Test
    fun gearIsClampedForNegativeAndInsaneSpeeds() {
        assertEquals(0, DriveMath.gearFor(-50f))
        assertEquals(6, DriveMath.gearFor(900f))
        assertEquals(0, DriveMath.gearFor(Float.NaN))
    }

    @Test
    fun gearLowAndWithinGearDescribeTheCurrentBand() {
        assertEquals(0f, DriveMath.gearLow(0), 0.0001f)
        assertEquals(17f, DriveMath.gearLow(1), 0.0001f)
        assertEquals(86f, DriveMath.gearLow(6), 0.0001f)
        assertEquals(0.5f, DriveMath.withinGear(23.5f, 1), 0.0001f)
        assertEquals(0f, DriveMath.withinGear(0f, 0), 0.0001f)
        assertEquals(1f, DriveMath.withinGear(500f), 0.0001f)
    }

    @Test
    fun engineRateRisesInsideAGearAndStaysInRange() {
        val idle = DriveMath.engineRate(0f, false)
        val revved = DriveMath.engineRate(16f, true)
        assertTrue("idle=$idle revved=$revved", revved > idle)
        assertTrue(idle >= 0.72f)
        assertTrue(DriveMath.engineRate(500f, true) <= 1.65f)
        assertTrue(DriveMath.engineRate(-20f, false).isFinite())
    }
}
