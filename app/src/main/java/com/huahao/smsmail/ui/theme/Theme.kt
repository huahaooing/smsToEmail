package com.huahao.smsmail.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = BrandBlueContainer,
    onPrimaryContainer = Color(0xFF001B3D),
    secondary = Color(0xFF4A6280),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3EBF5),
    onSecondaryContainer = Color(0xFF0B1D30),
    background = NeutralBackground,
    onBackground = NeutralTextPrimary,
    surface = NeutralSurface,
    onSurface = NeutralTextPrimary,
    surfaceVariant = NeutralSurfaceVariant,
    onSurfaceVariant = NeutralTextSecondary,
    outline = NeutralOutline,
    outlineVariant = Color(0xFFE7ECF2),
    error = StatusErrorText,
    onError = Color.White,
    errorContainer = StatusErrorBg,
    onErrorContainer = StatusErrorText
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA8C7FF),
    onPrimary = Color(0xFF002F63),
    primaryContainer = BrandBlueContainerDark,
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFFB3C7DE),
    onSecondary = Color(0xFF1D3145),
    secondaryContainer = Color(0xFF2A3A4B),
    onSecondaryContainer = Color(0xFFCFE0F5),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = Color(0xFF2C343C),
    error = StatusErrorTextDark,
    onError = Color(0xFF5F1410),
    errorContainer = StatusErrorBgDark,
    onErrorContainer = StatusErrorTextDark
)

@Composable
fun SmsMailTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content
    )
}
