package com.mtk.centichess.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = CentichessColors.LightBtn,
    onPrimary = CentichessColors.TextPrimary,
    primaryContainer = CentichessColors.EngineProgress,
    onPrimaryContainer = CentichessColors.TextPrimary,
    secondary = CentichessColors.AccentCyan,
    onSecondary = Color.Black,
    secondaryContainer = CentichessColors.TurnBg,
    onSecondaryContainer = CentichessColors.TextPrimary,
    background = CentichessColors.BgPrimary,
    onBackground = CentichessColors.TextPrimary,
    surface = CentichessColors.SidebarBase,
    onSurface = CentichessColors.TextPrimary,
    surfaceVariant = CentichessColors.SidebarInnerBase,
    onSurfaceVariant = CentichessColors.TextSecondary,
    outline = CentichessColors.StatsDivider,
    outlineVariant = CentichessColors.BorderSubtle,
    error = CentichessColors.LowTimeRed,
    onError = Color.White
)

@Composable
fun CentichessTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = CentichessTypography,
        content = content
    )
}
