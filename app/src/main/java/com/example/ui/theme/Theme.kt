package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ArmoniaDarkColorScheme = darkColorScheme(
    primary = StageAmber,
    onPrimary = StageAmberDark,
    primaryContainer = StageAmberDark,
    onPrimaryContainer = StageAmber,
    secondary = StageTeal,
    onSecondary = StageTealDark,
    secondaryContainer = StageTealDark,
    onSecondaryContainer = StageTeal,
    tertiary = StageCoral,
    onTertiary = StageCoralDark,
    tertiaryContainer = StageCoralDark,
    onTertiaryContainer = StageCoral,
    background = StageMidnight,
    onBackground = StageTextPrimary,
    surface = StageSurface,
    onSurface = StageTextPrimary,
    surfaceVariant = StageSurfaceHigh,
    onSurfaceVariant = StageTextSecondary,
    surfaceContainerLow = StageSurface,
    surfaceContainer = StageSurfaceHigh,
    surfaceContainerHigh = StageSurfaceHighest,
    outline = StageOutline,
    error = StageCoral
)

private val ArmoniaLightColorScheme = lightColorScheme(
    primary = IvoryAmber,
    onPrimary = IvorySurface,
    primaryContainer = IvoryAmberContainer,
    onPrimaryContainer = IvoryAmber,
    secondary = IvoryTeal,
    onSecondary = IvorySurface,
    secondaryContainer = IvoryTealContainer,
    onSecondaryContainer = IvoryTeal,
    tertiary = IvoryCoral,
    onTertiary = IvorySurface,
    tertiaryContainer = IvoryCoralContainer,
    onTertiaryContainer = IvoryCoral,
    background = IvoryBackground,
    onBackground = IvoryTextPrimary,
    surface = IvorySurface,
    onSurface = IvoryTextPrimary,
    surfaceVariant = IvorySurfaceHigh,
    onSurfaceVariant = IvoryTextSecondary,
    surfaceContainerLow = IvorySurface,
    surfaceContainer = IvorySurfaceHigh,
    surfaceContainerHigh = IvorySurfaceHighest,
    outline = IvoryOutline,
    error = IvoryCoral
)

val ArmoniaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ArmoniaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ArmoniaDarkColorScheme else ArmoniaLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = ArmoniaShapes,
        content = content
    )
}
