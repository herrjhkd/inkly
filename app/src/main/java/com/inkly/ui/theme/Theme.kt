package com.inkly.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val InkBlue = Color(0xFF3B5BDB)
val InkBlueDeep = Color(0xFF2F49AF)
val InkBlueSoft = Color(0xFFE0E7FF)
val Paper = Color(0xFFFAFAF8)
val InkText = Color(0xFF1F2328)
val Muted = Color(0xFF7A8088)
val Line = Color(0xFFE8E6E1)
val Amber = Color(0xFFF59F00)
val Green = Color(0xFF2F9E44)

private val LightColors = lightColorScheme(
    primary = InkBlue,
    onPrimary = Color.White,
    primaryContainer = InkBlueSoft,
    onPrimaryContainer = Color(0xFF12204F),
    secondary = InkBlueDeep,
    onSecondary = Color.White,
    tertiary = Amber,
    background = Paper,
    onBackground = InkText,
    surface = Color.White,
    onSurface = InkText,
    surfaceVariant = Color(0xFFF2F0EB),
    onSurfaceVariant = Muted,
    outline = Line,
    outlineVariant = Line,
    error = Color(0xFFC92A2A),
    onError = Color.White
)

@Composable
fun InklyTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LightColors, typography = Typography(), content = content)
}
