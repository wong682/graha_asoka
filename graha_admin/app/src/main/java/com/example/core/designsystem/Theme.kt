package com.example.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val GrahaLightColorScheme = lightColorScheme(
    primary = GrahaGreen,
    onPrimary = GrahaSurface,
    primaryContainer = GrahaGreenSoft,
    onPrimaryContainer = GrahaGreenDark,
    secondary = GrahaTextSecondary,
    onSecondary = GrahaSurface,
    secondaryContainer = StatusSlateBg,
    onSecondaryContainer = GrahaTextPrimary,
    tertiary = StatusBlueText,
    onTertiary = GrahaSurface,
    tertiaryContainer = StatusBlueBg,
    onTertiaryContainer = StatusBlueText,
    background = GrahaBackground,
    onBackground = GrahaTextPrimary,
    surface = GrahaSurface,
    onSurface = GrahaTextPrimary,
    surfaceVariant = GrahaSurfaceMuted,
    surfaceContainerLowest = GrahaSurface,
    surfaceContainerLow = GrahaSurfaceMuted,
    surfaceContainer = GrahaBackground,
    surfaceContainerHigh = GrahaBackground,
    surfaceContainerHighest = GrahaSurfaceMuted,
    onSurfaceVariant = GrahaTextSecondary,
    outline = GrahaBorder,
    outlineVariant = GrahaBorder.copy(alpha = 0.65f),
    error = StatusRedText,
    onError = GrahaSurface,
    errorContainer = StatusRedBg,
    onErrorContainer = StatusRedText
)

val GrahaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun GrahaAdminTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = GrahaLightColorScheme,
        typography = GrahaTypography,
        shapes = GrahaShapes,
        content = content
    )
}
