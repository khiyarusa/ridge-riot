package com.qoder.climbcar.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.qoder.climbcar.game.AccessibilityOptions
import com.qoder.climbcar.game.CustomTrack
import com.qoder.climbcar.game.TrackCodec
import com.qoder.climbcar.game.AchievementState
import com.qoder.climbcar.i18n.Loc
import com.qoder.climbcar.game.Biome
import com.qoder.climbcar.game.Car
import com.qoder.climbcar.game.CarCosmetics
import com.qoder.climbcar.game.CarProfile
import com.qoder.climbcar.game.Cosmetics
import com.qoder.climbcar.game.DriverCosmetics
import com.qoder.climbcar.game.GameMode
import com.qoder.climbcar.game.ModeRules
import com.qoder.climbcar.game.Weekly
import com.qoder.climbcar.game.DecalStyle
import com.qoder.climbcar.game.HelmetStyle
import com.qoder.climbcar.game.OutfitStyle
import com.qoder.climbcar.game.RoofCargoStyle
import com.qoder.climbcar.game.WheelStyle
import com.qoder.climbcar.game.Controls
import com.qoder.climbcar.game.DailySnapshot
import com.qoder.climbcar.game.GameWorld
import com.qoder.climbcar.game.PlayerStats
import com.qoder.climbcar.game.Terrain
import com.qoder.climbcar.game.Tuning
import com.qoder.climbcar.game.UpgradePart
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
    GUIDE("راهنما"),
    CUSTOMIZE("تزیین"),
    EDITOR("ادیتور")
}

data class MenuData(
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
    val english: Boolean = false,
    val tuning: Tuning = Tuning(),
    val cosmetics: CarCosmetics = CarCosmetics(),
    val driverCosmetics: DriverCosmetics = DriverCosmetics(),
    val mode: GameMode = GameMode.ENDLESS,
    val weekly: DailySnapshot? = null,
    val stageStars: Int = 0,
    val history: List<Float> = emptyList(),
    val leaderboard: List<Triple<String, Float, Boolean>> = emptyList(),
    val gems: Int = 0,
    val achievementPage: Int = 0,
    val musicEnabled: Boolean = true,
    val accessibility: AccessibilityOptions = AccessibilityOptions(),
    val editorTrack: CustomTrack? = null,
    val editorCode: String? = null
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
            "تو هوا گاز دماغه را بالا و ترمز پایین می‌آورد؛ زاویه فرود را تنظیم کن.",
            "گاز زیاد روی شیب = چرخش چرخ و کم شدن چسبندگی؛ تا می‌تونی آروم بکش.",
            "گاز و ترمز دو اسلایدرن؛ مقدار کم رو نگه دار، ول نکن.",
            "ترمز روی شن و برف دیر می‌گیره؛ زودتر بکوب روش.",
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
    private val liveRenderer = GameRenderer()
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
    private var hasDrawn = false

    private var wordShader: LinearGradient? = null
    private var wordWidth = -1f
    private var wordHeight = -1f

    private var startShader: LinearGradient? = null
    private var startKeyProfile: CarProfile? = null
    private var startKeyWidth = -1f
    private var startKeyHeight = -1f

    fun draw(
        canvas: Canvas,
        data: MenuData,
        width: Float,
        height: Float,
        time: Float,
        liveWorld: GameWorld? = null
    ) {
        ensureFonts()
        if (liveWorld != null && data.tab == MenuTab.HOME) {
            // The title screen is literally the game running behind the UI.
            liveRenderer.drawAttract(canvas, liveWorld, width, height, 0.62f, data.quality)
            val scrim = LinearGradient(
                0f, 0f, 0f, height,
                intArrayOf(0x4D071018, 0x14071018, 0x66071018),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
            fill.shader = scrim
            canvas.drawRect(0f, 0f, width, height, fill)
            fill.shader = null
        } else if (data.tab == MenuTab.GARAGE) {
            drawGarageBackdrop(canvas, data, width, height, time)
        } else {
            backdrop.drawSky(
                canvas, data.biome, width, height, time, 0f,
                data.quality.backdropLayers, data.quality.detailScale,
                data.biome.defaultPhase
            )
            backdrop.drawColorGrade(canvas, data.biome, width, height, data.quality.gradeStrength * 0.55f)
            backdrop.drawWeather(canvas, data.biome, width, height, time, data.quality.weatherScale)
            foreground.draw(
                canvas, data.biome, width, height, time, time * 8f,
                data.quality.detailScale * 0.85f
            )
            if (data.tab != MenuTab.HOME) {
                fill.shader = LinearGradient(
                    0f, 0f, 0f, height,
                    intArrayOf(0x99071018.toInt(), 0x66071018, 0x99071018.toInt()),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, width, height, fill)
                fill.shader = null
            }
        }
        drawAmbient(canvas, data, width, height, time)

        val layout = menuLayout(width, height)
        drawHeader(canvas, data, layout, width, height)
        drawTabs(canvas, data, layout, height, time)

        if (!hasDrawn) {
            hasDrawn = true
            lastTab = data.tab
            transitionStart = -100f
        } else if (data.tab != lastTab || time < lastTime) {
            lastTab = data.tab
            transitionStart = time
        }
        lastTime = time
        val progress = if (data.accessibility.reducedMotion) 1f else ((time - transitionStart) / 0.17f).coerceIn(0f, 1f)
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
            MenuTab.GARAGE -> drawGarage(canvas, data, layout, width, height, time)
            MenuTab.PROFILE -> drawProfile(canvas, data, layout, width, height)
            MenuTab.ACHIEVEMENTS -> drawAchievements(canvas, data, layout, width, height, time)
            MenuTab.SETTINGS -> drawSettings(canvas, data, layout, width, height)
            MenuTab.GUIDE -> drawGuide(canvas, data, layout, width, height, time)
            MenuTab.CUSTOMIZE -> drawCustomize(canvas, data, layout, width, height, time)
            MenuTab.EDITOR -> drawEditor(canvas, data, layout, width, height, time)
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

        val right = layout.sound.left - height * 0.018f
        if (wordShader == null || wordWidth != width || wordHeight != height) {
            wordShader = LinearGradient(
                right, 0f, right - height * 0.58f, 0f,
                intArrayOf(GOLD, CREAM, 0xFFEAF9FF.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            wordWidth = width
            wordHeight = height
        }
        textBlack.shader = wordShader
        textBlack.textAlign = Paint.Align.RIGHT
        textBlack.textSize = height * 0.050f
        canvas.drawText("RIDGE RIOT", right, layout.sound.centerY() - height * 0.004f, textBlack)
        textBlack.shader = null

        text.textAlign = Paint.Align.RIGHT
        text.textSize = height * 0.019f
        text.color = 0xCCCFE9F6.toInt()
        canvas.drawText(Fa.text("کوه رو بزن، غرورت رو ببر"), right, layout.sound.centerY() + height * 0.024f, text)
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
        rect.set(first.left - height * 0.012f, first.top - height * 0.010f, last.right + height * 0.012f, last.bottom + height * 0.010f)
        fill.color = 0x99071018.toInt()
        canvas.drawRoundRect(rect, height * 0.030f, height * 0.030f, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(1.5f, height * 0.002f)
        stroke.color = 0x2AFFFFFF
        canvas.drawRoundRect(rect, height * 0.030f, height * 0.030f, stroke)

        val selectedRect = layout.tabs[data.tab.ordinal]
        for (i in layout.tabs.indices) {
            val r = layout.tabs[i]
            val tab = MenuTab.values()[i]
            val selected = tab == data.tab
            if (selected) {
                fill.shader = LinearGradient(
                    r.left, r.top, r.left, r.bottom,
                    intArrayOf(0x33FFC857, 0x1AFFC857, 0x0AFFC857),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRoundRect(r, height * 0.020f, height * 0.020f, fill)
                fill.shader = null
                stroke.strokeWidth = max(1.5f, height * 0.0022f)
                stroke.color = Color.argb((170 + 60 * (0.5f + 0.5f * sin(time * 4f))).toInt(), 255, 200, 87)
                canvas.drawRoundRect(r, height * 0.020f, height * 0.020f, stroke)
            }

            val accent = if (selected) GOLD else 0x99CFE4F1.toInt()
            drawTabIcon(canvas, tab, r.centerX(), r.top + r.height() * 0.38f, height * 0.026f, accent, height)
            text.textAlign = Paint.Align.CENTER
            text.textSize = height * 0.019f
            text.color = if (selected) CREAM else 0x88CFE4F1.toInt()
            fitFa(text, tab.label, r.width() - height * 0.010f, height * 0.019f, height * 0.014f)
            canvas.drawText(Fa.text(tab.label), r.centerX(), r.top + r.height() * 0.83f, text)
        }

        // Animated underline dot sits on the active tab.
        val pulse = 0.5f + 0.5f * sin(time * 6f)
        fill.color = Color.argb((150 + pulse * 105).toInt(), 255, 200, 87)
        canvas.drawCircle(selectedRect.centerX(), selectedRect.bottom - height * 0.010f, height * 0.0045f, fill)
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

            MenuTab.CUSTOMIZE -> {
                canvas.drawCircle(cx, cy, s * 0.78f, stroke)
                canvas.drawCircle(cx, cy, s * 0.30f, fill)
                for (i in 0 until 3) {
                    val a = i * (Math.PI * 2.0 / 3.0).toFloat()
                    canvas.drawCircle(cx + cos(a) * s * 0.55f, cy + sin(a) * s * 0.55f, s * 0.16f, fill)
                }
            }

            MenuTab.EDITOR -> {
                stroke.style = Paint.Style.STROKE
                stroke.strokeWidth = max(1.8f, height * 0.0032f)
                stroke.color = color
                tempPath.reset()
                tempPath.moveTo(cx - s * 0.85f, cy + s * 0.55f)
                tempPath.lineTo(cx - s * 0.25f, cy - s * 0.35f)
                tempPath.lineTo(cx + s * 0.20f, cy + s * 0.10f)
                tempPath.lineTo(cx + s * 0.85f, cy - s * 0.55f)
                canvas.drawPath(tempPath, stroke)
                canvas.drawCircle(cx - s * 0.25f, cy - s * 0.35f, s * 0.17f, fill)
                canvas.drawCircle(cx + s * 0.85f, cy - s * 0.55f, s * 0.17f, fill)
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
        drawHomeDriver(canvas, data, layout.homeProfile, height, time)
        drawDailyPill(canvas, data, layout.homeDaily, height, time)
        drawModePill(canvas, data, layout.modePill, height, time)
    }

    private fun drawModePill(canvas: Canvas, data: MenuData, r: RectF, height: Float, time: Float) {
        val accent = when (data.mode) {
            GameMode.COIN_RUSH -> GOLD
            GameMode.SURVIVAL -> CORAL
            GameMode.CUP -> 0xFFFFD180.toInt()
            GameMode.FUEL_NITRO -> 0xFF9BE7FF.toInt()
            GameMode.STAGE -> MINT
            else -> 0xFFCFE4F1.toInt()
        }
        drawGlass(canvas, r, r.height() * 0.34f, accent, height)
        val pulse = 0.5f + 0.5f * sin(time * 2.2f + data.mode.ordinal)
        fill.color = withAlpha(accent, 0x30)
        val iconR = r.height() * 0.32f
        canvas.drawCircle(r.right - iconR - r.height() * 0.18f, r.centerY(), iconR + pulse * 2f, fill)
        fill.color = accent
        val cx = r.right - iconR - r.height() * 0.18f
        val cy = r.centerY()
        // Small mode glyphs: coin, cup, nitro drop, flag.
        when (data.mode) {
            GameMode.COIN_RUSH -> {
                canvas.drawCircle(cx, cy, iconR * 0.55f, fill)
                fill.color = 0xFF10202B.toInt()
                textBold.textAlign = Paint.Align.CENTER
                textBold.textSize = iconR * 0.85f
                canvas.drawText("$", cx, cy + iconR * 0.28f, textBold)
            }
            GameMode.CUP -> {
                rect.set(cx - iconR * 0.55f, cy - iconR * 0.65f, cx + iconR * 0.55f, cy + iconR * 0.15f)
                canvas.drawRoundRect(rect, iconR * 0.16f, iconR * 0.16f, fill)
                canvas.drawRect(cx - iconR * 0.18f, cy + iconR * 0.10f, cx + iconR * 0.18f, cy + iconR * 0.52f, fill)
                canvas.drawRect(cx - iconR * 0.50f, cy + iconR * 0.48f, cx + iconR * 0.50f, cy + iconR * 0.74f, fill)
            }
            GameMode.FUEL_NITRO -> {
                tempPath.reset()
                tempPath.moveTo(cx, cy - iconR * 0.75f)
                tempPath.quadTo(cx + iconR * 0.70f, cy + iconR * 0.10f, cx, cy + iconR * 0.72f)
                tempPath.quadTo(cx - iconR * 0.70f, cy + iconR * 0.10f, cx, cy - iconR * 0.75f)
                tempPath.close()
                canvas.drawPath(tempPath, fill)
            }
            else -> {
                canvas.drawCircle(cx, cy - iconR * 0.45f, iconR * 0.28f, fill)
                rect.set(cx - iconR * 0.52f, cy - iconR * 0.10f, cx + iconR * 0.52f, cy + iconR * 0.62f)
                canvas.drawRoundRect(rect, iconR * 0.30f, iconR * 0.30f, fill)
            }
        }
        val textRight = cx - iconR - r.height() * 0.12f
        val textLeft = r.left + r.height() * 0.12f
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = r.height() * 0.28f
        textBold.color = accent
        val label = Loc.pick(data.mode.label, data.mode.labelEn)
        fitFa(textBold, label, textRight - textLeft, textBold.textSize, r.height() * 0.18f)
        canvas.drawText(Fa.text(label), textRight, r.top + r.height() * 0.42f, textBold)
        val config = ModeRules.config(data.mode)
        text.textAlign = Paint.Align.RIGHT
        text.textSize = r.height() * 0.18f
        text.color = 0xCCCFE4F1.toInt()
        val sub = if (data.mode == GameMode.WEEKLY && data.weekly != null) {
            "${data.weekly.challenge.title} • ${data.weekly.challenge.formatValue(data.weekly.best)}"
        } else if (data.mode == GameMode.STAGE) {
            Loc.pick(
                "ستاره این محیط: ${data.stageStars} از ۵ • بزن برای عوض کردن حالت",
                "Biome stars: ${data.stageStars} of 5 • tap to change mode"
            )
        } else Loc.pick(config.description, config.descriptionEn)
        fitFa(text, sub, textRight - textLeft, text.textSize, r.height() * 0.125f)
        canvas.drawText(Fa.text(sub), textRight, r.top + r.height() * 0.74f, text)
    }

    /** Compact daily challenge pill beside the play button; rebuilds the old card. */
    private fun drawDailyPill(canvas: Canvas, data: MenuData, r: RectF, height: Float, time: Float) {
        val accent = if (data.daily.done) MINT else GOLD
        drawGlass(canvas, r, r.height() * 0.34f, accent, height)
        val iconR = r.height() * 0.31f
        val iconCx = r.right - iconR - r.height() * 0.16f
        val iconCy = r.centerY()
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeWidth = max(2f, height * 0.0034f)
        stroke.color = withAlpha(accent, 0xCC)
        val arcR = iconR * 0.72f
        rect.set(iconCx - arcR, iconCy - arcR, iconCx + arcR, iconCy + arcR)
        canvas.drawArc(rect, -90f, 360f * data.daily.progress.coerceIn(0f, 1f), false, stroke)
        val pulse = 0.5f + 0.5f * sin(time * 2.6f)
        fill.shader = null
        fill.color = withAlpha(accent, 0x44)
        canvas.drawCircle(iconCx, iconCy, iconR * (0.66f + pulse * 0.06f), fill)
        fill.color = accent
        canvas.drawCircle(iconCx, iconCy, iconR * 0.26f, fill)

        val rewardW = r.height() * 0.52f
        val rewardLeft = r.left + r.height() * 0.12f
        rect.set(rewardLeft, r.centerY() - r.height() * 0.22f, rewardLeft + rewardW, r.centerY() + r.height() * 0.22f)
        fill.color = withAlpha(GOLD, 0x30)
        canvas.drawRoundRect(rect, rect.height() * 0.5f, rect.height() * 0.5f, fill)
        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = rect.height() * 0.56f
        textBold.color = GOLD
        canvas.drawText(Fa.text("+${data.daily.challenge.reward}"), rect.centerX(), rect.centerY() + rect.height() * 0.18f, textBold)

        val textRight = iconCx - iconR - r.height() * 0.10f
        val textLeft = rect.right + r.height() * 0.08f
        val title = Loc.pick("چالش امروز", "Daily challenge")
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = r.height() * 0.25f
        textBold.color = accent
        fitFa(textBold, title, textRight - textLeft, textBold.textSize, r.height() * 0.16f)
        canvas.drawText(Fa.text(title), textRight, r.top + r.height() * 0.40f, textBold)

        val challenge = data.daily.challenge
        val line = "${challenge.title} • ${challenge.formatValue(data.daily.best)}"
        text.textAlign = Paint.Align.RIGHT
        text.textSize = r.height() * 0.19f
        text.color = 0xDDDFF0FA.toInt()
        fitFa(text, line, textRight - textLeft, text.textSize, r.height() * 0.125f)
        canvas.drawText(Fa.text(line), textRight, r.top + r.height() * 0.70f, text)

        val barLeft = textLeft
        val barRight = textRight
        val barTop = r.top + r.height() * 0.82f
        val barH = max(2f, r.height() * 0.065f)
        rect.set(barLeft, barTop, barRight, barTop + barH)
        fill.color = 0x55394B58
        canvas.drawRoundRect(rect, barH * 0.5f, barH * 0.5f, fill)
        val progress = data.daily.progress.coerceIn(0f, 1f)
        if (progress > 0.01f) {
            rect.set(barLeft, barTop, barLeft + (barRight - barLeft) * progress, barTop + barH)
            fill.color = accent
            canvas.drawRoundRect(rect, barH * 0.5f, barH * 0.5f, fill)
        }
    }

    private fun drawDailyCard(canvas: Canvas, data: MenuData, r: RectF, height: Float, time: Float) {
        drawGlass(canvas, r, height * 0.022f, if (data.daily.done) MINT else GOLD, height)
        val pad = r.height() * 0.16f
        val iconR = r.height() * 0.28f
        val iconCx = r.right - iconR - pad
        val iconCy = r.centerY()
        stroke.strokeWidth = max(2f, height * 0.003f)
        stroke.color = withAlpha(if (data.daily.done) MINT else GOLD, 0xCC)
        canvas.drawCircle(iconCx, iconCy, iconR, stroke)
        stroke.strokeWidth = max(2f, height * 0.004f)
        canvas.drawArc(
            RectF(iconCx - iconR, iconCy - iconR, iconCx + iconR, iconCy + iconR),
            -90f, 360f * data.daily.progress.coerceIn(0f, 1f), false, stroke
        )
        fill.color = if (data.daily.done) MINT else GOLD
        canvas.drawCircle(iconCx, iconCy, iconR * 0.22f, fill)
        val spark = (time * 0.8f) % 1f
        fill.color = withAlpha(if (data.daily.done) MINT else GOLD, (110 * (1f - spark)).toInt())
        canvas.drawCircle(iconCx, iconCy, iconR * (0.35f + spark * 0.70f), fill)

        val rewardW = r.height() * 0.62f
        rect.set(r.left + pad * 0.8f, r.centerY() - r.height() * 0.21f, r.left + pad * 0.8f + rewardW, r.centerY() + r.height() * 0.21f)
        fill.color = 0x26FFC857
        canvas.drawRoundRect(rect, rect.height() * 0.5f, rect.height() * 0.5f, fill)
        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = rect.height() * 0.52f
        textBold.color = GOLD
        canvas.drawText(Fa.text("+${data.daily.challenge.reward}"), rect.centerX(), rect.centerY() + rect.height() * 0.17f, textBold)

        val textRight = iconCx - iconR - pad
        val textLeft = rect.right + pad
        val title = Loc.pick("چالش امروز", "Daily challenge")
        val challenge = data.daily.challenge
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = r.height() * 0.245f
        textBold.color = if (data.daily.done) MINT else GOLD
        fitFa(textBold, title, textRight - textLeft, textBold.textSize, r.height() * 0.17f)
        canvas.drawText(Fa.text(title), textRight, r.top + r.height() * 0.33f, textBold)

        text.textAlign = Paint.Align.RIGHT
        text.textSize = r.height() * 0.21f
        text.color = 0xDDDFF0FA.toInt()
        val line = "${challenge.title} • ${challenge.formatValue(data.daily.best)}"
        fitFa(text, line, textRight - textLeft, text.textSize, r.height() * 0.145f)
        canvas.drawText(Fa.text(line), textRight, r.top + r.height() * 0.62f, text)

        val barTop = r.top + r.height() * 0.76f
        val barHeight = r.height() * 0.085f
        rect.set(textLeft, barTop, textRight, barTop + barHeight)
        fill.color = 0x55394B58
        canvas.drawRoundRect(rect, barHeight * 0.5f, barHeight * 0.5f, fill)
        val progress = data.daily.progress
        if (progress > 0.01f) {
            rect.set(textLeft, barTop, textLeft + (textRight - textLeft) * progress, barTop + barHeight)
            fill.color = if (data.daily.done) MINT else GOLD
            canvas.drawRoundRect(rect, barHeight * 0.5f, barHeight * 0.5f, fill)
        }
    }

    private fun drawCarSpotlight(canvas: Canvas, data: MenuData, r: RectF, height: Float, time: Float) {
        drawGlass(canvas, r, height * 0.022f, data.profile.bodyLight, height)
        val pad = r.height() * 0.14f
        val carX = r.left + pad + r.height() * 0.20f
        val carY = r.centerY() + r.height() * 0.06f
        val scale = r.height() * 0.36f
        canvas.save()
        canvas.translate(carX, carY)
        canvas.scale(scale, scale)
        canvas.rotate(-1.5f + sin(time * 1.1f) * 0.8f)
        previewCar.wheelSpinRear = time * 1.6f
        previewCar.wheelSpinFront = time * 1.6f
        carArtist.draw(
            canvas, previewCar, previewTerrain, data.profile,
            showShadow = false,
            detail = data.quality.detailScale,
            time = time,
            tuning = data.tuning,
            cosmetics = data.cosmetics,
            driver = data.driverCosmetics
        )
        canvas.restore()

        val textRight = r.right - pad
        val textLeft = carX + r.height() * 0.30f
        val kicker = Loc.pick("ماشین تو", "Your ride")
        text.textAlign = Paint.Align.RIGHT
        text.textSize = r.height() * 0.20f
        text.color = 0x99CFE4F1.toInt()
        canvas.drawText(Fa.text(kicker), textRight, r.top + r.height() * 0.32f, text)

        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = r.height() * 0.30f
        textBold.color = CREAM
        fitFa(textBold, data.profile.label, textRight - textLeft, textBold.textSize, r.height() * 0.20f)
        canvas.drawText(Fa.text(data.profile.label), textRight, r.top + r.height() * 0.62f, textBold)

        val upgradeCount = data.tuning.engine + data.tuning.tires + data.tuning.suspension + data.tuning.fuel
        val sub = Loc.pick(
            "قدرت ${Fa.number((data.tuning.engineScale * 100).toInt())}٪ • ${Fa.number(upgradeCount)} ارتقا",
            "Power ${Fa.number((data.tuning.engineScale * 100).toInt())}% • ${Fa.number(upgradeCount)} upgrades"
        )
        text.textAlign = Paint.Align.RIGHT
        text.textSize = r.height() * 0.18f
        text.color = data.profile.bodyLight
        fitFa(text, sub, textRight - textLeft, text.textSize, r.height() * 0.125f)
        canvas.drawText(Fa.text(sub), textRight, r.top + r.height() * 0.83f, text)
    }

    private fun drawHomeDriver(canvas: Canvas, data: MenuData, r: RectF, height: Float, time: Float) {
        drawGlass(canvas, r, r.height() * 0.34f, GOLD, height)
        val avatarR = r.height() * 0.33f
        val avatarCx = r.right - avatarR - r.height() * 0.16f
        val avatarCy = r.centerY()

        val pulse = 0.5f + 0.5f * sin(time * 2.2f)
        fill.shader = null
        fill.color = withAlpha(GOLD, 0x22 + (pulse * 0x18).toInt())
        canvas.drawCircle(avatarCx, avatarCy, avatarR * (1.14f + pulse * 0.04f), fill)
        fill.color = when (data.driverCosmetics.helmet) {
            1 -> 0xFFF5F5F5.toInt()
            2 -> 0xFF7CFFB2.toInt()
            3 -> 0xFFFFC857.toInt()
            4 -> 0xFF7C4DFF.toInt()
            else -> data.profile.helmet
        }
        canvas.drawCircle(avatarCx, avatarCy, avatarR, fill)
        drawFace(canvas, avatarCx, avatarCy - avatarR * 0.10f, avatarR * 0.62f, 0xFF10202B.toInt())

        val nameRight = avatarCx - avatarR - r.height() * 0.13f
        val textLeft = r.left + r.height() * 0.14f
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = r.height() * 0.26f
        textBold.color = CREAM
        fitFa(textBold, data.driverName, nameRight - textLeft, textBold.textSize, r.height() * 0.16f)
        canvas.drawText(Fa.text(data.driverName), nameRight, r.top + r.height() * 0.41f, textBold)

        val rank = Loc.translate(rankFor(data.stats.best))
        val rankLine = Loc.pick(
            "رتبه $rank • رکورد ${Fa.number(data.best.toInt())} متر",
            "Rank $rank • Best ${Fa.number(data.best.toInt())} m"
        )
        textMedium.textAlign = Paint.Align.RIGHT
        textMedium.textSize = r.height() * 0.185f
        textMedium.color = GOLD
        fitFa(textMedium, rankLine, nameRight - textLeft, textMedium.textSize, r.height() * 0.12f)
        canvas.drawText(Fa.text(rankLine), nameRight, r.top + r.height() * 0.70f, textMedium)

        val nextRank = RANKS.firstOrNull { it.second > data.stats.best }
        val previous = RANKS.lastOrNull { it.second <= data.stats.best }?.second ?: 0f
        val progress = if (nextRank != null) {
            ((data.stats.best - previous) / (nextRank.second - previous).coerceAtLeast(1f)).coerceIn(0f, 1f)
        } else 1f
        val barLeft = textLeft
        val barRight = nameRight
        val barTop = r.bottom - r.height() * 0.17f
        val barH = max(2f, r.height() * 0.065f)
        rect.set(barLeft, barTop, barRight, barTop + barH)
        fill.color = 0x55394B58
        canvas.drawRoundRect(rect, barH * 0.5f, barH * 0.5f, fill)
        if (progress > 0.02f) {
            rect.set(barLeft, barTop, barLeft + (barRight - barLeft) * progress, barTop + barH)
            fill.color = GOLD
            canvas.drawRoundRect(rect, barH * 0.5f, barH * 0.5f, fill)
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
        val accent = if (selected) GOLD else if (unlocked) biome.grassLight else 0x66FFFFFF
        drawGlass(canvas, r, height * 0.022f, accent, height)

        // Miniature live postcard on the right.
        val pad = r.height() * 0.14f
        val sceneSize = r.height() - pad * 2f
        val scene = RectF(r.right - pad - sceneSize, r.top + pad, r.right - pad, r.top + pad + sceneSize)
        canvas.save()
        clipRect.set(scene)
        tempPath.reset()
        tempPath.addRoundRect(scene, height * 0.012f, height * 0.012f, Path.Direction.CW)
        canvas.clipPath(tempPath)
        fill.shader = LinearGradient(
            0f, scene.top, 0f, scene.bottom,
            intArrayOf(biome.skyTop, biome.skyMid, biome.skyLow),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(scene, fill)
        fill.shader = null
        val sunPulse = 0.5f + 0.5f * sin(time * 1.4f + biome.seedOffset)
        val postSun = RadialGradient(
            scene.right - scene.width() * 0.26f,
            scene.top + scene.height() * 0.28f,
            scene.height() * 0.42f,
            intArrayOf(withAlpha(biome.sunColor, (150 + sunPulse * 60).toInt()), withAlpha(biome.sunColor, 50), 0x00000000),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        fill.shader = postSun
        canvas.drawCircle(
            scene.right - scene.width() * 0.26f,
            scene.top + scene.height() * 0.28f,
            scene.height() * 0.42f,
            fill
        )
        fill.shader = null
        fill.color = biome.sunColor
        canvas.drawCircle(scene.right - scene.width() * 0.26f, scene.top + scene.height() * 0.28f, scene.height() * 0.095f, fill)
        fill.color = 0x88FFFFFF.toInt()
        canvas.drawCircle(scene.right - scene.width() * 0.29f, scene.top + scene.height() * 0.25f, scene.height() * 0.026f, fill)
        // Drifting cloud puffs inside the postcard.
        val cloudShift = ((time * 0.06f + biome.seedOffset * 0.13f) % 1.4f) - 0.2f
        fill.color = 0xCCFFFFFF.toInt()
        val cloudX = scene.left + scene.width() * cloudShift
        val cloudY = scene.top + scene.height() * 0.24f
        canvas.drawCircle(cloudX, cloudY, scene.height() * 0.075f, fill)
        canvas.drawCircle(cloudX + scene.height() * 0.09f, cloudY + scene.height() * 0.015f, scene.height() * 0.060f, fill)
        canvas.drawCircle(cloudX - scene.height() * 0.08f, cloudY + scene.height() * 0.020f, scene.height() * 0.052f, fill)
        tempPath.reset()
        tempPath.moveTo(scene.left, scene.bottom)
        tempPath.lineTo(scene.left + scene.width() * 0.24f, scene.top + scene.height() * 0.46f)
        tempPath.lineTo(scene.left + scene.width() * 0.54f, scene.bottom - scene.height() * 0.40f)
        tempPath.lineTo(scene.left + scene.width() * 0.78f, scene.top + scene.height() * 0.54f)
        tempPath.lineTo(scene.right, scene.top + scene.height() * 0.50f)
        tempPath.lineTo(scene.right, scene.bottom)
        tempPath.close()
        fill.color = biome.ridgeFar
        canvas.drawPath(tempPath, fill)
        fill.color = biome.ridgeNear
        tempPath.reset()
        tempPath.moveTo(scene.left, scene.bottom)
        tempPath.lineTo(scene.left + scene.width() * 0.32f, scene.bottom - scene.height() * 0.30f)
        tempPath.lineTo(scene.left + scene.width() * 0.62f, scene.bottom - scene.height() * 0.18f)
        tempPath.lineTo(scene.right, scene.bottom - scene.height() * 0.32f)
        tempPath.lineTo(scene.right, scene.bottom)
        tempPath.close()
        canvas.drawPath(tempPath, fill)
        fill.shader = LinearGradient(
            0f, scene.bottom - scene.height() * 0.24f, 0f, scene.bottom,
            intArrayOf(biome.grassLight, biome.grass, biome.grassDark),
            floatArrayOf(0f, 0.42f, 1f),
            Shader.TileMode.CLAMP
        )
        rect.set(scene.left, scene.bottom - scene.height() * 0.24f, scene.right, scene.bottom)
        canvas.drawRect(rect, fill)
        fill.shader = null
        // Textured grass ticks across the miniature meadow.
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeWidth = max(1f, scene.height() * 0.006f)
        for (g in 0 until 12) {
            val gx = scene.left + (g + 0.35f) * scene.width() / 12f
            val gy = scene.bottom - scene.height() * (0.13f + (g % 3) * 0.025f)
            val sway = sin(time * 2.1f + g * 1.3f) * scene.height() * 0.012f
            stroke.color = withAlpha(biome.grassDark, 150)
            canvas.drawLine(gx, gy, gx + sway, gy - scene.height() * 0.08f, stroke)
        }
        // A tiny car racing across the postcard road keeps every biome tile alive.
        val travel = ((time * 0.32f + biome.seedOffset * 0.07f) % 1.6f) - 0.3f
        val carX = scene.left + scene.width() * travel
        val carY = scene.bottom - scene.height() * 0.17f - sunPulse * scene.height() * 0.008f
        fill.color = 0x66000000
        canvas.drawOval(
            carX - scene.width() * 0.10f, carY - scene.height() * 0.005f,
            carX + scene.width() * 0.10f, carY + scene.height() * 0.050f, fill
        )
        fill.color = biome.soilLow
        canvas.drawRoundRect(
            carX - scene.width() * 0.085f, carY - scene.height() * 0.075f,
            carX + scene.width() * 0.085f, carY + scene.height() * 0.005f,
            scene.height() * 0.03f, scene.height() * 0.03f, fill
        )
        fill.color = 0xFF16202A.toInt()
        rect.set(carX - scene.width() * 0.060f, carY - scene.height() * 0.010f, carX - scene.width() * 0.025f, carY + scene.height() * 0.045f)
        canvas.drawOval(rect, fill)
        rect.set(carX + scene.width() * 0.025f, carY - scene.height() * 0.010f, carX + scene.width() * 0.060f, carY + scene.height() * 0.045f)
        canvas.drawOval(rect, fill)
        if (selected) {
            val sweep = ((time * 0.45f) % 1.4f - 0.2f)
            fill.color = 0x2EFFFFFF
            canvas.drawCircle(scene.left + scene.width() * sweep, scene.top + scene.height() * 0.3f, scene.height() * 0.24f, fill)
        }
        canvas.restore()

        val textRight = scene.left - r.height() * 0.14f
        val textLeft = r.left + pad * 0.9f
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = r.height() * 0.29f
        textBold.color = if (unlocked) CREAM else 0x88FFFFFF.toInt()
        fitFa(textBold, biome.label, textRight - textLeft, textBold.textSize, r.height() * 0.19f)
        canvas.drawText(Fa.text(biome.label), textRight, r.top + r.height() * 0.42f, textBold)

        text.textAlign = Paint.Align.RIGHT
        text.textSize = r.height() * 0.19f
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
            fitFa(text, status, textRight - textLeft, text.textSize, r.height() * 0.14f)
            canvas.drawText(Fa.text(status), textRight, r.top + r.height() * 0.76f, text)
        } else {
            text.color = 0x99B9C6D2.toInt()
            val locked = Loc.pick(
                "قفل تا ${Fa.number(biome.unlockDistance.toInt())} متر",
                "Locked until ${Fa.number(biome.unlockDistance.toInt())} m"
            )
            fitFa(text, locked, textRight - textLeft, text.textSize, r.height() * 0.14f)
            canvas.drawText(Fa.text(locked), textRight, r.top + r.height() * 0.76f, text)
            fill.color = 0x66000000
            canvas.drawRoundRect(r, height * 0.022f, height * 0.022f, fill)
        }
        if (selected) {
            val pulse = 0.5f + 0.5f * sin(time * 2.7f)
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = max(2f, height * 0.0032f)
            stroke.color = Color.argb((170 + 60 * pulse).toInt(), 255, 200, 87)
            canvas.drawRoundRect(r, height * 0.022f, height * 0.022f, stroke)
        }
    }

    private fun drawGarageBackdrop(
        canvas: Canvas,
        data: MenuData,
        width: Float,
        height: Float,
        time: Float
    ) {
        // Deep workshop showroom wall with a cold top and warm floor bounce.
        fill.shader = LinearGradient(
            0f, 0f, 0f, height,
            intArrayOf(0xFF0A131C.toInt(), 0xFF16252F.toInt(), 0xFF0B141C.toInt(), 0xFF050A0E.toInt()),
            floatArrayOf(0f, 0.42f, 0.68f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width, height, fill)
        fill.shader = null

        // Corrugated steel wall panels with alternating light/shadow ribs.
        val panelStep = width / 22f
        var px = 0f
        var idx = 0
        while (px <= width) {
            fill.color = if (idx % 2 == 0) 0x0EFFFFFF else 0x12000000
            canvas.drawRect(px, height * 0.06f, px + panelStep * 0.5f, height * 0.66f, fill)
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = max(1f, height * 0.0014f)
            stroke.color = 0x16FFFFFF
            canvas.drawLine(px, height * 0.06f, px, height * 0.66f, stroke)
            px += panelStep
            idx++
        }
        // Horizontal girts and rivet rows.
        stroke.strokeWidth = max(1f, height * 0.0016f)
        stroke.color = 0x12000000
        for (g in 1..3) {
            val gy = height * (0.14f + g * 0.13f)
            canvas.drawLine(0f, gy, width, gy, stroke)
        }
        fill.color = 0x1AFFFFFF
        var rx = height * 0.02f
        while (rx < width) {
            canvas.drawCircle(rx, height * 0.14f, height * 0.0022f, fill)
            rx += height * 0.045f
        }

        // Wall wear: vertical water/rust streaks, scuffed panels and panel seams.
        fill.shader = null
        for (i in 0 until 26) {
            val h1 = hash01(i * 3.11f + 4.2f)
            val h2 = hash01(i * 6.73f + 1.8f)
            val sx = h1 * width
            val topY = height * (0.07f + h2 * 0.08f)
            val len = height * (0.10f + h1 * 0.36f)
            fill.color = if (i % 3 == 0) 0x10FFB870 else 0x16000000
            canvas.drawRect(sx, topY, sx + height * (0.002f + h2 * 0.005f), topY + len, fill)
        }
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(1f, height * 0.0012f)
        stroke.color = 0x18000000
        for (g in 0..2) {
            val gy = height * (0.22f + g * 0.17f)
            var sx = 0f
            var k = 0
            while (sx < width) {
                val seg = height * (0.14f + hash01(k * 4.1f + g * 7.3f) * 0.22f)
                canvas.drawLine(sx, gy + (hash01(k * 2.7f + g) - 0.5f) * height * 0.006f, sx + seg, gy, stroke)
                sx += seg + height * 0.03f
                k++
            }
        }

        // Ceiling trusses and hanging work lamps.
        stroke.strokeWidth = max(2f, height * 0.004f)
        stroke.color = 0xAA050B10.toInt()
        canvas.drawLine(0f, height * 0.06f, width, height * 0.06f, stroke)
        for (i in -3..3) {
            canvas.drawLine(width * 0.5f + i * width * 0.09f, 0f, width * 0.5f + i * width * 0.14f, height * 0.10f, stroke)
        }
        for (lamp in 0..2) {
            val lx = width * (0.24f + lamp * 0.26f)
            val ly = height * (0.082f + (lamp % 2) * 0.018f)
            stroke.strokeWidth = max(1.5f, height * 0.002f)
            stroke.color = 0xFF0A1016.toInt()
            canvas.drawLine(lx, height * 0.06f, lx, ly, stroke)
            fill.color = 0xFF1A232C.toInt()
            rect.set(lx - height * 0.032f, ly, lx + height * 0.032f, ly + height * 0.020f)
            canvas.drawRoundRect(rect, height * 0.008f, height * 0.008f, fill)
            val glow = RadialGradient(
                lx, ly + height * 0.03f, height * 0.22f,
                intArrayOf(0x66FFE4B0, 0x22FFD590, 0x00000000),
                floatArrayOf(0f, 0.42f, 1f),
                Shader.TileMode.CLAMP
            )
            fill.shader = glow
            canvas.drawCircle(lx, ly + height * 0.03f, height * 0.22f, fill)
            fill.shader = null
            fill.color = 0xFFFFF0C8.toInt()
            rect.set(lx - height * 0.022f, ly + height * 0.004f, lx + height * 0.022f, ly + height * 0.016f)
            canvas.drawRoundRect(rect, height * 0.005f, height * 0.005f, fill)
        }

        // Workshop windows with dusk sky and ridge silhouettes; warm light spills in.
        for (win in 0..1) {
            val wl = width * (0.075f + win * 0.14f)
            val wr = wl + width * 0.115f
            val wt = height * 0.16f
            val wb = height * 0.42f
            fill.shader = LinearGradient(
                0f, wt, 0f, wb,
                intArrayOf(0xFF223B55.toInt(), 0xFF6E7F86.toInt(), 0xFFE8B57A.toInt()),
                null,
                Shader.TileMode.CLAMP
            )
            rect.set(wl, wt, wr, wb)
            canvas.drawRoundRect(rect, height * 0.010f, height * 0.010f, fill)
            fill.shader = null
            // Distant ridge inside the window.
            tempPath.reset()
            tempPath.moveTo(wl, wb)
            tempPath.lineTo(wl + (wr - wl) * 0.25f, wb - height * 0.075f)
            tempPath.lineTo(wl + (wr - wl) * 0.55f, wb - height * 0.030f)
            tempPath.lineTo(wl + (wr - wl) * 0.80f, wb - height * 0.085f)
            tempPath.lineTo(wr, wb - height * 0.040f)
            tempPath.lineTo(wr, wb)
            tempPath.close()
            fill.color = 0xCC314559.toInt()
            canvas.drawPath(tempPath, fill)
            // Mullions.
            stroke.strokeWidth = max(2f, height * 0.0045f)
            stroke.color = 0xFF0B1118.toInt()
            canvas.drawRect(wl, wt, wr, wb, stroke)
            val midX = (wl + wr) / 2f
            canvas.drawLine(midX, wt, midX, wb, stroke)
            canvas.drawLine(wl, (wt + wb) / 2f, wr, (wt + wb) / 2f, stroke)
            // Volumetric light shaft angling to the floor.
            val sway = sin(time * 0.35f + win) * width * 0.008f
            tempPath.reset()
            tempPath.moveTo(wl + width * 0.01f, wb)
            tempPath.lineTo(wr, wb)
            tempPath.lineTo(wr + width * 0.16f + sway, height * 0.78f)
            tempPath.lineTo(wl + width * 0.07f + sway, height * 0.78f)
            tempPath.close()
            fill.shader = LinearGradient(
                0f, wb, 0f, height * 0.78f,
                intArrayOf(0x26FFE0A8, 0x14FFD794, 0x00FFD794),
                null,
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(tempPath, fill)
            fill.shader = null
        }

        // Tool wall / tyre rack on the far right, behind the upgrade column.
        val rackLeft = width * 0.86f
        val rackRight = width * 0.985f
        fill.color = 0xCC0A1219.toInt()
        rect.set(rackLeft, height * 0.16f, rackRight, height * 0.60f)
        canvas.drawRoundRect(rect, height * 0.012f, height * 0.012f, fill)
        stroke.strokeWidth = max(1.2f, height * 0.0016f)
        stroke.color = 0x22FFFFFF
        for (row in 0..6) {
            val gy = height * (0.18f + row * 0.06f)
            canvas.drawLine(rackLeft + height * 0.01f, gy, rackRight - height * 0.01f, gy, stroke)
        }
        // Stacked tyres silhouette.
        for (t in 0..2) {
            val ty = height * (0.50f - t * 0.055f)
            fill.color = 0xFF161C23.toInt()
            rect.set(rackLeft + height * 0.025f, ty, rackRight - height * 0.025f, ty + height * 0.050f)
            canvas.drawRoundRect(rect, height * 0.020f, height * 0.020f, fill)
            stroke.strokeWidth = max(1.4f, height * 0.002f)
            stroke.color = 0x33FFFFFF
            for (r in 0..4) {
                val lx = rackLeft + height * (0.035f + r * 0.016f)
                canvas.drawLine(lx, ty + height * 0.006f, lx + height * 0.008f, ty + height * 0.044f, stroke)
            }
        }
        // Pegboard tools (wrenches) above the tyres.
        stroke.strokeWidth = max(2f, height * 0.0032f)
        stroke.color = 0xFF9AA6B2.toInt()
        for (tool in 0..3) {
            val tx = rackLeft + height * (0.035f + tool * 0.028f)
            val ty = height * (0.23f + (tool % 2) * 0.035f)
            canvas.drawLine(tx, ty, tx + height * 0.008f, ty + height * 0.085f, stroke)
            canvas.drawCircle(tx, ty, height * 0.010f, stroke)
        }

        // Polished epoxy floor with perspective seams and reflections.
        val floorTop = height * 0.64f
        fill.shader = LinearGradient(
            0f, floorTop, 0f, height,
            intArrayOf(0xFF1B2B36.toInt(), 0xFF101B24.toInt(), 0xFF060C11.toInt()),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, floorTop, width, height, fill)
        fill.shader = null
        // Warm window reflections streaking across the floor.
        for (win in 0..1) {
            val x = width * (0.10f + win * 0.14f)
            fill.shader = LinearGradient(
                x, floorTop, x + width * 0.10f, height,
                intArrayOf(0x1FFFDFA6, 0x0AFFD28A, 0x00FFD28A),
                null,
                Shader.TileMode.CLAMP
            )
            tempPath.reset()
            tempPath.moveTo(x, floorTop)
            tempPath.lineTo(x + width * 0.10f, floorTop)
            tempPath.lineTo(x + width * 0.19f, height)
            tempPath.lineTo(x + width * 0.02f, height)
            tempPath.close()
            canvas.drawPath(tempPath, fill)
            fill.shader = null
        }
        stroke.strokeWidth = max(1f, height * 0.0016f)
        stroke.color = withAlpha(data.profile.bodyLight, 0x30)
        canvas.drawLine(0f, floorTop, width, floorTop, stroke)
        for (i in -6..6) {
            val tx = width * 0.58f + i * width * 0.14f
            stroke.strokeWidth = max(1f, height * 0.0012f)
            stroke.color = 0x10FFFFFF
            canvas.drawLine(width * 0.58f + i * width * 0.030f, floorTop, tx, height, stroke)
        }
        // Concrete floor wear: speckled aggregate, scuffs, hairline cracks and
        // old oil stains so the epoxy slab reads as a real workshop floor.
        val floorH = height - floorTop
        if (floorH > 1f) {
            fill.shader = null
            for (i in 0 until 180) {
                val h1 = hash01(i * 3.71f + 2.2f)
                val h2 = hash01(i * 7.13f + 5.4f)
                val h3 = hash01(i * 1.93f + 8.6f)
                val sx = h1 * width
                val sy = floorTop + (h2 * h2) * floorH
                val a = (h2 * 0.55f + 0.45f)
                val px = height * (0.0012f + h3 * 0.0028f) * a
                fill.color = if (i % 3 == 0) 0x16FFFFFF else 0x22000000
                canvas.drawOval(sx - px * 2.4f, sy - px * 0.7f, sx + px * 2.4f, sy + px * 0.7f, fill)
            }
            stroke.style = Paint.Style.STROKE
            stroke.strokeCap = Paint.Cap.ROUND
            for (i in 0 until 9) {
                val h1 = hash01(i * 5.17f + 1.4f)
                val h2 = hash01(i * 2.63f + 9.2f)
                val x0 = width * (0.02f + h1 * 0.92f)
                val y0 = floorTop + floorH * (0.15f + h2 * 0.75f)
                stroke.strokeWidth = max(1f, height * 0.0012f)
                stroke.color = 0x22000000
                tempPath.reset()
                tempPath.moveTo(x0, y0)
                tempPath.lineTo(x0 + width * 0.018f * (h2 - 0.5f), y0 + floorH * 0.10f)
                tempPath.lineTo(x0 + width * 0.034f * (h1 - 0.5f), y0 + floorH * 0.24f)
                canvas.drawPath(tempPath, stroke)
            }
            // Oil drip stains under the turntable area.
            for (i in 0 until 4) {
                val h1 = hash01(i * 4.43f + 6.1f)
                val h2 = hash01(i * 8.91f + 3.7f)
                val ox = width * (0.50f + h1 * 0.16f)
                val oy = floorTop + floorH * (0.28f + h2 * 0.50f)
                fill.shader = RadialGradient(
                    ox, oy, height * (0.022f + h1 * 0.020f),
                    intArrayOf(0x44000000, 0x1E000000, 0x00000000),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.save()
                canvas.translate(ox, oy)
                canvas.scale(1f, 0.32f)
                canvas.drawCircle(0f, 0f, height * (0.022f + h1 * 0.020f), fill)
                canvas.restore()
                fill.shader = null
            }
            // Painted safety line near the bay edge.
            stroke.strokeWidth = max(2f, height * 0.0024f)
            stroke.color = 0x33FFC857
            canvas.drawLine(width * 0.36f, floorTop + floorH * 0.22f, width * 0.80f, floorTop + floorH * 0.22f, stroke)
        }

        // Floor sheen pools under the three ceiling lamps.
        for (lamp in 0..2) {
            val lx = width * (0.24f + lamp * 0.26f)
            fill.shader = RadialGradient(
                lx, height * 0.76f, height * 0.22f,
                intArrayOf(0x1AFFE4B0, 0x08FFD590, 0x00000000),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.save()
            canvas.translate(lx, height * 0.76f)
            canvas.scale(1f, 0.30f)
            canvas.drawCircle(0f, 0f, height * 0.22f, fill)
            canvas.restore()
            fill.shader = null
        }
        fill.color = withAlpha(data.profile.body, 0x18)
        rect.set(width * 0.32f, floorTop, width * 0.82f, height)
        canvas.drawRect(rect, fill)
    }

    // ---------------------------------------------------------------- garage

    private fun drawGarage(
        canvas: Canvas,
        data: MenuData,
        layout: MenuLayout,
        width: Float,
        height: Float,
        time: Float
    ) {
        val margin = height * 0.026f
        val upgrades = layout.garageUpgrades
        val stageLeft = upgrades[0].right + height * 0.025f
        val stageRight = width - margin
        val stageTop = height * 0.140f
        val stageBottom = layout.garageCards[0].top - height * 0.018f
        val stageCx = (stageLeft + stageRight) / 2f - height * 0.055f
        val platformY = stageBottom - height * 0.042f
        val scale = min((stageBottom - stageTop) * 0.72f, (stageRight - stageLeft) * 0.41f)
        val profile = data.profile

        // Floating showroom dust specks in the light cone.
        val speckCount = (10 * data.quality.particleScale).toInt().coerceIn(4, 14)
        fill.shader = null
        for (i in 0 until speckCount) {
            val seed = hash01(i * 5.7f + 2.4f)
            val seed2 = hash01(i * 3.1f + 7.9f)
            val sy = stageTop + ((seed2 + time * 0.012f * (0.5f + seed)) % 1f) * (platformY - stageTop)
            val sx = stageCx + (seed - 0.5f) * scale * 2.3f + sin(time * 0.6f + i) * scale * 0.08f
            fill.color = Color.argb((20f + seed * 34f).toInt(), 255, 236, 190)
            canvas.drawCircle(sx, sy, height * (0.0025f + seed * 0.0035f), fill)
        }

        // Floor spotlight and glass vitrine behind the car.
        val pool = RadialGradient(
            stageCx, platformY, scale * 1.55f,
            intArrayOf(withAlpha(profile.bodyLight, 0x55), withAlpha(profile.body, 0x22), 0x00000000),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        fill.shader = pool
        canvas.save()
        canvas.translate(stageCx, platformY)
        canvas.scale(1f, 0.34f)
        canvas.drawCircle(0f, 0f, scale * 1.55f, fill)
        canvas.restore()
        fill.shader = null

        // Rotating turntable rings: dashed arcs sweep around the wheels.
        val ringW = scale * 2.15f
        val ringH = scale * 0.50f
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeWidth = max(2f, height * 0.003f)
        stroke.color = withAlpha(profile.bodyLight, 0x55)
        rect.set(stageCx - ringW / 2f, platformY - ringH / 2f, stageCx + ringW / 2f, platformY + ringH / 2f)
        canvas.drawOval(rect, stroke)
        stroke.strokeWidth = max(3f, height * 0.005f)
        stroke.color = withAlpha(GOLD, 0xCC)
        for (i in 0 until 4) {
            val sweep = (time * 34f + i * 90f) % 360f
            canvas.drawArc(rect, sweep, 34f, false, stroke)
        }
        stroke.strokeWidth = max(1.5f, height * 0.002f)
        stroke.color = withAlpha(GOLD, 0x44)
        val innerW = scale * 1.70f
        val innerH = scale * 0.38f
        rect.set(stageCx - innerW / 2f, platformY - innerH / 2f, stageCx + innerW / 2f, platformY + innerH / 2f)
        canvas.drawOval(rect, stroke)

        // Soft floor shadow under the chassis.
        fill.color = 0x77000000
        rect.set(stageCx - scale * 0.95f, platformY - scale * 0.05f, stageCx + scale * 0.95f, platformY + scale * 0.20f)
        canvas.drawOval(rect, fill)

        // Turntable spin: slow horizontal yaw sweep with a gentle showroom lean.
        val turn = cos(time * 0.50f)
        val yawScale = 0.56f + 0.44f * abs(turn)
        val bob = sin(time * 1.6f) * height * 0.0025f
        previewCar.wheelSpinRear = time * 1.8f
        previewCar.wheelSpinFront = time * 1.8f
        canvas.save()
        canvas.translate(stageCx, platformY + bob)
        canvas.rotate(sin(time * 0.9f) * 1.2f)
        canvas.scale(scale * yawScale, scale)
        carArtist.draw(
            canvas,
            previewCar,
            previewTerrain,
            profile,
            showShadow = true,
            detail = maxOf(1.15f, data.quality.detailScale),
            time = time,
            tuning = data.tuning,
            cosmetics = data.cosmetics,
            driver = data.driverCosmetics
        )
        canvas.restore()

        // Installed-upgrade callout badges floating beside the stage: each pip
        // matches the real physical tuning passed to the car renderer.
        val badgeR = height * 0.030f
        val badgeGap = height * 0.090f
        for (part in UpgradePart.values()) {
            val level = data.tuning.level(part)
            val accent = upgradeAccent(part)
            val bx = stageLeft + height * 0.055f + part.ordinal * badgeGap
            val by = stageTop + height * 0.040f
            fill.shader = null
            fill.color = withAlpha(accent, 0x2E)
            canvas.drawCircle(bx, by, badgeR, fill)
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = max(1.4f, height * 0.0018f)
            stroke.color = withAlpha(accent, 0xAA)
            canvas.drawCircle(bx, by, badgeR, stroke)
            drawUpgradeGlyph(canvas, part, bx, by, badgeR * 0.52f, accent, height)
            // Level pips in a tiny arc below each badge.
            for (l in 0 until part.maxLevel) {
                val px = bx + (l - (part.maxLevel - 1) * 0.5f) * height * 0.0135f
                fill.color = if (l < level) accent else 0x33FFFFFF
                canvas.drawCircle(px, by + badgeR + height * 0.014f, height * 0.0042f, fill)
            }
        }

        // Moving specular glide across the paintwork.
        val glide = ((time * 0.28f) % 1.6f - 0.3f)
        fill.shader = LinearGradient(
            stageCx - scale + glide * scale * 2f, stageTop,
            stageCx - scale + glide * scale * 2f + scale * 0.35f, platformY,
            intArrayOf(0x00FFFFFF, 0x1CFFFFFF, 0x00FFFFFF),
            null,
            Shader.TileMode.CLAMP
        )
        rect.set(stageCx - scale * 1.05f, platformY - scale * 1.05f, stageCx + scale * 1.15f, platformY)
        canvas.save()
        canvas.clipRect(rect)
        canvas.drawRect(rect, fill)
        canvas.restore()
        fill.shader = null

        // Selected car plate + live stat bars in the top-right corner of the stage.
        val plateW = min(height * 0.360f, (stageRight - stageLeft) * 0.34f)
        val plateH = height * 0.150f
        val plate = RectF(stageRight - plateW, stageTop, stageRight, stageTop + plateH)
        drawGlass(canvas, plate, height * 0.020f, profile.bodyLight, height)
        val padP = height * 0.016f
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = plateH * 0.26f
        textBold.color = CREAM
        fitFa(textBold, profile.label, plate.width() - padP * 2f, textBold.textSize, plateH * 0.17f)
        canvas.drawText(Fa.text(profile.label), plate.right - padP, plate.top + plateH * 0.30f, textBold)
        val drivetrain = Loc.pick(
            "${profile.drivetrain.label} • ${profile.tireType.label}",
            "${profile.drivetrain.label} • ${profile.tireType.label}"
        )
        text.textAlign = Paint.Align.RIGHT
        text.textSize = plateH * 0.155f
        text.color = 0x99CFE4F1.toInt()
        fitFa(text, drivetrain, plate.width() - padP * 2f, text.textSize, plateH * 0.11f)
        canvas.drawText(Fa.text(drivetrain), plate.right - padP, plate.top + plateH * 0.52f, text)
        val barRight = plate.right - padP
        val barLeft = plate.left + padP
        val engineFraction = (profile.engineScale * data.tuning.engineScale / 1.30f).coerceIn(0.05f, 1f)
        val gripFraction = (profile.gripScale * data.tuning.gripScale / 1.18f).coerceIn(0.05f, 1f)
        drawStatRow(canvas, Loc.pick("قدرت", "Power"), engineFraction, barLeft, plate.top + plateH * 0.66f, barRight - barLeft, height * 0.008f, profile.bodyLight, height)
        drawStatRow(canvas, Loc.pick("چسبندگی", "Grip"), gripFraction, barLeft, plate.top + plateH * 0.88f, barRight - barLeft, height * 0.008f, 0xFF2AA198.toInt(), height)

        // Four visible upgrade lines on the left; tap anywhere on a row to buy.
        for (i in upgrades.indices) {
            val part = UpgradePart.values()[i]
            drawUpgradeRow(canvas, upgrades[i], part, data, height, time)
        }

        // Five compact car selector chips above the play button.
        for (i in PROFILES.indices) {
            drawCarChip(
                canvas,
                layout.garageCards[i],
                PROFILES[i],
                selected = PROFILES[i] == profile,
                owned = data.ownedCarIds.contains(PROFILES[i].id),
                coins = data.coins,
                height = height,
                time = time
            )
        }
    }

    private fun drawUpgradeRow(
        canvas: Canvas,
        r: RectF,
        part: UpgradePart,
        data: MenuData,
        height: Float,
        time: Float
    ) {
        val level = data.tuning.level(part)
        val maxLevel = part.maxLevel
        val maxed = level >= maxLevel
        val cost = part.costFor(level)
        val affordable = !maxed && data.coins >= cost
        val accent = upgradeAccent(part)

        drawGlass(canvas, r, height * 0.020f, if (maxed) MINT else accent, height)
        if (affordable) {
            val pulse = 0.5f + 0.5f * sin(time * 3.4f + part.ordinal)
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = max(1.5f, height * 0.0022f)
            stroke.color = withAlpha(GOLD, (90 + pulse * 90).toInt())
            canvas.drawRoundRect(r, height * 0.020f, height * 0.020f, stroke)
        }

        val pad = height * 0.014f
        // Icon bubble on the right edge.
        val iconR = r.height() * 0.27f
        val iconCx = r.right - pad - iconR
        val iconCy = r.centerY() - r.height() * 0.10f
        fill.color = withAlpha(accent, 0x33)
        canvas.drawCircle(iconCx, iconCy, iconR, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(1.5f, height * 0.002f)
        stroke.color = withAlpha(accent, 0xAA)
        canvas.drawCircle(iconCx, iconCy, iconR, stroke)
        drawUpgradeGlyph(canvas, part, iconCx, iconCy, iconR * 0.52f, accent, height)

        // Label and level pips to the left of the icon.
        val textRight = iconCx - iconR - height * 0.012f
        val label = Loc.pick(part.label, part.labelEn())
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = r.height() * 0.245f
        textBold.color = CREAM
        fitFa(textBold, label, textRight - r.left - height * 0.060f, textBold.textSize, r.height() * 0.16f)
        canvas.drawText(Fa.text(label), textRight, r.top + r.height() * 0.40f, textBold)

        // Level pips, right-to-left under the label.
        val pipR = height * 0.0062f
        val pipGap = height * 0.019f
        for (i in 0 until maxLevel) {
            val cx = textRight - pipR - i * pipGap
            fill.color = if (i < level) accent else 0x44FFFFFF
            canvas.drawCircle(cx, r.top + r.height() * 0.67f, pipR, fill)
            if (i < level) {
                fill.color = 0x66FFFFFF
                canvas.drawCircle(cx - pipR * 0.3f, r.top + r.height() * 0.67f - pipR * 0.3f, pipR * 0.34f, fill)
            }
        }

        // Cost / state pill on the left.
        val pillW = min(r.width() * 0.34f, height * 0.180f)
        val pillH = r.height() * 0.42f
        rect.set(r.left + height * 0.012f, r.centerY() - pillH / 2f, r.left + height * 0.012f + pillW, r.centerY() + pillH / 2f)
        fill.color = when {
            maxed -> 0x262BFFB3
            affordable -> 0x33FFC857
            else -> 0x14FFFFFF
        }
        canvas.drawRoundRect(rect, pillH * 0.5f, pillH * 0.5f, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(1.2f, height * 0.0018f)
        stroke.color = when {
            maxed -> 0x662BFFB3
            affordable -> 0x88FFC857.toInt()
            else -> 0x22FFFFFF
        }
        canvas.drawRoundRect(rect, pillH * 0.5f, pillH * 0.5f, stroke)

        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = pillH * 0.44f
        val pillText = when {
            maxed -> Loc.pick("فول", "MAX")
            else -> "+${Fa.number(cost)}"
        }
        textBold.color = when {
            maxed -> MINT
            affordable -> GOLD
            else -> 0x88CFE4F1.toInt()
        }
        fitText(textBold, Fa.text(pillText), pillW - height * 0.010f, textBold.textSize, pillH * 0.30f)
        canvas.drawText(Fa.text(pillText), rect.centerX(), rect.centerY() + pillH * 0.16f, textBold)
    }

    private fun upgradeAccent(part: UpgradePart): Int = when (part) {
        UpgradePart.ENGINE -> CORAL
        UpgradePart.GEARBOX -> 0xFF9BE7FF.toInt()
        UpgradePart.TIRES -> 0xFF2AA198.toInt()
        UpgradePart.SUSPENSION -> GOLD
        UpgradePart.AERO -> 0xFFB388FF.toInt()
        UpgradePart.FUEL -> MINT
    }

    // ----------------------------------------------------------------- editor

    private fun drawEditor(
        canvas: Canvas,
        data: MenuData,
        layout: MenuLayout,
        width: Float,
        height: Float,
        time: Float
    ) {
        val margin = height * 0.026f
        val track = data.editorTrack ?: CustomTrack.defaultTrack(data.biome)
        val preview = RectF(margin, height * 0.135f, width - margin, height * 0.565f)
        drawGlass(canvas, preview, height * 0.022f, 0xFF9BE7FF.toInt(), height)
        val biome = track.biome
        fill.shader = LinearGradient(
            0f, preview.top, 0f, preview.bottom,
            intArrayOf(biome.skyTop, biome.skyMid, biome.skyLow),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.save()
        clipRect.set(preview)
        tempPath.reset()
        tempPath.addRoundRect(preview, height * 0.022f, height * 0.022f, Path.Direction.CW)
        canvas.clipPath(tempPath)
        canvas.drawRect(preview, fill)
        fill.shader = null
        // Distant ridge silhouette.
        tempPath.reset()
        tempPath.moveTo(preview.left, preview.bottom)
        for (i in 0..12) {
            val fx = preview.left + preview.width() * i / 12f
            val fy = preview.top + preview.height() * (0.42f + 0.10f * sin(i * 1.7f + time * 0.2f))
            tempPath.lineTo(fx, fy)
        }
        tempPath.lineTo(preview.right, preview.bottom)
        tempPath.close()
        fill.color = biome.ridgeFar
        canvas.drawPath(tempPath, fill)
        // Track elevation profile + coins.
        val maxX = track.points.lastOrNull()?.x ?: 100f
        val minH = minOf(-6f, track.points.minOfOrNull { it.height } ?: 0f)
        val maxH = maxOf(6f, track.points.maxOfOrNull { it.height } ?: 0f)
        fun sx(x: Float) = preview.left + preview.width() * ((x - track.points.first().x) / (maxX - track.points.first().x).coerceAtLeast(1f)).coerceIn(0f, 1f)
        fun sy(h: Float) = preview.bottom - preview.height() * 0.12f - preview.height() * 0.70f * ((h - minH) / (maxH - minH).coerceAtLeast(1f))
        tempPath.reset()
        track.points.forEachIndexed { i, p ->
            val x = sx(p.x)
            val y = sy(p.height)
            if (i == 0) tempPath.moveTo(x, y) else tempPath.lineTo(x, y)
        }
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeJoin = Paint.Join.ROUND
        stroke.strokeWidth = max(4f, height * 0.010f)
        stroke.color = biome.grassDark
        canvas.drawPath(tempPath, stroke)
        stroke.strokeWidth = max(2f, height * 0.005f)
        stroke.color = biome.grassLight
        canvas.drawPath(tempPath, stroke)
        for (p in track.points) {
            fill.color = 0x44FFC857
            canvas.drawCircle(sx(p.x), sy(p.height), height * 0.016f, fill)
            fill.color = GOLD
            canvas.drawCircle(sx(p.x), sy(p.height), height * 0.009f, fill)
        }
        for (c in track.coins) {
            val cy = sy(track.elevationAt(c)) - height * 0.035f
            fill.color = 0x55FFD54F
            canvas.drawCircle(sx(c), cy, height * 0.013f, fill)
            fill.color = 0xFFFFD54F.toInt()
            canvas.drawCircle(sx(c), cy, height * 0.007f, fill)
        }
        canvas.restore()
        // Preview header.
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = height * 0.032f
        textBold.color = CREAM
        canvas.drawText(
            Fa.text(Loc.pick("ادیتور مسیر", "Track editor")),
            preview.right - height * 0.022f,
            preview.top + height * 0.045f,
            textBold
        )
        text.textAlign = Paint.Align.RIGHT
        text.textSize = height * 0.020f
        text.color = 0xCCCFE4F1.toInt()
        val info = Loc.pick(
            "${Fa.number(track.points.size)} نقطه • طول ${Fa.number(track.length.toInt())} متر • ${Loc.translate(biome.label)}",
            "${Fa.number(track.points.size)} points • ${Fa.number(track.length.toInt())} m • ${Loc.translate(biome.label)}"
        )
        canvas.drawText(Fa.text(info), preview.right - height * 0.022f, preview.top + height * 0.075f, text)
        val code = data.editorCode ?: TrackCodec.encode(track)
        text.textAlign = Paint.Align.LEFT
        text.textSize = height * 0.017f
        text.color = 0x88CFE4F1.toInt()
        canvas.drawText(code.take(52), preview.left + height * 0.022f, preview.bottom - height * 0.018f, text)

        val labels = arrayOf(
            "افزودن قطعه",
            "بالا بردن",
            "پایین آوردن",
            "محیط: " + Loc.translate(biome.label),
            "تست رانندگی",
            "ذخیره / اشتراک"
        )
        layout.editorButtons.forEachIndexed { i, r ->
            val accent = when (i) {
                0 -> MINT
                1 -> 0xFF9BE7FF.toInt()
                2 -> CORAL
                3 -> GOLD
                4 -> 0xFF7CFFB2.toInt()
                else -> 0xFFFFD180.toInt()
            }
            drawGlass(canvas, r, height * 0.016f, accent, height)
            textBold.textAlign = Paint.Align.CENTER
            textBold.textSize = r.height() * 0.32f
            textBold.color = CREAM
            fitFa(textBold, labels[i], r.width() - height * 0.014f, textBold.textSize, r.height() * 0.20f)
            canvas.drawText(Fa.text(Loc.pick(labels[i], EN_EDITOR[i])), r.centerX(), r.centerY() + r.height() * 0.12f, textBold)
        }
    }

    private val EN_EDITOR = arrayOf("Add segment", "Raise", "Lower", "Biome", "Test drive", "Save / share")

    // --------------------------------------------------------------- customize

    private fun drawCustomize(
        canvas: Canvas,
        data: MenuData,
        layout: MenuLayout,
        width: Float,
        height: Float,
        time: Float
    ) {
        val margin = height * 0.026f
        val panelRight = width - margin
        val panelTop = height * 0.132f
        val panelBottom = layout.start.top - height * 0.018f
        drawGlass(canvas, RectF(margin, panelTop, panelRight, panelBottom), height * 0.022f, GOLD, height)
        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = height * 0.028f
        textBold.color = CREAM
        canvas.drawText(
            Fa.text(Loc.pick("تزیین ماشین و راننده", "Car & driver styling")),
            panelRight - height * 0.020f,
            panelTop + height * 0.036f,
            textBold
        )
        val c = Cosmetics.normalized(data.cosmetics)
        val dr = Cosmetics.normalized(data.driverCosmetics)
        val labels = arrayOf("رنگ بدنه", "رنگ سقف", "رنگ لهجه", "طرح بدنه", "رینگ چرخ", "بار سقف", "کلاه راننده", "لباس راننده")
        val labelsEn = arrayOf("Body paint", "Roof colour", "Accent colour", "Body decal", "Wheel style", "Roof cargo", "Driver helmet", "Driver outfit")
        val values = arrayOf(
            if (c.paint == 0) "کارخانه" else "رنگ ${c.paint}",
            if (c.roof == 0) "کارخانه" else "رنگ ${c.roof}",
            if (c.accent == 0) "کارخانه" else "رنگ ${c.accent}",
            DecalStyle.values()[c.decal].label,
            WheelStyle.values()[c.wheel].label,
            RoofCargoStyle.values()[c.cargo].label,
            HelmetStyle.values()[dr.helmet].label,
            OutfitStyle.values()[dr.outfit].label
        )
        val valuesEn = arrayOf(
            if (c.paint == 0) "Factory" else "Colour ${c.paint}",
            if (c.roof == 0) "Factory" else "Colour ${c.roof}",
            if (c.accent == 0) "Factory" else "Colour ${c.accent}",
            DecalStyle.values()[c.decal].label,
            WheelStyle.values()[c.wheel].label,
            RoofCargoStyle.values()[c.cargo].label,
            HelmetStyle.values()[dr.helmet].label,
            OutfitStyle.values()[dr.outfit].label
        )
        val swatch = intArrayOf(
            if (c.paint == 0) data.profile.body else Cosmetics.PAINT_COLOURS[c.paint],
            if (c.roof == 0) data.profile.roof else Cosmetics.ROOF_COLOURS[c.roof],
            if (c.accent == 0) data.profile.accent else Cosmetics.ACCENT_COLOURS[c.accent],
            data.profile.bodyLight,
            if (c.wheel == 0) 0xFFE9DFC8.toInt() else 0xFFFFC857.toInt(),
            data.profile.luggage,
            data.profile.helmet,
            data.profile.bodyDark
        )
        layout.cosmeticButtons.forEachIndexed { i, r ->
            val pulse = 0.5f + 0.5f * sin(time * 2.6f + i)
            drawGlass(canvas, r, height * 0.018f, swatch[i], height)
            fill.color = withAlpha(swatch[i], 0x44)
            canvas.drawCircle(r.right - height * 0.055f, r.centerY(), height * 0.030f, fill)
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = max(1.5f, height * 0.002f)
            stroke.color = withAlpha(swatch[i], (150 + pulse * 80).toInt())
            canvas.drawCircle(r.right - height * 0.055f, r.centerY(), height * 0.030f, stroke)
            fill.color = swatch[i]
            canvas.drawCircle(r.right - height * 0.055f, r.centerY(), height * 0.018f, fill)
            textBold.textAlign = Paint.Align.RIGHT
            textBold.textSize = r.height() * 0.27f
            textBold.color = CREAM
            canvas.drawText(
                Fa.text(Loc.pick(labels[i], labelsEn[i])),
                r.right - height * 0.100f,
                r.top + r.height() * 0.40f,
                textBold
            )
            text.textAlign = Paint.Align.RIGHT
            text.textSize = r.height() * 0.23f
            text.color = 0xCCFFC857.toInt()
            canvas.drawText(
                Fa.text(Loc.pick(values[i], valuesEn[i])),
                r.right - height * 0.100f,
                r.top + r.height() * 0.74f,
                text
            )
        }
        text.textAlign = Paint.Align.CENTER
        text.textSize = height * 0.019f
        text.color = 0x88CFE4F1.toInt()
        canvas.drawText(
            Fa.text(Loc.pick("هر تغییر ۱۸ سکه (گزینه کارخانه رایگان)", "Each change costs 18 coins (factory option is free)")),
            width / 2f,
            panelBottom - height * 0.016f,
            text
        )
    }

    private fun drawUpgradeGlyph(
        canvas: Canvas,
        part: UpgradePart,
        cx: Float,
        cy: Float,
        s: Float,
        color: Int,
        height: Float
    ) {
        fill.color = color
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeWidth = max(1.6f, height * 0.0032f)
        stroke.color = color
        when (part) {
            UpgradePart.ENGINE -> {
                rect.set(cx - s, cy - s * 0.55f, cx + s * 0.55f, cy + s * 0.55f)
                canvas.drawRoundRect(rect, s * 0.22f, s * 0.22f, fill)
                canvas.drawRect(cx + s * 0.55f, cy - s * 0.22f, cx + s, cy + s * 0.22f, fill)
                for (i in 0 until 3) {
                    val x = cx - s * 0.65f + i * s * 0.45f
                    canvas.drawLine(x, cy - s * 0.55f, x, cy - s * 0.90f, stroke)
                }
            }
            UpgradePart.TIRES -> {
                stroke.strokeWidth = max(2.2f, height * 0.0042f)
                canvas.drawCircle(cx, cy, s * 0.88f, stroke)
                fill.color = INK
                canvas.drawCircle(cx, cy, s * 0.34f, fill)
                stroke.color = color
                for (i in 0 until 6) {
                    val a = i * (Math.PI / 3.0).toFloat()
                    canvas.drawLine(cx + cos(a) * s * 0.88f, cy + sin(a) * s * 0.88f, cx + cos(a) * s * 1.08f, cy + sin(a) * s * 1.08f, stroke)
                }
            }
            UpgradePart.SUSPENSION -> {
                tempPath.reset()
                tempPath.moveTo(cx - s * 0.9f, cy - s * 0.75f)
                tempPath.lineTo(cx - s * 0.2f, cy - s * 0.40f)
                tempPath.lineTo(cx - s * 0.9f, cy - s * 0.05f)
                tempPath.lineTo(cx - s * 0.2f, cy + s * 0.30f)
                tempPath.lineTo(cx - s * 0.9f, cy + s * 0.65f)
                canvas.drawPath(tempPath, stroke)
                canvas.drawLine(cx + s * 0.15f, cy - s * 0.85f, cx + s * 0.15f, cy + s * 0.85f, stroke)
                canvas.drawCircle(cx + s * 0.15f, cy, s * 0.32f, fill)
            }
            UpgradePart.GEARBOX -> {
                // H-pattern gear gate
                stroke.strokeWidth = max(1.8f, height * 0.0034f)
                canvas.drawLine(cx - s * 0.62f, cy - s * 0.72f, cx - s * 0.62f, cy + s * 0.72f, stroke)
                canvas.drawLine(cx, cy - s * 0.72f, cx, cy + s * 0.72f, stroke)
                canvas.drawLine(cx + s * 0.62f, cy - s * 0.72f, cx + s * 0.62f, cy + s * 0.72f, stroke)
                canvas.drawLine(cx - s * 0.62f, cy, cx + s * 0.62f, cy, stroke)
                fill.color = color
                for (gx in floatArrayOf(-0.62f, 0f, 0.62f)) {
                    canvas.drawCircle(cx + s * gx, cy - s * 0.72f, s * 0.20f, fill)
                    canvas.drawCircle(cx + s * gx, cy + s * 0.72f, s * 0.20f, fill)
                }
            }
            UpgradePart.AERO -> {
                // wind swept wing + airflow lines
                tempPath.reset()
                tempPath.moveTo(cx - s * 0.85f, cy - s * 0.20f)
                tempPath.lineTo(cx + s * 0.50f, cy - s * 0.55f)
                tempPath.lineTo(cx + s * 0.92f, cy - s * 0.38f)
                tempPath.lineTo(cx + s * 0.92f, cy - s * 0.05f)
                tempPath.lineTo(cx - s * 0.30f, cy + s * 0.15f)
                tempPath.close()
                canvas.drawPath(tempPath, fill)
                stroke.strokeWidth = max(1.5f, height * 0.0028f)
                canvas.drawLine(cx - s * 0.95f, cy + s * 0.45f, cx + s * 0.15f, cy + s * 0.45f, stroke)
                canvas.drawLine(cx - s * 0.70f, cy + s * 0.72f, cx + s * 0.40f, cy + s * 0.72f, stroke)
            }
            UpgradePart.FUEL -> {
                rect.set(cx - s * 0.72f, cy - s * 0.80f, cx + s * 0.72f, cy + s * 0.95f)
                canvas.drawRoundRect(rect, s * 0.24f, s * 0.24f, fill)
                canvas.drawRect(cx + s * 0.30f, cy - s * 1.10f, cx + s * 0.68f, cy - s * 0.78f, fill)
                stroke.color = INK
                stroke.strokeWidth = max(1.6f, height * 0.003f)
                rect.set(cx - s * 0.28f, cy - s * 0.20f, cx + s * 0.28f, cy + s * 0.34f)
                canvas.drawArc(rect, 0f, 180f, false, stroke)
                canvas.drawLine(cx - s * 0.28f, cy + s * 0.08f, cx - s * 0.28f, cy - s * 0.02f, stroke)
                canvas.drawLine(cx + s * 0.28f, cy + s * 0.08f, cx + s * 0.28f, cy - s * 0.02f, stroke)
            }
        }
    }

    private fun drawCarChip(
        canvas: Canvas,
        r: RectF,
        profile: CarProfile,
        selected: Boolean,
        owned: Boolean,
        coins: Int,
        height: Float,
        time: Float
    ) {
        drawGlass(
            canvas, r, height * 0.020f,
            if (selected) GOLD else if (owned) profile.bodyLight else 0x33FFFFFF,
            height
        )
        val pad = r.width() * 0.08f
        // Tiny side-view car badge.
        val carW = r.width() * 0.46f
        val carH = carW * 0.36f
        val carLeft = r.centerX() - carW / 2f
        val carTop = r.top + r.height() * 0.16f
        fill.color = withAlpha(profile.body, if (owned || selected) 0xFF else 0x88)
        tempPath.reset()
        tempPath.moveTo(carLeft, carTop + carH * 0.62f)
        tempPath.lineTo(carLeft + carW * 0.14f, carTop + carH * 0.10f)
        tempPath.lineTo(carLeft + carW * 0.78f, carTop + carH * 0.10f)
        tempPath.lineTo(carLeft + carW, carTop + carH * 0.62f)
        tempPath.close()
        canvas.drawPath(tempPath, fill)
        fill.color = withAlpha(profile.bodyLight, if (owned || selected) 0xCC else 0x66)
        rect.set(carLeft + carW * 0.22f, carTop + carH * 0.12f, carLeft + carW * 0.62f, carTop + carH * 0.44f)
        canvas.drawRoundRect(rect, carH * 0.10f, carH * 0.10f, fill)
        fill.color = 0xFF11181F.toInt()
        canvas.drawCircle(carLeft + carW * 0.24f, carTop + carH * 0.66f, carH * 0.20f, fill)
        canvas.drawCircle(carLeft + carW * 0.78f, carTop + carH * 0.66f, carH * 0.20f, fill)
        fill.color = profile.accent
        canvas.drawCircle(carLeft + carW * 0.24f, carTop + carH * 0.66f, carH * 0.09f, fill)
        canvas.drawCircle(carLeft + carW * 0.78f, carTop + carH * 0.66f, carH * 0.09f, fill)

        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = r.height() * 0.20f
        textBold.color = if (owned || selected) CREAM else 0x99CFE4F1.toInt()
        fitFa(textBold, profile.label, r.width() - pad * 2f, textBold.textSize, r.height() * 0.14f)
        canvas.drawText(Fa.text(profile.label), r.centerX(), r.top + r.height() * 0.62f, textBold)

        text.textAlign = Paint.Align.CENTER
        text.textSize = r.height() * 0.155f
        val status = when {
            selected -> Loc.pick("سوار", "Equipped")
            owned -> Loc.pick("مال خودته", "Owned")
            else -> "${Fa.number(profile.price)} " + Loc.pick("سکه", "coins")
        }
        text.color = when {
            selected -> GOLD
            owned -> MINT
            coins >= profile.price -> GOLD
            else -> 0x88CFE4F1.toInt()
        }
        fitFa(text, status, r.width() - pad * 2f, text.textSize, r.height() * 0.11f)
        canvas.drawText(Fa.text(status), r.centerX(), r.top + r.height() * 0.83f, text)

        if (selected) {
            val pulse = 0.5f + 0.5f * sin(time * 3f)
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = max(2f, height * 0.0036f)
            stroke.color = Color.argb((170 + pulse * 70).toInt(), 255, 200, 87)
            canvas.drawRoundRect(r, height * 0.020f, height * 0.020f, stroke)
        } else if (!owned && coins < profile.price) {
            fill.color = 0x55000000
            canvas.drawRoundRect(r, height * 0.020f, height * 0.020f, fill)
            drawLock(canvas, r.right - r.width() * 0.16f, r.top + r.height() * 0.18f, r.width() * 0.10f, 0xCCCFE4F1.toInt(), height)
        }
    }

    // --------------------------------------------------------------- profile

    private fun drawProfile(
        canvas: Canvas,
        data: MenuData,
        layout: MenuLayout,
        width: Float,
        height: Float
    ) {
        val margin = height * 0.026f
        val contentRight = width - margin
        val contentLeft = margin
        val contentTop = height * 0.140f
        val cardWidth = (contentRight - contentLeft) * 0.34f
        val cardLeft = contentRight - cardWidth
        val driverCard = RectF(cardLeft, contentTop, contentRight, contentTop + height * 0.455f)
        drawGlass(canvas, driverCard, height * 0.022f, GOLD, height)

        val avatarR = height * 0.070f
        val avatarCx = driverCard.centerX()
        val avatarCy = driverCard.top + height * 0.190f
        fill.color = 0x33FFC857
        canvas.drawCircle(avatarCx, avatarCy, avatarR * 1.16f, fill)
        fill.color = when (data.driverCosmetics.helmet) {
            1 -> 0xFFF5F5F5.toInt()
            2 -> 0xFF7CFFB2.toInt()
            3 -> 0xFFFFC857.toInt()
            4 -> 0xFF7C4DFF.toInt()
            else -> data.profile.helmet
        }
        canvas.drawCircle(avatarCx, avatarCy, avatarR, fill)
        drawFace(canvas, avatarCx, avatarCy - avatarR * 0.08f, avatarR * 0.58f, 0xFF10202B.toInt())

        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = height * 0.040f
        textBold.color = CREAM
        fitFa(textBold, data.driverName, driverCard.width() - height * 0.06f, textBold.textSize, height * 0.027f)
        canvas.drawText(Fa.text(data.driverName), avatarCx, driverCard.top + height * 0.305f, textBold)

        textMedium.textAlign = Paint.Align.CENTER
        textMedium.textSize = height * 0.026f
        textMedium.color = GOLD
        val rankText = if (data.driverCosmetics.title > 0) {
            Cosmetics.TITLES[data.driverCosmetics.title.coerceIn(0, Cosmetics.TITLES.lastIndex)]
        } else rankFor(data.stats.best)
        canvas.drawText(Fa.text(rankText), avatarCx, driverCard.top + height * 0.345f, textMedium)

        drawSmallButton(canvas, layout.editName, "تغییر نام", height)

        text.textAlign = Paint.Align.CENTER
        text.textSize = height * 0.021f
        text.color = 0x99CFE4F1.toInt()
        val joined = Loc.pick(
            "از ${Fa.number(data.stats.runs)} دور، ${Fa.number(data.stats.totalDistance.toInt())} متر جاده",
            "${Fa.number(data.stats.runs)} runs, ${Fa.number(data.stats.totalDistance.toInt())} m of road"
        )
        fitFa(text, joined, driverCard.width() - height * 0.05f, text.textSize, height * 0.016f)
        canvas.drawText(Fa.text(joined), driverCard.centerX(), driverCard.top + height * 0.390f, text)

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
            driverCard.top + height * 0.422f,
            text
        )

        // Stats grid on the left.
        val gridRight = cardLeft - height * 0.020f
        val gridWidth = gridRight - contentLeft
        val gap = height * 0.012f
        val chipW = (gridWidth - gap) / 2f
        val chipH = height * 0.088f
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
            val top = contentTop + height * 0.040f + row * (chipH + height * 0.010f)
            drawStatChip(
                canvas,
                RectF(right - chipW, top, right, top + chipH),
                stats[i].first,
                stats[i].second,
                accents[i],
                height
            )
        }

        val badgesCard = RectF(cardLeft, driverCard.bottom + height * 0.016f, contentRight, layout.start.top - height * 0.020f)
        drawGlass(canvas, badgesCard, height * 0.020f, MINT, height)
        drawHistoryGraph(canvas, data.history, RectF(badgesCard.left + height * 0.022f, badgesCard.top + height * 0.052f, badgesCard.right - height * 0.022f, badgesCard.top + height * 0.122f), height)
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
        val badgeRadius = height * 0.018f
        val badgeCy = badgesCard.top + height * 0.078f
        var badgeCx = badgesCard.right - height * 0.040f
        for (state in lastBadges) {
            fill.color = withAlpha(GOLD, 0x33)
            canvas.drawCircle(badgeCx, badgeCy, badgeRadius * 1.25f, fill)
            textBold.textAlign = Paint.Align.CENTER
            textBold.textSize = badgeRadius * 0.85f
            textBold.color = GOLD
            canvas.drawText(Fa.text(state.def.badge), badgeCx, badgeCy + badgeRadius * 0.30f, textBold)
            badgeCx -= badgeRadius * 3.5f
        }
        if (lastBadges.isEmpty()) {
            text.textAlign = Paint.Align.RIGHT
            text.textSize = height * 0.019f
            text.color = 0x88CFE4F1.toInt()
            canvas.drawText(
                Fa.text("هنوز هیچ نشانی نداری؛ اولین ۱۰۰ متر رو بزن."),
                badgesCard.right - height * 0.020f,
                badgeCy + height * 0.006f,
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
                    "Cars: ${Fa.number(data.stats.carsOwned)} of ${Fa.number(PROFILES.size)}  •  Goals: ${Fa.number(data.stats.goalsCompleted)} of ${Fa.number(BIOMES.size)}  •  Gems: ${Fa.number(data.gems)}"
                )
            ),
            badgesCard.right - height * 0.020f,
            badgesCard.bottom - height * 0.016f,
            text
        )
    }

    private fun drawHistoryGraph(canvas: Canvas, history: List<Float>, r: RectF, height: Float) {
        if (r.width() <= 4f || r.height() <= 4f) return
        fill.shader = null
        fill.color = 0x22000000
        canvas.drawRoundRect(r, height * 0.012f, height * 0.012f, fill)
        if (history.size < 2) {
            text.textAlign = Paint.Align.CENTER
            text.textSize = r.height() * 0.34f
            text.color = 0x66CFE4F1.toInt()
            canvas.drawText(Fa.text(Loc.pick("نمودار دورها بعد از چند سفری پر می‌شه", "Run graph fills after a few trips")), r.centerX(), r.centerY() + r.height() * 0.12f, text)
            return
        }
        val maxV = history.maxOrNull()?.coerceAtLeast(1f) ?: 1f
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeJoin = Paint.Join.ROUND
        stroke.strokeWidth = max(1.8f, height * 0.003f)
        stroke.color = 0x66FFC857.toInt()
        tempPath.reset()
        history.forEachIndexed { i, value ->
            val x = r.left + r.width() * i / (history.size - 1).coerceAtLeast(1)
            val y = r.bottom - r.height() * (value / maxV).coerceIn(0f, 1f)
            if (i == 0) tempPath.moveTo(x, y) else tempPath.lineTo(x, y)
        }
        canvas.drawPath(tempPath, stroke)
        stroke.strokeWidth = max(1f, height * 0.0015f)
        stroke.color = 0x33FFC857
        for (i in 1..3) {
            val gy = r.top + r.height() * i / 4f
            canvas.drawLine(r.left, gy, r.right, gy, stroke)
        }
        val last = history.last()
        fill.color = GOLD
        val lx = r.right
        val ly = r.bottom - r.height() * (last / maxV).coerceIn(0f, 1f)
        canvas.drawCircle(lx, ly, max(2.5f, height * 0.005f), fill)
        val bestLine = dataBestLabel(history)
        textBold.textAlign = Paint.Align.LEFT
        textBold.textSize = r.height() * 0.30f
        textBold.color = 0xCCFFC857.toInt()
        canvas.drawText(Fa.text(bestLine), r.left + height * 0.010f, r.top + r.height() * 0.30f, textBold)
    }

    private fun dataBestLabel(history: List<Float>): String =
        Loc.pick(
            "نمودار ${history.size} دور • بهترین ${history.maxOrNull()?.toInt() ?: 0} متر",
            "${history.size}-run graph • best ${history.maxOrNull()?.toInt() ?: 0} m"
        )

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
        width: Float,
        height: Float,
        time: Float
    ) {
        val margin = height * 0.026f
        val contentLeft = margin
        val contentRight = width - margin
        val contentTop = height * 0.140f
        val gap = height * 0.012f
        val cellW = (contentRight - contentLeft - gap) / 2f
        val cellH = height * 0.078f
        val rowGap = height * 0.007f
        val perPage = 12
        val pages = ((data.achievements.size + perPage - 1) / perPage).coerceAtLeast(1)
        val page = data.achievementPage.coerceIn(0, pages - 1)
        val start = page * perPage
        val end = min(data.achievements.size, start + perPage)
        for (index in start until end) {
            val state = data.achievements[index]
            val local = index - start
            val col = local % 2
            val row = local / 2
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
        drawNavButton(canvas, layout.guidePrev, "قبلی", page > 0, height)
        drawNavButton(canvas, layout.guideNext, Loc.pick("بعدی", "Next"), page < pages - 1, height)
        text.textAlign = Paint.Align.CENTER
        text.textSize = height * 0.022f
        text.color = 0x99CFE4F1.toInt()
        canvas.drawText(
            Fa.text(
                Loc.pick(
                    "صفحه ${Fa.number(page + 1)} از ${Fa.number(pages)} • ${Fa.number(data.achievements.size)} نشان",
                    "Page ${Fa.number(page + 1)} of ${Fa.number(pages)} • ${Fa.number(data.achievements.size)} badges"
                )
            ),
            width / 2f,
            layout.guidePrev.centerY() + height * 0.008f,
            text
        )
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
        width: Float,
        height: Float
    ) {
        val margin = height * 0.026f
        val contentLeft = margin
        val contentRight = width - margin
        val contentTop = height * 0.140f
        val leftColRight = contentLeft + (contentRight - contentLeft) * 0.46f

        // Readable backing plates for the two settings columns.
        val leftPanel = RectF(contentLeft, contentTop + height * 0.056f, leftColRight, layout.resetProgress.bottom + height * 0.018f)
        drawGlass(canvas, leftPanel, height * 0.022f, GOLD, height)
        val qualityLeft = layout.qualityChips[0].left.coerceAtMost(layout.qualityChips[1].left)
        val qualityRight = layout.qualityChips[1].right
        val rightPanel = RectF(qualityLeft, contentTop + height * 0.056f, qualityRight, layout.qualityChips[5].bottom + height * 0.018f)
        drawGlass(canvas, rightPanel, height * 0.022f, 0xFF9BE7FF.toInt(), height)

        textBold.textAlign = Paint.Align.RIGHT
        textBold.textSize = height * 0.030f
        textBold.color = CREAM
        canvas.drawText(
            Fa.text("صدا و کنترل"),
            leftColRight,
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
        drawToggleRow(canvas, layout.musicToggle, "موسیقی و محیط", "تم هر محیط و صدای پس‌زمینه", data.musicEnabled, 0xFFB388FF.toInt(), height)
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
            Fa.text("منحنی پدال گاز و ترمز"),
            layout.sensitivityChips.last().right,
            layout.sensitivityChips[0].top - height * 0.018f,
            text
        )
        val sensitivities = arrayOf("نرم" to "شروع آرام", "عادی" to "تعادل", "تیز" to "واکنش سریع")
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
        drawSmallButton(canvas, layout.saveExport, Loc.pick("خروجی سیو", "Export save"), height)
        drawSmallButton(canvas, layout.saveImport, Loc.pick("ورود سیو", "Import save"), height)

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

        for (i in 0 until 5) {
            val chip = layout.qualityChips[i]
            val level = QualityLevel.values()[i]
            val selected = if (data.qualityAuto) false else data.quality.id == level.id
            drawQualityChip(canvas, chip, level.label, level.description, selected, height)
        }
        val a11y = data.accessibility
        val cbLabel = if (Loc.english) a11y.colorblindMode.labelEn else a11y.colorblindMode.label
        val onOff = { flag: Boolean ->
            if (flag) Loc.pick("روشن", "On") else Loc.pick("خاموش", "Off")
        }
        val a11yLabels: Array<Pair<String, String>> = arrayOf(
            Pair(Loc.pick("کوررنگی", "Colorblind"), cbLabel),
            Pair(Loc.pick("کنتراست", "Contrast"), if (a11y.highContrast) Loc.pick("بالا", "High") else Loc.pick("عادی", "Normal")),
            Pair(Loc.pick("حرکت کم", "Reduced motion"), onOff(a11y.reducedMotion)),
            Pair(Loc.pick("فرمان چپ", "Left-handed"), onOff(a11y.leftHanded)),
            Pair(Loc.pick("پدال بزرگ", "Large pedals"), onOff(a11y.largePedals)),
            Pair(Loc.pick("اندازه متن", "Text size"), "${a11y.textScale}%")
        )
        layout.a11yChips.forEachIndexed { i, chip ->
            val active = when (i) {
                0 -> a11y.colorblind > 0
                1 -> a11y.highContrast
                2 -> a11y.reducedMotion
                3 -> a11y.leftHanded
                4 -> a11y.largePedals
                else -> a11y.textScale != 100
            }
            fill.color = if (active) 0x33FFC857 else 0x0DFFFFFF
            canvas.drawRoundRect(chip, height * 0.012f, height * 0.012f, fill)
            stroke.style = Paint.Style.STROKE
            stroke.strokeWidth = max(1.4f, height * 0.0016f)
            stroke.color = if (active) 0x99FFC857.toInt() else 0x22FFFFFF
            canvas.drawRoundRect(chip, height * 0.012f, height * 0.012f, stroke)
            textBold.textAlign = Paint.Align.CENTER
            textBold.textSize = chip.height() * 0.29f
            textBold.color = if (active) GOLD else CREAM
            fitFa(textBold, a11yLabels[i].first, chip.width() - height * 0.012f, textBold.textSize, chip.height() * 0.18f)
            canvas.drawText(Fa.text(a11yLabels[i].first), chip.centerX(), chip.centerY() - chip.height() * 0.03f, textBold)
            text.textAlign = Paint.Align.CENTER
            text.textSize = chip.height() * 0.24f
            text.color = if (active) GOLD else 0x99CFE4F1.toInt()
            canvas.drawText(Fa.text(a11yLabels[i].second), chip.centerX(), chip.centerY() + chip.height() * 0.28f, text)
        }
        val autoChip = layout.qualityChips[5]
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
            layout.qualityChips[5].bottom + height * 0.032f,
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
            title = "گاز و ترمز، دو اسلایدر کناری",
            lines = listOf(
                "اسلایدر گاز پایین-راست و ترمز پایین-چپه؛ انگشتت رو بکش بالا تا همون مقدار دقیق بمونه.",
                "انگشتت رو روی دستگیره نگه دار؛ همون مقدار ثابت می‌مونه و با ول کردن آروم برمی‌گرده صفر.",
                "دو انگشت با هم اوکیه؛ گاز و ترمز هم‌زمان هم آزاده.",
                "منحنی پدال رو از تنظیمات عوض کن؛ اول عادی رو امتحان کن."
            ),
            diagram = 0
        ),
        GuidePage(
            kicker = "قدم دوم",
            title = "تو هوا، گاز دماغه را بالا می‌برد",
            lines = listOf(
                "گاز میله را عقب می‌برد (دماغه بالا) و ترمز دماغه را پایین می‌آورد.",
                "قدرت چرخش دقیقاً به درصد اسلایدر بستگی دارد؛ کم یا زیادش کن تا صاف فرود بیایی.",
                "سرعت و زاویه‌ی لحظه‌ی پرش، مسیر فرود رو تعیین می‌کنن.",
                "فرود با دماغه یا سقف روی زمین = داغون شدن؛ قبل از رسیدن به زمین زاویه را صاف کن.",
                "چرخش کامل تو هوا جایزه سکه دارد، ولی سقف اول = پایان دور."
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
        width: Float,
        height: Float,
        time: Float
    ) {
        val page = guidePages[data.guidePage.coerceIn(0, guidePages.lastIndex)]
        val margin = height * 0.026f
        val contentLeft = margin
        val contentRight = width - margin
        val contentTop = height * 0.140f
        val panelTop = contentTop + height * 0.018f
        val panelBottom = layout.guideNext.top - height * 0.012f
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

        // Page dots sit inside the bottom edge of the guide panel.
        val dotsY = panelBottom - height * 0.012f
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
            panelBottom - height * 0.032f,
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
                val trackH = r.height() * 0.58f
                val trackW = r.width() * 0.16f
                val trackTop = r.top + r.height() * 0.18f
                val brakeRect = RectF(
                    r.left + r.width() * 0.24f - trackW / 2f,
                    trackTop,
                    r.left + r.width() * 0.24f + trackW / 2f,
                    trackTop + trackH
                )
                val gasRect = RectF(
                    r.right - r.width() * 0.24f - trackW / 2f,
                    trackTop,
                    r.right - r.width() * 0.24f + trackW / 2f,
                    trackTop + trackH
                )

                // Brake holds a light 25 %; gas feathers around 35-45 %.
                val gasPress = 0.36f + 0.10f * (0.5f + 0.5f * sin(time * 2.2f))
                drawGuideSlider(canvas, brakeRect, 0.25f, CORAL, height, "ترمز")
                drawGuideSlider(canvas, gasRect, gasPress, 0xFF66BB6A.toInt(), height, "گاز")

                // Thumb pressing the gas thumb with a soft tap ripple.
                val gasTravel = Controls.travelFraction(gasPress)
                val thumbY = gasRect.bottom - gasRect.height() * gasTravel
                val fingerX = gasRect.centerX() + sin(time * 1.4f) * height * 0.004f
                stroke.strokeWidth = max(1.5f, height * 0.002f)
                stroke.color = withAlpha(0xFF66BB6A.toInt(), 140)
                canvas.drawCircle(gasRect.centerX(), thumbY, height * 0.024f, stroke)
                fill.color = 0x55FFFFFF
                canvas.drawCircle(fingerX, thumbY, height * 0.011f, fill)
                stroke.strokeWidth = max(1.5f, height * 0.002f)
                stroke.color = 0xCCFFFFFF.toInt()
                canvas.drawCircle(fingerX, thumbY, height * 0.011f, stroke)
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

    private fun drawGuideSlider(
        canvas: Canvas,
        r: RectF,
        value: Float,
        accent: Int,
        height: Float,
        label: String
    ) {
        val clamped = value.coerceIn(0f, 1f)
        val travel = Controls.travelFraction(clamped)
        val radius = r.width() * 0.5f
        fill.shader = null
        fill.color = 0xAA0B141C.toInt()
        canvas.drawRoundRect(r, radius, radius, fill)
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeWidth = max(1.5f, height * 0.002f)
        stroke.color = withAlpha(accent, 0xCC)
        canvas.drawRoundRect(r, radius, radius, stroke)

        val thumbY = r.bottom - r.height() * travel
        val inset = r.width() * 0.16f
        rect.set(r.left + inset, thumbY, r.right - inset, r.bottom - inset)
        fill.color = withAlpha(accent, 0xBB)
        canvas.drawRoundRect(rect, radius, radius, fill)

        val thumbW = r.width() * 1.65f
        val thumbH = max(height * 0.018f, r.width() * 0.72f)
        rect.set(r.centerX() - thumbW / 2f, thumbY - thumbH / 2f, r.centerX() + thumbW / 2f, thumbY + thumbH / 2f)
        fill.color = 0xF2101C26.toInt()
        canvas.drawRoundRect(rect, thumbH * 0.5f, thumbH * 0.5f, fill)
        stroke.color = accent
        canvas.drawRoundRect(rect, thumbH * 0.5f, thumbH * 0.5f, stroke)

        textBold.textAlign = Paint.Align.CENTER
        textBold.textSize = height * 0.017f
        textBold.color = 0xCCCFE4F1.toInt()
        canvas.drawText(Fa.text(label), r.centerX(), r.top - height * 0.018f, textBold)
        val pct = Fa.text("${(clamped * 100f + 0.5f).toInt()}%")
        textBold.textSize = height * 0.016f
        textBold.color = accent
        canvas.drawText(pct, r.centerX(), r.bottom + height * 0.024f, textBold)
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

        // Moving gloss sweep + soft breathing ring so the primary CTA feels alive.
        val sweep = ((time * 0.42f) % 1.5f) - 0.25f
        val sweepX = r.left + r.width() * sweep
        fill.shader = LinearGradient(
            sweepX, r.top, sweepX + r.width() * 0.24f, r.bottom,
            intArrayOf(0x00FFFFFF, 0x30FFFFFF, 0x00FFFFFF),
            null,
            Shader.TileMode.CLAMP
        )
        clipRect.set(r)
        canvas.save()
        canvas.clipRect(clipRect)
        canvas.drawRect(r, fill)
        canvas.restore()
        fill.shader = null

        val bob = sin(time * 2.6f) * r.height() * 0.018f
        val label = when (data.tab) {
            MenuTab.GARAGE -> "با این ماشین بزن بریم"
            MenuTab.PROFILE -> "بریم تو کوه"
            MenuTab.ACHIEVEMENTS -> "ادامه بده"
            MenuTab.SETTINGS -> "ذخیره شد، بریم"
            MenuTab.GUIDE -> "فهمیدم، بریم"
            MenuTab.CUSTOMIZE -> "با این تیپ بزن بریم"
            MenuTab.EDITOR -> "تست رانندگی"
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
        val triY = r.centerY() + bob
        tempPath.moveTo(triX + triHalf * 0.7f, triY - triHalf)
        tempPath.lineTo(triX - triHalf * 0.9f, triY)
        tempPath.lineTo(triX + triHalf * 0.7f, triY + triHalf)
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
        val garage = data.tab == MenuTab.GARAGE
        if (message != null && data.messageLife > 0f) {
            val alpha = data.messageLife.coerceIn(0f, 1f)
            textBold.textAlign = Paint.Align.CENTER
            textBold.textSize = height * 0.025f
            fitFa(textBold, message, width * 0.42f, height * 0.025f, height * 0.017f)
            val messageWidth = min(width * 0.46f, textBold.measureFa(message) + height * 0.08f)
            val boxTop = if (garage) height * 0.074f else startTop - height * 0.060f
            val boxBottom = if (garage) height * 0.118f else startTop - height * 0.012f
            rect.set(
                width / 2f - messageWidth / 2f,
                boxTop,
                width / 2f + messageWidth / 2f,
                boxBottom
            )
            fill.color = Color.argb((alpha * 210).toInt(), 10, 20, 30)
            canvas.drawRoundRect(rect, rect.height() * 0.5f, rect.height() * 0.5f, fill)
            stroke.strokeWidth = max(1.5f, height * 0.0018f)
            stroke.color = Color.argb((alpha * 100).toInt(), 255, 200, 87)
            canvas.drawRoundRect(rect, rect.height() * 0.5f, rect.height() * 0.5f, stroke)
            textBold.color = Color.argb((alpha * 255).toInt(), 255, 232, 170)
            canvas.drawText(Fa.text(message), width / 2f, rect.centerY() + height * 0.009f, textBold)
        } else if (!garage) {
            val index = ((time / 8f).toInt()) % TIPS.size
            val phase = (time % 8f) / 8f
            val fade = min(phase / 0.06f, (1f - phase) / 0.06f).coerceIn(0f, 1f)
            text.textAlign = Paint.Align.CENTER
            text.textSize = height * 0.021f
            text.color = withAlpha(GOLD, (fade * 190f).toInt())
            fitText(text, Fa.text(Loc.pick("نکته: ${TIPS[index]}", "Tip: ${Loc.translate(TIPS[index])}")), width * 0.44f, height * 0.021f, height * 0.015f)
            canvas.drawText(
                Fa.text(Loc.pick("نکته: ${TIPS[index]}", "Tip: ${Loc.translate(TIPS[index])}")),
                width / 2f,
                startTop - height * 0.028f,
                text
            )
        }

        val versionY = layout.start.bottom + (layout.tabs[0].top - layout.start.bottom) * 0.66f
        text.textAlign = Paint.Align.RIGHT
        text.textSize = height * 0.015f
        text.color = 0x55FFFFFF
        canvas.drawText(
            Fa.text("RIDGE RIOT • نسخه ۱۲٫۰"),
            layout.tabs.last().right,
            versionY,
            text
        )
    }

    // --------------------------------------------------------------- shared

    private fun drawGlass(canvas: Canvas, r: RectF, radius: Float, accent: Int, height: Float) {
        fill.shader = null
        fill.color = 0x44000000
        rect.set(r.left + radius * 0.12f, r.top + radius * 0.24f, r.right + radius * 0.12f, r.bottom + radius * 0.26f)
        canvas.drawRoundRect(rect, radius, radius, fill)

        // Deep glass gradient rather than a flat translucent card.
        fill.shader = LinearGradient(
            0f, r.top, 0f, r.bottom,
            intArrayOf(0xF2101D29.toInt(), 0xE60C1622.toInt(), 0xF00A121B.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(r, radius, radius, fill)
        fill.shader = LinearGradient(
            r.left, r.top, r.right, r.bottom,
            intArrayOf(0x1CFFFFFF, 0x06FFFFFF, 0x00000000, 0x24000000),
            floatArrayOf(0f, 0.32f, 0.62f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(r, radius, radius, fill)
        fill.shader = null

        // Specular top edge + inner shadow line give the card real thickness.
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(1.2f, height * 0.0016f)
        stroke.color = 0x22FFFFFF
        rect.set(r.left + radius * 0.35f, r.top + height * 0.004f, r.right - radius * 0.35f, r.top + height * 0.004f)
        canvas.drawLine(rect.left, rect.top, rect.right, rect.top, stroke)

        fill.color = withAlpha(accent, 0xE0)
        rect.set(r.right - height * 0.006f, r.top + radius, r.right, r.bottom - radius)
        canvas.drawRoundRect(rect, height * 0.003f, height * 0.003f, fill)
        fill.color = withAlpha(accent, 0x55)
        rect.set(r.left + radius * 0.4f, r.bottom - height * 0.0036f, r.right - radius * 0.4f, r.bottom - height * 0.0016f)
        canvas.drawRoundRect(rect, height * 0.001f, height * 0.001f, fill)

        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = max(1.5f, height * 0.0018f)
        stroke.color = 0x33FFFFFF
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
        return (h - kotlin.math.floor(h))
    }
}
