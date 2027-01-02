package com.apollo.music.data.analytics

import com.apollo.music.core.model.Track

data class ListeningDnaReport(
    val totalMinutes: Long,
    val totalPlays: Int,
    val losslessPercentage: Int,
    val topArtists: List<Pair<String, Int>>,
    val topTracks: List<Track>,
    val dominantFormat: String
)

/**
 * Computes Listening DNA & Audiophile Capsule telemetry from the user's track history.
 */
object ListeningAnalyticsEngine {
    fun buildReport(tracks: List<Track>): ListeningDnaReport {
        val played = tracks.filter { it.playCount > 0 }
        val totalPlays = played.sumOf { it.playCount }
        val totalMinutes = played.sumOf { (it.durationMs * it.playCount) / 60_000L }

        val losslessPlays = played.filter { it.quality.isLossless }.sumOf { it.playCount }
        val losslessPct = if (totalPlays > 0) ((losslessPlays * 100.0) / totalPlays).toInt().coerceIn(0, 100) else 0

        val artistCounts = linkedMapOf<String, Int>()
        val formatCounts = linkedMapOf<String, Int>()
        for (t in played) {
            val artist = t.artist.ifBlank { "Unknown Artist" }
            artistCounts[artist] = (artistCounts[artist] ?: 0) + t.playCount
            val fmt = t.quality.codec.uppercase().ifBlank { "PCM" }
            formatCounts[fmt] = (formatCounts[fmt] ?: 0) + t.playCount
        }

        val topArtists = artistCounts.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { it.key to it.value }

        val topTracks = played
            .sortedByDescending { it.playCount }
            .take(5)

        val dominantFormat = formatCounts.entries
            .maxByOrNull { it.value }
            ?.key ?: "FLAC"

        return ListeningDnaReport(
            totalMinutes = totalMinutes,
            totalPlays = totalPlays,
            losslessPercentage = losslessPct,
            topArtists = topArtists,
            topTracks = topTracks,
            dominantFormat = dominantFormat
        )
    }
}
