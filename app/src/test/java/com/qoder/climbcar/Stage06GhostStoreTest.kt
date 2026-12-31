package com.qoder.climbcar

import com.qoder.climbcar.game.Biome
import com.qoder.climbcar.game.CarProfile
import com.qoder.climbcar.game.GameMode
import com.qoder.climbcar.game.GameWorld
import com.qoder.climbcar.game.GhostCodec
import com.qoder.climbcar.game.Terrain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Stage06GhostStoreTest {

    @Test
    fun progressStoreKeepsLocalLeaderboardsGhostsExportImportAndHistory() {
        val store = ProgressStore(RuntimeEnvironment.getApplication())
        store.clearProgress()
        val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.CORAL)
        world.startRun()
        repeat(120) { world.update(1f / 120f, 0.6f, 0f, 18f, 8f) }
        val ghost = world.finishGhost(world.distance)
        assertTrue(store.recordRunEnd(
            distance = 321f,
            airTime = 1.2f,
            jumps = 2,
            flips = 0,
            topSpeedKmh = 44f,
            crashed = false,
            biome = Biome.MEADOW,
            mode = GameMode.ENDLESS,
            carId = CarProfile.CORAL.id,
            ghost = ghost.copy(distance = 321f)
        ))
        // A shorter run must not overwrite the leaderboard/ghost.
        assertTrue(!store.recordRunEnd(200f, 0f, 0, 0, 30f, true, Biome.MEADOW, GameMode.ENDLESS, CarProfile.CORAL.id, ghost))
        assertEquals(321f, store.bestRecord(Biome.MEADOW, GameMode.ENDLESS, CarProfile.CORAL.id), 0f)
        assertNotNull(store.ghostFor(Biome.MEADOW, GameMode.ENDLESS, CarProfile.CORAL.id))
        assertEquals(2, store.history().size)
        assertEquals(1, store.leaderboard(5).size)
        val code = store.exportGhost(Biome.MEADOW, GameMode.ENDLESS, CarProfile.CORAL.id)
        assertNotNull(code)
        assertNotNull(GhostCodec.decode(code))
        store.clearProgress()
        assertNull(store.ghostFor(Biome.MEADOW, GameMode.ENDLESS, CarProfile.CORAL.id))
        val imported = store.importGhost(code!!)
        assertNotNull(imported)
        assertEquals(321f, store.bestRecord(Biome.MEADOW, GameMode.ENDLESS, CarProfile.CORAL.id), 0f)
    }
}
