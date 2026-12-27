package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.FlightMode
import com.example.game.HudState
import com.example.game.LightingMood
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CanopyVoid
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MistMuted
import com.example.ui.theme.MistWhite
import com.example.ui.theme.SunAmber
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Full-width rugged carbon-fiber RadioMaster tactical FPV radio deck:
 * - Procedural braided carbon-fiber chassis weave + brushed gunmetal rail & hex bolts
 * - Left & Right recessed CNC-machined aluminum dual gimbals mirroring BOTH touch & keyboard live
 * - Center backlit monochrome tactical LCD showing MODE, HOVER, MOOD, RATE, TILT, channel bars & keycap LEDs
 * - Physical pivoting toggle switches for instant Easy Auto-Level / Hard Acro, Hover, Mood, Rate, Tilt & Keys
 */
@Composable
fun RealFpvControllerDeck(
    hud: HudState,
    onLeftStick: (throttle: Float, yaw: Float) -> Unit,
    onRightStick: (pitch: Float, roll: Float) -> Unit,
    onToggleMode: () -> Unit,
    onToggleHover: () -> Unit,
    onCycleMood: () -> Unit,
    onCycleRate: () -> Unit,
    onCycleTilt: () -> Unit,
    onToggleShortcuts: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Full-width sculpted carbon-fiber radio transmitter chassis
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 18.dp, bottomEnd = 18.dp))
                .drawBehind {
                    // Base deep anodized carbon plate
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xE81C221F), Color(0xF50B0E0D))
                        )
                    )
                    // Subtle braided diagonal carbon-fiber weave pattern
                    val step = 10.dp.toPx()
                    val w = size.width
                    val h = size.height
                    var x = -h
                    while (x < w + h) {
                        drawLine(
                            color = Color(0x164C5E56),
                            start = Offset(x, 0f),
                            end = Offset(x + h, h),
                            strokeWidth = 2.dp.toPx()
                        )
                        x += step
                    }
                    var x2 = 0f
                    while (x2 < w + h) {
                        drawLine(
                            color = Color(0x10000000),
                            start = Offset(x2, 0f),
                            end = Offset(x2 - h, h),
                            strokeWidth = 2.dp.toPx()
                        )
                        x2 += step
                    }
                    // Brushed gunmetal top shoulder bevel
                    drawLine(
                        color = Color(0xAA73867D),
                        start = Offset(18.dp.toPx(), 1.dp.toPx()),
                        end = Offset(w - 18.dp.toPx(), 1.dp.toPx()),
                        strokeWidth = 2.dp.toPx()
                    )
                }
                .border(
                    width = 1.5.dp,
                    brush = Brush.verticalGradient(listOf(Color(0x99697D74), Color(0x661F2623))),
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
                )
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // LEFT CNC GIMBAL MODULE (Throttle sticky + Yaw)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MachinedGimbal(
                        size = 112.dp,
                        stickyVertical = true,
                        liveX = hud.yawStick,
                        liveY = 1f - hud.throttleStick * 2f,
                        anodizedColor = EmeraldSignal,
                        capCenterColor = Color(0xFF145235),
                        description = "Throttle and yaw CNC gimbal",
                        onValueChange = { horiz, vert01 -> onLeftStick(vert01, horiz) }
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        HardwareToggleSwitch(
                            label = "MODE",
                            value = hud.flightMode.label,
                            hint = "TAB",
                            isHigh = hud.flightMode == FlightMode.HARD_ACRO,
                            accent = if (hud.flightMode == FlightMode.EASY_AUTO) EmeraldSignal else SunAmber,
                            onClick = onToggleMode
                        )
                        HardwareToggleSwitch(
                            label = "HOVER",
                            value = if (hud.hoverAssist) "ON" else "OFF",
                            hint = "V",
                            isHigh = hud.hoverAssist,
                            accent = EmeraldSignal,
                            onClick = onToggleHover
                        )
                    }
                }

                // CENTER BACKLIT TACTICAL LCD CONSOLE & LIVE KEYCAP LEDS
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF0A140F), Color(0xFF11241B))
                            )
                        )
                        .border(
                            width = 2.dp,
                            brush = Brush.verticalGradient(listOf(Color(0xFF28342F), Color(0xFF53665E))),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    // Top LCD status bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            hud.brushActive -> SunAmber
                                            hud.turboActive -> AlertCrimson
                                            else -> EmeraldSignal
                                        }
                                    )
                            )
                            Text(
                                text = when {
                                    hud.brushActive -> "BRUSH"
                                    hud.turboActive -> "TURBO"
                                    else -> "LINK OK"
                                },
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = if (hud.brushActive || hud.turboActive) SunAmber else EmeraldSignal
                            )
                        }
                        Text(
                            text = "RADIOMASTER TX",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp,
                            letterSpacing = 1.sp,
                            color = Color(0xFF6BA68A)
                        )
                        Text(
                            text = "${hud.flightMode.label} ${if (hud.hoverAssist) "•HVR" else ""}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = if (hud.flightMode == FlightMode.EASY_AUTO) Color(0xFFA8FFD0) else SunAmber
                        )
                    }

                    // Middle LCD: 4-Channel live bars + Speaker vents + Keycap LED clusters
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left keycap LED cluster (W/S/A/D)
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            LiveKeycap("W", active = hud.keyW, accent = EmeraldSignal)
                            LiveKeycap("S", active = hud.keyS, accent = EmeraldSignal)
                            LiveKeycap("A", active = hud.keyA, accent = EmeraldSignal)
                            LiveKeycap("D", active = hud.keyD, accent = EmeraldSignal)
                        }

                        // Live 4-channel radio telemetry bars
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier.height(24.dp)
                        ) {
                            ChannelBar(hud.throttleStick, "T", EmeraldSignal)
                            ChannelBar((hud.yawStick + 1f) * 0.5f, "Y", EmeraldSignal)
                            ChannelBar((1f - hud.pitchStick) * 0.5f, "P", SunAmber)
                            ChannelBar((hud.rollStick + 1f) * 0.5f, "R", SunAmber)
                        }

                        // Right keycap LED cluster (Arrows)
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            LiveKeycap("↑", active = hud.keyUp, accent = SunAmber)
                            LiveKeycap("↓", active = hud.keyDown, accent = SunAmber)
                            LiveKeycap("←", active = hud.keyLeft, accent = SunAmber)
                            LiveKeycap("→", active = hud.keyRight, accent = SunAmber)
                        }
                    }

                    // Bottom LCD quick tactile strip (RATE | MOOD | TILT | KEYS)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LcdChipButton("RATE ${hud.rateProfile}", "1-3", SunAmber, Modifier.weight(1f), onCycleRate)
                        LcdChipButton("MOOD ${hud.lightingMood.label}", "L", Color(0xFF7CD4F2), Modifier.weight(1f), onCycleMood)
                        LcdChipButton("TILT ${hud.cameraTiltDeg}°", "C", EmeraldSignal, Modifier.weight(1f), onCycleTilt)
                        LcdChipButton("KEYS", "H", MistWhite, Modifier.weight(0.75f), onToggleShortcuts)
                    }
                }

                // RIGHT CNC GIMBAL MODULE (Pitch & Roll)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        HardwareToggleSwitch(
                            label = "MOOD",
                            value = hud.lightingMood.label,
                            hint = "L",
                            isHigh = hud.lightingMood != LightingMood.MORNING,
                            accent = when (hud.lightingMood) {
                                LightingMood.MORNING -> SunAmber
                                LightingMood.MIST -> Color(0xFF7FE0CC)
                                LightingMood.STORM -> Color(0xFF7CA9F2)
                            },
                            onClick = onCycleMood
                        )
                        HardwareToggleSwitch(
                            label = "RATE",
                            value = hud.rateProfile,
                            hint = "1-3",
                            isHigh = hud.rateProfile == "PRO",
                            accent = SunAmber,
                            onClick = onCycleRate
                        )
                    }
                    MachinedGimbal(
                        size = 112.dp,
                        stickyVertical = false,
                        liveX = hud.rollStick,
                        liveY = hud.pitchStick,
                        anodizedColor = SunAmber,
                        capCenterColor = Color(0xFF734808),
                        description = "Pitch and roll CNC gimbal",
                        onValueChange = { horiz, vert01 ->
                            val pitch = -(vert01 * 2f - 1f)
                            onRightStick(pitch, horiz)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun HardwareToggleSwitch(
    label: String,
    value: String,
    hint: String,
    isHigh: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF131917))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "$label ($hint)",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 6.5.sp,
            color = MistMuted
        )
        Spacer(Modifier.height(2.dp))
        // Mini metallic toggle lever graphic
        Box(
            modifier = Modifier
                .width(24.dp)
                .height(10.dp)
                .clip(CircleShape)
                .background(Color(0xFF060908))
                .border(0.8.dp, Color(0xFF4F6058), CircleShape)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .align(if (isHigh) Alignment.CenterEnd else Alignment.CenterStart)
                    .clip(CircleShape)
                    .background(accent)
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            color = accent
        )
    }
}

@Composable
private fun LcdChipButton(
    text: String,
    keyHint: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(26.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF142A20))
            .border(1.dp, accent.copy(alpha = 0.36f), RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            color = accent,
            maxLines = 1
        )
    }
}

@Composable
private fun ChannelBar(level01: Float, label: String, color: Color) {
    val clamped = level01.coerceIn(0.08f, 1f)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .width(6.dp)
                .height(15.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0xFF1A2B23))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((15f * clamped).dp)
                    .align(Alignment.BottomCenter)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
        Text(label, fontFamily = JetBrainsMonoFontFamily, fontSize = 6.5.sp, color = MistMuted)
    }
}

@Composable
private fun LiveKeycap(label: String, active: Boolean, accent: Color) {
    Box(
        modifier = Modifier
            .size(width = 21.dp, height = 18.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) accent else Color(0xFF172720))
            .border(0.9.dp, if (active) accent else Color(0x55779486), RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            color = if (active) CanopyVoid else Color(0xFFC6DDD1)
        )
    }
}

@Composable
private fun MachinedGimbal(
    size: Dp,
    stickyVertical: Boolean,
    liveX: Float,
    liveY: Float,
    anodizedColor: Color,
    capCenterColor: Color,
    description: String,
    onValueChange: (horiz: Float, vert01: Float) -> Unit
) {
    var dragging by remember { mutableFloatStateOf(0f) }
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }

    val displayX = if (dragging > 0.5f) dragX else liveX.coerceIn(-1f, 1f)
    val displayY = if (dragging > 0.5f) dragY else liveY.coerceIn(-1f, 1f)

    Canvas(
        modifier = Modifier
            .size(size)
            .semantics { contentDescription = description }
            .pointerInput(stickyVertical) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    dragging = 1f
                    val radiusPx = minOf(this.size.width, this.size.height) * 0.34f
                    val centerX = this.size.width / 2f
                    val centerY = this.size.height / 2f

                    fun update(pos: Offset) {
                        var dx = (pos.x - centerX) / radiusPx
                        var dy = (pos.y - centerY) / radiusPx
                        if (!stickyVertical) {
                            val mag = hypot(dx, dy)
                            if (mag > 1f) { dx /= mag; dy /= mag }
                        } else {
                            dx = dx.coerceIn(-1f, 1f)
                            dy = dy.coerceIn(-1f, 1f)
                        }
                        dragX = dx; dragY = dy
                        onValueChange(dx, ((1f - dy) * 0.5f).coerceIn(0f, 1f))
                    }

                    update(down.position)
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change != null) {
                            change.consume()
                            update(change.position)
                        }
                    } while (event.changes.any { it.id == down.id && it.pressed })

                    dragging = 0f
                    dragX = 0f
                    if (!stickyVertical) {
                        dragY = 0f
                        onValueChange(0f, 0.5f)
                    } else {
                        onValueChange(0f, ((1f - dragY) * 0.5f).coerceIn(0f, 1f))
                    }
                }
            }
    ) {
        val w = this.size.width
        val h = this.size.height
        val c = Offset(w / 2f, h / 2f)
        val outerR = this.size.minDimension * 0.46f
        val wellR = outerR * 0.78f
        val travelR = this.size.minDimension * 0.32f

        // Recessed square machined bezel + 4 hex rivets
        drawRoundRect(
            color = Color(0xFF0A0D0C),
            topLeft = Offset(1f, 1f),
            size = Size(w - 2f, h - 2f),
            cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
        )
        drawRoundRect(
            brush = Brush.linearGradient(listOf(Color(0xFF566860), Color(0xFF1A211D), Color(0xFF425049))),
            topLeft = Offset(1f, 1f),
            size = Size(w - 2f, h - 2f),
            cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
            style = Stroke(width = 1.6.dp.toPx())
        )
        val boltOff = outerR * 0.88f
        listOf(
            Offset(c.x - boltOff, c.y - boltOff), Offset(c.x + boltOff, c.y - boltOff),
            Offset(c.x - boltOff, c.y + boltOff), Offset(c.x + boltOff, c.y + boltOff)
        ).forEach { bp ->
            drawCircle(color = Color(0xFF758980), radius = 2.8.dp.toPx(), center = bp)
            drawCircle(color = Color(0xFF101513), radius = 1.1.dp.toPx(), center = bp)
        }

        // Brushed CNC metallic outer ring
        drawCircle(
            brush = Brush.sweepGradient(
                listOf(Color(0xFF83968D), Color(0xFF28332E), Color(0xFF96ABA1), Color(0xFF232C28), Color(0xFF83968D)),
                center = c
            ),
            radius = outerR * 0.90f,
            center = c,
            style = Stroke(width = 4.6.dp.toPx())
        )
        // Recessed dark cavity + calibration ticks
        drawCircle(
            brush = Brush.radialGradient(listOf(Color(0xFF040605), Color(0xFF141A17)), center = c, radius = wellR),
            radius = wellR,
            center = c
        )
        for (i in 0 until 12) {
            val a = i * (PI.toFloat() * 2f / 12f)
            drawLine(
                color = MistWhite.copy(alpha = if (i % 3 == 0) 0.50f else 0.18f),
                start = Offset(c.x + cos(a) * wellR * 0.83f, c.y + sin(a) * wellR * 0.83f),
                end = Offset(c.x + cos(a) * wellR * 0.96f, c.y + sin(a) * wellR * 0.96f),
                strokeWidth = if (i % 3 == 0) 1.4.dp.toPx() else 0.8.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Cross-axis steel sliding shafts
        val stickPos = Offset(c.x + displayX * travelR, c.y + displayY * travelR)
        drawLine(color = Color(0xFF45544E), start = Offset(c.x - wellR * 0.72f, stickPos.y), end = Offset(c.x + wellR * 0.72f, stickPos.y), strokeWidth = 2.8.dp.toPx(), cap = StrokeCap.Round)
        drawLine(color = Color(0xFF34413C), start = Offset(stickPos.x, c.y - wellR * 0.72f), end = Offset(stickPos.x, c.y + wellR * 0.72f), strokeWidth = 2.8.dp.toPx(), cap = StrokeCap.Round)

        // Perspective steel shaft & cast shadow
        drawLine(color = Color(0xAA000000), start = c + Offset(2.dp.toPx(), 4.dp.toPx()), end = stickPos + Offset(3.dp.toPx(), 5.dp.toPx()), strokeWidth = 5.6.dp.toPx(), cap = StrokeCap.Round)
        drawLine(brush = Brush.linearGradient(listOf(Color(0xFF56635D), Color(0xFFB4C4BC))), start = c, end = stickPos, strokeWidth = 4.6.dp.toPx(), cap = StrokeCap.Round)

        // Knurled anodized CNC thumb-stick crown
        val capR = outerR * 0.34f
        drawCircle(color = Color(0x88000000), radius = capR * 1.06f, center = stickPos + Offset(displayX * 4f + 2f, displayY * 4f + 5f))
        drawCircle(
            brush = Brush.radialGradient(listOf(anodizedColor, capCenterColor), center = stickPos - Offset(capR * 0.25f, capR * 0.25f), radius = capR * 1.35f),
            radius = capR,
            center = stickPos
        )
        drawCircle(color = Color(0x66000000), radius = capR * 0.76f, center = stickPos, style = Stroke(width = 1.4.dp.toPx()))
        drawCircle(color = MistWhite.copy(alpha = 0.50f), radius = capR * 0.56f, center = stickPos, style = Stroke(width = 1.0.dp.toPx()))
        drawCircle(color = Color(0xFF101513), radius = capR * 0.32f, center = stickPos)
        drawCircle(color = MistWhite.copy(alpha = 0.75f), radius = capR * 0.14f, center = stickPos - Offset(capR * 0.34f, capR * 0.34f))
    }
}
