package com.apollo.music.data.analytics

import com.apollo.music.core.model.AudioQualityInfo
import com.apollo.music.core.model.Track
import kotlin.test.Test
import kotlin.test.assertEquals

class ListeningAnalyticsEngineTest {
    @Test
    fun computesLosslessRatioAndTopArtistsFromPlayCounts() {
        val tracks = listOf(
            Track("1", "Song A", "Arijit Singh", "Alb", durationMs = 240_000L, uri = "u1", playCount = 10, quality = AudioQualityInfo("FLAC", 24, 96000, isLossless = true)),
            Track("2", "Song B", "Pritam", "Alb", durationMs = 180_000L, uri = "u2", playCount = 2, quality = AudioQualityInfo("AAC", 16, 44100, 320, isLossless = false))
        )
        val report = ListeningAnalyticsEngine.buildReport(tracks)
        assertEquals(12, report.totalPlays)
        assertEquals(46L, report.totalMinutes)
        assertEquals(83, report.losslessPercentage)
        assertEquals("Arijit Singh", report.topArtists.first().first)
    }
}
