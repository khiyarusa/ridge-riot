package com.qoder.climbcar.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs

/**
 * Evidence tests for the hill-climb physics rewrite:
 *  - partial throttle genuinely holds/climbs, below-threshold rolls back
 *  - excess throttle breaks traction / wheelspins
 *  - spring+damper suspension compresses and settles on landing
 *  - weight transfer sign: acceleration -> rear load, braking -> front load
 *  - airborne gas/brake pitch torque proportional to slider, flip & bad-landing crash
 *  - fuel burn and garage upgrades measurably change physics parameters
 */
class RealPhysicsTest {

    private val terrain = Terrain(2024, Biome.MEADOW)

    private fun carAt(x: Float, profile: CarProfile = CarProfile.CORAL, tuning: Tuning = Tuning()): Car =
        Car(
            terrain, x,
            profile.engineScale * tuning.engineScale,
            profile.gripScale * tuning.gripScale,
            profile,
            profile.suspensionScale * tuning.suspensionScale
        ).apply {
            teleport(x, terrain.surfaceY(x) - Car.WHEEL_Y - Car.WHEEL_RADIUS, 0f, 0f, 0f)
        }

    @Test
    fun partialThrottleHoldsAndClimbsWhileLowThrottleRollsBack() {
        val startX = 248f
        val gases = floatArrayOf(0.10f, 0.20f, 0.30f, 0.40f, 0.50f, 1.0f)
        val deltas = FloatArray(gases.size)
        for ((i, gas) in gases.withIndex()) {
            val car = carAt(startX)
            repeat(360) { car.update(1f / 120f, gas, 0f) }
            deltas[i] = car.x - startX
        }
        println("PHYS_EVIDENCE partial_climb startX=$startX slopes=${"%.2f".format(terrain.slopeAt(startX))} " +
            gases.indices.joinToString(" ") { "gas=${gases[it]} dx=${"%.2f".format(deltas[it])}" })

        assertTrue("10% gas must roll back on the steep hill: dx=${deltas[0]}", deltas[0] < -0.5f)
        assertTrue("40% gas must feather upward: dx=${deltas[3]}", deltas[3] > 4f)
        assertTrue("50% gas climbs further than 40%", deltas[4] > deltas[3])
        assertTrue("full throttle climbs further than partial", deltas[5] > deltas[4])
        val partial = carAt(startX)
        repeat(360) { partial.update(1f / 120f, 0.40f, 0f) }
        assertFalse(partial.crashed)
        assertTrue("feathered climb is steady, vx=${partial.vx}", partial.vx in 0.3f..12f)
    }

    @Test
    fun excessThrottleBreaksTractionAndSpinsWheels() {
        fun run(gas: Float): Pair<Float, Float> {
            val car = Car(terrain, 210f).apply {
                teleport(210f, terrain.surfaceY(210f) - Car.WHEEL_Y - Car.WHEEL_RADIUS, 0f, 5f, 0f)
            }
            var maxSlip = 0f
            repeat(480) {
                car.update(1f / 120f, gas, 0f)
                maxSlip = maxOf(maxSlip, car.rearSlipSpeed, car.frontSlipSpeed)
            }
            return maxSlip to car.x
        }
        val (partialSlip, partialX) = run(0.40f)
        val (fullSlip, fullX) = run(1.0f)
        println("PHYS_EVIDENCE wheelspin slope=${"%.2f".format(terrain.slopeAt(210f))} " +
            "partial40_slip=${"%.2f".format(partialSlip)} full_slip=${"%.2f".format(fullSlip)} " +
            "partial_x=${"%.2f".format(partialX)} full_x=${"%.2f".format(fullX)}")
        assertTrue("partial slip=$partialSlip", partialSlip > 0.1f)
        assertTrue("full throttle spins much more: full=$fullSlip partial=$partialSlip",
            fullSlip > partialSlip * 1.3f)
    }

    @Test
    fun suspensionCompressesOnLandingAndSettles() {
        val drop = carAt(4f).apply {
            teleport(4f, terrain.surfaceY(4f) - Car.WHEEL_Y - Car.WHEEL_RADIUS - 1.2f, 0f, 0f, 0f)
        }
        var maxComp = 0f
        var settledComp = 0f
        repeat(300) { step ->
            drop.update(1f / 120f, 0f, 0f)
            maxComp = maxOf(maxComp, drop.rearCompression, drop.frontCompression)
            if (step == 299) settledComp = drop.rearCompression
        }
        println("PHYS_EVIDENCE suspension_drop_1.2m max_comp=${"%.4f".format(maxComp)} " +
            "settled_comp=${"%.4f".format(settledComp)} land_impact=${"%.2f".format(drop.landImpact)}")
        assertTrue("suspension must compress over a bump/drop: $maxComp", maxComp > 0.04f)
        assertTrue("settles lower than peak: settled=$settledComp peak=$maxComp", settledComp < maxComp)
        assertFalse(drop.crashed)
    }

    @Test
    fun weightTransferSignFollowsAccelerationAndBraking() {
        val accel = carAt(4f)
        repeat(120) { accel.update(1f / 120f, 1f, 0f) }
        val accelRear = accel.rearLoad
        val accelFront = accel.frontLoad
        val accelX = accel.longitudinalAccel

        val brake = carAt(4f)
        repeat(180) { brake.update(1f / 120f, 0.9f, 0f) }
        repeat(45) { brake.update(1f / 120f, 0f, 1f) }
        val brakeRear = brake.rearLoad
        val brakeFront = brake.frontLoad
        val brakeX = brake.longitudinalAccel

        println("PHYS_EVIDENCE weight_transfer accel=${"%.2f".format(accelX)}m/s2 " +
            "rear=${"%.0f".format(accelRear)}N front=${"%.0f".format(accelFront)}N | " +
            "brake=${"%.2f".format(brakeX)}m/s2 rear=${"%.0f".format(brakeRear)}N front=${"%.0f".format(brakeFront)}N")
        assertTrue("accelerating rear load must exceed front: rear=$accelRear front=$accelFront",
            accelRear > accelFront)
        assertTrue("braking front load must exceed rear: front=$brakeFront rear=$brakeRear",
            brakeFront > brakeRear)
        assertTrue("braking decelerates: $brakeX", brakeX < -0.5f)
        println("PHYS_EVIDENCE body_pitch accel=${"%.3f".format(accel.bodyPitch)} brake=${"%.3f".format(brake.bodyPitch)}")
        assertTrue("acceleration squats rear (bodyPitch negative): ${accel.bodyPitch}", accel.bodyPitch < -0.02f)
        assertTrue("braking dives nose (bodyPitch positive): ${brake.bodyPitch}", brake.bodyPitch > 0.02f)
    }

    @Test
    fun airbornePitchTorqueScalesWithSliderAndBadLandingCrashes() {
        fun air(gas: Float, brake: Float): Car = Car(terrain, 4f).apply {
            teleport(4f, -30f, 0f, 0f, 0f)
        }.also { car -> repeat(40) { car.update(1f / 120f, gas, brake) } }

        val gasLow = air(0.2f, 0f)
        val gasHigh = air(0.8f, 0f)
        val brakeHigh = air(0f, 0.8f)
        println("PHYS_EVIDENCE air_pitch gas20_omega=${"%.3f".format(gasLow.angularVelocity)} " +
            "gas80_omega=${"%.3f".format(gasHigh.angularVelocity)} brake80_omega=${"%.3f".format(brakeHigh.angularVelocity)}")
        assertTrue(gasHigh.angularVelocity < -0.5f)
        assertTrue(abs(gasHigh.angularVelocity) > abs(gasLow.angularVelocity) * 2.5f)
        assertTrue(brakeHigh.angularVelocity > 0.5f)

        // Roof/driver impact after a bad landing angle at speed ends the run.
        val bad = Car(terrain, 4f).apply {
            teleport(4f, terrain.surfaceY(4f) - 2.0f, PI.toFloat(), 6f, 10f)
        }
        var crashed = false
        repeat(120) {
            bad.update(1f / 120f, 0f, 0f)
            if (bad.crashed) crashed = true
        }
        assertTrue("roof landing must crash", crashed)
        assertEquals(CrashCause.ROOF, bad.crashCause)

        // Staying inverted in the air trips flip detection.
        val flip = Car(terrain, 4f).apply {
            teleport(4f, -40f, 2.2f, 0f, 0f)
        }
        repeat(200) { flip.update(1f / 120f, 0f, 0f) }
        assertTrue("flip timer should crash", flip.crashed)
        assertEquals(CrashCause.FLIP, flip.crashCause)
    }

    @Test
    fun fuelBurnAndUpgradesChangePhysicsMeasurably() {
        val lowGasBurn = burn(0.15f)
        val fullGasBurn = burn(1.0f)
        println("PHYS_EVIDENCE fuel_burn gas15=${"%.2f".format(lowGasBurn)} gas100=${"%.2f".format(fullGasBurn)}")
        assertTrue("full throttle burns more fuel", fullGasBurn > lowGasBurn * 2.5f)

        val stock = carAt(4f)
        val built = Car(
            terrain, 4f,
            CarProfile.CORAL.engineScale * Tuning(engine = 4, tires = 4, suspension = 4, fuel = 4).engineScale,
            CarProfile.CORAL.gripScale * Tuning(engine = 4, tires = 4, suspension = 4, fuel = 4).gripScale,
            CarProfile.CORAL,
            CarProfile.CORAL.suspensionScale * Tuning(engine = 4, tires = 4, suspension = 4, fuel = 4).suspensionScale
        )
        repeat(120) {
            stock.update(1f / 120f, 0.8f, 0f)
            built.update(1f / 120f, 0.8f, 0f)
        }
        val t4 = Tuning(engine = 4, tires = 4, suspension = 4, fuel = 4)
        println("PHYS_EVIDENCE upgrades stock_vx=${"%.2f".format(stock.vx)} built_vx=${"%.2f".format(built.vx)} " +
            "engineScale=${"%.2f".format(t4.engineScale)} gripScale=${"%.2f".format(t4.gripScale)} " +
            "suspScale=${"%.2f".format(t4.suspensionScale)} tank=${"%.1f".format(t4.fuelCapacity)} " +
            "burnFactor=${"%.2f".format(t4.fuelBurn)}")
        assertTrue("upgraded engine accelerates faster: built=${built.vx} stock=${stock.vx}", built.vx > stock.vx + 0.3f)
        assertTrue(t4.gripScale > 1.15f && t4.suspensionScale > 1.2f && t4.fuelCapacity > 140f && t4.fuelBurn < 0.8f)
    }


    private fun burn(gas: Float): Float {
        var fuel = 100f
        val dt = 1f / 60f
        repeat(600) {
            fuel = if (NativeCore.ensureLoaded()) {
                NativeCore.nativeFuelStep(fuel, 100f, dt, gas, 4200f, 15f, 1f)
            } else {
                val rpmFactor = 0.55f + 0.65f * ((4200f - DriveMath.IDLE_RPM) /
                    (DriveMath.REDLINE_RPM - DriveMath.IDLE_RPM)).coerceIn(0f, 1f)
                val load = 0.45f + gas * 2.45f * rpmFactor + (15f / 30f).coerceIn(0f, 1f) * 0.35f
                (fuel - load * dt).coerceAtLeast(0f)
            }
        }
        return 100f - fuel
    }

    @Test
    fun perWheelSuspensionCompressesIndependently() {
        // Angle +0.45 rad drops the front wheel toward the ground while the rear
        // wheel stays well above it: only the front should compress.
        val frontOnly = Car(terrain, 4f).apply {
            teleport(4f, terrain.surfaceY(4f) - 0.916f, 0.45f, 0f, 0f)
        }
        frontOnly.update(1f / 120f, 0f, 0f)
        println("PHYS_EVIDENCE per_wheel_front frontComp=${"%.4f".format(frontOnly.frontCompression)} " +
            "rearComp=${"%.4f".format(frontOnly.rearCompression)} fg=${frontOnly.frontGrounded} rg=${frontOnly.rearGrounded}")
        assertTrue("front wheel should compress", frontOnly.frontCompression > 0.01f)
        assertTrue("rear wheel should stay uncompressed", frontOnly.rearCompression < 0.001f)
        assertTrue(frontOnly.frontGrounded && !frontOnly.rearGrounded)

        val rearOnly = Car(terrain, 4f).apply {
            teleport(4f, terrain.surfaceY(4f) - 0.916f, -0.45f, 0f, 0f)
        }
        rearOnly.update(1f / 120f, 0f, 0f)
        println("PHYS_EVIDENCE per_wheel_rear rearComp=${"%.4f".format(rearOnly.rearCompression)} " +
            "frontComp=${"%.4f".format(rearOnly.frontCompression)} rg=${rearOnly.rearGrounded} fg=${rearOnly.frontGrounded}")
        assertTrue("rear wheel should compress", rearOnly.rearCompression > 0.01f)
        assertTrue("front wheel should stay uncompressed", rearOnly.frontCompression < 0.001f)
        assertTrue(rearOnly.rearGrounded && !rearOnly.frontGrounded)
    }

    @Test
    fun wheelspinEmitsMoreDustParticlesThanFeatheredClimb() {
        fun dustCount(gas: Float): Pair<Int, Float> {
            val world = GameWorld(terrain, CarProfile.CORAL)
            world.startRun()
            world.particleScale = 1f
            world.car.teleport(230f, terrain.surfaceY(230f) - Car.WHEEL_Y - Car.WHEEL_RADIUS, 0f, 4f, 0f)
            var maxSlip = 0f
            repeat(240) {
                world.update(1f / 120f, gas, 0f, 18f, 8f)
                maxSlip = maxOf(maxSlip, world.car.rearSlipSpeed, world.car.frontSlipSpeed)
            }
            return world.particles.size to maxSlip
        }
        val (lowCount, lowSlip) = dustCount(0.40f)
        val (highCount, highSlip) = dustCount(1.0f)
        println("PHYS_EVIDENCE dust_proportional low_slip=${"%.2f".format(lowSlip)} low_particles=$lowCount " +
            "high_slip=${"%.2f".format(highSlip)} high_particles=$highCount")
        assertTrue("high throttle should spin more: high=$highSlip low=$lowSlip", highSlip > lowSlip * 1.3f)
        assertTrue("high wheelspin should emit more particles: high=$highCount low=$lowCount", highCount > lowCount)
    }

    @Test
    fun threeRoutesHaveDistinctSurfaceLogicAndGrip() {
        val rosters = Biome.values().associateWith { biome ->
            val t = Terrain(2024 + biome.seedOffset, biome)
            val kinds = (0..1200).map { t.surfaceKindAt(it.toFloat()) }.toSet()
            kinds
        }
        println("PHYS_EVIDENCE routes " + rosters.entries.joinToString(" | ") { (b, k) ->
            "${b.id}:grip=${b.grip} goal=${b.goalDistance}m kinds=${k.joinToString(","){it.name}}"
        })
        val meadow = rosters[Biome.MEADOW]!!
        val desert = rosters[Biome.DESERT]!!
        val snow = rosters[Biome.SNOW]!!
        assertTrue(meadow.containsAll(setOf(SurfaceKind.GRASS, SurfaceKind.DIRT)))
        assertTrue(desert.containsAll(setOf(SurfaceKind.SAND, SurfaceKind.ROCK)))
        assertTrue(snow.containsAll(setOf(SurfaceKind.ICE, SurfaceKind.ROCK)))
        assertTrue(Biome.MEADOW.grip > Biome.DESERT.grip && Biome.DESERT.grip > Biome.SNOW.grip)
        assertTrue(Biome.MEADOW.goalDistance < Biome.DESERT.goalDistance && Biome.DESERT.goalDistance < Biome.SNOW.goalDistance)
    }

    @Test
    fun variedSurfacesExistWithDistinctGrip() {
        val meadowKinds = (0..1200).map { Terrain(2024, Biome.MEADOW).surfaceKindAt(it.toFloat()) }.toSet()
        val desertKinds = (0..1200).map { Terrain(2024, Biome.DESERT).surfaceKindAt(it.toFloat()) }.toSet()
        assertTrue(meadowKinds.containsAll(setOf(SurfaceKind.GRASS, SurfaceKind.DIRT)))
        assertTrue(desertKinds.containsAll(setOf(SurfaceKind.SAND, SurfaceKind.ROCK)))
        val grass = Car(terrain, 4f)
        // Surface factors are observable through the tire compound trade-offs.
        assertTrue(TireType.OFFROAD.gripFactor(SurfaceKind.SAND) > TireType.SPORT.gripFactor(SurfaceKind.SAND))
        assertTrue(TireType.SPORT.gripFactor(SurfaceKind.ROCK) > TireType.SPORT.gripFactor(SurfaceKind.DIRT))
        assertTrue(grass.x.isFinite())
    }
}
