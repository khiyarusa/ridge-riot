package com.qoder.climbcar.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.qoder.climbcar.game.AchievementState
import com.qoder.climbcar.i18n.Loc
import com.qoder.climbcar.game.Biome
import com.qoder.climbcar.game.Car
import com.qoder.climbcar.game.CarProfile
import com.qoder.climbcar.game.DailySnapshot
import com.qoder.climbcar.game.PlayerStats
import com.qoder.climbcar.game.Terrain
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class MenuTab(val label: String) {
    HOME("خانه"),
    GARAGE("گاراژ"),
    PROFILE("پروفایل"),
    ACHIEVEMENTS("نشان‌ها"),
    SETTINGS("تنظیمات"),
    GUIDE("راهنما")
}

class MenuData(
    val tab: MenuTab,
    val biome: Biome,
    val profile: CarProfile,
    val coins: Int,
    val best: Float,
    val runsPlayed: Int,
    val ownedCarIds: Set<String>,
    val completedGoals: Set<String>,
    val soundEnabled: Boolean,
    val hapticsEnabled: Boolean,
    val driverName: String,
    val stats: PlayerStats,
    val achievements: List<AchievementState>,
    val daily: DailySnapshot,
    val quality: QualityLevel,
    val qualityAuto: Boolean,
    val sensitivityIndex: Int,
    val guidePage: Int,
    val message: String?,
    val messageLife: Float,
    val english: Boolean = false
)

/**
 * v4 title screen: a modern six-tab garage shell (home, garage, driver profile,
 * badges, settings and a four-page tutorial).  All art is Canvas vector work; the
 * shared [UiLayout] rectangles keep the visible buttons and the touch targets in sync.
 */
class MenuRenderer {

    private companion object {
        val BIOMES = Biome.values()
        val PROFILES = CarProfile.values()

        val CREAM = 0xFFFFF3D6.toInt()
        val GOLD = 0xFFFFC857.toInt()
        val GOLD_DEEP = 0xFFE0A030.toInt()
        val MINT = 0xFF7CFFB2.toInt()
        val CORAL = 0xFFFF7043.toInt()
        val ICE = 0xFFB9D4E4.toInt()
        val INK = 0xFF081019.toInt()
        val PANEL = 0xD90A141E.toInt()

        val TIPS = arrayOf(
            "تو هوا هیچ فرمانی نداری؛ فقط زاویه و سرعتت مهمه.",
            "قبل از رمپ گاز رو تا ته باز کن؛ تو هوا فقط دعا کن.",
            "گاز و ترمز کشوین؛ انگشتت رو بکش بالا، نه اینکه بزنی.",
            "ترمز روی شن و برف دیر می‌گیره؛ زودتر پاشنه رو بکش.",
            "دنده خودکاره، ولی RPM رو ببین؛ تو دور درست گاز بده.",
            "هر ۱۰۰ متر سکه می‌ده. برو یه ماشین شاخ بخر.",
            "سقف خورد یعنی داغون. فرود با زاویه صاف، پاداش داره."
        )

        val RANKS = arrayOf(
            "تازه‌کار" to 0f,
            "کوه‌پیما" to 150f,
            "راننده" to 400f,
            "افسانه" to 900f,
            "دیوانه" to 1600f
        )
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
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
    private val particle = Paint(Paint.ANTI_ALIAS_FLAG)

    private val rect = RectF()
    private val clipRect = RectF()
    private val tempPath = Path()
    private val starPath = Path()

    private val backdrop = Backdrop()
    private val foreground = Foreground()
    private val carArtist = CarArtist()
    private val previewTerrain = Terrain()
    private val previewCar = Car(previewTerrain).apply {
        x = 0f
        y = -0.70f
        angle = 0f
    }

    private var cachedLayout: MenuLayout? = null
    private var cachedWidth = -1f
    private var cachedHeight = -1f

    private var lastTab = MenuTab.HOME
    private var lastTime = 0f
    private var transitionStart = -100f

    private var wordShader: LinearGradient? = null
    private var wordWidth = -1f
    private var wordHeight = -1f

    private var startShader: LinearGradient? = null
    private var startKeyProfile: CarProfile? = null
    private var startKeyWidth = -1f
    private var startKeyHeight = -1f

    fun draw(canvas: Canvas, data: MenuData, width: Float, height: Float, time: Float) {
        ensureFonts()
        backdrop.drawSky(
            canvas, data.biome, width, height, time, 0f,
            data.quality.backdropLayers, data.quality.detailScale
        )
        backdrop.drawColorGrade(canvas, data.biome, width, height, data.quality.gradeStrength * 0.55f)
        backdrop.drawWeather(canvas, data.biome, width, height, time, data.quality.weatherScale)
        foreground.draw(
            canvas, data.biome, width, height, time, time * 8f,
            data.quality.detailScale * 0.85f
        )
        drawAmbient(canvas, data, width, height, time)

        val layout = menuLayout(width, height)
        drawHeader(canvas, data, layout, width, height)
        drawTabs(canvas, data, layout, height, time)

        if (data.tab != lastTab || time < lastTime) {
            lastTab = data.tab
            transitionStart = time
        }
        lastTime = time
        val progress = ((time - transitionStart) / 0.17f).coerceIn(0f, 1f)
        val alpha = if (progress >= 1f) 1f else progress * progress * (3f - 2f * progress)

        canvas.save()
        if (alpha < 1f) {
            canvas.translate((1f - alpha) * height * 0.022f, 0f)
        }
        val layer = if (alpha < 1f) {
            canvas.saveLayerAlpha(0f, 0f, width, height, (alpha * 255f).toInt().coerceIn(0, 255))
        } else {
            -1
        }

        when (data.tab) {
            MenuTab.HOME -> drawHome(canvas, data, layout, height, time)
            MenuTab.GARAGE -> drawGarage(canvas, data, layout, height, time)
            MenuTab.PROFILE -> drawProfile(canvas, data, layout, height)
            MenuTab.ACHIEVEMENTS -> drawAchievements(canvas, data, layout, height, time)
            MenuTab.SETTINGS -> drawSettings(canvas, data, layout, height)
            MenuTab.GUIDE -> drawGuide(canvas, data, layout, height, time)
        }

        if (layer >= 0) canvas.restoreToCount(layer)
        canvas.restore()

        drawStartButton(canvas, data, layout.start, height, time)
        drawFooterMessage(canvas, data, layout, width, height, time)
    }

    private fun ensureFonts() {
        if (text.typeface !== Fonts.body) text.typeface = Fonts.body
        if (textBold.typeface !== Fonts.bold) textBold.typeface = Fonts.bold
        if (textMedium.typeface !== Fonts.medium) textMedium.typeface = Fonts.medium
        if (textBlack.typeface !== Fonts.black) textBlack.typeface = Fonts.black
    }

    // --------------------------------------------------------------- chrome

    private fun drawAmbient(canvas: Canvas, data: MenuData, width: Float, height: Float, time: Float) {
        // Soft, slowly drifting bokeh specks keep the title screen alive without
        // touching the frame budget on low-end presets.
        val count = (10 * data.quality.particleScale).toInt().coerceIn(3, 16)
        fill.style = Paint.Style.FILL
        for (i in 0 until count) {
            val seed = hash01(i * 4.17f + 2.3f)
            val seed2 = hash01(i * 9.13f + 7.1f)
            val x = ((seed * width + time * (7f + seed2 * 11f)) % width + width) % width
            val y = height * (0.12f + seed2 * 0.70f) + sin(time * 0.5f + i) * height * 0.014f
            val radius = height * (0.0025f + seed * 0.0045f)
            fill.color = Color.argb((12f + seed2 * 26f).toInt(), 255, 236, 190)
            canvas.drawCircle(x, y, radius, fill)
        }
    }

    private fun drawHeader(
        canvas: Canvas,
        data: MenuData,
        layout: MenuLayout,
        width: Float,
        height: Float
    ) {
        drawPill(canvas, layout.bestPill, height)
        drawPill(canvas, layout.coinPill, height)

        val best = layout.bestPill
        textMedium.color = GOLD
        textMedium.textAlign = Paint.Align.LEFT
        textMedium.textSize = best.height() * 0.42f
        canvas.drawText("★", best.left + best.height() * 0.24f, best.centerY() + best.height() * 0.15f, textMedium)
        textBold.color = Color.WHITE
        textBold.textAlign = Paint.Align.LEFT
        textBold.textSize = best.height() * 0.36f
        val bestText = Loc.pick(
            Fa.number(data.best.toInt()) + " متر",
            Fa.number(data.best.toInt()) + " m"
        )
        fitText(textBold, Fa.text(bestText), best.width() - best.height() * 0.82f, best.height() * 0.36f, best.height() * 0.24f)
        canvas.drawText(Fa.text(bestText), best.left + best.height() * 0.66f, best.centerY() + best.height() * 0.13f, textBold)

        val coin = layout.coinPill
        val coinCx = coin.left + coin.height() * 0.40f
        val coinCy = coin.centerY()
        fill.color = GOLD
        canvas.drawCircle(coinCx, coinCy, coin.height() * 0.27f, fill)
        fill.color = 0xFFFFE29A.toInt()
        canvas.drawCircle(coinCx, coinCy, coin.height() * 0.15f, fill)
        textBold.color = Color.WHITE
        textBold.textAlign = Paint.Align.LEFT
        textBold.textSize = coin.height() * 0.38f
        val coinText = Fa.number(data.coins)
        fitText(textBold, coinText, coin.width() - coin.height() * 0.80f, coin.height() * 0.38f, coin.height() * 0.26f)
        canvas.drawText(coinText, coin.left + coin.height() * 0.72f, coinCy + coin.height() * 0.13f, textBold)

        drawSoundButton(canvas, layout.sound, data.soundEnabled, height)

        val right = width - height * 0.032f
        if (wordShader == null || wordWidth != width || wordHeight != height) {
            wordShader = LinearGradient(
                right, 0f, right - height * 0.62f, 0f,
                intArrayOf(GOLD, CREAM, 0xFFEAF9FF.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            wordWidth = width
            wordHeight = height
        }
        textBlack.shader = wordShader
        textBlack.textAlign = Paint.Align.RIGHT
        textBlack.textSize = height * 0.058f
        canvas.drawText("RIDGE RIOT", right, height * 0.092f, textBlack)
        textBlack.shader = null

        text.textAlign = Paint.Align.RIGHT
        text.textSize = height * 0.0225f
        text.color = 0xCCCFE9F6.toInt()
        canvas.drawText(Fa.text("کوه رو بزن، غرورت رو ببر"), right, height * 0.128f, text)
    }

    private fun drawPill(canvas: Canvas, r: RectF, height: Float) {
        fill.shader = null
        fill.color = 0x8C0A141E.toInt()
        canvas.drawRoundRect(r, r.height() * 0.5f, r.height() * 0.5f, fill)
        fill.color = 0x18FFFFFF
        rect.set(r.left + r.height() * 0.2f, r.top + r.height() * 0.10f, r.right - r.height() * 0.2f, r.centerY())
        canvas.drawRoundRect(rect, r.height() * 0.20f, r.height() * 0.20f, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(1.5f, height * 0.002f)
        stroke.color = 0x2EFFFFFF
        canvas.drawRoundRect(r, r.height() * 0.5f, r.height() * 0.5f, stroke)
    }

    private fun drawSoundButton(canvas: Canvas, r: RectF, soundOn: Boolean, height: Float) {
        fill.color = 0x8C0A141E.toInt()
        canvas.drawCircle(r.centerX(), r.centerY(), r.width() / 2f, fill)
        stroke.strokeWidth = max(1.5f, height * 0.002f)
        stroke.color = 0x3AFFFFFF
        canvas.drawCircle(r.centerX(), r.centerY(), r.width() / 2f, stroke)
        drawSoundGlyph(canvas, r.centerX(), r.centerY(), r.width() * 0.27f, soundOn, height)
    }

    private fun drawSoundGlyph(canvas: Canvas, cx: Float, cy: Float, s: Float, on: Boolean, height: Float) {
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

        stroke.strokeWidth = max(1.5f, height * 0.0026f)
        if (on) {
            stroke.color = 0xFFE8F2F8.toInt()
            rect.set(cx - s * 0.30f, cy - s * 0.62f, cx + s * 1.05f, cy + s * 0.62f)
            canvas.drawArc(rect, -55f, 110f, false, stroke)
            rect.set(cx - s * 0.30f, cy - s * 1.00f, cx + s * 1.45f, cy + s * 1.00f)
            stroke.color = 0x99E8F2F8.toInt()
            canvas.drawArc(rect, -55f, 110f, false, stroke)
        } else {
            stroke.color = CORAL
            canvas.drawLine(cx + s * 0.45f, cy - s * 0.70f, cx + s * 1.15f, cy + s * 0.70f, stroke)
            canvas.drawLine(cx + s * 1.15f, cy - s * 0.70f, cx + s * 0.45f, cy + s * 0.70f, stroke)
        }
    }

    private fun drawTabs(
        canvas: Canvas,
        data: MenuData,
        layout: MenuLayout,
        height: Float,
        time: Float
    ) {
        val first = layout.tabs.first()
        val last = layout.tabs.last()
        rect.set(first.left - height * 0.010f, first.top - height * 0.012f, first.right + height * 0.010f, last.bottom + height * 0.012f)
        fill.color = 0x40071018
        canvas.drawRoundRect(rect, height * 0.020f, height * 0.020f, fill)
        stroke.strokeWidth = max(1.5f, height * 0.0018f)
        stroke.color = 0x22FFFFFF
        canvas.drawRoundRect(rect, height * 0.020f, height * 0.020f, stroke)

        for (i in layout.tabs.indices) {
            val r = layout.tabs[i]
            val tab = MenuTab.values()[i]
            val selected = tab == data.tab
            if (selected) {
                fill.color = 0xCC1B2A36.toInt()
                canvas.drawRoundRect(r, height * 0.016f, height * 0.016f, fill)
                fill.shader = LinearGradient(
                    r.left, 0f, r.right, 0f,
                    intArrayOf(0x00FFC857, 0x33FFC857, 0xCCFFC857.toInt()),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                rect.set(r.right - height * 0.007f, r.top + height * 0.014f, r.right, r.bottom - height * 0.014f)
                canvas.drawRoundRect(rect, height * 0.004f, height * 0.004f, fill)
                fill.shader = null
                stroke.strokeWidth = max(1.5f, height * 0.0018f)
                stroke.color = 0x55FFC857
                canvas.drawRoundRect(r, height * 0.016f, height * 0.016f, stroke)
            } else if (r.contains(r.centerX(), r.centerY())) {
                fill.color = 0x0EFFFFFF
                canvas.drawRoundRect(r, height * 0.016f, height * 0.016f, fill)
            }

            val accent = if (selected) GOLD else 0x99CFE4F1.toInt()
            drawTabIcon(canvas, tab, r.centerX(), r.top + r.height() * 0.35f, height * 0.030f, accent, height)
            text.textAlign = Paint.Align.CENTER
            text.textSize = height * 0.0195f
            text.color = if (selected) CREAM else 0x88CFE4F1.toInt()
            canvas.drawText(Fa.text(tab.label), r.centerX(), r.top + r.height() * 0.82f, text)
        }

        // Animated dot: makes the active tab readable at a glance.
        val selectedRect = layout.tabs[data.tab.ordinal]
        val pulse = 0.5f + 0.5f * sin(time * 6f)
        fill.color = Color.argb((150 + pulse * 105).toInt(), 255, 200, 87)
        canvas.drawCircle(selectedRect.right - height * 0.018f, selectedRect.top + height * 0.020f, height * 0.0045f, fill)
    }

    private fun drawTabIcon(canvas: Canvas, tab: MenuTab, cx: Float, cy: Float, s: Float, color: Int, height: Float) {
        fill.color = color
        stroke.strokeWidth = max(1.6f, height * 0.0026f)
        stroke.color = color
        when (tab) {
            MenuTab.HOME -> {
                tempPath.reset()
                tempPath.moveTo(cx - s, cy + s * 0.10f)
                tempPath.lineTo(cx, cy - s * 0.85f)
                tempPath.lineTo(cx + s, cy + s * 0.10f)
                tempPath.lineTo(cx + s * 0.70f, cy + s * 0.10f)
                tempPath.lineTo(cx + s * 0.70f, cy + s * 0.85f)
                tempPath.lineTo(cx - s * 0.70f, cy + s * 0.85f)
                tempPath.lineTo(cx - s * 0.70f, cy + s * 0.10f)
                tempPath.close()
                canvas.drawPath(tempPath, fill)
                fill.color = INK
                rect.set(cx - s * 0.22f, cy + s * 0.28f, cx + s * 0.22f, cy + s * 0.85f)
                canvas.drawRoundRect(rect, s * 0.08f, s * 0.08f, fill)
            }

            MenuTab.GARAGE -> {
                rect.set(cx - s, cy - s * 0.20f, cx + s, cy + s * 0.50f)
                canvas.drawRoundRect(rect, s * 0.24f, s * 0.24f, fill)
                tempPath.reset()
                tempPath.moveTo(cx - s * 0.58f, cy - s * 0.20f)
                tempPath.lineTo(cx - s * 0.36f, cy - s * 0.68f)
                tempPath.lineTo(cx + s * 0.36f, cy - s * 0.68f)
                tempPath.lineTo(cx + s * 0.58f, cy - s * 0.20f)
                tempPath.close()
                canvas.drawPath(tempPath, fill)
                fill.color = INK
                canvas.drawCircle(cx - s * 0.55f, cy + s * 0.55f, s * 0.20f, fill)
                canvas.drawCircle(cx + s * 0.55f, cy + s * 0.55f, s * 0.20f, fill)
            }

            MenuTab.PROFILE -> {
                canvas.drawCircle(cx, cy - s * 0.38f, s * 0.42f, fill)
                rect.set(cx - s * 0.80f, cy + s * 0.10f, cx + s * 0.80f, cy + s * 0.95f)
                canvas.drawRoundRect(rect, s * 0.50f, s * 0.50f, fill)
            }

            MenuTab.ACHIEVEMENTS -> {
                star(cx, cy, s * 0.95f, s * 0.42f, 5, 0f)
                canvas.drawPath(starPath, fill)
                stroke.strokeWidth = max(1.6f, height * 0.0022f)
                stroke.color = 0x88000000.toInt()
                canvas.drawPath(starPath, stroke)
            }

            MenuTab.SETTINGS -> {
                stroke.strokeWidth = max(2f, height * 0.0042f)
                stroke.color = color
                canvas.drawCircle(cx, cy, s * 0.42f, stroke)
                fill.color = color
                canvas.drawCircle(cx, cy, s * 0.16f, fill)
                for (i in 0 until 8) {
                    val a = i * (Math.PI / 4.0).toFloat()
                    canvas.drawLine(
                        cx + cos(a) * s * 0.60f, cy + sin(a) * s * 0.60f,
                        cx + cos(a) * s * 0.92f, cy + sin(a) * s * 0.92f,
                        stroke
                    )
                }
            }

            MenuTab.GUIDE -> {
                rect.set(cx - s * 0.85f, cy - s * 0.70f, cx - s * 0.05f, cy + s * 0.78f)
                canvas.drawRoundRect(rect, s * 0.10f, s * 0.10f, fill)
                rect.set(cx + s * 0.05f, cy - s * 0.70f, cx + s * 0.85f, cy + s * 0.78f)
                canvas.drawRoundRect(rect, s * 0.10f, s * 0.10f, fill)
                stroke.strokeWidth = max(1.4f, height * 0.0020f)
                stroke.color = INK
                canvas.drawLine(cx, cy - s * 0.55f, cx, cy + s * 0.65f, stroke)
            }
        }
    }

    // ------------------------------------------------------------------ home

    private fun drawHome(
        canvas: Canvas,
        data: MenuData,
        layout: MenuLayout,
        height: Float,
        time: Float
    ) {
        val left = layout.tabs[0].right + height * 0.020f
        val right = layout.biomeCards[0].left - height * 0.015f
        val top = layout.tabs[0].top

        drawDailyCard(canvas, data, RectF(left, top + height * 0.012f, right, top + height * 0.168f), height, time)
        drawCarSpotlight(canvas, data, RectF(left, top + height * 0.182f, right, top + height * 0.438f), height, time)
        drawHomeDriver(canvas, data, layout.homeProfile, height)

        for (i in BIOMES.indices) {
            drawBiomeCard(
                canvas,
                layout.biomeCards[i],
                BIOMES[i],
                selected = BIOMES[i] == data.biome,
                unlocked = data.best >= BIOMES[i].unlockDistance,
                goalCompleted = data.completedGoals.contains(BIOMES[i].id),
                height = height,
                time = time
            )
        }
    }

    private fun drawDailyCard(canvas: Canvas, data: MenuData, r: RectF, height: Float, time: Float) {
        drawGlass(canvas, r, height * 0.022f, if (data.daily.done) MINT else GOLD, height)
        val pad = r.height() * 0.15f
        val iconCx = r.right - r.height() * 0.34f
        val iconCy = r.centerY()

        // Target rings.
        stroke.strokeWidth = max(2f, height * 0.0035f)
        stroke.color = withAlpha(if (data.daily.done) MINT else GOLD, 0xCC)
        val ringRadius = r.height() * 0.23f
        canvas.drawCircle(iconCx, iconCy, ringRadius, stroke)
        canvas.drawCircle(iconCx, iconCy, ringRadius * 0.62f, stroke)
        fill.color = if (data.daily.done) MINT else GOLD
        canvas.drawCircle(iconCx, iconCy, ringRadius * 0.20f, fill)
        val spark = (time * 0.8f) % 1f
        fill.color = withAlpha(if (data.daily.done) MINT else GOLD, (120 * (1f - spark)).toInt())
        canvas.drawCircle(iconCx, iconCy, ringRadius * (0.35f + spark * 0.75f), fill)

        val textRight = iconCx - r.height() * 0.46f
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = r.height() * 0.145f
        textBold.color = CREAM
        fitFa(textBold, "چالش امروز", textRight - r.left - pad, textBold.textSize, r.height() * 0.10f)
        canvas.drawText(Fa.text("چالش امروز"), textRight, r.top + r.height() * 0.24f, textBold)

        val challenge = data.daily.challenge
        textMedium.textAlign = Paint.Align.RIGHT
        textMedium.textSize = r.height() * 0.115f
        textMedium.color = if (data.daily.done) MINT else GOLD
        fitFa(textMedium, challenge.title, textRight - r.left - pad, textMedium.textSize, r.height() * 0.085f)
        canvas.drawText(Fa.text(challenge.title), textRight, r.top + r.height() * 0.43f, textMedium)

        text.textAlign = Paint.Align.RIGHT
        text.textSize = r.height() * 0.082f
        text.color = 0xCCBFE0EE.toInt()
        fitFa(text, challenge.hint, textRight - r.left - pad, text.textSize, r.height() * 0.062f)
        canvas.drawText(Fa.text(challenge.hint), textRight, r.top + r.height() * 0.60f, text)

        val barTop = r.top + r.height() * 0.72f
        val barHeight = r.height() * 0.105f
        val barRight = textRight
        val barLeft = r.left + pad + r.width() * 0.13f
        rect.set(barLeft, barTop, barRight, barTop + barHeight)
        fill.color = 0x55394B58
        canvas.drawRoundRect(rect, barHeight * 0.5f, barHeight * 0.5f, fill)
        val progress = data.daily.progress
        if (progress > 0.01f) {
            rect.set(barLeft, barTop, barLeft + (barRight - barLeft) * progress, barTop + barHeight)
            fill.color = if (data.daily.done) MINT else GOLD
            canvas.drawRoundRect(rect, barHeight * 0.5f, barHeight * 0.5f, fill)
        }
        textBold.textAlign = Paint.Align.LEFT
        textBold.textSize = r.height() * 0.080f
        textBold.color = Color.WHITE
        canvas.drawText(
            Fa.text(challenge.formatValue(data.daily.best)),
            r.left + pad,
            barTop - r.height() * 0.035f,
            textBold
        )

        // Reward pill, RTL: sits at the far left of the bar.
        val rewardW = r.width() * 0.14f
        rect.set(r.left + pad, r.top + r.height() * 0.16f, r.left + pad + rewardW, r.top + r.height() * 0.34f)
        fill.color = 0x26FFC857
        canvas.drawRoundRect(rect, rect.height() * 0.5f, rect.height() * 0.5f, fill)
        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = rect.height() * 0.50f
        textBold.color = GOLD
        canvas.drawText(Fa.text("+${challenge.reward}"), rect.centerX(), rect.centerY() + rect.height() * 0.18f, textBold)
        if (data.daily.done) {
            fill.color = withAlpha(MINT, 0x33)
            canvas.drawRoundRect(r, r.height() * 0.15f, r.height() * 0.15f, fill)
        }
    }

    private fun drawCarSpotlight(canvas: Canvas, data: MenuData, r: RectF, height: Float, time: Float) {
        drawGlass(canvas, r, height * 0.022f, data.profile.bodyLight, height)

        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = r.height() * 0.085f
        textBold.color = CREAM
        canvas.drawText(Fa.text("ماشینِ تو"), r.right - r.height() * 0.10f, r.top + r.height() * 0.20f, textBold)

        textMedium.textAlign = Paint.Align.RIGHT
        textMedium.textSize = r.height() * 0.115f
        textMedium.color = data.profile.bodyLight
        canvas.drawText(Fa.text(data.profile.label), r.right - r.height() * 0.10f, r.top + r.height() * 0.38f, textMedium)

        // Car preview on the left third.
        val carX = r.left + r.width() * 0.24f
        val carY = r.top + r.height() * 0.72f
        fill.color = 0x44000000
        rect.set(carX - r.width() * 0.16f, carY - r.height() * 0.02f, carX + r.width() * 0.16f, carY + r.height() * 0.09f)
        canvas.drawOval(rect, fill)
        canvas.save()
        canvas.translate(carX, carY)
        val scale = height * 0.112f
        canvas.scale(scale, scale)
        canvas.rotate(-1.5f + sin(time * 0.9f) * 0.6f)
        previewCar.wheelSpinRear = time * 1.3f
        previewCar.wheelSpinFront = time * 1.3f
        carArtist.draw(
            canvas, previewCar, previewTerrain, data.profile,
            showShadow = false,
            detail = data.quality.detailScale,
            time = time
        )
        canvas.restore()

        val statsLeft = r.left + r.width() * 0.46f
        val statsRight = r.right - r.height() * 0.55f
        val barWidth = statsRight - statsLeft
        drawStatRow(canvas, "شتاب", data.profile.engineScale / 1.30f, statsLeft, r.top + r.height() * 0.49f, barWidth, height * 0.012f, data.profile.bodyLight, height)
        drawStatRow(canvas, "چسبندگی", data.profile.gripScale / 1.18f, statsLeft, r.top + r.height() * 0.61f, barWidth, height * 0.012f, 0xFF2AA198.toInt(), height)
        drawStatRow(canvas, "سرعت نهایی", (data.profile.engineScale / 1.30f) * 0.88f + 0.12f, statsLeft, r.top + r.height() * 0.73f, barWidth, height * 0.012f, GOLD, height)

        text.textAlign = Paint.Align.RIGHT
        text.textSize = r.height() * 0.066f
        text.color = 0x99CFE4F1.toInt()
        canvas.drawText(Fa.text("برای عوض کردن، برو گاراژ"), r.right - r.height() * 0.10f, r.bottom - r.height() * 0.09f, text)
    }

    private fun drawHomeDriver(canvas: Canvas, data: MenuData, r: RectF, height: Float) {
        drawGlass(canvas, r, height * 0.022f, GOLD, height)
        val avatarR = r.height() * 0.34f
        val avatarCx = r.right - avatarR - height * 0.020f
        val avatarCy = r.centerY()

        fill.color = 0x33FFC857
        canvas.drawCircle(avatarCx, avatarCy, avatarR * 1.10f, fill)
        fill.color = data.profile.helmet
        canvas.drawCircle(avatarCx, avatarCy, avatarR, fill)
        drawFace(canvas, avatarCx, avatarCy - avatarR * 0.10f, avatarR * 0.62f, 0xFF10202B.toInt())

        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = r.height() * 0.125f
        textBold.color = CREAM
        val nameRight = avatarCx - avatarR - height * 0.020f
        fitFa(textBold, data.driverName, nameRight - r.left - height * 0.14f, textBold.textSize, r.height() * 0.085f)
        canvas.drawText(Fa.text(data.driverName), nameRight, r.top + r.height() * 0.34f, textBold)

        val rank = rankFor(data.stats.best)
        textMedium.textAlign = Paint.Align.RIGHT
        textMedium.textSize = r.height() * 0.092f
        textMedium.color = GOLD
        canvas.drawText(Fa.text("رتبه: $rank"), nameRight, r.top + r.height() * 0.52f, textMedium)

        val chips = arrayOf(
            Loc.pick(
                "${Fa.number(data.stats.runs)} دور",
                "${Fa.number(data.stats.runs)} runs"
            ) to Loc.pick("دور", "Runs"),
            Loc.pick(
                "${Fa.number(data.best.toInt())} متر",
                "${Fa.number(data.best.toInt())} m"
            ) to Loc.pick("رکورد", "Best"),
            "${Fa.number(data.achievements.count { it.unlocked })}/${Fa.number(data.achievements.size)}" to
                Loc.pick("نشان", "Badges")
        )
        val leftEdge = r.left + r.width() * 0.020f
        val rightEdge = avatarCx - avatarR - r.width() * 0.020f
        val chipTop = r.top + r.height() * 0.52f
        val chipHeight = r.height() * 0.32f
        val chipGap = r.width() * 0.012f
        val chipWidth = (rightEdge - leftEdge - chipGap * 2f) / 3f
        for (i in chips.indices) {
            val left = rightEdge - (i + 1) * chipWidth - i * chipGap
            rect.set(left, chipTop, left + chipWidth, chipTop + chipHeight)
            fill.color = 0x1AFFFFFF
            canvas.drawRoundRect(rect, chipHeight * 0.28f, chipHeight * 0.28f, fill)
            textBold.textAlign = Paint.Align.CENTER
            textBold.textSize = chipHeight * 0.40f
            textBold.color = Color.WHITE
            fitText(textBold, Fa.text(chips[i].first), chipWidth - height * 0.012f, chipHeight * 0.40f, chipHeight * 0.24f)
            canvas.drawText(Fa.text(chips[i].first), rect.centerX(), chipTop + chipHeight * 0.45f, textBold)
            text.textAlign = Paint.Align.CENTER
            text.textSize = chipHeight * 0.26f
            text.color = 0x99BFE0EE.toInt()
            canvas.drawText(Fa.text(chips[i].second), rect.centerX(), chipTop + chipHeight * 0.80f, text)
        }

        // Rank progress as a slim underline, clear of the name and chips.
        val nextRank = RANKS.firstOrNull { it.second > data.stats.best }
        if (nextRank != null && rightEdge > leftEdge) {
            val previous = RANKS.lastOrNull { it.second <= data.stats.best }?.second ?: 0f
            val span = (nextRank.second - previous).coerceAtLeast(1f)
            val progress = ((data.stats.best - previous) / span).coerceIn(0f, 1f)
            val barTop = r.top + r.height() * 0.885f
            rect.set(leftEdge, barTop, rightEdge, barTop + r.height() * 0.045f)
            fill.color = 0x55394B58
            canvas.drawRoundRect(rect, rect.height() * 0.5f, rect.height() * 0.5f, fill)
            if (progress > 0.01f) {
                rect.set(leftEdge, barTop, leftEdge + (rightEdge - leftEdge) * progress, barTop + r.height() * 0.045f)
                fill.color = GOLD
                canvas.drawRoundRect(rect, rect.height() * 0.5f, rect.height() * 0.5f, fill)
            }
            text.textAlign = Paint.Align.LEFT
            text.textSize = r.height() * 0.060f
            text.color = 0x77CFE4F1.toInt()
            canvas.drawText(
                Fa.text(Loc.pick("تا ${Loc.translate(nextRank.first)}", "Next: ${Loc.translate(nextRank.first)}")),
                leftEdge,
                r.top + r.height() * 0.975f,
                text
            )
        }
    }

    private fun drawFace(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        fill.color = color
        canvas.drawCircle(cx - size * 0.32f, cy - size * 0.05f, size * 0.10f, fill)
        canvas.drawCircle(cx + size * 0.32f, cy - size * 0.05f, size * 0.10f, fill)
        stroke.strokeWidth = max(1.5f, size * 0.10f)
        stroke.color = color
        rect.set(cx - size * 0.30f, cy + size * 0.02f, cx + size * 0.30f, cy + size * 0.34f)
        canvas.drawArc(rect, 20f, 140f, false, stroke)
    }

    private fun drawBiomeCard(
        canvas: Canvas,
        r: RectF,
        biome: Biome,
        selected: Boolean,
        unlocked: Boolean,
        goalCompleted: Boolean,
        height: Float,
        time: Float
    ) {
        drawGlass(
            canvas, r, height * 0.020f,
            if (selected) GOLD else if (unlocked) biome.grassLight else 0x33FFFFFF,
            height
        )

        // Miniature postcard on the right.
        val pad = r.height() * 0.12f
        val sceneW = r.width() * 0.36f
        val scene = RectF(r.right - pad - sceneW, r.top + pad, r.right - pad, r.bottom - pad)
        canvas.save()
        clipRect.set(scene)
        tempPath.reset()
        tempPath.addRoundRect(scene, height * 0.016f, height * 0.016f, Path.Direction.CW)
        canvas.clipPath(tempPath)

        fill.shader = LinearGradient(
            0f, scene.top, 0f, scene.bottom,
            intArrayOf(biome.skyTop, biome.skyMid, biome.skyLow),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(scene, fill)
        fill.shader = null
        fill.color = biome.sunColor
        canvas.drawCircle(scene.right - scene.width() * 0.24f, scene.top + scene.height() * 0.30f, scene.height() * 0.11f, fill)

        tempPath.reset()
        tempPath.moveTo(scene.left, scene.bottom)
        tempPath.lineTo(scene.left, scene.bottom - scene.height() * 0.36f)
        tempPath.lineTo(scene.left + scene.width() * 0.34f, scene.top + scene.height() * 0.46f)
        tempPath.lineTo(scene.left + scene.width() * 0.60f, scene.bottom - scene.height() * 0.30f)
        tempPath.lineTo(scene.right, scene.top + scene.height() * 0.50f)
        tempPath.lineTo(scene.right, scene.bottom)
        tempPath.close()
        fill.color = biome.ridgeFar
        canvas.drawPath(tempPath, fill)

        fill.color = biome.grassDark
        rect.set(scene.left, scene.bottom - scene.height() * 0.26f, scene.right, scene.bottom)
        canvas.drawRect(rect, fill)
        fill.color = biome.grass
        rect.set(scene.left, scene.bottom - scene.height() * 0.26f, scene.right, scene.bottom - scene.height() * 0.17f)
        canvas.drawRect(rect, fill)
        fill.color = biome.grassLight
        rect.set(scene.left, scene.bottom - scene.height() * 0.26f, scene.right, scene.bottom - scene.height() * 0.24f)
        canvas.drawRect(rect, fill)

        // Tiny flag.
        stroke.strokeWidth = max(1.5f, height * 0.002f)
        stroke.color = 0xFF4A3524.toInt()
        canvas.drawLine(scene.left + scene.width() * 0.72f, scene.bottom - scene.height() * 0.26f, scene.left + scene.width() * 0.72f, scene.top + scene.height() * 0.10f, stroke)
        fill.color = GOLD
        tempPath.reset()
        tempPath.moveTo(scene.left + scene.width() * 0.72f, scene.top + scene.height() * 0.10f)
        tempPath.lineTo(scene.left + scene.width() * 0.72f, scene.top + scene.height() * 0.26f)
        tempPath.lineTo(scene.left + scene.width() * 0.92f, scene.top + scene.height() * 0.18f)
        tempPath.close()
        canvas.drawPath(tempPath, fill)
        canvas.restore()

        stroke.strokeWidth = max(1.5f, height * 0.002f)
        stroke.color = 0x44FFFFFF
        canvas.drawRoundRect(scene, height * 0.016f, height * 0.016f, stroke)

        val textRight = scene.left - r.height() * 0.14f
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = r.height() * 0.22f
        textBold.color = if (unlocked) CREAM else 0x77FFFFFF
        fitFa(textBold, biome.label, textRight - r.left - pad, textBold.textSize, r.height() * 0.15f)
        canvas.drawText(Fa.text(biome.label), textRight, r.top + r.height() * 0.38f, textBold)

        text.textAlign = Paint.Align.RIGHT
        text.textSize = r.height() * 0.145f
        if (unlocked) {
            text.color = if (selected) GOLD else if (goalCompleted) MINT else 0x99CFE4F1.toInt()
            val status = when {
                selected -> Loc.pick(
                    "انتخاب شده • هدف ${Fa.number(biome.goalDistance.toInt())}م",
                    "Selected • goal ${Fa.number(biome.goalDistance.toInt())} m"
                )
                goalCompleted -> Loc.pick("هدف زده شد", "Goal cleared")
                else -> Loc.pick(
                    "هدف: ${Fa.number(biome.goalDistance.toInt())} متر",
                    "Goal: ${Fa.number(biome.goalDistance.toInt())} m"
                )
            }
            fitFa(text, status, textRight - r.left - pad, text.textSize, r.height() * 0.11f)
            canvas.drawText(Fa.text(status), textRight, r.top + r.height() * 0.62f, text)
        } else {
            text.color = 0x99B9C6D2.toInt()
            val locked = Loc.pick(
                "قفل تا ${Fa.number(biome.unlockDistance.toInt())} متر",
                "Locked until ${Fa.number(biome.unlockDistance.toInt())} m"
            )
            fitFa(text, locked, textRight - r.left - pad, text.textSize, r.height() * 0.11f)
            canvas.drawText(Fa.text(locked), textRight, r.top + r.height() * 0.62f, text)
        }

        text.textAlign = Paint.Align.RIGHT
        text.textSize = r.height() * 0.12f
        text.color = if (unlocked) 0x88CFE4F1.toInt() else 0x55FFFFFF
        fitFa(text, biome.tagline, textRight - r.left - pad, text.textSize, r.height() * 0.09f)
        canvas.drawText(Fa.text(biome.tagline), textRight, r.top + r.height() * 0.79f, text)

        if (!unlocked) {
            fill.color = 0x66000000
            canvas.drawRoundRect(r, height * 0.020f, height * 0.020f, fill)
        } else if (selected) {
            stroke.strokeWidth = max(2f, height * 0.0032f)
            stroke.color = Color.argb((170 + 60 * (0.5f + 0.5f * sin(time * 2.7f))).toInt(), 255, 200, 87)
            canvas.drawRoundRect(r, height * 0.020f, height * 0.020f, stroke)
        }
    }

    // ---------------------------------------------------------------- garage

    private fun drawGarage(
        canvas: Canvas,
        data: MenuData,
        layout: MenuLayout,
        height: Float,
        time: Float
    ) {
        for (i in PROFILES.indices) {
            drawCarCard(
                canvas,
                layout.garageCards[i],
                PROFILES[i],
                selected = PROFILES[i] == data.profile,
                owned = data.ownedCarIds.contains(PROFILES[i].id),
                coins = data.coins,
                height = height,
                detail = data.quality.detailScale,
                time = time
            )
        }
        val hintY = layout.garageCards[0].bottom + height * 0.050f
        text.textAlign = Paint.Align.CENTER
        text.textSize = height * 0.025f
        text.color = 0x99CFE4F1.toInt()
        canvas.drawText(
            Fa.text("سکه‌ها رو خرج کن، غرورت رو بالا ببر. ماشین بعدی همیشه شاخ‌تره."),
            layout.garageCards[2].centerX(),
            hintY,
            text
        )
    }

    private fun drawCarCard(
        canvas: Canvas,
        r: RectF,
        profile: CarProfile,
        selected: Boolean,
        owned: Boolean,
        coins: Int,
        height: Float,
        detail: Float,
        time: Float
    ) {
        drawGlass(
            canvas, r, height * 0.022f,
            if (selected) GOLD else if (owned) profile.bodyLight else 0x33FFFFFF,
            height
        )

        val pad = r.width() * 0.05f
        val carScale = r.width() * 0.78f
        val carY = r.top + r.height() * 0.26f
        if (selected) {
            // Garage turntable: soft floor pool, two rings and a slow specular sweep.
            val ringCx = r.centerX()
            val ringCy = carY + carScale * 0.14f
            fill.shader = null
            fill.color = withAlpha(profile.bodyLight, 0x22)
            canvas.drawOval(ringCx - carScale * 0.62f, ringCy - carScale * 0.12f, ringCx + carScale * 0.62f, ringCy + carScale * 0.16f, fill)
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = max(1.5f, height * 0.0022f)
            stroke.color = withAlpha(GOLD, 0x66)
            rect.set(ringCx - carScale * 0.56f, ringCy - carScale * 0.11f, ringCx + carScale * 0.56f, ringCy + carScale * 0.14f)
            canvas.drawOval(rect, stroke)
            stroke.color = withAlpha(GOLD, 0xCC)
            stroke.strokeWidth = max(2f, height * 0.003f)
            val sweep = (time * 46f) % 360f
            canvas.drawArc(rect, sweep, 54f, false, stroke)
            canvas.drawArc(rect, sweep + 180f, 34f, false, stroke)
        }
        canvas.save()
        canvas.translate(r.centerX(), carY)
        val bob = sin(time * 1.4f + profile.ordinal) * height * 0.003f
        canvas.translate(0f, bob)
        if (selected && detail > 0.9f) {
            canvas.rotate(sin(time * 1.8f) * 1.2f)
        }
        carArtist.drawBadge(canvas, profile, 0f, 0f, carScale, detail)
        // A subtle moving gloss band across the bodywork.
        val glossX = ((time * 0.38f + profile.ordinal * 0.19f) % 1.4f - 0.2f) * carScale * 2f
        fill.shader = LinearGradient(
            glossX, -carScale, glossX + carScale * 0.22f, carScale,
            intArrayOf(0x00FFFFFF, 0x22FFFFFF, 0x00FFFFFF),
            null,
            Shader.TileMode.CLAMP
        )
        rect.set(-carScale * 0.95f, -carScale * 0.62f, carScale * 0.95f, carScale * 0.32f)
        canvas.save()
        canvas.clipRect(rect)
        canvas.drawRect(rect, fill)
        canvas.restore()
        fill.shader = null
        canvas.restore()

        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = r.height() * 0.062f
        textBold.color = CREAM
        fitFa(textBold, profile.label, r.width() - pad * 2f, textBold.textSize, r.height() * 0.044f)
        canvas.drawText(Fa.text(profile.label), r.centerX(), r.top + r.height() * 0.43f, textBold)

        val statsLeft = r.left + pad
        val statsWidth = r.width() - pad * 2f
        drawStatRow(canvas, "شتاب", profile.engineScale / 1.30f, statsLeft, r.top + r.height() * 0.50f, statsWidth, height * 0.010f, profile.bodyLight, height)
        drawStatRow(canvas, "گاز", profile.gripScale / 1.18f, statsLeft, r.top + r.height() * 0.57f, statsWidth, height * 0.010f, 0xFF2AA198.toInt(), height)

        val priceTop = r.top + r.height() * 0.66f
        val priceHeight = r.height() * 0.115f
        rect.set(r.left + pad, priceTop, r.right - pad, priceTop + priceHeight)
        fill.shader = null
        fill.color = when {
            selected -> 0x33FFC857
            owned -> 0x332BB673
            coins >= profile.price -> 0x26FFC857
            else -> 0x22FFFFFF
        }
        canvas.drawRoundRect(rect, priceHeight * 0.5f, priceHeight * 0.5f, fill)
        stroke.strokeWidth = max(1.5f, height * 0.0018f)
        stroke.color = when {
            selected -> 0x88FFC857.toInt()
            owned -> 0x662BB673
            else -> 0x33FFFFFF
        }
        canvas.drawRoundRect(rect, priceHeight * 0.5f, priceHeight * 0.5f, stroke)

        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = priceHeight * 0.42f
        when {
            selected -> {
                textBold.color = GOLD
                canvas.drawText(Fa.text("سوارش شو، همین الان"), rect.centerX(), rect.centerY() + priceHeight * 0.15f, textBold)
            }

            owned -> {
                textBold.color = MINT
                canvas.drawText(Fa.text("مال خودته • انتخاب کن"), rect.centerX(), rect.centerY() + priceHeight * 0.15f, textBold)
            }

            else -> {
                val affordable = coins >= profile.price
                textBold.color = if (affordable) GOLD else 0x99CFE4F1.toInt()
                val priceText = Fa.text(
                    Loc.pick(
                        "${Fa.number(profile.price)} سکه",
                        "${Fa.number(profile.price)} coins"
                    )
                )
                fitText(textBold, priceText, rect.width() - priceHeight * 0.6f, priceHeight * 0.42f, priceHeight * 0.28f)
                canvas.drawText(priceText, rect.centerX(), rect.centerY() + priceHeight * 0.15f, textBold)
            }
        }

        if (!owned && coins < profile.price) {
            fill.color = 0x55000000
            canvas.drawRoundRect(r, height * 0.022f, height * 0.022f, fill)
            drawLock(canvas, r.centerX(), r.top + r.height() * 0.80f, r.width() * 0.10f, 0xCCCFE4F1.toInt(), height)
        } else if (selected) {
            val pulse = 0.5f + 0.5f * sin(time * 3f)
            stroke.strokeWidth = max(2.5f, height * 0.0042f)
            stroke.color = Color.argb((170 + pulse * 70).toInt(), 255, 200, 87)
            canvas.drawRoundRect(r, height * 0.022f, height * 0.022f, stroke)
            fill.color = GOLD
            canvas.drawCircle(r.right - r.width() * 0.12f, r.top + r.width() * 0.12f, r.width() * 0.045f, fill)
        }
    }

    // --------------------------------------------------------------- profile

    private fun drawProfile(
        canvas: Canvas,
        data: MenuData,
        layout: MenuLayout,
        height: Float
    ) {
        val contentRight = layout.biomeCards[0].right
        val contentLeft = layout.tabs[0].right + height * 0.020f
        val contentTop = layout.tabs[0].top
        val cardWidth = (contentRight - contentLeft) * 0.30f
        val cardLeft = contentRight - cardWidth
        val driverCard = RectF(cardLeft, contentTop, contentRight, contentTop + height * 0.455f)
        drawGlass(canvas, driverCard, height * 0.022f, GOLD, height)

        val avatarR = height * 0.085f
        val avatarCx = driverCard.centerX()
        val avatarCy = driverCard.top + height * 0.100f
        fill.color = 0x33FFC857
        canvas.drawCircle(avatarCx, avatarCy, avatarR * 1.16f, fill)
        fill.color = data.profile.helmet
        canvas.drawCircle(avatarCx, avatarCy, avatarR, fill)
        drawFace(canvas, avatarCx, avatarCy - avatarR * 0.08f, avatarR * 0.58f, 0xFF10202B.toInt())

        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = height * 0.040f
        textBold.color = CREAM
        fitFa(textBold, data.driverName, driverCard.width() - height * 0.06f, textBold.textSize, height * 0.027f)
        canvas.drawText(Fa.text(data.driverName), avatarCx, driverCard.top + height * 0.235f, textBold)

        textMedium.textAlign = Paint.Align.CENTER
        textMedium.textSize = height * 0.026f
        textMedium.color = GOLD
        canvas.drawText(Fa.text(rankFor(data.stats.best)), avatarCx, driverCard.top + height * 0.275f, textMedium)

        drawSmallButton(canvas, layout.editName, "تغییر نام", height)

        text.textAlign = Paint.Align.CENTER
        text.textSize = height * 0.021f
        text.color = 0x99CFE4F1.toInt()
        val joined = Loc.pick(
            "از ${Fa.number(data.stats.runs)} دور، ${Fa.number(data.stats.totalDistance.toInt())} متر جاده",
            "${Fa.number(data.stats.runs)} runs, ${Fa.number(data.stats.totalDistance.toInt())} m of road"
        )
        fitFa(text, joined, driverCard.width() - height * 0.05f, text.textSize, height * 0.016f)
        canvas.drawText(Fa.text(joined), driverCard.centerX(), driverCard.top + height * 0.392f, text)

        text.textSize = height * 0.019f
        text.color = 0x66CFE4F1.toInt()
        canvas.drawText(
            Fa.text(
                Loc.pick(
                    "عضو باشگاه از ${Fa.number(data.stats.runs)} سفر",
                    "Club member for ${Fa.number(data.stats.runs)} trips"
                )
            ),
            driverCard.centerX(),
            driverCard.top + height * 0.425f,
            text
        )

        // Stats grid on the left.
        val gridRight = cardLeft - height * 0.020f
        val gridWidth = gridRight - contentLeft
        val gap = height * 0.012f
        val chipW = (gridWidth - gap) / 2f
        val chipH = height * 0.100f
        val stats = arrayOf(
            Loc.pick("بهترین مسافت", "Best distance") to Loc.pick(
                "${Fa.number(data.stats.best.toInt())} متر",
                "${Fa.number(data.stats.best.toInt())} m"
            ),
            Loc.pick("کل مسافت", "Total distance") to Loc.pick(
                "${Fa.number(data.stats.totalDistance.toInt())} متر",
                "${Fa.number(data.stats.totalDistance.toInt())} m"
            ),
            Loc.pick("سکه کسب‌شده", "Coins earned") to Fa.number(data.stats.coinsEarned),
            Loc.pick("دورها", "Runs") to Fa.number(data.stats.runs),
            Loc.pick("پرش‌ها", "Jumps") to Fa.number(data.stats.totalJumps),
            Loc.pick("چرخش‌ها", "Flips") to Fa.number(data.stats.totalFlips),
            Loc.pick("زمان پرواز", "Air time") to Loc.pick(
                "${Fa.decimal(data.stats.totalAirTime, 1)} ثانیه",
                "${Fa.decimal(data.stats.totalAirTime, 1)} s"
            ),
            Loc.pick("سرعت رکورد", "Top speed") to "${Fa.number(data.stats.topSpeedKmh.toInt())} km/h"
        )
        val accents = intArrayOf(GOLD, 0xFF9BE7FF.toInt(), GOLD, 0xFFCFE4F1.toInt(), MINT, CORAL, MINT, 0xFF9BE7FF.toInt())
        for (i in stats.indices) {
            val col = i % 2
            val row = i / 2
            val right = if (col == 0) gridRight else gridRight - chipW - gap
            val top = contentTop + height * 0.045f + row * (chipH + height * 0.010f)
            drawStatChip(
                canvas,
                RectF(right - chipW, top, right, top + chipH),
                stats[i].first,
                stats[i].second,
                accents[i],
                height
            )
        }

        val badgesCard = RectF(cardLeft, driverCard.bottom + height * 0.018f, contentRight, contentTop + height * 0.640f)
        drawGlass(canvas, badgesCard, height * 0.020f, MINT, height)
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = height * 0.026f
        textBold.color = CREAM
        canvas.drawText(
            Fa.text(
                Loc.pick(
                    "نشان‌ها: ${Fa.number(data.achievements.count { it.unlocked })} از ${Fa.number(data.achievements.size)}",
                    "Badges: ${Fa.number(data.achievements.count { it.unlocked })} of ${Fa.number(data.achievements.size)}"
                )
            ),
            badgesCard.right - height * 0.020f,
            badgesCard.top + height * 0.045f,
            textBold
        )
        val lastBadges = data.achievements.filter { it.unlocked }.takeLast(3).reversed()
        val badgeRadius = height * 0.024f
        var badgeCx = badgesCard.right - height * 0.045f
        for (state in lastBadges) {
            fill.color = withAlpha(GOLD, 0x33)
            canvas.drawCircle(badgeCx, badgesCard.top + height * 0.100f, badgeRadius * 1.35f, fill)
            textBold.textAlign = Paint.Align.CENTER
            textBold.textSize = badgeRadius * 0.85f
            textBold.color = GOLD
            canvas.drawText(Fa.text(state.def.badge), badgeCx, badgesCard.top + height * 0.108f, textBold)
            badgeCx -= badgeRadius * 3.6f
        }
        if (lastBadges.isEmpty()) {
            text.textAlign = Paint.Align.RIGHT
            text.textSize = height * 0.019f
            text.color = 0x88CFE4F1.toInt()
            canvas.drawText(
                Fa.text("هنوز هیچ نشانی نداری؛ اولین ۱۰۰ متر رو بزن."),
                badgesCard.right - height * 0.020f,
                badgesCard.top + height * 0.100f,
                text
            )
        }

        text.textAlign = Paint.Align.RIGHT
        text.textSize = height * 0.020f
        text.color = 0x99CFE4F1.toInt()
        canvas.drawText(
            Fa.text(
                Loc.pick(
                    "ماشین‌ها: ${Fa.number(data.stats.carsOwned)} از ${Fa.number(PROFILES.size)}  •  هدف‌ها: ${Fa.number(data.stats.goalsCompleted)} از ${Fa.number(BIOMES.size)}",
                    "Cars: ${Fa.number(data.stats.carsOwned)} of ${Fa.number(PROFILES.size)}  •  Goals: ${Fa.number(data.stats.goalsCompleted)} of ${Fa.number(BIOMES.size)}"
                )
            ),
            badgesCard.right - height * 0.020f,
            badgesCard.bottom - height * 0.030f,
            text
        )
    }

    private fun drawSmallButton(canvas: Canvas, r: RectF, label: String, height: Float) {
        fill.color = 0x1FFFFFFF
        canvas.drawRoundRect(r, r.height() * 0.30f, r.height() * 0.30f, fill)
        stroke.strokeWidth = max(1.5f, height * 0.0018f)
        stroke.color = 0x44FFFFFF
        canvas.drawRoundRect(r, r.height() * 0.30f, r.height() * 0.30f, stroke)
        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = r.height() * 0.36f
        textBold.color = CREAM
        canvas.drawText(Fa.text(label), r.centerX(), r.centerY() + r.height() * 0.13f, textBold)
    }

    private fun drawStatChip(canvas: Canvas, r: RectF, label: String, value: String, accent: Int, height: Float) {
        fill.color = 0xD90A141E.toInt()
        canvas.drawRoundRect(r, height * 0.016f, height * 0.016f, fill)
        stroke.strokeWidth = max(1.5f, height * 0.0016f)
        stroke.color = withAlpha(accent, 0x44)
        canvas.drawRoundRect(r, height * 0.016f, height * 0.016f, stroke)
        fill.color = withAlpha(accent, 0xCC)
        rect.set(r.right - height * 0.006f, r.top + height * 0.018f, r.right, r.bottom - height * 0.018f)
        canvas.drawRoundRect(rect, height * 0.003f, height * 0.003f, fill)

        text.textAlign = Paint.Align.RIGHT
        text.textSize = r.height() * 0.24f
        text.color = 0x99CFE4F1.toInt()
        canvas.drawText(Fa.text(label), r.right - height * 0.022f, r.top + r.height() * 0.36f, text)
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = r.height() * 0.34f
        textBold.color = Color.WHITE
        fitText(textBold, Fa.text(value), r.width() - height * 0.05f, textBold.textSize, r.height() * 0.20f)
        canvas.drawText(Fa.text(value), r.right - height * 0.022f, r.top + r.height() * 0.76f, textBold)
    }

    // ---------------------------------------------------------- achievements

    private fun drawAchievements(
        canvas: Canvas,
        data: MenuData,
        layout: MenuLayout,
        height: Float,
        time: Float
    ) {
        val contentLeft = layout.tabs[0].right + height * 0.020f
        val contentRight = layout.biomeCards[0].right
        val contentTop = layout.tabs[0].top
        val gap = height * 0.012f
        val cellW = (contentRight - contentLeft - gap) / 2f
        val cellH = height * 0.080f
        val rowGap = height * 0.007f

        data.achievements.forEachIndexed { index, state ->
            val col = index % 2
            val row = index / 2
            val right = if (col == 0) contentRight else contentRight - cellW - gap
            val top = contentTop + row * (cellH + rowGap)
            drawAchievementCell(
                canvas,
                RectF(right - cellW, top, right, top + cellH),
                state,
                height,
                time
            )
        }
    }

    private fun drawAchievementCell(
        canvas: Canvas,
        r: RectF,
        state: AchievementState,
        height: Float,
        time: Float
    ) {
        val accent = when {
            state.claimed -> GOLD
            state.unlocked -> MINT
            else -> 0xFF6F899B.toInt()
        }
        fill.color = 0xB30A141E.toInt()
        canvas.drawRoundRect(r, height * 0.014f, height * 0.014f, fill)
        stroke.strokeWidth = max(1.5f, height * 0.0016f)
        stroke.color = if (state.unlocked) withAlpha(accent, 0x77) else 0x22FFFFFF
        canvas.drawRoundRect(r, height * 0.014f, height * 0.014f, stroke)

        val badgeR = r.height() * 0.27f
        val badgeCx = r.right - badgeR - height * 0.014f
        val badgeCy = r.centerY()
        if (state.unlocked) {
            fill.color = withAlpha(accent, 0x22)
            canvas.drawCircle(badgeCx, badgeCy, badgeR * 1.30f, fill)
        }
        fill.color = if (state.unlocked) withAlpha(accent, 0x44) else 0x1AFFFFFF
        canvas.drawCircle(badgeCx, badgeCy, badgeR, fill)
        stroke.strokeWidth = max(1.5f, height * 0.002f)
        stroke.color = withAlpha(accent, 0xAA)
        canvas.drawCircle(badgeCx, badgeCy, badgeR, stroke)
        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = badgeR * 0.78f
        textBold.color = accent
        canvas.drawText(Fa.text(state.def.badge), badgeCx, badgeCy + badgeR * 0.28f, textBold)

        val textRight = badgeCx - badgeR - height * 0.014f
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = r.height() * 0.20f
        textBold.color = if (state.unlocked) CREAM else 0x99CFE4F1.toInt()
        fitFa(textBold, state.def.title, textRight - r.left - height * 0.018f, textBold.textSize, r.height() * 0.14f)
        canvas.drawText(Fa.text(state.def.title), textRight, r.top + r.height() * 0.30f, textBold)

        text.textAlign = Paint.Align.RIGHT
        text.textSize = r.height() * 0.135f
        text.color = 0x88CFE4F1.toInt()
        fitFa(text, state.def.description, textRight - r.left - height * 0.018f, text.textSize, r.height() * 0.095f)
        canvas.drawText(Fa.text(state.def.description), textRight, r.top + r.height() * 0.51f, text)

        val barTop = r.top + r.height() * 0.66f
        val barRight = textRight
        val barLeft = r.left + height * 0.018f
        rect.set(barLeft, barTop, barRight, barTop + r.height() * 0.075f)
        fill.color = 0x55394B58
        canvas.drawRoundRect(rect, rect.height() * 0.5f, rect.height() * 0.5f, fill)
        val progress = if (state.unlocked) 1f else state.progress
        if (progress > 0.01f) {
            rect.set(barLeft, barTop, barLeft + (barRight - barLeft) * progress, barTop + r.height() * 0.075f)
            fill.color = if (state.claimed) GOLD else accent
            canvas.drawRoundRect(rect, rect.height() * 0.5f, rect.height() * 0.5f, fill)
        }

        text.textAlign = Paint.Align.RIGHT
        text.textSize = r.height() * 0.125f
        text.color = if (state.claimed) GOLD else if (state.unlocked) MINT else 0x77CFE4F1.toInt()
        val status = when {
            state.claimed -> Loc.pick(
                "گرفته شد • +${Fa.number(state.def.reward)}",
                "Claimed • +${Fa.number(state.def.reward)}"
            )
            state.unlocked -> Loc.pick(
                "آنلاک شد • +${Fa.number(state.def.reward)}",
                "Unlocked • +${Fa.number(state.def.reward)}"
            )
            else -> Loc.pick(
                "${Fa.number(state.value.toInt())} از ${Fa.number(state.def.target.toInt())}",
                "${Fa.number(state.value.toInt())} of ${Fa.number(state.def.target.toInt())}"
            )
        }
        canvas.drawText(Fa.text(status), barRight, r.bottom - r.height() * 0.11f, text)
        if (state.unlocked && !state.claimed) {
            val pulse = 0.5f + 0.5f * sin(time * 5f)
            fill.color = Color.argb((90 + pulse * 100).toInt(), 124, 255, 178)
            canvas.drawCircle(r.left + height * 0.020f, r.top + height * 0.020f, height * 0.006f, fill)
        }
    }

    // --------------------------------------------------------------- settings

    private fun drawSettings(
        canvas: Canvas,
        data: MenuData,
        layout: MenuLayout,
        height: Float
    ) {
        val contentLeft = layout.tabs[0].right + height * 0.020f
        val contentRight = layout.biomeCards[0].right
        val contentTop = layout.tabs[0].top

        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = height * 0.030f
        textBold.color = CREAM
        canvas.drawText(
            Fa.text("صدا و کنترل"),
            contentLeft + (contentRight - contentLeft) * 0.50f,
            contentTop + height * 0.032f,
            textBold
        )
        textBold.textAlign = Paint.Align.RIGHT
        canvas.drawText(
            Fa.text("گرافیک"),
            contentRight,
            contentTop + height * 0.032f,
            textBold
        )

        drawToggleRow(canvas, layout.soundToggle, "افکت صوتی", "موتور، برخورد، سکه و رابط", data.soundEnabled, GOLD, height)
        drawToggleRow(canvas, layout.hapticsToggle, "لرزش", "بازخورد لمسی ماشین", data.hapticsEnabled, 0xFF9BE7FF.toInt(), height)
        drawToggleRow(
            canvas,
            layout.languageToggle,
            Loc.pick("زبان", "Language"),
            Loc.pick("فارسی ↔ انگلیسی", "Persian ↔ English"),
            data.english,
            0xFFFFD180.toInt(),
            height
        )

        text.textAlign = Paint.Align.RIGHT
        text.textSize = height * 0.021f
        text.color = 0x99CFE4F1.toInt()
        canvas.drawText(
            Fa.text("حساسیت کشوی گاز و ترمز"),
            layout.sensitivityChips.last().right,
            layout.sensitivityChips[0].top - height * 0.018f,
            text
        )
        val sensitivities = arrayOf("نرم" to "کشش آرام", "عادی" to "تعادل", "تیز" to "واکنش سریع")
        layout.sensitivityChips.forEachIndexed { index, chip ->
            val selected = index == data.sensitivityIndex
            fill.color = if (selected) 0x33FFC857 else 0x0DFFFFFF
            canvas.drawRoundRect(chip, height * 0.014f, height * 0.014f, fill)
            stroke.strokeWidth = max(1.5f, height * 0.0018f)
            stroke.color = if (selected) 0x99FFC857.toInt() else 0x22FFFFFF
            canvas.drawRoundRect(chip, height * 0.014f, height * 0.014f, stroke)
            textBold.textAlign = Paint.Align.CENTER
            textBold.textSize = chip.height() * 0.34f
            textBold.color = if (selected) GOLD else CREAM
            canvas.drawText(Fa.text(sensitivities[index].first), chip.centerX(), chip.centerY() - chip.height() * 0.02f, textBold)
            text.textAlign = Paint.Align.CENTER
            text.textSize = chip.height() * 0.22f
            text.color = 0x77CFE4F1.toInt()
            canvas.drawText(Fa.text(sensitivities[index].second), chip.centerX(), chip.centerY() + chip.height() * 0.26f, text)
        }

        text.textAlign = Paint.Align.RIGHT
        text.textSize = height * 0.020f
        text.color = 0x88CFE4F1.toInt()
        canvas.drawText(
            Fa.text("پیشنهاد: حساسیت عادی برای اکثر گوشی‌ها."),
            layout.sensitivityChips.last().right,
            layout.sensitivityChips[0].bottom + height * 0.035f,
            text
        )
        canvas.drawText(
            Fa.text("گرافیک سنگین‌تر = جزئیات بیشتر، باتری کمتر."),
            layout.sensitivityChips.last().right,
            layout.sensitivityChips[0].bottom + height * 0.062f,
            text
        )

        drawSmallButton(canvas, layout.resetTutorial, "آموزش از اول", height)
        drawSmallButton(canvas, layout.resetProgress, "پاک کردن پیشرفت", height)

        val qualityTop = layout.qualityChips[0].top
        text.textAlign = Paint.Align.RIGHT
        text.textSize = height * 0.020f
        text.color = 0x99CFE4F1.toInt()
        canvas.drawText(
            Fa.text("سطح گرافیک"),
            layout.qualityChips[1].right,
            qualityTop - height * 0.015f,
            text
        )

        for (i in 0 until 4) {
            val chip = layout.qualityChips[i]
            val level = QualityLevel.values()[i]
            val selected = if (data.qualityAuto) false else data.quality.id == level.id
            drawQualityChip(canvas, chip, level.label, level.description, selected, height)
        }
        val autoChip = layout.qualityChips[4]
        drawQualityChip(
            canvas,
            autoChip,
            "خودکار",
            Loc.pick(
                "بر اساس سخت‌افزار • الان ${Loc.translate(data.quality.label)}",
                "Based on hardware • now ${Loc.translate(data.quality.label)}"
            ),
            data.qualityAuto,
            height
        )

        text.textAlign = Paint.Align.CENTER
        text.textSize = height * 0.020f
        text.color = 0x77CFE4F1.toInt()
        canvas.drawText(
            Fa.text("تغییر گرافیک همون لحظه اعمال می‌شه."),
            layout.qualityChips[2].centerX(),
            layout.qualityChips[4].bottom + height * 0.032f,
            text
        )
    }

    private fun drawToggleRow(
        canvas: Canvas,
        r: RectF,
        title: String,
        subtitle: String,
        enabled: Boolean,
        accent: Int,
        height: Float
    ) {
        fill.color = 0xCC0A141E.toInt()
        canvas.drawRoundRect(r, height * 0.018f, height * 0.018f, fill)
        stroke.strokeWidth = max(1.5f, height * 0.0018f)
        stroke.color = if (enabled) withAlpha(accent, 0x55) else 0x22FFFFFF
        canvas.drawRoundRect(r, height * 0.018f, height * 0.018f, stroke)

        val iconR = r.height() * 0.27f
        val iconCx = r.right - iconR - height * 0.016f
        val iconCy = r.centerY()
        fill.color = withAlpha(accent, if (enabled) 0x33 else 0x18)
        canvas.drawCircle(iconCx, iconCy, iconR, fill)
        if (enabled) {
            fill.color = accent
            canvas.drawCircle(iconCx, iconCy, iconR * 0.45f, fill)
            stroke.strokeWidth = max(1.5f, height * 0.002f)
            stroke.color = withAlpha(accent, 0xAA)
            canvas.drawCircle(iconCx, iconCy, iconR * 0.70f, stroke)
        } else {
            stroke.strokeWidth = max(2f, height * 0.0028f)
            stroke.color = 0x88CFE4F1.toInt()
            canvas.drawLine(iconCx - iconR * 0.5f, iconCy + iconR * 0.5f, iconCx + iconR * 0.5f, iconCy - iconR * 0.5f, stroke)
        }

        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = r.height() * 0.24f
        textBold.color = CREAM
        canvas.drawText(Fa.text(title), iconCx - iconR - height * 0.018f, r.top + r.height() * 0.45f, textBold)
        text.textAlign = Paint.Align.RIGHT
        text.textSize = r.height() * 0.16f
        text.color = 0x88CFE4F1.toInt()
        canvas.drawText(Fa.text(subtitle), iconCx - iconR - height * 0.018f, r.top + r.height() * 0.72f, text)

        val switchW = r.height() * 0.72f
        val switchH = r.height() * 0.34f
        rect.set(r.left + height * 0.016f, r.centerY() - switchH / 2f, r.left + height * 0.016f + switchW, r.centerY() + switchH / 2f)
        fill.color = if (enabled) withAlpha(accent, 0xAA) else 0x33495A66
        canvas.drawRoundRect(rect, switchH * 0.5f, switchH * 0.5f, fill)
        fill.color = Color.WHITE
        val knobR = switchH * 0.38f
        val knobX = if (enabled) rect.right - knobR - switchH * 0.10f else rect.left + knobR + switchH * 0.10f
        canvas.drawCircle(knobX, rect.centerY(), knobR, fill)
    }

    private fun drawQualityChip(
        canvas: Canvas,
        r: RectF,
        title: String,
        description: String,
        selected: Boolean,
        height: Float
    ) {
        fill.color = if (selected) 0x33FFC857 else 0x0DFFFFFF
        canvas.drawRoundRect(r, height * 0.014f, height * 0.014f, fill)
        stroke.strokeWidth = max(1.5f, height * 0.0018f)
        stroke.color = if (selected) 0xAAFFC857.toInt() else 0x22FFFFFF
        canvas.drawRoundRect(r, height * 0.014f, height * 0.014f, stroke)

        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = r.height() * 0.30f
        textBold.color = if (selected) GOLD else CREAM
        canvas.drawText(Fa.text(title), r.right - height * 0.016f, r.top + r.height() * 0.40f, textBold)
        text.textAlign = Paint.Align.RIGHT
        text.textSize = r.height() * 0.175f
        text.color = if (selected) 0xBBFFEAB0.toInt() else 0x77CFE4F1.toInt()
        fitFa(text, description, r.width() - height * 0.035f, text.textSize, r.height() * 0.12f)
        canvas.drawText(Fa.text(description), r.right - height * 0.016f, r.top + r.height() * 0.71f, text)

        if (selected) {
            fill.color = GOLD
            canvas.drawCircle(r.left + height * 0.018f, r.top + height * 0.018f, height * 0.005f, fill)
        }
    }

    // ------------------------------------------------------------------ guide

    private data class GuidePage(
        val kicker: String,
        val title: String,
        val lines: List<String>,
        val diagram: Int
    )

    private val guidePages = listOf(
        GuidePage(
            kicker = "قدم اول",
            title = "گاز و ترمز، دو خط کشویی",
            lines = listOf(
                "حالا گاز و ترمز دکمه نیستن؛ دو خط کشویی‌ان.",
                "انگشتت رو بذار روی خط و آروم بکش بالا یا پایین.",
                "بالاتر = فشار بیشتر، پایین‌تر = صفر. دو انگشت هم آزاده.",
                "حساسیت کشو رو از تنظیمات عوض کن؛ اول عادی رو امتحان کن."
            ),
            diagram = 0
        ),
        GuidePage(
            kicker = "قدم دوم",
            title = "تو هوا، فرمان دست تو نیست",
            lines = listOf(
                "وقتی هر چهار چرخ از زمین جدا بشن، کنترل ماشین تمومه.",
                "گاز و ترمز تو هوا فقط چرخ‌ها رو می‌چرخونن؛ نه ماشین رو.",
                "سرعت و زاویه‌ی لحظه‌ی پرش، مسیر فرود رو تعیین می‌کنن.",
                "دماغه بالا = سقوط. قبل از رمپ، پاشنه‌ی گاز رو تنظیم کن.",
                "برای فرود صاف، زاویه رو با چشم بخون، نه با انگشت."
            ),
            diagram = 1
        ),
        GuidePage(
            kicker = "قدم سوم",
            title = "دنده، دور موتور و چسبندگی",
            lines = listOf(
                "گیربکس خودکاره؛ ولی الکی گاز نده. تو دور درست، کشش بهتره.",
                "نزدیک خط قرمز، دنده عوض می‌شه و یه لحظه گاز قطع می‌شه.",
                "چرخِ بیش‌ازحد چرخیده دود می‌کنه؛ یعنی نیرو هدر می‌ره.",
                "برف لیزه، کویر خشکه، چمن نرم. گاز رو با سطح هماهنگ کن.",
                "ترمز ناگهانی روی سرازیری، چرخ رو قفل می‌کنه."
            ),
            diagram = 2
        ),
        GuidePage(
            kicker = "قدم چهارم",
            title = "سکه، هدف، چالش روزانه",
            lines = listOf(
                "هر ۱۰۰ متر ۳ سکه می‌ده؛ هر محیط یه هدف بزرگ با جایزه داره.",
                "چالش روزانه هر روز عوض می‌شه و جایزه‌ش مستقیم می‌ره تو جیبت.",
                "نشان‌ها خودکار باز می‌شن؛ پاداششون رو از دست نده.",
                "با سکه ماشین بخر؛ شبح آخر خطه، براش بجنگ.",
                "داغون شدی؟ دوباره بزن. کوه که فرار نمی‌کنه."
            ),
            diagram = 3
        )
    )

    private fun drawGuide(
        canvas: Canvas,
        data: MenuData,
        layout: MenuLayout,
        height: Float,
        time: Float
    ) {
        val page = guidePages[data.guidePage.coerceIn(0, guidePages.lastIndex)]
        val contentLeft = layout.tabs[0].right + height * 0.020f
        val contentRight = layout.biomeCards[0].right
        val contentTop = layout.tabs[0].top
        val panelTop = contentTop + height * 0.018f
        val panelBottom = height * 0.755f
        val panel = RectF(contentLeft, panelTop, contentRight, panelBottom)
        drawGlass(canvas, panel, height * 0.024f, GOLD, height)

        val pad = height * 0.032f
        textMedium.textAlign = Paint.Align.RIGHT
        textMedium.textSize = height * 0.021f
        textMedium.color = GOLD
        canvas.drawText(Fa.text(page.kicker), contentRight - pad, panelTop + height * 0.040f, textMedium)

        textBlack.textAlign = Paint.Align.RIGHT
        textBlack.textSize = height * 0.048f
        textBlack.color = CREAM
        fitFa(textBlack, page.title, panel.width() * 0.58f, textBlack.textSize, height * 0.030f)
        canvas.drawText(Fa.text(page.title), contentRight - pad, panelTop + height * 0.090f, textBlack)

        stroke.strokeWidth = max(1f, height * 0.0015f)
        stroke.color = 0x22FFFFFF
        canvas.drawLine(contentLeft + pad, panelTop + height * 0.108f, contentRight - pad, panelTop + height * 0.108f, stroke)

        val textRight = contentRight - pad
        val textWidth = panel.width() * 0.56f
        var lineY = panelTop + height * 0.155f
        for (line in page.lines) {
            val lines = wrapFa(text, line, textWidth, height * 0.024f, height * 0.017f)
            for (wrapped in lines) {
                text.textAlign = Paint.Align.RIGHT
                text.textSize = height * 0.024f
                text.color = 0xDDDFF0FA.toInt()
                canvas.drawText(Fa.text(wrapped), textRight, lineY, text)
                lineY += height * 0.033f
            }
            lineY += height * 0.012f
            if (lineY > panelBottom - height * 0.06f) break
        }

        val diagram = RectF(
            contentLeft + height * 0.060f,
            panelTop + height * 0.135f,
            contentLeft + panel.width() * 0.35f,
            panelBottom - height * 0.040f
        )
        drawGuideDiagram(canvas, page.diagram, diagram, height, time)

        // Page dots, centred under the start button.
        val dotsY = layout.guideNext.centerY()
        val dotGap = height * 0.020f
        val dotsWidth = dotGap * (guidePages.size - 1)
        val dotsStart = layout.start.centerX() - dotsWidth / 2f
        for (i in guidePages.indices) {
            fill.color = if (i == data.guidePage) GOLD else 0x44FFFFFF
            val radius = if (i == data.guidePage) height * 0.0065f else height * 0.0045f
            canvas.drawCircle(dotsStart + i * dotGap, dotsY, radius, fill)
        }
        text.textAlign = Paint.Align.CENTER
        text.textSize = height * 0.020f
        text.color = 0x77CFE4F1.toInt()
        canvas.drawText(
            Fa.text(
                Loc.pick(
                    "صفحه ${Fa.number(data.guidePage + 1)} از ${Fa.number(guidePages.size)}",
                    "Page ${Fa.number(data.guidePage + 1)} of ${Fa.number(guidePages.size)}"
                )
            ),
            layout.start.centerX(),
            layout.guideNext.top - height * 0.018f,
            text
        )

        drawNavButton(canvas, layout.guidePrev, "قبلی", enabled = data.guidePage > 0, height)
        drawNavButton(
            canvas,
            layout.guideNext,
            if (data.guidePage >= guidePages.lastIndex) "فهمیدم" else "بعدی",
            enabled = true,
            height
        )
    }

    private fun drawNavButton(canvas: Canvas, r: RectF, label: String, enabled: Boolean, height: Float) {
        fill.color = if (enabled) 0x26FFFFFF else 0x0DFFFFFF
        canvas.drawRoundRect(r, r.height() * 0.5f, r.height() * 0.5f, fill)
        stroke.strokeWidth = max(1.5f, height * 0.0018f)
        stroke.color = if (enabled) 0x44FFFFFF else 0x1AFFFFFF
        canvas.drawRoundRect(r, r.height() * 0.5f, r.height() * 0.5f, stroke)
        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = r.height() * 0.34f
        textBold.color = if (enabled) CREAM else 0x44CFE4F1.toInt()
        canvas.drawText(Fa.text(label), r.centerX(), r.centerY() + r.height() * 0.13f, textBold)
    }

    private fun drawGuideDiagram(canvas: Canvas, kind: Int, r: RectF, height: Float, time: Float) {
        when (kind) {
            0 -> {
                fill.color = 0x0DFFFFFF
                canvas.drawRoundRect(r, height * 0.020f, height * 0.020f, fill)
                val trackW = r.width() * 0.24f
                val trackTop = r.top + r.height() * 0.22f
                val trackBottom = r.bottom - r.height() * 0.22f
                val brakeTrack = RectF(r.left + r.width() * 0.14f, trackTop, r.left + r.width() * 0.14f + trackW, trackBottom)
                val gasTrack = RectF(r.right - r.width() * 0.14f - trackW, trackTop, r.right - r.width() * 0.14f, trackBottom)
                drawGuideTrack(canvas, brakeTrack, 0.68f, CORAL, height)
                drawGuideTrack(canvas, gasTrack, 0.42f, 0xFF66BB6A.toInt(), height)
                text.textAlign = Paint.Align.CENTER
                text.textSize = height * 0.018f
                text.color = 0x99CFE4F1.toInt()
                canvas.drawText(Fa.text("ترمز"), brakeTrack.centerX(), r.bottom - r.height() * 0.08f, text)
                canvas.drawText(Fa.text("گاز"), gasTrack.centerX(), r.bottom - r.height() * 0.08f, text)

                // A finger dragging the gas line upward.
                val fingerX = gasTrack.centerX() + sin(time * 1.4f) * height * 0.006f
                val fingerY = gasTrack.top + gasTrack.height() * (0.64f - 0.08f * sin(time * 1.1f))
                fill.color = 0x55FFFFFF
                canvas.drawCircle(fingerX, fingerY, height * 0.016f, fill)
                stroke.strokeWidth = max(1.5f, height * 0.002f)
                stroke.color = 0xCCFFFFFF.toInt()
                canvas.drawCircle(fingerX, fingerY, height * 0.016f, stroke)
                drawArrow(canvas, fingerX, fingerY - height * 0.040f, 0f, height * 0.012f, GOLD)
            }

            1 -> {
                fill.color = 0x0DFFFFFF
                canvas.drawRoundRect(r, height * 0.020f, height * 0.020f, fill)
                val groundY = r.bottom - r.height() * 0.20f
                stroke.strokeWidth = max(1.5f, height * 0.002f)
                stroke.color = 0x33FFFFFF
                canvas.drawLine(r.left + height * 0.02f, groundY, r.right - height * 0.02f, groundY, stroke)

                tempPath.reset()
                tempPath.moveTo(r.left + height * 0.02f, groundY)
                tempPath.quadTo(r.centerX(), r.top + r.height() * 0.14f, r.right - height * 0.03f, groundY)
                stroke.strokeWidth = max(1.5f, height * 0.002f)
                stroke.color = 0x88FFC857.toInt()
                // Canvas has no dashed path helper on old APIs; draw small segments.
                for (i in 0..20) {
                    val t = i / 20f
                    val x = r.left + height * 0.02f + (r.right - r.left - height * 0.05f) * t
                    val y = groundY - (groundY - (r.top + r.height() * 0.16f)) * 4f * t * (1f - t)
                    if (i % 2 == 0) {
                        fill.color = 0x99FFC857.toInt()
                        canvas.drawCircle(x, y, height * 0.0035f, fill)
                    }
                }

                // Three car poses along the arc.
                val poses = floatArrayOf(0.10f, 0.50f, 0.90f)
                for (i in poses.indices) {
                    val t = poses[i]
                    val x = r.left + height * 0.02f + (r.right - r.left - height * 0.05f) * t
                    val y = groundY - (groundY - (r.top + r.height() * 0.16f)) * 4f * t * (1f - t)
                    canvas.save()
                    canvas.translate(x, y - height * 0.012f)
                    canvas.rotate(-24f + i * 24f)
                    fill.color = if (i == 1) GOLD else 0xCCCFE4F1.toInt()
                    rect.set(-height * 0.022f, -height * 0.010f, height * 0.022f, height * 0.010f)
                    canvas.drawRoundRect(rect, height * 0.006f, height * 0.006f, fill)
                    fill.color = INK
                    canvas.drawCircle(-height * 0.012f, height * 0.010f, height * 0.006f, fill)
                    canvas.drawCircle(height * 0.012f, height * 0.010f, height * 0.006f, fill)
                    canvas.restore()
                }

                textBold.textAlign = Paint.Align.CENTER
                textBold.textSize = height * 0.020f
                textBold.color = CORAL
                canvas.drawText(Fa.text("کنترل: صفر"), r.centerX(), r.top + r.height() * 0.93f, textBold)
            }

            2 -> {
                fill.color = 0x0DFFFFFF
                canvas.drawRoundRect(r, height * 0.020f, height * 0.020f, fill)
                val cx = r.centerX()
                val cy = r.top + r.height() * 0.50f
                val radius = min(r.width(), r.height()) * 0.28f

                stroke.strokeWidth = max(3f, height * 0.006f)
                stroke.color = 0x33495A66
                rect.set(cx - radius, cy - radius, cx + radius, cy + radius)
                canvas.drawArc(rect, 150f, 240f, false, stroke)
                stroke.strokeWidth = max(3f, height * 0.007f)
                stroke.color = GOLD
                canvas.drawArc(rect, 150f, 150f, false, stroke)

                val rpmFraction = 0.62f
                val angle = Math.toRadians((150f + 240f * rpmFraction).toDouble()).toFloat()
                stroke.strokeWidth = max(2f, height * 0.003f)
                stroke.color = CREAM
                canvas.drawLine(
                    cx, cy,
                    cx + cos(angle) * radius * 0.82f,
                    cy + sin(angle) * radius * 0.82f,
                    stroke
                )
                fill.color = CREAM
                canvas.drawCircle(cx, cy, height * 0.009f, fill)

                for (i in 0 until 7) {
                    val a = Math.toRadians((150f + i * 40f).toDouble()).toFloat()
                    fill.color = if (i < 4) GOLD else 0x44FFFFFF
                    canvas.drawCircle(
                        cx + cos(a) * radius * 1.20f,
                        cy + sin(a) * radius * 1.20f,
                        height * 0.005f,
                        fill
                    )
                }

                text.textAlign = Paint.Align.CENTER
                text.textSize = height * 0.019f
                text.color = 0x99CFE4F1.toInt()
                canvas.drawText(Fa.text("دور موتور"), r.centerX(), r.top + r.height() * 0.88f, text)
            }

            else -> {
                fill.color = 0x0DFFFFFF
                canvas.drawRoundRect(r, height * 0.020f, height * 0.020f, fill)
                val coinCx = r.left + r.width() * 0.28f
                val coinCy = r.centerY()
                for (i in 0 until 3) {
                    fill.color = withAlpha(GOLD, 0xAA - i * 0x20)
                    canvas.drawCircle(coinCx, coinCy + i * height * 0.014f, height * 0.018f, fill)
                    fill.color = 0xFFFFE29A.toInt()
                    canvas.drawCircle(coinCx, coinCy + i * height * 0.014f, height * 0.010f, fill)
                }

                val flagX = r.right - r.width() * 0.24f
                stroke.strokeWidth = max(2f, height * 0.003f)
                stroke.color = CREAM
                canvas.drawLine(flagX, r.bottom - r.height() * 0.18f, flagX, r.top + r.height() * 0.20f, stroke)
                fill.color = MINT
                tempPath.reset()
                tempPath.moveTo(flagX, r.top + r.height() * 0.20f)
                tempPath.lineTo(flagX, r.top + r.height() * 0.38f)
                tempPath.lineTo(flagX + r.width() * 0.18f, r.top + r.height() * 0.29f)
                tempPath.close()
                canvas.drawPath(tempPath, fill)

                star(r.centerX(), r.top + r.height() * 0.26f, height * 0.028f, height * 0.012f, 5, 0f)
                fill.color = withAlpha(GOLD, 0xAA)
                canvas.drawPath(starPath, fill)
            }
        }
    }

    private fun drawGuideTrack(canvas: Canvas, r: RectF, value: Float, accent: Int, height: Float) {
        fill.color = 0x55202C36
        canvas.drawRoundRect(r, r.width() * 0.5f, r.width() * 0.5f, fill)
        stroke.strokeWidth = max(1.5f, height * 0.002f)
        stroke.color = 0x33FFFFFF
        canvas.drawRoundRect(r, r.width() * 0.5f, r.width() * 0.5f, stroke)
        val fillHeight = r.height() * value
        rect.set(r.left, r.bottom - fillHeight, r.right, r.bottom)
        fill.color = withAlpha(accent, 0x99)
        canvas.drawRoundRect(rect, r.width() * 0.5f, r.width() * 0.5f, fill)
        fill.color = Color.WHITE
        canvas.drawCircle(r.centerX(), r.bottom - fillHeight, r.width() * 0.30f, fill)
    }

    private fun drawArrow(canvas: Canvas, cx: Float, cy: Float, rotation: Float, size: Float, color: Int) {
        canvas.save()
        canvas.rotate(rotation, cx, cy)
        fill.color = color
        tempPath.reset()
        tempPath.moveTo(cx, cy - size)
        tempPath.lineTo(cx - size * 0.7f, cy + size * 0.5f)
        tempPath.lineTo(cx + size * 0.7f, cy + size * 0.5f)
        tempPath.close()
        canvas.drawPath(tempPath, fill)
        canvas.restore()
    }

    // -------------------------------------------------------------- footer

    private fun drawStartButton(canvas: Canvas, data: MenuData, r: RectF, height: Float, time: Float) {
        val pulse = 0.5f + 0.5f * sin(time * 3.2f)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = height * 0.0035f
        stroke.color = Color.argb((35 + 45 * pulse).toInt(), 255, 255, 255)
        rect.set(r.left - height * 0.008f, r.top - height * 0.008f, r.right + height * 0.008f, r.bottom + height * 0.008f)
        canvas.drawRoundRect(rect, height * 0.040f, height * 0.040f, stroke)

        fill.color = 0x55000000
        rect.set(r.left + height * 0.006f, r.top + height * 0.010f, r.right + height * 0.006f, r.bottom + height * 0.014f)
        canvas.drawRoundRect(rect, height * 0.035f, height * 0.035f, fill)

        if (startShader == null || startKeyProfile != data.profile || startKeyWidth != r.width() || startKeyHeight != height) {
            startShader = LinearGradient(
                r.left, r.top, r.left, r.bottom,
                intArrayOf(data.profile.bodyLight, data.profile.body, data.profile.bodyDark),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            startKeyProfile = data.profile
            startKeyWidth = r.width()
            startKeyHeight = height
        }
        fill.shader = startShader
        canvas.drawRoundRect(r, height * 0.035f, height * 0.035f, fill)
        fill.shader = null
        stroke.strokeWidth = max(2f, height * 0.0024f)
        stroke.color = 0x66000000
        canvas.drawRoundRect(r, height * 0.035f, height * 0.035f, stroke)

        val label = when (data.tab) {
            MenuTab.GARAGE -> "با این ماشین بزن بریم"
            MenuTab.PROFILE -> "بریم تو کوه"
            MenuTab.ACHIEVEMENTS -> "ادامه بده"
            MenuTab.SETTINGS -> "ذخیره شد، بریم"
            MenuTab.GUIDE -> "فهمیدم، بریم"
            MenuTab.HOME -> "بزن بریم"
        }
        textBlack.textAlign = Paint.Align.CENTER
        textBlack.textSize = r.height() * 0.36f
        textBlack.color = Color.WHITE
        fitFa(textBlack, label, r.width() - r.height() * 0.55f, textBlack.textSize, r.height() * 0.22f)
        canvas.drawText(Fa.text(label), r.centerX() + height * 0.012f, r.centerY() + r.height() * 0.13f, textBlack)

        fill.color = Color.WHITE
        tempPath.reset()
        val triX = r.left + r.width() * 0.14f
        val triHalf = r.height() * 0.10f
        tempPath.moveTo(triX + triHalf * 0.7f, r.centerY() - triHalf)
        tempPath.lineTo(triX - triHalf * 0.9f, r.centerY())
        tempPath.lineTo(triX + triHalf * 0.7f, r.centerY() + triHalf)
        tempPath.close()
        canvas.drawPath(tempPath, fill)
    }

    private fun drawFooterMessage(
        canvas: Canvas,
        data: MenuData,
        layout: MenuLayout,
        width: Float,
        height: Float,
        time: Float
    ) {
        val startTop = layout.start.top
        val message = data.message
        if (message != null && data.messageLife > 0f) {
            val alpha = data.messageLife.coerceIn(0f, 1f)
            textBold.textAlign = Paint.Align.CENTER
            textBold.textSize = height * 0.025f
            fitFa(textBold, message, width * 0.56f, height * 0.025f, height * 0.017f)
            val messageWidth = min(width * 0.62f, textBold.measureFa(message) + height * 0.08f)
            rect.set(
                width / 2f - messageWidth / 2f,
                startTop - height * 0.060f,
                width / 2f + messageWidth / 2f,
                startTop - height * 0.012f
            )
            fill.color = Color.argb((alpha * 210).toInt(), 10, 20, 30)
            canvas.drawRoundRect(rect, rect.height() * 0.5f, rect.height() * 0.5f, fill)
            stroke.strokeWidth = max(1.5f, height * 0.0018f)
            stroke.color = Color.argb((alpha * 100).toInt(), 255, 200, 87)
            canvas.drawRoundRect(rect, rect.height() * 0.5f, rect.height() * 0.5f, stroke)
            textBold.color = Color.argb((alpha * 255).toInt(), 255, 232, 170)
            canvas.drawText(Fa.text(message), width / 2f, rect.centerY() + height * 0.009f, textBold)
        } else {
            val index = ((time / 8f).toInt()) % TIPS.size
            val phase = (time % 8f) / 8f
            val fade = min(phase / 0.06f, (1f - phase) / 0.06f).coerceIn(0f, 1f)
            text.textAlign = Paint.Align.CENTER
            text.textSize = height * 0.021f
            text.color = withAlpha(GOLD, (fade * 190f).toInt())
            canvas.drawText(
                Fa.text(Loc.pick("نکته: ${TIPS[index]}", "Tip: ${Loc.translate(TIPS[index])}")),
                width / 2f,
                startTop - height * 0.028f,
                text
            )
        }

        text.textAlign = Paint.Align.RIGHT
        text.textSize = height * 0.017f
        text.color = 0x44FFFFFF
        canvas.drawText(
            Fa.text("RIDGE RIOT • نسخه ۱۲٫۰"),
            width - height * 0.032f,
            height - height * 0.012f,
            text
        )
    }

    // --------------------------------------------------------------- shared

    private fun drawGlass(canvas: Canvas, r: RectF, radius: Float, accent: Int, height: Float) {
        fill.shader = null
        fill.color = 0x44000000
        rect.set(r.left + radius * 0.12f, r.top + radius * 0.24f, r.right + radius * 0.12f, r.bottom + radius * 0.26f)
        canvas.drawRoundRect(rect, radius, radius, fill)

        fill.color = 0xD90A141E.toInt()
        canvas.drawRoundRect(r, radius, radius, fill)

        fill.shader = LinearGradient(
            0f, r.top, 0f, r.bottom,
            intArrayOf(0x12FFFFFF, 0x05FFFFFF, 0x00000000),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(r, radius, radius, fill)
        fill.shader = null

        fill.color = withAlpha(accent, 0xCC)
        rect.set(r.right - height * 0.006f, r.top + radius, r.right, r.bottom - radius)
        canvas.drawRoundRect(rect, height * 0.003f, height * 0.003f, fill)

        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(1.5f, height * 0.0018f)
        stroke.color = 0x2EFFFFFF
        canvas.drawRoundRect(r, radius, radius, stroke)
    }

    private fun drawStatRow(
        canvas: Canvas,
        label: String,
        fraction: Float,
        left: Float,
        y: Float,
        width: Float,
        barHeight: Float,
        color: Int,
        height: Float
    ) {
        text.textAlign = Paint.Align.LEFT
        text.textSize = height * 0.019f
        text.color = 0x99CFE4F1.toInt()
        canvas.drawText(Fa.text(label), left, y - height * 0.006f, text)

        rect.set(left, y, left + width, y + barHeight)
        fill.color = 0x55394B58
        canvas.drawRoundRect(rect, barHeight * 0.5f, barHeight * 0.5f, fill)

        val animated = fraction.coerceIn(0.06f, 1f)
        rect.set(left, y, left + width * animated, y + barHeight)
        fill.color = color
        canvas.drawRoundRect(rect, barHeight * 0.5f, barHeight * 0.5f, fill)

        stroke.strokeWidth = max(1f, height * 0.0014f)
        stroke.color = 0x33FFFFFF
        for (tick in 1..3) {
            val x = left + width * (tick / 4f)
            canvas.drawLine(x, y, x, y + barHeight, stroke)
        }
    }

    private fun drawLock(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int, height: Float) {
        fill.color = color
        rect.set(cx - size * 0.52f, cy - size * 0.10f, cx + size * 0.52f, cy + size * 0.62f)
        canvas.drawRoundRect(rect, size * 0.14f, size * 0.14f, fill)
        stroke.strokeWidth = max(2f, height * 0.0026f)
        stroke.color = color
        rect.set(cx - size * 0.33f, cy - size * 0.60f, cx + size * 0.33f, cy + size * 0.06f)
        canvas.drawArc(rect, 180f, 180f, false, stroke)
        fill.color = INK
        canvas.drawCircle(cx, cy + size * 0.22f, size * 0.10f, fill)
    }

    private fun star(cx: Float, cy: Float, outer: Float, inner: Float, points: Int, rotation: Float) {
        starPath.reset()
        for (i in 0 until points * 2) {
            val radius = if (i % 2 == 0) outer else inner
            val angle = rotation + i * Math.PI / points
            val x = cx + cos(angle.toFloat()) * radius
            val y = cy + sin(angle.toFloat()) * radius
            if (i == 0) starPath.moveTo(x, y) else starPath.lineTo(x, y)
        }
        starPath.close()
    }

    private fun rankFor(best: Float): String {
        var rank = RANKS[0].first
        for (entry in RANKS) {
            if (best >= entry.second) rank = entry.first
        }
        return rank
    }

    private fun menuLayout(width: Float, height: Float): MenuLayout {
        if (cachedLayout == null || cachedWidth != width || cachedHeight != height) {
            cachedLayout = UiLayout.menu(width, height)
            cachedWidth = width
            cachedHeight = height
        }
        return cachedLayout!!
    }

    private fun wrapFa(paint: Paint, value: String, maxWidth: Float, desired: Float, minSize: Float): List<String> {
        paint.textSize = desired
        if (paint.measureText(Fa.text(value)) <= maxWidth) return listOf(value)
        val words = value.split(' ')
        val lines = ArrayList<String>()
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(Fa.text(candidate)) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) lines.add(current.toString())
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        if (lines.isEmpty()) return listOf(value)
        var longest = 0f
        for (line in lines) longest = max(longest, paint.measureText(Fa.text(line)))
        if (longest > maxWidth) {
            paint.textSize = maxOf(minSize, desired * maxWidth / longest)
        }
        return lines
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

    private fun hash01(value: Float): Float {
        val h = sin(value * 12.9898f) * 43758.5453f
        return (h - kotlin.math.floor(h))
    }
}
