package com.example.myapplication.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = Orange,
    onPrimary = White,
    primaryContainer = OrangeDark,
    onPrimaryContainer = White,

    secondary = Yellow,
    onSecondary = DarkBackground,

    tertiary = Peach,
    onTertiary = DarkBackground,

    background = DarkBackground,
    onBackground = DarkText,

    surface = DarkSurface,
    onSurface = DarkText,

    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkSecondaryText
)

private val LightColorScheme = lightColorScheme(
    primary = Orange,
    onPrimary = White,
    primaryContainer = Peach,
    onPrimaryContainer = Brown,

    secondary = Yellow,
    onSecondary = Brown,

    tertiary = OrangeDark,
    onTertiary = White,

    background = Cream,
    onBackground = Brown,

    surface = White,
    onSurface = Brown,

    surfaceVariant = Peach,
    onSurfaceVariant = Brown
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) {
        DarkColorScheme
    } else {
        LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}