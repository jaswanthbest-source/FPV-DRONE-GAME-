package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.DronePhysics
import com.example.game.FlightMode
import com.example.game.HudState
import com.example.game.LightingMood
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CanopyObsidian
import com.example.ui.theme.CanopyVoid
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MistMuted
import com.example.ui.theme.MistWhite
import com.example.ui.theme.MossSlate
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.SunAmber

/**
 * Title screen layered cleanly over the live flying 3D Indian jungle camera.
 */
@Composable
fun MenuOverlay(
    bestTimeMs: Long?,
    flightMode: FlightMode,
    hoverAssist: Boolean,
    lightingMood: LightingMood,
    muted: Boolean,
    showTouchSticks: Boolean,
    onPlay: () -> Unit,
    onToggleMode: () -> Unit,
    onToggleHover: () -> Unit,
    onCycleMood: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSticks: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        CanopyVoid.copy(alpha = 0.42f),
                        Color.Transparent,
                        CanopyVoid.copy(alpha = 0.68f)
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        // Top-right quick toggles
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .clip(RoundedCornerShape(14.dp))
                .background(CanopyVoid.copy(alpha = 0.56f))
                .border(1.dp, MistWhite.copy(alpha = 0.16f), RoundedCornerShape(14.dp)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleSticks, modifier = Modifier.testTag("menu_sticks_button")) {
                Icon(
                    imageVector = Icons.Rounded.Gamepad,
                    contentDescription = stringResource(R.string.cd_sticks),
                    tint = if (showTouchSticks) EmeraldSignal else MistMuted,
                    modifier = Modifier.size(22.dp)
                )
            }
            IconButton(onClick = onToggleMute, modifier = Modifier.testTag("menu_mute_button")) {
                Icon(
                    imageVector = if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    contentDescription = stringResource(R.string.cd_mute),
                    tint = if (muted) MistMuted else MistWhite,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Top-left Best Time pill
        if (bestTimeMs != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .clip(RoundedCornerShape(14.dp))
                    .background(CanopyVoid.copy(alpha = 0.62f))
                    .border(1.dp, SunAmber.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = SunAmber,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "${stringResource(R.string.label_best)}  ${DronePhysics.formatMs(bestTimeMs)}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = SunAmber
                )
            }
        }

        // Center hero title & primary FLY CTA
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.title_subtitle),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 3.sp,
                color = EmeraldSignal
            )
            Text(
                text = stringResource(R.string.title_main),
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 54.sp,
                letterSpacing = 2.sp,
                color = MistWhite
            )
            // Creator attribution prominently displayed as requested
            Text(
                text = stringResource(R.string.creator_credit),
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                letterSpacing = 1.6.sp,
                color = SunAmber,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(CanopyVoid.copy(alpha = 0.60f))
                    .border(1.dp, SunAmber.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 5.dp)
            )

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = onPlay,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SunAmber,
                    contentColor = CanopyVoid
                ),
                modifier = Modifier
                    .height(56.dp)
                    .widthIn(min = 190.dp)
                    .testTag("fly_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.FlightTakeoff,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.size(10.dp))
                Text(
                    text = stringResource(R.string.action_fly),
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                    letterSpacing = 2.sp
                )
            }

            // Compact live pre-flight switch strip (Mode, Hover, Lighting Mood)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MenuSwitchPill(
                    label = "MODE",
                    value = flightMode.label,
                    accent = if (flightMode == FlightMode.EASY_AUTO) EmeraldSignal else SunAmber,
                    testTag = "menu_mode_button",
                    onClick = onToggleMode
                )
                MenuSwitchPill(
                    label = "HOVER",
                    value = if (hoverAssist) "ON" else "OFF",
                    accent = if (hoverAssist) EmeraldSignal else MistMuted,
                    testTag = "menu_hover_button",
                    onClick = onToggleHover
                )
                MenuSwitchPill(
                    label = "MOOD",
                    value = lightingMood.label,
                    accent = when (lightingMood) {
                        LightingMood.MORNING -> SunAmber
                        LightingMood.MIST -> EmeraldSignal
                        LightingMood.STORM -> Color(0xFF7FC4FF)
                    },
                    testTag = "menu_mood_button",
                    onClick = onCycleMood
                )
            }
        }

        // Bottom control hint strip
        Text(
            text = stringResource(R.string.controls_hint),
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            color = MistWhite.copy(alpha = 0.80f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .clip(RoundedCornerShape(10.dp))
                .background(CanopyVoid.copy(alpha = 0.56f))
                .padding(horizontal = 14.dp, vertical = 6.dp)
        )
    }
}

/**
 * Pause dialog floating cleanly over frozen jungle scene.
 */
@Composable
fun PauseOverlay(
    hud: HudState,
    muted: Boolean,
    showTouchSticks: Boolean,
    onResume: () -> Unit,
    onRestartRing: () -> Unit,
    onRestartCourse: () -> Unit,
    onMenu: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSticks: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CanopyVoid.copy(alpha = 0.62f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.86f)
                .clip(RoundedCornerShape(22.dp))
                .background(CanopyObsidian.copy(alpha = 0.94f))
                .border(1.dp, EmeraldSignal.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.label_paused),
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 28.sp,
                letterSpacing = 2.sp,
                color = MistWhite
            )
            Text(
                text = "${stringResource(R.string.label_ring)} ${hud.currentRingIndex + 1}/${hud.totalRings}  •  ${DronePhysics.formatMs(hud.elapsedMs)}  •  ${hud.flightMode.label}",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 13.sp,
                color = SunAmber
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSignal, contentColor = CanopyVoid),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("resume_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(4.dp))
                    Text(stringResource(R.string.action_resume), fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onRestartRing,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("restart_ring_button")
                ) {
                    Icon(Icons.Rounded.Replay, contentDescription = null, tint = SunAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(4.dp))
                    Text(stringResource(R.string.action_restart_ring), fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, color = SunAmber)
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onRestartCourse,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("restart_course_button")
                ) {
                    Text(stringResource(R.string.action_restart_course), fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, color = MistWhite)
                }
                OutlinedButton(
                    onClick = onMenu,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("menu_button")
                ) {
                    Icon(Icons.Rounded.Home, contentDescription = null, tint = MistMuted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(4.dp))
                    Text(stringResource(R.string.action_menu), fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, color = MistMuted)
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(onClick = onToggleMute, shape = RoundedCornerShape(12.dp), modifier = Modifier.height(48.dp)) {
                    Icon(
                        if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = if (muted) MistMuted else EmeraldSignal,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(R.string.label_sound), color = MistWhite, fontSize = 12.sp)
                }
                OutlinedButton(onClick = onToggleSticks, shape = RoundedCornerShape(12.dp), modifier = Modifier.height(48.dp)) {
                    Icon(
                        Icons.Rounded.Gamepad,
                        contentDescription = null,
                        tint = if (showTouchSticks) EmeraldSignal else MistMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(R.string.label_touch_sticks), color = MistWhite, fontSize = 12.sp)
                }
            }

            Text(
                text = stringResource(R.string.creator_credit),
                fontFamily = OutfitFontFamily,
                fontSize = 12.sp,
                letterSpacing = 1.sp,
                color = SunAmber.copy(alpha = 0.85f)
            )
        }
    }
}

/**
 * Crisp high-impact crash banner with instant auto-respawn countdown bar to last ring.
 */
@Composable
fun CrashOverlay(
    hud: HudState,
    onRetryNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AlertCrimson.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(CanopyVoid.copy(alpha = 0.86f))
                .border(1.5.dp, AlertCrimson, RoundedCornerShape(18.dp))
                .padding(horizontal = 28.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Warning, contentDescription = null, tint = AlertCrimson, modifier = Modifier.size(26.dp))
                Text(
                    text = stringResource(R.string.label_crashed),
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 28.sp,
                    letterSpacing = 2.sp,
                    color = AlertCrimson
                )
            }
            Text(
                text = hud.crashReason.ifEmpty { "IMPACT" },
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                letterSpacing = 1.5.sp,
                color = MistWhite.copy(alpha = 0.85f)
            )
            // Respawn progress bar
            Box(
                modifier = Modifier
                    .widthIn(min = 180.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(MossSlate)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(hud.crashRespawnProgress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(SunAmber)
                )
            }
            Button(
                onClick = onRetryNow,
                colors = ButtonDefaults.buttonColors(containerColor = SunAmber, contentColor = CanopyVoid),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("retry_button")
            ) {
                Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text(stringResource(R.string.action_retry), fontFamily = OutfitFontFamily, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

/**
 * Celebratory course completion card with final time, personal best indicator & creator credit.
 */
@Composable
fun FinishOverlay(
    hud: HudState,
    onFlyAgain: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CanopyVoid.copy(alpha = 0.58f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.86f)
                .clip(RoundedCornerShape(24.dp))
                .background(CanopyObsidian.copy(alpha = 0.94f))
                .border(1.5.dp, SunAmber.copy(alpha = 0.72f), RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (hud.isNewBest) {
                Text(
                    text = stringResource(R.string.label_new_best),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 2.sp,
                    color = CanopyVoid,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(EmeraldSignal)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
            Text(
                text = stringResource(R.string.label_finished),
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 26.sp,
                letterSpacing = 1.6.sp,
                color = MistWhite
            )
            Text(
                text = DronePhysics.formatMs(hud.elapsedMs),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 38.sp,
                color = SunAmber
            )
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Text(
                    text = "${stringResource(R.string.label_best)}: ${hud.bestTimeMs?.let { DronePhysics.formatMs(it) } ?: "--:--.--"}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    color = EmeraldSignal
                )
                Text(
                    text = "CRASHES: ${hud.crashesCount}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    color = MistMuted
                )
            }

            Spacer(Modifier.height(4.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onFlyAgain,
                    colors = ButtonDefaults.buttonColors(containerColor = SunAmber, contentColor = CanopyVoid),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("fly_again_button")
                ) {
                    Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(R.string.action_fly_again), fontFamily = OutfitFontFamily, fontWeight = FontWeight.ExtraBold)
                }
                OutlinedButton(
                    onClick = onMenu,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.75f)
                        .height(52.dp)
                        .testTag("finish_menu_button")
                ) {
                    Text(stringResource(R.string.action_menu), fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, color = MistWhite)
                }
            }

            Text(
                text = stringResource(R.string.creator_credit),
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                letterSpacing = 1.2.sp,
                color = SunAmber.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun MenuSwitchPill(
    label: String,
    value: String,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = CanopyVoid.copy(alpha = 0.68f),
        modifier = Modifier
            .height(48.dp)
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 10.sp,
                color = MistMuted
            )
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = accent
            )
        }
    }
}

