package com.apollo.music.data.source

import com.apollo.music.core.model.Track
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * Unified online music discovery, live search, and direct stream resolution service.
 * Combines JioSaavn (320 kbps AAC) and YouTube Music (Innertube) so Home, Explore,
 * and Search work with real playable online music out of the box.
 */
class OnlineCatalogService(
    private val jioSaavn: JioSaavnMusicSource = JioSaavnMusicSource(),
    private val youTube: YouTubeMusicSource = YouTubeMusicSource()
) {
    suspend fun fetchHomeTrending(): List<Track> = coroutineScope {
        val primary = async { jioSaavn.searchSongs("top hindi english hits", limit = 16) }
        val secondary = async { jioSaavn.searchSongs("bengali romantic chill", limit = 8) }
        val ytFallback = async { youTube.searchSongs("trending music hits") }

        val combined = (primary.await() + secondary.await()).distinctBy { it.id }
        if (combined.isNotEmpty()) combined else ytFallback.await()
    }

    suspend fun searchOnline(query: String): List<Track> = coroutineScope {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@coroutineScope emptyList()
        val saavnDeferred = async { jioSaavn.searchSongs(trimmed, limit = 15) }
        val ytDeferred = async { youTube.searchSongs(trimmed) }
        val saavn = saavnDeferred.await()
        val yt = ytDeferred.await().take(10)
        (saavn + yt).distinctBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }
    }

    suspend fun fetchCategory(query: String): List<Track> = coroutineScope {
        val saavn = jioSaavn.searchSongs(query, limit = 16)
        if (saavn.isNotEmpty()) saavn else youTube.searchSongs(query)
    }

    /**
     * Ensures an online track carries a direct playable audio stream URL before playback.
     */
    suspend fun resolvePlayableTrack(track: Track): Track {
        if (!needsStreamResolution(track)) {
            return track
        }

        if (track.sourceId.startsWith("jiosaavn:")) {
            val rawId = track.id.substringAfterLast(":")
            val direct = jioSaavn.resolveStreamUrl(rawId)
            if (!direct.isNullOrBlank()) return track.copy(uri = direct)
        }

        if (track.sourceId == "ytmusic_innertube" || track.uri.contains("youtube.com/watch")) {
            val videoId = track.uri.substringAfter("v=", "").substringBefore("&")
                .ifBlank { track.id.substringAfterLast(":") }
            val direct = youTube.resolveStreamUrl(videoId)
            if (!direct.isNullOrBlank()) return track.copy(uri = direct)
        }

        return track
    }

    companion object {
        /**
         * Returns true when a track still carries a symbolic online URI (e.g., `jiosaavn://` or
         * `youtube.com/watch`) that needs direct stream URL resolution before passing to a player.
         */
        fun needsStreamResolution(track: Track): Boolean {
            val uri = track.uri
            if (uri.startsWith("file://", ignoreCase = true) ||
                uri.startsWith("content://", ignoreCase = true) ||
                uri.endsWith(".mp4", ignoreCase = true) ||
                uri.contains("aac.saavncdn.com", ignoreCase = true) ||
                uri.contains("googlevideo.com", ignoreCase = true)
            ) {
                return false
            }
            return track.sourceId.startsWith("jiosaavn:") ||
                track.sourceId == "ytmusic_innertube" ||
                uri.startsWith("jiosaavn://", ignoreCase = true) ||
                uri.contains("youtube.com/watch", ignoreCase = true)
        }
    }
}
