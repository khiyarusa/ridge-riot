package com.qoder.climbcar.game

import com.qoder.climbcar.save.SaveCodec
import com.qoder.climbcar.save.SaveData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage06GhostTest {

    private fun record(seed: Int = 2024, steps: Int = 240): Pair<GhostRun, Long> {
        val world = GameWorld(Terrain(seed, Biome.MEADOW), CarProfile.CORAL)
        world.startRun()
        repeat(steps) {
            val gas = if (it < 120) 0.35f else 0.72f
            world.update(1f / 120f, gas, 0.1f, 18f, 8f)
        }
        val ghost = world.finishGhost(world.distance)
        return ghost to ghost.trajectoryHash()
    }

    @Test
    fun recordedRunsAreDeterministicAndReplayFramesInterpolate() {
        val (a, hashA) = record()
        val (b, hashB) = record()
        assertEquals(hashA, hashB)
        assertEquals(a.frames.size, b.frames.size)
        assertTrue("ghost frames=${a.frames.size}", a.frames.size >= 10)
        assertEquals(a.frames.first().x, b.frames.first().x, 0f)
        val mid = a.poseAt(a.frames[2].t + 0.05f)
        assertNotNull(mid)
        assertTrue(mid!!.x.isFinite() && mid.y.isFinite() && mid.angle.isFinite())
        val other = record(seed = 99).first
        assertFalse("different seed should change ghost hash", a.trajectoryHash() == other.trajectoryHash())
    }

    @Test
    fun ghostCodecRoundTripsAndRejectsCorruption() {
        val run = record().first
        val code = GhostCodec.encode(run)
        assertFalse("share code should stay delimiter-safe: $code", code.contains(';') || code.contains(',') || code.contains('|'))
        val decoded = GhostCodec.decode(code)
        assertNotNull(decoded)
        assertEquals(run, decoded)
        assertEquals(run.trajectoryHash(), decoded!!.trajectoryHash())
        assertNull(GhostCodec.decode(code.replaceFirst("RRGHOST1", "RRGHOST2")))
        assertNull(GhostCodec.decode(code.dropLast(4) + "0000"))
        assertNull(GhostCodec.decode(null))
    }

    @Test
    fun leaderboardGhostAndHistoryFieldsRoundTripInSaveV2() {
        val data = SaveData()
        val key = "meadow/endless/coral"
        data.records[key] = 412.5f
        val run = record().first
        data.ghosts[key] = GhostCodec.encode(run)
        data.history.addAll(listOf(120f, 300f, 412.5f))
        val decoded = SaveCodec.decode(SaveCodec.encode(data))
        assertNotNull(decoded)
        assertEquals(data, decoded)
        assertEquals(412.5f, decoded!!.records[key]!!, 0f)
        assertEquals(run.trajectoryHash(), GhostCodec.decode(decoded.ghosts[key])!!.trajectoryHash())
        assertEquals(listOf(120f, 300f, 412.5f), decoded.history)
    }
}
