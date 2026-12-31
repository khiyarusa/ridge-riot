package com.qoder.climbcar.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Verifies that the analogue slider values really drive the simulation:
 * proportional torque/brake, proportional in-air wheel reaction, feathered
 * partial-throttle climbs, roll-back at zero, and extra wheelspin when the
 * driver asks for too much on a steep/loose climb.
 */
class AnalogPhysicsTest {

    private val terrain = Terrain(2024, Biome.MEADOW)

    private fun settled(): Car = Car(terrain, 4f, 1f, 1f, CarProfile.CORAL).also {
        repeat(60) { _ -> it.update(1f / 120f, 0f, 0f) }
    }

    @Test
    fun accelerationTracksAnalogThrottleProportionally() {
        val light = settled()
        val mid = settled()
        val heavy = settled()
        repeat(180) {
            light.update(1f / 120f, 0.25f, 0f)
            mid.update(1f / 120f, 0.50f, 0f)
            heavy.update(1f / 120f, 0.90f, 0f)
        }
        assertEquals(0.25f, light.throttle, 0.0001f)
        assertEquals(0.50f, mid.throttle, 0.0001f)
        assertEquals(0.90f, heavy.throttle, 0.0001f)
        assertTrue("light vx=${light.vx} mid vx=${mid.vx}", light.vx > 0.2f && mid.vx > light.vx * 1.4f)
        assertTrue("mid vx=${mid.vx} heavy vx=${heavy.vx}", heavy.vx > mid.vx * 1.15f)
        // Half throttle should be in the same ballpark as half of full throttle
        // speed (tire slip and drag keep it from being exactly linear).
        assertTrue("mid=${mid.vx} heavy=${heavy.vx}", mid.vx in (heavy.vx * 0.35f)..(heavy.vx * 0.85f))
    }

    @Test
    fun brakingForceTracksAnalogBrakeProportionally() {
        val coast = settled()
        val light = settled()
        val hard = settled()
        for (car in listOf(coast, light, hard)) {
            repeat(180) { car.update(1f / 120f, 0.7f, 0f) }
        }
        repeat(60) {
            coast.update(1f / 120f, 0f, 0f)
            light.update(1f / 120f, 0f, 0.25f)
            hard.update(1f / 120f, 0f, 0.90f)
        }
        assertEquals(0.25f, light.brakeInput, 0.0001f)
        assertEquals(0.90f, hard.brakeInput, 0.0001f)
        assertTrue("coast vx=${coast.vx}", coast.vx > light.vx)
        assertTrue("light vx=${light.vx} hard vx=${hard.vx}", light.vx > hard.vx)
    }

    @Test
    fun inAirWheelReactionScalesWithAnalogThrottle() {
        val low = Car(terrain, 4f, 1f, 1f, CarProfile.CORAL)
        val high = Car(terrain, 4f, 1f, 1f, CarProfile.CORAL)
        low.teleport(4f, -30f, 0f, 0f, 0f)
        high.teleport(4f, -30f, 0f, 0f, 0f)
        repeat(40) {
            low.update(1f / 120f, 0.2f, 0f)
            high.update(1f / 120f, 0.8f, 0f)
        }
        assertTrue("low omega=${low.angularVelocity}", abs(low.angularVelocity) > 0.001f)
        assertTrue(
            "high omega=${high.angularVelocity} should exceed low=${low.angularVelocity}",
            abs(high.angularVelocity) > abs(low.angularVelocity) * 1.8f
        )
        assertTrue("still no strong air steering", abs(high.angularVelocity) < 0.30f)
    }

    @Test
    fun partialThrottleFeathersUpTheHillWhileZeroThrottleRollsBack() {
        val startX = 248f
        val partial = Car(terrain, startX, 1f, 1f, CarProfile.CORAL).apply {
            teleport(startX, terrain.surfaceY(startX) - Car.WHEEL_Y - Car.WHEEL_RADIUS, 0f, 0f, 0f)
        }
        val idle = Car(terrain, startX, 1f, 1f, CarProfile.CORAL).apply {
            teleport(startX, terrain.surfaceY(startX) - Car.WHEEL_Y - Car.WHEEL_RADIUS, 0f, 0f, 0f)
        }
        val startPartial = partial.x
        repeat(360) {
            partial.update(1f / 120f, 0.40f, 0f)
            idle.update(1f / 120f, 0f, 0f)
        }
        assertFalse("partial throttle should not crash", partial.crashed)
        assertTrue("partial throttle should climb: x=${partial.x}", partial.x > startPartial + 6f)
        assertTrue("partial climb should be steady, not a launch: vx=${partial.vx}", partial.vx in 0.5f..12f)
        assertTrue("zero throttle should roll back down: x=${idle.x}", idle.x < startX - 1f)
        assertTrue("zero throttle rolls backwards: vx=${idle.vx}", idle.vx < -0.2f)
    }

    @Test
    fun excessiveThrottleSpinsWheelsMoreOnTheSteepHill() {
        fun maxSlip(gas: Float): Float {
            val car = Car(terrain, 210f, 1f, 1f, CarProfile.CORAL)
            car.teleport(210f, terrain.surfaceY(210f) - Car.WHEEL_Y - Car.WHEEL_RADIUS, 0f, 5f, 0f)
            var maxSlip = 0f
            repeat(480) {
                car.update(1f / 120f, gas, 0f)
                maxSlip = maxOf(maxSlip, car.rearSlipSpeed, car.frontSlipSpeed)
            }
            return maxSlip
        }
        val partial = maxSlip(0.40f)
        val full = maxSlip(1.0f)
        println("SLIP_BENCH partial=$partial full=$full")
        assertTrue("partial slip=$partial full=$full", partial > 0.1f)
        assertTrue("full throttle should lose more traction on the climb: full=$full partial=$partial", full > partial * 1.3f)
    }
}
