package com.example.game

import android.view.KeyEvent
import com.example.gl.KeySnapshot
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.exp

/**
 * Combines full computer keyboard shortcuts (W/S throttle, A/D or Q/E yaw,
 * Arrows pitch/roll, Shift turbo boost) with physical Mode-2 dual-gimbal touch sticks.
 * Keyboard directional keys ramp smoothly with subtle FPV spring feel.
 */
class InputController {

    private val pressedKeys = ConcurrentHashMap.newKeySet<Int>()

    // Persistent throttle level (0..1) shared seamlessly between W/S keyboard and left gimbal
    @Volatile var throttle: Float = 0.28f
    @Volatile private var touchYaw: Float = 0f
    @Volatile private var touchPitch: Float = 0f
    @Volatile private var touchRoll: Float = 0f

    private var smoothKeyYaw = 0f
    private var smoothKeyPitch = 0f
    private var smoothKeyRoll = 0f

    private var lastSampleNanos = 0L

    fun resetForTakeoff(hoverThrottle: Float = 0.28f) {
        throttle = hoverThrottle
        touchYaw = 0f
        touchPitch = 0f
        touchRoll = 0f
        smoothKeyYaw = 0f
        smoothKeyPitch = 0f
        smoothKeyRoll = 0f
        lastSampleNanos = System.nanoTime()
    }

    fun setLeftStick(newThrottle: Float, newYaw: Float) {
        throttle = newThrottle.coerceIn(0f, 1f)
        touchYaw = newYaw.coerceIn(-1f, 1f)
    }

    fun setRightStick(newPitch: Float, newRoll: Float) {
        touchPitch = newPitch.coerceIn(-1f, 1f)
        touchRoll = newRoll.coerceIn(-1f, 1f)
    }

    fun handleKeyDown(keyCode: Int): Boolean {
        val relevant = isFlightKey(keyCode)
        if (relevant) pressedKeys.add(keyCode)
        return relevant
    }

    fun handleKeyUp(keyCode: Int): Boolean {
        val relevant = isFlightKey(keyCode)
        if (relevant) pressedKeys.remove(keyCode)
        return relevant
    }

    fun clearKeys() {
        pressedKeys.clear()
        touchYaw = 0f
        touchPitch = 0f
        touchRoll = 0f
        smoothKeyYaw = 0f
        smoothKeyPitch = 0f
        smoothKeyRoll = 0f
    }

    private fun isFlightKey(keyCode: Int): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_W,
        KeyEvent.KEYCODE_S,
        KeyEvent.KEYCODE_A,
        KeyEvent.KEYCODE_D,
        KeyEvent.KEYCODE_Q,
        KeyEvent.KEYCODE_E,
        KeyEvent.KEYCODE_SHIFT_LEFT,
        KeyEvent.KEYCODE_SHIFT_RIGHT,
        KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.KEYCODE_DPAD_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT,
        KeyEvent.KEYCODE_DPAD_RIGHT -> true
        else -> false
    }

    fun isTurboHeld(): Boolean =
        pressedKeys.contains(KeyEvent.KEYCODE_SHIFT_LEFT) ||
            pressedKeys.contains(KeyEvent.KEYCODE_SHIFT_RIGHT)

    fun snapshot(): KeySnapshot = KeySnapshot(
        w = pressedKeys.contains(KeyEvent.KEYCODE_W),
        s = pressedKeys.contains(KeyEvent.KEYCODE_S),
        a = pressedKeys.contains(KeyEvent.KEYCODE_A) || pressedKeys.contains(KeyEvent.KEYCODE_Q),
        d = pressedKeys.contains(KeyEvent.KEYCODE_D) || pressedKeys.contains(KeyEvent.KEYCODE_E),
        up = pressedKeys.contains(KeyEvent.KEYCODE_DPAD_UP),
        down = pressedKeys.contains(KeyEvent.KEYCODE_DPAD_DOWN),
        left = pressedKeys.contains(KeyEvent.KEYCODE_DPAD_LEFT),
        right = pressedKeys.contains(KeyEvent.KEYCODE_DPAD_RIGHT),
        turbo = isTurboHeld()
    )

    fun sample(): ControlInput {
        val now = System.nanoTime()
        val dt = if (lastSampleNanos == 0L) 0.016f else ((now - lastSampleNanos) / 1e9).toFloat().coerceIn(0f, 0.05f)
        lastSampleNanos = now

        val turbo = isTurboHeld()
        val thrSpeed = if (turbo) 1.65f else 1.15f
        val thrUp = pressedKeys.contains(KeyEvent.KEYCODE_W)
        val thrDown = pressedKeys.contains(KeyEvent.KEYCODE_S)
        if (thrUp && !thrDown) {
            throttle = (throttle + dt * thrSpeed).coerceIn(0f, 1f)
        } else if (thrDown && !thrUp) {
            throttle = (throttle - dt * 1.45f).coerceIn(0f, 1f)
        }

        val targetYaw = (if (pressedKeys.contains(KeyEvent.KEYCODE_D) || pressedKeys.contains(KeyEvent.KEYCODE_E)) 1f else 0f) -
            (if (pressedKeys.contains(KeyEvent.KEYCODE_A) || pressedKeys.contains(KeyEvent.KEYCODE_Q)) 1f else 0f)

        val targetPitch = (if (pressedKeys.contains(KeyEvent.KEYCODE_DPAD_DOWN)) 1f else 0f) -
            (if (pressedKeys.contains(KeyEvent.KEYCODE_DPAD_UP)) 1f else 0f)

        val targetRoll = (if (pressedKeys.contains(KeyEvent.KEYCODE_DPAD_RIGHT)) 1f else 0f) -
            (if (pressedKeys.contains(KeyEvent.KEYCODE_DPAD_LEFT)) 1f else 0f)

        // Analog-like snappy spring response for surgical keyboard control
        val rateBlend = 1f - exp(-15f * dt)
        smoothKeyYaw += (targetYaw - smoothKeyYaw) * rateBlend
        smoothKeyPitch += (targetPitch - smoothKeyPitch) * rateBlend
        smoothKeyRoll += (targetRoll - smoothKeyRoll) * rateBlend

        val useKeyYaw = kotlin.math.abs(smoothKeyYaw) > 0.02f || targetYaw != 0f
        val useKeyPitch = kotlin.math.abs(smoothKeyPitch) > 0.02f || targetPitch != 0f
        val useKeyRoll = kotlin.math.abs(smoothKeyRoll) > 0.02f || targetRoll != 0f

        return ControlInput(
            throttle = if (turbo && thrUp) (throttle + 0.08f).coerceAtMost(1f) else throttle,
            yaw = if (useKeyYaw) smoothKeyYaw else touchYaw,
            pitch = if (useKeyPitch) smoothKeyPitch else touchPitch,
            roll = if (useKeyRoll) smoothKeyRoll else touchRoll
        )
    }
}
