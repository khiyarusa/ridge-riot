package com.qoder.climbcar.render

import android.graphics.RectF

class MenuLayout(
    val tabs: List<RectF>,
    val biomeCards: List<RectF>,
    val garageCards: List<RectF>,
    val garageUpgrades: List<RectF>,
    val cosmeticButtons: List<RectF>,
    val start: RectF,
    val sound: RectF,
    val coinPill: RectF,
    val bestPill: RectF,
    val editName: RectF,
    val qualityChips: List<RectF>,
    val sensitivityChips: List<RectF>,
    val soundToggle: RectF,
    val hapticsToggle: RectF,
    val languageToggle: RectF,
    val musicToggle: RectF,
    val resetTutorial: RectF,
    val resetProgress: RectF,
    val saveExport: RectF,
    val saveImport: RectF,
    val guidePrev: RectF,
    val guideNext: RectF,
    val homeProfile: RectF,
    val homeDaily: RectF,
    val modePill: RectF,
    val a11yChips: List<RectF>,
    val editorButtons: List<RectF>
) {
    fun tabIndexAt(x: Float, y: Float): Int {
        for (i in tabs.indices) if (tabs[i].contains(x, y)) return i
        return -1
    }

    fun biomeIndexAt(x: Float, y: Float): Int {
        for (i in biomeCards.indices) if (biomeCards[i].contains(x, y)) return i
        return -1
    }

    fun carIndexAt(x: Float, y: Float): Int {
        for (i in garageCards.indices) if (garageCards[i].contains(x, y)) return i
        return -1
    }

    fun upgradeIndexAt(x: Float, y: Float): Int {
        for (i in garageUpgrades.indices) if (garageUpgrades[i].contains(x, y)) return i
        return -1
    }

    fun cosmeticIndexAt(x: Float, y: Float): Int {
        for (i in cosmeticButtons.indices) if (cosmeticButtons[i].contains(x, y)) return i
        return -1
    }

    fun a11yIndexAt(x: Float, y: Float): Int {
        for (i in a11yChips.indices) if (a11yChips[i].contains(x, y)) return i
        return -1
    }

    fun editorIndexAt(x: Float, y: Float): Int {
        for (i in editorButtons.indices) if (editorButtons[i].contains(x, y)) return i
        return -1
    }

    fun qualityIndexAt(x: Float, y: Float): Int {
        for (i in qualityChips.indices) if (qualityChips[i].contains(x, y)) return i
        return -1
    }

    fun sensitivityIndexAt(x: Float, y: Float): Int {
        for (i in sensitivityChips.indices) if (sensitivityChips[i].contains(x, y)) return i
        return -1
    }
}

class GameLayout(
    val pause: RectF,
    val pauseResume: RectF,
    val pauseRestart: RectF,
    val pauseMenu: RectF,
    val pauseSound: RectF,
    val crashRestart: RectF,
    val crashMenu: RectF,
    val brakeTrack: RectF,
    val gasTrack: RectF,
    val speedFuel: RectF,
    val distance: RectF
)

/**
 * Shared hit-test geometry. Both the renderer and GameView use these rectangles
 * so the buttons you see are exactly the buttons you can tap.
 *
 * Menu: compact top header, a bottom icon dock, live full-bleed scene behind.
 * Game: minimal top strip and compact vertical analogue sliders in the bottom corners.
 */
object UiLayout {

    private const val TAB_COUNT = 8

    fun menu(width: Float, height: Float): MenuLayout {
        val margin = height * 0.026f
        val pillHeight = height * 0.060f
        val pillTop = margin

        val coinWidth = height * 0.145f
        val coinPill = RectF(margin, pillTop, margin + coinWidth, pillTop + pillHeight)
        val bestWidth = height * 0.180f
        val bestPill = RectF(
            coinPill.right + height * 0.014f,
            pillTop,
            coinPill.right + height * 0.014f + bestWidth,
            pillTop + pillHeight
        )
        val icon = height * 0.080f
        val sound = RectF(
            width - margin - icon,
            margin - (icon - pillHeight) * 0.5f,
            width - margin,
            margin - (icon - pillHeight) * 0.5f + icon
        )

        // Bottom floating dock: six equal icon tabs.
        val dockLeft = margin
        val dockRight = width - margin
        val dockBottom = height - height * 0.020f
        val dockHeight = height * 0.088f
        val dockTop = dockBottom - dockHeight
        val gap = height * 0.010f
        val tabWidth = (dockRight - dockLeft - gap * (TAB_COUNT - 1)) / TAB_COUNT
        val tabs = ArrayList<RectF>(TAB_COUNT)
        for (i in 0 until TAB_COUNT) {
            val left = dockLeft + i * (tabWidth + gap)
            tabs.add(RectF(left, dockTop, left + tabWidth, dockBottom))
        }

        // Home: eight compact scenic biome selectors in two rows of four.
        val biomeGap = height * 0.010f
        val biomeTop = height * 0.105f
        val biomeHeight = height * 0.072f
        val biomeWidth = (width - margin * 2f - biomeGap * 3f) / 4f
        val biomeCards = ArrayList<RectF>(8)
        for (i in 0 until 8) {
            val col = i % 4
            val row = i / 4
            val left = margin + col * (biomeWidth + biomeGap)
            val top = biomeTop + row * (biomeHeight + biomeGap)
            biomeCards.add(RectF(left, top, left + biomeWidth, top + biomeHeight))
        }

        // Primary play button floats above the dock.
        val startWidth = minOf(width * 0.27f, height * 0.44f)
        val startHeight = height * 0.094f
        val startBottom = dockTop - height * 0.023f
        val start = RectF(
            (width - startWidth) / 2f,
            startBottom - startHeight,
            (width + startWidth) / 2f,
            startBottom
        )

        // Garage: twelve selector chips in two rows of six above the play button.
        val chipGap = height * 0.010f
        val chipHeight = height * 0.058f
        val chipWidth = (width - margin * 2f - chipGap * 5f) / 6f
        val chipsTotal = chipHeight * 2f + chipGap
        val chipsTop = start.top - height * 0.018f - chipsTotal
        val garageCards = ArrayList<RectF>(12)
        for (i in 0 until 12) {
            val col = i % 6
            val row = i / 6
            val left = margin + col * (chipWidth + chipGap)
            val top = chipsTop + row * (chipHeight + chipGap)
            garageCards.add(RectF(left, top, left + chipWidth, top + chipHeight))
        }

        // Garage: six upgrade rows (5 core lines + fuel) stacked left of the car.
        val upgradeLeft = margin
        val upgradeWidth = height * 0.315f
        val upgradeTop = height * 0.155f
        val upgradeGap = height * 0.008f
        val upgradeAvail = (chipsTop - height * 0.012f - upgradeTop).coerceAtLeast(height * 0.30f)
        val upgradeHeight = (upgradeAvail - upgradeGap * 5f) / 6f
        val garageUpgrades = ArrayList<RectF>(6)
        for (i in 0 until 6) {
            val top = upgradeTop + i * (upgradeHeight + upgradeGap)
            garageUpgrades.add(RectF(upgradeLeft, top, upgradeLeft + upgradeWidth, top + upgradeHeight))
        }

        // Customize tab: eight cycle buttons in two columns for car + driver looks.
        val cosmeticGap = height * 0.016f
        val cosmeticTop = height * 0.185f
        val cosmeticRowH = height * 0.100f
        val cosmeticW = (width - margin * 2f - cosmeticGap) / 2f
        val cosmeticButtons = ArrayList<RectF>(8)
        for (i in 0 until 8) {
            val col = i % 2
            val row = i / 2
            val left = if (col == 0) width - margin - cosmeticW else margin
            val top = cosmeticTop + row * (cosmeticRowH + height * 0.014f)
            cosmeticButtons.add(RectF(left, top, left + cosmeticW, top + cosmeticRowH))
        }

        val contentLeft = margin
        val contentRight = width - margin
        val contentWidth = contentRight - contentLeft
        val contentTop = height * 0.140f

        // Profile: edit-name button inside the driver card on the right.
        val driverWidth = contentWidth * 0.34f
        val driverLeft = contentRight - driverWidth
        val editName = RectF(
            driverLeft + driverWidth * 0.16f,
            contentTop + height * 0.020f,
            driverLeft + driverWidth * 0.84f,
            contentTop + height * 0.078f
        )

        // Settings: 3x2 quality chips (5 presets) plus full-width auto chip.
        val settingsCol = contentWidth * 0.40f
        val qualityLeft = contentRight - settingsCol
        val qualityRight = contentRight
        val qualityTop = height * 0.205f
        val qGap = height * 0.010f
        val chipW = (qualityRight - qualityLeft - qGap * 2f) / 3f
        val chipH = height * 0.070f
        val qualityChips = ArrayList<RectF>(6)
        for (i in 0 until 5) {
            val col = i % 3
            val row = i / 3
            val left = qualityRight - (col + 1) * chipW - col * qGap
            val top = qualityTop + row * (chipH + qGap)
            qualityChips.add(RectF(left, top, left + chipW, top + chipH))
        }
        val autoTop = qualityTop + 2f * (chipH + qGap)
        qualityChips.add(RectF(qualityLeft, autoTop, qualityRight, autoTop + height * 0.055f))

        // Settings: 2x3 accessibility chips under the graphics column.
        val a11yTop = height * 0.505f
        val a11yGap = height * 0.010f
        val a11yW = (qualityRight - qualityLeft - a11yGap * 2f) / 3f
        val a11yH = height * 0.062f
        val a11yChips = ArrayList<RectF>(6)
        for (i in 0 until 6) {
            val col = i % 3
            val row = i / 3
            val left = qualityRight - (col + 1) * a11yW - col * a11yGap
            val top = a11yTop + row * (a11yH + a11yGap)
            a11yChips.add(RectF(left, top, left + a11yW, top + a11yH))
        }

        val leftColRight = contentLeft + contentWidth * 0.46f
        val sensitivityTop = height * 0.495f
        val sensGap = height * 0.010f
        val sensW = (leftColRight - contentLeft - sensGap * 2f) / 3f
        val sensitivityChips = ArrayList<RectF>(3)
        for (i in 0 until 3) {
            val left = contentLeft + i * (sensW + sensGap)
            sensitivityChips.add(RectF(left, sensitivityTop, left + sensW, sensitivityTop + height * 0.072f))
        }

        val rowH = height * 0.066f
        val soundToggle = RectF(contentLeft, height * 0.195f, leftColRight, height * 0.195f + rowH)
        val hapticsToggle = RectF(contentLeft, height * 0.271f, leftColRight, height * 0.271f + rowH)
        val languageToggle = RectF(contentLeft, height * 0.347f, leftColRight, height * 0.347f + rowH)
        val musicToggle = RectF(contentLeft, height * 0.423f, leftColRight, height * 0.423f + rowH)

        val resetTop = height * 0.665f
        val resetW = (leftColRight - contentLeft - height * 0.012f) / 2f
        val resetTutorial = RectF(contentLeft, resetTop, contentLeft + resetW, resetTop + height * 0.060f)
        val resetProgress = RectF(
            contentLeft + resetW + height * 0.012f,
            resetTop,
            leftColRight,
            resetTop + height * 0.060f
        )
        val saveTop = height * 0.585f
        val saveW = (leftColRight - contentLeft - height * 0.012f) / 2f
        val saveExport = RectF(contentLeft, saveTop, contentLeft + saveW, saveTop + height * 0.058f)
        val saveImport = RectF(
            contentLeft + saveW + height * 0.012f,
            saveTop,
            leftColRight,
            saveTop + height * 0.058f
        )

        // RTL paging: "previous" sits on the right, "next" on the left.
        val navTop = height * 0.735f
        val navH = height * 0.066f
        val navW = height * 0.240f
        val guidePrev = RectF(contentRight - navW, navTop, contentRight, navTop + navH)
        val guideNext = RectF(contentLeft, navTop, contentLeft + navW, navTop + navH)

        // Editor: 3x2 control buttons under the track preview.
        val editorGap = height * 0.012f
        val editorTop = height * 0.585f
        val editorH = height * 0.064f
        val editorW = (width - margin * 2f - editorGap * 2f) / 3f
        val editorButtons = ArrayList<RectF>(6)
        for (i in 0 until 6) {
            val col = i % 3
            val row = i / 3
            val left = margin + col * (editorW + editorGap)
            val top = editorTop + row * (editorH + editorGap)
            editorButtons.add(RectF(left, top, left + editorW, top + editorH))
        }

        // Home: mode selector sits just under the 2×4 biome grid.
        val modePill = RectF(margin, height * 0.272f, margin + height * 0.300f, height * 0.272f + height * 0.060f)

        // Home: compact driver plate + daily challenge flank the play button so
        // the middle of the screen stays open for the live attract run.
        val sideH = height * 0.088f
        val sideTop = start.centerY() - sideH / 2f
        val profileW = height * 0.360f
        val homeProfile = RectF(margin, sideTop, margin + profileW, sideTop + sideH)
        val dailyW = height * 0.380f
        val homeDaily = RectF(width - margin - dailyW, sideTop, width - margin, sideTop + sideH)

        return MenuLayout(
            tabs = tabs,
            biomeCards = biomeCards,
            garageCards = garageCards,
            garageUpgrades = garageUpgrades,
            cosmeticButtons = cosmeticButtons,
            start = start,
            sound = sound,
            coinPill = coinPill,
            bestPill = bestPill,
            editName = editName,
            qualityChips = qualityChips,
            sensitivityChips = sensitivityChips,
            soundToggle = soundToggle,
            hapticsToggle = hapticsToggle,
            languageToggle = languageToggle,
            musicToggle = musicToggle,
            resetTutorial = resetTutorial,
            resetProgress = resetProgress,
            saveExport = saveExport,
            saveImport = saveImport,
            guidePrev = guidePrev,
            guideNext = guideNext,
            homeProfile = homeProfile,
            homeDaily = homeDaily,
            modePill = modePill,
            a11yChips = a11yChips,
            editorButtons = editorButtons
        )
    }

    fun game(
        width: Float,
        height: Float,
        leftHanded: Boolean = false,
        largePedals: Boolean = false
    ): GameLayout {
        val margin = height * 0.030f
        val pauseSize = height * 0.094f
        val pause = RectF(margin, margin, margin + pauseSize, margin + pauseSize)

        val speedFuel = RectF(
            pause.right + height * 0.014f,
            margin,
            pause.right + height * 0.014f + minOf(height * 0.305f, width * 0.240f),
            margin + pauseSize
        )
        val distanceW = minOf(height * 0.295f, width * 0.230f)
        val distance = RectF(width - margin - distanceW, margin, width - margin, margin + pauseSize)

        val panelWidth = minOf(width * 0.42f, height * 0.98f)
        val panelHeight = height * 0.64f
        val panelLeft = (width - panelWidth) / 2f
        val panelTop = (height - panelHeight) / 2f
        val buttonWidth = panelWidth * 0.54f
        val buttonHeight = panelHeight * 0.13f
        val buttonLeft = panelLeft + (panelWidth - buttonWidth) / 2f

        val pauseResume = RectF(
            buttonLeft,
            panelTop + panelHeight * 0.34f,
            buttonLeft + buttonWidth,
            panelTop + panelHeight * 0.34f + buttonHeight
        )
        val pauseRestart = RectF(
            buttonLeft,
            panelTop + panelHeight * 0.50f,
            buttonLeft + buttonWidth,
            panelTop + panelHeight * 0.50f + buttonHeight
        )
        val pauseMenu = RectF(
            buttonLeft,
            panelTop + panelHeight * 0.66f,
            buttonLeft + buttonWidth,
            panelTop + panelHeight * 0.66f + buttonHeight
        )
        val soundSize = height * 0.066f
        val pauseSound = RectF(
            panelLeft + panelWidth - soundSize - height * 0.030f,
            panelTop + height * 0.026f,
            panelLeft + panelWidth - height * 0.030f,
            panelTop + height * 0.026f + soundSize
        )

        val crashPanelW = minOf(width * 0.47f, height * 0.78f)
        val crashPanelH = height * 0.80f
        val crashPanelLeft = width - crashPanelW - height * 0.025f
        val crashPanelTop = height * 0.10f
        val crashWidth = crashPanelW * 0.37f
        val crashHeight = crashPanelH * 0.115f
        val crashGap = crashPanelW * 0.05f
        val crashLeft = crashPanelLeft + (crashPanelW - (crashWidth * 2f + crashGap)) / 2f
        val crashTop = crashPanelTop + crashPanelH * 0.82f
        val crashRestart = RectF(crashLeft, crashTop, crashLeft + crashWidth, crashTop + crashHeight)
        val crashMenu = RectF(
            crashLeft + crashWidth + crashGap,
            crashTop,
            crashLeft + crashWidth * 2f + crashGap,
            crashTop + crashHeight
        )

        // Compact vertical analogue sliders in the bottom corners.  Each rect is
        // the touch zone and the rail span drawn by HudRenderer: about 31 % of
        // screen height, narrow, with safe corner margins so the middle of the
        // screen stays clear for the car and terrain.
        val pedalMargin = height * 0.032f
        val pedalWidth = height * if (largePedals) 0.142f else 0.118f
        val pedalHeight = height * if (largePedals) 0.330f else 0.305f
        val pedalBottom = height - height * 0.040f
        val pedalTop = pedalBottom - pedalHeight
        val leftTrack = RectF(
            pedalMargin,
            pedalTop,
            pedalMargin + pedalWidth,
            pedalBottom
        )
        val rightTrack = RectF(
            width - pedalMargin - pedalWidth,
            pedalTop,
            width - pedalMargin,
            pedalBottom
        )
        val brakeTrack = if (leftHanded) rightTrack else leftTrack
        val gasTrack = if (leftHanded) leftTrack else rightTrack

        return GameLayout(
            pause,
            pauseResume,
            pauseRestart,
            pauseMenu,
            pauseSound,
            crashRestart,
            crashMenu,
            brakeTrack,
            gasTrack,
            speedFuel,
            distance
        )
    }
}
