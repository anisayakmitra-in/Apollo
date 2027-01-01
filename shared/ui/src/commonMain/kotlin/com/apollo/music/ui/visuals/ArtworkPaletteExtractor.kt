package com.apollo.music.ui.visuals

import androidx.compose.ui.graphics.Color

/**
 * Extracts a (primary, secondary) ambient color pair from real album artwork.
 * Returns null if artwork is unavailable or unreadable, letting callers fall back
 * to the deterministic Apollo Solar Gold palette.
 */
expect suspend fun extractArtworkColors(artworkUri: String?): Pair<Color, Color>?
