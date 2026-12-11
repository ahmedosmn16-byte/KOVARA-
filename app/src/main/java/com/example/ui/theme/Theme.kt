package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.data.local.AccentTheme
import com.example.data.local.ThemeMode

private fun buildDarkScheme(accent: AccentTheme): ColorScheme {
    val (primary, secondary, container, onContainer) = when (accent) {
        AccentTheme.EMERALD -> Quad(EmeraldBright, EmeraldPrimary, EmeraldContainerDark, EmeraldBright)
        AccentTheme.VIOLET -> Quad(VioletPrimary, VioletDark, VioletContainerDark, Color(0xFFE3D7FF))
        AccentTheme.CORAL -> Quad(CoralPrimary, CoralDark, CoralContainerDark, Color(0xFFFFCFC8))
        AccentTheme.OCEAN -> Quad(OceanPrimary, OceanDark, OceanContainerDark, Color(0xFFBDF4FC))
    }
    return darkColorScheme(
        primary = primary,
        onPrimary = Color(0xFF06110B),
        primaryContainer = container,
        onPrimaryContainer = onContainer,
        secondary = secondary,
        onSecondary = Color(0xFF08100C),
        secondaryContainer = ObsidianSurfaceVariant,
        onSecondaryContainer = Color(0xFFE2E8F0),
        background = ObsidianBg,
        onBackground = Color(0xFFF8FAFC),
        surface = ObsidianSurface,
        onSurface = Color(0xFFF1F5F9),
        surfaceVariant = ObsidianSurfaceVariant,
        onSurfaceVariant = Color(0xFF94A3B8),
        outline = ObsidianOutline,
        error = Color(0xFFFF6B6B),
        onError = Color(0xFF2B0707)
    )
}

private fun buildLightScheme(accent: AccentTheme): ColorScheme {
    val (primary, secondary, container, onContainer) = when (accent) {
        AccentTheme.EMERALD -> Quad(EmeraldDark, EmeraldPrimary, EmeraldContainerLight, Color(0xFF0A4720))
        AccentTheme.VIOLET -> Quad(VioletDark, VioletPrimary, VioletContainerLight, Color(0xFF2B1373))
        AccentTheme.CORAL -> Quad(CoralDark, CoralPrimary, CoralContainerLight, Color(0xFF6B180E))
        AccentTheme.OCEAN -> Quad(OceanDark, OceanPrimary, OceanContainerLight, Color(0xFF074657))
    }
    return lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = container,
        onPrimaryContainer = onContainer,
        secondary = secondary,
        onSecondary = Color.White,
        secondaryContainer = CloudSurfaceVariant,
        onSecondaryContainer = Color(0xFF1E293B),
        background = CloudBg,
        onBackground = Color(0xFF0F172A),
        surface = CloudSurface,
        onSurface = Color(0xFF0F172A),
        surfaceVariant = CloudSurfaceVariant,
        onSurfaceVariant = Color(0xFF475569),
        outline = CloudOutline,
        error = Color(0xFFDC2626),
        onError = Color.White
    )
}

private data class Quad(
    val a: Color,
    val b: Color,
    val c: Color,
    val d: Color
)

@Composable
fun KovaraTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentTheme: AccentTheme = AccentTheme.EMERALD,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val colorScheme = if (useDark) buildDarkScheme(accentTheme) else buildLightScheme(accentTheme)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = KovaraTypography,
        content = content
    )
}
