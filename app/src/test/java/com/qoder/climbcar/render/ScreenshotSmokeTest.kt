package com.qoder.climbcar.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import com.qoder.climbcar.game.Achievements
import com.qoder.climbcar.game.Biome
import com.qoder.climbcar.game.CarProfile
import com.qoder.climbcar.game.Daily
import com.qoder.climbcar.game.DailySnapshot
import com.qoder.climbcar.game.GameState
import com.qoder.climbcar.game.GameWorld
import com.qoder.climbcar.game.PlayerStats
import com.qoder.climbcar.game.Terrain
import com.qoder.climbcar.i18n.Loc
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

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
            english = english
        )
    }

    private fun drawMenu(canvas: Canvas, tab: MenuTab, english: Boolean, w: Int, h: Int) {
        MenuRenderer().draw(canvas, menuData(tab, english), w.toFloat(), h.toFloat(), 3.4f)
    }

    private fun readyWorld(biome: Biome): GameWorld {
        val world = GameWorld(Terrain(2024 + biome.seedOffset, biome), CarProfile.MIDNIGHT)
        world.startRun()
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

                val desert = readyWorld(Biome.DESERT)
                drive(desert, 5.4f)
                save(render(locale, w, h) { drawRun(it, desert, w, h) }
                    .let { Shot("$locale-run-desert-dusk-${w}x$h", it.bitmap) }, outDir)

                if (w == 1280) {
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
                    save(render(locale, w, h) { drawRun(it, crashed, w, h, 0f) }
                        .let { Shot("$locale-run-end-${w}x$h", it.bitmap) }, outDir)
                }
            }
        }
    }
}
