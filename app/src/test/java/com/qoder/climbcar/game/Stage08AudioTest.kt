package com.qoder.climbcar.game

import com.qoder.climbcar.audio.AudioMixer
import com.qoder.climbcar.save.SaveCodec
import com.qoder.climbcar.save.SaveData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Stage08AudioTest {

    @Test
    fun everyBiomeHasDistinctAmbienceAndMusicRecipes() {
        val ambients = Biome.values().map { AudioMixer.ambientFor(it) }
        val music = Biome.values().map { AudioMixer.musicFor(it) }
        assertEquals(8, ambients.size)
        assertTrue(ambients.all { it.sample.isNotBlank() && it.rate in 0.4f..1.5f && it.volume in 0.02f..0.20f && it.loop == -1 })
        assertTrue(music.all { it.sample.isNotBlank() && it.rate in 0.3f..1.2f && it.volume in 0.01f..0.10f && it.loop == -1 })
        assertTrue("ambience recipes should vary by biome", ambients.map { it.rate to it.volume }.toSet().size >= 6)
        assertTrue("music recipes should vary by biome", music.map { it.rate to it.volume }.toSet().size >= 6)
        val menu = AudioMixer.menuThemeFor(Biome.MEADOW)
        assertTrue(menu.rate > music[0].rate)
        assertTrue(menu.volume < music[0].volume)
    }

    @Test
    fun layeredEngineAndDuckingAreMonotonicAndBounded() {
        val idle = AudioMixer.engineLayers(DriveMath.IDLE_RPM, 0f, 0f, grounded = true, slip = 0f)
        val revs = AudioMixer.engineLayers(DriveMath.REDLINE_RPM, 1f, 120f, grounded = true, slip = 0f)
        assertTrue(revs.lowRate > idle.lowRate)
        assertTrue(revs.lowVolume > idle.lowVolume)
        assertTrue(revs.highRate > idle.highRate)
        assertTrue(revs.highVolume > idle.highVolume)
        assertTrue(revs.windVolume > idle.windVolume)
        assertEquals(0f, idle.skidVolume, 0f)
        val slip = AudioMixer.engineLayers(2000f, 1f, 20f, grounded = true, slip = 8f)
        assertTrue(slip.skidVolume > 0.15f)
        assertTrue(slip.skidVolume <= 0.34f)
        assertTrue(abs(slip.lowVolume) <= 0.52f)
        assertEquals(0.22f, AudioMixer.duckFactor(true), 0.0001f)
        assertEquals(1f, AudioMixer.duckFactor(false), 0f)
        assertEquals(0.11f, AudioMixer.duckedVolume(0.5f, true), 0.0001f)
    }

    @Test
    fun hapticPatternsAreBoundedAndAudioBudgetHolds() {
        val crash = AudioMixer.hapticPattern("crash")
        assertTrue(crash.first.size == crash.second.size && crash.first.size >= 3)
        assertTrue(crash.second.maxOrNull()!! <= 255)
        val coin = AudioMixer.hapticPulse("coin")
        assertEquals(6L, coin.first)
        assertTrue(coin.second in 1..255)
        val dirs = listOf(File("app/src/main/res/raw"), File("../app/src/main/res/raw"), File("src/main/res/raw"))
        val raw = dirs.firstOrNull { it.isDirectory }
        assertNotNull("raw audio directory not found", raw)
        val bytes = raw!!.listFiles()!!.filter { it.isFile }.sumOf { it.length() }
        assertTrue("audio $bytes > 450KB", bytes in 1..AudioMixer.MAX_AUDIO_BYTES)
        assertTrue("all 16 samples present", raw.listFiles()!!.count { it.extension == "ogg" } >= 16)
        println("AUDIO_BUDGET bytes=$bytes files=${raw.listFiles()!!.size}")
        val data = SaveData(musicEnabled = false)
        assertEquals(false, SaveCodec.decode(SaveCodec.encode(data))!!.musicEnabled)
    }

    private fun abs(v: Float) = kotlin.math.abs(v)
}
