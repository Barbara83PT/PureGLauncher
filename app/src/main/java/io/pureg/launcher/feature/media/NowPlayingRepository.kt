package io.pureg.launcher.feature.media

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import io.pureg.launcher.core.coroutines.PureGCoroutineHandlers
import io.pureg.launcher.core.performance.DeviceMemoryMonitor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal data class ArtworkCacheKey(
    val packageName: String,
    val title: String,
    val artist: String,
    val generationId: Int,
    val maxSizePx: Int,
)

/**
 * Cache leve de 1 entrada para o último `Bitmap` escalado da capa multimédia,
 * evitando alocações e recomposições repetidas quando o `MediaMetadata` não mudou.
 */
internal class ScaledArtworkCache<T : Any> {
    private var lastKey: ArtworkCacheKey? = null
    private var lastValue: T? = null

    fun getOrCompute(key: ArtworkCacheKey, compute: () -> T?): T? {
        val cached = lastValue
        if (lastKey == key && cached != null) {
            return cached
        }
        val computed = compute()
        if (computed != null) {
            lastKey = key
            lastValue = computed
        } else {
            lastKey = null
            lastValue = null
        }
        return computed
    }

    fun clear() {
        lastKey = null
        lastValue = null
    }
}

/**
 * Núcleo puro de coordenação/serialização (testável em JVM) que garante execução estritamente
 * sequencial de sincronizações de sessões multimédia e cache de labels de pacotes sem corridas.
 */
internal class NowPlayingSyncCoordinator(
    private val labelResolver: (String) -> String,
) {
    private val mutex = Mutex()
    private val labelCache = ConcurrentHashMap<String, String>()

    suspend fun <T> runSerialized(block: suspend () -> T): T = mutex.withLock { block() }

    fun resolveCachedLabel(packageName: String): String {
        val clean = packageName.trim()
        if (clean.isEmpty()) return ""
        return labelCache.getOrPut(clean) {
            runCatching { labelResolver(clean).trim() }.getOrNull().orEmpty().ifEmpty { clean }
        }
    }

    fun clearLabelCache() {
        labelCache.clear()
    }

    companion object {
        fun computeDownscaledDimensions(
            srcWidth: Int,
            srcHeight: Int,
            maxSizePx: Int,
        ): Pair<Int, Int>? {
            if (srcWidth <= 0 || srcHeight <= 0 || maxSizePx <= 0) return null
            if (srcWidth <= maxSizePx && srcHeight <= maxSizePx) {
                return srcWidth to srcHeight
            }
            val scale = min(
                maxSizePx.toFloat() / srcWidth.toFloat(),
                maxSizePx.toFloat() / srcHeight.toFloat(),
            )
            val targetW = max(1, (srcWidth * scale).roundToInt())
            val targetH = max(1, (srcHeight * scale).roundToInt())
            return targetW to targetH
        }
    }
}

/**
 * Estratégia determinística e testável em JVM para abrir a aplicação fonte da ilha «Tocar Agora».
 * No Android 14+ (API 34+), lançar via `Activity` visível evita `BAL_BLOCK` em `PendingIntent`.
 */
internal object NowPlayingSourceLauncher {
    fun launch(
        hasPackageLaunchIntent: Boolean,
        tryDirectLaunch: () -> Boolean,
        hasSessionActivity: Boolean,
        trySessionActivityLaunch: () -> Boolean,
    ): Boolean {
        if (hasPackageLaunchIntent && tryDirectLaunch()) {
            return true
        }
        if (hasSessionActivity && trySessionActivityLaunch()) {
            return true
        }
        return false
    }
}

/**
 * Observa sessões ativas do sistema via [MediaSessionManager] e fornece
 * controlos universais (Play/Pause, Anterior, Seguinte, Abrir App).
 *
 * Auditoria [ALTO-01]: todo o acesso a coleções mutáveis (`activeControllers`,
 * `controllerCallbacks`, `listenerRegistered`), bem como chamadas a `PackageManager`,
 * `ActivityManager` e `Bitmap.createScaledBitmap`, corre estritamente serializado
 * num dispatcher de fundo fora da Main Thread (zero condições de corrida e zero jank).
 */
class NowPlayingRepository(
    context: Context,
    private val memoryMonitor: DeviceMemoryMonitor,
    workerDispatcher: CoroutineDispatcher = defaultWorkerDispatcher(),
    exceptionHandler: CoroutineExceptionHandler = PureGCoroutineHandlers.defaultHandler("NowPlaying"),
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val sessionManager =
        appContext.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager

    private val closed = AtomicBoolean(false)
    private val workerScope = CoroutineScope(SupervisorJob() + workerDispatcher + exceptionHandler)
    private val coordinator = NowPlayingSyncCoordinator { pkg ->
        val pm = appContext.packageManager
        val info = pm.getApplicationInfo(pkg, 0)
        pm.getApplicationLabel(info).toString().trim()
    }

    private val _nowPlaying = MutableStateFlow<NowPlayingState?>(null)
    val nowPlaying: StateFlow<NowPlayingState?> = _nowPlaying.asStateFlow()

    private val _isListenerPermissionGranted = MutableStateFlow(false)
    val isListenerPermissionGranted: StateFlow<Boolean> = _isListenerPermissionGranted.asStateFlow()

    // Acesso exclusivo dentro de coordinator.runSerialized (workerDispatcher)
    private var activeControllers: List<MediaController> = emptyList()
    private var listenerRegistered = false
    private val controllerCallbacks = mutableMapOf<MediaController, MediaController.Callback>()
    private val artworkCache = ScaledArtworkCache<Bitmap>()

    @Volatile
    private var selectedController: MediaController? = null

    @Volatile
    private var cachedMaxArtworkSizePx: Int? = null

    private val activeSessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        if (closed.get()) return@OnActiveSessionsChangedListener
        val snapshot = controllers.orEmpty()
        workerScope.launch {
            if (closed.get()) return@launch
            coordinator.runSerialized {
                if (closed.get()) return@runSerialized
                updateControllersLocked(snapshot)
            }
        }
    }

        init {
        PureGMediaNotificationListener.setConnectionListener { connected ->
            if (closed.get()) return@setConnectionListener
            if (connected) {
                _isListenerPermissionGranted.value = true
            }
            syncPermissionAndSessions()
        }
        // Auditoria A2 + ALTO-01: leitura de permissões e sessões corre integralmente fora da Main Thread.
        syncPermissionAndSessions()
    }

    /**
     * Liberta de forma idempotente e simétrica o listener estático, listeners de sessões
     * e o scope de fundo (PERF-14).
     */
    fun close() {
        if (!closed.compareAndSet(false, true)) return
        PureGMediaNotificationListener.setConnectionListener(null)
        mainHandler.removeCallbacksAndMessages(null)
        _nowPlaying.value = null
        workerScope.launch {
            try {
                coordinator.runSerialized {
                    unregisterSessionListenerLocked()
                    clearControllersLocked()
                    artworkCache.clear()
                    coordinator.clearLabelCache()
                }
            } finally {
                workerScope.cancel()
            }
        }
    }

    /**
     * Invalida a cache de rótulos de aplicações (ex.: após `ACTION_LOCALE_CHANGED`) e
     * recalcula o estado multimédia atual para refletir o novo idioma sem esperar por outra música.
     */
    fun invalidateLabelCacheAndRefresh() {
        coordinator.clearLabelCache()
        if (!closed.get()) {
            scheduleRecompute()
        }
    }

    /**
     * Sincroniza permissões e sessões ativas de forma 100% assíncrona e serializada fora da Main Thread.
     * Seguro de invocar simultaneamente a partir de `Dispatchers.IO`, Main Thread ou callbacks de sistema.
     */
    fun syncPermissionAndSessions() {
        if (closed.get()) return
        workerScope.launch {
            try {
                coordinator.runSerialized {
                    syncPermissionAndSessionsLocked()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Falhas transitórias de Binder/MediaSession não derrubam o observador
            }
        }
    }

    private fun syncPermissionAndSessionsLocked() {
        if (closed.get()) return
        val granted = runCatching {
            PureGMediaNotificationListener.isEnabled(appContext)
        }.getOrDefault(false)
        _isListenerPermissionGranted.value = granted

        val manager = sessionManager
        if (!granted || manager == null) {
            unregisterSessionListenerLocked()
            clearControllersLocked()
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

        updateControllersLocked(sessions)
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
        val packageManager = context.packageManager
        val pkg = controller.packageName.trim()
        val launchIntent = if (pkg.isNotEmpty()) {
            packageManager.getLeanbackLaunchIntentForPackage(pkg)
                ?: packageManager.getLaunchIntentForPackage(pkg)
        } else {
            null
        }
        val sessionActivity = controller.sessionActivity

        return NowPlayingSourceLauncher.launch(
            hasPackageLaunchIntent = launchIntent != null,
            tryDirectLaunch = {
                val targetIntent = launchIntent ?: return@launch false
                runCatching {
                    targetIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(targetIntent)
                    true
                }.getOrDefault(false)
            },
            hasSessionActivity = sessionActivity != null,
            trySessionActivityLaunch = {
                val pendingIntent = sessionActivity ?: return@launch false
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        @Suppress("DEPRECATION")
                        val options = ActivityOptions.makeBasic()
                            .setPendingIntentBackgroundActivityStartMode(
                                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
                            )
                            .toBundle()
                        pendingIntent.send(context, 0, null, null, null, null, options)
                    } else {
                        pendingIntent.send()
                    }
                    true
                }.getOrDefault(false)
            },
        )
    }

    private fun unregisterSessionListenerLocked() {
        val manager = sessionManager
        if (listenerRegistered && manager != null) {
            runCatching { manager.removeOnActiveSessionsChangedListener(activeSessionsListener) }
            listenerRegistered = false
        }
    }

    private fun clearControllersLocked() {
        controllerCallbacks.forEach { (controller, callback) ->
            runCatching { controller.unregisterCallback(callback) }
        }
        controllerCallbacks.clear()
        activeControllers = emptyList()
        selectedController = null
    }

    private fun updateControllersLocked(controllers: List<MediaController>) {
        if (closed.get()) return
        clearControllersLocked()
        activeControllers = controllers
        controllers.forEach { controller ->
            val callback = object : MediaController.Callback() {
                override fun onMetadataChanged(metadata: MediaMetadata?) {
                    if (!closed.get()) scheduleRecompute()
                }

                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    if (!closed.get()) scheduleRecompute()
                }

                override fun onSessionDestroyed() {
                    if (!closed.get()) syncPermissionAndSessions()
                }
            }
            controllerCallbacks[controller] = callback
            runCatching { controller.registerCallback(callback, mainHandler) }
        }
        recomputeNowPlayingLocked()
    }

    private fun scheduleRecompute() {
        if (closed.get()) return
        workerScope.launch {
            if (closed.get()) return@launch
            try {
                coordinator.runSerialized {
                    if (closed.get()) return@runSerialized
                    recomputeNowPlayingLocked()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Ignora erros transitórios de sessão destruída durante recomputação
            }
        }
    }

    private fun recomputeNowPlayingLocked() {
        if (closed.get()) return
        if (activeControllers.isEmpty()) {
            selectedController = null
            artworkCache.clear()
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
                appLabel = coordinator.resolveCachedLabel(controller.packageName),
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
            artworkCache.clear()
            _nowPlaying.value = null
            return
        }

        val matchedController = candidatesWithControllers
            .firstOrNull { it.first === bestCandidate }
            ?.second
        selectedController = matchedController

        val metadata = matchedController?.metadata
        val maxArtworkSize = resolveMaxArtworkSizePx()
        val resolvedTitle = bestCandidate.title?.takeIf { it.isNotBlank() } ?: bestCandidate.appLabel
        val resolvedArtist = bestCandidate.artist.orEmpty()
        val fallbackBitmap = if (bestCandidate.artworkUri.isNullOrBlank()) {
            extractDownsampledArtwork(
                packageName = bestCandidate.packageName,
                title = resolvedTitle,
                artist = resolvedArtist,
                metadata = metadata,
                maxSizePx = maxArtworkSize,
            )
        } else {
            artworkCache.clear()
            null
        }

        _nowPlaying.value = NowPlayingState(
            packageName = bestCandidate.packageName,
            appLabel = bestCandidate.appLabel,
            title = resolvedTitle,
            artist = resolvedArtist,
            artworkUri = bestCandidate.artworkUri,
            artworkBitmap = fallbackBitmap,
            isPlaying = NowPlayingSelector.isActivelyPlaying(bestCandidate.playbackState),
            canSkipPrevious = bestCandidate.canSkipPrevious,
            canSkipNext = bestCandidate.canSkipNext,
        )
    }

    private fun resolveMaxArtworkSizePx(): Int {
        cachedMaxArtworkSizePx?.let { return it }
        val computed = if (runCatching { memoryMonitor.readSnapshot().isSystemLowRam }.getOrDefault(false)) {
            96
        } else {
            128
        }
        cachedMaxArtworkSizePx = computed
        return computed
    }

    private fun extractDownsampledArtwork(
        packageName: String,
        title: String,
        artist: String,
        metadata: MediaMetadata?,
        maxSizePx: Int,
    ): Bitmap? {
        val raw = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        if (raw == null) {
            artworkCache.clear()
            return null
        }

        val cacheKey = ArtworkCacheKey(
            packageName = packageName,
            title = title,
            artist = artist,
            generationId = raw.generationId,
            maxSizePx = maxSizePx,
        )
        return artworkCache.getOrCompute(cacheKey) {
            val dims = NowPlayingSyncCoordinator.computeDownscaledDimensions(
                srcWidth = raw.width,
                srcHeight = raw.height,
                maxSizePx = maxSizePx,
            ) ?: return@getOrCompute null
            val (targetW, targetH) = dims
            if (targetW == raw.width && targetH == raw.height) {
                raw
            } else {
                runCatching { Bitmap.createScaledBitmap(raw, targetW, targetH, true) }.getOrNull()
            }
        }
    }

    companion object {
        @OptIn(ExperimentalCoroutinesApi::class)
        private fun defaultWorkerDispatcher(): CoroutineDispatcher =
            Dispatchers.IO.limitedParallelism(1)
    }
}
