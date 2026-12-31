package com.qoder.climbcar.game

/**
 * Stage 06 ghost/replay. Recording writes fixed 10 Hz samples into a
 * preallocated FloatArray inside the run loop (zero allocations until finish),
 * and the run is reproducible from seed + input trace. Share/export uses a
 * checksummed, delimiter-safe ASCII string so no file/network permission is
 * needed and clipboard import works offline.
 */
data class GhostFrame(val t: Float, val x: Float, val y: Float, val angle: Float)

data class GhostRun(
    val seed: Int,
    val biomeId: String,
    val modeId: String,
    val carId: String,
    val distance: Float,
    val frames: List<GhostFrame>,
    val inputHash: Int
) {
    /** FNV-1a over seed, ids and every frame; equal runs produce equal hashes. */
    fun trajectoryHash(): Long {
        var h: ULong = 0xcbf29ce484222325uL
        fun mix(v: Long) {
            h = h xor (v.toULong() and 0xFFuL)
            h *= 0x100000001b3uL
        }
        var s = seed.toLong()
        repeat(4) { mix(s); s = s ushr 8 }
        for (ch in (biomeId + "|" + modeId + "|" + carId).toByteArray()) mix(ch.toLong())
        mix(inputHash.toLong())
        for (f in frames) {
            mix(f.t.toBits().toLong()); mix(f.x.toBits().toLong())
            mix(f.y.toBits().toLong()); mix(f.angle.toBits().toLong())
        }
        return h.toLong()
    }

    fun poseAt(time: Float): GhostFrame? {
        if (frames.isEmpty()) return null
        if (time <= frames.first().t) return frames.first()
        if (time >= frames.last().t) return frames.last()
        var lo = 0
        var hi = frames.size - 1
        while (hi - lo > 1) {
            val mid = (lo + hi) ushr 1
            if (frames[mid].t <= time) lo = mid else hi = mid
        }
        val a = frames[lo]
        val b = frames[hi]
        val span = (b.t - a.t).coerceAtLeast(0.0001f)
        val t = ((time - a.t) / span).coerceIn(0f, 1f)
        return GhostFrame(
            t = time,
            x = a.x + (b.x - a.x) * t,
            y = a.y + (b.y - a.y) * t,
            angle = a.angle + (b.angle - a.angle) * t
        )
    }
}

/** Allocation-free recorder used by GameWorld during a live run. */
class GhostRecorder(
    private val seed: Int,
    private val biomeId: String,
    private val modeId: String,
    private val carId: String,
    private val capacity: Int = 4096
) {
    private val data = FloatArray(capacity * 4)
    private var count = 0
    private var nextSample = 0f
    private var inputHash = 17

    fun reset() {
        count = 0
        nextSample = 0f
        inputHash = 17
    }

    fun capture(
        time: Float,
        x: Float,
        y: Float,
        angle: Float,
        gas: Float,
        brake: Float
    ) {
        val g = (gas.coerceIn(0f, 1f) * 100f).toInt()
        val b = (brake.coerceIn(0f, 1f) * 100f).toInt()
        inputHash = inputHash * 31 + g * 131 + b
        if (time + 0.0001f < nextSample || count >= capacity) return
        val at = count * 4
        data[at] = time
        data[at + 1] = x
        data[at + 2] = y
        data[at + 3] = angle
        count++
        nextSample += 0.10f
    }

    fun finish(distance: Float): GhostRun {
        val frames = ArrayList<GhostFrame>(count)
        for (i in 0 until count) {
            val at = i * 4
            frames.add(GhostFrame(data[at], data[at + 1], data[at + 2], data[at + 3]))
        }
        return GhostRun(seed, biomeId, modeId, carId, distance, frames, inputHash)
    }
}

object GhostCodec {
    const val MAGIC = "RRGHOST1"

    fun encode(run: GhostRun): String {
        val sb = StringBuilder(64 + run.frames.size * 28)
        sb.append(MAGIC)
        sb.append('~').append(run.seed)
        sb.append('~').append(run.biomeId)
        sb.append('~').append(run.modeId)
        sb.append('~').append(run.carId)
        sb.append('~').append(java.lang.Integer.toHexString(run.distance.toBits()))
        sb.append('~').append(run.inputHash)
        sb.append('~').append(run.frames.size)
        sb.append('~')
        for (i in run.frames.indices) {
            val f = run.frames[i]
            if (i > 0) sb.append('_')
            sb.append(java.lang.Integer.toHexString(f.t.toBits()))
            sb.append('-').append(java.lang.Integer.toHexString(f.x.toBits()))
            sb.append('-').append(java.lang.Integer.toHexString(f.y.toBits()))
            sb.append('-').append(java.lang.Integer.toHexString(f.angle.toBits()))
        }
        val body = sb.toString()
        return "$body~sum-${com.qoder.climbcar.save.SaveCodec.checksum(body)}"
    }

    fun decode(text: String?): GhostRun? {
        if (text.isNullOrBlank()) return null
        val at = text.lastIndexOf("~sum-")
        if (at <= 0) return null
        val body = text.substring(0, at)
        val sum = text.substring(at + 5)
        if (sum != com.qoder.climbcar.save.SaveCodec.checksum(body)) return null
        val parts = body.split('~')
        if (parts.size < 8 || parts[0] != MAGIC) return null
        return try {
            val seed = parts[1].toInt()
            val biome = parts[2]
            val mode = parts[3]
            val car = parts[4]
            val distance = java.lang.Float.intBitsToFloat(java.lang.Integer.parseUnsignedInt(parts[5], 16))
            val inputHash = parts[6].toInt()
            val frameCount = parts[7].toInt()
            if (frameCount < 0 || frameCount > 20000) return null
            val framesText = parts.subList(8, parts.size).joinToString("~")
            val frames = ArrayList<GhostFrame>(frameCount)
            if (frameCount > 0) {
                val rawFrames = framesText.split('_')
                if (rawFrames.size != frameCount) return null
                for (raw in rawFrames) {
                    val nums = raw.split('-')
                    if (nums.size != 4) return null
                    frames.add(
                        GhostFrame(
                            t = java.lang.Float.intBitsToFloat(java.lang.Integer.parseUnsignedInt(nums[0], 16)),
                            x = java.lang.Float.intBitsToFloat(java.lang.Integer.parseUnsignedInt(nums[1], 16)),
                            y = java.lang.Float.intBitsToFloat(java.lang.Integer.parseUnsignedInt(nums[2], 16)),
                            angle = java.lang.Float.intBitsToFloat(java.lang.Integer.parseUnsignedInt(nums[3], 16))
                        )
                    )
                }
            }
            GhostRun(seed, biome, mode, car, distance, frames, inputHash)
        } catch (_: Exception) {
            null
        }
    }
}
