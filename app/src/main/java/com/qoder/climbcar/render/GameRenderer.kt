package com.qoder.climbcar.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.qoder.climbcar.game.Biome
import com.qoder.climbcar.game.CrashCause
import com.qoder.climbcar.game.Decoration
import com.qoder.climbcar.game.DriveMath
import com.qoder.climbcar.game.GameState
import com.qoder.climbcar.game.GameWorld
import com.qoder.climbcar.game.Terrain
import com.qoder.climbcar.game.TrackMark
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Gameplay renderer.  Everything is drawn with Canvas primitives; the only bitmap
 * assets in the project are the launcher icons and the bundled Persian font.
 *
 * v3.1 is fully right-to-left: pause/coins/speed live in the left cluster, the
 * distance board owns the right edge, and every Persian string is drawn with an
 * explicit RLM so mixed numbers and units stay in reading order on any system locale.
 */
class GameRenderer {

    private companion object {
        val CREAM = 0xFFFFF3D6.toInt()
        val GOLD = 0xFFFFC857.toInt()
        val MINT = 0xFF7CFFB2.toInt()
        val CORAL = 0xFFFF7043.toInt()
        val ICE = 0xFFB9D4E4.toInt()
        val INK = 0xFF0B141C.toInt()
        val PANEL = 0x8C0B141C.toInt()
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Fonts.body
        textLocale = Locale.forLanguageTag("fa-IR")
        isSubpixelText = true
    }
    private val textBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Fonts.bold
        textLocale = Locale.forLanguageTag("fa-IR")
        isSubpixelText = true
    }
    private val textMedium = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Fonts.medium
        textLocale = Locale.forLanguageTag("fa-IR")
        isSubpixelText = true
    }
    private val textBlack = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Fonts.black
        textLocale = Locale.forLanguageTag("fa-IR")
        isSubpixelText = true
    }
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cloudShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var cloudShadowShader: RadialGradient? = null
    private var simTime = 0f

    private val terrainPath = Path()
    private val surfacePath = Path()
    private val tempPath = Path()
    private val rect = RectF()

    private val backdrop = Backdrop()
    private val carArtist = CarArtist()

    private var vignetteShader: RadialGradient? = null
    private var vignetteWidth = -1f
    private var vignetteHeight = -1f

    private var overlayShader: LinearGradient? = null
    private var overlayHeight = -1f

    private var terrainShader: LinearGradient? = null
    private var terrainShaderBiome: Biome? = null
    private val terrainMatrix = Matrix()
    private val terrainTop = 0f
    private val terrainBottom = 1f
    private val goalGlow = RadialGradient(
        0f, 0f, 1.55f,
        intArrayOf(0x55FFE29A, 0x22FFE29A, 0x00FFE29A),
        floatArrayOf(0f, 0.52f, 1f),
        Shader.TileMode.CLAMP
    )

    private var cachedLayout: GameLayout? = null
    private var cachedLayoutWidth = -1f
    private var cachedLayoutHeight = -1f

    /** Active graphics preset; GameView updates this when the player changes it. */
    var quality: QualityLevel = QualityLevel.HIGH

    fun draw(
        canvas: Canvas,
        world: GameWorld,
        width: Float,
        height: Float,
        gas: Float,
        brake: Float,
        viewMeters: Float,
        coach: String?,
        notice: String?,
        quality: QualityLevel
    ) {
        ensureFonts()
        this.quality = quality
        val ppm = height / viewMeters
        val viewWidth = width / ppm
        val biome = world.terrain.biome
        val time = world.elapsed
        simTime = time

        backdrop.drawSky(
            canvas, biome, width, height, time, world.cameraX,
            quality.backdropLayers, quality.detailScale
        )

        canvas.save()
        val shakeAmount = world.shake * height * 0.012f
        val shakeX = sin(time * 71f) * shakeAmount
        val shakeY = cos(time * 53f) * shakeAmount * 0.6f
        canvas.translate(-world.cameraX * ppm + shakeX, -world.cameraY * ppm + shakeY)
        canvas.scale(ppm, ppm)

        val left = world.cameraX - 2f
        val right = world.cameraX + viewWidth + 2f
        drawTerrain(canvas, world.terrain, world.cameraY, height / ppm, left, right)
        drawDecorations(canvas, world.terrain, left, right)
        drawTrackMarks(canvas, world.trackMarks, left, right)
        drawGoalFlag(canvas, world, left, right)
        drawDistanceSigns(canvas, world, left, right)
        drawCoins(canvas, world, left, right)
        drawParticles(canvas, world)
        carArtist.draw(
            canvas,
            world.car,
            world.terrain,
            world.profile,
            showShadow = quality.shadows,
            braking = brake > 0.02f,
            detail = quality.detailScale,
            time = time
        )
        drawPopups(canvas, world)

        canvas.restore()

        backdrop.drawColorGrade(canvas, biome, width, height, quality.gradeStrength)
        backdrop.drawWeather(canvas, biome, width, height, time, quality.weatherScale)
        if (quality.extraEffects) drawSpeedLines(canvas, world, width, height)
        drawVignette(canvas, width, height)

        drawHud(canvas, world, width, height, gas, brake)
        drawCoach(canvas, coach, width, height)
        drawNotice(canvas, notice, width, height, time)

        when (world.state) {
            GameState.PAUSED -> drawPauseOverlay(canvas, world, width, height)
            GameState.CRASHED -> drawCrashOverlay(canvas, world, width, height)
            else -> Unit
        }
    }

    private fun ensureFonts() {
        if (text.typeface !== Fonts.body) text.typeface = Fonts.body
        if (textBold.typeface !== Fonts.bold) textBold.typeface = Fonts.bold
        if (textMedium.typeface !== Fonts.medium) textMedium.typeface = Fonts.medium
        if (textBlack.typeface !== Fonts.black) textBlack.typeface = Fonts.black
    }

    // -------------------------------------------------------------- terrain

    private fun drawTerrain(
        canvas: Canvas,
        terrain: Terrain,
        cameraY: Float,
        viewHeight: Float,
        left: Float,
        right: Float
    ) {
        val biome = terrain.biome
        terrainPath.reset()
        surfacePath.reset()

        val bottom = cameraY + viewHeight + 8f
        val step = quality.terrainStep.coerceIn(0.18f, 0.9f)
        var x = left
        var first = true
        while (x <= right) {
            val y = terrain.surfaceY(x)
            if (first) {
                terrainPath.moveTo(x, y)
                surfacePath.moveTo(x, y)
                first = false
            } else {
                terrainPath.lineTo(x, y)
                surfacePath.lineTo(x, y)
            }
            x += step
        }
        terrainPath.lineTo(right, bottom)
        terrainPath.lineTo(left, bottom)
        terrainPath.close()

        if (terrainShader == null || terrainShaderBiome != biome) {
            terrainShader = LinearGradient(
                0f, terrainTop, 0f, terrainBottom,
                intArrayOf(biome.soilTop, biome.soilMid, biome.soilLow),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
            terrainShaderBiome = biome
        }
        terrainMatrix.setScale(1f, bottom - cameraY)
        terrainMatrix.postTranslate(0f, cameraY)
        terrainShader?.setLocalMatrix(terrainMatrix)
        fill.shader = terrainShader
        canvas.drawPath(terrainPath, fill)
        fill.shader = null

        drawStrata(canvas, terrain, left, right, bottom)
        if (quality.detailScale > 0.62f) {
            drawCloudShadows(canvas, terrain, left, right, quality.detailScale)
        }

        // Layered grass / snow edge.
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeJoin = Paint.Join.ROUND
        stroke.color = biome.grassDark
        stroke.strokeWidth = 0.27f
        canvas.drawPath(surfacePath, stroke)
        stroke.color = biome.grass
        stroke.strokeWidth = 0.16f
        canvas.drawPath(surfacePath, stroke)
        stroke.color = biome.grassLight
        stroke.strokeWidth = 0.055f
        canvas.drawPath(surfacePath, stroke)

        if (quality.extraEffects) {
            drawSoilTexture(canvas, terrain, left, right, cameraY, viewHeight)
            drawTerrainDetails(canvas, terrain, left, right, cameraY, viewHeight)
        }
    }

    /**
     * Geological bands under the surface.  Each band hugs the terrain profile, so
     * cutting through a hill reads like a real road cut instead of a flat decal.
     */
    private fun drawStrata(
        canvas: Canvas,
        terrain: Terrain,
        left: Float,
        right: Float,
        bottom: Float
    ) {
        val biome = terrain.biome
        val bands = if (quality.detailScale > 1.05f) 4 else if (quality.detailScale > 0.7f) 3 else 2
        val step = (quality.terrainStep * 3.2f).coerceIn(0.7f, 1.6f)
        canvas.save()
        canvas.clipPath(terrainPath)

        for (band in 0 until bands) {
            val depth = 0.85f + band * 1.55f
            tempPath.reset()
            var x = left
            var first = true
            while (x <= right) {
                val wobble = sin(x * 0.21f + band * 2.1f) * 0.22f +
                    sin(x * 0.07f + band) * 0.35f
                val y = terrain.surfaceY(x) + depth + wobble
                if (first) {
                    tempPath.moveTo(x, y)
                    first = false
                } else {
                    tempPath.lineTo(x, y)
                }
                x += step
            }
            tempPath.lineTo(right, bottom)
            tempPath.lineTo(left, bottom)
            tempPath.close()

            val color = when (biome) {
                Biome.MEADOW -> if (band % 2 == 0) 0xFF5A3F2A.toInt() else 0xFFA9865C.toInt()
                Biome.DESERT -> if (band % 2 == 0) 0xFF8E4F34.toInt() else 0xFFE0B47C.toInt()
                Biome.SNOW -> if (band % 2 == 0) 0xFF5C7186.toInt() else 0xFF8FA9BC.toInt()
            }
            fill.color = withAlpha(color, (26 + band * 7).coerceAtMost(56))
            canvas.drawPath(tempPath, fill)

            // A thin bright seam along the top edge of every band.
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = 0.020f
            stroke.color = withAlpha(Atmosphere.lighten(color, 0.35f), 34)
            canvas.drawPath(tempPath, stroke)
        }
        canvas.restore()
    }

    /** Big soft cloud shadows sliding across the hillside; clipped so they never tint the sky. */
    private fun drawCloudShadows(
        canvas: Canvas,
        terrain: Terrain,
        left: Float,
        right: Float,
        detail: Float
    ) {
        val shader = cloudShadowShader
        if (shader == null) {
            cloudShadowShader = RadialGradient(
                0f, 0f, 1f,
                intArrayOf(0x30000000, 0x18000000, 0x00000000),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val paint = cloudShadowPaint
        paint.shader = cloudShadowShader
        val count = if (detail > 1.1f) 3 else 2
        val span = (right - left).coerceAtLeast(12f)
        canvas.save()
        canvas.clipPath(terrainPath)
        for (i in 0 until count) {
            val t = ((simTime * 0.018f + i * 0.41f) % 1.35f)
            val cx = left - span * 0.2f + t * span
            val cy = terrain.surfaceY(cx) + 2.4f + i * 1.9f
            canvas.save()
            canvas.translate(cx, cy)
            canvas.scale(span * (0.16f + i * 0.03f), 1.15f + i * 0.35f)
            canvas.drawCircle(0f, 0f, 1f, paint)
            canvas.restore()
        }
        canvas.restore()
        paint.shader = null
    }

    /** Small stones, roots and colour specks so the soil is not a flat gradient. */
    private fun drawSoilTexture(
        canvas: Canvas,
        terrain: Terrain,
        left: Float,
        right: Float,
        cameraY: Float,
        viewHeight: Float
    ) {
        val biome = terrain.biome
        val top = cameraY - 0.5f
        val bottom = cameraY + viewHeight + 0.5f
        val step = if (quality.detailScale > 1.1f) 1.15f else 1.75f
        var x = floor(left / step) * step
        while (x < right) {
            val h = hash01(x * 5.13f + 2.7f)
            val h2 = hash01(x * 2.17f + 9.4f)

            // Shallow grit right under the grass line.
            if (h > 0.30f) {
                val depth = 0.20f + h * 0.58f
                val y = terrain.surfaceY(x) + depth
                if (y in top..bottom) {
                    val size = (0.018f + h * 0.040f) * (0.8f + quality.detailScale * 0.25f)
                    fill.color = if (biome == Biome.SNOW) {
                        withAlpha(0xFFE7F1F8.toInt(), (60 + h * 80).toInt())
                    } else {
                        withAlpha(biome.grassDark, (45 + h * 90).toInt())
                    }
                    canvas.drawOval(x - size, y - size * 0.55f, x + size, y + size * 0.45f, fill)
                    fill.color = withAlpha(0xFFFFFFFF.toInt(), (20 + h * 22).toInt())
                    canvas.drawOval(x - size * 0.7f, y - size * 0.45f, x + size * 0.1f, y - size * 0.15f, fill)
                }
            }

            // Deeper, larger stones with a lit top face.
            if (h2 > 0.52f) {
                val depth = 0.95f + h2 * 2.4f
                val y = terrain.surfaceY(x) + depth
                if (y in top..bottom) {
                    val size = (0.055f + h2 * 0.105f) * (0.75f + quality.propScale * 0.35f)
                    fill.color = when (biome) {
                        Biome.MEADOW -> 0xFF6B5A47.toInt()
                        Biome.DESERT -> 0xFFB08050.toInt()
                        Biome.SNOW -> 0xFF7A8B9B.toInt()
                    }
                    fill.alpha = (90 + h2 * 70).toInt().coerceAtMost(190)
                    canvas.drawOval(x - size, y - size * 0.62f, x + size, y + size * 0.5f, fill)
                    fill.color = when (biome) {
                        Biome.MEADOW -> 0xFF9A8871.toInt()
                        Biome.DESERT -> 0xFFD8B183.toInt()
                        Biome.SNOW -> 0xFFB6C6D3.toInt()
                    }
                    canvas.drawOval(
                        x - size * 0.62f, y - size * 0.60f,
                        x + size * 0.28f, y - size * 0.10f,
                        fill
                    )
                    fill.alpha = 255
                }
            }

            x += step
        }

        when (biome) {
            Biome.MEADOW -> {
                // Thin roots reaching down from the turf.
                var rootX = floor(left / 5.3f) * 5.3f
                while (rootX < right) {
                    val seed = hash01(rootX * 3.31f + 1.7f)
                    if (seed > 0.45f) {
                        val ground = terrain.surfaceY(rootX)
                        stroke.style = Paint.Style.STROKE
                        stroke.strokeCap = Paint.Cap.ROUND
                        stroke.strokeWidth = 0.018f
                        stroke.color = withAlpha(0xFF3A2A1D.toInt(), (70 + seed * 50).toInt())
                        tempPath.reset()
                        tempPath.moveTo(rootX, ground)
                        tempPath.lineTo(rootX - 0.10f * seed, ground + 0.35f + seed * 0.4f)
                        tempPath.lineTo(rootX + 0.06f, ground + 0.72f + seed * 0.5f)
                        canvas.drawPath(tempPath, stroke)
                        canvas.drawLine(
                            rootX - 0.04f, ground + 0.36f,
                            rootX + 0.14f * seed, ground + 0.48f,
                            stroke
                        )
                    }
                    rootX += 5.3f
                }
            }

            Biome.DESERT -> {
                // Sun-baked cracks and the odd bleached bone.
                var crackX = floor(left / 4.1f) * 4.1f
                while (crackX < right) {
                    val seed = hash01(crackX * 7.7f + 4.1f)
                    if (seed > 0.52f) {
                        val ground = terrain.surfaceY(crackX)
                        stroke.style = Paint.Style.STROKE
                        stroke.strokeWidth = 0.020f
                        stroke.color = withAlpha(0xFF6B4326.toInt(), (60 + seed * 55).toInt())
                        tempPath.reset()
                        tempPath.moveTo(crackX, ground + 0.06f)
                        tempPath.lineTo(crackX + 0.12f, ground + 0.18f)
                        tempPath.lineTo(crackX - 0.03f, ground + 0.29f)
                        tempPath.lineTo(crackX + 0.10f, ground + 0.43f)
                        canvas.drawPath(tempPath, stroke)
                        canvas.drawLine(crackX + 0.12f, ground + 0.18f, crackX + 0.24f, ground + 0.22f, stroke)
                    }
                    if (seed > 0.90f) {
                        val ground = terrain.surfaceY(crackX + 1.2f)
                        fill.color = 0x66E8DCC0
                        canvas.drawCircle(crackX + 1.05f, ground + 0.10f, 0.040f, fill)
                        canvas.drawCircle(crackX + 1.32f, ground + 0.10f, 0.040f, fill)
                        stroke.style = Paint.Style.STROKE
                        stroke.strokeWidth = 0.030f
                        stroke.color = 0x66E8DCC0
                        canvas.drawLine(crackX + 1.05f, ground + 0.10f, crackX + 1.32f, ground + 0.10f, stroke)
                    }
                    crackX += 4.1f
                }
            }

            Biome.SNOW -> {
                // Ice crystals catching the low sun.
                var sparkleX = floor(left / 1.55f) * 1.55f
                while (sparkleX < right) {
                    val h = hash01(sparkleX * 2.31f + 6.1f)
                    if (h > 0.55f) {
                        val y = terrain.surfaceY(sparkleX)
                        fill.color = 0xCCFFFFFF.toInt()
                        canvas.drawCircle(sparkleX, y - 0.02f, 0.014f + h * 0.020f, fill)
                        if (quality.detailScale > 1.0f) {
                            stroke.style = Paint.Style.STROKE
                            stroke.strokeWidth = 0.010f
                            stroke.color = 0x88FFFFFF.toInt()
                            canvas.drawLine(sparkleX - 0.03f, y - 0.02f, sparkleX + 0.03f, y - 0.02f, stroke)
                            canvas.drawLine(sparkleX, y - 0.05f, sparkleX, y + 0.01f, stroke)
                        }
                    }
                    sparkleX += 1.55f
                }
            }
        }
    }

    private fun drawTerrainDetails(
        canvas: Canvas,
        terrain: Terrain,
        left: Float,
        right: Float,
        cameraY: Float,
        viewHeight: Float
    ) {
        val biome = terrain.biome
        val top = cameraY
        val bottom = cameraY + viewHeight
        val d = quality.detailScale

        // Dense grass tufts / dry stubble along the surface.
        var x = floor(left / 0.9f) * 0.9f
        while (x < right) {
            val surface = terrain.surfaceY(x)
            if (surface in top - 1f..bottom + 1f) {
                val h = hash01(x * 1.71f + 3.3f)
                if (h > 0.34f) {
                    stroke.style = Paint.Style.STROKE
                    stroke.strokeCap = Paint.Cap.ROUND
                    stroke.strokeWidth = 0.018f + h * 0.010f
                    val blades = if (d > 1.05f) 4 else 3
                    for (i in 0 until blades) {
                        val offset = (i - (blades - 1) * 0.5f) * 0.035f
                        val tall = 0.10f + h * 0.16f + (i % 2) * 0.045f
                        val lean = (i - 1.5f) * 0.035f + (h - 0.5f) * 0.02f
                        stroke.color = when (biome) {
                            Biome.SNOW -> withAlpha(0xFF6F8A99.toInt(), (90 + h * 60).toInt())
                            Biome.DESERT -> withAlpha(0xFF9A7442.toInt(), (80 + h * 70).toInt())
                            else -> withAlpha(
                                if (i % 2 == 0) biome.grassDark else biome.grass,
                                (120 + h * 90).toInt()
                            )
                        }
                        canvas.drawLine(
                            x + offset, surface - 0.01f,
                            x + offset + lean, surface - tall,
                            stroke
                        )
                    }
                }

                // Meadow flowers; sparse, deterministic and cheap.
                if (biome == Biome.MEADOW && h > 0.86f && d > 0.7f) {
                    val flowerY = surface - 0.18f - h * 0.10f
                    stroke.strokeWidth = 0.014f
                    stroke.color = 0xFF46702A.toInt()
                    canvas.drawLine(x + 0.02f, surface, x + 0.02f, flowerY, stroke)
                    val petal = 0.030f + h * 0.018f
                    val hue = (h * 7f).toInt() % 3
                    fill.color = when (hue) {
                        0 -> 0xFFFFF4D4.toInt()
                        1 -> 0xFFFFC857.toInt()
                        else -> 0xFFFF9EBB.toInt()
                    }
                    for (p in 0 until 5) {
                        val a = p * (2.0 * PI / 5).toFloat() + h
                        canvas.drawCircle(
                            x + 0.02f + cos(a) * petal,
                            flowerY + sin(a) * petal * 0.7f,
                            petal * 0.62f,
                            fill
                        )
                    }
                    fill.color = 0xFFFFE08A.toInt()
                    canvas.drawCircle(x + 0.02f, flowerY, petal * 0.45f, fill)
                }
            }
            x += 0.9f
        }

        // Embedded rocks, now with a shaded base and a lit crown.
        var rockX = floor(left / 4.6f) * 4.6f
        while (rockX < right) {
            val h = hash01(rockX * 3.17f + 9.2f)
            if (h > 0.46f) {
                val surface = terrain.surfaceY(rockX)
                val size = (0.09f + h * 0.20f) * (0.85f + quality.propScale * 0.20f)
                fill.shader = null
                fill.color = withAlpha(0x33000000, 120)
                canvas.drawOval(
                    rockX - size * 1.1f, surface + size * 0.18f,
                    rockX + size * 1.1f, surface + size * 0.55f,
                    fill
                )
                fill.color = when (biome) {
                    Biome.SNOW -> 0xFF8D9EAB.toInt()
                    Biome.DESERT -> 0xFF9C6E48.toInt()
                    else -> 0xFF7C7064.toInt()
                }
                canvas.drawOval(
                    rockX - size, surface - size * 0.62f,
                    rockX + size, surface + size * 0.40f,
                    fill
                )
                fill.color = when (biome) {
                    Biome.SNOW -> 0xFFD7E2EA.toInt()
                    Biome.DESERT -> 0xFFCFA175.toInt()
                    else -> 0xFFA2947F.toInt()
                }
                canvas.drawOval(
                    rockX - size * 0.62f, surface - size * 0.58f,
                    rockX + size * 0.32f, surface - size * 0.12f,
                    fill
                )
                if (biome == Biome.SNOW) {
                    fill.color = 0xE8FFFFFF.toInt()
                    canvas.drawOval(
                        rockX - size * 0.80f, surface - size * 0.68f,
                        rockX + size * 0.55f, surface - size * 0.36f,
                        fill
                    )
                }
                if (biome == Biome.MEADOW && d > 0.9f) {
                    fill.color = 0x884E7A2E.toInt()
                    canvas.drawCircle(rockX + size * 0.35f, surface - size * 0.10f, size * 0.16f, fill)
                    canvas.drawCircle(rockX + size * 0.55f, surface - size * 0.02f, size * 0.10f, fill)
                }
            }
            rockX += 4.6f
        }

        // Desert scrub: a few dry twigs between the cacti.
        if (biome == Biome.DESERT) {
            var scrubX = floor(left / 7.4f) * 7.4f
            while (scrubX < right) {
                val h = hash01(scrubX * 2.9f + 5.5f)
                if (h > 0.50f) {
                    val ground = terrain.surfaceY(scrubX)
                    stroke.style = Paint.Style.STROKE
                    stroke.strokeCap = Paint.Cap.ROUND
                    stroke.strokeWidth = 0.022f
                    stroke.color = withAlpha(0xFF8A6A3A.toInt(), (120 + h * 80).toInt())
                    for (i in 0 until 4) {
                        val a = -2.4f + i * 0.55f + h
                        canvas.drawLine(
                            scrubX, ground,
                            scrubX + cos(a) * 0.24f, ground + sin(a) * 0.20f - 0.05f,
                            stroke
                        )
                    }
                }
                scrubX += 7.4f
            }
        }
    }

    private fun drawDecorations(canvas: Canvas, terrain: Terrain, left: Float, right: Float) {
        val biome = terrain.biome
        val propScale = quality.propScale

        // Big silhouettes first.
        var grid = floor(left / 12f) * 12f
        while (grid < right) {
            val x = grid + hash01(grid * 0.37f + 1.9f) * 6.5f
            val h = hash01(grid * 1.13f + 4.2f)
            if (x in left..right && x > 24f && h > 0.28f) {
                drawDecoration(
                    canvas, biome, terrain.surfaceY(x), x,
                    (0.70f + h * 0.55f) * propScale, h
                )
            }
            grid += 12f
        }

        // Low bushes and grass clumps fill the space between the big props.
        if (propScale > 0.7f) {
            var bushGrid = floor(left / 5.6f) * 5.6f
            while (bushGrid < right) {
                val x = bushGrid + hash01(bushGrid * 0.71f + 8.1f) * 3.4f
                val h = hash01(bushGrid * 1.91f + 2.6f)
                if (x in left..right && x > 22f && h > 0.42f) {
                    drawBush(canvas, biome, terrain.surfaceY(x), x, (0.42f + h * 0.34f) * propScale, h)
                }
                bushGrid += 5.6f
            }
        }
    }

    private fun drawBush(
        canvas: Canvas,
        biome: Biome,
        ground: Float,
        x: Float,
        scale: Float,
        seed: Float
    ) {
        fill.shader = null
        fill.color = withAlpha(0x22000000, 150)
        canvas.drawOval(
            x - 0.34f * scale, ground - 0.03f,
            x + 0.34f * scale, ground + 0.13f,
            fill
        )
        val base = when (biome) {
            Biome.SNOW -> 0xFF6B8494.toInt()
            Biome.DESERT -> 0xFF8A6A3A.toInt()
            else -> biome.grassDark
        }
        fill.color = base
        canvas.drawCircle(x - 0.16f * scale, ground - 0.14f * scale, 0.17f * scale, fill)
        canvas.drawCircle(x + 0.14f * scale, ground - 0.12f * scale, 0.15f * scale, fill)
        canvas.drawCircle(x, ground - 0.24f * scale, 0.19f * scale, fill)
        fill.color = withAlpha(Atmosphere.lighten(base, 0.28f), 0xCC)
        canvas.drawCircle(x - 0.06f * scale, ground - 0.30f * scale, 0.11f * scale, fill)
        if (biome == Biome.SNOW) {
            fill.color = 0xE8FFFFFF.toInt()
            canvas.drawOval(
                x - 0.24f * scale, ground - 0.36f * scale,
                x + 0.20f * scale, ground - 0.24f * scale,
                fill
            )
        } else if (biome == Biome.MEADOW && seed > 0.72f) {
            fill.color = if (seed > 0.86f) 0xFFFF9EBB.toInt() else 0xFFFFE08A.toInt()
            canvas.drawCircle(x + 0.08f * scale, ground - 0.34f * scale, 0.028f * scale, fill)
            canvas.drawCircle(x - 0.13f * scale, ground - 0.26f * scale, 0.024f * scale, fill)
        }
    }

    private fun drawDecoration(
        canvas: Canvas,
        biome: Biome,
        ground: Float,
        x: Float,
        scale: Float,
        seed: Float
    ) {
        val d = quality.detailScale
        fill.shader = null
        fill.color = withAlpha(0x2A000000, 160)
        canvas.drawOval(
            x - 0.55f * scale, ground - 0.04f,
            x + 0.55f * scale, ground + 0.17f * scale,
            fill
        )

        when (biome.decoration) {
            Decoration.TREE -> {
                // Trunk with bark shading and roots.
                stroke.style = Paint.Style.STROKE
                stroke.strokeCap = Paint.Cap.ROUND
                stroke.strokeWidth = 0.085f * scale
                stroke.color = 0xFF5C3D26.toInt()
                canvas.drawLine(x, ground, x + 0.03f, ground - 0.80f * scale, stroke)
                stroke.strokeWidth = 0.032f * scale
                stroke.color = 0xFF8A6240.toInt()
                canvas.drawLine(x + 0.015f, ground - 0.06f, x + 0.045f, ground - 0.68f * scale, stroke)
                stroke.strokeWidth = 0.026f * scale
                stroke.color = 0xFF6B4A2F.toInt()
                canvas.drawLine(x, ground - 0.02f, x - 0.16f * scale, ground + 0.03f, stroke)
                canvas.drawLine(x, ground - 0.02f, x + 0.17f * scale, ground + 0.02f, stroke)
                if (d > 0.8f) {
                    stroke.strokeWidth = 0.020f * scale
                    stroke.color = 0xFF4A3020.toInt()
                    canvas.drawLine(x + 0.01f, ground - 0.20f * scale, x + 0.02f, ground - 0.55f * scale, stroke)
                }

                val sway = sin(simTime * 0.8f + x * 0.1f) * 0.012f * scale
                fill.color = withAlpha(biome.grassDark, 0xEE)
                canvas.drawCircle(x - 0.36f * scale + sway, ground - 0.70f * scale, 0.31f * scale, fill)
                canvas.drawCircle(x + 0.34f * scale + sway, ground - 0.74f * scale, 0.33f * scale, fill)
                canvas.drawCircle(x + sway, ground - 0.92f * scale, 0.40f * scale, fill)
                fill.color = withAlpha(biome.grass, 0xDD)
                canvas.drawCircle(x - 0.24f * scale + sway, ground - 0.86f * scale, 0.25f * scale, fill)
                canvas.drawCircle(x + 0.26f * scale + sway, ground - 0.88f * scale, 0.24f * scale, fill)
                fill.color = withAlpha(biome.grassLight, 0xCC)
                canvas.drawCircle(x - 0.10f * scale + sway, ground - 1.00f * scale, 0.20f * scale, fill)
                canvas.drawCircle(x + 0.12f * scale + sway, ground - 0.96f * scale, 0.14f * scale, fill)
                if (d > 1.0f && seed > 0.55f) {
                    // A couple of bright apples / buds in the canopy.
                    fill.color = 0xFFE4572E.toInt()
                    canvas.drawCircle(x + 0.20f * scale, ground - 0.78f * scale, 0.038f * scale, fill)
                    canvas.drawCircle(x - 0.18f * scale, ground - 0.92f * scale, 0.033f * scale, fill)
                }
            }

            Decoration.CACTUS -> {
                val cactusBase = if (biome == Biome.SNOW) 0xFF597A5A.toInt() else 0xFF6F9A4E.toInt()
                val cactusLight = Atmosphere.lighten(cactusBase, 0.22f)
                fill.color = cactusBase
                rect.set(x - 0.115f * scale, ground - 1.18f * scale, x + 0.115f * scale, ground)
                canvas.drawRoundRect(rect, 0.11f * scale, 0.11f * scale, fill)

                // Arms.
                rect.set(x - 0.44f * scale, ground - 0.86f * scale, x - 0.26f * scale, ground - 0.56f * scale)
                canvas.drawRoundRect(rect, 0.075f * scale, 0.075f * scale, fill)
                rect.set(x - 0.44f * scale, ground - 0.98f * scale, x - 0.32f * scale, ground - 0.68f * scale)
                canvas.drawRoundRect(rect, 0.065f * scale, 0.065f * scale, fill)
                rect.set(x + 0.26f * scale, ground - 0.76f * scale, x + 0.44f * scale, ground - 0.50f * scale)
                canvas.drawRoundRect(rect, 0.075f * scale, 0.075f * scale, fill)
                rect.set(x + 0.31f * scale, ground - 0.90f * scale, x + 0.43f * scale, ground - 0.62f * scale)
                canvas.drawRoundRect(rect, 0.065f * scale, 0.065f * scale, fill)

                fill.color = cactusLight
                rect.set(x - 0.055f * scale, ground - 1.14f * scale, x + 0.035f * scale, ground - 0.08f * scale)
                canvas.drawRoundRect(rect, 0.040f * scale, 0.040f * scale, fill)

                if (d > 0.8f) {
                    stroke.style = Paint.Style.STROKE
                    stroke.strokeWidth = 0.012f * scale
                    stroke.color = 0x665A7A3C
                    canvas.drawLine(x - 0.03f * scale, ground - 1.10f * scale, x - 0.03f * scale, ground - 0.10f * scale, stroke)
                    canvas.drawLine(x + 0.05f * scale, ground - 1.08f * scale, x + 0.05f * scale, ground - 0.12f * scale, stroke)
                }
                if (d > 1.0f) {
                    fill.color = 0xAAE8D8A0.toInt()
                    var spineY = ground - 1.10f * scale
                    while (spineY < ground - 0.10f * scale) {
                        canvas.drawCircle(x - 0.105f * scale, spineY, 0.010f * scale, fill)
                        canvas.drawCircle(x + 0.105f * scale, spineY + 0.045f * scale, 0.010f * scale, fill)
                        spineY += 0.14f * scale
                    }
                    fill.color = 0xFFE4572E.toInt()
                    canvas.drawCircle(x, ground - 1.20f * scale, 0.055f * scale, fill)
                    fill.color = 0xFFFFC857.toInt()
                    canvas.drawCircle(x, ground - 1.20f * scale, 0.026f * scale, fill)
                }
            }

            Decoration.PINE -> {
                stroke.style = Paint.Style.STROKE
                stroke.strokeCap = Paint.Cap.ROUND
                stroke.strokeWidth = 0.075f * scale
                stroke.color = 0xFF5C3D26.toInt()
                canvas.drawLine(x, ground, x, ground - 0.62f * scale, stroke)
                stroke.strokeWidth = 0.020f * scale
                stroke.color = 0xFF2F4A36.toInt()
                canvas.drawLine(x + 0.02f * scale, ground - 0.10f * scale, x + 0.02f * scale, ground - 0.56f * scale, stroke)

                for (layer in 0 until 4) {
                    val yBase = ground - 0.40f * scale - layer * 0.30f * scale
                    val half = (0.54f - layer * 0.10f) * scale
                    fill.color = if (layer % 2 == 0) 0xFF2C5138.toInt() else 0xFF386246.toInt()
                    tempPath.reset()
                    tempPath.moveTo(x - half, yBase)
                    tempPath.lineTo(x + half, yBase)
                    tempPath.lineTo(x + 0.04f * scale, yBase - 0.52f * scale)
                    tempPath.close()
                    canvas.drawPath(tempPath, fill)

                    if (biome == Biome.SNOW) {
                        fill.color = 0xF2FFFFFF.toInt()
                        tempPath.reset()
                        tempPath.moveTo(x - half * 0.90f, yBase + 0.020f * scale)
                        tempPath.quadTo(x, yBase - 0.10f * scale, x + half * 0.90f, yBase + 0.020f * scale)
                        tempPath.lineTo(x + half * 0.56f, yBase - 0.10f * scale)
                        tempPath.quadTo(x, yBase - 0.22f * scale, x - half * 0.56f, yBase - 0.10f * scale)
                        tempPath.close()
                        canvas.drawPath(tempPath, fill)
                    }
                }
                if (d > 0.9f) {
                    fill.color = 0xFF7FB56A.toInt()
                    canvas.drawCircle(x - 0.22f * scale, ground - 0.86f * scale, 0.035f * scale, fill)
                    canvas.drawCircle(x + 0.18f * scale, ground - 1.02f * scale, 0.030f * scale, fill)
                }
            }
        }
    }

    private fun drawTrackMarks(
        canvas: Canvas,
        marks: List<TrackMark>,
        left: Float,
        right: Float
    ) {
        if (marks.isEmpty()) return
        val detail = quality.detailScale
        for (mark in marks) {
            if (mark.x < left - 1f || mark.x > right + 1f) continue
            val fade = (mark.life / 3f).coerceIn(0f, 1f)
            val alpha = (mark.strength * fade * 74f).toInt().coerceIn(0, 74)
            if (alpha <= 1) continue
            canvas.save()
            canvas.translate(mark.x, mark.y + 0.012f)
            canvas.rotate(atan(mark.slope) * 180f / PI.toFloat())
            stroke.style = Paint.Style.STROKE
            stroke.strokeCap = Paint.Cap.ROUND
            stroke.strokeWidth = 0.095f
            stroke.color = Color.argb(alpha, 28, 20, 13)
            canvas.drawLine(-0.17f, 0f, 0.17f, 0f, stroke)
            if (detail > 0.9f) {
                stroke.strokeWidth = 0.028f
                stroke.color = Color.argb((alpha * 0.55f).toInt(), 72, 58, 42)
                canvas.drawLine(-0.15f, 0f, 0.15f, 0f, stroke)
            }
            canvas.restore()
        }
    }

    private fun drawGoalFlag(canvas: Canvas, world: GameWorld, left: Float, right: Float) {
        val x = world.goalDistance
        if (x < left - 2f || x > right + 2f) return
        val ground = world.terrain.surfaceY(x)
        val top = ground - 2.75f
        val time = world.elapsed
        val reached = world.goalReached

        canvas.save()
        canvas.translate(x, top)
        fill.shader = goalGlow
        val glowScale = 1f + sin(time * 2.2f) * 0.06f
        canvas.drawCircle(0f, -0.3f, 1.55f * glowScale, fill)
        fill.shader = null

        // Beacon rings.
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 0.03f
        stroke.color = withAlpha(if (reached) MINT else GOLD, 0x55)
        val ring = 0.42f + (time * 0.55f) % 0.55f
        canvas.drawCircle(0f, -0.3f, ring, stroke)
        canvas.restore()

        // Base rocks and a worn patch of ground.
        fill.shader = null
        fill.color = 0x33000000
        canvas.drawOval(x - 0.42f, ground - 0.02f, x + 0.42f, ground + 0.16f, fill)
        fill.color = 0xFF8A7A66.toInt()
        canvas.drawOval(x - 0.26f, ground - 0.10f, x - 0.05f, ground + 0.06f, fill)
        fill.color = 0xFFA89880.toInt()
        canvas.drawOval(x + 0.04f, ground - 0.08f, x + 0.24f, ground + 0.05f, fill)
        fill.color = 0xFF6E6252.toInt()
        canvas.drawOval(x - 0.16f, ground - 0.14f, x + 0.02f, ground - 0.01f, fill)

        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeWidth = 0.085f
        stroke.color = 0xFF3E3023.toInt()
        canvas.drawLine(x, ground, x, top, stroke)
        stroke.strokeWidth = 0.045f
        stroke.color = 0xFF8A7154.toInt()
        canvas.drawLine(x - 0.012f, ground, x - 0.012f, top, stroke)
        stroke.strokeWidth = 0.012f
        stroke.color = 0x66FFFFFF
        canvas.drawLine(x - 0.024f, ground - 0.10f, x - 0.024f, top + 0.10f, stroke)

        fill.color = if (reached) MINT else GOLD
        canvas.drawCircle(x, top - 0.06f, 0.105f, fill)
        fill.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(x - 0.028f, top - 0.088f, 0.030f, fill)

        // Halyard.
        stroke.strokeWidth = 0.010f
        stroke.color = 0xAA2A2018.toInt()
        canvas.drawLine(x + 0.012f, top + 0.06f, x + 0.012f, top + 0.47f, stroke)

        // Waving checkerboard.
        val flagLeft = x + 0.02f
        val flagTop = top + 0.06f
        val cell = 0.21f
        for (row in 0 until 2) {
            for (col in 0 until 4) {
                val wave = sin(time * 4.2f + col * 0.72f) * 0.035f +
                    sin(time * 2.1f + row * 1.4f) * 0.012f
                fill.color = if ((row + col) % 2 == 0) 0xFFF5F0E6.toInt() else 0xFF1B2430.toInt()
                rect.set(
                    flagLeft + col * cell,
                    flagTop + row * cell + wave,
                    flagLeft + (col + 1) * cell,
                    flagTop + (row + 1) * cell + wave
                )
                canvas.drawRect(rect, fill)
                if (quality.detailScale > 0.9f) {
                    fill.color = if ((row + col) % 2 == 0) 0x22000000 else 0x22FFFFFF
                    rect.set(
                        flagLeft + col * cell,
                        flagTop + (row + 1) * cell + wave - 0.025f,
                        flagLeft + (col + 1) * cell,
                        flagTop + (row + 1) * cell + wave
                    )
                    canvas.drawRect(rect, fill)
                }
            }
        }
        stroke.strokeWidth = 0.025f
        stroke.color = 0x99000000.toInt()
        canvas.drawRect(flagLeft, flagTop, flagLeft + cell * 4f, flagTop + cell * 2f, stroke)

        val boardLeft = x - 0.52f
        val boardTop = top - 0.48f
        val boardRight = x + 0.52f
        val boardBottom = top - 0.10f
        rect.set(boardLeft, boardTop, boardRight, boardBottom)
        fill.color = if (reached) 0xFFE8FFF3.toInt() else 0xFFF4E4C1.toInt()
        canvas.drawRoundRect(rect, 0.08f, 0.08f, fill)
        stroke.strokeWidth = 0.025f
        stroke.color = if (reached) 0xFF2BB673.toInt() else 0xFF8A6848.toInt()
        canvas.drawRoundRect(rect, 0.08f, 0.08f, stroke)
        textBold.color = if (reached) 0xFF127A4C.toInt() else 0xFF4A3524.toInt()
        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = 0.21f
        canvas.drawText(Fa.text(if (reached) "زدیش!" else "هدف"), x, top - 0.20f, textBold)
    }

    private fun drawDistanceSigns(canvas: Canvas, world: GameWorld, left: Float, right: Float) {
        var marker = ceil(left / 100f) * 100f
        while (marker < right) {
            if (marker >= 100f) {
                drawSign(canvas, marker, world.terrain, world.elapsed)
            }
            marker += 100f
        }
    }

    private fun drawSign(canvas: Canvas, meters: Float, terrain: Terrain, time: Float) {
        val ground = terrain.surfaceY(meters)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 0.055f
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.color = 0xFF6B4A2F.toInt()
        canvas.drawLine(meters, ground, meters, ground - 1.55f, stroke)

        val sway = sin(time * 2.4f + meters * 0.02f) * 0.012f
        rect.set(meters - 0.70f, ground - 2.08f + sway, meters + 0.70f, ground - 1.45f + sway)
        fill.shader = null
        fill.color = 0xFFF4E4C1.toInt()
        canvas.drawRoundRect(rect, 0.10f, 0.10f, fill)
        stroke.strokeWidth = 0.035f
        stroke.color = 0xFF8A6848.toInt()
        canvas.drawRoundRect(rect, 0.10f, 0.10f, stroke)

        if (quality.detailScale > 0.7f) {
            stroke.strokeWidth = 0.014f
            stroke.color = 0x558A6848
            canvas.drawLine(meters - 0.60f, ground - 1.98f + sway, meters + 0.60f, ground - 1.98f + sway, stroke)
            canvas.drawLine(meters - 0.60f, ground - 1.54f + sway, meters + 0.60f, ground - 1.54f + sway, stroke)
            fill.color = 0xFF6E5842.toInt()
            canvas.drawCircle(meters - 0.58f, ground - 1.93f + sway, 0.028f, fill)
            canvas.drawCircle(meters + 0.58f, ground - 1.93f + sway, 0.028f, fill)
            canvas.drawCircle(meters - 0.58f, ground - 1.59f + sway, 0.028f, fill)
            canvas.drawCircle(meters + 0.58f, ground - 1.59f + sway, 0.028f, fill)
        }

        textBold.color = 0xFF4A3524.toInt()
        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = 0.28f
        canvas.drawText(Fa.text("${meters.toInt()} متر"), meters, ground - 1.65f + sway, textBold)

        fill.color = 0xFFFF7043.toInt()
        tempPath.reset()
        tempPath.moveTo(meters, ground - 2.10f + sway)
        tempPath.lineTo(meters + 0.34f, ground - 2.00f + sway)
        tempPath.lineTo(meters, ground - 1.90f + sway)
        tempPath.close()
        canvas.drawPath(tempPath, fill)
    }

    // ---------------------------------------------------------------- coins

    private fun drawCoins(canvas: Canvas, world: GameWorld, left: Float, right: Float) {
        val time = world.elapsed
        val d = quality.detailScale
        for (coin in world.coins) {
            if (coin.collected || coin.x < left - 1f || coin.x > right + 1f) continue
            val phase = coin.phase * 6.2831855f
            val bob = sin(time * 3f + phase) * 0.07f
            val cx = coin.x
            val cy = coin.y + bob
            val spin = 0.30f + 0.70f * abs(cos(time * 3.4f + phase))

            // Soft ground pool keeps the floating coin anchored to the track.
            if (d > 0.65f) {
                val ground = world.terrain.surfaceY(coin.x)
                if (ground - cy < 4.2f) {
                    fill.color = 0x22FFC857
                    canvas.drawOval(cx - 0.34f, ground - 0.035f, cx + 0.34f, ground + 0.07f, fill)
                }
            }

            fill.shader = null
            fill.color = 0x24FFC857
            canvas.drawCircle(cx, cy, 0.52f, fill)
            fill.color = 0x38FFE29A
            canvas.drawCircle(cx, cy, 0.38f, fill)

            // Rim.
            fill.color = 0xFFD89A24.toInt()
            rect.set(cx - 0.285f * spin, cy - 0.285f, cx + 0.285f * spin, cy + 0.285f)
            canvas.drawOval(rect, fill)
            fill.color = 0xFFFFC857.toInt()
            rect.set(cx - 0.255f * spin, cy - 0.255f, cx + 0.255f * spin, cy + 0.255f)
            canvas.drawOval(rect, fill)

            fill.color = 0xFFFFE29A.toInt()
            rect.set(cx - 0.185f * spin, cy - 0.185f, cx + 0.185f * spin, cy + 0.185f)
            canvas.drawOval(rect, fill)

            if (spin > 0.45f) {
                stroke.style = Paint.Style.STROKE
                stroke.strokeWidth = 0.030f
                stroke.color = 0xFFE0A030.toInt()
                rect.set(cx - 0.115f * spin, cy - 0.115f, cx + 0.115f * spin, cy + 0.115f)
                canvas.drawOval(rect, stroke)

                // Embossed star.
                fill.color = 0xFFD89A24.toInt()
                val starR = 0.085f * spin
                tempPath.reset()
                for (i in 0 until 10) {
                    val a = -PI.toFloat() / 2f + i * (PI.toFloat() / 5f)
                    val r = if (i % 2 == 0) starR else starR * 0.45f
                    val px = cx + cos(a) * r
                    val py = cy + sin(a) * r
                    if (i == 0) tempPath.moveTo(px, py) else tempPath.lineTo(px, py)
                }
                tempPath.close()
                canvas.drawPath(tempPath, fill)
            }

            if (d > 0.9f && spin > 0.6f) {
                // Four-point glint sweeping around the rim.
                val a = time * 2.1f + phase
                val gx = cx + cos(a) * 0.34f
                val gy = cy + sin(a) * 0.30f
                stroke.style = Paint.Style.STROKE
                stroke.strokeWidth = 0.016f
                stroke.color = 0xF2FFFFFF.toInt()
                canvas.drawLine(gx - 0.075f, gy, gx + 0.075f, gy, stroke)
                canvas.drawLine(gx, gy - 0.075f, gx, gy + 0.075f, stroke)
                fill.color = 0xFFFFFFFF.toInt()
                canvas.drawCircle(gx, gy, 0.018f, fill)
            }
        }
    }

    // ------------------------------------------------------------ particles

    private fun drawParticles(canvas: Canvas, world: GameWorld) {
        val dust = when (world.terrain.biome) {
            Biome.MEADOW -> 0xFFC9A77A.toInt()
            Biome.DESERT -> 0xFFD9B37A.toInt()
            Biome.SNOW -> 0xFFE8F4FF.toInt()
        }
        val detail = quality.detailScale
        for (particle in world.particles) {
            val alpha = (particle.life / particle.maxLife).coerceIn(0f, 1f)
            when (particle.kind) {
                GameWorld.KIND_SMOKE -> {
                    particlePaint.color = Color.argb((alpha * 46).toInt(), 96, 96, 104)
                    canvas.drawCircle(particle.x, particle.y, particle.size * 2.1f, particlePaint)
                    particlePaint.color = Color.argb((alpha * 104).toInt(), 118, 120, 128)
                    canvas.drawCircle(particle.x, particle.y, particle.size, particlePaint)
                }

                GameWorld.KIND_SPARK -> {
                    stroke.style = Paint.Style.STROKE
                    stroke.strokeCap = Paint.Cap.ROUND
                    stroke.strokeWidth = particle.size * 0.75f
                    stroke.color = Color.argb((alpha * 170).toInt(), 255, 150, 40)
                    canvas.drawLine(
                        particle.x - particle.vx * 0.012f,
                        particle.y - particle.vy * 0.012f,
                        particle.x, particle.y, stroke
                    )
                    particlePaint.color = Color.argb((alpha * 255).toInt(), 255, 232, 150)
                    canvas.drawCircle(particle.x, particle.y, particle.size * 0.55f, particlePaint)
                }

                GameWorld.KIND_GOLD -> {
                    val r = particle.size * (0.8f + (1f - alpha) * 0.6f)
                    particlePaint.color = Color.argb((alpha * 60).toInt(), 255, 216, 120)
                    canvas.drawCircle(particle.x, particle.y, r * 2.2f, particlePaint)
                    particlePaint.color = Color.argb((alpha * 255).toInt(), 255, 226, 154)
                    canvas.drawCircle(particle.x, particle.y, r, particlePaint)
                    if (detail > 1.0f && alpha > 0.35f) {
                        stroke.style = Paint.Style.STROKE
                        stroke.strokeWidth = r * 0.28f
                        stroke.color = Color.argb((alpha * 210).toInt(), 255, 248, 210)
                        canvas.drawLine(particle.x - r * 1.6f, particle.y, particle.x + r * 1.6f, particle.y, stroke)
                        canvas.drawLine(particle.x, particle.y - r * 1.6f, particle.x, particle.y + r * 1.6f, stroke)
                    }
                }

                else -> {
                    particlePaint.color = withAlpha(dust, (alpha * 52).toInt())
                    canvas.drawCircle(particle.x, particle.y, particle.size * 1.9f, particlePaint)
                    particlePaint.color = withAlpha(dust, (alpha * 142).toInt())
                    canvas.drawCircle(particle.x, particle.y, particle.size, particlePaint)
                    if (detail > 1.05f) {
                        particlePaint.color = withAlpha(0xFFFFFFFF.toInt(), (alpha * 46).toInt())
                        canvas.drawCircle(
                            particle.x - particle.size * 0.28f,
                            particle.y - particle.size * 0.30f,
                            particle.size * 0.42f,
                            particlePaint
                        )
                    }
                }
            }
        }
    }

    private fun drawPopups(canvas: Canvas, world: GameWorld) {
        if (world.popups.isEmpty()) return
        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = 0.40f
        for (popup in world.popups) {
            val t = (popup.life / popup.maxLife).coerceIn(0f, 1f)
            val appear = ((1.25f - popup.life) / 0.12f).coerceIn(0f, 1f)
            val alpha = (t * 255).toInt().coerceIn(0, 255)
            val value = Fa.text(popup.text)
            textBold.color = Color.argb((alpha * 0.55f).toInt(), 10, 16, 22)
            canvas.drawText(value, popup.x + 0.03f, popup.y + 0.03f, textBold)
            textBold.color = Color.argb(
                alpha,
                Color.red(popup.color),
                Color.green(popup.color),
                Color.blue(popup.color)
            )
            val y = popup.y - (1f - appear) * 0.12f
            canvas.drawText(value, popup.x, y, textBold)
        }
    }

    // ----------------------------------------------------------------- hud

    private fun drawHud(
        canvas: Canvas,
        world: GameWorld,
        width: Float,
        height: Float,
        gas: Float,
        brake: Float
    ) {
        val layout = gameLayout(width, height)
        val pad = height * 0.030f

        drawPauseButton(canvas, layout.pause, height)
        drawCoinPill(canvas, world, layout, height, pad)
        drawSpeedChip(canvas, world, height, pad)
        drawDistancePanel(canvas, world, width, height, pad)

        if (world.state == GameState.RUNNING && world.car.isAirborne) {
            drawAirPanel(canvas, world, width, height)
        }

        drawPedalSliders(canvas, layout, gas, brake, height, world.state == GameState.RUNNING)
    }

    private fun drawDistancePanel(
        canvas: Canvas,
        world: GameWorld,
        width: Float,
        height: Float,
        pad: Float
    ) {
        val panelW = min(height * 0.52f, width * 0.30f)
        val panelH = height * 0.205f
        val right = width - pad
        val left = right - panelW
        val top = pad
        val radius = panelH * 0.16f

        fill.shader = null
        fill.color = 0x40000000
        rect.set(left + panelH * 0.03f, top + panelH * 0.06f, right + panelH * 0.03f, top + panelH + panelH * 0.06f)
        canvas.drawRoundRect(rect, radius, radius, fill)

        rect.set(left, top, right, top + panelH)
        fill.color = PANEL
        canvas.drawRoundRect(rect, radius, radius, fill)
        fill.color = 0x14FFFFFF
        rect.set(left + radius * 0.4f, top + radius * 0.25f, right - radius * 0.4f, top + panelH * 0.45f)
        canvas.drawRoundRect(rect, radius * 0.6f, radius * 0.6f, fill)
        rect.set(left, top, right, top + panelH)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(2f, height * 0.0022f)
        stroke.color = 0x33FFFFFF
        canvas.drawRoundRect(rect, radius, radius, stroke)

        // Right-edge accent: the eye starts here in RTL.
        fill.color = GOLD
        rect.set(right - height * 0.006f, top + radius, right, top + panelH - radius)
        canvas.drawRoundRect(rect, height * 0.003f, height * 0.003f, fill)

        val innerLeft = left + panelH * 0.14f
        val innerRight = right - panelH * 0.16f

        text.color = ICE
        text.textAlign = Paint.Align.RIGHT
        text.textSize = panelH * 0.145f
        canvas.drawText(Fa.text("مسافت"), innerRight, top + panelH * 0.205f, text)

        textMedium.color = GOLD
        textMedium.textAlign = Paint.Align.LEFT
        textMedium.textSize = panelH * 0.145f
        canvas.drawText("★", innerLeft, top + panelH * 0.205f, textMedium)
        text.color = 0xFFE8F2F8.toInt()
        text.textAlign = Paint.Align.LEFT
        text.textSize = panelH * 0.135f
        val bestText = Fa.text("رکورد ${Fa.number(world.bestDistance.toInt())}")
        canvas.drawText(bestText, innerLeft + panelH * 0.16f, top + panelH * 0.205f, text)

        val distanceText = Fa.number(world.distance.toInt())
        textBlack.color = Color.WHITE
        textBlack.textAlign = Paint.Align.RIGHT
        textBlack.textSize = panelH * 0.37f
        fitText(textBlack, distanceText, panelW * 0.68f, panelH * 0.37f, panelH * 0.24f)
        canvas.drawText(distanceText, innerRight, top + panelH * 0.545f, textBlack)
        val distanceWidth = textBlack.measureText(distanceText)
        textMedium.color = 0xFFCFE4F1.toInt()
        textMedium.textAlign = Paint.Align.RIGHT
        textMedium.textSize = panelH * 0.155f
        canvas.drawText("متر", innerRight - distanceWidth - panelH * 0.06f, top + panelH * 0.535f, textMedium)

        val goalReached = world.goalReached
        val barTop = top + panelH * 0.795f
        val barHeight = panelH * 0.060f
        text.color = if (goalReached) MINT else ICE
        text.textAlign = Paint.Align.RIGHT
        text.textSize = panelH * 0.125f
        val goalLabel = if (goalReached) "هدف زده شد" else "تا هدف ${Fa.number(world.goalDistance.toInt())}"
        canvas.drawText(Fa.text(goalLabel), innerRight, barTop - panelH * 0.065f, text)
        text.textAlign = Paint.Align.LEFT
        text.color = if (goalReached) MINT else 0xFFFFD180.toInt()
        val percentText = Fa.text("${Fa.number((world.goalProgress * 100f).toInt())}٪")
        canvas.drawText(percentText, innerLeft, barTop - panelH * 0.065f, text)

        rect.set(innerLeft, barTop, innerRight, barTop + barHeight)
        fill.color = 0x553A4B5A
        canvas.drawRoundRect(rect, barHeight * 0.5f, barHeight * 0.5f, fill)

        val fillWidth = (innerRight - innerLeft) * world.goalProgress.coerceIn(0f, 1f)
        if (fillWidth > barHeight) {
            rect.set(innerLeft, barTop, innerLeft + fillWidth, barTop + barHeight)
            fill.color = if (goalReached) MINT else GOLD
            canvas.drawRoundRect(rect, barHeight * 0.5f, barHeight * 0.5f, fill)
        }

        // 100 m ticks; collected milestones read as brighter notches.
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(1.5f, panelH * 0.012f)
        var milestone = 100
        while (milestone < world.goalDistance) {
            val t = milestone / world.goalDistance
            val tickX = innerLeft + (innerRight - innerLeft) * t
            val passed = world.distance >= milestone
            stroke.color = if (passed) 0xCC0B141C.toInt() else 0x66FFFFFF
            canvas.drawLine(tickX, barTop, tickX, barTop + barHeight, stroke)
            milestone += 100
        }

        if (!goalReached && fillWidth > barHeight) {
            fill.color = 0xFFFFFFFF.toInt()
            canvas.drawCircle(innerLeft + fillWidth - barHeight * 0.5f, barTop + barHeight * 0.5f, barHeight * 0.34f, fill)
        }
    }

    private fun drawCoinPill(
        canvas: Canvas,
        world: GameWorld,
        layout: GameLayout,
        height: Float,
        pad: Float
    ) {
        val pillHeight = height * 0.072f
        val pillWidth = height * 0.175f
        val left = layout.pause.right + height * 0.014f
        val right = left + pillWidth
        rect.set(left, pad + (layout.pause.height() - pillHeight) * 0.5f, right, pad + (layout.pause.height() + pillHeight) * 0.5f)
        fill.shader = null
        fill.color = PANEL
        canvas.drawRoundRect(rect, pillHeight * 0.5f, pillHeight * 0.5f, fill)
        stroke.strokeWidth = max(2f, height * 0.0022f)
        stroke.color = 0x2EFFFFFF
        canvas.drawRoundRect(rect, pillHeight * 0.5f, pillHeight * 0.5f, stroke)

        val coinX = left + pillHeight * 0.45f
        val coinY = rect.centerY()
        fill.color = GOLD
        canvas.drawCircle(coinX, coinY, pillHeight * 0.27f, fill)
        fill.color = 0xFFFFE29A.toInt()
        canvas.drawCircle(coinX, coinY, pillHeight * 0.16f, fill)

        val coinText = Fa.number(world.runCoins)
        textBold.color = Color.WHITE
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = pillHeight * 0.46f
        fitText(textBold, coinText, pillWidth - pillHeight * 0.78f, pillHeight * 0.46f, pillHeight * 0.30f)
        canvas.drawText(coinText, right - pillHeight * 0.24f, coinY + pillHeight * 0.16f, textBold)
    }

    private fun drawSpeedChip(canvas: Canvas, world: GameWorld, height: Float, pad: Float) {
        val chipHeight = height * 0.086f
        val chipWidth = height * 0.238f
        val left = pad
        val top = pad + height * 0.100f

        rect.set(left + chipHeight * 0.05f, top + chipHeight * 0.08f, left + chipWidth + chipHeight * 0.05f, top + chipHeight * 1.08f)
        fill.shader = null
        fill.color = 0x33000000
        canvas.drawRoundRect(rect, chipHeight * 0.30f, chipHeight * 0.30f, fill)

        rect.set(left, top, left + chipWidth, top + chipHeight)
        fill.color = PANEL
        canvas.drawRoundRect(rect, chipHeight * 0.30f, chipHeight * 0.30f, fill)
        fill.color = 0x12FFFFFF
        rect.set(left + chipHeight * 0.06f, top + chipHeight * 0.05f, left + chipWidth - chipHeight * 0.06f, top + chipHeight * 0.40f)
        canvas.drawRoundRect(rect, chipHeight * 0.16f, chipHeight * 0.16f, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(2f, height * 0.002f)
        stroke.color = 0x2EFFFFFF
        rect.set(left, top, left + chipWidth, top + chipHeight)
        canvas.drawRoundRect(rect, chipHeight * 0.30f, chipHeight * 0.30f, stroke)

        // Gear badge, driven by the simulated gearbox instead of a speed lookup.
        val gear = (world.car.gear + 1).coerceIn(1, DriveMath.GEAR_TOPS.size)
        val gearWidth = chipHeight * 0.50f
        val gearPulse = if (world.car.shifting) 0.5f + 0.5f * sin(world.elapsed * 26f) else 0f
        rect.set(
            left + chipHeight * 0.10f,
            top + chipHeight * 0.13f,
            left + chipHeight * 0.10f + gearWidth,
            top + chipHeight * 0.67f
        )
        fill.color = blendColor(0x33FFC857, 0xCCFFC857.toInt(), gearPulse)
        canvas.drawRoundRect(rect, chipHeight * 0.16f, chipHeight * 0.16f, fill)
        textBold.color = if (gearPulse > 0.4f) 0xFF10202B.toInt() else GOLD
        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = chipHeight * 0.32f
        canvas.drawText(
            Fa.text("د${Fa.number(gear)}"),
            rect.centerX(),
            rect.centerY() + chipHeight * 0.11f,
            textBold
        )

        val speedText = Fa.number(world.car.speedKmh.toInt())
        textBlack.color = Color.WHITE
        textBlack.textAlign = Paint.Align.RIGHT
        textBlack.textSize = chipHeight * 0.40f
        val speedRight = left + chipWidth - chipHeight * 0.16f
        fitText(textBlack, speedText, chipWidth * 0.42f, chipHeight * 0.40f, chipHeight * 0.26f)
        canvas.drawText(speedText, speedRight, top + chipHeight * 0.53f, textBlack)
        val speedWidth = textBlack.measureText(speedText)
        text.textAlign = Paint.Align.RIGHT
        text.textSize = chipHeight * 0.20f
        text.color = ICE
        canvas.drawText("km/h", speedRight - speedWidth - chipHeight * 0.05f, top + chipHeight * 0.50f, text)

        // Rev strip: reads the live RPM, with the red zone lit at the end.
        val rpm = DriveMath.rpmFraction(world.car.rpm)
        val barLeft = left + chipHeight * 0.13f
        val barRight = left + chipWidth - chipHeight * 0.13f
        val barTop = top + chipHeight * 0.735f
        val barHeight = height * 0.018f
        rect.set(barLeft, barTop, barRight, barTop + barHeight)
        fill.color = 0x40101822
        canvas.drawRoundRect(rect, barHeight * 0.5f, barHeight * 0.5f, fill)
        val barWidth = (barRight - barLeft) * rpm
        if (barWidth > barHeight * 0.6f) {
            rect.set(barLeft, barTop, barLeft + barWidth, barTop + barHeight)
            fill.color = if (rpm > 0.86f) CORAL else blendColor(MINT, GOLD, (rpm / 0.86f).coerceIn(0f, 1f))
            canvas.drawRoundRect(rect, barHeight * 0.5f, barHeight * 0.5f, fill)
        }
        stroke.strokeWidth = max(1.2f, height * 0.0016f)
        stroke.color = 0xAAFF7043.toInt()
        val redlineX = barLeft + (barRight - barLeft) * 0.86f
        canvas.drawLine(redlineX, barTop - barHeight * 0.25f, redlineX, barTop + barHeight * 1.25f, stroke)
    }

    private fun drawPauseButton(canvas: Canvas, r: RectF, height: Float) {
        fill.color = PANEL
        canvas.drawRoundRect(r, height * 0.024f, height * 0.024f, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(2f, height * 0.0022f)
        stroke.color = 0x3AFFFFFF
        canvas.drawRoundRect(r, height * 0.024f, height * 0.024f, stroke)

        val barWidth = r.width() * 0.13f
        val barHeight = r.height() * 0.36f
        val gap = r.width() * 0.14f
        val cx = r.centerX()
        val cy = r.centerY()
        fill.color = 0xFFF2F6F9.toInt()
        rect.set(cx - gap / 2f - barWidth, cy - barHeight / 2f, cx - gap / 2f, cy + barHeight / 2f)
        canvas.drawRoundRect(rect, barWidth * 0.4f, barWidth * 0.4f, fill)
        rect.set(cx + gap / 2f, cy - barHeight / 2f, cx + gap / 2f + barWidth, cy + barHeight / 2f)
        canvas.drawRoundRect(rect, barWidth * 0.4f, barWidth * 0.4f, fill)
    }

    /**
     * Analogue pedal rails.  Gas and brake are vertical sliders in the bottom
     * corners; the fill follows the same smoothed value the car simulation uses,
     * so the thumb under the player's finger and the throttle never disagree.
     */
    private fun drawPedalSliders(
        canvas: Canvas,
        layout: GameLayout,
        gas: Float,
        brake: Float,
        height: Float,
        enabled: Boolean
    ) {
        drawPedalSlider(
            canvas, layout.brakeTrack, brake, "ترمز", "BRAKE",
            0xFFFF6B5E.toInt(), height, enabled
        )
        drawPedalSlider(
            canvas, layout.gasTrack, gas, "گاز", "GAS",
            0xFF57D98A.toInt(), height, enabled
        )
    }

    private fun drawPedalSlider(
        canvas: Canvas,
        track: RectF,
        rawValue: Float,
        label: String,
        latin: String,
        accent: Int,
        height: Float,
        enabled: Boolean
    ) {
        val value = rawValue.coerceIn(0f, 1f)
        val active = value > 0.02f
        val dim = if (enabled) 1f else 0.45f
        val railRadius = track.width() * 0.46f
        val inset = track.width() * 0.15f
        val innerLeft = track.left + inset
        val innerRight = track.right - inset
        val travelTop = track.top + inset
        val travelBottom = track.bottom - inset

        // Name plate above the rail.
        val labelH = height * 0.050f
        val labelW = track.width() * 1.12f
        val labelLeft = track.centerX() - labelW / 2f
        val labelTop = track.top - height * 0.060f
        rect.set(labelLeft, labelTop, labelLeft + labelW, labelTop + labelH)
        fill.shader = null
        fill.color = withAlpha(accent, ((if (active) 0x38 else 0x1B) * dim).toInt())
        canvas.drawRoundRect(rect, labelH * 0.34f, labelH * 0.34f, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(1.5f, height * 0.002f)
        stroke.color = withAlpha(accent, ((if (active) 0xCC else 0x55) * dim).toInt())
        canvas.drawRoundRect(rect, labelH * 0.34f, labelH * 0.34f, stroke)
        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = labelH * 0.34f
        textBold.color = withAlpha(if (active) Color.WHITE else accent, (255 * dim).toInt())
        canvas.drawText(Fa.text(label), rect.centerX(), labelTop + labelH * 0.47f, textBold)
        text.textAlign = Paint.Align.CENTER
        text.textSize = labelH * 0.17f
        text.color = withAlpha(accent, (0x99 * dim).toInt())
        canvas.drawText(latin, rect.centerX(), labelTop + labelH * 0.82f, text)

        // Rail shadow and glass body.
        rect.set(track.left, track.top + height * 0.006f, track.right, track.bottom + height * 0.006f)
        fill.color = 0x33000000
        canvas.drawRoundRect(rect, railRadius, railRadius, fill)
        rect.set(track.left, track.top, track.right, track.bottom)
        fill.color = withAlpha(0xFF08111A.toInt(), (0x99 * dim).toInt())
        canvas.drawRoundRect(rect, railRadius, railRadius, fill)

        // Filled travel, rising from the bottom of the rail.
        val levelY = travelBottom - (travelBottom - travelTop) * value
        if (value > 0.004f) {
            rect.set(innerLeft, levelY, innerRight, travelBottom)
            fill.color = withAlpha(accent, (0x50 * dim).toInt())
            canvas.drawRoundRect(rect, inset * 0.55f, inset * 0.55f, fill)
            val coreHalf = (innerRight - innerLeft) * 0.17f
            rect.set(track.centerX() - coreHalf, levelY + inset * 0.25f, track.centerX() + coreHalf, travelBottom)
            fill.color = withAlpha(accent, (0x66 * dim).toInt())
            canvas.drawRoundRect(rect, coreHalf, coreHalf, fill)
            fill.color = withAlpha(accent, (0x33 * dim).toInt())
            canvas.drawCircle(track.centerX(), levelY, inset * 2.1f, fill)
        }

        // Ten-step scale; major ticks every half.
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        for (i in 0..10) {
            val t = i / 10f
            val y = travelBottom - (travelBottom - travelTop) * t
            val major = i % 5 == 0
            stroke.strokeWidth = if (major) height * 0.0028f else height * 0.0018f
            stroke.color = if (t <= value + 0.001f) {
                withAlpha(accent, ((if (major) 0xAA else 0x66) * dim).toInt())
            } else {
                withAlpha(0xFFFFFFFF.toInt(), ((if (major) 0x30 else 0x1A) * dim).toInt())
            }
            val tickHalf = (innerRight - innerLeft) * (if (major) 0.82f else 0.50f) * 0.5f
            canvas.drawLine(track.centerX() - tickHalf, y, track.centerX() + tickHalf, y, stroke)
        }

        // Thumb: wide grip bar that overhangs the rail, easy to find by touch.
        val thumbHalf = height * 0.017f
        val thumbLeft = track.left - height * 0.009f
        val thumbRight = track.right + height * 0.009f
        val thumbY = levelY.coerceIn(track.top + thumbHalf, track.bottom - thumbHalf)
        rect.set(
            thumbLeft + height * 0.004f, thumbY - thumbHalf + height * 0.006f,
            thumbRight + height * 0.004f, thumbY + thumbHalf + height * 0.006f
        )
        fill.color = 0x44000000
        canvas.drawRoundRect(rect, thumbHalf, thumbHalf, fill)
        rect.set(thumbLeft, thumbY - thumbHalf, thumbRight, thumbY + thumbHalf)
        fill.color = withAlpha(accent, ((if (active) 0xF2 else 0xB3) * dim).toInt())
        canvas.drawRoundRect(rect, thumbHalf, thumbHalf, fill)
        rect.set(
            thumbLeft + height * 0.010f, thumbY - thumbHalf * 0.62f,
            thumbRight - height * 0.010f, thumbY - thumbHalf * 0.12f
        )
        fill.color = withAlpha(0xFFFFFFFF.toInt(), (0x3A * dim).toInt())
        canvas.drawRoundRect(rect, thumbHalf * 0.4f, thumbHalf * 0.4f, fill)
        stroke.strokeWidth = max(1.5f, height * 0.0024f)
        stroke.color = withAlpha(0xFF10202B.toInt(), (0x77 * dim).toInt())
        for (i in -1..1) {
            val gx = track.centerX() + i * height * 0.016f
            canvas.drawLine(gx, thumbY - thumbHalf * 0.32f, gx, thumbY + thumbHalf * 0.32f, stroke)
        }
        if (active) {
            stroke.strokeWidth = max(1.5f, height * 0.002f)
            stroke.color = withAlpha(accent, (0x66 * dim).toInt())
            rect.set(
                thumbLeft - height * 0.004f, thumbY - thumbHalf - height * 0.004f,
                thumbRight + height * 0.004f, thumbY + thumbHalf + height * 0.004f
            )
            canvas.drawRoundRect(
                rect,
                thumbHalf + height * 0.004f,
                thumbHalf + height * 0.004f,
                stroke
            )
        }

        // Live percentage under the rail.
        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = height * 0.028f
        textBold.color = withAlpha(if (active) accent else ICE, (0xCC * dim).toInt())
        canvas.drawText(
            Fa.text("${Fa.number((value * 100f).toInt())}٪"),
            track.centerX(),
            track.bottom + height * 0.031f,
            textBold
        )
    }

    /**
     * Airborne attitude board.  v4 has no air steering on purpose, so this panel
     * reports time and attitude instead of pretending the pedals can save the jump.
     */
    private fun drawAirPanel(canvas: Canvas, world: GameWorld, width: Float, height: Float) {
        val panelW = min(width * 0.34f, height * 0.54f)
        val panelH = height * 0.122f
        val left = (width - panelW) / 2f
        val top = height * 0.026f
        val radius = panelH * 0.26f

        rect.set(left + panelH * 0.03f, top + panelH * 0.06f, left + panelW + panelH * 0.03f, top + panelH * 1.06f)
        fill.shader = null
        fill.color = 0x33000000
        canvas.drawRoundRect(rect, radius, radius, fill)

        rect.set(left, top, left + panelW, top + panelH)
        fill.color = 0xD90B141C.toInt()
        canvas.drawRoundRect(rect, radius, radius, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(2f, height * 0.0024f)
        stroke.color = 0x66FFC857
        canvas.drawRoundRect(rect, radius, radius, stroke)

        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = panelH * 0.21f
        textBold.color = GOLD
        canvas.drawText(Fa.text("تو هوا"), left + panelW - panelH * 0.20f, top + panelH * 0.28f, textBold)

        // Zero-control badge, left side of the header.
        val chipW = panelW * 0.30f
        val chipH = panelH * 0.21f
        val chipLeft = left + panelH * 0.18f
        val chipTop = top + panelH * 0.095f
        rect.set(chipLeft, chipTop, chipLeft + chipW, chipTop + chipH)
        fill.color = 0x33FF7043
        canvas.drawRoundRect(rect, chipH * 0.5f, chipH * 0.5f, fill)
        stroke.strokeWidth = max(1.5f, height * 0.0018f)
        stroke.color = 0x66FF7043
        canvas.drawRoundRect(rect, chipH * 0.5f, chipH * 0.5f, stroke)
        text.textAlign = Paint.Align.CENTER
        text.textSize = chipH * 0.50f
        text.color = 0xFFFFB4A2.toInt()
        canvas.drawText(Fa.text("کنترل ۰٪"), rect.centerX(), rect.centerY() + chipH * 0.18f, text)

        // Attitude gauge: nose-up on the right, nose-down on the left.
        val barY = top + panelH * 0.60f
        val half = panelW * 0.34f
        val cx = left + panelW / 2f
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeWidth = panelH * 0.038f
        stroke.color = 0x553A4B5A
        canvas.drawLine(cx - half, barY, cx + half, barY, stroke)
        stroke.color = 0x557CFFB2
        canvas.drawLine(cx - half * 0.16f, barY, cx + half * 0.16f, barY, stroke)
        stroke.strokeWidth = max(1.5f, height * 0.002f)
        stroke.color = 0x66FFFFFF
        canvas.drawLine(cx, barY - panelH * 0.055f, cx, barY + panelH * 0.055f, stroke)

        text.textAlign = Paint.Align.LEFT
        text.textSize = panelH * 0.10f
        text.color = 0x66DFF0FA.toInt()
        canvas.drawText("▼", cx - half - panelH * 0.11f, barY + panelH * 0.035f, text)
        text.textAlign = Paint.Align.RIGHT
        canvas.drawText("▲", cx + half + panelH * 0.11f, barY + panelH * 0.035f, text)

        val maxAngle = 1.2f
        val angle = world.car.angle.coerceIn(-maxAngle, maxAngle)
        val markerX = cx - (angle / maxAngle) * half
        val safe = abs(angle) < 0.20f
        fill.color = withAlpha(if (safe) MINT else GOLD, 0x33)
        canvas.drawCircle(markerX, barY, panelH * 0.17f, fill)
        fill.color = if (safe) MINT else GOLD
        canvas.drawCircle(markerX, barY, panelH * 0.075f, fill)

        text.textAlign = Paint.Align.CENTER
        text.textSize = panelH * 0.108f
        text.color = 0x99BFE0EE.toInt()
        canvas.drawText(
            Fa.text("هوا ${Fa.decimal(world.airTime, 1)} ثانیه • گاز و ترمز فقط چرخ رو می‌چرخونن"),
            cx,
            top + panelH * 0.91f,
            text
        )
    }

    // ------------------------------------------------------------- overlays

    private fun drawPauseOverlay(canvas: Canvas, world: GameWorld, width: Float, height: Float) {
        drawOverlayBackdrop(canvas, width, height)

        val layout = gameLayout(width, height)
        val panelW = min(width * 0.44f, height * 1.05f)
        val panelH = height * 0.68f
        val left = (width - panelW) / 2f
        val top = (height - panelH) / 2f
        val right = left + panelW

        rect.set(left, top, right, top + panelH)
        fill.color = 0xE60B141C.toInt()
        canvas.drawRoundRect(rect, height * 0.045f, height * 0.045f, fill)
        stroke.strokeWidth = max(2f, height * 0.0025f)
        stroke.color = 0x33FFFFFF
        canvas.drawRoundRect(rect, height * 0.045f, height * 0.045f, stroke)

        textBlack.color = CREAM
        textBlack.textAlign = Paint.Align.CENTER
        textBlack.textSize = height * 0.078f
        canvas.drawText(Fa.text("یه نفس بگیر"), width / 2f, top + panelH * 0.115f, textBlack)

        text.textColorAlignCenter(height * 0.030f, 0x99DFF0FA.toInt())
        canvas.drawText(
            Fa.text("بازی وایساد، ماشین منتظرته. عجله نکن."),
            width / 2f,
            top + panelH * 0.175f,
            text
        )

        drawPauseStats(canvas, world, width, height, top + panelH * 0.215f)

        drawOverlayButton(canvas, layout.pauseResume, "ادامه بده", filled = true, height)
        drawOverlayButton(canvas, layout.pauseRestart, "از اول بزن", filled = false, height)
        drawOverlayButton(canvas, layout.pauseMenu, "برو گاراژ", filled = false, height)

        text.textAlign = Paint.Align.CENTER
        text.textSize = height * 0.026f
        text.color = 0xFFBFE0EE.toInt()
        canvas.drawText(
            Fa.text("تو هوا فرمان نداری • قبل از پرش زاویه رو صاف کن"),
            width / 2f,
            top + panelH * 0.815f,
            text
        )
        if (!world.goalReached) {
            text.color = 0xFFFFD180.toInt()
            canvas.drawText(
                Fa.text("${Fa.number((world.goalDistance - world.distance).coerceAtLeast(0f).toInt())} متر تا جایزه محیط"),
                width / 2f,
                top + panelH * 0.865f,
                text
            )
        } else {
            text.color = MINT
            canvas.drawText(
                Fa.text("جایزه این محیط رو گرفتی، برو بعدی!"),
                width / 2f,
                top + panelH * 0.865f,
                text
            )
        }

        drawSoundToggle(canvas, layout.pauseSound, soundOn = soundEnabled, height)
    }

    private fun drawPauseStats(
        canvas: Canvas,
        world: GameWorld,
        width: Float,
        height: Float,
        y: Float
    ) {
        val panelW = min(width * 0.44f, height * 1.05f)
        val inner = panelW * 0.78f
        val chipW = inner / 3f
        val chipH = height * 0.070f
        val start = (width - inner) / 2f
        drawStatChip(canvas, start, y, chipW, chipH, "مسافت", "${Fa.number(world.distance.toInt())} متر", GOLD, height)
        drawStatChip(canvas, start + chipW, y, chipW, chipH, "سکه", Fa.number(world.runCoins), 0xFFFFD180.toInt(), height)
        drawStatChip(canvas, start + chipW * 2f, y, chipW, chipH, "بهترین پرش", "${Fa.decimal(world.bestAirTime, 1)} ثانیه", MINT, height)
    }

    /** Set by GameView before drawing so the overlay matches the preference. */
    var soundEnabled: Boolean = true

    private fun drawSoundToggle(canvas: Canvas, r: RectF, soundOn: Boolean, height: Float) {
        fill.color = 0x40111822
        canvas.drawCircle(r.centerX(), r.centerY(), r.width() / 2f, fill)
        stroke.strokeWidth = max(2f, height * 0.0022f)
        stroke.color = 0x44FFFFFF
        canvas.drawCircle(r.centerX(), r.centerY(), r.width() / 2f, stroke)

        val cx = r.centerX()
        val cy = r.centerY()
        val s = r.width() * 0.30f
        fill.color = 0xFFE8F2F8.toInt()
        tempPath.reset()
        tempPath.moveTo(cx - s * 1.15f, cy - s * 0.40f)
        tempPath.lineTo(cx - s * 0.55f, cy - s * 0.40f)
        tempPath.lineTo(cx + s * 0.10f, cy - s)
        tempPath.lineTo(cx + s * 0.10f, cy + s)
        tempPath.lineTo(cx - s * 0.55f, cy + s * 0.40f)
        tempPath.lineTo(cx - s * 1.15f, cy + s * 0.40f)
        tempPath.close()
        canvas.drawPath(tempPath, fill)

        if (soundOn) {
            stroke.strokeWidth = max(2f, height * 0.0028f)
            stroke.color = 0xFFE8F2F8.toInt()
            rect.set(cx - s * 0.35f, cy - s * 0.75f, cx + s * 1.25f, cy + s * 0.75f)
            canvas.drawArc(rect, -55f, 110f, false, stroke)
            rect.set(cx - s * 0.35f, cy - s * 1.25f, cx + s * 1.75f, cy + s * 1.25f)
            canvas.drawArc(rect, -55f, 110f, false, stroke)
        } else {
            stroke.strokeWidth = max(2f, height * 0.0032f)
            stroke.color = CORAL
            canvas.drawLine(cx + s * 0.45f, cy - s * 0.75f, cx + s * 1.25f, cy + s * 0.75f, stroke)
            canvas.drawLine(cx + s * 1.25f, cy - s * 0.75f, cx + s * 0.45f, cy + s * 0.75f, stroke)
        }
    }

    private fun drawCrashOverlay(canvas: Canvas, world: GameWorld, width: Float, height: Float) {
        drawOverlayBackdrop(canvas, width, height)

        val panelW = min(width * 0.66f, height * 1.24f)
        val panelH = height * 0.60f
        val left = (width - panelW) / 2f
        val right = left + panelW
        val top = height * 0.105f

        rect.set(left, top, right, top + panelH)
        fill.color = 0xEB0B141C.toInt()
        canvas.drawRoundRect(rect, height * 0.040f, height * 0.040f, fill)
        stroke.strokeWidth = max(2f, height * 0.0025f)
        stroke.color = 0x33FFFFFF
        canvas.drawRoundRect(rect, height * 0.040f, height * 0.040f, stroke)

        textBlack.color = CORAL
        textBlack.textAlign = Paint.Align.CENTER
        textBlack.textSize = height * 0.082f
        canvas.drawText(Fa.text("داغون شدی!"), width / 2f, top + panelH * 0.135f, textBlack)

        val reason = when (world.crashCause) {
            CrashCause.ROOF -> "سقف خورد زمین. ماشین و غرورت هر دو داغون؛ گند زدی، داداش."
            CrashCause.FLIP -> "اون‌قدر چرخیدی که خودت هم گم شدی. این چرخش کوفتی به دردت نمی‌خورد."
            else -> "سرعت بود یا بی‌احتیاطی؟ فرقی نداره؛ بلند شو، قراضه رو بکش بالا."
        }
        text.textAlign = Paint.Align.CENTER
        text.textSize = height * 0.027f
        text.color = 0xCCBFE0EE.toInt()
        fitFa(text, reason, panelW * 0.88f, height * 0.027f, height * 0.019f)
        canvas.drawText(Fa.text(reason), width / 2f, top + panelH * 0.205f, text)

        text.color = 0x99BFE0EE.toInt()
        text.textSize = height * 0.026f
        canvas.drawText(Fa.text("این دور رفت"), width / 2f, top + panelH * 0.290f, text)

        textBlack.color = Color.WHITE
        textBlack.textAlign = Paint.Align.CENTER
        textBlack.textSize = height * 0.085f
        val distanceText = Fa.number(world.distance.toInt())
        fitText(textBlack, distanceText, panelW * 0.58f, height * 0.085f, height * 0.052f)
        canvas.drawText(distanceText, width / 2f - height * 0.010f, top + panelH * 0.400f, textBlack)
        val distanceWidth = textBlack.measureText(distanceText)
        textMedium.color = ICE
        textMedium.textAlign = Paint.Align.LEFT
        textMedium.textSize = height * 0.032f
        canvas.drawText("متر", width / 2f - height * 0.010f + distanceWidth + height * 0.016f, top + panelH * 0.390f, textMedium)

        if (world.newRecord) {
            val pulse = 0.5f + 0.5f * sin(world.elapsed * 4.2f)
            rect.set(width / 2f - panelW * 0.20f, top + panelH * 0.425f, width / 2f + panelW * 0.20f, top + panelH * 0.475f)
            fill.color = Color.argb((70 + pulse * 60).toInt(), 124, 255, 178)
            canvas.drawRoundRect(rect, rect.height() * 0.5f, rect.height() * 0.5f, fill)
            textBold.color = MINT
            textBold.textAlign = Paint.Align.CENTER
            textBold.textSize = height * 0.030f
            canvas.drawText(Fa.text("رکورد جدید! حالشو ببر"), width / 2f, top + panelH * 0.462f, textBold)
        } else {
            text.color = 0xFFFFD180.toInt()
            text.textAlign = Paint.Align.CENTER
            text.textSize = height * 0.027f
            canvas.drawText(
                Fa.text("رکوردت ${Fa.number(world.bestDistance.toInt())} متره؛ نزدیک بودی."),
                width / 2f,
                top + panelH * 0.458f,
                text
            )
        }

        val statsTop = top + panelH * 0.515f
        val statsInner = panelW * 0.90f
        val chipW = statsInner / 3f
        val chipH = height * 0.070f
        val statsLeft = width / 2f - statsInner / 2f
        drawStatChip(canvas, statsLeft, statsTop, chipW, chipH, "سکه جمع‌شده", Fa.number(world.pickupCoins), GOLD, height)
        drawStatChip(canvas, statsLeft + chipW, statsTop, chipW, chipH, "جایزه", Fa.number(world.bonusCoins), 0xFFFFD180.toInt(), height)
        drawStatChip(canvas, statsLeft + chipW * 2f, statsTop, chipW, chipH, "حرکات", Fa.number(world.trickCount), CORAL, height)
        val row2 = statsTop + chipH + height * 0.010f
        drawStatChip(canvas, statsLeft, row2, chipW, chipH, "پرش‌ها", Fa.number(world.jumpCount), MINT, height)
        drawStatChip(canvas, statsLeft + chipW, row2, chipW, chipH, "چرخش", Fa.number(world.flipCount), 0xFF9BE7FF.toInt(), height)
        drawStatChip(canvas, statsLeft + chipW * 2f, row2, chipW, chipH, "بهترین هوا", "${Fa.decimal(world.bestAirTime, 1)} ثانیه", 0xFFCFE4F1.toInt(), height)

        text.textAlign = Paint.Align.CENTER
        text.textSize = height * 0.024f
        text.color = 0x99CFE4F1.toInt()
        canvas.drawText(
            Fa.text(
                "سرعت اوج ${Fa.number(world.topSpeedKmh.toInt())} km/h • زمان ${Fa.decimal(world.crashAt.coerceAtLeast(0f), 1)} ثانیه"
            ),
            width / 2f,
            top + panelH * 0.755f,
            text
        )

        text.textAlign = Paint.Align.CENTER
        text.textSize = height * 0.027f
        if (world.goalReached) {
            text.color = MINT
            canvas.drawText(
                Fa.text("هدف محیط رو زدی! جایزه‌ش رو گرفتی."),
                width / 2f,
                top + panelH * 0.955f,
                text
            )
        } else {
            text.color = 0xFFFFD180.toInt()
            val remaining = (world.goalDistance - world.distance).coerceAtLeast(0f)
            canvas.drawText(
                Fa.text("${Fa.number(remaining.toInt())} متر تا جایزه محیط مونده بود"),
                width / 2f,
                top + panelH * 0.955f,
                text
            )
        }

        val layout = gameLayout(width, height)
        val appear = ((world.elapsed - world.crashAt - 0.25f) / 0.3f).coerceIn(0f, 1f)
        if (appear > 0f) {
            val save = canvas.saveLayerAlpha(0f, 0f, width, height, (appear * 255).toInt())
            drawOverlayButton(canvas, layout.crashRestart, "دوباره بزن", filled = true, height)
            drawOverlayButton(canvas, layout.crashMenu, "گاراژ", filled = false, height)
            canvas.restoreToCount(save)
        }

        text.color = 0x88DFF0FA.toInt()
        text.textAlign = Paint.Align.CENTER
        text.textSize = height * 0.023f
        canvas.drawText(
            Fa.text("نکته: قبل از رمپ زاویه رو صاف کن؛ تو هوا فرمانی نداری، فقط چرخ آزاده."),
            width / 2f,
            height * 0.925f,
            text
        )
    }

    private fun drawStatChip(
        canvas: Canvas,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        label: String,
        value: String,
        accent: Int,
        screenHeight: Float
    ) {
        val gap = screenHeight * 0.006f
        rect.set(left + gap, top, left + width - gap, top + height)
        fill.shader = null
        fill.color = 0x40111822
        canvas.drawRoundRect(rect, height * 0.20f, height * 0.20f, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(1.5f, screenHeight * 0.0016f)
        stroke.color = withAlpha(accent, 0x44)
        canvas.drawRoundRect(rect, height * 0.20f, height * 0.20f, stroke)

        fill.color = withAlpha(accent, 0xCC)
        rect.set(left + gap + height * 0.10f, top + height * 0.20f, left + gap + height * 0.135f, top + height * 0.80f)
        canvas.drawRoundRect(rect, height * 0.02f, height * 0.02f, fill)

        text.textAlign = Paint.Align.CENTER
        text.textSize = height * 0.21f
        text.color = 0x99CFE4F1.toInt()
        canvas.drawText(Fa.text(label), rect.centerX(), top + height * 0.34f, text)

        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = height * 0.30f
        textBold.color = Color.WHITE
        fitText(textBold, Fa.text(value), rect.width() - height * 0.24f, height * 0.30f, height * 0.18f)
        canvas.drawText(Fa.text(value), rect.centerX(), top + height * 0.76f, textBold)
    }

    private fun drawOverlayButton(
        canvas: Canvas,
        r: RectF,
        label: String,
        filled: Boolean,
        height: Float
    ) {
        fill.shader = null
        fill.color = if (filled) 0xFF2BB673.toInt() else 0x33101822
        canvas.drawRoundRect(r, height * 0.025f, height * 0.025f, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(2f, height * 0.0026f)
        stroke.color = if (filled) 0x55000000 else 0x44FFFFFF
        canvas.drawRoundRect(r, height * 0.025f, height * 0.025f, stroke)

        textBold.color = Color.WHITE
        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = r.height() * 0.40f
        canvas.drawText(Fa.text(label), r.centerX(), r.centerY() + r.height() * 0.145f, textBold)
    }

    private fun drawOverlayBackdrop(canvas: Canvas, width: Float, height: Float) {
        if (overlayShader == null || overlayHeight != height) {
            overlayShader = LinearGradient(
                0f, 0f, 0f, height,
                intArrayOf(0xE6071018.toInt(), 0xD9071018.toInt(), 0xF2071018.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            overlayHeight = height
        }
        fill.shader = overlayShader
        canvas.drawRect(0f, 0f, width, height, fill)
        fill.shader = null
    }

    // -------------------------------------------------------------- helpers

    private fun drawSpeedLines(canvas: Canvas, world: GameWorld, width: Float, height: Float) {
        val strength = ((world.car.speed - 15f) / 10f).coerceIn(0f, 1f)
        if (strength <= 0.02f) return
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeWidth = max(2f, height * 0.0032f)
        stroke.color = Color.argb((strength * 70).toInt(), 255, 255, 255)
        val time = world.elapsed
        for (i in 0 until 10) {
            val seed = hash01(i * 3.7f + 1.3f)
            val y = ((seed + time * (0.45f + seed * 0.55f)) % 1f) * height
            val length = height * (0.05f + seed * 0.08f) * strength
            if (i % 2 == 0) {
                canvas.drawLine(0f, y, length, y - length * 0.14f, stroke)
            } else {
                canvas.drawLine(width, y, width - length, y - length * 0.14f, stroke)
            }
        }
    }

    private fun drawCoach(canvas: Canvas, value: String?, width: Float, height: Float) {
        drawingCoach = value != null
        if (value == null) return
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = height * 0.031f
        val textWidth = textBold.measureText(Fa.text(value))
        val boxWidth = min(width * 0.80f, textWidth + height * 0.14f)
        val boxHeight = height * 0.070f
        val left = (width - boxWidth) / 2f
        val top = height * 0.255f

        rect.set(left, top, left + boxWidth, top + boxHeight)
        fill.shader = null
        fill.color = 0xD90B141C.toInt()
        canvas.drawRoundRect(rect, boxHeight * 0.35f, boxHeight * 0.35f, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(2f, height * 0.0024f)
        stroke.color = 0x88FFC857.toInt()
        canvas.drawRoundRect(rect, boxHeight * 0.35f, boxHeight * 0.35f, stroke)

        fill.color = GOLD
        canvas.drawCircle(left + boxHeight * 0.36f, top + boxHeight * 0.5f, boxHeight * 0.10f, fill)
        canvas.drawCircle(left + boxHeight * 0.54f, top + boxHeight * 0.5f, boxHeight * 0.055f, fill)
        textBold.color = CREAM
        textBold.textAlign = Paint.Align.RIGHT
        fitFa(textBold, value, boxWidth - height * 0.10f, height * 0.031f, height * 0.021f)
        canvas.drawText(Fa.text(value), left + boxWidth - height * 0.072f, top + boxHeight * 0.64f, textBold)
    }

    private fun drawNotice(canvas: Canvas, value: String?, width: Float, height: Float, time: Float) {
        if (value == null) return
        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = height * 0.030f
        val maxWidth = width * 0.66f
        fitFa(textBold, value, maxWidth - height * 0.10f, height * 0.030f, height * 0.020f)
        val textWidth = textBold.measureText(Fa.text(value))
        val boxWidth = min(maxWidth, textWidth + height * 0.12f)
        val boxHeight = height * 0.058f
        val left = (width - boxWidth) / 2f
        val top = height * 0.252f + if (drawingCoach) height * 0.078f else 0f
        val pulse = 0.5f + 0.5f * sin(time * 5f)

        rect.set(left, top, left + boxWidth, top + boxHeight)
        fill.shader = null
        fill.color = 0xD90B141C.toInt()
        canvas.drawRoundRect(rect, boxHeight * 0.5f, boxHeight * 0.5f, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(2f, height * 0.0022f)
        stroke.color = Color.argb((100 + pulse * 70).toInt(), 255, 200, 87)
        canvas.drawRoundRect(rect, boxHeight * 0.5f, boxHeight * 0.5f, stroke)

        fill.color = GOLD
        canvas.drawCircle(left + boxHeight * 0.38f, top + boxHeight * 0.5f, boxHeight * 0.12f, fill)
        fill.color = 0xFFFFE29A.toInt()
        canvas.drawCircle(left + boxHeight * 0.38f, top + boxHeight * 0.5f, boxHeight * 0.07f, fill)
        textBold.color = 0xFFFFE9C2.toInt()
        canvas.drawText(Fa.text(value), left + boxWidth / 2f + boxHeight * 0.16f, top + boxHeight * 0.64f, textBold)
    }

    /** Set for the current frame by [drawCoach] so the notice stacks underneath. */
    private var drawingCoach = false

    private fun drawVignette(canvas: Canvas, width: Float, height: Float) {
        if (vignetteShader == null || vignetteWidth != width || vignetteHeight != height) {
            vignetteShader = RadialGradient(
                width / 2f, height * 0.52f, max(width, height) * 0.72f,
                intArrayOf(0x00000000, 0x00000000, 0x55000000),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
            vignetteWidth = width
            vignetteHeight = height
        }
        fill.style = Paint.Style.FILL
        fill.shader = vignetteShader
        canvas.drawRect(0f, 0f, width, height, fill)
        fill.shader = null
    }

    private fun gameLayout(width: Float, height: Float): GameLayout {
        if (cachedLayout == null || cachedLayoutWidth != width || cachedLayoutHeight != height) {
            cachedLayout = UiLayout.game(width, height)
            cachedLayoutWidth = width
            cachedLayoutHeight = height
        }
        return cachedLayout!!
    }

    private fun Paint.measureFa(value: String): Float = measureText(Fa.text(value))

    private fun fitText(paint: Paint, value: String, maxWidth: Float, desired: Float, minSize: Float) {
        paint.textSize = desired
        val width = paint.measureText(value)
        if (width > maxWidth && width > 0f) {
            paint.textSize = maxOf(minSize, desired * maxWidth / width)
        }
    }

    private fun fitFa(paint: Paint, value: String, maxWidth: Float, desired: Float, minSize: Float) {
        paint.textSize = desired
        val width = paint.measureText(Fa.text(value))
        if (width > maxWidth && width > 0f) {
            paint.textSize = maxOf(minSize, desired * maxWidth / width)
        }
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private fun blendColor(from: Int, to: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        return Color.argb(
            (Color.alpha(from) + (Color.alpha(to) - Color.alpha(from)) * f).toInt(),
            (Color.red(from) + (Color.red(to) - Color.red(from)) * f).toInt(),
            (Color.green(from) + (Color.green(to) - Color.green(from)) * f).toInt(),
            (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * f).toInt()
        )
    }

    private fun hash01(value: Float): Float {
        val h = sin(value * 12.9898f) * 43758.5453f
        return (h - floor(h))
    }

    /** Aligns [this] paint and sets a size/color in one line for overlay copy. */
    private fun Paint.textColorAlignCenter(size: Float, color: Int) {
        textAlign = Paint.Align.CENTER
        textSize = size
        this.color = color
    }
}
