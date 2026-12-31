package com.qoder.climbcar.game

import com.qoder.climbcar.i18n.Loc

/** Stage 05 game modes. All are offline and deterministic for a given seed/day. */
enum class GameMode(val id: String, val label: String, val labelEn: String) {
    ENDLESS("endless", "کلاسیک", "Endless"),
    STAGE("stage", "نردبان مرحله", "Stage ladder"),
    DAILY("daily", "چالش روزانه", "Daily challenge"),
    WEEKLY("weekly", "چالش هفتگی", "Weekly challenge"),
    COIN_RUSH("coinrush", "هجوم سکه", "Coin rush"),
    SURVIVAL("survival", "بقا", "No-crash survival"),
    CUP("cup", "جام قهرمانی", "Championship cup"),
    FUEL_NITRO("fuelnitro", "سوخت و نیترو", "Fuel & nitro");

    companion object {
        fun byId(id: String?): GameMode = values().firstOrNull { it.id == id } ?: ENDLESS
    }
}

data class ModeConfig(
    val mode: GameMode,
    val description: String,
    val descriptionEn: String,
    val fuelEnabled: Boolean,
    val nitroEnabled: Boolean,
    val timeLimit: Float,
    val targetDistance: Float,
    val rewardMultiplier: Float,
    val starLadder: Boolean
)

object ModeRules {
    const val COIN_RUSH_SECONDS = 35f
    const val SURVIVAL_TARGET = 600f
    const val CUP_TARGET = 420f
    const val NITRO_BOOST = 1.35f
    const val NITRO_DRAIN = 30f
    const val NITRO_REFILL = 42f

    fun config(mode: GameMode): ModeConfig = when (mode) {
        GameMode.ENDLESS -> ModeConfig(
            mode, "دور آزاد بی‌پایان با باک سوخت", "Classic open-ended run with a fuel tank",
            fuelEnabled = true, nitroEnabled = false, timeLimit = 0f,
            targetDistance = 0f, rewardMultiplier = 1f, starLadder = false
        )
        GameMode.STAGE -> ModeConfig(
            mode, "پنج پله ستاره‌دار برای هر محیط", "Five star-rated steps per biome",
            fuelEnabled = true, nitroEnabled = false, timeLimit = 0f,
            targetDistance = 0f, rewardMultiplier = 1.1f, starLadder = true
        )
        GameMode.DAILY -> ModeConfig(
            mode, "چالش یکتای هر روز میلادی", "One deterministic challenge per UTC day",
            fuelEnabled = true, nitroEnabled = false, timeLimit = 0f,
            targetDistance = 0f, rewardMultiplier = 1f, starLadder = false
        )
        GameMode.WEEKLY -> ModeConfig(
            mode, "چالش هفت‌روزه با جایزه بزرگ‌تر", "Seven-day challenge with a bigger payout",
            fuelEnabled = true, nitroEnabled = false, timeLimit = 0f,
            targetDistance = 0f, rewardMultiplier = 1f, starLadder = false
        )
        GameMode.COIN_RUSH -> ModeConfig(
            mode, "۳۵ ثانیه‌ای؛ دو برابر سکه و گاز تمام", "35 seconds; double coins and full throttle",
            fuelEnabled = false, nitroEnabled = false, timeLimit = COIN_RUSH_SECONDS,
            targetDistance = 0f, rewardMultiplier = 2f, starLadder = false
        )
        GameMode.SURVIVAL -> ModeConfig(
            mode, "بدون داغونی تا ۶۰۰ متر", "No crash up to 600 m",
            fuelEnabled = true, nitroEnabled = false, timeLimit = 0f,
            targetDistance = SURVIVAL_TARGET, rewardMultiplier = 1.5f, starLadder = false
        )
        GameMode.CUP -> ModeConfig(
            mode, "چهار دور قهرمانی؛ هدف هر دور ۴۲۰ متر", "Four cup rounds; 420 m target per round",
            fuelEnabled = true, nitroEnabled = false, timeLimit = 0f,
            targetDistance = CUP_TARGET, rewardMultiplier = 1.75f, starLadder = false
        )
        GameMode.FUEL_NITRO -> ModeConfig(
            mode, "باک سوخت + کپسول نیترو و بوست", "Fuel tank + nitro cans and boost",
            fuelEnabled = true, nitroEnabled = true, timeLimit = 0f,
            targetDistance = 0f, rewardMultiplier = 1.25f, starLadder = false
        )
    }
}

/** Four-round championship cup with deterministic biome order and rewards. */
data class CupRound(val index: Int, val biomeId: String, val target: Float, val reward: Int)

object Cup {
    val ROUNDS: List<CupRound> = listOf(
        CupRound(0, "meadow", 420f, 35),
        CupRound(1, "desert", 520f, 50),
        CupRound(2, "canyon", 620f, 70),
        CupRound(3, "volcano", 720f, 95)
    )

    fun roundFor(index: Int): CupRound = ROUNDS[index.coerceIn(0, ROUNDS.lastIndex)]

    fun passed(index: Int, distance: Float): Boolean = distance >= roundFor(index).target
}

/** One deterministic weekly challenge per ISO-style 7-day UTC bucket. */
object Weekly {
    fun weekIndex(epochDay: Long): Long = Math.floorDiv(epochDay, 7L)

    fun of(epochDay: Long): DailyChallenge {
        val week = weekIndex(epochDay)
        val base = Daily.of((week and 0x7FFFFFFFL) * 7L + 41L)
        val reward = base.reward * 2
        return base.copy(
            day = week,
            reward = reward,
            title = Loc.pick(
                "چالش هفته: ${base.formatTarget()}",
                "Weekly challenge: ${base.formatTarget()}"
            ),
            hint = Loc.pick(
                "تا آخر هفته تمومش کن؛ جایزه ${reward} سکه‌ست.",
                "Finish it before the week resets; pays ${reward} coins."
            )
        )
    }
}
