package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val QuadTvDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianBg,
    primaryContainer = ElectricCyanDim,
    onPrimaryContainer = BroadcastWhite,
    secondary = AmberGold,
    onSecondary = ObsidianBg,
    tertiary = EmeraldSignal,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = BroadcastWhite,
    surface = DeepSlateSurface,
    onSurface = BroadcastWhite,
    surfaceVariant = ElevatedGlass,
    onSurfaceVariant = SlateMuted,
    outline = SubtleBorder,
    error = LiveCrimson,
    onError = BroadcastWhite
)

@Composable
fun QuadTvTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = QuadTvDarkColorScheme,
        typography = Typography,
        content = content
    )
}
