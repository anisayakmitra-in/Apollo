package com.apollo.music.data.source

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.apollo.music.core.model.AudioQualityInfo
import com.apollo.music.core.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Native Android MediaStore local library scanner supporting FLAC, MP3, M4A, ALAC, OGG, Opus, and WAV.
 */
class AndroidLocalMediaSource(
    private val context: Context
) : MusicSource {
    override val sourceId: String = "local_android"
    override val displayName: String = "Device Storage"

    override suspend fun scanTracks(): List<Track> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<Track>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.YEAR)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.BITRATE)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 5000"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        runCatching {
            context.contentResolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    val albumId = cursor.getLong(albumIdCol)
                    val artworkUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId
                    ).toString()

                    val mime = cursor.getString(mimeCol).orEmpty()
                    val codec = codecFromMime(mime)
                    val isLossless = codec in setOf("FLAC", "WAV", "ALAC", "AIFF")
                    val bitrateKbps = if (bitrateCol >= 0) cursor.getInt(bitrateCol) / 1000 else 0
                    val folder = if (relPathCol >= 0) cursor.getString(relPathCol).orEmpty().trimEnd('/') else "Music"

                    tracks += Track(
                        id = "android:$id",
                        title = cursor.getString(titleCol).orEmpty().ifBlank { "Unknown Title" },
                        artist = cursor.getString(artistCol).orEmpty().ifBlank { "Unknown Artist" },
                        album = cursor.getString(albumCol).orEmpty().ifBlank { "Unknown Album" },
                        durationMs = cursor.getLong(durationCol),
                        uri = contentUri.toString(),
                        artworkUri = artworkUri,
                        sourceId = sourceId,
                        quality = AudioQualityInfo(
                            codec = codec,
                            bitDepth = if (isLossless) 24 else 16,
                            sampleRateHz = 44100,
                            bitrateKbps = bitrateKbps,
                            isLossless = isLossless
                        ),
                        trackNumber = cursor.getInt(trackCol) % 1000,
                        year = cursor.getInt(yearCol),
                        folderPath = folder,
                        dateAddedEpochMs = cursor.getLong(dateCol) * 1000L
                    )
                }
            }
        }
        tracks
    }

    private fun codecFromMime(mime: String): String = when {
        mime.contains("flac", ignoreCase = true) -> "FLAC"
        mime.contains("wav", ignoreCase = true) -> "WAV"
        mime.contains("opus", ignoreCase = true) -> "OPUS"
        mime.contains("ogg", ignoreCase = true) -> "OGG"
        mime.contains("mp4", ignoreCase = true) || mime.contains("aac", ignoreCase = true) -> "AAC"
        mime.contains("mpeg", ignoreCase = true) -> "MP3"
        else -> "AUDIO"
    }
}
