package com.apollo.music.android.audio

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession

/**
 * Lean MediaLibraryService exposing Apollo playback to Android lock screen,
 * notification shade, Bluetooth headsets, and Android Auto.
 */
@OptIn(UnstableApi::class)
class ApolloPlaybackService : MediaLibraryService() {
    private var mediaSession: MediaLibrarySession? = null
    private var sessionPlayer: ExoPlayer? = null

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this).build()
        sessionPlayer = player
        mediaSession = MediaLibrarySession.Builder(
            this,
            player,
            object : MediaLibrarySession.Callback {}
        ).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        mediaSession

    override fun onDestroy() {
        mediaSession?.release()
        sessionPlayer?.release()
        mediaSession = null
        sessionPlayer = null
        super.onDestroy()
    }
}
