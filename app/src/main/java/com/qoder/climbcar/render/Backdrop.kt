package com.qoder.climbcar.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.qoder.climbcar.game.Biome
import com.qoder.climbcar.game.DayPhase
import com.qoder.climbcar.game.Weather
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/**
 * Layered, parallax sky shared by the menu and the run.  A single build draws the
 * same world at every graphics preset: [layers] and [detail] decide how many ridge
 * bands, cloud puffs and weather flecks survive the frame budget.
 *
 * Everything is Canvas vector work, so there is nothing to decode and every layer
 * stays crisp on a 1440p phone.
 */
class Backdrop {

    companion object {
        /** Horizontal world-space pan of a ridge layer for a camera move. */
        fun ridgeParallax(cameraX: Float, layer: Int, layers: Int): Float {
            if (layers <= 1) return 0f
            val depth = layer.toFloat() / (layers - 1).toFloat()
            return cameraX * (0.010f + depth * 0.075f)
        }

        /** Same pan expressed in screen pixels for a given viewport width. */
        fun ridgeParallaxPx(cameraX: Float, width: Float, layer: Int, layers: Int): Float =
            ridgeParallax(cameraX, layer, layers) * width / 6.2f
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val ridgePath = Path()
    private val ridgeTopPath = Path()
    private val mesaPath = Path()
    private val path = Path()
    private val rect = RectF()
    private val cloudLightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            0f, 0f, 1f,
            intArrayOf(0xFFFFFFFF.toInt(), 0xE6FFFFFF.toInt(), 0x80FFFFFF.toInt(), 0x1AFFFFFF, 0x00FFFFFF),
            floatArrayOf(0f, 0.48f, 0.74f, 0.92f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    private val cloudShadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            0f, 0f, 1f,
            intArrayOf(0xFF9AA3AE.toInt(), 0x99A7A6A8.toInt(), 0x446E7882, 0x006E7882),
            floatArrayOf(0f, 0.5f, 0.8f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    private var skyGradient: LinearGradient? = null
    private var skyKeyBiome: Biome? = null
    private var skyKeyWidth = -1f
    private var skyKeyHeight = -1f

    private var sunHalo: RadialGradient? = null
    private var sunMid: RadialGradient? = null
    private var sunKeyBiome: Biome? = null
    private var sunKeyHeight = -1f

    private var gradeShader: LinearGradient? = null
    private var gradeKeyBiome: Biome? = null
    private var gradeKeyHeight = -1f

    private var groundFog: LinearGradient? = null
    private var fogKeyBiome: Biome? = null
    private var fogKeyHeight = -1f

    private var counterLight: LinearGradient? = null
    private var counterKeyBiome: Biome? = null
    private var counterKeyHeight = -1f

    // ------------------------------------------------------------------- sky

    fun drawSky(
        canvas: Canvas,
        biome: Biome,
        width: Float,
        height: Float,
        time: Float,
        cameraX: Float,
        layers: Int = 5,
        detail: Float = 1f,
        dayPhase: DayPhase = DayPhase.NOON
    ) {
        val palette = Atmosphere.palette(biome, dayPhase)
        val bandCount = layers.coerceIn(2, 6)
        val detailScale = detail.coerceIn(0.3f, 1.6f)

        drawSkyWash(canvas, biome, palette, width, height)
        if (detailScale > 0.62f) drawStars(canvas, biome, width, height, time, detailScale)
        drawSun(canvas, biome, palette, width, height, time, bandCount)
        drawCloudDeck(canvas, palette, width, height, time, cameraX, bandCount, detailScale)
        drawBirds(canvas, biome, width, height, time, detailScale)
        if (biome == Biome.DESERT) drawMesas(canvas, palette, width, height, cameraX, detailScale)
        if (biome == Biome.MEADOW) drawTurbines(canvas, palette, width, height, time, cameraX, detailScale)
        drawRidges(canvas, biome, palette, width, height, cameraX, bandCount, detailScale)
        drawNearVegetation(canvas, biome, palette, width, height, cameraX, detailScale)
        drawHorizonHaze(canvas, biome, palette, width, height, time)
        drawDayTint(canvas, dayPhase, width, height, time)
    }

    private fun drawDayTint(canvas: Canvas, phase: DayPhase, width: Float, height: Float, time: Float) {
        if (phase == DayPhase.NOON) return
        fill.shader = null
        val (top, bottom) = when (phase) {
            DayPhase.DAWN -> 0x226E5A8C.toInt() to 0x33FFB07A.toInt()
            DayPhase.DUSK -> 0x2832184A.toInt() to 0x44FF7A3C.toInt()
            DayPhase.NIGHT -> 0x55102048.toInt() to 0x66101A34.toInt()
            else -> 0x00000000 to 0x00000000
        }
        val shader = LinearGradient(
            0f, 0f, 0f, height * 0.82f,
            intArrayOf(top, bottom, 0x00000000),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        fill.shader = shader
        canvas.drawRect(0f, 0f, width, height * 0.82f, fill)
        fill.shader = null
        if (phase == DayPhase.NIGHT) {
            // A few extra stars and a cool moon glow make night frames unmistakable.
            fill.color = 0x22CFE8FF
            canvas.drawCircle(width * 0.79f, height * 0.17f, height * 0.075f, fill)
            fill.color = 0xFFEAF6FF.toInt()
            canvas.drawCircle(width * 0.79f, height * 0.17f, height * 0.030f, fill)
        }
    }

    private fun drawSkyWash(
        canvas: Canvas,
        biome: Biome,
        palette: SkyPalette,
        width: Float,
        height: Float
    ) {
        if (skyGradient == null || skyKeyBiome != biome || skyKeyWidth != width || skyKeyHeight != height) {
            skyGradient = LinearGradient(
                0f, 0f, 0f, height * 0.78f,
                intArrayOf(palette.skyTop, palette.skyUpper, palette.skyMid, palette.skyLow),
                floatArrayOf(0f, 0.34f, 0.68f, 1f),
                Shader.TileMode.CLAMP
            )
            skyKeyBiome = biome
            skyKeyWidth = width
            skyKeyHeight = height
        }
        fill.shader = skyGradient
        fill.style = Paint.Style.FILL
        canvas.drawRect(0f, 0f, width, height, fill)
        fill.shader = null

        // Warm counter-light near the horizon keeps the lower sky from going flat.
        // A gradient, not a flat rect: a hard band would read as a seam in the sky.
        if (counterLight == null || counterKeyBiome != biome || counterKeyHeight != height) {
            counterLight = LinearGradient(
                0f, height * 0.40f, 0f, height * 0.74f,
                intArrayOf(
                    withAlpha(palette.skyLow, 0x00),
                    withAlpha(palette.skyLow, 0x30),
                    withAlpha(palette.skyLow, 0x00)
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            counterKeyBiome = biome
            counterKeyHeight = height
        }
        fill.shader = counterLight
        canvas.drawRect(0f, height * 0.40f, width, height * 0.74f, fill)
        fill.shader = null
    }

    private fun drawStars(
        canvas: Canvas,
        biome: Biome,
        width: Float,
        height: Float,
        time: Float,
        detail: Float
    ) {
        // The meadow is broad daylight, so it gets no stars at all; dusk and the
        // deep snow sky both carry a few readable points instead.
        if (biome == Biome.MEADOW) return
        val count = (18 * detail).toInt().coerceIn(10, 28)
        for (i in 0 until count) {
            val seed = hash01(i * 7.13f + 2.1f)
            val seed2 = hash01(i * 3.71f + 8.4f)
            val x = seed * width
            val y = seed2 * height * 0.42f
            val twinkle = 0.45f + 0.55f * (0.5f + 0.5f * sin(time * 1.3f + i * 1.7f))
            val r = height * (0.0012f + hash01(i * 9.3f) * 0.0018f) * detail
            fill.color = Color.argb((50 * twinkle).toInt(), 255, 250, 235)
            canvas.drawCircle(x, y, r * 2.4f, fill)
            fill.color = Color.argb((190 * twinkle).toInt(), 255, 250, 235)
            canvas.drawCircle(x, y, r, fill)
        }
    }

    private fun drawSun(
        canvas: Canvas,
        biome: Biome,
        palette: SkyPalette,
        width: Float,
        height: Float,
        time: Float,
        layers: Int
    ) {
        if (sunHalo == null || sunKeyBiome != biome || sunKeyHeight != height) {
            sunHalo = RadialGradient(
                0f, 0f, height * 0.30f,
                intArrayOf(
                    withAlpha(palette.sun, 0x4A),
                    withAlpha(palette.sun, 0x24),
                    withAlpha(palette.sun, 0x0C),
                    withAlpha(palette.sun, 0x00)
                ),
                floatArrayOf(0f, 0.36f, 0.66f, 1f),
                Shader.TileMode.CLAMP
            )
            sunMid = RadialGradient(
                0f, 0f, height * 0.12f,
                intArrayOf(
                    withAlpha(palette.sun, 0xA8),
                    withAlpha(palette.sun, 0x3A),
                    withAlpha(palette.sun, 0x00)
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
            sunKeyBiome = biome
            sunKeyHeight = height
        }

        val sx = Atmosphere.sunX(biome, width, time)
        val sy = Atmosphere.sunY(biome, height, time)

        canvas.save()
        canvas.translate(sx, sy)

        fill.shader = sunHalo
        canvas.drawCircle(0f, 0f, height * 0.30f, fill)
        fill.shader = sunMid
        canvas.drawCircle(0f, 0f, height * 0.12f, fill)
        fill.shader = null

        // Rotating god rays; the slow drift is deliberately almost imperceptible.
        if (layers >= 4) {
            val rays = if (layers >= 5) 16 else 10
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = height * 0.012f
            stroke.strokeCap = Paint.Cap.ROUND
            for (i in 0 until rays) {
                val a = i * (2.0 * PI / rays).toFloat() + time * 0.025f
                val alpha = (10 + (i % 3) * 5 + (0.5f + 0.5f * sin(time * 0.7f + i)) * 12f).toInt()
                stroke.color = withAlpha(palette.sun, alpha)
                val inner = height * 0.085f
                val outer = height * (0.19f + (i % 4) * 0.018f)
                canvas.drawLine(
                    cos(a) * inner, sin(a) * inner,
                    cos(a) * outer, sin(a) * outer,
                    stroke
                )
            }
        }

        // Core + hot spot.  A tiny off-centre highlight makes it read as a sphere.
        fill.shader = null
        fill.color = withAlpha(palette.sun, 0xE8)
        canvas.drawCircle(0f, 0f, height * 0.055f, fill)
        fill.color = Color.WHITE
        canvas.drawCircle(-height * 0.010f, -height * 0.012f, height * 0.020f, fill)
        canvas.restore()

        // Subtle lens ghosts along the sun-to-centre line.
        if (layers >= 5) {
            val dx = width * 0.5f - sx
            val dy = height * 0.55f - sy
            for (i in 1..3) {
                val t = i * 0.23f
                val gx = sx + dx * t
                val gy = sy + dy * t
                val r = height * (0.010f + i * 0.006f)
                fill.color = withAlpha(palette.sun, 0x12 + i * 4)
                canvas.drawCircle(gx, gy, r, fill)
                stroke.strokeWidth = height * 0.0016f
                stroke.color = withAlpha(palette.sun, 0x30)
                canvas.drawCircle(gx, gy, r, stroke)
            }
        }
    }

    private fun drawCloudDeck(
        canvas: Canvas,
        palette: SkyPalette,
        width: Float,
        height: Float,
        time: Float,
        cameraX: Float,
        layers: Int,
        detail: Float
    ) {
        val count = (layers + (detail * 2.5f).toInt()).coerceIn(3, 11)
        for (i in 0 until count) {
            val band = i % 3
            val speed = 0.0055f + band * 0.0022f + i * 0.0004f
            var x = ((time * speed - cameraX * (0.004f + band * 0.003f) + i * 0.173f) % 1.35f + 1.35f) % 1.35f
            x = x * width - width * 0.20f
            val y = height * (0.075f + band * 0.070f + (i % 3) * 0.018f)
            val scale = height * (0.018f + (i % 4) * 0.008f + band * 0.004f) * (0.78f + detail * 0.24f)
            drawCloud(canvas, x, y, scale, palette, 0xA6 - band * 0x18, detail)
        }
    }

    private fun drawCloud(
        canvas: Canvas,
        x: Float,
        y: Float,
        radius: Float,
        palette: SkyPalette,
        alpha: Int,
        detail: Float
    ) {
        // Soft radial-gradient puffs layered shade -> body -> sunlit crown give
        // clouds volumetric, photographic edges instead of hard cartoon circles.
        fun puff(px: Float, py: Float, pr: Float, light: Boolean, a: Int) {
            val paint = if (light) cloudLightPaint else cloudShadePaint
            paint.alpha = a.coerceIn(0, 255)
            canvas.save()
            canvas.translate(px, py)
            canvas.scale(pr, pr)
            canvas.drawCircle(0f, 0f, 1f, paint)
            canvas.restore()
        }
        // Shadowed underside drifting slightly toward the cool lower-left.
        puff(x - radius * 1.35f, y + radius * 0.34f, radius * 0.92f, false, (alpha * 0.34f).toInt())
        puff(x - radius * 0.35f, y + radius * 0.44f, radius * 1.30f, false, (alpha * 0.40f).toInt())
        puff(x + radius * 0.80f, y + radius * 0.40f, radius * 1.22f, false, (alpha * 0.36f).toInt())
        puff(x + radius * 1.55f, y + radius * 0.28f, radius * 0.72f, false, (alpha * 0.26f).toInt())

        // Main body: several overlapping soft lobes.
        puff(x - radius * 1.55f, y + radius * 0.14f, radius * 0.62f, true, (alpha * 0.62f).toInt())
        puff(x - radius * 0.95f, y - radius * 0.02f, radius * 0.95f, true, (alpha * 0.78f).toInt())
        puff(x + radius * 0.05f, y - radius * 0.18f, radius * 1.22f, true, (alpha * 0.86f).toInt())
        puff(x + radius * 1.05f, y - radius * 0.02f, radius * 0.96f, true, (alpha * 0.74f).toInt())
        puff(x + radius * 1.70f, y + radius * 0.16f, radius * 0.58f, true, (alpha * 0.34f).toInt())
        puff(x - radius * 0.42f, y - radius * 0.44f, radius * 0.74f, true, (alpha * 0.70f).toInt())
        puff(x + radius * 0.56f, y - radius * 0.40f, radius * 0.66f, true, (alpha * 0.64f).toInt())

        // Sun-kissed rim on the upper-right crown.
        if (detail > 0.8f) {
            puff(x + radius * 0.38f, y - radius * 0.50f, radius * 0.46f, true, (alpha * 0.78f).toInt())
            puff(x + radius * 0.95f, y - radius * 0.28f, radius * 0.32f, true, (alpha * 0.36f).toInt())
        }
        // Low wispy tail trailing off to the left.
        puff(x - radius * 2.05f, y + radius * 0.26f, radius * 0.34f, true, (alpha * 0.30f).toInt())
    }

    private fun drawBirds(
        canvas: Canvas,
        biome: Biome,
        width: Float,
        height: Float,
        time: Float,
        detail: Float
    ) {
        if (biome != Biome.MEADOW || detail < 0.7f) return
        val groups = 2
        for (g in 0 until groups) {
            val baseX = ((time * (0.010f + g * 0.003f) + g * 0.47f) % 1.2f) * width - width * 0.10f
            val baseY = height * (0.13f + g * 0.045f) + sin(time * 0.4f + g) * height * 0.010f
            for (i in 0 until 3) {
                val offset = i - 1
                val x = baseX + offset * height * 0.055f
                val y = baseY + abs(offset) * height * 0.018f
                drawBird(canvas, x, y, height * (0.009f - abs(offset) * 0.0012f), time + i * 0.7f)
            }
        }
    }

    private fun drawBird(canvas: Canvas, x: Float, y: Float, size: Float, phase: Float) {
        stroke.color = 0x77121C26
        stroke.strokeWidth = size * 0.20f
        stroke.style = Paint.Style.STROKE
        val flap = sin(phase * 5.2f) * size * 0.42f
        path.reset()
        path.moveTo(x - size, y)
        path.quadTo(x - size * 0.42f, y - size * 0.72f - flap, x, y)
        path.quadTo(x + size * 0.42f, y - size * 0.72f - flap, x + size, y)
        canvas.drawPath(path, stroke)
    }

    /**
     * Flat-topped desert buttes on the far horizon.  They sit behind the ridge
     * bands with their own slow parallax and sunlit cap rock, so the desert reads
     * as a wide canyon instead of generic rounded hills.
     */
    private fun drawMesas(
        canvas: Canvas,
        palette: SkyPalette,
        width: Float,
        height: Float,
        cameraX: Float,
        detail: Float
    ) {
        val horizon = height * Atmosphere.horizonFraction(Biome.DESERT)
        val count = if (detail > 1.1f) 4 else 3
        for (i in 0 until count) {
            val seed = hash01(i * 4.73f + 1.9f)
            val seed2 = hash01(i * 8.11f + 4.6f)
            val span = width * (0.14f + seed * 0.13f)
            val parallax = cameraX * height * 0.105f * (0.032f + i * 0.010f)
            val x = ((seed * (width + span * 2f) - parallax) % (width + span * 2f) + width + span * 2f) %
                (width + span * 2f) - span
            val baseY = horizon + height * (0.014f + i * 0.006f)
            val topY = baseY - height * (0.085f + seed2 * 0.085f)
            val shoulder = span * (0.16f + seed2 * 0.10f)

            mesaPath.reset()
            mesaPath.moveTo(x, baseY)
            mesaPath.lineTo(x + shoulder * 0.55f, baseY - (baseY - topY) * 0.42f)
            mesaPath.lineTo(x + shoulder, topY + height * 0.010f)
            mesaPath.lineTo(x + span * 0.62f, topY)
            mesaPath.lineTo(x + span * 0.72f, topY - height * 0.008f)
            mesaPath.lineTo(x + span * 0.92f, topY - height * 0.004f)
            mesaPath.lineTo(x + span - shoulder, topY + height * 0.012f)
            mesaPath.lineTo(x + span - shoulder * 0.45f, baseY - (baseY - topY) * 0.48f)
            mesaPath.lineTo(x + span, baseY)
            mesaPath.close()

            fill.shader = null
            fill.color = withAlpha(
                Atmosphere.mix(palette.ridgeFar, palette.ridgeNear, 0.25f + i * 0.14f),
                150 + i * 22
            )
            canvas.drawPath(mesaPath, fill)

            // Sunlit cap and two horizontal strata seams.
            stroke.style = Paint.Style.STROKE
            stroke.strokeCap = Paint.Cap.ROUND
            stroke.strokeWidth = maxOf(1.2f, height * 0.0032f)
            stroke.color = withAlpha(palette.sun, 70)
            canvas.drawLine(x + span * 0.60f, topY + 0.5f, x + span * 0.93f, topY + 0.5f, stroke)
            stroke.strokeWidth = maxOf(1f, height * 0.0018f)
            stroke.color = withAlpha(palette.ridgeNear, 80)
            for (band in 1..2) {
                val by = topY + (baseY - topY) * (0.35f + band * 0.24f)
                canvas.drawLine(x + span * 0.14f, by, x + span * 0.86f, by, stroke)
            }
        }
    }

    /** Two slow-spinning meadow wind turbines on the far ridge line. */
    private fun drawTurbines(
        canvas: Canvas,
        palette: SkyPalette,
        width: Float,
        height: Float,
        time: Float,
        cameraX: Float,
        detail: Float
    ) {
        if (detail < 0.7f) return
        val horizon = height * Atmosphere.horizonFraction(Biome.MEADOW)
        val count = if (detail > 1.05f) 3 else 2
        for (i in 0 until count) {
            val seed = hash01(i * 5.1f + 2.4f)
            val towerH = height * (0.060f + seed * 0.030f)
            val span = width * 1.4f
            val x = ((seed * span - cameraX * height * 0.105f * (0.055f + i * 0.012f)) % span + span) % span - width * 0.2f
            if (x < -height * 0.1f || x > width + height * 0.1f) continue
            val baseY = horizon - height * (0.030f + seed * 0.014f)
            val topY = baseY - towerH
            val towerColor = withAlpha(Atmosphere.mix(palette.ridgeNear, palette.ridgeFar, 0.25f), 180)
            stroke.style = Paint.Style.STROKE
            stroke.strokeCap = Paint.Cap.ROUND
            stroke.strokeWidth = maxOf(1.5f, height * 0.0038f)
            stroke.color = towerColor
            canvas.drawLine(x, baseY, x, topY, stroke)
            canvas.drawCircle(x, topY, height * 0.0045f, stroke)

            val hubAngle = time * (0.55f + seed * 0.35f) + i * 1.7f
            val bladeLen = towerH * 0.52f
            stroke.strokeWidth = maxOf(1.4f, height * 0.0032f)
            for (blade in 0 until 3) {
                val a = hubAngle + blade * (2.0 * PI / 3.0)
                val bx = x + cos(a).toFloat() * bladeLen
                val by = topY + sin(a).toFloat() * bladeLen
                canvas.drawLine(x, topY, bx, by, stroke)
            }
        }
    }

    private fun drawRidges(
        canvas: Canvas,
        biome: Biome,
        palette: SkyPalette,
        width: Float,
        height: Float,
        cameraX: Float,
        layers: Int,
        detail: Float
    ) {
        val horizon = height * Atmosphere.horizonFraction(biome)
        val step = (width / (34f + layers * 7f)).coerceIn(8f, 26f)
        for (layer in 0 until layers) {
            val depth = layer.toFloat() / (layers - 1).coerceAtLeast(1).toFloat()
            // Stronger near-layer parallax turns the ride into real depth instead
            // of a flat painted wall.
            val parallax = ridgeParallax(cameraX, layer, layers)
            val baseY = horizon - height * (0.145f - depth * 0.150f)
            val amplitude = height * (0.170f - depth * 0.058f)
            val frequency = 0.72f + depth * 1.05f
            val phase = biome.seedOffset * 0.13f + layer * 2.37f
            val color = Atmosphere.ridgeColor(palette, layer, layers)

            ridgePath.reset()
            ridgeTopPath.reset()
            ridgePath.moveTo(-20f, height)
            var px = -20f
            var first = true
            while (px <= width + 40f) {
                val wx = px / width * 6.2f + parallax + phase
                // Rounded foothills + a sharp peak term; far bands stay smoother.
                val rolling = 0.46f +
                    0.33f * sin(wx * frequency) +
                    0.18f * sin(wx * frequency * 2.17f + 1.4f) +
                    0.09f * sin(wx * frequency * 4.61f + 3.1f)
                val peak = if (layer >= 1 || depth < 0.35f) {
                    val p = abs(sin(wx * frequency * 0.53f + 0.8f))
                    val p2 = abs(sin(wx * frequency * 0.91f + 2.1f))
                    val p3 = abs(sin(wx * frequency * 1.57f + 4.3f))
                    val scale = if (layer == 0) 0.72f else 0.50f
                    ((1f - p) * (1f - p) * scale + (1f - p2) * (1f - p2) * 0.20f +
                        (1f - p3) * (1f - p3) * 0.09f) * detail.coerceIn(0.7f, 1.2f)
                } else {
                    0f
                }
                // Fine crag detail only on the near layers.
                val crag = if (depth > 0.55f) {
                    (sin(wx * frequency * 7.3f + layer) * 0.5f + sin(wx * frequency * 11.9f) * 0.28f) *
                        amplitude * 0.055f * detail
                } else 0f
                val y = baseY - (rolling + peak) * amplitude + crag
                if (first) {
                    ridgePath.moveTo(px, y)
                    ridgeTopPath.moveTo(px, y)
                    first = false
                } else {
                    ridgePath.lineTo(px, y)
                    ridgeTopPath.lineTo(px, y)
                }
                px += step
            }
            ridgePath.lineTo(width + 40f, height)
            ridgePath.lineTo(-20f, height)
            ridgePath.close()

            // Atmospheric gradient: sun-warmed crest fading into cool valley haze.
            val topColor = Atmosphere.mix(color, palette.cloudLight, 0.10f + (1f - depth) * 0.10f)
            val bottomColor = Atmosphere.mix(color, palette.haze, 0.34f - depth * 0.12f)
            fill.shader = LinearGradient(
                0f, baseY - amplitude * 1.25f, 0f, horizon + height * 0.12f,
                intArrayOf(topColor, color, bottomColor),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(ridgePath, fill)
            fill.shader = null

            // Rock strata and erosion gullies inside each ridge band: layered
            // contour bands plus sparse fracture hairlines make the ranges read
            // as real stone instead of flat painted silhouettes.
            if (detail > 0.75f) {
                canvas.save()
                canvas.clipPath(ridgePath)
                stroke.style = Paint.Style.STROKE
                stroke.strokeCap = Paint.Cap.BUTT
                val strataCount = if (depth > 0.5f) 4 else 2
                for (b in 1..strataCount) {
                    canvas.save()
                    canvas.translate(0f, height * (0.010f + b * 0.014f) * (0.7f + depth * 0.6f))
                    stroke.strokeWidth = max(1f, height * (0.0012f + depth * 0.0012f))
                    stroke.color = withAlpha(
                        if (b % 2 == 0) palette.cloudLight else palette.haze,
                        (14 + depth * 30).toInt() + (if (b % 2 == 0) 14 else 0)
                    )
                    canvas.drawPath(ridgeTopPath, stroke)
                    canvas.restore()
                }
                val gullies = (10 + depth * 18).toInt()
                for (g in 0 until gullies) {
                    val seed = hash01(g * 4.71f + layer * 7.3f + biome.seedOffset * 0.11f)
                    val seed2 = hash01(g * 1.93f + layer * 3.9f + 2.6f)
                    val gx = seed * (width + 80f) - 40f
                    val gy = baseY - amplitude * (0.15f + seed2 * 0.55f)
                    val run = height * (0.020f + seed * 0.045f) * (0.6f + depth * 0.7f)
                    stroke.strokeWidth = max(1f, height * 0.0011f)
                    stroke.color = withAlpha(
                        if (g % 3 == 0) palette.sun else color,
                        (12 + depth * 30).toInt()
                    )
                    canvas.drawLine(gx, gy, gx - run * 0.35f, gy + run, stroke)
                    canvas.drawLine(gx + run * 0.10f, gy + run * 0.25f, gx + run * 0.42f, gy + run * 0.95f, stroke)
                }
                canvas.restore()
            }

            // A thin lit edge separates each band from the one behind it.
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = (height * (0.0018f + depth * 0.0016f)).coerceAtLeast(1.0f)
            stroke.color = withAlpha(Atmosphere.ridgeRim(palette, layer, layers), (14 + depth * 44).toInt())
            canvas.drawPath(ridgeTopPath, stroke)

            // Snow line on the high peaks of the snow course and pale rock caps on
            // the farthest meadow range keep the horizon from reading as flat hills.
            if (biome == Biome.SNOW && layer >= layers - 3) {
                stroke.strokeWidth = height * (0.007f + depth * 0.005f)
                stroke.color = withAlpha(0xFFFFFFFF.toInt(), (70 + depth * 90).toInt())
                canvas.drawPath(ridgeTopPath, stroke)
            }
        }
    }

    /** Mid-distance tree line / scrub / pines between the far ridges and the play field. */
    private fun drawNearVegetation(
        canvas: Canvas,
        biome: Biome,
        palette: SkyPalette,
        width: Float,
        height: Float,
        cameraX: Float,
        detail: Float
    ) {
        val horizon = height * Atmosphere.horizonFraction(biome)
        val count = (12 + (detail * 8f).toInt()).coerceIn(8, 22)
        val baseColor = Atmosphere.darken(Atmosphere.mix(palette.ridgeNear, palette.haze, 0.28f), 0.10f)
        val litColor = Atmosphere.lighten(baseColor, 0.18f)
        val span = width * 1.55f
        fill.shader = null
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        for (i in 0 until count) {
            val seed = hash01(i * 3.71f + biome.seedOffset * 0.17f + 1.3f)
            val seed2 = hash01(i * 7.13f + 4.9f)
            var x = ((seed * span - cameraX * height * 0.115f * (0.75f + seed2 * 0.5f)) % span + span) % span
            x -= width * 0.25f
            if (x < -height * 0.15f || x > width + height * 0.15f) continue
            val baseY = horizon + height * (0.010f + seed2 * 0.030f)
            val h = height * (0.045f + seed2 * 0.085f) * (0.7f + detail * 0.25f)
            when (biome) {
                Biome.MEADOW -> {
                    stroke.strokeWidth = max(1.5f, h * 0.075f)
                    stroke.color = withAlpha(Atmosphere.darken(baseColor, 0.28f), 220)
                    canvas.drawLine(x, baseY, x, baseY - h * 0.55f, stroke)
                    fill.color = withAlpha(baseColor, 215)
                    canvas.drawCircle(x, baseY - h * 0.68f, h * 0.34f, fill)
                    canvas.drawCircle(x - h * 0.22f, baseY - h * 0.52f, h * 0.26f, fill)
                    canvas.drawCircle(x + h * 0.24f, baseY - h * 0.55f, h * 0.28f, fill)
                    fill.color = withAlpha(litColor, 170)
                    canvas.drawCircle(x + h * 0.12f, baseY - h * 0.78f, h * 0.18f, fill)
                }
                Biome.DESERT -> {
                    // Yucca / mesquite silhouettes: sparse radial spikes.
                    stroke.strokeWidth = max(1.2f, h * 0.045f)
                    for (k in 0 until 5) {
                        val a = -2.7f + k * 0.42f + seed * 0.2f
                        stroke.color = withAlpha(if (k % 2 == 0) baseColor else litColor, 190)
                        canvas.drawLine(
                            x, baseY,
                            x + kotlin.math.cos(a) * h * 0.55f,
                            baseY + kotlin.math.sin(a) * h * 0.55f,
                            stroke
                        )
                    }
                }
                Biome.SNOW, Biome.FOREST -> {
                    // Layered pine triangles.
                    fill.color = withAlpha(baseColor, 220)
                    for (tier in 0 until 3) {
                        val y = baseY - h * (0.18f + tier * 0.26f)
                        val w = h * (0.34f - tier * 0.075f)
                        path.reset()
                        path.moveTo(x, y - h * 0.34f)
                        path.lineTo(x + w, y + h * 0.08f)
                        path.lineTo(x - w, y + h * 0.08f)
                        path.close()
                        canvas.drawPath(path, fill)
                    }
                    fill.color = withAlpha(0xCCFFFFFF.toInt(), 120)
                    path.reset()
                    path.moveTo(x, baseY - h * 1.02f)
                    path.lineTo(x + h * 0.10f, baseY - h * 0.86f)
                    path.lineTo(x - h * 0.10f, baseY - h * 0.86f)
                    path.close()
                    canvas.drawPath(path, fill)
                }
                Biome.CANYON, Biome.VOLCANO -> {
                    // Jagged rock spires.
                    fill.color = withAlpha(baseColor, 215)
                    path.reset()
                    path.moveTo(x - h * 0.26f, baseY)
                    path.lineTo(x - h * 0.10f, baseY - h * (0.45f + seed * 0.35f))
                    path.lineTo(x + h * 0.04f, baseY - h * 0.55f)
                    path.lineTo(x + h * 0.28f, baseY)
                    path.close()
                    canvas.drawPath(path, fill)
                }
                Biome.COAST -> {
                    // Palms: curved trunk + fronds.
                    stroke.strokeWidth = max(1.5f, h * 0.07f)
                    stroke.color = withAlpha(Atmosphere.darken(baseColor, 0.25f), 220)
                    path.reset()
                    path.moveTo(x, baseY)
                    path.quadTo(x + h * 0.10f, baseY - h * 0.45f, x + h * 0.04f, baseY - h * 0.85f)
                    canvas.drawPath(path, stroke)
                    for (k in 0 until 5) {
                        val a = -2.6f + k * 0.55f
                        canvas.drawLine(
                            x + h * 0.04f, baseY - h * 0.85f,
                            x + h * 0.04f + kotlin.math.cos(a) * h * 0.45f,
                            baseY - h * 0.85f + kotlin.math.sin(a) * h * 0.30f,
                            stroke
                        )
                    }
                }
                Biome.NEON -> {
                    // Neon skyline poles + glow bars.
                    stroke.strokeWidth = max(1.5f, h * 0.06f)
                    stroke.color = withAlpha(0xFF57D4FF.toInt(), 200)
                    canvas.drawLine(x, baseY, x, baseY - h * 0.9f, stroke)
                    fill.color = withAlpha(0xFFFF4FD8.toInt(), 190)
                    rect.set(x - h * 0.08f, baseY - h * 0.8f, x + h * 0.08f, baseY - h * 0.55f)
                    canvas.drawRoundRect(rect, h * 0.03f, h * 0.03f, fill)
                }
            }
        }
    }

    private fun drawHorizonHaze(
        canvas: Canvas,
        biome: Biome,
        palette: SkyPalette,
        width: Float,
        height: Float,
        time: Float
    ) {
        if (groundFog == null || fogKeyBiome != biome || fogKeyHeight != height) {
            groundFog = LinearGradient(
                0f, height * 0.36f, 0f, height * 0.70f,
                intArrayOf(
                    withAlpha(palette.haze, 0x00),
                    withAlpha(palette.haze, Color.alpha(palette.haze)),
                    withAlpha(palette.haze, 0x00)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            fogKeyBiome = biome
            fogKeyHeight = height
        }
        fill.shader = groundFog
        canvas.drawRect(0f, height * 0.36f, width, height * 0.70f, fill)
        fill.shader = null

        // A slow horizontal mist drift at the base of the ridges.
        val drift = sin(time * 0.09f) * width * 0.04f
        fill.color = withAlpha(palette.cloudLight, 0x1E)
        rect.set(-width * 0.2f + drift, height * 0.53f, width * 0.9f + drift, height * 0.60f)
        canvas.drawRoundRect(rect, height * 0.035f, height * 0.035f, fill)
    }

    /**
     * Screen-space grade.  A warm top and cool bottom tie every object to the sky
     * palette without washing out the HUD (which is drawn afterwards).
     */
    fun drawColorGrade(
        canvas: Canvas,
        biome: Biome,
        width: Float,
        height: Float,
        strength: Float = 1f
    ) {
        if (gradeShader == null || gradeKeyBiome != biome || gradeKeyHeight != height) {
            val palette = Atmosphere.palette(biome)
            gradeShader = LinearGradient(
                0f, 0f, 0f, height,
                intArrayOf(palette.gradeTop, 0x00000000, palette.gradeBottom),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
            gradeKeyBiome = biome
            gradeKeyHeight = height
        }
        fill.shader = gradeShader
        fill.alpha = (255 * strength.coerceIn(0f, 1f)).toInt()
        canvas.drawRect(0f, 0f, width, height, fill)
        fill.alpha = 255
        fill.shader = null
    }

    // --------------------------------------------------------------- weather

    /** Animated screen-space weather particles. [density] follows the graphics preset. */
    fun drawWeather(
        canvas: Canvas,
        biome: Biome,
        width: Float,
        height: Float,
        time: Float,
        density: Float = 1f,
        weather: Weather = biome.weather
    ) {
        val d = density.coerceIn(0.2f, 1.6f)
        when (weather) {
            Weather.POLLEN -> drawPollen(canvas, width, height, time, d)
            Weather.DUST -> drawDust(canvas, width, height, time, d)
            Weather.SNOW -> drawSnow(canvas, width, height, time, d)
            Weather.RAIN -> drawRain(canvas, width, height, time, d)
            Weather.FOG -> drawFog(canvas, width, height, time, d)
            Weather.ASH -> drawAsh(canvas, width, height, time, d)
            Weather.NEON -> drawNeon(canvas, width, height, time, d)
        }
    }

    private fun drawRain(canvas: Canvas, width: Float, height: Float, time: Float, d: Float) {
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        val count = (64 * d).toInt().coerceAtLeast(16)
        for (i in 0 until count) {
            val seed = hash01(i * 4.17f + 2.8f)
            val seed2 = hash01(i * 8.31f + 5.4f)
            val speed = 260f + (i % 5) * 55f
            var y = (seed2 * height + time * speed) % (height + 60f) - 30f
            val x = (seed * (width + 160f) - y * 0.22f) % (width + 160f)
            val sx = if (x < -80f) x + width + 160f else x - 80f
            val len = height * (0.030f + (i % 4) * 0.010f)
            stroke.strokeWidth = height * (0.0019f + (i % 3) * 0.0007f)
            stroke.color = Color.argb((45 + (i % 4) * 18), 190, 226, 255)
            canvas.drawLine(sx, y, sx - len * 0.20f, y + len, stroke)
            if (i % 5 == 0 && y > height * 0.72f) {
                // Splash ring on the lower screen.
                fill.color = Color.argb(50, 210, 235, 255)
                canvas.drawOval(sx - 14f, y - 3f, sx + 14f, y + 4f, fill)
            }
        }
    }

    private fun drawFog(canvas: Canvas, width: Float, height: Float, time: Float, d: Float) {
        fill.style = Paint.Style.FILL
        val bands = (5 * d).toInt().coerceIn(3, 8)
        for (i in 0 until bands) {
            val seed = hash01(i * 3.9f + 1.7f)
            val drift = ((time * (14f + i * 5f) + seed * width) % (width + 320f)) - 160f
            val y = height * (0.42f + i * 0.07f)
            val h = height * (0.055f + seed * 0.045f)
            fill.color = Color.argb(18 + i * 4, 232, 238, 242)
            canvas.drawOval(drift, y, drift + width * (0.42f + seed * 0.2f), y + h, fill)
        }
    }

    private fun drawAsh(canvas: Canvas, width: Float, height: Float, time: Float, d: Float) {
        fill.style = Paint.Style.FILL
        val count = (46 * d).toInt().coerceAtLeast(14)
        for (i in 0 until count) {
            val seed = hash01(i * 5.3f + 2.1f)
            val seed2 = hash01(i * 7.7f + 4.4f)
            val speed = 16f + (i % 5) * 8f
            var y = (seed2 * height + time * speed) % height
            val x = (seed * width + sin(time * 0.8f + i) * width * 0.018f) % width
            val ember = i % 9 == 0
            if (ember) {
                fill.color = Color.argb((150 + 80 * (0.5f + 0.5f * sin(time * 3f + i))).toInt(), 255, 132, 54)
                canvas.drawCircle(x, y, height * 0.0038f, fill)
            } else {
                fill.color = Color.argb((65 + (i % 4) * 22), 170, 160, 156)
                canvas.drawCircle(x, y, height * (0.0018f + (i % 3) * 0.0012f), fill)
            }
        }
    }

    private fun drawNeon(canvas: Canvas, width: Float, height: Float, time: Float, d: Float) {
        // Light rain + drifting neon bokeh streaks.
        drawRain(canvas, width, height, time, d * 0.55f)
        fill.style = Paint.Style.FILL
        val count = (18 * d).toInt().coerceIn(8, 26)
        val colours = intArrayOf(0xFF57D4FF.toInt(), 0xFFFF4FD8.toInt(), 0xFFFFC857.toInt(), 0xFF7CFFB2.toInt())
        for (i in 0 until count) {
            val seed = hash01(i * 6.1f + 3.3f)
            val seed2 = hash01(i * 8.9f + 1.2f)
            val x = ((seed * width + time * (10f + seed2 * 22f)) % (width + 80f)) - 40f
            val y = height * (0.10f + seed2 * 0.62f)
            val r = height * (0.006f + seed * 0.014f)
            fill.color = Color.argb(26 + (i % 3) * 9, Color.red(colours[i % colours.size]), Color.green(colours[i % colours.size]), Color.blue(colours[i % colours.size]))
            canvas.drawCircle(x, y, r * 3.2f, fill)
            fill.color = Color.argb(110, Color.red(colours[i % colours.size]), Color.green(colours[i % colours.size]), Color.blue(colours[i % colours.size]))
            canvas.drawCircle(x, y, r, fill)
        }
    }

    private fun drawPollen(canvas: Canvas, width: Float, height: Float, time: Float, d: Float) {
        fill.style = Paint.Style.FILL
        val count = (34 * d).toInt().coerceAtLeast(10)
        for (layer in 0 until 3) {
            val layerScale = 0.55f + layer * 0.35f
            for (i in 0 until count / 3 + 1) {
                val seed = hash01(i * 3.17f + layer * 9.1f + 1.3f)
                val seed2 = hash01(i * 7.31f + layer * 4.7f + 4.7f)
                val speed = (4f + (i % 4) * 3f) * layerScale
                var x = (seed * width + time * speed) % width
                if (x < 0f) x += width
                var y = (seed2 * height - time * (5f + (i % 3) * 2f)) % height
                if (y < 0f) y += height
                y += sin(time * 0.7f + i + layer) * height * 0.014f
                val pulse = 0.5f + 0.5f * sin(time * 1.4f + i * 1.3f)
                val radius = height * (0.0016f + layer * 0.0012f) + (i % 3) * 0.6f
                fill.color = Color.argb((14 + pulse * 20).toInt(), 255, 246, 200)
                canvas.drawCircle(x, y, radius * 3.2f, fill)
                fill.color = Color.argb((90 + pulse * 90).toInt(), 255, 250, 214)
                canvas.drawCircle(x, y, radius, fill)
            }
        }
    }

    private fun drawDust(canvas: Canvas, width: Float, height: Float, time: Float, d: Float) {
        // Long translucent sheets first, then fine streaks: cheap, convincing heat haze.
        fill.style = Paint.Style.FILL
        val sheets = (5 * d).toInt().coerceIn(3, 8)
        for (i in 0 until sheets) {
            val seed = hash01(i * 5.7f + 3.2f)
            val speed = 18f + i * 7f
            var x = (seed * (width + 300f) + time * speed) % (width + 300f) - 150f
            val y = height * (0.46f + seed * 0.40f)
            val w = width * (0.16f + seed * 0.18f)
            rect.set(x, y, x + w, y + height * (0.006f + seed * 0.006f))
            fill.color = Color.argb((7 + i % 3 * 4), 238, 205, 146)
            canvas.drawRoundRect(rect, height * 0.006f, height * 0.006f, fill)
        }

        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        val count = (22 * d).toInt().coerceAtLeast(7)
        for (i in 0 until count) {
            val seed = hash01(i * 5.13f + 8.1f)
            val seed2 = hash01(i * 2.71f + 1.9f)
            val speed = 26f + (i % 5) * 12f
            var x = (seed * (width + 120f) + time * speed) % (width + 120f)
            x -= 60f
            val y = height * (0.40f + seed2 * 0.54f) + sin(time * 0.8f + i) * height * 0.012f
            stroke.color = Color.argb((14f + (i % 4) * 7f).toInt(), 236, 206, 146)
            stroke.strokeWidth = height * 0.0018f + (i % 3) * 0.7f
            canvas.drawLine(x, y, x + height * (0.05f + (i % 3) * 0.02f), y, stroke)
        }
    }

    private fun drawSnow(canvas: Canvas, width: Float, height: Float, time: Float, d: Float) {
        fill.style = Paint.Style.FILL
        val count = (58 * d).toInt().coerceAtLeast(14)
        for (layer in 0 until 3) {
            val layerScale = 0.55f + layer * 0.55f
            val layerCount = count / 3 + 1
            for (i in 0 until layerCount) {
                val seed = hash01(i * 4.73f + layer * 6.2f + 2.2f)
                val seed2 = hash01(i * 9.41f + layer * 3.3f + 6.3f)
                val speed = (10f + (i % 5) * 7f) * layerScale
                val sway = sin(time * 0.5f + i * 0.7f + layer) * width * (0.006f + layer * 0.004f)
                var x = (seed * width + sway) % width
                if (x < 0f) x += width
                var y = (seed2 * height + time * speed) % height
                if (y < 0f) y += height
                val radius = height * (0.0014f + layer * 0.0014f) + (i % 4) * 0.35f
                fill.color = Color.argb(70 + layer * 40, 255, 255, 255)
                canvas.drawCircle(x, y, radius * 2.2f, fill)
                fill.color = Color.argb(190 + (i % 3) * 20, 255, 255, 255)
                canvas.drawCircle(x, y, radius, fill)
            }
        }
    }

    // ---------------------------------------------------------------- helpers

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private fun hash01(value: Float): Float {
        val h = sin(value * 12.9898f) * 43758.5453f
        return (h - floor(h))
    }
}
