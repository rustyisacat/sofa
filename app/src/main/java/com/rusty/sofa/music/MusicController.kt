package com.rusty.sofa.music

import android.content.Context
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import com.rusty.sofa.network.laptop.LaptopCommand
import com.rusty.sofa.network.laptop.LaptopMediaState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class NowPlaying(
    val title: String = "",
    val artist: String = "",
    val isPlaying: Boolean = false,
    val source: String = "", // "device" | "laptop"
    /** Album art when the player exposes any - null falls back to a music-note badge. */
    val art: android.graphics.Bitmap? = null,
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
class AndroidMusicController(private val context: Context, private val scope: CoroutineScope) : MusicController {
    private val _nowPlaying = MutableStateFlow<NowPlaying?>(null)
    override val nowPlaying: StateFlow<NowPlaying?> = _nowPlaying

    // The laptop's own player (pushed by the companion daemon over
    // LaptopListenerService) only fills in when nothing is playing on the
    // Echo Show itself - the device's own session always wins, since that's
    // what's physically in the room. Transport buttons follow whichever
    // source is currently on screen.
    private var deviceNowPlaying: NowPlaying? = null
    private var laptopNowPlaying: NowPlaying? = null

    /** Set by SofaApp - sends a transport command to the laptop when the laptop is the one being shown. */
    var laptopCommandSender: ((LaptopCommand) -> Unit)? = null

    fun applyLaptopMedia(media: LaptopMediaState?) {
        val previous = laptopNowPlaying
        val next = media?.takeIf { it.track.isNotBlank() }?.let {
            // Same track as before: keep the art we already have instead of
            // flashing back to the placeholder on every play/pause push.
            val keptArt = previous?.takeIf { p -> p.title == it.track && p.artist == it.artist }?.art
            NowPlaying(title = it.track, artist = it.artist, isPlaying = it.isPlaying, source = "laptop", art = keptArt)
        }
        laptopNowPlaying = next
        publish()
        if (media != null && next != null && next.art == null) {
            scope.launch {
                val art = media.artData.takeIf { it.isNotBlank() }?.let { ArtLoader.decodeBase64(it) }
                    ?: media.artUrl.takeIf { it.isNotBlank() }?.let { ArtLoader.fetch(it) }
                // Only apply if that track is still the one showing.
                val current = laptopNowPlaying
                if (art != null && current != null && current.title == next.title && current.artist == next.artist) {
                    laptopNowPlaying = current.copy(art = art)
                    publish()
                }
            }
        }
    }

    private fun publish() {
        _nowPlaying.value = deviceNowPlaying ?: laptopNowPlaying
    }

    private fun showingLaptop() = _nowPlaying.value?.source == "laptop"

    private fun manager() = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager

    private fun listenerComponent() =
        android.content.ComponentName(context, SofaNotificationListener::class.java)

    override fun refresh() {
        val mgr = manager() ?: return
        val controllers = runCatching { mgr.getActiveSessions(listenerComponent()) }.getOrNull() ?: run {
            deviceNowPlaying = null
            publish()
            return
        }
        val active = controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: controllers.firstOrNull()
        val metadata = active?.metadata
        val playback = active?.playbackState
        if (active == null || metadata == null) {
            deviceNowPlaying = null
            publish()
            return
        }
        val title = metadata.getString(android.media.MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val artist = metadata.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
        val previous = deviceNowPlaying?.takeIf { it.title == title && it.artist == artist }
        val embeddedArt = previous?.art
            ?: listOf(
                android.media.MediaMetadata.METADATA_KEY_ALBUM_ART,
                android.media.MediaMetadata.METADATA_KEY_ART,
                android.media.MediaMetadata.METADATA_KEY_DISPLAY_ICON,
            ).firstNotNullOfOrNull { metadata.getBitmap(it) }
        deviceNowPlaying = NowPlaying(
            title = title,
            artist = artist,
            isPlaying = playback?.state == PlaybackState.STATE_PLAYING,
            source = "device",
            art = embeddedArt,
        )
        publish()
        if (embeddedArt == null) {
            // Some players only expose art as a URI - fetch http(s) ones in the background.
            val uri = listOf(
                android.media.MediaMetadata.METADATA_KEY_ALBUM_ART_URI,
                android.media.MediaMetadata.METADATA_KEY_ART_URI,
                android.media.MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI,
            ).firstNotNullOfOrNull { metadata.getString(it)?.takeIf { u -> u.isNotBlank() } }
            if (uri != null) scope.launch {
                val art = ArtLoader.fetch(uri)
                val current = deviceNowPlaying
                if (art != null && current != null && current.title == title && current.artist == artist) {
                    deviceNowPlaying = current.copy(art = art)
                    publish()
                }
            }
        }
    }

    override fun playPause() {
        if (showingLaptop()) { laptopCommandSender?.invoke(LaptopCommand.PLAY_PAUSE); return }
        controller()?.let {
            if (it.playbackState?.state == PlaybackState.STATE_PLAYING) it.transportControls.pause()
            else it.transportControls.play()
        }
    }

    override fun next() {
        if (showingLaptop()) { laptopCommandSender?.invoke(LaptopCommand.NEXT); return }
        controller()?.transportControls?.skipToNext()
    }

    override fun previous() {
        if (showingLaptop()) { laptopCommandSender?.invoke(LaptopCommand.PREVIOUS); return }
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
