package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ShadowDarkColorScheme = darkColorScheme(
    primary = MoltenGold,
    onPrimary = ShadowObsidian,
    primaryContainer = MoltenAmber,
    onPrimaryContainer = FrostWhite,
    secondary = ElectricCyan,
    onSecondary = ShadowObsidian,
    secondaryContainer = ShadowSurfaceVariant,
    onSecondaryContainer = ElectricCyan,
    tertiary = TacticalCrimson,
    onTertiary = FrostWhite,
    background = ShadowObsidian,
    onBackground = FrostWhite,
    surface = ShadowSurface,
    onSurface = FrostWhite,
    surfaceVariant = ShadowSurfaceVariant,
    onSurfaceVariant = MutedSlate,
    outline = ShadowCardBorder,
    error = TacticalCrimson,
    onError = FrostWhite
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp)
)

@Composable
fun ShadowArhanTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ShadowDarkColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
