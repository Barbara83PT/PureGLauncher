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
    private var lastRedirectElapsedMs: Long = 0L

    private var activeDownMapping: RemoteKeyMapping? = null
    private var activeDownKeyStorage: String? = null
    private var activeDownKeyCode: Int = KeyEvent.KEYCODE_UNKNOWN
    private var activeDownScanCode: Int = 0
    private var longPressTriggeredForActiveKey: Boolean = false
    private var pendingLongPressRunnable: Runnable? = null
    private var pendingSinglePressKeyStorage: String? = null
    private var pendingSinglePressRunnable: Runnable? = null

    private var swallowLearningUpKeyCode: Int? = null
    private var swallowLearningUpScanCode: Int? = null
    private var swallowLearningExpiresAtMs: Long = 0L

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
        _isConnected.value = true
        ensureServiceScope()
        registerHomeInterceptListenerAsync()
        preloadCachesAsync()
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

        refreshHomeComponentsCacheAsync(force = false)

        val pkgName = event.packageName?.toString()
        val className = event.className?.toString()
        if (!HomeButtonServiceParser.isStockLauncherHomeEvent(
                packageName = pkgName,
                className = className,
                resolvedHomeComponents = cachedHomeComponents,
                selfPackageName = packageName,
            )
        ) {
            return
        }

        if (now - lastRedirectElapsedMs < REDIRECT_DEBOUNCE_MS) {
            return
        }
        lastRedirectElapsedMs = now

        launchPureG(extraRoute = null)
    }

    override fun onKeyEvent(event: KeyEvent?): Boolean =
        runCatching { handleKeyEvent(event) }
            .onFailure { Log.w(TAG, "onKeyEvent falhou", it) }
            .getOrDefault(false)

    private fun handleKeyEvent(event: KeyEvent?): Boolean {
        if (event == null) return false
        val keyCode = event.keyCode
        val scanCode = event.scanCode

        // Nunca intercetar teclas vitais de navegação/energia
        if (RemoteRemapStore.isProtectedKeyCode(keyCode)) {
            return false
        }

        // Modo de deteção/aprendizagem de tecla no ecrã de Remapeamento
        val learner = keyLearningCallback
        if (learner != null) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                swallowLearningUpKeyCode = keyCode
                swallowLearningUpScanCode = scanCode
                swallowLearningExpiresAtMs = SystemClock.elapsedRealtime() + LEARNING_UP_SWALLOW_TIMEOUT_MS
                keyLearningCallback = null
                mainHandler.post { learner.invoke(keyCode, scanCode) }
            }
            return true
        }

        // Absorve o ACTION_UP (e repetições) da tecla recém-aprendida para não abrir apps de streaming/sistema
        val pendingSwallowKc = swallowLearningUpKeyCode
        if (pendingSwallowKc != null) {
            if (SystemClock.elapsedRealtime() > swallowLearningExpiresAtMs) {
                clearLearningSwallow()
            } else {
                val pendingSwallowSc = swallowLearningUpScanCode ?: 0
                val matchesKey = if (pendingSwallowKc != KeyEvent.KEYCODE_UNKNOWN) {
                    keyCode == pendingSwallowKc
                } else {
                    pendingSwallowSc > 0 && scanCode == pendingSwallowSc
                }
                if (matchesKey) {
                    if (event.action == KeyEvent.ACTION_UP) {
                        clearLearningSwallow()
                    }
                    return true
                }
            }
        }

        val mapping = if (event.action == KeyEvent.ACTION_UP && activeDownMapping != null &&
            isMatchingActiveDownKey(keyCode, scanCode)
        ) {
            activeDownMapping
        } else {
            RemoteRemapStore.findMappingFromCache(keyCode, scanCode)
        }

        val hasAnyCustomAction = mapping != null && (
            mapping.singleAction != RemoteKeyAction.Default ||
                mapping.doubleAction != RemoteKeyAction.Default ||
                mapping.longAction != RemoteKeyAction.Default
            )

        if (!hasAnyCustomAction) {
            if (keyCode == KeyEvent.KEYCODE_HOME &&
                cachedHomeInterceptEnabled &&
                SystemClock.elapsedRealtime() >= suppressUntilElapsedMs
            ) {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastRedirectElapsedMs >= REDIRECT_DEBOUNCE_MS) {
                        lastRedirectElapsedMs = now
                        launchPureG(extraRoute = ROUTE_HOME)
                    }
                }
                return true
            }
            return false
        }
        val activeMapping = mapping ?: return false
        val keyId = activeMapping.storageKey

        return when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (event.repeatCount == 0) {
                    cancelPendingLongPress()

                    // Se outro botão diferente foi premido durante a janela de duplo toque, executa logo o pendente
                    if (pendingSinglePressKeyStorage != null && pendingSinglePressKeyStorage != keyId) {
                        flushPendingSinglePressNow()
                    }

                    // Se já havia um toque simples pendente para esta mesma tecla -> Duplo Toque!
                    if (pendingSinglePressKeyStorage == keyId && activeMapping.doubleAction != RemoteKeyAction.Default) {
                        cancelPendingSinglePress()
                        clearActiveDown()
                        longPressTriggeredForActiveKey = true
                        executeAction(activeMapping.doubleAction, activeMapping.keyCode)
                        return true
                    }

                    activeDownMapping = activeMapping
                    activeDownKeyStorage = keyId
                    activeDownKeyCode = keyCode
                    activeDownScanCode = scanCode
                    longPressTriggeredForActiveKey = false

                    val hasDouble = activeMapping.doubleAction != RemoteKeyAction.Default
                    val hasLong = activeMapping.longAction != RemoteKeyAction.Default

                    if (hasLong) {
                        val runnable = Runnable {
                            if (activeDownKeyStorage == keyId) {
                                longPressTriggeredForActiveKey = true
                                cancelPendingSinglePress()
                                executeAction(activeMapping.longAction, activeMapping.keyCode)
                            }
                        }
                        pendingLongPressRunnable = runnable
                        mainHandler.postDelayed(runnable, LONG_PRESS_THRESHOLD_MS)
                    } else if (!hasDouble && activeMapping.singleAction != RemoteKeyAction.Default) {
                        executeAction(activeMapping.singleAction, activeMapping.keyCode)
                        longPressTriggeredForActiveKey = true
                    }
                }
                true
            }
            KeyEvent.ACTION_UP -> {
                cancelPendingLongPress()
                if (activeDownKeyStorage == keyId && !longPressTriggeredForActiveKey) {
                    val hasDouble = activeMapping.doubleAction != RemoteKeyAction.Default
                    if (hasDouble) {
                        cancelPendingSinglePress()
                        pendingSinglePressKeyStorage = keyId
                        val singleRunnable = Runnable {
                            if (pendingSinglePressKeyStorage == keyId) {
                                pendingSinglePressKeyStorage = null
                                pendingSinglePressRunnable = null
                                executeSingleActionOrFallback(activeMapping)
                            }
                        }
                        pendingSinglePressRunnable = singleRunnable
                        mainHandler.postDelayed(singleRunnable, DOUBLE_TAP_WINDOW_MS)
                    } else {
                        executeSingleActionOrFallback(activeMapping)
                    }
                }
                clearActiveDown()
                longPressTriggeredForActiveKey = false
                true
            }
            else -> false
        }
    }

    private fun isMatchingActiveDownKey(keyCode: Int, scanCode: Int): Boolean {
        if (activeDownKeyCode != KeyEvent.KEYCODE_UNKNOWN && keyCode == activeDownKeyCode) {
            return true
        }
        if (activeDownScanCode > 0 && scanCode == activeDownScanCode) {
            return true
        }
        return keyCode == KeyEvent.KEYCODE_UNKNOWN && activeDownMapping != null
    }

    private fun clearActiveDown() {
        activeDownMapping = null
        activeDownKeyStorage = null
        activeDownKeyCode = KeyEvent.KEYCODE_UNKNOWN
        activeDownScanCode = 0
    }

    private fun clearLearningSwallow() {
        swallowLearningUpKeyCode = null
        swallowLearningUpScanCode = null
        swallowLearningExpiresAtMs = 0L
    }

    private fun cancelPendingLongPress() {
        pendingLongPressRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingLongPressRunnable = null
    }

    private fun cancelPendingSinglePress() {
        pendingSinglePressRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingSinglePressRunnable = null
        pendingSinglePressKeyStorage = null
    }

    private fun flushPendingSinglePressNow() {
        val runnable = pendingSinglePressRunnable ?: return
        mainHandler.removeCallbacks(runnable)
        pendingSinglePressRunnable = null
        runnable.run()
        pendingSinglePressKeyStorage = null
    }

    private fun executeSingleActionOrFallback(mapping: RemoteKeyMapping) {
        if (mapping.singleAction != RemoteKeyAction.Default) {
            executeAction(mapping.singleAction, mapping.keyCode)
        } else {
            executeDefaultFallback(mapping.keyCode)
        }
    }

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
            cancelPendingLongPress()
            cancelPendingSinglePress()
            clearActiveDown()
            clearLearningSwallow()
        }.onFailure { Log.w(TAG, "onInterrupt falhou", it) }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        runCatching {
            cancelPendingLongPress()
            cancelPendingSinglePress()
            clearActiveDown()
            clearLearningSwallow()
            unregisterHomeInterceptListener()
            serviceScope?.cancel()
            serviceScope = null
        }.onFailure { Log.w(TAG, "onUnbind cleanup falhou", it) }
        _isConnected.value = false
        return runCatching { super.onUnbind(intent) }.getOrDefault(false)
    }

    override fun onDestroy() {
        runCatching {
            cancelPendingLongPress()
            cancelPendingSinglePress()
            clearActiveDown()
            clearLearningSwallow()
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
                homeInterceptPrefs?.unregisterOnSharedPreferenceChangeListener(homeInterceptPrefsListener)
                prefs.registerOnSharedPreferenceChangeListener(homeInterceptPrefsListener)
                homeInterceptPrefs = prefs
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
        if (!force && (now - lastCacheRefreshElapsedMs) < HOME_CACHE_TTL_MS && cachedHomeComponents.isNotEmpty()) {
            return
        }
        if (!isRefreshingHomeCache.compareAndSet(false, true)) return
        ensureServiceScope().launch {
            try {
                cachedHomeComponents = HomeButtonManager(this@PureGHomeAccessibilityService)
                    .resolveStockHomeComponents()
                lastCacheRefreshElapsedMs = SystemClock.elapsedRealtime()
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
