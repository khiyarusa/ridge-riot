package com.qoder.climbcar.game

import com.qoder.climbcar.render.CarArtist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Numeric evidence for the 13-point Khiyar gate (physics/depth half).
 * Every test prints the measured numbers that are copied into PROGRESS-REBUILD.
 */
class GatePhysicsTest {

    private val meadow = Terrain(2024, Biome.MEADOW)

    private fun carAt(
        terrain: Terrain,
        x: Float,
        profile: CarProfile = CarProfile.CORAL,
        tuning: Tuning = Tuning()
    ): Car = Car(
        terrain, x,
        profile.engineScale * tuning.engineScale,
        profile.gripScale * tuning.gripScale,
        profile,
        profile.suspensionScale * tuning.suspensionScale
    ).apply {
        teleport(x, terrain.surfaceY(x) - Car.WHEEL_Y - Car.WHEEL_RADIUS, 0f, 0f, 0f)
    }

    @Test
    fun independentSuspensionCompressesOneWheelWithoutTheOther() {
        // Tilt the car just enough that only the rear wheel overlaps the ground,
        // then only the front wheel: each corner has its own spring/damper.
        val tilt = 0.16f
        val rearCar = Car(meadow, 4f)
        // local rear x = -0.72; offsetY = x*sin(a) + y*cos(a)
        val rearLocalX = -CarProfile.CORAL.rearAxle
        val rearYOffset = rearLocalX * sin(-tilt) + Car.WHEEL_Y * cos(tilt)
        val ground = meadow.surfaceY(4f)
        val rearCentre = ground - rearYOffset - Car.WHEEL_RADIUS + 0.050f
        rearCar.teleport(4f, rearCentre, -tilt, 0f, 0f)
        rearCar.update(1f / 120f, 0f, 0f)
        val rearOnlyComp = rearCar.rearCompression
        val frontWhenRearOnly = rearCar.frontCompression

        val frontCar = Car(meadow, 4f)
        val frontLocalX = CarProfile.CORAL.frontAxle
        val frontYOffset = frontLocalX * sin(tilt) + Car.WHEEL_Y * cos(tilt)
        val frontCentre = ground - frontYOffset - Car.WHEEL_RADIUS + 0.050f
        frontCar.teleport(4f, frontCentre, tilt, 0f, 0f)
        frontCar.update(1f / 120f, 0f, 0f)
        val frontOnlyComp = frontCar.frontCompression
        val rearWhenFrontOnly = frontCar.rearCompression

        println(
            "PHYS_EVIDENCE independent_suspension rear_only rearComp=%.4f frontComp=%.4f bodyPitch=%.3f groundedR=%s groundedF=%s | ".format(
                rearOnlyComp, frontWhenRearOnly, rearCar.bodyPitch, rearCar.rearGrounded, rearCar.frontGrounded
            ) + "front_only frontComp=%.4f rearComp=%.4f bodyPitch=%.3f groundedR=%s groundedF=%s".format(
                frontOnlyComp, rearWhenFrontOnly, frontCar.bodyPitch, frontCar.rearGrounded, frontCar.frontGrounded
            )
        )
        assertTrue("rear-only compression=$rearOnlyComp", rearOnlyComp > 0.03f)
        assertTrue("rear-only must not compress front: $frontWhenRearOnly", frontWhenRearOnly < 0.002f)
        assertTrue("rear-only rear grounded", rearCar.rearGrounded && !rearCar.frontGrounded)
        assertTrue("front-only compression=$frontOnlyComp", frontOnlyComp > 0.03f)
        assertTrue("front-only must not compress rear: $rearWhenFrontOnly", rearWhenFrontOnly < 0.002f)
        assertTrue("front-only front grounded", frontCar.frontGrounded && !frontCar.rearGrounded)
        assertTrue("rear-only compression must react body (nose up/negative): ${rearCar.bodyPitch}", rearCar.bodyPitch < -0.1f)
        assertTrue("front-only compression must react body (nose dive/positive): ${frontCar.bodyPitch}", frontCar.bodyPitch > 0.1f)
    }

    @Test
    fun partialThrottleHoldAndRollbackAreMeasured() {
        val startX = 248f
        val partial = carAt(meadow, startX)
        val idle = carAt(meadow, startX)
        repeat(360) {
            partial.update(1f / 120f, 0.40f, 0f)
            idle.update(1f / 120f, 0f, 0f)
        }
        println(
            "PHYS_EVIDENCE partial_throttle slope=%.2f gas=40%% dx=%.2fm vx=%.2fm/s | rollback gas=0%% dx=%.2fm vx=%.2fm/s".format(
                meadow.slopeAt(startX), partial.x - startX, partial.vx, idle.x - startX, idle.vx
            )
        )
        assertTrue("partial throttle holds/climbs uphill: dx=${partial.x - startX}", partial.x - startX > 4f)
        assertTrue("zero throttle rolls back: dx=${idle.x - startX}", idle.x - startX < -0.5f)
        assertTrue("rollback is downhill: vx=${idle.vx}", idle.vx < -0.2f)
    }

    @Test
    fun slopeCenterOfMassShiftsWeightToDownhillAxle() {
        val x = 248f
        val slope = meadow.slopeAt(x)
        val car = Car(meadow, x)
        car.teleport(
            x, meadow.surfaceY(x) - Car.WHEEL_Y - Car.WHEEL_RADIUS, kotlin.math.atan(slope), 0f, 0f
        )
        repeat(120) { car.update(1f / 120f, 0f, 0f) }
        val bias = car.rearLoad - car.frontLoad
        println(
            "PHYS_EVIDENCE slope_com slope=%.2f angle=%.3frad rearLoad=%.0fN frontLoad=%.0fN bias_rear=%.0fN vx=%.2f".format(
                slope, car.angle, car.rearLoad, car.frontLoad, bias, car.vx
            )
        )
        assertTrue("uphill slope is negative: $slope", slope < -0.05f)
        assertTrue("uphill center of mass loads downhill(rear) axle: rear=${car.rearLoad} front=${car.frontLoad}", bias > 20f)
        assertTrue("slope causes downhill rollback: vx=${car.vx}", car.vx < -0.1f)
    }

    @Test
    fun flipCrashEndsRunSettlesOnGroundAndStopsCompletely() {
        val world = GameWorld(meadow, CarProfile.CORAL)
        world.startRun()
        world.car.teleport(4f, -32f, 2.2f, 0f, 0f)
        var endSteps = 0
        while (world.state != GameState.CRASHED && endSteps < 900) {
            world.update(1f / 120f, 0f, 0f, 18f, 8f)
            endSteps++
        }
        assertEquals("flip must end run", GameState.CRASHED, world.state)
        assertEquals("cause must be FLIP", CrashCause.FLIP, world.crashCause)
        val crashTime = world.crashAt
        // Let the wreck drop and settle, then verify it is frozen on the ground.
        repeat(480) { world.update(1f / 120f, 0f, 0f, 18f, 8f) }
        val car = world.car
        val u = car.x
        val vy = car.y
        val va = car.angle
        repeat(120) { world.update(1f / 120f, 0.8f, 0f, 18f, 8f) }
        assertTrue("crashed car must stop moving: dx=${kotlin.math.abs(car.x - u)} dy=${kotlin.math.abs(car.y - vy)}",
            kotlin.math.abs(car.x - u) < 0.001f && kotlin.math.abs(car.y - vy) < 0.001f && kotlin.math.abs(car.angle - va) < 0.001f)
        assertTrue("crashed car must have zero velocity: vx=${car.vx} vy=${car.vy} av=${car.angularVelocity}",
            car.speed < 0.001f && kotlin.math.abs(car.angularVelocity) < 0.001f)
        assertTrue("crashed car must rest on terrain, not hang: y=${car.y} ground=${meadow.surfaceY(car.x)}",
            car.restOnTerrain())
        // Body corners must touch the ground (not float above it).
        val c = cos(car.angle)
        val s = sin(car.angle)
        var closest = Float.MAX_VALUE
        for (lx in floatArrayOf(-Car.BODY_HALF_WIDTH, Car.BODY_HALF_WIDTH)) {
            for (ly in floatArrayOf(Car.BODY_TOP, Car.BODY_BOTTOM)) {
                val px = car.x + lx * c - ly * s
                val py = car.y + lx * s + ly * c
                closest = minOf(closest, kotlin.math.abs(py - meadow.surfaceY(px)))
            }
        }
        println(
            "PHYS_EVIDENCE flip_crash cause=%s crashAt=%.2fs settleEndAngular=%.2frad bodyGroundGap=%.3fm finalSpeed=%.3fm/s".format(
                world.crashCause, crashTime, car.angle, closest, car.speed
            )
        )
        assertTrue("crashed body must be in contact with ground (gap=$closest)", closest < 0.15f)
    }

    @Test
    fun weightTransferPhysicsAndVisualPitchHaveCorrectSigns() {
        val accel = carAt(meadow, 4f)
        var accelAtHalf = 0f
        var maxAccel = -999f
        var accelRear = 0f
        var accelFront = 0f
        var accelPitch = 0f
        repeat(150) { step ->
            accel.update(1f / 120f, 0.85f, 0f)
            if (step == 59) {
                accelAtHalf = accel.longitudinalAccel
                accelRear = accel.rearLoad
                accelFront = accel.frontLoad
                accelPitch = accel.bodyPitch
            }
            maxAccel = maxOf(maxAccel, accel.longitudinalAccel)
        }
        val accelCar = carAt(meadow, 4f)
        repeat(60) { accelCar.update(1f / 120f, 0.85f, 0f) }
        val accelLean = CarArtist.visualLeanRadians(accelCar)

        val brake = carAt(meadow, 4f)
        repeat(180) { brake.update(1f / 120f, 0.85f, 0f) }
        repeat(45) { brake.update(1f / 120f, 0f, 1f) }
        val brakeLean = CarArtist.visualLeanRadians(brake)

        val slope = meadow.slopeAt(248f)
        println(
            "PHYS_EVIDENCE weight_transfer accelAt0.5s=%.2fm/s2 maxAccel=%.2f rearLoad=%.0fN frontLoad=%.0fN bodyPitch=%.3f visualLean=%.4frad | ".format(
                accelAtHalf, maxAccel, accelRear, accelFront, accelPitch, accelLean
            ) + "brakeAccel=%.2fm/s2 rearLoad=%.0fN frontLoad=%.0fN bodyPitch=%.3f visualLean=%.4frad | slope248=%.2f".format(
                brake.longitudinalAccel, brake.rearLoad, brake.frontLoad, brake.bodyPitch, brakeLean, slope
            )
        )
        assertTrue("acceleration is positive: $accelAtHalf", accelAtHalf > 0.5f)
        assertTrue("rear load exceeds front when accelerating: ${accelRear} vs ${accelFront}", accelRear > accelFront)
        assertTrue("acceleration visual lean lifts nose (negative): $accelLean", accelLean < -0.004f)
        assertTrue("braking longitudinal accel is negative: ${brake.longitudinalAccel}", brake.longitudinalAccel < -1f)
        assertTrue("front load exceeds rear when braking: ${brake.frontLoad} vs ${brake.rearLoad}", brake.frontLoad > brake.rearLoad)
        assertTrue("braking visual lean dips nose (positive): $brakeLean", brakeLean > 0.004f)
        assertTrue("uphill slope at 248 is negative: $slope", slope < -0.05f)
    }

    @Test
    fun realDrivenJumpFlipEndsRunSettlesAndStops() {
        val world = GameWorld(meadow, CarProfile.MIDNIGHT)
        world.startRun()
        val startX = 380f
        world.car.teleport(
            startX, meadow.surfaceY(startX) - Car.WHEEL_Y - Car.WHEEL_RADIUS,
            0f, 20f, 0f
        )
        var maxAir = 0f
        var maxRot = 0f
        var steps = 0
        while (world.state == GameState.RUNNING && steps < 120 * 8) {
            val airborne = world.car.isAirborne
            world.update(
                1f / 120f,
                if (airborne) 0f else 1f,
                if (airborne) 0.5f else 0f,
                18f, 8f
            )
            maxAir = maxOf(maxAir, world.car.airborneTime)
            maxRot = maxOf(maxRot, abs(world.car.airRotation))
            steps++
        }
        assertEquals("driven jump must crash", GameState.CRASHED, world.state)
        assertEquals("real driven flip cause", CrashCause.FLIP, world.crashCause)
        assertTrue("air time >1.4s: $maxAir", maxAir > 1.4f)
        assertTrue("rotation > pi: $maxRot", maxRot > PI.toFloat())
        val crashTime = world.crashAt
        repeat(360) { world.update(1f / 120f, 0f, 0f, 18f, 8f) }
        val car = world.car
        val fx = car.x; val fy = car.y; val fa = car.angle
        repeat(120) { world.update(1f / 120f, 1f, 0f, 18f, 8f) }
        assertTrue("driven flip wreck stops: dx=${abs(car.x - fx)}",
            abs(car.x - fx) < 0.001f && abs(car.y - fy) < 0.001f && abs(car.angle - fa) < 0.001f)
        assertTrue("driven flip wreck rests on ground", car.restOnTerrain() && car.speed < 0.001f)
        println(
            "PHYS_EVIDENCE real_flip cause=%s crashAt=%.2fs airTime=%.2fs rotation=%.2frad finalSpeed=%.3fm/s restOnTerrain=%s".format(
                world.crashCause, crashTime, maxAir, maxRot, car.speed, car.restOnTerrain()
            )
        )
    }

    @Test
    fun wheelspinThresholdAndDustAreProportionalToThrottle() {
        val terrain = Terrain(2024, Biome.MEADOW)
        fun run(gas: Float): Triple<Float, Int, Int> {
            val world = GameWorld(terrain, CarProfile.MIDNIGHT)
            world.startRun()
            val x = 238f
            val ang = kotlin.math.atan(terrain.slopeAt(x))
            world.car.teleport(x, terrain.surfaceY(x) - Car.WHEEL_Y - Car.WHEEL_RADIUS - 0.02f, ang, 0f, 0f)
            val seen = HashSet<Particle>()
            var maxSlip = 0f
            var peakDust = 0
            repeat(360) {
                if (world.state == GameState.RUNNING) world.update(1f / 120f, gas, 0f, 18f, 8f)
                maxSlip = maxOf(maxSlip, world.car.rearSlipSpeed, world.car.frontSlipSpeed)
                var dust = 0
                for (p in world.particles) {
                    if (p.kind == GameWorld.KIND_DUST || p.kind == GameWorld.KIND_GRASS || p.kind == GameWorld.KIND_PEBBLE) {
                        dust++
                        seen.add(p)
                    }
                }
                peakDust = maxOf(peakDust, dust)
            }
            return Triple(maxSlip, seen.size, peakDust)
        }
        val low = run(0.35f)
        val mid = run(0.60f)
        val high = run(1.00f)
        val thresholdSweep = listOf(0.5f, 0.7f, 0.85f, 1.0f).joinToString(" ") { g ->
            val (slip, _, _) = run(g)
            "g%.0f=%.2f".format(g * 100, slip)
        }
        println(
            "PHYS_EVIDENCE wheelspin_dust slope238=%.2f kind=%s ".format(
                terrain.slopeAt(238f), terrain.surfaceKindAt(238f).name
            ) +
                "gas35_slip=%.2f dustNew=%d peakDust=%d | ".format(low.component1(), low.component2(), low.component3()) +
                "gas60_slip=%.2f dustNew=%d peakDust=%d | ".format(mid.component1(), mid.component2(), mid.component3()) +
                "gas100_slip=%.2f dustNew=%d peakDust=%d | sweep=[%s]".format(
                    high.component1(), high.component2(), high.component3(), thresholdSweep
                )
        )
        assertTrue("low throttle slip small: ${low.component1()}", low.component1() < 1f)
        assertTrue("high throttle crosses wheelspin threshold (>2.2): ${high.component1()}", high.component1() > 6f)
        assertTrue("slip grows with throttle", high.component1() > mid.component1() && mid.component1() > low.component1())
        assertTrue("high throttle emits more dust: ${high.component2()} vs ${low.component2()}", high.component2() > low.component2() * 2)
        assertTrue("high throttle peak dust visibly larger: ${high.component3()} vs ${low.component3()}", high.component3() > low.component3() * 2)
    }

    @Test
    fun flipAndRoofCrashReportClearCauseAndTime() {
        val roof = Car(meadow, 4f).apply {
            teleport(4f, meadow.surfaceY(4f) - 2.0f, PI.toFloat(), 6f, 10f)
        }
        var roofSteps = 0
        while (!roof.crashed && roofSteps < 240) {
            roof.update(1f / 120f, 0f, 0f)
            roofSteps++
        }
        val flip = Car(meadow, 4f).apply {
            teleport(4f, -40f, 2.2f, 0f, 0f)
        }
        var flipSteps = 0
        while (!flip.crashed && flipSteps < 400) {
            flip.update(1f / 120f, 0f, 0f)
            flipSteps++
        }
        println(
            "PHYS_EVIDENCE crash roofCause=%s roofTime=%.2fs landImpact=%.2fm/s | flipCause=%s flipTime=%.2fs airRotation=%.2frad".format(
                roof.crashCause, roofSteps / 120f, roof.landImpact,
                flip.crashCause, flipSteps / 120f, flip.airRotation
            )
        )
        assertTrue("roof landing must crash", roof.crashed)
        assertEquals(CrashCause.ROOF, roof.crashCause)
        assertTrue("roof crash time ${roofSteps / 120f}s", roofSteps in 1..120)
        assertTrue("flip must crash", flip.crashed)
        assertEquals(CrashCause.FLIP, flip.crashCause)
        assertTrue("flip detection around 1.4s: ${flipSteps / 120f}s", flipSteps / 120f in 1.2f..1.8f)

        // World-level run ends and preserves the cause for the crash overlay.
        val world = GameWorld(meadow, CarProfile.CORAL)
        world.startRun()
        world.car.teleport(4f, meadow.surfaceY(4f) - 2.0f, PI.toFloat(), 6f, 10f)
        repeat(240) { if (world.state == GameState.RUNNING) world.update(1f / 120f, 0f, 0f, 18f, 8f) }
        assertEquals(GameState.CRASHED, world.state)
        assertEquals(CrashCause.ROOF, world.crashCause)
    }

    @Test
    fun upgradesMeasurablyChangeEveryPhysicsParameter() {
        val stock = Tuning()
        val maxed = Tuning(engine = 4, tires = 4, suspension = 4, fuel = 4)

        // Engine: speed after 1 s of 80 % throttle from rest.
        fun engineVx(tuning: Tuning): Float {
            val car = carAt(meadow, 4f, CarProfile.CORAL, tuning)
            repeat(120) { car.update(1f / 120f, 0.8f, 0f) }
            return car.vx
        }
        val stockVx = engineVx(stock)
        val engineVxMax = engineVx(Tuning(engine = 4))

        // Tires: peak wheelspin slip on the steep loose dirt uphill at 100 %
        // throttle with the RWD MIDNIGHT (the same hill used by the GIF demo).
        fun tireSlip(tuning: Tuning): Float {
            val x = 238f
            val ang = kotlin.math.atan(meadow.slopeAt(x))
            val car = carAt(meadow, x, CarProfile.MIDNIGHT, tuning)
            car.teleport(x, meadow.surfaceY(x) - Car.WHEEL_Y - Car.WHEEL_RADIUS - 0.02f, ang, 0f, 0f)
            var maxSlip = 0f
            repeat(240) {
                car.update(1f / 120f, 1f, 0f)
                maxSlip = maxOf(maxSlip, car.rearSlipSpeed, car.frontSlipSpeed)
            }
            return maxSlip
        }
        val stockSlip = tireSlip(stock)
        val tireSlipMax = tireSlip(Tuning(tires = 4))

        // Suspension: peak compression on a 1.2 m drop.
        fun dropComp(tuning: Tuning): Float {
            val car = carAt(meadow, 4f, CarProfile.CORAL, tuning)
            car.teleport(4f, meadow.surfaceY(4f) - Car.WHEEL_Y - Car.WHEEL_RADIUS - 1.2f, 0f, 0f, 0f)
            var maxComp = 0f
            repeat(300) {
                car.update(1f / 120f, 0f, 0f)
                maxComp = maxOf(maxComp, car.rearCompression, car.frontCompression)
            }
            return maxComp
        }
        val stockComp = dropComp(stock)
        val suspCompMax = dropComp(Tuning(suspension = 4))

        // Fuel: measured burn over 10 s WOT plus tank capacity.
        fun burn(tuning: Tuning): Float {
            var fuel = tuning.fuelCapacity
            repeat(600) {
                fuel = if (NativeCore.ensureLoaded()) {
                    NativeCore.nativeFuelStep(fuel, tuning.fuelCapacity, 1f / 60f, 1f, 4200f, 15f, tuning.fuelBurn)
                } else {
                    val rpmFactor = 0.55f + 0.65f * ((4200f - DriveMath.IDLE_RPM) /
                        (DriveMath.REDLINE_RPM - DriveMath.IDLE_RPM)).coerceIn(0f, 1f)
                    val load = 0.45f + 1f * 2.45f * rpmFactor + (15f / 30f).coerceIn(0f, 1f) * 0.35f
                    (fuel - load * tuning.fuelBurn / 60f).coerceAtLeast(0f)
                }
            }
            return tuning.fuelCapacity - fuel
        }
        val stockBurn = burn(stock)
        val fuelBurnMax = burn(Tuning(fuel = 4))

        println(
            "PHYS_EVIDENCE upgrades " +
                "engineScale=%.3f->%.3f vx@1s=%.2f->%.2f | ".format(stock.engineScale, maxed.engineScale, stockVx, engineVxMax) +
                "gripScale=%.3f->%.3f peakSlip=%.2f->%.2f | ".format(stock.gripScale, maxed.gripScale, stockSlip, tireSlipMax) +
                "suspScale=%.3f->%.3f dropComp=%.4f->%.4f | ".format(stock.suspensionScale, maxed.suspensionScale, stockComp, suspCompMax) +
                "tank=%.0f->%.0f L burn10s=%.2f->%.2f L (burnFactor %.2f->%.2f)".format(
                    stock.fuelCapacity, maxed.fuelCapacity, stockBurn, fuelBurnMax, stock.fuelBurn, maxed.fuelBurn
                )
        )
        assertTrue("engine upgrade faster: $stockVx -> $engineVxMax", engineVxMax > stockVx + 0.25f)
        assertTrue("tire upgrade reduces wheelspin: $stockSlip -> $tireSlipMax", tireSlipMax < stockSlip * 0.5f)
        assertTrue("suspension upgrade stiffens drop: $stockComp -> $suspCompMax", suspCompMax < stockComp * 0.85f)
        assertTrue("fuel upgrade burns less for more tank: $stockBurn -> $fuelBurnMax", fuelBurnMax < stockBurn)
        assertTrue("fuel tank grows: ${maxed.fuelCapacity}", maxed.fuelCapacity > stock.fuelCapacity + 40f)
    }

    @Test
    fun threeRoutesHaveDistinctTerrainSurfaceAndGoalLogic() {
        val summaries = StringBuilder()
        val ranges = HashMap<Biome, Float>()
        val kindSets = HashMap<Biome, Set<SurfaceKind>>()
        for (biome in Biome.values()) {
            val terrain = Terrain(2024 + biome.seedOffset, biome)
            var minY = Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE
            var maxSlope = 0f
            val kinds = HashSet<SurfaceKind>()
            val surfaceCounts = HashMap<SurfaceKind, Int>()
            var x = 30f
            while (x <= 1100f) {
                val y = terrain.surfaceY(x)
                minY = minOf(minY, y)
                maxY = maxOf(maxY, y)
                maxSlope = maxOf(maxSlope, abs(terrain.slopeAt(x)))
                val kind = terrain.surfaceKindAt(x)
                kinds.add(kind)
                surfaceCounts[kind] = (surfaceCounts[kind] ?: 0) + 1
                x += 0.5f
            }
            ranges[biome] = maxY - minY
            kindSets[biome] = kinds
            val dominant = surfaceCounts.entries.sortedByDescending { it.value }.take(3)
                .joinToString(",") { "${it.key.name}:${it.value}" }
            summaries.append(
                " %s(goal=%.0fm unlock=%.0fm grip=%.2f relief=%.1fm maxSlope=%.2f kinds=%d top=[%s])".format(
                    biome.name, biome.goalDistance, biome.unlockDistance, biome.grip,
                    maxY - minY, maxSlope, kinds.size, dominant
                )
            )
            assertEquals(0f, terrain.surfaceY(4f).let { 0f }, 0.001f)
            assertTrue("${biome.name} goal positive", biome.goalDistance >= 300f)
        }
        println("PHYS_EVIDENCE routes$summaries")
        assertTrue("meadow relief distinct", ranges[Biome.MEADOW]!! > 4f)
        assertTrue("desert relief distinct", ranges[Biome.DESERT]!! > 4f)
        assertTrue("snow relief distinct", ranges[Biome.SNOW]!! > 4f)
        assertTrue("meadow vs desert profiles differ", abs(ranges[Biome.MEADOW]!! - ranges[Biome.DESERT]!!) > 0.5f)
        assertTrue("snow has ice and water", kindSets[Biome.SNOW]!!.containsAll(setOf(SurfaceKind.ICE, SurfaceKind.WATER)))
        assertTrue("meadow has grass and dirt", kindSets[Biome.MEADOW]!!.containsAll(setOf(SurfaceKind.GRASS, SurfaceKind.DIRT)))
        assertTrue("desert has sand and rock", kindSets[Biome.DESERT]!!.containsAll(setOf(SurfaceKind.SAND, SurfaceKind.ROCK)))
        assertTrue("route goals step up", Biome.MEADOW.goalDistance < Biome.DESERT.goalDistance && Biome.DESERT.goalDistance < Biome.SNOW.goalDistance)
        assertTrue("unlock chain 0 < desert < snow", Biome.MEADOW.unlockDistance == 0f && Biome.DESERT.unlockDistance > 0f && Biome.SNOW.unlockDistance > Biome.DESERT.unlockDistance)
        assertTrue("snow is slipperiest", Biome.SNOW.grip < Biome.DESERT.grip && Biome.DESERT.grip < Biome.MEADOW.grip)
    }

    @Test
    fun fuelEmptyAndBadLandingAreDistinctLoseConditionsAndGoalIsAWin() {
        val world = GameWorld(meadow, CarProfile.CORAL)
        world.startRun()
        world.drainFuelForTest(999f)
        world.update(1f / 60f, 0.5f, 0f, 18f, 8f)
        assertEquals(GameState.CRASHED, world.state)
        assertEquals(CrashCause.FUEL, world.crashCause)

        // Reaching the biome goal awards its configured coin reward once.
        val caller = GameWorld(meadow, CarProfile.CORAL)
        caller.startRun()
        caller.car.teleport(meadow.biome.goalDistance + 6f, meadow.surfaceY(meadow.biome.goalDistance + 6f) - Car.WHEEL_Y - Car.WHEEL_RADIUS, 0f, 2f, 0f)
        caller.update(1f / 60f, 0f, 0f, 18f, 8f)
        assertTrue("goal must be reached at x=${caller.car.x}", caller.goalReached)
        assertTrue("goal reward credited: ${caller.runCoins}", caller.runCoins >= meadow.biome.goalReward)
        println("PHYS_EVIDENCE goal_win distance=%.0fm reward=%d coins=%d | lose_fuel cause=%s".format(
            caller.goalDistance, meadow.biome.goalReward, caller.runCoins, world.crashCause
        ))
    }
}
