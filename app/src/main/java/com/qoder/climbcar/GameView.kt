package com.qoder.climbcar

import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.util.SparseIntArray
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import com.qoder.climbcar.audio.Haptics
import com.qoder.climbcar.audio.SoundManager
import com.qoder.climbcar.i18n.Loc
import com.qoder.climbcar.game.AchievementState
import com.qoder.climbcar.game.Achievements
import com.qoder.climbcar.audio.AudioMixer
import com.qoder.climbcar.game.AccessibilityFilter
import com.qoder.climbcar.game.AccessibilityOptions
import com.qoder.climbcar.game.Biome
import com.qoder.climbcar.game.CarCosmetics
import com.qoder.climbcar.game.CarProfile
import com.qoder.climbcar.game.Cosmetics
import com.qoder.climbcar.game.CustomTrack
import com.qoder.climbcar.game.TrackCodec
import com.qoder.climbcar.game.DecalStyle
import com.qoder.climbcar.game.DriverCosmetics
import com.qoder.climbcar.game.GameMode
import com.qoder.climbcar.game.GhostRun
import com.qoder.climbcar.game.ModeRules
import com.qoder.climbcar.game.Weekly
import com.qoder.climbcar.game.HelmetStyle
import com.qoder.climbcar.game.OutfitStyle
import com.qoder.climbcar.game.RoofCargoStyle
import com.qoder.climbcar.game.WheelStyle
import com.qoder.climbcar.game.Controls
import com.qoder.climbcar.game.Daily
import com.qoder.climbcar.game.DailySnapshot
import com.qoder.climbcar.game.GameListener
import com.qoder.climbcar.game.GameState
import com.qoder.climbcar.game.HardwareInput
import com.qoder.climbcar.game.GameWorld
import com.qoder.climbcar.game.PlayerStats
import com.qoder.climbcar.game.Terrain
import com.qoder.climbcar.game.Tuning
import com.qoder.climbcar.game.UpgradePart
import com.qoder.climbcar.render.Fa
import com.qoder.climbcar.game.PerformanceTelemetry
import com.qoder.climbcar.render.Fonts
import com.qoder.climbcar.render.FrameGovernor
import com.qoder.climbcar.render.GameRenderer
import com.qoder.climbcar.render.MenuData
import com.qoder.climbcar.render.MenuRenderer
import com.qoder.climbcar.render.MenuTab
import com.qoder.climbcar.render.QualityLevel
import com.qoder.climbcar.render.UiLayout
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * SurfaceView game loop with a modern garage shell and the run screen.
 * Vertical analogue gas/brake sliders live in the bottom corners; every touch
 * keeps its own pointer id so both sliders can be held with separate fingers.
 */
class GameView(context: Context) : SurfaceView(context), SurfaceHolder.Callback, Runnable {

    private companion object {
        const val ZONE_NONE = 0
        const val ZONE_BRAKE = 1
        const val ZONE_GAS = 2
        const val ZONE_SCALE = 100_000
        const val VALUE_SCALE = 10_000
    }

    private enum class Screen {
        MENU,
        GAME
    }

    private val store = ProgressStore(context)
    private val sound = SoundManager(context)
    private val haptics = Haptics(context)

    /** Serialises UI commands (restart/pause/menu) against the render thread. */
    private val worldLock = Any()

    private val gameRenderer = GameRenderer()
    private val menuRenderer = MenuRenderer()

    private var thread: Thread? = null

    @Volatile
    private var running = false

    private var lastFrameNanos = 0L
    private var menuTime = 0f

    @Volatile
    private var screen = Screen.MENU

    @Volatile
    private var world: GameWorld? = null

    @Volatile
    private var gas = 0f

    @Volatile
    private var brake = 0f

    @Volatile
    private var gasTarget = 0f

    @Volatile
    private var brakeTarget = 0f

    @Volatile
    private var gasHeld = false

    @Volatile
    private var brakeHeld = false

    @Volatile
    private var coins = 0

    @Volatile
    private var best = 0f

    @Volatile
    private var ownedCars: Set<String> = emptySet()

    @Volatile
    private var soundEnabled = true

    @Volatile
    private var hapticsEnabled = true

    @Volatile
    private var musicEnabled = true

    @Volatile
    private var accessibility = AccessibilityOptions()
    private var keyGas = false
    private var keyBrake = false
    private var padGas = 0f
    private var padBrake = 0f
    private val colorFilterPaint = Paint()
    private val frameGovernor = FrameGovernor()
    private val telemetry = PerformanceTelemetry()
    private val createdNanos = System.nanoTime()
    private var firstFrameMarked = false

    @Volatile
    private var selectedBiome = Biome.MEADOW

    @Volatile
    private var selectedMode = GameMode.ENDLESS

    @Volatile
    private var weekly: DailySnapshot = DailySnapshot(Weekly.of(Daily.todayEpochDay()), 0f, false)

    @Volatile
    private var stageStars = 0

    @Volatile
    private var achievementPage = 0

    private var editorTrack: CustomTrack = CustomTrack.defaultTrack()
    private var editorCode: String? = null

    @Volatile
    private var selectedCar = CarProfile.CORAL

    @Volatile
    private var completedGoals: Set<String> = emptySet()

    @Volatile
    private var menuTab = MenuTab.HOME

    @Volatile
    private var guidePage = 0

    @Volatile
    private var driverName = "راننده بی‌نام"

    @Volatile
    private var stats = PlayerStats()

    @Volatile
    private var achievements: List<AchievementState> = emptyList()

    @Volatile
    private var daily: DailySnapshot = DailySnapshot(Daily.of(Daily.todayEpochDay()), 0f, false)

    @Volatile
    private var quality = QualityLevel.HIGH

    @Volatile
    private var qualityAuto = true

    @Volatile
    private var sensitivityIndex = 1

    @Volatile
    private var coachText: String? = null

    @Volatile
    private var coachUntilNanos = 0L

    @Volatile
    private var tutorialStage = 0

    @Volatile
    private var viewMeters = 8f

    /** True only when the activity (not the player) paused a running world. */
    @Volatile
    private var autoPaused = false

    @Volatile
    private var attractWorld: GameWorld? = null

    @Volatile
    private var attractDirty = true

    private var attractCrashDelay = 0f

    @Volatile
    private var message: String? = null

    @Volatile
    private var messageUntilNanos = 0L

    /** Short in-run banner for milestones and goals. */
    @Volatile
    private var notice: String? = null

    @Volatile
    private var noticeUntilNanos = 0L

    /** Guards lifetime stats and rewards so a run is banked exactly once. */
    private var runBanked = false

    /** Achievement/daily text that should appear when the player returns to the menu. */
    private var pendingRewardText: String? = null

    private val zones = SparseIntArray()

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        editorTrack = store.customTracks().lastOrNull() ?: CustomTrack.defaultTrack(store.selectedBiome)
        frameGovernor.displayHz = detectRefreshRate()
    }

    private val listener = object : GameListener {
        override fun onCoinCollected(amount: Int) {
            store.addCoins(amount)
            coins = store.coins
            sound.playCoin()
            haptics.coin()
        }

        override fun onLanding(impact: Float) {
            sound.playLand(impact)
            if (impact > 4.5f) haptics.land(impact)
        }

        override fun onTrick(flips: Int, airTime: Float, coins: Int) {
            sound.playWhoosh()
            haptics.tick(12L, 90)
        }

        override fun onCrash(distance: Float, coins: Int, newRecord: Boolean) {
            store.recordBest(distance)
            best = store.bestDistance
            sound.playCrash()
            sound.stopEngine()
            haptics.crash()
            val current = world
            if (current != null) {
                synchronized(worldLock) {
                    bankRun(current, crashed = true)
                }
            }
            refreshProfile()
        }

        override fun onGoalCompleted(coins: Int) {
            val biome = world?.biome ?: selectedBiome
            store.markGoalCompleted(biome)
            completedGoals = store.completedGoalIds()
            val text = Loc.pick(
                "هدف ${Loc.translate(biome.label)} ترکید! +${Fa.number(coins)} سکه",
                "${Loc.translate(biome.label)} goal smashed! +${Fa.number(coins)} coins"
            )
            message = text
            messageUntilNanos = System.nanoTime() + 5_000_000_000L
            showNotice(text, 3.4f)
            sound.playUnlock()
            haptics.playPattern("badge")
        }

        override fun onFuelPickup(amount: Int) {
            showNotice(Loc.pick("سوخت +${Fa.number(amount)}", "Fuel +${Fa.number(amount)}"), 1.6f)
            sound.playCoin()
            haptics.playPattern("fuel")
        }

        override fun onMilestone(meters: Int, coins: Int) {
            showNotice(
                Loc.pick(
                    "${Fa.number(meters)} متر ترکید! +${Fa.number(coins)} سکه",
                    "${Fa.number(meters)} m cleared! +${Fa.number(coins)} coins"
                ),
                2.2f
            )
            sound.playMilestone()
            haptics.tick(7L, 55)
        }
    }

    init {
        Loc.setLocale(store.locale)
        Fonts.load(context)
        holder.addCallback(this)
        isFocusable = true
        keepScreenOn = true

        best = store.bestDistance
        coins = store.coins
        soundEnabled = store.soundEnabled
        hapticsEnabled = store.hapticsEnabled
        ownedCars = store.ownedCarIds()
        completedGoals = store.completedGoalIds()

        selectedBiome = store.selectedBiome
        if (best < selectedBiome.unlockDistance) selectedBiome = Biome.MEADOW
        selectedCar = store.selectedCar
        if (!ownedCars.contains(selectedCar.id)) selectedCar = CarProfile.CORAL
        driverName = store.driverName
        sensitivityIndex = store.sensitivityIndex

        val savedQuality = store.qualityId
        qualityAuto = savedQuality < 0
        quality = if (qualityAuto) detectQuality() else QualityLevel.fromId(savedQuality)
        applyQuality()

        sound.enabled = soundEnabled
        haptics.enabled = hapticsEnabled
        gameRenderer.soundEnabled = soundEnabled
        refreshProfile()
    }

    // ------------------------------------------------------------- lifecycle

    override fun surfaceCreated(holder: SurfaceHolder) {
        startLoop()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        stopLoop()
    }

    fun pauseGame() {
        stopLoop()
        cancelInput()
        synchronized(worldLock) {
            val current = world
            if (current != null && current.state == GameState.RUNNING) {
                current.pause()
                store.recordBest(current.distance)
                best = store.bestDistance
                current.setBest(store.bestDistance)
                autoPaused = true
            }
        }
        sound.stopEngine()
    }

    fun resumeGame() {
        synchronized(worldLock) {
            val current = world
            if (screen == Screen.GAME && current != null && current.state == GameState.PAUSED && autoPaused) {
                current.resume()
                autoPaused = false
                sound.startEngine()
            }
        }
        if (holder.surface.isValid) {
            startLoop()
        }
    }

    fun release() {
        stopLoop()
        synchronized(worldLock) {
            val current = world
            if (current != null && !runBanked) {
                bankRun(current, crashed = current.state == GameState.CRASHED)
            }
            sound.release()
        }
    }

    /** Returns true when the back press was consumed by the game UI. */
    fun handleBack(): Boolean {
        if (screen == Screen.MENU) {
            if (menuTab != MenuTab.HOME) {
                menuTab = MenuTab.HOME
                sound.playClick()
                return true
            }
            return false
        }
        val current = world
        when (current?.state) {
            GameState.RUNNING -> pauseRun()
            else -> goToMenu()
        }
        return true
    }

    private fun startLoop() {
        if (running) return
        running = true
        lastFrameNanos = System.nanoTime()
        thread = Thread(this, "RidgeRiotLoop").also { it.start() }
    }

    private fun stopLoop() {
        running = false
        val current = thread
        thread = null
        if (current != null && current != Thread.currentThread()) {
            try {
                current.join(700)
            } catch (ignored: InterruptedException) {
            }
        }
    }

    override fun run() {
        while (running) {
            val frameStart = System.nanoTime()
            val dt = ((frameStart - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.08f)
            lastFrameNanos = frameStart

            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) {
                sleepBriefly()
                continue
            }

            synchronized(worldLock) {
                val live = world
                if (screen == Screen.GAME && live != null) {
                    val releaseRate = Controls.releaseRateFor(sensitivityIndex)
                    // While a finger holds the slider the mapped value is written
                    // straight through so feathering is rock steady; on release a
                    // sprung decay brings the pedal smoothly back to zero.
                    gas = if (gasHeld) gasTarget else Controls.releaseValue(gas, dt, releaseRate)
                    brake = if (brakeHeld) brakeTarget else Controls.releaseValue(brake, dt, releaseRate)

                    val targetMeters = 8.2f + 2.4f * (live.car.speed / 26f).coerceIn(0f, 1f)
                    viewMeters += (targetMeters - viewMeters) * (1f - exp(-3.2f * dt))
                    val ppm = h / viewMeters
                    live.update(dt, gas, brake, w / ppm, h / ppm)
                    updateCoach(live)
                    if (live.state == GameState.RUNNING) {
                        sound.updateDrive(
                            live.car.speedKmh,
                            gas,
                            max(live.car.rearSlipSpeed, live.car.frontSlipSpeed),
                            live.car.rearGrounded || live.car.frontGrounded,
                            live.car.rpm,
                            live.car.gear
                        )
                    }
                } else if (screen == Screen.MENU) {
                    menuTime += dt
                    gas = 0f
                    brake = 0f
                    gasHeld = false
                    brakeHeld = false
                    val live = attractWorld
                    if (attractDirty || live == null ||
                        live.profile != selectedCar || live.biome != selectedBiome
                    ) {
                        val fresh = GameWorld(
                            Terrain(seed = 2024 + selectedBiome.seedOffset, biome = selectedBiome),
                            selectedCar,
                            store.tuningFor(selectedCar.id),
                            store.cosmeticsFor(selectedCar.id),
                            store.driverCosmetics,
                            selectedMode
                        )
                        fresh.particleScale = quality.particleScale
                        fresh.trackLimit = quality.trackLimit
                        fresh.reducedMotion = accessibility.reducedMotion
                        fresh.startRun()
                        // Roll a second of attract driving before the first frame
                        // so the title screen opens in motion, not on a parked car.
                        val ppm = h / 9.6f
                        repeat(75) {
                            if (fresh.state == GameState.RUNNING) {
                                fresh.update(1f / 60f, 0.68f, 0f, w / ppm, h / ppm)
                            }
                        }
                        attractWorld = fresh
                        attractDirty = false
                        attractCrashDelay = 0f
                    } else if (live.state == GameState.RUNNING) {
                        val ppm = h / 9.6f
                        val demoGas = 0.62f + 0.10f * sin(menuTime * 0.85f)
                        live.update(dt, demoGas, 0f, w / ppm, h / ppm)
                        if (live.state != GameState.RUNNING) attractCrashDelay = 0.85f
                    } else {
                        attractCrashDelay -= dt
                        if (attractCrashDelay <= 0f) {
                            attractWorld = null
                        }
                    }
                }
            }

            if (!holder.surface.isValid) {
                sleepBriefly()
                continue
            }

            var canvas: Canvas? = null
            try {
                synchronized(worldLock) {
                    canvas = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        holder.lockHardwareCanvas()
                    } else {
                        holder.lockCanvas()
                    }
                    val drawWorld = world
                    if (canvas != null) {
                        val filter = accessibility.colorblind > 0
                        val layer = if (filter) canvas!!.saveLayer(null, colorFilterPaint) else -1
                        if (screen == Screen.GAME && drawWorld != null) {
                            gameRenderer.draw(
                                canvas!!,
                                drawWorld,
                                w,
                                h,
                                gas,
                                brake,
                                viewMeters,
                                activeCoach(),
                                activeNotice(),
                                quality,
                                Controls.exponentFor(sensitivityIndex)
                            )
                        } else {
                            val live = attractWorld
                            menuRenderer.draw(canvas!!, buildMenuData(), w, h, menuTime, live)
                        }
                        if (layer >= 0) canvas!!.restoreToCount(layer)
                    }
                }
            } catch (ignored: Exception) {
                // The surface can disappear between the validity check and lockCanvas.
            } finally {
                if (canvas != null) {
                    try {
                        holder.unlockCanvasAndPost(canvas)
                    } catch (ignored: Exception) {
                    }
                }
            }

            val elapsedMs = (System.nanoTime() - frameStart) / 1_000_000L
            if (!firstFrameMarked) {
                firstFrameMarked = true
                telemetry.markStartup((System.nanoTime() - createdNanos) / 1_000_000L)
            }
            telemetry.recordFrame(elapsedMs.toFloat())
            val action = frameGovernor.observe(elapsedMs, quality, qualityAuto && screen == Screen.GAME)
            if (action != 0) {
                val values = QualityLevel.values()
                val idx = (values.indexOf(quality) + action).coerceIn(0, values.lastIndex)
                quality = values[idx]
                applyQuality()
            }
            val sleepMs = if (screen == Screen.GAME) {
                frameGovernor.sleepMs(elapsedMs, quality)
            } else {
                (16L - elapsedMs).coerceAtLeast(0L)
            }
            if (sleepMs > 0L) {
                try {
                    Thread.sleep(sleepMs)
                } catch (ignored: InterruptedException) {
                    return
                }
            }
        }
    }

    private fun sleepBriefly() {
        try {
            Thread.sleep(10)
        } catch (ignored: InterruptedException) {
        }
    }

    private fun updateCoach(world: GameWorld) {
        if (store.tutorialSeen) {
            coachText = null
            return
        }
        when (tutorialStage) {
            0 -> {
                if (world.state == GameState.RUNNING && world.distance < 14f) {
                    if (activeCoach() == null) {
                        showCoach(
                            Loc.pick(
                                "اسلایدر سبز گاز رو پایین-راست آروم بکش بالا، داداش",
                                "Slide the green gas slider up a little, mate"
                            ),
                            5.2f
                        )
                    }
                } else {
                    tutorialStage = 1
                    coachText = null
                }
            }

            1 -> {
                if (world.state == GameState.RUNNING && world.airTime > 0.24f) {
                    showCoach(
                        Loc.pick(
                            "تو هوا گاز دماغه را بالا و ترمز پایین می‌آورد؛ آروم تنظیم کن",
                            "In the air gas pitches nose-up and brake nose-down; feather it"
                        ),
                        4.2f
                    )
                    tutorialStage = 2
                }
            }

            2 -> {
                if (world.state == GameState.RUNNING && !world.car.isAirborne &&
                    world.bestAirTime > 0.5f
                ) {
                    showCoach(
                        Loc.pick(
                            "تو هوا با گاز و ترمز زاویه را تنظیم کن؛ سقف یا دماغه اول = داغون.",
                            "Use gas/brake to adjust air angle; roof or nose first = wrecked."
                        ),
                        4.2f
                    )
                    tutorialStage = 3
                    store.tutorialSeen = true
                }
            }
        }
    }

    private fun activeCoach(): String? {
        if (coachText == null) return null
        return if (System.nanoTime() < coachUntilNanos) coachText else null
    }

    private fun activeNotice(): String? {
        if (notice == null) return null
        return if (System.nanoTime() < noticeUntilNanos) notice else null
    }

    private fun showNotice(text: String, seconds: Float) {
        notice = text
        noticeUntilNanos = System.nanoTime() + (seconds * 1_000_000_000L).toLong()
    }

    private fun showCoach(text: String, seconds: Float) {
        coachText = text
        coachUntilNanos = System.nanoTime() + (seconds * 1_000_000_000L).toLong()
    }

    // ------------------------------------------------------------- menu data

    private fun buildMenuData(): MenuData {
        val remaining = (messageUntilNanos - System.nanoTime()) / 1_000_000_000f
        val messageText = if (remaining > 0f) message else null
        val life = if (remaining > 0.6f) 1f else (remaining / 0.6f).coerceIn(0f, 1f)
        return MenuData(
            tab = menuTab,
            biome = selectedBiome,
            profile = selectedCar,
            coins = coins,
            best = best,
            runsPlayed = stats.runs,
            ownedCarIds = ownedCars,
            completedGoals = completedGoals,
            soundEnabled = soundEnabled,
            hapticsEnabled = hapticsEnabled,
            driverName = driverName,
            stats = stats,
            achievements = achievements,
            daily = daily,
            quality = quality,
            qualityAuto = qualityAuto,
            sensitivityIndex = sensitivityIndex,
            guidePage = guidePage,
            message = messageText,
            messageLife = life,
            english = Loc.english,
            tuning = store.tuningFor(selectedCar.id),
            cosmetics = store.cosmeticsFor(selectedCar.id),
            driverCosmetics = store.driverCosmetics,
            mode = selectedMode,
            weekly = weekly,
            stageStars = stageStars,
            history = store.history(),
            leaderboard = store.leaderboard(5),
            gems = store.gems,
            achievementPage = achievementPage,
            musicEnabled = musicEnabled,
            accessibility = accessibility,
            editorTrack = editorTrack,
            editorCode = editorCode
        )
    }

    private fun refreshProfile() {
        best = store.bestDistance
        coins = store.coins
        ownedCars = store.ownedCarIds()
        completedGoals = store.completedGoalIds()
        driverName = store.driverName
        stats = store.playerStats()
        achievements = Achievements.states(stats, store.claimedAchievementIds())
        daily = store.dailySnapshot()
        sensitivityIndex = store.sensitivityIndex
        soundEnabled = store.soundEnabled
        hapticsEnabled = store.hapticsEnabled
        musicEnabled = store.musicEnabled
        accessibility = store.accessibility
        applyAccessibility()
        selectedMode = store.selectedMode
        weekly = store.weeklySnapshot()
        stageStars = store.stageStarsFor(selectedBiome)
    }

    private fun refreshRewardsOnly() {
        coins = store.coins
        best = store.bestDistance
        stats = store.playerStats()
        achievements = Achievements.states(stats, store.claimedAchievementIds())
        daily = store.dailySnapshot()
    }

    // ---------------------------------------------------------------- screens

    private fun startGame() {
        val custom = if (menuTab == MenuTab.EDITOR && editorTrack.validate().isEmpty()) editorTrack else null
        val playBiome = custom?.biome ?: selectedBiome
        val terrain = if (custom != null) {
            Terrain(seed = custom.seed, biome = playBiome, customTrack = custom)
        } else {
            Terrain(seed = 2024 + selectedBiome.seedOffset, biome = selectedBiome)
        }
        val newWorld = GameWorld(
            terrain,
            selectedCar,
            store.tuningFor(selectedCar.id),
            store.cosmeticsFor(selectedCar.id),
            store.driverCosmetics,
            selectedMode
        )
        newWorld.setBest(store.bestDistance)
        newWorld.listener = listener
        newWorld.particleScale = quality.particleScale
        newWorld.trackLimit = quality.trackLimit
        newWorld.ghostRun = store.ghostFor(selectedBiome, selectedMode, selectedCar.id)
        newWorld.reducedMotion = accessibility.reducedMotion
        newWorld.startRun()

        synchronized(worldLock) {
            world = newWorld
            screen = Screen.GAME
            cancelInput()
            autoPaused = false
            message = null
            viewMeters = 8f
            tutorialStage = 0
            coachText = null
            notice = null
            runBanked = false
            pendingRewardText = null
            attractDirty = true
            store.recordRun()
            gameRenderer.soundEnabled = soundEnabled
            gameRenderer.quality = quality
            gameRenderer.accessibility = accessibility
        }

        sound.enabled = soundEnabled
        sound.musicEnabled = musicEnabled
        sound.setBiome(playBiome)
        haptics.enabled = hapticsEnabled
        sound.startEngine()
        sound.playStart()
        haptics.tick(10L, 80)
    }

    private fun restartRun() {
        synchronized(worldLock) {
            val current = world ?: return
            if (!runBanked) bankRun(current, crashed = current.state == GameState.CRASHED)
            current.restart()
            current.particleScale = quality.particleScale
            current.trackLimit = quality.trackLimit
            cancelInput()
            autoPaused = false
            viewMeters = 8f
            if (!store.tutorialSeen) {
                tutorialStage = 0
            }
            coachText = null
            notice = null
            runBanked = false
            store.recordRun()
        }
        sound.startEngine()
        sound.playStart()
        haptics.tick(8L, 70)
    }

    private fun pauseRun() {
        synchronized(worldLock) {
            val current = world ?: return
            if (current.state != GameState.RUNNING) return
            current.pause()
            autoPaused = false
            cancelInput()
            store.recordBest(current.distance)
            best = store.bestDistance
            current.setBest(store.bestDistance)
        }
        sound.stopEngine()
        haptics.tick(8L, 70)
    }

    private fun resumeRun() {
        synchronized(worldLock) {
            val current = world ?: return
            current.resume()
            autoPaused = false
        }
        sound.startEngine()
        haptics.tick(8L, 60)
    }

    private fun goToMenu() {
        var summary: String? = null
        synchronized(worldLock) {
            val current = world
            if (current != null) {
                val distance = current.distance
                val runCoins = current.runCoins
                if (!runBanked) bankRun(current, crashed = current.state == GameState.CRASHED)
                store.recordBest(max(current.bestDistance, distance))
                if (distance >= 5f) {
                    summary = Loc.pick(
                        "این دور ${Fa.number(distance.toInt())} متر و ${Fa.number(runCoins)} سکه بود. دوباره بزن!",
                        "That run: ${Fa.number(distance.toInt())} m and ${Fa.number(runCoins)} coins. Go again!"
                    )
                }
            }
            val reward = pendingRewardText
            pendingRewardText = null
            if (reward != null) {
                summary = if (summary == null) reward else "$summary  •  $reward"
            }
            sound.stopEngine()
            cancelInput()
            world = null
            screen = Screen.MENU
            attractDirty = true
            helpReset()
            viewMeters = 8f
            menuTime = 0f
            message = null
            messageUntilNanos = 0L
            refreshProfile()
        }
        summary?.let { showMessage(it) }
    }

    private fun helpReset() {
        coachText = null
        notice = null
    }

    private fun bankRun(current: GameWorld, crashed: Boolean): String? {
        if (runBanked) return null
        runBanked = true
        val distance = max(0f, current.distance)
        store.recordBest(distance)
        val ghostRun = current.finishGhost(distance)
        store.recordRunEnd(
            distance = distance,
            airTime = current.totalAirTime,
            jumps = current.jumpCount,
            flips = current.flipCount,
            topSpeedKmh = current.topSpeedKmh,
            crashed = crashed,
            biome = current.biome,
            mode = selectedMode,
            carId = selectedCar.id,
            ghost = ghostRun
        )
        val newly = store.claimAchievements()
        val dailyResult = store.recordDailyRun(
            day = Daily.todayEpochDay(),
            distance = distance,
            runCoins = current.runCoins,
            airTime = current.totalAirTime,
            topSpeedKmh = current.topSpeedKmh
        )
        val weeklyResult = if (selectedMode == GameMode.WEEKLY) {
            store.recordWeeklyRun(
                epochDay = Daily.todayEpochDay(),
                distance = distance,
                runCoins = current.runCoins,
                airTime = current.totalAirTime,
                topSpeedKmh = current.topSpeedKmh
            )
        } else null
        if (current.modeConfig.starLadder || selectedMode == GameMode.STAGE) {
            store.recordStageStars(current.biome, current.goalTier)
            stageStars = store.stageStarsFor(current.biome)
        }
        val cupBonus = if (selectedMode == GameMode.CUP && current.cupPassed) {
            store.recordCupTrophy()
            val roundIndex = com.qoder.climbcar.game.Cup.ROUNDS.indexOfFirst { it.biomeId == current.biome.id }.coerceAtLeast(0)
            val round = com.qoder.climbcar.game.Cup.roundFor(roundIndex)
            store.addCoins(round.reward)
            Loc.pick(
                "جام: دور رد شد! +${Fa.number(round.reward)} سکه",
                "Cup: round cleared! +${Fa.number(round.reward)} coins"
            )
        } else ""
        refreshRewardsOnly()
        var reward = ""
        if (newly.isNotEmpty()) {
            sound.playAchievement()
            haptics.playPattern("badge")
            val total = newly.sumOf { it.reward }
            reward = if (newly.size == 1) {
                Loc.pick(
                    "نشان «${Loc.translate(newly[0].title)}» باز شد! +${Fa.number(total)} سکه",
                    "Badge “${Loc.translate(newly[0].title)}” unlocked! +${Fa.number(total)} coins"
                )
            } else {
                Loc.pick(
                    "${Fa.number(newly.size)} نشان باز شد! +${Fa.number(total)} سکه",
                    "${Fa.number(newly.size)} badges unlocked! +${Fa.number(total)} coins"
                )
            }
        }
        if (dailyResult != null) {
            sound.playDaily()
            haptics.tick(24L, 140)
            val dailyText = Loc.pick(
                "چالش امروز زدی! +${Fa.number(dailyResult.reward)} سکه",
                "Daily challenge cleared! +${Fa.number(dailyResult.reward)} coins"
            )
            reward = if (reward.isEmpty()) dailyText else "$reward  •  $dailyText"
        }
        if (weeklyResult != null) {
            sound.playDaily()
            val weeklyText = Loc.pick(
                "چالش هفتگی زدی! +${Fa.number(weeklyResult.reward)} سکه",
                "Weekly challenge cleared! +${Fa.number(weeklyResult.reward)} coins"
            )
            reward = if (reward.isEmpty()) weeklyText else "$reward  •  $weeklyText"
        }
        if (cupBonus.isNotEmpty()) {
            reward = if (reward.isEmpty()) cupBonus else "$reward  •  $cupBonus"
        }
        if (reward.isNotEmpty()) pendingRewardText = reward
        return reward
    }

    private fun toggleSound() {
        soundEnabled = !soundEnabled
        store.soundEnabled = soundEnabled
        sound.enabled = soundEnabled
        gameRenderer.soundEnabled = soundEnabled
        if (soundEnabled) {
            sound.playClick()
            haptics.tick(8L, 60)
            if (screen == Screen.GAME && world?.state == GameState.RUNNING) {
                sound.startEngine()
            }
        } else {
            sound.stopEngine()
        }
    }

    private fun toggleHaptics() {
        hapticsEnabled = !hapticsEnabled
        store.hapticsEnabled = hapticsEnabled
        haptics.enabled = hapticsEnabled
        if (hapticsEnabled) haptics.tick(10L, 70)
        sound.playTick()
    }

    private fun toggleMusic() {
        musicEnabled = !musicEnabled
        store.musicEnabled = musicEnabled
        sound.musicEnabled = musicEnabled
        if (musicEnabled) sound.playClick() else sound.playTick()
        haptics.tick(8L, 50)
    }

    private fun toggleLocale() {
        Loc.setLocale(if (Loc.english) "fa" else "en")
        store.locale = if (Loc.english) "en" else "fa"
        refreshProfile()
        sound.playTick()
        haptics.tick(8L, 50)
    }

    private fun selectQuality(index: Int) {
        if (index == 5) {
            qualityAuto = true
            store.qualityId = -1
            quality = detectQuality()
        } else {
            val level = QualityLevel.values().getOrNull(index) ?: return
            qualityAuto = false
            quality = level
            store.qualityId = level.id
        }
        applyQuality()
        sound.playTick()
        haptics.tick(10L, 70)
        showMessage(
            Loc.pick(
                "گرافیک: ${Loc.translate(quality.label)} • ${Loc.translate(quality.description)}",
                "Graphics: ${Loc.translate(quality.label)} • ${Loc.translate(quality.description)}"
            ),
            3.4f
        )
    }

    private fun applyQuality() {
        gameRenderer.quality = quality
        world?.particleScale = quality.particleScale
        world?.trackLimit = quality.trackLimit
    }

    private fun applyAccessibility() {
        gameRenderer.accessibility = accessibility
        world?.reducedMotion = accessibility.reducedMotion
        attractWorld?.reducedMotion = accessibility.reducedMotion
        colorFilterPaint.colorFilter = if (accessibility.colorblind > 0) {
            ColorMatrixColorFilter(ColorMatrix(AccessibilityFilter.colorMatrix(accessibility.colorblind)))
        } else null
    }

    private fun updateAccessibility(next: AccessibilityOptions) {
        accessibility = next
        store.accessibility = next
        applyAccessibility()
        attractDirty = true
    }

    @Suppress("DEPRECATION")
    private fun detectRefreshRate(): Float {
        return try {
            val activity = context as? Activity
            val hz = activity?.windowManager?.defaultDisplay?.refreshRate ?: 60f
            if (hz.isFinite() && hz > 30f) hz else 60f
        } catch (_: Throwable) {
            60f
        }
    }

    private fun detectQuality(): QualityLevel {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val metrics = context.resources.displayMetrics
        return QualityLevel.autoDetect(
            isLowRamDevice = activityManager?.isLowRamDevice ?: false,
            maxMemoryMb = activityManager?.memoryClass ?: 256,
            smallestScreenPx = min(metrics.widthPixels, metrics.heightPixels)
        )
    }

    private fun showMessage(text: String, seconds: Float = 3.4f) {
        message = text
        messageUntilNanos = System.nanoTime() + (seconds * 1_000_000_000L).toLong()
    }

    // ------------------------------------------------------------------ input

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            performClick()
        }
        if (screen == Screen.MENU) {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                handleMenuTap(event.x, event.y)
            }
            return true
        }

        val current = world ?: return true
        when (current.state) {
            GameState.PAUSED -> {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    handlePauseTap(event.x, event.y)
                }
                return true
            }

            GameState.CRASHED -> {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    handleCrashTap(event.x, event.y)
                }
                return true
            }

            else -> Unit
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val layout = UiLayout.game(width.toFloat(), height.toFloat())
                if (expanded(layout.pause, height.toFloat(), height * 0.014f).contains(event.x, event.y)) {
                    pauseRun()
                } else {
                    trackPedal(event.getPointerId(0), event.getX(0), event.getY(0), allowAssign = true)
                }
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                val index = event.actionIndex
                trackPedal(event.getPointerId(index), event.getX(index), event.getY(index), allowAssign = true)
            }

            MotionEvent.ACTION_MOVE -> {
                for (index in 0 until event.pointerCount) {
                    val id = event.getPointerId(index)
                    // Assigned sliders follow the finger's Y exactly; an unassigned
                    // finger can still slide onto a slider and grab it.
                    trackPedal(id, event.getX(index), event.getY(index), allowAssign = true)
                }
            }

            MotionEvent.ACTION_POINTER_UP -> {
                zones.delete(event.getPointerId(event.actionIndex))
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                zones.clear()
            }
        }
        updateInputTargets()
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun handleMenuTap(x: Float, y: Float) {
        val layout = UiLayout.menu(width.toFloat(), height.toFloat())

        val tabIndex = layout.tabIndexAt(x, y)
        if (tabIndex >= 0) {
            val tab = MenuTab.values()[tabIndex]
            if (tab != menuTab) {
                menuTab = tab
                if (tab == MenuTab.GUIDE) guidePage = 0
                if (tab == MenuTab.ACHIEVEMENTS) achievementPage = 0
                sound.playTick()
                haptics.tick(6L, 45)
                refreshProfile()
            }
            return
        }

        if (layout.sound.contains(x, y)) {
            toggleSound()
            return
        }

        if (layout.start.contains(x, y)) {
            sound.playClick()
            startGame()
            return
        }

        when (menuTab) {
            MenuTab.HOME -> {
                if (layout.modePill.contains(x, y)) {
                    val next = GameMode.values()[(selectedMode.ordinal + 1) % GameMode.values().size]
                    selectedMode = next
                    store.selectedMode = next
                    attractDirty = true
                    sound.playClick()
                    haptics.tick(8L, 55)
                    val cfg = ModeRules.config(next)
                    showMessage(Loc.pick(
                        "حالت: ${next.label} • ${cfg.description}",
                        "Mode: ${next.labelEn} • ${cfg.descriptionEn}"
                    ))
                    return
                }
                if (layout.homeProfile.contains(x, y)) {
                    menuTab = MenuTab.PROFILE
                    sound.playTick()
                    return
                }
                val biomeIndex = layout.biomeIndexAt(x, y)
                if (biomeIndex >= 0) {
                    val biome = Biome.values()[biomeIndex]
                    if (best >= biome.unlockDistance) {
                        if (biome != selectedBiome) {
                            selectedBiome = biome
                            store.selectedBiome = biome
                            stageStars = store.stageStarsFor(biome)
                            attractDirty = true
                            sound.playClick()
                            haptics.tick(8L, 60)
                        }
                    } else {
                        showMessage(
                            Loc.pick(
                                "تا ${Fa.number(biome.unlockDistance.toInt())} متر برو، بعدش این محیط باز می‌شه",
                                "Reach ${Fa.number(biome.unlockDistance.toInt())} m to unlock this biome"
                            )
                        )
                        sound.playClick()
                    }
                }
            }

            MenuTab.GARAGE -> {
                val upgradeIndex = layout.upgradeIndexAt(x, y)
                if (upgradeIndex >= 0) {
                    val part = UpgradePart.values()[upgradeIndex]
                    val level = store.upgradeLevel(selectedCar.id, part)
                    when {
                        level >= part.maxLevel -> {
                            showMessage(Loc.pick("${Loc.translate(part.label)} فول شده!", "${Loc.translate(part.label)} is maxed!"))
                            sound.playClick()
                        }
                        store.purchaseUpgrade(selectedCar.id, part) -> {
                            coins = store.coins
                            attractDirty = true
                            sound.playPurchase()
                            haptics.tick(14L, 90)
                            showMessage(
                                Loc.pick(
                                    "${Loc.translate(part.label)} ارتقا خورد؛ تو گاراژ ببینش!",
                                    "${Loc.translate(part.label)} upgraded; check it in the garage!"
                                )
                            )
                        }
                        else -> {
                            val cost = part.costFor(level)
                            showMessage(
                                Loc.pick(
                                    "${Fa.number(cost - coins)} سکه کم داری، برو چند تا جمع کن",
                                    "${Fa.number(cost - coins)} coins short. Go collect some more."
                                )
                            )
                            sound.playClick()
                        }
                    }
                    return
                }
                val carIndex = layout.carIndexAt(x, y)
                if (carIndex >= 0) {
                    val profile = CarProfile.values()[carIndex]
                    if (ownedCars.contains(profile.id)) {
                        if (profile != selectedCar) {
                            selectedCar = profile
                            store.selectedCar = profile
                            attractDirty = true
                            sound.playClick()
                            haptics.tick(8L, 60)
                        }
                    } else if (store.purchase(profile)) {
                        coins = store.coins
                        ownedCars = store.ownedCarIds()
                        selectedCar = profile
                        store.selectedCar = profile
                        attractDirty = true
                        sound.playPurchase()
                        haptics.tick(20L, 130)
                        val badge = claimNow()
                        if (badge == null) {
                            showMessage(
                                Loc.pick(
                                    "${Loc.translate(profile.label)} خریداری شد. حالا بترکون!",
                                    "${Loc.translate(profile.label)} purchased. Go tear it up!"
                                )
                            )
                        }
                    } else {
                        showMessage(
                            Loc.pick(
                                "${Fa.number(profile.price - coins)} سکه کم داری، برو چند تا جمع کن",
                                "${Fa.number(profile.price - coins)} coins short. Go collect some more."
                            )
                        )
                        sound.playClick()
                    }
                }
            }

            MenuTab.PROFILE -> {
                if (layout.editName.contains(x, y)) {
                    sound.playClick()
                    showRenameDialog()
                }
            }

            MenuTab.ACHIEVEMENTS -> {
                val perPage = 12
                val pages = ((achievements.size + perPage - 1) / perPage).coerceAtLeast(1)
                when {
                    layout.guidePrev.contains(x, y) -> {
                        if (achievementPage > 0) achievementPage -= 1
                        sound.playTick()
                    }
                    layout.guideNext.contains(x, y) -> {
                        if (achievementPage < pages - 1) achievementPage += 1
                        sound.playTick()
                    }
                }
            }

            MenuTab.SETTINGS -> {
                when {
                    layout.soundToggle.contains(x, y) -> toggleSound()
                    layout.hapticsToggle.contains(x, y) -> toggleHaptics()
                    layout.musicToggle.contains(x, y) -> toggleMusic()
                    layout.languageToggle.contains(x, y) -> toggleLocale()
                    layout.resetTutorial.contains(x, y) -> {
                        store.tutorialSeen = false
                        tutorialStage = 0
                        sound.playTick()
                        showMessage(
                            Loc.pick(
                                "آموزش دوباره روشن شد؛ از اول یاد بگیر.",
                                "Tutorial re-enabled. Learn the ropes again."
                            ),
                            3f
                        )
                    }

                    layout.resetProgress.contains(x, y) -> showResetDialog()
                    layout.saveExport.contains(x, y) -> {
                        try {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                            cm?.setPrimaryClip(android.content.ClipData.newPlainText("Ridge Riot save", store.exportSave()))
                            sound.playUnlock()
                            showMessage(Loc.pick("کد پشتیبان سیو کپی شد", "Save backup code copied"))
                        } catch (_: Throwable) {
                            sound.playClick()
                            showMessage(Loc.pick("کپی نشد؛ دوباره امتحان کن", "Copy failed; try again"))
                        }
                    }
                    layout.saveImport.contains(x, y) -> {
                        val text = try {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                            val clip = cm?.primaryClip
                            if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(context).toString() else null
                        } catch (_: Throwable) {
                            null
                        }
                        if (store.importSave(text)) {
                            refreshProfile()
                            applyQuality()
                            attractDirty = true
                            sound.playUnlock()
                            haptics.playPattern("badge")
                            showMessage(Loc.pick("سیو با موفقیت برگشت", "Save imported successfully"))
                        } else {
                            sound.playClick()
                            showMessage(Loc.pick("کد سیو معتبر نیست", "That save code is not valid"))
                        }
                    }
                    else -> {
                        val a11yIndex = layout.a11yIndexAt(x, y)
                        if (a11yIndex >= 0) {
                            val a = accessibility
                            val next = when (a11yIndex) {
                                0 -> a.copy(colorblind = (a.colorblind + 1) % com.qoder.climbcar.game.ColorblindMode.values().size)
                                1 -> a.copy(highContrast = !a.highContrast)
                                2 -> a.copy(reducedMotion = !a.reducedMotion)
                                3 -> a.copy(leftHanded = !a.leftHanded)
                                4 -> a.copy(largePedals = !a.largePedals)
                                else -> {
                                    val scales = intArrayOf(100, 115, 130, 85)
                                    val at = scales.indexOf(a.textScale).let { if (it < 0) 3 else it }
                                    a.copy(textScale = scales[(at + 1) % scales.size])
                                }
                            }
                            updateAccessibility(next)
                            sound.playTick()
                            haptics.tick(8L, 55)
                            return
                        }
                        val qualityIndex = layout.qualityIndexAt(x, y)
                        if (qualityIndex >= 0) {
                            selectQuality(qualityIndex)
                            return
                        }
                        val sensIndex = layout.sensitivityIndexAt(x, y)
                        if (sensIndex >= 0) {
                            sensitivityIndex = sensIndex
                            store.sensitivityIndex = sensIndex
                            sound.playTick()
                            haptics.tick(8L, 55)
                        }
                    }
                }
            }

            MenuTab.EDITOR -> {
                val editorIndex = layout.editorIndexAt(x, y)
                if (editorIndex >= 0) {
                    when (editorIndex) {
                        0 -> {
                            editorTrack = editorTrack.addPoint()
                            editorCode = null
                            sound.playTick()
                        }
                        1 -> {
                            editorTrack = editorTrack.raiseLast()
                            editorCode = null
                            sound.playTick()
                        }
                        2 -> {
                            editorTrack = editorTrack.lowerLast()
                            editorCode = null
                            sound.playTick()
                        }
                        3 -> {
                            val biomes = Biome.values()
                            val next = biomes[(editorTrack.biome.ordinal + 1) % biomes.size]
                            editorTrack = editorTrack.copy(biomeId = next.id)
                            editorCode = null
                            sound.playClick()
                        }
                        4 -> {
                            if (editorTrack.validate().isEmpty()) {
                                sound.playClick()
                                startGame()
                            } else {
                                editorTrack = CustomTrack.defaultTrack(editorTrack.biome)
                                editorCode = null
                                sound.playClick()
                            }
                        }
                        5 -> {
                            if (editorTrack.validate().isNotEmpty()) {
                                editorTrack = CustomTrack.defaultTrack(editorTrack.biome)
                            }
                            val code = store.saveCustomTrack(editorTrack)
                            editorCode = code
                            try {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                cm?.setPrimaryClip(android.content.ClipData.newPlainText("Ridge Riot track", code))
                            } catch (_: Throwable) {
                            }
                            sound.playUnlock()
                            haptics.playPattern("badge")
                            showMessage(Loc.pick(
                                "مسیر ذخیره و کد اشتراکش کپی شد",
                                "Track saved and share code copied"
                            ))
                        }
                    }
                    return
                }
            }

            MenuTab.CUSTOMIZE -> {
                val cosmeticIndex = layout.cosmeticIndexAt(x, y)
                if (cosmeticIndex >= 0) {
                    val car = store.cosmeticsFor(selectedCar.id)
                    val driver = store.driverCosmetics
                    val ok = if (cosmeticIndex < 6) {
                        val next = when (cosmeticIndex) {
                            0 -> (car.paint + 1) % Cosmetics.PAINT_COLOURS.size
                            1 -> (car.roof + 1) % Cosmetics.ROOF_COLOURS.size
                            2 -> (car.accent + 1) % Cosmetics.ACCENT_COLOURS.size
                            3 -> (car.decal + 1) % DecalStyle.values().size
                            4 -> (car.wheel + 1) % WheelStyle.values().size
                            else -> (car.cargo + 1) % RoofCargoStyle.values().size
                        }
                        store.purchaseCosmetic(selectedCar.id, cosmeticIndex, next)
                    } else {
                        val slot = cosmeticIndex - 6
                        val next = when (slot) {
                            0 -> (driver.helmet + 1) % HelmetStyle.values().size
                            else -> (driver.outfit + 1) % OutfitStyle.values().size
                        }
                        store.purchaseDriverCosmetic(slot, next)
                    }
                    if (ok) {
                        coins = store.coins
                        attractDirty = true
                        sound.playPurchase()
                        haptics.tick(12L, 80)
                    } else {
                        sound.playClick()
                        showMessage(Loc.pick("۱۸ سکه کم داری، برو چند تا جمع کن", "18 coins short. Go collect some more."))
                    }
                    return
                }
            }

            MenuTab.GUIDE -> {
                when {
                    layout.guidePrev.contains(x, y) -> {
                        if (guidePage > 0) guidePage -= 1
                        sound.playTick()
                    }

                    layout.guideNext.contains(x, y) -> {
                        if (guidePage < 3) {
                            guidePage += 1
                        } else {
                            menuTab = MenuTab.HOME
                            guidePage = 0
                        }
                        sound.playTick()
                    }
                }
            }
        }
    }

    private fun claimNow(): String? {
        val newly = store.claimAchievements()
        if (newly.isEmpty()) return null
        refreshRewardsOnly()
        sound.playAchievement()
        haptics.playPattern("badge")
        val total = newly.sumOf { it.reward }
        showMessage(
            Loc.pick(
                "نشان باز شد! +${Fa.number(total)} سکه",
                "Badge unlocked! +${Fa.number(total)} coins"
            ),
            3.2f
        )
        return ""
    }

    private fun handlePauseTap(x: Float, y: Float) {
        val layout = UiLayout.game(width.toFloat(), height.toFloat())
        when {
            layout.pauseResume.contains(x, y) -> {
                sound.playClick()
                resumeRun()
            }

            layout.pauseRestart.contains(x, y) -> {
                sound.playClick()
                restartRun()
            }

            layout.pauseMenu.contains(x, y) -> {
                sound.playClick()
                goToMenu()
            }

            layout.pauseSound.contains(x, y) -> {
                toggleSound()
            }
        }
    }

    private fun handleCrashTap(x: Float, y: Float) {
        val current = world ?: return
        if (current.elapsed - current.crashAt < 0.55f) return
        val layout = UiLayout.game(width.toFloat(), height.toFloat())
        when {
            layout.crashRestart.contains(x, y) -> {
                sound.playClick()
                restartRun()
            }

            layout.crashMenu.contains(x, y) -> {
                sound.playClick()
                goToMenu()
            }
        }
    }

    private fun assignPedal(pointerId: Int, x: Float, y: Float) {
        val heightF = height.toFloat()
        val layout = UiLayout.game(width.toFloat(), heightF)
        val gasBounds = expanded(layout.gasTrack, heightF)
        val brakeBounds = expanded(layout.brakeTrack, heightF)
        when {
            gasBounds.contains(x, y) ->
                zones.put(pointerId, encode(ZONE_GAS, sliderValueAt(y, layout.gasTrack)))
            brakeBounds.contains(x, y) ->
                zones.put(pointerId, encode(ZONE_BRAKE, sliderValueAt(y, layout.brakeTrack)))
        }
    }

    /**
     * Updates one pointer.  A pointer that already owns a slider keeps it even if
     * the finger drifts sideways; only its Y maps to the analogue value.  Each
     * pointer id is independent, so gas and brake sliders work together.
     */
    private fun trackPedal(pointerId: Int, x: Float, y: Float, allowAssign: Boolean) {
        val encoded = zones.get(pointerId, -1)
        if (encoded < 0) {
            if (allowAssign) assignPedal(pointerId, x, y)
            return
        }
        val heightF = height.toFloat()
        val layout = UiLayout.game(width.toFloat(), heightF)
        when (encoded / ZONE_SCALE) {
            ZONE_GAS -> zones.put(pointerId, encode(ZONE_GAS, sliderValueAt(y, layout.gasTrack)))
            ZONE_BRAKE -> zones.put(pointerId, encode(ZONE_BRAKE, sliderValueAt(y, layout.brakeTrack)))
        }
    }

    private fun sliderValueAt(y: Float, track: RectF): Float =
        Controls.sliderValue(y, track.top, track.bottom, Controls.exponentFor(sensitivityIndex))

    private fun expanded(pedal: RectF, heightF: Float, padOverride: Float = -1f): RectF {
        val pad = if (padOverride >= 0f) padOverride else heightF * 0.026f
        return RectF(pedal.left - pad, pedal.top - pad, pedal.right + pad, pedal.bottom + pad)
    }

    private fun encode(zone: Int, value: Float): Int =
        zone * ZONE_SCALE + (value.coerceIn(0f, 1f) * VALUE_SCALE).toInt()

    private fun updateInputTargets() {
        var gasValue = 0f
        var brakeValue = 0f
        var gasActive = false
        var brakeActive = false
        for (i in 0 until zones.size()) {
            val encoded = zones.valueAt(i)
            val zone = encoded / ZONE_SCALE
            val value = (encoded % ZONE_SCALE) / VALUE_SCALE.toFloat()
            when (zone) {
                ZONE_GAS -> {
                    gasActive = true
                    gasValue = max(gasValue, value)
                }

                ZONE_BRAKE -> {
                    brakeActive = true
                    brakeValue = max(brakeValue, value)
                }
            }
        }
        if (!gasActive && (keyGas || padGas > 0.02f)) {
            gasActive = true
            gasValue = if (keyGas) 1f else padGas
        }
        if (!brakeActive && (keyBrake || padBrake > 0.02f)) {
            brakeActive = true
            brakeValue = if (keyBrake) 1f else padBrake
        }
        gasTarget = gasValue
        brakeTarget = brakeValue
        gasHeld = gasActive
        brakeHeld = brakeActive
    }

    // ------------------------------------------------ keyboard / gamepad

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (screen != Screen.GAME || world?.state != GameState.RUNNING) {
            return super.onKeyDown(keyCode, event)
        }
        when (keyCode) {
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_SPACE,
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_R1 -> keyGas = true
            KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_BUTTON_B,
            KeyEvent.KEYCODE_BUTTON_L1 -> keyBrake = true
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> keyBrake = true
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> keyGas = true
            else -> return super.onKeyDown(keyCode, event)
        }
        updateInputTargets()
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (screen != Screen.GAME) return super.onKeyUp(keyCode, event)
        when (keyCode) {
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_SPACE,
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_R1,
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> keyGas = false
            KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_BUTTON_B,
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> keyBrake = false
            else -> return super.onKeyUp(keyCode, event)
        }
        updateInputTargets()
        return true
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (screen != Screen.GAME || world?.state != GameState.RUNNING) {
            return super.onGenericMotionEvent(event)
        }
        if (event.action == MotionEvent.ACTION_MOVE) {
            val r2 = HardwareInput.triggerToPedal(event.getAxisValue(MotionEvent.AXIS_RTRIGGER))
            val l2 = HardwareInput.triggerToPedal(event.getAxisValue(MotionEvent.AXIS_LTRIGGER))
            val stickY = HardwareInput.applyDeadZone(event.getAxisValue(MotionEvent.AXIS_Y))
            val stickZ = HardwareInput.applyDeadZone(event.getAxisValue(MotionEvent.AXIS_Z))
            padGas = maxOf(r2, HardwareInput.gasFromAxis(stickY))
            padBrake = maxOf(l2, HardwareInput.brakeFromAxis(stickZ))
            updateInputTargets()
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    private fun cancelInput() {
        zones.clear()
        gasTarget = 0f
        brakeTarget = 0f
        gasHeld = false
        brakeHeld = false
        keyGas = false
        keyBrake = false
        padGas = 0f
        padBrake = 0f
        gas = 0f
        brake = 0f
    }

    // ---------------------------------------------------------------- dialogs

    private fun showRenameDialog() {
        val activity = context as? Activity ?: return
        val input = EditText(activity).apply {
            setText(store.driverName)
            hint = Loc.pick("اسمت رو بنویس", "Write your name")
            isSingleLine = true
            textSize = 18f
            gravity = Gravity.CENTER
            textDirection = View.TEXT_DIRECTION_RTL
            setTextAlignment(View.TEXT_ALIGNMENT_CENTER)
            setSelection(text.length)
        }
        val container = FrameLayout(activity).apply {
            setPadding(dp(24), dp(8), dp(24), 0)
            addView(input, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        AlertDialog.Builder(activity)
            .setTitle(Loc.pick("اسم راننده", "Driver name"))
            .setView(container)
            .setPositiveButton(Loc.pick("ذخیره", "Save")) { _, _ ->
                store.renameDriver(input.text.toString())
                driverName = store.driverName
                sound.playTick()
                haptics.tick(8L, 55)
                showMessage(
                    Loc.pick(
                        "اسمت شد ${store.driverName}. حالا باکلاس شدی.",
                        "Your name is now ${store.driverName}. Looking sharp."
                    ),
                    3f
                )
            }
            .setNegativeButton(Loc.pick("بی‌خیال", "Cancel"), null)
            .show()
    }

    private fun showResetDialog() {
        val activity = context as? Activity ?: return
        AlertDialog.Builder(activity)
            .setTitle(Loc.pick("پاک کردن همه‌چیز؟", "Erase everything?"))
            .setMessage(
                Loc.pick(
                    "همه سکه‌ها، ماشین‌ها، رکوردها و نشان‌ها می‌رن. اسم و تنظیمات می‌مونه. مطمئنی؟",
                    "All coins, cars, records and badges will be gone. Your name and settings stay. Are you sure?"
                )
            )
            .setPositiveButton(Loc.pick("آره، پاک کن", "Yes, erase it")) { _, _ ->
                store.clearProgress()
                selectedBiome = Biome.MEADOW
                selectedCar = CarProfile.CORAL
                selectedMode = GameMode.ENDLESS
                stageStars = 0
                editorTrack = CustomTrack.defaultTrack(Biome.MEADOW)
                editorCode = null
                attractDirty = true
                achievements = Achievements.states(PlayerStats(), emptySet())
                refreshProfile()
                applyQuality()
                sound.playPurchase()
                haptics.tick(26L, 150)
                showMessage(
                    Loc.pick(
                        "همه‌چیز ریست شد. از صفر شروع کن، قهرمان.",
                        "Everything reset. Start fresh, champion."
                    ),
                    3.6f
                )
            }
            .setNegativeButton(Loc.pick("نه، ولش کن", "No, leave it"), null)
            .show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
