package com.qoder.climbcar.render

/**
 * Frame-budget governor: tracks a smoothed frame time, applies hysteresis before
 * changing the automatic quality level, and exposes the 120 Hz frame budget
 * path (8 ms for HIGH/ULTRA on a 110 Hz+ display).
 */
class FrameGovernor {
    var emaMs: Float = 16.6f
    var displayHz: Float = 60f
    private var slowFrames = 0
    private var fastFrames = 0
    var changes: Int = 0
        private set

    fun frameBudgetMs(level: QualityLevel): Long {
        if (displayHz >= 110f && QualityLevel.supports120(level, displayHz)) return 8L
        return level.targetFrameMs
    }

    fun sleepMs(elapsedMs: Long, level: QualityLevel): Long =
        (frameBudgetMs(level) - elapsedMs).coerceAtLeast(0L)

    /**
     * Observe one rendered frame. Returns -1 to step quality down, +1 to step
     * up, or 0 for no change. Requires 35 slow frames (>1.35× budget) or 150
     * fast frames (<0.58× budget) so a single spike never flips the preset.
     */
    fun observe(frameMs: Long, level: QualityLevel, auto: Boolean): Int {
        val sample = frameMs.coerceIn(1L, 250L).toFloat()
        emaMs = emaMs * 0.90f + sample * 0.10f
        if (!auto) {
            slowFrames = 0
            fastFrames = 0
            return 0
        }
        val budget = frameBudgetMs(level).toFloat()
        val values = QualityLevel.values()
        val index = values.indexOf(level)
        if (emaMs > budget * 1.35f) {
            fastFrames = 0
            slowFrames++
            if (slowFrames >= 35 && index > 0) {
                slowFrames = 0
                changes++
                return -1
            }
        } else if (emaMs < budget * 0.58f) {
            slowFrames = 0
            fastFrames++
            if (fastFrames >= 150 && index < values.lastIndex) {
                fastFrames = 0
                changes++
                return 1
            }
        } else {
            slowFrames = 0
            fastFrames = 0
        }
        return 0
    }
}
