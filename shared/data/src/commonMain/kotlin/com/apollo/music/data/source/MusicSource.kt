package com.apollo.music.data.source

import com.apollo.music.core.model.Track

/**
 * Symfonium-inspired unified source contract.
 * Local device files implement this on Day 1; Jellyfin, SMB, WebDAV, or streaming plugins
 * can be registered in [MusicSourceRegistry] without modifying any UI or playback code.
 */
interface MusicSource {
    val sourceId: String
    val displayName: String

    suspend fun scanTracks(): List<Track>
    suspend fun extractEmbeddedLyrics(track: Track): String? = null
}

class MusicSourceRegistry {
    private val sources = LinkedHashMap<String, MusicSource>()

    fun register(source: MusicSource) {
        sources[source.sourceId] = source
    }

    fun unregister(sourceId: String) {
        sources.remove(sourceId)
    }

    fun allSources(): List<MusicSource> = sources.values.toList()

    fun get(sourceId: String): MusicSource? = sources[sourceId]
}
