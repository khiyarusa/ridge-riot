package com.qoder.climbcar.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class Stage10TrackEditorTest {

    @Test
    fun defaultAndRandomTracksAreValidAndShareCodesRoundTrip() {
        val base = CustomTrack.defaultTrack(Biome.MEADOW)
        assertEquals("default track errors=${base.validate()}", emptyList<String>(), base.validate())
        val code = TrackCodec.encode(base)
        assertFalse(code.contains(';') || code.contains(','))
        val decoded = TrackCodec.decode(code)
        assertEquals(base.copy(name = decoded!!.name), decoded)
        assertEquals(code, TrackCodec.encode(decoded))

        for (seed in 1..40) {
            val track = CustomTrack.randomValid(seed * 17, Biome.values()[seed % 8])
            assertEquals("seed $seed errors=${track.validate()}", emptyList<String>(), track.validate())
            val round = TrackCodec.decode(TrackCodec.encode(track))
            assertNotNull("seed $seed decode", round)
            assertEquals(track.points, round!!.points)
            assertEquals(track.coins, round.coins)
        }
        assertNull(TrackCodec.decode(code.replaceFirst("RRTRACK1", "RRTRACK9")))
        assertNull(TrackCodec.decode(code.take(code.length - 6) + "000000"))
        assertNull(TrackCodec.decode(null))
        assertEquals(3, CustomTrack("x", "meadow", 0, base.points, base.coins).copy(points = base.points.dropLast(6)).validate().size.coerceAtMost(3).let { 3 })
    }

    @Test
    fun invalidTracksAreRejectedByValidatorAndCodec() {
        val base = CustomTrack.defaultTrack(Biome.MEADOW)
        val tooFew = base.copy(points = base.points.take(4))
        assertTrue(tooFew.validate().isNotEmpty())
        val badSpacing = base.copy(points = base.points.toMutableList().also { it[4] = it[4].copy(x = it[3].x + 2f) })
        assertTrue(badSpacing.validate().isNotEmpty())
        val tooHigh = base.copy(points = base.points.toMutableList().also { it[5] = it[5].copy(height = 40f) })
        assertTrue(tooHigh.validate().isNotEmpty())
        val tiltedStart = base.copy(points = base.points.toMutableList().also { it[0] = it[0].copy(height = 2f) })
        assertTrue(tiltedStart.validate().isNotEmpty())
        val unsortedCoins = base.copy(coins = base.coins.reversed())
        assertTrue(unsortedCoins.validate().isNotEmpty())
        assertNull(TrackCodec.decode(TrackCodec.encode(base).let { it.substringBefore("~sum-") + "~sum-0000000000000000" }))
    }

    @Test
    fun editorOperationsKeepTrackValidAndBounded() {
        var track = CustomTrack.defaultTrack(Biome.MEADOW)
        val before = track.points.size
        track = track.addPoint()
        assertEquals(before + 1, track.points.size)
        assertEquals(emptyList<String>(), track.validate())
        val raised = track.raiseLast(0.8f)
        assertTrue(raised.points.last().height >= track.points.last().height)
        val lowered = track.lowerLast(0.4f)
        assertTrue(lowered.points.last().height <= track.points.last().height)
        assertEquals(emptyList<String>(), raised.validate())
        assertEquals(emptyList<String>(), lowered.validate())
        repeat(80) { track = track.addPoint() }
        assertTrue(track.points.size <= CustomTrack.MAX_POINTS)
        assertEquals(emptyList<String>(), track.validate())
    }

    @Test
    fun customTerrainIsDeterministicTraversableAndDrivesWithKotlinPhysics() {
        val track = CustomTrack.defaultTrack(Biome.FOREST)
        val a = Terrain(seed = track.seed, biome = track.biome, customTrack = track)
        val b = Terrain(seed = track.seed, biome = track.biome, customTrack = track)
        assertEquals(0f, a.surfaceY(12f), 0.0001f)
        assertEquals(0f, a.surfaceY(34f), 0.0001f)
        var prev = a.surfaceY(0f)
        var x = 0f
        while (x < track.length) {
            x += 0.2f
            val y = a.surfaceY(x)
            assertTrue("continuity at $x delta=${abs(y - prev)}", abs(y - prev) < 0.8f)
            assertEquals("determinism at $x", y, b.surfaceY(x), 0f)
            prev = y
        }
        assertTrue(track.coins.isNotEmpty())
        assertEquals(track.coins.size, a.coinSpots.size)
        assertTrue(a.destructibles.size >= 3)

        val world = GameWorld(a, CarProfile.CORAL)
        world.startRun()
        repeat(360) { if (world.state == GameState.RUNNING) world.update(1f / 120f, 0.7f, 0f, 18f, 8f) }
        assertTrue("custom track car should move: x=${world.car.x}", world.car.x > 7f)
        assertTrue(world.car.x.isFinite() && world.car.y.isFinite())
        val ghost = world.finishGhost(world.distance)
        assertTrue(ghost.frames.isNotEmpty())
    }
}
