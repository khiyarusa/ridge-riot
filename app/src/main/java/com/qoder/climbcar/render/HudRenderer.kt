package com.qoder.climbcar.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.qoder.climbcar.game.AccessibilityFilter
import com.qoder.climbcar.game.AccessibilityOptions
import com.qoder.climbcar.game.Controls
import com.qoder.climbcar.game.DriveMath
import com.qoder.climbcar.game.GameState
import com.qoder.climbcar.game.GameWorld
import com.qoder.climbcar.i18n.Loc
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Minimal in-run HUD: one compact top strip (pause, speed + fuel, distance +
 * record) and two compact vertical analogue sliders (gas bottom-right, brake
 * bottom-left) with a fill level, thumb handle and percent readout.  The
 * air-control chip appears only while the car is actually airborne, so the
 * driving scene always owns the screen.
 */
class HudRenderer {

    private companion object {
        val GOLD = 0xFFFFC857.toInt()
        val MINT = 0xFF7CFFB2.toInt()
        val CORAL = 0xFFFF6B5E.toInt()
        val ICE = 0xFFB9D4E4.toInt()
        val INK = 0xFF0B141C.toInt()
        val GLASS = 0xB30B141C.toInt()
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
    private val rect = RectF()
    private val arcRect = RectF()
    private val path = Path()
    private var cachedLayout: GameLayout? = null
    private var cachedLayoutWidth = -1f
    private var cachedLayoutHeight = -1f
    private var cachedLeftHanded = false
    private var cachedLargePedals = false

    /** Stage 09 accessibility options: HUD contrast, text scale, pedal layout. */
    var accessibility: AccessibilityOptions = AccessibilityOptions()

    private fun ensureFonts() {
        if (text.typeface !== Fonts.body) text.typeface = Fonts.body
        if (textBold.typeface !== Fonts.bold) textBold.typeface = Fonts.bold
        if (textMedium.typeface !== Fonts.medium) textMedium.typeface = Fonts.medium
        if (textBlack.typeface !== Fonts.black) textBlack.typeface = Fonts.black
    }

    // ----------------------------------------------------------------- hud

    fun drawHud(
        canvas: Canvas,
        world: GameWorld,
        width: Float,
        height: Float,
        gas: Float,
        brake: Float,
        pedalExponent: Float = Controls.DEFAULT_EXPONENT
    ) {
        ensureFonts()
        val layout = gameLayout(width, height)
        val running = world.state == GameState.RUNNING

        drawPauseButton(canvas, layout.pause, height)
        drawSpeedFuel(canvas, world, layout.speedFuel, height)
        drawDistance(canvas, world, layout.distance, height)

        if (running && world.car.isAirborne) {
            drawAirIndicator(canvas, world, layout, width, height, gas, brake)
        }

        if (running) {
            drawSlider(
                canvas, layout.brakeTrack, brake, height,
                label = Loc.pick("ترمز", "BRAKE"),
                accent = accent(CORAL),
                exponent = pedalExponent
            )
            drawSlider(
                canvas, layout.gasTrack, gas, height,
                label = Loc.pick("گاز", "GAS"),
                accent = accent(MINT),
                exponent = pedalExponent
            )
        }
    }

    private fun accent(color: Int): Int =
        if (accessibility.highContrast) AccessibilityFilter.highContrastInk(color)
        else AccessibilityFilter.adjustColor(color, accessibility.colorblind)

    private fun ts(base: Float): Float = base * accessibility.normalizedTextScale

    private fun drawGlass(canvas: Canvas, r: RectF, radius: Float, height: Float, border: Int) {
        fill.shader = null
        fill.color = if (accessibility.highContrast) 0xF005090D.toInt() else GLASS
        canvas.drawRoundRect(r, radius, radius, fill)
        fill.color = 0x12FFFFFF
        rect.set(r.left + radius * 0.4f, r.top + radius * 0.16f, r.right - radius * 0.4f, r.centerY())
        canvas.drawRoundRect(rect, radius * 0.5f, radius * 0.5f, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(1.5f, height * 0.0022f)
        stroke.color = if (accessibility.highContrast) 0xE6FFFFFF.toInt() else border
        canvas.drawRoundRect(r, radius, radius, stroke)
    }

    private fun drawPauseButton(canvas: Canvas, r: RectF, height: Float) {
        val cx = r.centerX()
        val cy = r.centerY()
        val radius = r.width() / 2f
        fill.shader = null
        fill.color = 0x55000000
        canvas.drawCircle(cx + height * 0.004f, cy + height * 0.006f, radius, fill)
        fill.color = GLASS
        canvas.drawCircle(cx, cy, radius, fill)
        fill.color = 0x14FFFFFF
        canvas.drawCircle(cx - radius * 0.12f, cy - radius * 0.16f, radius * 0.70f, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(1.8f, height * 0.0024f)
        stroke.color = 0x4DFFFFFF
        canvas.drawCircle(cx, cy, radius, stroke)

        val barWidth = r.width() * 0.13f
        val barHeight = r.height() * 0.38f
        val gap = r.width() * 0.14f
        fill.color = 0xFFF2F6F9.toInt()
        rect.set(cx - gap / 2f - barWidth, cy - barHeight / 2f, cx - gap / 2f, cy + barHeight / 2f)
        canvas.drawRoundRect(rect, barWidth * 0.45f, barWidth * 0.45f, fill)
        rect.set(cx + gap / 2f, cy - barHeight / 2f, cx + gap / 2f + barWidth, cy + barHeight / 2f)
        canvas.drawRoundRect(rect, barWidth * 0.45f, barWidth * 0.45f, fill)
    }

    /** Compact speed + gear + fuel cluster in one slim pill. */
    private fun drawSpeedFuel(canvas: Canvas, world: GameWorld, r: RectF, height: Float) {
        drawGlass(canvas, r, r.height() * 0.5f, height, 0x2EFFFFFF)
        val pad = r.height() * 0.14f
        val pillH = r.height()

        // Gear badge.
        val gear = (world.car.gear + 1).coerceIn(1, DriveMath.GEAR_TOPS.size)
        val gearW = pillH * 0.44f
        val gearH = pillH * 0.50f
        rect.set(r.left + pad, r.centerY() - gearH / 2f, r.left + pad + gearW, r.centerY() + gearH / 2f)
        val gearPulse = if (world.car.shifting) 0.5f + 0.5f * sin(world.elapsed * 26f) else 0f
        fill.shader = null
        fill.color = blendColor(0x33FFC857, 0xCCFFC857.toInt(), gearPulse)
        canvas.drawRoundRect(rect, gearH * 0.28f, gearH * 0.28f, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(1.2f, height * 0.0016f)
        stroke.color = withAlpha(GOLD, 0x88)
        canvas.drawRoundRect(rect, gearH * 0.28f, gearH * 0.28f, stroke)
        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = gearH * 0.62f
        textBold.color = if (gearPulse > 0.4f) 0xFF10202B.toInt() else GOLD
        canvas.drawText(
            Fa.text(Loc.pick("د${Fa.number(gear)}", "G${Fa.number(gear)}")),
            rect.centerX(),
            rect.centerY() + gearH * 0.22f,
            textBold
        )

        // Speed value + unit.
        val dividerX = r.left + r.width() * 0.62f
        val speedLeft = rect.right + pillH * 0.10f
        val speedRight = dividerX - pillH * 0.10f
        val unit = "km/h"
        text.textAlign = Paint.Align.RIGHT
        text.textSize = pillH * 0.19f
        text.color = ICE
        val unitW = text.measureText(unit)
        canvas.drawText(unit, speedRight, r.centerY() + pillH * 0.20f, text)
        val numberRight = speedRight - unitW - pillH * 0.06f
        val speedText = Fa.number(world.car.speedKmh.toInt())
        textBlack.textAlign = Paint.Align.RIGHT
        textBlack.textSize = pillH * 0.48f
        textBlack.color = Color.WHITE
        fitText(textBlack, speedText, (numberRight - speedLeft).coerceAtLeast(pillH * 0.24f), pillH * 0.48f, pillH * 0.28f)
        canvas.drawText(speedText, numberRight, r.centerY() + pillH * 0.20f, textBlack)

        // Divider tick.
        stroke.strokeWidth = max(1.2f, height * 0.0016f)
        stroke.color = 0x2EFFFFFF
        canvas.drawLine(dividerX, r.top + pillH * 0.22f, dividerX, r.bottom - pillH * 0.22f, stroke)

        // Fuel droplet + slim bar + percentage.
        val fraction = (world.fuel / world.maxFuel).coerceIn(0f, 1f)
        val low = fraction < 0.24f
        val pulse = 0.5f + 0.5f * sin(world.elapsed * 7f)
        val accent = when {
            fraction < 0.12f -> CORAL
            low -> GOLD
            else -> MINT
        }
        val fuelLeft = dividerX + pillH * 0.12f
        val iconCx = fuelLeft + pillH * 0.16f
        val iconCy = r.centerY()
        fill.color = accent
        path.reset()
        path.moveTo(iconCx, iconCy - pillH * 0.15f)
        path.quadTo(iconCx + pillH * 0.14f, iconCy + pillH * 0.04f, iconCx, iconCy + pillH * 0.14f)
        path.quadTo(iconCx - pillH * 0.14f, iconCy + pillH * 0.04f, iconCx, iconCy - pillH * 0.15f)
        path.close()
        canvas.drawPath(path, fill)

        val barLeft = iconCx + pillH * 0.20f
        val barRight = r.right - pad
        val barTop = r.centerY() + pillH * 0.04f
        val barHeight = max(3f, pillH * 0.11f)
        rect.set(barLeft, barTop, barRight, barTop + barHeight)
        fill.color = 0x55394B58
        canvas.drawRoundRect(rect, barHeight * 0.5f, barHeight * 0.5f, fill)
        if (fraction > 0.01f) {
            rect.set(barLeft, barTop, barLeft + (barRight - barLeft) * fraction, barTop + barHeight)
            fill.color = accent
            canvas.drawRoundRect(rect, barHeight * 0.5f, barHeight * 0.5f, fill)
        }
        if (low) {
            stroke.strokeWidth = max(1.2f, height * 0.0018f)
            stroke.color = withAlpha(CORAL, (110 + pulse * 120).toInt())
            rect.set(barLeft - 1.5f, barTop - 1.5f, barRight + 1.5f, barTop + barHeight + 1.5f)
            canvas.drawRoundRect(rect, barHeight * 0.5f + 1.5f, barHeight * 0.5f + 1.5f, stroke)
        }
        val fuelText = Fa.text(
            Loc.pick(
                "${Fa.number((fraction * 100f).toInt())}٪",
                "${Fa.number((fraction * 100f).toInt())}%"
            )
        )
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = pillH * 0.24f
        textBold.color = if (low) accent else 0xCCE8F2F8.toInt()
        fitText(textBold, fuelText, (barRight - barLeft), pillH * 0.24f, pillH * 0.16f)
        canvas.drawText(fuelText, barRight, r.centerY() - pillH * 0.06f, textBold)
        if (world.modeConfig.nitroEnabled) {
            val nitroFraction = (world.nitro / world.maxNitro).coerceIn(0f, 1f)
            val nTop = barTop + barHeight + pillH * 0.075f
            val nH = max(2.5f, pillH * 0.075f)
            rect.set(barLeft, nTop, barRight, nTop + nH)
            fill.color = 0x55394B58
            canvas.drawRoundRect(rect, nH * 0.5f, nH * 0.5f, fill)
            if (nitroFraction > 0.01f) {
                rect.set(barLeft, nTop, barLeft + (barRight - barLeft) * nitroFraction, nTop + nH)
                fill.color = if (world.nitroActive) 0xFF7CFFB2.toInt() else 0xFF57D4FF.toInt()
                canvas.drawRoundRect(rect, nH * 0.5f, nH * 0.5f, fill)
            }
        }
    }

    /** Compact distance + record pill with a hairline goal progress bar. */
    private fun drawDistance(canvas: Canvas, world: GameWorld, r: RectF, height: Float) {
        drawGlass(canvas, r, r.height() * 0.28f, height, 0x3AFFC857)
        // Gold edge accent on the reading side (right for RTL).
        fill.shader = null
        fill.color = GOLD
        rect.set(r.right - max(3f, height * 0.004f), r.top + r.height() * 0.20f, r.right, r.bottom - r.height() * 0.20f)
        canvas.drawRoundRect(rect, height * 0.002f, height * 0.002f, fill)

        val pad = r.height() * 0.18f
        val contentRight = r.right - pad - max(3f, height * 0.004f)

        val distanceText = Fa.text(
            Loc.pick("${Fa.number(world.distance.toInt())} متر", "${Fa.number(world.distance.toInt())} m")
        )
        textBlack.textAlign = Paint.Align.RIGHT
        textBlack.textSize = ts(r.height() * 0.46f)
        textBlack.color = Color.WHITE
        fitText(textBlack, distanceText, r.width() - pad * 2f - height * 0.006f, r.height() * 0.46f, r.height() * 0.26f)
        canvas.drawText(distanceText, contentRight, r.top + r.height() * 0.45f, textBlack)

        val recordText = if (world.modeConfig.timeLimit > 0f) {
            Fa.text(
                Loc.pick(
                    "زمان ${Fa.decimal(world.timeLeft.coerceAtLeast(0f), 1)} ثانیه",
                    "Time ${Fa.decimal(world.timeLeft.coerceAtLeast(0f), 1)} s"
                )
            )
        } else Fa.text(
            Loc.pick(
                "★ رکورد ${Fa.number(world.bestDistance.toInt())}",
                "★ Best ${Fa.number(world.bestDistance.toInt())}"
            )
        )
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = ts(r.height() * 0.25f)
        textBold.color = 0xCCFFD180.toInt()
        fitText(textBold, recordText, r.width() - pad * 2f - height * 0.006f, r.height() * 0.25f, r.height() * 0.16f)
        canvas.drawText(recordText, contentRight, r.top + r.height() * 0.69f, textBold)

        val barLeft = r.left + pad
        val barRight = contentRight
        val barHeight = max(2.5f, r.height() * 0.055f)
        val barTop = r.bottom - r.height() * 0.16f
        rect.set(barLeft, barTop, barRight, barTop + barHeight)
        fill.color = 0x55394B58
        canvas.drawRoundRect(rect, barHeight * 0.5f, barHeight * 0.5f, fill)
        val progress = world.goalProgress.coerceIn(0f, 1f)
        if (progress > 0.005f) {
            rect.set(barLeft, barTop, barLeft + (barRight - barLeft) * progress, barTop + barHeight)
            fill.color = if (world.goalReached) MINT else GOLD
            canvas.drawRoundRect(rect, barHeight * 0.5f, barHeight * 0.5f, fill)
        }
    }

    /** Small top-centre chip that exists only while the wheels are off the dirt. */
    private fun drawAirIndicator(
        canvas: Canvas,
        world: GameWorld,
        layout: GameLayout,
        width: Float,
        height: Float,
        gas: Float,
        brake: Float
    ) {
        val appear = (world.airTime / 0.12f).coerceIn(0f, 1f)
        val gapLeft = layout.speedFuel.right + height * 0.012f
        val gapRight = layout.distance.left - height * 0.012f
        val chipW = min(height * 0.360f, (gapRight - gapLeft).coerceAtLeast(height * 0.22f))
        val chipH = layout.pause.height()
        val left = width / 2f - chipW / 2f
        val top = layout.pause.top - (1f - appear) * chipH * 0.35f
        val alpha = (appear * 255f).toInt().coerceIn(0, 255)

        rect.set(left, top, left + chipW, top + chipH)
        fill.shader = null
        fill.color = Color.argb((alpha * 0xB8 / 255), 11, 20, 28)
        val radius = chipH * 0.5f
        canvas.drawRoundRect(rect, radius, radius, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(1.8f, height * 0.0024f)
        stroke.color = Color.argb((alpha * 0xCC / 255), 255, 200, 87)
        canvas.drawRoundRect(rect, radius, radius, stroke)

        val pad = chipH * 0.18f
        val textRight = left + chipW - pad
        val title = Fa.text(Loc.pick("تو هوا", "AIRBORNE"))
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = chipH * 0.30f
        textBold.color = Color.argb(alpha, 255, 200, 87)
        fitText(textBold, title, chipW * 0.56f, chipH * 0.30f, chipH * 0.19f)
        canvas.drawText(title, textRight, top + chipH * 0.40f, textBold)

        val pitchPercent = ((gas - brake).coerceIn(-1f, 1f) * 100f).toInt()
        val pitchLabel = when {
            pitchPercent > 4 -> Loc.pick("دماغه بالا ${Fa.number(pitchPercent)}٪", "Nose up ${Fa.number(pitchPercent)}%")
            pitchPercent < -4 -> Loc.pick("دماغه پایین ${Fa.number(-pitchPercent)}٪", "Nose down ${Fa.number(-pitchPercent)}%")
            else -> Loc.pick("صاف", "Level")
        }
        val sub = Fa.text("$pitchLabel • ${Fa.decimal(world.airTime, 1)} ثانیه")
        text.textAlign = Paint.Align.RIGHT
        text.textSize = chipH * 0.22f
        text.color = Color.argb((alpha * 0xCC / 255), 207, 228, 241)
        fitText(text, sub, chipW * 0.58f, chipH * 0.22f, chipH * 0.145f)
        canvas.drawText(sub, textRight, top + chipH * 0.70f, text)

        // Attitude gauge on the left: safe landing window + live nose marker.
        val gaugeCx = left + pad + chipW * 0.22f
        val gaugeY = top + chipH * 0.52f
        val half = chipW * 0.14f
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeWidth = max(2f, chipH * 0.10f)
        stroke.color = Color.argb((alpha * 0x55 / 255), 58, 75, 90)
        canvas.drawLine(gaugeCx - half, gaugeY, gaugeCx + half, gaugeY, stroke)
        stroke.color = Color.argb((alpha * 0x88 / 255), 124, 255, 178)
        canvas.drawLine(gaugeCx - half * 0.22f, gaugeY, gaugeCx + half * 0.22f, gaugeY, stroke)
        val angle = world.car.angle.coerceIn(-1.2f, 1.2f)
        val markerX = gaugeCx - (angle / 1.2f) * half
        val safe = abs(angle) < 0.20f
        val pulse = 0.5f + 0.5f * sin(world.elapsed * 8f)
        fill.color = Color.argb(
            (alpha * (0x44 + pulse * 0x33) / 255f).toInt().coerceIn(0, 255),
            if (safe) 124 else 255,
            if (safe) 255 else 200,
            if (safe) 178 else 87
        )
        canvas.drawCircle(markerX, gaugeY, chipH * 0.15f, fill)
        fill.color = Color.argb(alpha, if (safe) 124 else 255, if (safe) 255 else 200, if (safe) 178 else 87)
        canvas.drawCircle(markerX, gaugeY, chipH * 0.075f, fill)
    }

    // -------------------------------------------------------------- sliders

    /**
     * Compact vertical analogue slider: translucent rail, fill level that tracks
     * the exact toe value, a thumb that grows and glows under pressure, a small
     * percent readout pill and a tiny corner label.  Its geometry stays in the
     * bottom corner so it never covers the car or the terrain centre.
     */
    private fun drawSlider(
        canvas: Canvas,
        box: RectF,
        rawValue: Float,
        height: Float,
        label: String,
        accent: Int,
        exponent: Float
    ) {
        val value = rawValue.coerceIn(0f, 1f)
        val travel = Controls.travelFraction(value, exponent)
        val pressed = value > 0.015f
        val cx = box.centerX()
        val railW = min(box.width() * 0.42f, height * 0.042f)
        val railLeft = cx - railW / 2f
        val railRight = cx + railW / 2f
        val railTop = box.top
        val railBottom = box.bottom
        val railRadius = railW / 2f
        val thumbY = railBottom - (railBottom - railTop) * travel

        fill.shader = null

        // Soft shadow behind the rail keeps it legible over bright grass and sand.
        fill.color = 0x44000000
        rect.set(railLeft + height * 0.003f, railTop + height * 0.006f, railRight + height * 0.003f, railBottom + height * 0.006f)
        canvas.drawRoundRect(rect, railRadius, railRadius, fill)

        // Translucent glass track.
        fill.color = 0x9E0B141C.toInt()
        rect.set(railLeft, railTop, railRight, railBottom)
        canvas.drawRoundRect(rect, railRadius, railRadius, fill)
        fill.color = 0x10FFFFFF
        rect.set(railLeft + railW * 0.18f, railTop + railRadius * 0.4f, railLeft + railW * 0.42f, railBottom - railRadius * 0.4f)
        canvas.drawRoundRect(rect, railW * 0.12f, railW * 0.12f, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(1.5f, height * 0.0020f)
        stroke.color = withAlpha(accent, (0x55 + value * 0x55).toInt())
        rect.set(railLeft, railTop, railRight, railBottom)
        canvas.drawRoundRect(rect, railRadius, railRadius, stroke)

        // Subtle 25 / 50 / 75 % notches so feathering around 10-40 % reads clearly.
        stroke.strokeWidth = max(1.2f, height * 0.0014f)
        stroke.color = 0x44FFFFFF
        val notchInset = railW * 0.30f
        for (i in 1..3) {
            val ny = railBottom - (railBottom - railTop) * (i / 4f)
            canvas.drawLine(railLeft + notchInset, ny, railLeft + railW * 0.52f, ny, stroke)
        }

        // Fill level rises from the bottom to the thumb.
        val inset = max(1.5f, railW * 0.085f)
        val fillTop = thumbY.coerceIn(railTop + inset, railBottom - inset)
        if (value > 0.004f) {
            rect.set(railLeft + inset, fillTop, railRight - inset, railBottom - inset)
            fill.color = withAlpha(accent, (0x88 + value * 0x66).toInt().coerceAtMost(0xFF))
            canvas.drawRoundRect(rect, railRadius - inset, railRadius - inset, fill)
            fill.color = 0x30FFFFFF
            rect.set(railLeft + inset, fillTop, railLeft + railW * 0.42f, railBottom - inset)
            canvas.drawRoundRect(rect, railW * 0.14f, railW * 0.14f, fill)
        }

        // Thumb handle: horizontal capsule that pops and glows with pressure.
        val press = min(1f, value * 5f)
        val thumbW = railW * (1.70f + press * 0.14f)
        val thumbH = max(height * 0.028f, railW * 0.82f) * (1f + press * 0.08f)
        val thumbLeft = cx - thumbW / 2f
        val thumbRight = cx + thumbW / 2f
        val thumbTop = (thumbY - thumbH / 2f).coerceIn(railTop - thumbH * 0.35f, railBottom - thumbH * 0.65f)
        val thumbBottom = thumbTop + thumbH
        if (pressed) {
            fill.color = withAlpha(accent, (40 + press * 70).toInt())
            rect.set(thumbLeft - height * 0.006f - press * height * 0.004f, thumbTop - height * 0.006f - press * height * 0.004f, thumbRight + height * 0.006f + press * height * 0.004f, thumbBottom + height * 0.006f + press * height * 0.004f)
            canvas.drawRoundRect(rect, thumbH * 0.7f, thumbH * 0.7f, fill)
        }
        fill.color = 0x55000000
        rect.set(thumbLeft + height * 0.002f, thumbTop + height * 0.005f, thumbRight + height * 0.002f, thumbBottom + height * 0.005f)
        canvas.drawRoundRect(rect, thumbH * 0.5f, thumbH * 0.5f, fill)
        fill.color = 0xF2101C26.toInt()
        rect.set(thumbLeft, thumbTop, thumbRight, thumbBottom)
        canvas.drawRoundRect(rect, thumbH * 0.5f, thumbH * 0.5f, fill)
        fill.color = withAlpha(accent, (0x66 + press * 0x66).toInt())
        rect.set(thumbLeft + thumbW * 0.10f, thumbTop + thumbH * 0.14f, thumbRight - thumbW * 0.10f, thumbTop + thumbH * 0.58f)
        canvas.drawRoundRect(rect, thumbH * 0.28f, thumbH * 0.28f, fill)
        stroke.strokeWidth = max(1.8f, height * 0.0026f)
        stroke.color = blendColor(accent, 0xFFFFFFFF.toInt(), 0.15f + press * 0.35f)
        rect.set(thumbLeft, thumbTop, thumbRight, thumbBottom)
        canvas.drawRoundRect(rect, thumbH * 0.5f, thumbH * 0.5f, stroke)
        // Three tiny grip lines inside the thumb.
        stroke.strokeWidth = max(1.2f, height * 0.0017f)
        stroke.color = withAlpha(0xFFF4F8FB.toInt(), (150 + press * 90).toInt())
        val gripGap = thumbW * 0.14f
        canvas.drawLine(cx - gripGap, thumbY - thumbH * 0.12f, cx - gripGap, thumbY + thumbH * 0.12f, stroke)
        canvas.drawLine(cx, thumbY - thumbH * 0.15f, cx, thumbY + thumbH * 0.15f, stroke)
        canvas.drawLine(cx + gripGap, thumbY - thumbH * 0.12f, cx + gripGap, thumbY + thumbH * 0.12f, stroke)

        // Small percent readout pill above the rail.
        val pillW = min(box.width() * 0.96f, height * 0.116f)
        val pillH = height * 0.046f
        val pillTop = railTop - pillH - height * 0.014f
        val pillLeft = cx - pillW / 2f
        val pillRight = cx + pillW / 2f
        rect.set(pillLeft, pillTop, pillRight, pillTop + pillH)
        fill.color = if (pressed) withAlpha(accent, 0x44) else 0xAA0B141C.toInt()
        canvas.drawRoundRect(rect, pillH * 0.5f, pillH * 0.5f, fill)
        fill.color = 0x9E0B141C.toInt()
        if (pressed) {
            // Keep the dark glass base so the percentage stays high contrast.
            canvas.drawRoundRect(rect, pillH * 0.5f, pillH * 0.5f, fill)
            fill.color = withAlpha(accent, (30 + press * 50).toInt())
            canvas.drawRoundRect(rect, pillH * 0.5f, pillH * 0.5f, fill)
        }
        stroke.strokeWidth = max(1.5f, height * 0.0020f)
        stroke.color = withAlpha(if (pressed) accent else 0xFFFFFFFF.toInt(), if (pressed) 0xCC else 0x44)
        canvas.drawRoundRect(rect, pillH * 0.5f, pillH * 0.5f, stroke)

        val percent = (value * 100f).roundToInt().coerceIn(0, 100)
        val percentText = Fa.text(
            Loc.pick("${Fa.number(percent)}٪", "${Fa.number(percent)}%")
        )
        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = pillH * 0.58f
        textBold.color = if (pressed) blendColor(0xFFF4F8FB.toInt(), accent, 0.35f + press * 0.25f) else 0xCCE8F2F8.toInt()
        fitText(textBold, percentText, pillW - pillH * 0.35f, pillH * 0.58f, pillH * 0.36f)
        canvas.drawText(percentText, cx, pillTop + pillH * 0.68f, textBold)

        // Tiny corner label above the readout (never vertical).
        val shownLabel = Fa.text(label)
        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = height * 0.0185f
        textBold.color = blendColor(0xAAE8F2F8.toInt(), accent, 0.35f + value * 0.45f)
        fitText(textBold, shownLabel, box.width() * 1.05f, height * 0.0185f, height * 0.0135f)
        canvas.drawText(shownLabel, cx, pillTop - height * 0.010f, textBold)
    }

    // ------------------------------------------------------------- helpers

    private fun gameLayout(width: Float, height: Float): GameLayout {
        if (cachedLayout == null || cachedLayoutWidth != width || cachedLayoutHeight != height ||
            cachedLeftHanded != accessibility.leftHanded || cachedLargePedals != accessibility.largePedals
        ) {
            cachedLayout = UiLayout.game(width, height, accessibility.leftHanded, accessibility.largePedals)
            cachedLayoutWidth = width
            cachedLayoutHeight = height
            cachedLeftHanded = accessibility.leftHanded
            cachedLargePedals = accessibility.largePedals
        }
        return cachedLayout!!
    }

    private fun fitText(paint: Paint, value: String, maxWidth: Float, desired: Float, minSize: Float) {
        paint.textSize = desired
        val width = paint.measureText(value)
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
}
