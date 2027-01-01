package com.apollo.music.data.source

import com.apollo.music.core.model.AudioQualityInfo
import com.apollo.music.core.model.Track
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Lightweight YouTube Music Innertube (WEB_REMIX) search & catalog MusicSource.
 * Plugs directly into Apollo's unified MusicSourceRegistry.
 */
class YouTubeMusicSource(
    private val defaultQuery: String = "lofi chill instrumental",
    private val client: HttpClient = HttpClient(OkHttp)
) : MusicSource {
    override val sourceId: String = "ytmusic_innertube"
    override val displayName: String = "YouTube Music (Innertube)"

    override suspend fun scanTracks(): List<Track> = searchSongs(defaultQuery)

    suspend fun searchSongs(query: String): List<Track> = runCatching {
        val body = """
            {
              "context": {
                "client": {
                  "clientName": "WEB_REMIX",
                  "clientVersion": "1.20260101.01.00",
                  "hl": "en",
                  "gl": "US"
                }
              },
              "query": ${Json.encodeToString(kotlinx.serialization.serializer<String>(), query)},
              "params": "EgWKAQIIAWoKEAMQBBAJEAoQBQ%3D%3D"
            }
        """.trimIndent()

        val resp = client.post("https://music.youtube.com/youtubei/v1/search?prettyPrint=false") {
            contentType(ContentType.Application.Json)
            header("Origin", "https://music.youtube.com")
            header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            setBody(body)
        }
        if (!resp.status.isSuccess()) return@runCatching emptyList()
        parseInnertubeSearchJson(resp.bodyAsText(), sourceId)
    }.getOrDefault(emptyList())

    private val resolvedUrlCache = java.util.concurrent.ConcurrentHashMap<String, String>()

    /**
     * Resolves a direct playable audio stream URL (audio/mp4 or audio/webm) by rotating
     * across anonymous Innertube player clients (ANDROID_VR -> ANDROID_MUSIC -> ANDROID).
     */
    suspend fun resolveStreamUrl(videoId: String): String? {
        resolvedUrlCache[videoId]?.let { return it }
        val clients = listOf(
            Triple(
                "ANDROID_VR",
                "1.65.10",
                "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user) gzip"
            ),
            Triple(
                "ANDROID_MUSIC",
                "8.39.42",
                "com.google.android.apps.youtube.music/8.39.42 (Linux; U; Android 15) gzip"
            ),
            Triple(
                "ANDROID",
                "21.26.364",
                "com.google.android.youtube/21.26.364 (Linux; U; Android 15) gzip"
            )
        )
        for ((clientName, clientVersion, ua) in clients) {
            val found = runCatching {
                val body = """
                    {
                      "videoId": ${Json.encodeToString(kotlinx.serialization.serializer<String>(), videoId)},
                      "context": {
                        "client": {
                          "clientName": "$clientName",
                          "clientVersion": "$clientVersion",
                          "androidSdkVersion": 34,
                          "hl": "en",
                          "gl": "IN"
                        }
                      }
                    }
                """.trimIndent()
                val resp = client.post("https://www.youtube.com/youtubei/v1/player?prettyPrint=false") {
                    contentType(ContentType.Application.Json)
                    header("User-Agent", ua)
                    setBody(body)
                }
                if (!resp.status.isSuccess()) return@runCatching null
                val root = json.parseToJsonElement(resp.bodyAsText()).jsonObject
                val formats = root["streamingData"]?.jsonObject?.get("adaptiveFormats")?.jsonArray
                    ?: return@runCatching null
                val audioFormats = formats.mapNotNull { el ->
                    val obj = el.jsonObject
                    val mime = obj["mimeType"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val url = obj["url"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    if (!mime.startsWith("audio/")) return@mapNotNull null
                    val bitrate = obj["bitrate"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 0
                    Triple(mime, bitrate, url)
                }
                audioFormats.maxByOrNull { (mime, bitrate, _) ->
                    val opusBonus = if (mime.contains("opus", ignoreCase = true) || mime.contains("webm", ignoreCase = true)) 60_000 else 0
                    bitrate + opusBonus
                }?.third
            }.getOrNull()
            if (!found.isNullOrBlank()) {
                resolvedUrlCache[videoId] = found
                return found
            }
        }
        return null
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parseInnertubeSearchJson(rawJson: String, sourceId: String = "ytmusic_innertube"): List<Track> {
            val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() ?: return emptyList()
            val results = mutableListOf<Track>()
            collectRenderers(root, results, sourceId)
            return results.distinctBy { it.id }
        }

        private fun collectRenderers(el: JsonElement, out: MutableList<Track>, sourceId: String) {
            when (el) {
                is JsonObject -> {
                    el["musicResponsiveListItemRenderer"]?.let { renderer ->
                        parseRenderer(renderer.jsonObject, sourceId)?.let { out += it }
                    }
                    for (v in el.values) collectRenderers(v, out, sourceId)
                }
                is JsonArray -> {
                    for (item in el) collectRenderers(item, out, sourceId)
                }
                else -> Unit
            }
        }

        private fun parseRenderer(obj: JsonObject, sourceId: String): Track? {
            val videoId = obj["playlistItemData"]?.jsonObject?.get("videoId")?.jsonPrimitive?.contentOrNull
                ?: return null

            val cols = obj["flexColumns"]?.jsonArray ?: return null
            val title = extractColumnText(cols.getOrNull(0)) ?: return null
            val subtitleRuns = extractColumnRuns(cols.getOrNull(1))
            val artist = subtitleRuns.firstOrNull()?.takeIf { it.isNotBlank() } ?: "YouTube Music"
            val durationMs = subtitleRuns.lastOrNull()?.let { parseDurationMs(it) } ?: 0L

            val thumb = obj["thumbnail"]?.jsonObject
                ?.get("musicThumbnailRenderer")?.jsonObject
                ?.get("thumbnail")?.jsonObject
                ?.get("thumbnails")?.jsonArray
                ?.lastOrNull()?.jsonObject
                ?.get("url")?.jsonPrimitive?.contentOrNull

            return Track(
                id = "$sourceId:$videoId",
                title = title,
                artist = artist,
                album = "YouTube Music",
                durationMs = durationMs,
                uri = "https://music.youtube.com/watch?v=$videoId",
                artworkUri = thumb,
                sourceId = sourceId,
                quality = AudioQualityInfo(
                    codec = "OPUS",
                    bitDepth = 16,
                    sampleRateHz = 48000,
                    bitrateKbps = 160,
                    isLossless = false
                ),
                folderPath = "YouTube Music"
            )
        }

        private fun extractColumnText(el: JsonElement?): String? =
            extractColumnRuns(el).firstOrNull()

        private fun extractColumnRuns(el: JsonElement?): List<String> {
            val runs = el?.jsonObject
                ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
                ?.get("text")?.jsonObject
                ?.get("runs")?.jsonArray ?: return emptyList()
            return runs.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                .filter { it.isNotBlank() && it != " • " && it != " · " }
        }

        private fun parseDurationMs(text: String): Long {
            val parts = text.trim().split(":").mapNotNull { it.toLongOrNull() }
            return when (parts.size) {
                2 -> (parts[0] * 60 + parts[1]) * 1000L
                3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000L
                else -> 0L
            }
        }
    }
}
