package com.qoder.climbcar.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.qoder.climbcar.game.DriveMath
import com.qoder.climbcar.i18n.Loc
import com.qoder.climbcar.game.GameState
import com.qoder.climbcar.game.GameWorld
import com.qoder.climbcar.game.SurfaceKind
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * In-run HUD layer: pause/coins/speed/distance, air attitude board and analog pedal
 * tracks. Extracted from GameRenderer so gameplay scene and HUD can evolve separately.
 */
class HudRenderer {

    private companion object {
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
    private val rect = RectF()
    private val tempPathFuel = android.graphics.Path()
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
        val pad = height * 0.030f

        drawPauseButton(canvas, layout.pause, height)
        drawCoinPill(canvas, world, layout, height, pad)
        drawFuelPill(canvas, world, layout, height, pad)
        drawSpeedChip(canvas, world, height, pad)
        drawSurfaceChip(canvas, world, height, pad)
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
        val bestText = Fa.text(
            Loc.pick(
                "رکورد ${Fa.number(world.bestDistance.toInt())}",
                "Best ${Fa.number(world.bestDistance.toInt())}"
            )
        )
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
        canvas.drawText(Fa.text("متر"), innerRight - distanceWidth - panelH * 0.06f, top + panelH * 0.535f, textMedium)

        val goalReached = world.goalReached
        val barTop = top + panelH * 0.795f
        val barHeight = panelH * 0.060f
        text.color = if (goalReached) MINT else ICE
        text.textAlign = Paint.Align.RIGHT
        text.textSize = panelH * 0.125f
        val goalLabel = if (goalReached) {
            Loc.pick("هدف زده شد", "Goal cleared")
        } else {
            Loc.pick(
                "تا هدف ${Fa.number(world.goalDistance.toInt())}",
                "Goal ${Fa.number(world.goalDistance.toInt())}"
            )
        }
        canvas.drawText(Fa.text(goalLabel), innerRight, barTop - panelH * 0.065f, text)
        text.textAlign = Paint.Align.LEFT
        text.color = if (goalReached) MINT else 0xFFFFD180.toInt()
        val percentText = Fa.text(
            Loc.pick(
                "${Fa.number((world.goalProgress * 100f).toInt())}٪",
                "${Fa.number((world.goalProgress * 100f).toInt())}%"
            )
        )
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
        // Slow specular glint orbiting the coin so the currency pill feels alive.
        val glint = (world.elapsed * 0.9f) % 1f
        val glintAngle = glint * 6.2831855f - 1.5707964f
        fill.color = 0xCCFFFFFF.toInt()
        canvas.drawCircle(
            coinX + kotlin.math.cos(glintAngle) * pillHeight * 0.21f,
            coinY + sin(glintAngle) * pillHeight * 0.21f,
            pillHeight * 0.045f,
            fill
        )

        val coinText = Fa.number(world.runCoins)
        textBold.color = Color.WHITE
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = pillHeight * 0.46f
        fitText(textBold, coinText, pillWidth - pillHeight * 0.78f, pillHeight * 0.46f, pillHeight * 0.30f)
        canvas.drawText(coinText, right - pillHeight * 0.24f, coinY + pillHeight * 0.16f, textBold)
    }

    /** Slim tank gauge beside the coin pill; pulses amber/coral when fuel runs low. */
    private fun drawFuelPill(
        canvas: Canvas,
        world: GameWorld,
        layout: GameLayout,
        height: Float,
        pad: Float
    ) {
        val pillHeight = height * 0.072f
        val pillWidth = height * 0.205f
        val coinLeft = layout.pause.right + height * 0.014f
        val left = coinLeft + height * 0.175f + height * 0.012f
        val top = pad + (layout.pause.height() - pillHeight) * 0.5f
        val right = left + pillWidth
        val bottom = top + pillHeight
        val fraction = (world.fuel / world.maxFuel).coerceIn(0f, 1f)
        val low = fraction < 0.24f
        val pulse = 0.5f + 0.5f * sin(world.elapsed * 7f)
        val accent = when {
            fraction < 0.12f -> CORAL
            low -> GOLD
            else -> MINT
        }

        rect.set(left, top, right, bottom)
        fill.shader = null
        fill.color = PANEL
        canvas.drawRoundRect(rect, pillHeight * 0.5f, pillHeight * 0.5f, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(2f, height * 0.0022f)
        stroke.color = if (low) withAlpha(CORAL, (120 + pulse * 110).toInt()) else 0x2EFFFFFF
        canvas.drawRoundRect(rect, pillHeight * 0.5f, pillHeight * 0.5f, stroke)

        val iconCx = left + pillHeight * 0.42f
        val iconCy = rect.centerY()
        fill.color = accent
        tempPathFuel.reset()
        tempPathFuel.moveTo(iconCx, iconCy - pillHeight * 0.22f)
        tempPathFuel.quadTo(iconCx + pillHeight * 0.20f, iconCy + pillHeight * 0.04f, iconCx, iconCy + pillHeight * 0.18f)
        tempPathFuel.quadTo(iconCx - pillHeight * 0.20f, iconCy + pillHeight * 0.04f, iconCx, iconCy - pillHeight * 0.22f)
        tempPathFuel.close()
        canvas.drawPath(tempPathFuel, fill)

        val barLeft = left + pillHeight * 0.74f
        val barRight = right - pillHeight * 0.58f
        val barTop = top + pillHeight * 0.34f
        val barHeight = pillHeight * 0.26f
        rect.set(barLeft, barTop, barRight, barTop + barHeight)
        fill.color = 0x55394B58
        canvas.drawRoundRect(rect, barHeight * 0.5f, barHeight * 0.5f, fill)
        if (fraction > 0.01f) {
            rect.set(barLeft, barTop, barLeft + (barRight - barLeft) * fraction, barTop + barHeight)
            fill.color = accent
            canvas.drawRoundRect(rect, barHeight * 0.5f, barHeight * 0.5f, fill)
        }
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = pillHeight * 0.30f
        textBold.color = if (low) accent else 0xFFE8F2F8.toInt()
        val fuelText = Fa.text(
            Loc.pick(
                "${Fa.number((fraction * 100f).toInt())}٪",
                "${Fa.number((fraction * 100f).toInt())}%"
            )
        )
        fitText(textBold, fuelText, barRight - barLeft, pillHeight * 0.30f, pillHeight * 0.20f)
        canvas.drawText(fuelText, barRight, bottom - pillHeight * 0.22f, textBold)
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
            Fa.text(Loc.pick("د${Fa.number(gear)}", "G${Fa.number(gear)}")),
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

    /**
     * Material chip under the speedometer.  Only appears on special surfaces so
     * the player gets instant feedback for bridges, ice, water and mud without
     * covering the pedal sliders.
     */
    private fun drawSurfaceChip(canvas: Canvas, world: GameWorld, height: Float, pad: Float) {
        val kind = world.terrain.surfaceKindAt(world.car.x + 0.9f)
        if (kind == SurfaceKind.GROUND) return
        val accent = when (kind) {
            SurfaceKind.BRIDGE -> 0xFFD9A066.toInt()
            SurfaceKind.ICE -> 0xFFBFE9FF.toInt()
            SurfaceKind.WATER -> 0xFF57B6EF.toInt()
            SurfaceKind.MUD -> 0xFFB98154.toInt()
            else -> GOLD
        }
        val title = when (kind) {
            SurfaceKind.BRIDGE -> Loc.pick("پل چوبی", "Wooden bridge")
            SurfaceKind.ICE -> Loc.pick("یخ لیز", "Ice sheet")
            SurfaceKind.WATER -> Loc.pick("آب", "Water")
            SurfaceKind.MUD -> Loc.pick("گِل", "Mud")
            else -> ""
        }
        val hint = when (kind) {
            SurfaceKind.BRIDGE -> Loc.pick("چسبندگی خوب", "Strong grip")
            SurfaceKind.ICE -> Loc.pick("فرمان کم، مراقب باش", "Low grip, easy does it")
            SurfaceKind.WATER -> Loc.pick("کشش آب", "Water drag")
            SurfaceKind.MUD -> Loc.pick("کندی و کشش کم", "Slow and slippery")
            else -> ""
        }
        val chipHeight = height * 0.062f
        val chipWidth = height * 0.292f
        val left = pad
        val top = pad + height * 0.200f
        val slide = (world.elapsed * 6f).coerceIn(0f, 1f)
        val eased = slide * slide * (3f - 2f * slide)
        val x = left - (1f - eased) * height * 0.03f
        rect.set(x, top, x + chipWidth, top + chipHeight)
        fill.shader = null
        fill.color = 0xD90B141C.toInt()
        canvas.drawRoundRect(rect, chipHeight * 0.34f, chipHeight * 0.34f, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(1.6f, height * 0.002f)
        stroke.color = withAlpha(accent, 0xAA)
        canvas.drawRoundRect(rect, chipHeight * 0.34f, chipHeight * 0.34f, stroke)
        fill.color = withAlpha(accent, 0xCC)
        canvas.drawCircle(x + chipHeight * 0.42f, top + chipHeight * 0.50f, chipHeight * 0.20f, fill)
        fill.color = 0x66FFFFFF
        canvas.drawCircle(x + chipHeight * 0.37f, top + chipHeight * 0.43f, chipHeight * 0.07f, fill)
        textBold.textAlign = Paint.Align.LEFT
        textBold.textSize = chipHeight * 0.34f
        textBold.color = Color.WHITE
        fitText(textBold, Fa.text(title), chipWidth * 0.62f, chipHeight * 0.34f, chipHeight * 0.22f)
        canvas.drawText(Fa.text(title), x + chipHeight * 0.76f, top + chipHeight * 0.43f, textBold)
        text.textAlign = Paint.Align.LEFT
        text.textSize = chipHeight * 0.22f
        text.color = withAlpha(accent, 0xDD)
        fitText(text, Fa.text(hint), chipWidth * 0.70f, chipHeight * 0.22f, chipHeight * 0.14f)
        canvas.drawText(Fa.text(hint), x + chipHeight * 0.76f, top + chipHeight * 0.76f, text)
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
            Fa.text(
                Loc.pick(
                    "${Fa.number((value * 100f).toInt())}٪",
                    "${Fa.number((value * 100f).toInt())}%"
                )
            ),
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
        val pulse = 0.5f + 0.5f * sin(world.elapsed * 8f)
        fill.color = withAlpha(if (safe) MINT else GOLD, (0x22 + (pulse * 0x22).toInt()))
        canvas.drawCircle(markerX, barY, panelH * (0.15f + pulse * 0.055f), fill)
        fill.color = if (safe) MINT else GOLD
        canvas.drawCircle(markerX, barY, panelH * 0.075f, fill)

        text.textAlign = Paint.Align.CENTER
        text.textSize = panelH * 0.108f
        text.color = 0x99BFE0EE.toInt()
        canvas.drawText(
            Fa.text(
                Loc.pick(
                    "هوا ${Fa.decimal(world.airTime, 1)} ثانیه • گاز و ترمز فقط چرخ رو می‌چرخونن",
                    "Air ${Fa.decimal(world.airTime, 1)} s • throttle and brake only spin the wheels"
                )
            ),
            cx,
            top + panelH * 0.91f,
            text
        )
    }

    // ------------------------------------------------------------- overlays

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
}
