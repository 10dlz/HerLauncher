package com.herlauncher.app.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.herlauncher.app.service.HerNotificationListenerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MediaPlaybackState(
    val hasListenerPermission: Boolean = false,
    val packageName: String = "",
    val title: String = "",
    val artist: String = "",
    val isPlaying: Boolean = false,
    val artwork: ImageBitmap? = null
) {
    val isActive: Boolean
        get() = title.isNotBlank() && packageName.isNotBlank()
}

class MediaControllerManager(private val context: Context) {

    private val sessionManager = runCatching {
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
    }.getOrNull()

    private val listenerComponent = ComponentName(context, HerNotificationListenerService::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(MediaPlaybackState())
    val state: StateFlow<MediaPlaybackState> = _state.asStateFlow()

    private var activeController: MediaController? = null
    private var registered = false

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = syncFromActiveController()
        override fun onMetadataChanged(metadata: MediaMetadata?) = syncFromActiveController()
        override fun onSessionDestroyed() = refreshSessions()
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bindBestController(controllers.orEmpty())
    }

    fun start() {
        val manager = sessionManager
        val granted = HerNotificationListenerService.isEnabled(context)
        if (!granted || manager == null) {
            _state.value = MediaPlaybackState(hasListenerPermission = false)
            return
        }
        if (!registered) {
            runCatching {
                manager.addOnActiveSessionsChangedListener(sessionsListener, listenerComponent, mainHandler)
                registered = true
            }
        }
        refreshSessions()
    }

    fun refreshSessions() {
        val manager = sessionManager
        val granted = HerNotificationListenerService.isEnabled(context)
        if (!granted || manager == null) {
            unbindController()
            _state.value = MediaPlaybackState(hasListenerPermission = false)
            return
        }
        if (!registered) {
            runCatching {
                manager.addOnActiveSessionsChangedListener(sessionsListener, listenerComponent, mainHandler)
                registered = true
            }
        }
        val list = runCatching {
            manager.getActiveSessions(listenerComponent)
        }.getOrElse { emptyList() }
        bindBestController(list)
    }

    private fun bindBestController(controllers: List<MediaController>) {
        val best = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull {
            val st = it.playbackState?.state
            st == PlaybackState.STATE_PAUSED || st == PlaybackState.STATE_BUFFERING
        } ?: controllers.firstOrNull()

        if (activeController?.sessionToken != best?.sessionToken) {
            unbindController()
            activeController = best
            best?.registerCallback(controllerCallback, mainHandler)
        }
        syncFromActiveController()
    }

    private fun unbindController() {
        runCatching { activeController?.unregisterCallback(controllerCallback) }
        activeController = null
    }

    private fun syncFromActiveController() {
        val ctrl = activeController
        val granted = HerNotificationListenerService.isEnabled(context)
        if (ctrl == null) {
            _state.value = MediaPlaybackState(hasListenerPermission = granted)
            return
        }
        val meta = ctrl.metadata
        val pb = ctrl.playbackState
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: ""
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val rawBmp: Bitmap? = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val art = rawBmp?.let { bmp ->
            runCatching {
                val scaled = if (bmp.width > 192 || bmp.height > 192) {
                    Bitmap.createScaledBitmap(bmp, 192, 192, true)
                } else bmp
                scaled.asImageBitmap()
            }.getOrNull()
        }
        val isPlaying = pb?.state == PlaybackState.STATE_PLAYING
        _state.value = MediaPlaybackState(
            hasListenerPermission = granted,
            packageName = ctrl.packageName.orEmpty(),
            title = title,
            artist = artist,
            isPlaying = isPlaying,
            artwork = art
        )
    }

    fun togglePlayPause() {
        val ctrl = activeController ?: return
        runCatching {
            if (ctrl.playbackState?.state == PlaybackState.STATE_PLAYING) {
                ctrl.transportControls.pause()
            } else {
                ctrl.transportControls.play()
            }
        }
    }

    fun skipNext() {
        runCatching { activeController?.transportControls?.skipToNext() }
    }

    fun skipPrevious() {
        runCatching { activeController?.transportControls?.skipToPrevious() }
    }

    fun openPlayerApp() {
        val pkg = _state.value.packageName
        if (pkg.isBlank()) return
        runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent != null) context.startActivity(intent)
        }
    }

    fun dispose() {
        unbindController()
        if (registered) {
            runCatching { sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
            registered = false
        }
    }
}
