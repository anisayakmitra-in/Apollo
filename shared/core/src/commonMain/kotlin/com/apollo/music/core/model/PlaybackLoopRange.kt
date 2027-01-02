package com.apollo.music.core.model

import kotlinx.serialization.Serializable

/**
 * Represents an A-B playback loop section (e.g. a chorus, solo, or lyric phrase).
 */
@Serializable
data class PlaybackLoopRange(
    val startMs: Long,
    val endMs: Long
) {
    fun normalized(trackDurationMs: Long): PlaybackLoopRange? {
        if (trackDurationMs <= 1000L) return null
        val s = startMs.coerceIn(0L, trackDurationMs)
        val e = endMs.coerceIn(0L, trackDurationMs)
        if (e - s < 1000L) return null
        return PlaybackLoopRange(startMs = s, endMs = e)
    }

    fun shouldSeekBack(positionMs: Long): Boolean = positionMs >= endMs
}
