package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.DronePhysics
import com.example.game.HudState
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CanopyVoid
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MistMuted
import com.example.ui.theme.MistWhite
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.SunAmber
import kotlin.math.roundToInt

/**
 * Crisp racing FPV OSD HUD overlaid over the live 3D jungle view:
 * - Speed (km/h), Height (m), Throttle (%) bar, Stopwatch Timer, Best Time
 * - Ring progress counter (1..10) + split flash toast
 * - Dynamic floating arrow pointing toward the next checkpoint ring (on-screen lock or off-screen beacon)
 * - Subtle artificial horizon & FPV center reticle
 */
@Composable
fun FpvHud(
    hud: HudState,
    muted: Boolean,
    showTouchSticks: Boolean,
    onToggleMute: () -> Unit,
    onToggleSticks: () -> Unit,
    onResetRing: () -> Unit,
    onPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val nextRingCd = stringResource(R.string.cd_next_ring)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()

        // 1. Center FPV crosshair + subtle artificial horizon ladder
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f

            // Artificial horizon ticks rotating opposite drone roll
            val pitchShift = (hud.horizonPitchOffset * 68.dp.toPx()).coerceIn(-90.dp.toPx(), 90.dp.toPx())
            rotate(degrees = -hud.horizonRollDeg, pivot = Offset(cx, cy)) {
                val barHalf = 48.dp.toPx()
                val gap = 18.dp.toPx()
                val lineColor = MistWhite.copy(alpha = 0.28f)
                drawLine(
                    color = lineColor,
                    start = Offset(cx - barHalf, cy + pitchShift),
                    end = Offset(cx - gap, cy + pitchShift),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = lineColor,
                    start = Offset(cx + gap, cy + pitchShift),
                    end = Offset(cx + barHalf, cy + pitchShift),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Crisp micro FPV reticle
            val retColor = MistWhite.copy(alpha = 0.58f)
            drawCircle(color = retColor, radius = 2.5.dp.toPx(), center = Offset(cx, cy))
            drawCircle(color = retColor.copy(alpha = 0.35f), radius = 12.dp.toPx(), center = Offset(cx, cy), style = Stroke(1.2.dp.toPx()))
        }

        // 2. Dynamic Next-Ring Arrow / On-Screen Lock Marker
        if (hud.currentRingIndex < hud.totalRings) {
            val density = androidx.compose.ui.platform.LocalDensity.current
            val targetX = (hud.arrowScreenX * wPx).roundToInt()
            val targetY = (hud.arrowScreenY * hPx).roundToInt()
            val halfW = with(density) { 22.dp.roundToPx() }
            val halfH = with(density) { 22.dp.roundToPx() }

            Box(
                modifier = Modifier
                    .offset { IntOffset(targetX - halfW, targetY - halfH) }
                    .width(44.dp)
                    .semantics { contentDescription = nextRingCd },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(modifier = Modifier.size(30.dp)) {
                        val cw = size.width
                        val ch = size.height
                        if (hud.isRingInView) {
                            // Sleek floating diamond bracket over the next ring
                            val diamond = Path().apply {
                                moveTo(cw / 2f, 2f)
                                lineTo(cw - 2f, ch / 2f)
                                lineTo(cw / 2f, ch - 2f)
                                lineTo(2f, ch / 2f)
                                close()
                            }
                            drawPath(diamond, color = SunAmber.copy(alpha = 0.90f), style = Stroke(width = 2.4.dp.toPx()))
                            drawCircle(color = SunAmber, radius = 2.8.dp.toPx(), center = Offset(cw / 2f, ch / 2f))
                        } else {
                            // Bold directional chevron arrow pointing straight toward the off-screen ring
                            rotate(degrees = hud.arrowAngleDeg) {
                                val arrow = Path().apply {
                                    moveTo(cw / 2f, 2f)
                                    lineTo(cw * 0.85f, ch * 0.82f)
                                    lineTo(cw / 2f, ch * 0.62f)
                                    lineTo(cw * 0.15f, ch * 0.82f)
                                    close()
                                }
                                drawPath(arrow, color = SunAmber)
                                drawPath(arrow, color = CanopyVoid.copy(alpha = 0.65f), style = Stroke(1.4.dp.toPx()))
                            }
                        }
                    }
                    Text(
                        text = "${hud.nextRingDistance.roundToInt()}m",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = SunAmber,
                        modifier = Modifier
                            .background(CanopyVoid.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }

        // 3. Safe-area insetted OSD bars & controls
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            // TOP HUD ROW: Ring Counter | Timer + Best | Action Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: Ring Counter Badge
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(CanopyVoid.copy(alpha = 0.62f))
                        .border(1.dp, SunAmber.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.label_ring),
                        style = MaterialTheme.typography.labelMedium,
                        color = MistMuted
                    )
                    Text(
                        text = "${(hud.currentRingIndex + 1).coerceAtMost(hud.totalRings).toString().padStart(2, '0')}/${hud.totalRings}",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        color = SunAmber
                    )
                }

                // Center: Stopwatch + Best Time
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(CanopyVoid.copy(alpha = 0.62f))
                        .border(1.dp, MistWhite.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = DronePhysics.formatMs(hud.elapsedMs),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = MistWhite,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = if (hud.bestTimeMs != null) {
                            "${stringResource(R.string.label_best)} ${DronePhysics.formatMs(hud.bestTimeMs)}"
                        } else {
                            "${stringResource(R.string.label_best)} --:--.--"
                        },
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp,
                        color = EmeraldSignal.copy(alpha = 0.9f)
                    )
                }

                // Right: Compact Action Icon Buttons (all full 48dp touch targets!)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(CanopyVoid.copy(alpha = 0.56f))
                        .border(1.dp, MistWhite.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                ) {
                    IconButton(
                        onClick = onToggleSticks,
                        modifier = Modifier.testTag("toggle_sticks_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Gamepad,
                            contentDescription = stringResource(R.string.cd_sticks),
                            tint = if (showTouchSticks) EmeraldSignal else MistMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier.testTag("mute_button")
                    ) {
                        Icon(
                            imageVector = if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = stringResource(R.string.cd_mute),
                            tint = if (muted) MistMuted else MistWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onResetRing,
                        modifier = Modifier.testTag("reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Replay,
                            contentDescription = stringResource(R.string.cd_reset),
                            tint = SunAmber,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onPause,
                        modifier = Modifier.testTag("pause_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = stringResource(R.string.cd_pause),
                            tint = MistWhite,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Ring Cleared Split Flash Toast
            AnimatedVisibility(
                visible = hud.lastRingSplitFlash != null,
                enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.9f),
                exit = fadeOut(tween(260)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 66.dp)
            ) {
                Text(
                    text = hud.lastRingSplitFlash ?: "",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    letterSpacing = 1.sp,
                    color = CanopyVoid,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(EmeraldSignal)
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }

            // LEFT TELEMETRY: Speed (km/h) & Altitude (m)
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(bottom = if (showTouchSticks) 146.dp else 0.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(CanopyVoid.copy(alpha = 0.56f))
                    .border(1.dp, MistWhite.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TelemetryBlock(
                    label = stringResource(R.string.label_speed),
                    value = hud.speedKmh.roundToInt().toString(),
                    unit = "KM/H",
                    accent = if (hud.speedKmh > 95f) SunAmber else MistWhite
                )
                Spacer(
                    modifier = Modifier
                        .width(56.dp)
                        .height(1.dp)
                        .background(MistWhite.copy(alpha = 0.14f))
                )
                TelemetryBlock(
                    label = stringResource(R.string.label_height),
                    value = "%.1f".format(hud.heightMeters),
                    unit = "M",
                    accent = if (hud.heightMeters < 1.5f) AlertCrimson else EmeraldSignal
                )
            }

            // RIGHT TELEMETRY: Throttle Vertical Gauge + %
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(bottom = if (showTouchSticks) 146.dp else 0.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(CanopyVoid.copy(alpha = 0.56f))
                    .border(1.dp, MistWhite.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = stringResource(R.string.label_throttle),
                        style = MaterialTheme.typography.labelMedium,
                        color = MistMuted,
                        fontSize = 9.sp
                    )
                    Text(
                        text = "${hud.throttlePct.roundToInt()}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = when {
                            hud.throttlePct > 85f -> AlertCrimson
                            hud.throttlePct > 60f -> SunAmber
                            else -> EmeraldSignal
                        }
                    )
                }
                Box(
                    modifier = Modifier
                        .width(8.dp)
                        .height(64.dp)
                        .clip(CircleShape)
                        .background(MistWhite.copy(alpha = 0.15f))
                ) {
                    val frac = (hud.throttlePct / 100f).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(frac)
                            .align(Alignment.BottomCenter)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(AlertCrimson, SunAmber, EmeraldSignal)
                                )
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryBlock(
    label: String,
    value: String,
    unit: String,
    accent: Color
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MistMuted,
            fontSize = 9.sp
        )
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                color = accent
            )
            Text(
                text = unit,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 9.sp,
                color = MistMuted,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
    }
}
