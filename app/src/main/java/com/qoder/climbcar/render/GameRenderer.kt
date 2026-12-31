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
import com.qoder.climbcar.game.AccessibilityFilter
import com.qoder.climbcar.game.AccessibilityOptions
import com.qoder.climbcar.game.CrashCause
import com.qoder.climbcar.i18n.Loc
import com.qoder.climbcar.game.Decoration
import com.qoder.climbcar.game.DriveMath
import com.qoder.climbcar.game.GameState
import com.qoder.climbcar.game.GameWorld
import com.qoder.climbcar.game.FuelCan
import com.qoder.climbcar.game.SurfaceKind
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
    private val foreground = Foreground()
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
    var accessibility: AccessibilityOptions = AccessibilityOptions()

    /**
     * Live attract-mode background used by the menu: the same world renderer and
     * physics, without HUD or overlays, so the title screen is literally the game
     * playing behind the interface.
     */
    fun drawAttract(
        canvas: Canvas,
        world: GameWorld,
        width: Float,
        height: Float,
        gas: Float,
        quality: QualityLevel,
        viewMeters: Float = 9.6f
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
            quality.backdropLayers + 1, quality.detailScale, world.terrain.dayPhase
        )
        canvas.save()
        val zoomA = 1f + min(1f, world.car.speed / 30f) * 0.05f
        canvas.translate(width * 0.5f, height * 0.55f)
        canvas.scale(zoomA, zoomA)
        canvas.translate(-width * 0.5f, -height * 0.55f)
        val shakeAmount = if (accessibility.reducedMotion) 0f else world.shake * height * 0.012f
        canvas.translate(
            -world.cameraX * ppm + sin(time * 71f) * shakeAmount,
            -world.cameraY * ppm + cos(time * 53f) * shakeAmount * 0.6f
        )
        canvas.scale(ppm, ppm)
        val left = world.cameraX - 2f
        val right = world.cameraX + viewWidth + 2f
        drawTerrain(canvas, world.terrain, world.cameraY, height / ppm, left, right)
        drawDigitizedSurfaces(canvas, world.terrain, left, right, time)
        drawDecorations(canvas, world.terrain, left, right)
        drawTrackMarks(canvas, world.trackMarks, left, right)
        drawGoalFlag(canvas, world, left, right)
        drawDistanceSigns(canvas, world, left, right)
        drawCoins(canvas, world, left, right)
        drawFuelCans(canvas, world, left, right)
        drawCrates(canvas, world)
        drawParticles(canvas, world)
        carArtist.draw(
            canvas, world.car, world.terrain, world.profile,
            showShadow = true,
            braking = false,
            detail = quality.detailScale,
            time = time,
            tuning = world.tuning,
            cosmetics = world.cosmetics,
            driver = world.driverCosmetics
        )
        drawPopups(canvas, world)
        canvas.restore()
        drawAtmosphericHaze(canvas, biome, width, height, quality.gradeStrength)
        backdrop.drawColorGrade(canvas, biome, width, height, quality.gradeStrength)
        backdrop.drawWeather(canvas, biome, width, height, time, quality.weatherScale, world.terrain.weather)
        foreground.draw(
            canvas, biome, width, height, time, world.cameraX,
            quality.detailScale * 0.9f
        )
        drawVignette(canvas, width, height)
    }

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
        quality: QualityLevel,
        pedalExponent: Float = com.qoder.climbcar.game.Controls.DEFAULT_EXPONENT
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
            quality.backdropLayers, quality.detailScale, world.terrain.dayPhase
        )

        canvas.save()
        // Subtle speed zoom keeps the horizon alive without disorienting the driver.
        val zoom = 1f + min(1f, world.car.speed / 32f) * 0.06f
        canvas.translate(width * 0.5f, height * 0.56f)
        canvas.scale(zoom, zoom)
        canvas.translate(-width * 0.5f, -height * 0.56f)
        val shakeAmount = if (accessibility.reducedMotion) 0f else world.shake * height * 0.012f
        val shakeX = sin(time * 71f) * shakeAmount
        val shakeY = cos(time * 53f) * shakeAmount * 0.6f
        canvas.translate(-world.cameraX * ppm + shakeX, -world.cameraY * ppm + shakeY)
        canvas.scale(ppm, ppm)

        val left = world.cameraX - 2f
        val right = world.cameraX + viewWidth + 2f
        drawTerrain(canvas, world.terrain, world.cameraY, height / ppm, left, right)
        drawDigitizedSurfaces(canvas, world.terrain, left, right, time)
        drawDecorations(canvas, world.terrain, left, right)
        drawTrackMarks(canvas, world.trackMarks, left, right)
        drawGoalFlag(canvas, world, left, right)
        drawDistanceSigns(canvas, world, left, right)
        drawCoins(canvas, world, left, right)
        drawFuelCans(canvas, world, left, right)
        drawCrates(canvas, world)
        drawParticles(canvas, world)
        drawGhost(canvas, world)
        carArtist.draw(
            canvas,
            world.car,
            world.terrain,
            world.profile,
            showShadow = true,
            braking = brake > 0.02f,
            detail = quality.detailScale,
            time = time,
            tuning = world.tuning,
            cosmetics = world.cosmetics,
            driver = world.driverCosmetics
        )
        drawPopups(canvas, world)

        canvas.restore()

        drawAtmosphericHaze(canvas, biome, width, height, quality.gradeStrength)
        backdrop.drawColorGrade(canvas, biome, width, height, quality.gradeStrength)
        backdrop.drawWeather(canvas, biome, width, height, time, quality.weatherScale, world.terrain.weather)
        if (quality.extraEffects && !accessibility.reducedMotion) drawSpeedLines(canvas, world, width, height)
        foreground.draw(
            canvas, biome, width, height, time, world.cameraX,
            quality.detailScale * if (world.state == GameState.RUNNING) 1f else 0.8f
        )
        drawVignette(canvas, width, height)

        drawHud(canvas, world, width, height, gas, brake, pedalExponent)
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

        // Five-stop earth gradient: sun-warmed topsoil, mid loam, cool damp base.
        val topSoil = when (biome) {
            Biome.MEADOW -> 0xFF7A5B3E.toInt()
            Biome.DESERT -> 0xFFC08A58.toInt()
            Biome.SNOW -> 0xFF6A7D8F.toInt()
            else -> 0xFF7A5B3E.toInt()
        }
        val terrainShaderFor = LinearGradient(
            0f, terrainTop, 0f, terrainBottom,
            intArrayOf(
                Atmosphere.lighten(topSoil, 0.14f),
                topSoil,
                biome.soilMid,
                Atmosphere.darken(biome.soilMid, 0.28f),
                Atmosphere.darken(biome.soilLow, 0.35f)
            ),
            floatArrayOf(0f, 0.16f, 0.44f, 0.74f, 1f),
            Shader.TileMode.CLAMP
        )
        terrainShader = terrainShaderFor
        terrainShaderBiome = biome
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
        drawSurfaceLighting(canvas, terrain, left, right)

        // Thin, broken turf/snow edge: a dark root crevice and a narrow sunlit
        // organic rim, kept irregular so the ground never reads as a cartoon
        // outline around a flat fill.
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.BUTT
        stroke.strokeJoin = Paint.Join.MITER
        stroke.color = Atmosphere.darken(biome.grassDark, 0.46f)
        stroke.strokeWidth = 0.105f
        canvas.drawPath(surfacePath, stroke)
        stroke.color = Atmosphere.darken(biome.grassDark, 0.12f)
        stroke.strokeWidth = 0.058f
        canvas.drawPath(surfacePath, stroke)
        stroke.color = biome.grass
        stroke.strokeWidth = 0.030f
        canvas.drawPath(surfacePath, stroke)
        // Broken sunlit rim clumps instead of a continuous neon line.
        val edgeStep = (quality.terrainStep * 2.2f).coerceIn(0.45f, 0.9f)
        var ex = floor(left / edgeStep) * edgeStep
        while (ex < right) {
            val h = hash01(ex * 4.13f + 6.7f)
            if (h > 0.30f) {
                val y1 = terrain.surfaceY(ex)
                val y2 = terrain.surfaceY(ex + edgeStep * (0.4f + h * 0.4f))
                stroke.strokeWidth = 0.014f + h * 0.012f
                stroke.color = withAlpha(biome.grassLight, (80 + h * 120).toInt())
                canvas.drawLine(ex, y1 - 0.012f, ex + edgeStep * (0.4f + h * 0.4f), y2 - 0.012f, stroke)
            }
            ex += edgeStep
        }

        if (quality.extraEffects) {
            drawSoilTexture(canvas, terrain, left, right, cameraY, viewHeight)
            drawTerrainDetails(canvas, terrain, left, right, cameraY, viewHeight)
        }
    }

    /**
     * Directional slope shading. Uses the sun direction (upper-right everywhere,
     * matching the sky sun and car highlights) to light slopes facing the sun and
     * darken the lee side just below the turf line.
     */
    private fun drawSurfaceLighting(
        canvas: Canvas,
        terrain: Terrain,
        left: Float,
        right: Float
    ) {
        if (quality.detailScale < 0.5f) return
        val step = (quality.terrainStep * 0.85f).coerceIn(0.25f, 0.72f)
        val lx = 0.62f
        val ly = -0.78f
        canvas.save()
        canvas.clipPath(terrainPath)
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.BUTT
        var x = left
        while (x < right) {
            val slope = terrain.slopeAt(x)
            val len = kotlin.math.sqrt(slope * slope + 1f)
            val nx = slope / len
            val ny = -1f / len
            val lit = (nx * lx + ny * ly).coerceIn(-1f, 1f)
            val y = terrain.surfaceY(x)
            stroke.strokeWidth = (0.42f + step * 0.16f)
            if (lit > 0f) {
                stroke.color = Color.argb((lit * 92).toInt().coerceIn(0, 92), 255, 232, 184)
            } else {
                stroke.color = Color.argb((-lit * 86).toInt().coerceIn(0, 86), 18, 22, 30)
            }
            val y2 = terrain.surfaceY(x + step)
            canvas.drawLine(x, y + 0.13f, x + step, y2 + 0.13f, stroke)
            // Thin specular rim exactly on the surface where the sun grazes it.
            if (lit > 0.25f && quality.detailScale > 0.8f) {
                stroke.strokeWidth = 0.028f
                stroke.color = Color.argb((lit * 120).toInt().coerceIn(0, 120), 255, 246, 214)
                canvas.drawLine(x, y - 0.015f, x + step, y2 - 0.015f, stroke)
            }
            x += step
        }
        canvas.restore()
    }

    /** Soft atmospheric perspective band over the mid-ground (fog near horizon). */
    private fun drawAtmosphericHaze(canvas: Canvas, biome: Biome, width: Float, height: Float, strength: Float) {
        val palette = Atmosphere.palette(biome)
        val horizon = height * Atmosphere.horizonFraction(biome)
        val top = horizon - height * 0.16f
        val bottom = horizon + height * 0.20f
        val a = ((0x26 + 0x1A * Atmosphere.ambientAlpha(biome) / 44f) * strength.coerceIn(0.4f, 1.1f)).toInt().coerceIn(8, 64)
        val shader = LinearGradient(
            0f, top, 0f, bottom,
            intArrayOf(
                withAlpha(palette.haze, 0),
                withAlpha(palette.haze, a),
                withAlpha(palette.haze, (a * 0.35f).toInt())
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        fill.shader = shader
        canvas.drawRect(0f, top, width, bottom, fill)
        fill.shader = null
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
        val bands = when {
            quality.detailScale > 1.2f -> 7
            quality.detailScale > 0.95f -> 6
            quality.detailScale > 0.7f -> 5
            else -> 3
        }
        val step = (quality.terrainStep * 2.4f).coerceIn(0.55f, 1.2f)
        // Earthy, desaturated strata palette per route: dark organic topsoil,
        // pale silt/clay bands, iron-stained seams and cool damp base rock.
        val bandColors = when (biome) {
            Biome.MEADOW -> intArrayOf(
                0xFF3A281B.toInt(), 0xFF8C6E4D.toInt(), 0xFF5A4030.toInt(),
                0xFFA98A62.toInt(), 0xFF473325.toInt(), 0xFF75593E.toInt(), 0xFF2F2218.toInt()
            )
            Biome.DESERT -> intArrayOf(
                0xFF6F3D28.toInt(), 0xFFC6915E.toInt(), 0xFF8E5034.toInt(),
                0xFFD8A973.toInt(), 0xFF5B3022.toInt(), 0xFFAB7448.toInt(), 0xFF4A291D.toInt()
            )
            Biome.SNOW -> intArrayOf(
                0xFF344656.toInt(), 0xFF7E97AA.toInt(), 0xFF566E82.toInt(),
                0xFF9FB7C9.toInt(), 0xFF2B3B49.toInt(), 0xFF6C8598.toInt(), 0xFF22313D.toInt()
            )
            else -> intArrayOf(0xFF3A281B.toInt(), 0xFF8C6E4D.toInt(), 0xFF5A4030.toInt(), 0xFFA98A62.toInt(), 0xFF473325.toInt(), 0xFF75593E.toInt(), 0xFF2F2218.toInt())
        }
        val seamDark = when (biome) {
            Biome.MEADOW -> 0xFF1C120B.toInt()
            Biome.DESERT -> 0xFF3A1E14.toInt()
            Biome.SNOW -> 0xFF17232E.toInt()
            else -> 0xFF1C120B.toInt()
        }
        val seamLight = when (biome) {
            Biome.MEADOW -> 0xFFE0C496.toInt()
            Biome.DESERT -> 0xFFF2D0A0.toInt()
            Biome.SNOW -> 0xFFDCEBF6.toInt()
            else -> 0xFFE0C496.toInt()
        }
        canvas.save()
        canvas.clipPath(terrainPath)
        val totalDepth = (bottom - terrain.surfaceY(left)).coerceAtLeast(2f)
        var depthCursor = 0.42f
        for (band in 0 until bands) {
            val thickness = (0.55f + band * 0.22f + (totalDepth * 0.055f)).coerceAtMost(totalDepth * 0.30f)
            val yTop = depthCursor
            val yBottom = depthCursor + thickness
            depthCursor = yBottom
            tempPath.reset()
            var x = left
            var first = true
            while (x <= right) {
                val jag = hash01(x * 0.73f + band * 17.1f) - 0.5f
                val y = terrain.surfaceY(x) + yTop +
                    sin(x * 0.19f + band * 2.1f) * 0.14f +
                    sin(x * 0.07f + band * 1.3f) * 0.26f +
                    jag * 0.10f
                if (first) { tempPath.moveTo(x, y); first = false } else tempPath.lineTo(x, y)
                x += step
            }
            // Return along the bottom boundary of the strip so each stratum has
            // real thickness instead of stacking translucent fills.
            x = right
            while (x >= left) {
                val jag = hash01(x * 0.91f + band * 9.7f + 3.1f) - 0.5f
                val y = terrain.surfaceY(x) + yBottom +
                    sin(x * 0.17f + band * 2.6f + 0.5f) * 0.16f +
                    sin(x * 0.05f + band * 1.1f) * 0.24f +
                    jag * 0.12f
                tempPath.lineTo(x, y)
                x -= step
            }
            tempPath.close()
            val color = bandColors[band % bandColors.size]
            fill.color = withAlpha(color, if (quality.detailScale > 0.8f) 232 else 200)
            canvas.drawPath(tempPath, fill)

            // Shadowed upper seam + sunlit lower lip sculpt each layer.
            stroke.style = Paint.Style.STROKE
            stroke.strokeCap = Paint.Cap.BUTT
            stroke.strokeJoin = Paint.Join.MITER
            stroke.strokeWidth = 0.030f
            stroke.color = withAlpha(seamDark, 180)
            canvas.drawPath(tempPath, stroke)
            if (quality.detailScale > 0.7f) {
                canvas.save()
                canvas.translate(0f, thickness * 0.82f)
                stroke.strokeWidth = 0.012f
                stroke.color = withAlpha(seamLight, 95)
                canvas.drawPath(tempPath, stroke)
                canvas.restore()
            }
        }

        // Fine sedimentary laminations: alternating dark/bright beds with a
        // slight irregular wobble, not ruler-straight lines.
        if (quality.detailScale > 0.72f) {
            val lanes = if (quality.detailScale > 1.05f) 18 else 11
            stroke.style = Paint.Style.STROKE
            stroke.strokeCap = Paint.Cap.BUTT
            for (lane in 0 until lanes) {
                val depth = 0.26f + lane * (0.36f + (lane % 3) * 0.05f)
                val bright = lane % 2 == 0
                tempPath.reset()
                var x = left
                var first = true
                while (x <= right) {
                    val wobble = sin(x * 0.17f + lane * 1.9f) * 0.11f +
                        sin(x * 0.51f + lane * 3.1f) * 0.030f +
                        (hash01(x * 1.31f + lane * 7.3f) - 0.5f) * 0.045f
                    val y = terrain.surfaceY(x) + depth + wobble
                    if (first) { tempPath.moveTo(x, y); first = false } else tempPath.lineTo(x, y)
                    x += step * 1.35f
                }
                stroke.strokeWidth = 0.014f + (lane % 4) * 0.008f
                stroke.color = if (bright) {
                    withAlpha(seamLight, (34 + (lane % 4) * 12).coerceAtMost(84))
                } else {
                    withAlpha(seamDark, (42 + (lane % 3) * 12).coerceAtMost(88))
                }
                canvas.drawPath(tempPath, stroke)
            }
        }

        // Erosion grooves/rills carved down the cut face: dark gouge with a
        // lit opposite lip so they read as depth, not painted lines.
        if (quality.detailScale > 0.78f) {
            val rillStep = if (quality.detailScale > 1.05f) 1.9f else 2.7f
            var rx = floor(left / rillStep) * rillStep
            while (rx < right) {
                val h = hash01(rx * 2.73f + 7.1f)
                val h2 = hash01(rx * 5.19f + 1.4f)
                val topY = terrain.surfaceY(rx) + 0.30f + h * 0.55f
                val len = (0.65f + h2 * 1.55f).coerceAtMost(totalDepth * 0.55f)
                val drift = (h - 0.5f) * 0.34f
                stroke.style = Paint.Style.STROKE
                stroke.strokeCap = Paint.Cap.ROUND
                stroke.strokeJoin = Paint.Join.ROUND
                stroke.strokeWidth = 0.044f + h2 * 0.026f
                stroke.color = withAlpha(seamDark, (165 + h2 * 65).toInt())
                tempPath.reset()
                tempPath.moveTo(rx, topY)
                tempPath.quadTo(rx + drift * 0.5f, topY + len * 0.48f, rx + drift, topY + len)
                canvas.drawPath(tempPath, stroke)
                canvas.save()
                canvas.translate(0.045f + h2 * 0.02f, 0.012f)
                stroke.strokeWidth = 0.014f
                stroke.color = withAlpha(seamLight, 92)
                canvas.drawPath(tempPath, stroke)
                canvas.restore()
                // Branch crack.
                stroke.strokeWidth = 0.018f
                stroke.color = withAlpha(seamDark, 120)
                canvas.drawLine(
                    rx + drift * 0.5f, topY + len * 0.48f,
                    rx + drift * 0.5f + (h - 0.5f) * 0.33f, topY + len * 0.48f + 0.22f, stroke
                )
                rx += rillStep
            }
        }

        // Embedded angular rock chunks in the cut face: faceted polygons with a
        // cast shadow, lit sunward facet and dark underside.
        if (quality.detailScale > 0.68f) {
            val rockSpacing = if (quality.detailScale > 1.05f) 1.45f else 1.95f
            var chunkX = floor(left / rockSpacing) * rockSpacing
            while (chunkX < right) {
                val h = hash01(chunkX * 4.61f + 6.9f)
                val h2 = hash01(chunkX * 1.39f + 3.3f)
                if (h > 0.34f) {
                    val cy = terrain.surfaceY(chunkX) + 0.55f + h2 * (totalDepth * 0.62f)
                    if (cy < bottom) {
                        val cw = (0.11f + h * 0.17f) * (0.8f + quality.detailScale * 0.25f)
                        val ch = cw * (0.58f + h2 * 0.36f)
                        val base = when (biome) {
                            Biome.MEADOW -> 0xFF6F6152.toInt()
                            Biome.DESERT -> 0xFFA97850.toInt()
                            Biome.SNOW -> 0xFF6B8294.toInt()
                            else -> 0xFF6F6152.toInt()
                        }
                        // Soft cast shadow down-left.
                        fill.color = withAlpha(0xFF070504.toInt(), 135)
                        canvas.save()
                        canvas.translate(chunkX - cw * 0.34f, cy + ch * 0.42f)
                        canvas.scale(1.45f, 0.52f)
                        canvas.drawCircle(0f, 0f, cw, fill)
                        canvas.restore()
                        // Base polygon (6 vertices, deterministic).
                        tempPath.reset()
                        for (v in 0 until 6) {
                            val a = v * (2f * PI.toFloat() / 6f) + h * 2.4f
                            val rr = cw * (0.82f + hash01(chunkX * (v + 1.7f) + v * 3.1f) * 0.26f)
                            val px = chunkX + kotlin.math.cos(a) * rr
                            val py = cy + kotlin.math.sin(a) * rr * (ch / cw)
                            if (v == 0) tempPath.moveTo(px, py) else tempPath.lineTo(px, py)
                        }
                        tempPath.close()
                        fill.color = withAlpha(Atmosphere.darken(base, 0.34f), 236)
                        canvas.drawPath(tempPath, fill)
                        // Sunlit upper-right facet.
                        tempPath.reset()
                        tempPath.moveTo(chunkX - cw * 0.42f, cy - ch * 0.10f)
                        tempPath.lineTo(chunkX - cw * 0.12f, cy - ch * 0.68f)
                        tempPath.lineTo(chunkX + cw * 0.54f, cy - ch * 0.52f)
                        tempPath.lineTo(chunkX + cw * 0.76f, cy - ch * 0.04f)
                        tempPath.lineTo(chunkX + cw * 0.16f, cy + ch * 0.18f)
                        tempPath.close()
                        fill.color = withAlpha(Atmosphere.lighten(base, 0.20f), 236)
                        canvas.drawPath(tempPath, fill)
                        // Bright crown bevel.
                        fill.color = withAlpha(Atmosphere.lighten(base, 0.48f), 195)
                        tempPath.reset()
                        tempPath.moveTo(chunkX - cw * 0.08f, cy - ch * 0.62f)
                        tempPath.lineTo(chunkX + cw * 0.50f, cy - ch * 0.48f)
                        tempPath.lineTo(chunkX + cw * 0.62f, cy - ch * 0.22f)
                        tempPath.lineTo(chunkX + cw * 0.10f, cy - ch * 0.36f)
                        tempPath.close()
                        canvas.drawPath(tempPath, fill)
                        // Fracture line across the rock.
                        stroke.style = Paint.Style.STROKE
                        stroke.strokeWidth = 0.014f
                        stroke.color = withAlpha(0xFF17120D.toInt(), 155)
                        canvas.drawLine(chunkX - cw * 0.18f, cy - ch * 0.50f, chunkX + cw * 0.16f, cy + ch * 0.18f, stroke)
                    }
                }
                chunkX += rockSpacing
            }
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
        val step = if (quality.detailScale > 1.1f) 0.72f else if (quality.detailScale > 0.8f) 1.10f else 1.75f

        // Broad damp/dry soil mottling breaks up the gradient into organic patches.
        if (quality.detailScale > 0.55f) {
            val patchStep = 3.4f
            var mx = floor(left / patchStep) * patchStep
            while (mx < right) {
                val h = hash01(mx * 3.77f + 8.2f)
                val h2 = hash01(mx * 1.93f + 2.4f)
                val depth = 0.55f + h2 * 2.6f
                val py = terrain.surfaceY(mx) + depth
                if (py in top - 0.5f..bottom + 0.5f) {
                    val pw = 1.1f + h * 1.5f
                    val ph = 0.26f + h2 * 0.42f
                    val tint = when (biome) {
                        Biome.MEADOW -> if (h > 0.5f) 0xFFD8B98A.toInt() else 0xFF2E2118.toInt()
                        Biome.DESERT -> if (h > 0.5f) 0xFFF0C68D.toInt() else 0xFF7E4A2C.toInt()
                        Biome.SNOW -> if (h > 0.5f) 0xFFDCEAF5.toInt() else 0xFF34475A.toInt()
                        else -> if (h > 0.5f) 0xFFD8B98A.toInt() else 0xFF2E2118.toInt()
                    }
                    fill.color = withAlpha(tint, (14 + h * 16).toInt())
                    canvas.drawOval(mx - pw, py - ph, mx + pw, py + ph, fill)
                }
                mx += patchStep
            }
        }

        // Fine gravel band just below the turf: dense, cheap, destroys the flat-vector look.
        if (quality.detailScale > 0.65f) {
            var gx = floor(left / 0.26f) * 0.26f
            while (gx < right) {
                val h = hash01(gx * 9.17f + 3.1f)
                val surf = terrain.surfaceY(gx)
                for (layer in 0 until 4) {
                    val h2 = hash01(gx * 2.33f + layer * 7.7f + 1.4f)
                    if (h2 > 0.30f) {
                        val gy = surf + 0.08f + layer * 0.11f + h * 0.26f
                        if (gy in top..bottom) {
                            val gs = (0.014f + h2 * 0.036f) * (0.7f + quality.detailScale * 0.32f)
                            fill.color = when (biome) {
                                Biome.MEADOW -> withAlpha(if (h2 > 0.68f) 0xFFD2B88E.toInt() else 0xFF3A2919.toInt(), (80 + h2 * 100).toInt())
                                Biome.DESERT -> withAlpha(if (h2 > 0.68f) 0xFFF3CD96.toInt() else 0xFF7A4A29.toInt(), (80 + h2 * 100).toInt())
                                Biome.SNOW -> withAlpha(if (h2 > 0.68f) 0xFFF0F7FC.toInt() else 0xFF40556A.toInt(), (80 + h2 * 100).toInt())
                                else -> withAlpha(if (h2 > 0.68f) 0xFFD2B88E.toInt() else 0xFF3A2919.toInt(), (80 + h2 * 100).toInt())
                            }
                            canvas.drawOval(gx - gs, gy - gs * 0.55f, gx + gs, gy + gs * 0.42f, fill)
                            // Lit top face follows the sun from upper-right.
                            fill.color = withAlpha(0xFFFFF2D8.toInt(), (44 + h2 * 50).toInt())
                            canvas.drawOval(gx + gs * 0.05f, gy - gs * 0.50f, gx + gs * 0.72f, gy - gs * 0.15f, fill)
                        }
                    }
                }
                gx += 0.26f
            }
        }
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
                    val size = (0.070f + h2 * 0.125f) * (0.75f + quality.propScale * 0.35f)
                    fill.color = when (biome) {
                        Biome.MEADOW -> 0xFF6B5A47.toInt()
                        Biome.DESERT -> 0xFFB08050.toInt()
                        Biome.SNOW -> 0xFF7A8B9B.toInt()
                        else -> 0xFF6B5A47.toInt()
                    }
                    fill.alpha = (90 + h2 * 70).toInt().coerceAtMost(190)
                    canvas.drawOval(x - size, y - size * 0.62f, x + size, y + size * 0.5f, fill)
                    fill.color = when (biome) {
                        Biome.MEADOW -> 0xFF9A8871.toInt()
                        Biome.DESERT -> 0xFFD8B183.toInt()
                        Biome.SNOW -> 0xFFB6C6D3.toInt()
                        else -> 0xFF9A8871.toInt()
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

        // Full-depth granular grain: 2D deterministic speckles so the entire
        // earth cross-section reads as real soil, not a smooth gradient.
        if (quality.detailScale > 0.6f) {
            val cell = if (quality.detailScale > 1.05f) 0.14f else if (quality.detailScale > 0.85f) 0.19f else 0.32f
            val cols = ((right - left) / cell).toInt() + 1
            val rows = ((viewHeight + 1.5f) / cell).toInt() + 1
            for (col in 0 until cols) {
                val wx = floor(left / cell) * cell + col * cell
                val surf = terrain.surfaceY(wx)
                for (row in 0 until rows) {
                    val h = hash01(wx * 7.13f + row * 3.71f + 1.7f)
                    if (h < 0.20f) continue
                    val h2 = hash01(wx * 2.27f + row * 9.13f + 4.3f)
                    val wy = surf + 0.30f + row * cell + h2 * cell * 0.9f
                    if (wy < top || wy > bottom) continue
                    val size = (0.010f + hash01(wx + row * 1.7f) * 0.042f) * (0.7f + quality.detailScale * 0.38f)
                    val light = h > 0.74f
                    val color = when (biome) {
                        Biome.MEADOW -> if (light) 0xFFC6A77A.toInt() else 0xFF281A11.toInt()
                        Biome.DESERT -> if (light) 0xFFF0CA95.toInt() else 0xFF6E4128.toInt()
                        Biome.SNOW -> if (light) 0xFFE4EFF8.toInt() else 0xFF293A4A.toInt()
                        else -> if (light) 0xFFC6A77A.toInt() else 0xFF281A11.toInt()
                    }
                    // Angular grit/hatch strokes: tiny broken slivers at varied
                    // angles instead of round cartoon dots.
                    val angle = hash01(wx * 3.1f + row * 5.7f) * PI.toFloat()
                    val dx = kotlin.math.cos(angle) * size * 1.55f
                    val dy = kotlin.math.sin(angle) * size * 0.85f
                    stroke.style = Paint.Style.STROKE
                    stroke.strokeCap = Paint.Cap.BUTT
                    stroke.strokeWidth = 0.012f + h * 0.024f
                    stroke.color = withAlpha(color, (70 + h * 100).toInt().coerceAtMost(195))
                    canvas.drawLine(wx - dx, wy - dy, wx + dx, wy + dy, stroke)
                    if (h2 > 0.58f) {
                        stroke.strokeWidth = 0.009f
                        stroke.color = withAlpha(0xFFFFF0D4.toInt(), (34 + h * 44).toInt())
                        canvas.drawLine(
                            wx - dx * 0.2f + 0.01f, wy - dy * 0.2f - 0.012f,
                            wx + dx * 0.85f + 0.01f, wy + dy * 0.85f - 0.012f, stroke
                        )
                    }
                    // Second offset mineral fleck fills the inter-grain gaps.
                    val angle2 = angle + 1.15f
                    val sx2 = kotlin.math.cos(angle2) * size * 0.9f
                    val sy2 = kotlin.math.sin(angle2) * size * 0.55f
                    stroke.strokeWidth = 0.010f + (1f - h) * 0.016f
                    stroke.color = withAlpha(
                        if (h2 > 0.5f) color else 0xFFFFF0D4.toInt(),
                        (40 + h2 * 62).toInt()
                    )
                    canvas.drawLine(wx + 0.03f - sx2, wy + 0.025f - sy2, wx + 0.03f + sx2, wy + 0.025f + sy2, stroke)
                }
            }
        }

        // Dense gravel just under the surface: little clustered stones that make
        // the topsoil read as rough ground even at phone resolution.
        if (quality.detailScale > 0.7f) {
            var px2 = floor(left / 0.17f) * 0.17f
            while (px2 < right) {
                val h = hash01(px2 * 11.3f + 4.7f)
                val h2 = hash01(px2 * 3.19f + 8.1f)
                if (h > 0.42f) {
                    val sy = terrain.surfaceY(px2)
                    val py = sy + 0.10f + h2 * 0.55f
                    if (py in top..bottom) {
                        val ps = (0.020f + h * 0.045f) * (0.75f + quality.detailScale * 0.3f)
                        val base = when (biome) {
                            Biome.MEADOW -> if (h2 > 0.55f) 0xFF8F7A60.toInt() else 0xFF51402E.toInt()
                            Biome.DESERT -> if (h2 > 0.55f) 0xFFD9AE79.toInt() else 0xFF93613A.toInt()
                            Biome.SNOW -> if (h2 > 0.55f) 0xFFCBD9E4.toInt() else 0xFF4A5F71.toInt()
                            else -> if (h2 > 0.55f) 0xFF8F7A60.toInt() else 0xFF51402E.toInt()
                        }
                        fill.color = withAlpha(0x33000000, 140)
                        canvas.drawOval(px2 - ps * 1.2f, py + ps * 0.10f, px2 + ps * 0.9f, py + ps * 0.85f, fill)
                        fill.color = withAlpha(base, 235)
                        canvas.drawOval(px2 - ps, py - ps * 0.62f, px2 + ps, py + ps * 0.58f, fill)
                        fill.color = withAlpha(Atmosphere.lighten(base, 0.40f), 200)
                        canvas.drawOval(px2 - ps * 0.28f, py - ps * 0.55f, px2 + ps * 0.68f, py - ps * 0.10f, fill)
                    }
                }
                px2 += 0.17f
            }
        }

        // Medium embedded angular stones scattered through the soil: faceted
        // polygons with a cast shadow, lit face and fracture, not round dots.
        if (quality.detailScale > 0.65f) {
            var chunkX = floor(left / 1.75f) * 1.75f
            while (chunkX < right) {
                val h = hash01(chunkX * 4.61f + 6.9f)
                val h2 = hash01(chunkX * 1.39f + 3.3f)
                if (h > 0.40f) {
                    val cy = terrain.surfaceY(chunkX) + 0.45f + h2 * (viewHeight * 0.62f)
                    if (cy in top..bottom) {
                        val cw = (0.075f + h * 0.12f) * (0.8f + quality.detailScale * 0.25f)
                        val ch = cw * (0.55f + h2 * 0.35f)
                        val rockBase = when (biome) {
                            Biome.MEADOW -> 0xFF75665A.toInt()
                            Biome.DESERT -> 0xFFB07E56.toInt()
                            Biome.SNOW -> 0xFF72899C.toInt()
                            else -> 0xFF75665A.toInt()
                        }
                        // Grounded cast shadow lower-left.
                        fill.color = withAlpha(0xFF070504.toInt(), 120)
                        canvas.save()
                        canvas.translate(chunkX - cw * 0.30f, cy + ch * 0.40f)
                        canvas.scale(1.35f, 0.40f)
                        canvas.drawCircle(0f, 0f, cw, fill)
                        canvas.restore()
                        // Dark base shard.
                        tempPath.reset()
                        tempPath.moveTo(chunkX - cw, cy + ch * 0.15f)
                        tempPath.lineTo(chunkX - cw * 0.62f, cy - ch * 0.62f)
                        tempPath.lineTo(chunkX + cw * 0.10f, cy - ch * 0.78f)
                        tempPath.lineTo(chunkX + cw * 0.78f, cy - ch * 0.30f)
                        tempPath.lineTo(chunkX + cw * 0.90f, cy + ch * 0.28f)
                        tempPath.lineTo(chunkX + cw * 0.10f, cy + ch * 0.66f)
                        tempPath.lineTo(chunkX - cw * 0.55f, cy + ch * 0.52f)
                        tempPath.close()
                        fill.color = withAlpha(Atmosphere.darken(rockBase, 0.28f), 228)
                        canvas.drawPath(tempPath, fill)
                        // Sunlit upper-right facet.
                        tempPath.reset()
                        tempPath.moveTo(chunkX - cw * 0.55f, cy - ch * 0.52f)
                        tempPath.lineTo(chunkX + cw * 0.10f, cy - ch * 0.75f)
                        tempPath.lineTo(chunkX + cw * 0.74f, cy - ch * 0.28f)
                        tempPath.lineTo(chunkX + cw * 0.22f, cy - ch * 0.06f)
                        tempPath.lineTo(chunkX - cw * 0.42f, cy - ch * 0.12f)
                        tempPath.close()
                        fill.color = withAlpha(Atmosphere.lighten(rockBase, 0.22f), 224)
                        canvas.drawPath(tempPath, fill)
                        // Glinting crown edge.
                        fill.color = withAlpha(Atmosphere.lighten(rockBase, 0.50f), 180)
                        tempPath.reset()
                        tempPath.moveTo(chunkX - cw * 0.05f, cy - ch * 0.62f)
                        tempPath.lineTo(chunkX + cw * 0.56f, cy - ch * 0.30f)
                        tempPath.lineTo(chunkX + cw * 0.34f, cy - ch * 0.16f)
                        tempPath.lineTo(chunkX - cw * 0.20f, cy - ch * 0.42f)
                        tempPath.close()
                        canvas.drawPath(tempPath, fill)
                        if (h2 > 0.55f) {
                            stroke.style = Paint.Style.STROKE
                            stroke.strokeWidth = 0.013f
                            stroke.color = withAlpha(0xFF17120D.toInt(), 145)
                            canvas.drawLine(chunkX - cw * 0.12f, cy - ch * 0.55f, chunkX + cw * 0.12f, cy + ch * 0.38f, stroke)
                        }
                    }
                }
                chunkX += 1.75f
            }
        }

        // Macro angular rock chips + chipped aggregate for close-up readings:
        // each chip has a dark cast face and a sunlit upper facet.
        if (quality.detailScale > 0.9f) {
            val chipCols = ((right - left) / 0.55f).toInt() + 1
            val chipRows = ((viewHeight + 1.5f) / 0.34f).toInt() + 1
            val chipBaseX = floor(left / 0.55f) * 0.55f
            for (col in 0 until chipCols) {
                val wx = chipBaseX + col * 0.55f
                val surf = terrain.surfaceY(wx)
                for (row in 0 until chipRows) {
                    val h = hash01(wx * 5.73f + row * 4.19f + 2.3f)
                    if (h < 0.55f) continue
                    val h2 = hash01(wx * 2.11f + row * 8.63f + 6.1f)
                    val wy = surf + 0.25f + row * 0.34f + h2 * 0.26f
                    if (wy < top || wy > bottom) continue
                    val cw = (0.026f + h * 0.052f) * (0.7f + quality.detailScale * 0.35f)
                    val ch = cw * (0.52f + h2 * 0.38f)
                    val base = when (biome) {
                        Biome.MEADOW -> if (h2 > 0.5f) 0xFF86745E.toInt() else 0xFF4A3A2A.toInt()
                        Biome.DESERT -> if (h2 > 0.5f) 0xFFCBA070.toInt() else 0xFF7A4F31.toInt()
                        Biome.SNOW -> if (h2 > 0.5f) 0xFFB9CAD8.toInt() else 0xFF43586B.toInt()
                        else -> if (h2 > 0.5f) 0xFF86745E.toInt() else 0xFF4A3A2A.toInt()
                    }
                    // Cast shadow lower-left.
                    fill.color = withAlpha(0xFF070504.toInt(), 150)
                    canvas.save()
                    canvas.translate(wx - cw * 0.32f, wy + ch * 0.32f)
                    canvas.scale(1.4f, 0.52f)
                    canvas.drawCircle(0f, 0f, cw, fill)
                    canvas.restore()
                    // Angular chip body.
                    tempPath.reset()
                    tempPath.moveTo(wx - cw, wy + ch * 0.10f)
                    tempPath.lineTo(wx - cw * 0.52f, wy - ch * 0.56f)
                    tempPath.lineTo(wx + cw * 0.30f, wy - ch * 0.72f)
                    tempPath.lineTo(wx + cw * 0.92f, wy - ch * 0.08f)
                    tempPath.lineTo(wx + cw * 0.42f, wy + ch * 0.58f)
                    tempPath.lineTo(wx - cw * 0.46f, wy + ch * 0.48f)
                    tempPath.close()
                    fill.color = withAlpha(Atmosphere.darken(base, 0.24f), 235)
                    canvas.drawPath(tempPath, fill)
                    // Lit facet.
                    tempPath.reset()
                    tempPath.moveTo(wx - cw * 0.42f, wy - ch * 0.42f)
                    tempPath.lineTo(wx + cw * 0.28f, wy - ch * 0.66f)
                    tempPath.lineTo(wx + cw * 0.80f, wy - ch * 0.10f)
                    tempPath.lineTo(wx + cw * 0.20f, wy + ch * 0.10f)
                    tempPath.close()
                    fill.color = withAlpha(Atmosphere.lighten(base, 0.32f), 235)
                    canvas.drawPath(tempPath, fill)
                    stroke.style = Paint.Style.STROKE
                    stroke.strokeCap = Paint.Cap.BUTT
                    stroke.strokeWidth = 0.008f
                    stroke.color = withAlpha(0xFFFFF4DE.toInt(), 120)
                    canvas.drawLine(wx - cw * 0.28f, wy - ch * 0.40f, wx + cw * 0.48f, wy - ch * 0.24f, stroke)
                }
            }
            // Long jagged erosion grooves/fractures cutting across the cut face.
            var grooveX = floor(left / 0.95f) * 0.95f
            while (grooveX < right) {
                val g = hash01(grooveX * 3.91f + 7.3f)
                val g2 = hash01(grooveX * 1.57f + 2.9f)
                if (g > 0.35f) {
                    val startY = terrain.surfaceY(grooveX) + 0.35f + g2 * 0.6f
                    val len = 0.55f + g * 1.3f
                    stroke.style = Paint.Style.STROKE
                    stroke.strokeCap = Paint.Cap.BUTT
                    stroke.strokeJoin = Paint.Join.MITER
                    stroke.strokeWidth = 0.035f + g2 * 0.025f
                    stroke.color = withAlpha(0xFF120C08.toInt(), 175)
                    tempPath.reset()
                    tempPath.moveTo(grooveX, startY)
                    tempPath.lineTo(grooveX + 0.10f * (g2 - 0.5f), startY + len * 0.35f)
                    tempPath.lineTo(grooveX - 0.06f, startY + len * 0.68f)
                    tempPath.lineTo(grooveX + 0.14f * (g - 0.5f), startY + len)
                    canvas.drawPath(tempPath, stroke)
                    canvas.save()
                    canvas.translate(0.045f, 0.022f)
                    stroke.strokeWidth = 0.014f
                    stroke.color = withAlpha(0xFFFFEDD0.toInt(), 105)
                    canvas.drawPath(tempPath, stroke)
                    canvas.restore()
                }
                grooveX += 0.95f
            }
        }

        when (biome) {
            Biome.MEADOW -> {
                // Dry cracks in the exposed soil faces.
                var crackX = floor(left / 3.7f) * 3.7f
                while (crackX < right) {
                    val seed = hash01(crackX * 6.1f + 2.9f)
                    if (seed > 0.55f) {
                        val ground = terrain.surfaceY(crackX)
                        stroke.style = Paint.Style.STROKE
                        stroke.strokeWidth = 0.018f
                        stroke.color = withAlpha(0xFF2A1D13.toInt(), (55 + seed * 55).toInt())
                        tempPath.reset()
                        tempPath.moveTo(crackX, ground + 0.42f + seed * 0.3f)
                        tempPath.lineTo(crackX + 0.09f, ground + 0.68f + seed * 0.3f)
                        tempPath.lineTo(crackX - 0.02f, ground + 0.95f + seed * 0.35f)
                        canvas.drawPath(tempPath, stroke)
                        canvas.drawLine(crackX + 0.09f, ground + 0.68f + seed * 0.3f, crackX + 0.22f, ground + 0.76f + seed * 0.28f, stroke)
                    }
                    crackX += 3.7f
                }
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
            else -> Unit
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

        // Short dense turf fringe right on the surface.
        if (d > 0.7f) {
            var fx = floor(left / 0.14f) * 0.14f
            val fringeBase = when (biome) {
                Biome.MEADOW -> biome.grass
                Biome.DESERT -> 0xFFC8A267.toInt()
                Biome.SNOW -> 0xFFEAF3FA.toInt()
                else -> biome.grass
            }
            while (fx < right) {
                val h = hash01(fx * 17.3f + 2.9f)
                val sy = terrain.surfaceY(fx)
                if (sy in top - 1f..bottom + 1f && h > 0.25f) {
                    val len = (0.055f + h * 0.12f) * (0.8f + d * 0.25f)
                    val sway2 = sin(simTime * 1.7f + fx * 0.9f) * 0.020f
                    stroke.style = Paint.Style.STROKE
                    stroke.strokeCap = Paint.Cap.ROUND
                    stroke.strokeWidth = 0.013f + h * 0.010f
                    stroke.color = withAlpha(
                        if (h > 0.65f) Atmosphere.lighten(fringeBase, 0.18f) else if (biome == Biome.MEADOW) biome.grassDark else Atmosphere.darken(fringeBase, 0.22f),
                        (160 + h * 85).toInt().coerceAtMost(245)
                    )
                    canvas.drawLine(fx, sy + 0.01f, fx + (h - 0.5f) * 0.035f + sway2, sy - len, stroke)
                }
                fx += 0.14f
            }
        }

        // Dense grass tufts / dry stubble along the surface.
        var x = floor(left / 0.46f) * 0.46f
        while (x < right) {
            val surface = terrain.surfaceY(x)
            if (surface in top - 1f..bottom + 1f) {
                val h = hash01(x * 1.71f + 3.3f)
                if (h > 0.30f) {
                    // Soft contact shadow under each tuft.
                    if (d > 0.75f) {
                        fill.color = 0x33000000
                        canvas.drawOval(x - 0.06f, surface - 0.012f, x + 0.09f, surface + 0.035f, fill)
                    }
                    stroke.style = Paint.Style.STROKE
                    stroke.strokeCap = Paint.Cap.ROUND
                    val sheen = when (biome) {
                        Biome.MEADOW -> if (surface < top + 1f || surface > bottom - 1f) 0 else 1
                        else -> 1
                    }
                    val blades = if (d > 1.05f) 6 else 5
                    val sway = sin(simTime * 1.55f + x * 0.73f) * (0.045f + h * 0.035f)
                    for (i in 0 until blades) {
                        val offset = (i - (blades - 1) * 0.5f) * 0.026f
                        val tall = 0.09f + h * 0.20f + (i % 3) * 0.042f
                        val lean = (i - 2f) * 0.024f + (h - 0.5f) * 0.025f
                        val bend = sway * (0.45f + (i % 3) * 0.28f) * sheen
                        stroke.strokeWidth = 0.013f + h * 0.008f
                        val base = when (biome) {
                            Biome.SNOW -> 0xFF6F8A99.toInt()
                            Biome.DESERT -> 0xFF9A7442.toInt()
                            else -> if (i % 2 == 0) biome.grassDark else biome.grass
                        }
                        stroke.color = withAlpha(base, (110 + h * 100).toInt().coerceAtMost(230))
                        tempPath.reset()
                        tempPath.moveTo(x + offset, surface - 0.005f)
                        tempPath.quadTo(
                            x + offset + lean * 0.45f, surface - tall * 0.55f,
                            x + offset + lean + bend, surface - tall
                        )
                        canvas.drawPath(tempPath, stroke)
                        if (d > 1.0f && i % 3 == 1) {
                            stroke.strokeWidth = 0.007f
                            stroke.color = withAlpha(Atmosphere.lighten(base, 0.45f), (100 + h * 80).toInt().coerceAtMost(200))
                            canvas.drawLine(
                                x + offset + lean * 0.5f, surface - tall * 0.5f,
                                x + offset + lean + bend, surface - tall,
                                stroke
                            )
                        }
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
            x += 0.46f
        }

        // Surface outcrops and boulders: angular fractured rock polygons with
        // cast shadows, sunlit facets, dark cracks and lichen/snow caps.
        var rockX = floor(left / 4.6f) * 4.6f
        while (rockX < right) {
            val h = hash01(rockX * 3.17f + 9.2f)
            if (h > 0.40f) {
                val surface = terrain.surfaceY(rockX)
                val size = (0.11f + h * 0.24f) * (0.85f + quality.propScale * 0.20f)
                val rockBase = when (biome) {
                    Biome.SNOW -> 0xFF72828F.toInt()
                    Biome.DESERT -> 0xFF8F6241.toInt()
                    else -> 0xFF6E6257.toInt()
                }
                fill.shader = null
                // Long cast shadow down-left (away from upper-right sun).
                fill.color = withAlpha(0xFF050403.toInt(), 165)
                canvas.save()
                canvas.translate(rockX - size * 0.48f, surface + size * 0.24f)
                canvas.rotate(-4f)
                canvas.scale(1.55f, 0.30f)
                canvas.drawCircle(0f, 0f, size, fill)
                canvas.restore()
                // Base rock mass (7-sided irregular polygon).
                tempPath.reset()
                val rocks = 7
                for (v in 0 until rocks) {
                    val a = PI.toFloat() * (0.95f + v * 1.72f / rocks)
                    val variant = 0.82f + hash01(rockX * (v + 2.3f) + v * 5.1f) * 0.32f
                    val rx = rockX + kotlin.math.cos(a) * size * variant
                    val ry = surface + size * 0.12f + kotlin.math.sin(a) * size * 0.62f * variant
                    if (v == 0) tempPath.moveTo(rx, ry) else tempPath.lineTo(rx, ry)
                }
                tempPath.close()
                fill.color = withAlpha(Atmosphere.darken(rockBase, 0.30f), 242)
                canvas.drawPath(tempPath, fill)
                // Shadowed lower-left facet.
                fill.color = withAlpha(Atmosphere.darken(rockBase, 0.44f), 220)
                tempPath.reset()
                tempPath.moveTo(rockX - size * 0.94f, surface + size * 0.05f)
                tempPath.lineTo(rockX - size * 0.52f, surface - size * 0.32f)
                tempPath.lineTo(rockX - size * 0.08f, surface + size * 0.22f)
                tempPath.lineTo(rockX - size * 0.46f, surface + size * 0.56f)
                tempPath.close()
                canvas.drawPath(tempPath, fill)
                // Main sunlit facet.
                fill.color = withAlpha(Atmosphere.lighten(rockBase, 0.16f), 240)
                tempPath.reset()
                tempPath.moveTo(rockX - size * 0.52f, surface - size * 0.32f)
                tempPath.lineTo(rockX + size * 0.12f, surface - size * 0.58f)
                tempPath.lineTo(rockX + size * 0.88f, surface - size * 0.16f)
                tempPath.lineTo(rockX + size * 0.42f, surface + size * 0.24f)
                tempPath.lineTo(rockX - size * 0.08f, surface + size * 0.22f)
                tempPath.close()
                canvas.drawPath(tempPath, fill)
                // Bright crown plane.
                fill.color = withAlpha(Atmosphere.lighten(rockBase, 0.44f), 205)
                tempPath.reset()
                tempPath.moveTo(rockX - size * 0.30f, surface - size * 0.38f)
                tempPath.lineTo(rockX + size * 0.12f, surface - size * 0.55f)
                tempPath.lineTo(rockX + size * 0.66f, surface - size * 0.20f)
                tempPath.lineTo(rockX + size * 0.20f, surface - size * 0.10f)
                tempPath.close()
                canvas.drawPath(tempPath, fill)
                // Fracture lines.
                stroke.style = Paint.Style.STROKE
                stroke.strokeCap = Paint.Cap.ROUND
                stroke.strokeWidth = 0.014f
                stroke.color = withAlpha(0xFF15110D.toInt(), 165)
                canvas.drawLine(rockX - size * 0.08f, surface - size * 0.46f, rockX + size * 0.10f, surface + size * 0.34f, stroke)
                canvas.drawLine(rockX - size * 0.02f, surface + size * 0.02f, rockX + size * 0.46f, surface - size * 0.08f, stroke)
                if (biome == Biome.SNOW) {
                    fill.color = 0xE8F7FCFF.toInt()
                    tempPath.reset()
                    tempPath.moveTo(rockX - size * 0.38f, surface - size * 0.44f)
                    tempPath.lineTo(rockX + size * 0.14f, surface - size * 0.66f)
                    tempPath.lineTo(rockX + size * 0.76f, surface - size * 0.22f)
                    tempPath.lineTo(rockX + size * 0.30f, surface - size * 0.28f)
                    tempPath.close()
                    canvas.drawPath(tempPath, fill)
                } else if (biome == Biome.MEADOW && d > 0.9f) {
                    fill.color = 0x884E7A2E.toInt()
                    canvas.drawOval(rockX + size * 0.18f, surface - size * 0.18f, rockX + size * 0.46f, surface + size * 0.02f, fill)
                    canvas.drawOval(rockX + size * 0.44f, surface - size * 0.06f, rockX + size * 0.62f, surface + size * 0.08f, fill)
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

    /** Bridge planks, shallow water, ice sheets and mud are drawn as surface strips. */
    private fun drawDigitizedSurfaces(
        canvas: Canvas,
        terrain: Terrain,
        left: Float,
        right: Float,
        time: Float
    ) {
        fill.shader = null
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.BUTT
        val step = 0.55f
        var x = floor(left / step) * step
        while (x < right) {
            val kind = terrain.surfaceKindAt(x)
            if (kind != SurfaceKind.GROUND) {
                val y = terrain.surfaceY(x)
                val y2 = terrain.surfaceY(x + step)
                when (kind) {
                    SurfaceKind.GRASS -> {
                        val tint = withAlpha(0xFF3F6B25.toInt(), 120)
                        stroke.color = tint
                        stroke.strokeWidth = 0.10f
                        canvas.drawLine(x, y - 0.02f, x + step, y2 - 0.02f, stroke)
                    }
                    SurfaceKind.DIRT -> {
                        stroke.color = 0xFF6E4C31.toInt()
                        stroke.strokeWidth = 0.14f
                        canvas.drawLine(x, y + 0.01f, x + step, y2 + 0.01f, stroke)
                        stroke.color = withAlpha(0xFFD0AE7E.toInt(), 150)
                        stroke.strokeWidth = 0.035f
                        canvas.drawLine(x, y - 0.055f, x + step, y2 - 0.055f, stroke)
                    }
                    SurfaceKind.ROCK -> {
                        stroke.color = 0xFF5F5B55.toInt()
                        stroke.strokeWidth = 0.18f
                        canvas.drawLine(x, y + 0.02f, x + step, y2 + 0.02f, stroke)
                        stroke.color = 0xFFA29A8E.toInt()
                        stroke.strokeWidth = 0.08f
                        canvas.drawLine(x, y - 0.04f, x + step, y2 - 0.04f, stroke)
                        // fracture every other segment
                        if ((x / step).toInt() % 3 == 0) {
                            stroke.color = 0xAA2D2A26.toInt()
                            stroke.strokeWidth = 0.026f
                            canvas.drawLine(x + 0.1f, y - 0.06f, x + 0.28f, y + 0.08f, stroke)
                        }
                    }
                    SurfaceKind.SAND -> {
                        stroke.color = 0xFFD8AE6E.toInt()
                        stroke.strokeWidth = 0.12f
                        canvas.drawLine(x, y - 0.01f, x + step, y2 - 0.01f, stroke)
                        stroke.color = withAlpha(0xFFF6DEAA.toInt(), 150)
                        stroke.strokeWidth = 0.03f
                        val ripple = sin(x * 2.6f + time * 0.4f) * 0.025f
                        canvas.drawLine(x, y - 0.065f + ripple, x + step * 0.7f, y2 - 0.065f + ripple, stroke)
                    }
                    SurfaceKind.BRIDGE -> {
                        stroke.color = 0xCC5A3D25.toInt()
                        stroke.strokeWidth = 0.34f
                        canvas.drawLine(x, y + 0.04f, x + step, y2 + 0.04f, stroke)
                        stroke.color = 0xFFB98855.toInt()
                        stroke.strokeWidth = 0.20f
                        canvas.drawLine(x, y - 0.02f, x + step, y2 - 0.02f, stroke)
                        stroke.color = 0x66FFF0D0.toInt()
                        stroke.strokeWidth = 0.035f
                        canvas.drawLine(x + 0.12f, y - 0.13f, x + 0.12f, y + 0.10f, stroke)
                    }

                    SurfaceKind.WATER -> {
                        stroke.color = 0xAA2D7FB8.toInt()
                        stroke.strokeWidth = 0.38f
                        canvas.drawLine(x, y + 0.10f, x + step, y2 + 0.10f, stroke)
                        stroke.color = 0x88BFEAFF.toInt()
                        stroke.strokeWidth = 0.055f
                        val wave = sin(x * 1.8f + time * 2.4f) * 0.06f
                        canvas.drawLine(x, y + 0.02f + wave, x + step * 0.6f, y2 + 0.02f + wave, stroke)
                    }

                    SurfaceKind.ICE -> {
                        stroke.color = 0xCCBFE9FF.toInt()
                        stroke.strokeWidth = 0.30f
                        canvas.drawLine(x, y + 0.01f, x + step, y2 + 0.01f, stroke)
                        stroke.color = 0xE6FFFFFF.toInt()
                        stroke.strokeWidth = 0.06f
                        canvas.drawLine(x, y - 0.08f, x + step * 0.55f, y2 - 0.08f, stroke)
                    }

                    SurfaceKind.MUD -> {
                        stroke.color = 0xCC4E3421.toInt()
                        stroke.strokeWidth = 0.42f
                        canvas.drawLine(x, y + 0.12f, x + step, y2 + 0.12f, stroke)
                        fill.color = 0x885C3D25.toInt()
                        canvas.drawCircle(x + step * 0.5f, y + 0.12f, 0.055f, fill)
                    }

                    else -> Unit
                }
            }
            x += step
        }
    }

    private fun drawCrates(canvas: Canvas, world: GameWorld) {
        for (i in world.terrain.destructibles.indices) {
            val crate = world.terrain.destructibles[i]
            if (!crate.alive) continue
            val cx = crate.x
            val cy = crate.y
            if (cx < world.cameraX - 3f || cx > world.cameraX + 40f) continue
            val s = 0.38f
            fill.shader = null
            fill.color = 0x44000000
            canvas.drawOval(cx - s * 1.1f, cy + s * 0.55f, cx + s * 1.1f, cy + s * 0.88f, fill)
            fill.color = 0xFF9C6B3C.toInt()
            canvas.drawRoundRect(cx - s, cy - s, cx + s, cy + s, 0.05f, 0.05f, fill)
            fill.color = 0xFFC89355.toInt()
            canvas.drawRoundRect(cx - s * 0.82f, cy - s * 0.82f, cx + s * 0.82f, cy + s * 0.82f, 0.04f, 0.04f, fill)
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = 0.055f
            stroke.color = 0xFF6F4522.toInt()
            canvas.drawLine(cx - s * 0.70f, cy - s * 0.70f, cx + s * 0.70f, cy + s * 0.70f, stroke)
            canvas.drawLine(cx + s * 0.70f, cy - s * 0.70f, cx - s * 0.70f, cy + s * 0.70f, stroke)
            stroke.color = 0x40FFFFFF.toInt()
            stroke.strokeWidth = 0.03f
            canvas.drawLine(cx - s * 0.75f, cy - s * 0.72f, cx + s * 0.75f, cy - s * 0.72f, stroke)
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
                // Branches reaching into the crown.
                stroke.style = Paint.Style.STROKE
                stroke.strokeCap = Paint.Cap.ROUND
                stroke.color = 0xFF4A3020.toInt()
                stroke.strokeWidth = 0.042f * scale
                canvas.drawLine(x + 0.01f, ground - 0.55f * scale, x - 0.28f * scale + sway, ground - 0.84f * scale, stroke)
                canvas.drawLine(x + 0.02f, ground - 0.60f * scale, x + 0.30f * scale + sway, ground - 0.90f * scale, stroke)
                stroke.strokeWidth = 0.022f * scale
                canvas.drawLine(x - 0.28f * scale + sway, ground - 0.84f * scale, x - 0.48f * scale + sway, ground - 0.86f * scale, stroke)
                canvas.drawLine(x + 0.30f * scale + sway, ground - 0.90f * scale, x + 0.48f * scale + sway, ground - 0.84f * scale, stroke)

                // Shadowed core mass, then layered leaf clumps lit from upper-right.
                fill.color = withAlpha(Atmosphere.darken(biome.grassDark, 0.22f), 0xF2)
                canvas.drawOval(x - 0.50f * scale + sway, ground - 0.92f * scale, x + 0.46f * scale + sway, ground - 0.44f * scale, fill)
                canvas.drawCircle(x - 0.34f * scale + sway, ground - 0.70f * scale, 0.27f * scale, fill)
                canvas.drawCircle(x + 0.33f * scale + sway, ground - 0.72f * scale, 0.28f * scale, fill)
                fill.color = withAlpha(biome.grassDark, 0xEE)
                canvas.drawCircle(x - 0.28f * scale + sway, ground - 0.84f * scale, 0.25f * scale, fill)
                canvas.drawCircle(x + 0.22f * scale + sway, ground - 0.88f * scale, 0.26f * scale, fill)
                canvas.drawCircle(x + sway, ground - 0.96f * scale, 0.30f * scale, fill)
                // Mid-tone clumps with jagged leaf edges (smaller overlapping ellipses).
                fill.color = withAlpha(biome.grass, 0xE6)
                val clumps = if (d > 0.95f) 12 else 8
                for (i in 0 until clumps) {
                    val a = i * 2.399f + seed * 3f
                    val rr = (0.14f + hash01(i * 3.1f + seed * 4f) * 0.22f) * scale
                    val cxp = x + sway + cos(a) * rr * 1.15f
                    val cyp = ground - 0.86f * scale + sin(a) * rr * 0.72f - rr * 0.20f
                    canvas.drawOval(cxp - rr, cyp - rr * 0.72f, cxp + rr, cyp + rr * 0.62f, fill)
                }
                // Sunlit upper-right dapples.
                fill.color = withAlpha(biome.grassLight, 0xDD)
                for (i in 0 until 5) {
                    val a = -0.9f + i * 0.72f + seed
                    val rr = (0.09f + hash01(i * 5.7f + 2f) * 0.10f) * scale
                    val cxp = x + sway + cos(a) * 0.28f * scale
                    val cyp = ground - 0.98f * scale + sin(a) * 0.15f * scale
                    canvas.drawOval(cxp - rr, cyp - rr * 0.66f, cxp + rr, cyp + rr * 0.52f, fill)
                }
                fill.color = withAlpha(Atmosphere.lighten(biome.grassLight, 0.28f), 0x99)
                canvas.drawOval(x + 0.02f * scale + sway, ground - 1.14f * scale, x + 0.30f * scale + sway, ground - 0.98f * scale, fill)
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
                // Grounded shadow.
                fill.color = withAlpha(0x33000000, 160)
                canvas.drawOval(x - 0.42f * scale, ground - 0.04f, x + 0.52f * scale, ground + 0.10f, fill)
                fill.color = Atmosphere.darken(cactusBase, 0.26f)
                rect.set(x - 0.115f * scale, ground - 1.18f * scale, x + 0.115f * scale, ground)
                canvas.drawRoundRect(rect, 0.11f * scale, 0.11f * scale, fill)
                fill.color = cactusBase
                rect.set(x - 0.090f * scale, ground - 1.18f * scale, x + 0.100f * scale, ground)
                canvas.drawRoundRect(rect, 0.10f * scale, 0.10f * scale, fill)

                // Arms with shaded far side.
                fill.color = Atmosphere.darken(cactusBase, 0.18f)
                rect.set(x - 0.45f * scale, ground - 0.86f * scale, x - 0.25f * scale, ground - 0.55f * scale)
                canvas.drawRoundRect(rect, 0.075f * scale, 0.075f * scale, fill)
                fill.color = cactusBase
                rect.set(x - 0.42f * scale, ground - 0.86f * scale, x - 0.26f * scale, ground - 0.56f * scale)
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

            Decoration.ROCK -> {
                val rock = Atmosphere.mix(biome.ridgeNear, 0xFF6E6257.toInt(), 0.4f)
                fill.color = Atmosphere.darken(rock, 0.28f)
                tempPath.reset()
                tempPath.moveTo(x - 0.55f * scale, ground)
                tempPath.lineTo(x - 0.34f * scale, ground - 0.36f * scale)
                tempPath.lineTo(x - 0.04f * scale, ground - 0.52f * scale)
                tempPath.lineTo(x + 0.31f * scale, ground - 0.34f * scale)
                tempPath.lineTo(x + 0.52f * scale, ground)
                tempPath.close()
                canvas.drawPath(tempPath, fill)
                fill.color = rock
                tempPath.reset()
                tempPath.moveTo(x - 0.34f * scale, ground - 0.36f * scale)
                tempPath.lineTo(x - 0.04f * scale, ground - 0.52f * scale)
                tempPath.lineTo(x + 0.14f * scale, ground - 0.20f * scale)
                tempPath.lineTo(x - 0.18f * scale, ground - 0.08f * scale)
                tempPath.close()
                canvas.drawPath(tempPath, fill)
                fill.color = Atmosphere.lighten(rock, 0.28f)
                tempPath.reset()
                tempPath.moveTo(x - 0.04f * scale, ground - 0.52f * scale)
                tempPath.lineTo(x + 0.31f * scale, ground - 0.34f * scale)
                tempPath.lineTo(x + 0.10f * scale, ground - 0.22f * scale)
                tempPath.close()
                canvas.drawPath(tempPath, fill)
            }

            Decoration.PALM -> {
                stroke.style = Paint.Style.STROKE
                stroke.strokeCap = Paint.Cap.ROUND
                stroke.strokeWidth = 0.085f * scale
                stroke.color = 0xFF7A5C3A.toInt()
                tempPath.reset()
                tempPath.moveTo(x, ground)
                tempPath.quadTo(x + 0.18f * scale, ground - 0.55f * scale, x + 0.08f * scale, ground - 1.15f * scale)
                canvas.drawPath(tempPath, stroke)
                stroke.strokeWidth = 0.046f * scale
                val sway = sin(simTime * 1.3f + x * 0.2f) * 0.05f * scale
                for (i in 0 until 7) {
                    val a = -2.75f + i * 0.48f
                    stroke.color = if (i % 2 == 0) 0xFF2F7A45.toInt() else 0xFF3F9958.toInt()
                    val ex = x + 0.08f * scale + cos(a) * 0.66f * scale + sway
                    val ey = ground - 1.15f * scale + sin(a) * 0.42f * scale + 0.10f * scale
                    tempPath.reset()
                    tempPath.moveTo(x + 0.08f * scale, ground - 1.15f * scale)
                    tempPath.quadTo(
                        x + 0.08f * scale + cos(a) * 0.34f * scale,
                        ground - 1.32f * scale + sin(a) * 0.14f * scale,
                        ex, ey
                    )
                    canvas.drawPath(tempPath, stroke)
                }
                fill.color = 0xFF6B4A2A.toInt()
                canvas.drawCircle(x + 0.10f * scale, ground - 1.12f * scale, 0.075f * scale, fill)
            }

            Decoration.NEON_POLE -> {
                stroke.style = Paint.Style.STROKE
                stroke.strokeCap = Paint.Cap.ROUND
                stroke.strokeWidth = 0.070f * scale
                stroke.color = 0xFF2A3148.toInt()
                canvas.drawLine(x, ground, x, ground - 1.35f * scale, stroke)
                val pulse = 0.65f + 0.35f * sin(simTime * 2.4f + x)
                fill.color = withAlpha(0xFF57D4FF.toInt(), (90 + 130 * pulse).toInt())
                canvas.drawCircle(x, ground - 1.38f * scale, 0.20f * scale, fill)
                fill.color = withAlpha(0xFF57D4FF.toInt(), 230)
                canvas.drawCircle(x, ground - 1.38f * scale, 0.075f * scale, fill)
                stroke.strokeWidth = 0.055f * scale
                stroke.color = withAlpha(0xFFFF4FD8.toInt(), 170)
                canvas.drawLine(x - 0.34f * scale, ground - 1.08f * scale, x + 0.34f * scale, ground - 1.08f * scale, stroke)
            }

            Decoration.DEAD_TREE -> {
                stroke.style = Paint.Style.STROKE
                stroke.strokeCap = Paint.Cap.ROUND
                stroke.strokeWidth = 0.078f * scale
                stroke.color = 0xFF2A2222.toInt()
                canvas.drawLine(x, ground, x - 0.04f * scale, ground - 0.88f * scale, stroke)
                stroke.strokeWidth = 0.042f * scale
                canvas.drawLine(x - 0.02f * scale, ground - 0.55f * scale, x - 0.36f * scale, ground - 0.86f * scale, stroke)
                canvas.drawLine(x - 0.02f * scale, ground - 0.48f * scale, x + 0.34f * scale, ground - 0.78f * scale, stroke)
                stroke.strokeWidth = 0.022f * scale
                canvas.drawLine(x - 0.36f * scale, ground - 0.86f * scale, x - 0.46f * scale, ground - 1.02f * scale, stroke)
                canvas.drawLine(x + 0.34f * scale, ground - 0.78f * scale, x + 0.48f * scale, ground - 0.96f * scale, stroke)
            }

            Decoration.CRYSTAL -> {
                val glow = 0.6f + 0.4f * sin(simTime * 2f + x)
                fill.color = withAlpha(0xFF7C4DFF.toInt(), (60 + 80 * glow).toInt())
                canvas.drawCircle(x, ground - 0.36f * scale, 0.32f * scale, fill)
                fill.color = 0xFFB388FF.toInt()
                tempPath.reset()
                tempPath.moveTo(x, ground - 0.82f * scale)
                tempPath.lineTo(x + 0.18f * scale, ground - 0.26f * scale)
                tempPath.lineTo(x, ground)
                tempPath.lineTo(x - 0.18f * scale, ground - 0.26f * scale)
                tempPath.close()
                canvas.drawPath(tempPath, fill)
                fill.color = 0xFFEDE7F6.toInt()
                tempPath.reset()
                tempPath.moveTo(x, ground - 0.82f * scale)
                tempPath.lineTo(x + 0.05f * scale, ground - 0.28f * scale)
                tempPath.lineTo(x, ground)
                tempPath.close()
                canvas.drawPath(tempPath, fill)
            }
        }
    }

    /** Semi-transparent replay ghost drawn from the locally recorded best run. */
    private fun drawGhost(canvas: Canvas, world: GameWorld) {
        val pose = world.ghostPoseAt(world.elapsed) ?: return
        val detail = quality.detailScale
        canvas.save()
        canvas.translate(pose.x, pose.y)
        canvas.rotate(pose.angle * 180f / PI.toFloat())
        fill.shader = null
        // Soft cyan aura + ghost chassis.
        fill.color = 0x339BE7FF
        canvas.drawOval(-1.18f, -0.58f, 1.18f, 0.48f, fill)
        fill.color = 0x889BE7FF.toInt()
        rect.set(-0.92f, -0.34f, 0.94f, 0.30f)
        canvas.drawRoundRect(rect, 0.16f, 0.16f, fill)
        fill.color = 0x557CFFD8.toInt()
        rect.set(-0.42f, -0.60f, 0.34f, -0.26f)
        canvas.drawRoundRect(rect, 0.12f, 0.12f, fill)
        fill.color = 0xCCB9F4FF.toInt()
        canvas.drawCircle(-world.profile.rearAxle, 0.37f, 0.30f, fill)
        canvas.drawCircle(world.profile.frontAxle, 0.37f, 0.30f, fill)
        fill.color = 0x9910202B.toInt()
        canvas.drawCircle(-world.profile.rearAxle, 0.37f, 0.12f, fill)
        canvas.drawCircle(world.profile.frontAxle, 0.37f, 0.12f, fill)
        if (detail > 0.8f) {
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = 0.045f
            stroke.color = 0xCC9BE7FF.toInt()
            rect.set(-0.86f, -0.30f, 0.88f, 0.26f)
            canvas.drawRoundRect(rect, 0.14f, 0.14f, stroke)
        }
        canvas.restore()
        // Replay tag above the ghost only while close to the camera.
        if (pose.x in world.cameraX - 2f..world.cameraX + 22f) {
            fill.color = 0xCC071018.toInt()
            rect.set(pose.x - 0.48f, pose.y - 1.45f, pose.x + 0.48f, pose.y - 1.12f)
            canvas.drawRoundRect(rect, 0.12f, 0.12f, fill)
            fill.color = 0xFF9BE7FF.toInt()
            canvas.drawCircle(pose.x - 0.34f, pose.y - 1.285f, 0.055f, fill)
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
        canvas.drawText(
            Fa.text(Loc.pick(if (reached) "زدیش!" else "هدف", if (reached) "CLEARED!" else "GOAL")),
            x,
            top - 0.20f,
            textBold
        )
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
        canvas.drawText(
            Fa.text(Loc.pick("${meters.toInt()} متر", "${meters.toInt()} m")),
            meters,
            ground - 1.65f + sway,
            textBold
        )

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

    /** Glinting jerry cans with a soft ground shadow and pulsing refuel halo. */
    private fun drawFuelCans(canvas: Canvas, world: GameWorld, left: Float, right: Float) {
        for (i in world.fuelCans.indices) {
            val can = world.fuelCans[i]
            if (can.collected || can.x < left || can.x > right) continue
            val bob = sin(simTime * 2.4f + can.x * 0.4f) * 0.07f
            val groundY = world.terrain.surfaceY(can.x)
            fill.shader = null
            fill.color = 0x55000000
            canvas.drawOval(can.x - 0.46f, groundY - 0.02f, can.x + 0.46f, groundY + 0.18f, fill)
            val pulse = 0.5f + 0.5f * sin(simTime * 3.2f + can.x)
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = 0.035f
            stroke.color = Color.argb((50 + pulse * 70).toInt(), 124, 255, 178)
            rect.set(can.x - 0.62f, groundY - 0.10f, can.x + 0.62f, groundY + 0.24f)
            canvas.drawOval(rect, stroke)
            canvas.save()
            canvas.translate(can.x, can.y + bob)
            canvas.rotate(sin(simTime * 1.7f + can.x) * 4f)
            // Can body.
            fill.color = 0xFF1F7A4D.toInt()
            rect.set(-0.30f, -0.34f, 0.30f, 0.36f)
            canvas.drawRoundRect(rect, 0.10f, 0.10f, fill)
            fill.color = 0xFF2FA866.toInt()
            rect.set(-0.26f, -0.30f, 0.26f, 0.18f)
            canvas.drawRoundRect(rect, 0.08f, 0.08f, fill)
            fill.color = 0xFF145C39.toInt()
            rect.set(-0.30f, 0.20f, 0.30f, 0.36f)
            canvas.drawRoundRect(rect, 0.08f, 0.08f, fill)
            // Cap + handle.
            fill.color = 0xFFFFC857.toInt()
            rect.set(0.08f, -0.44f, 0.24f, -0.32f)
            canvas.drawRoundRect(rect, 0.04f, 0.04f, fill)
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = 0.060f
            stroke.color = 0xFF145C39.toInt()
            rect.set(-0.24f, -0.46f, 0.06f, -0.26f)
            canvas.drawArc(rect, 190f, 160f, false, stroke)
            // Fuel drop emblem with highlight sweep.
            fill.color = 0xFFFFF3D6.toInt()
            tempPath.reset()
            tempPath.moveTo(0f, -0.18f)
            tempPath.quadTo(0.17f, 0.05f, 0f, 0.17f)
            tempPath.quadTo(-0.17f, 0.05f, 0f, -0.18f)
            tempPath.close()
            canvas.drawPath(tempPath, fill)
            fill.color = 0xFF2FA866.toInt()
            canvas.drawCircle(-0.035f, 0.055f, 0.040f, fill)
            val sweep = ((simTime * 0.8f + i * 0.27f) % 1f)
            stroke.strokeWidth = 0.032f
            stroke.color = Color.argb((160 * (1f - sweep)).toInt(), 255, 255, 255)
            rect.set(-0.28f, -0.34f + sweep * 0.66f, 0.28f, -0.20f + sweep * 0.66f)
            canvas.drawLine(-0.22f, -0.26f + sweep * 0.66f, 0.22f, -0.30f + sweep * 0.66f, stroke)
            canvas.restore()
        }
    }

    private fun drawParticles(canvas: Canvas, world: GameWorld) {
        val dust = when (world.terrain.biome) {
            Biome.MEADOW -> 0xFFE0C49C.toInt()
            Biome.DESERT -> 0xFFEAD0A4.toInt()
            Biome.SNOW -> 0xFFF2F8FF.toInt()
            else -> 0xFFE0C49C.toInt()
        }
        val detail = quality.detailScale
        for (particle in world.particles) {
            val alpha = (particle.life / particle.maxLife).coerceIn(0f, 1f)
            when (particle.kind) {
                GameWorld.KIND_SMOKE -> {
                    particlePaint.color = Color.argb((alpha * 22).toInt(), 96, 96, 104)
                    canvas.drawCircle(particle.x, particle.y, particle.size * 3.1f, particlePaint)
                    particlePaint.color = Color.argb((alpha * 42).toInt(), 96, 96, 104)
                    canvas.drawCircle(particle.x, particle.y, particle.size * 2.0f, particlePaint)
                    particlePaint.color = Color.argb((alpha * 78).toInt(), 118, 120, 128)
                    canvas.drawCircle(particle.x, particle.y, particle.size * 1.15f, particlePaint)
                    particlePaint.color = Color.argb((alpha * 90).toInt(), 140, 142, 150)
                    canvas.drawCircle(particle.x - particle.size * 0.15f, particle.y - particle.size * 0.15f, particle.size * 0.62f, particlePaint)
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

                GameWorld.KIND_GRASS -> {
                    val grassColor = when (world.terrain.biome) {
                        Biome.MEADOW -> 0xFF6FA33E.toInt()
                        Biome.DESERT -> 0xFFB08A4D.toInt()
                        Biome.SNOW -> 0xFFDCEBF5.toInt()
                        else -> world.terrain.biome.grass
                    }
                    stroke.style = Paint.Style.STROKE
                    stroke.strokeCap = Paint.Cap.ROUND
                    stroke.strokeWidth = particle.size * 0.42f
                    stroke.color = withAlpha(grassColor, (alpha * 220).toInt())
                    canvas.drawLine(
                        particle.x, particle.y,
                        particle.x + particle.vx * 0.018f, particle.y + particle.vy * 0.018f - particle.size * 0.5f,
                        stroke
                    )
                }

                GameWorld.KIND_PEBBLE -> {
                    particlePaint.color = withAlpha(dust, (alpha * 235).toInt())
                    canvas.drawOval(
                        particle.x - particle.size * 0.75f, particle.y - particle.size * 0.5f,
                        particle.x + particle.size * 0.75f, particle.y + particle.size * 0.5f,
                        particlePaint
                    )
                    particlePaint.color = withAlpha(0xFFFFF4DA.toInt(), (alpha * 120).toInt())
                    canvas.drawOval(
                        particle.x - particle.size * 0.45f, particle.y - particle.size * 0.42f,
                        particle.x + particle.size * 0.15f, particle.y - particle.size * 0.12f,
                        particlePaint
                    )
                }

                else -> {
                    particlePaint.color = withAlpha(dust, (alpha * 26).toInt())
                    canvas.drawCircle(particle.x, particle.y, particle.size * 2.9f, particlePaint)
                    particlePaint.color = withAlpha(dust, (alpha * 58).toInt())
                    canvas.drawCircle(particle.x, particle.y, particle.size * 1.9f, particlePaint)
                    particlePaint.color = withAlpha(dust, (alpha * 150).toInt())
                    canvas.drawCircle(particle.x, particle.y, particle.size * 1.05f, particlePaint)
                    particlePaint.color = withAlpha(Atmosphere.lighten(dust, 0.42f), (alpha * 175).toInt())
                    canvas.drawCircle(
                        particle.x - particle.size * 0.30f,
                        particle.y - particle.size * 0.32f,
                        particle.size * 0.55f,
                        particlePaint
                    )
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

    // HUD and pedal layer live in HudRenderer.kt to keep this scene file smaller.
    private val hud = HudRenderer()
    private fun drawHud(
        canvas: Canvas,
        world: GameWorld,
        width: Float,
        height: Float,
        gas: Float,
        brake: Float,
        pedalExponent: Float
    ) {
        hud.accessibility = accessibility
        hud.drawHud(canvas, world, width, height, gas, brake, pedalExponent)
    }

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
            Fa.text("تو هوا: گاز = دماغه بالا • ترمز = دماغه پایین"),
            width / 2f,
            top + panelH * 0.815f,
            text
        )
        if (!world.goalReached) {
            text.color = 0xFFFFD180.toInt()
            canvas.drawText(
                Fa.text(
                    Loc.pick(
                        "${Fa.number((world.goalDistance - world.distance).coerceAtLeast(0f).toInt())} متر تا جایزه محیط",
                        "${Fa.number((world.goalDistance - world.distance).coerceAtLeast(0f).toInt())} m to biome reward"
                    )
                ),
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
        drawStatChip(
            canvas, start, y, chipW, chipH, Loc.pick("مسافت", "Distance"),
            Loc.pick("${Fa.number(world.distance.toInt())} متر", "${Fa.number(world.distance.toInt())} m"),
            GOLD, height
        )
        drawStatChip(canvas, start + chipW, y, chipW, chipH, Loc.pick("سکه", "Coins"), Fa.number(world.runCoins), 0xFFFFD180.toInt(), height)
        drawStatChip(
            canvas, start + chipW * 2f, y, chipW, chipH, Loc.pick("بهترین پرش", "Best jump"),
            Loc.pick("${Fa.decimal(world.bestAirTime, 1)} ثانیه", "${Fa.decimal(world.bestAirTime, 1)} s"),
            MINT, height
        )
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
        // Light global dim only: the crashed car must stay clearly visible on
        // the left/centre of the screen while the cause panel sits on the right.
        fill.shader = null
        fill.color = 0x40071018
        canvas.drawRect(0f, 0f, width, height, fill)

        val panelW = min(width * 0.47f, height * 0.78f)
        val panelH = height * 0.80f
        val left = width - panelW - height * 0.025f
        val right = left + panelW
        val top = height * 0.10f
        val panelCx = left + panelW / 2f

        rect.set(left, top, right, top + panelH)
        fill.color = 0xEB0B141C.toInt()
        canvas.drawRoundRect(rect, height * 0.040f, height * 0.040f, fill)
        stroke.strokeWidth = max(2f, height * 0.0025f)
        stroke.color = 0x33FFFFFF
        canvas.drawRoundRect(rect, height * 0.040f, height * 0.040f, stroke)

        val outOfFuel = world.crashCause == CrashCause.FUEL
        val timedOut = world.crashCause == CrashCause.TIME
        textBlack.color = if (outOfFuel || timedOut) GOLD else CORAL
        textBlack.textAlign = Paint.Align.CENTER
        textBlack.textSize = height * 0.082f
        canvas.drawText(
            Fa.text(
                when {
                    outOfFuel -> "سوخت تموم شد!"
                    timedOut -> "زمان تموم شد!"
                    else -> "داغون شدی!"
                }
            ),
            panelCx, top + panelH * 0.135f, textBlack
        )

        val reason = when (world.crashCause) {
            CrashCause.FUEL -> Loc.pick(
                "باک خالی شد؛ جری‌کن‌های سبز مسیر رو جمع کن تا بیشتر بری.",
                "Tank ran dry; grab the green jerry cans on the trail to go further."
            )
            CrashCause.ROOF -> Loc.pick(
                "سقف خورد زمین. ماشین و غرورت هر دو داغون؛ گند زدی، داداش.",
                "Roof hit the dirt. Car and pride are both wrecked; that one was rough."
            )
            CrashCause.FLIP -> Loc.pick(
                "اون‌قدر چرخیدی که خودت هم گم شدی. این چرخش کوفتی به دردت نمی‌خورد.",
                "You spun so long you lost track. That flip was not worth it."
            )
            CrashCause.TIME -> Loc.pick(
                "زمان هجوم سکه تموم شد! دفعه بعد تندتر بکوب.",
                "Coin rush time is up! Hit it faster next time."
            )
            else -> Loc.pick(
                "سرعت بود یا بی‌احتیاطی؟ فرقی نداره؛ بلند شو، قراضه رو بکش بالا.",
                "Speed or carelessness? Doesn't matter; get up and haul that wreck out."
            )
        }
        text.textAlign = Paint.Align.CENTER
        text.textSize = height * 0.027f
        text.color = 0xCCBFE0EE.toInt()
        fitFa(text, reason, panelW * 0.88f, height * 0.027f, height * 0.019f)
        canvas.drawText(Fa.text(reason), panelCx, top + panelH * 0.205f, text)

        text.color = 0x99BFE0EE.toInt()
        text.textSize = height * 0.026f
        canvas.drawText(Fa.text("این دور رفت"), panelCx, top + panelH * 0.290f, text)

        textBlack.color = Color.WHITE
        textBlack.textAlign = Paint.Align.CENTER
        textBlack.textSize = height * 0.085f
        val distanceText = Fa.number(world.distance.toInt())
        fitText(textBlack, distanceText, panelW * 0.58f, height * 0.085f, height * 0.052f)
        canvas.drawText(distanceText, panelCx - height * 0.010f, top + panelH * 0.400f, textBlack)
        val distanceWidth = textBlack.measureText(distanceText)
        textMedium.color = ICE
        textMedium.textAlign = Paint.Align.LEFT
        textMedium.textSize = height * 0.032f
        canvas.drawText(Fa.text("متر"), panelCx - height * 0.010f + distanceWidth + height * 0.016f, top + panelH * 0.390f, textMedium)

        if (world.newRecord) {
            val pulse = 0.5f + 0.5f * sin(world.elapsed * 4.2f)
            rect.set(panelCx - panelW * 0.20f, top + panelH * 0.425f, panelCx + panelW * 0.20f, top + panelH * 0.475f)
            fill.color = Color.argb((70 + pulse * 60).toInt(), 124, 255, 178)
            canvas.drawRoundRect(rect, rect.height() * 0.5f, rect.height() * 0.5f, fill)
            textBold.color = MINT
            textBold.textAlign = Paint.Align.CENTER
            textBold.textSize = height * 0.030f
            canvas.drawText(Fa.text("رکورد جدید! حالشو ببر"), panelCx, top + panelH * 0.462f, textBold)
        } else {
            text.color = 0xFFFFD180.toInt()
            text.textAlign = Paint.Align.CENTER
            text.textSize = height * 0.027f
            canvas.drawText(
                Fa.text(
                    Loc.pick(
                        "رکوردت ${Fa.number(world.bestDistance.toInt())} متره؛ نزدیک بودی.",
                        "Your best is ${Fa.number(world.bestDistance.toInt())} m; so close."
                    )
                ),
                panelCx,
                top + panelH * 0.458f,
                text
            )
        }

        val statsTop = top + panelH * 0.515f
        val statsInner = panelW * 0.90f
        val chipW = statsInner / 3f
        val chipH = height * 0.070f
        val statsLeft = panelCx - statsInner / 2f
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
                Loc.pick(
                    "سرعت اوج ${Fa.number(world.topSpeedKmh.toInt())} km/h • زمان ${Fa.decimal(world.crashAt.coerceAtLeast(0f), 1)} ثانیه",
                    "Peak ${Fa.number(world.topSpeedKmh.toInt())} km/h • time ${Fa.decimal(world.crashAt.coerceAtLeast(0f), 1)} s"
                )
            ),
            panelCx,
            top + panelH * 0.755f,
            text
        )

        text.textAlign = Paint.Align.CENTER
        text.textSize = height * 0.027f
        if (world.goalReached) {
            text.color = MINT
            canvas.drawText(
                Fa.text("هدف محیط رو زدی! جایزه‌ش رو گرفتی."),
                panelCx,
                top + panelH * 0.955f,
                text
            )
        } else {
            text.color = 0xFFFFD180.toInt()
            val remaining = (world.goalDistance - world.distance).coerceAtLeast(0f)
            canvas.drawText(
                Fa.text(
                    Loc.pick(
                        "${Fa.number(remaining.toInt())} متر تا جایزه محیط مونده بود",
                        "${Fa.number(remaining.toInt())} m short of the biome reward"
                    )
                ),
                panelCx,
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
            Fa.text("نکته: تو هوا با گاز دماغه را بالا و با ترمز پایین بیاور؛ فرود صاف جایزه دارد."),
            panelCx,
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
            cachedLayout = UiLayout.game(width, height, accessibility.leftHanded, accessibility.largePedals)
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
