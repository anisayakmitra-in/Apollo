package com.apollo.music.data.source

import com.apollo.music.core.model.AudioQualityInfo
import com.apollo.music.core.model.Track
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URI

data class SmbTarget(
    val host: String,
    val shareName: String,
    val subPath: String = ""
)

object SmbUrlParser {
    fun parse(url: String): SmbTarget? {
        val cleaned = url.trim().let { if (it.startsWith("smb://", ignoreCase = true)) it else "smb://$it" }
        val uri = runCatching { URI(cleaned) }.getOrNull() ?: return null
        val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
        val segments = uri.path.orEmpty().trim('/').split('/').filter { it.isNotBlank() }
        if (segments.isEmpty()) return null
        val share = segments.first()
        val sub = segments.drop(1).joinToString("\\")
        return SmbTarget(host = host, shareName = share, subPath = sub)
    }
}

/**
 * Pure-Java SMB2/3 NAS & Windows Share MusicSource using smbj (works on Android, Windows, and Linux).
 */
class SmbMusicSource(
    private val config: SavedSourceConfig
) : MusicSource {
    override val sourceId: String = "smb:${config.id}"
    override val displayName: String = config.name

    private val audioExts = setOf("flac", "mp3", "wav", "ogg", "m4a", "opus", "aiff")

    override suspend fun scanTracks(): List<Track> = withContext(Dispatchers.IO) {
        val target = SmbUrlParser.parse(config.baseUrl) ?: return@withContext emptyList()
        val tracks = mutableListOf<Track>()
        runCatching {
            val client = SMBClient()
            client.connect(target.host).use { conn ->
                val auth = if (config.username.isNotBlank()) {
                    AuthenticationContext(config.username, config.password.toCharArray(), "")
                } else {
                    AuthenticationContext.anonymous()
                }
                conn.authenticate(auth).use { session ->
                    (session.connectShare(target.shareName) as? DiskShare)?.use { share ->
                        for (entry in share.list(target.subPath)) {
                            val name = entry.fileName
                            if (name == "." || name == "..") continue
                            val ext = name.substringAfterLast('.', "").lowercase()
                            if (ext !in audioExts) continue
                            val relPath = if (target.subPath.isBlank()) name else "${target.subPath}/$name"
                            val smbUri = "smb://${target.host}/${target.shareName}/$relPath"
                            val lossless = ext in setOf("flac", "wav", "aiff")
                            tracks += Track(
                                id = "$sourceId:${smbUri.hashCode().toUInt()}",
                                title = name.substringBeforeLast('.'),
                                artist = config.name,
                                album = target.shareName,
                                durationMs = 0L,
                                uri = smbUri,
                                sourceId = sourceId,
                                quality = AudioQualityInfo(
                                    codec = ext.uppercase(),
                                    bitDepth = if (lossless) 24 else 16,
                                    sampleRateHz = 44100,
                                    isLossless = lossless
                                ),
                                folderPath = "${target.host}/${target.shareName}"
                            )
                        }
                    }
                }
            }
            client.close()
        }
        tracks
    }
}
