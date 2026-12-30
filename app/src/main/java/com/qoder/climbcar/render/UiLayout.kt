package com.qoder.climbcar.render

import android.graphics.RectF

class MenuLayout(
    val tabs: List<RectF>,
    val biomeCards: List<RectF>,
    val garageCards: List<RectF>,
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
    val resetTutorial: RectF,
    val resetProgress: RectF,
    val guidePrev: RectF,
    val guideNext: RectF,
    val homeProfile: RectF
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
    val gasTrack: RectF
)

/**
 * Shared hit-test geometry.  Both the renderer and GameView use these rectangles so
 * the buttons you see are exactly the buttons you can tap.
 */
object UiLayout {

    private const val TAB_COUNT = 6

    fun menu(width: Float, height: Float): MenuLayout {
        val margin = height * 0.028f
        val icon = height * 0.088f
        val iconGap = height * 0.016f
        val pillHeight = height * 0.064f
        val pillTop = margin + (icon - pillHeight) / 2f

        // Header: currency on the left, wordmark on the right.
        val coinWidth = height * 0.150f
        val coinPill = RectF(margin, pillTop, margin + coinWidth, pillTop + pillHeight)
        val bestWidth = height * 0.190f
        val bestPill = RectF(
            coinPill.right + iconGap,
            pillTop,
            coinPill.right + iconGap + bestWidth,
            pillTop + pillHeight
        )
        val sound = RectF(
            bestPill.right + iconGap,
            margin,
            bestPill.right + iconGap + icon,
            margin + icon
        )

        // Vertical tab rail under the header on the left edge.
        val railWidth = height * 0.106f
        val railTop = height * 0.162f
        val tabHeight = height * 0.078f
        val tabGap = height * 0.008f
        val tabs = ArrayList<RectF>(TAB_COUNT)
        for (i in 0 until TAB_COUNT) {
            val top = railTop + i * (tabHeight + tabGap)
            tabs.add(RectF(margin, top, margin + railWidth, top + tabHeight))
        }

        val contentLeft = margin + railWidth + height * 0.024f
        val contentRight = width - margin
        val contentWidth = contentRight - contentLeft
        val contentTop = railTop

        // Course cards on the reading-first right column.
        val cardWidth = contentWidth * 0.285f
        val cardHeight = height * 0.190f
        val cardGap = height * 0.015f
        val biomeCards = ArrayList<RectF>(3)
        for (i in 0 until 3) {
            val top = contentTop + height * 0.012f + i * (cardHeight + cardGap)
            biomeCards.add(RectF(contentRight - cardWidth, top, contentRight, top + cardHeight))
        }

        // Garage: five wide cards, RTL order (best car first on the right).
        val garageGap = height * 0.012f
        val garageWidth = (contentWidth - garageGap * 4f) / 5f
        val garageTop = contentTop + height * 0.045f
        val garageHeight = height * 0.560f
        val garageCards = ArrayList<RectF>(5)
        for (i in 0 until 5) {
            val right = contentRight - i * (garageWidth + garageGap)
            garageCards.add(RectF(right - garageWidth, garageTop, right, garageTop + garageHeight))
        }

        val startWidth = width * 0.235f
        val startHeight = height * 0.096f
        val start = RectF(
            (width - startWidth) / 2f,
            height * 0.866f,
            (width + startWidth) / 2f,
            height * 0.866f + startHeight
        )

        // Profile: edit-name button inside the driver card.
        val driverCardWidth = contentWidth * 0.30f
        val driverLeft = contentRight - driverCardWidth
        val editName = RectF(
            driverLeft + driverCardWidth * 0.05f,
            contentTop + height * 0.030f,
            driverLeft + driverCardWidth * 0.32f,
            contentTop + height * 0.078f
        )

        // Settings: 2x2 quality chips plus a full-width "auto" chip below.
        val settingsCol = contentWidth * 0.455f
        val qualityLeft = contentRight - settingsCol + height * 0.025f
        val qualityRight = contentRight - height * 0.025f
        val qualityTop = contentTop + height * 0.095f
        val chipW = (qualityRight - qualityLeft - height * 0.016f) / 2f
        val chipH = height * 0.085f
        val qualityChips = ArrayList<RectF>(5)
        for (i in 0 until 4) {
            val col = i % 2
            val row = i / 2
            val left = qualityRight - (col + 1) * chipW - col * height * 0.016f
            val top = qualityTop + row * (chipH + height * 0.014f)
            qualityChips.add(RectF(left, top, left + chipW, top + chipH))
        }
        val autoTop = qualityTop + 2f * (chipH + height * 0.014f)
        qualityChips.add(RectF(qualityLeft, autoTop, qualityRight, autoTop + height * 0.062f))

        val leftColRight = contentLeft + contentWidth * 0.50f
        val sensitivityTop = contentTop + height * 0.398f
        val chipGap = height * 0.010f
        val sensW = (leftColRight - contentLeft - chipGap * 2f) / 3f
        val sensitivityChips = ArrayList<RectF>(3)
        for (i in 0 until 3) {
            val left = contentLeft + i * (sensW + chipGap)
            sensitivityChips.add(RectF(left, sensitivityTop, left + sensW, sensitivityTop + height * 0.075f))
        }

        val rowH = height * 0.078f
        val soundToggle = RectF(contentLeft, contentTop + height * 0.050f, leftColRight, contentTop + height * 0.050f + rowH)
        val hapticsToggle = RectF(contentLeft, contentTop + height * 0.145f, leftColRight, contentTop + height * 0.145f + rowH)
        val languageToggle = RectF(contentLeft, contentTop + height * 0.240f, leftColRight, contentTop + height * 0.240f + rowH)

        val resetTop = contentTop + height * 0.560f
        val resetW = (leftColRight - contentLeft - height * 0.012f) / 2f
        val resetTutorial = RectF(contentLeft, resetTop, contentLeft + resetW, resetTop + height * 0.072f)
        val resetProgress = RectF(
            contentLeft + resetW + height * 0.012f,
            resetTop,
            leftColRight,
            resetTop + height * 0.072f
        )

        // RTL paging: "previous" sits on the right, "next" on the left.
        val guidePrev = RectF(
            contentRight - height * 0.250f,
            height * 0.770f,
            contentRight - height * 0.040f,
            height * 0.770f + height * 0.062f
        )
        val guideNext = RectF(
            contentLeft + height * 0.040f,
            height * 0.770f,
            contentLeft + height * 0.250f,
            height * 0.770f + height * 0.062f
        )

        // Home: small driver card under the daily briefing, left of the course column.
        val homeProfile = RectF(
            contentLeft,
            height * 0.612f,
            contentRight - cardWidth - cardGap,
            height * 0.800f
        )

        return MenuLayout(
            tabs = tabs,
            biomeCards = biomeCards,
            garageCards = garageCards,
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
            resetTutorial = resetTutorial,
            resetProgress = resetProgress,
            guidePrev = guidePrev,
            guideNext = guideNext,
            homeProfile = homeProfile
        )
    }

    fun game(width: Float, height: Float): GameLayout {
        val margin = height * 0.032f
        val pauseSize = height * 0.095f
        val pause = RectF(
            margin,
            margin,
            margin + pauseSize,
            margin + pauseSize
        )

        val panelWidth = minOf(width * 0.44f, height * 1.05f)
        val panelHeight = height * 0.68f
        val panelLeft = (width - panelWidth) / 2f
        val panelTop = (height - panelHeight) / 2f
        val buttonWidth = panelWidth * 0.52f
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
        val soundSize = height * 0.07f
        val pauseSound = RectF(
            panelLeft + panelWidth - soundSize - height * 0.035f,
            panelTop + height * 0.03f,
            panelLeft + panelWidth - height * 0.035f,
            panelTop + height * 0.03f + soundSize
        )

        val crashWidth = width * 0.20f
        val crashHeight = height * 0.112f
        val crashGap = width * 0.024f
        val crashLeft = (width - (crashWidth * 2f + crashGap)) / 2f
        val crashTop = height * 0.735f
        val crashRestart = RectF(
            crashLeft,
            crashTop,
            crashLeft + crashWidth,
            crashTop + crashHeight
        )
        val crashMenu = RectF(
            crashLeft + crashWidth + crashGap,
            crashTop,
            crashLeft + crashWidth * 2f + crashGap,
            crashTop + crashHeight
        )

        // Analogue pedal sliders: tall tracks in the bottom corners, thumb friendly.
        val trackWidth = height * 0.112f
        val trackHeight = height * 0.455f
        val trackBottom = height - height * 0.048f
        val trackTop = trackBottom - trackHeight
        val brakeTrack = RectF(margin, trackTop, margin + trackWidth, trackBottom)
        val gasTrack = RectF(
            width - margin - trackWidth,
            trackTop,
            width - margin,
            trackBottom
        )

        return GameLayout(
            pause,
            pauseResume,
            pauseRestart,
            pauseMenu,
            pauseSound,
            crashRestart,
            crashMenu,
            brakeTrack,
            gasTrack
        )
    }
}
