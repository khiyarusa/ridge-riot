package com.qoder.climbcar.game

import org.junit.Test
import kotlin.math.abs

/**
 * Headless play-through with a simple "keep the car level" driver.  This is not a
 * strict correctness test - it is a smoke test that the tuned physics can actually
 * clear the opening stretch of the course without flipping over immediately.
 */
class ProgressionTest {

    @Test
    fun simpleDriverMakesItPastTheFirstHills() {
        val terrain = Terrain(2024)
        val car = Car(terrain, 4f)
        var gas = true
        var brake = false
        var crashedAt = -1f
        var maxAngle = 0f

        repeat(120 * 90) {
            if (car.crashed) {
                if (crashedAt < 0f) crashedAt = car.x
                return@repeat
            }
            if (car.isAirborne) {
                when {
                    car.angle < -0.10f -> {
                        gas = false
                        brake = true
                    }
                    car.angle > 0.10f -> {
                        gas = true
                        brake = false
                    }
                    else -> {
                        gas = true
                        brake = true
                    }
                }
            } else {
                gas = true
                brake = car.angle > 0.55f
            }
            car.update(1f / 120f, gas, brake)
            maxAngle = maxOf(maxAngle, abs(car.angle))
        }

        println(
            "PROGRESSION distance=${car.x - 4f} crashedAt=$crashedAt " +
                "crashed=${car.crashed} maxAngle=$maxAngle speed=${car.speed} " +
                "x=${car.x} y=${car.y}"
        )
        // The driver is deliberately dumb; it must still get out of the start area.
        org.junit.Assert.assertTrue("car barely moved: x=${car.x}", car.x > 60f)
    }
}
