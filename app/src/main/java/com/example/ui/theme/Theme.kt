package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PlayHubLightColorScheme = lightColorScheme(
    primary = PlayHubPrimary,
    onPrimary = PlayHubOnPrimary,
    primaryContainer = PlayHubPrimaryContainer,
    onPrimaryContainer = PlayHubOnPrimaryContainer,
    secondary = PlayHubSecondary,
    onSecondary = PlayHubOnSecondary,
    secondaryContainer = PlayHubSecondaryContainer,
    onSecondaryContainer = PlayHubOnSecondaryContainer,
    tertiary = PlayHubTertiary,
    onTertiary = PlayHubOnTertiary,
    tertiaryContainer = PlayHubTertiaryContainer,
    onTertiaryContainer = PlayHubOnTertiaryContainer,
    background = PlayHubBackground,
    onBackground = PlayHubMainText,
    surface = PlayHubSurface,
    onSurface = PlayHubMainText,
    surfaceVariant = PlayHubSecondaryBackground,
    onSurfaceVariant = PlayHubSecondaryText,
    surfaceContainerLowest = PlayHubBackground,
    surfaceContainerLow = PlayHubSecondaryBackground,
    surfaceContainer = PlayHubSurfaceContainer,
    surfaceContainerHigh = PlayHubSecondaryBackground,
    outline = PlayHubBorder,
    outlineVariant = PlayHubBorder,
    error = PlayHubError,
    errorContainer = PlayHubErrorContainer,
    onErrorContainer = PlayHubOnErrorContainer
)

private val PlayHubShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun PlayHubTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PlayHubLightColorScheme,
        typography = PlayHubTypography,
        shapes = PlayHubShapes,
        content = content
    )
}
