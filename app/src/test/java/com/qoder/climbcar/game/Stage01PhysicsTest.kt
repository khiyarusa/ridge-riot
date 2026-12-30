package com.qoder.climbcar.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/**
 * Stage 01 contracts: per-chassis physics, surface features, determinism and a
 * zero-allocation physics hot loop. All tests are deterministic JVM tests.
 */
class Stage01PhysicsTest {

    private fun car(profile: CarProfile, terrain: Terrain = Terrain(2024, Biome.MEADOW)) =
        Car(terrain, 4f, profile.engineScale, profile.gripScale, profile)

    @Test
    fun everyProfileHasDistinctPhysicalChassis() {
        val masses = CarProfile.values().map { it.mass }.toSet()
        val drivetrains = CarProfile.values().map { it.drivetrain }.toSet()
        val tires = CarProfile.values().map { it.tireType }.toSet()
        assertTrue("masses should differ", masses.size > 1)
        assertTrue("FWD/RWD/AWD should be represented", drivetrains.containsAll(setOf(Drivetrain.FWD, Drivetrain.RWD, Drivetrain.AWD)))
        assertTrue("tire compounds should differ", tires.size > 1)
        for (p in CarProfile.values()) {
            assertTrue("${p.id} mass", p.mass in 80f..260f)
            assertTrue("${p.id} inertia", p.inertia > 0f)
            assertTrue("${p.id} axles", p.frontAxle > 0.3f && p.rearAxle > 0.3f)
            assertTrue("${p.id} drive share", p.frontDriveShare in 0.01f..0.99f)
            assertTrue("${p.id} suspension", p.suspensionScale > 0.3f)
            assertTrue("${p.id} drag", p.dragScale > 0.3f)
        }
    }

    @Test
    fun drivetrainSendsTorqueToTheDrivenAxle() {
        val terrain = Terrain(2024, Biome.MEADOW)
        val rwd = car(CarProfile.MIDNIGHT, terrain)
        val fwd = car(CarProfile.MINT, terrain)
        rwd.teleport(4f, -30f, 0f, 0f, 0f)
        fwd.teleport(4f, -30f, 0f, 0f, 0f)
        repeat(24) {
            rwd.update(1f / 120f, true, false)
            fwd.update(1f / 120f, true, false)
        }
        assertTrue("RWD rear=${rwd.wheelOmegaRear} front=${rwd.wheelOmegaFront}", rwd.wheelOmegaRear > rwd.wheelOmegaFront * 2f)
        assertTrue("FWD front=${fwd.wheelOmegaFront} rear=${fwd.wheelOmegaRear}", fwd.wheelOmegaFront > fwd.wheelOmegaRear * 2f)
        assertTrue("air pedals still bounded", abs(rwd.angularVelocity) < 0.3f && abs(fwd.angularVelocity) < 0.3f)
    }

    @Test
    fun terrainFeaturesExistDeterministicallyInEveryBiome() {
        for (biome in Biome.values()) {
            val a = Terrain(2024, biome)
            val b = Terrain(2024, biome)
            val kinds = HashSet<SurfaceKind>()
            for (x in 0..1200) {
                kinds += a.surfaceKindAt(x.toFloat())
            }
            assertTrue("${biome.id} needs a bridge", kinds.contains(SurfaceKind.BRIDGE))
            assertTrue("${biome.id} needs water", kinds.contains(SurfaceKind.WATER))
            assertTrue("${biome.id} needs mud", kinds.contains(SurfaceKind.MUD))
            assertEquals(a.destructibles.size, b.destructibles.size)
            assertTrue("${biome.id} should have crates", a.destructibles.size >= 3)
            for (i in a.destructibles.indices) {
                assertEquals(a.destructibles[i].x, b.destructibles[i].x, 0f)
                assertEquals(a.destructibles[i].y, b.destructibles[i].y, 0f)
            }
        }
        assertTrue(
            "snow needs ice",
            (0..1200).any { Terrain(2024, Biome.SNOW).surfaceKindAt(it.toFloat()) == SurfaceKind.ICE }
        )
    }

    @Test
    fun cratesBreakOnceAndResetWithTheRun() {
        val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL)
        world.startRun()
        val crate = world.crates.first()
        world.car.teleport(crate.x, crate.y + 0.4f, 0f, 3f, 0f)
        repeat(4) { world.update(1f / 120f, false, false, 18f, 8f) }
        assertEquals(1, world.cratesBroken)
        assertFalse(crate.alive)
        repeat(10) { world.update(1f / 120f, false, false, 18f, 8f) }
        assertEquals("crate must not pay twice", 1, world.cratesBroken)

        world.restart()
        assertTrue(crate.alive)
        assertEquals(0, world.cratesBroken)
    }

    @Test
    fun sameSeedAndInputsProduceIdenticalTrajectoryHash() {
        val terrain = Terrain(2024, Biome.SNOW)
        val a = car(CarProfile.SAND, terrain)
        val b = car(CarProfile.SAND, terrain)
        val inputs = IntArray(120 * 6) { i ->
            val phase = i % 240
            when {
                phase < 130 -> 1
                phase < 150 -> 3
                phase < 205 -> 0
                else -> 2
            }
        }
        var hashA = 1125899906842597L
        var hashB = 1125899906842597L
        for (input in inputs) {
            val gas = input == 1 || input == 3
            val brake = input == 2 || input == 3
            a.update(1f / 120f, gas, brake)
            b.update(1f / 120f, gas, brake)
            hashA = 31L * hashA + java.lang.Float.floatToIntBits(a.x) + java.lang.Float.floatToIntBits(a.y)
            hashB = 31L * hashB + java.lang.Float.floatToIntBits(b.x) + java.lang.Float.floatToIntBits(b.y)
        }
        assertEquals("same inputs must hash identically", hashA, hashB)
        assertTrue(a.x.isFinite() && a.y.isFinite() && a.angle.isFinite())
    }

    @Test
    fun differentProfilesProduceDifferentTrajectories() {
        val terrain = Terrain(2024, Biome.MEADOW)
        val a = car(CarProfile.CORAL, terrain)
        val b = car(CarProfile.GHOST, terrain)
        repeat(240) {
            a.update(1f / 120f, true, false)
            b.update(1f / 120f, true, false)
        }
        assertNotEquals(a.x, b.x)
    }

    @Test
    fun randomInputStaysFiniteWithBoundedSuspensionForAllProfiles() {
        val random = Random(99)
        for (profile in CarProfile.values()) {
            val terrain = Terrain(2024 + profile.ordinal * 31, Biome.values()[profile.ordinal % Biome.values().size])
            val car = car(profile, terrain)
            repeat(120 * 20) {
                car.update(1f / 120f, random.nextFloat(), random.nextFloat())
                assertTrue(car.x.isFinite() && car.y.isFinite() && car.vx.isFinite() && car.vy.isFinite())
                assertTrue(car.angle.isFinite() && car.angularVelocity.isFinite())
                assertTrue("${profile.id} rear compression", car.rearCompression in 0f..0.17f)
                assertTrue("${profile.id} front compression", car.frontCompression in 0f..0.17f)
                assertTrue("${profile.id} wheel omega", abs(car.wheelOmegaRear) <= 140.01f && abs(car.wheelOmegaFront) <= 140.01f)
            }
        }
    }

    @Test
    fun physicsHotLoopAllocatesZeroBytesPerStep() {
        val terrain = Terrain(2024, Biome.MEADOW)
        val car = car(CarProfile.SAND, terrain)
        // Warm up JIT and class loading before measuring.
        repeat(4000) { car.update(1f / 120f, true, false) }
        val mx = Class.forName("java.lang.management.ManagementFactory")
            .getMethod("getThreadMXBean").invoke(null)
        val allocMethod = Class.forName("com.sun.management.ThreadMXBean")
            .getMethod("getThreadAllocatedBytes", java.lang.Long.TYPE)
        val threadId = Thread.currentThread().id
        val before = allocMethod.invoke(mx, threadId) as Long
        repeat(4000) {
            car.update(1f / 120f, true, false)
        }
        val allocated = (allocMethod.invoke(mx, threadId) as Long) - before
        assertTrue("physics allocated $allocated bytes over 4000 steps", allocated < 1024L)
    }

    @Test
    fun physicsStepStaysFarBelowBudgetOnHostJvm() {
        val terrain = Terrain(2024, Biome.MEADOW)
        val car = car(CarProfile.CORAL, terrain)
        repeat(3000) { car.update(1f / 120f, true, false) }
        val start = System.nanoTime()
        val steps = 20000
        repeat(steps) { car.update(1f / 120f, true, false) }
        val elapsedMs = (System.nanoTime() - start) / 1_000_000.0
        val perStepMs = elapsedMs / steps
        println("PHYSICS_BENCH host_jvm_steps=$steps total_ms=%.3f ms_per_step=%.6f".format(elapsedMs, perStepMs))
        assertTrue("step $perStepMs ms exceeds 1.5ms budget", perStepMs < 1.5)
    }

    @Test
    fun terrainSurfaceIsContinuousAndDeterministicInEveryBiome() {
        for (biome in Biome.values()) {
            val a = Terrain(4242, biome)
            val b = Terrain(4242, biome)
            var previous = a.surfaceY(0f)
            var x = 0.25f
            while (x <= 1160f) {
                val y = a.surfaceY(x)
                assertEquals("${biome.id} determinism at $x", y, b.surfaceY(x), 0f)
                assertTrue("${biome.id} continuity at $x", abs(y - previous) < 0.75f)
                assertTrue("${biome.id} slope finite at $x", a.slopeAt(x).isFinite())
                previous = y
                x += 0.25f
            }
        }
    }

    @Test
    fun pickupsAndCratesAreSortedAndPlacedOnTheCourse() {
        for (biome in Biome.values()) {
            val terrain = Terrain(2024, biome)
            val coins = terrain.coinSpots
            assertTrue("${biome.id} coins", coins.size >= 20)
            for (i in 1 until coins.size) {
                assertTrue("${biome.id} coin order at $i", coins[i].x >= coins[i - 1].x)
            }
            for (coin in coins) assertTrue("${biome.id} coin above ground", coin.y <= terrain.surfaceY(coin.x) - 0.2f)

            val crates = terrain.destructibles
            assertTrue("${biome.id} crates", crates.size >= 3)
            for (i in 1 until crates.size) {
                assertTrue("${biome.id} crate order at $i", crates[i].x > crates[i - 1].x)
            }
            for (crate in crates) {
                val ground = terrain.surfaceY(crate.x)
                assertTrue("${biome.id} crate rests on ground", abs(crate.y - (ground - 0.42f)) < 0.01f)
            }
        }
    }

    @Test
    fun tireCompoundsAndSurfacesHaveReadableTradeOffs() {
        assertTrue(TireType.OFFROAD.gripFactor(SurfaceKind.MUD) > TireType.SPORT.gripFactor(SurfaceKind.MUD))
        assertTrue(TireType.SPORT.gripFactor(SurfaceKind.GROUND) > TireType.SPORT.gripFactor(SurfaceKind.ICE))
        assertTrue(TireType.OFFROAD.gripFactor(SurfaceKind.WATER) > TireType.ALL_TERRAIN.gripFactor(SurfaceKind.WATER))
        val snow = Terrain(2024, Biome.SNOW)
        assertTrue("ice patch is narrower than bridge", snow.surfaceKindAt(190f) == SurfaceKind.ICE)
        assertEquals(SurfaceKind.GROUND, snow.surfaceKindAt(0f))
    }
}
