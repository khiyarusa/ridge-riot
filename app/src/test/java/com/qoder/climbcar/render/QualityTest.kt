package com.qoder.climbcar.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QualityTest {

    @Test
    fun everyPresetIsComplete() {
        QualityLevel.values().forEach { level ->
            assertTrue(level.label.isNotBlank())
            assertTrue(level.description.isNotBlank())
            assertTrue("particles ${level.particleScale}", level.particleScale > 0f)
            assertTrue("weather ${level.weatherScale}", level.weatherScale > 0f)
            assertTrue("terrain ${level.terrainStep}", level.terrainStep > 0f)
            assertTrue("layers ${level.backdropLayers}", level.backdropLayers in 2..6)
            assertTrue("props ${level.propScale}", level.propScale > 0f)
            assertTrue("detail ${level.detailScale}", level.detailScale > 0f)
            assertTrue("tracks ${level.trackLimit}", level.trackLimit >= 0)
            assertTrue("grade ${level.gradeStrength}", level.gradeStrength in 0f..1f)
            assertTrue("frame ${level.targetFrameMs}", level.targetFrameMs > 0L)
        }
    }

    @Test
    fun presetsScaleUpMonotonically() {
        val levels = QualityLevel.values()
        for (i in 1 until levels.size) {
            assertTrue(levels[i].particleScale >= levels[i - 1].particleScale)
            assertTrue(levels[i].weatherScale >= levels[i - 1].weatherScale)
            assertTrue(levels[i].terrainStep <= levels[i - 1].terrainStep)
            assertTrue(levels[i].backdropLayers >= levels[i - 1].backdropLayers)
            assertTrue(levels[i].propScale >= levels[i - 1].propScale)
            assertTrue(levels[i].detailScale >= levels[i - 1].detailScale)
            assertTrue(levels[i].trackLimit >= levels[i - 1].trackLimit)
            assertTrue(levels[i].gradeStrength >= levels[i - 1].gradeStrength)
        }
        assertTrue(QualityLevel.LOW.trackLimit == 0)
        assertTrue(QualityLevel.ULTRA_LIGHT.trackLimit == 0)
        assertTrue(QualityLevel.ULTRA_LIGHT.detailScale < QualityLevel.LOW.detailScale)
    }

    @Test
    fun lowAndUltraLightAreTheOnlyPresetsWithoutShadowsAndExtras() {
        assertFalse(QualityLevel.LOW.shadows)
        assertFalse(QualityLevel.LOW.extraEffects)
        assertFalse(QualityLevel.ULTRA_LIGHT.shadows)
        assertFalse(QualityLevel.ULTRA_LIGHT.extraEffects)
        QualityLevel.values().filter { it != QualityLevel.LOW && it != QualityLevel.ULTRA_LIGHT }.forEach {
            assertTrue(it.shadows)
            assertTrue(it.extraEffects)
        }
    }

    @Test
    fun fromIdFindsPresetsAndFallsBack() {
        QualityLevel.values().forEach {
            assertEquals(it, QualityLevel.fromId(it.id))
        }
        assertEquals(QualityLevel.HIGH, QualityLevel.fromId(99))
        assertEquals(QualityLevel.LOW, QualityLevel.fromId(-5, QualityLevel.LOW))
    }

    @Test
    fun autoDetectProtectsWeakDevices() {
        assertEquals(
            QualityLevel.LOW,
            QualityLevel.autoDetect(isLowRamDevice = true, maxMemoryMb = 512, smallestScreenPx = 1440)
        )
        assertEquals(
            QualityLevel.LOW,
            QualityLevel.autoDetect(isLowRamDevice = false, maxMemoryMb = 128, smallestScreenPx = 1080)
        )
        assertEquals(
            QualityLevel.LOW,
            QualityLevel.autoDetect(isLowRamDevice = false, maxMemoryMb = 512, smallestScreenPx = 700)
        )
        assertEquals(
            QualityLevel.BALANCED,
            QualityLevel.autoDetect(isLowRamDevice = false, maxMemoryMb = 200, smallestScreenPx = 1080)
        )
        assertEquals(
            QualityLevel.BALANCED,
            QualityLevel.autoDetect(isLowRamDevice = false, maxMemoryMb = 512, smallestScreenPx = 900)
        )
        assertEquals(
            QualityLevel.HIGH,
            QualityLevel.autoDetect(isLowRamDevice = false, maxMemoryMb = 512, smallestScreenPx = 1080)
        )
    }
}
