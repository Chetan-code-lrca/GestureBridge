package com.chetan.gesturebridge.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val GestureBridgeDarkColorScheme = darkColorScheme(
    primary = AccentCyan,
    onPrimary = CharcoalBackground,
    primaryContainer = AccentCyanContainer,
    onPrimaryContainer = AccentCyan,
    secondary = AccentBlue,
    onSecondary = CharcoalBackground,
    secondaryContainer = AccentBlueContainer,
    onSecondaryContainer = AccentBlue,
    tertiary = AccentTeal,
    onTertiary = CharcoalBackground,
    background = CharcoalBackground,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceCardElevated,
    onSurfaceVariant = TextSecondary,
    outline = SurfaceBorderStrong,
    outlineVariant = SurfaceBorder
)

@Composable
fun GestureBridgeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = GestureBridgeDarkColorScheme,
        typography = Typography,
        content = content
    )
}
