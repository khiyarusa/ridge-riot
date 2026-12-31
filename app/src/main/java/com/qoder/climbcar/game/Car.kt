package com.qoder.climbcar.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

enum class CrashCause {
    NONE,
    ROOF,
    FLIP,
    FUEL,
    TIME
}

/**
 * Two-wheel side-view vehicle with a rigid body, spring suspension and terrain
 * contact.
 *
 * In the air the analogue pedals control body pitch: gas pitches the nose up and
 * brake pitches it down, with torque proportional to the slider percentage.  On
 * the ground the pedals are analogue too: wheel torque, tire slip, suspension
 * loads and brake force all scale with how far the player drags the slider.
 */
class Car(
    val terrain: Terrain,
    startX: Float = 4f,
    val engineScale: Float = 1f,
    val gripScale: Float = 1f,
    val profile: CarProfile = CarProfile.CORAL,
    val suspensionScale: Float = profile.suspensionScale,
    val gearboxScale: Float = 1f,
    val aeroScale: Float = 1f
) {

    companion object {
        const val MASS = 130f
        const val INERTIA = 58f
        const val GRAVITY = 9.81f

        const val WHEEL_RADIUS = 0.33f
        const val REAR_X = -0.72f
        const val FRONT_X = 0.72f
        const val WHEEL_Y = 0.37f

        const val BODY_HALF_WIDTH = 1.02f
        const val BODY_TOP = -0.44f
        const val BODY_BOTTOM = 0.34f

        /** Effective first-gear axle torque; other gears scale it down. */
        const val ENGINE_TORQUE = 360f
        const val REAR_DRIVE = 0.64f
        const val FRONT_DRIVE = 0.36f
        const val WHEEL_INERTIA = 1.15f
        const val BRAKE_TORQUE = 820f
        const val ENGINE_BRAKE_TORQUE = 22f

        /** Tire force per m/s of contact slip, clamped by grip * normal load. */
        const val TIRE_STIFFNESS = 9000f
        const val TRACTION = 1.32f
        const val ROLLING_TORQUE = 5f

        const val SUSPENSION_K = 34000f
        const val SUSPENSION_C = 2100f
        const val BUMP_STOP_K = 130000f
        const val BUMP_STOP_TRAVEL = 0.085f
        const val MAX_NORMAL_FORCE = 30000f

        const val BODY_K = 70000f
        const val BODY_C = 4600f

        /** Airborne wheel reaction plus analogue gas/brake pitch control. */
        const val AIR_REACTION = 0.04f
        const val AIR_DAMPING = 0.20f
        const val AIR_PITCH_GAS = 5.2f
        const val AIR_PITCH_BRAKE = 5.0f
        const val LANDING_CRASH_ANGLE = 1.05f
        const val LANDING_CRASH_SPEED = 6.5f
        const val DRAG = 1.15f
        const val MAX_ANGULAR_VELOCITY = 9f
        const val MAX_SPEED = 33f
        const val SHIFT_CUT = 0.16f

        /** Flat x,y pairs; indexed as pairs to keep the hot loop allocation-free. */
        private val BODY_POINTS = floatArrayOf(
            -BODY_HALF_WIDTH, BODY_TOP,
            BODY_HALF_WIDTH, BODY_TOP,
            -BODY_HALF_WIDTH, BODY_BOTTOM,
            BODY_HALF_WIDTH, BODY_BOTTOM,
            1.04f, -0.04f,
            -1.04f, -0.04f
        )

        private const val TWO_PI = 6.2831855f
        private const val SLOPE_DELTA = 0.12f
        private val ROOF_POINTS = floatArrayOf(-BODY_HALF_WIDTH, BODY_HALF_WIDTH)
    }

    var x = startX
    var y = terrain.surfaceY(startX) - WHEEL_Y - WHEEL_RADIUS
    var angle = 0f
    var vx = 0f
    var vy = 0f
    var angularVelocity = 0f

    /** Visual wheel rotation in radians. */
    var wheelSpinRear = 0f
    var wheelSpinFront = 0f

    /** Wheel angular velocity in rad/s (positive = rolling forward). */
    var wheelOmegaRear = 0f
    var wheelOmegaFront = 0f

    /** Current pedal travel, handy for the HUD, smoke and audio. */
    var throttle = 0f
        private set
    var brakeInput = 0f
        private set

    /** Simulated automatic gearbox state. */
    var gear = 0
        private set
    var rpm = DriveMath.IDLE_RPM
        private set
    var shiftTimer = 0f
        private set
    var shifting = false
        private set

    /** Absolute contact slip speed, used for smoke and tire audio. */
    var rearSlipSpeed = 0f
        private set
    var frontSlipSpeed = 0f
        private set

    var rearCompression = 0f
    var frontCompression = 0f
    var rearGrounded = false
    var frontGrounded = false

    /** Suspension normal loads (N) and filtered longitudinal acceleration (m/s^2). */
    var rearLoad = 0f
        private set
    var frontLoad = 0f
        private set
    var longitudinalAccel = 0f
        private set
    /** Accumulated rotation in the current air phase (radians). */
    var airRotation = 0f
        private set
    /** Last touchdown impact speed (m/s), for dust/haptics. */
    var landImpact = 0f
        private set
    /** Normalised body pitch from suspension compression (-1 rear squat..+1 nose dive). */
    var bodyPitch = 0f
        private set

    var crashed = false
        private set
    var crashCause = CrashCause.NONE
    /** Nitro/temporary torque multiplier (1 = off). Purely scales engine torque. */
    var boost: Float = 1f
    var airborneTime = 0f
        private set
    private var flipTime = 0f
    private var safeX = startX

    val isAirborne: Boolean get() = !rearGrounded && !frontGrounded
    val speed: Float get() = sqrt(vx * vx + vy * vy)
    val speedKmh: Float get() = speed * 3.6f
    val rearWheel: Vec2 get() = position(-profile.rearAxle, WHEEL_Y)
    val frontWheel: Vec2 get() = position(profile.frontAxle, WHEEL_Y)
    val rearSlipping: Boolean get() = rearGrounded && rearSlipSpeed > 2.2f
    val throttlePercent: Int get() = (throttle * 100f).toInt()
    val brakePercent: Int get() = (brakeInput * 100f).toInt()

    private fun position(localX: Float, localY: Float): Vec2 {
        val c = cos(angle)
        val s = sin(angle)
        return Vec2(x + localX * c - localY * s, y + localX * s + localY * c)
    }

    fun reset(startX: Float = 4f) {
        x = startX
        y = terrain.surfaceY(startX) - WHEEL_Y - WHEEL_RADIUS
        angle = 0f
        vx = 0f
        vy = 0f
        angularVelocity = 0f
        wheelSpinRear = 0f
        wheelSpinFront = 0f
        wheelOmegaRear = 0f
        wheelOmegaFront = 0f
        throttle = 0f
        brakeInput = 0f
        gear = 0
        rpm = DriveMath.IDLE_RPM
        shiftTimer = 0f
        shifting = false
        rearSlipSpeed = 0f
        frontSlipSpeed = 0f
        rearCompression = 0f
        frontCompression = 0f
        rearGrounded = false
        frontGrounded = false
        crashed = false
        crashCause = CrashCause.NONE
        boost = 1f
        airborneTime = 0f
        flipTime = 0f
        safeX = startX
        rearLoad = 0f
        frontLoad = 0f
        longitudinalAccel = 0f
        airRotation = 0f
        landImpact = 0f
        bodyPitch = 0f
    }

    /** Place the car mid-air, mostly for tests. */
    fun teleport(x: Float, y: Float, angle: Float = 0f, vx: Float = 0f, vy: Float = 0f) {
        this.x = x
        this.y = y
        this.angle = angle
        this.vx = vx
        this.vy = vy
        angularVelocity = 0f
        wheelOmegaRear = vx / WHEEL_RADIUS
        wheelOmegaFront = vx / WHEEL_RADIUS
        gear = 0
        rpm = DriveMath.IDLE_RPM
        shiftTimer = 0f
        shifting = false
        crashed = false
        crashCause = CrashCause.NONE
        boost = 1f
        flipTime = 0f
        airborneTime = 0f
        rearGrounded = false
        frontGrounded = false
        rearLoad = 0f
        frontLoad = 0f
        longitudinalAccel = 0f
        airRotation = 0f
        landImpact = 0f
        bodyPitch = 0f
    }

    /** State buffer shared with the Rust core; allocated once per car. */
    private val nativeState = FloatArray(40)

    private fun updateNative(dt: Float, gas: Float, brake: Float) {
        val b = nativeState
        b[0] = x; b[1] = y; b[2] = angle; b[3] = vx; b[4] = vy; b[5] = angularVelocity
        b[6] = wheelSpinRear; b[7] = wheelSpinFront
        b[8] = wheelOmegaRear; b[9] = wheelOmegaFront
        b[10] = throttle; b[11] = brakeInput
        b[12] = gear.toFloat(); b[13] = rpm; b[14] = shiftTimer
        b[15] = if (shifting) 1f else 0f
        b[16] = rearSlipSpeed; b[17] = frontSlipSpeed
        b[18] = rearCompression; b[19] = frontCompression
        b[20] = if (rearGrounded) 1f else 0f
        b[21] = if (frontGrounded) 1f else 0f
        b[22] = if (crashed) 1f else 0f
        b[23] = crashCause.ordinal.toFloat()
        b[24] = airborneTime; b[25] = flipTime; b[26] = safeX
        b[27] = rearLoad; b[28] = frontLoad; b[29] = longitudinalAccel
        b[30] = airRotation; b[31] = landImpact; b[32] = bodyPitch
        NativeCore.nativeStep(
            b,
            terrain.seed,
            terrain.biome.ordinal,
            terrain.biome.grip * terrain.weatherGrip,
            engineScale * gearboxScale * boost,
            gripScale,
            suspensionScale,
            profile.mass,
            profile.inertia,
            profile.frontAxle,
            profile.rearAxle,
            profile.frontDriveShare,
            profile.dragScale / aeroScale.coerceAtLeast(0.5f),
            profile.tireType.ordinal,
            dt,
            gas,
            brake
        )
        x = b[0]; y = b[1]; angle = b[2]; vx = b[3]; vy = b[4]; angularVelocity = b[5]
        wheelSpinRear = b[6]; wheelSpinFront = b[7]
        wheelOmegaRear = b[8]; wheelOmegaFront = b[9]
        throttle = b[10]; brakeInput = b[11]
        gear = b[12].toInt().coerceIn(0, DriveMath.GEAR_RATIOS.lastIndex)
        rpm = b[13]; shiftTimer = b[14]
        shifting = b[15] > 0.5f
        rearSlipSpeed = b[16]; frontSlipSpeed = b[17]
        rearCompression = b[18]; frontCompression = b[19]
        rearGrounded = b[20] > 0.5f; frontGrounded = b[21] > 0.5f
        crashed = b[22] > 0.5f
        crashCause = when (b[23].toInt()) {
            1 -> CrashCause.ROOF
            2 -> CrashCause.FLIP
            3 -> CrashCause.FUEL
            else -> CrashCause.NONE
        }
        airborneTime = b[24]; flipTime = b[25]; safeX = b[26]
        rearLoad = b[27]; frontLoad = b[28]; longitudinalAccel = b[29]
        airRotation = b[30]; landImpact = b[31]; bodyPitch = b[32]
    }

    /** Boolean compatibility for older call sites and tests. */
    fun update(dt: Float, gas: Boolean, brake: Boolean) {
        update(dt, if (gas) 1f else 0f, if (brake) 1f else 0f)
    }

    fun update(dt: Float, gasInput: Float, brakeInput: Float) {
        if (dt <= 0f) return
        if (NativeCore.ensureLoaded() && terrain.customTrack == null) {
            updateNative(dt, gasInput.coerceIn(0f, 1f), brakeInput.coerceIn(0f, 1f))
            return
        }

        // A corrupt frame must never become a permanent corrupt car.
        if (!isFinite(x) || !isFinite(y) || !isFinite(vx) || !isFinite(vy) ||
            !isFinite(angle) || !isFinite(angularVelocity) ||
            !isFinite(wheelOmegaRear) || !isFinite(wheelOmegaFront)
        ) {
            recover()
            return
        }

        val throttle = gasInput.coerceIn(0f, 1f)
        val brake = brakeInput.coerceIn(0f, 1f)
        this.throttle = throttle
        this.brakeInput = brake

        val cosA = cos(angle)
        val sinA = sin(angle)
        val mass = profile.mass
        val inertia = profile.inertia

        var forceX = 0f
        var forceY = mass * GRAVITY
        var torque = 0f
        var airReaction = 0f
        var rearLoadAcc = 0f
        var frontLoadAcc = 0f
        val wasAirborne = isAirborne
        val prevVx = vx

        // ---- automatic gearbox --------------------------------------------
        shiftTimer = (shiftTimer - dt).coerceAtLeast(0f)
        shifting = shiftTimer > 0f
        val averageOmega = (wheelOmegaRear + wheelOmegaFront) * 0.5f
        val targetRpm = DriveMath.rpmForWheelOmega(averageOmega, gear)
            .coerceIn(DriveMath.IDLE_RPM, DriveMath.REDLINE_RPM)
        rpm += (targetRpm - rpm) * (1f - exp(-9f * dt))
        if (!shifting && !isAirborne) {
            if (rpm > DriveMath.UPSHIFT_RPM && gear < DriveMath.GEAR_RATIOS.lastIndex) {
                gear += 1
                shiftTimer = SHIFT_CUT / gearboxScale.coerceAtLeast(0.5f)
                rpm *= 0.72f
            } else if (rpm < DriveMath.DOWNSHIFT_RPM && gear > 0) {
                gear -= 1
                shiftTimer = SHIFT_CUT * 0.55f / gearboxScale.coerceAtLeast(0.5f)
                rpm *= 1.22f
            }
        }
        shifting = shiftTimer > 0f

        val gearFactor = DriveMath.gearFactor(gear)
        val torqueFactor = DriveMath.torqueFactor(rpm)
        // Brake pedal overrides the engine, like a real driver left-foot braking.
        val engineTorque = if (!shifting) {
            Controls.torqueFor(
                ENGINE_TORQUE * engineScale * gearboxScale * boost * gearFactor * torqueFactor *
                    (1f - brake * 0.85f),
                throttle
            )
        } else {
            0f
        }
        val engineBraking = if (throttle < 0.02f && brake < 0.02f && abs(averageOmega) > 0.5f) {
            ENGINE_BRAKE_TORQUE * engineScale * gearFactor
        } else {
            0f
        }

        // ---- wheel contacts ------------------------------------------------
        var index = 0
        while (index < 2) {
            val isRear = index == 0
            val localX = if (isRear) -profile.rearAxle else profile.frontAxle
            val offsetX = localX * cosA - WHEEL_Y * sinA
            val offsetY = localX * sinA + WHEEL_Y * cosA
            val wheelX = x + offsetX
            val wheelY = y + offsetY
            val groundY = terrain.surfaceY(wheelX)
            val penetration = (wheelY + WHEEL_RADIUS) - groundY

            var grounded = false
            var compression = 0f
            var slipSpeed = 0f
            val share = if (isRear) profile.rearDriveShare else profile.frontDriveShare
            var omega = if (isRear) wheelOmegaRear else wheelOmegaFront
            val surface = terrain.surfaceKindAt(wheelX)
            val suspensionK = SUSPENSION_K * suspensionScale
            val suspensionC = SUSPENSION_C * suspensionScale

            if (penetration > 0f) {
                grounded = true
                compression = penetration.coerceAtMost(0.17f)

                // Inline normal + tangent. Avoids two Vec2 allocations per wheel.
                val slope = slopeAt(wheelX)
                val length = sqrt(slope * slope + 1f)
                val nx = slope / length
                val ny = -1f / length
                val tx = -ny
                val ty = nx

                val pointVx = vx - angularVelocity * offsetY
                val pointVy = vy + angularVelocity * offsetX

                val normalVelocity = pointVx * nx + pointVy * ny
                val spring = suspensionK * penetration +
                    if (penetration > BUMP_STOP_TRAVEL) {
                        BUMP_STOP_K * suspensionScale * (penetration - BUMP_STOP_TRAVEL)
                    } else {
                        0f
                    }
                // Suspension resists bump travel harder than rebound, as on a real damper.
                val damper = suspensionC * if (normalVelocity < 0f) 1.3f else 0.85f
                val normalForce = (spring - damper * normalVelocity)
                    .coerceIn(0f, MAX_NORMAL_FORCE)
                if (isRear) rearLoadAcc += normalForce else frontLoadAcc += normalForce

                val tangentVelocity = pointVx * tx + pointVy * ty

                // 1) spin the wheel with engine, engine braking and brake torque.
                var wheelTorque = engineTorque * share
                if (engineBraking > 0f && abs(omega) > 0.1f) {
                    wheelTorque -= sign(omega) * engineBraking * share
                }
                if (brake > 0.01f) {
                    val brakeDirection = if (abs(omega) > 0.5f) sign(omega) else sign(tangentVelocity)
                    wheelTorque -= brakeDirection * Controls.brakeTorqueFor(BRAKE_TORQUE * share, brake)
                }
                if (throttle < 0.02f && brake < 0.02f && abs(omega) > 0.2f) {
                    val surfaceRoll = when (surface) {
                        SurfaceKind.MUD -> 2.5f
                        SurfaceKind.WATER -> 2.2f
                        SurfaceKind.ICE -> 0.45f
                        SurfaceKind.GRASS -> 1.55f
                        SurfaceKind.DIRT -> 1.75f
                        SurfaceKind.ROCK -> 1.2f
                        SurfaceKind.SAND -> 2.0f
                        else -> 1.35f - terrain.biome.grip * 0.35f
                    }
                    wheelTorque -= sign(omega) * ROLLING_TORQUE * surfaceRoll
                }

                var newOmega = omega + (wheelTorque / WHEEL_INERTIA) * dt
                if (brake > 0.01f && omega * newOmega < 0f) newOmega = 0f

                // 2) tire force from the slip that remains.  The tire contact is
                // integrated implicitly (effective stiffness accounts for the
                // wheel's rotational inertia and the body mass over one step), so
                // the stiff tire spring cannot chatter at 120 Hz.
                val slip = tangentVelocity - newOmega * WHEEL_RADIUS
                var grip = TRACTION * terrain.biome.grip * terrain.weatherGrip * gripScale *
                    profile.tireType.gripFactor(surface) * surfaceGrip(surface)
                val slipRatio = (abs(slip) / 7.5f).coerceAtMost(1f)
                grip *= 1f - 0.22f * slipRatio
                val maxTire = grip * normalForce
                val effectiveStiffness = TIRE_STIFFNESS / (
                    1f + TIRE_STIFFNESS *
                        (WHEEL_RADIUS * WHEEL_RADIUS / WHEEL_INERTIA + 1f / mass) * dt
                    )
                val tireForce = (-slip * effectiveStiffness).coerceIn(-maxTire, maxTire)
                newOmega += (-tireForce * WHEEL_RADIUS / WHEEL_INERTIA) * dt
                if (brake > 0.01f && omega * newOmega < 0f) newOmega = 0f
                newOmega = newOmega.coerceIn(-140f, 140f)

                omega = newOmega
                slipSpeed = abs(tangentVelocity - newOmega * WHEEL_RADIUS)

                val contactForceX = nx * normalForce + tx * tireForce
                val contactForceY = ny * normalForce + ty * tireForce
                forceX += contactForceX
                forceY += contactForceY
                torque += offsetX * contactForceY - offsetY * contactForceX
                if (surface == SurfaceKind.WATER) forceX -= vx * 0.45f
                if (surface == SurfaceKind.MUD) forceX -= vx * 0.16f

                val spinDelta = newOmega * dt
                if (isRear) wheelSpinRear += spinDelta else wheelSpinFront += spinDelta
            } else {
                // Free-spinning wheel: the engine still spins it, and the reaction
                // torque gently pitches the body. This is not steering authority.
                var airWheelTorque = 0f
                if (throttle > 0.01f) {
                    airWheelTorque = engineTorque * share
                } else if (brake > 0.01f && abs(omega) > 0.2f) {
                    airWheelTorque = -sign(omega) * Controls.brakeTorqueFor(BRAKE_TORQUE * 0.18f * share, brake)
                }
                omega += (airWheelTorque / WHEEL_INERTIA) * dt
                airReaction -= airWheelTorque * AIR_REACTION
                omega *= exp(-0.65f * dt)
                omega = omega.coerceIn(-140f, 140f)
                if (isRear) {
                    wheelSpinRear += omega * dt
                } else {
                    wheelSpinFront += omega * dt
                }
            }

            if (isRear) {
                wheelOmegaRear = omega
                rearGrounded = grounded
                rearCompression = if (grounded) compression else 0f
                rearSlipSpeed = if (grounded) slipSpeed else 0f
            } else {
                wheelOmegaFront = omega
                frontGrounded = grounded
                frontCompression = if (grounded) compression else 0f
                frontSlipSpeed = if (grounded) slipSpeed else 0f
            }
            index++
        }

        // ---- chassis / ground collision -----------------------------------
        var pointIndex = 0
        while (pointIndex < BODY_POINTS.size) {
            val localX = BODY_POINTS[pointIndex]
            val localY = BODY_POINTS[pointIndex + 1]
            pointIndex += 2

            val offsetX = localX * cosA - localY * sinA
            val offsetY = localX * sinA + localY * cosA
            val pointX = x + offsetX
            val pointY = y + offsetY
            val penetration = pointY - terrain.surfaceY(pointX)
            if (penetration <= 0f) continue

            val slope = slopeAt(pointX)
            val length = sqrt(slope * slope + 1f)
            val nx = slope / length
            val ny = -1f / length
            val tx = -ny
            val ty = nx

            val pointVx = vx - angularVelocity * offsetY
            val pointVy = vy + angularVelocity * offsetX
            val normalVelocity = pointVx * nx + pointVy * ny

            var normalForce = BODY_K * penetration - BODY_C * normalVelocity
            if (normalForce < 0f) normalForce = 0f
            if (normalForce > 60000f) normalForce = 60000f

            val tangentialVelocity = pointVx * tx + pointVy * ty
            val frictionLimit = 0.9f * normalForce
            val friction = (-tangentialVelocity * 1400f).coerceIn(-frictionLimit, frictionLimit)

            val contactForceX = nx * normalForce + tx * friction
            val contactForceY = ny * normalForce + ty * friction
            forceX += contactForceX
            forceY += contactForceY
            torque += offsetX * contactForceY - offsetY * contactForceX
        }

        // ---- air attitude --------------------------------------------------
        // Gas pitches the nose up (negative), brake pitches it down; authority
        // scales linearly with the analogue slider value.
        if (isAirborne) {
            airborneTime += dt
            airRotation += angularVelocity * dt
            val pitchAccel = -AIR_PITCH_GAS * throttle + AIR_PITCH_BRAKE * brake
            torque += airReaction.coerceIn(-30f, 30f) + pitchAccel * inertia
            angularVelocity *= exp(-AIR_DAMPING * dt)
        } else {
            if (wasAirborne && airborneTime > 0.08f) {
                val relAngle = wrapAngle(angle - atan(slopeAt(x)))
                val impact = abs(vy)
                if (impact > 1.5f) landImpact = impact
                if (!crashed && impact > LANDING_CRASH_SPEED && abs(relAngle) > LANDING_CRASH_ANGLE) {
                    crashed = true
                    crashCause = CrashCause.ROOF
                    angularVelocity *= 0.25f
                }
            }
            airborneTime = 0f
            airRotation = 0f
        }

        // ---- aerodynamic drag ---------------------------------------------
        val currentSpeed = speed
        if (currentSpeed > 0.05f) {
            val dragForce = DRAG * profile.dragScale / aeroScale.coerceAtLeast(0.5f) * currentSpeed * currentSpeed
            forceX -= (vx / currentSpeed) * dragForce
            forceY -= (vy / currentSpeed) * dragForce
        }

        // ---- integrate -----------------------------------------------------
        vx += (forceX / mass) * dt
        vy += (forceY / mass) * dt
        angularVelocity += (torque / inertia) * dt
        angularVelocity = angularVelocity.coerceIn(-MAX_ANGULAR_VELOCITY, MAX_ANGULAR_VELOCITY)

        if (abs(vx) > MAX_SPEED) {
            vx = (if (vx > 0f) 1f else -1f) * MAX_SPEED
        }

        x += vx * dt
        y += vy * dt
        angle += angularVelocity * dt
        longitudinalAccel = if (dt > 0f) (vx - prevVx) / dt else 0f
        rearLoad = rearLoadAcc
        frontLoad = frontLoadAcc
        bodyPitch = ((frontCompression - rearCompression) / 0.17f).coerceIn(-1f, 1f)

        // Keep the angle in [-PI, PI]. Long flips would otherwise lose precision and
        // break the roof test after a few barrel rolls.
        if (angle > PI.toFloat() || angle < -PI.toFloat()) {
            angle -= TWO_PI * floor((angle + PI.toFloat()) / TWO_PI)
        }

        // ---- crash detection ----------------------------------------------
        if (!crashed) {
            if (abs(angle) > 1.5f) {
                flipTime += dt
            } else {
                flipTime = (flipTime - dt * 2f).coerceAtLeast(0f)
            }

            var roofTouching = false
            val upright = cos(angle)
            if (upright < 0.15f) {
                val roofCos = cos(angle)
                val roofSin = sin(angle)
                for (roofX in ROOF_POINTS) {
                    val roofOffsetX = roofX * roofCos - BODY_TOP * roofSin
                    val roofOffsetY = roofX * roofSin + BODY_TOP * roofCos
                    if (y + roofOffsetY > terrain.surfaceY(x + roofOffsetX) - 0.08f) {
                        roofTouching = true
                        break
                    }
                }
            }

            if (roofTouching || flipTime > 1.4f) {
                crashed = true
                crashCause = if (roofTouching) CrashCause.ROOF else CrashCause.FLIP
                angularVelocity *= 0.3f
            }
        }

        if (isFinite(x) && isFinite(y) && isFinite(angle) &&
            isFinite(vx) && isFinite(vy) && isFinite(angularVelocity)
        ) {
            safeX = x.coerceIn(0f, 5000f)
        } else {
            recover()
        }
    }

    /** Stop a crashed car dead in its tracks once it has settled on the ground. */
    fun haltAfterCrash() {
        vx = 0f
        vy = 0f
        angularVelocity = 0f
        wheelOmegaRear = 0f
        wheelOmegaFront = 0f
        throttle = 0f
        brakeInput = 0f
        rearSlipSpeed = 0f
        frontSlipSpeed = 0f
        longitudinalAccel = 0f
    }

    /**
     * Place a crashed wreck on the terrain surface without ever letting any
     * body corner or wheel sink through the ground.  The highest allowed centre
     * (largest y) is the tightest of every contact-point constraint, so one
     * point ends up exactly touching the ground.
     */
    fun clampCrashedAboveTerrain(forceDrop: Boolean = false) {
        val c = cos(angle)
        val s = sin(angle)
        var maxAllowedY = Float.MAX_VALUE
        var i = 0
        while (i < BODY_POINTS.size) {
            val lx = BODY_POINTS[i]
            val ly = BODY_POINTS[i + 1]
            val offsetX = lx * c - ly * s
            val offsetY = lx * s + ly * c
            val px = x + offsetX
            val bound = terrain.surfaceY(px) - offsetY
            if (bound < maxAllowedY) maxAllowedY = bound
            i += 2
        }
        // Wheel circles must also stay above the ground.
        for (wheel in 0..1) {
            val lx = if (wheel == 0) -profile.rearAxle else profile.frontAxle
            val offsetX = lx * c - WHEEL_Y * s
            val offsetY = lx * s + WHEEL_Y * c
            val bound = terrain.surfaceY(x + offsetX) - offsetY - WHEEL_RADIUS
            if (bound < maxAllowedY) maxAllowedY = bound
        }
        if (forceDrop) {
            y = maxAllowedY
        } else if (y > maxAllowedY) {
            y = maxAllowedY
        }
    }

    /** True once every body/wheel point is resting on or above the terrain surface. */
    fun restOnTerrain(): Boolean {
        val c = cos(angle)
        val s = sin(angle)
        var i = 0
        while (i < BODY_POINTS.size) {
            val lx = BODY_POINTS[i]
            val ly = BODY_POINTS[i + 1]
            val px = x + lx * c - ly * s
            val py = y + lx * s + ly * c
            if (py > terrain.surfaceY(px) + 0.03f) return false
            i += 2
        }
        return true
    }

    /** Last-resort recovery: put a clean car on the ground at the last safe spot. */
    private fun recover() {
        x = safeX
        y = terrain.surfaceY(safeX) - WHEEL_Y - WHEEL_RADIUS
        angle = 0f
        vx = 0f
        vy = 0f
        angularVelocity = 0f
        wheelOmegaRear = 0f
        wheelOmegaFront = 0f
        throttle = 0f
        brakeInput = 0f
        gear = 0
        rpm = DriveMath.IDLE_RPM
        shiftTimer = 0f
        shifting = false
        rearSlipSpeed = 0f
        frontSlipSpeed = 0f
        rearCompression = 0f
        frontCompression = 0f
        rearGrounded = false
        frontGrounded = false
        crashed = false
        crashCause = CrashCause.NONE
        boost = 1f
        airborneTime = 0f
        flipTime = 0f
        rearLoad = 0f
        frontLoad = 0f
        longitudinalAccel = 0f
        airRotation = 0f
        landImpact = 0f
        bodyPitch = 0f
    }

    private fun wrapAngle(a: Float): Float {
        var v = a
        while (v > PI.toFloat()) v -= TWO_PI
        while (v < -PI.toFloat()) v += TWO_PI
        return v
    }

    private fun slopeAt(x: Float): Float =
        (terrain.surfaceY(x + SLOPE_DELTA) - terrain.surfaceY(x - SLOPE_DELTA)) / (2f * SLOPE_DELTA)

    private fun surfaceGrip(kind: SurfaceKind): Float = when (kind) {
        SurfaceKind.GROUND, SurfaceKind.BRIDGE -> 1f
        SurfaceKind.GRASS -> 0.94f
        SurfaceKind.DIRT -> 0.86f
        SurfaceKind.ROCK -> 1.04f
        SurfaceKind.SAND -> 0.78f
        SurfaceKind.ICE -> 0.72f
        SurfaceKind.WATER -> 0.88f
        SurfaceKind.MUD -> 0.82f
    }

    private fun isFinite(value: Float): Boolean = !value.isNaN() && !value.isInfinite()
}
