package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT
}

val LocalIsDarkTheme = staticCompositionLocalOf { true }

private val FolioDarkColorScheme = darkColorScheme(
    primary = PrismCoral,
    onPrimary = Color(0xFF1F060D),
    primaryContainer = FolioIndigoContainer,
    onPrimaryContainer = FolioOnIndigoContainer,
    secondary = PrismAqua,
    onSecondary = Color(0xFF042620),
    secondaryContainer = Color(0xFF113535),
    onSecondaryContainer = Color(0xFFC4FFF3),
    tertiary = PrismViolet,
    onTertiary = Color(0xFF180830),
    tertiaryContainer = Color(0xFF2B1C4D),
    onTertiaryContainer = Color(0xFFEBDCFF),
    error = PrismBerry,
    onError = Color(0xFF2D0413),
    errorContainer = Color(0xFF44162A),
    onErrorContainer = Color(0xFFFFD8E6),
    background = ObsidianBackground,
    onBackground = DarkOnBackground,
    surface = ObsidianSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceMuted,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = Color(0xFF110E20),
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceVariant,
    surfaceContainerHighest = ObsidianSurfaceHigh,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
)

private val FolioLightColorScheme = lightColorScheme(
    primary = FolioIndigoLight,
    onPrimary = Color.White,
    primaryContainer = FolioIndigoLightContainer,
    onPrimaryContainer = FolioOnIndigoLightContainer,
    secondary = Color(0xFF00A88D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAF3),
    onSecondaryContainer = Color(0xFF02382F),
    tertiary = Color(0xFF7B47F0),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDE4FF),
    onTertiaryContainer = Color(0xFF280D63),
    error = Color(0xFFD6275B),
    onError = Color.White,
    errorContainer = Color(0xFFFFE0EA),
    onErrorContainer = Color(0xFF4C081E),
    background = IvoryBackground,
    onBackground = LightOnBackground,
    surface = IvorySurface,
    onSurface = LightOnSurface,
    surfaceVariant = IvorySurfaceVariant,
    onSurfaceVariant = LightOnSurfaceMuted,
    surfaceContainerLowest = IvorySurface,
    surfaceContainerLow = IvoryBackground,
    surfaceContainer = Color(0xFFF3EEFC),
    surfaceContainerHigh = IvorySurfaceVariant,
    surfaceContainerHighest = IvorySurfaceHigh,
    outline = IvoryOutline,
    outlineVariant = IvoryOutlineSubtle,
)

@Composable
fun FolioTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    forceDark: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when {
        forceDark -> true
        themeMode == ThemeMode.DARK -> true
        themeMode == ThemeMode.LIGHT -> false
        else -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) FolioDarkColorScheme else FolioLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    CompositionLocalProvider(LocalIsDarkTheme provides isDark) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FolioTypography,
            shapes = FolioShapes,
            content = content
        )
    }
}
