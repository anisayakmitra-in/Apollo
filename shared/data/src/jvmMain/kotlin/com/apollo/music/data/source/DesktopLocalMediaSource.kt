package com.apollo.music.data.source

import com.apollo.music.core.model.AudioQualityInfo
import com.apollo.music.core.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.logging.Level
import java.util.logging.Logger
import kotlin.io.path.extension
import kotlin.io.path.isRegularFile

/**
 * Native Windows & Linux recursive folder scanner with JAudioTagger metadata,
 * bit-depth/sample-rate detection, embedded lyrics extraction, and artwork caching.
 */
class DesktopLocalMediaSource(
    private val foldersProvider: () -> List<File> = { defaultMusicFolders() },
    private val artworkCacheDir: File = File(System.getProperty("java.io.tmpdir"), "apollo_artwork")
) : MusicSource {
    override val sourceId: String = "local_desktop"
    override val displayName: String = "Local Folders"

    init {
        Logger.getLogger("org.jaudiotagger").level = Level.OFF
        artworkCacheDir.mkdirs()
    }

    override suspend fun scanTracks(): List<Track> = withContext(Dispatchers.IO) {
        val supported = setOf("flac", "mp3", "wav", "ogg", "m4a", "opus", "aiff")
        val tracks = mutableListOf<Track>()

        for (root in foldersProvider()) {
            if (!root.exists() || !root.isDirectory) continue
            runCatching {
                Files.walk(root.toPath()).use { stream ->
                    stream.filter { it.isRegularFile() && it.extension.lowercase() in supported }
                        .forEach { path ->
                            parseTrack(path)?.let { tracks += it }
                        }
                }
            }
        }
        tracks.sortedBy { it.title.lowercase() }
    }

    override suspend fun extractEmbeddedLyrics(track: Track): String? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(java.net.URI(track.uri))
            if (!file.exists()) return@withContext null
            val audioFile = AudioFileIO.read(file)
            audioFile.tag?.getFirst(FieldKey.LYRICS)?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun parseTrack(path: Path): Track? = runCatching {
        val file = path.toFile()
        val ext = path.extension.lowercase()
        val isLossless = ext in setOf("flac", "wav", "aiff")
        val id = "desktop:${file.absolutePath.hashCode().toUInt()}"

        var title = file.nameWithoutExtension
        var artist = "Unknown Artist"
        var album = file.parentFile?.name ?: "Unknown Album"
        var durationMs = 0L
        var trackNum = 0
        var year = 0
        var sampleRate = 44100
        var bitDepth = if (isLossless) 24 else 16
        var bitrateKbps = 0
        var artworkUri: String? = null

        runCatching {
            val audioFile = AudioFileIO.read(file)
            val header = audioFile.audioHeader
            durationMs = header.trackLength * 1000L
            sampleRate = header.sampleRateAsNumber.takeIf { it > 0 } ?: 44100
            bitDepth = header.bitsPerSample.takeIf { it > 0 } ?: bitDepth
            bitrateKbps = header.bitRateAsNumber.toInt().coerceAtLeast(0)

            val tag = audioFile.tag
            if (tag != null) {
                tag.getFirst(FieldKey.TITLE).takeIf { it.isNotBlank() }?.let { title = it }
                tag.getFirst(FieldKey.ARTIST).takeIf { it.isNotBlank() }?.let { artist = it }
                tag.getFirst(FieldKey.ALBUM).takeIf { it.isNotBlank() }?.let { album = it }
                trackNum = tag.getFirst(FieldKey.TRACK).substringBefore("/").toIntOrNull() ?: 0
                year = tag.getFirst(FieldKey.YEAR).take(4).toIntOrNull() ?: 0

                tag.firstArtwork?.binaryData?.let { bytes ->
                    val artFile = File(artworkCacheDir, "${album.hashCode().toUInt()}.jpg")
                    if (!artFile.exists()) artFile.writeBytes(bytes)
                    artworkUri = artFile.toURI().toString()
                }
            }
        }

        Track(
            id = id,
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            uri = file.toURI().toString(),
            artworkUri = artworkUri,
            sourceId = sourceId,
            quality = AudioQualityInfo(
                codec = ext.uppercase(),
                bitDepth = bitDepth,
                sampleRateHz = sampleRate,
                bitrateKbps = bitrateKbps,
                isLossless = isLossless
            ),
            trackNumber = trackNum,
            year = year,
            folderPath = file.parentFile?.absolutePath.orEmpty(),
            dateAddedEpochMs = file.lastModified()
        )
    }.getOrNull()

    companion object {
        fun defaultMusicFolders(): List<File> {
            val home = System.getProperty("user.home").orEmpty()
            return listOf(File(home, "Music"), File(home, "Downloads")).filter { it.exists() }
        }
    }
}
