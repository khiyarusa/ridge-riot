package com.qoder.climbcar.game

import com.qoder.climbcar.i18n.Loc
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class GameState {
    READY,
    RUNNING,
    PAUSED,
    CRASHED
}

class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    var maxLife: Float,
    var size: Float,
    val kind: Int
)

/** Floating score text in world space ("+1", "FLIP x2", "AIR 1.4s"). */
class Popup(
    val text: String,
    var x: Float,
    var y: Float,
    var life: Float,
    val maxLife: Float,
    val color: Int
)

class Coin(val x: Float, val y: Float, val phase: Float) {
    var collected = false
}

/** Jerry-can fuel pickup placed along the course; refills the tank on contact. */
class FuelCan(val x: Float, val y: Float) {
    var collected = false
}

/** Nitro capsule pickup for the fuel & nitro mode. */
class NitroCan(val x: Float, val y: Float) {
    var collected = false
}

/** A short tyre smear on the ground; life fades from 12 s down to zero. */
class TrackMark(
    val x: Float,
    val y: Float,
    val slope: Float,
    var life: Float,
    val strength: Float
)

/** Callbacks are invoked from the game thread; GameView banks coins and plays audio. */
interface GameListener {
    fun onCoinCollected(amount: Int) {}
    fun onLanding(impact: Float) {}
    fun onTrick(flips: Int, airTime: Float, coins: Int) {}
    fun onCrash(distance: Float, coins: Int, newRecord: Boolean) {}
    fun onGoalCompleted(coins: Int) {}
    fun onMilestone(meters: Int, coins: Int) {}
    fun onFuelPickup(amount: Int) {}
}

/**
 * Holds the car, camera, coins, particles and the run state.
 */
class GameWorld(
    val terrain: Terrain = Terrain(),
    val profile: CarProfile = CarProfile.CORAL,
    val tuning: Tuning = Tuning(),
    val cosmetics: CarCosmetics = CarCosmetics(),
    val driverCosmetics: DriverCosmetics = DriverCosmetics(),
    val mode: GameMode = GameMode.ENDLESS
) {

    companion object {
        const val START_X = 4f
        const val STEP = 1f / 120f
        const val KIND_DUST = 0
        const val KIND_SMOKE = 1
        const val KIND_SPARK = 2
        const val KIND_GOLD = 3
        const val KIND_GRASS = 4
        const val KIND_PEBBLE = 5
        const val COIN_RADIUS = 1.35f
        const val FUEL_RADIUS = 1.55f
        const val FUEL_CAN_REFILL = 42f
        const val NITRO_CAPACITY = 100f
        const val TWO_PI = 6.2831855f
    }

    var car = Car(
        terrain, START_X,
        profile.engineScale * tuning.engineScale,
        profile.gripScale * tuning.gripScale,
        profile,
        profile.suspensionScale * tuning.suspensionScale,
        tuning.gearboxScale,
        tuning.aeroScale
    )
        private set
    @Volatile
    var cratesBroken = 0
        private set
    @Volatile
    var state = GameState.READY
        private set
    @Volatile
    var distance = 0f
        private set
    @Volatile
    var bestDistance = 0f
    var cameraX = 0f
        private set
    var cameraY = 0f
        private set
    @Volatile
    var shake = 0f
        private set
    @Volatile
    var elapsed = 0f
        private set
    @Volatile
    var crashAt = -10f
        private set
    @Volatile
    var lastImpactSpeed = 0f
        private set
    @Volatile
    var crashCause = CrashCause.NONE
        private set
    @Volatile
    var runCoins = 0
        private set
    @Volatile
    var pickupCoins = 0
        private set
    @Volatile
    var bonusCoins = 0
        private set
    @Volatile
    var newRecord = false
        private set
    @Volatile
    var airTime = 0f
        private set
    @Volatile
    var bestAirTime = 0f
        private set
    @Volatile
    var totalAirTime = 0f
        private set
    @Volatile
    var topSpeedKmh = 0f
        private set
    @Volatile
    var trickCount = 0
        private set
    @Volatile
    var flipCount = 0
        private set
    @Volatile
    var jumpCount = 0
        private set
    @Volatile
    var lastMilestone = 0
        private set
    /** Fuel tank level, 0..maxFuel. Empty tank ends the run. */
    var fuel = tuning.fuelCapacity
        private set
    val maxFuel: Float = tuning.fuelCapacity
    val modeConfig: ModeConfig = ModeRules.config(mode)
    @Volatile
    var nitro = if (modeConfig.nitroEnabled) 80f else 0f
        private set
    val maxNitro: Float = NITRO_CAPACITY
    @Volatile
    var nitroActive = false
        private set
    @Volatile
    var timeLeft: Float = if (modeConfig.timeLimit > 0f) modeConfig.timeLimit else -1f
        private set
    @Volatile
    var cupPassed = false
        private set

    /** Graphics preset hook: emission counts and the particle ceiling scale with it. */
    var particleScale = 1f
    /** Accessibility: disables camera shake and dampens camera lead. */
    var reducedMotion = false

    val runGoals = RunGoals(terrain.biome.goalDistance, terrain.biome.goalReward)
    /** Five-step per-biome goal ladder (stage 04); stars cap at three. */
    val goalLadder: List<BiomeGoal> = terrain.biome.goalLadder()
    @Volatile
    var goalTier = 0
        private set
    val starsEarned: Int get() = goalTier.coerceAtMost(3)
    val goalDistance: Float get() = terrain.biome.goalDistance
    val goalReached: Boolean get() = runGoals.goalReached
    val goalProgress: Float get() = runGoals.progress(distance)
    val biome: Biome get() = terrain.biome

    var listener: GameListener? = null

    private val ghostRecorder = GhostRecorder(terrain.seed, terrain.biome.id, mode.id, profile.id)
    /** Best ghost to replay beside the live run (recorded locally, offline). */
    var ghostRun: GhostRun? = null

    val coins: List<Coin> = terrain.coinSpots.mapIndexed { index, spot ->
        Coin(spot.x, spot.y, (index * 0.618f) % 1f)
    }
    val crates: List<Terrain.Destructible> get() = terrain.destructibles
    val fuelCans: List<FuelCan> = buildFuelCans()
    val nitroCans: List<NitroCan> = buildNitroCans()

    val particles = ArrayList<Particle>()
    val popups = ArrayList<Popup>()

    /** Faint tyre marks left on the ground, capped by the graphics preset. */
    val trackMarks = ArrayList<TrackMark>()
    var trackLimit = 0
    private var lastRearMarkX = Float.NaN
    private var lastFrontMarkX = Float.NaN

    private var accumulator = 0f
    private var emitTimer = 0f
    private val random = Random(7)
    private var viewWidth = 18f
    private var viewHeight = 8f
    private var pausedFrom = GameState.READY
    private var airRotation = 0f
    private var crashSettled = false
    private var crashSettleTime = 0f

    init {
        snapCamera()
    }

    fun setBest(value: Float) {
        bestDistance = max(bestDistance, value)
    }

    fun startRun() {
        car.reset(START_X)
        for (coin in coins) coin.collected = false
        for (can in fuelCans) can.collected = false
        for (can in nitroCans) can.collected = false
        nitro = if (modeConfig.nitroEnabled) 80f else 0f
        nitroActive = false
        timeLeft = if (modeConfig.timeLimit > 0f) modeConfig.timeLimit else -1f
        cupPassed = false
        for (crate in terrain.destructibles) crate.alive = true
        fuel = maxFuel
        cratesBroken = 0
        distance = 0f
        runCoins = 0
        pickupCoins = 0
        bonusCoins = 0
        newRecord = false
        accumulator = 0f
        emitTimer = 0f
        particles.clear()
        popups.clear()
        trackMarks.clear()
        lastRearMarkX = Float.NaN
        lastFrontMarkX = Float.NaN
        airTime = 0f
        airRotation = 0f
        bestAirTime = 0f
        totalAirTime = 0f
        topSpeedKmh = 0f
        trickCount = 0
        flipCount = 0
        jumpCount = 0
        lastMilestone = 0
        crashCause = CrashCause.NONE
        crashSettled = false
        crashSettleTime = 0f
        runGoals.reset()
        goalTier = 0
        ghostRecorder.reset()
        crashAt = -10f
        state = GameState.RUNNING
        snapCamera()
    }

    fun restart() = startRun()

    fun finishGhost(distance: Float): GhostRun = ghostRecorder.finish(distance)

    fun ghostPoseAt(time: Float): GhostFrame? = ghostRun?.poseAt(time)

    fun pause() {
        if (state != GameState.PAUSED) {
            pausedFrom = state
            state = GameState.PAUSED
        }
    }

    fun resume() {
        if (state == GameState.PAUSED) {
            state = pausedFrom
        }
    }

    /** Boolean compatibility for tests and simple scripted runs. */
    fun update(
        dtRaw: Float,
        gas: Boolean,
        brake: Boolean,
        visibleWidth: Float,
        visibleHeight: Float
    ) = update(
        dtRaw,
        if (gas) 1f else 0f,
        if (brake) 1f else 0f,
        visibleWidth,
        visibleHeight
    )

    fun update(
        dtRaw: Float,
        gas: Float,
        brake: Float,
        visibleWidth: Float,
        visibleHeight: Float
    ) {
        val dt = dtRaw.coerceIn(0f, 0.05f)
        viewWidth = visibleWidth
        viewHeight = visibleHeight

        // A paused world is a frozen photograph: no camera drift, no particle decay and
        // no elapsed-time jump when the player comes back.
        if (state == GameState.PAUSED || state == GameState.READY) return

        elapsed += dt

        val stepGas = gas.coerceIn(0f, 1f).takeIf { state == GameState.RUNNING } ?: 0f
        val stepBrake = brake.coerceIn(0f, 1f).takeIf { state == GameState.RUNNING } ?: 0f
        if (state == GameState.RUNNING) {
            if (modeConfig.fuelEnabled) burnFuel(dt, stepGas)
            if (modeConfig.timeLimit > 0f) timeLeft = max(0f, timeLeft - dt)
            if (modeConfig.nitroEnabled) {
                nitroActive = nitro > 0.5f && stepGas > 0.40f && !car.crashed
                if (nitroActive) nitro = max(0f, nitro - ModeRules.NITRO_DRAIN * dt)
            } else nitroActive = false
            accumulator += dt
            var guard = 0
            while (accumulator >= STEP && guard < 30) {
                simulateStep(stepGas, stepBrake)
                accumulator -= STEP
                guard++
                if (car.crashed) {
                    // Stop the driving loop; the crash-settle pass below lets the
                    // wreck drop onto the ground and then freezes it.
                    accumulator = 0f
                    break
                }
            }
            if (guard >= 30) accumulator = 0f

            distance = max(distance, car.x - START_X)
            goalTier = BiomeGoalLadder.tierFor(biome, distance)
            if (modeConfig.targetDistance > 0f && distance >= modeConfig.targetDistance) cupPassed = true
            handleGoals()
            val timedOut = modeConfig.timeLimit > 0f && timeLeft <= 0f
            val fuelOut = modeConfig.fuelEnabled && fuel <= 0f
            if (car.crashed || fuelOut || timedOut) {
                state = GameState.CRASHED
                crashAt = elapsed
                crashCause = when {
                    car.crashed -> car.crashCause
                    fuelOut -> CrashCause.FUEL
                    else -> CrashCause.TIME
                }
                crashSettled = false
                crashSettleTime = 0f
                shake = if (car.crashed) 1f else 0.35f
                newRecord = distance > bestDistance
                bestDistance = max(bestDistance, distance)
                spawnCrashBurst()
                listener?.onCrash(distance, runCoins, newRecord)
            }
        } else if (state == GameState.CRASHED && !crashSettled) {
            // Let gravity/suspension settle the wreck, then halt it for good so
            // the crashed car never hangs in mid-air or keeps sliding/falling.
            var remaining = dt
            while (remaining > 0f && !crashSettled) {
                val step = min(STEP, remaining)
                car.update(step, 0f, 0f)
                crashSettleTime += step
                remaining -= step
                val resting = !car.isAirborne &&
                    car.speed < 0.55f && abs(car.angularVelocity) < 0.7f &&
                    car.restOnTerrain()
                if ((resting && crashSettleTime > 0.12f) || crashSettleTime > 2.4f) {
                    car.clampCrashedAboveTerrain(forceDrop = crashSettleTime > 2.4f)
                    car.haltAfterCrash()
                    crashSettled = true
                }
            }
        }

        emitParticles(dt, stepGas, stepBrake)
        updateTrackMarks(dt)
        updateParticles(dt)
        updatePopups(dt)

        updateCamera(dt)
        shake = if (reducedMotion) 0f else max(0f, shake - dt * 2.2f)
    }

    private fun simulateStep(gas: Float, brake: Float) {
        val wasAirborne = car.isAirborne
        val wind = WeatherSystem.windAccel(terrain.biome.hazard, terrain.biome, elapsed)
        if (wind != 0f && !car.crashed) car.vx += wind * STEP
        car.boost = if (nitroActive) ModeRules.NITRO_BOOST else 1f
        car.update(STEP, gas, brake)

        if (state != GameState.RUNNING) return

        ghostRecorder.capture(elapsed, car.x, car.y, car.angle, gas, brake)
        collectCoins()
        collectFuelCans()
        collectNitroCans()
        collectCrates()

        topSpeedKmh = max(topSpeedKmh, car.speedKmh)
        if (car.isAirborne) {
            airTime += STEP
            totalAirTime += STEP
            airRotation += car.angularVelocity * STEP
        }
        if (wasAirborne && !car.isAirborne && !car.crashed) {
            handleLanding()
        }
    }

    private fun burnFuel(dt: Float, gas: Float) {
        if (fuel <= 0f) return
        fuel = if (NativeCore.ensureLoaded()) {
            NativeCore.nativeFuelStep(fuel, maxFuel, dt, gas, car.rpm, car.speed, tuning.fuelBurn)
        } else {
            val rpmFactor = 0.55f + 0.65f * ((car.rpm - DriveMath.IDLE_RPM) /
                (DriveMath.REDLINE_RPM - DriveMath.IDLE_RPM)).coerceIn(0f, 1f)
            val load = 0.45f + gas * 2.45f * rpmFactor + (car.speed / 30f).coerceIn(0f, 1f) * 0.35f
            (fuel - load * tuning.fuelBurn * dt).coerceAtLeast(0f)
        }
    }

    /** Test hook: drains fuel deterministically without touching the tank cap. */
    fun drainFuelForTest(amount: Float) {
        fuel = (fuel - amount.coerceAtLeast(0f)).coerceIn(0f, maxFuel)
    }

    private fun collectFuelCans() {
        for (i in fuelCans.indices) {
            val can = fuelCans[i]
            if (can.collected) continue
            val hit = if (NativeCore.ensureLoaded()) {
                NativeCore.nativePickupHit(car.x, car.y - 0.1f, can.x, can.y, FUEL_RADIUS)
            } else {
                val dx = car.x - can.x
                val dy = (car.y - 0.1f) - can.y
                dx * dx + dy * dy < FUEL_RADIUS * FUEL_RADIUS
            }
            if (hit) {
                can.collected = true
                fuel = min(maxFuel, fuel + FUEL_CAN_REFILL)
                spawnCoinSparkle(can.x, can.y)
                popups.add(
                    Popup(
                        Loc.pick("سوخت +${FUEL_CAN_REFILL.toInt()}", "Fuel +${FUEL_CAN_REFILL.toInt()}"),
                        can.x, can.y - 0.35f, 1.1f, 1.1f, 0xFF7CFFB2.toInt()
                    )
                )
                listener?.onFuelPickup(FUEL_CAN_REFILL.toInt())
            }
        }
    }

    private fun buildFuelCans(): List<FuelCan> {
        val out = ArrayList<FuelCan>(18)
        var x = 122f
        while (x < 2360f) {
            // Keep cans off steep ramp lips and deep water: scan forward to the
            // nearest flatter landing/run-out within 12 m, otherwise drop slightly.
            var best = x
            var bestSlope = abs(terrain.slopeAt(x))
            var probe = x
            while (probe < x + 12f && probe < 2360f) {
                val slope = abs(terrain.slopeAt(probe))
                if (slope < bestSlope && slope < 0.30f) {
                    best = probe
                    bestSlope = slope
                }
                probe += 0.75f
            }
            out.add(FuelCan(best, terrain.surfaceY(best) - 0.85f))
            x += 148f
        }
        return out
    }

    private fun collectNitroCans() {
        if (!modeConfig.nitroEnabled) return
        for (i in nitroCans.indices) {
            val can = nitroCans[i]
            if (can.collected) continue
            val dx = car.x - can.x
            val dy = (car.y - 0.1f) - can.y
            if (dx * dx + dy * dy < FUEL_RADIUS * FUEL_RADIUS) {
                can.collected = true
                nitro = min(maxNitro, nitro + ModeRules.NITRO_REFILL)
                spawnCoinSparkle(can.x, can.y)
                popups.add(
                    Popup(
                        Loc.pick("نیترو +${ModeRules.NITRO_REFILL.toInt()}", "Nitro +${ModeRules.NITRO_REFILL.toInt()}"),
                        can.x, can.y - 0.35f, 1.1f, 1.1f, 0xFF9BE7FF.toInt()
                    )
                )
                listener?.onFuelPickup(ModeRules.NITRO_REFILL.toInt())
            }
        }
    }

    private fun buildNitroCans(): List<NitroCan> {
        val out = ArrayList<NitroCan>(14)
        if (!modeConfig.nitroEnabled) return out
        var x = 96f
        while (x < 2360f) {
            var best = x
            var bestSlope = abs(terrain.slopeAt(x))
            var probe = x
            while (probe < x + 10f && probe < 2360f) {
                val slope = abs(terrain.slopeAt(probe))
                if (slope < bestSlope && slope < 0.32f) {
                    best = probe
                    bestSlope = slope
                }
                probe += 0.75f
            }
            out.add(NitroCan(best, terrain.surfaceY(best) - 0.85f))
            x += 136f
        }
        return out
    }

    /** Roadside crates shatter on contact and pay a single coin each per run. */
    private fun collectCrates() {
        val crates = terrain.destructibles
        for (i in crates.indices) {
            val crate = crates[i]
            if (!crate.alive) continue
            val dx = car.x - crate.x
            if (dx > 1.2f) continue
            if (dx < -1.2f) break
            val dy = car.y - crate.y
            if (dx * dx + dy * dy < 1.1f * 1.1f) {
                crate.alive = false
                cratesBroken += 1
                spawnDustBurst(Vec2(crate.x, crate.y), 8)
                for (k in 0 until 4) {
                    addParticle(
                        crate.x + (random.nextFloat() - 0.5f) * 0.4f,
                        crate.y + (random.nextFloat() - 0.5f) * 0.3f,
                        (random.nextFloat() - 0.3f) * 4f,
                        -1.2f - random.nextFloat() * 2f,
                        0.45f + random.nextFloat() * 0.3f,
                        0.05f + random.nextFloat() * 0.05f,
                        KIND_SPARK
                    )
                }
                awardCoins(
                    1,
                    crate.x,
                    crate.y - 0.9f,
                    Loc.pick("جعبه +۱", "Crate +1"),
                    0xFFFFD180.toInt()
                )
            }
        }
    }

    /** 100 m milestones and the biome goal, awarded at most once each per run. */
    private fun handleGoals() {
        if (!runGoals.pending(distance)) return
        val rewards = runGoals.collect(distance)
        if (rewards.isEmpty()) return
        for (reward in rewards) {
            if (reward.isGoal) {
                awardCoins(
                    reward.coins,
                    car.x,
                    car.y - 1.55f,
                    Loc.pick("هدف محیط  +${reward.coins}", "Biome goal  +${reward.coins}"),
                    0xFF7CFFB2.toInt()
                )
                listener?.onGoalCompleted(reward.coins)
                shake = min(1f, shake + 0.35f)
            } else {
                lastMilestone = reward.meters
                awardCoins(
                    reward.coins,
                    car.x + 0.4f,
                    car.y - 0.95f,
                    Loc.pick("${reward.meters} متر  +${reward.coins}", "${reward.meters} m  +${reward.coins}"),
                    0xFF9BE7FF.toInt()
                )
                listener?.onMilestone(reward.meters, reward.coins)
            }
        }
    }

    /**
     * Coins are sorted by x, so only the handful inside the pickup window are tested.
     * The old scan touched every coin on the course at 120 Hz.
     */
    private fun collectCoins() {
        val minX = car.x - COIN_RADIUS
        val maxX = car.x + COIN_RADIUS
        var low = 0
        var high = coins.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (coins[mid].x < minX) low = mid + 1 else high = mid
        }

        var index = low
        while (index < coins.size) {
            val coin = coins[index]
            if (coin.x > maxX) break
            if (!coin.collected) {
                val hit = if (NativeCore.ensureLoaded()) {
                    NativeCore.nativePickupHit(car.x, car.y - 0.1f, coin.x, coin.y, COIN_RADIUS)
                } else {
                    val dx = car.x - coin.x
                    val dy = (car.y - 0.1f) - coin.y
                    dx * dx + dy * dy < COIN_RADIUS * COIN_RADIUS
                }
                if (hit) {
                    coin.collected = true
                    val gain = max(1, kotlin.math.round(1f * modeConfig.rewardMultiplier).toInt())
                    pickupCoins += gain
                    runCoins += gain
                    listener?.onCoinCollected(gain)
                    spawnCoinSparkle(coin.x, coin.y)
                    popups.add(Popup(Loc.pick("+۱", "+1"), coin.x, coin.y - 0.28f, 0.85f, 0.85f, 0xFFFFC857.toInt()))
                }
            }
            index++
        }
    }

    private fun handleLanding() {
        val impact = car.vy
        lastImpactSpeed = impact
        if (impact > 2.5f) {
            shake = min(1f, shake + 0.35f + impact * 0.05f)
            spawnDustBurst(car.rearWheel, 6 + (impact * 2f).toInt().coerceAtMost(10))
            spawnDustBurst(car.frontWheel, 4 + (impact * 2f).toInt().coerceAtMost(8))
            listener?.onLanding(impact)
        }

        bestAirTime = max(bestAirTime, airTime)
        if (airTime > 0.35f) jumpCount += 1
        val flips = floor(abs(airRotation) / TWO_PI + 0.18f).toInt()
        flipCount += flips
        when {
            flips > 0 -> {
                val bonus = flips * 3
                trickCount += 1
                awardCoins(bonus, car.x, car.y - 1.1f, Loc.pick("چرخش ×$flips", "Flip ×$flips"), 0xFFFF7043.toInt())
                listener?.onTrick(flips, airTime, bonus)
                shake = min(1f, shake + 0.25f)
            }

            airTime > 1.15f -> {
                val bonus = max(2, (airTime * 2f).toInt())
                trickCount += 1
                awardCoins(
                    bonus,
                    car.x,
                    car.y - 1.1f,
                    Loc.pick(String.format(Locale.US, "پرش %.1f ثانیه", airTime), String.format(Locale.US, "Air %.1f s", airTime)),
                    0xFF7CFFB2.toInt()
                )
                listener?.onTrick(0, airTime, bonus)
            }
        }

        airTime = 0f
        airRotation = 0f
    }

    private fun awardCoins(amount: Int, x: Float, y: Float, label: String, color: Int) {
        if (amount <= 0) return
        val scaled = max(1, kotlin.math.round(amount * modeConfig.rewardMultiplier).toInt())
        bonusCoins += scaled
        runCoins += scaled
        listener?.onCoinCollected(scaled)
        popups.add(Popup(label, x, y, 1.25f, 1.25f, color))
    }

    private fun updateCamera(dt: Float) {
        // Subtle lookahead in the direction of travel plus a small vertical lead
        // over jumps, smoothed so the horizon never snaps.
        val lookAhead = (car.vx * 0.34f).coerceIn(-1.8f, 4.8f)
        val verticalLead = (car.vy * 0.055f).coerceIn(-0.55f, 0.55f)
        val targetX = car.x + lookAhead - viewWidth * 0.36f
        val targetY = car.y - viewHeight * 0.45f + verticalLead
        val followX = if (reducedMotion) 0.85f else 1f - exp(-5.8f * dt)
        val followY = if (reducedMotion) 0.85f else 1f - exp(-4.4f * dt)
        cameraX += (targetX - cameraX) * followX
        cameraY += (targetY - cameraY) * followY
    }

    private fun snapCamera() {
        cameraX = car.x - viewWidth * 0.36f
        cameraY = car.y - viewHeight * 0.45f
    }

    /** Hard-follow the car immediately (used after teleporting in evidence scenes). */
    fun snapCameraToCar() = snapCamera()

    private fun updateTrackMarks(dt: Float) {
        if (trackLimit <= 0) {
            if (trackMarks.isNotEmpty()) trackMarks.clear()
            return
        }

        for (i in trackMarks.indices.reversed()) {
            val mark = trackMarks[i]
            mark.life -= dt
            if (mark.life <= 0f) trackMarks.removeAt(i)
        }

        if (state != GameState.RUNNING || car.isAirborne) {
            lastRearMarkX = Float.NaN
            lastFrontMarkX = Float.NaN
            return
        }

        val speed = abs(car.vx)
        if (speed < 1.1f) {
            lastRearMarkX = Float.NaN
            lastFrontMarkX = Float.NaN
            return
        }

        val intensity = ((speed - 1.1f) / 18f).coerceIn(0.18f, 1f) +
            (if (car.rearSlipping) 0.35f else 0f) +
            (if (car.brakeInput > 0.35f) 0.18f else 0f)

        if (car.rearGrounded) {
            lastRearMarkX = addTrackMark(car.rearWheel.x, lastRearMarkX, intensity.coerceAtMost(1f))
        } else {
            lastRearMarkX = Float.NaN
        }
        if (car.frontGrounded) {
            lastFrontMarkX = addTrackMark(car.frontWheel.x, lastFrontMarkX, intensity.coerceAtMost(1f) * 0.82f)
        } else {
            lastFrontMarkX = Float.NaN
        }
    }

    private fun addTrackMark(x: Float, lastX: Float, strength: Float): Float {
        if (!lastX.isNaN() && abs(x - lastX) < 0.20f) return lastX
        if (abs(x) > 20000f) return lastX
        val y = terrain.surfaceY(x)
        trackMarks.add(
            TrackMark(
                x = x,
                y = y,
                slope = terrain.slopeAt(x),
                life = 9f + strength * 3f,
                strength = strength
            )
        )
        while (trackMarks.size > trackLimit) trackMarks.removeAt(0)
        return x
    }

    private fun emitParticles(dt: Float, gas: Float, brake: Float) {
        if (state != GameState.RUNNING) return
        emitTimer += dt
        if (emitTimer < 0.025f / particleScale.coerceAtLeast(0.3f)) return
        emitTimer = 0f

        // Per-wheel surface dust: grass clips, dirt/rock pebbles, sand/snow plumes.
        fun wheelDust(wheel: Vec2, slip: Float, grounded: Boolean, drive: Float) {
            if (!grounded) return
            val surface = terrain.surfaceKindAt(wheel.x)
            val isGrass = surface == SurfaceKind.GRASS
            val isDirt = surface == SurfaceKind.DIRT || surface == SurfaceKind.ROCK || surface == SurfaceKind.MUD
            // Dust is a direct witness of tyre slip: when grip holds (slip below
            // the wheelspin threshold) the wheel throws nothing up.
            if (slip <= 1.2f) return
            val spin = ((slip - 1.2f) / 8.0f).coerceIn(0f, 1f)
            val intensity = spin
            val count = 1 + (spin * 2.4f).toInt()
            if (intensity > 0.02f) {
                for (k in 0 until count) {
                    val kind = when {
                        isGrass && random.nextFloat() < 0.55f -> KIND_GRASS
                        isDirt && random.nextFloat() < 0.35f -> KIND_PEBBLE
                        else -> KIND_DUST
                    }
                    val spray = if (surface == SurfaceKind.ROCK) 0.45f else 1f
                    addParticle(
                        wheel.x - 0.12f - random.nextFloat() * 0.22f,
                        wheel.y + 0.16f,
                        -0.8f - intensity * (2.8f + spin * 4.5f) + random.nextFloat() * 1.8f,
                        -0.25f - random.nextFloat() * (0.7f + intensity * 1.4f),
                        0.35f + random.nextFloat() * (0.35f + intensity * 0.45f),
                        (0.040f + random.nextFloat() * (0.045f + intensity * 0.065f)) * spray,
                        kind
                    )
                }
            }
            // Wheelspin smoke/dust plume is directly proportional to contact slip.
            if (slip > 2.2f) {
                val strength = min(1f, (slip - 2.2f) / 8.8f)
                val plume = 2 + (strength * 4.0f).toInt()
                for (k in 0 until plume) {
                    addParticle(
                        wheel.x - 0.10f - random.nextFloat() * 0.22f,
                        wheel.y + 0.22f - random.nextFloat() * 0.10f,
                        -1.2f - strength * 3.4f + random.nextFloat() * 1.6f,
                        -0.35f - random.nextFloat() * (1.0f + strength * 1.4f),
                        0.45f + random.nextFloat() * 0.5f,
                        0.065f + random.nextFloat() * (0.065f + strength * 0.12f),
                        if (isGrass && random.nextFloat() < 0.4f) KIND_GRASS else KIND_DUST
                    )
                }
            }
        }

        wheelDust(car.rearWheel, car.rearSlipSpeed, car.rearGrounded, gas)
        wheelDust(car.frontWheel, car.frontSlipSpeed, car.frontGrounded, gas * 0.7f)

        if (brake > 0.12f && car.frontGrounded && car.speed > 4f) {
            val wheel = car.frontWheel
            addParticle(
                wheel.x + 0.08f, wheel.y + 0.22f,
                -0.6f + random.nextFloat() * 1.2f,
                -0.3f - random.nextFloat() * 0.9f,
                0.35f + random.nextFloat() * 0.3f,
                0.045f + random.nextFloat() * 0.06f,
                KIND_SMOKE
            )
        }

        // Exhaust smoke pulses with throttle/load; light haze at idle, thick under gas.
        val exhaustRate = 0.35f + gas * 1.4f
        if (random.nextFloat() < exhaustRate * 0.9f) {
            val pipe = Vec2(-1.02f, 0.30f).rotated(car.angle)
            addParticle(
                car.x + pipe.x, car.y + pipe.y,
                -1.8f - gas * 1.6f - random.nextFloat() * 0.9f - car.vx * 0.15f,
                -0.5f - random.nextFloat() * (0.5f + gas * 0.8f),
                0.55f + random.nextFloat() * 0.45f,
                0.030f + gas * 0.04f + random.nextFloat() * 0.045f,
                KIND_SMOKE
            )
        }
    }

    private fun spawnCoinSparkle(x: Float, y: Float) {
        val count = (6 * particleScale).toInt().coerceIn(2, 9)
        for (i in 0 until count) {
            addParticle(
                x + (random.nextFloat() - 0.5f) * 0.5f,
                y + (random.nextFloat() - 0.5f) * 0.5f,
                (random.nextFloat() - 0.5f) * 2.5f,
                -1f - random.nextFloat() * 2f,
                0.35f + random.nextFloat() * 0.3f,
                0.035f + random.nextFloat() * 0.035f,
                KIND_GOLD
            )
        }
    }

    private fun spawnDustBurst(center: Vec2, countRaw: Int) {
        val count = (countRaw * particleScale).toInt().coerceIn(2, 16)
        for (i in 0 until count) {
            addParticle(
                center.x + (random.nextFloat() - 0.5f) * 0.5f,
                center.y + 0.25f,
                (random.nextFloat() - 0.5f) * 4f,
                -0.5f - random.nextFloat() * 2.5f,
                0.5f + random.nextFloat() * 0.5f,
                0.06f + random.nextFloat() * 0.09f,
                KIND_DUST
            )
        }
    }

    private fun spawnCrashBurst() {
        val center = Vec2(car.x, car.y)
        val count = (26 * particleScale).toInt().coerceIn(10, 36)
        for (i in 0 until count) {
            addParticle(
                center.x + (random.nextFloat() - 0.5f) * 1.4f,
                center.y + (random.nextFloat() - 0.5f) * 0.6f,
                (random.nextFloat() - 0.5f) * 9f,
                (random.nextFloat() - 0.7f) * 7f,
                0.6f + random.nextFloat() * 0.8f,
                0.05f + random.nextFloat() * 0.1f,
                if (i % 3 == 0) KIND_SPARK else KIND_DUST
            )
        }
    }

    private fun addParticle(
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        life: Float,
        size: Float,
        kind: Int
    ) {
        if (particles.size > (220 * particleScale).toInt().coerceAtLeast(50)) return
        particles.add(Particle(x, y, vx, vy, life, life, size, kind))
    }

    private fun updateParticles(dt: Float) {
        var i = particles.size - 1
        while (i >= 0) {
            val particle = particles[i]
            particle.life -= dt
            if (particle.life <= 0f) {
                particles.removeAt(i)
            } else {
                particle.x += particle.vx * dt
                particle.y += particle.vy * dt
                when (particle.kind) {
                    KIND_SMOKE -> {
                        particle.vy -= 1.5f * dt
                        particle.vx *= 1f - 1.4f * dt
                        particle.size += 0.12f * dt
                    }

                    KIND_SPARK -> {
                        particle.vy += 9f * dt
                        particle.vx *= 1f - 0.8f * dt
                    }

                    KIND_GOLD -> {
                        particle.vy += 2.5f * dt
                        particle.vx *= 1f - 0.5f * dt
                    }

                    KIND_GRASS -> {
                        particle.vy += 5.5f * dt
                        particle.vx *= 1f - 2.8f * dt
                        particle.vy *= 1f - 1.2f * dt
                    }

                    KIND_PEBBLE -> {
                        particle.vy += 11f * dt
                        particle.vx *= 1f - 0.6f * dt
                    }

                    else -> {
                        particle.vy += 0.6f * dt
                        particle.vx *= 1f - 2.2f * dt
                        particle.size += 0.05f * dt
                    }
                }
            }
            i--
        }
    }

    private fun updatePopups(dt: Float) {
        var i = popups.size - 1
        while (i >= 0) {
            val popup = popups[i]
            popup.life -= dt
            popup.y -= dt * 0.9f
            if (popup.life <= 0f) {
                popups.removeAt(i)
            }
            i--
        }
    }
}
