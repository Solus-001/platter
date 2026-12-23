package dev.platter.vinyl.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import dev.platter.vinyl.MainActivity
import dev.platter.vinyl.widget.PlatterWidgetProvider
import dev.platter.vinyl.widget.PlatterWidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local-only Media3 [MediaSessionService] backing Platter's turntable playback engine.
 *
 * Configures music audio attributes, automatic audio focus management, becoming-noisy
 * headphone unplug handling, local wake lock, and lock-screen / notification transport controls.
 */
class PlatterPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    private val sessionAudioListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            _activeAudioSessionId.value = audioSessionId
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            pushWidgetUpdate(mediaSession?.player)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            pushWidgetUpdate(mediaSession?.player)
        }
    }

    private fun pushWidgetUpdate(player: Player?) {
        val current = player?.currentMediaItem?.mediaMetadata
        PlatterWidgetUpdater.updatePlaybackStateFromService(
            context = this,
            title = current?.title?.toString(),
            artist = current?.artist?.toString(),
            artUri = current?.artworkUri?.toString(),
            isPlaying = player?.isPlaying == true
        )
    }

    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        player.addListener(sessionAudioListener)
        _activeAudioSessionId.value = player.audioSessionId

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()
        activePlayer = player
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.removeListener(sessionAudioListener)
            player.release()
            release()
        }
        mediaSession = null
        activePlayer = null
        _activeAudioSessionId.value = C.AUDIO_SESSION_ID_UNSET
        super.onDestroy()
    }

    companion object {
        private val _activeAudioSessionId = MutableStateFlow(C.AUDIO_SESSION_ID_UNSET)

        @Volatile
        private var activePlayer: Player? = null

        /**
         * In-process stream of ExoPlayer's current audio session ID so [AudioLabDsp] can attach
         * hardware Equalizer / BassBoost without custom Binder round-trips.
         */
        val activeAudioSessionId: StateFlow<Int> = _activeAudioSessionId.asStateFlow()

        /**
         * Handles home-screen widget transport broadcasts directly against the live ExoPlayer
         * instance. Returns `false` when no queue is active so the widget can open [MainActivity].
         */
        fun dispatchWidgetAction(context: Context, action: String): Boolean {
            val player = activePlayer ?: return false
            if (player.mediaItemCount == 0) return false
            when (action) {
                PlatterWidgetProvider.ACTION_PLAY_PAUSE -> {
                    if (player.isPlaying) {
                        player.pause()
                    } else {
                        if (player.playbackState == Player.STATE_ENDED) {
                            player.seekTo(0L)
                        }
                        player.play()
                    }
                }
                PlatterWidgetProvider.ACTION_NEXT -> {
                    if (player.hasNextMediaItem()) {
                        player.seekToNextMediaItem()
                    } else {
                        player.seekToDefaultPosition(0)
                    }
                    player.play()
                }
                PlatterWidgetProvider.ACTION_PREV -> {
                    if (player.currentPosition > 3_500L) {
                        player.seekTo(0L)
                    } else if (player.hasPreviousMediaItem()) {
                        player.seekToPreviousMediaItem()
                    } else {
                        player.seekTo(0L)
                    }
                    player.play()
                }
                else -> return false
            }
            val current = player.currentMediaItem?.mediaMetadata
            PlatterWidgetUpdater.updatePlaybackStateFromService(
                context = context,
                title = current?.title?.toString(),
                artist = current?.artist?.toString(),
                artUri = current?.artworkUri?.toString(),
                isPlaying = player.isPlaying || player.playWhenReady
            )
            return true
        }
    }
}
