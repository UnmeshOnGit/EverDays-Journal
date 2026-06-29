package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = MinimalPrimaryDark,
    secondary = MinimalSecondaryDark,
    tertiary = MinimalTertiaryDark,
    background = MinimalBackgroundDark,
    surface = MinimalSurfaceDark,
    onBackground = MinimalOnSurfaceDark,
    onSurface = MinimalOnSurfaceDark,
    surfaceVariant = MinimalSurfaceVariantDark,
    primaryContainer = MinimalTertiaryDark,
    onPrimaryContainer = MinimalOnSurfaceDark,
    secondaryContainer = MinimalSurfaceVariantDark,
    onSecondaryContainer = MinimalPrimaryDark
)

private val LightColorScheme = lightColorScheme(
    primary = MinimalPrimary,
    secondary = MinimalSecondary,
    tertiary = MinimalTertiary,
    background = MinimalBackground,
    surface = MinimalSurface,
    onBackground = MinimalOnSurface,
    onSurface = MinimalOnSurface,
    surfaceVariant = MinimalSurfaceVariant,
    primaryContainer = MinimalTertiary,
    onPrimaryContainer = MinimalOnSurface,
    secondaryContainer = MinimalSecondaryContainer,
    onSecondaryContainer = MinimalPrimary
)

@Composable
fun MyApplicationTheme(
    theme: String = "system", // "light", "dark", "system"
    content: @Composable () -> Unit
) {
    val darkTheme = when (theme) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
