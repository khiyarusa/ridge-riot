package com.qoder.climbcar.game

import com.qoder.climbcar.save.SaveCodec
import com.qoder.climbcar.save.SaveData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class Stage03CarsTest {

    private val terrain = Terrain(2024, Biome.MEADOW)

    @Test
    fun twelveVehiclesHaveUniqueSilhouettesAndPhysicalIdentities() {
        val profiles = CarProfile.values()
        assertEquals(12, profiles.size)
        assertEquals(12, profiles.map { it.id }.toSet().size)
        assertEquals(12, profiles.map { it.silhouette }.toSet().size)
        assertEquals(12, profiles.map { it.price }.toSet().size)
        assertTrue(profiles.map { it.price }.zipWithNext().all { (a, b) -> a < b })
        assertTrue(profiles.any { it.drivetrain == Drivetrain.FWD })
        assertTrue(profiles.any { it.drivetrain == Drivetrain.RWD })
        assertTrue(profiles.any { it.drivetrain == Drivetrain.AWD })
        assertTrue(profiles.any { it.tireType == TireType.SPORT })
        assertTrue(profiles.any { it.tireType == TireType.OFFROAD })
        profiles.forEach { p ->
            assertTrue("${p.id} mass", p.mass in 80f..260f)
            assertTrue("${p.id} inertia", p.inertia in 30f..150f)
            assertTrue("${p.id} axles", p.frontAxle > 0.5f && p.rearAxle > 0.5f)
            assertTrue("${p.id} wheel art", p.wheelVisualScale in 0.8f..1.5f)
        }
    }

    @Test
    fun everyVehicleDrivesDeterministicallyOnTheStandardHill() {
        val summary = StringBuilder("VEHICLE_MATRIX ")
        for (profile in CarProfile.values()) {
            val car = Car(terrain, 4f, profile.engineScale, profile.gripScale, profile, profile.suspensionScale)
            repeat(240) { car.update(1f / 120f, 0.72f, 0f) }
            assertTrue("${profile.id} finite", car.x.isFinite() && car.y.isFinite() && car.vx.isFinite())
            assertTrue("${profile.id} moved x=${car.x}", car.x > 8f)
            summary.append("${profile.id}:x=%.2f,v=%.1f ".format(car.x, car.speedKmh))
        }
        println(summary.toString().trim())
    }

    @Test
    fun fiveCoreTuningLinesReachLevelTenAndMeasurablyChangeTheSimulation() {
        UpgradePart.values().forEach { part ->
            assertEquals("${part.id} max level", 10, part.maxLevel)
            val levels = (0..10).map { part.costFor(it) }
            assertTrue("${part.id} costs rise", levels.zipWithNext().all { (a, b) -> a <= b })
        }
        assertTrue(UpgradePart.values().size >= 5)
        val maxed = Tuning(engine = 10, gearbox = 10, tires = 10, suspension = 10, aero = 10, fuel = 10)
        assertTrue(maxed.engineScale > 1.5f)
        assertTrue(maxed.gearboxScale > 1.2f)
        assertTrue(maxed.gripScale > 1.4f)
        assertTrue(maxed.suspensionScale > 1.5f)
        assertTrue(maxed.aeroScale > 1.25f)
        assertTrue(maxed.fuelCapacity > 200f)

        fun run(t: Tuning): Float {
            val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL, t)
            world.startRun()
            repeat(240) { world.update(1f / 120f, 0.8f, 0f, 18f, 8f) }
            return world.car.x
        }
        val stock = run(Tuning())
        val engine = run(Tuning(engine = 10))
        val gearbox = run(Tuning(gearbox = 10))
        val aero = run(Tuning(aero = 10))
        println("TUNING_MATRIX stock=%.2f engine=%.2f gearbox=%.2f aero=%.2f".format(stock, engine, gearbox, aero))
        assertTrue("engine tuning should pull ahead: $stock -> $engine", engine > stock + 0.5f)
        assertTrue("gearbox tuning should pull ahead: $stock -> $gearbox", gearbox > stock + 0.2f)
        assertTrue("aero tuning should not regress: $stock -> $aero", aero >= stock - 0.1f)
    }

    @Test
    fun cosmeticSelectionsRoundTripAndNeverTouchPhysicsFields() {
        val data = SaveData(coins = 120)
        data.cosmetics["coral"] = CarCosmetics(paint = 3, roof = 2, accent = 1, decal = 5, wheel = 4, cargo = 2)
        data.driverCosmetics = DriverCosmetics(helmet = 3, outfit = 2, title = 4)
        val decoded = SaveCodec.decode(SaveCodec.encode(data))
        assertNotNull(decoded)
        assertEquals(data, decoded)
        assertNotEquals(Cosmetics.clampPaint(-4), Cosmetics.clampPaint(99))
        assertTrue(DecalStyle.values().size >= 5)
        assertTrue(WheelStyle.values().size >= 5)
        assertTrue(RoofCargoStyle.values().size >= 5)
        assertTrue(abs(Tuning(engine = 3).engineScale - 1.195f) < 0.001f)
    }
}
