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
    tokensFor(ApolloAppearance.OBSIDIAN, isLight = false)
}

fun tokensFor(appearance: ApolloAppearance, isLight: Boolean = false): ApolloDesignTokens =
    if (!isLight) {
        when (appearance) {
            ApolloAppearance.OBSIDIAN -> ApolloDesignTokens(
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
            ApolloAppearance.LIQUID_GLASS -> ApolloDesignTokens(
                appearance = appearance,
                isLight = false,
                background = Color(0xFF080B14),
                surface = Color(0x24FFFFFF),
                surfaceElevated = Color(0x33FFFFFF),
                chromeTint = Color(0x38FFFFFF),
                border = Color(0x48FFFFFF),
                accent = Color(0xFF7DD3FC),
                onAccent = Color(0xFF082F49),
                textPrimary = Color(0xFFF8FAFC),
                textSecondary = Color(0xFFCBD5E1),
                cardRadius = 22.dp,
                pillRadius = 32.dp
            )
            ApolloAppearance.DOT_MATRIX -> ApolloDesignTokens(
                appearance = appearance,
                isLight = false,
                background = Color(0xFF050505),
                surface = Color(0xFF0C0C0C),
                surfaceElevated = Color(0xFF161616),
                chromeTint = Color(0xF00A0A0A),
                border = Color(0x45FFFFFF),
                accent = Color(0xFFD71921),
                onAccent = Color.White,
                textPrimary = Color(0xFFFFFFFF),
                textSecondary = Color(0xFFA1A1AA),
                cardRadius = 8.dp,
                pillRadius = 10.dp
            )
            ApolloAppearance.MATERIAL_DYNAMIC -> ApolloDesignTokens(
                appearance = appearance,
                isLight = false,
                background = Color(0xFF141218),
                surface = Color(0xFF211F2A),
                surfaceElevated = Color(0xFF2B2836),
                chromeTint = Color(0xF22B2836),
                border = Color(0x26D0BCFF),
                accent = Color(0xFFD0BCFF),
                onAccent = Color(0xFF381E72),
                textPrimary = Color(0xFFE6E0E9),
                textSecondary = Color(0xFFCAC4D0),
                cardRadius = 26.dp,
                pillRadius = 34.dp
            )
        }
    } else {
        when (appearance) {
            ApolloAppearance.OBSIDIAN -> ApolloDesignTokens(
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
            ApolloAppearance.LIQUID_GLASS -> ApolloDesignTokens(
                appearance = appearance,
                isLight = true,
                background = Color(0xFFEEF4FA),
                surface = Color(0xCCFFFFFF),
                surfaceElevated = Color(0xE6FFFFFF),
                chromeTint = Color(0xD8FFFFFF),
                border = Color(0x400284C7),
                accent = Color(0xFF0284C7),
                onAccent = Color.White,
                textPrimary = Color(0xFF0F172A),
                textSecondary = Color(0xFF475569),
                cardRadius = 22.dp,
                pillRadius = 32.dp
            )
            ApolloAppearance.DOT_MATRIX -> ApolloDesignTokens(
                appearance = appearance,
                isLight = true,
                background = Color(0xFFF4F4F5),
                surface = Color(0xFFFFFFFF),
                surfaceElevated = Color(0xFFE4E4E7),
                chromeTint = Color(0xF5FFFFFF),
                border = Color(0x40000000),
                accent = Color(0xFFD71921),
                onAccent = Color.White,
                textPrimary = Color(0xFF09090B),
                textSecondary = Color(0xFF52525B),
                cardRadius = 8.dp,
                pillRadius = 10.dp
            )
            ApolloAppearance.MATERIAL_DYNAMIC -> ApolloDesignTokens(
                appearance = appearance,
                isLight = true,
                background = Color(0xFFFEF7FF),
                surface = Color(0xFFF3EDF7),
                surfaceElevated = Color(0xFFE8DEF8),
                chromeTint = Color(0xF2F3EDF7),
                border = Color(0x286750A4),
                accent = Color(0xFF6750A4),
                onAccent = Color.White,
                textPrimary = Color(0xFF1D1B20),
                textSecondary = Color(0xFF49454F),
                cardRadius = 26.dp,
                pillRadius = 34.dp
            )
        }
    }

@Composable
fun ApolloTheme(
    appearance: ApolloAppearance = ApolloAppearance.OBSIDIAN,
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
