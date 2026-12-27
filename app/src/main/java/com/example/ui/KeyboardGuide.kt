package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CanopyObsidian
import com.example.ui.theme.CanopyVoid
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MistMuted
import com.example.ui.theme.MistWhite
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.SunAmber

@Composable
fun KeyboardShortcutsOverlay(
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CanopyVoid.copy(alpha = 0.72f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(22.dp))
                .background(CanopyObsidian.copy(alpha = 0.96f))
                .border(1.2.dp, EmeraldSignal.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "RADIOMASTER TX  •  KEYBOARD SHORTCUTS",
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                letterSpacing = 1.4.sp,
                color = MistWhite
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShortcutRow("W / S", "Sticky Throttle Up/Down", EmeraldSignal)
                    ShortcutRow("A / D  (Q/E)", "Yaw Left / Right", EmeraldSignal)
                    ShortcutRow("↑ / ↓ / ← / →", "Pitch & Roll Control", SunAmber)
                    ShortcutRow("TAB", "Mode: Easy Auto / Hard Acro", EmeraldSignal)
                    ShortcutRow("V", "Auto-Hover Assist On/Off", EmeraldSignal)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShortcutRow("L", "Mood: Morning / Mist / Storm", Color(0xFF7CD4F2))
                    ShortcutRow("SHIFT", "Turbo Throttle Ramp", SunAmber)
                    ShortcutRow("1 / 2 / 3", "Rate: Cine / Acro / Pro", SunAmber)
                    ShortcutRow("C", "Cam Tilt (15° / 25° / 35°)", EmeraldSignal)
                    ShortcutRow("R / F / P / M / G / H", "Reset/Restart/Pause/Mute/TX/Help", MistMuted)
                }
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(containerColor = SunAmber, contentColor = CanopyVoid),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp).testTag("close_shortcuts_button")
            ) {
                Text("BACK TO FLIGHT  (H)", fontFamily = OutfitFontFamily, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
            }
        }
    }
}

@Composable
private fun ShortcutRow(keys: String, label: String, accent: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF121B17))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(keys, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 9.5.sp, color = accent)
        Text(label, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = MistWhite.copy(alpha = 0.88f))
    }
}
