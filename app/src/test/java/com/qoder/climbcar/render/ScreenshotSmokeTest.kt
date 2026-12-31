package com.qoder.climbcar.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import com.qoder.climbcar.game.Achievements
import com.qoder.climbcar.game.Biome
import com.qoder.climbcar.game.Car
import com.qoder.climbcar.game.CarCosmetics
import com.qoder.climbcar.game.CarProfile
import com.qoder.climbcar.game.DriverCosmetics
import com.qoder.climbcar.game.CrashCause
import com.qoder.climbcar.game.CustomTrack
import com.qoder.climbcar.game.DayPhase
import com.qoder.climbcar.game.TrackCodec
import com.qoder.climbcar.game.Daily
import com.qoder.climbcar.game.DailySnapshot
import com.qoder.climbcar.game.AccessibilityOptions
import com.qoder.climbcar.game.GameMode
import com.qoder.climbcar.game.GameState
import com.qoder.climbcar.game.GameWorld
import com.qoder.climbcar.game.PlayerStats
import com.qoder.climbcar.game.Terrain
import com.qoder.climbcar.game.Tuning
import com.qoder.climbcar.game.Weekly
import com.qoder.climbcar.i18n.Loc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import kotlin.math.atan

/**
 * Headless screenshot smoke gate (Robolectric native graphics, real Android Canvas).
 * Renders the actual production renderers fa + en at phone and tablet landscape
 * sizes and verifies every frame is a non-blank, colour-rich picture.
 *
 * Output goes to docs/rebuild/screenshots so CI can upload/compare the same files
 * Amin reviews. These are host-rendered reference frames, not device screenshots.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h720dp-land-xhdpi")
class ScreenshotSmokeTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    private data class Shot(val name: String, val bitmap: Bitmap)

    private fun render(
        locale: String,
        width: Int = 1280,
        height: Int = 720,
        draw: (Canvas) -> Unit
    ): Shot {
        Loc.setLocale(locale)
        Fonts.load(context)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        draw(canvas)
        return Shot("$locale-${width}x$height", bitmap)
    }

    private fun menuData(tab: MenuTab, english: Boolean): MenuData {
        val stats = PlayerStats(
            best = 428f,
            runs = 17,
            coinsEarned = 212,
            totalDistance = 2380f,
            totalAirTime = 34.2f,
            totalJumps = 41,
            totalFlips = 5,
            carsOwned = 3,
            goalsCompleted = 2,
            topSpeedKmh = 86f
        )
        val unlocked = setOf("first", "climber", "pocket")
        return MenuData(
            tab = tab,
            biome = Biome.MEADOW,
            profile = CarProfile.MIDNIGHT,
            coins = 187,
            best = stats.best,
            runsPlayed = stats.runs,
            ownedCarIds = setOf("coral", "mint", "midnight"),
            completedGoals = setOf("meadow", "desert"),
            soundEnabled = true,
            hapticsEnabled = true,
            driverName = if (english) "Amin" else "امین",
            stats = stats,
            achievements = Achievements.states(stats, unlocked),
            daily = DailySnapshot(Daily.of(Daily.todayEpochDay()), 220f, false),
            quality = QualityLevel.HIGH,
            qualityAuto = true,
            sensitivityIndex = 1,
            guidePage = 0,
            message = null,
            messageLife = 0f,
            english = english,
            tuning = Tuning(engine = 2, gearbox = 2, tires = 2, suspension = 1, aero = 1, fuel = 2),
            cosmetics = CarCosmetics(paint = 0, roof = 2, accent = 1, decal = 1, wheel = 2, cargo = 3),
            driverCosmetics = DriverCosmetics(helmet = 2, outfit = 1, title = 0)
        )
    }

    private fun attractWorld(data: MenuData, seconds: Float): GameWorld {
        val world = GameWorld(
            Terrain(2024 + data.biome.seedOffset, data.biome),
            data.profile,
            data.tuning
        )
        world.startRun()
        val steps = (seconds * 60f).toInt()
        for (i in 0 until steps) {
            if (world.state != GameState.RUNNING) break
            world.update(1f / 60f, 0.72f, 0f, 18f, 8f)
        }
        return world
    }

    private fun drawMenu(canvas: Canvas, tab: MenuTab, english: Boolean, w: Int, h: Int) {
        val data = menuData(tab, english)
        val live = attractWorld(data, 4.4f)
        MenuRenderer().draw(canvas, data, w.toFloat(), h.toFloat(), 3.4f, live)
    }

    private fun readyWorld(biome: Biome): GameWorld {
        val world = GameWorld(Terrain(2024 + biome.seedOffset, biome), CarProfile.MIDNIGHT)
        world.startRun()
        return world
    }

    /**
     * Stages the car on a real uphill with a feathered 42 % gas slider.  The car
     * is driven into the hill approach at partial throttle first so the shot and
     * GIF show a steady climb rather than a teleported pose.
     */
    private fun featherWorld(biome: Biome, warmSeconds: Float): GameWorld {
        val world = GameWorld(Terrain(2024 + biome.seedOffset, biome), CarProfile.MIDNIGHT)
        world.startRun()
        val startX = if (biome == Biome.MEADOW) 210f else 215f
        val v0 = if (biome == Biome.MEADOW) 6f else 8f
        world.car.teleport(
            startX,
            world.terrain.surfaceY(startX) - Car.WHEEL_Y - Car.WHEEL_RADIUS,
            0f,
            v0,
            0f
        )
        var t = 0f
        while (t < warmSeconds && world.state == GameState.RUNNING) {
            world.update(1f / 120f, 0.42f, 0f, 18f, 8f)
            t += 1f / 120f
        }
        return world
    }

    private fun drive(world: GameWorld, seconds: Float, gas: Float = 0.72f) {
        var t = 0f
        while (t < seconds && world.state == GameState.RUNNING) {
            world.update(1f / 120f, gas, 0f, 18f, 8f)
            t += 1f / 120f
        }
    }

    private fun drawRun(
        canvas: Canvas,
        world: GameWorld,
        w: Int,
        h: Int,
        gas: Float = 0.72f,
        notice: String? = null
    ) {
        GameRenderer().draw(
            canvas, world, w.toFloat(), h.toFloat(), gas, 0f, 8.4f, null, notice, QualityLevel.HIGH
        )
    }

    /** Close-up proof rendered through the real production pipeline (terrain + car). */
    private fun drawCarDetail(canvas: Canvas, w: Int, h: Int) {
        val world = readyWorld(Biome.MEADOW)
        // Rough whoop section gives close-up strata, grooves, rocks and suspension.
        val x = 158f
        world.car.teleport(
            x,
            world.terrain.surfaceY(x) - Car.WHEEL_Y - Car.WHEEL_RADIUS,
            atan(world.terrain.slopeAt(x)),
            4.2f,
            0f
        )
        // Match the close-up camera (8 m x 4.5 m viewport) so car + deep soil
        // strata/grooves/rocks are all in frame.
        repeat(30) {
            if (world.state == GameState.RUNNING) world.update(1f / 120f, 0.55f, 0f, 8f, 4.5f)
        }
        world.snapCameraToCar()
        assertCarVisible(world, w, h, "car-detail", viewMeters = 4.5f, attract = true)
        GameRenderer().drawAttract(
            canvas, world, w.toFloat(), h.toFloat(), 0.55f, QualityLevel.HIGH, viewMeters = 4.5f
        )
    }

    /** Asserts the car is inside the rendered gameplay frame (no empty/air-less shots). */
    private fun assertCarVisible(
        world: GameWorld,
        w: Int,
        h: Int,
        label: String,
        viewMeters: Float = 8.4f,
        attract: Boolean = false,
        crashPanel: Boolean = false
    ) {
        val ppm = h / viewMeters
        val screen = if (attract) {
            val zoomA = 1f + minOf(1f, world.car.speed / 30f) * 0.05f
            val cx = w * 0.5f
            val cy = h * 0.55f
            val rawX = (world.car.x - world.cameraX) * ppm
            val rawY = (world.car.y - world.cameraY) * ppm
            Pair(cx + (rawX - cx) * zoomA, cy + (rawY - cy) * zoomA)
        } else {
            val zoom = 1f + minOf(1f, world.car.speed / 32f) * 0.06f
            val cx = w * 0.5f
            val cy = h * 0.56f
            val rawX = (world.car.x - world.cameraX) * ppm
            val rawY = (world.car.y - world.cameraY) * ppm
            Pair(cx + (rawX - cx) * zoom, cy + (rawY - cy) * zoom)
        }
        val (sx, sy) = screen
        assertTrue(
            "$label car off-frame: sx=%.1f sy=%.1f w=%d h=%d".format(sx, sy, w, h),
            sx > w * 0.04f && sx < w * 0.96f && sy > h * 0.04f && sy < h * 0.96f
        )
        if (crashPanel) {
            val panelLeft = w - minOf(w * 0.47f, h * 0.78f) - h * 0.025f
            assertTrue("$label crashed car hidden behind cause panel: sx=$sx panelLeft=$panelLeft", sx < panelLeft - w * 0.02f)
        }
    }

    /** Small evidence caption strip used on mechanical proof GIFs. */
    private fun drawEvidenceCaption(canvas: Canvas, w: Int, h: Int, textValue: String, accent: Int = 0xFFFFC857.toInt()) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.typeface = Fonts.bold
        paint.textSize = h * 0.036f
        paint.textAlign = Paint.Align.CENTER
        val shown = Fa.text(textValue)
        val tw = paint.measureText(shown)
        val left = (w - tw) / 2f - h * 0.025f
        val top = h * 0.885f
        val bottom = h * 0.965f
        val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        bg.color = 0xCC071018.toInt()
        canvas.drawRect(left, top, w - left, bottom, bg)
        bg.color = accent
        canvas.drawRect(left, top, left + h * 0.008f, bottom, bg)
        paint.color = 0xFFFFF3D6.toInt()
        canvas.drawText(shown, w / 2f, bottom - h * 0.020f, paint)
    }

    private fun save(shot: Shot, outDir: File) {
        outDir.mkdirs()
        val file = File(outDir, "${shot.name}.png")
        FileOutputStream(file).use { out ->
            shot.bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val pixels = IntArray(shot.bitmap.width * shot.bitmap.height)
        shot.bitmap.getPixels(pixels, 0, shot.bitmap.width, 0, 0, shot.bitmap.width, shot.bitmap.height)
        val colors = HashSet<Int>()
        var nonBlank = 0
        for (i in pixels.indices step 37) {
            colors.add(pixels[i])
            if (pixels[i] != pixels[0]) nonBlank++
        }
        assertTrue("${shot.name} looks blank", nonBlank > 200)
        assertTrue("${shot.name} needs rich art, got ${colors.size} colours", colors.size >= 24)
        assertTrue("${shot.name} tiny (${file.length()} B)", file.length() > 8_000L)
    }

    @Test
    fun rendersFaAndEnMenuGarageRunHudPauseCrashAtPhoneAndTabletSizes() {
        val outDir = File(System.getProperty("ridge.screenshot.dir") ?: "build/screenshots")
        val sizes = listOf(1280 to 720, 1920 to 1200)
        for ((w, h) in sizes) {
            for (locale in listOf("fa", "en")) {
                val english = locale == "en"
                save(render(locale, w, h) { drawMenu(it, MenuTab.HOME, english, w, h) }
                    .let { Shot("$locale-menu-home-${w}x$h", it.bitmap) }, outDir)
                save(render(locale, w, h) { drawMenu(it, MenuTab.GARAGE, english, w, h) }
                    .let { Shot("$locale-garage-${w}x$h", it.bitmap) }, outDir)

                val meadow = readyWorld(Biome.MEADOW)
                drive(meadow, 4.2f)
                save(render(locale, w, h) { drawRun(it, meadow, w, h) }
                    .let { Shot("$locale-run-meadow-day-${w}x$h", it.bitmap) }, outDir)

                // Feathering shot: gas slider held at 42 % on a real uphill.
                val featherMeadow = featherWorld(Biome.MEADOW, 2.6f)
                assertTrue(
                    "$locale meadow feather is not uphill (slope=${featherMeadow.terrain.slopeAt(featherMeadow.car.x)})",
                    featherMeadow.terrain.slopeAt(featherMeadow.car.x) < -0.12f
                )
                assertEquals(GameState.RUNNING, featherMeadow.state)
                save(render(locale, w, h) { drawRun(it, featherMeadow, w, h, 0.42f) }
                    .let { Shot("$locale-run-meadow-feather-${w}x$h", it.bitmap) }, outDir)

                val desert = readyWorld(Biome.DESERT)
                drive(desert, 5.4f)
                save(render(locale, w, h) { drawRun(it, desert, w, h) }
                    .let { Shot("$locale-run-desert-dusk-${w}x$h", it.bitmap) }, outDir)

                val featherDesert = featherWorld(Biome.DESERT, 2.6f)
                assertEquals(GameState.RUNNING, featherDesert.state)
                assertTrue(
                    "$locale desert feather should be on the hill",
                    featherDesert.terrain.slopeAt(featherDesert.car.x) < -0.12f
                )
                save(render(locale, w, h) { drawRun(it, featherDesert, w, h, 0.42f) }
                    .let { Shot("$locale-run-desert-feather-${w}x$h", it.bitmap) }, outDir)

                // Third route: snow course with its own surface mix and weather.
                val snow = readyWorld(Biome.SNOW)
                drive(snow, 5.2f)
                assertEquals("$locale snow drive should stay running", GameState.RUNNING, snow.state)
                save(render(locale, w, h) { drawRun(it, snow, w, h) }
                    .let { Shot("$locale-run-snow-day-${w}x$h", it.bitmap) }, outDir)

                if (w == 1280) {
                    val snow = readyWorld(Biome.SNOW)
                    drive(snow, 4.6f)
                    save(render(locale, w, h) { drawRun(it, snow, w, h) }
                        .let { Shot("$locale-run-snow-${w}x$h", it.bitmap) }, outDir)

                    val air = readyWorld(Biome.MEADOW)
                    air.car.teleport(97f, air.terrain.surfaceY(97f) - 2.6f, 0.18f, 12f, -1.2f)
                    air.snapCameraToCar()
                    repeat(5) { air.update(1f / 120f, 0.8f, 0f, 18f, 8f) }
                    air.snapCameraToCar()
                    assertTrue("$locale air shot car must be airborne: time=${air.car.airborneTime}", air.car.isAirborne && air.car.airborneTime > 0.02f)
                    assertCarVisible(air, w, h, "$locale-hud-air")
                    save(render(locale, w, h) { drawRun(it, air, w, h, 0.8f) }
                        .let { Shot("$locale-hud-air-${w}x$h", it.bitmap) }, outDir)

                    val paused = readyWorld(Biome.MEADOW)
                    drive(paused, 2.6f)
                    paused.pause()
                    save(render(locale, w, h) { drawRun(it, paused, w, h) }
                        .let { Shot("$locale-pause-${w}x$h", it.bitmap) }, outDir)

                    val crashed = readyWorld(Biome.MEADOW)
                    drive(crashed, 2.0f)
                    crashed.car.teleport(60f, crashed.terrain.surfaceY(60f) - 2.2f, 3.12f, 0f, 2.5f)
                    var guard = 0
                    while (crashed.state != GameState.CRASHED && guard < 480) {
                        crashed.update(1f / 120f, 0f, 0f, 18f, 8f)
                        guard++
                    }
                    assertEquals("$locale crash should end run", GameState.CRASHED, crashed.state)
                    assertEquals("$locale crash cause should be roof impact", CrashCause.ROOF, crashed.crashCause)
                    repeat(90) { crashed.update(1f / 120f, 0f, 0f, 18f, 8f) }
                    assertTrue("$locale crashed car must rest on ground", crashed.car.restOnTerrain())
                    assertCarVisible(crashed, w, h, "$locale-run-end", crashPanel = true)
                    save(render(locale, w, h) { drawRun(it, crashed, w, h, 0f) }
                        .let { Shot("$locale-run-end-${w}x$h", it.bitmap) }, outDir)

                    save(render(locale, w, h) { drawCarDetail(it, w, h) }
                        .let { Shot("$locale-car-detail-${w}x$h", it.bitmap) }, outDir)
                }
            }
        }
    }

    @Test
    fun rendersAllOtherMenuTabsAtPhoneSize() {
        val outDir = File(System.getProperty("ridge.screenshot.dir") ?: "build/screenshots")
        val w = 1280
        val h = 720
        val tabs = listOf(
            MenuTab.PROFILE to "profile",
            MenuTab.SETTINGS to "settings",
            MenuTab.ACHIEVEMENTS to "badges",
            MenuTab.GUIDE to "guide",
            MenuTab.CUSTOMIZE to "customize",
            MenuTab.EDITOR to "editor"
        )
        for (locale in listOf("fa", "en")) {
            val english = locale == "en"
            for ((tab, name) in tabs) {
                val data = menuData(tab, english)
                val live = attractWorld(data, 3.0f)
                save(render(locale, w, h) { canvas ->
                    MenuRenderer().draw(canvas, data, w.toFloat(), h.toFloat(), 3.4f, live)
                }.let { Shot("$locale-$name-${w}x$h", it.bitmap) }, outDir)
            }
        }
    }

    @Test
    fun rendersStage10TrackEditorAndTestDriveFaEn() {
        val outDir = File(System.getProperty("ridge.screenshot.dir") ?: "build/screenshots")
        val w = 1280
        val h = 720
        val track = CustomTrack.defaultTrack(Biome.CANYON).addPoint()
        for (locale in listOf("fa", "en")) {
            val english = locale == "en"
            val base = menuData(MenuTab.EDITOR, english)
            val data = base.copy(editorTrack = track, editorCode = TrackCodec.encode(track))
            val live = attractWorld(data, 2.8f)
            save(render(locale, w, h) { canvas ->
                MenuRenderer().draw(canvas, data, w.toFloat(), h.toFloat(), 3.4f, live)
            }.let { Shot("$locale-editor-${w}x$h", it.bitmap) }, outDir)

            val terrain = Terrain(seed = track.seed, biome = track.biome, customTrack = track)
            val world = GameWorld(terrain, CarProfile.JEEP)
            world.startRun()
            drive(world, 2.4f, 0.68f)
            save(render(locale, w, h) { drawRun(it, world, w, h, 0.68f) }
                .let { Shot("$locale-editor-testdrive-${w}x$h", it.bitmap) }, outDir)
        }
    }

    @Test
    fun rendersStage09AccessibilityHighContrastAndSettingsFaEn() {
        val outDir = File(System.getProperty("ridge.screenshot.dir") ?: "build/screenshots")
        val w = 1280
        val h = 720
        for (locale in listOf("fa", "en")) {
            val english = locale == "en"
            val world = readyWorld(Biome.MEADOW)
            drive(world, 2.2f, 0.7f)
            val renderer = GameRenderer()
            renderer.accessibility = AccessibilityOptions(
                colorblind = 2, highContrast = true, reducedMotion = true,
                leftHanded = true, largePedals = true, textScale = 130
            )
            save(render(locale, w, h) { canvas ->
                Loc.setLocale(locale)
                Fonts.load(context)
                val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val c = android.graphics.Canvas(b)
                renderer.draw(c, world, w.toFloat(), h.toFloat(), 0.7f, 0f, 8.4f, null, null, QualityLevel.HIGH)
                canvas.drawBitmap(b, 0f, 0f, null)
            }.let { Shot("$locale-a11y-hud-${w}x$h", it.bitmap) }, outDir)

            val data = menuData(MenuTab.SETTINGS, english).copy(
                accessibility = AccessibilityOptions(
                    colorblind = 2, highContrast = true, reducedMotion = true,
                    leftHanded = true, largePedals = true, textScale = 130
                )
            )
            val live = attractWorld(data, 2.8f)
            save(render(locale, w, h) { canvas ->
                MenuRenderer().draw(canvas, data, w.toFloat(), h.toFloat(), 3.4f, live)
            }.let { Shot("$locale-settings-a11y-${w}x$h", it.bitmap) }, outDir)
        }
    }

    @Test
    fun rendersStage06GhostAndStatsGraphsFaEn() {
        val outDir = File(System.getProperty("ridge.screenshot.dir") ?: "build/screenshots")
        val w = 1280
        val h = 720
        for (locale in listOf("fa", "en")) {
            val english = locale == "en"
            val live = readyWorld(Biome.MEADOW)
            drive(live, 2.2f, 0.66f)
            val ghost = live.finishGhost(live.distance)
            val replay = readyWorld(Biome.MEADOW)
            replay.ghostRun = ghost
            drive(replay, 1.3f, 0.62f)
            save(render(locale, w, h) { drawRun(it, replay, w, h, 0.62f) }
                .let { Shot("$locale-ghost-run-${w}x$h", it.bitmap) }, outDir)

            val base = menuData(MenuTab.PROFILE, english)
            val data = base.copy(
                history = listOf(88f, 142f, 205f, 190f, 286f, 340f, 322f, 428f),
                leaderboard = listOf(
                    Triple("meadow/endless/coral", 428f, true),
                    Triple("desert/stage/rally", 365f, true),
                    Triple("snow/coinrush/mint", 210f, false)
                )
            )
            val attract = attractWorld(data, 2.4f)
            save(render(locale, w, h) { canvas ->
                MenuRenderer().draw(canvas, data, w.toFloat(), h.toFloat(), 3.4f, attract)
            }.let { Shot("$locale-profile-graph-${w}x$h", it.bitmap) }, outDir)
        }
    }

    @Test
    fun rendersStage05ModePillsFaEn() {
        val outDir = File(System.getProperty("ridge.screenshot.dir") ?: "build/screenshots")
        val w = 1280
        val h = 720
        for (locale in listOf("fa", "en")) {
            val english = locale == "en"
            for (mode in listOf(GameMode.STAGE, GameMode.COIN_RUSH, GameMode.WEEKLY, GameMode.FUEL_NITRO, GameMode.CUP)) {
                val base = menuData(MenuTab.HOME, english)
                val data = base.copy(
                    mode = mode,
                    weekly = DailySnapshot(Weekly.of(Daily.todayEpochDay()), 120f, false),
                    stageStars = 3
                )
                val live = attractWorld(data, 3.0f)
                save(render(locale, w, h) { canvas ->
                    MenuRenderer().draw(canvas, data, w.toFloat(), h.toFloat(), 3.4f, live)
                }.let { Shot("$locale-mode-${mode.id}-${w}x$h", it.bitmap) }, outDir)
            }
        }
    }

    @Test
    fun rendersStage04EightBiomesDayAndDuskFaEn() {
        val outDir = File(System.getProperty("ridge.screenshot.dir") ?: "build/screenshots")
        val w = 1280
        val h = 720
        for (locale in listOf("fa", "en")) {
            Loc.setLocale(locale)
            Fonts.load(context)
            for (biome in Biome.values()) {
                for (phase in listOf(DayPhase.NOON, DayPhase.DUSK)) {
                    val terrain = Terrain(
                        seed = 2024 + biome.seedOffset,
                        biome = biome,
                        dayPhaseOverride = phase,
                        weatherOverride = biome.weather
                    )
                    val world = GameWorld(terrain, CarProfile.MIDNIGHT)
                    world.startRun()
                    drive(world, 2.6f, 0.66f)
                    val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val c = Canvas(b)
                    GameRenderer().draw(
                        c, world, w.toFloat(), h.toFloat(), 0.66f, 0f, 8.4f, null, null, QualityLevel.HIGH
                    )
                    val tag = if (phase == DayPhase.NOON) "day" else "dusk"
                    save(Shot("$locale-run-${biome.id}-$tag-${w}x$h", b), outDir)
                }
            }
        }
    }

    private fun countDiff(a: Bitmap, b: Bitmap): Int {
        val pa = IntArray(a.width * a.height)
        val pb = IntArray(b.width * b.height)
        a.getPixels(pa, 0, a.width, 0, 0, a.width, a.height)
        b.getPixels(pb, 0, b.width, 0, 0, b.width, b.height)
        var changed = 0
        for (i in pa.indices) {
            val ca = pa[i]
            val cb = pb[i]
            val dr = kotlin.math.abs(((ca shr 16) and 0xFF) - ((cb shr 16) and 0xFF))
            val dg = kotlin.math.abs(((ca shr 8) and 0xFF) - ((cb shr 8) and 0xFF))
            val db = kotlin.math.abs((ca and 0xFF) - (cb and 0xFF))
            if (dr + dg + db > 24) changed++
        }
        return changed
    }

    @Test
    fun rendersGifFramesForMenuGarageGameplay() {
        val outDir = File(System.getProperty("ridge.gif.dir") ?: "build/gif-frames")
        val w = 640
        val h = 360
        val frames = 20
        // Menu and garage: 20 frames of the live attract world + animated UI.
        for (locale in listOf("fa", "en")) {
            val english = locale == "en"
            val data = menuData(MenuTab.HOME, english)
            val world = attractWorld(data, 3.0f)
            val menu = MenuRenderer()
            val menuDir = File(outDir, "$locale-menu")
            val garageDir = File(outDir, "$locale-garage")
            val garage = MenuRenderer()
            val garageData = menuData(MenuTab.GARAGE, english)
            val garageWorld = attractWorld(garageData, 3.0f)
            var menuFirst: Bitmap? = null
            var menuLast: Bitmap? = null
            var garageFirst: Bitmap? = null
            var garageLast: Bitmap? = null
            for (f in 0 until frames) {
                val t = f / 10f
                for (step in 0 until 2) {
                    if (world.state == GameState.RUNNING) {
                        world.update(1f / 20f, 0.68f + 0.08f * kotlin.math.sin(t + step), 0f, 18f, 8f)
                    }
                    if (garageWorld.state == GameState.RUNNING) {
                        garageWorld.update(1f / 20f, 0.68f, 0f, 18f, 8f)
                    }
                }
                val menuShot = render(locale, w, h) { canvas ->
                    menu.draw(canvas, data, w.toFloat(), h.toFloat(), 3.0f + t, world)
                }.bitmap
                if (f == 0) menuFirst = menuShot else if (f == frames - 1) menuLast = menuShot
                saveFrame(menuShot, File(menuDir, "%02d.png".format(f)))
                val garageShot = render(locale, w, h) { canvas ->
                    garage.draw(canvas, garageData, w.toFloat(), h.toFloat(), 3.4f + t, garageWorld)
                }.bitmap
                if (f == 0) garageFirst = garageShot else if (f == frames - 1) garageLast = garageShot
                saveFrame(garageShot, File(garageDir, "%02d.png".format(f)))
            }
            assertTrue(
                "$locale menu gif is static",
                countDiff(menuFirst!!, menuLast!!) > 8_000
            )
            assertTrue(
                "$locale garage gif is static",
                countDiff(garageFirst!!, garageLast!!) > 8_000
            )

            // Gameplay: the car feathers up a meadow hill while the gas slider
            // moves between roughly 34 % and 46 %; the frames prove the analogue
            // input actually drives the climb.
            val runWorld = featherWorld(Biome.MEADOW, 2.5f)
            val climbStartX = runWorld.car.x
            val game = GameRenderer()
            val runDir = File(outDir, "$locale-gameplay")
            var gameFirst: Bitmap? = null
            var gameLast: Bitmap? = null
            var gasMin = 1f
            var gasMax = 0f
            for (f in 0 until frames) {
                val gas = 0.40f + 0.06f * kotlin.math.sin(f * 0.55f)
                gasMin = minOf(gasMin, gas)
                gasMax = maxOf(gasMax, gas)
                for (step in 0 until 2) {
                    if (runWorld.state == GameState.RUNNING) {
                        runWorld.update(1f / 20f, gas, 0f, 18f, 8f)
                    }
                }
                val gameShot = render(locale, w, h) { canvas ->
                    game.draw(
                        canvas, runWorld, w.toFloat(), h.toFloat(), gas, 0f, 8.4f,
                        null, null, QualityLevel.HIGH
                    )
                }.bitmap
                if (f == 0) gameFirst = gameShot else if (f == frames - 1) gameLast = gameShot
                saveFrame(gameShot, File(runDir, "%02d.png".format(f)))
            }
            assertTrue("$locale gas slider never moved", gasMax - gasMin > 0.08f)
            assertTrue("$locale gas stays in the 30-50% feather range", gasMin >= 0.30f && gasMax <= 0.50f)
            assertEquals(GameState.RUNNING, runWorld.state)
            assertTrue(
                "$locale car should climb forward on the slope: start=$climbStartX end=${runWorld.car.x}",
                runWorld.car.x > climbStartX + 3f
            )
            assertTrue(
                "$locale gameplay gif should happen uphill (slope=${runWorld.terrain.slopeAt(runWorld.car.x)})",
                runWorld.terrain.slopeAt(climbStartX) < -0.10f
            )
            assertTrue(
                "$locale gameplay gif is static",
                countDiff(gameFirst!!, gameLast!!) > 8_000
            )

        }
        assertTrue("gif frames missing", File(outDir, "fa-menu/${frames - 1}.png").isFile())
        assertTrue("gif frames missing", File(outDir, "en-gameplay/${frames - 1}.png").isFile())
    }

    @Test
    fun rendersFaEnUphillLowHighAndAllMechanicalProofGifs() {
        val outDir = File(System.getProperty("ridge.gif.dir") ?: "build/gif-frames")
        val w = 640
        val h = 360
        val x = 232f
        val slope = Terrain(2024, Biome.MEADOW).slopeAt(x)
        assertTrue("demo hill must be uphill: $slope", slope < -0.2f)

        fun uphillWorld(): GameWorld {
            val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.MIDNIGHT)
            world.startRun()
            val ang = atan(world.terrain.slopeAt(x)).toFloat()
            world.car.teleport(
                x, world.terrain.surfaceY(x) - Car.WHEEL_Y - Car.WHEEL_RADIUS - 0.02f,
                ang, 0f, 0f
            )
            world.snapCameraToCar()
            return world
        }

        var lowEmit = 0
        var highEmit = 0
        var lowSlipPeak = 0f
        var highSlipPeak = 0f
        var lowDx = 0f
        var highDx = 0f
        var parallaxTravel = 0f
        var farPx = 0f
        var midPx = 0f
        var nearPx = 0f
        var dustPhaseOnePeak = 0
        var dustPhaseTwoPeak = 0
        var suspEventFrame = -1
        var suspEventComp = 0f
        var suspEventOther = 0f
        var accelLeanPeak = 0f
        var brakeLeanPeak = 0f
        var slopeBias = 0f
        var flipAirTime = 0f
        var flipSettleFrame = -1
        val frames = 30

        for (locale in listOf("fa", "en")) {
            val english = locale == "en"
            val renderer = GameRenderer()

            // 1) Low throttle (35 %) uphill: gripping, no dust, holds/rolls gently.
            run {
                val low = uphillWorld()
                val dir = File(outDir, "$locale-uphill-low")
                var first: Bitmap? = null
                var last: Bitmap? = null
                val seen = HashSet<com.qoder.climbcar.game.Particle>()
                for (f in 0 until frames) {
                    val gas = 0.35f
                    repeat(2) { if (low.state == GameState.RUNNING) low.update(1f / 20f, gas, 0f, 18f, 8f) }
                    lowSlipPeak = maxOf(lowSlipPeak, low.car.rearSlipSpeed, low.car.frontSlipSpeed)
                    for (p in low.particles) if (p.kind == GameWorld.KIND_DUST || p.kind == GameWorld.KIND_PEBBLE || p.kind == GameWorld.KIND_GRASS) seen.add(p)
                    assertCarVisible(low, w, h, "$locale-uphill-low f$f")
                    val shot = render(locale, w, h) { canvas ->
                        renderer.draw(canvas, low, w.toFloat(), h.toFloat(), gas, 0f, 8.4f, null, null, QualityLevel.HIGH)
                        drawEvidenceCaption(canvas, w, h, Loc.pick("گاز ۳۵٪ • چسبندگی برقرار • بدون گرد و خاک", "GAS 35% • GRIP HOLDS • NO DUST"), 0xFF7CFFB2.toInt())
                    }.bitmap
                    if (f == 0) first = shot else if (f == frames - 1) last = shot
                    saveFrame(shot, File(dir, "%02d.png".format(f)))
                }
                if (locale == "en") {
                    lowEmit = seen.size
                    lowDx = low.car.x - x
                }
                assertEquals("$locale low throttle survives", GameState.RUNNING, low.state)
                assertTrue("$locale low gif static", countDiff(first!!, last!!) > 4_000)
            }

            // 2) High throttle (100 %) uphill: wheelspin + heavy dust plume.
            run {
                val high = uphillWorld()
                val dir = File(outDir, "$locale-uphill-high")
                var first: Bitmap? = null
                var last: Bitmap? = null
                val seen = HashSet<com.qoder.climbcar.game.Particle>()
                for (f in 0 until frames) {
                    val gas = 1f
                    repeat(2) { if (high.state == GameState.RUNNING) high.update(1f / 20f, gas, 0f, 18f, 8f) }
                    highSlipPeak = maxOf(highSlipPeak, high.car.rearSlipSpeed, high.car.frontSlipSpeed)
                    for (p in high.particles) if (p.kind == GameWorld.KIND_DUST || p.kind == GameWorld.KIND_PEBBLE || p.kind == GameWorld.KIND_GRASS) seen.add(p)
                    assertCarVisible(high, w, h, "$locale-uphill-high f$f")
                    val shot = render(locale, w, h) { canvas ->
                        renderer.draw(canvas, high, w.toFloat(), h.toFloat(), gas, 0f, 8.4f, null, null, QualityLevel.HIGH)
                        drawEvidenceCaption(canvas, w, h, Loc.pick("گاز ۱۰۰٪ • چرخش چرخ و گرد و خاک", "GAS 100% • WHEELSPIN + DUST"), 0xFFFF7043.toInt())
                    }.bitmap
                    if (f == 0) first = shot else if (f == frames - 1) last = shot
                    saveFrame(shot, File(dir, "%02d.png".format(f)))
                }
                if (locale == "en") {
                    highEmit = seen.size
                    highDx = high.car.x - x
                }
                assertEquals("$locale high throttle survives", GameState.RUNNING, high.state)
                assertTrue("$locale high gif static", countDiff(first!!, last!!) > 4_000)
            }

            // 3) Parallax proof WITH the car in frame: drive across the meadow;
            // far/mid/near ridges move at clearly different speeds (pixels).
            run {
                val par = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.MIDNIGHT)
                par.startRun()
                par.car.teleport(16f, par.terrain.surfaceY(16f) - Car.WHEEL_Y - Car.WHEEL_RADIUS, 0f, 5f, 0f)
                par.snapCameraToCar()
                val startCamera = par.cameraX
                val dir = File(outDir, "$locale-parallax")
                var first: Bitmap? = null
                var last: Bitmap? = null
                val pFrames = 40
                for (f in 0 until pFrames) {
                    if (par.state == GameState.RUNNING) par.update(1f / 15f, 0.9f, 0f, 18f, 8f)
                    assertCarVisible(par, w, h, "$locale-parallax f$f")
                    val shot = render(locale, w, h) { canvas ->
                        renderer.draw(canvas, par, w.toFloat(), h.toFloat(), 0.9f, 0f, 8.4f, null, null, QualityLevel.HIGH)
                        drawEvidenceCaption(canvas, w, h, Loc.pick("پارالاکس ۵ لایه • دوردست/میانه/نزدیک با سرعت متفاوت", "PARALLAX 5 LAYERS • FAR / MID / NEAR AT DIFFERENT SPEEDS"), 0xFF9BE7FF.toInt())
                    }.bitmap
                    if (f == 0) first = shot else if (f == pFrames - 1) last = shot
                    saveFrame(shot, File(dir, "%02d.png".format(f)))
                }
                if (locale == "en") {
                    parallaxTravel = par.cameraX - startCamera
                    farPx = Backdrop.ridgeParallaxPx(parallaxTravel, w.toFloat(), 0, 5)
                    midPx = Backdrop.ridgeParallaxPx(parallaxTravel, w.toFloat(), 2, 5)
                    nearPx = Backdrop.ridgeParallaxPx(parallaxTravel, w.toFloat(), 4, 5)
                }
                assertEquals("$locale parallax drive survives", GameState.RUNNING, par.state)
                assertTrue("$locale parallax travel enough: $parallaxTravel", par.cameraX - startCamera > 12f)
                assertTrue("$locale parallax gif static", countDiff(first!!, last!!) > 8_000)
            }

            // 4) Dust GIF: first grip holds (no dust), then full wheelspin plume.
            run {
                val steepX = 238f
                fun dustWorld(): GameWorld {
                    val w2 = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.MIDNIGHT)
                    w2.startRun()
                    val ang = atan(w2.terrain.slopeAt(steepX)).toFloat()
                    w2.car.teleport(
                        steepX, w2.terrain.surfaceY(steepX) - Car.WHEEL_Y - Car.WHEEL_RADIUS - 0.02f,
                        ang, 0f, 0f
                    )
                    w2.snapCameraToCar()
                    return w2
                }
                val gripWorld = dustWorld()
                val spinWorld = dustWorld()
                val dir = File(outDir, "$locale-dust")
                var first: Bitmap? = null
                var last: Bitmap? = null
                for (f in 0 until frames) {
                    val gripping = f < 10
                    val gas = if (gripping) 0.35f else 1f
                    val active = if (gripping) gripWorld else spinWorld
                    repeat(2) { if (active.state == GameState.RUNNING) active.update(1f / 20f, gas, 0f, 18f, 8f) }
                    var activeDust = 0
                    for (p in active.particles) {
                        if (p.kind == GameWorld.KIND_DUST || p.kind == GameWorld.KIND_PEBBLE || p.kind == GameWorld.KIND_GRASS) activeDust++
                    }
                    if (gripping) dustPhaseOnePeak = maxOf(dustPhaseOnePeak, activeDust)
                    else dustPhaseTwoPeak = maxOf(dustPhaseTwoPeak, activeDust)
                    assertCarVisible(active, w, h, "$locale-dust f$f", viewMeters = 6.8f)
                    val shot = render(locale, w, h) { canvas ->
                        renderer.draw(canvas, active, w.toFloat(), h.toFloat(), gas, 0f, 6.8f, null, null, QualityLevel.HIGH)
                        drawEvidenceCaption(
                            canvas, w, h,
                            if (gripping) Loc.pick("چسبندگی برقرار • بدون گرد و خاک", "GRIP HOLDS • NO DUST")
                            else Loc.pick("چرخش چرخ • گرد و خاک متناسب با لغزش", "WHEELSPIN • DUST ∝ SLIP"),
                            if (gripping) 0xFF7CFFB2.toInt() else 0xFFFF7043.toInt()
                        )
                    }.bitmap
                    if (f == 0) first = shot else if (f == frames - 1) last = shot
                    saveFrame(shot, File(dir, "%02d.png".format(f)))
                }
                assertEquals("$locale dust grip phase survives", GameState.RUNNING, gripWorld.state)
                assertEquals("$locale dust spin phase survives", GameState.RUNNING, spinWorld.state)
                assertTrue("$locale dust gif static", countDiff(first!!, last!!) > 5_000)
            }

            // 5) Suspension GIF: drive over real whoops and capture a frame where
            // one wheel compresses while the other is uncompressed; body reacts.
            run {
                data class Susp(val startX: Float, val gas: Float, val v0: Float, val eventFrame: Int,
                                val comp: Float, val other: Float, val pitch: Float, val front: Boolean)
                fun trySusp(startX: Float, gas: Float, v0: Float): Susp? {
                    val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.MIDNIGHT)
                    world.startRun()
                    world.car.teleport(
                        startX, world.terrain.surfaceY(startX) - Car.WHEEL_Y - Car.WHEEL_RADIUS,
                        0f, v0, 0f
                    )
                    world.snapCameraToCar()
                    for (frame in 0 until 36) {
                        if (world.state != GameState.RUNNING) return null
                        repeat(2) { world.update(1f / 20f, gas, 0f, 18f, 8f) }
                        if (frame in 4..30) {
                            val fc = world.car.frontCompression
                            val rc = world.car.rearCompression
                            val one = maxOf(fc, rc)
                            val other = minOf(fc, rc)
                            if (one > 0.032f && other < 0.008f && kotlin.math.abs(world.car.bodyPitch) > 0.14f) {
                                return Susp(startX, gas, v0, frame, one, other, world.car.bodyPitch, fc > rc)
                            }
                        }
                    }
                    return null
                }
                var chosen: Susp? = null
                var sx = 146f
                while (sx <= 176f && chosen == null) {
                    var gas = 0.25f
                    while (gas <= 0.65f && chosen == null) {
                        for (v0 in listOf(2f, 3f, 4f, 5f, 6f, 7f)) {
                            val candidate = trySusp(sx, gas, v0)
                            if (candidate != null) { chosen = candidate; break }
                        }
                        gas += 0.05f
                    }
                    sx += 2f
                }
                assertTrue("found a real one-wheel suspension bump event", chosen != null)
                val pick = chosen!!
                suspEventFrame = pick.eventFrame
                suspEventComp = pick.comp
                suspEventOther = pick.other
                val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.MIDNIGHT)
                world.startRun()
                world.car.teleport(
                    pick.startX, world.terrain.surfaceY(pick.startX) - Car.WHEEL_Y - Car.WHEEL_RADIUS,
                    0f, pick.v0, 0f
                )
                world.snapCameraToCar()
                val dir = File(outDir, "$locale-suspension")
                var first: Bitmap? = null
                var last: Bitmap? = null
                for (f in 0 until 36) {
                    repeat(2) { if (world.state == GameState.RUNNING) world.update(1f / 20f, pick.gas, 0f, 18f, 8f) }
                    assertCarVisible(world, w, h, "$locale-suspension f$f", viewMeters = 6.0f)
                    val fc = world.car.frontCompression
                    val rc = world.car.rearCompression
                    val shot = render(locale, w, h) { canvas ->
                        renderer.draw(canvas, world, w.toFloat(), h.toFloat(), pick.gas, 0f, 6.0f, null, null, QualityLevel.HIGH)
                        drawEvidenceCaption(
                            canvas, w, h,
                            Loc.pick(
                                "تعلیق: جلو %.0fmm / عقب %.0fmm • چرخش بدن %.2f",
                                "SUSPENSION: front %.0fmm / rear %.0fmm • body pitch %.2f"
                            ).format(fc * 1000f, rc * 1000f, world.car.bodyPitch),
                            0xFFFFC857.toInt()
                        )
                    }.bitmap
                    if (f == 0) first = shot else if (f == 36 - 1) last = shot
                    saveFrame(shot, File(dir, "%02d.png".format(f)))
                }
                assertEquals("$locale suspension scene survives", GameState.RUNNING, world.state)
                assertTrue("$locale suspension gif static", countDiff(first!!, last!!) > 4_000)
            }

            // 6) Weight-transfer GIF: accel nose-up, brake nose-down, slope COM.
            run {
                val dir = File(outDir, "$locale-weight-transfer")
                var first: Bitmap? = null
                var last: Bitmap? = null
                var frame = 0
                val flat = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.MIDNIGHT)
                flat.startRun()
                flat.car.teleport(4f, flat.terrain.surfaceY(4f) - Car.WHEEL_Y - Car.WHEEL_RADIUS, 0f, 0f, 0f)
                flat.snapCameraToCar()
                // Accel phase: 12 frames at 1/20 s.
                for (i in 0 until 12) {
                    if (flat.state == GameState.RUNNING) flat.update(1f / 20f, 0.95f, 0f, 18f, 8f)
                    val lean = CarArtist.visualLeanRadians(flat.car)
                    if (i >= 4) accelLeanPeak = minOf(accelLeanPeak, lean)
                    assertCarVisible(flat, w, h, "$locale-weight-transfer accel f$frame", viewMeters = 6.0f)
                    val shot = render(locale, w, h) { canvas ->
                        renderer.draw(canvas, flat, w.toFloat(), h.toFloat(), 0.95f, 0f, 6.0f, null, null, QualityLevel.HIGH)
                        drawEvidenceCaption(
                            canvas, w, h,
                            Loc.pick("شتاب: دماغه بالا • عقب %.0fN / جلو %.0fN", "ACCEL: nose up • rear %.0fN / front %.0fN")
                                .format(flat.car.rearLoad, flat.car.frontLoad),
                            0xFF7CFFB2.toInt()
                        )
                    }.bitmap
                    if (frame == 0) first = shot
                    last = shot
                    saveFrame(shot, File(dir, "%02d.png".format(frame)))
                    frame++
                }
                // Brake phase: 12 frames at 1/20 s.
                for (i in 0 until 12) {
                    if (flat.state == GameState.RUNNING) flat.update(1f / 20f, 0f, 1f, 18f, 8f)
                    val lean = CarArtist.visualLeanRadians(flat.car)
                    if (i in 1..8) brakeLeanPeak = maxOf(brakeLeanPeak, lean)
                    assertCarVisible(flat, w, h, "$locale-weight-transfer brake f$frame", viewMeters = 6.0f)
                    val shot = render(locale, w, h) { canvas ->
                        renderer.draw(canvas, flat, w.toFloat(), h.toFloat(), 0f, 1f, 6.0f, null, null, QualityLevel.HIGH)
                        drawEvidenceCaption(
                            canvas, w, h,
                            Loc.pick("ترمز: دماغه پایین • جلو %.0fN / عقب %.0fN", "BRAKE: nose down • front %.0fN / rear %.0fN")
                                .format(flat.car.frontLoad, flat.car.rearLoad),
                            0xFFFF7043.toInt()
                        )
                    }.bitmap
                    last = shot
                    saveFrame(shot, File(dir, "%02d.png".format(frame)))
                    frame++
                }
                // Slope COM phase: uphill idle rollback, rear axle loaded.
                val slopeWorld = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.MIDNIGHT)
                slopeWorld.startRun()
                val sx2 = 248f
                slopeWorld.car.teleport(
                    sx2, slopeWorld.terrain.surfaceY(sx2) - Car.WHEEL_Y - Car.WHEEL_RADIUS,
                    atan(slopeWorld.terrain.slopeAt(sx2)), 0f, 0f
                )
                slopeWorld.snapCameraToCar()
                // Settle onto the slope first so static COM load transfer is steady.
                repeat(96) { if (slopeWorld.state == GameState.RUNNING) slopeWorld.update(1f / 120f, 0f, 0f, 18f, 8f) }
                slopeWorld.snapCameraToCar()
                for (i in 0 until 12) {
                    if (slopeWorld.state == GameState.RUNNING) slopeWorld.update(1f / 20f, 0f, 0f, 18f, 8f)
                    slopeBias = maxOf(slopeBias, slopeWorld.car.rearLoad - slopeWorld.car.frontLoad)
                    assertCarVisible(slopeWorld, w, h, "$locale-weight-transfer slope f$frame", viewMeters = 6.0f)
                    val shot = render(locale, w, h) { canvas ->
                        renderer.draw(canvas, slopeWorld, w.toFloat(), h.toFloat(), 0f, 0f, 6.0f, null, null, QualityLevel.HIGH)
                        drawEvidenceCaption(
                            canvas, w, h,
                            Loc.pick("شیب: وزن روی محور عقب • عقب %.0fN / جلو %.0fN", "SLOPE COM: rear %.0fN / front %.0fN")
                                .format(slopeWorld.car.rearLoad, slopeWorld.car.frontLoad),
                            0xFF9BE7FF.toInt()
                        )
                    }.bitmap
                    last = shot
                    saveFrame(shot, File(dir, "%02d.png".format(frame)))
                    frame++
                }
                assertTrue("$locale weight gif static", countDiff(first!!, last!!) > 5_000)
            }

            // 7) Flip GIF: real driven launch rotates past inversion, ends run
            // with FLIP cause, wreck settles on the ground, stops dead, and
            // the car stays visible next to the cause panel.
            run {
                fun stepFlip(world: GameWorld): Pair<Float, Float> {
                    val airborne = world.car.isAirborne && world.state == GameState.RUNNING
                    val gas = if (airborne) 0f else 1f
                    val brake = if (airborne) 0.5f else 0f
                    if (world.state == GameState.RUNNING || world.state == GameState.CRASHED) {
                        world.update(1f / 20f, gas, brake, 18f, 8f)
                    }
                    return gas to brake
                }
                fun newFlip(): GameWorld {
                    val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.MIDNIGHT)
                    world.startRun()
                    val sx3 = 380f
                    world.car.teleport(
                        sx3, world.terrain.surfaceY(sx3) - Car.WHEEL_Y - Car.WHEEL_RADIUS,
                        0f, 20f, 0f
                    )
                    world.snapCameraToCar()
                    return world
                }
                // Probe pass: find crash and full-stop frames with identical inputs.
                val probe = newFlip()
                var crashFrame = -1
                var settleFrame = -1
                var probeAir = 0f
                var settledRun = 0
                for (f in 0 until 140) {
                    stepFlip(probe)
                    probeAir = maxOf(probeAir, probe.car.airborneTime)
                    if (probe.state == GameState.CRASHED && crashFrame < 0) crashFrame = f
                    if (crashFrame >= 0 && probe.car.speed < 0.001f &&
                        kotlin.math.abs(probe.car.angularVelocity) < 0.001f && probe.car.restOnTerrain()
                    ) {
                        settledRun++
                        if (settledRun >= 3 && settleFrame < 0) settleFrame = f
                    }
                    if (settleFrame >= 0) break
                }
                assertTrue("real driven flip must crash (crashFrame=$crashFrame)", crashFrame >= 0)
                assertTrue("real driven flip must settle and stop (settleFrame=$settleFrame)", settleFrame >= crashFrame + 2)
                flipAirTime = probeAir
                flipSettleFrame = settleFrame

                val startFrame = maxOf(0, crashFrame - 20)
                val flip = newFlip()
                val dir = File(outDir, "$locale-flip")
                var first: Bitmap? = null
                var last: Bitmap? = null
                var saved = 0
                for (f in 0..settleFrame + 2) {
                    val (gas, brake) = stepFlip(flip)
                    if (f < startFrame) continue
                    if (flip.state == GameState.CRASHED && crashFrame < 0) crashFrame = f
                    assertCarVisible(
                        flip, w, h, "$locale-flip f$f",
                        viewMeters = 6.8f, crashPanel = flip.state == GameState.CRASHED
                    )
                    val shot = render(locale, w, h) { canvas ->
                        renderer.draw(
                            canvas, flip, w.toFloat(), h.toFloat(),
                            if (flip.state == GameState.RUNNING) gas else 0f,
                            if (flip.state == GameState.RUNNING) brake else 0f,
                            6.8f, null, null, QualityLevel.HIGH
                        )
                        if (flip.state == GameState.RUNNING) {
                            drawEvidenceCaption(
                                canvas, w, h,
                                if (flip.car.isAirborne) Loc.pick("پرش و چرخش در هوا", "AIRBORNE FLIP")
                                else Loc.pick("نزدیک‌شدن به پرش", "APPROACHING JUMP"),
                                0xFF9BE7FF.toInt()
                            )
                        }
                    }.bitmap
                    if (first == null) first = shot
                    last = shot
                    saveFrame(shot, File(dir, "%02d.png".format(saved)))
                    saved++
                }
                assertEquals("$locale flip run must crash", GameState.CRASHED, flip.state)
                assertEquals("$locale flip cause must be FLIP", CrashCause.FLIP, flip.crashCause)
                assertTrue("$locale flip airtime >1.4s: $flipAirTime", flipAirTime > 1.4f)
                assertTrue("$locale flip wreck must stop on ground: settleFrame=$flipSettleFrame", flipSettleFrame > crashFrame)
                assertTrue("$locale flip car must rest on terrain", flip.car.restOnTerrain())
                assertTrue("$locale flip car must be stopped: speed=${flip.car.speed}", flip.car.speed < 0.001f)
                assertTrue("$locale flip gif static", countDiff(first!!, last!!) > 5_000)
                // Clean stale frames from older longer runs.
                var stale = saved
                while (File(dir, "%02d.png".format(stale)).isFile()) {
                    File(dir, "%02d.png".format(stale)).delete()
                    stale++
                }
            }
        }

        println(
            "GIF_EVIDENCE uphill slope=%.2f low_gas=35%% low_dx=%.2fm low_slip=%.2f low_dust=%d | ".format(
                slope, lowDx, lowSlipPeak, lowEmit
            ) + "high_gas=100%% high_dx=%.2fm high_slip=%.2f high_dust=%d".format(
                highDx, highSlipPeak, highEmit
            )
        )
        println(
            "GIF_EVIDENCE parallax travel=%.1fm far=%.1fpx mid=%.1fpx near=%.1fpx ratio_mid_far=%.2f ratio_near_mid=%.2f".format(
                parallaxTravel, farPx, midPx, nearPx, midPx / farPx.coerceAtLeast(0.01f), nearPx / midPx.coerceAtLeast(0.01f)
            )
        )
        println(
            "GIF_EVIDENCE dust grip_phase_peak_active=%d wheelspin_phase_peak_active=%d".format(
                dustPhaseOnePeak, dustPhaseTwoPeak
            )
        )
        println(
            "GIF_EVIDENCE suspension event_frame=%d one_wheel_comp=%.3fm other_wheel_comp=%.3fm".format(
                suspEventFrame, suspEventComp, suspEventOther
            )
        )
        println(
            "GIF_EVIDENCE weight_transfer accel_lean_min=%.4frad brake_lean_max=%.4frad slope_rear_bias=%.0fN".format(
                accelLeanPeak, brakeLeanPeak, slopeBias
            )
        )
        println(
            "GIF_EVIDENCE flip air_time=%.2fs settle_frame=%d cause=FLIP".format(flipAirTime, flipSettleFrame)
        )

        assertTrue("low throttle stays gripping: $lowSlipPeak", lowSlipPeak < 2f)
        assertTrue("low throttle emits no dust: $lowEmit", lowEmit == 0)
        assertTrue("high throttle wheelspins: $highSlipPeak", highSlipPeak > 6f)
        assertTrue("high throttle emits visible dust: $highEmit", highEmit > 20)
        assertTrue("low throttle holds or rolls gently: $lowDx", lowDx in -4f..0.5f)
        assertTrue("high throttle climbs: $highDx", highDx > 0.5f)
        assertTrue("parallax far/mid/near distinct: $farPx $midPx $nearPx", farPx > 4f && midPx > farPx * 2f && nearPx > midPx * 1.4f)
        assertTrue("dust proof grip phase has zero dust: $dustPhaseOnePeak", dustPhaseOnePeak == 0)
        assertTrue("dust proof wheelspin phase has plume: $dustPhaseTwoPeak", dustPhaseTwoPeak > 8)
        assertTrue("suspension proof frame captured", suspEventFrame >= 0 && suspEventComp > 0.032f && suspEventOther < 0.008f)
        assertTrue("accel visual lean lifts nose: $accelLeanPeak", accelLeanPeak < -0.015f)
        assertTrue("brake visual lean dips nose: $brakeLeanPeak", brakeLeanPeak > 0.02f)
        assertTrue("slope COM loads rear axle: $slopeBias", slopeBias > 20f)
        assertTrue("flip proof captured", flipAirTime > 1.4f && flipSettleFrame >= 0)
    }

    private fun saveFrame(bitmap: Bitmap, file: File) {
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        assertTrue("${file.name} tiny", file.length() > 3_000L)
    }
}
