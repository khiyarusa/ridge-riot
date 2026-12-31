package com.qoder.climbcar.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.qoder.climbcar.game.Car
import com.qoder.climbcar.game.CarCosmetics
import com.qoder.climbcar.game.CarProfile
import com.qoder.climbcar.game.CarSilhouette
import com.qoder.climbcar.game.Cosmetics
import com.qoder.climbcar.game.DecalStyle
import com.qoder.climbcar.game.DriverCosmetics
import com.qoder.climbcar.game.OutfitStyle
import com.qoder.climbcar.game.RoofCargoStyle
import com.qoder.climbcar.game.Terrain
import com.qoder.climbcar.game.Tuning
import com.qoder.climbcar.game.WheelStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Vector car painter shared by the gameplay renderer and the garage preview.
 *
 * The silhouette is authored in metres so it lines up with the physics body, and
 * [detail] lets the same drawing scale from a two-tone sketch on the low preset to
 * panel gaps, coil springs, brake calipers and a waving roof flag on ultra.
 */
class CarArtist {

    companion object {
        /**
         * Extra body pitch layered on top of the rigid-body angle (radians).
         * Negative lifts the nose (acceleration squat), positive dips it (brake
         * dive). Deterministic and pure so tests can verify the sign.
         */
        fun visualLeanRadians(car: Car): Float = (
            (car.brakeInput - car.throttle) * 0.032f +
                car.bodyPitch * 0.075f +
                (car.longitudinalAccel * -0.0034f).coerceIn(-0.045f, 0.045f)
            ).coerceIn(-0.135f, 0.135f)
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bodyShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bodyDarkPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rockerPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, -0.55f, 0f, -0.15f,
            intArrayOf(0xFF9ACBE4.toInt(), 0xFF4E7891.toInt(), 0xFF233C4E.toInt(), 0xFF172A38.toInt()),
            floatArrayOf(0f, 0.38f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    private val glassTrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFB9C3CC.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 0.020f
        strokeCap = Paint.Cap.ROUND
    }
    private val tirePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF191D23.toInt() }
    private val tireShaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            0f, 0f, Car.WHEEL_RADIUS,
            intArrayOf(0xFF3A4049.toInt(), 0xFF232830.toInt(), 0xFF15181D.toInt(), 0xFF0C0E12.toInt()),
            floatArrayOf(0f, 0.55f, 0.86f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    private val treadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF3C434D.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 0.036f
        strokeCap = Paint.Cap.ROUND
    }
    private val sidewallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x33FFFFFF
        style = Paint.Style.STROKE
        strokeWidth = 0.018f
    }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE9DFC8.toInt() }
    private val rimDarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF8E8676.toInt() }
    private val rimShadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66101418 }
    private val hubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF4A505A.toInt() }
    private val discPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF8D9299.toInt() }
    private val discInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF666B72.toInt() }
    private val caliperPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val chromePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD8DEE5.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 0.035f
        strokeCap = Paint.Cap.ROUND
    }
    private val chromeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD8DEE5.toInt() }
    private var shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            0f, 0f, 1f,
            intArrayOf(0xD80A0705.toInt(), 0x9A0A0705.toInt(), 0x400A0705, 0x000A0705),
            floatArrayOf(0f, 0.42f, 0.76f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    private val shadowCorePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val softShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bodySweepPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }
    private val facetPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val scratchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val headlightGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            0.94f, 0.04f, 0.34f,
            intArrayOf(0xE8FFF6B0.toInt(), 0x55FFF6B0, 0x00FFF6B0),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    private val headlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFF4B8.toInt() }
    private val lensPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            0.96f, 0.03f, 0.13f,
            intArrayOf(0xFFFFFBDA.toInt(), 0xFFFFE87A.toInt(), 0xFFD9A93A.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    private val tailLightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF9E1B16.toInt() }
    private val tailGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            -1.00f, 0.05f, 0.44f,
            intArrayOf(0xDCFF3B30.toInt(), 0x55FF3B30, 0x00FF3B30),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    private val driverPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF0BE93.toInt() }
    private val helmetPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val visorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1B2A36.toInt() }
    private val gogglePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF22303C.toInt() }
    private val seatPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2B3138.toInt() }
    private val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x661B2430
        style = Paint.Style.STROKE
        strokeWidth = 0.018f
    }
    private val seamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x88202A34.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 0.013f
    }
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x55FFFFFF
        style = Paint.Style.STROKE
        strokeWidth = 0.018f
        strokeCap = Paint.Cap.ROUND
    }
    private val luggagePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val luggageStrapPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF6E7CE.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 0.030f
        strokeCap = Paint.Cap.ROUND
    }
    private val suspensionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF3A3F47.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 0.070f
        strokeCap = Paint.Cap.ROUND
    }
    private val springPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.030f
        strokeCap = Paint.Cap.ROUND
    }
    private val shockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF5B636D.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 0.045f
        strokeCap = Paint.Cap.ROUND
    }
    private val bumperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF3D444D.toInt() }
    private val skidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFB9C0C7.toInt() }
    private val mudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF23262B.toInt() }
    private val dirtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x662B1B10 }
    private val trimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xE8FFFFFF.toInt()
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val platePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE8E3D8.toInt() }

    private val bodyPath = Path()
    private val glassPath = Path()
    private val tempPath = Path()
    private val rect = RectF()

    private var shaderProfile: CarProfile? = null
    private var shaderPaint = -1
    private var shaderRoof = -1
    private var shaderAccent = -1
    private var shaderHelmet = -1
    private var activeCosmetics = CarCosmetics()
    private var activeDriver = DriverCosmetics()
    private var activeRoof = 0
    private var activeAccent = 0
    private var activeHelmet = 0
    private var activeLuggage = 0

    private fun prepare(profile: CarProfile, cosmetics: CarCosmetics, driver: DriverCosmetics) {
        val c = Cosmetics.normalized(cosmetics)
        val dr = Cosmetics.normalized(driver)
        activeCosmetics = c
        activeDriver = dr
        activeRoof = if (c.roof == 0) profile.roof else Cosmetics.ROOF_COLOURS[c.roof]
        activeAccent = if (c.accent == 0) profile.accent else Cosmetics.ACCENT_COLOURS[c.accent]
        activeHelmet = if (dr.helmet == 0) profile.helmet else when (dr.helmet) {
            1 -> 0xFFF5F5F5.toInt()
            2 -> 0xFF7CFFB2.toInt()
            3 -> 0xFFFFC857.toInt()
            else -> 0xFF7C4DFF.toInt()
        }
        activeLuggage = profile.luggage
        if (shaderProfile != profile || shaderPaint != c.paint || shaderRoof != c.roof ||
            shaderAccent != c.accent || shaderHelmet != dr.helmet
        ) {
            shaderProfile = profile
            shaderPaint = c.paint
            shaderRoof = c.roof
            shaderAccent = c.accent
            shaderHelmet = dr.helmet
            val body = if (c.paint == 0) profile.body else Cosmetics.PAINT_COLOURS[c.paint]
            val bodyLight = if (c.paint == 0) profile.bodyLight else Atmosphere.lighten(body, 0.34f)
            val bodyDark = if (c.paint == 0) profile.bodyDark else Atmosphere.darken(body, 0.36f)
            val bodyShadow = if (c.paint == 0) profile.bodyShadow else Atmosphere.darken(body, 0.56f)
            bodyPaint.shader = LinearGradient(
                0f, -0.62f, 0f, 0.38f,
                intArrayOf(
                    Atmosphere.lighten(bodyLight, 0.34f),
                    Atmosphere.lighten(bodyLight, 0.12f),
                    bodyLight,
                    body,
                    bodyDark,
                    Atmosphere.darken(bodyDark, 0.28f)
                ),
                floatArrayOf(0f, 0.14f, 0.32f, 0.58f, 0.84f, 1f),
                Shader.TileMode.CLAMP
            )
            bodySweepPaint.shader = LinearGradient(
                -0.75f, -0.62f, 0.75f, 0.38f,
                intArrayOf(
                    0x00FFFFFF, 0x30FFFFFF, 0x12FFFFFF, 0x00000000,
                    0x26000000, 0x0CFFFFFF, 0x00000000
                ),
                floatArrayOf(0f, 0.14f, 0.27f, 0.44f, 0.68f, 0.84f, 1f),
                Shader.TileMode.CLAMP
            )
            bodyShadowPaint.color = if (c.paint == 0) profile.bodyShadow else bodyShadow
            bodyDarkPaint.color = if (c.paint == 0) profile.bodyDark else bodyDark
            rockerPaint.color = Atmosphere.darken(bodyDarkPaint.color, 0.30f)
            helmetPaint.color = activeHelmet
            luggagePaint.color = profile.luggage
            caliperPaint.color = Atmosphere.mix(activeAccent, 0xFFD32F2F.toInt(), 0.45f)
        }
    }

    // ------------------------------------------------------------------ main

    fun draw(
        canvas: Canvas,
        car: Car,
        terrain: Terrain,
        profile: CarProfile,
        showShadow: Boolean = true,
        braking: Boolean = false,
        detail: Float = 1f,
        time: Float = 0f,
        tuning: Tuning = Tuning(),
        cosmetics: CarCosmetics = CarCosmetics(),
        driver: DriverCosmetics = DriverCosmetics()
    ) {
        prepare(profile, cosmetics, driver)
        val d = detail.coerceIn(0.35f, 1.6f)
        val silhouetteLift = if (profile.silhouette == CarSilhouette.MONSTER) 0.10f else 0f
        val lift = tuning.suspension.coerceIn(0, 10) * 0.010f + silhouetteLift
        val wheelScale = (1f + tuning.tires.coerceIn(0, 10) * 0.012f) * profile.wheelVisualScale

        if (showShadow) {
            val groundY = terrain.surfaceY(car.x)
            val rearGround = terrain.surfaceY(car.rearWheel.x)
            val frontGround = terrain.surfaceY(car.frontWheel.x)
            val bottomY = car.y + Car.WHEEL_Y + Car.WHEEL_RADIUS
            val distanceToGround = (groundY - bottomY).coerceAtLeast(0f)
            if (distanceToGround < 5.6f) {
                // Fade with height, but keep a readable projected shadow even in
                // air shots: no gameplay frame ever ships without a shadow.
                val raw = (1f - distanceToGround / 5.6f).coerceIn(0f, 1f)
                val fade = maxOf(0.28f, raw * raw * raw)
                // Sun is upper-right everywhere, so the shadow falls down-left.
                val shiftX = -0.13f - distanceToGround * 0.11f
                val width = 1.22f + distanceToGround * 0.17f

                // 1) Wide soft ambient occlusion pool.
                canvas.save()
                canvas.translate(car.x + shiftX, groundY + 0.07f)
                canvas.scale(width, 0.20f + distanceToGround * 0.04f)
                shadowPaint.alpha = (255 * fade).toInt().coerceIn(0, 255)
                canvas.drawCircle(0f, 0f, 1f, shadowPaint)
                canvas.restore()
                shadowPaint.alpha = 255

                // 2) Long directional cast shadow stretching toward lower-left.
                softShadowPaint.color = Color.argb((fade * 135f).toInt().coerceIn(0, 140), 9, 6, 4)
                canvas.save()
                canvas.translate(car.x - 0.38f - distanceToGround * 0.20f, groundY + 0.055f)
                canvas.rotate(-3.5f)
                canvas.scale(1.12f, 0.105f)
                canvas.drawOval(-1.0f, -1.0f, 1.0f, 1.0f, softShadowPaint)
                canvas.restore()

                if (d > 0.55f) {
                    // 3) Dense contact core directly beneath the chassis.
                    shadowCorePaint.color = Color.argb((fade * 205f).toInt().coerceIn(0, 210), 8, 5, 4)
                    canvas.drawOval(
                        car.x - 0.96f + shiftX * 0.45f, groundY - 0.020f,
                        car.x + 0.92f + shiftX * 0.45f, groundY + 0.100f,
                        shadowCorePaint
                    )
                    // 4) Tight, near-black tyre contact patches under each wheel.
                    for (wheel in 0..1) {
                        val wx = if (wheel == 0) car.rearWheel.x else car.frontWheel.x
                        val wy = if (wheel == 0) rearGround else frontGround
                        shadowCorePaint.color = Color.argb((fade * 235f).toInt().coerceIn(0, 240), 6, 4, 3)
                        canvas.drawOval(
                            wx - 0.36f + shiftX * 0.18f, wy - 0.012f,
                            wx + 0.30f + shiftX * 0.18f, wy + 0.095f,
                            shadowCorePaint
                        )
                    }
                }
                if (d > 0.9f) {
                    // 5) Sunlit rim bounce on the left lip of the contact patch.
                    softShadowPaint.color = Color.argb((fade * 46f).toInt().coerceIn(0, 60), 255, 232, 190)
                    canvas.drawOval(
                        car.x + 0.78f, groundY + 0.075f,
                        car.x + 1.08f, groundY + 0.115f,
                        softShadowPaint
                    )
                }
            }
        }

        canvas.save()
        canvas.translate(car.x, car.y)
        canvas.rotate(car.angle * 180f / PI.toFloat())

        val rearY = Car.WHEEL_Y - car.rearCompression * 0.68f
        val frontY = Car.WHEEL_Y - car.frontCompression * 0.68f

        // Body attitude: gas squats the rear / lifts the nose, braking dips the
        // nose, and the per-wheel compression difference adds lean. Positive
        // canvas rotation is nose-down in y-down screen coordinates.
        val lean = visualLeanRadians(car)

        // Suspension upgrades visibly lift the chassis relative to the wheels.
        canvas.save()
        canvas.translate(0f, -lift)
        canvas.save()
        canvas.rotate(lean * 180f / PI.toFloat(), 0f, 0.12f)
        drawBodyShell(canvas, car, profile, braking, d, time)
        canvas.restore()

        drawWheelWell(canvas, Car.REAR_X, rearY + lift, profile, d)
        drawWheelWell(canvas, Car.FRONT_X, frontY + lift, profile, d)
        drawSuspension(canvas, Car.REAR_X, rearY + lift, car.rearCompression, profile, d)
        drawSuspension(canvas, Car.FRONT_X, frontY + lift, car.frontCompression, profile, d)
        drawBodyTrim(canvas, profile, braking, d)
        canvas.restore()

        canvas.save()
        canvas.translate(Car.REAR_X, rearY)
        canvas.scale(wheelScale, wheelScale)
        canvas.translate(-Car.REAR_X, -rearY)
        drawWheel(canvas, Car.REAR_X, rearY, car.wheelSpinRear, car.wheelOmegaRear, d)
        canvas.restore()
        canvas.save()
        canvas.translate(Car.FRONT_X, frontY)
        canvas.scale(wheelScale, wheelScale)
        canvas.translate(-Car.FRONT_X, -frontY)
        drawWheel(canvas, Car.FRONT_X, frontY, car.wheelSpinFront, car.wheelOmegaFront, d)
        canvas.restore()

        drawUpgrades(canvas, profile, tuning, lift, d, braking)
        drawVariantKit(canvas, car, profile, tuning, lift, d, time)
        drawMudFlaps(canvas, d)

        canvas.restore()
    }

    /** Visible bolt-on parts for the four garage upgrade lines. */
    private fun drawUpgrades(
        canvas: Canvas,
        profile: CarProfile,
        tuning: Tuning,
        lift: Float,
        d: Float,
        braking: Boolean
    ) {
        val engine = tuning.engine.coerceIn(0, 10)
        val tires = tuning.tires.coerceIn(0, 10)
        val suspension = tuning.suspension.coerceIn(0, 10)
        val fuel = tuning.fuel.coerceIn(0, 10)

        // Tyres: fender flares + chunky tread lugs grow with the tyre line.
        if (tires > 0) {
            stroke.style = Paint.Style.STROKE
            stroke.strokeCap = Paint.Cap.ROUND
            stroke.strokeWidth = 0.045f + tires * 0.010f
            stroke.color = profile.bodyShadow
            for (cx in floatArrayOf(Car.REAR_X, Car.FRONT_X)) {
                rect.set(cx - 0.42f, -0.02f - lift, cx + 0.42f, 0.76f - lift)
                canvas.drawArc(rect, 188f, 164f, false, stroke)
            }
            if (d > 0.55f) {
                stroke.strokeWidth = 0.022f
                stroke.color = profile.bodyLight
                for (cx in floatArrayOf(Car.REAR_X, Car.FRONT_X)) {
                    rect.set(cx - 0.37f, -0.005f - lift, cx + 0.37f, 0.73f - lift)
                    canvas.drawArc(rect, 196f, 148f, false, stroke)
                }
            }
        }

        // Suspension: reservoir shocks peeking behind the wheel wells.
        if (suspension > 0) {
            stroke.style = Paint.Style.STROKE
            stroke.strokeCap = Paint.Cap.ROUND
            stroke.strokeWidth = 0.034f
            stroke.color = profile.accent
            for (cx in floatArrayOf(Car.REAR_X - 0.10f, Car.FRONT_X - 0.10f)) {
                canvas.drawLine(cx, 0.02f - lift, cx + 0.05f, -0.18f - lift, stroke)
            }
            fill.color = profile.accent
            canvas.drawCircle(Car.FRONT_X - 0.04f, -0.20f - lift, 0.040f, fill)
        }

        // Engine: bull bar + auxiliary lamps, hood scoop, boost pipes.
        if (engine > 0) {
            stroke.style = Paint.Style.STROKE
            stroke.strokeCap = Paint.Cap.ROUND
            stroke.strokeWidth = 0.050f
            stroke.color = 0xFF2E353D.toInt()
            canvas.drawLine(1.04f, -0.08f, 1.07f, 0.30f, stroke)
            canvas.drawLine(1.07f, -0.04f, 1.14f, 0.02f, stroke)
            val lamps = 1 + (engine / 2).coerceAtMost(5)
            for (i in 0 until lamps) {
                val ly = -0.02f + i * 0.085f
                fill.color = 0xFF232A31.toInt()
                canvas.drawCircle(1.085f, ly, 0.050f, fill)
                fill.color = 0xFFFFF2B0.toInt()
                canvas.drawCircle(1.085f, ly, 0.034f, fill)
                fill.color = 0xFFFFFFFF.toInt()
                canvas.drawCircle(1.075f, ly - 0.010f, 0.014f, fill)
            }
            // Hood scoop.
            fill.color = profile.bodyDark
            tempPath.reset()
            tempPath.moveTo(0.30f, -0.175f)
            tempPath.lineTo(0.44f, -0.175f)
            tempPath.lineTo(0.48f, -0.245f)
            tempPath.lineTo(0.34f, -0.245f)
            tempPath.close()
            canvas.drawPath(tempPath, fill)
            fill.color = 0xFF14191F.toInt()
            rect.set(0.36f, -0.248f, 0.47f, -0.228f)
            canvas.drawRoundRect(rect, 0.010f, 0.010f, fill)
            if (engine >= 6) {
                // Twin exhaust tips at the rear.
                fill.color = 0xFFCFD7DF.toInt()
                rect.set(-1.10f, 0.20f, -0.94f, 0.275f)
                canvas.drawRoundRect(rect, 0.035f, 0.035f, fill)
                fill.color = 0xFF1A1F26.toInt()
                rect.set(-1.12f, 0.218f, -1.02f, 0.258f)
                canvas.drawRoundRect(rect, 0.020f, 0.020f, fill)
            }
        }

        // Fuel: roof jerry can (or twin cans at high levels) with animated slosh glint.
        if (fuel > 0) {
            val canCount = if (fuel >= 5) 2 else 1
            for (i in 0 until canCount) {
                val left = -0.42f - i * 0.02f
                val right = -0.10f - i * 0.02f
                rect.set(left, -0.715f, right, -0.565f)
                fill.shader = null
                fill.color = if (i == 0) 0xFFD94A32.toInt() else 0xFF2F8F86.toInt()
                canvas.drawRoundRect(rect, 0.035f, 0.035f, fill)
                fill.color = 0x22000000
                rect.set(left + 0.02f, -0.70f, right - 0.02f, -0.635f)
                canvas.drawRoundRect(rect, 0.018f, 0.018f, fill)
                stroke.style = Paint.Style.STROKE
                stroke.strokeWidth = 0.020f
                stroke.color = 0xFF2A1B16.toInt()
                canvas.drawLine(left + 0.05f, -0.66f, right - 0.05f, -0.60f, stroke)
                canvas.drawLine(left + 0.05f, -0.60f, right - 0.05f, -0.66f, stroke)
                fill.color = 0xFFF2C14E.toInt()
                rect.set(right - 0.085f, -0.742f, right - 0.020f, -0.705f)
                canvas.drawRoundRect(rect, 0.012f, 0.012f, fill)
            }
            if (d > 0.8f) {
                fill.color = 0x55FFFFFF
                rect.set(-0.40f, -0.705f, -0.34f, -0.585f)
                canvas.drawRoundRect(rect, 0.012f, 0.012f, fill)
            }
        }
    }

    // ------------------------------------------------------------ variants

    /**
     * Silhouette kit per vehicle family plus cosmetic decals/roof cargo. This is
     * layered inside the same metre-space transform as the body, so accessories
     * align with suspension lean and the contact shadow stays untouched.
     */
    private fun drawVariantKit(
        canvas: Canvas,
        car: Car,
        profile: CarProfile,
        tuning: Tuning,
        lift: Float,
        d: Float,
        time: Float
    ) {
        if (d <= 0.45f) return
        val accent = activeAccent
        val roof = activeRoof
        when (profile.silhouette) {
            CarSilhouette.HATCH -> {
                // roof spoiler lip
                fill.color = bodyDarkPaint.color
                rect.set(-0.62f, -0.585f - lift, -0.34f, -0.535f - lift)
                canvas.drawRoundRect(rect, 0.018f, 0.018f, fill)
            }
            CarSilhouette.CITY -> {
                // compact roof box + round fog lamps
                fill.color = roof
                rect.set(-0.20f, -0.665f - lift, 0.20f, -0.575f - lift)
                canvas.drawRoundRect(rect, 0.040f, 0.040f, fill)
                for (cx in floatArrayOf(0.90f, 1.00f)) {
                    fill.color = 0xFFFFF2B0.toInt()
                    canvas.drawCircle(cx, 0.16f, 0.034f, fill)
                }
            }
            CarSilhouette.COUPE -> {
                // low rear wing with accent endplates
                fill.color = bodyDarkPaint.color
                rect.set(-0.94f, -0.38f - lift, -0.66f, -0.345f - lift)
                canvas.drawRoundRect(rect, 0.014f, 0.014f, fill)
                fill.color = accent
                canvas.drawRect(-0.96f, -0.44f - lift, -0.93f, -0.32f - lift, fill)
            }
            CarSilhouette.SANDRAIL -> {
                // exposed roll hoop + snorkel
                stroke.style = Paint.Style.STROKE
                stroke.strokeCap = Paint.Cap.ROUND
                stroke.strokeWidth = 0.036f
                stroke.color = bodyDarkPaint.color
                canvas.drawLine(-0.55f, -0.52f - lift, -0.40f, -0.68f - lift, stroke)
                canvas.drawLine(-0.40f, -0.68f - lift, 0.22f, -0.68f - lift, stroke)
                canvas.drawLine(0.22f, -0.68f - lift, 0.34f, -0.54f - lift, stroke)
                stroke.color = accent
                canvas.drawLine(0.52f, -0.20f - lift, 0.56f, -0.58f - lift, stroke)
            }
            CarSilhouette.GHOST -> {
                // aerodynamic splitter + accent side blade
                fill.color = 0xFF20262E.toInt()
                rect.set(0.88f, 0.25f - lift, 1.10f, 0.30f - lift)
                canvas.drawRoundRect(rect, 0.012f, 0.012f, fill)
                fill.color = accent
                tempPath.reset()
                tempPath.moveTo(-0.70f, 0.10f)
                tempPath.lineTo(0.52f, 0.02f)
                tempPath.lineTo(0.52f, 0.08f)
                tempPath.lineTo(-0.70f, 0.17f)
                tempPath.close()
                canvas.drawPath(tempPath, fill)
            }
            CarSilhouette.PICKUP -> {
                // open cargo bed + ladder rack
                fill.color = 0xFF1C2127.toInt()
                rect.set(-0.92f, -0.24f - lift, -0.26f, -0.10f - lift)
                canvas.drawRoundRect(rect, 0.025f, 0.025f, fill)
                stroke.style = Paint.Style.STROKE
                stroke.strokeWidth = 0.028f
                stroke.color = bodyDarkPaint.color
                canvas.drawLine(-0.88f, -0.20f - lift, -0.88f, -0.50f - lift, stroke)
                canvas.drawLine(-0.30f, -0.20f - lift, -0.30f, -0.50f - lift, stroke)
                canvas.drawLine(-0.88f, -0.50f - lift, -0.30f, -0.50f - lift, stroke)
            }
            CarSilhouette.JEEP -> {
                // roll cage + spare tail wheel
                stroke.style = Paint.Style.STROKE
                stroke.strokeCap = Paint.Cap.ROUND
                stroke.strokeWidth = 0.040f
                stroke.color = 0xFF20262D.toInt()
                for (bx in floatArrayOf(-0.56f, -0.10f, 0.38f)) {
                    canvas.drawLine(bx, -0.48f - lift, bx, -0.72f - lift, stroke)
                }
                canvas.drawLine(-0.56f, -0.72f - lift, 0.38f, -0.72f - lift, stroke)
                fill.color = 0xFF12161B.toInt()
                canvas.drawCircle(-0.98f, -0.20f - lift, 0.17f, fill)
                fill.color = 0xFF4A505A.toInt()
                canvas.drawCircle(-0.98f, -0.20f - lift, 0.07f, fill)
            }
            CarSilhouette.BUGGY -> {
                // rear engine cage + whip antenna
                stroke.style = Paint.Style.STROKE
                stroke.strokeCap = Paint.Cap.ROUND
                stroke.strokeWidth = 0.034f
                stroke.color = 0xFF20262D.toInt()
                canvas.drawLine(-0.98f, -0.16f - lift, -0.86f, -0.46f - lift, stroke)
                canvas.drawLine(-0.86f, -0.46f - lift, -0.54f, -0.50f - lift, stroke)
                stroke.strokeWidth = 0.018f
                canvas.drawLine(-0.82f, -0.44f - lift, -0.92f, -0.90f - lift, stroke)
                fill.color = accent
                canvas.drawCircle(-0.92f, -0.90f - lift, 0.032f, fill)
                fill.color = 0xFF303840.toInt()
                rect.set(-0.94f, -0.04f - lift, -0.62f, 0.22f - lift)
                canvas.drawRoundRect(rect, 0.030f, 0.030f, fill)
            }
            CarSilhouette.MONSTER -> {
                // giant roof light bar + external fuel tanks
                fill.color = 0xFF20262D.toInt()
                rect.set(-0.34f, -0.72f - lift, 0.36f, -0.64f - lift)
                canvas.drawRoundRect(rect, 0.025f, 0.025f, fill)
                for (i in 0 until 4) {
                    fill.color = 0xFFFFF2B0.toInt()
                    canvas.drawCircle(-0.22f + i * 0.16f, -0.68f - lift, 0.045f, fill)
                }
                fill.color = accent
                rect.set(-0.52f, -0.08f - lift, -0.30f, 0.10f - lift)
                canvas.drawRoundRect(rect, 0.025f, 0.025f, fill)
            }
            CarSilhouette.RALLY -> {
                // big rear wing + mudflap stripes + door roundel
                fill.color = bodyDarkPaint.color
                rect.set(-0.98f, -0.46f - lift, -0.62f, -0.40f - lift)
                canvas.drawRoundRect(rect, 0.016f, 0.016f, fill)
                fill.color = accent
                canvas.drawRect(-1.00f, -0.56f - lift, -0.965f, -0.36f - lift, fill)
                canvas.drawCircle(0.20f, 0.0f, 0.16f, fill)
                fill.color = 0xFFF5F5F5.toInt()
                canvas.drawCircle(0.20f, 0.0f, 0.115f, fill)
            }
            CarSilhouette.SNOW -> {
                // front skis + tall windscreen
                fill.color = 0xFF20262D.toInt()
                rect.set(0.78f, 0.32f, 1.32f, 0.385f)
                canvas.drawRoundRect(rect, 0.026f, 0.026f, fill)
                rect.set(-0.88f, 0.32f, -0.30f, 0.385f)
                canvas.drawRoundRect(rect, 0.026f, 0.026f, fill)
                fill.color = withAlpha(accent, 0x66)
                tempPath.reset()
                tempPath.moveTo(0.34f, -0.50f - lift)
                tempPath.lineTo(0.62f, -0.62f - lift)
                tempPath.lineTo(0.66f, -0.24f - lift)
                tempPath.close()
                canvas.drawPath(tempPath, fill)
            }
            CarSilhouette.MOON -> {
                // solar panel + dish antenna + purple glow strip
                fill.color = 0xFF1B2A3A.toInt()
                rect.set(-0.72f, -0.74f - lift, -0.10f, -0.60f - lift)
                canvas.drawRoundRect(rect, 0.020f, 0.020f, fill)
                stroke.style = Paint.Style.STROKE
                stroke.strokeWidth = 0.020f
                stroke.color = 0xFF6C8EA8.toInt()
                for (i in 1 until 4) {
                    val px = -0.72f + i * 0.155f
                    canvas.drawLine(px, -0.74f - lift, px, -0.60f - lift, stroke)
                }
                canvas.drawLine(-0.55f, -0.62f - lift, -0.66f, -0.88f - lift, stroke)
                fill.color = accent
                canvas.drawCircle(-0.68f, -0.90f - lift, 0.085f, fill)
                canvas.save()
                canvas.clipPath(bodyPath)
                fill.color = withAlpha(accent, 0xCC)
                rect.set(-0.98f, 0.16f, 1.02f, 0.225f)
                canvas.drawRect(rect, fill)
                canvas.restore()
            }
        }
        // Rubber roof line recoloured by the roof cosmetic.
        if (d > 0.6f) {
            stroke.style = Paint.Style.STROKE
            stroke.strokeCap = Paint.Cap.ROUND
            stroke.strokeWidth = 0.038f
            stroke.color = roof
            canvas.drawLine(-0.55f, -0.565f - lift, 0.27f, -0.565f - lift, stroke)
        }
        // Window decal / livery pattern clipped to the body shell.
        val decal = DecalStyle.values()[activeCosmetics.decal.coerceIn(0, DecalStyle.values().lastIndex)]
        if (decal != DecalStyle.NONE) {
            canvas.save()
            canvas.clipPath(bodyPath)
            when (decal) {
                DecalStyle.STRIPE -> {
                    fill.color = withAlpha(accent, 0xD8)
                    tempPath.reset()
                    tempPath.moveTo(-1.0f, 0.02f)
                    tempPath.lineTo(1.0f, -0.08f)
                    tempPath.lineTo(1.0f, -0.02f)
                    tempPath.lineTo(-1.0f, 0.08f)
                    tempPath.close()
                    canvas.drawPath(tempPath, fill)
                }
                DecalStyle.FLAMES -> {
                    fill.color = 0xFFFF7043.toInt()
                    for (i in 0 until 5) {
                        val fx = -0.95f + i * 0.38f + ((time * 0.05f) % 0.10f)
                        tempPath.reset()
                        tempPath.moveTo(fx, 0.16f)
                        tempPath.lineTo(fx + 0.20f, 0.02f)
                        tempPath.lineTo(fx + 0.34f, 0.12f)
                        tempPath.lineTo(fx + 0.16f, 0.24f)
                        tempPath.close()
                        canvas.drawPath(tempPath, fill)
                    }
                }
                DecalStyle.CHEVRON -> {
                    fill.color = 0xFFF5F5F5.toInt()
                    for (i in 0 until 8) {
                        for (j in 0 until 2) {
                            val cx = -0.95f + i * 0.25f
                            val cy = -0.10f + j * 0.20f
                            rect.set(cx, cy, cx + 0.125f, cy + 0.10f)
                            if ((i + j) % 2 == 0) canvas.drawRect(rect, fill)
                        }
                    }
                }
                DecalStyle.CAMO -> {
                    val camo = intArrayOf(0xFF4B5320.toInt(), 0xFF6B8E23.toInt(), 0xFF3E3E2E.toInt())
                    for (i in 0 until 10) {
                        val seed = ((i * 37) % 100) / 100f
                        val seed2 = ((i * 61) % 100) / 100f
                        fill.color = withAlpha(camo[i % camo.size], 0xD0)
                        canvas.drawCircle(-0.9f + seed * 1.8f, -0.10f + seed2 * 0.32f, 0.14f, fill)
                    }
                }
                DecalStyle.NUMBER -> {
                    fill.color = 0xFFF5F5F5.toInt()
                    canvas.drawCircle(0.18f, 0.03f, 0.17f, fill)
                    textPaint.textSize = 0.22f
                    textPaint.color = 0xFF20262D.toInt()
                    canvas.drawText("12", 0.18f, 0.11f, textPaint)
                    textPaint.color = 0xE8FFFFFF.toInt()
                }
                else -> Unit
            }
            canvas.restore()
        }
        // Roof cargo cosmetic overrides any upgrade canisters with a chosen look.
        when (RoofCargoStyle.values()[activeCosmetics.cargo.coerceIn(0, RoofCargoStyle.values().lastIndex)]) {
            RoofCargoStyle.NONE -> Unit
            RoofCargoStyle.JERRY -> {
                fill.shader = null
                fill.color = 0xFFD94A32.toInt()
                rect.set(-0.40f, -0.72f - lift, -0.10f, -0.57f - lift)
                canvas.drawRoundRect(rect, 0.035f, 0.035f, fill)
            }
            RoofCargoStyle.SPARE -> {
                fill.color = 0xFF15191E.toInt()
                canvas.drawCircle(-0.24f, -0.64f - lift, 0.16f, fill)
                fill.color = 0xFF8D949C.toInt()
                canvas.drawCircle(-0.24f, -0.64f - lift, 0.07f, fill)
            }
            RoofCargoStyle.ROOFBOX -> {
                fill.color = 0xFF2B3138.toInt()
                rect.set(-0.48f, -0.72f - lift, 0.28f, -0.58f - lift)
                canvas.drawRoundRect(rect, 0.055f, 0.055f, fill)
                stroke.style = Paint.Style.STROKE
                stroke.strokeWidth = 0.018f
                stroke.color = withAlpha(accent, 0xCC)
                canvas.drawLine(-0.42f, -0.65f - lift, 0.22f, -0.65f - lift, stroke)
            }
            RoofCargoStyle.LIGHTS -> {
                fill.color = 0xFF20262D.toInt()
                rect.set(-0.30f, -0.70f - lift, 0.26f, -0.63f - lift)
                canvas.drawRoundRect(rect, 0.020f, 0.020f, fill)
                for (i in 0 until 3) {
                    fill.color = 0xFFFFF2B0.toInt()
                    canvas.drawCircle(-0.18f + i * 0.16f, -0.665f - lift, 0.036f, fill)
                }
            }
            RoofCargoStyle.FLAG -> {
                stroke.style = Paint.Style.STROKE
                stroke.strokeWidth = 0.018f
                stroke.color = 0xFF20262D.toInt()
                canvas.drawLine(-0.58f, -0.56f - lift, -0.58f, -0.90f - lift, stroke)
                val wave = sin(time * 5.5f) * 0.045f
                fill.color = accent
                tempPath.reset()
                tempPath.moveTo(-0.58f, -0.90f - lift)
                tempPath.lineTo(-0.30f, -0.85f - lift + wave)
                tempPath.lineTo(-0.58f, -0.76f - lift)
                tempPath.close()
                canvas.drawPath(tempPath, fill)
            }
        }
    }

    // ---------------------------------------------------------------- wheels

    private fun drawWheelWell(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        profile: CarProfile,
        d: Float
    ) {
        val radius = Car.WHEEL_RADIUS + 0.020f
        canvas.save()
        canvas.clipPath(bodyPath)

        // Dark inner fender: an upper half disc, so no halo leaks below the tyre.
        fill.shader = null
        fill.color = 0xFF101318.toInt()
        rect.set(cx - radius, cy - radius, cx + radius, cy + radius)
        canvas.drawArc(rect, 180f, 180f, true, fill)

        if (d > 0.55f) {
            fill.color = 0xFF1B2027.toInt()
            rect.set(cx - radius * 0.86f, cy - radius * 0.86f, cx + radius * 0.86f, cy + radius * 0.86f)
            canvas.drawArc(rect, 195f, 150f, true, fill)
            // Greasy inner liner texture and a glimpse of the chassis rail.
            fill.color = 0x55242830
            rect.set(cx - radius * 0.66f, cy - radius * 0.70f, cx + radius * 0.66f, cy + radius * 0.30f)
            canvas.drawArc(rect, 200f, 140f, true, fill)
        }

        // Painted lip around the opening.
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeWidth = 0.045f
        stroke.color = profile.bodyShadow
        rect.set(cx - radius - 0.010f, cy - radius - 0.010f, cx + radius + 0.010f, cy + radius + 0.010f)
        canvas.drawArc(rect, 200f, 140f, false, stroke)
        if (d > 0.8f) {
            stroke.strokeWidth = 0.014f
            stroke.color = 0x66FFFFFF
            rect.set(cx - radius - 0.022f, cy - radius - 0.022f, cx + radius + 0.022f, cy + radius + 0.022f)
            canvas.drawArc(rect, 212f, 96f, false, stroke)
        }

        canvas.restore()
    }

    /**
     * Coil-over spring and damper between chassis and hub. The coil visibly
     * shortens with [compression] so bumps and landings read in gameplay.
     */
    private fun drawSuspension(
        canvas: Canvas,
        cx: Float,
        wheelCenterY: Float,
        compression: Float,
        profile: CarProfile,
        d: Float
    ) {
        if (d < 0.55f) return
        val topY = -0.035f
        val bottomY = wheelCenterY - 0.15f
        val length = (bottomY - topY).coerceAtLeast(0.08f)
        val x = cx - 0.05f
        // Damper body + piston rod.
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeWidth = 0.060f
        stroke.color = 0xFF313840.toInt()
        canvas.drawLine(x, topY, x, topY + length * 0.52f, stroke)
        stroke.strokeWidth = 0.028f
        stroke.color = 0xFFB9C2CB.toInt()
        canvas.drawLine(x, topY + length * 0.52f, x, bottomY, stroke)
        // Coil spring winding around the damper.
        val turns = 7
        val coils = if (d > 1.0f) 9 else turns
        stroke.strokeWidth = if (d > 1.0f) 0.030f else 0.036f
        stroke.color = if (d > 1.0f) Atmosphere.mix(profile.accent, 0xFFD9DEE5.toInt(), 0.35f) else 0xFF7C858F.toInt()
        val top = topY + 0.035f
        val span = length * 0.58f
        tempPath.reset()
        for (i in 0..coils * 2) {
            val t = i / (coils * 2f)
            val sy = top + span * t
            val sx = x + if (i % 2 == 0) 0.072f else -0.072f
            if (i == 0) tempPath.moveTo(sx, sy) else tempPath.lineTo(sx, sy)
        }
        canvas.drawPath(tempPath, stroke)
        // Highlight on the upper spring seat.
        fill.shader = null
        fill.color = 0x33FFFFFF
        canvas.drawCircle(x + 0.045f, top + span * (1f - compression * 3.2f).coerceIn(0.15f, 1f), 0.022f, fill)
    }

    private fun drawWheel(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        spin: Float,
        omega: Float,
        d: Float
    ) {
        canvas.save()
        canvas.translate(cx, cy)
        when (activeCosmetics.wheel) {
            WheelStyle.STEEL.ordinal -> { rimPaint.color = 0xFF8D949C.toInt(); rimDarkPaint.color = 0xFF565C64.toInt() }
            WheelStyle.RALLY.ordinal -> { rimPaint.color = 0xFFF4F1E8.toInt(); rimDarkPaint.color = 0xFFB7B2A6.toInt() }
            WheelStyle.GOLD.ordinal -> { rimPaint.color = 0xFFFFC857.toInt(); rimDarkPaint.color = 0xFFB5862B.toInt() }
            WheelStyle.OFFROAD.ordinal -> { rimPaint.color = 0xFF6E6257.toInt(); rimDarkPaint.color = 0xFF3F3832.toInt() }
            WheelStyle.NEON.ordinal -> { rimPaint.color = 0xFF57D4FF.toInt(); rimDarkPaint.color = 0xFF1F8FB8.toInt() }
            else -> { rimPaint.color = 0xFFE9DFC8.toInt(); rimDarkPaint.color = 0xFF8E8676.toInt() }
        }

        canvas.drawCircle(0f, 0f, Car.WHEEL_RADIUS, tireShaderPaint)
        if (d > 0.55f) {
            sidewallPaint.strokeWidth = 0.016f
            rect.set(
                -Car.WHEEL_RADIUS * 0.86f, -Car.WHEEL_RADIUS * 0.86f,
                Car.WHEEL_RADIUS * 0.86f, Car.WHEEL_RADIUS * 0.86f
            )
            canvas.drawArc(rect, 120f, 110f, false, sidewallPaint)
            canvas.drawArc(rect, 300f, 95f, false, sidewallPaint)
        }

        val spinDeg = (spin * 180f / PI.toFloat()) % 360f
        canvas.save()
        canvas.rotate(spinDeg)

        val treads = if (d > 1.1f) 22 else if (d > 0.8f) 16 else 12
        for (i in 0 until treads) {
            val angle = i * (2.0 * PI / treads).toFloat()
            val inner = Car.WHEEL_RADIUS - 0.088f
            val outer = Car.WHEEL_RADIUS - 0.004f
            val skew = if (i % 2 == 0) 0.085f else -0.065f
            treadPaint.strokeWidth = if (d > 1.05f) 0.030f else 0.036f
            treadPaint.color = if (i % 2 == 0) 0xFF444C57.toInt() else 0xFF2C323B.toInt()
            canvas.drawLine(
                cos(angle) * inner, sin(angle) * inner,
                cos(angle + skew) * outer, sin(angle + skew) * outer,
                treadPaint
            )
            // Sipes: shallow cross grooves on each lug.
            if (d > 1.0f) {
                val a2 = angle + 0.09f
                stroke.style = Paint.Style.STROKE
                stroke.strokeWidth = 0.011f
                stroke.color = 0x7710161C
                canvas.drawLine(
                    cos(a2) * (inner + 0.025f), sin(a2) * (inner + 0.025f),
                    cos(a2 + skew * 0.5f) * (outer - 0.025f), sin(a2 + skew * 0.5f) * (outer - 0.025f),
                    stroke
                )
            }
        }
        // Sidewall shoulder shading ring.
        if (d > 0.7f) {
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = 0.020f
            stroke.color = 0x55000000
            rect.set(-Car.WHEEL_RADIUS * 0.78f, -Car.WHEEL_RADIUS * 0.78f, Car.WHEEL_RADIUS * 0.78f, Car.WHEEL_RADIUS * 0.78f)
            canvas.drawArc(rect, 20f, 140f, false, stroke)
            stroke.strokeWidth = 0.014f
            stroke.color = 0x44FFFFFF
            canvas.drawArc(rect, 195f, 80f, false, stroke)
        }

        // Rim.
        canvas.drawCircle(0f, 0f, 0.180f, rimPaint)
        canvas.drawCircle(0f, 0f, 0.158f, rimDarkPaint)
        canvas.drawCircle(0f, 0f, 0.150f, rimPaint)
        rimShadePaint.shader = RadialGradient(
            0f, 0f, 0.17f,
            intArrayOf(0xFFBDB39D.toInt(), 0x003A342B),
            floatArrayOf(0.35f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(0f, 0f, 0.160f, rimShadePaint)
        rimShadePaint.shader = null

        if (d > 0.7f) {
            // Brake disc glimpsed between the spokes.
            canvas.drawCircle(0f, 0f, 0.112f, discPaint)
            canvas.drawCircle(0f, 0f, 0.070f, discInnerPaint)
            if (d > 1.0f) {
                fill.color = 0xFF4A4F56.toInt()
                for (i in 0 until 6) {
                    val a = i * (2.0 * PI / 6).toFloat()
                    canvas.drawCircle(cos(a) * 0.088f, sin(a) * 0.088f, 0.008f, fill)
                }
            }
        }

        val spokes = if (d > 1.2f) 7 else 5
        chromePaint.strokeWidth = if (d > 1.0f) 0.028f else 0.035f
        for (i in 0 until spokes) {
            val angle = i * (2.0 * PI / spokes).toFloat()
            canvas.drawLine(
                cos(angle) * 0.045f, sin(angle) * 0.045f,
                cos(angle) * 0.142f, sin(angle) * 0.142f,
                chromePaint
            )
            if (d > 1.15f) {
                val a2 = angle + (PI / spokes).toFloat()
                stroke.style = Paint.Style.STROKE
                stroke.strokeWidth = 0.012f
                stroke.color = 0x66FFFFFF
                canvas.drawLine(
                    cos(a2) * 0.060f, sin(a2) * 0.060f,
                    cos(a2) * 0.130f, sin(a2) * 0.130f,
                    stroke
                )
            }
        }

        canvas.drawCircle(0f, 0f, 0.052f, hubPaint)
        if (d > 0.9f) {
            fill.color = 0xFF6D7580.toInt()
            for (i in 0 until 5) {
                val a = i * (2.0 * PI / 5).toFloat() + 0.4f
                canvas.drawCircle(cos(a) * 0.032f, sin(a) * 0.032f, 0.007f, fill)
            }
        }
        chromePaint.strokeWidth = 0.018f
        canvas.drawCircle(0f, 0f, 0.020f, chromePaint)

        if (d > 1.0f) {
            // "RIDGE" sidewall mark; it rotates with the wheel, as it should.
            textPaint.textSize = 0.062f
            textPaint.color = 0x88F2EAD8.toInt()
            canvas.save()
            canvas.rotate(18f)
            canvas.drawText("RIDGE", 0f, 0.282f, textPaint)
            canvas.restore()
            textPaint.color = 0xE8FFFFFF.toInt()
        }

        canvas.restore() // spin

        // Caliper stays put while the disc spins.
        if (d > 0.7f) {
            caliperPaint.alpha = 235
            canvas.save()
            canvas.rotate(125f)
            rect.set(-0.030f, 0.075f, 0.030f, 0.150f)
            canvas.drawRoundRect(rect, 0.012f, 0.012f, caliperPaint)
            caliperPaint.alpha = 255
            canvas.restore()
        }

        // Speed blur ring: purely additive, so it never smears the silhouette.
        val blur = ((abs(omega) - 16f) / 42f).coerceIn(0f, 1f)
        if (blur > 0.02f && d > 0.6f) {
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = 0.030f
            stroke.color = Color.argb((28 * blur).toInt(), 22, 26, 32)
            rect.set(-0.245f, -0.245f, 0.245f, 0.245f)
            canvas.drawArc(rect, 40f, 120f, false, stroke)
            rect.set(-0.215f, -0.215f, 0.215f, 0.215f)
            canvas.drawArc(rect, 205f, 95f, false, stroke)
        }

        canvas.restore()
    }

    // ---------------------------------------------------------------- body
    // ---------------------------------------------------------------- body

    private fun drawBodyShell(
        canvas: Canvas,
        car: Car,
        profile: CarProfile,
        braking: Boolean,
        d: Float,
        time: Float
    ) {
        // Underbody first, so a sliver stays visible under the rocker.
        bodyPath.reset()
        bodyPath.moveTo(-1.035f, 0.205f)
        bodyPath.lineTo(-1.068f, 0.105f)
        bodyPath.lineTo(-1.050f, 0.005f)
        bodyPath.lineTo(-0.980f, -0.098f)
        bodyPath.lineTo(-0.860f, -0.145f)
        bodyPath.lineTo(-0.560f, -0.178f)
        bodyPath.lineTo(-0.470f, -0.305f)
        bodyPath.lineTo(-0.350f, -0.475f)
        bodyPath.lineTo(-0.295f, -0.548f)
        bodyPath.lineTo(-0.160f, -0.565f)
        bodyPath.lineTo(0.265f, -0.565f)
        bodyPath.lineTo(0.398f, -0.552f)
        bodyPath.lineTo(0.492f, -0.425f)
        bodyPath.lineTo(0.660f, -0.175f)
        bodyPath.lineTo(0.905f, -0.145f)
        bodyPath.lineTo(1.045f, -0.108f)
        bodyPath.lineTo(1.075f, 0.030f)
        bodyPath.lineTo(1.060f, 0.150f)
        bodyPath.lineTo(1.045f, 0.238f)
        bodyPath.lineTo(1.012f, 0.318f)
        bodyPath.lineTo(0.885f, 0.335f)
        bodyPath.lineTo(-0.885f, 0.335f)
        bodyPath.lineTo(-1.008f, 0.318f)
        bodyPath.close()

        fill.shader = null
        fill.color = 0xFF1B1F25.toInt()
        rect.set(-0.94f, 0.30f, 0.94f, 0.40f)
        canvas.drawRoundRect(rect, 0.06f, 0.06f, fill)

        canvas.drawPath(bodyPath, bodyPaint)

        // Clearcoat reflection: cool sky sweep on the upper panels, warm bounce low.
        canvas.save()
        canvas.clipPath(bodyPath)
        rect.set(-1.1f, -0.62f, 1.1f, 0.36f)
        canvas.drawRect(rect, bodySweepPaint)
        // Harder faceted reflections so the paint reads as glossy metal, not a
        // flat plastic fill: bright upper facet, cool lower bounce.
        facetPaint.color = 0x22FFFFFF
        tempPath.reset()
        tempPath.moveTo(-0.96f, -0.115f)
        tempPath.lineTo(-0.56f, -0.175f)
        tempPath.lineTo(0.48f, -0.165f)
        tempPath.lineTo(0.86f, -0.100f)
        tempPath.lineTo(0.86f, -0.052f)
        tempPath.lineTo(0.47f, -0.105f)
        tempPath.lineTo(-0.54f, -0.112f)
        tempPath.lineTo(-0.96f, -0.058f)
        tempPath.close()
        canvas.drawPath(tempPath, facetPaint)
        facetPaint.color = 0x30000000
        tempPath.reset()
        tempPath.moveTo(-1.04f, 0.16f)
        tempPath.lineTo(-0.90f, 0.335f)
        tempPath.lineTo(-0.60f, 0.335f)
        tempPath.lineTo(-0.72f, 0.20f)
        tempPath.close()
        canvas.drawPath(tempPath, facetPaint)
        // Brushed-metal micro streaks in the clearcoat.
        if (d > 0.8f) {
            grainPaint.strokeWidth = 0.011f
            for (i in 0 until 9) {
                val h = hash01(i * 4.7f + 2.1f)
                val y = -0.14f + h * 0.41f
                grainPaint.color = if (i % 2 == 0) 0x14FFFFFF else 0x12000000
                canvas.drawLine(-1.02f + h * 0.18f, y, 1.0f - h * 0.16f, y - 0.012f, grainPaint)
            }
        }
        // Thin hard specular line along the shoulder catches the sun.
        fill.color = 0x3CFFFFFF
        tempPath.reset()
        tempPath.moveTo(-0.92f, -0.105f)
        tempPath.quadTo(-0.30f, -0.150f, 0.24f, -0.146f)
        tempPath.quadTo(0.64f, -0.142f, 0.99f, -0.072f)
        tempPath.lineTo(0.99f, -0.052f)
        tempPath.quadTo(0.64f, -0.120f, 0.24f, -0.124f)
        tempPath.quadTo(-0.30f, -0.128f, -0.92f, -0.085f)
        tempPath.close()
        canvas.drawPath(tempPath, fill)
        canvas.restore()

        // Lower body shadow / rocker.
        fill.color = profile.bodyDark
        tempPath.reset()
        tempPath.moveTo(-0.99f, 0.20f)
        tempPath.lineTo(-0.90f, 0.335f)
        tempPath.lineTo(0.90f, 0.335f)
        tempPath.lineTo(1.005f, 0.20f)
        tempPath.close()
        canvas.save()
        canvas.clipPath(bodyPath)
        canvas.drawPath(tempPath, bodyDarkPaint)
        canvas.restore()

        // Shoulder highlight and the long clear-coat sweep.
        if (d > 0.75f) {
            highlightPaint.strokeWidth = 0.030f
            highlightPaint.color = 0x44FFFFFF
            tempPath.reset()
            tempPath.moveTo(-0.86f, -0.085f)
            tempPath.quadTo(-0.30f, -0.128f, 0.22f, -0.125f)
            tempPath.quadTo(0.62f, -0.122f, 0.94f, -0.065f)
            canvas.drawPath(tempPath, highlightPaint)

            highlightPaint.strokeWidth = 0.018f
            highlightPaint.color = 0x2EFFFFFF
            tempPath.reset()
            tempPath.moveTo(-0.80f, 0.15f)
            tempPath.lineTo(0.92f, 0.13f)
            canvas.drawPath(tempPath, highlightPaint)
        }

        // Door seams, handle and fuel cap.
        if (d > 0.65f) {
            seamPaint.color = 0x77202830
            tempPath.reset()
            tempPath.moveTo(-0.16f, -0.19f)
            tempPath.lineTo(-0.16f, 0.29f)
            tempPath.quadTo(-0.15f, 0.315f, -0.10f, 0.315f)
            canvas.drawPath(tempPath, seamPaint)
            tempPath.reset()
            tempPath.moveTo(0.46f, -0.17f)
            tempPath.lineTo(0.46f, 0.25f)
            canvas.drawPath(tempPath, seamPaint)

            // Handles.
            fill.color = chromeFill.color
            rect.set(-0.08f, 0.075f, 0.10f, 0.112f)
            canvas.drawRoundRect(rect, 0.018f, 0.018f, fill)
            rect.set(0.24f, 0.075f, 0.40f, 0.112f)
            canvas.drawRoundRect(rect, 0.018f, 0.018f, fill)
            fill.color = 0x66000000
            rect.set(-0.08f, 0.098f, 0.10f, 0.112f)
            canvas.drawRoundRect(rect, 0.007f, 0.007f, fill)

            // Fuel filler.
            fill.color = profile.bodyShadow
            canvas.drawCircle(-0.80f, -0.02f, 0.062f, fill)
            fill.color = profile.bodyDark
            canvas.drawCircle(-0.80f, -0.02f, 0.049f, fill)
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = 0.012f
            stroke.color = 0x66FFFFFF
            rect.set(-0.835f, -0.055f, -0.765f, 0.015f)
            canvas.drawArc(rect, 210f, 120f, false, stroke)
        }

        // Door badge + tiny rivets along the rocker on the top presets.
        if (d > 0.9f) {
            fill.color = profile.accent
            canvas.drawCircle(0.30f, 0.02f, 0.052f, fill)
            fill.color = profile.roof
            canvas.drawCircle(0.30f, 0.02f, 0.034f, fill)
            fill.color = profile.accent
            canvas.drawCircle(0.30f, 0.02f, 0.018f, fill)

            fill.color = 0x55202830
            var rx = -0.84f
            while (rx <= 0.84f) {
                canvas.drawCircle(rx, 0.285f, 0.009f, fill)
                rx += 0.14f
            }
        }

        // Dirt kicked up along the lower panels; it thickens as the run goes on.
        if (d > 1.0f) {
            val dirtAlpha = (34 + (car.x * 0.05f).coerceAtMost(46f)).toInt()
            dirtPaint.color = Color.argb(dirtAlpha, 42, 27, 16)
            for (i in 0 until 14) {
                val seed = hash01(i * 3.7f + 1.9f)
                val seed2 = hash01(i * 7.1f + 4.3f)
                val x = -0.95f + seed * 1.9f
                val y = 0.20f + seed2 * 0.12f
                canvas.drawOval(x - 0.020f, y - 0.012f, x + 0.020f, y + 0.012f, dirtPaint)
            }
            dirtPaint.color = Color.argb((dirtAlpha * 0.68f).toInt(), 42, 27, 16)
            for (i in 0 until 8) {
                val seed = hash01(i * 5.3f + 8.8f)
                val x = -0.98f + seed * 0.42f
                val y = 0.10f + seed * 0.16f
                canvas.drawCircle(x, y, 0.012f, dirtPaint)
            }
        }

        // Side skirt with vents.
        if (d > 0.8f) {
            fill.color = rockerPaint.color
            rect.set(-0.80f, 0.265f, 0.80f, 0.330f)
            canvas.drawRoundRect(rect, 0.025f, 0.025f, fill)
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = 0.011f
            stroke.color = 0x55000000
            canvas.drawLine(-0.78f, 0.282f, 0.78f, 0.282f, stroke)
            if (d > 1.15f) {
                fill.color = 0x66000000
                var vx = -0.70f
                while (vx <= 0.70f) {
                    rect.set(vx, 0.294f, vx + 0.055f, 0.313f)
                    canvas.drawRoundRect(rect, 0.008f, 0.008f, fill)
                    vx += 0.13f
                }
            }
        }

        // Panel bevel shading: thin dark gutter + adjacent lit lip along doors,
        // hood and bed so body panels read with depth.
        if (d > 0.72f) {
            stroke.style = Paint.Style.STROKE
            stroke.strokeCap = Paint.Cap.BUTT
            stroke.strokeWidth = 0.012f
            stroke.color = 0x9910161C.toInt()
            canvas.drawLine(-0.16f, -0.18f, -0.16f, 0.275f, stroke)
            stroke.color = 0x55FFFFFF
            stroke.strokeWidth = 0.008f
            canvas.drawLine(-0.145f, -0.17f, -0.145f, 0.265f, stroke)
            stroke.color = 0x9910161C.toInt()
            stroke.strokeWidth = 0.012f
            canvas.drawLine(0.46f, -0.17f, 0.46f, 0.25f, stroke)
            // Hood shut line with a highlight on the sunward side.
            stroke.color = 0xAA12181F.toInt()
            stroke.strokeWidth = 0.014f
            canvas.drawLine(0.58f, -0.158f, 0.66f, -0.175f, stroke)
            canvas.drawLine(0.66f, -0.175f, 0.90f, -0.145f, stroke)
            stroke.color = 0x44FFFFFF
            stroke.strokeWidth = 0.008f
            canvas.drawLine(0.58f, -0.145f, 0.90f, -0.132f, stroke)
            // Bed rail + tailgate skin line.
            stroke.color = 0x8812181F.toInt()
            stroke.strokeWidth = 0.012f
            canvas.drawLine(-0.88f, -0.118f, -0.52f, -0.155f, stroke)
            stroke.color = 0x33FFFFFF
            stroke.strokeWidth = 0.008f
            canvas.drawLine(-0.86f, -0.104f, -0.54f, -0.140f, stroke)
            // Bolt heads down the rocker seam and fender arches.
            fill.color = 0xCC8E979F.toInt()
            for (i in 0 until 8) {
                canvas.drawCircle(-0.77f + i * 0.22f, 0.252f, 0.010f, fill)
            }
            fill.color = 0x66000000
            for (i in 0 until 8) {
                canvas.drawCircle(-0.77f + i * 0.22f, 0.256f, 0.005f, fill)
            }
            // Matte livery stripe with worn edges on the door.
            facetPaint.color = withAlpha(profile.accent, 0xCC)
            tempPath.reset()
            tempPath.moveTo(-0.50f, 0.055f)
            tempPath.lineTo(0.48f, 0.035f)
            tempPath.lineTo(0.48f, 0.120f)
            tempPath.lineTo(-0.50f, 0.140f)
            tempPath.close()
            canvas.save()
            canvas.clipPath(bodyPath)
            canvas.drawPath(tempPath, facetPaint)
            facetPaint.color = 0x33000000
            canvas.drawRect(-0.50f, 0.120f, 0.48f, 0.142f, facetPaint)
            canvas.restore()
        }
        // Fine dust/dirt stipple along the lower body, denser at the rear wheel.
        if (d > 0.85f) {
            for (i in 0 until 26) {
                val h = hash01(i * 3.17f + 5.9f)
                val h2 = hash01(i * 7.41f + 1.3f)
                val x = -1.00f + h * 1.88f
                val y = 0.235f + h2 * (0.055f + (1f - h) * 0.045f)
                facetPaint.color = Color.argb((50 + h2 * 70).toInt(), 66, 49, 31)
                canvas.drawOval(x - 0.013f - h * 0.012f, y - 0.008f, x + 0.013f + h * 0.012f, y + 0.008f, facetPaint)
            }
        }

        drawGlass(canvas, profile, d, car)
        drawLights(canvas, braking, d)
        drawRoofCargo(canvas, car, profile, d, time)

        // Small racing decal on the front fender.
        if (d > 1.1f) {
            textPaint.textSize = 0.062f
            textPaint.color = 0xAA2A3038.toInt()
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("RR-05", 0.62f, -0.045f, textPaint)
            textPaint.color = 0xE8FFFFFF.toInt()
        }

        // Mirror.
        canvas.drawLine(0.47f, -0.265f, 0.56f, -0.315f, chromePaint)
        fill.color = chromeFill.color
        rect.set(0.545f, -0.355f, 0.625f, -0.285f)
        canvas.drawRoundRect(rect, 0.030f, 0.030f, fill)
        glassPath.reset()
        glassPath.moveTo(0.570f, -0.345f)
        glassPath.lineTo(0.615f, -0.337f)
        glassPath.lineTo(0.615f, -0.303f)
        glassPath.lineTo(0.570f, -0.295f)
        glassPath.close()
        canvas.drawPath(glassPath, glassPaint)

    }

    /**
     * Bumpers, exhaust and lamp cluster live in front of the arch cut-out but
     * behind the wheel, which is exactly how a near-side wheel reads in profile.
     */
    private fun drawBodyTrim(
        canvas: Canvas,
        profile: CarProfile,
        braking: Boolean,
        d: Float
    ) {
        fill.shader = null
        bumperPaint.color = 0xFF3D444D.toInt()
        rect.set(-1.08f, 0.205f, -0.94f, 0.325f)
        canvas.drawRoundRect(rect, 0.040f, 0.040f, bumperPaint)
        rect.set(0.94f, 0.205f, 1.09f, 0.325f)
        canvas.drawRoundRect(rect, 0.040f, 0.040f, bumperPaint)
        fill.color = skidPaint.color
        rect.set(0.955f, 0.305f, 1.055f, 0.355f)
        canvas.drawRoundRect(rect, 0.018f, 0.018f, fill)
        rect.set(-1.055f, 0.305f, -0.955f, 0.355f)
        canvas.drawRoundRect(rect, 0.018f, 0.018f, fill)
        if (d > 1.0f) {
            fill.color = 0xFF4B535C.toInt()
            canvas.drawCircle(-1.005f, 0.265f, 0.045f, fill)
            fill.color = profile.accent
            canvas.drawCircle(-1.005f, 0.265f, 0.028f, fill)
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = 0.012f
            stroke.color = 0xFF2B3138.toInt()
            canvas.drawLine(-1.03f, 0.25f, -0.98f, 0.25f, stroke)

            // Exhaust tip.
            fill.color = 0xFF6B737C.toInt()
            rect.set(-1.06f, 0.365f, -0.94f, 0.405f)
            canvas.drawRoundRect(rect, 0.020f, 0.020f, fill)
            fill.color = 0xFF161A1F.toInt()
            rect.set(-1.055f, 0.373f, -0.945f, 0.397f)
            canvas.drawRoundRect(rect, 0.012f, 0.012f, fill)
        }


        // Rear lamp cluster, tucked above the wheel arch.
        tailLightPaint.color = 0xFF8E1712.toInt()
        rect.set(-1.035f, -0.105f, -0.965f, 0.018f)
        canvas.drawRoundRect(rect, 0.030f, 0.030f, tailLightPaint)
        if (braking) {
            fill.color = 0xFFFF5A4E.toInt()
            rect.set(-1.028f, -0.098f, -0.972f, -0.004f)
            canvas.drawRoundRect(rect, 0.025f, 0.025f, fill)
        } else {
            fill.color = 0xFFD8322A.toInt()
            rect.set(-1.028f, -0.098f, -0.972f, -0.045f)
            canvas.drawRoundRect(rect, 0.020f, 0.020f, fill)
        }
        if (d > 0.9f) {
            fill.color = 0xFFF4F1E6.toInt()
            rect.set(-1.026f, -0.038f, -0.974f, 0.006f)
            canvas.drawRoundRect(rect, 0.010f, 0.010f, fill)
        }

        // Rear plate; the tyre naturally covers its inner half.
        platePaint.color = 0xFFE8E3D8.toInt()
        rect.set(-1.070f, 0.145f, -0.945f, 0.245f)
        canvas.drawRoundRect(rect, 0.018f, 0.018f, platePaint)
        if (d > 1.1f) {
            textPaint.textSize = 0.070f
            textPaint.color = 0xFF2A3038.toInt()
            canvas.drawText("RR-05", -1.007f, 0.215f, textPaint)
            textPaint.color = 0xE8FFFFFF.toInt()
        }
    }

    /** Rubber flaps hang outside the arch, so they are painted after the wheels. */
    private fun drawMudFlaps(canvas: Canvas, d: Float) {
        if (d <= 0.7f) return
        fill.shader = null
        fill.color = mudPaint.color
        rect.set(Car.REAR_X - 0.38f, 0.31f, Car.REAR_X - 0.26f, 0.48f)
        canvas.drawRoundRect(rect, 0.020f, 0.020f, fill)
        rect.set(Car.FRONT_X - 0.38f, 0.31f, Car.FRONT_X - 0.26f, 0.48f)
        canvas.drawRoundRect(rect, 0.020f, 0.020f, fill)
        if (d > 1.05f) {
            fill.color = 0x33000000
            rect.set(Car.REAR_X - 0.36f, 0.34f, Car.REAR_X - 0.28f, 0.47f)
            canvas.drawRoundRect(rect, 0.008f, 0.008f, fill)
            rect.set(Car.FRONT_X - 0.36f, 0.34f, Car.FRONT_X - 0.28f, 0.47f)
            canvas.drawRoundRect(rect, 0.008f, 0.008f, fill)
        }
    }

    // ---------------------------------------------------------------- glass

    private fun drawGlass(canvas: Canvas, profile: CarProfile, d: Float, car: Car) {
        val compressionForDriver = (car.rearCompression + car.frontCompression) * 0.5f + car.longitudinalAccel * 0.001f
        // Rubber seals.
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 0.042f
        stroke.color = 0xFF171B20.toInt()
        tempPath.reset()
        tempPath.moveTo(-0.355f, -0.195f)
        tempPath.lineTo(-0.315f, -0.475f)
        tempPath.quadTo(0.30f, -0.50f, 0.315f, -0.475f)
        tempPath.quadTo(0.40f, -0.46f, 0.46f, -0.355f)
        tempPath.lineTo(0.555f, -0.195f)
        canvas.drawPath(tempPath, stroke)

        // Rear window.
        glassPath.reset()
        glassPath.moveTo(-0.315f, -0.455f)
        glassPath.lineTo(-0.055f, -0.462f)
        glassPath.lineTo(-0.020f, -0.205f)
        glassPath.lineTo(-0.365f, -0.205f)
        glassPath.close()
        canvas.drawPath(glassPath, glassPaint)

        // Front window.
        glassPath.reset()
        glassPath.moveTo(0.010f, -0.462f)
        glassPath.lineTo(0.300f, -0.462f)
        glassPath.quadTo(0.372f, -0.452f, 0.425f, -0.350f)
        glassPath.lineTo(0.520f, -0.205f)
        glassPath.lineTo(0.010f, -0.205f)
        glassPath.close()
        canvas.drawPath(glassPath, glassPaint)

        // B-pillar.
        fill.color = 0xFF1B2026.toInt()
        rect.set(-0.055f, -0.468f, 0.010f, -0.198f)
        canvas.drawRect(rect, fill)

        // Aluminium window trim.
        glassTrimPaint.color = profile.roof
        tempPath.reset()
        tempPath.moveTo(-0.318f, -0.472f)
        tempPath.lineTo(0.300f, -0.478f)
        tempPath.quadTo(0.380f, -0.468f, 0.438f, -0.358f)
        tempPath.lineTo(0.548f, -0.190f)
        canvas.drawPath(tempPath, glassTrimPaint)

        // Sky reflection gradient + diagonal glare across both panes.
        canvas.save()
        canvas.clipRect(-0.37f, -0.48f, 0.56f, -0.19f)
        fill.shader = LinearGradient(
            -0.35f, -0.47f, 0.52f, -0.20f,
            intArrayOf(0x55D7EEFF.toInt(), 0x22FFFFFF, 0x00FFFFFF, 0x18FFFFFF, 0x44001224),
            floatArrayOf(0f, 0.28f, 0.55f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        rect.set(-0.40f, -0.49f, 0.60f, -0.19f)
        canvas.drawRect(rect, fill)
        fill.shader = null
        canvas.restore()

        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 0.046f
        stroke.color = 0x4CFFFFFF
        canvas.drawLine(-0.300f, -0.242f, -0.115f, -0.442f, stroke)
        stroke.strokeWidth = 0.062f
        stroke.color = 0x38FFFFFF
        canvas.drawLine(0.055f, -0.240f, 0.235f, -0.445f, stroke)
        if (d > 1.0f) {
            stroke.strokeWidth = 0.018f
            stroke.color = 0x44FFFFFF
            canvas.drawLine(0.130f, -0.235f, 0.300f, -0.425f, stroke)
            stroke.strokeWidth = 0.014f
            stroke.color = 0x2AFFFFFF
            canvas.drawLine(-0.250f, -0.232f, -0.160f, -0.408f, stroke)
        }

        // Windscreen wiper park line + rain streaks make the glass feel glassy.
        if (d > 0.9f) {
            scratchPaint.strokeWidth = 0.010f
            scratchPaint.color = 0x55101820
            canvas.drawLine(0.060f, -0.210f, 0.390f, -0.215f, scratchPaint)
            scratchPaint.strokeWidth = 0.006f
            scratchPaint.color = 0x22FFFFFF
            for (i in 0 until 5) {
                val gx = -0.29f + i * 0.15f
                canvas.drawLine(gx, -0.445f, gx + 0.055f, -0.300f, scratchPaint)
            }
            // Dashboard top edge under the screen.
            scratchPaint.strokeWidth = 0.018f
            scratchPaint.color = 0xAA12171D.toInt()
            canvas.drawLine(-0.35f, -0.198f, 0.535f, -0.198f, scratchPaint)
        }

        // Cabin: seat, headrest, driver and a gloved hand on the wheel.
        fill.color = seatPaint.color
        rect.set(-0.060f, -0.425f, 0.145f, -0.205f)
        canvas.drawRoundRect(rect, 0.040f, 0.040f, fill)

        // Driver torso (outfit cosmetic).
        fill.color = when (activeDriver.outfit) {
            OutfitStyle.MECHANIC.ordinal -> 0xFF3A4A57.toInt()
            OutfitStyle.DESERT.ordinal -> 0xFF9C7A4A.toInt()
            OutfitStyle.RACER.ordinal -> 0xFFB3312C.toInt()
            else -> 0xFF2E3A46.toInt()
        }
        rect.set(0.070f, -0.330f, 0.255f, -0.205f)
        canvas.drawRoundRect(rect, 0.045f, 0.045f, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 0.016f
        stroke.color = profile.accent
        canvas.drawLine(0.115f, -0.315f, 0.205f, -0.230f, stroke)

        // Driver head bobs slightly with suspension so the cockpit feels occupied.
        val headBob = ((compressionForDriver) * -18f).coerceIn(-0.018f, 0.018f)
        canvas.save()
        canvas.translate(0f, headBob)
        canvas.drawCircle(0.205f, -0.365f, 0.080f, driverPaint)
        rect.set(0.135f, -0.455f, 0.285f, -0.315f)
        canvas.drawArc(rect, 180f, 180f, true, helmetPaint)
        fill.color = Atmosphere.darken(profile.helmet, 0.18f)
        rect.set(0.140f, -0.428f, 0.280f, -0.360f)
        canvas.drawRoundRect(rect, 0.030f, 0.030f, fill)
        rect.set(0.190f, -0.405f, 0.278f, -0.360f)
        canvas.drawRoundRect(rect, 0.020f, 0.020f, visorPaint)
        fill.color = 0x88FFFFFF.toInt()
        canvas.drawCircle(0.215f, -0.392f, 0.010f, fill)
        // Helmet stripe + harness webbing.
        fill.color = withAlpha(profile.accent, 0xAA)
        rect.set(0.168f, -0.452f, 0.190f, -0.345f)
        canvas.drawRoundRect(rect, 0.010f, 0.010f, fill)
        canvas.restore()

        if (d > 0.8f) {
            // Gloved hands gripping the wheel, plus a hint of the wheel itself.
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = 0.022f
            stroke.color = 0xAA1B2026.toInt()
            rect.set(0.305f, -0.300f, 0.390f, -0.225f)
            canvas.drawArc(rect, 150f, 180f, false, stroke)
            fill.color = 0xFF242C34.toInt()
            canvas.drawCircle(0.325f, -0.268f, 0.020f, fill)

            // Steering column.
            stroke.strokeWidth = 0.016f
            stroke.color = 0xFF232A31.toInt()
            canvas.drawLine(0.330f, -0.260f, 0.290f, -0.215f, stroke)
        }

        // Sun visor + rear-view mirror hint.
        if (d > 1.05f) {
            fill.color = 0xFF20262D.toInt()
            rect.set(0.315f, -0.500f, 0.440f, -0.472f)
            canvas.drawRoundRect(rect, 0.014f, 0.014f, fill)
        }
    }

    // ---------------------------------------------------------------- lights

    private fun drawLights(canvas: Canvas, braking: Boolean, d: Float) {
        // Headlight assembly: glow, housing, lens, projector, DRL.
        fill.shader = null
        canvas.drawCircle(0.955f, 0.045f, 0.34f, headlightGlow)

        fill.color = 0xFF2A3038.toInt()
        rect.set(0.875f, -0.040f, 1.035f, 0.120f)
        canvas.drawRoundRect(rect, 0.045f, 0.045f, fill)

        fill.color = 0xFF3C434C.toInt()
        rect.set(0.892f, -0.026f, 1.022f, 0.104f)
        canvas.drawRoundRect(rect, 0.038f, 0.038f, fill)

        rect.set(0.900f, -0.018f, 1.012f, 0.094f)
        canvas.drawRoundRect(rect, 0.034f, 0.034f, lensPaint)
        fill.shader = null

        fill.color = 0xFFFDFBE8.toInt()
        canvas.drawCircle(0.965f, 0.038f, 0.042f, fill)
        fill.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(0.955f, 0.026f, 0.019f, fill)

        if (d > 0.85f) {
            fill.color = 0xFFEFF6FF.toInt()
            rect.set(0.900f, 0.078f, 0.995f, 0.092f)
            canvas.drawRoundRect(rect, 0.007f, 0.007f, fill)
            fill.color = 0xAAFFFDF0.toInt()
            rect.set(0.904f, 0.080f, 0.990f, 0.089f)
            canvas.drawRoundRect(rect, 0.005f, 0.005f, fill)
        }

        // Amber indicator in the bumper.
        if (d > 0.7f) {
            fill.color = 0xFFF2A03C.toInt()
            rect.set(0.955f, 0.142f, 1.020f, 0.176f)
            canvas.drawRoundRect(rect, 0.014f, 0.014f, fill)
        }

        // Tail glow when braking.
        if (braking) {
            fill.shader = null
            canvas.drawCircle(-1.000f, -0.040f, 0.42f, tailGlowPaint)
        }
        fill.shader = null
    }

    // ------------------------------------------------------------ roof cargo

    private fun drawRoofCargo(canvas: Canvas, car: Car, profile: CarProfile, d: Float, time: Float) {
        // Roof trim.
        trimPaint.strokeWidth = 0.042f
        trimPaint.color = profile.roof
        canvas.drawLine(-0.315f, -0.505f, 0.430f, -0.505f, trimPaint)

        if (d > 0.6f) {
            // Roof rails.
            trimPaint.strokeWidth = 0.022f
            trimPaint.color = profile.bodyShadow
            canvas.drawLine(-0.400f, -0.560f, 0.440f, -0.560f, trimPaint)
            canvas.drawLine(-0.400f, -0.560f, -0.395f, -0.520f, trimPaint)
            canvas.drawLine(0.440f, -0.560f, 0.435f, -0.520f, trimPaint)
            // Crossbars.
            canvas.drawLine(-0.240f, -0.575f, 0.300f, -0.575f, trimPaint)
        }

        // Suitcase.
        rect.set(-0.035f, -0.715f, 0.300f, -0.572f)
        canvas.drawRoundRect(rect, 0.045f, 0.045f, luggagePaint)
        if (d > 0.8f) {
            fill.color = Atmosphere.lighten(profile.luggage, 0.20f)
            rect.set(-0.025f, -0.708f, 0.290f, -0.660f)
            canvas.drawRoundRect(rect, 0.020f, 0.020f, fill)
            // Corner caps.
            fill.color = profile.bodyShadow
            rect.set(-0.045f, -0.688f, -0.020f, -0.600f)
            canvas.drawRoundRect(rect, 0.010f, 0.010f, fill)
            rect.set(0.285f, -0.688f, 0.310f, -0.600f)
            canvas.drawRoundRect(rect, 0.010f, 0.010f, fill)
        }
        canvas.drawLine(-0.015f, -0.705f, -0.015f, -0.580f, luggageStrapPaint)
        canvas.drawLine(0.280f, -0.705f, 0.280f, -0.580f, luggageStrapPaint)

        // Rolled blanket behind the case.
        if (d > 1.0f) {
            fill.color = 0xFFB4562F.toInt()
            rect.set(0.300f, -0.672f, 0.395f, -0.575f)
            canvas.drawRoundRect(rect, 0.035f, 0.035f, fill)
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = 0.014f
            stroke.color = 0xFF7A371C.toInt()
            canvas.drawLine(0.315f, -0.624f, 0.382f, -0.624f, stroke)
            canvas.drawLine(0.315f, -0.600f, 0.382f, -0.600f, stroke)
        }

        // Auxiliary lamps on a little bar.
        if (d > 1.05f) {
            trimPaint.strokeWidth = 0.018f
            trimPaint.color = 0xFF2E343B.toInt()
            canvas.drawLine(0.330f, -0.600f, 0.330f, -0.660f, trimPaint)
            fill.color = 0xFF2B3138.toInt()
            canvas.drawCircle(0.330f, -0.672f, 0.052f, fill)
            fill.color = 0xFFFFF3C4.toInt()
            canvas.drawCircle(0.330f, -0.672f, 0.036f, fill)
            fill.color = 0xFFFFFFFF.toInt()
            canvas.drawCircle(0.322f, -0.680f, 0.014f, fill)
        }

        // Antenna leaning back with speed, flag fluttering.
        val speedLean = (-car.vx * 0.012f).coerceIn(-0.22f, 0.06f)
        val tipX = -0.640f + speedLean
        val tipY = -0.940f
        trimPaint.strokeWidth = 0.016f
        trimPaint.color = 0xFF3D444D.toInt()
        tempPath.reset()
        tempPath.moveTo(-0.520f, -0.525f)
        tempPath.quadTo(-0.590f, -0.720f, tipX, tipY)
        canvas.drawPath(tempPath, trimPaint)

        val flutter = sin(time * 7.5f) * 0.030f
        fill.color = profile.accent
        tempPath.reset()
        tempPath.moveTo(tipX, tipY)
        tempPath.quadTo(tipX + 0.115f, tipY - 0.018f + flutter, tipX + 0.235f, tipY + 0.010f + flutter * 0.6f)
        tempPath.quadTo(tipX + 0.120f, tipY + 0.048f + flutter, tipX, tipY + 0.070f)
        tempPath.close()
        canvas.drawPath(tempPath, fill)
        if (d > 1.1f) {
            fill.color = 0x55FFFFFF
            tempPath.reset()
            tempPath.moveTo(tipX + 0.020f, tipY + 0.010f)
            tempPath.quadTo(tipX + 0.110f, tipY - 0.004f + flutter, tipX + 0.205f, tipY + 0.016f + flutter * 0.6f)
            tempPath.lineTo(tipX + 0.115f, tipY + 0.028f + flutter)
            tempPath.close()
            canvas.drawPath(tempPath, fill)
        }

        fill.color = 0xFF2A3038.toInt()
        canvas.drawCircle(-0.520f, -0.525f, 0.028f, fill)
    }

    // ---------------------------------------------------------------- badge

    /** Compact side-view icon used on garage cards. */
    fun drawBadge(
        canvas: Canvas,
        profile: CarProfile,
        cx: Float,
        cy: Float,
        width: Float,
        detail: Float = 1f
    ) {
        prepare(profile, CarCosmetics(), DriverCosmetics())
        val scale = width / 2.24f
        val d = detail.coerceIn(0.4f, 1.4f)
        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(scale, scale)

        // Ground shadow.
        fill.color = 0x33000000
        canvas.drawOval(-0.95f, 0.46f, 0.95f, 0.60f, fill)

        for (wheel in 0..1) {
            val x = if (wheel == 0) -0.62f else 0.62f
            canvas.save()
            canvas.translate(x, 0.20f)
            canvas.drawCircle(0f, 0f, 0.30f, tireShaderPaint)
            canvas.drawCircle(0f, 0f, 0.165f, rimPaint)
            canvas.drawCircle(0f, 0f, 0.135f, rimDarkPaint)
            canvas.drawCircle(0f, 0f, 0.125f, rimPaint)
            chromePaint.strokeWidth = 0.030f
            for (i in 0 until 5) {
                val a = i * (2.0 * PI / 5).toFloat()
                canvas.drawLine(
                    cos(a) * 0.040f, sin(a) * 0.040f,
                    cos(a) * 0.118f, sin(a) * 0.118f,
                    chromePaint
                )
            }
            canvas.drawCircle(0f, 0f, 0.038f, hubPaint)
            canvas.restore()
        }

        bodyPath.reset()
        bodyPath.moveTo(-1.05f, 0.16f)
        bodyPath.quadTo(-1.06f, -0.06f, -0.86f, -0.10f)
        bodyPath.lineTo(-0.52f, -0.14f)
        bodyPath.lineTo(-0.30f, -0.48f)
        bodyPath.quadTo(-0.24f, -0.56f, -0.10f, -0.56f)
        bodyPath.lineTo(0.28f, -0.56f)
        bodyPath.quadTo(0.40f, -0.56f, 0.48f, -0.43f)
        bodyPath.lineTo(0.68f, -0.14f)
        bodyPath.lineTo(0.94f, -0.10f)
        bodyPath.quadTo(1.06f, -0.05f, 1.03f, 0.18f)
        bodyPath.lineTo(0.98f, 0.30f)
        bodyPath.lineTo(-1.0f, 0.30f)
        bodyPath.close()
        canvas.drawPath(bodyPath, bodyPaint)

        // Lower shade.
        fill.color = profile.bodyDark
        tempPath.reset()
        tempPath.moveTo(-1.02f, 0.15f)
        tempPath.lineTo(-0.97f, 0.30f)
        tempPath.lineTo(0.97f, 0.30f)
        tempPath.lineTo(1.01f, 0.15f)
        tempPath.close()
        canvas.save()
        canvas.clipPath(bodyPath)
        canvas.drawPath(tempPath, bodyDarkPaint)
        canvas.restore()

        // Fender highlights.
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 0.045f
        stroke.color = profile.bodyShadow
        rect.set(-1.02f, -0.08f, -0.22f, 0.70f)
        canvas.drawArc(rect, 195f, 150f, false, stroke)
        rect.set(0.22f, -0.08f, 1.02f, 0.70f)
        canvas.drawArc(rect, 195f, 150f, false, stroke)

        glassPath.reset()
        glassPath.moveTo(-0.24f, -0.16f)
        glassPath.lineTo(0.04f, -0.16f)
        glassPath.lineTo(-0.06f, -0.43f)
        glassPath.lineTo(-0.20f, -0.43f)
        glassPath.close()
        canvas.drawPath(glassPath, glassPaint)
        glassPath.reset()
        glassPath.moveTo(0.10f, -0.16f)
        glassPath.lineTo(0.42f, -0.16f)
        glassPath.lineTo(0.25f, -0.43f)
        glassPath.lineTo(0.10f, -0.43f)
        glassPath.close()
        canvas.drawPath(glassPath, glassPaint)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 0.012f
        stroke.color = 0x66FFFFFF
        canvas.drawLine(-0.21f, -0.19f, -0.11f, -0.40f, stroke)
        canvas.drawLine(0.15f, -0.19f, 0.25f, -0.40f, stroke)

        fill.color = headlightPaint.color
        canvas.drawCircle(0.88f, 0.05f, 0.085f, fill)
        fill.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(0.875f, 0.035f, 0.032f, fill)
        if (d > 0.8f) {
            fill.color = profile.roof
            rect.set(-0.1f, 0.01f, 0.1f, 0.045f)
            canvas.drawRoundRect(rect, 0.010f, 0.010f, fill)
        }

        canvas.restore()
    }

    // --------------------------------------------------------------- helpers

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private fun hash01(value: Float): Float {
        val h = sin(value * 12.9898f) * 43758.5453f
        return (h - kotlin.math.floor(h))
    }
}
