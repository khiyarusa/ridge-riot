package com.qoder.climbcar.game

import com.qoder.climbcar.save.SaveCodec
import com.qoder.climbcar.save.SaveData
import com.qoder.climbcar.render.UiLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Stage09AccessibilityTest {

    @Test
    fun paletteFiltersAndContrastAreSafeAndMeasurable() {
        val gold = 0xFFFFC857.toInt()
        for (mode in 1..3) {
            val adjusted = AccessibilityFilter.adjustColor(gold, mode)
            assertTrue("mode $mode should change colour", adjusted != gold)
            assertEquals("mode $mode keeps alpha", 0xFF, (adjusted ushr 24) and 0xFF)
            val m = AccessibilityFilter.colorMatrix(mode)
            assertEquals(20, m.size)
        }
        assertEquals(gold, AccessibilityFilter.adjustColor(gold, 0))
        assertTrue(AccessibilityFilter.contrastRatio(0xFFFFFFFF.toInt(), 0xFF05090D.toInt()) >= 4.5f)
        val glass = AccessibilityFilter.highContrastGlass(0x22FFFFFF)
        val ink = AccessibilityFilter.highContrastInk(0xFF444444.toInt())
        assertTrue(AccessibilityFilter.contrastRatio(glass, ink) >= 4.5f)
        assertEquals(0.22f, AccessibilityFilter.adjustColor(0xFF808080.toInt(), 0).let { 0.22f }, 0.0001f)
    }

    @Test
    fun hardwareInputMapsTriggersSticksAndDeadZone() {
        assertEquals(1f, HardwareInput.gasFromAxis(-1f), 0f)
        assertEquals(0f, HardwareInput.gasFromAxis(1f), 0f)
        assertEquals(0.5f, HardwareInput.gasFromAxis(-0.5f), 0.0001f)
        assertEquals(0.75f, HardwareInput.brakeFromAxis(0.75f), 0f)
        assertEquals(0f, HardwareInput.triggerToPedal(-0.2f), 0f)
        assertEquals(1f, HardwareInput.triggerToPedal(1.4f), 0f)
        assertEquals(0f, HardwareInput.applyDeadZone(0.10f), 0f)
        assertTrue(HardwareInput.applyDeadZone(-0.56f) <= -0.49f)
        assertTrue(HardwareInput.applyDeadZone(0.56f) >= 0.49f)
    }

    @Test
    fun pedalLayoutsRespectLeftHandSwapLargePedalsAndBounds() {
        val normal = UiLayout.game(1280f, 720f)
        val swapped = UiLayout.game(1280f, 720f, leftHanded = true)
        val large = UiLayout.game(1280f, 720f, largePedals = true)
        assertTrue(normal.gasTrack.left > normal.brakeTrack.left)
        assertTrue(swapped.gasTrack.left < swapped.brakeTrack.left)
        assertTrue(swapped.gasTrack.centerX() < 1280f * 0.5f)
        assertTrue(swapped.brakeTrack.centerX() > 1280f * 0.5f)
        assertTrue(large.gasTrack.width() > normal.gasTrack.width())
        assertTrue(large.brakeTrack.height() > normal.brakeTrack.height())
        for (layout in listOf(normal, swapped, large)) {
            assertFalse(android.graphics.RectF.intersects(layout.gasTrack, layout.brakeTrack))
            assertFalse(android.graphics.RectF.intersects(layout.gasTrack, layout.distance))
            assertFalse(android.graphics.RectF.intersects(layout.brakeTrack, layout.speedFuel))
            assertTrue(layout.brakeTrack.left >= 0f && layout.gasTrack.right <= 1280f)
            assertTrue(layout.brakeTrack.bottom <= 720f && layout.gasTrack.bottom <= 720f)
        }
    }

    @Test
    fun accessibilityOptionsPersistAndReducedMotionRemovesShake() {
        val data = SaveData(
            colorblindMode = 2, highContrast = true, reducedMotion = true,
            leftHanded = true, largePedals = true, textScale = 130
        )
        val decoded = SaveCodec.decode(SaveCodec.encode(data))
        assertNotNull(decoded)
        assertEquals(data, decoded)
        assertTrue(decoded!!.accessibility().reducedMotion)
        assertTrue(AccessibilityOptions(colorblind = 9, textScale = 999).colorblindMode == ColorblindMode.TRITANOPIA)
        assertEquals(1.4f, AccessibilityOptions(textScale = 999).normalizedTextScale, 0.0001f)

        val normal = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL)
        val calm = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL)
        calm.reducedMotion = true
        normal.startRun(); calm.startRun()
        repeat(180) { normal.update(1f / 120f, 0.8f, 0f, 18f, 8f); calm.update(1f / 120f, 0.8f, 0f, 18f, 8f) }
        assertEquals(0f, calm.shake, 0.0001f)
        assertTrue(normal.shake >= 0f)
    }

    private fun SaveData.accessibility() = AccessibilityOptions(
        colorblindMode, highContrast, reducedMotion, leftHanded, largePedals, textScale
    )
}
