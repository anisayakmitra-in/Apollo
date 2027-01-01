package com.apollo.music.data.source

import com.apollo.music.core.model.AudioQualityInfo
import com.apollo.music.core.model.Track
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SourceResolverTest {

    @Test
    fun upgradesToHigherPriorityLosslessWithinTolerance() {
        val ytTarget = Track(
            id = "yt:1", title = "Golden Lyre", artist = "Solaris", album = "Sun",
            durationMs = 200_000L, uri = "https://yt/1", sourceId = "ytmusic_innertube",
            quality = AudioQualityInfo("OPUS", bitrateKbps = 160, isLossless = false)
        )
        val flacUpgrade = Track(
            id = "smb:1", title = "Golden Lyre (Remastered)", artist = "Solaris", album = "Sun",
            durationMs = 203_000L, uri = "smb://nas/music/lyre.flac", sourceId = "smb:nas",
            quality = AudioQualityInfo("FLAC", bitDepth = 24, sampleRateHz = 96000, isLossless = true)
        )
        val wrongRemix = Track(
            id = "addon:1", title = "Golden Lyre", artist = "Solaris", album = "Remix",
            durationMs = 245_000L, uri = "https://addon/remix.flac", sourceId = "addon:1",
            quality = AudioQualityInfo("FLAC", bitDepth = 24, sampleRateHz = 96000, isLossless = true)
        )

        val matched = SourceResolver.matchBestCandidate(
            target = ytTarget,
            candidates = listOf(wrongRemix, flacUpgrade, ytTarget),
            sourcePriorities = mapOf("addon:1" to 0, "smb:nas" to 1, "ytmusic_innertube" to 2),
            config = TrackMatchConfig(lengthToleranceMs = 5_000L)
        )

        assertNotNull(matched)
        assertEquals("smb:1", matched.id)
    }

    @Test
    fun rejectsCandidateOutsideLengthTolerance() {
        val target = Track(
            id = "yt:2", title = "Nocturne", artist = "Nyx", album = "Night",
            durationMs = 180_000L, uri = "https://yt/2", sourceId = "ytmusic_innertube"
        )
        val tooLong = Track(
            id = "smb:2", title = "Nocturne", artist = "Nyx", album = "Extended",
            durationMs = 195_000L, uri = "smb://nas/nocturne.flac", sourceId = "smb:nas",
            quality = AudioQualityInfo("FLAC", isLossless = true)
        )

        val matched = SourceResolver.matchBestCandidate(
            target = target,
            candidates = listOf(tooLong),
            sourcePriorities = mapOf("smb:nas" to 0),
            config = TrackMatchConfig(lengthToleranceMs = 5_000L)
        )
        assertNull(matched)
    }

    @Test
    fun parsesSmbShareUrlsCleanly() {
        val parsed = SmbUrlParser.parse("smb://192.168.1.50/Music/Lossless/FLAC")
        assertNotNull(parsed)
        assertEquals("192.168.1.50", parsed.host)
        assertEquals("Music", parsed.shareName)
        assertEquals("Lossless\\FLAC", parsed.subPath)
    }
}
