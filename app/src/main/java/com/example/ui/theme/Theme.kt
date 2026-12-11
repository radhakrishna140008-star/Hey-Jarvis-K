package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val JarvisHudColorScheme = darkColorScheme(
    primary = ArcCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = ArcCyanContainer,
    onPrimaryContainer = ArcCyan,
    secondary = StarkGold,
    onSecondary = ObsidianVoid,
    secondaryContainer = StarkGoldContainer,
    onSecondaryContainer = StarkGold,
    tertiary = BioEmerald,
    onTertiary = ObsidianVoid,
    tertiaryContainer = BioEmeraldContainer,
    onTertiaryContainer = BioEmerald,
    background = ObsidianVoid,
    onBackground = HoloTextPrimary,
    surface = DeepHudSurface,
    onSurface = HoloTextPrimary,
    surfaceVariant = ElevatedHudPanel,
    onSurfaceVariant = HoloTextSecondary,
    outline = GlassBorderCyan,
    outlineVariant = Color(0xFF143248),
    error = AlertCrimson,
    onError = HoloTextPrimary,
    errorContainer = AlertCrimsonContainer,
    onErrorContainer = AlertCrimson
)

@Composable
fun JarvisHudTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = JarvisHudColorScheme,
        typography = JarvisTypography,
        content = content
    )
}
