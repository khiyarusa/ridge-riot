package com.qoder.climbcar.game

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class CarTest {

    private val terrain = Terrain(2024)

    private fun run(car: Car, seconds: Float, gas: Boolean, brake: Boolean) {
        val steps = (seconds * 120f).toInt()
        repeat(steps) { car.update(1f / 120f, gas, brake) }
    }

    private fun airborneCar(): Car = Car(terrain, 4f).apply {
        teleport(4f, -30f, 0f, 0f, 0f)
    }

    @Test
    fun carSettlesOnFlatGroundWithoutInput() {
        val car = Car(terrain, 4f)
        run(car, 3f, gas = false, brake = false)

        val restingWheelY = terrain.surfaceY(car.x) - Car.WHEEL_Y - Car.WHEEL_RADIUS
        assertTrue("car should rest on the ground", abs(car.y - restingWheelY) < 0.12f)
        assertTrue(car.rearGrounded || car.frontGrounded)
        assertFalse(car.crashed)
    }

    @Test
    fun gasAcceleratesTheCarOnFlatGround() {
        val car = Car(terrain, 4f)
        run(car, 2f, gas = true, brake = false)
        assertTrue("vx=${car.vx}", car.vx > 2f)
        assertFalse(car.crashed)
    }

    @Test
    fun brakeSlowsTheCarDown() {
        val car = Car(terrain, 4f)
        run(car, 0.5f, gas = false, brake = false)
        car.vx = 10f
        run(car, 1f, gas = false, brake = true)
        assertTrue("vx after braking=${car.vx}", car.vx < 3f)
    }

    @Test
    fun holdingBothPedalsOnGroundDoesNotAccelerate() {
        val car = Car(terrain, 4f)
        run(car, 2f, gas = true, brake = true)
        assertTrue("vx=${car.vx}", abs(car.vx) < 1f)
    }

    @Test
    fun gasInTheAirPitchesTheNoseUp() {
        val car = airborneCar()
        run(car, 0.5f, gas = true, brake = false)
        assertTrue("gas should rotate nose up, omega=${car.angularVelocity}", car.angularVelocity < -0.5f)
        assertTrue("angle=${car.angle}", car.angle < -0.1f)
    }

    @Test
    fun brakeInTheAirPitchesTheNoseDown() {
        val car = airborneCar()
        run(car, 0.5f, gas = false, brake = true)
        assertTrue("brake should rotate nose down, omega=${car.angularVelocity}", car.angularVelocity > 0.5f)
        assertTrue("angle=${car.angle}", car.angle > 0.1f)
    }

    @Test
    fun airPitchTorqueIsProportionalToSliderAndCancelsWhenBothHeld() {
        val low = airborneCar()
        val high = airborneCar()
        repeat(40) {
            low.update(1f / 120f, 0.2f, 0f)
            high.update(1f / 120f, 0.8f, 0f)
        }
        assertTrue("proportional: low=${low.angularVelocity} high=${high.angularVelocity}",
            abs(high.angularVelocity) > abs(low.angularVelocity) * 2.5f)
        val both = Car(terrain, 4f)
        both.teleport(4f, -30f, angle = 0.6f, vx = 5f, vy = 0f)
        run(both, 1f, gas = true, brake = true)
        assertTrue("gas+brake nearly cancel: omega=${both.angularVelocity}", abs(both.angularVelocity) < 0.5f)
    }

    @Test
    fun airPitchAuthorityIsIndependentOfForwardSpeed() {
        val slow = airborneCar()
        val fast = Car(terrain, 4f)
        fast.teleport(4f, -30f, angle = 0f, vx = 25f, vy = 0f)
        repeat(60) {
            slow.update(1f / 120f, 0.7f, 0f)
            fast.update(1f / 120f, 0.7f, 0f)
        }
        assertTrue("slow=${slow.angularVelocity} fast=${fast.angularVelocity}",
            abs(slow.angularVelocity - fast.angularVelocity) < 0.05f)
    }

    @Test
    fun gravityPullsTheCarDownWhenAirborne() {
        val car = airborneCar()
        run(car, 0.5f, gas = false, brake = false)
        assertTrue("vy=${car.vy}", car.vy > 3f)
        assertTrue("y=${car.y}", car.y > -30f)
    }

    @Test
    fun simulationStaysFiniteWithRandomInput() {
        val car = Car(terrain, 4f)
        val random = Random(11)
        repeat(120 * 30) {
            car.update(1f / 120f, random.nextBoolean(), random.nextBoolean())
            assertTrue("x=${car.x}", car.x.isFinite())
            assertTrue("y=${car.y}", car.y.isFinite())
            assertTrue("angle=${car.angle}", car.angle.isFinite())
            assertTrue("vx=${car.vx}", car.vx.isFinite())
            assertTrue("vy=${car.vy}", car.vy.isFinite())
            assertTrue("angularVelocity=${car.angularVelocity}", car.angularVelocity.isFinite())
        }
    }

    @Test
    fun carCanClimbTheFirstRamp() {
        val car = Car(terrain, 60f)
        car.teleport(60f, terrain.surfaceY(60f) - 0.7f, 0f, 14f, 0f)
        run(car, 6f, gas = true, brake = false)
        assertTrue("car should make progress, x=${car.x}", car.x > 100f)
    }

    @Test
    fun fullGasOnTheStartStraightDoesNotFlip() {
        val car = Car(terrain, 4f)
        run(car, 3f, gas = true, brake = false)
        assertFalse("car flipped at full throttle", car.crashed)
        assertTrue("angle=${car.angle}", abs(car.angle) < 0.8f)
    }

    @Test
    fun bothAxlesAreDrivenUnderThrottle() {
        val car = Car(terrain, 4f)
        run(car, 0.5f, gas = true, brake = false)
        assertTrue("rear=${car.wheelOmegaRear}", car.wheelOmegaRear > 1f)
        assertTrue("front=${car.wheelOmegaFront}", car.wheelOmegaFront > 1f)
        assertTrue("slip=${car.rearSlipSpeed}", car.rearSlipSpeed.isFinite())
    }

    @Test
    fun tireSlipStaysFiniteAndWheelsDoNotFreeze() {
        val car = Car(terrain, 4f)
        run(car, 1f, gas = true, brake = false)
        val rolling = car.wheelOmegaRear
        assertTrue("slip=${car.rearSlipSpeed}", car.rearSlipSpeed.isFinite())
        assertTrue(rolling > 0f)
        run(car, 0.4f, gas = false, brake = true)
        assertTrue("wheel should lock under braking", abs(car.wheelOmegaRear) < rolling)
    }

    @Test
    fun resetReturnsTheCarToTheStart() {
        val car = Car(terrain, 4f)
        run(car, 3f, gas = true, brake = false)
        car.reset()
        assertTrue(abs(car.x - 4f) < 0.001f)
        assertTrue(abs(car.vx) < 0.001f)
        assertFalse(car.crashed)
    }

    @Test
    fun corruptVelocityRecoversToTheLastSafeSpot() {
        val car = Car(terrain, 4f)
        run(car, 0.5f, gas = false, brake = false)
        val safeX = car.x

        car.vx = Float.NaN
        car.update(1f / 120f, gas = false, brake = false)

        assertTrue("x=${car.x}", car.x.isFinite())
        assertTrue("y=${car.y}", car.y.isFinite())
        assertTrue("vx=${car.vx}", car.vx.isFinite())
        assertTrue("angle=${car.angle}", car.angle.isFinite())
        assertTrue(abs(car.x - safeX) < 0.01f)
        assertFalse("recovery must not kill the run", car.crashed)
    }

    @Test
    fun angleWrapsIntoTheMinusPiPiRange() {
        val car = Car(terrain, 4f)
        car.teleport(4f, -30f, angle = 10f)
        car.update(1f / 120f, gas = false, brake = false)
        assertTrue("angle=${car.angle}", abs(car.angle) <= kotlin.math.PI.toFloat() + 0.0001f)
    }

    @Test
    fun landingOnTheRoofReportsRoofCrash() {
        val car = Car(terrain, 4f)
        val ground = terrain.surfaceY(4f)
        car.teleport(4f, ground - 0.4f, angle = kotlin.math.PI.toFloat())
        car.update(1f / 120f, gas = false, brake = false)

        assertTrue("roof contact should end the run", car.crashed)
        assertTrue("cause=${car.crashCause}", car.crashCause == CrashCause.ROOF)
    }

    @Test
    fun hangingUpsideDownTooLongReportsFlipCrash() {
        val car = Car(terrain, 4f)
        car.teleport(4f, -40f, angle = 2.2f)
        run(car, 1.5f, gas = false, brake = false)

        assertTrue("flip timer should end the run", car.crashed)
        assertTrue("cause=${car.crashCause}", car.crashCause == CrashCause.FLIP)
    }

    @Test
    fun resetClearsCrashCause() {
        val car = Car(terrain, 4f)
        val ground = terrain.surfaceY(4f)
        car.teleport(4f, ground - 0.4f, angle = kotlin.math.PI.toFloat())
        car.update(1f / 120f, gas = false, brake = false)
        assertTrue(car.crashed)

        car.reset()
        assertFalse(car.crashed)
        assertTrue(car.crashCause == CrashCause.NONE)
    }
}
