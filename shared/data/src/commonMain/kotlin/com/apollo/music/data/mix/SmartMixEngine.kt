package com.apollo.music.data.mix

import com.apollo.music.core.model.Playlist
import com.apollo.music.core.model.Track

/**
 * Symfonium-inspired rule-based Smart Mixes computed dynamically from library metadata.
 */
object SmartMixEngine {
    const val MIX_RECENTLY_ADDED = "mix:recently_added"
    const val MIX_MOST_PLAYED = "mix:most_played"
    const val MIX_LOSSLESS_PICKS = "mix:lossless_picks"
    const val MIX_FORGOTTEN_GEMS = "mix:forgotten_gems"
    const val MIX_LIKED_ROTATION = "mix:liked_rotation"

    fun buildMixes(tracks: List<Track>, limit: Int = 40): List<Playlist> {
        if (tracks.isEmpty()) return emptyList()
        val mixes = mutableListOf<Playlist>()

        val liked = tracks.filter { it.isLiked }.sortedByDescending { it.lastPlayedEpochMs }.take(limit)
        if (liked.isNotEmpty()) {
            mixes += Playlist(
                id = MIX_LIKED_ROTATION,
                name = "Solar Favorites",
                description = "${liked.size} liked tracks",
                trackIds = liked.map { it.id },
                isSmartMix = true
            )
        }

        val recentlyAdded = tracks.sortedByDescending { it.dateAddedEpochMs }.take(limit)
        mixes += Playlist(
            id = MIX_RECENTLY_ADDED,
            name = "Recently Added",
            description = "Fresh additions to your library",
            trackIds = recentlyAdded.map { it.id },
            isSmartMix = true
        )

        val mostPlayed = tracks.filter { it.playCount > 0 }.sortedByDescending { it.playCount }.take(limit)
        if (mostPlayed.isNotEmpty()) {
            mixes += Playlist(
                id = MIX_MOST_PLAYED,
                name = "Heavy Rotation",
                description = "Your most-played tracks",
                trackIds = mostPlayed.map { it.id },
                isSmartMix = true
            )
        }

        val lossless = tracks.filter { it.quality.isLossless }.sortedByDescending { it.quality.sampleRateHz }.take(limit)
        if (lossless.isNotEmpty()) {
            mixes += Playlist(
                id = MIX_LOSSLESS_PICKS,
                name = "Hi-Res & Lossless",
                description = "${lossless.size} lossless tracks",
                trackIds = lossless.map { it.id },
                isSmartMix = true
            )
        }

        val forgotten = tracks.filter { it.playCount == 0 }.sortedBy { it.dateAddedEpochMs }.take(limit)
        if (forgotten.isNotEmpty()) {
            mixes += Playlist(
                id = MIX_FORGOTTEN_GEMS,
                name = "Unplayed Gems",
                description = "Tracks waiting for their first spin",
                trackIds = forgotten.map { it.id },
                isSmartMix = true
            )
        }

        return mixes
    }
}
