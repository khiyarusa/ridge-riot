package com.qoder.climbcar.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import com.qoder.climbcar.game.Biome
import com.qoder.climbcar.game.Car
import com.qoder.climbcar.game.CarProfile
import com.qoder.climbcar.game.GameState
import com.qoder.climbcar.game.GameWorld
import com.qoder.climbcar.game.Terrain
import com.qoder.climbcar.game.Tuning
import com.qoder.climbcar.i18n.Loc
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * Renderer evidence for the 13-point gate: contact shadow direction/fade,
 * textured terrain soil, and measurable three-layer parallax speeds.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h720dp-land-xhdpi")
class GateRenderTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    private fun luminance(color: Int): Float {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        return 0.2126f * r + 0.7152f * g + 0.0722f * b
    }

    @Test
    fun contactShadowFallsAwayFromUpperRightSunAndFadesWithHeight() {
        Loc.setLocale("en")
        Fonts.load(context)
        val terrain = Terrain(2024, Biome.MEADOW)
        val car = Car(terrain, 4f, profile = CarProfile.CORAL)
        repeat(90) { car.update(1f / 120f, 0f, 0f) }
        val restY = car.y
        val w = 640
        val h = 360
        val scale = 86f
        val carScreenX = w * 0.5f

        fun render(shadow: Boolean, raise: Float): Bitmap {
            car.y = restY - raise
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(0xFFB7A28A.toInt())
            canvas.save()
            canvas.translate(carScreenX - car.x * scale, h * 0.58f - car.y * scale)
            canvas.scale(scale, scale)
            CarArtist().draw(
                canvas, car, terrain, CarProfile.CORAL,
                showShadow = shadow, braking = false, detail = 1.2f, time = 1f, tuning = Tuning()
            )
            canvas.restore()
            return bitmap
        }

        fun shadowStats(grounded: Boolean): Triple<Float, Float, Float> {
            val raise = if (grounded) 0f else 0.9f
            val base = render(false, raise)
            val withShadow = render(true, raise)
            val pb = IntArray(w * h)
            val ps = IntArray(w * h)
            base.getPixels(pb, 0, w, 0, 0, w, h)
            withShadow.getPixels(ps, 0, w, 0, 0, w, h)
            var total = 0f
            var weightedX = 0f
            for (i in pb.indices) {
                val dark = luminance(pb[i]) - luminance(ps[i])
                if (dark > 3f) {
                    total += dark
                    weightedX += (i % w) * dark
                }
            }
            val centroid = if (total > 0f) weightedX / total else 0f
            return Triple(total, centroid, raise)
        }

        val grounded = shadowStats(true)
        val airborne = shadowStats(false)
        // Airborne 2 m above ground with a gameplay camera that keeps the ground
        // in frame (like the hud-air shot): projected shadow must still show.
        fun renderAir(shadow: Boolean, raise: Float): Bitmap {
            car.y = restY - raise
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(0xFFB7A28A.toInt())
            canvas.save()
            val ground = terrain.surfaceY(car.x)
            canvas.translate(carScreenX - car.x * scale, h * 0.78f - ground * scale)
            canvas.scale(scale, scale)
            CarArtist().draw(
                canvas, car, terrain, CarProfile.CORAL,
                showShadow = shadow, braking = false, detail = 1.2f, time = 1f, tuning = Tuning()
            )
            canvas.restore()
            return bitmap
        }
        val farBase = renderAir(false, 2.0f)
        val farWith = renderAir(true, 2.0f)
        val farPixelsBase = IntArray(w * h)
        val farPixelsWith = IntArray(w * h)
        farBase.getPixels(farPixelsBase, 0, w, 0, 0, w, h)
        farWith.getPixels(farPixelsWith, 0, w, 0, 0, w, h)
        var farDark = 0f
        for (i in farPixelsBase.indices) {
            val dark = luminance(farPixelsBase[i]) - luminance(farPixelsWith[i])
            if (dark > 3f) farDark += dark
        }
        car.y = restY
        println(
            "RENDER_EVIDENCE contact_shadow grounded_darkness=%.0f centroidX=%.2f carX=%.1f offsetLeft=%.2fpx | ".format(
                grounded.first, grounded.second, carScreenX, carScreenX - grounded.second
            ) + "raised0.9m_darkness=%.0f fadeRatio=%.2f | air2.0m_darkness=%.0f airRatio=%.2f".format(
                airborne.first, airborne.first / grounded.first.coerceAtLeast(1f),
                farDark, farDark / grounded.first.coerceAtLeast(1f)
            )
        )
        assertTrue("grounded shadow must be strong and visible: ${grounded.first}", grounded.first > 20_000f)
        assertTrue("shadow centroid should fall left of car (sun upper-right): ${grounded.second} vs $carScreenX",
            grounded.second < carScreenX - 1.0f)
        assertTrue("shadow must fade when the car leaves the ground: ${airborne.first} vs ${grounded.first}",
            airborne.first < grounded.first * 0.85f)
        assertTrue("airborne car still casts a visible ground shadow: $farDark", farDark > grounded.first * 0.04f)
    }

    @Test
    fun terrainSoilShowsStrataAndSurfaceDetailNotFlatFill() {
        Loc.setLocale("en")
        Fonts.load(context)
        val w = 640
        val h = 360
        val world = GameWorld(Terrain(2024, Biome.MEADOW), CarProfile.MIDNIGHT)
        world.startRun()
        repeat(240) { if (world.state == GameState.RUNNING) world.update(1f / 120f, 0.72f, 0f, 18f, 8f) }
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(0xFF000000.toInt())
        GameRenderer().draw(
            canvas, world, w.toFloat(), h.toFloat(), 0.72f, 0f, 8.4f, null, null, QualityLevel.HIGH
        )
        val ppm = h / 8.4f
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val colors = HashSet<Int>()
        var samples = 0
        var edgeSum = 0f
        var lumaSum = 0f
        var lumaSq = 0f
        for (sx in 24 until w - 24 step 5) {
            val worldX = world.cameraX + sx / ppm
            val surfaceScreenY = ((world.terrain.surfaceY(worldX) - world.cameraY) * ppm).toInt()
            for (sy in (surfaceScreenY + 18).coerceAtLeast(0) until h - 12 step 5) {
                val c = pixels[sy * w + sx]
                colors.add(c)
                val l = luminance(c)
                lumaSum += l
                lumaSq += l * l
                if (sx + 1 < w) {
                    edgeSum += abs(l - luminance(pixels[sy * w + sx + 1]))
                }
                samples++
            }
        }
        val mean = lumaSum / samples.coerceAtLeast(1)
        val variance = lumaSq / samples.coerceAtLeast(1) - mean * mean
        val edgeMean = edgeSum / samples.coerceAtLeast(1)
        println(
            "RENDER_EVIDENCE terrain_texture soil_samples=%d distinct_colours=%d luma_sd=%.1f adjacent_edge=%.2f".format(
                samples, colors.size, kotlin.math.sqrt(variance.coerceAtLeast(0f)), edgeMean
            )
        )
        assertTrue("soil sample count small: $samples", samples > 2000)
        assertTrue("terrain soil must be richly textured: colours=${colors.size}", colors.size > 500)
        assertTrue("soil luminance needs variation (sd=${kotlin.math.sqrt(variance)})", variance > 200f)
        assertTrue("soil needs local detail edges (mean=$edgeMean)", edgeMean > 1.9f)
    }

    @Test
    fun closeShotTerrainStrataGroovesRocksAndCarHaveRealDetail() {
        Loc.setLocale("en")
        Fonts.load(context)
        val w = 1280
        val h = 720
        val terrain = Terrain(2024, Biome.MEADOW)
        val world = GameWorld(terrain, CarProfile.MIDNIGHT)
        world.startRun()
        val x = 158f
        world.car.teleport(
            x, terrain.surfaceY(x) - Car.WHEEL_Y - Car.WHEEL_RADIUS,
            kotlin.math.atan(terrain.slopeAt(x)), 4.2f, 0f
        )
        repeat(30) { if (world.state == GameState.RUNNING) world.update(1f / 120f, 0.55f, 0f, 8f, 4.5f) }
        world.snapCameraToCar()
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        GameRenderer().drawAttract(canvas, world, w.toFloat(), h.toFloat(), 0.55f, QualityLevel.HIGH, viewMeters = 4.5f)
        val px = IntArray(w * h)
        bitmap.getPixels(px, 0, w, 0, 0, w, h)
        val soilColors = HashSet<Int>()
        var soilSamples = 0
        var soilEdge = 0f
        var soilEdgeSamples = 0
        val ppm = h / 4.5f
        val camCx = w * 0.5f
        val camCy = h * 0.55f
        val zoom = 1f + minOf(1f, world.car.speed / 30f) * 0.05f
        // Sample soil cross-section below the surface across the frame.
        for (sx in 130 until w - 130 step 5) {
            val worldX = world.cameraX + (sx - camCx) / zoom / ppm + camCx / ppm
            val surfRawY = (terrain.surfaceY(worldX) - world.cameraY) * ppm
            val surfY = (camCy + (surfRawY - camCy) * zoom).toInt()
            for (sy in (surfY + 60).coerceAtLeast(0) until h - 20 step 5) {
                val c = px[sy * w + sx]
                soilColors.add(c)
                val l = luminance(c)
                if (sx + 1 < w) {
                    soilEdge += abs(l - luminance(px[sy * w + sx + 1]))
                    soilEdgeSamples++
                }
                soilSamples++
            }
        }
        // Car paintwork crop: high colour count and bright/dark contrast.
        val carColors = HashSet<Int>()
        var carEdge = 0f
        var carEdgeSamples = 0
        val rawCarX = (world.car.x - world.cameraX) * ppm
        val rawCarY = (world.car.y - world.cameraY) * ppm
        val carX = (camCx + (rawCarX - camCx) * zoom).toInt()
        val carY = (camCy + (rawCarY - camCy) * zoom).toInt()
        val halfW = (ppm * 1.2f * zoom).toInt()
        val halfH = (ppm * 0.75f * zoom).toInt()
        for (sy in (carY - halfH).coerceAtLeast(0) until (carY + halfH).coerceAtMost(h) step 3) {
            for (sx in (carX - halfW).coerceAtLeast(0) until (carX + halfW).coerceAtMost(w) step 3) {
                val c = px[sy * w + sx]
                carColors.add(c)
                if (sx + 1 < w) {
                    carEdge += abs(luminance(c) - luminance(px[sy * w + sx + 1]))
                    carEdgeSamples++
                }
            }
        }
        println(
            "RENDER_EVIDENCE close_shot soil_samples=%d soil_colours=%d soil_sd_edges=%.2f | car_colours=%d car_edge=%.2f".format(
                soilSamples, soilColors.size, soilEdge / soilEdgeSamples.coerceAtLeast(1),
                carColors.size, carEdge / carEdgeSamples.coerceAtLeast(1)
            )
        )
        assertTrue("close-shot soil must have many colours: ${soilColors.size}", soilColors.size > 1000)
        assertTrue("close-shot soil must have crisp strata/groove edges: ${soilEdge / soilEdgeSamples.coerceAtLeast(1)}",
            soilEdge / soilEdgeSamples.coerceAtLeast(1) > 2.3f)
        assertTrue("car paint must be richly shaded: ${carColors.size}", carColors.size > 900)
        assertTrue("car must have crisp panel/detail edges: ${carEdge / carEdgeSamples.coerceAtLeast(1)}",
            carEdge / carEdgeSamples.coerceAtLeast(1) > 1.3f)
    }

    @Test
    fun threeParallaxLayersMoveAtDistinctSpeeds() {
        val w = 640f
        val travel = 12f
        val layers = 5
        val far = Backdrop.ridgeParallaxPx(travel, w, 0, layers)
        val mid = Backdrop.ridgeParallaxPx(travel, w, layers / 2, layers)
        val near = Backdrop.ridgeParallaxPx(travel, w, layers - 1, layers)
        println(
            "RENDER_EVIDENCE parallax camera_travel=%.0fm width=640 layers=%d far=%.1fpx mid=%.1fpx near=%.1fpx ratio_mid_far=%.2f ratio_near_mid=%.2f".format(
                travel, layers, far, mid, near, mid / far, near / mid
            )
        )
        assertTrue("far layer moves: $far", far > 4f)
        assertTrue("mid layer faster than far: $mid vs $far", mid > far * 3f)
        assertTrue("near layer faster than mid: $near vs $mid", near > mid * 1.5f)
    }
}
