package com.apollo.music.data.download

import com.apollo.music.core.model.Track
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.statement.readRawBytes
import io.ktor.http.isSuccess
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface DownloadResult {
    data class Success(val localTrack: Track, val file: File) : DownloadResult
    data class Failure(val reason: String) : DownloadResult
}

/**
 * Downloads online audio streams to local storage for 100% offline playback.
 * Works identically on Android (app-private or Music/Apollo_Downloads) and Windows/Linux Desktop.
 */
class OfflineDownloadManager(
    private val downloadsDir: File = defaultDownloadsDir()
) {
    private val client: HttpClient by lazy { HttpClient(OkHttp) }

    suspend fun downloadTrack(resolvedTrack: Track): DownloadResult = withContext(Dispatchers.IO) {
        if (!resolvedTrack.uri.startsWith("http://") && !resolvedTrack.uri.startsWith("https://")) {
            return@withContext DownloadResult.Failure("Track is already local or has no downloadable stream URL.")
        }
        runCatching {
            if (!downloadsDir.exists()) downloadsDir.mkdirs()
            val safeName = sanitizeFilename("${resolvedTrack.artist} - ${resolvedTrack.title}")
            val ext = when {
                resolvedTrack.uri.contains(".flac", ignoreCase = true) -> "flac"
                resolvedTrack.uri.contains(".mp3", ignoreCase = true) -> "mp3"
                resolvedTrack.uri.contains(".webm", ignoreCase = true) -> "webm"
                else -> "m4a"
            }
            val outFile = File(downloadsDir, "$safeName.$ext")
            val response = client.get(resolvedTrack.uri)
            if (!response.status.isSuccess()) {
                return@withContext DownloadResult.Failure("Download failed (HTTP ${response.status.value})")
            }
            val bytes = response.readRawBytes()
            if (bytes.size < 4096) {
                return@withContext DownloadResult.Failure("Stream returned an empty or invalid audio payload.")
            }
            outFile.writeBytes(bytes)

            val localTrack = resolvedTrack.copy(
                id = "offline:${outFile.name.hashCode()}",
                uri = outFile.toURI().toString(),
                sourceId = "offline_download",
                folderPath = "Downloads",
                dateAddedEpochMs = System.currentTimeMillis()
            )
            DownloadResult.Success(localTrack, outFile)
        }.getOrElse { err ->
            DownloadResult.Failure(err.message ?: "Download failed")
        }
    }

    companion object {
        fun sanitizeFilename(raw: String): String =
            raw.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").trim().take(90).ifBlank { "apollo_track" }

        fun defaultDownloadsDir(): File {
            val home = System.getProperty("user.home").orEmpty()
            return if (home.isNotBlank()) File(home, "Music/Apollo_Downloads") else File("Apollo_Downloads")
        }
    }
}
