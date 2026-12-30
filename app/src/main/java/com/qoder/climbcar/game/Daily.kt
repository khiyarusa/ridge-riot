package com.qoder.climbcar.game

import com.qoder.climbcar.i18n.Loc
import java.util.Locale

/**
 * One deterministic challenge per UTC day.  The same day always produces the same
 * target on every device, with no server and no extra assets.
 */
enum class DailyType {
    DISTANCE,
    COINS,
    AIR,
    SPEED
}

data class DailyChallenge(
    val day: Long,
    val type: DailyType,
    val target: Float,
    val reward: Int,
    val title: String,
    val hint: String
) {
    fun progressOf(distance: Float, runCoins: Int, airTime: Float, topSpeedKmh: Float): Float =
        when (type) {
            DailyType.DISTANCE -> distance
            DailyType.COINS -> runCoins.toFloat()
            DailyType.AIR -> airTime
            DailyType.SPEED -> topSpeedKmh
        }

    fun formatTarget(): String = when (type) {
        DailyType.DISTANCE -> Loc.pick("${target.toInt()} متر", "${target.toInt()} m")
        DailyType.COINS -> Loc.pick("${target.toInt()} سکه", "${target.toInt()} coins")
        DailyType.AIR -> Loc.pick("${target.toInt()} ثانیه", "${target.toInt()} s")
        DailyType.SPEED -> "${target.toInt()} km/h"
    }

    fun formatValue(value: Float): String = when (type) {
        DailyType.DISTANCE -> Loc.pick("${value.toInt()}/${target.toInt()} متر", "${value.toInt()}/${target.toInt()} m")
        DailyType.COINS -> Loc.pick("${value.toInt()}/${target.toInt()} سکه", "${value.toInt()}/${target.toInt()} coins")
        DailyType.AIR -> {
            val v = FaNumber.oneDecimal(value)
            Loc.pick("$v/${target.toInt()} ثانیه", "$v/${target.toInt()} s")
        }
        DailyType.SPEED -> "${value.toInt()}/${target.toInt()} km/h"
    }
}

/** Snapshot handed to the menu; the store owns the persistence. */
data class DailySnapshot(
    val challenge: DailyChallenge,
    val best: Float,
    val claimed: Boolean
) {
    val done: Boolean get() = best >= challenge.target
    val progress: Float
        get() = if (challenge.target <= 0f) 1f else (best / challenge.target).coerceIn(0f, 1f)
}

/**
 * Tiny helper for game-layer formatting without pulling in the Android-aware [Fa].
 */
object FaNumber {
    fun oneDecimal(value: Float): String {
        if (Loc.english) return String.format(Locale.US, "%.1f", value)
        val rounded = kotlin.math.round(value * 10f) / 10f
        val whole = rounded.toInt()
        val fraction = kotlin.math.round((rounded - whole) * 10f).toInt()
        val digits = charArrayOf(
            '۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹'
        )
        val wholeText = whole.toString().map { digits[it - '0'] }.joinToString("")
        return "$wholeText٫${digits[fraction.coerceIn(0, 9)]}"
    }
}

object Daily {

    private val TYPE_CYCLE = arrayOf(
        DailyType.DISTANCE,
        DailyType.COINS,
        DailyType.AIR,
        DailyType.DISTANCE,
        DailyType.SPEED,
        DailyType.COINS,
        DailyType.AIR
    )

    fun todayEpochDay(nowMillis: Long = System.currentTimeMillis()): Long = nowMillis / 86_400_000L

    /** Deterministic hash so the challenge cannot drift between launches. */
    fun of(day: Long): DailyChallenge {
        val seed = (day * 1_103_515_245L + 12_345L) and 0x7FFF_FFFFL
        val type = TYPE_CYCLE[(seed % TYPE_CYCLE.size).toInt()]
        val roll = ((seed / 7L) % 5L).toInt()
        val rewardRoll = ((seed / 31L) % 4L).toInt()
        val reward = 18 + rewardRoll * 7
        return when (type) {
            DailyType.DISTANCE -> {
                val target = 260f + roll * 60f
                DailyChallenge(
                    day = day,
                    type = type,
                    target = target,
                    reward = reward,
                    title = Loc.pick(
                        "امروز ${target.toInt()} متر بزن",
                        "Ride ${target.toInt()} m today"
                    ),
                    hint = Loc.pick(
                        "یه دور تمیز، بدون داغونی. جایزه‌ش ${reward} سکه‌ست.",
                        "One clean run, no crashes. Pays ${reward} coins."
                    )
                )
            }

            DailyType.COINS -> {
                val target = 18f + roll * 6f
                DailyChallenge(
                    day = day,
                    type = type,
                    target = target,
                    reward = reward,
                    title = Loc.pick(
                        "امروز ${target.toInt()} سکه بچسبون",
                        "Grab ${target.toInt()} coins today"
                    ),
                    hint = Loc.pick(
                        "مسیرهای طلایی رو دنبال کن؛ ${reward} سکه جایزه داره.",
                        "Follow the golden trails; ${reward} coins reward."
                    )
                )
            }

            DailyType.AIR -> {
                val target = 7f + roll * 2f
                DailyChallenge(
                    day = day,
                    type = type,
                    target = target,
                    reward = reward,
                    title = Loc.pick(
                        "امروز ${target.toInt()} ثانیه پرواز کن",
                        "Fly for ${target.toInt()} s today"
                    ),
                    hint = Loc.pick(
                        "جمع پرش‌های یک دور. ${reward} سکه منتظرته.",
                        "Total air time in one run. ${reward} coins waiting."
                    )
                )
            }

            DailyType.SPEED -> {
                val target = 62f + roll * 5f
                DailyChallenge(
                    day = day,
                    type = type,
                    target = target,
                    reward = reward,
                    title = Loc.pick(
                        "امروز به ${target.toInt()} کیلومتر برس",
                        "Hit ${target.toInt()} km/h today"
                    ),
                    hint = Loc.pick(
                        "سرعت لحظه‌ای، یه بار هم کافیه. ${reward} سکه جایزه.",
                        "Peak speed, once is enough. ${reward} coins reward."
                    )
                )
            }
        }
    }
}
