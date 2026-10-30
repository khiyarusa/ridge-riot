package com.qoder.climbcar.render

import com.qoder.climbcar.game.Biome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AtmosphereTest {

    private val opaqueA = 0xFF336699.toInt()
    private val opaqueB = 0xFFCC8844.toInt()

    @Test
    fun mixHitsBothEndpointsExactly() {
        assertEquals(opaqueA, Atmosphere.mix(opaqueA, opaqueB, 0f))
        assertEquals(opaqueB, Atmosphere.mix(opaqueA, opaqueB, 1f))
    }

    @Test
    fun mixClampsOutsideUnitRange() {
        assertEquals(opaqueA, Atmosphere.mix(opaqueA, opaqueB, -4f))
        assertEquals(opaqueB, Atmosphere.mix(opaqueA, opaqueB, 9f))
    }

    @Test
    fun mixKeepsAlphaOfTheSource() {
        val translucent = 0x80336699.toInt()
        val mixed = Atmosphere.mix(translucent, opaqueB, 0.5f)
        assertEquals(0x80, (mixed ushr 24) and 0xFF)
    }

    @Test
    fun lightenAndDarkenMoveLuminance() {
        val base = 0xFF406080.toInt()
        assertTrue(Atmosphere.luminance(Atmosphere.lighten(base, 0.5f)) > Atmosphere.luminance(base))
        assertTrue(Atmosphere.luminance(Atmosphere.darken(base, 0.5f)) < Atmosphere.luminance(base))
    }

    @Test
    fun everyBiomeGetsADistinctReadablePalette() {
        val palettes = Biome.values().map { Atmosphere.palette(it) }
        assertEquals(Biome.values().size, palettes.toSet().size)
        palettes.forEach { p ->
            assertTrue(Atmosphere.luminance(p.skyTop) < Atmosphere.luminance(p.skyLow))
            assertTrue(Atmosphere.luminance(p.ridgeFar) > Atmosphere.luminance(p.ridgeNear))
            assertTrue(Atmosphere.luminance(p.cloudLight) > Atmosphere.luminance(p.cloudShade))
            assertTrue(p.haze != 0)
            assertTrue((p.haze ushr 24) in 1..0xFF)
        }
    }

    @Test
    fun horizonSitsInTheLowerMiddleOfTheScreen() {
        Biome.values().forEach {
            val f = Atmosphere.horizonFraction(it)
            assertTrue("$it -> $f", f in 0.45f..0.70f)
        }
        assertNotEquals(Atmosphere.horizonFraction(Biome.MEADOW), Atmosphere.horizonFraction(Biome.DESERT))
    }

    @Test
    fun sunStaysOnScreenAndDrifts() {
        val width = 1080f
        val height = 1920f
        Biome.values().forEach { biome ->
            for (t in floatArrayOf(0f, 40f, 400f, 4000f)) {
                val x = Atmosphere.sunX(biome, width, t)
                val y = Atmosphere.sunY(biome, height, t)
                assertTrue("$biome x=$x", x in 0f..width)
                assertTrue("$biome y=$y", y in 0f..height)
            }
            val early = Atmosphere.sunX(biome, width, 0f)
            val late = Atmosphere.sunX(biome, width, 90f)
            assertTrue("$biome should drift", kotlin.math.abs(late - early) > 0.5f)
        }
    }

    @Test
    fun ridgeLayersFadeFromFarToNear() {
        val count = 5
        val palette = Atmosphere.palette(Biome.MEADOW)
        assertEquals(palette.ridgeFar, Atmosphere.ridgeColor(palette, 0, count))
        assertEquals(palette.ridgeNear, Atmosphere.ridgeColor(palette, count - 1, count))
        var previous = 2f
        for (layer in 0 until count) {
            val lum = Atmosphere.luminance(Atmosphere.ridgeColor(palette, layer, count))
            assertTrue("layer $layer should get darker", lum <= previous + 0.001f)
            previous = lum
        }
        val rim = Atmosphere.ridgeRim(palette, count - 1, count)
        assertTrue(Atmosphere.luminance(rim) >= Atmosphere.luminance(palette.ridgeNear))
    }

    @Test
    fun singleLayerRidgeUsesTheNearColour() {
        val palette = Atmosphere.palette(Biome.SNOW)
        assertEquals(palette.ridgeNear, Atmosphere.ridgeColor(palette, 0, 1))
    }

    @Test
    fun cloudColoursMatchThePalette() {
        Biome.values().forEach {
            val p = Atmosphere.palette(it)
            assertEquals(p.cloudLight to p.cloudShade, Atmosphere.cloudColors(it))
        }
    }

    @Test
    fun ambientAlphaStaysSubtle() {
        Biome.values().forEach {
            assertTrue(Atmosphere.ambientAlpha(it) in 1..80)
        }
    }
}
