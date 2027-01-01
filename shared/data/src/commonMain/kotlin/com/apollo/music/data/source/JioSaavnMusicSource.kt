package com.apollo.music.data.source

import com.apollo.music.core.model.AudioQualityInfo
import com.apollo.music.core.model.Track
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * JioSaavn 320 kbps AAC MusicSource with direct encrypted_media_url stream decryption
 * so Media3 / ExoPlayer plays songs immediately without any external webview.
 */
class JioSaavnMusicSource(
    private val config: SavedSourceConfig = SavedSourceConfig(
        id = "jiosaavn_default",
        type = RemoteSourceType.JIOSAAVN,
        name = "JioSaavn",
        baseUrl = "https://www.jiosaavn.com/api.php",
        enabled = true
    ),
    private val client: HttpClient = HttpClient(OkHttp)
) : MusicSource {
    override val sourceId: String = "jiosaavn:${config.id}"
    override val displayName: String = config.name.ifBlank { "JioSaavn" }

    override suspend fun scanTracks(): List<Track> = searchSongs("trending hindi top hits")

    suspend fun searchSongs(query: String, limit: Int = 20): List<Track> = runCatching {
        val resp = client.get("https://www.jiosaavn.com/api.php") {
            headers.append("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
            headers.append("Accept", "application/json")
            headers.append("X-Forwarded-For", "49.36.0.1")
            parameter("__call", "search.getResults")
            parameter("_format", "json")
            parameter("_marker", "0")
            parameter("api_version", "4")
            parameter("ctx", "web6dot0")
            parameter("cc", "in")
            parameter("q", query)
            parameter("n", limit.toString())
        }
        if (!resp.status.isSuccess()) return@runCatching emptyList()
        parseSearchJson(resp.bodyAsText(), sourceId)
    }.getOrDefault(emptyList())

    /**
     * Resolves a direct playable 320 kbps AAC audio stream URL for a JioSaavn song ID
     * when the search result did not already include encrypted_media_url.
     */
    suspend fun resolveStreamUrl(songId: String): String? = runCatching {
        val resp = client.get("https://www.jiosaavn.com/api.php") {
            headers.append("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
            headers.append("Accept", "application/json")
            headers.append("X-Forwarded-For", "49.36.0.1")
            parameter("__call", "song.getDetails")
            parameter("_format", "json")
            parameter("_marker", "0")
            parameter("cc", "in")
            parameter("pids", songId)
        }
        if (!resp.status.isSuccess()) return@runCatching null
        val root = json.parseToJsonElement(resp.bodyAsText()).jsonObject
        val songObj = root[songId]?.jsonObject
            ?: root["songs"]?.jsonArray?.firstOrNull()?.jsonObject
            ?: return@runCatching null
        val enc = songObj["encrypted_media_url"]?.jsonPrimitive?.contentOrNull
            ?: songObj["more_info"]?.jsonObject?.get("encrypted_media_url")?.jsonPrimitive?.contentOrNull
            ?: return@runCatching null
        val has320 = songObj["320kbps"]?.jsonPrimitive?.contentOrNull == "true" ||
            songObj["more_info"]?.jsonObject?.get("320kbps")?.jsonPrimitive?.contentOrNull == "true"
        decryptMediaUrl(enc, prefer320 = has320)
    }.getOrNull()

    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        private val desKeyBytes = "38346591".toByteArray(Charsets.UTF_8)

        fun decryptMediaUrl(encryptedBase64: String, prefer320: Boolean = true): String? = runCatching {
            val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(desKeyBytes, "DES"))
            val decoded = Base64.getDecoder().decode(encryptedBase64.trim())
            var url = String(cipher.doFinal(decoded), Charsets.UTF_8).trim()
            if (url.startsWith("http://")) url = "https://" + url.removePrefix("http://")
            if (prefer320) {
                url = url.replace("_96.mp4", "_320.mp4").replace("_160.mp4", "_320.mp4")
            } else {
                url = url.replace("_96.mp4", "_160.mp4")
            }
            url
        }.getOrNull()

        private fun cleanHtml(raw: String): String = raw
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&#039;", "'")
            .replace("&apos;", "'")
            .trim()

        fun parseSearchJson(rawJson: String, sourceId: String = "jiosaavn:default"): List<Track> {
            val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return emptyList()
            val results = root["results"]?.jsonArray ?: return emptyList()
            return results.mapNotNull { el ->
                val obj = el.jsonObject
                val more = obj["more_info"]?.jsonObject
                val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val title = cleanHtml(
                    obj["title"]?.jsonPrimitive?.contentOrNull
                        ?: obj["song"]?.jsonPrimitive?.contentOrNull
                        ?: return@mapNotNull null
                )
                val artist = cleanHtml(
                    more?.get("artistMap")?.jsonObject?.get("primary_artists")?.jsonArray
                        ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull }
                        ?.take(2)?.joinToString(", ")?.takeIf { it.isNotBlank() }
                        ?: obj["primary_artists"]?.jsonPrimitive?.contentOrNull
                        ?: obj["singers"]?.jsonPrimitive?.contentOrNull
                        ?: obj["subtitle"]?.jsonPrimitive?.contentOrNull
                        ?: "JioSaavn"
                )
                val album = cleanHtml(
                    more?.get("album")?.jsonPrimitive?.contentOrNull
                        ?: obj["album"]?.jsonPrimitive?.contentOrNull
                        ?: "Single"
                )
                val durSec = more?.get("duration")?.jsonPrimitive?.contentOrNull?.toLongOrNull()
                    ?: obj["duration"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
                    ?: 0L
                val image = obj["image"]?.jsonPrimitive?.contentOrNull
                    ?.replace("150x150", "500x500")
                    ?.replace("50x50", "500x500")

                val encUrl = more?.get("encrypted_media_url")?.jsonPrimitive?.contentOrNull
                    ?: obj["encrypted_media_url"]?.jsonPrimitive?.contentOrNull
                val has320 = more?.get("320kbps")?.jsonPrimitive?.contentOrNull == "true" ||
                    obj["320kbps"]?.jsonPrimitive?.contentOrNull == "true"
                val streamUrl = encUrl?.let { decryptMediaUrl(it, prefer320 = has320) }
                    ?: obj["perma_url"]?.jsonPrimitive?.contentOrNull
                    ?: "jiosaavn://song/$id"

                Track(
                    id = "$sourceId:$id",
                    title = title,
                    artist = artist,
                    album = album,
                    durationMs = durSec * 1000L,
                    uri = streamUrl,
                    artworkUri = image,
                    sourceId = sourceId,
                    quality = AudioQualityInfo(
                        codec = "AAC",
                        bitDepth = 16,
                        sampleRateHz = 44100,
                        bitrateKbps = if (has320) 320 else 160,
                        isLossless = false
                    ),
                    folderPath = "Online · JioSaavn"
                )
            }
        }
    }
}
