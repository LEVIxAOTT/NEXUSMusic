package com.nexusmusic.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val NexusDarkColorScheme = darkColorScheme(
    primary = NexusColors.violet,
    onPrimary = NexusColors.background,

    secondary = NexusColors.champagne,
    onSecondary = NexusColors.background,

    tertiary = NexusColors.ice,
    onTertiary = NexusColors.background,

    background = NexusColors.background,
    onBackground = NexusColors.textPrimary,

    surface = NexusColors.surface,
    onSurface = NexusColors.textPrimary,

    surfaceVariant = NexusColors.surfaceRaised,
    onSurfaceVariant = NexusColors.textSecondary,

    outline = NexusColors.border
)

@Composable
fun NEXUSMusicTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NexusDarkColorScheme,
        typography = Typography,
        content = content
    )
}