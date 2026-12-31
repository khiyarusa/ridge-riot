package com.qoder.climbcar.game

/**
 * JNI facade for the Rust simulation core (`tools/rust-core`).
 *
 * The native library ships for arm64-v8a and armeabi-v7a. When it cannot be
 * loaded (JVM unit tests or an unsupported ABI), [available] stays false and the
 * mirrored Kotlin simulation in [Car]/[GameWorld] runs instead.
 */
object NativeCore {
    @Volatile
    private var loaded = false

    @Volatile
    var available: Boolean = false
        private set

    fun ensureLoaded(): Boolean {
        if (!loaded) {
            loaded = true
            available = try {
                val path = System.getProperty("ridge.native.lib")
                if (!path.isNullOrBlank()) System.load(path) else System.loadLibrary("ridge_core")
                true
            } catch (_: Throwable) {
                false
            }
        }
        return available
    }

    external fun nativeStep(
        state: FloatArray,
        seed: Int,
        biome: Int,
        biomeGrip: Float,
        engineScale: Float,
        gripScale: Float,
        suspensionScale: Float,
        mass: Float,
        inertia: Float,
        frontAxle: Float,
        rearAxle: Float,
        frontShare: Float,
        dragScale: Float,
        tireType: Int,
        dt: Float,
        gas: Float,
        brake: Float
    )

    external fun nativeFuelStep(
        fuel: Float,
        maxFuel: Float,
        dt: Float,
        gas: Float,
        rpm: Float,
        speed: Float,
        burnFactor: Float
    ): Float

    external fun nativePickupHit(
        carX: Float,
        carY: Float,
        itemX: Float,
        itemY: Float,
        radius: Float
    ): Boolean
}
