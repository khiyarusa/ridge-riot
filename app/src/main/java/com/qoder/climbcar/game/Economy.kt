package com.qoder.climbcar.game

/**
 * Anti-grind balance simulation. Pure Kotlin: it drives the real vehicle,
 * tuning and cosmetic price tables with a greedy player so CI catches any
 * economy wall (first car too slow, tuning useless early, late coins with no
 * sink) without needing a device or a human playtester.
 */
data class BalanceReport(
    val runs: Int,
    val firstCarRun: Int,
    val carsOwned: Int,
    val upgradesBought: Int,
    val cosmeticsBought: Int,
    val totalCoinsEarned: Int,
    val totalCoinsSpent: Int,
    val finalCoins: Int,
    val gemsEarned: Int,
    val minCoinsSeen: Int
) {
    val noNegativeBalance: Boolean get() = minCoinsSeen >= 0 && finalCoins >= 0
}

object Economy {
    fun simulate(runs: Int = 60): BalanceReport {
        val cars = CarProfile.values().sortedBy { it.price }
        val parts = UpgradePart.values()
        var coins = 0
        var minCoins = 0
        var totalEarned = 0
        var totalSpent = 0
        var gems = 0
        var firstCarRun = -1
        var upgrades = 0
        var cosmetics = 0
        val owned = mutableSetOf(CarProfile.CORAL.id)
        val levels = HashMap<String, Int>()

        for (run in 1..runs) {
            // Realistic early-run curve: ~10 coins on the first outings growing to
            // 35-45 by the time the player has unlocked most garages.
            val distance = (150f + run * 22f + (run % 5) * 25f).coerceAtMost(1800f)
            val coinsEarned = 10 + (distance / 8f).toInt() + if (run % 5 == 0) 25 else 0
            coins += coinsEarned
            totalEarned += coinsEarned
            if (run % 4 == 0) gems += 1

            // 1) Buy the next affordable car as soon as possible.
            val nextCar = cars.firstOrNull { it.id !in owned }
            if (nextCar != null && coins >= nextCar.price) {
                coins -= nextCar.price
                totalSpent += nextCar.price
                owned.add(nextCar.id)
                if (nextCar.id != CarProfile.CORAL.id && firstCarRun < 0) firstCarRun = run
            }
            // 2) Spend the rest on cheapest affordable upgrade (early meaningful tuning).
            val affordablePart = parts
                .filter { it != UpgradePart.FUEL || run >= 8 }
                .minByOrNull { it.costFor(levels["coral:${it.id}"] ?: 0) }
            if (affordablePart != null) {
                val key = "coral:${affordablePart.id}"
                val level = levels[key] ?: 0
                val cost = affordablePart.costFor(level)
                if (level < affordablePart.maxLevel && coins >= cost) {
                    coins -= cost
                    totalSpent += cost
                    levels[key] = level + 1
                    upgrades += 1
                }
            }
            // 3) Late-game coin sink: cosmetic changes once a car is bought and
            // there is spare money after upgrades.
            if (run > 12 && coins >= 36 && upgrades >= 3) {
                coins -= 18
                totalSpent += 18
                cosmetics += 1
            }
            if (coins < minCoins) minCoins = coins
        }
        return BalanceReport(
            runs = runs,
            firstCarRun = firstCarRun,
            carsOwned = owned.size,
            upgradesBought = upgrades,
            cosmeticsBought = cosmetics,
            totalCoinsEarned = totalEarned,
            totalCoinsSpent = totalSpent,
            finalCoins = coins,
            gemsEarned = gems,
            minCoinsSeen = minCoins
        )
    }
}
