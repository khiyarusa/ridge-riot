package com.qoder.climbcar.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import com.qoder.climbcar.game.Achievements
import com.qoder.climbcar.game.Biome
import com.qoder.climbcar.game.CarProfile
import com.qoder.climbcar.game.Daily
import com.qoder.climbcar.game.DailySnapshot
import com.qoder.climbcar.game.GameWorld
import com.qoder.climbcar.game.PlayerStats
import com.qoder.climbcar.game.Terrain
import com.qoder.climbcar.game.Tuning
import com.qoder.climbcar.i18n.Loc
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Stage 02 renderer contracts: every biome x quality preset renders the new
 * foreground/backdrop layers, layouts stay inside the safe screen bounds, and a
 * host-software frame benchmark is printed for the perf evidence table.
 * Robolectric native graphics runs the real Android Canvas on the JVM; numbers
 * are labelled host software frames, never device/emulator GPU frames.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h720dp-land-xhdpi")
class Stage02RenderTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @After
    fun resetLocale() {
        Loc.setLocale("fa")
    }

    private fun menuData(biome: Biome, quality: QualityLevel, english: Boolean) = MenuData(
        tab = MenuTab.HOME,
        biome = biome,
        profile = CarProfile.MIDNIGHT,
        coins = 187,
        best = 428f,
        runsPlayed = 17,
        ownedCarIds = setOf("coral", "mint", "midnight"),
        completedGoals = setOf("meadow"),
        soundEnabled = true,
        hapticsEnabled = true,
        driverName = "امین",
        stats = PlayerStats(best = 428f, runs = 17, coinsEarned = 212f.toInt(), carsOwned = 3),
        achievements = Achievements.states(PlayerStats(best = 428f, runs = 17), setOf("first")),
        daily = DailySnapshot(Daily.of(12L), 120f, false),
        quality = quality,
        qualityAuto = true,
        sensitivityIndex = 1,
        guidePage = 0,
        message = null,
        messageLife = 0f,
        english = english,
        tuning = Tuning(engine = 2, tires = 2, suspension = 1, fuel = 2)
    )

    private fun nonBlank(bitmap: Bitmap): Int {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val colors = HashSet<Int>()
        for (i in pixels.indices step 19) colors.add(pixels[i])
        return colors.size
    }

    @Test
    fun everyBiomeAndQualityRendersThroughTheNewLayers() {
        Loc.setLocale("fa")
        Fonts.load(context)
        val w = 640
        val h = 360
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val menu = MenuRenderer()
        val game = GameRenderer()
        for (biome in Biome.values()) {
            for (quality in QualityLevel.values()) {
                val world = GameWorld(Terrain(2024 + biome.seedOffset, biome), CarProfile.CORAL)
                world.startRun()
                repeat(180) { world.update(1f / 120f, 0.8f, 0f, 18f, 8f) }
                canvas.drawColor(0xFF000000.toInt())
                game.draw(canvas, world, w.toFloat(), h.toFloat(), 0.8f, 0f, 8.4f, null, null, quality)
                assertTrue("$biome/$quality game blank", nonBlank(bitmap) >= 40)

                canvas.drawColor(0xFF000000.toInt())
                menu.draw(canvas, menuData(biome, quality, false), w.toFloat(), h.toFloat(), 2.5f)
                assertTrue("$biome/$quality menu blank", nonBlank(bitmap) >= 40)
            }
        }
    }

    @Test
    fun layoutsStayInsideScreenAndNeverOverlapPedalsWithButtons() {
        for ((w, h) in listOf(1280f to 720f, 1920f to 1200f, 800f to 480f)) {
            val menu = UiLayout.menu(w, h)
            val rects = menu.tabs + menu.biomeCards + menu.garageCards + menu.qualityChips +
                menu.sensitivityChips + listOf(
                    menu.start, menu.sound, menu.coinPill, menu.bestPill, menu.editName,
                    menu.soundToggle, menu.hapticsToggle, menu.languageToggle,
                    menu.resetTutorial, menu.resetProgress, menu.guidePrev, menu.guideNext,
                    menu.homeProfile, menu.homeDaily
                )
            for (r in rects) {
                assertTrue("$w x $h out of bounds $r", r.left >= -0.5f && r.top >= -0.5f && r.right <= w + 0.5f && r.bottom <= h + 0.5f)
                assertTrue("$w x $h empty $r", r.width() > 1f && r.height() > 1f)
            }
            for (i in menu.tabs.indices) {
                for (j in i + 1 until menu.tabs.size) {
                    assertTrue("$w x $h tab overlap", !android.graphics.RectF.intersects(menu.tabs[i], menu.tabs[j]))
                }
            }
            for (i in menu.garageCards.indices) {
                for (j in i + 1 until menu.garageCards.size) {
                    assertTrue("$w x $h garage overlap", !android.graphics.RectF.intersects(menu.garageCards[i], menu.garageCards[j]))
                }
            }

            val game = UiLayout.game(w, h)
            val gameRects = listOf(
                game.pause, game.pauseResume, game.pauseRestart, game.pauseMenu, game.pauseSound,
                game.crashRestart, game.crashMenu, game.brakeTrack, game.gasTrack,
                game.speedFuel, game.distance
            )
            for (r in gameRects) {
                assertTrue("$w x $h game out of bounds $r", r.left >= -0.5f && r.top >= -0.5f && r.right <= w + 0.5f && r.bottom <= h + 0.5f)
                assertTrue("$w x $h game empty $r", r.width() > 1f && r.height() > 1f)
            }
            assertTrue("pedals overlap", !android.graphics.RectF.intersects(game.brakeTrack, game.gasTrack))
            assertTrue("crash buttons overlap", !android.graphics.RectF.intersects(game.crashRestart, game.crashMenu))
            assertTrue("pedals should be compact discs, not tall rails", game.brakeTrack.height() <= h * 0.23f)
            assertTrue("pedals should hug the bottom corners", game.brakeTrack.top >= h * 0.72f && game.gasTrack.top >= h * 0.72f)
            assertTrue("pedals overlap HUD", !android.graphics.RectF.intersects(game.brakeTrack, game.distance))
            assertTrue("speed/fuel overlaps distance", !android.graphics.RectF.intersects(game.speedFuel, game.distance))
            assertTrue("pause overlaps speed/fuel", !android.graphics.RectF.intersects(game.pause, game.speedFuel))
            assertTrue("pedal safe margin missing", game.brakeTrack.left >= h * 0.02f && game.gasTrack.right <= w - h * 0.02f)
            assertEquals(6, menu.tabs.size)
            assertEquals(5, menu.garageCards.size)
        }
    }

    @Test
    fun hostSoftwareFrameBenchmark() {
        Loc.setLocale("fa")
        Fonts.load(context)
        val w = 1280
        val h = 720
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val menu = MenuRenderer()
        val game = GameRenderer()
        val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.MIDNIGHT)
        world.startRun()
        repeat(240) { world.update(1f / 120f, 0.8f, 0f, 18f, 8f) }
        val data = menuData(Biome.MEADOW, QualityLevel.HIGH, false)
        val attract = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.MIDNIGHT, data.tuning)
        attract.startRun()
        repeat(240) { attract.update(1f / 120f, 0.72f, 0f, 18f, 8f) }
        // Warm up JIT + native Skia paths.
        repeat(4) { menu.draw(canvas, data, w.toFloat(), h.toFloat(), 3f + it * 0.1f) }
        repeat(4) { menu.draw(canvas, data, w.toFloat(), h.toFloat(), 3f + it * 0.1f, attract) }
        repeat(4) { game.draw(canvas, world, w.toFloat(), h.toFloat(), 0.8f, 0f, 8.4f, null, null, QualityLevel.HIGH) }

        val frames = 24
        var menuStart = System.nanoTime()
        repeat(frames) { menu.draw(canvas, data, w.toFloat(), h.toFloat(), 4f + it * 0.1f) }
        val menuMs = (System.nanoTime() - menuStart) / 1_000_000.0 / frames

        var liveStart = System.nanoTime()
        repeat(frames) { menu.draw(canvas, data, w.toFloat(), h.toFloat(), 4f + it * 0.1f, attract) }
        val liveMs = (System.nanoTime() - liveStart) / 1_000_000.0 / frames

        var gameStart = System.nanoTime()
        repeat(frames) { game.draw(canvas, world, w.toFloat(), h.toFloat(), 0.8f, 0f, 8.4f, null, null, QualityLevel.HIGH) }
        val gameMs = (System.nanoTime() - gameStart) / 1_000_000.0 / frames

        println("RENDER_BENCH host_software 1280x720 menu_ms_per_frame=%.3f live_menu_ms_per_frame=%.3f game_ms_per_frame=%.3f".format(menuMs, liveMs, gameMs))
        assertTrue("menu frame $menuMs ms", menuMs > 0.0 && menuMs < 250.0)
        assertTrue("live menu frame $liveMs ms", liveMs > 0.0 && liveMs < 300.0)
        assertTrue("game frame $gameMs ms", gameMs > 0.0 && gameMs < 250.0)
    }
}
