package com.qoder.climbcar.game

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Small 2D vector used by the physics. Screen/world coordinates are y-down.
 */
data class Vec2(val x: Float, val y: Float) {

    operator fun plus(other: Vec2) = Vec2(x + other.x, y + other.y)

    operator fun minus(other: Vec2) = Vec2(x - other.x, y - other.y)

    operator fun times(scale: Float) = Vec2(x * scale, y * scale)

    operator fun unaryMinus() = Vec2(-x, -y)

    fun dot(other: Vec2) = x * other.x + y * other.y

    fun cross(other: Vec2) = x * other.y - y * other.x

    fun length() = sqrt(x * x + y * y)

    fun normalized(): Vec2 {
        val len = length()
        return if (len < 1e-6f) ZERO else Vec2(x / len, y / len)
    }

    fun rotated(angle: Float): Vec2 {
        val c = cos(angle)
        val s = sin(angle)
        return Vec2(x * c - y * s, x * s + y * c)
    }

    fun isFinite() = x.isFinite() && y.isFinite()

    companion object {
        val ZERO = Vec2(0f, 0f)
    }
}
