package com.apollo.music.data.updater

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GitHubReleaseUpdaterTest {
    @Test
    fun detectsNewerSemanticVersions() {
        assertTrue(GitHubReleaseUpdater.isNewerVersion("v0.0.8", "v0.0.9"))
        assertTrue(GitHubReleaseUpdater.isNewerVersion("0.0.8", "v0.1.0"))
        assertTrue(GitHubReleaseUpdater.isNewerVersion("v0.0.8", "v1.0.0"))
        assertFalse(GitHubReleaseUpdater.isNewerVersion("v0.0.8", "v0.0.8"))
        assertFalse(GitHubReleaseUpdater.isNewerVersion("v0.1.0", "v0.0.9"))
    }

    @Test
    fun selectsExactAssetPerPlatform() {
        val assets = listOf(
            GitHubReleaseAsset("apollo-android-v0.0.9.apk", "https://example.com/android.apk"),
            GitHubReleaseAsset("apollo-wear-v0.0.9.apk", "https://example.com/wear.apk"),
            GitHubReleaseAsset("apollo-linux-v0.0.9.deb", "https://example.com/linux.deb"),
            GitHubReleaseAsset("apollo-windows-v0.0.9.msi", "https://example.com/windows.msi")
        )
        assertEquals("apollo-android-v0.0.9.apk", GitHubReleaseUpdater.selectAssetForPlatform(assets, TargetPlatform.ANDROID)?.name)
        assertEquals("apollo-wear-v0.0.9.apk", GitHubReleaseUpdater.selectAssetForPlatform(assets, TargetPlatform.WEAR_OS)?.name)
        assertEquals("apollo-linux-v0.0.9.deb", GitHubReleaseUpdater.selectAssetForPlatform(assets, TargetPlatform.LINUX)?.name)
        assertEquals("apollo-windows-v0.0.9.msi", GitHubReleaseUpdater.selectAssetForPlatform(assets, TargetPlatform.WINDOWS)?.name)
    }
}
