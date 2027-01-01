package com.apollo.music.android.audio

import androidx.annotation.OptIn
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession

/**
 * Shared process hub connecting MainActivity's AndroidDualDeckEngine to ApolloPlaybackService
 * so lock-screen, notification, and Bluetooth headset controls drive the live dual-deck engine.
 */
object ApolloPlaybackHub {
    @Volatile
    var engine: AndroidDualDeckEngine? = null
}

/**
 * Lean MediaLibraryService exposing Apollo playback to Android lock screen,
 * notification shade, Bluetooth headsets, and Android Auto.
 */
@OptIn(UnstableApi::class)
class ApolloPlaybackService : MediaLibraryService() {
    private var mediaSession: MediaLibrarySession? = null
    private var fallbackPlayer: ExoPlayer? = null

    override fun onCreate() {
        super.onCreate()
        val liveEngine = ApolloPlaybackHub.engine
        val sessionPlayer: Player = if (liveEngine != null) {
            object : ForwardingPlayer(liveEngine.activePlayer) {
                override fun play() {
                    liveEngine.play()
                }

                override fun pause() {
                    liveEngine.pause()
                }

                override fun seekToNext() {
                    liveEngine.skipNext()
                }

                override fun seekToPrevious() {
                    liveEngine.skipPrevious()
                }

                override fun seekTo(positionMs: Long) {
                    liveEngine.seekTo(positionMs)
                }
            }
        } else {
            ExoPlayer.Builder(this).build().also { fallbackPlayer = it }
        }

        mediaSession = MediaLibrarySession.Builder(
            this,
            sessionPlayer,
            object : MediaLibrarySession.Callback {}
        ).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        mediaSession

    override fun onDestroy() {
        mediaSession?.release()
        fallbackPlayer?.release()
        mediaSession = null
        fallbackPlayer = null
        super.onDestroy()
    }
}
