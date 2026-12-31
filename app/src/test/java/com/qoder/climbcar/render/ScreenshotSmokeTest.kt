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
import com.qoder.climbcar.game.CarProfile
import com.qoder.climbcar.game.CrashCause
import com.qoder.climbcar.game.Daily
import com.qoder.climbcar.game.DailySnapshot
import com.qoder.climbcar.game.GameState
import com.qoder.climbcar.game.GameWorld
import com.qoder.climbcar.game.PlayerStats
import com.qoder.climbcar.game.Terrain
import com.qoder.climbcar.game.Tuning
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
            tuning = Tuning(engine = 2, tires = 2, suspension = 1, fuel = 2)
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

    /** Close-up proof of the production CarArtist: panels, reflections, tread, driver, coil-overs. */
    private fun drawCarDetail(canvas: Canvas, w: Int, h: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(0xFF131E28.toInt(), 0xFF24323B.toInt(), 0xFF0B1117.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null
        val terrain = Terrain(2024, Biome.MEADOW)
        val car = Car(terrain, 4f, profile = CarProfile.MIDNIGHT)
        repeat(90) { car.update(1f / 120f, 0f, 0f) }
        val scale = h * 0.44f
        canvas.save()
        canvas.translate(w * 0.5f - car.x * scale, h * 0.56f - car.y * scale)
        canvas.scale(scale, scale)
        // Floor line under the car.
        paint.color = 0xFF1A242C.toInt()
        canvas.drawRect(car.x - 3f, terrain.surfaceY(car.x), car.x + 3f, terrain.surfaceY(car.x) + 0.45f, paint)
        CarArtist().draw(
            canvas, car, terrain, CarProfile.MIDNIGHT,
            showShadow = true, braking = false, detail = 1.45f, time = 1.2f,
            tuning = Tuning(engine = 2, tires = 2, suspension = 2, fuel = 1)
        )
        canvas.restore()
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
                    air.car.teleport(97f, air.terrain.surfaceY(97f) - 5.2f, 0.18f, 12f, -1.2f)
                    air.update(1f / 120f, 0.8f, 0f, 18f, 8f)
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
            MenuTab.GUIDE to "guide"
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

            // Second uphill clip: full throttle on the steep face for visible
            // wheelspin, dust plume and suspension chatter.
            val highWorld = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.MIDNIGHT)
            highWorld.startRun()
            highWorld.car.teleport(
                225f,
                highWorld.terrain.surfaceY(225f) - Car.WHEEL_Y - Car.WHEEL_RADIUS,
                0f, 4f, 0f
            )
            val highDir = File(outDir, "$locale-uphill-high")
            var highFirst: Bitmap? = null
            var highLast: Bitmap? = null
            var maxSlip = 0f
            for (f in 0 until frames) {
                for (step in 0 until 2) {
                    if (highWorld.state == GameState.RUNNING) {
                        highWorld.update(1f / 20f, 1f, 0f, 18f, 8f)
                        maxSlip = maxOf(maxSlip, highWorld.car.rearSlipSpeed, highWorld.car.frontSlipSpeed)
                    }
                }
                val shot = render(locale, w, h) { canvas ->
                    game.draw(
                        canvas, highWorld, w.toFloat(), h.toFloat(), 1f, 0f, 8.4f,
                        null, null, QualityLevel.HIGH
                    )
                }.bitmap
                if (f == 0) highFirst = shot else if (f == frames - 1) highLast = shot
                saveFrame(shot, File(highDir, "%02d.png".format(f)))
            }
            assertTrue("$locale high throttle should spin/dust (maxSlip=$maxSlip)", maxSlip > 2.0f)
            assertTrue("$locale high-throttle gif is static", countDiff(highFirst!!, highLast!!) > 8_000)
            assertTrue(
                "$locale high-throttle clip should stay on the hill (x=${highWorld.car.x} slope=${highWorld.terrain.slopeAt(highWorld.car.x)})",
                highWorld.car.x > 235f && !highWorld.car.crashed
            )
        }
        assertTrue("gif frames missing", File(outDir, "fa-menu/${frames - 1}.png").isFile())
        assertTrue("gif frames missing", File(outDir, "en-gameplay/${frames - 1}.png").isFile())
    }

    @Test
    fun rendersUphillLowHighAndParallaxGifs() {
        val outDir = File(System.getProperty("ridge.gif.dir") ?: "build/gif-frames")
        val w = 640
        val h = 360
        val frames = 30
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
        var lowSlip = 0f
        var highSlip = 0f
        var lowFinalX = x
        var highFinalX = x
        for (locale in listOf("fa", "en")) {
            val low = uphillWorld()
            val high = uphillWorld()
            val lowDir = File(outDir, "$locale-uphill-low")
            val highDir = File(outDir, "$locale-uphill-high")
            var lowFirst: Bitmap? = null
            var lowLast: Bitmap? = null
            var highFirst: Bitmap? = null
            var highLast: Bitmap? = null
            val lowSeen = HashSet<com.qoder.climbcar.game.Particle>()
            val highSeen = HashSet<com.qoder.climbcar.game.Particle>()
            val renderer = GameRenderer()
            for (f in 0 until frames) {
                val gas = 0.35f
                repeat(2) { if (low.state == GameState.RUNNING) low.update(1f / 20f, gas, 0f, 18f, 8f) }
                lowSlip = maxOf(lowSlip, low.car.rearSlipSpeed, low.car.frontSlipSpeed)
                for (p in low.particles) if (p.kind == GameWorld.KIND_DUST || p.kind == GameWorld.KIND_PEBBLE || p.kind == GameWorld.KIND_GRASS) lowSeen.add(p)
                val lowShot = render(locale, w, h) { canvas ->
                    renderer.draw(canvas, low, w.toFloat(), h.toFloat(), gas, 0f, 8.4f, null, null, QualityLevel.HIGH)
                }.bitmap
                if (f == 0) lowFirst = lowShot else if (f == frames - 1) lowLast = lowShot
                saveFrame(lowShot, File(lowDir, "%02d.png".format(f)))

                repeat(2) { if (high.state == GameState.RUNNING) high.update(1f / 20f, 1f, 0f, 18f, 8f) }
                highSlip = maxOf(highSlip, high.car.rearSlipSpeed, high.car.frontSlipSpeed)
                for (p in high.particles) if (p.kind == GameWorld.KIND_DUST || p.kind == GameWorld.KIND_PEBBLE || p.kind == GameWorld.KIND_GRASS) highSeen.add(p)
                val highShot = render(locale, w, h) { canvas ->
                    renderer.draw(canvas, high, w.toFloat(), h.toFloat(), 1f, 0f, 8.4f, null, null, QualityLevel.HIGH)
                }.bitmap
                if (f == 0) highFirst = highShot else if (f == frames - 1) highLast = highShot
                saveFrame(highShot, File(highDir, "%02d.png".format(f)))
            }
            if (locale == "en") {
                lowEmit = lowSeen.size
                highEmit = highSeen.size
            }
            lowFinalX = low.car.x
            highFinalX = high.car.x
            assertEquals("$locale low throttle demo should survive", GameState.RUNNING, low.state)
            assertEquals("$locale high throttle demo should survive", GameState.RUNNING, high.state)
            assertTrue("$locale low/high gifs static", countDiff(lowFirst!!, lowLast!!) > 5_000 &&
                countDiff(highFirst!!, highLast!!) > 5_000)
        }
        println(
            "GIF_EVIDENCE uphill slope=%.2f low_gas=35%% low_dx=%.2f low_slip=%.2f low_dust=%d | ".format(
                slope, lowFinalX - x, lowSlip, lowEmit
            ) + "high_gas=100%% high_dx=%.2f high_slip=%.2f high_dust=%d".format(
                highFinalX - x, highSlip, highEmit
            )
        )
        assertTrue("low gas should hold or roll back gently: dx=${lowFinalX - x}", lowFinalX - x in -2.5f..0.2f)
        assertTrue("high gas should climb: dx=${highFinalX - x}", highFinalX > x + 0.5f)
        assertTrue("low throttle stays gripping: $lowSlip", lowSlip < 2f)
        assertTrue("high throttle wheelspins: $highSlip", highSlip > 6f)
        assertTrue("high wheelspin has visibly more dust particles: $highEmit vs $lowEmit", highEmit > lowEmit * 2)

        // Dedicated clean parallax proof from the production Backdrop + Foreground.
        val parDir = File(outDir, "en-parallax")
        val backdrop = Backdrop()
        val foreground = Foreground()
        var parFirst: Bitmap? = null
        var parLast: Bitmap? = null
        val travel = 12f
        for (f in 0 until frames) {
            val cameraX = travel * f / (frames - 1)
            val shot = render("en", w, h) { canvas ->
                backdrop.drawSky(
                    canvas, Biome.MEADOW, w.toFloat(), h.toFloat(), 0.6f, cameraX,
                    5, 1f
                )
                foreground.draw(
                    canvas, Biome.MEADOW, w.toFloat(), h.toFloat(), 0.6f, cameraX, 1f
                )
            }.bitmap
            if (f == 0) parFirst = shot else if (f == frames - 1) parLast = shot
            saveFrame(shot, File(parDir, "%02d.png".format(f)))
        }
        val far = Backdrop.ridgeParallaxPx(travel, w.toFloat(), 0, 5)
        val mid = Backdrop.ridgeParallaxPx(travel, w.toFloat(), 2, 5)
        val near = Backdrop.ridgeParallaxPx(travel, w.toFloat(), 4, 5)
        println(
            "GIF_EVIDENCE parallax travel=%.0fm far=%.1fpx mid=%.1fpx near=%.1fpx".format(travel, far, mid, near)
        )
        assertTrue("parallax gif is static", countDiff(parFirst!!, parLast!!) > 8_000)
        assertTrue("three parallax speeds must differ", far < mid && mid < near)
    }

    private fun saveFrame(bitmap: Bitmap, file: File) {
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        assertTrue("${file.name} tiny", file.length() > 3_000L)
    }
}
