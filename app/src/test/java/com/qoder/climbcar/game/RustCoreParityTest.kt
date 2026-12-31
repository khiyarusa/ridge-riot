package com.qoder.climbcar.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Exercises the shipped Rust simulation core when a host build is supplied via
 * `-Dridge.native.lib=/path/libridge_core_host.so`; otherwise it verifies the
 * Kotlin fallback produces the same deterministic contracts.
 */
class RustCoreParityTest {

    @Test
    fun nativeCoreDrivesSuspensionJumpAndFuelWhenAvailable() {
        val native = NativeCore.ensureLoaded()
        val terrain = Terrain(2024, Biome.MEADOW)
        val car = Car(terrain, 4f, 1f, 1f, CarProfile.CORAL)
        // Flat start settles under gravity and suspension.
        repeat(240) { car.update(1f / 120f, 1f, 0f) }
        assertTrue("car should roll forward on both cores x=${car.x}", car.x > 7f)
        assertTrue("state finite", car.x.isFinite() && car.y.isFinite() && abs(car.angle) < 2f)
        assertTrue("suspension compression is bounded", car.rearCompression in 0f..0.17f)

        // Airborne: gas pitches the nose up with authority proportional to the slider.
        car.teleport(97f, terrain.surfaceY(97f) - 5.2f, 0.18f, 12f, -1.2f)
        val angle0 = car.angle
        repeat(60) { car.update(1f / 120f, 0.5f, 0f) }
        assertTrue("air gas pitches nose up", car.angle < angle0 - 0.05f)

        // Landing settles back onto the terrain.
        car.teleport(40f, terrain.surfaceY(40f) - 2.5f, 0f, 8f, 0f)
        var landed = false
        repeat(180) {
            car.update(1f / 120f, 0.2f, 0f)
            if (car.rearGrounded || car.frontGrounded) landed = true
        }
        assertTrue("car should land", landed)
        assertFalse("no false crash on a flat drop", car.crashed)

        val fuel0 = 100f
        if (native) {
            val f1 = NativeCore.nativeFuelStep(fuel0, 100f, 1f, 1f, 5000f, 20f, 1f)
            assertEquals(f1, NativeCore.nativeFuelStep(fuel0, 100f, 1f, 1f, 5000f, 20f, 1f), 0f)
            assertTrue(f1 in 80f..100f)
            assertTrue(NativeCore.nativePickupHit(0.5f, 0f, 0f, 0f, 1f))
            assertFalse(NativeCore.nativePickupHit(2f, 0f, 0f, 0f, 1f))
        } else {
            // Without a host native library the Kotlin simulation path above already
            // verified the fallback; JNI entry points must not be called directly.
            assertFalse(NativeCore.available)
        }
    }
}
