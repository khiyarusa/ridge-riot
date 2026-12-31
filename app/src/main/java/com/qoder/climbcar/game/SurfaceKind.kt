package com.qoder.climbcar.game

/**
 * Ground material under a wheel. The physical effects live in [Car] (grip and
 * drag) and [TireType] (compound trade-offs); this enum is allocation-free.
 */
enum class SurfaceKind(val label: String) {
    GROUND("Ground"),
    BRIDGE("Bridge"),
    ICE("Ice"),
    WATER("Water"),
    MUD("Mud"),
    GRASS("Grass"),
    DIRT("Dirt"),
    ROCK("Rock"),
    SAND("Sand")
}
