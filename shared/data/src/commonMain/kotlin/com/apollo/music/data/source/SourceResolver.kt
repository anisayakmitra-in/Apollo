package com.apollo.music.data.source

import com.apollo.music.core.model.Track
import kotlin.math.abs

data class TrackMatchConfig(
    val lengthToleranceMs: Long = 5_000L,
    val preferLosslessUpgrade: Boolean = true
)

/**
 * BitChord-inspired ordered Source Resolver & Lossless Upgrade Matcher.
 * Evaluates candidate streams in user-defined source priority order and enforces
 * [TrackMatchConfig.lengthToleranceMs] so mismatched covers/remixes are rejected.
 */
object SourceResolver {

    fun matchBestCandidate(
        target: Track,
        candidates: List<Track>,
        sourcePriorities: Map<String, Int>,
        config: TrackMatchConfig = TrackMatchConfig()
    ): Track? {
        val normTargetTitle = normalize(target.title)
        val normTargetArtist = normalize(target.artist)

        val valid = candidates.filter { cand ->
            if (cand.id == target.id) return@filter true
            val titleMatch = normalize(cand.title) == normTargetTitle ||
                normalize(cand.title).contains(normTargetTitle) ||
                normTargetTitle.contains(normalize(cand.title))
            if (!titleMatch) return@filter false

            val artistOk = normTargetArtist.isBlank() ||
                normalize(cand.artist).contains(normTargetArtist) ||
                normTargetArtist.contains(normalize(cand.artist))
            if (!artistOk) return@filter false

            // Enforce Track Length Tolerance when both durations are known
            if (target.durationMs > 0L && cand.durationMs > 0L) {
                abs(cand.durationMs - target.durationMs) <= config.lengthToleranceMs
            } else {
                true
            }
        }

        if (valid.isEmpty()) return null

        return valid.minWith(
            compareBy<Track>(
                { if (config.preferLosslessUpgrade && it.quality.isLossless) 0 else 1 },
                { sourcePriorities[it.sourceId] ?: Int.MAX_VALUE },
                { if (target.durationMs > 0L && it.durationMs > 0L) abs(it.durationMs - target.durationMs) else Long.MAX_VALUE }
            )
        )
    }

    private fun normalize(text: String): String =
        text.lowercase()
            .replace(Regex("""\s*\(.*?\)\s*"""), " ")
            .replace(Regex("""\s*\[.*?]\s*"""), " ")
            .replace(Regex("""[^a-z0-9\s]"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
}
