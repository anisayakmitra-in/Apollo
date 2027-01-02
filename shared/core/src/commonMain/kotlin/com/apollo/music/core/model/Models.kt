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
    val type: OutputDeviceType,
    val maxSampleRateHz: Int = 48000,
    val maxBitDepth: Int = 16,
    val supportedSampleRates: List<Int> = emptyList(),
    val supportsBitPerfectUsb: Boolean = false,
    val supportsDsd: Boolean = false
) {
    fun specSummary(): String {
        val khz = if (maxSampleRateHz % 1000 == 0) "${maxSampleRateHz / 1000} kHz" else "${maxSampleRateHz / 1000}.${(maxSampleRateHz % 1000) / 100} kHz"
        val usbTag = if (supportsBitPerfectUsb) " · Bit-Perfect USB" else ""
        val dsdTag = if (supportsDsd) " · DSD" else ""
        return "${maxBitDepth}-bit / $khz$usbTag$dsdTag"
    }
}

@Serializable
enum class PreferredCodec(val label: String, val detail: String) {
    AUTO("Auto (Best Available)", "Selects highest-fidelity stream automatically"),
    FLAC("FLAC (Lossless)", "Free Lossless Audio Codec · up to 32-bit/768 kHz"),
    ALAC("ALAC (Lossless)", "Lossless Audio Codec · 16/24-bit"),
    WAV("WAV / Linear PCM", "Uncompressed studio PCM · up to 32-bit/768 kHz"),
    DSD_DOP("DSD64–512 (DoP / Direct)", "Direct Stream Digital · 1-bit Master DAC Audio"),
    OPUS("Opus (Transparent)", "Low-latency high-efficiency perceptual codec"),
    AAC("AAC-LC / HE-AAC", "Advanced Audio Coding · 256–320 kbps"),
    MP3("MP3 (MPEG-1 Layer III)", "Universal compatibility · up to 320 kbps"),
    LDAC_HIRES("Bluetooth Hi-Res (LDAC)", "Prefer 96 kHz / 24-bit transport when paired")
}

@Serializable
enum class TargetSampleRate(val label: String, val hz: Int) {
    NATIVE("Native (Auto)", 0),
    HZ_44100("44.1 kHz (CD)", 44100),
    HZ_48000("48.0 kHz (Studio)", 48000),
    HZ_96000("96.0 kHz (Hi-Res)", 96000),
    HZ_192000("192.0 kHz (Master)", 192000),
    HZ_352800("352.8 kHz (DXD)", 352800),
    HZ_384000("384.0 kHz (Ultra Hi-Res)", 384000),
    HZ_768000("768.0 kHz (Master DAC)", 768000)
}

@Serializable
enum class AudioPipelineMode(val label: String) {
    BIT_EXACT("Bit-Exact Passthrough"),
    USB_DAC_BIT_PERFECT("USB DAC Bit-Perfect Direct"),
    FLOAT32_DSP("Float32 Precision DSP"),
    PCM_32BIT("32-bit Master PCM"),
    PCM_24BIT("24-bit Packed PCM"),
    PCM_16BIT("16-bit Standard PCM")
}

@Serializable
data class AudioOutputConfig(
    val preferredCodec: PreferredCodec = PreferredCodec.AUTO,
    val targetSampleRate: TargetSampleRate = TargetSampleRate.NATIVE,
    val pipelineMode: AudioPipelineMode = AudioPipelineMode.FLOAT32_DSP,
    val safeVolumeGuardEnabled: Boolean = true,
    val skipSilenceEnabled: Boolean = false
)

@Serializable
enum class ApolloAppearance(val label: String, val subtitle: String) {
    SOLAR_NOIR("Solar Noir", "Apollo's signature pure-OLED dark canvas and crisp light theme with solar gold accents")
}

@Serializable
enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

@Serializable
enum class PlayerStyle(val label: String) {
    FULL_BLEED("Full-Bleed"),
    MODERN_VINYL("Modern Vinyl"),
    CLASSIC_VINYL("Classic Vinyl"),
    CD_DECK("CD Deck"),
    CASSETTE("Cassette")
}

@Serializable
enum class LyricsStyle(val label: String) {
    DYNAMIC("Dynamic"),
    TIMELINE("Timeline"),
    KINETIC("Kinetic"),
    CLASSIC("Classic"),
    SOLAR_NOIR("Solar Noir")
}

@Serializable
enum class TrackTransitionStyle(val label: String) {
    WAVE_3D("3D Wave"),
    KINETIC_SLIDE("Kinetic Slide"),
    CLASSIC_FADE("Classic Fade")
}

@Serializable
enum class ApolloAppIcon(val label: String, val aliasSuffix: String) {
    SOLAR_NOIR("Solar Noir", "SolarNoirAlias"),
    ECLIPSE_GOLD("Eclipse Gold", "EclipseGoldAlias"),
    MARBLE_HALO("Marble Halo", "MarbleHaloAlias"),
    AZURE_SOL("Azure Sol", "AzureSolAlias")
}

@Serializable
enum class SurroundRole(val label: String, val balanceValue: Float, val bassBoostDb: Float) {
    FULL_STEREO("Full Stereo (L+R)", 0f, 0f),
    FRONT_LEFT("Left Channel (L)", -1f, 0f),
    FRONT_RIGHT("Right Channel (R)", 1f, 0f),
    SUBWOOFER("Subwoofer / Bass", 0f, 10f)
}

@Serializable
data class PlayerCustomizationConfig(
    val playerStyle: PlayerStyle = PlayerStyle.FULL_BLEED,
    val lyricsStyle: LyricsStyle = LyricsStyle.DYNAMIC,
    val blurUnfocusedLyrics: Boolean = true,
    val transitionStyle: TrackTransitionStyle = TrackTransitionStyle.WAVE_3D,
    val appIcon: ApolloAppIcon = ApolloAppIcon.SOLAR_NOIR,
    val highPerformanceMode: Boolean = true,
    val lockScreenPlayerEnabled: Boolean = false,
    val lockScreenShowWhilePaused: Boolean = false,
    val lockScreenLargeClock: Boolean = true,
    val lockScreenTallArtwork: Boolean = true,
    val lockScreenKeepAwake: Boolean = false,
    val hideVolumeBar: Boolean = false,
    val keepScreenOnInPlayer: Boolean = false,
    val hideStatusBarInPlayer: Boolean = false,
    val showStatsForNerds: Boolean = false,
    val showQueueHistory: Boolean = true,
    val stopOnSwipeRecents: Boolean = false,
    val playNextOnSwipe: Boolean = true,
    val dontRepeatInSession: Boolean = false,
    val squareThumbnails: Boolean = true,
    val showSpeedDialOnHome: Boolean = true,
    val hideRecentsOnHome: Boolean = false,
    val surroundRole: SurroundRole = SurroundRole.FULL_STEREO,
    val displayName: String = "",
    val meshMonarchMode: Boolean = true
)

@Serializable
enum class CrossfeedMode(
    val label: String,
    val feedLevel: Float,
    val delayUs: Float,
    val cutoffHz: Float
) {
    OFF("Off", 0f, 0f, 20000f),
    NATURAL("Natural", 0.28f, 300f, 700f),
    STUDIO_NEARFIELD("Studio Nearfield", 0.36f, 240f, 850f),
    WIDE_STAGE("Wide Stage", 0.20f, 420f, 620f)
}

@Serializable
data class EqProfile(
    val deviceKey: String = "default",
    val deviceName: String = "Default Output",
    val deviceType: OutputDeviceType = OutputDeviceType.SPEAKER,
    val enabled: Boolean = false,
    val preampDb: Float = 0f,
    val bandGainsDb: List<Float> = List(15) { 0f },
    val replayGainEnabled: Boolean = false,
    val limiterEnabled: Boolean = true,
    val stereoWidthPct: Float = 100f, // 0% mono .. 100% neutral/bypass .. 200% wide
    val balance: Float = 0f,          // -1.0 left .. 0.0 center .. +1.0 right
    val bassBoostDb: Float = 0f,      // 0..12 dB 75 Hz low-shelf bass boost
    val spatialRoomEnabled: Boolean = false,
    val crossfeedMode: CrossfeedMode = CrossfeedMode.OFF
) {
    companion object {
        val BAND_FREQUENCIES_HZ = floatArrayOf(
            25f, 40f, 63f, 100f, 160f, 250f, 400f, 630f, 1000f, 1600f, 2500f, 4000f, 6300f, 10000f, 16000f
        )

        val PRESETS: Map<String, List<Float>> = mapOf(
            "Flat" to List(15) { 0f },
            "Apollo Warmth" to listOf(3.5f, 3.0f, 2.5f, 1.5f, 1.0f, 0.5f, 0f, 0f, 0.5f, 1.0f, 1.5f, 2.0f, 1.5f, 1.2f, 0.8f),
            "Sub-Bass" to listOf(6.5f, 6.0f, 5.0f, 3.5f, 2.0f, 0.5f, 0f, 0f, 0f, 0.5f, 0.8f, 1.0f, 1.2f, 1.0f, 0.5f),
            "Vocal Focus" to listOf(-2.0f, -1.5f, -1.0f, -0.5f, 0f, 1.0f, 2.0f, 3.0f, 3.5f, 3.0f, 2.0f, 1.2f, 0.5f, 0f, 0f),
            "Studio Reference" to listOf(1.0f, 0.8f, 0.5f, 0.2f, 0f, 0f, 0f, 0f, 0f, 0.2f, 0.5f, 0.8f, 1.0f, 0.8f, 0.5f)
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
    val outputConfig: AudioOutputConfig = AudioOutputConfig(),
    val activeDevice: OutputDeviceInfo = OutputDeviceInfo("default", "System Output", OutputDeviceType.SPEAKER),
    val activeEqProfile: EqProfile = EqProfile(),
    val isBitExactBypass: Boolean = true,
    val sleepTimerRemainingMs: Long? = null,
    val activeDeckLabel: String = "Deck A",
    val crossfadeProgress: Float = 0f
)

/**
 * Pure, deterministic queue manipulation helpers shared by Android and Desktop engines.
 */
object QueueOps {
    fun insertNext(queue: List<Track>, currentIndex: Int, track: Track): Pair<List<Track>, Int> {
        if (queue.isEmpty() || currentIndex !in queue.indices) {
            return listOf(track) to 0
        }
        val mutable = queue.toMutableList()
        val insertPos = (currentIndex + 1).coerceIn(0, mutable.size)
        mutable.add(insertPos, track)
        return mutable to currentIndex
    }

    fun append(queue: List<Track>, currentIndex: Int, track: Track): Pair<List<Track>, Int> {
        if (queue.isEmpty() || currentIndex !in queue.indices) {
            return listOf(track) to 0
        }
        return (queue + track) to currentIndex
    }

    fun removeAt(queue: List<Track>, currentIndex: Int, removeIndex: Int): Pair<List<Track>, Int> {
        if (removeIndex !in queue.indices) return queue to currentIndex
        val mutable = queue.toMutableList()
        mutable.removeAt(removeIndex)
        if (mutable.isEmpty()) return emptyList<Track>() to -1
        val nextIdx = when {
            removeIndex < currentIndex -> (currentIndex - 1).coerceIn(0, mutable.lastIndex)
            removeIndex == currentIndex -> currentIndex.coerceIn(0, mutable.lastIndex)
            else -> currentIndex.coerceIn(0, mutable.lastIndex)
        }
        return mutable to nextIdx
    }
}

/**
 * Platform-native audio engine contract implemented by :androidApp (Media3 dual-deck)
 * and :desktopApp (JVM dual-deck PCM engine). Zero tradeoffs across platforms.
 */
interface AudioEngine {
    val state: StateFlow<PlaybackState>

    fun playQueue(tracks: List<Track>, startIndex: Int = 0)
    fun enqueueNext(track: Track)
    fun enqueueLast(track: Track)
    fun removeQueueItem(index: Int)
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
