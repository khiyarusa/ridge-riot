package com.qoder.climbcar.game

/** A coin reward earned during a run: either a 100 m milestone or the biome goal. */
class RunReward(
    val meters: Int,
    val coins: Int,
    val isGoal: Boolean
)

/**
 * Tracks distance milestones and the one-per-run biome goal.  Pure Kotlin so the
 * reward rules can be unit tested without Android.
 */
class RunGoals(
    val goalDistance: Float,
    val goalReward: Int,
    val milestoneStep: Float = 100f,
    val milestoneReward: Int = 3
) {
    private var nextMilestone = milestoneStep
    var goalReached = false
        private set
    var milestoneCount = 0
        private set
    var coinsAwarded = 0
        private set

    fun reset() {
        nextMilestone = milestoneStep
        goalReached = false
        milestoneCount = 0
        coinsAwarded = 0
    }

    /** Progress in 0..1 towards the biome goal. */
    fun progress(distance: Float): Float {
        if (goalDistance <= 0f) return 1f
        return (distance / goalDistance).coerceIn(0f, 1f)
    }

    /** Cheap allocation-free check before [collect] on every frame. */
    fun pending(distance: Float): Boolean =
        distance >= nextMilestone || (!goalReached && goalDistance > 0f && distance >= goalDistance)

    fun collect(distance: Float): List<RunReward> {
        val rewards = ArrayList<RunReward>(2)

        while (distance >= nextMilestone) {
            val meters = nextMilestone.toInt()
            // The goal reward replaces the milestone popup when they land together.
            val goalHere = !goalReached && kotlin.math.abs(nextMilestone - goalDistance) < 1f
            if (!goalHere) {
                rewards.add(RunReward(meters, milestoneReward, isGoal = false))
                milestoneCount += 1
                coinsAwarded += milestoneReward
            }
            nextMilestone += milestoneStep
        }

        if (!goalReached && goalDistance > 0f && distance >= goalDistance) {
            goalReached = true
            rewards.add(RunReward(goalDistance.toInt(), goalReward, isGoal = true))
            coinsAwarded += goalReward
        }

        return rewards
    }
}
