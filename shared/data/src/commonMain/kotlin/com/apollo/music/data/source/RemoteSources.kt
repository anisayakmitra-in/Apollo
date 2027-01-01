package com.apollo.music.data.source

import com.apollo.music.core.model.AudioQualityInfo
import com.apollo.music.core.model.Track
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.request
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Base64

@Serializable
enum class RemoteSourceType(val displayName: String) {
    SUBSONIC("Subsonic / Navidrome"),
    WEBDAV("WebDAV Cloud / NAS"),
    SMB("SMB2/3 Share / NAS"),
    HTTP_ADDON("Custom HTTP Addon"),
    JIOSAAVN("JioSaavn (320k AAC)"),
    YOUTUBE_MUSIC("YouTube Music")
}

@Serializable
data class SavedSourceConfig(
    val id: String,
    val name: String,
    val type: RemoteSourceType,
    val baseUrl: String,
    val username: String = "",
    val password: String = "",
    val enabled: Boolean = true,
    val priorityOrder: Int = 0
)

object RemoteSourceFactory {
    fun create(config: SavedSourceConfig): MusicSource = when (config.type) {
        RemoteSourceType.SUBSONIC -> SubsonicMusicSource(config)
        RemoteSourceType.WEBDAV -> WebDavMusicSource(config)
        RemoteSourceType.SMB -> SmbMusicSource(config)
        RemoteSourceType.HTTP_ADDON -> HttpStreamAddonSource(config)
        RemoteSourceType.JIOSAAVN -> JioSaavnMusicSource(config)
        RemoteSourceType.YOUTUBE_MUSIC -> YouTubeMusicSource()
    }
}

private fun sharedHttpClient(): HttpClient = HttpClient(OkHttp) {
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }
}

@Serializable
private data class SubsonicEnvelope(
    val `subsonic-response`: SubsonicBody? = null
)

@Serializable
private data class SubsonicBody(
    val status: String = "",
    val albumList2: SubsonicAlbumList? = null,
    val album: SubsonicAlbumDetail? = null
)

@Serializable
private data class SubsonicAlbumList(
    val album: List<SubsonicAlbumSummary> = emptyList()
)

@Serializable
private data class SubsonicAlbumSummary(
    val id: String = "",
    val name: String = ""
)

@Serializable
private data class SubsonicAlbumDetail(
    val id: String = "",
    val name: String = "",
    val song: List<SubsonicSong> = emptyList()
)

@Serializable
private data class SubsonicSong(
    val id: String = "",
    val title: String = "Unknown Title",
    val artist: String = "Unknown Artist",
    val album: String = "Unknown Album",
    val duration: Long = 0L,
    val track: Int = 0,
    val year: Int = 0,
    val suffix: String = "mp3",
    val bitRate: Int = 0,
    val bitDepth: Int = 16,
    val samplingRate: Int = 44100,
    val coverArt: String? = null
)

/**
 * OpenSubsonic / Navidrome / Jellyfin-Subsonic compatible MusicSource.
 */
class SubsonicMusicSource(
    private val config: SavedSourceConfig,
    private val client: HttpClient = sharedHttpClient()
) : MusicSource {
    override val sourceId: String = "subsonic:${config.id}"
    override val displayName: String = config.name

    private val base = config.baseUrl.trimEnd('/')

    override suspend fun scanTracks(): List<Track> = runCatching {
        val albumsResp = client.get("$base/rest/getAlbumList2.view") {
            applySubsonicParams()
            parameter("type", "newest")
            parameter("size", "40")
        }
        if (!albumsResp.status.isSuccess()) return@runCatching emptyList()
        val albums = albumsResp.body<SubsonicEnvelope>()
            .`subsonic-response`?.albumList2?.album.orEmpty()

        val result = mutableListOf<Track>()
        for (album in albums) {
            val detailResp = client.get("$base/rest/getAlbum.view") {
                applySubsonicParams()
                parameter("id", album.id)
            }
            if (!detailResp.status.isSuccess()) continue
            val songs = detailResp.body<SubsonicEnvelope>()
                .`subsonic-response`?.album?.song.orEmpty()
            for (s in songs) {
                val codec = s.suffix.uppercase().ifBlank { "AUDIO" }
                val lossless = codec in setOf("FLAC", "WAV", "ALAC", "AIFF")
                result += Track(
                    id = "$sourceId:${s.id}",
                    title = s.title,
                    artist = s.artist,
                    album = s.album,
                    durationMs = s.duration * 1000L,
                    uri = buildStreamUrl(base, config.username, config.password, s.id),
                    artworkUri = s.coverArt?.let { buildCoverArtUrl(base, config.username, config.password, it) },
                    sourceId = sourceId,
                    quality = AudioQualityInfo(
                        codec = codec,
                        bitDepth = s.bitDepth.takeIf { it > 0 } ?: if (lossless) 24 else 16,
                        sampleRateHz = s.samplingRate.takeIf { it > 0 } ?: 44100,
                        bitrateKbps = s.bitRate,
                        isLossless = lossless
                    ),
                    trackNumber = s.track,
                    year = s.year,
                    folderPath = config.name
                )
            }
        }
        result
    }.getOrDefault(emptyList())

    private fun io.ktor.client.request.HttpRequestBuilder.applySubsonicParams() {
        parameter("u", config.username)
        parameter("p", config.password)
        parameter("v", "1.16.1")
        parameter("c", "Apollo")
        parameter("f", "json")
    }

    companion object {
        fun buildStreamUrl(baseUrl: String, user: String, pass: String, songId: String): String {
            val clean = baseUrl.trimEnd('/')
            val u = URLEncoder.encode(user, "UTF-8")
            val p = URLEncoder.encode(pass, "UTF-8")
            val id = URLEncoder.encode(songId, "UTF-8")
            return "$clean/rest/stream.view?id=$id&u=$u&p=$p&v=1.16.1&c=Apollo"
        }

        fun buildCoverArtUrl(baseUrl: String, user: String, pass: String, coverId: String): String {
            val clean = baseUrl.trimEnd('/')
            val u = URLEncoder.encode(user, "UTF-8")
            val p = URLEncoder.encode(pass, "UTF-8")
            val id = URLEncoder.encode(coverId, "UTF-8")
            return "$clean/rest/getCoverArt.view?id=$id&u=$u&p=$p&v=1.16.1&c=Apollo&size=600"
        }
    }
}

/**
 * WebDAV cloud/NAS MusicSource using PROPFIND (Depth: 1) with optional HTTP Basic Auth.
 */
class WebDavMusicSource(
    private val config: SavedSourceConfig,
    private val client: HttpClient = sharedHttpClient()
) : MusicSource {
    override val sourceId: String = "webdav:${config.id}"
    override val displayName: String = config.name

    override suspend fun scanTracks(): List<Track> = runCatching {
        val response = client.request(config.baseUrl) {
            method = HttpMethod("PROPFIND")
            header("Depth", "1")
            if (config.username.isNotBlank()) {
                val creds = Base64.getEncoder().encodeToString("${config.username}:${config.password}".toByteArray())
                header(HttpHeaders.Authorization, "Basic $creds")
            }
        }
        if (!response.status.isSuccess() && response.status.value != 207) return@runCatching emptyList()
        parsePropfindTracks(
            xml = response.bodyAsText(),
            baseUrl = config.baseUrl,
            sourceId = sourceId,
            sourceName = config.name
        )
    }.getOrDefault(emptyList())

    companion object {
        private val hrefRegex = Regex("""<[^:>]*:?href[^>]*>([^<]+)</[^:>]*:?href>""", RegexOption.IGNORE_CASE)
        private val audioExts = setOf("flac", "mp3", "wav", "ogg", "m4a", "opus", "aiff")

        fun parsePropfindTracks(
            xml: String,
            baseUrl: String,
            sourceId: String,
            sourceName: String
        ): List<Track> {
            val baseUri = runCatching { URI(baseUrl) }.getOrNull() ?: return emptyList()
            return hrefRegex.findAll(xml).mapNotNull { match ->
                val rawHref = match.groupValues[1].trim()
                val resolved = runCatching { baseUri.resolve(rawHref).toString() }.getOrNull() ?: return@mapNotNull null
                val decodedName = runCatching {
                    URLDecoder.decode(resolved.substringAfterLast('/'), "UTF-8")
                }.getOrDefault(resolved.substringAfterLast('/'))
                val ext = decodedName.substringAfterLast('.', "").lowercase()
                if (ext !in audioExts) return@mapNotNull null
                val title = decodedName.substringBeforeLast('.')
                val isLossless = ext in setOf("flac", "wav", "aiff")
                Track(
                    id = "$sourceId:${resolved.hashCode().toUInt()}",
                    title = title.ifBlank { "Untitled Track" },
                    artist = sourceName,
                    album = "WebDAV",
                    durationMs = 0L,
                    uri = resolved,
                    sourceId = sourceId,
                    quality = AudioQualityInfo(
                        codec = ext.uppercase(),
                        bitDepth = if (isLossless) 24 else 16,
                        sampleRateHz = 44100,
                        isLossless = isLossless
                    ),
                    folderPath = sourceName
                )
            }.toList()
        }
    }
}

@Serializable
data class RemoteAddonTrack(
    val id: String,
    val title: String,
    val artist: String = "Unknown Artist",
    val album: String = "Single",
    val durationMs: Long = 0L,
    val streamUrl: String,
    val artworkUrl: String? = null,
    val codec: String = "FLAC",
    val bitDepth: Int = 24,
    val sampleRateHz: Int = 44100,
    val bitrateKbps: Int = 0,
    val isLossless: Boolean = true
)

/**
 * Pluggable HTTP JSON Addon source (Obsidian/BitChord style) accepting a JSON array of [RemoteAddonTrack].
 */
class HttpStreamAddonSource(
    private val config: SavedSourceConfig,
    private val client: HttpClient = sharedHttpClient()
) : MusicSource {
    override val sourceId: String = "addon:${config.id}"
    override val displayName: String = config.name

    override suspend fun scanTracks(): List<Track> = runCatching {
        val response = client.get(config.baseUrl) {
            if (config.password.isNotBlank()) {
                header(HttpHeaders.Authorization, "Bearer ${config.password}")
            }
        }
        if (!response.status.isSuccess()) return@runCatching emptyList()
        parseAddonJson(response.bodyAsText(), sourceId, config.name)
    }.getOrDefault(emptyList())

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parseAddonJson(rawJson: String, sourceId: String, sourceName: String): List<Track> {
            val items = runCatching { json.decodeFromString<List<RemoteAddonTrack>>(rawJson) }
                .getOrDefault(emptyList())
            return items.map { item ->
                Track(
                    id = "$sourceId:${item.id}",
                    title = item.title,
                    artist = item.artist,
                    album = item.album,
                    durationMs = item.durationMs,
                    uri = item.streamUrl,
                    artworkUri = item.artworkUrl,
                    sourceId = sourceId,
                    quality = AudioQualityInfo(
                        codec = item.codec,
                        bitDepth = item.bitDepth,
                        sampleRateHz = item.sampleRateHz,
                        bitrateKbps = item.bitrateKbps,
                        isLossless = item.isLossless
                    ),
                    folderPath = sourceName
                )
            }
        }
    }
}
