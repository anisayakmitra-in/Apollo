package com.apollo.music.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apollo.music.core.model.ApolloAppearance
import com.apollo.music.core.model.ThemeMode
import kotlin.math.abs

object ApolloColors {
    val Obsidian = Color(0xFF000000)
    val SurfaceDark = Color(0xFF0E0E13)
    val SurfaceElevated = Color(0xFF17171F)
    val GlassTint = Color(0xB816161F)
    val GlassBorder = Color(0x26FFFFFF)
    val SolarGold = Color(0xFFF5A623)
    val SolarEmber = Color(0xFFFF6B35)
    val TextPrimary = Color(0xFFF6F6FA)
    val TextSecondary = Color(0xFF9E9EB0)
    val LosslessMint = Color(0xFF34D399)
}

@Immutable
data class ApolloDesignTokens(
    val appearance: ApolloAppearance,
    val isLight: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val chromeTint: Color,
    val border: Color,
    val accent: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val cardRadius: Dp,
    val pillRadius: Dp
)

val LocalApolloTokens = staticCompositionLocalOf {
    tokensFor(ApolloAppearance.SOLAR_NOIR, isLight = false)
}

fun tokensFor(appearance: ApolloAppearance, isLight: Boolean = false): ApolloDesignTokens =
    if (!isLight) {
        ApolloDesignTokens(
            appearance = appearance,
            isLight = false,
            background = Color(0xFF000000),
            surface = Color(0xFF0D0D12),
            surfaceElevated = Color(0xFF16161E),
            chromeTint = Color(0xEE0A0A0D),
            border = Color(0x28F5A623),
            accent = Color(0xFFF5A623),
            onAccent = Color(0xFF100A02),
            textPrimary = Color(0xFFF6F6FA),
            textSecondary = Color(0xFF9E9EB0),
            cardRadius = 16.dp,
            pillRadius = 28.dp
        )
    } else {
        ApolloDesignTokens(
            appearance = appearance,
            isLight = true,
            background = Color(0xFFF8F7F4),
            surface = Color(0xFFFFFFFF),
            surfaceElevated = Color(0xFFF1EFEA),
            chromeTint = Color(0xF2FFFFFF),
            border = Color(0x26D97706),
            accent = Color(0xFFD97706),
            onAccent = Color.White,
            textPrimary = Color(0xFF121216),
            textSecondary = Color(0xFF5A5A68),
            cardRadius = 16.dp,
            pillRadius = 28.dp
        )
    }

@Composable
fun ApolloTheme(
    appearance: ApolloAppearance = ApolloAppearance.SOLAR_NOIR,
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isLight = when (themeMode) {
        ThemeMode.LIGHT -> true
        ThemeMode.DARK -> false
        ThemeMode.SYSTEM -> !isSystemInDarkTheme()
    }
    val tokens = tokensFor(appearance, isLight = isLight)
    val scheme = if (isLight) {
        lightColorScheme(
            primary = tokens.accent,
            onPrimary = tokens.onAccent,
            secondary = ApolloColors.SolarEmber,
            onSecondary = Color.White,
            background = tokens.background,
            onBackground = tokens.textPrimary,
            surface = tokens.surface,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.surfaceElevated,
            onSurfaceVariant = tokens.textSecondary,
            outline = tokens.border
        )
    } else {
        darkColorScheme(
            primary = tokens.accent,
            onPrimary = tokens.onAccent,
            secondary = ApolloColors.SolarEmber,
            onSecondary = Color.White,
            background = tokens.background,
            onBackground = tokens.textPrimary,
            surface = tokens.surface,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.surfaceElevated,
            onSurfaceVariant = tokens.textSecondary,
            outline = tokens.border
        )
    }
    CompositionLocalProvider(LocalApolloTokens provides tokens) {
        MaterialTheme(
            colorScheme = scheme,
            content = content
        )
    }
}

/** Deterministic accent color pair derived from track metadata when artwork is absent. */
fun trackAccentColors(seed: String?): Pair<Color, Color> {
    if (seed.isNullOrBlank()) return ApolloColors.SolarGold to ApolloColors.SolarEmber
    val palettes = listOf(
        Color(0xFFF5A623) to Color(0xFF9E3A18),
        Color(0xFF6366F1) to Color(0xFF312E81),
        Color(0xFFEC4899) to Color(0xFF701A75),
        Color(0xFF14B8A6) to Color(0xFF115E59),
        Color(0xFFF97316) to Color(0xFF7C2D12),
        Color(0xFF8B5CF6) to Color(0xFF3B0764)
    )
    return palettes[abs(seed.hashCode()) % palettes.size]
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "$mins:${secs.toString().padStart(2, '0')}"
}
