package com.apollo.music.data.mix

import com.apollo.music.core.model.AudioQualityInfo
import com.apollo.music.core.model.Track
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SmartMixEngineTest {

    @Test
    fun buildsSmartMixesForLosslessLikedAndMostPlayed() {
        val tracks = listOf(
            Track(
                id = "1", title = "Sunburst", artist = "A", album = "Al", durationMs = 180_000,
                uri = "file:///1.flac", isLiked = true, playCount = 12, dateAddedEpochMs = 1000,
                quality = AudioQualityInfo(codec = "FLAC", bitDepth = 24, sampleRateHz = 96000, isLossless = true)
            ),
            Track(
                id = "2", title = "Wax Wings", artist = "B", album = "Al2", durationMs = 200_000,
                uri = "file:///2.mp3", isLiked = false, playCount = 0, dateAddedEpochMs = 2000,
                quality = AudioQualityInfo(codec = "MP3", bitrateKbps = 320, isLossless = false)
            )
        )

        val mixes = SmartMixEngine.buildMixes(tracks)
        val byId = mixes.associateBy { it.id }

        assertEquals(listOf("1"), byId[SmartMixEngine.MIX_LIKED_ROTATION]?.trackIds)
        assertEquals(listOf("1"), byId[SmartMixEngine.MIX_LOSSLESS_PICKS]?.trackIds)
        assertEquals(listOf("1"), byId[SmartMixEngine.MIX_MOST_PLAYED]?.trackIds)
        assertEquals(listOf("2"), byId[SmartMixEngine.MIX_FORGOTTEN_GEMS]?.trackIds)
        assertEquals(listOf("2", "1"), byId[SmartMixEngine.MIX_RECENTLY_ADDED]?.trackIds)
        assertTrue(mixes.all { it.isSmartMix })
    }
}
