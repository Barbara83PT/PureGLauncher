package io.pureg.launcher.feature.homebutton

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import io.pureg.launcher.MainActivity
import io.pureg.launcher.core.coroutines.PureGCoroutineHandlers
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import io.pureg.launcher.feature.apps.AppLaunchHelper
import io.pureg.launcher.feature.updater.PostUpdateRelaunchStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Serviço opcional de acessibilidade para:
 * 1) Redirecionar o botão Home para a PureG Launcher em TVs e boxes Android TV / Google TV;
 * 2) Remapear teclas opcionais do comando (ex.: ★ Favorito / MACRO_1, teclas coloridas, atalhos),
 * sem ler o conteúdo do ecrã e sem desativar pacotes do sistema.
 */
class PureGHomeAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var serviceScope: CoroutineScope? = null
    private val isRefreshingHomeCache = AtomicBoolean(false)

    @Volatile
    private var isServiceActive: Boolean = false

    @Volatile
    private var homeInterceptPrefs: SharedPreferences? = null
    private val homeInterceptPrefsListener =
        SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
            if (key == LauncherPreferencesRepository.HOME_INTERCEPT_CACHE_KEY) {
                cachedHomeInterceptEnabled = prefs.getBoolean(
                    LauncherPreferencesRepository.HOME_INTERCEPT_CACHE_KEY,
                    true,
                )
            }
        }

    @Volatile
    private var cachedHomeComponents: Set<String> = emptySet()

    @Volatile
    private var cachedHomeInterceptEnabled: Boolean = true

    @Volatile
    private var lastCacheRefreshElapsedMs: Long = 0L

    @Volatile
    private var lastRedirectElapsedMs: Long = 0L

    private val keyEventEngine: RemoteKeyEventEngine by lazy {
        RemoteKeyEventEngine(
            nowMs = { SystemClock.elapsedRealtime() },
            postDelayed = { runnable, delayMs -> mainHandler.postDelayed(runnable, delayMs) },
            removeCallbacks = { runnable -> mainHandler.removeCallbacks(runnable) },
            postImmediate = { runnable -> mainHandler.post(runnable) },
            findMapping = { keyCode, scanCode -> RemoteRemapStore.findMappingFromCache(keyCode, scanCode) },
            isHomeInterceptActive = {
                cachedHomeInterceptEnabled && SystemClock.elapsedRealtime() >= suppressUntilElapsedMs
            },
            onExecuteAction = { action, sourceKeyCode -> executeAction(action, sourceKeyCode) },
            onExecuteDefaultFallback = { keyCode -> executeDefaultFallback(keyCode) },
            onRedirectHome = { launchPureG(extraRoute = ROUTE_HOME) },
            longPressThresholdMs = LONG_PRESS_THRESHOLD_MS,
            doubleTapWindowMs = DOUBLE_TAP_WINDOW_MS,
            redirectDebounceMs = REDIRECT_DEBOUNCE_MS,
            learningUpSwallowTimeoutMs = LEARNING_UP_SWALLOW_TIMEOUT_MS,
        )
    }

    /**
     * Nunca deixar escapar exceções: uma exceção aqui coloca o serviço em `crashedServices`
     * do AccessibilityManagerService e o Android deixa de o religar após uma atualização.
     */
    override fun onServiceConnected() {
        runCatching { super.onServiceConnected() }
            .onFailure { Log.w(TAG, "onServiceConnected(super) falhou", it) }
        runCatching {
            val info = serviceInfo
            if (info != null && (info.flags and AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS) == 0) {
                info.flags = info.flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
                serviceInfo = info
            }
        }.onFailure { Log.w(TAG, "FLAG_REQUEST_FILTER_KEY_EVENTS falhou", it) }
        isServiceActive = true
        _isConnected.value = true
        ensureServiceScope()
        registerHomeInterceptListenerAsync()
        preloadCachesAsync()
        ensureServiceScope().launch {
            runCatching { PostUpdateRelaunchStore.tryRelaunchIfPending(this@PureGHomeAccessibilityService) }
                .onFailure { Log.w(TAG, "tryRelaunchIfPending falhou", it) }
        }
        runCatching { refreshHomeComponentsCacheAsync(force = true) }
            .onFailure { Log.w(TAG, "refreshHomeComponentsCache falhou", it) }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Blindagem total: qualquer exceção aqui é fatal para o serviço (crashedServices),
        // e o Android TV 14 não o religa sozinho depois de uma atualização do APK.
        runCatching { handleAccessibilityEvent(event) }
            .onFailure { Log.w(TAG, "onAccessibilityEvent falhou", it) }
    }

    private fun handleAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return
        }
        if (!cachedHomeInterceptEnabled) {
            return
        }

        val now = SystemClock.elapsedRealtime()
        if (now < suppressUntilElapsedMs) {
            return
        }

        val pkgName = event.packageName?.toString()
        val className = event.className?.toString()
        if (!HomeButtonServiceParser.isRelevantWindowPackage(pkgName, packageName)) {
            return
        }

        refreshHomeComponentsCacheAsync(force = false)

        if (!HomeButtonServiceParser.isStockLauncherHomeEvent(
                packageName = pkgName,
                className = className,
                resolvedHomeComponents = cachedHomeComponents,
                selfPackageName = packageName,
            )
        ) {
            return
        }

        launchPureG(extraRoute = null)
    }

    override fun onKeyEvent(event: KeyEvent?): Boolean =
        runCatching {
            if (event == null) return@runCatching false
            keyEventEngine.setKeyLearningCallback(keyLearningCallback)
            val consumed = keyEventEngine.onKeyEvent(
                action = event.action,
                keyCode = event.keyCode,
                scanCode = event.scanCode,
                repeatCount = event.repeatCount,
            )
            // Se o learner foi consumido durante este evento, limpa também o campo estático
            if (consumed && keyLearningCallback != null && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                keyLearningCallback = null
            }
            consumed
        }.onFailure { Log.w(TAG, "onKeyEvent falhou", it) }
            .getOrDefault(false)

    private fun executeAction(action: RemoteKeyAction, sourceKeyCode: Int) {
        when (action) {
            RemoteKeyAction.Default -> executeDefaultFallback(sourceKeyCode)
            RemoteKeyAction.DisableButton -> Unit // Consome o evento sem fazer nada
            RemoteKeyAction.OpenPureGHome -> launchPureG(extraRoute = ROUTE_HOME)
            RemoteKeyAction.OpenPureGApps -> launchPureG(extraRoute = ROUTE_APPS)
            RemoteKeyAction.OpenPureGSettings -> launchPureG(extraRoute = ROUTE_SETTINGS)
            RemoteKeyAction.OpenScreensaver -> launchPureG(extraRoute = ROUTE_SCREENSAVER)
            is RemoteKeyAction.LaunchApp -> {
                if (action.packageName == packageName) {
                    launchPureG(extraRoute = ROUTE_HOME)
                } else {
                    AppLaunchHelper.launchPackage(this, action.packageName)
                }
            }
        }
    }

    private fun executeDefaultFallback(keyCode: Int) {
        when (keyCode) {
            KeyEvent.KEYCODE_HOME -> {
                if (cachedHomeInterceptEnabled &&
                    SystemClock.elapsedRealtime() >= suppressUntilElapsedMs
                ) {
                    launchPureG(extraRoute = ROUTE_HOME)
                } else {
                    performGlobalAction(GLOBAL_ACTION_HOME)
                }
            }
            KeyEvent.KEYCODE_APP_SWITCH -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            KeyEvent.KEYCODE_SETTINGS -> {
                runCatching {
                    startActivity(
                        Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }
            KeyEvent.KEYCODE_ASSIST, KeyEvent.KEYCODE_VOICE_ASSIST -> {
                runCatching {
                    startActivity(
                        Intent(Intent.ACTION_ASSIST).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }
            KeyEvent.KEYCODE_VOLUME_MUTE, KeyEvent.KEYCODE_MUTE -> {
                runCatching {
                    val audio = getSystemService(AUDIO_SERVICE) as? AudioManager
                    audio?.adjustVolume(AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI)
                }
            }
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE,
            KeyEvent.KEYCODE_MEDIA_NEXT,
            KeyEvent.KEYCODE_MEDIA_PREVIOUS,
            KeyEvent.KEYCODE_MEDIA_STOP,
            -> {
                runCatching {
                    val audio = getSystemService(AUDIO_SERVICE) as? AudioManager
                    audio?.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
                    audio?.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
                }
            }
        }
    }

    private fun launchPureG(extraRoute: String?) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRedirectElapsedMs < REDIRECT_DEBOUNCE_MS) {
            return
        }
        lastRedirectElapsedMs = now
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_HOME)
            putExtra(EXTRA_FROM_HOME_REDIRECT, true)
            if (extraRoute != null) {
                putExtra(EXTRA_REMAP_ROUTE, extraRoute)
            }
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP,
            )
        }
        runCatching { startActivity(launchIntent) }
    }

    override fun onInterrupt() {
        runCatching {
            keyEventEngine.reset()
        }.onFailure { Log.w(TAG, "onInterrupt falhou", it) }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        isServiceActive = false
        runCatching {
            keyLearningCallback = null
            keyEventEngine.setKeyLearningCallback(null)
            keyEventEngine.reset()
            mainHandler.removeCallbacksAndMessages(null)
            unregisterHomeInterceptListener()
            serviceScope?.cancel()
            serviceScope = null
        }.onFailure { Log.w(TAG, "onUnbind cleanup falhou", it) }
        _isConnected.value = false
        return runCatching { super.onUnbind(intent) }.getOrDefault(false)
    }

    override fun onDestroy() {
        isServiceActive = false
        runCatching {
            keyLearningCallback = null
            keyEventEngine.setKeyLearningCallback(null)
            keyEventEngine.reset()
            mainHandler.removeCallbacksAndMessages(null)
            unregisterHomeInterceptListener()
            serviceScope?.cancel()
            serviceScope = null
        }.onFailure { Log.w(TAG, "onDestroy cleanup falhou", it) }
        _isConnected.value = false
        runCatching { super.onDestroy() }
    }

    private fun ensureServiceScope(): CoroutineScope {
        val current = serviceScope
        if (current != null) return current
        return CoroutineScope(
            SupervisorJob() + Dispatchers.IO + PureGCoroutineHandlers.defaultHandler(TAG),
        ).also { serviceScope = it }
    }

    private fun registerHomeInterceptListenerAsync() {
        ensureServiceScope().launch {
            runCatching {
                val prefs = getSharedPreferences(
                    LauncherPreferencesRepository.LOCALE_CACHE_NAME,
                    Context.MODE_PRIVATE,
                )
                cachedHomeInterceptEnabled = prefs.getBoolean(
                    LauncherPreferencesRepository.HOME_INTERCEPT_CACHE_KEY,
                    true,
                )
                if (!isServiceActive) return@launch
                homeInterceptPrefs?.unregisterOnSharedPreferenceChangeListener(homeInterceptPrefsListener)
                prefs.registerOnSharedPreferenceChangeListener(homeInterceptPrefsListener)
                homeInterceptPrefs = prefs
                if (!isServiceActive) {
                    unregisterHomeInterceptListener()
                }
            }.onFailure { Log.w(TAG, "registerHomeInterceptListenerAsync falhou", it) }
        }
    }

    private fun unregisterHomeInterceptListener() {
        homeInterceptPrefs?.unregisterOnSharedPreferenceChangeListener(homeInterceptPrefsListener)
        homeInterceptPrefs = null
    }

    private fun preloadCachesAsync() {
        ensureServiceScope().launch {
            runCatching { LauncherPreferencesRepository.setAccessibilityWasConnectedSync(this@PureGHomeAccessibilityService, true) }
            runCatching { RemoteRemapStore.preload(this@PureGHomeAccessibilityService) }
        }
    }

    private fun refreshHomeComponentsCacheAsync(force: Boolean) {
        val now = SystemClock.elapsedRealtime()
        if (!HomeButtonServiceParser.isCacheRefreshDue(
                force = force,
                lastRefreshElapsedMs = lastCacheRefreshElapsedMs,
                nowElapsedMs = now,
                ttlMs = HOME_CACHE_TTL_MS,
            )
        ) {
            return
        }
        if (!isRefreshingHomeCache.compareAndSet(false, true)) return
        lastCacheRefreshElapsedMs = now
        ensureServiceScope().launch {
            try {
                cachedHomeComponents = HomeButtonManager(this@PureGHomeAccessibilityService)
                    .resolveStockHomeComponents()
            } catch (t: Throwable) {
                Log.w(TAG, "resolveStockHomeComponents assíncrono falhou", t)
            } finally {
                isRefreshingHomeCache.set(false)
            }
        }
    }

    companion object {
        private const val TAG = "PureGA11y"
        const val EXTRA_FROM_HOME_REDIRECT = "extra_from_home_redirect"
        const val EXTRA_REMAP_ROUTE = "extra_remap_route"
        const val ROUTE_HOME = "home"
        const val ROUTE_APPS = "apps"
        const val ROUTE_SETTINGS = "settings"
        const val ROUTE_SCREENSAVER = "screensaver"

        private const val REDIRECT_DEBOUNCE_MS = 450L
        private const val HOME_CACHE_TTL_MS = 30_000L
        private const val LONG_PRESS_THRESHOLD_MS = 480L
        private const val DOUBLE_TAP_WINDOW_MS = 300L
        private const val LEARNING_UP_SWALLOW_TIMEOUT_MS = 2_000L

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        @Volatile
        private var suppressUntilElapsedMs: Long = 0L

        @Volatile
        private var keyLearningCallback: ((keyCode: Int, scanCode: Int) -> Unit)? = null

        fun temporarilyAllowStockHome(durationMs: Long = 5_000L) {
            suppressUntilElapsedMs = SystemClock.elapsedRealtime() + durationMs
        }

        fun setKeyLearningCallback(callback: ((keyCode: Int, scanCode: Int) -> Unit)?) {
            keyLearningCallback = callback
        }
    }
}
