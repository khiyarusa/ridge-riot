package com.qoder.climbcar.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class TerrainTest {

    private val terrain = Terrain(2024)

    @Test
    fun surfaceIsDeterministicForSameSeed() {
        val other = Terrain(2024)
        var x = 0f
        while (x < 1200f) {
            assertEquals(terrain.surfaceY(x), other.surfaceY(x), 0f)
            x += 3.7f
        }
    }

    @Test
    fun differentSeedsProduceDifferentHills() {
        val other = Terrain(99)
        var differences = 0
        var x = 40f
        while (x < 600f) {
            if (abs(terrain.surfaceY(x) - other.surfaceY(x)) > 0.01f) differences++
            x += 5f
        }
        assertTrue("expected different terrain for different seeds", differences > 20)
    }

    @Test
    fun startAreaIsFlat() {
        var x = 0f
        while (x <= 7f) {
            assertEquals(0f, terrain.surfaceY(x), 0.0001f)
            x += 0.5f
        }
    }

    @Test
    fun surfaceHasNoLargeJumps() {
        var x = 0f
        var previous = terrain.surfaceY(0f)
        while (x < 1200f) {
            x += 0.1f
            val y = terrain.surfaceY(x)
            assertTrue("discontinuity at x=$x (delta=${abs(y - previous)})", abs(y - previous) < 0.6f)
            previous = y
        }
    }

    @Test
    fun normalsAreUnitLengthAndPointUp() {
        var x = 0f
        while (x < 1200f) {
            val normal = terrain.normalAt(x)
            assertEquals(1f, normal.length(), 0.01f)
            assertTrue("normal should point up at x=$x", normal.y < 0f)
            x += 7.3f
        }
    }

    @Test
    fun designedCourseContainsHillAndValley() {
        assertTrue("hill around 250m", terrain.elevationAt(249f) > 3f)
        assertTrue("valley around 424m", terrain.elevationAt(424f) < -1f)
    }

    @Test
    fun slopeMatchesFiniteDifference() {
        val x = 262f
        val d = 0.05f
        val expected = (terrain.surfaceY(x + d) - terrain.surfaceY(x - d)) / (2f * d)
        assertEquals(expected, terrain.slopeAt(x), 0.02f)
    }
}
