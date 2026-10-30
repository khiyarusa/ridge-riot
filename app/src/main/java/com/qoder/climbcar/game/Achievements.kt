package com.qoder.climbcar.game

/** What a badge measures.  Values come from the persistent player profile. */
enum class AchievementMetric {
    BEST,
    RUNS,
    COINS_EARNED,
    DISTANCE_TOTAL,
    AIR_TIME,
    JUMPS,
    FLIPS,
    CARS,
    GOALS,
    TOP_SPEED
}

data class AchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val metric: AchievementMetric,
    val target: Float,
    val reward: Int,
    val badge: String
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
    val topSpeedKmh: Float = 0f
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
        AchievementDef("best_100", "پای اول", "۱۰۰ متر رو یه‌نفس بزن.", AchievementMetric.BEST, 100f, 5, "۱۰۰"),
        AchievementDef("best_500", "کوهنورد", "به ۵۰۰ متر برس.", AchievementMetric.BEST, 500f, 15, "۵۰۰"),
        AchievementDef("best_1000", "خط‌الرأس", "۱ کیلومتر کامل. جدی می‌گی؟", AchievementMetric.BEST, 1000f, 30, "۱k"),
        AchievementDef("best_2000", "بیمار راه", "۲ کیلومتر بدون اینکه بمیری.", AchievementMetric.BEST, 2000f, 60, "۲k"),
        AchievementDef("runs_10", "معتاد", "۱۰ دور بازی کن.", AchievementMetric.RUNS, 10f, 10, "۱۰"),
        AchievementDef("runs_50", "جاودانه", "۵۰ دور. دیگه برو بیرون یه هوایی بخور.", AchievementMetric.RUNS, 50f, 30, "۵۰"),
        AchievementDef("coins_100", "جیب‌بر", "۱۰۰ سکه جمع کن.", AchievementMetric.COINS_EARNED, 100f, 12, "۱۰۰"),
        AchievementDef("coins_500", "پول‌دار", "۵۰۰ سکه. حالا برو یه ماشین بخر.", AchievementMetric.COINS_EARNED, 500f, 40, "۵۰۰"),
        AchievementDef("air_60", "پرحرف", "۶۰ ثانیه جمع پرواز کن.", AchievementMetric.AIR_TIME, 60f, 20, "۶۰"),
        AchievementDef("jumps_50", "پرش‌کار", "۵۰ پرش ثبت کن.", AchievementMetric.JUMPS, 50f, 20, "۵۰"),
        AchievementDef("flips_10", "گردان", "۱۰ چرخش هوایی بزن.", AchievementMetric.FLIPS, 10f, 20, "۱۰"),
        AchievementDef("cars_all", "کلکسیونر", "همه ماشین‌های گاراژ رو بخر.", AchievementMetric.CARS, CarProfile.values().size.toFloat(), 45, "★"),
        AchievementDef("goals_3", "فاتح", "هر سه هدف محیط‌ها رو بزن.", AchievementMetric.GOALS, 3f, 35, "۳"),
        AchievementDef("speed_80", "موشک", "به ۸۰ کیلومتر بر ساعت برس.", AchievementMetric.TOP_SPEED, 80f, 20, "۸۰")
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
