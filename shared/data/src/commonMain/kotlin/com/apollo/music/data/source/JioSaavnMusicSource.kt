package com.apollo.music.data.source

import com.apollo.music.core.model.AudioQualityInfo
import com.apollo.music.core.model.Track
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Opt-in JioSaavn 320 kbps AAC MusicSource (disabled by default, toggled in Sources screen).
 */
class JioSaavnMusicSource(
    private val config: SavedSourceConfig,
    private val client: HttpClient = HttpClient(OkHttp)
) : MusicSource {
    override val sourceId: String = "jiosaavn:${config.id}"
    override val displayName: String = config.name.ifBlank { "JioSaavn" }

    override suspend fun scanTracks(): List<Track> = searchSongs("trending hindi")

    suspend fun searchSongs(query: String): List<Track> = runCatching {
        val resp = client.get("https://www.jiosaavn.com/api.php") {
            parameter("__call", "search.getResults")
            parameter("_format", "json")
            parameter("_marker", "0")
            parameter("cc", "in")
            parameter("includeMetaTags", "1")
            parameter("q", query)
            parameter("n", "20")
        }
        if (!resp.status.isSuccess()) return@runCatching emptyList()
        parseSearchJson(resp.bodyAsText(), sourceId)
    }.getOrDefault(emptyList())

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parseSearchJson(rawJson: String, sourceId: String = "jiosaavn:default"): List<Track> {
            val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return emptyList()
            val results = root["results"]?.jsonArray ?: return emptyList()
            return results.mapNotNull { el ->
                val obj = el.jsonObject
                val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val title = obj["song"]?.jsonPrimitive?.contentOrNull
                    ?: obj["title"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val artist = obj["primary_artists"]?.jsonPrimitive?.contentOrNull
                    ?: obj["singers"]?.jsonPrimitive?.contentOrNull ?: "JioSaavn"
                val album = obj["album"]?.jsonPrimitive?.contentOrNull ?: "Single"
                val durSec = obj["duration"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L
                val image = obj["image"]?.jsonPrimitive?.contentOrNull?.replace("150x150", "500x500")
                val url = obj["perma_url"]?.jsonPrimitive?.contentOrNull ?: "https://www.jiosaavn.com/song/$id"

                Track(
                    id = "$sourceId:$id",
                    title = title,
                    artist = artist,
                    album = album,
                    durationMs = durSec * 1000L,
                    uri = url,
                    artworkUri = image,
                    sourceId = sourceId,
                    quality = AudioQualityInfo(
                        codec = "AAC",
                        bitDepth = 16,
                        sampleRateHz = 44100,
                        bitrateKbps = 320,
                        isLossless = false
                    ),
                    folderPath = "JioSaavn"
                )
            }
        }
    }
}
