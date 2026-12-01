package frqme.isa.m3l

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.delay

/**
 * Declared only so M3L can query [MediaSessionManager] for Now Playing. Users
 * grant notification access from system settings; the service never stores or
 * forwards notification content.
 */
class M3LNotificationListener : NotificationListenerService()

/** What the At a Glance pill needs to show a media line. */
internal data class NowPlaying(
    val title: String,
    val artist: String?,
    val isPlaying: Boolean,
) {
    val detail: String?
        get() = artist

    /** Stable identity used to avoid pointless recompositions. */
    val key: String
        get() = "$title|$artist|$isPlaying"
}

private const val RecentMediaWindowMs = 15 * 60 * 1000L

internal fun hasNotificationAccess(context: Context): Boolean {
    val enabled = NotificationManagerCompat.getEnabledListenerPackages(context)
    return context.packageName in enabled
}

private fun activeMediaSessions(context: Context): List<MediaController> {
    if (!hasNotificationAccess(context)) return emptyList()
    val manager = context.getSystemService(MediaSessionManager::class.java) ?: return emptyList()
    val listener = ComponentName(context, M3LNotificationListener::class.java)
    return runCatching { manager.getActiveSessions(listener) }.getOrDefault(emptyList())
}

private fun MediaController.isRecentlyActive(nowElapsed: Long): Boolean {
    val state = playbackState ?: return false
    if (state.state == PlaybackState.STATE_PLAYING) return true
    if (state.state != PlaybackState.STATE_PAUSED) return false
    return nowElapsed - state.lastPositionUpdateTime in 0..RecentMediaWindowMs
}

/** Current track, or null when nothing is playing or the user hasn't granted access. */
internal fun readNowPlaying(context: Context): NowPlaying? {
    val now = SystemClock.elapsedRealtime()
    val candidates = activeMediaSessions(context)
        .filter { it.isRecentlyActive(now) && it.metadata != null }
    val controller = candidates.firstOrNull {
        it.playbackState?.state == PlaybackState.STATE_PLAYING
    } ?: candidates.firstOrNull() ?: return null
    val metadata = controller.metadata ?: return null
    val title = metadata
        .getString(MediaMetadata.METADATA_KEY_TITLE)
        ?.takeIf { it.isNotBlank() }
        ?: return null
    val artist = (
        metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
        )?.takeIf { it.isNotBlank() }
    return NowPlaying(
        title = title,
        artist = artist,
        isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING,
    )
}

/** Play/pause the most relevant active media session. */
internal fun toggleNowPlaying(context: Context) {
    val now = SystemClock.elapsedRealtime()
    val controller = activeMediaSessions(context)
        .filter { it.isRecentlyActive(now) }
        .let { sessions ->
            sessions.firstOrNull {
                it.playbackState?.state == PlaybackState.STATE_PLAYING
            } ?: sessions.firstOrNull()
        } ?: return
    val playing = controller.playbackState?.state == PlaybackState.STATE_PLAYING
    val fresh = MediaController(context, controller.sessionToken)
    runCatching {
        if (playing) {
            fresh.transportControls.pause()
        } else {
            fresh.transportControls.play()
        }
    }
}

/**
 * Polls for Now Playing while any widget needs it. Media sessions don't offer a
 * process-local observer without binding to every session, and a two-second
 * poll is cheap when the pill is visible.
 */
@Composable
internal fun rememberNowPlaying(enabled: Boolean): NowPlaying? {
    val context = LocalContext.current
    var nowPlaying by remember { mutableStateOf<NowPlaying?>(null) }

    LaunchedEffect(enabled) {
        if (!enabled) {
            nowPlaying = null
            return@LaunchedEffect
        }
        while (true) {
            val next = readNowPlaying(context)
            if (next?.key != nowPlaying?.key) nowPlaying = next
            delay(2_000L)
        }
    }

    return if (enabled) nowPlaying else null
}
