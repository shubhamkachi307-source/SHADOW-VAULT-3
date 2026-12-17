package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ShadowVaultColorScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = ObsidianVoid,
    primaryContainer = GoldWash,
    onPrimaryContainer = LiquidGold,
    secondary = LiquidGold,
    onSecondary = ObsidianVoid,
    secondaryContainer = OnyxElevated,
    onSecondaryContainer = IvoryText,
    tertiary = PlatinumMuted,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = IvoryText,
    surface = ObsidianSurface,
    onSurface = IvoryText,
    surfaceVariant = SmokedGraphite,
    onSurfaceVariant = PlatinumMuted,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = SmokedGraphite,
    surfaceContainerHigh = OnyxElevated,
    outline = OnyxBorder,
    outlineVariant = GoldBorder,
    error = VaultCrimson,
    onError = IvoryText
)

val ShadowVaultShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun ShadowVaultTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ShadowVaultColorScheme,
        typography = ShadowVaultTypography,
        shapes = ShadowVaultShapes,
        content = content
    )
}
