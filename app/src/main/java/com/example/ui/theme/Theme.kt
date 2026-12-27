package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val JungleDarkColorScheme = darkColorScheme(
    primary = SunAmber,
    onPrimary = CanopyVoid,
    primaryContainer = SunAmberContainer,
    onPrimaryContainer = SunAmberSoft,
    secondary = EmeraldSignal,
    onSecondary = CanopyVoid,
    secondaryContainer = EmeraldDim,
    onSecondaryContainer = EmeraldSignal,
    tertiary = StreamTeal,
    onTertiary = CanopyVoid,
    background = CanopyVoid,
    onBackground = MistWhite,
    surface = CanopyObsidian,
    onSurface = MistWhite,
    surfaceVariant = MossSlate,
    onSurfaceVariant = MistMuted,
    error = AlertCrimson,
    onError = CanopyVoid,
    errorContainer = AlertCrimsonDark,
    onErrorContainer = AlertCrimson
)

private val JungleShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun JungleFpvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JungleDarkColorScheme,
        typography = JungleTypography,
        shapes = JungleShapes,
        content = content
    )
}
