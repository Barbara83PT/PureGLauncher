package io.pureg.launcher.feature.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import io.pureg.launcher.core.performance.DeviceMemoryMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Observa sessões ativas do sistema via [MediaSessionManager] e fornece
 * controlos universais (Play/Pause, Anterior, Seguinte, Abrir App).
 */
class NowPlayingRepository(
    context: Context,
    private val memoryMonitor: DeviceMemoryMonitor,
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val sessionManager =
        appContext.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager

    private val _nowPlaying = MutableStateFlow<NowPlayingState?>(null)
    val nowPlaying: StateFlow<NowPlayingState?> = _nowPlaying.asStateFlow()

    private val _isListenerPermissionGranted = MutableStateFlow(false)
    val isListenerPermissionGranted: StateFlow<Boolean> = _isListenerPermissionGranted.asStateFlow()

    private var activeControllers: List<MediaController> = emptyList()
    private var selectedController: MediaController? = null
    private var listenerRegistered = false

    private val controllerCallbacks = mutableMapOf<MediaController, MediaController.Callback>()

    private val activeSessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        updateControllers(controllers.orEmpty())
    }

    init {
        PureGMediaNotificationListener.setConnectionListener { connected ->
            _isListenerPermissionGranted.value = connected || PureGMediaNotificationListener.isEnabled(appContext)
            mainHandler.post { syncPermissionAndSessions() }
        }
        // Auditoria A2: o arranque não pode fazer binder calls síncronos na Main Thread
        // (Choreographer "Skipped 32-34 frames"). A leitura de Settings.Secure +
        // getActiveSessions corre em IO; a aplicação do estado continua na Main Thread.
        CoroutineScope(Dispatchers.IO).launch {
            val granted = runCatching {
                PureGMediaNotificationListener.isEnabled(appContext)
            }.getOrDefault(false)
            val sessions = if (granted) {
                val component = PureGMediaNotificationListener.componentName(appContext)
                sessionManager?.let { manager ->
                    runCatching { manager.getActiveSessions(component) }.getOrDefault(emptyList())
                }.orEmpty()
            } else {
                emptyList()
            }
            mainHandler.post { applyPermissionAndSessions(granted, sessions) }
        }
    }

    /**
     * Aplica o resultado da leitura assíncrona (binder calls já feitos em IO).
     * Corre sempre na Main Thread (mainHandler.post).
     */
    private fun applyPermissionAndSessions(
        granted: Boolean,
        sessions: List<MediaController>,
    ) {
        _isListenerPermissionGranted.value = granted

        val manager = sessionManager
        if (!granted || manager == null) {
            unregisterSessionListener()
            clearControllers()
            _nowPlaying.value = null
            return
        }

        val listenerComponent = PureGMediaNotificationListener.componentName(appContext)
        if (!listenerRegistered) {
            runCatching {
                manager.addOnActiveSessionsChangedListener(
                    activeSessionsListener,
                    listenerComponent,
                    mainHandler,
                )
                listenerRegistered = true
            }
        }

        updateControllers(sessions)
    }

    fun syncPermissionAndSessions() {
        val granted = PureGMediaNotificationListener.isEnabled(appContext)
        _isListenerPermissionGranted.value = granted

        val manager = sessionManager
        if (!granted || manager == null) {
            unregisterSessionListener()
            clearControllers()
            _nowPlaying.value = null
            return
        }

        val listenerComponent = PureGMediaNotificationListener.componentName(appContext)
        if (!listenerRegistered) {
            runCatching {
                manager.addOnActiveSessionsChangedListener(
                    activeSessionsListener,
                    listenerComponent,
                    mainHandler,
                )
                listenerRegistered = true
            }
        }

        val sessions = runCatching {
            manager.getActiveSessions(listenerComponent)
        }.getOrDefault(emptyList())

        updateControllers(sessions)
    }

    fun playPause() {
        val controller = selectedController ?: return
        val state = controller.playbackState?.state ?: PlaybackState.STATE_NONE
        runCatching {
            if (NowPlayingSelector.isActivelyPlaying(state)) {
                controller.transportControls.pause()
            } else {
                controller.transportControls.play()
            }
        }
    }

    fun skipToPrevious() {
        runCatching { selectedController?.transportControls?.skipToPrevious() }
    }

    fun skipToNext() {
        runCatching { selectedController?.transportControls?.skipToNext() }
    }

    fun openSourceApp(context: Context): Boolean {
        val controller = selectedController ?: return false
        val sessionSent = runCatching {
            controller.sessionActivity?.send()
            controller.sessionActivity != null
        }.getOrDefault(false)
        if (sessionSent) return true

        val packageManager = context.packageManager
        val launchIntent = packageManager.getLeanbackLaunchIntentForPackage(controller.packageName)
            ?: packageManager.getLaunchIntentForPackage(controller.packageName)
            ?: return false

        return runCatching {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    private fun unregisterSessionListener() {
        val manager = sessionManager
        if (listenerRegistered && manager != null) {
            runCatching { manager.removeOnActiveSessionsChangedListener(activeSessionsListener) }
            listenerRegistered = false
        }
    }

    private fun clearControllers() {
        controllerCallbacks.forEach { (controller, callback) ->
            runCatching { controller.unregisterCallback(callback) }
        }
        controllerCallbacks.clear()
        activeControllers = emptyList()
        selectedController = null
    }

    private fun updateControllers(controllers: List<MediaController>) {
        clearControllers()
        activeControllers = controllers
        controllers.forEach { controller ->
            val callback = object : MediaController.Callback() {
                override fun onMetadataChanged(metadata: MediaMetadata?) {
                    recomputeNowPlaying()
                }

                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    recomputeNowPlaying()
                }

                override fun onSessionDestroyed() {
                    mainHandler.post { syncPermissionAndSessions() }
                }
            }
            controllerCallbacks[controller] = callback
            runCatching { controller.registerCallback(callback, mainHandler) }
        }
        recomputeNowPlaying()
    }

    private fun recomputeNowPlaying() {
        if (activeControllers.isEmpty()) {
            selectedController = null
            _nowPlaying.value = null
            return
        }

        val candidatesWithControllers = activeControllers.map { controller ->
            val metadata = controller.metadata
            val playback = controller.playbackState
            val actions = playback?.actions ?: 0L
            val title = metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            val artworkUri = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ART_URI)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)

            val candidate = MediaSessionCandidate(
                packageName = controller.packageName,
                appLabel = resolveAppLabel(controller.packageName),
                title = title,
                artist = artist,
                artworkUri = artworkUri,
                playbackState = playback?.state ?: PlaybackState.STATE_NONE,
                canSkipPrevious = (actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0L,
                canSkipNext = (actions and PlaybackState.ACTION_SKIP_TO_NEXT) != 0L,
            )
            candidate to controller
        }

        val bestCandidate = NowPlayingSelector.selectBestCandidate(
            candidatesWithControllers.map { it.first },
        )
        if (bestCandidate == null) {
            selectedController = null
            _nowPlaying.value = null
            return
        }

        val matchedController = candidatesWithControllers
            .firstOrNull { it.first === bestCandidate }
            ?.second
        selectedController = matchedController

        val metadata = matchedController?.metadata
        val maxArtworkSize = if (memoryMonitor.readSnapshot().isSystemLowRam) 96 else 128
        val fallbackBitmap = if (bestCandidate.artworkUri.isNullOrBlank()) {
            extractDownsampledArtwork(metadata, maxArtworkSize)
        } else {
            null
        }

        _nowPlaying.value = NowPlayingState(
            packageName = bestCandidate.packageName,
            appLabel = bestCandidate.appLabel,
            title = bestCandidate.title?.takeIf { it.isNotBlank() } ?: bestCandidate.appLabel,
            artist = bestCandidate.artist.orEmpty(),
            artworkUri = bestCandidate.artworkUri,
            artworkBitmap = fallbackBitmap,
            isPlaying = NowPlayingSelector.isActivelyPlaying(bestCandidate.playbackState),
            canSkipPrevious = bestCandidate.canSkipPrevious,
            canSkipNext = bestCandidate.canSkipNext,
        )
    }

    private fun extractDownsampledArtwork(metadata: MediaMetadata?, maxSizePx: Int): Bitmap? {
        val raw = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            ?: return null

        if (raw.width <= maxSizePx && raw.height <= maxSizePx) {
            return raw
        }
        val scale = min(
            maxSizePx.toFloat() / raw.width.toFloat(),
            maxSizePx.toFloat() / raw.height.toFloat(),
        )
        val targetW = max(1, (raw.width * scale).roundToInt())
        val targetH = max(1, (raw.height * scale).roundToInt())
        return runCatching { Bitmap.createScaledBitmap(raw, targetW, targetH, true) }.getOrNull()
    }

    private fun resolveAppLabel(packageName: String): String {
        return runCatching {
            val pm = appContext.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString().trim()
        }.getOrNull().orEmpty().ifEmpty { packageName }
    }
}
