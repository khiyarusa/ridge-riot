package com.qoder.climbcar.game

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Stage 02 Rust-vs-Kotlin core gate benchmark. Same workloads as
 * tools/rust-bench (release): 2,000,000 terrain samples, and 3,000 warm-up +
 * 20,000 measured CORAL car steps on meadow seed 2024 with full throttle.
 * Host JVM numbers only; never presented as device numbers.
 */
class Stage02CoreBenchTest {

    @Test
    fun printsTerrainAndPhysicsBenchForRustComparison() {
        val terrain = Terrain(2024, Biome.MEADOW)
        var acc = 0f
        for (i in 0 until 10_000) acc += terrain.surfaceY(i * 0.37f)
        val samples = 2_000_000
        val t0 = System.nanoTime()
        for (i in 0 until samples) acc += terrain.surfaceY(i * 0.37f)
        val terrainNs = (System.nanoTime() - t0).toDouble() / samples
        println("KOTLIN_BENCH terrain_samples=$samples ns_per_sample=%.3f".format(terrainNs))
        assertTrue(acc.isFinite())

        repeat(2) { round ->
            val car = Car(terrain, 4f, CarProfile.CORAL.engineScale, CarProfile.CORAL.gripScale, CarProfile.CORAL)
            repeat(3000) { car.update(1f / 120f, true, false) }
            val steps = 20_000
            val start = System.nanoTime()
            repeat(steps) { car.update(1f / 120f, true, false) }
            val perStepMs = (System.nanoTime() - start).toDouble() / 1_000_000.0 / steps
            println(
                "KOTLIN_BENCH physics_round${round + 1} steps=$steps ms_per_step=%.6f x_final=%.3f y_final=%.3f"
                    .format(perStepMs, car.x, car.y)
            )
            assertTrue(perStepMs > 0.0 && perStepMs < 1.5)
        }
    }
}
