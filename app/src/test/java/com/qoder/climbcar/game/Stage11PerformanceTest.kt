package com.qoder.climbcar.game

import com.qoder.climbcar.render.FrameGovernor
import com.qoder.climbcar.render.QualityLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Stage11PerformanceTest {

    @Test
    fun ultraLightAnd120HzPathAreRealAndBounded() {
        val levels = QualityLevel.values()
        assertEquals(5, levels.size)
        assertEquals(levels.first(), QualityLevel.ULTRA_LIGHT)
        assertEquals(2, QualityLevel.ULTRA_LIGHT.backdropLayers)
        assertEquals(0, QualityLevel.ULTRA_LIGHT.trackLimit)
        assertFalse(QualityLevel.ULTRA_LIGHT.shadows)
        assertFalse(QualityLevel.ULTRA_LIGHT.extraEffects)
        assertTrue(QualityLevel.ULTRA_LIGHT.detailScale < QualityLevel.LOW.detailScale)
        assertEquals(QualityLevel.ULTRA_LIGHT, QualityLevel.autoDetect(false, 64, 1080))
        assertEquals(QualityLevel.LOW, QualityLevel.autoDetect(true, 512, 1440))
        assertTrue(QualityLevel.supports120(QualityLevel.HIGH, 120f))
        assertTrue(QualityLevel.supports120(QualityLevel.ULTRA, 120f))
        assertFalse(QualityLevel.supports120(QualityLevel.LOW, 120f))
        assertFalse(QualityLevel.supports120(QualityLevel.HIGH, 60f))
        val governor = FrameGovernor().apply { displayHz = 120f }
        assertEquals(8L, governor.frameBudgetMs(QualityLevel.HIGH))
        assertEquals(8L, governor.frameBudgetMs(QualityLevel.ULTRA))
        assertEquals(25L, governor.frameBudgetMs(QualityLevel.ULTRA_LIGHT))
        governor.displayHz = 60f
        assertEquals(16L, governor.frameBudgetMs(QualityLevel.HIGH))
        assertEquals(21L, governor.frameBudgetMs(QualityLevel.LOW))
    }

    @Test
    fun governorDowngradesSlowFramesUpgradesFastFramesWithHysteresis() {
        val gov = FrameGovernor().apply { displayHz = 60f; emaMs = 16f }
        var action = 0
        repeat(34) { action = gov.observe(80L, QualityLevel.HIGH, auto = true) }
        assertEquals(0, action)
        action = gov.observe(80L, QualityLevel.HIGH, auto = true)
        assertEquals(-1, action)
        assertEquals(1, gov.changes)

        val fast = FrameGovernor().apply { displayHz = 60f; emaMs = 16f }
        var fastAction = 0
        var fastCall = 0
        while (fastAction == 0 && fastCall < 250) {
            fastAction = fast.observe(3L, QualityLevel.BALANCED, auto = true)
            fastCall++
        }
        assertEquals(1, fastAction)
        assertTrue("fast upgrade needs hysteresis, got $fastCall frames", fastCall >= 150)

        val manual = FrameGovernor().apply { displayHz = 60f }
        repeat(80) { assertEquals(0, manual.observe(120L, QualityLevel.HIGH, auto = false)) }
        assertEquals(0, manual.changes)
        assertEquals(4L, manual.sleepMs(12L, QualityLevel.HIGH))
        assertEquals(0L, manual.sleepMs(30L, QualityLevel.HIGH))
    }

    @Test
    fun telemetryMeasuresP95FramesRamStartupAndBatteryBudget() {
        val t = PerformanceTelemetry(capacity = 50)
        t.markStartup(42L)
        for (i in 1..100) t.recordFrame(i.toFloat())
        assertEquals(100L, t.framesTotal)
        assertEquals(42L, t.startupMs)
        assertTrue("avg=${t.averageMs()}", t.averageMs() in 70f..80f)
        assertTrue("p95=${t.p95Ms()}", t.p95Ms() in 92f..98f)
        val ram = PerformanceTelemetry.ramUsedMb()
        assertTrue("ram=$ram MB", ram in 1L..4096L)
        val battery = PerformanceTelemetry.batteryPctPer10Min(1500f, 4000f)
        assertTrue("battery=$battery", battery > 0f && battery < 4f)
        val base = PerfHost.measureStartupAndCore()
        println(
            "STAGE11_HOST telemetry_p95_ms=%.2f ram_mb=%d battery_est_pct_per10min=%.2f startup_menu_ms=%d physics_16000_steps_ms=%.3f"
                .format(t.p95Ms(), ram, battery, base.first, base.second)
        )
    }

    @Test
    fun baselineProfileRulesArePackagedAndCoverHotPaths() {
        val candidates = listOf(
            File("app/src/main/assets/baseline-prof.txt"),
            File("../app/src/main/assets/baseline-prof.txt"),
            File("src/main/assets/baseline-prof.txt")
        )
        val file = candidates.firstOrNull { it.isFile && it.length() > 0L }
        assertTrue("baseline profile asset must be packaged", file != null)
        val text = file!!.readText()
        assertTrue(text.contains("HSPLcom/qoder/climbcar/MainActivity"))
        assertTrue(text.contains("GameWorld;->update"))
        assertTrue(text.contains("Car;->update"))
        assertTrue(text.contains("GameRenderer;->draw"))
        assertTrue(text.contains("MenuRenderer;->draw"))
        assertTrue("profile rules too small", text.lines().count { it.isNotBlank() && !it.startsWith("#") } >= 20)
    }
}

object PerfHost {
    /** Host JVM reference measurements only; never labelled as device/emulator. */
    fun measureStartupAndCore(): Pair<Long, Double> {
        val t0 = System.nanoTime()
        val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL)
        world.startRun()
        val t1 = System.nanoTime()
        repeat(16000) { world.update(1f / 240f, 0.5f, 0f, 18f, 8f) }
        val t2 = System.nanoTime()
        return Pair((t1 - t0) / 1_000_000L, (t2 - t1) / 1_000_000.0)
    }
}
