package com.meshlink.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val MeshTeal = Color(0xFF00D1B2)
val MeshTealDark = Color(0xFF008C76)
val MeshBlue = Color(0xFF38BDF8)
val MeshAmber = Color(0xFFF59E0B)
val MeshGreen = Color(0xFF22C55E)
val MeshRed = Color(0xFFEF4444)

private val DarkColors = darkColorScheme(
    primary = MeshTeal,
    onPrimary = Color(0xFF00201B),
    primaryContainer = Color(0xFF004F43),
    onPrimaryContainer = Color(0xFF8BF5E2),
    secondary = MeshBlue,
    onSecondary = Color(0xFF002333),
    secondaryContainer = Color(0xFF0C3B54),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = MeshAmber,
    background = Color(0xFF0B1117),
    onBackground = Color(0xFFE6EDF3),
    surface = Color(0xFF111922),
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = Color(0xFF1B2633),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF2C3A4B),
    error = MeshRed
)

private val LightColors = lightColorScheme(
    primary = MeshTealDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF00382F),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = Color(0xFFD97706),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEEF2F6),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    error = Color(0xFFDC2626)
)

@Composable
fun MeshLinkTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
