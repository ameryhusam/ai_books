package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Unified Design System Tokens for EduMini (8.dp grid, coherent radii, breakpoints, semantic statuses).
 */
object EduSpacing {
    val xxs: Dp = 4.dp
    val xs: Dp = 8.dp
    val sm: Dp = 12.dp
    val md: Dp = 16.dp
    val lg: Dp = 20.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 32.dp
}

object EduRadii {
    val sm: Dp = 10.dp
    val md: Dp = 14.dp
    val lg: Dp = 18.dp
    val xl: Dp = 24.dp
    val pill: Dp = 999.dp
}

object EduBreakpoints {
    val CompactMaxWidth: Dp = 599.dp
    val TabletMinWidth: Dp = 720.dp
    val ExpandedMaxContentWidth: Dp = 1080.dp
}

enum class EduStatusTone {
    NEUTRAL,
    SUCCESS,
    INFO,
    WARNING,
    ERROR,
    ACCENT
}

data class EduStatusPalette(
    val container: Color,
    val content: Color,
    val border: Color
)

fun EduStatusTone.palette(): EduStatusPalette = when (this) {
    EduStatusTone.NEUTRAL -> EduStatusPalette(
        container = EduFieldBg,
        content = EduInk,
        border = EduLine
    )
    EduStatusTone.SUCCESS -> EduStatusPalette(
        container = EduMint,
        content = EduGreenDark,
        border = EduGreen.copy(alpha = 0.42f)
    )
    EduStatusTone.INFO -> EduStatusPalette(
        container = EduBlue.copy(alpha = 0.12f),
        content = EduBlue,
        border = EduBlue.copy(alpha = 0.36f)
    )
    EduStatusTone.WARNING -> EduStatusPalette(
        container = EduOrange.copy(alpha = 0.14f),
        content = EduSecurityText,
        border = EduOrange.copy(alpha = 0.50f)
    )
    EduStatusTone.ERROR -> EduStatusPalette(
        container = EduRed.copy(alpha = 0.12f),
        content = EduRed,
        border = EduRed.copy(alpha = 0.45f)
    )
    EduStatusTone.ACCENT -> EduStatusPalette(
        container = EduLilac,
        content = EduPurple,
        border = EduPurple.copy(alpha = 0.40f)
    )
}
