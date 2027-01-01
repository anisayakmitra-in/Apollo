package com.apollo.music.core.model

import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

@Serializable
data class AudioQualityInfo(
    val codec: String = "PCM",
    val bitDepth: Int = 16,
    val sampleRateHz: Int = 44100,
    val bitrateKbps: Int = 0,
    val isLossless: Boolean = false
) {
    fun badgeLabel(): String {
        val khz = if (sampleRateHz % 1000 == 0) {
            "${sampleRateHz / 1000} kHz"
        } else {
            val whole = sampleRateHz / 1000
            val tenth = (sampleRateHz % 1000) / 100
            "$whole.$tenth kHz"
        }
        return if (isLossless) {
            "${codec.uppercase()} · ${bitDepth}-bit / $khz"
        } else if (bitrateKbps > 0) {
            "${codec.uppercase()} · $bitrateKbps kbps"
        } else {
            "${codec.uppercase()} · $khz"
        }
    }
}

@Serializable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumArtist: String = artist,
    val durationMs: Long,
    val uri: String,
    val artworkUri: String? = null,
    val sourceId: String = "local",
    val quality: AudioQualityInfo = AudioQualityInfo(),
    val trackNumber: Int = 0,
    val year: Int = 0,
    val folderPath: String = "",
    val dateAddedEpochMs: Long = 0L,
    val playCount: Int = 0,
    val lastPlayedEpochMs: Long = 0L,
    val replayGainDb: Float? = null,
    val isLiked: Boolean = false
)

@Serializable
data class Playlist(
    val id: String,
    val name: String,
    val description: String = "",
    val trackIds: List<String> = emptyList(),
    val isSmartMix: Boolean = false
)

@Serializable
enum class PinType {
    TRACK, ALBUM, ARTIST, PLAYLIST, MIX
}

@Serializable
data class PinnedItem(
    val id: String,
    val type: PinType,
    val targetId: String,
    val title: String,
    val subtitle: String,
    val artworkUri: String? = null,
    val pinnedAtEpochMs: Long = 0L
)

@Serializable
enum class OutputDeviceType {
    SPEAKER, WIRED_HEADSET, BLUETOOTH, USB_DAC, DESKTOP_LINE
}

@Serializable
data class OutputDeviceInfo(
    val key: String,
    val name: String,
    val type: OutputDeviceType
)

@Serializable
data class EqProfile(
    val deviceKey: String = "default",
    val deviceName: String = "Default Output",
    val deviceType: OutputDeviceType = OutputDeviceType.SPEAKER,
    val enabled: Boolean = false,
    val preampDb: Float = 0f,
    val bandGainsDb: List<Float> = List(10) { 0f },
    val replayGainEnabled: Boolean = false,
    val limiterEnabled: Boolean = true
) {
    companion object {
        val BAND_FREQUENCIES_HZ = floatArrayOf(
            31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f
        )

        val PRESETS: Map<String, List<Float>> = mapOf(
            "Flat" to listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
            "Apollo Warmth" to listOf(3.5f, 2.5f, 1.5f, 0.5f, 0f, 0.5f, 1.5f, 2.0f, 1.5f, 1.0f),
            "Deep Bass" to listOf(6.0f, 5.0f, 3.5f, 1.5f, 0f, 0f, 0.5f, 1.0f, 1.5f, 1.0f),
            "Vocal Clarity" to listOf(-1.5f, -1.0f, 0f, 1.5f, 3.0f, 3.5f, 2.5f, 1.5f, 0.5f, 0f),
            "Studio Reference" to listOf(1.0f, 0.5f, 0f, 0f, 0f, 0f, 0.5f, 1.0f, 1.0f, 0.5f)
        )
    }
}

@Serializable
enum class RepeatMode {
    OFF, ALL, ONE
}

@Serializable
data class CrossfadeConfig(
    val enabled: Boolean = true,
    val durationMs: Long = 4000L,
    val gaplessForSameAlbum: Boolean = true
)

data class PlaybackState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val volume: Float = 1.0f,
    val crossfadeConfig: CrossfadeConfig = CrossfadeConfig(),
    val activeDevice: OutputDeviceInfo = OutputDeviceInfo("default", "System Output", OutputDeviceType.SPEAKER),
    val activeEqProfile: EqProfile = EqProfile(),
    val isBitExactBypass: Boolean = true,
    val sleepTimerRemainingMs: Long? = null
)

/**
 * Platform-native audio engine contract implemented by :androidApp (Media3 dual-deck)
 * and :desktopApp (JVM dual-deck PCM engine). Zero tradeoffs across platforms.
 */
interface AudioEngine {
    val state: StateFlow<PlaybackState>

    fun playQueue(tracks: List<Track>, startIndex: Int = 0)
    fun togglePlayPause()
    fun play()
    fun pause()
    fun skipNext()
    fun skipPrevious()
    fun seekTo(positionMs: Long)
    fun moveQueueItem(fromIndex: Int, toIndex: Int)
    fun setShuffle(enabled: Boolean)
    fun cycleRepeatMode()
    fun setPlaybackSpeed(speed: Float)
    fun setVolume(volume: Float)
    fun setCrossfade(config: CrossfadeConfig)
    fun applyEqProfile(profile: EqProfile)
    fun setSleepTimer(durationMs: Long?)
    fun release()
}
