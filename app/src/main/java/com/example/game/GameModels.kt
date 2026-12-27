package com.example.game

import android.opengl.Matrix
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class GamePhase {
    MENU,
    RACING,
    PAUSED,
    CRASHED,
    FINISHED
}

enum class FlightMode(val label: String) {
    EASY_AUTO("AUTO"),
    HARD_ACRO("ACRO")
}

enum class LightingMood(val label: String) {
    MORNING("MORN"),
    MIST("MIST"),
    STORM("STRM")
}

data class Vec3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec3) = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x
    )
    fun lengthSq() = x * x + y * y + z * z
    fun length() = sqrt(lengthSq())
    fun normalized(): Vec3 {
        val l = length()
        return if (l > 1e-6f) Vec3(x / l, y / l, z / l) else Vec3(0f, 1f, 0f)
    }
}

data class Quat(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f, val w: Float = 1f) {
    fun normalized(): Quat {
        val l = sqrt(x * x + y * y + z * z + w * w)
        return if (l > 1e-6f) Quat(x / l, y / l, z / l, w / l) else IDENTITY
    }

    operator fun times(o: Quat): Quat = Quat(
        w * o.x + x * o.w + y * o.z - z * o.y,
        w * o.y - x * o.z + y * o.w + z * o.x,
        w * o.z + x * o.y - y * o.x + z * o.w,
        w * o.w - x * o.x - y * o.y - z * o.z
    )

    fun rotate(v: Vec3): Vec3 {
        val qx = x; val qy = y; val qz = z; val qw = w
        val ix = qw * v.x + qy * v.z - qz * v.y
        val iy = qw * v.y + qz * v.x - qx * v.z
        val iz = qw * v.z + qx * v.y - qy * v.x
        val iw = -qx * v.x - qy * v.y - qz * v.z
        return Vec3(
            ix * qw + iw * -qx + iy * -qz - iz * -qy,
            iy * qw + iw * -qy + iz * -qx - ix * -qz,
            iz * qw + iw * -qz + ix * -qy - iy * -qx
        )
    }

    fun toRotationMatrix(out: FloatArray) {
        val xx = x * x; val yy = y * y; val zz = z * z
        val xy = x * y; val xz = x * z; val yz = y * z
        val wx = w * x; val wy = w * y; val wz = w * z

        out[0] = 1f - 2f * (yy + zz)
        out[1] = 2f * (xy + wz)
        out[2] = 2f * (xz - wy)
        out[3] = 0f

        out[4] = 2f * (xy - wz)
        out[5] = 1f - 2f * (xx + zz)
        out[6] = 2f * (yz + wx)
        out[7] = 0f

        out[8] = 2f * (xz + wy)
        out[9] = 2f * (yz - wx)
        out[10] = 1f - 2f * (xx + yy)
        out[11] = 0f

        out[12] = 0f
        out[13] = 0f
        out[14] = 0f
        out[15] = 1f
    }

    companion object {
        val IDENTITY = Quat(0f, 0f, 0f, 1f)

        fun fromAxisAngle(axis: Vec3, radians: Float): Quat {
            val n = axis.normalized()
            val half = radians * 0.5f
            val s = sin(half)
            return Quat(n.x * s, n.y * s, n.z * s, cos(half)).normalized()
        }

        fun fromYaw(yawRad: Float): Quat = fromAxisAngle(Vec3(0f, 1f, 0f), yawRad)

        /** Small-angle integration dq = 0.5 * (wx, wy, wz, 0) * q */
        fun integrateAngularVelocity(q: Quat, localOmega: Vec3, dt: Float): Quat {
            val halfDt = 0.5f * dt
            val wx = localOmega.x
            val wy = localOmega.y
            val wz = localOmega.z
            val dq = Quat(
                q.w * wx + q.y * wz - q.z * wy,
                q.w * wy - q.x * wz + q.z * wx,
                q.w * wz + q.x * wy - q.y * wx,
                -q.x * wx - q.y * wy - q.z * wz
            )
            return Quat(
                q.x + dq.x * halfDt,
                q.y + dq.y * halfDt,
                q.z + dq.z * halfDt,
                q.w + dq.w * halfDt
            ).normalized()
        }
    }
}

data class ControlInput(
    val throttle: Float = 0f,   // 0..1
    val yaw: Float = 0f,        // -1 (left) .. +1 (right)
    val pitch: Float = 0f,      // -1 (nose down/forward) .. +1 (nose up/back)
    val roll: Float = 0f        // -1 (left bank) .. +1 (right bank)
)

data class CheckpointRing(
    val index: Int,
    val center: Vec3,
    val normal: Vec3,   // Unit direction the drone should fly through
    val radius: Float = 4.6f,
    val spawnPos: Vec3,
    val spawnYaw: Float
)

data class CylinderCollider(
    val x: Float,
    val z: Float,
    val baseY: Float,
    val topY: Float,
    val radius: Float,
    val label: String = "TREE IMPACT"
)

data class SphereCollider(
    val center: Vec3,
    val radius: Float,
    val label: String = "ROCK IMPACT"
)

/** Flat packed instance data: 16 floats model matrix + 4 floats RGBA tint = 20 floats per instance */
class InstanceBufferData(val count: Int, val floats: FloatArray)

class Mat4Helper {
    val tmp = FloatArray(16)
    val tmp2 = FloatArray(16)

    fun setTransform(
        out: FloatArray,
        offset: Int,
        px: Float, py: Float, pz: Float,
        rotXDeg: Float, rotYDeg: Float, rotZDeg: Float,
        sx: Float, sy: Float, sz: Float
    ) {
        Matrix.setIdentityM(tmp, 0)
        Matrix.translateM(tmp, 0, px, py, pz)
        if (rotYDeg != 0f) Matrix.rotateM(tmp, 0, rotYDeg, 0f, 1f, 0f)
        if (rotXDeg != 0f) Matrix.rotateM(tmp, 0, rotXDeg, 1f, 0f, 0f)
        if (rotZDeg != 0f) Matrix.rotateM(tmp, 0, rotZDeg, 0f, 0f, 1f)
        Matrix.scaleM(tmp, 0, sx, sy, sz)
        System.arraycopy(tmp, 0, out, offset, 16)
    }
}

data class HudState(
    val phase: GamePhase = GamePhase.MENU,
    val speedKmh: Float = 0f,
    val heightMeters: Float = 0f,
    val throttlePct: Float = 0f,
    val elapsedMs: Long = 0L,
    val bestTimeMs: Long? = null,
    val isNewBest: Boolean = false,
    val currentRingIndex: Int = 0,     // 0..9
    val totalRings: Int = 10,
    val nextRingDistance: Float = 0f,
    val arrowScreenX: Float = 0.5f,    // 0..1 normalized
    val arrowScreenY: Float = 0.35f,   // 0..1 normalized
    val arrowAngleDeg: Float = 0f,     // rotation when pointing off-center
    val isRingInView: Boolean = true,
    val horizonRollDeg: Float = 0f,
    val horizonPitchOffset: Float = 0f, // -1..1
    val crashReason: String = "",
    val crashRespawnProgress: Float = 0f, // 0..1
    val lastRingSplitFlash: String? = null,
    val splitFlashSeq: Int = 0,
    val ringSplitMs: List<Long> = emptyList(),
    val crashesCount: Int = 0,
    val throttleStick: Float = 0f,     // 0..1 for display feedback
    val yawStick: Float = 0f,
    val pitchStick: Float = 0f,
    val rollStick: Float = 0f,
    val usingKeyboard: Boolean = false,
    val rateProfile: String = "ACRO",
    val cameraTiltDeg: Int = 25,
    val turboActive: Boolean = false,
    val keyW: Boolean = false,
    val keyS: Boolean = false,
    val keyA: Boolean = false,
    val keyD: Boolean = false,
    val keyUp: Boolean = false,
    val keyDown: Boolean = false,
    val keyLeft: Boolean = false,
    val keyRight: Boolean = false,
    val flightMode: FlightMode = FlightMode.EASY_AUTO,
    val hoverAssist: Boolean = true,
    val lightingMood: LightingMood = LightingMood.MIST,
    val brushActive: Boolean = false
)
