package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = YuvapanelBlueLight,
    onPrimary = Color.White,
    primaryContainer = YuvapanelNavy,
    onPrimaryContainer = Color.White,
    secondary = YuvapanelAmber,
    onSecondary = Color.Black,
    tertiary = YuvapanelSaffron,
    background = BackgroundDark,
    surface = SurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    error = YuvapanelRoseUrgent,
    outline = OutlineDark
)

private val LightColorScheme = lightColorScheme(
    primary = YuvapanelBlueActive,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = YuvapanelBlueActive,
    secondary = YuvapanelAmber,
    onSecondary = Color.Black,
    tertiary = YuvapanelSaffron,
    background = BackgroundLight,
    onBackground = TextDarkNavy,
    surface = SurfaceLight,
    onSurface = TextDarkNavy,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = TextMuted,
    error = YuvapanelRoseUrgent,
    outline = OutlineLight
)

@Composable
fun YuvapanelTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

@Composable
fun LabhXTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    YuvapanelTheme(darkTheme = darkTheme, dynamicColor = dynamicColor, content = content)
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    YuvapanelTheme(darkTheme = darkTheme, dynamicColor = dynamicColor, content = content)
}
