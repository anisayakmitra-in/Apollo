package com.apollo.music.data.updater

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class GitHubReleaseAsset(
    val name: String,
    @SerialName("browser_download_url") val downloadUrl: String,
    val size: Long = 0L
)

@Serializable
data class GitHubReleaseResponse(
    @SerialName("tag_name") val tagName: String,
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<GitHubReleaseAsset> = emptyList()
)

enum class TargetPlatform {
    ANDROID, WEAR_OS, WINDOWS, LINUX
}

sealed interface UpdateCheckResult {
    data object Idle : UpdateCheckResult
    data object Checking : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class UpdateAvailable(
        val currentVersion: String,
        val latestVersion: String,
        val releaseNotes: String,
        val releasePageUrl: String,
        val assetDownloadUrl: String?,
        val assetName: String?
    ) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

/**
 * Native GitHub Releases auto-updater for Apollo.
 * Queries GitHub Releases API, compares semantic versions, and resolves the exact
 * native installer/APK asset for Android, Wear OS, Windows (.msi), or Linux (.deb).
 */
class GitHubReleaseUpdater(
    private val owner: String = "anisayakmitra-in",
    private val repo: String = "Apollo"
) {
    private val httpClient: HttpClient by lazy {
        HttpClient {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }
    }
    suspend fun checkForUpdate(
        currentVersion: String = CURRENT_VERSION,
        platform: TargetPlatform = detectPlatform()
    ): UpdateCheckResult {
        return runCatching {
            val url = "https://api.github.com/repos/$owner/$repo/releases/latest"
            val release: GitHubReleaseResponse = httpClient.get(url) {
                header("Accept", "application/vnd.github+json")
                header("User-Agent", "Apollo-Music-Updater/$currentVersion")
            }.body()

            if (isNewerVersion(currentVersion, release.tagName)) {
                val asset = selectAssetForPlatform(release.assets, platform)
                UpdateCheckResult.UpdateAvailable(
                    currentVersion = currentVersion,
                    latestVersion = release.tagName,
                    releaseNotes = release.body.take(400),
                    releasePageUrl = release.htmlUrl,
                    assetDownloadUrl = asset?.downloadUrl,
                    assetName = asset?.name
                )
            } else {
                UpdateCheckResult.UpToDate(currentVersion)
            }
        }.getOrElse { err ->
            UpdateCheckResult.Error(err.message ?: "Unable to reach GitHub Releases")
        }
    }

    companion object {
        const val CURRENT_VERSION = "v0.0.13"

        fun isNewerVersion(current: String, latest: String): Boolean {
            val curParts = parseSemver(current)
            val latParts = parseSemver(latest)
            for (i in 0 until maxOf(curParts.size, latParts.size)) {
                val c = curParts.getOrElse(i) { 0 }
                val l = latParts.getOrElse(i) { 0 }
                if (l > c) return true
                if (l < c) return false
            }
            return false
        }

        private fun parseSemver(version: String): List<Int> =
            version.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore("-")
                .split(".")
                .mapNotNull { it.toIntOrNull() }

        fun selectAssetForPlatform(
            assets: List<GitHubReleaseAsset>,
            platform: TargetPlatform
        ): GitHubReleaseAsset? = when (platform) {
            TargetPlatform.WEAR_OS -> assets.firstOrNull {
                it.name.contains("wear", ignoreCase = true) && it.name.endsWith(".apk", ignoreCase = true)
            }
            TargetPlatform.ANDROID -> assets.firstOrNull {
                !it.name.contains("wear", ignoreCase = true) && it.name.endsWith(".apk", ignoreCase = true)
            }
            TargetPlatform.WINDOWS -> assets.firstOrNull {
                it.name.endsWith(".msi", ignoreCase = true) || it.name.endsWith(".exe", ignoreCase = true)
            }
            TargetPlatform.LINUX -> assets.firstOrNull {
                it.name.endsWith(".deb", ignoreCase = true) || it.name.endsWith(".AppImage", ignoreCase = true)
            }
        }

        fun detectPlatform(): TargetPlatform {
            val vm = System.getProperty("java.vm.name").orEmpty().lowercase()
            val os = System.getProperty("os.name").orEmpty().lowercase()
            return when {
                vm.contains("dalvik") || vm.contains("art") -> TargetPlatform.ANDROID
                os.contains("win") -> TargetPlatform.WINDOWS
                else -> TargetPlatform.LINUX
            }
        }
    }
}
