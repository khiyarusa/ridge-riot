package com.qoder.climbcar.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.qoder.climbcar.game.Biome
import kotlin.math.floor
import kotlin.math.abs
import kotlin.math.sin

/**
 * Stage 02 foreground depth layer.  Screen-space silhouettes sit in front of the
 * gameplay scene but below the HUD, adding parallax and life without touching the
 * simulation: swaying meadow grass and butterflies, desert sand streaks and heat
 * shimmer, snowbank drifts in the snow course.
 *
 * All paints/paths are retained and every coordinate is derived from deterministic
 * hashes + [time], so the layer allocates nothing per frame and scales with the
 * quality preset's [detail] knob.
 */
class Foreground {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()

    fun draw(
        canvas: Canvas,
        biome: Biome,
        width: Float,
        height: Float,
        time: Float,
        cameraX: Float,
        detail: Float
    ) {
        val d = detail.coerceIn(0.4f, 1.5f)
        when (biome) {
            Biome.MEADOW, Biome.FOREST, Biome.COAST -> drawMeadow(canvas, width, height, time, cameraX, d)
            Biome.DESERT, Biome.CANYON, Biome.VOLCANO -> drawDesert(canvas, width, height, time, cameraX, d)
            Biome.SNOW -> drawSnow(canvas, width, height, time, cameraX, d)
            Biome.NEON -> drawNeon(canvas, width, height, time, cameraX, d)
        }
    }

    // ---------------------------------------------------------------- meadow

    private fun drawMeadow(
        canvas: Canvas,
        width: Float,
        height: Float,
        time: Float,
        cameraX: Float,
        d: Float
    ) {
        // Butterflies drifting across the play field at mid height.
        val butterflies = if (d > 0.9f) 4 else 2
        for (i in 0 until butterflies) {
            val seed = hash01(i * 3.7f + 1.4f)
            val seed2 = hash01(i * 5.9f + 4.2f)
            val speed = 12f + seed * 18f
            var x = (seed * width + time * speed - cameraX * 2.2f) % (width + 80f)
            if (x < -40f) x += width + 80f
            x -= 40f
            val y = height * (0.30f + seed2 * 0.34f) +
                sin(time * 1.7f + i * 1.9f) * height * 0.045f
            val flap = abs(sin(time * 9f + i * 2.3f))
            val size = height * (0.011f + seed * 0.006f)
            val color = when (i % 3) {
                0 -> 0xFFFFE28A.toInt()
                1 -> 0xFFFFA6C4.toInt()
                else -> 0xFFEAF7FF.toInt()
            }
            fill.color = Color.argb(190, Color.red(color), Color.green(color), Color.blue(color))
            canvas.save()
            canvas.translate(x, y)
            val wing = size * (0.35f + flap * 0.85f)
            canvas.drawOval(-wing, -size * 0.55f, -size * 0.08f, size * 0.35f, fill)
            canvas.drawOval(size * 0.08f, -size * 0.55f, wing, size * 0.35f, fill)
            fill.color = 0xCC2A2418.toInt()
            canvas.drawOval(-size * 0.07f, -size * 0.32f, size * 0.07f, size * 0.42f, fill)
            canvas.restore()
        }

        // Low, dark foreground grass scattered along the whole bottom edge adds
        // depth and slow wind motion without hiding the car.
        stroke.style = Paint.Style.STROKE
        val scatter = (22 * d).toInt().coerceIn(10, 30)
        for (i in 0 until scatter) {
            val seed = hash01(i * 3.13f + 5.7f)
            val seed2 = hash01(i * 6.41f + 1.9f)
            val bx = width * (i + seed * 0.8f) / scatter
            val tall = height * (0.022f + seed2 * 0.040f) * (0.6f + d * 0.35f)
            val sway = sin(time * 1.15f + bx * 0.012f + seed * 6f) * height * 0.010f
            stroke.strokeWidth = height * (0.0028f + seed * 0.0030f)
            val shade = 0.25f + seed2 * 0.25f
            stroke.color = Color.argb(
                (90 + seed * 80).toInt(),
                (18 + shade * 26).toInt(),
                (42 + shade * 52).toInt(),
                (16 + shade * 16).toInt()
            )
            path.reset()
            path.moveTo(bx, height + 4f)
            path.quadTo(bx + sway * 0.4f, height - tall * 0.55f, bx + (seed - 0.5f) * height * 0.02f + sway, height - tall)
            canvas.drawPath(path, stroke)
        }

        // Foreground grass blades along both bottom corners, gently swaying.
        val blades = (26 * d).toInt().coerceIn(12, 34)
        for (side in 0..1) {
            for (i in 0 until blades) {
                val t = i / blades.toFloat()
                val seed = hash01(i * 4.3f + side * 7.7f + 2.1f)
                val anchor = if (side == 0) {
                    width * 0.02f + t * width * 0.22f * (0.35f + seed * 0.8f)
                } else {
                    width * 0.98f - t * width * 0.22f * (0.35f + seed * 0.8f)
                }
                val baseH = height * (0.045f + seed * 0.105f) * (0.55f + d * 0.35f)
                val sway = sin(time * 1.35f + seed * 6.2f + side) * height * 0.018f
                val lean = (seed - 0.5f) * height * 0.035f
                stroke.strokeWidth = height * (0.0045f + seed * 0.0055f)
                val shade = 0.35f + seed * 0.25f
                stroke.color = Color.argb(
                    (120 + seed * 80).toInt(),
                    (24 + shade * 30).toInt(),
                    (58 + shade * 62).toInt(),
                    (22 + shade * 20).toInt()
                )
                path.reset()
                path.moveTo(anchor, height + 4f)
                path.quadTo(
                    anchor + lean * 0.45f + sway * 0.5f, height - baseH * 0.55f,
                    anchor + lean + sway, height - baseH
                )
                canvas.drawPath(path, stroke)
                // Occasional seed head / wildflower catching the sun.
                if (i % 5 == 0 && d > 0.65f) {
                    val fx = anchor + lean + sway
                    val fy = height - baseH
                    fill.color = if (i % 10 == 0) 0xCCFFE9A8.toInt() else 0xCCFFF6E4.toInt()
                    canvas.drawCircle(fx, fy, height * (0.004f + seed * 0.003f), fill)
                }
            }
        }
    }

    // ---------------------------------------------------------------- desert

    private fun drawDesert(
        canvas: Canvas,
        width: Float,
        height: Float,
        time: Float,
        cameraX: Float,
        d: Float
    ) {
        // Low heat-shimmer bands crawling along the horizon.
        fill.style = Paint.Style.FILL
        val bands = (5 * d).toInt().coerceIn(3, 7)
        for (i in 0 until bands) {
            val seed = hash01(i * 6.1f + 2.8f)
            val y = height * (0.47f + i * 0.045f) +
                sin(time * 0.85f + i * 1.4f) * height * 0.006f
            val drift = (time * (9f + seed * 16f) + seed * width - cameraX * 6f) % (width + 240f)
            val x = if (drift < 0f) drift + width + 240f else drift
            val bandW = width * (0.14f + seed * 0.18f)
            val alpha = (9 + (i % 3) * 4)
            fill.color = Color.argb(alpha, 255, 224, 168)
            canvas.drawOval(x - bandW * 1.2f, y, x + bandW * 1.2f, y + height * 0.012f, fill)
        }

        // Blowing sand streaks across the lower screen, two parallax depths.
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        val streaks = (30 * d).toInt().coerceIn(14, 42)
        for (i in 0 until streaks) {
            val seed = hash01(i * 5.27f + 3.3f)
            val seed2 = hash01(i * 2.41f + 8.7f)
            val depth = 0.55f + (i % 3) * 0.30f
            val speed = 70f + seed * 130f
            var x = (seed * (width + 260f) + time * speed - cameraX * 10f * depth) % (width + 260f)
            if (x < -130f) x += width + 260f
            x -= 130f
            val y = height * (0.58f + seed2 * 0.39f) +
                sin(time * 1.1f + i * 0.8f) * height * 0.012f
            val len = width * (0.035f + seed * 0.065f) * depth
            stroke.strokeWidth = height * (0.0014f + seed2 * 0.0022f)
            stroke.color = Color.argb((20 + seed * 34).toInt(), 247, 214, 158)
            canvas.drawLine(x, y, x + len, y - len * 0.06f, stroke)
        }

        // Low scrub and silhouette rocks along the bottom edge.
        fill.style = Paint.Style.FILL
        val rocks = (7 * d).toInt().coerceIn(3, 9)
        for (i in 0 until rocks) {
            val seed = hash01(i * 4.7f + 9.1f)
            val seed2 = hash01(i * 8.3f + 2.2f)
            val rx = ((seed * (width + 160f) - cameraX * 22f % (width + 160f)) + width + 160f) % (width + 160f) - 80f
            val rw = height * (0.035f + seed2 * 0.055f)
            val rh = rw * (0.38f + seed * 0.18f)
            fill.color = Color.argb((120 + seed * 60).toInt(), 48, 34, 24)
            canvas.drawOval(rx - rw, height - rh, rx + rw, height + rh * 0.7f, fill)
            fill.color = Color.argb(70, 196, 136, 82)
            canvas.drawOval(rx - rw * 0.45f, height - rh * 0.95f, rx + rw * 0.55f, height - rh * 0.25f, fill)
        }

        // Foreground dune grass silhouettes in both bottom corners.
        stroke.style = Paint.Style.STROKE
        val tufts = (16 * d).toInt().coerceIn(8, 22)
        for (side in 0..1) {
            for (i in 0 until tufts) {
                val t = i / tufts.toFloat()
                val seed = hash01(i * 4.9f + side * 5.3f + 1.7f)
                val anchor = if (side == 0) {
                    width * 0.01f + t * width * 0.18f
                } else {
                    width * 0.99f - t * width * 0.18f
                }
                val tall = height * (0.035f + seed * 0.075f) * (0.6f + d * 0.3f)
                val sway = sin(time * 1.05f + seed * 5f + side * 1.4f) * height * 0.012f
                stroke.strokeWidth = height * (0.0038f + seed * 0.0045f)
                stroke.color = Color.argb((100 + seed * 90).toInt(), 78, 54, 30)
                canvas.drawLine(anchor, height + 4f, anchor + (seed - 0.5f) * height * 0.045f + sway, height - tall, stroke)
            }
        }
    }

    // ------------------------------------------------------------------ snow

    private fun drawSnow(
        canvas: Canvas,
        width: Float,
        height: Float,
        time: Float,
        cameraX: Float,
        d: Float
    ) {
        // Soft snow drifts hugging the bottom edge with a cool rim light.
        fill.style = Paint.Style.FILL
        val drifts = (5 * d).toInt().coerceIn(3, 7)
        for (i in 0 until drifts) {
            val seed = hash01(i * 4.1f + 3.8f)
            val w = width * (0.22f + seed * 0.22f)
            val x = ((seed * (width + w) - cameraX * 12f) % (width + w) + width + w) % (width + w) - w * 0.5f
            val top = height * (0.91f + seed * 0.05f)
            fill.color = Color.argb(80, 228, 242, 252)
            canvas.drawOval(x - w * 0.5f, top, x + w * 0.5f, height + height * 0.06f, fill)
            fill.color = Color.argb(120, 255, 255, 255)
            canvas.drawOval(x - w * 0.34f, top, x + w * 0.34f, top + height * 0.035f, fill)
        }

        // Ice sparkles twinkling in the foreground air.
        val sparks = (14 * d).toInt().coerceIn(6, 20)
        for (i in 0 until sparks) {
            val seed = hash01(i * 7.3f + 1.2f)
            val seed2 = hash01(i * 3.9f + 6.4f)
            val pulse = 0.5f + 0.5f * sin(time * 2.6f + i * 1.8f)
            if (pulse < 0.35f) continue
            val x = ((seed * width + time * 10f * (0.5f + seed) - cameraX * 4f) % width + width) % width
            val y = height * (0.50f + seed2 * 0.42f)
            val r = height * (0.0018f + seed * 0.0022f)
            fill.color = Color.argb((110 * pulse).toInt(), 255, 255, 255)
            canvas.drawCircle(x, y, r * 2.5f, fill)
            fill.color = Color.argb((220 * pulse).toInt(), 255, 255, 255)
            stroke.strokeWidth = r * 0.8f
            stroke.color = fill.color
            canvas.drawLine(x - r * 2f, y, x + r * 2f, y, stroke)
            canvas.drawLine(x, y - r * 2f, x, y + r * 2f, stroke)
        }
    }

    private fun drawNeon(
        canvas: Canvas,
        width: Float,
        height: Float,
        time: Float,
        cameraX: Float,
        d: Float
    ) {
        fill.style = Paint.Style.FILL
        val bars = (8 * d).toInt().coerceIn(4, 12)
        val colours = intArrayOf(0xFF57D4FF.toInt(), 0xFFFF4FD8.toInt(), 0xFFFFC857.toInt())
        for (i in 0 until bars) {
            val seed = hash01(i * 4.9f + 2.2f)
            val x = ((seed * width + time * (18f + i * 3f) - cameraX * 4f) % (width + 120f)) - 60f
            val barW = width * (0.018f + seed * 0.030f)
            val h = height * (0.035f + (i % 4) * 0.018f)
            val c = colours[i % colours.size]
            fill.color = Color.argb(42, Color.red(c), Color.green(c), Color.blue(c))
            canvas.drawRoundRect(x, height - h, x + barW, height, h * 0.45f, h * 0.45f, fill)
            fill.color = Color.argb(110, Color.red(c), Color.green(c), Color.blue(c))
            canvas.drawRect(x + barW * 0.2f, height - h * 0.72f, x + barW * 0.8f, height - h * 0.62f, fill)
        }
    }

    private fun hash01(value: Float): Float {
        val h = sin(value * 12.9898f) * 43758.5453f
        return h - floor(h)
    }
}
