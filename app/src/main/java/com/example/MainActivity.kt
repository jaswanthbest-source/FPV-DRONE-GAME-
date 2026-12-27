package com.example

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.audio.DroneAudioEngine
import com.example.data.BestTimeStore
import com.example.game.DronePhysics
import com.example.game.FlightMode
import com.example.game.GamePhase
import com.example.game.HudState
import com.example.game.InputController
import com.example.game.JungleWorld
import com.example.game.LightingMood
import com.example.gl.JungleRenderer
import com.example.ui.JungleGameScreen
import com.example.ui.theme.JungleFpvTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private lateinit var bestTimeStore: BestTimeStore
    private lateinit var audioEngine: DroneAudioEngine
    private lateinit var inputController: InputController
    private lateinit var world: JungleWorld
    private lateinit var physics: DronePhysics
    private lateinit var renderer: JungleRenderer

    private val hudStateFlow = MutableStateFlow(HudState())
    private val mutedFlow = MutableStateFlow(false)
    private val showControllerFlow = MutableStateFlow(true)
    private val showShortcutsFlow = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        bestTimeStore = BestTimeStore(applicationContext)
        mutedFlow.value = bestTimeStore.isMuted()
        showControllerFlow.value = bestTimeStore.showTouchSticks()
        val savedMode = bestTimeStore.getFlightMode()
        val savedHover = bestTimeStore.isHoverAssist()
        val savedMood = bestTimeStore.getLightingMood()

        audioEngine = DroneAudioEngine().apply {
            setMuted(mutedFlow.value)
        }
        inputController = InputController()
        world = JungleWorld()
        physics = DronePhysics(world).apply {
            setFlightModeDirect(savedMode)
            setHoverAssistDirect(savedHover)
        }

        hudStateFlow.value = HudState(
            bestTimeMs = bestTimeStore.getBestTimeMs(),
            flightMode = savedMode,
            hoverAssist = savedHover,
            lightingMood = savedMood
        )

        renderer = JungleRenderer(
            world = world,
            physics = physics,
            inputProvider = { inputController.sample() },
            keySnapshotProvider = { inputController.snapshot() },
            bestTimeProvider = { bestTimeStore.getBestTimeMs() },
            onHudUpdate = { state -> hudStateFlow.value = state },
            onMotorTelemetry = { thr, spd, active, stormRain ->
                audioEngine.updateTelemetry(thr, spd, active, stormRain)
            },
            onCourseFinished = { elapsedMs -> bestTimeStore.submitCourseTime(elapsedMs) }
        ).apply {
            lightingMood = savedMood
        }

        val origRingCleared = physics.onRingCleared
        physics.onRingCleared = { ringIdx, elapsedMs, isFinish ->
            origRingCleared?.invoke(ringIdx, elapsedMs, isFinish)
            if (isFinish) {
                audioEngine.playFinishFanfare()
            } else {
                audioEngine.playRingChime(ringIdx)
            }
        }
        val origCrash = physics.onCrash
        physics.onCrash = { reason, impactSpeed ->
            origCrash?.invoke(reason, impactSpeed)
            audioEngine.playCrash()
        }
        physics.onBrushTap = {
            audioEngine.playBrushTap()
        }
        physics.onRespawn = {
            inputController.resetForTakeoff(0.28f)
        }

        setContent {
            JungleFpvTheme {
                val hud by hudStateFlow.collectAsState()
                val muted by mutedFlow.collectAsState()
                val showController by showControllerFlow.collectAsState()
                val showShortcuts by showShortcutsFlow.collectAsState()

                JungleGameScreen(
                    renderer = renderer,
                    hudState = hud,
                    inputController = inputController,
                    audioEngine = audioEngine,
                    bestTimeStore = bestTimeStore,
                    muted = muted,
                    showController = showController,
                    showShortcuts = showShortcuts,
                    onToggleMute = { toggleMute() },
                    onToggleController = { toggleController() },
                    onToggleShortcuts = { showShortcutsFlow.value = !showShortcutsFlow.value },
                    onToggleMode = { toggleFlightMode() },
                    onToggleHover = { toggleHoverAssist() },
                    onCycleMood = { cycleLightingMood() },
                    onCycleRate = { cycleRateProfile() },
                    onCycleTilt = { physics.cycleCameraTilt() },
                    onStartRace = { startRace() },
                    onRestartRing = { restartLastRing() },
                    onTogglePause = { togglePause() },
                    onGoToMenu = { goToMenu() }
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun toggleMute() {
        val next = !mutedFlow.value
        mutedFlow.value = next
        bestTimeStore.setMuted(next)
        audioEngine.setMuted(next)
    }

    private fun toggleController() {
        val next = !showControllerFlow.value
        showControllerFlow.value = next
        bestTimeStore.setShowTouchSticks(next)
    }

    private fun toggleFlightMode() {
        physics.toggleFlightMode()
        val mode = physics.flightMode
        bestTimeStore.setFlightMode(mode)
        hudStateFlow.value = hudStateFlow.value.copy(flightMode = mode)
    }

    private fun toggleHoverAssist() {
        physics.toggleHoverAssist()
        val hover = physics.hoverAssist
        bestTimeStore.setHoverAssist(hover)
        hudStateFlow.value = hudStateFlow.value.copy(hoverAssist = hover)
    }

    private fun cycleLightingMood() {
        val next = when (renderer.lightingMood) {
            LightingMood.MORNING -> LightingMood.MIST
            LightingMood.MIST -> LightingMood.STORM
            LightingMood.STORM -> LightingMood.MORNING
        }
        renderer.lightingMood = next
        bestTimeStore.setLightingMood(next)
        hudStateFlow.value = hudStateFlow.value.copy(lightingMood = next)
    }

    private fun cycleRateProfile() {
        val next = when (physics.rateProfileName) {
            "CINE" -> 2
            "ACRO" -> 3
            else -> 1
        }
        physics.setRateProfile(next)
    }

    private fun startRace() {
        showShortcutsFlow.value = false
        inputController.resetForTakeoff(0.32f)
        renderer.pendingStartRace = true
    }

    private fun restartLastRing() {
        inputController.resetForTakeoff(0.28f)
        renderer.pendingRestartRing = true
    }

    private fun togglePause() {
        inputController.clearKeys()
        renderer.pendingTogglePause = true
    }

    private fun goToMenu() {
        showShortcutsFlow.value = false
        inputController.clearKeys()
        renderer.pendingGoToMenu = true
    }

    /**
     * Full computer keyboard shortcuts:
     * W/S throttle, A/D or Q/E yaw, Arrows pitch/roll, Shift turbo ramp,
     * TAB mode (Easy Auto-Level / Hard Acro), V hover assist, L lighting mood,
     * 1/2/3 rates (Cine/Acro/Pro), C camera tilt (15°/25°/35°),
     * R reset last ring, F full restart, P/ESC pause, M mute, G toggle radio deck, H shortcuts guide.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            when (code) {
                KeyEvent.KEYCODE_TAB -> {
                    toggleFlightMode()
                    return true
                }
                KeyEvent.KEYCODE_V -> {
                    toggleHoverAssist()
                    return true
                }
                KeyEvent.KEYCODE_L -> {
                    cycleLightingMood()
                    return true
                }
                KeyEvent.KEYCODE_H -> {
                    showShortcutsFlow.value = !showShortcutsFlow.value
                    return true
                }
                KeyEvent.KEYCODE_M -> {
                    toggleMute()
                    return true
                }
                KeyEvent.KEYCODE_G -> {
                    toggleController()
                    return true
                }
                KeyEvent.KEYCODE_C -> {
                    physics.cycleCameraTilt()
                    return true
                }
                KeyEvent.KEYCODE_1 -> {
                    physics.setRateProfile(1)
                    return true
                }
                KeyEvent.KEYCODE_2 -> {
                    physics.setRateProfile(2)
                    return true
                }
                KeyEvent.KEYCODE_3 -> {
                    physics.setRateProfile(3)
                    return true
                }
                KeyEvent.KEYCODE_F -> {
                    startRace()
                    return true
                }
                KeyEvent.KEYCODE_R -> {
                    if (physics.phase == GamePhase.RACING || physics.phase == GamePhase.CRASHED || physics.phase == GamePhase.PAUSED) {
                        restartLastRing()
                        return true
                    }
                }
                KeyEvent.KEYCODE_P, KeyEvent.KEYCODE_ESCAPE -> {
                    if (showShortcutsFlow.value) {
                        showShortcutsFlow.value = false
                        return true
                    }
                    if (physics.phase == GamePhase.RACING || physics.phase == GamePhase.PAUSED) {
                        togglePause()
                        return true
                    }
                }
                KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_ENTER -> {
                    if (showShortcutsFlow.value) {
                        showShortcutsFlow.value = false
                        return true
                    }
                    if (physics.phase == GamePhase.MENU || physics.phase == GamePhase.FINISHED) {
                        startRace()
                        return true
                    } else if (physics.phase == GamePhase.CRASHED) {
                        restartLastRing()
                        return true
                    }
                }
            }
        }
        if (event.action == KeyEvent.ACTION_DOWN) {
            if (inputController.handleKeyDown(code)) {
                renderer.keyboardActivityFlag = true
                return true
            }
        } else if (event.action == KeyEvent.ACTION_UP) {
            if (inputController.handleKeyUp(code)) {
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onDestroy() {
        super.onDestroy()
        audioEngine.stop()
    }
}
