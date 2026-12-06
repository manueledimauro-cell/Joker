package com.streamplayer.tv.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Palette "Jolly" ispirata alle carte da gioco: nero, oro e rosso cremisi. */
object JollyColors {
    val Gold = Color(0xFFE8B54A)
    val GoldLight = Color(0xFFF6D88C)
    val Crimson = Color(0xFFD7263D)
    val Ink = Color(0xFF0B0A0F)
    val InkRaised = Color(0xFF15131C)
    val InkHigh = Color(0xFF221E2B)
    val Ivory = Color(0xFFF3EEE3)

    /** Sfondo dell'app: nero con un leggero alone caldo in alto. */
    val backgroundBrush = Brush.verticalGradient(
        0f to Color(0xFF1C1520),
        0.45f to Ink,
        1f to Color(0xFF070609)
    )
}

private val JollyScheme = darkColorScheme(
    primary = JollyColors.Gold,
    onPrimary = Color(0xFF1E1404),
    secondary = JollyColors.Crimson,
    onSecondary = Color.White,
    tertiary = JollyColors.GoldLight,
    background = JollyColors.Ink,
    onBackground = JollyColors.Ivory,
    surface = JollyColors.InkRaised,
    onSurface = JollyColors.Ivory,
    surfaceVariant = JollyColors.InkHigh,
    onSurfaceVariant = Color(0xFFBDB4A6),
    outline = Color(0xFF4A3F2C),
    error = Color(0xFFFF5D6C),
    onError = Color(0xFF2B0000)
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = JollyScheme, content = content)
}
