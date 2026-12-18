package com.qingjian.checkin.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF1F6F5C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6EFE6),
    onPrimaryContainer = Color(0xFF0B3B30),
    secondary = Color(0xFF4F6359),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCEAE1),
    onSecondaryContainer = Color(0xFF12211A),
    background = Color(0xFFF8F7F3),
    onBackground = Color(0xFF1B1C1A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1B1C1A),
    surfaceVariant = Color(0xFFEDEBE4),
    onSurfaceVariant = Color(0xFF5D5F5A),
    outline = Color(0xFFB6B8B1),
    outlineVariant = Color(0xFFDDDED7),
    error = Color(0xFFB3261E)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8FD5C0),
    onPrimary = Color(0xFF003829),
    primaryContainer = Color(0xFF185544),
    onPrimaryContainer = Color(0xFFB4F0DC),
    secondary = Color(0xFFB7CCC0),
    onSecondary = Color(0xFF22352C),
    secondaryContainer = Color(0xFF384B42),
    onSecondaryContainer = Color(0xFFD3E8DC),
    background = Color(0xFF121412),
    onBackground = Color(0xFFE3E3DF),
    surface = Color(0xFF1B1E1C),
    onSurface = Color(0xFFE3E3DF),
    surfaceVariant = Color(0xFF2A2E2B),
    onSurfaceVariant = Color(0xFFC2C6C1),
    outline = Color(0xFF8C918C),
    outlineVariant = Color(0xFF3F443F)
)

@Composable
fun QingJianTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
