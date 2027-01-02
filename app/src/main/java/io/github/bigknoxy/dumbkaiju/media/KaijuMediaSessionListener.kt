package io.github.bigknoxy.dumbkaiju.media

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MediaTrackInfo(
    val title: String,
    val artist: String,
    val packageName: String,
    val isPlaying: Boolean
)

fun formatNowPlaying(track: MediaTrackInfo?, fallbackAppLabel: String): String {
    return if (track != null && track.title.isNotBlank()) {
        if (track.artist.isNotBlank()) {
            "\u266A ${track.title} \u2014 ${track.artist}"
        } else {
            "\u266A ${track.title}"
        }
    } else {
        "MEDIA // $fallbackAppLabel"
    }
}

fun isNotificationListenerEnabled(context: Context): Boolean {
    val enabledListeners = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners"
    )
    return enabledListeners?.contains(context.packageName) == true
}

object MediaNowPlayingStore {
    private val _currentTrack = MutableStateFlow<MediaTrackInfo?>(null)
    val currentTrack: StateFlow<MediaTrackInfo?> = _currentTrack.asStateFlow()

    fun update(track: MediaTrackInfo?) {
        _currentTrack.value = track
    }
}

class KaijuMediaSessionListener : NotificationListenerService() {

    private var activeController: MediaController? = null

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publishTrack(activeController)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publishTrack(activeController)
        }

        override fun onSessionDestroyed() {
            activeController = null
            refreshActiveController()
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        refreshActiveController()
    }

    override fun onListenerDisconnected() {
        unregisterActiveController()
        MediaNowPlayingStore.update(null)
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshActiveController()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshActiveController()
    }

    override fun onDestroy() {
        unregisterActiveController()
        super.onDestroy()
    }

    private fun refreshActiveController() {
        val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        val component = ComponentName(this, KaijuMediaSessionListener::class.java)
        val controllers = runCatching {
            manager?.getActiveSessions(component)
        }.getOrNull().orEmpty()

        val selected = controllers.firstOrNull { controller ->
            controller.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull { controller ->
            controller.metadata != null
        }

        if (selected == null) {
            unregisterActiveController()
            MediaNowPlayingStore.update(null)
            return
        }

        if (selected.sessionToken != activeController?.sessionToken) {
            unregisterActiveController()
            activeController = selected
            runCatching { selected.registerCallback(controllerCallback) }
        }
        publishTrack(selected)
    }

    private fun unregisterActiveController() {
        activeController?.let { controller ->
            runCatching { controller.unregisterCallback(controllerCallback) }
        }
        activeController = null
    }

    private fun publishTrack(controller: MediaController?) {
        if (controller == null) {
            MediaNowPlayingStore.update(null)
            return
        }
        val metadata = controller.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: ""
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
        MediaNowPlayingStore.update(
            MediaTrackInfo(
                title = title.trim(),
                artist = artist.trim(),
                packageName = controller.packageName,
                isPlaying = isPlaying
            )
        )
    }
}
