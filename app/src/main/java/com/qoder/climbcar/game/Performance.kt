package com.qoder.climbcar.game

import kotlin.math.ceil

/**
 * Lightweight performance/battery telemetry used by Stage 11 gates and the debug
 * overlay. Frame storage is a preallocated ring buffer (no hot-loop allocation).
 */
class PerformanceTelemetry(private val capacity: Int = 180) {
    private val frames = FloatArray(capacity)
    private var count = 0
    private var cursor = 0
    var framesTotal: Long = 0
        private set
    var startupMs: Long = 0
        private set

    fun markStartup(ms: Long) {
        startupMs = ms.coerceAtLeast(0)
    }

    fun recordFrame(ms: Float) {
        val v = ms.coerceIn(0f, 500f)
        frames[cursor] = v
        cursor = (cursor + 1) % capacity
        if (count < capacity) count++
        framesTotal++
    }

    fun averageMs(): Float {
        if (count == 0) return 0f
        var sum = 0f
        for (i in 0 until count) sum += frames[i]
        return sum / count
    }

    fun p95Ms(): Float {
        if (count == 0) return 0f
        val copy = FloatArray(count)
        System.arraycopy(frames, 0, copy, 0, count)
        copy.sort()
        val index = ceil(count * 0.95f).toInt().coerceIn(1, count) - 1
        return copy[index]
    }

    fun reset() {
        count = 0
        cursor = 0
        framesTotal = 0
        startupMs = 0
    }

    companion object {
        fun ramUsedMb(): Long {
            val rt = Runtime.getRuntime()
            return (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)
        }

        /** Battery drain estimate in % per 10 min for given power draw/battery. */
        fun batteryPctPer10Min(powerMw: Float, batteryMah: Float, voltage: Float = 3.8f): Float {
            if (batteryMah <= 0f || voltage <= 0f) return 0f
            val whFor10Min = powerMw / 1000f * (10f / 60f)
            val batteryWh = batteryMah / 1000f * voltage
            return (whFor10Min / batteryWh * 100f).coerceAtLeast(0f)
        }
    }
}
