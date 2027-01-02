package com.apollo.music.data.mix

import com.apollo.music.core.model.Playlist
import com.apollo.music.core.model.Track
import kotlinx.serialization.Serializable

@Serializable
data class SmartPlaylistRule(
    val id: String = "custom_${kotlin.random.Random.nextInt(1000, 9999)}",
    val name: String,
    val losslessOnly: Boolean = false,
    val minSampleRateHz: Int = 0,
    val likedOnly: Boolean = false,
    val artistContains: String = "",
    val unplayedOnly: Boolean = false
)

/**
 * Evaluates user-defined audiophile smart playlist rules into live Playable Playlists.
 */
object SmartRulePlaylistEngine {
    fun evaluate(rule: SmartPlaylistRule, tracks: List<Track>): Playlist {
        val artistNeedle = rule.artistContains.trim().lowercase()
        val matchingIds = tracks.filter { t ->
            val okLossless = !rule.losslessOnly || t.quality.isLossless
            val okRate = rule.minSampleRateHz <= 0 || t.quality.sampleRateHz >= rule.minSampleRateHz
            val okLiked = !rule.likedOnly || t.isLiked
            val okArtist = artistNeedle.isEmpty() || t.artist.lowercase().contains(artistNeedle)
            val okUnplayed = !rule.unplayedOnly || t.playCount == 0
            okLossless && okRate && okLiked && okArtist && okUnplayed
        }.map { it.id }

        val parts = buildList {
            if (rule.losslessOnly) add("Lossless")
            if (rule.minSampleRateHz > 0) add("≥${rule.minSampleRateHz / 1000} kHz")
            if (rule.likedOnly) add("Liked")
            if (rule.unplayedOnly) add("Unplayed")
            if (artistNeedle.isNotEmpty()) add("Artist: ${rule.artistContains.trim()}")
        }
        return Playlist(
            id = "smart_rule_${rule.id}",
            name = rule.name.ifBlank { "Smart Rule Mix" },
            description = if (parts.isEmpty()) "${matchingIds.size} tracks" else "${parts.joinToString(" · ")} · ${matchingIds.size} tracks",
            trackIds = matchingIds,
            isSmartMix = true
        )
    }
}
