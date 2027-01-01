package com.apollo.music.android.audio

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.apollo.music.android.MainActivity

/**
 * Shared process hub connecting MainActivity's AndroidDualDeckEngine to ApolloPlaybackService
 * so lock-screen, notification, Control Center, and Bluetooth controls drive the live dual-deck engine
 * and playback continues seamlessly in the background.
 */
object ApolloPlaybackHub {
    @Volatile
    var engine: AndroidDualDeckEngine? = null

    fun getOrCreateEngine(context: Context): AndroidDualDeckEngine {
        return engine ?: synchronized(this) {
            engine ?: AndroidDualDeckEngine(context.applicationContext).also { engine = it }
        }
    }
}

/**
 * MediaLibraryService exposing Apollo playback to Android Notification Shade,
 * Lock Screen, Control Center / Dynamic Media Card, Bluetooth headsets, and Android Auto.
 */
@OptIn(UnstableApi::class)
class ApolloPlaybackService : MediaLibraryService() {
    private var mediaSession: MediaLibrarySession? = null

    override fun onCreate() {
        super.onCreate()
        setMediaNotificationProvider(DefaultMediaNotificationProvider(this))

        val liveEngine = ApolloPlaybackHub.getOrCreateEngine(applicationContext)
        val sessionPlayer = createSessionPlayer(liveEngine)

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaLibrarySession.Builder(
            this,
            sessionPlayer,
            object : MediaLibrarySession.Callback {}
        )
            .setSessionActivity(sessionActivityPendingIntent)
            .build()

        liveEngine.onActiveDeckSwapped = {
            mediaSession?.player = createSessionPlayer(liveEngine)
        }
    }

    private fun createSessionPlayer(liveEngine: AndroidDualDeckEngine): Player {
        return object : ForwardingPlayer(liveEngine.activePlayer) {
            override fun getAvailableCommands(): Player.Commands {
                return super.getAvailableCommands().buildUpon()
                    .addAll(
                        Player.COMMAND_PLAY_PAUSE,
                        Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                        Player.COMMAND_SEEK_TO_NEXT,
                        Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                        Player.COMMAND_SEEK_TO_PREVIOUS,
                        Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                        Player.COMMAND_SET_SHUFFLE_MODE,
                        Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                        Player.COMMAND_GET_METADATA
                    )
                    .build()
            }

            override fun isCommandAvailable(command: Int): Boolean {
                return when (command) {
                    Player.COMMAND_PLAY_PAUSE,
                    Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    Player.COMMAND_SET_SHUFFLE_MODE -> true
                    else -> super.isCommandAvailable(command)
                }
            }

            override fun hasNextMediaItem(): Boolean = liveEngine.state.value.queue.size > 1

            override fun hasPreviousMediaItem(): Boolean = liveEngine.state.value.queue.isNotEmpty()

            override fun getShuffleModeEnabled(): Boolean = liveEngine.state.value.shuffleEnabled

            override fun setShuffleModeEnabled(shuffleModeEnabled: Boolean) {
                liveEngine.setShuffle(shuffleModeEnabled)
            }

            override fun play() {
                liveEngine.play()
            }

            override fun pause() {
                liveEngine.pause()
            }

            override fun seekToNext() {
                liveEngine.skipNext()
            }

            override fun seekToNextMediaItem() {
                liveEngine.skipNext()
            }

            override fun seekToPrevious() {
                liveEngine.skipPrevious()
            }

            override fun seekToPreviousMediaItem() {
                liveEngine.skipPrevious()
            }

            override fun seekTo(positionMs: Long) {
                liveEngine.seekTo(positionMs)
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        ApolloPlaybackHub.engine?.onActiveDeckSwapped = null
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }
}
