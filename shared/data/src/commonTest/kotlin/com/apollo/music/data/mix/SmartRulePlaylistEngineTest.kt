package com.apollo.music.data.mix

import com.apollo.music.core.model.AudioQualityInfo
import com.apollo.music.core.model.Track
import kotlin.test.Test
import kotlin.test.assertEquals

class SmartRulePlaylistEngineTest {
    @Test
    fun filtersTracksByCombinedAudiophileRules() {
        val tracks = listOf(
            Track("1", "HiRes Hit", "Shreya Ghoshal", "A", durationMs = 200_000L, uri = "u1", isLiked = true, quality = AudioQualityInfo("FLAC", 24, 96000, isLossless = true)),
            Track("2", "CD Hit", "Shreya Ghoshal", "A", durationMs = 200_000L, uri = "u2", isLiked = true, quality = AudioQualityInfo("FLAC", 16, 44100, isLossless = true)),
            Track("3", "Lossy", "Other", "B", durationMs = 200_000L, uri = "u3", isLiked = false, quality = AudioQualityInfo("AAC", 16, 44100, 320, isLossless = false))
        )
        val rule = SmartPlaylistRule(name = "96k+ Liked", losslessOnly = true, minSampleRateHz = 96000, likedOnly = true)
        val playlist = SmartRulePlaylistEngine.evaluate(rule, tracks)
        assertEquals(listOf("1"), playlist.trackIds)
        assertEquals("96k+ Liked", playlist.name)
    }
}
