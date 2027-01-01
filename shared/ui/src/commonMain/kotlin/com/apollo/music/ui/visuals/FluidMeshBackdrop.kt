package com.apollo.music.ui.visuals

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.apollo.music.ui.theme.ApolloColors
import com.apollo.music.ui.theme.trackAccentColors
import kotlin.math.cos
import kotlin.math.sin

private object PaletteMemoryCache {
    private val cache = LinkedHashMap<String, Pair<Color, Color>>()
    fun get(key: String): Pair<Color, Color>? = synchronized(cache) { cache[key] }
    fun put(key: String, value: Pair<Color, Color>) = synchronized(cache) {
        if (cache.size > 64) cache.remove(cache.keys.first())
        cache[key] = value
    }
}

/**
 * Fluid ambient mesh gradient backdrop inspired by Apple Music & Obsidian-Music.
 * Extracts real colors from [artworkUri] (with LRU cache) and smoothly crossfades
 * across Android, Windows, and Linux.
 */
@Composable
fun FluidMeshBackdrop(
    seed: String?,
    artworkUri: String? = null,
    intensity: Float = 0.55f,
    modifier: Modifier = Modifier
) {
    val fallback = remember(seed) { trackAccentColors(seed) }
    var extracted by remember(artworkUri, seed) {
        mutableStateOf(artworkUri?.let { PaletteMemoryCache.get(it) } ?: fallback)
    }

    LaunchedEffect(artworkUri, seed) {
        if (!artworkUri.isNullOrBlank()) {
            val cached = PaletteMemoryCache.get(artworkUri)
            if (cached != null) {
                extracted = cached
            } else {
                val colors = extractArtworkColors(artworkUri)
                if (colors != null) {
                    PaletteMemoryCache.put(artworkUri, colors)
                    extracted = colors
                } else {
                    extracted = fallback
                }
            }
        } else {
            extracted = fallback
        }
    }

    val primary by animateColorAsState(extracted.first, tween(1100))
    val secondary by animateColorAsState(extracted.second, tween(1100))

    val transition = rememberInfiniteTransition()
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283185f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        )
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(ApolloColors.Obsidian)

        val w = size.width
        val h = size.height
        val r1 = maxOf(w, h) * 0.72f
        val r2 = maxOf(w, h) * 0.65f

        val c1 = Offset(
            x = w * (0.28f + 0.14f * cos(phase)),
            y = h * (0.24f + 0.10f * sin(phase))
        )
        val c2 = Offset(
            x = w * (0.76f + 0.12f * sin(phase * 0.8f)),
            y = h * (0.62f + 0.12f * cos(phase * 0.8f))
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primary.copy(alpha = intensity * 0.62f), Color.Transparent),
                center = c1,
                radius = r1
            ),
            radius = r1,
            center = c1
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(secondary.copy(alpha = intensity * 0.75f), Color.Transparent),
                center = c2,
                radius = r2
            ),
            radius = r2,
            center = c2
        )
    }
}
