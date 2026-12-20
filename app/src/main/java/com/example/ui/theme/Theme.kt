package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AtrilColorScheme = darkColorScheme(
    primary = StageAmber,
    onPrimary = OnStageAmber,
    primaryContainer = StageAmberDim,
    onPrimaryContainer = StageAmberBright,
    secondary = LiveEmerald,
    onSecondary = OnLiveEmerald,
    secondaryContainer = LiveEmeraldDim,
    onSecondaryContainer = LiveEmerald,
    tertiary = ChordSky,
    onTertiary = StageObsidian,
    error = StageCrimson,
    onError = IvoryText,
    errorContainer = StageCrimsonDim,
    onErrorContainer = StageCrimson,
    background = StageObsidian,
    onBackground = IvoryText,
    surface = StageSurface,
    onSurface = IvoryText,
    surfaceVariant = StageSurfaceElevated,
    onSurfaceVariant = PewterText,
    surfaceContainerLowest = StageBlack,
    surfaceContainerLow = StageObsidian,
    surfaceContainer = StageSurface,
    surfaceContainerHigh = StageSurfaceElevated,
    surfaceContainerHighest = StageSurfaceHigh,
    outline = StageOutline,
    outlineVariant = StageOutlineSubtle
)

private val AtrilShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AtrilTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AtrilColorScheme,
        typography = AtrilTypography,
        shapes = AtrilShapes,
        content = content
    )
}
