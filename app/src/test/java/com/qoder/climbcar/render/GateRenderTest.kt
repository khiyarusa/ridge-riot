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
        car.y = restY
        println(
            "RENDER_EVIDENCE contact_shadow grounded_darkness=%.0f centroidX=%.2f carX=%.1f offsetLeft=%.2fpx | ".format(
                grounded.first, grounded.second, carScreenX, carScreenX - grounded.second
            ) + "raised0.9m_darkness=%.0f fadeRatio=%.2f".format(
                airborne.first, airborne.first / grounded.first.coerceAtLeast(1f)
            )
        )
        assertTrue("grounded shadow must be visible", grounded.first > 3000f)
        assertTrue("shadow centroid should fall left of car (sun upper-right): ${grounded.second} vs $carScreenX",
            grounded.second < carScreenX - 1.0f)
        assertTrue("shadow must fade when the car leaves the ground: ${airborne.first} vs ${grounded.first}",
            airborne.first < grounded.first * 0.85f)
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
        assertTrue("terrain soil must be richly textured: colours=${colors.size}", colors.size > 250)
        assertTrue("soil luminance needs variation (sd=${kotlin.math.sqrt(variance)})", variance > 80f)
        assertTrue("soil needs local detail edges (mean=$edgeMean)", edgeMean > 1.5f)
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
