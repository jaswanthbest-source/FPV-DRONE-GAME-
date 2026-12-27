package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.audio.DroneAudioEngine
import com.example.data.BestTimeStore
import com.example.game.GamePhase
import com.example.game.HudState
import com.example.game.InputController
import com.example.gl.JungleGLSurfaceView
import com.example.gl.JungleRenderer

/**
 * Root full-bleed composable layering the deep rainforest OpenGL canvas,
 * realistic CNC dual-gimbal FPV transmitter controller, OSD telemetry HUD,
 * keyboard shortcuts overlay, and Menu / Pause / Crash / Finish overlays.
 */
@Composable
fun JungleGameScreen(
    renderer: JungleRenderer,
    hudState: HudState,
    inputController: InputController,
    audioEngine: DroneAudioEngine,
    bestTimeStore: BestTimeStore,
    muted: Boolean,
    showController: Boolean,
    showShortcuts: Boolean,
    onToggleMute: () -> Unit,
    onToggleController: () -> Unit,
    onToggleShortcuts: () -> Unit,
    onToggleMode: () -> Unit,
    onToggleHover: () -> Unit,
    onCycleMood: () -> Unit,
    onCycleRate: () -> Unit,
    onCycleTilt: () -> Unit,
    onStartRace: () -> Unit,
    onRestartRing: () -> Unit,
    onTogglePause: () -> Unit,
    onGoToMenu: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val glSurfaceView = remember {
        JungleGLSurfaceView(context, renderer)
    }

    DisposableEffect(lifecycleOwner, glSurfaceView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    glSurfaceView.onResume()
                    audioEngine.start()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    inputController.clearKeys()
                    glSurfaceView.onPause()
                    audioEngine.stop()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            audioEngine.stop()
        }
    }

    BackHandler(enabled = showShortcuts || hudState.phase != GamePhase.MENU) {
        when {
            showShortcuts -> onToggleShortcuts()
            hudState.phase == GamePhase.RACING -> onTogglePause()
            hudState.phase == GamePhase.PAUSED -> onTogglePause()
            hudState.phase == GamePhase.CRASHED -> onRestartRing()
            hudState.phase == GamePhase.FINISHED -> onGoToMenu()
            else -> {}
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Live 3D Deep Rainforest OpenGL ES 3.0 Canvas
        AndroidView(
            factory = { glSurfaceView },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Phase-specific interactive HUD & Realistic FPV Transmitter Deck
        when (hudState.phase) {
            GamePhase.MENU -> {
                MenuOverlay(
                    bestTimeMs = hudState.bestTimeMs ?: bestTimeStore.getBestTimeMs(),
                    flightMode = hudState.flightMode,
                    hoverAssist = hudState.hoverAssist,
                    lightingMood = hudState.lightingMood,
                    muted = muted,
                    showTouchSticks = showController,
                    onPlay = onStartRace,
                    onToggleMode = onToggleMode,
                    onToggleHover = onToggleHover,
                    onCycleMood = onCycleMood,
                    onToggleMute = onToggleMute,
                    onToggleSticks = onToggleController
                )
            }

            GamePhase.RACING -> {
                if (showController) {
                    RealFpvControllerDeck(
                        hud = hudState,
                        onLeftStick = { thr, yaw -> inputController.setLeftStick(thr, yaw) },
                        onRightStick = { pitch, roll -> inputController.setRightStick(pitch, roll) },
                        onToggleMode = onToggleMode,
                        onToggleHover = onToggleHover,
                        onCycleMood = onCycleMood,
                        onCycleRate = onCycleRate,
                        onCycleTilt = onCycleTilt,
                        onToggleShortcuts = onToggleShortcuts
                    )
                }
                FpvHud(
                    hud = hudState,
                    muted = muted,
                    showTouchSticks = showController,
                    onToggleMute = onToggleMute,
                    onToggleSticks = onToggleController,
                    onResetRing = onRestartRing,
                    onPause = onTogglePause
                )
            }

            GamePhase.PAUSED -> {
                PauseOverlay(
                    hud = hudState,
                    muted = muted,
                    showTouchSticks = showController,
                    onResume = onTogglePause,
                    onRestartRing = onRestartRing,
                    onRestartCourse = onStartRace,
                    onMenu = onGoToMenu,
                    onToggleMute = onToggleMute,
                    onToggleSticks = onToggleController
                )
            }

            GamePhase.CRASHED -> {
                FpvHud(
                    hud = hudState,
                    muted = muted,
                    showTouchSticks = false,
                    onToggleMute = onToggleMute,
                    onToggleSticks = onToggleController,
                    onResetRing = onRestartRing,
                    onPause = onTogglePause
                )
                CrashOverlay(
                    hud = hudState,
                    onRetryNow = onRestartRing
                )
            }

            GamePhase.FINISHED -> {
                FinishOverlay(
                    hud = hudState,
                    onFlyAgain = onStartRace,
                    onMenu = onGoToMenu
                )
            }
        }

        // 3. Keyboard Shortcuts Overlay (toggled anytime via H key or controller button)
        if (showShortcuts) {
            KeyboardShortcutsOverlay(onClose = onToggleShortcuts)
        }
    }
}
