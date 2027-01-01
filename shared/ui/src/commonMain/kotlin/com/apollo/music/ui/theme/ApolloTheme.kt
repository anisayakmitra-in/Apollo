package com.apollo.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apollo.music.core.model.ApolloAppearance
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
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val chromeTint: Color,
    val border: Color,
    val accent: Color,
    val onAccent: Color,
    val cardRadius: Dp,
    val pillRadius: Dp
)

val LocalApolloTokens = staticCompositionLocalOf {
    tokensFor(ApolloAppearance.OBSIDIAN_GLASS)
}

fun tokensFor(appearance: ApolloAppearance): ApolloDesignTokens = when (appearance) {
    ApolloAppearance.OBSIDIAN_GLASS -> ApolloDesignTokens(
        appearance = appearance,
        background = Color(0xFF000000),
        surface = Color(0xFF0E0E13),
        surfaceElevated = Color(0xFF17171F),
        chromeTint = Color(0xC216161F),
        border = Color(0x26FFFFFF),
        accent = Color(0xFFF5A623),
        onAccent = Color(0xFF100A02),
        cardRadius = 18.dp,
        pillRadius = 30.dp
    )
    ApolloAppearance.DOT_MATRIX -> ApolloDesignTokens(
        appearance = appearance,
        background = Color(0xFF050505),
        surface = Color(0xFF101010),
        surfaceElevated = Color(0xFF1A1A1A),
        chromeTint = Color(0xE6101010),
        border = Color(0x45FFFFFF),
        accent = Color(0xFFD71921), // High-contrast hardware crimson
        onAccent = Color.White,
        cardRadius = 6.dp,
        pillRadius = 8.dp
    )
    ApolloAppearance.MATERIAL_DYNAMIC -> ApolloDesignTokens(
        appearance = appearance,
        background = Color(0xFF141218),
        surface = Color(0xFF211F26),
        surfaceElevated = Color(0xFF2B2930),
        chromeTint = Color(0xE6211F26),
        border = Color(0x1FD0BCFF),
        accent = Color(0xFFD0BCFF),
        onAccent = Color(0xFF381E72),
        cardRadius = 24.dp,
        pillRadius = 32.dp
    )
}

@Composable
fun ApolloTheme(
    appearance: ApolloAppearance = ApolloAppearance.OBSIDIAN_GLASS,
    content: @Composable () -> Unit
) {
    val tokens = tokensFor(appearance)
    val scheme = darkColorScheme(
        primary = tokens.accent,
        onPrimary = tokens.onAccent,
        secondary = ApolloColors.SolarEmber,
        onSecondary = Color.White,
        background = tokens.background,
        onBackground = ApolloColors.TextPrimary,
        surface = tokens.surface,
        onSurface = ApolloColors.TextPrimary,
        surfaceVariant = tokens.surfaceElevated,
        onSurfaceVariant = ApolloColors.TextSecondary,
        outline = tokens.border
    )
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
