package com.carlog.clk.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Graphite = Color(0xFF16191D)
val Accent = Color(0xFFE0362C)
val HeroText = Color(0xFFEEF0F2)
val HeroMuted = Color(0xFF9AA2AA)

private val LightColors = lightColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    secondary = Graphite,
    onSecondary = Color.White,
    background = Color(0xFFF3F3F1),
    onBackground = Color(0xFF14171A),
    surface = Color.White,
    onSurface = Color(0xFF14171A),
    surfaceVariant = Color(0xFFF3F3F1),
    onSurfaceVariant = Color(0xFF5B626A),
    surfaceContainer = Color.White,
    outline = Color(0xFFB9BDC1),
    outlineVariant = Color(0xFFE1E2DF),
    secondaryContainer = Color(0xFFF6D9D6),
    onSecondaryContainer = Color(0xFF14171A),
)

private val DarkColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    secondary = Color(0xFFD9DDE1),
    onSecondary = Graphite,
    background = Color(0xFF0E1012),
    onBackground = Color(0xFFECEEF0),
    surface = Color(0xFF191C20),
    onSurface = Color(0xFFECEEF0),
    surfaceVariant = Color(0xFF0E1012),
    onSurfaceVariant = Color(0xFF9AA2AA),
    surfaceContainer = Color(0xFF191C20),
    outline = Color(0xFF4A5057),
    outlineVariant = Color(0xFF2A2F35),
    secondaryContainer = Color(0xFF4A2522),
    onSecondaryContainer = Color(0xFFECEEF0),
)

@Composable
fun CarLogTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
