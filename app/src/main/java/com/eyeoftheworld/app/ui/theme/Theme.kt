package com.eyeoftheworld.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val EyeDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = DeepVoid,
    secondary = CyberEmerald,
    onSecondary = DeepVoid,
    tertiary = SolarAmber,
    onTertiary = DeepVoid,
    background = DeepVoid,
    onBackground = SkyIce,
    surface = AbyssNavy,
    onSurface = SkyIce,
    surfaceVariant = GlassCard,
    onSurfaceVariant = MutedSlate,
    error = LaserCoral,
    onError = DeepVoid,
    outline = GlassBorder
)

@Composable
fun EyeOfTheWorldTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EyeDarkColorScheme,
        typography = EyeTypography,
        content = content
    )
}
