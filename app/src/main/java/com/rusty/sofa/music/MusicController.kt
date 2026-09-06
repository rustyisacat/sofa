package com.rusty.sofa.music

import android.content.Context
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class NowPlaying(
    val title: String = "",
    val artist: String = "",
    val isPlaying: Boolean = false,
    val source: String = "", // "device" | "laptop"
)

interface MusicController {
    val nowPlaying: StateFlow<NowPlaying?>
    fun refresh()
    fun playPause()
    fun next()
    fun previous()
}

/**
 * Reads whatever media session is currently active on the Echo Show itself
 * via MediaSessionManager - this requires notification-listener access,
 * which the Echo Show's notification-listener settings screen grants like
 * any Android device once Sofa is registered as one. If access hasn't been
 * granted, [nowPlaying] simply stays null rather than crashing.
 */
class AndroidMusicController(private val context: Context) : MusicController {
    private val _nowPlaying = MutableStateFlow<NowPlaying?>(null)
    override val nowPlaying: StateFlow<NowPlaying?> = _nowPlaying

    private fun manager() = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager

    private fun listenerComponent() =
        android.content.ComponentName(context, SofaNotificationListener::class.java)

    override fun refresh() {
        val mgr = manager() ?: return
        val controllers = runCatching { mgr.getActiveSessions(listenerComponent()) }.getOrNull() ?: run {
            _nowPlaying.value = null
            return
        }
        val active = controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: controllers.firstOrNull()
        val metadata = active?.metadata
        val playback = active?.playbackState
        if (active == null || metadata == null) {
            _nowPlaying.value = null
            return
        }
        _nowPlaying.value = NowPlaying(
            title = metadata.getString(android.media.MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
            artist = metadata.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
            isPlaying = playback?.state == PlaybackState.STATE_PLAYING,
            source = "device",
        )
    }

    override fun playPause() {
        controller()?.let {
            if (it.playbackState?.state == PlaybackState.STATE_PLAYING) it.transportControls.pause()
            else it.transportControls.play()
        }
    }

    override fun next() {
        controller()?.transportControls?.skipToNext()
    }

    override fun previous() {
        controller()?.transportControls?.skipToPrevious()
    }

    private fun controller(): android.media.session.MediaController? {
        val mgr = manager() ?: return null
        val controllers = runCatching { mgr.getActiveSessions(listenerComponent()) }.getOrNull() ?: return null
        return controllers.firstOrNull()
    }
}

/** Required by Android to grant MediaSessionManager.getActiveSessions() access. */
class SofaNotificationListener : NotificationListenerService()

/** In-memory test double - records calls instead of touching a real media session. */
class FakeMusicController : MusicController {
    private val _nowPlaying = MutableStateFlow<NowPlaying?>(null)
    override val nowPlaying: StateFlow<NowPlaying?> = _nowPlaying
    var refreshCount = 0
        private set
    var playPauseCount = 0
        private set
    var nextCount = 0
        private set
    var previousCount = 0
        private set

    fun setNowPlaying(value: NowPlaying?) { _nowPlaying.value = value }
    override fun refresh() { refreshCount++ }
    override fun playPause() { playPauseCount++ }
    override fun next() { nextCount++ }
    override fun previous() { previousCount++ }
}
