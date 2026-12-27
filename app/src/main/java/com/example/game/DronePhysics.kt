package com.example.game

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * Switchable FPV quadcopter physics simulator:
 * - EASY_AUTO: Self-levelling Angle mode (smoothly levels on release, capped ±38° tilt!)
 * - HARD_ACRO: Pure Acro rate mode (zero self-levelling, full flips & rolls!)
 * - Toggleable Auto-Hover Assist (vertical damping & effortless hover hold near center throttle)
 * - Quick forgiving bounce on light taps vs dramatic crash & respawn on hard high-speed hits
 */
class DronePhysics(private val world: JungleWorld) {

    var position: Vec3 = world.startSpawnPos
        private set
    var velocity: Vec3 = Vec3(0f, 0f, 0f)
        private set
    var orientation: Quat = Quat.fromYaw(world.startSpawnYaw)
        private set

    var angularVelocity: Vec3 = Vec3(0f, 0f, 0f)
        private set

    var phase: GamePhase = GamePhase.MENU
        private set

    @Volatile var flightMode: FlightMode = FlightMode.EASY_AUTO
        private set
    @Volatile var hoverAssist: Boolean = true
        private set

    @Volatile var cameraTiltDeg: Int = 25
        private set
    @Volatile var cameraUptiltQuat: Quat = Quat.fromAxisAngle(Vec3(1f, 0f, 0f), Math.toRadians(25.0).toFloat())
        private set

    @Volatile var rateProfileName: String = "ACRO"
        private set
    @Volatile private var rateScale: Float = 1.0f

    var currentRingIndex: Int = 0
        private set
    var elapsedMs: Long = 0L
        private set
    var crashesCount: Int = 0
        private set
    var ringSplits = ArrayList<Long>(10)

    var crashReason: String = ""
        private set
    var crashTimerSec: Float = 0f
        private set
    val autoRespawnDelaySec = 1.55f

    var brushFlashTimerSec: Float = 0f
        private set

    var lastSplitFlash: String? = null
        private set
    var splitFlashSeq: Int = 0
        private set
    var splitFlashTimerSec: Float = 0f
        private set

    var onRingCleared: ((ringIndex: Int, splitMs: Long, isFinish: Boolean) -> Unit)? = null
    var onCrash: ((reason: String, impactSpeed: Float) -> Unit)? = null
    var onBrushTap: ((speed: Float) -> Unit)? = null
    var onRespawn: (() -> Unit)? = null

    private val gravity = 9.81f
    private val maxThrustAccel = 40.5f
    private val linearDrag = 0.24f
    private val quadraticDrag = 0.0175f
    private val droneRadius = 0.34f
    // Forgiving quick bounce on light taps, crash only on hard impacts!
    private val hardGroundImpactSpeed = 7.4f
    private val hardTreeImpactSpeed = 7.2f

    val baseHorizontalFovDeg: Float = 110f

    private val maxPitchRateRad = Math.toRadians(420.0).toFloat()
    private val maxRollRateRad = Math.toRadians(460.0).toFloat()
    private val maxYawRateRad = Math.toRadians(340.0).toFloat()
    private val maxAutoAngleRad = Math.toRadians(38.0).toFloat()
    private val angularResponse = 14.5f

    private var smoothedThrottle = 0f
    private var prevPos = position
    private var brushCooldownSec = 0f

    var cameraShake: Float = 0f
        private set
    var worldTimeSec: Float = 0f
        private set

    fun toggleFlightMode() {
        flightMode = if (flightMode == FlightMode.EASY_AUTO) FlightMode.HARD_ACRO else FlightMode.EASY_AUTO
    }

    fun setFlightModeDirect(mode: FlightMode) {
        flightMode = mode
    }

    fun toggleHoverAssist() {
        hoverAssist = !hoverAssist
    }

    fun setHoverAssistDirect(enabled: Boolean) {
        hoverAssist = enabled
    }

    fun setRateProfile(index: Int) {
        when (index) {
            1 -> { rateProfileName = "CINE"; rateScale = 0.62f }
            3 -> { rateProfileName = "PRO"; rateScale = 1.35f }
            else -> { rateProfileName = "ACRO"; rateScale = 1.0f }
        }
    }

    fun cycleCameraTilt() {
        cameraTiltDeg = when (cameraTiltDeg) {
            15 -> 25
            25 -> 35
            else -> 15
        }
        cameraUptiltQuat = Quat.fromAxisAngle(Vec3(1f, 0f, 0f), Math.toRadians(cameraTiltDeg.toDouble()).toFloat())
    }

    fun startNewRace() {
        currentRingIndex = 0
        elapsedMs = 0L
        crashesCount = 0
        ringSplits.clear()
        crashReason = ""
        crashTimerSec = 0f
        brushFlashTimerSec = 0f
        lastSplitFlash = null
        splitFlashTimerSec = 0f
        respawnAt(world.startSpawnPos, world.startSpawnYaw)
        orientation = orientation * Quat.fromAxisAngle(Vec3(1f, 0f, 0f), Math.toRadians(-7.0).toFloat())
        velocity = orientation.rotate(Vec3(0f, 0f, -1f)) * 4.5f
        phase = GamePhase.RACING
    }

    fun respawnAtLastRing() {
        val checkpointRing = world.rings[currentRingIndex.coerceIn(0, world.rings.lastIndex)]
        respawnAt(checkpointRing.spawnPos, checkpointRing.spawnYaw)
        orientation = orientation * Quat.fromAxisAngle(Vec3(1f, 0f, 0f), Math.toRadians(-5.0).toFloat())
        velocity = Vec3(0f, 0f, 0f)
        crashReason = ""
        crashTimerSec = 0f
        phase = GamePhase.RACING
        onRespawn?.invoke()
    }

    fun goToMenu() {
        phase = GamePhase.MENU
        crashReason = ""
        crashTimerSec = 0f
        brushFlashTimerSec = 0f
        cameraShake = 0f
    }

    fun togglePause() {
        when (phase) {
            GamePhase.RACING -> phase = GamePhase.PAUSED
            GamePhase.PAUSED -> phase = GamePhase.RACING
            else -> {}
        }
    }

    private fun respawnAt(pos: Vec3, yaw: Float) {
        position = pos
        prevPos = pos
        velocity = Vec3(0f, 0f, 0f)
        angularVelocity = Vec3(0f, 0f, 0f)
        orientation = Quat.fromYaw(yaw)
        cameraShake = 0f
    }

    private fun applyExpo(value: Float, expo: Float = 0.42f): Float {
        val v = value.coerceIn(-1f, 1f)
        return v * (1f - expo) + v * v * v * expo
    }

    fun step(dtRaw: Float, input: ControlInput) {
        val dt = dtRaw.coerceIn(0f, 0.05f)
        worldTimeSec += dt

        if (brushCooldownSec > 0f) brushCooldownSec = (brushCooldownSec - dt).coerceAtLeast(0f)
        if (brushFlashTimerSec > 0f) brushFlashTimerSec = (brushFlashTimerSec - dt).coerceAtLeast(0f)
        if (splitFlashTimerSec > 0f) {
            splitFlashTimerSec = (splitFlashTimerSec - dt).coerceAtLeast(0f)
            if (splitFlashTimerSec == 0f) lastSplitFlash = null
        }

        when (phase) {
            GamePhase.MENU, GamePhase.PAUSED -> {
                cameraShake = 0f
                return
            }
            GamePhase.FINISHED -> {
                velocity = velocity * (1f - dt * 1.4f)
                position += velocity * dt
                val floor = max(world.waterLevel + 1.8f, world.terrainHeight(position.x, position.z) + 2.0f)
                if (position.y < floor) position = Vec3(position.x, floor, position.z)
                cameraShake = (cameraShake - dt * 2f).coerceAtLeast(0f)
                return
            }
            GamePhase.CRASHED -> {
                velocity = velocity * (1f - dt * 2.2f) + Vec3(0f, -gravity * 0.6f * dt, 0f)
                position += velocity * dt
                val groundY = max(world.waterLevel - 0.15f, world.terrainHeight(position.x, position.z) + 0.25f)
                if (position.y < groundY) {
                    position = Vec3(position.x, groundY, position.z)
                    velocity = Vec3(velocity.x * 0.4f, abs(velocity.y) * 0.25f, velocity.z * 0.4f)
                    angularVelocity = angularVelocity * (1f - dt * 4f)
                }
                orientation = Quat.integrateAngularVelocity(orientation, angularVelocity, dt)
                cameraShake = (cameraShake - dt * 1.6f).coerceAtLeast(0f)

                crashTimerSec += dt
                if (crashTimerSec >= autoRespawnDelaySec) {
                    respawnAtLastRing()
                }
                return
            }
            GamePhase.RACING -> elapsedMs += (dt * 1000f).toLong()
        }

        prevPos = position

        val targetThr = input.throttle.coerceIn(0f, 1f)
        val spoolRate = if (targetThr > smoothedThrottle) 18f else 12f
        smoothedThrottle += (targetThr - smoothedThrottle) * (1f - exp(-spoolRate * dt))

        val targetOmega = if (flightMode == FlightMode.EASY_AUTO) {
            // --- EASY AUTO-LEVEL (Angle mode: capped ±38° tilt, returns level automatically!) ---
            val curFwd = orientation.rotate(Vec3(0f, 0f, -1f))
            val curRight = orientation.rotate(Vec3(1f, 0f, 0f))
            // Current pitch (+ = nose up) and roll (+ = right wing down)
            val curPitch = atan2(curFwd.y.toDouble(), sqrt((curFwd.x * curFwd.x + curFwd.z * curFwd.z).toDouble())).toFloat()
            val curRoll = atan2(-curRight.y.toDouble(), sqrt((curRight.x * curRight.x + curRight.z * curRight.z).toDouble())).toFloat()

            val desiredPitch = input.pitch * maxAutoAngleRad
            val desiredRoll = input.roll * maxAutoAngleRad
            val angleKp = 7.6f * rateScale.coerceIn(0.75f, 1.35f)
            val pitchCmd = ((desiredPitch - curPitch) * angleKp).coerceIn(-maxPitchRateRad, maxPitchRateRad)
            val rollCmd = (-(desiredRoll - curRoll) * angleKp).coerceIn(-maxRollRateRad, maxRollRateRad)
            val yawCmd = -applyExpo(input.yaw, 0.30f) * maxYawRateRad * 0.85f * rateScale
            Vec3(pitchCmd, yawCmd, rollCmd)
        } else {
            // --- HARD ACRO (Pure zero self-levelling quaternion rates!) ---
            Vec3(
                applyExpo(input.pitch) * maxPitchRateRad * rateScale,
                -applyExpo(input.yaw) * maxYawRateRad * rateScale,
                -applyExpo(input.roll) * maxRollRateRad * rateScale
            )
        }

        val rateBlend = 1f - exp(-angularResponse * dt)
        angularVelocity = angularVelocity + (targetOmega - angularVelocity) * rateBlend
        orientation = Quat.integrateAngularVelocity(orientation, angularVelocity, dt)

        // Thrust vector along body +Y
        val bodyUp = orientation.rotate(Vec3(0f, 1f, 0f))
        val thrustCurve = 0.08f + 0.92f * (smoothedThrottle * 0.72f + smoothedThrottle * smoothedThrottle * 0.28f)
        var thrustMag = smoothedThrottle * maxThrustAccel * (if (smoothedThrottle < 0.01f) 0f else thrustCurve.coerceAtLeast(0.05f))

        // Auto-Hover Assist: gently counteracts gravity & vertical sink when throttle is in cruise zone
        val extraHoverY = if (hoverAssist) {
            val hoverBias = (1f - abs(smoothedThrottle - 0.30f) * 2.2f).coerceIn(0f, 1f)
            (-velocity.y * 4.2f * hoverBias) + (if (smoothedThrottle in 0.18f..0.44f) 3.4f * hoverBias else 0f)
        } else 0f

        if (flightMode == FlightMode.EASY_AUTO && hoverAssist && bodyUp.y > 0.35f) {
            // Mild extra lift compensation so banking forward doesn't drop altitude abruptly
            thrustMag /= bodyUp.y.coerceIn(0.68f, 1.0f)
        }

        val thrustAccel = bodyUp * thrustMag
        val gravityAccel = Vec3(0f, -gravity + extraHoverY, 0f)
        val speed = velocity.length()
        val dragAccel = velocity * (-(linearDrag + quadraticDrag * speed))

        velocity += (thrustAccel + gravityAccel + dragAccel) * dt
        position += velocity * dt

        // Soft valley perimeter keep-in
        val maxX = world.worldMaxX - 10f
        val maxZ = world.worldMaxZ - 10f
        val minZ = world.worldMinZ + 10f
        if (abs(position.x) > maxX) {
            position = Vec3(maxX * sign(position.x), position.y, position.z)
            velocity = Vec3(-velocity.x * 0.4f, velocity.y, velocity.z)
        }
        if (position.z > maxZ || position.z < minZ) {
            position = Vec3(position.x, position.y, position.z.coerceIn(minZ, maxZ))
            velocity = Vec3(velocity.x, velocity.y, -velocity.z * 0.4f)
        }
        if (position.y > 44f) {
            position = Vec3(position.x, 44f, position.z)
            velocity = Vec3(velocity.x, min(0f, velocity.y), velocity.z)
        }

        val targetShake = (smoothedThrottle * 0.20f + ((speed - 12f) / 28f).coerceIn(0f, 1f) * 0.44f).coerceIn(0f, 0.72f)
        cameraShake += (targetShake - cameraShake) * (dt * 10f).coerceAtMost(1f)

        checkRingCrossing()
        checkCollisions()
    }

    private fun checkRingCrossing() {
        if (currentRingIndex >= world.rings.size) return
        val ring = world.rings[currentRingIndex]
        val d0 = (prevPos - ring.center).dot(ring.normal)
        val d1 = (position - ring.center).dot(ring.normal)
        val crossed = (d0 <= 0f && d1 >= 0f) || (d0 >= 0f && d1 <= 0f)
        if (crossed) {
            val denom = d0 - d1
            val t = if (abs(denom) > 1e-5f) (d0 / denom).coerceIn(0f, 1f) else 0.5f
            val hitPt = prevPos + (position - prevPos) * t
            if ((hitPt - ring.center).length() <= ring.radius + 0.55f) {
                ringSplits.add(elapsedMs)
                val clearedIdx = currentRingIndex
                val isFinish = clearedIdx == world.rings.lastIndex
                currentRingIndex++
                lastSplitFlash = if (isFinish) {
                    "FINISH!  ${formatMs(elapsedMs)}"
                } else {
                    "RING ${clearedIdx + 1}/10  •  ${formatMs(elapsedMs)}"
                }
                splitFlashSeq++
                splitFlashTimerSec = 1.6f
                onRingCleared?.invoke(clearedIdx, elapsedMs, isFinish)
                if (isFinish) phase = GamePhase.FINISHED
            }
        }
    }

    private fun checkCollisions() {
        val groundY = world.terrainHeight(position.x, position.z)
        val surfaceFloor = max(groundY, world.waterLevel - 0.10f)

        // 1. Ground / shallow water: quick forgiving bounce on gentle touch, crash on hard slam
        if (position.y - droneRadius < surfaceFloor) {
            val impactSpeed = abs(velocity.y)
            val isWater = groundY < world.waterLevel - 0.05f && position.y - droneRadius < world.waterLevel
            if (impactSpeed >= hardGroundImpactSpeed || (isWater && velocity.length() > 11.5f)) {
                triggerCrash(if (isWater) "STREAM SLAM" else "GROUND SLAM", impactSpeed)
                return
            } else {
                position = Vec3(position.x, surfaceFloor + droneRadius, position.z)
                velocity = Vec3(velocity.x * 0.80f, max(1.6f, abs(velocity.y) * 0.42f), velocity.z * 0.80f)
                triggerBrush(impactSpeed)
            }
        }

        // 2. Cedar trunks & boulders: glancing side taps bounce safely; hard head-on hits crash!
        val colliders = world.cylinderColliders
        for (i in 0 until colliders.size) {
            val c = colliders[i]
            if (position.y < c.baseY || position.y > c.topY) continue
            val dx = position.x - c.x
            val dz = position.z - c.z
            val minR = c.radius + droneRadius
            val dSq = dx * dx + dz * dz
            if (dSq < minR * minR) {
                val d = sqrt(dSq).coerceAtLeast(1e-4f)
                val nx = dx / d
                val nz = dz / d
                // Only crash on hard HEAD-ON normal impact velocity (glancing brushes bounce cleanly!)
                val headOnSpeed = -(velocity.x * nx + velocity.z * nz)
                if (headOnSpeed >= hardTreeImpactSpeed) {
                    triggerCrash(c.label, headOnSpeed)
                    return
                } else {
                    position = Vec3(c.x + nx * (minR + 0.08f), position.y, c.z + nz * (minR + 0.08f))
                    val reflect = (-(velocity.x * nx + velocity.z * nz)).coerceAtLeast(0f)
                    velocity = Vec3(
                        velocity.x * 0.78f + nx * (reflect * 1.45f + 2.4f),
                        velocity.y * 0.86f + 0.6f,
                        velocity.z * 0.78f + nz * (reflect * 1.45f + 2.4f)
                    )
                    triggerBrush(headOnSpeed)
                }
            }
        }

        val rocks = world.sphereColliders
        for (i in 0 until rocks.size) {
            val r = rocks[i]
            val delta = position - r.center
            val minR = r.radius + droneRadius
            val dSq = delta.lengthSq()
            if (dSq < minR * minR) {
                val n = delta.normalized()
                val headOnSpeed = -velocity.dot(n)
                if (headOnSpeed >= hardTreeImpactSpeed) {
                    triggerCrash(r.label, headOnSpeed)
                    return
                } else {
                    position = r.center + n * (minR + 0.08f)
                    velocity = velocity * 0.75f + n * (headOnSpeed.coerceAtLeast(0f) * 1.35f + 2.5f)
                    triggerBrush(headOnSpeed)
                }
            }
        }
    }

    private fun triggerBrush(impactSpeed: Float) {
        if (brushCooldownSec > 0f) return
        brushCooldownSec = 0.25f
        brushFlashTimerSec = 0.28f
        cameraShake = max(cameraShake, 0.55f)
        onBrushTap?.invoke(impactSpeed)
    }

    private fun triggerCrash(reason: String, impactSpeed: Float) {
        phase = GamePhase.CRASHED
        crashReason = reason
        crashTimerSec = 0f
        crashesCount++
        cameraShake = 1.0f
        angularVelocity = Vec3(
            if (velocity.z > 0) 6.5f else -7.5f,
            4.5f,
            if (velocity.x > 0) -9.5f else 9.5f
        )
        velocity = velocity * (-0.32f) + Vec3(0f, 3.2f, 0f)
        onCrash?.invoke(reason, impactSpeed)
    }

    fun getCameraOrientation(): Quat = (orientation * cameraUptiltQuat).normalized()

    fun getEffectiveHorizontalFovDeg(): Float {
        val speedBonus = ((velocity.length() - 10f) / 26f).coerceIn(0f, 1f) * 9.5f
        return baseHorizontalFovDeg + speedBonus
    }

    fun getHeightAboveGround(): Float {
        val floor = max(world.waterLevel, world.terrainHeight(position.x, position.z))
        return (position.y - floor).coerceAtLeast(0f)
    }

    fun getSpeedMps(): Float = velocity.length()
    fun getSpeedKmh(): Float = velocity.length() * 3.6f

    fun getHorizonRollDeg(): Float {
        val right = orientation.rotate(Vec3(1f, 0f, 0f))
        return Math.toDegrees(atan2(right.y.toDouble(), sqrt((right.x * right.x + right.z * right.z).toDouble()))).toFloat()
    }

    fun getHorizonPitchNorm(): Float = orientation.rotate(Vec3(0f, 0f, -1f)).y.coerceIn(-1f, 1f)

    fun getSmoothedThrottle(): Float = smoothedThrottle

    companion object {
        fun formatMs(ms: Long): String {
            val totalSeconds = ms / 1000L
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            val hundredths = (ms % 1000L) / 10L
            return "%02d:%02d.%02d".format(minutes, seconds, hundredths)
        }
    }
}
