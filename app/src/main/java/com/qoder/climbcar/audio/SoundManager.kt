package com.qoder.climbcar.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import com.qoder.climbcar.R
import com.qoder.climbcar.game.Biome
import com.qoder.climbcar.game.DriveMath
import kotlin.math.abs
import kotlin.math.min

/**
 * Small SoundPool-based audio engine.  All samples are generated WAVs shipped in
 * res/raw (see tools/generate_sounds.py), so the APK stays small and license-free.
 *
 * The engine now has two layers: a low firing rumble and a high harmonic that only
 * wakes up with revs.  Both follow the real simulated RPM, so gear changes and
 * wheelspin are audible instead of a single rising whine.
 */
class SoundManager(context: Context) {

    private companion object {
        const val ENGINE = 0
        const val ENGINE_HI = 1
        const val WIND = 2
        const val SKID = 3
        const val COIN = 4
        const val CRASH = 5
        const val LAND = 6
        const val WHOOSH = 7
        const val CLICK = 8
        const val UNLOCK = 9
        const val MILESTONE = 10
        const val START = 11
        const val TICK = 12
        const val ACHIEVE = 13
        const val PURCHASE = 14
        const val DAILY = 15
        const val SAMPLE_COUNT = 16
    }

    private val audioManager =
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private val pool: SoundPool?
    private val ids = IntArray(SAMPLE_COUNT)
    private val loaded = BooleanArray(SAMPLE_COUNT)

    private var engineStream = 0
    private var engineHiStream = 0
    private var windStream = 0
    private var skidStream = 0
    private var ambientStream = 0
    private var musicStream = 0
    private var currentBiome: Biome = Biome.MEADOW
    private var lastAmbientVolume = -1f
    private var lastMusicVolume = -1f
    private var lastAmbientRate = -1f
    private var lastMusicRate = -1f
    private var baseAmbientVolume = -1f
    private var baseMusicVolume = -1f
    private var driveWanted = false
    private var hasFocus = false
    private var ducked = false
    private var lastRate = -1f
    private var lastVolume = -1f
    private var lastHiVolume = -1f
    private var lastHiRate = -1f
    private var lastWindVolume = -1f
    private var lastSkidVolume = -1f
    private var baseEngineVolume = -1f
    private var baseHiVolume = -1f
    private var baseWindVolume = -1f
    private var baseSkidVolume = -1f
    private var lastSkidRate = -1f
    private var lastGear = -1
    private var coinCombo = 0
    private var lastCoinNanos = 0L
    private var released = false

    @Volatile
    var musicEnabled: Boolean = true
        set(value) {
            synchronized(this) {
                if (field == value) return
                field = value
                if (!value) {
                    stopAmbientLocked()
                } else if (driveWanted && enabled && hasFocus) {
                    startAmbientLocked()
                }
            }
        }

    @Volatile
    var enabled: Boolean = true
        set(value) {
            synchronized(this) {
                if (field == value) return
                field = value
                if (!value) {
                    stopLoopsLocked()
                    abandonFocusLocked()
                    driveWanted = false
                }
            }
        }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        synchronized(this) {
            if (released) return@synchronized
            when (change) {
                AudioManager.AUDIOFOCUS_GAIN -> {
                    hasFocus = true
                    ducked = false
                    if (driveWanted && enabled) startLoopsLocked()
                }

                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    hasFocus = false
                    stopLoopsLocked()
                }

                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    ducked = true
                    applyDuckLocked()
                }

                AudioManager.AUDIOFOCUS_LOSS -> {
                    hasFocus = false
                    driveWanted = false
                    stopLoopsLocked()
                }
            }
        }
    }

    private val focusRequest: AudioFocusRequest? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        try {
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener(focusListener)
                .setWillPauseWhenDucked(false)
                .build()
        } catch (ignored: Throwable) {
            null
        }
    } else {
        null
    }

    init {
        pool = try {
            SoundPool.Builder()
                .setMaxStreams(16)
                .setAudioAttributes(attributes)
                .build()
        } catch (ignored: Throwable) {
            null
        }

        val soundPool = pool
        if (soundPool != null) {
            ids[ENGINE] = soundPool.load(context, R.raw.engine_loop, 1)
            ids[ENGINE_HI] = soundPool.load(context, R.raw.engine_hi, 1)
            ids[WIND] = soundPool.load(context, R.raw.wind_loop, 1)
            ids[SKID] = soundPool.load(context, R.raw.skid_loop, 1)
            ids[COIN] = soundPool.load(context, R.raw.coin, 1)
            ids[CRASH] = soundPool.load(context, R.raw.crash, 1)
            ids[LAND] = soundPool.load(context, R.raw.land, 1)
            ids[WHOOSH] = soundPool.load(context, R.raw.whoosh, 1)
            ids[CLICK] = soundPool.load(context, R.raw.click, 1)
            ids[UNLOCK] = soundPool.load(context, R.raw.unlock, 1)
            ids[MILESTONE] = soundPool.load(context, R.raw.milestone, 1)
            ids[START] = soundPool.load(context, R.raw.start, 1)
            ids[TICK] = soundPool.load(context, R.raw.tick, 1)
            ids[ACHIEVE] = soundPool.load(context, R.raw.achieve, 1)
            ids[PURCHASE] = soundPool.load(context, R.raw.purchase, 1)
            ids[DAILY] = soundPool.load(context, R.raw.daily, 1)

            soundPool.setOnLoadCompleteListener { _, sampleId, status ->
                onSampleLoaded(sampleId, status)
            }
        }
    }

    @Synchronized
    private fun onSampleLoaded(sampleId: Int, status: Int) {
        if (released || status != 0) return
        val index = ids.indexOf(sampleId)
        if (index < 0) return
        loaded[index] = true
        if (driveWanted && enabled && hasFocus) {
            startLoopsLocked()
        }
    }

    /** Selects the per-biome ambience + music recipe (stage 08). */
    @Synchronized
    fun setBiome(biome: Biome) {
        if (currentBiome == biome) return
        currentBiome = biome
        val soundPool = pool ?: return
        if (ambientStream != 0) {
            val spec = AudioMixer.ambientFor(biome)
            soundPool.setRate(ambientStream, spec.rate)
            soundPool.setVolume(ambientStream, spec.volume * duckFactor(), spec.volume * duckFactor())
            lastAmbientRate = spec.rate
            baseAmbientVolume = spec.volume
        }
        if (musicStream != 0) {
            val spec = AudioMixer.musicFor(biome)
            soundPool.setRate(musicStream, spec.rate)
            soundPool.setVolume(musicStream, spec.volume * duckFactor(), spec.volume * duckFactor())
            lastMusicRate = spec.rate
            baseMusicVolume = spec.volume
        }
    }

    @Synchronized
    fun startEngine() {
        if (released) return
        driveWanted = true
        if (!enabled) return
        val granted = requestFocusLocked()
        if (!granted) return
        startLoopsLocked()
    }

    @Synchronized
    fun stopEngine() {
        driveWanted = false
        stopLoopsLocked()
        abandonFocusLocked()
    }

    /**
     * Called every frame while driving. [load] is the analogue throttle 0..1,
     * [slip] the absolute tire slip speed and [rpm] the simulated engine speed.
     */
    @Synchronized
    fun updateDrive(
        speedKmh: Float,
        load: Float,
        slip: Float,
        grounded: Boolean,
        rpm: Float,
        gear: Int
    ) {
        if (released || !enabled) return
        if (!hasFocus) return
        if (engineStream == 0) {
            if (driveWanted) startLoopsLocked()
            return
        }
        val soundPool = pool ?: return
        val throttle = load.coerceIn(0f, 1f)
        val rpmFraction = DriveMath.rpmFraction(rpm)

        // Low layer follows revs and also lifts slightly with direct throttle so
        // feathering a climb is audible even at low road speed; the high harmonic
        // only appears near the top.
        val rate = (0.70f + rpmFraction * 0.92f + throttle * 0.06f).coerceIn(0.68f, 1.68f)
        if (abs(rate - lastRate) > 0.02f) {
            soundPool.setRate(engineStream, rate)
            lastRate = rate
        }
        baseEngineVolume = (0.16f + throttle * 0.20f + rpmFraction * 0.12f)
            .coerceAtMost(0.52f)
        val volume = baseEngineVolume * duckFactor()
        if (abs(volume - lastVolume) > 0.015f) {
            soundPool.setVolume(engineStream, volume, volume)
            lastVolume = volume
        }

        if (engineHiStream == 0 && loaded[ENGINE_HI]) {
            startHighLayerLocked()
        }
        if (engineHiStream != 0) {
            baseHiVolume = (rpmFraction * rpmFraction * 0.20f).coerceAtMost(0.20f)
            val hiVolume = baseHiVolume * duckFactor()
            if (abs(hiVolume - lastHiVolume) > 0.012f) {
                soundPool.setVolume(engineHiStream, hiVolume, hiVolume)
                lastHiVolume = hiVolume
            }
            val hiRate = (0.82f + rpmFraction * 0.78f).coerceIn(0.78f, 1.62f)
            if (abs(hiRate - lastHiRate) > 0.03f) {
                soundPool.setRate(engineHiStream, hiRate)
                lastHiRate = hiRate
            }
        }

        if (gear != lastGear && lastGear >= 0 && speedKmh > 12f) {
            playLocked(TICK, if (ducked) 0.02f else 0.08f, 1.15f)
        }
        lastGear = gear

        val speed = speedKmh.coerceIn(0f, DriveMath.GEAR_TOPS.last())
        if (windStream == 0 && loaded[WIND]) startWindLocked()
        if (windStream != 0) {
            baseWindVolume = min(0.32f, speed / 150f)
            val windTarget = baseWindVolume * duckFactor()
            if (abs(windTarget - lastWindVolume) > 0.015f) {
                soundPool.setVolume(windStream, windTarget, windTarget)
                lastWindVolume = windTarget
            }
        }

        baseSkidVolume = if (grounded && slip > 3f) {
            min(0.34f, 0.05f + slip * 0.020f)
        } else {
            0f
        }
        val skidTarget = baseSkidVolume * duckFactor()
        if (skidTarget > 0f) {
            if (skidStream == 0 && loaded[SKID]) {
                skidStream = soundPool.play(ids[SKID], 0f, 0f, 0, -1, 1f)
                lastSkidVolume = 0f
                lastSkidRate = -1f
            }
            if (skidStream != 0) {
                if (abs(skidTarget - lastSkidVolume) > 0.015f) {
                    soundPool.setVolume(skidStream, skidTarget, skidTarget)
                    lastSkidVolume = skidTarget
                }
                val skidRate = (0.82f + slip * 0.017f).coerceIn(0.82f, 1.50f)
                if (abs(skidRate - lastSkidRate) > 0.04f) {
                    soundPool.setRate(skidStream, skidRate)
                    lastSkidRate = skidRate
                }
            }
        } else if (skidStream != 0) {
            soundPool.stop(skidStream)
            skidStream = 0
            lastSkidVolume = -1f
            lastSkidRate = -1f
        }
    }

    private fun startLoopsLocked() {
        if (!enabled || !hasFocus || !driveWanted) return
        val soundPool = pool ?: return
        if (engineStream == 0 && loaded[ENGINE]) {
            engineStream = soundPool.play(ids[ENGINE], 0.02f, 0.02f, 1, -1, 0.8f)
            lastRate = 0.70f
            lastVolume = 0.02f
            baseEngineVolume = 0.02f
            lastGear = -1
        }
        startHighLayerLocked()
        startWindLocked()
        startAmbientLocked()
    }

    private fun startHighLayerLocked() {
        if (!enabled || !hasFocus) return
        val soundPool = pool ?: return
        if (engineHiStream == 0 && loaded[ENGINE_HI]) {
            engineHiStream = soundPool.play(ids[ENGINE_HI], 0f, 0f, 1, -1, 1f)
            lastHiVolume = 0f
            lastHiRate = 1f
            baseHiVolume = 0f
        }
    }

    private fun startWindLocked() {
        if (!enabled || !hasFocus) return
        val soundPool = pool ?: return
        if (windStream == 0 && loaded[WIND]) {
            windStream = soundPool.play(ids[WIND], 0.0f, 0.0f, 0, -1, 1f)
            lastWindVolume = 0f
        }
    }

    private fun startAmbientLocked() {
        if (!enabled || !hasFocus) return
        val soundPool = pool ?: return
        if (ambientStream == 0 && loaded[WIND]) {
            val spec = AudioMixer.ambientFor(currentBiome)
            ambientStream = soundPool.play(ids[WIND], spec.volume, spec.volume, 0, -1, spec.rate)
            lastAmbientVolume = spec.volume
            lastAmbientRate = spec.rate
            baseAmbientVolume = spec.volume
        }
        if (musicEnabled && musicStream == 0 && loaded[ENGINE_HI]) {
            val spec = AudioMixer.musicFor(currentBiome)
            musicStream = soundPool.play(ids[ENGINE_HI], spec.volume, spec.volume, 0, -1, spec.rate)
            lastMusicVolume = spec.volume
            lastMusicRate = spec.rate
            baseMusicVolume = spec.volume
        }
    }

    private fun stopAmbientLocked() {
        val soundPool = pool ?: return
        if (ambientStream != 0) {
            soundPool.stop(ambientStream)
            ambientStream = 0
            lastAmbientVolume = -1f
            lastAmbientRate = -1f
            baseAmbientVolume = -1f
        }
        if (musicStream != 0) {
            soundPool.stop(musicStream)
            musicStream = 0
            lastMusicVolume = -1f
            lastMusicRate = -1f
            baseMusicVolume = -1f
        }
    }

    private fun stopLoopsLocked() {
        val soundPool = pool ?: return
        if (engineStream != 0) {
            soundPool.stop(engineStream)
            engineStream = 0
            lastRate = -1f
            lastVolume = -1f
            baseEngineVolume = -1f
            lastGear = -1
        }
        if (engineHiStream != 0) {
            soundPool.stop(engineHiStream)
            engineHiStream = 0
            lastHiVolume = -1f
            lastHiRate = -1f
            baseHiVolume = -1f
        }
        if (windStream != 0) {
            soundPool.stop(windStream)
            windStream = 0
            lastWindVolume = -1f
            baseWindVolume = -1f
        }
        if (skidStream != 0) {
            soundPool.stop(skidStream)
            skidStream = 0
            lastSkidVolume = -1f
            baseSkidVolume = -1f
            lastSkidRate = -1f
        }
    }

    private fun applyDuckLocked() {
        val soundPool = pool ?: return
        val factor = duckFactor()
        if (engineStream != 0 && baseEngineVolume >= 0f) {
            val volume = baseEngineVolume * factor
            soundPool.setVolume(engineStream, volume, volume)
            lastVolume = volume
        }
        if (engineHiStream != 0 && baseHiVolume >= 0f) {
            val volume = baseHiVolume * factor
            soundPool.setVolume(engineHiStream, volume, volume)
            lastHiVolume = volume
        }
        if (windStream != 0 && baseWindVolume >= 0f) {
            val volume = baseWindVolume * factor
            soundPool.setVolume(windStream, volume, volume)
            lastWindVolume = volume
        }
        if (skidStream != 0 && baseSkidVolume >= 0f) {
            val volume = baseSkidVolume * factor
            soundPool.setVolume(skidStream, volume, volume)
            lastSkidVolume = volume
        }
        if (ambientStream != 0 && baseAmbientVolume >= 0f) {
            val volume = baseAmbientVolume * factor
            soundPool.setVolume(ambientStream, volume, volume)
            lastAmbientVolume = volume
        }
        if (musicStream != 0 && baseMusicVolume >= 0f) {
            val volume = baseMusicVolume * factor
            soundPool.setVolume(musicStream, volume, volume)
            lastMusicVolume = volume
        }
    }

    private fun duckFactor(): Float = AudioMixer.duckFactor(ducked)

    private fun requestFocusLocked(): Boolean {
        if (hasFocus) return true
        val manager = audioManager ?: run {
            hasFocus = true
            return true
        }
        val result = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val request = focusRequest ?: return false
                manager.requestAudioFocus(request)
            } else {
                @Suppress("DEPRECATION")
                manager.requestAudioFocus(
                    focusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }
        } catch (ignored: Throwable) {
            AudioManager.AUDIOFOCUS_REQUEST_FAILED
        }
        hasFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return hasFocus
    }

    private fun abandonFocusLocked() {
        if (!hasFocus && !ducked) return
        hasFocus = false
        ducked = false
        val manager = audioManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { manager.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                manager.abandonAudioFocus(focusListener)
            }
        } catch (ignored: Throwable) {
        }
    }

    /** Coin pitch climbs through a quick pickup streak. */
    @Synchronized
    fun playCoin() {
        val now = System.nanoTime()
        coinCombo = if (now - lastCoinNanos < 1_600_000_000L) coinCombo + 1 else 0
        lastCoinNanos = now
        val rate = 1f + min(6, coinCombo) * 0.07f
        playLocked(COIN, 0.42f, rate)
    }

    @Synchronized
    fun playCrash() = playLocked(CRASH, 0.85f, 1f)

    @Synchronized
    fun playLand(impact: Float) =
        playLocked(LAND, (0.34f + impact * 0.04f).coerceAtMost(0.78f), 1f)

    @Synchronized
    fun playWhoosh() = playLocked(WHOOSH, 0.40f, 1f)

    @Synchronized
    fun playClick() = playLocked(CLICK, 0.30f, 1f)

    @Synchronized
    fun playTick() = playLocked(TICK, 0.22f, 1f)

    @Synchronized
    fun playStart() = playLocked(START, 0.44f, 1f)

    @Synchronized
    fun playUnlock() = playLocked(UNLOCK, 0.52f, 1f)

    @Synchronized
    fun playPurchase() = playLocked(PURCHASE, 0.55f, 1f)

    @Synchronized
    fun playMilestone() = playLocked(MILESTONE, 0.55f, 1f)

    @Synchronized
    fun playAchievement() = playLocked(ACHIEVE, 0.58f, 1f)

    @Synchronized
    fun playDaily() = playLocked(DAILY, 0.58f, 1f)

    private fun playLocked(index: Int, volume: Float, rate: Float) {
        if (released || !enabled) return
        val soundPool = pool ?: return
        if (!loaded[index]) return
        val scaled = volume * duckFactor()
        soundPool.play(ids[index], scaled, scaled, 1, 0, rate)
    }

    @Synchronized
    fun release() {
        if (released) return
        released = true
        stopLoopsLocked()
        abandonFocusLocked()
        pool?.release()
        driveWanted = false
    }
}
