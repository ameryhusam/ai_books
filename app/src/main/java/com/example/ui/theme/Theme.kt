package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val EduMiniLightColorScheme = lightColorScheme(
    primary = EduGreen,
    onPrimary = EduWhite,
    primaryContainer = EduMint,
    onPrimaryContainer = EduGreenDark,
    secondary = EduPurple,
    onSecondary = EduWhite,
    secondaryContainer = EduLilac,
    onSecondaryContainer = EduPurple,
    tertiary = EduYellow,
    onTertiary = EduInk,
    tertiaryContainer = EduSecurityBg,
    onTertiaryContainer = EduSecurityText,
    background = EduBg,
    onBackground = EduInk,
    surface = EduWhite,
    onSurface = EduInk,
    surfaceVariant = EduFieldBg,
    onSurfaceVariant = EduMuted,
    surfaceContainerLowest = EduWhite,
    surfaceContainerLow = EduFieldBg,
    surfaceContainer = EduBg,
    outline = EduLine,
    outlineVariant = EduLine,
    error = EduRed,
    onError = EduWhite,
    errorContainer = EduRed.copy(alpha = 0.12f),
    onErrorContainer = EduRed
)

private val EduMiniShapes = Shapes(
    small = RoundedCornerShape(EduRadii.sm),
    medium = RoundedCornerShape(EduRadii.md),
    large = RoundedCornerShape(EduRadii.lg)
)

@Composable
fun EduMiniTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = EduMiniLightColorScheme,
        typography = EduMiniTypography,
        shapes = EduMiniShapes,
        content = content
    )
}

