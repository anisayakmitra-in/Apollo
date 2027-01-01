package com.apollo.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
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

private val ApolloDarkScheme = darkColorScheme(
    primary = ApolloColors.SolarGold,
    onPrimary = Color(0xFF120C02),
    secondary = ApolloColors.SolarEmber,
    onSecondary = Color.White,
    background = ApolloColors.Obsidian,
    onBackground = ApolloColors.TextPrimary,
    surface = ApolloColors.SurfaceDark,
    onSurface = ApolloColors.TextPrimary,
    surfaceVariant = ApolloColors.SurfaceElevated,
    onSurfaceVariant = ApolloColors.TextSecondary,
    outline = ApolloColors.GlassBorder
)

@Composable
fun ApolloTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ApolloDarkScheme,
        content = content
    )
}

/** Deterministic warm/rich palette pair derived from track album/artist for smooth ambient backdrops. */
fun trackAccentColors(seed: String?): Pair<Color, Color> {
    if (seed.isNullOrBlank()) return ApolloColors.SolarGold to ApolloColors.SolarEmber
    val palettes = listOf(
        Color(0xFFF5A623) to Color(0xFF9E3A18), // Solar Gold / Ember
        Color(0xFF6366F1) to Color(0xFF312E81), // Indigo Eclipse
        Color(0xFFEC4899) to Color(0xFF701A75), // Velvet Rose
        Color(0xFF14B8A6) to Color(0xFF115E59), // Aegean Teal
        Color(0xFFF97316) to Color(0xFF7C2D12), // Sunset Amber
        Color(0xFF8B5CF6) to Color(0xFF3B0764)  // Astral Violet
    )
    return palettes[abs(seed.hashCode()) % palettes.size]
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "$mins:${secs.toString().padStart(2, '0')}"
}
