package com.qoder.climbcar.game

import com.qoder.climbcar.save.SaveCodec
import kotlin.math.abs
import kotlin.random.Random

/** One editor control point: world x and elevation (positive = uphill). */
data class TrackPoint(val x: Float, val height: Float)

/**
 * Offline user-authored track. Bounded so every generated course is traversable
 * by the base car and can never overflow the physics or renderer.
 */
data class CustomTrack(
    val name: String,
    val biomeId: String,
    val seed: Int,
    val points: List<TrackPoint>,
    val coins: List<Float>
) {
    val biome: Biome get() = Biome.byId(biomeId)
    val length: Float get() = points.lastOrNull()?.x ?: 0f

    companion object {
        val MIN_POINTS = 8
        val MAX_POINTS = 40
        val MIN_X = 8f
        val MAX_X = 900f
        val MIN_SPACING = 8f
        val MAX_SPACING = 36f
        val MIN_HEIGHT = -6f
        val MAX_HEIGHT = 10f

        fun defaultTrack(biome: Biome = Biome.MEADOW): CustomTrack {
            val points = ArrayList<TrackPoint>()
            var x = 12f
            var i = 0
            while (points.size < 14) {
                val h = when {
                    points.size < 3 -> 0f
                    else -> 1.2f + 2.0f * kotlin.math.sin(i * 0.9f) + if (i % 5 == 3) 2.2f else 0f
                }
                points.add(TrackPoint(x, h.coerceIn(MIN_HEIGHT, MAX_HEIGHT)))
                x += 22f
                i++
            }
            val coins = ArrayList<Float>()
            val endX = points.last().x
            var cx = 28f
            while (cx < endX - 6f) {
                coins.add(cx)
                cx += 18f
            }
            return CustomTrack("مسیر من", biome.id, 4242, points, coins)
        }

        /** Deterministic valid track generator used by tests and editor packs. */
        fun randomValid(seed: Int, biome: Biome = Biome.MEADOW): CustomTrack {
            val r = Random(seed)
            val count = r.nextInt(10, 19)
            val pts = ArrayList<TrackPoint>()
            var x = 12f
            var h = 0f
            for (i in 0 until count) {
                if (i > 0) x += r.nextInt(14, 27).toFloat()
                h = if (i < 3) 0f else (h + r.nextFloat() * 3.6f - 1.8f).coerceIn(-3.5f, 6.5f)
                pts.add(TrackPoint(x, h))
            }
            val coins = ArrayList<Float>()
            var cx = pts.first().x + 10f
            while (cx < pts.last().x - 5f) {
                coins.add(cx)
                cx += 16f
            }
            return CustomTrack("مسیر $seed", biome.id, seed, pts, coins)
        }
    }

    /** Returns a list of human-readable validation errors (empty means valid). */
    fun validate(): List<String> {
        val errors = ArrayList<String>()
        if (points.size !in MIN_POINTS..MAX_POINTS) errors.add("points=${points.size} outside $MIN_POINTS..$MAX_POINTS")
        if (points.isEmpty()) return errors
        if (points.first().x < MIN_X) errors.add("first x too small")
        if (points.first().x > 20f) errors.add("start must stay near origin")
        if (abs(points.first().height) > 0.001f) errors.add("start must be flat")
        if (points.size >= 3 && (abs(points[1].height) > 0.01f || abs(points[2].height) > 0.5f)) errors.add("launch area must be gentle")
        for (i in points.indices) {
            val p = points[i]
            if (!p.x.isFinite() || !p.height.isFinite()) errors.add("non-finite point $i")
            if (p.x < 0f || p.x > MAX_X) errors.add("x out of range at $i:${p.x}")
            if (p.height !in MIN_HEIGHT..MAX_HEIGHT) errors.add("height out of range at $i:${p.height}")
            if (i > 0) {
                val dx = p.x - points[i - 1].x
                if (dx !in MIN_SPACING..MAX_SPACING) errors.add("spacing $dx out of range at $i")
                val slope = (p.height - points[i - 1].height) / dx.coerceAtLeast(0.01f)
                if (abs(slope) > 0.72f) errors.add("slope $slope too steep at $i")
            }
        }
        for (i in coins.indices) {
            val c = coins[i]
            if (c < points.first().x || c > points.last().x - 4f) errors.add("coin $c outside track")
            if (i > 0 && c <= coins[i - 1]) errors.add("coins not strictly ordered at $i")
        }
        return errors
    }

    /** Editor operations that keep a track valid, clamping where needed. */
    fun addPoint(): CustomTrack {
        if (points.size >= MAX_POINTS) return this
        val last = points.last()
        val x = (last.x + 18f).coerceAtMost(MAX_X)
        if (x - last.x < MIN_SPACING) return this
        val h = (last.height + 1.4f * kotlin.math.cos(points.size * 0.8f)).coerceIn(MIN_HEIGHT, MAX_HEIGHT)
        val next = points + TrackPoint(x, h)
        val newCoin = x - 9f
        return copy(points = next, coins = (coins + newCoin).filter { it <= x - 4f })
    }

    fun raiseLast(amount: Float = 0.9f): CustomTrack {
        if (points.isEmpty()) return this
        val idx = points.lastIndex
        if (idx < 3) return this
        val p = points[idx]
        val lo = points[idx - 1].height - 0.60f * (p.x - points[idx - 1].x)
        val hi = points[idx - 1].height + 0.60f * (p.x - points[idx - 1].x)
        val h = (p.height + amount).coerceIn(maxOf(MIN_HEIGHT, lo), minOf(MAX_HEIGHT, hi))
        val next = points.toMutableList()
        next[idx] = p.copy(height = h)
        return copy(points = next)
    }

    fun lowerLast(amount: Float = 0.9f) = raiseLast(-amount)

    /** Smoothstep height at [x], clamped to the first/last point outside the track. */
    fun elevationAt(x: Float): Float {
        if (points.isEmpty()) return 0f
        if (x <= points.first().x) return points.first().height
        if (x >= points.last().x) return points.last().height
        var lo = 0
        var hi = points.lastIndex
        while (hi - lo > 1) {
            val mid = (lo + hi) ushr 1
            if (points[mid].x <= x) lo = mid else hi = mid
        }
        val a = points[lo]
        val b = points[hi]
        val t = ((x - a.x) / (b.x - a.x).coerceAtLeast(0.001f)).coerceIn(0f, 1f)
        val s = t * t * (3f - 2f * t)
        return a.height + (b.height - a.height) * s
    }


}

object TrackCodec {
    const val MAGIC = "RRTRACK1"

    fun encode(track: CustomTrack): String {
        val sb = StringBuilder()
        sb.append(MAGIC).append('~')
        sb.append(track.biomeId).append('~').append(track.seed).append('~')
        sb.append(track.points.joinToString("_") { "${it.x}:${it.height}" })
        sb.append('~').append(track.coins.joinToString("_"))
        val body = sb.toString()
        return "$body~sum-${SaveCodec.checksum(body)}"
    }

    fun decode(code: String?): CustomTrack? {
        if (code.isNullOrBlank()) return null
        val at = code.lastIndexOf("~sum-")
        if (at <= 0) return null
        val body = code.substring(0, at)
        val sum = code.substring(at + 5)
        if (sum != SaveCodec.checksum(body)) return null
        val parts = body.split('~')
        if (parts.size < 5 || parts[0] != MAGIC) return null
        return try {
            val biomeId = parts[1]
            if (Biome.values().none { it.id == biomeId }) return null
            val seed = parts[2].toInt()
            val points = parts[3].split('_').map { token ->
                val xy = token.split(':')
                if (xy.size != 2) return null
                TrackPoint(xy[0].toFloat(), xy[1].toFloat())
            }
            val coins = if (parts[4].isEmpty()) emptyList() else parts[4].split('_').map { it.toFloat() }
            val track = CustomTrack("ذخیره‌شده", biomeId, seed, points, coins)
            if (track.validate().isNotEmpty()) return null
            track
        } catch (_: Exception) {
            null
        }
    }
}
