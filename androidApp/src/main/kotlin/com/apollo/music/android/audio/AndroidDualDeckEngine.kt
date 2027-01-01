package com.apollo.music.android.audio

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.apollo.music.core.dsp.CrossfadeMath
import com.apollo.music.core.model.AudioEngine
import com.apollo.music.core.model.CrossfadeConfig
import com.apollo.music.core.model.EqProfile
import com.apollo.music.core.model.PlaybackState
import com.apollo.music.core.model.RepeatMode
import com.apollo.music.core.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Dual-deck Media3 ExoPlayer engine with:
 * - Equal-power crossfade between deckA and deckB (zero duplication)
 * - Gapless same-album transitions
 * - Shared Float32 DspChain via PrecisionAudioProcessor with bit-exact bypass
 * - Per-device output routing
 */
@OptIn(UnstableApi::class)
class AndroidDualDeckEngine(
    context: Context,
    private val onTrackStarted: (Track) -> Unit = {}
) : AudioEngine {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val processorA = PrecisionAudioProcessor()
    private val processorB = PrecisionAudioProcessor()

    private val deckA: ExoPlayer = buildDeck(appContext, processorA)
    private val deckB: ExoPlayer = buildDeck(appContext, processorB)
    private var activeIsA: Boolean = true

    val activePlayer: ExoPlayer
        get() = if (activeIsA) deckA else deckB

    @Volatile
    var onActiveDeckSwapped: ((ExoPlayer) -> Unit)? = null

    private val standbyPlayer: ExoPlayer
        get() = if (activeIsA) deckB else deckA

    private val deviceRouter = AndroidOutputDeviceRouter(appContext)

    private val _state = MutableStateFlow(
        PlaybackState(activeDevice = deviceRouter.activeDevice.value)
    )
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private var crossfadeJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var isCrossfading = false

    init {
        attachListener(deckA)
        attachListener(deckB)

        scope.launch {
            deviceRouter.activeDevice.collect { device ->
                _state.update { it.copy(activeDevice = device) }
            }
        }

        // Playhead & crossfade monitor loop (only emits state when values actually change -> 120fps UI!)
        scope.launch {
            while (isActive) {
                val player = activePlayer
                val pos = player.currentPosition.coerceAtLeast(0L)
                val dur = player.duration.takeIf { it > 0 } ?: _state.value.currentTrack?.durationMs ?: 0L
                val playing = player.isPlaying
                val bypass = processorA.isBitExactBypass
                val cur = _state.value

                if (cur.isPlaying != playing || cur.positionMs != pos || cur.durationMs != dur || cur.isBitExactBypass != bypass) {
                    _state.update {
                        it.copy(
                            isPlaying = playing,
                            positionMs = pos,
                            durationMs = dur,
                            isBitExactBypass = bypass
                        )
                    }
                }

                maybeTriggerCrossfade(pos, dur, playing)
                delay(if (playing) 200L else 400L)
            }
        }
    }

    private fun buildDeck(context: Context, processor: PrecisionAudioProcessor): ExoPlayer {
        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(processor))
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }
        }
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        return ExoPlayer.Builder(context, renderersFactory)
            .setAudioAttributes(attrs, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    private fun attachListener(player: ExoPlayer) {
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (player === activePlayer && playbackState == Player.STATE_ENDED && !isCrossfading) {
                    advanceAfterTrackEnd()
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                if (player === activePlayer) {
                    _state.update { it.copy(isPlaying = false) }
                }
            }
        })
    }

    override fun playQueue(tracks: List<Track>, startIndex: Int) {
        if (tracks.isEmpty()) return
        scope.launch {
            val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
            cancelCrossfade()
            _state.update {
                it.copy(queue = tracks, currentIndex = safeIdx, currentTrack = tracks[safeIdx])
            }
            loadAndPlayOnActive(tracks[safeIdx])
        }
    }

    override fun enqueueNext(track: Track) {
        scope.launch {
            val st = _state.value
            if (st.queue.isEmpty() || st.currentIndex !in st.queue.indices) {
                playQueue(listOf(track), 0)
                return@launch
            }
            val (updated, idx) = com.apollo.music.core.model.QueueOps.insertNext(st.queue, st.currentIndex, track)
            _state.update { it.copy(queue = updated, currentIndex = idx) }
        }
    }

    override fun enqueueLast(track: Track) {
        scope.launch {
            val st = _state.value
            if (st.queue.isEmpty() || st.currentIndex !in st.queue.indices) {
                playQueue(listOf(track), 0)
                return@launch
            }
            val (updated, idx) = com.apollo.music.core.model.QueueOps.append(st.queue, st.currentIndex, track)
            _state.update { it.copy(queue = updated, currentIndex = idx) }
        }
    }

    override fun removeQueueItem(index: Int) {
        scope.launch {
            val st = _state.value
            if (index !in st.queue.indices) return@launch
            val removingCurrent = index == st.currentIndex
            val (updated, nextIdx) = com.apollo.music.core.model.QueueOps.removeAt(st.queue, st.currentIndex, index)
            if (updated.isEmpty() || nextIdx < 0) {
                cancelCrossfade()
                activePlayer.stop()
                activePlayer.clearMediaItems()
                _state.update {
                    it.copy(queue = emptyList(), currentIndex = -1, currentTrack = null, isPlaying = false, positionMs = 0L, durationMs = 0L)
                }
            } else if (removingCurrent) {
                cancelCrossfade()
                val nextTrack = updated[nextIdx]
                _state.update { it.copy(queue = updated, currentIndex = nextIdx, currentTrack = nextTrack) }
                loadAndPlayOnActive(nextTrack)
            } else {
                _state.update { it.copy(queue = updated, currentIndex = nextIdx) }
            }
        }
    }

    private fun loadAndPlayOnActive(track: Track) {
        runCatching {
            val profile = _state.value.activeEqProfile
            processorA.updateProfile(profile, track.replayGainDb)
            processorB.updateProfile(profile, track.replayGainDb)

            val player = activePlayer
            player.stop()
            player.clearMediaItems()
            player.setMediaItem(track.toMediaItem())
            player.volume = _state.value.volume
            player.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
            player.prepare()
            player.play()
            onTrackStarted(track)
        }
    }

    private fun maybeTriggerCrossfade(posMs: Long, durMs: Long, isPlaying: Boolean) {
        val st = _state.value
        val cf = st.crossfadeConfig
        if (!isPlaying || isCrossfading || !cf.enabled || cf.durationMs <= 0L || durMs <= cf.durationMs + 1000L) {
            return
        }
        val nextIdx = nextIndexFor(st) ?: return
        val nextTrack = st.queue.getOrNull(nextIdx) ?: return
        val curTrack = st.currentTrack ?: return

        // Gapless album preservation (same album consecutive tracks)
        if (cf.gaplessForSameAlbum && curTrack.album.isNotBlank() && curTrack.album == nextTrack.album) {
            return
        }

        val remaining = durMs - posMs
        if (remaining in 1..cf.durationMs) {
            startDualDeckCrossfade(nextTrack, nextIdx, cf.durationMs)
        }
    }

    private fun startDualDeckCrossfade(nextTrack: Track, nextIndex: Int, durationMs: Long) {
        isCrossfading = true
        val outgoing = activePlayer
        val incoming = standbyPlayer
        val baseVol = _state.value.volume

        incoming.stop()
        incoming.clearMediaItems()
        incoming.setMediaItem(nextTrack.toMediaItem())
        incoming.volume = 0f
        incoming.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
        incoming.prepare()
        incoming.play()

        crossfadeJob = scope.launch {
            val steps = (durationMs / 50L).coerceAtLeast(10L)
            val stepDelay = durationMs / steps
            for (s in 0..steps) {
                val progress = s.toFloat() / steps.toFloat()
                val gains = CrossfadeMath.equalPower(progress)
                outgoing.volume = baseVol * gains.outgoing
                incoming.volume = baseVol * gains.incoming
                _state.update { it.copy(crossfadeProgress = progress) }
                delay(stepDelay)
            }
            outgoing.stop()
            outgoing.clearMediaItems()
            activeIsA = !activeIsA
            isCrossfading = false
            _state.update {
                it.copy(
                    currentIndex = nextIndex,
                    currentTrack = nextTrack,
                    activeDeckLabel = if (activeIsA) "Deck A" else "Deck B",
                    crossfadeProgress = 0f
                )
            }
            onActiveDeckSwapped?.invoke(activePlayer)
            onTrackStarted(nextTrack)
        }
    }

    private fun cancelCrossfade() {
        crossfadeJob?.cancel()
        crossfadeJob = null
        if (isCrossfading) {
            standbyPlayer.stop()
            standbyPlayer.clearMediaItems()
            isCrossfading = false
            _state.update { it.copy(crossfadeProgress = 0f) }
        }
    }

    private fun advanceAfterTrackEnd() {
        val st = _state.value
        if (st.repeatMode == RepeatMode.ONE) {
            activePlayer.seekTo(0)
            activePlayer.play()
            return
        }
        val nextIdx = nextIndexFor(st) ?: return
        val nextTrack = st.queue[nextIdx]
        _state.update { it.copy(currentIndex = nextIdx, currentTrack = nextTrack) }
        loadAndPlayOnActive(nextTrack)
    }

    private fun nextIndexFor(st: PlaybackState): Int? {
        if (st.queue.isEmpty()) return null
        return when {
            st.shuffleEnabled && st.queue.size > 1 -> {
                val candidates = st.queue.indices.filter { it != st.currentIndex }
                candidates.random()
            }
            st.currentIndex + 1 < st.queue.size -> st.currentIndex + 1
            st.repeatMode == RepeatMode.ALL -> 0
            else -> null
        }
    }

    override fun togglePlayPause() {
        scope.launch {
            if (activePlayer.isPlaying) activePlayer.pause() else activePlayer.play()
        }
    }

    override fun play() {
        scope.launch { activePlayer.play() }
    }

    override fun pause() {
        scope.launch { activePlayer.pause() }
    }

    override fun skipNext() {
        scope.launch {
            val st = _state.value
            val nextIdx = nextIndexFor(st) ?: return@launch
            cancelCrossfade()
            val track = st.queue[nextIdx]
            _state.update { it.copy(currentIndex = nextIdx, currentTrack = track) }
            loadAndPlayOnActive(track)
        }
    }

    override fun skipPrevious() {
        scope.launch {
            val st = _state.value
            if (activePlayer.currentPosition > 3000L) {
                activePlayer.seekTo(0L)
                return@launch
            }
            if (st.queue.isEmpty()) return@launch
            val prevIdx = if (st.currentIndex > 0) st.currentIndex - 1 else st.queue.lastIndex
            cancelCrossfade()
            val track = st.queue[prevIdx]
            _state.update { it.copy(currentIndex = prevIdx, currentTrack = track) }
            loadAndPlayOnActive(track)
        }
    }

    override fun seekTo(positionMs: Long) {
        scope.launch { activePlayer.seekTo(positionMs.coerceAtLeast(0L)) }
    }

    override fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        _state.update { st ->
            if (fromIndex !in st.queue.indices || toIndex !in st.queue.indices) return@update st
            val mutable = st.queue.toMutableList()
            val item = mutable.removeAt(fromIndex)
            mutable.add(toIndex, item)
            val newIdx = mutable.indexOfFirst { it.id == st.currentTrack?.id }.coerceAtLeast(0)
            st.copy(queue = mutable, currentIndex = newIdx)
        }
    }

    override fun setShuffle(enabled: Boolean) {
        _state.update { it.copy(shuffleEnabled = enabled) }
    }

    override fun cycleRepeatMode() {
        _state.update { st ->
            val next = when (st.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            st.copy(repeatMode = next)
        }
    }

    override fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        scope.launch { activePlayer.playbackParameters = PlaybackParameters(clamped) }
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    override fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        scope.launch { if (!isCrossfading) activePlayer.volume = clamped }
        _state.update { it.copy(volume = clamped) }
    }

    override fun setCrossfade(config: CrossfadeConfig) {
        _state.update { it.copy(crossfadeConfig = config) }
    }

    override fun applyEqProfile(profile: EqProfile) {
        val replayGain = _state.value.currentTrack?.replayGainDb
        processorA.updateProfile(profile, replayGain)
        processorB.updateProfile(profile, replayGain)
        _state.update {
            it.copy(
                activeEqProfile = profile,
                isBitExactBypass = processorA.isBitExactBypass
            )
        }
    }

    override fun setSleepTimer(durationMs: Long?) {
        sleepTimerJob?.cancel()
        if (durationMs == null || durationMs <= 0L) {
            _state.update { it.copy(sleepTimerRemainingMs = null) }
            return
        }
        sleepTimerJob = scope.launch {
            var remaining = durationMs
            while (remaining > 0L) {
                _state.update { it.copy(sleepTimerRemainingMs = remaining) }
                delay(1000L)
                remaining -= 1000L
            }
            _state.update { it.copy(sleepTimerRemainingMs = null) }
            pause()
        }
    }

    override fun release() {
        scope.launch {
            cancelCrossfade()
            sleepTimerJob?.cancel()
            deviceRouter.release()
            deckA.release()
            deckB.release()
            scope.cancel()
        }
    }

    private fun Track.toMediaItem(): MediaItem =
        MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(uri))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    .setArtworkUri(artworkUri?.let { Uri.parse(it) })
                    .build()
            )
            .build()
}
