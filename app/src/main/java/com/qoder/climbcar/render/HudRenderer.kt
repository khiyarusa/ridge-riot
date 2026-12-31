package com.qoder.climbcar.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.qoder.climbcar.game.DriveMath
import com.qoder.climbcar.game.GameState
import com.qoder.climbcar.game.GameWorld
import com.qoder.climbcar.i18n.Loc
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Minimal in-run HUD: one compact top strip (pause, speed + fuel, distance +
 * record) and two translucent round hold pedals in the bottom corners.  The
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
        brake: Float
    ) {
        ensureFonts()
        val layout = gameLayout(width, height)
        val running = world.state == GameState.RUNNING

        drawPauseButton(canvas, layout.pause, height)
        drawSpeedFuel(canvas, world, layout.speedFuel, height)
        drawDistance(canvas, world, layout.distance, height)

        if (running && world.car.isAirborne) {
            drawAirIndicator(canvas, world, layout, width, height)
        }

        if (running) {
            drawPedal(
                canvas, layout.brakeTrack, brake, height,
                label = Loc.pick("ترمز", "BRAKE"),
                accent = CORAL,
                isGas = false
            )
            drawPedal(
                canvas, layout.gasTrack, gas, height,
                label = Loc.pick("گاز", "GAS"),
                accent = MINT,
                isGas = true
            )
        }
    }

    private fun drawGlass(canvas: Canvas, r: RectF, radius: Float, height: Float, border: Int) {
        fill.shader = null
        fill.color = GLASS
        canvas.drawRoundRect(r, radius, radius, fill)
        fill.color = 0x12FFFFFF
        rect.set(r.left + radius * 0.4f, r.top + radius * 0.16f, r.right - radius * 0.4f, r.centerY())
        canvas.drawRoundRect(rect, radius * 0.5f, radius * 0.5f, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(1.5f, height * 0.0022f)
        stroke.color = border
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
        textBold.textSize = pillH * 0.22f
        textBold.color = if (low) accent else 0xCCE8F2F8.toInt()
        fitText(textBold, fuelText, (barRight - barLeft), pillH * 0.22f, pillH * 0.15f)
        canvas.drawText(fuelText, barRight, r.centerY() - pillH * 0.06f, textBold)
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
        textBlack.textSize = r.height() * 0.46f
        textBlack.color = Color.WHITE
        fitText(textBlack, distanceText, r.width() - pad * 2f - height * 0.006f, r.height() * 0.46f, r.height() * 0.26f)
        canvas.drawText(distanceText, contentRight, r.top + r.height() * 0.45f, textBlack)

        val recordText = Fa.text(
            Loc.pick(
                "★ رکورد ${Fa.number(world.bestDistance.toInt())}",
                "★ Best ${Fa.number(world.bestDistance.toInt())}"
            )
        )
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = r.height() * 0.22f
        textBold.color = 0xCCFFD180.toInt()
        fitText(textBold, recordText, r.width() - pad * 2f - height * 0.006f, r.height() * 0.22f, r.height() * 0.15f)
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
        height: Float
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

        val sub = Fa.text(
            Loc.pick(
                "کنترل ۰٪ • ${Fa.decimal(world.airTime, 1)} ثانیه",
                "Control 0% • ${Fa.decimal(world.airTime, 1)} s"
            )
        )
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

    // -------------------------------------------------------------- pedals

    /**
     * Round translucent hold pedal.  Pressing scales the disc, lights the outer
     * ring, fills a progress arc with the smoothed throttle/brake and sends a
     * soft ripple outward; the thumb gets instant feedback without covering the
     * terrain with tall rails.
     */
    private fun drawPedal(
        canvas: Canvas,
        box: RectF,
        rawValue: Float,
        height: Float,
        label: String,
        accent: Int,
        isGas: Boolean
    ) {
        val value = rawValue.coerceIn(0f, 1f)
        val pressed = value > 0.02f
        val cx = box.centerX()
        val cy = box.centerY()
        val baseRadius = box.width() * 0.5f
        val scale = 1f + value * 0.050f
        val radius = baseRadius * scale

        fill.shader = null
        // Soft shadow keeps the disc legible over bright grass and dark soil.
        fill.color = 0x55000000
        canvas.drawCircle(cx + height * 0.004f, cy + height * 0.007f, radius, fill)

        // Translucent glass body.
        fill.color = 0xA6071018.toInt()
        canvas.drawCircle(cx, cy, radius, fill)

        // Accent tint grows with pressure so the press is visible in a glance.
        fill.color = withAlpha(accent, (0x26 + value * 0x55).toInt())
        canvas.drawCircle(cx, cy, radius * 0.88f, fill)

        // Top gloss crescent.
        fill.color = 0x22FFFFFF
        rect.set(cx - radius * 0.66f, cy - radius * 0.78f, cx + radius * 0.66f, cy - radius * 0.18f)
        canvas.drawOval(rect, fill)

        // Outer ring + press ripple.
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeWidth = max(2f, height * 0.0038f)
        stroke.color = withAlpha(accent, (0x88 + value * 0x66).toInt())
        canvas.drawCircle(cx, cy, radius, stroke)
        if (pressed) {
            val ripple = (value * 0.16f + 0.015f * sin(value * 12f))
            stroke.strokeWidth = max(2f, height * 0.0030f)
            stroke.color = withAlpha(accent, ((1f - value * 0.55f) * 0x66).toInt())
            canvas.drawCircle(cx, cy, radius * (1f + ripple), stroke)
        }

        // Value arc around the outer edge.
        val arcRadius = radius * 0.86f
        arcRect.set(cx - arcRadius, cy - arcRadius, cx + arcRadius, cy + arcRadius)
        stroke.strokeWidth = max(3f, height * 0.008f)
        stroke.color = 0x33FFFFFF
        canvas.drawArc(arcRect, 0f, 360f, false, stroke)
        if (value > 0.01f) {
            stroke.color = accent
            canvas.drawArc(arcRect, -90f, 360f * value, false, stroke)
        }

        // Icon + label.
        val iconCy = cy - radius * 0.20f
        val labelY = cy + radius * 0.48f
        if (isGas) {
            // Twin upward chevrons: obvious "go".
            stroke.strokeWidth = max(3f, radius * 0.10f)
            stroke.color = blendColor(accent, 0xFFFFFFFF.toInt(), 0.25f + value * 0.45f)
            val w = radius * 0.30f
            val h = radius * 0.16f
            path.reset()
            path.moveTo(cx - w, iconCy + h * 0.25f)
            path.lineTo(cx, iconCy - h * 0.65f)
            path.lineTo(cx + w, iconCy + h * 0.25f)
            canvas.drawPath(path, stroke)
            path.reset()
            path.moveTo(cx - w, iconCy + h * 1.15f)
            path.lineTo(cx, iconCy + h * 0.25f)
            path.lineTo(cx + w, iconCy + h * 1.15f)
            canvas.drawPath(path, stroke)
        } else {
            // Octagonal stop ring with a solid core: "brake".
            val oct = radius * 0.26f
            path.reset()
            for (i in 0 until 8) {
                val a = (i * 45f + 22.5f) * Math.PI.toFloat() / 180f
                val px = cx + cos(a) * oct
                val py = iconCy + sin(a) * oct
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            stroke.strokeWidth = max(3f, radius * 0.10f)
            stroke.color = blendColor(accent, 0xFFFFFFFF.toInt(), 0.25f + value * 0.45f)
            canvas.drawPath(path, stroke)
            fill.color = blendColor(accent, 0xFFFFFFFF.toInt(), 0.20f + value * 0.40f)
            canvas.drawCircle(cx, iconCy, radius * 0.10f, fill)
        }

        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = radius * 0.34f
        textBold.color = blendColor(0xFFF4F8FB.toInt(), accent, 0.20f + value * 0.45f)
        val shown = Fa.text(label)
        fitText(textBold, shown, radius * 1.28f, radius * 0.34f, radius * 0.22f)
        canvas.drawText(shown, cx, labelY, textBold)
    }

    // ------------------------------------------------------------- helpers

    private fun gameLayout(width: Float, height: Float): GameLayout {
        if (cachedLayout == null || cachedLayoutWidth != width || cachedLayoutHeight != height) {
            cachedLayout = UiLayout.game(width, height)
            cachedLayoutWidth = width
            cachedLayoutHeight = height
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
