package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val GravityDeskDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = ElectricCyanContainer,
    onPrimaryContainer = ElectricCyanOnContainer,
    secondary = TechnicalViolet,
    onSecondary = ObsidianVoid,
    secondaryContainer = TechnicalVioletContainer,
    onSecondaryContainer = TechnicalVioletOnContainer,
    tertiary = TerminalGreen,
    onTertiary = ObsidianVoid,
    tertiaryContainer = TerminalGreenContainer,
    onTertiaryContainer = TerminalGreenOnContainer,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = CarbonSurface,
    onSurface = TextPrimary,
    surfaceVariant = GraphiteElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = CarbonSurface,
    surfaceContainer = GraphiteElevated,
    surfaceContainerHigh = SlateContainer,
    surfaceContainerHighest = BorderSubtle,
    outline = BorderBright,
    outlineVariant = BorderSubtle,
    error = ErrorCoral,
    onError = ObsidianVoid,
    errorContainer = ErrorCoralContainer,
    onErrorContainer = ErrorCoralOnContainer
)

private val GravityDeskShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun GravityDeskTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = GravityDeskDarkColorScheme,
        typography = Typography,
        shapes = GravityDeskShapes,
        content = content
    )
}
