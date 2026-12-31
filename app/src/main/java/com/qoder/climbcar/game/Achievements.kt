package com.qoder.climbcar.game

/** What a badge measures. Values come from the persistent player profile. */
enum class AchievementMetric {
    BEST, RUNS, COINS_EARNED, DISTANCE_TOTAL, AIR_TIME, JUMPS, FLIPS, CARS, GOALS, TOP_SPEED, GEMS, STARS, CUP
}

data class AchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val metric: AchievementMetric,
    val target: Float,
    val reward: Int,
    val badge: String,
    val gems: Int = 1
)

data class PlayerStats(
    val best: Float = 0f,
    val runs: Int = 0,
    val coinsEarned: Int = 0,
    val totalDistance: Float = 0f,
    val totalAirTime: Float = 0f,
    val totalJumps: Int = 0,
    val totalFlips: Int = 0,
    val carsOwned: Int = 1,
    val goalsCompleted: Int = 0,
    val topSpeedKmh: Float = 0f,
    val gemsEarned: Int = 0,
    val stageStars: Int = 0,
    val cupTrophies: Int = 0
)

data class AchievementState(
    val def: AchievementDef,
    val value: Float,
    val unlocked: Boolean,
    val claimed: Boolean
) {
    val progress: Float
        get() = if (def.target <= 0f) 1f else (value / def.target).coerceIn(0f, 1f)
}

object Achievements {

    val ALL: List<AchievementDef> = listOf(
        AchievementDef("best_100", "پای اول", "۱۰۰ متر رو یه\u200cنفس بزن.", AchievementMetric.BEST, 100f, 5, "۱۰۰", 1),
        AchievementDef("best_500", "کوهنورد", "به ۵۰۰ متر برس.", AchievementMetric.BEST, 500f, 15, "۵۰۰", 1),
        AchievementDef("best_1000", "خط\u200cالرأس", "۱ کیلومتر کامل. جدی می\u200cگی؟", AchievementMetric.BEST, 1000f, 30, "۱k", 1),
        AchievementDef("best_2000", "بیمار راه", "۲ کیلومتر بدون اینکه بمیری.", AchievementMetric.BEST, 2000f, 60, "۲k", 3),
        AchievementDef("runs_10", "معتاد", "۱۰ دور بازی کن.", AchievementMetric.RUNS, 10f, 10, "۱۰", 1),
        AchievementDef("runs_50", "جاودانه", "۵۰ دور. دیگه برو بیرون یه هوایی بخور.", AchievementMetric.RUNS, 50f, 30, "۵۰", 1),
        AchievementDef("coins_100", "جیب\u200cبر", "۱۰۰ سکه جمع کن.", AchievementMetric.COINS_EARNED, 100f, 12, "۱۰۰", 1),
        AchievementDef("coins_500", "پول\u200cدار", "۵۰۰ سکه. حالا برو یه ماشین بخر.", AchievementMetric.COINS_EARNED, 500f, 40, "۵۰۰", 2),
        AchievementDef("air_60", "پرحرف", "۶۰ ثانیه جمع پرواز کن.", AchievementMetric.AIR_TIME, 60f, 20, "۶۰", 1),
        AchievementDef("jumps_50", "پرش\u200cکار", "۵۰ پرش ثبت کن.", AchievementMetric.JUMPS, 50f, 20, "۵۰", 1),
        AchievementDef("flips_10", "گردان", "۱۰ چرخش هوایی بزن.", AchievementMetric.FLIPS, 10f, 20, "۱۰", 1),
        AchievementDef("cars_all", "کلکسیونر", "همه ماشین\u200cهای گاراژ رو بخر.", AchievementMetric.CARS, 12f, 45, "★", 2),
        AchievementDef("goals_3", "فاتح", "هر سه هدف محیط\u200cها رو بزن.", AchievementMetric.GOALS, 3f, 35, "۳", 1),
        AchievementDef("speed_80", "موشک", "به ۸۰ کیلومتر بر ساعت برس.", AchievementMetric.TOP_SPEED, 80f, 20, "۸۰", 1),
        AchievementDef("best_50", "اولین گاز", "۵۰ متر اول رو بزن.", AchievementMetric.BEST, 50f, 4, "✦", 1),
        AchievementDef("best_150", "تپه\u200cنورد", "به ۱۵۰ متر برس.", AchievementMetric.BEST, 150f, 8, "◆", 1),
        AchievementDef("best_250", "بالای تپه", "۲۵۰ متر رو رد کن.", AchievementMetric.BEST, 250f, 12, "▲", 1),
        AchievementDef("best_750", "کوه\u200cبلند", "۷۵۰ متر بی\u200cوقفه.", AchievementMetric.BEST, 750f, 25, "◆", 1),
        AchievementDef("best_1500", "قله\u200cنشین", "۱٫۵ کیلومتر رو فتح کن.", AchievementMetric.BEST, 1500f, 50, "✶", 2),
        AchievementDef("runs_1", "اولین دور", "یک دور کامل بازی کن.", AchievementMetric.RUNS, 1f, 2, "●", 1),
        AchievementDef("runs_5", "گرم\u200cشدن", "۵ دور بازی کن.", AchievementMetric.RUNS, 5f, 6, "●", 1),
        AchievementDef("runs_25", "جدی شدی", "۲۵ دور بازی کن.", AchievementMetric.RUNS, 25f, 18, "●", 1),
        AchievementDef("runs_100", "افسانه\u200cی راه", "۱۰۰ دور بازی کن.", AchievementMetric.RUNS, 100f, 55, "♛", 2),
        AchievementDef("coins_50", "خرده\u200cپول", "۵۰ سکه جمع کن.", AchievementMetric.COINS_EARNED, 50f, 8, "●", 1),
        AchievementDef("coins_250", "پول\u200cجمع\u200cکن", "۲۵۰ سکه جمع کن.", AchievementMetric.COINS_EARNED, 250f, 20, "●", 1),
        AchievementDef("coins_1000", "سرمایه\u200cدار", "۱۰۰۰ سکه جمع کن.", AchievementMetric.COINS_EARNED, 1000f, 45, "◆", 2),
        AchievementDef("coins_2500", "گنج\u200cدار", "۲۵۰۰ سکه جمع کن.", AchievementMetric.COINS_EARNED, 2500f, 70, "◆", 3),
        AchievementDef("coins_5000", "سلطان سکه", "۵۰۰۰ سکه جمع کن.", AchievementMetric.COINS_EARNED, 5000f, 100, "♛", 5),
        AchievementDef("dist_1000", "جاده\u200cپیما", "۱۰۰۰ متر مجموع مسیر.", AchievementMetric.DISTANCE_TOTAL, 1000f, 15, "▲", 1),
        AchievementDef("dist_5000", "سفرنامه", "۵۰۰۰ متر مجموع مسیر.", AchievementMetric.DISTANCE_TOTAL, 5000f, 35, "▲", 1),
        AchievementDef("dist_10000", "بی\u200cباک", "۱۰ کیلومتر مجموع مسیر.", AchievementMetric.DISTANCE_TOTAL, 10000f, 65, "✶", 3),
        AchievementDef("air_10", "پرواز کوتاه", "۱۰ ثانیه جمع پرواز کن.", AchievementMetric.AIR_TIME, 10f, 8, "✦", 1),
        AchievementDef("air_30", "بال\u200cدار", "۳۰ ثانیه جمع پرواز کن.", AchievementMetric.AIR_TIME, 30f, 15, "✦", 1),
        AchievementDef("air_120", "هوایی", "۱۲۰ ثانیه جمع پرواز کن.", AchievementMetric.AIR_TIME, 120f, 35, "✶", 1),
        AchievementDef("jumps_10", "پرش\u200cباز", "۱۰ پرش ثبت کن.", AchievementMetric.JUMPS, 10f, 8, "▲", 1),
        AchievementDef("jumps_100", "پرش\u200cبلند", "۱۰۰ پرش ثبت کن.", AchievementMetric.JUMPS, 100f, 28, "▲", 1),
        AchievementDef("jumps_250", "قهرمان پرش", "۲۵۰ پرش ثبت کن.", AchievementMetric.JUMPS, 250f, 45, "★", 2),
        AchievementDef("flips_1", "چرخ اول", "اولین چرخش هوایی.", AchievementMetric.FLIPS, 1f, 6, "◆", 1),
        AchievementDef("flips_5", "چرخ\u200cزن", "۵ چرخش هوایی بزن.", AchievementMetric.FLIPS, 5f, 12, "◆", 1),
        AchievementDef("flips_25", "مدارگرد", "۲۵ چرخش هوایی بزن.", AchievementMetric.FLIPS, 25f, 28, "✶", 1),
        AchievementDef("flips_50", "آسمان\u200cگرد", "۵۰ چرخش هوایی بزن.", AchievementMetric.FLIPS, 50f, 45, "♛", 2),
        AchievementDef("speed_40", "تازه\u200cکار سرعت", "به ۴۰ کیلومتر بر ساعت برس.", AchievementMetric.TOP_SPEED, 40f, 6, "●", 1),
        AchievementDef("speed_60", "تندرو", "به ۶۰ کیلومتر بر ساعت برس.", AchievementMetric.TOP_SPEED, 60f, 12, "●", 1),
        AchievementDef("speed_100", "تیزپا", "به ۱۰۰ کیلومتر بر ساعت برس.", AchievementMetric.TOP_SPEED, 100f, 30, "▲", 1),
        AchievementDef("speed_120", "رعد", "به ۱۲۰ کیلومتر بر ساعت برس.", AchievementMetric.TOP_SPEED, 120f, 45, "✶", 2),
        AchievementDef("goals_1", "هدف\u200cزن", "یک هدف محیط رو بزن.", AchievementMetric.GOALS, 1f, 10, "◆", 1),
        AchievementDef("goals_8", "جهان\u200cگرد", "هر هشت هدف محیط\u200cها رو بزن.", AchievementMetric.GOALS, 8f, 60, "♛", 3),
        AchievementDef("gems_10", "برلیان", "۱۰ الماس بگیر.", AchievementMetric.GEMS, 10f, 12, "◆", 1),
        AchievementDef("gems_50", "جواهر", "۵۰ الماس بگیر.", AchievementMetric.GEMS, 50f, 30, "✶", 1),
        AchievementDef("gems_200", "گنجینه", "۲۰۰ الماس بگیر.", AchievementMetric.GEMS, 200f, 70, "♛", 3),
        AchievementDef("stars_10", "ستاره\u200cچین", "۱۰ ستاره مرحله بگیر.", AchievementMetric.STARS, 10f, 20, "★", 1),
        AchievementDef("stars_25", "ستاره\u200cباران", "۲۵ ستاره مرحله بگیر.", AchievementMetric.STARS, 25f, 40, "★", 2),
        AchievementDef("stars_40", "آسمان پرستاره", "۴۰ ستاره مرحله بگیر.", AchievementMetric.STARS, 40f, 65, "★", 3),
        AchievementDef("cup_1", "جام اول", "یک جام قهرمانی بگیر.", AchievementMetric.CUP, 1f, 25, "♛", 1),
        AchievementDef("cup_4", "جام\u200cآور", "چهار جام قهرمانی بگیر.", AchievementMetric.CUP, 4f, 55, "♛", 2),
    )

    fun valueFor(metric: AchievementMetric, stats: PlayerStats): Float = when (metric) {
        AchievementMetric.BEST -> stats.best
        AchievementMetric.RUNS -> stats.runs.toFloat()
        AchievementMetric.COINS_EARNED -> stats.coinsEarned.toFloat()
        AchievementMetric.DISTANCE_TOTAL -> stats.totalDistance
        AchievementMetric.AIR_TIME -> stats.totalAirTime
        AchievementMetric.JUMPS -> stats.totalJumps.toFloat()
        AchievementMetric.FLIPS -> stats.totalFlips.toFloat()
        AchievementMetric.CARS -> stats.carsOwned.toFloat()
        AchievementMetric.GOALS -> stats.goalsCompleted.toFloat()
        AchievementMetric.TOP_SPEED -> stats.topSpeedKmh
        AchievementMetric.GEMS -> stats.gemsEarned.toFloat()
        AchievementMetric.STARS -> stats.stageStars.toFloat()
        AchievementMetric.CUP -> stats.cupTrophies.toFloat()
    }

    fun isUnlocked(def: AchievementDef, stats: PlayerStats): Boolean =
        valueFor(def.metric, stats) >= def.target

    fun states(stats: PlayerStats, claimedIds: Set<String>): List<AchievementState> =
        ALL.map { def ->
            val value = valueFor(def.metric, stats)
            AchievementState(
                def = def,
                value = value,
                unlocked = value >= def.target,
                claimed = claimedIds.contains(def.id)
            )
        }

    fun unlockedCount(stats: PlayerStats): Int = ALL.count { isUnlocked(it, stats) }
}
