package com.apollo.music.data.lyrics

import com.apollo.music.core.lyrics.LrcParser
import com.apollo.music.core.lyrics.ParsedLyrics
import com.apollo.music.core.model.Track
import com.apollo.music.data.db.LyricsCacheDao
import com.apollo.music.data.db.LyricsCacheEntity
import com.apollo.music.data.source.MusicSourceRegistry
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class LrcLibResponse(
    val syncedLyrics: String? = null,
    val plainLyrics: String? = null
)

/**
 * Fetches synced/plain lyrics in order:
 * 1. Room offline cache
 * 2. Embedded audio file tags (via track's MusicSource)
 * 3. LRCLIB public API (cached back into Room on hit)
 */
class LyricsRepository(
    private val cacheDao: LyricsCacheDao,
    private val sourceRegistry: MusicSourceRegistry
) {
    private val client = HttpClient(OkHttp) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
    }

    suspend fun getLyrics(track: Track): ParsedLyrics? {
        cacheDao.get(track.id)?.let { cached ->
            return LrcParser.parse(cached.rawLrc, source = cached.source)
        }

        val embedded = sourceRegistry.get(track.sourceId)?.extractEmbeddedLyrics(track)
        if (!embedded.isNullOrBlank()) {
            cacheDao.upsert(
                LyricsCacheEntity(
                    trackId = track.id,
                    rawLrc = embedded,
                    source = "embedded",
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
            return LrcParser.parse(embedded, source = "embedded")
        }

        val remote = fetchFromLrcLib(track) ?: return null
        val raw = remote.syncedLyrics?.takeIf { it.isNotBlank() }
            ?: remote.plainLyrics?.takeIf { it.isNotBlank() }
            ?: return null

        cacheDao.upsert(
            LyricsCacheEntity(
                trackId = track.id,
                rawLrc = raw,
                source = "lrclib",
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
        return LrcParser.parse(raw, source = "lrclib")
    }

    private suspend fun fetchFromLrcLib(track: Track): LrcLibResponse? = runCatching {
        val response = client.get("https://lrclib.net/api/get") {
            header("User-Agent", "Apollo/0.1 (https://github.com/apollo-music)")
            parameter("track_name", track.title)
            parameter("artist_name", track.artist)
            if (track.album.isNotBlank()) parameter("album_name", track.album)
            if (track.durationMs > 0) parameter("duration", track.durationMs / 1000L)
        }
        if (response.status.isSuccess()) response.body<LrcLibResponse>() else null
    }.getOrNull()
}
