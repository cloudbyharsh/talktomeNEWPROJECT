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

private val LightColorScheme = lightColorScheme(
    primary = RtAccent,
    onPrimary = Color.White,
    primaryContainer = RtAccentSoft,
    onPrimaryContainer = RtAccentStrong,
    secondary = RtInkSoft,
    onSecondary = Color.White,
    background = RtBackground,
    onBackground = RtInk,
    surface = RtSurface,
    onSurface = RtInk,
    outline = RtBorderStrong,
    outlineVariant = RtBorder
)

private val DarkColorScheme = darkColorScheme(
    primary = RtAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1E1B4B),
    onPrimaryContainer = Color(0xFFEEF2FF),
    secondary = Color(0xFF818CF8),
    onSecondary = Color.Black,
    background = Color(0xFF0F0E26),
    onBackground = Color(0xFFEEF2FF),
    surface = Color(0xFF16153B),
    onSurface = Color(0xFFEEF2FF),
    outline = Color(0xFF818CF8),
    outlineVariant = Color(0xFF4338CA)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Set dynamicColor to false by default to ensure our signature Midnight Indigo palette is always active
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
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
