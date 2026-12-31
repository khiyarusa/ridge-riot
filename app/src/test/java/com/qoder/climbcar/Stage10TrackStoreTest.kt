package com.qoder.climbcar

import com.qoder.climbcar.game.Biome
import com.qoder.climbcar.game.CustomTrack
import com.qoder.climbcar.game.TrackCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Stage10TrackStoreTest {

    @Test
    fun editorTracksSaveShareAndPersistAcrossStoreReopen() {
        val store = ProgressStore(RuntimeEnvironment.getApplication())
        store.clearProgress()
        var track = CustomTrack.defaultTrack(Biome.CANYON).addPoint()
        val code = store.saveCustomTrack(track)
        assertEquals(code, TrackCodec.encode(track))
        assertEquals(1, store.customTracks().size)
        val decoded = TrackCodec.decode(code)
        assertEquals(track.points, decoded!!.points)
        repeat(7) { track = track.copy(seed = 100 + it); store.saveCustomTrack(track) }
        assertTrue(store.customTracks().size <= 5)
        // New store instance reads the persisted list back.
        val reopened = ProgressStore(RuntimeEnvironment.getApplication())
        assertTrue(reopened.customTracks().isNotEmpty())
        assertEquals(track.points, reopened.customTracks().last().points)
    }
}
