package com.privaxi.browser.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val PrivaDarkBackground = Color(0xFF12141A)
val PrivaDarkSurface = Color(0xFF1B1F29)
val PrivaDarkSurfaceVariant = Color(0xFF252A37)
val PrivaPrimary = Color(0xFF4F8CFF)
val PrivaLockGreen = Color(0xFF22C55E)
val PrivaStarAmber = Color(0xFFF59E0B)
val PrivaTextPrimary = Color(0xFFF1F5F9)
val PrivaTextSecondary = Color(0xFF94A3B8)

private val PrivaDarkColorScheme = darkColorScheme(
    primary = PrivaPrimary,
    onPrimary = Color.White,
    secondary = PrivaLockGreen,
    onSecondary = Color.Black,
    background = PrivaDarkBackground,
    onBackground = PrivaTextPrimary,
    surface = PrivaDarkSurface,
    onSurface = PrivaTextPrimary,
    surfaceVariant = PrivaDarkSurfaceVariant,
    onSurfaceVariant = PrivaTextSecondary
)

@Composable
fun PrivaXITheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PrivaDarkColorScheme,
        content = content
    )
}
