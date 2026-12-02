package io.pureg.launcher.feature.homebutton

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import io.pureg.launcher.MainActivity
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Serviço opcional de acessibilidade para:
 * 1) Redirecionar o botão Home para a PureG Launcher em TVs e boxes Android TV / Google TV;
 * 2) Remapear teclas opcionais do comando (ex.: ★ Favorito, teclas coloridas, atalhos),
 * sem ler o conteúdo do ecrã e sem desativar pacotes do sistema.
 */
class PureGHomeAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var cachedHomeComponents: Set<String> = emptySet()
    private var lastCacheRefreshElapsedMs: Long = 0L
    private var lastRedirectElapsedMs: Long = 0L

    private var activeDownKeyStorage: String? = null
    private var longPressTriggeredForActiveKey: Boolean = false
    private var pendingLongPressRunnable: Runnable? = null
    private var pendingSinglePressKeyStorage: String? = null
    private var pendingSinglePressRunnable: Runnable? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        _isConnected.value = true
        refreshHomeComponentsCache(force = true)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return
        }
        if (!LauncherPreferencesRepository.readCachedHomeInterceptEnabled(this)) {
            return
        }

        val now = SystemClock.elapsedRealtime()
        if (now < suppressUntilElapsedMs) {
            return
        }

        refreshHomeComponentsCache(force = false)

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

    override fun onKeyEvent(event: KeyEvent?): Boolean {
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
                keyLearningCallback = null
                mainHandler.post { learner.invoke(keyCode, scanCode) }
            }
            return true
        }

        val mapping = RemoteRemapStore.findMapping(this, keyCode, scanCode)
        if (mapping == null) {
            if (keyCode == KeyEvent.KEYCODE_HOME &&
                LauncherPreferencesRepository.readCachedHomeInterceptEnabled(this) &&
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
        val keyId = mapping.storageKey

        return when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (event.repeatCount == 0) {
                    cancelPendingLongPress()

                    // Se já havia um toque simples pendente para esta mesma tecla -> Duplo Toque!
                    if (pendingSinglePressKeyStorage == keyId && mapping.doubleAction != RemoteKeyAction.Default) {
                        cancelPendingSinglePress()
                        activeDownKeyStorage = null
                        longPressTriggeredForActiveKey = true
                        executeAction(mapping.doubleAction)
                        return true
                    }

                    activeDownKeyStorage = keyId
                    longPressTriggeredForActiveKey = false

                    val hasDouble = mapping.doubleAction != RemoteKeyAction.Default
                    val hasLong = mapping.longAction != RemoteKeyAction.Default

                    if (hasLong) {
                        val runnable = Runnable {
                            if (activeDownKeyStorage == keyId) {
                                longPressTriggeredForActiveKey = true
                                cancelPendingSinglePress()
                                executeAction(mapping.longAction)
                            }
                        }
                        pendingLongPressRunnable = runnable
                        mainHandler.postDelayed(runnable, LONG_PRESS_THRESHOLD_MS)
                    } else if (!hasDouble && mapping.singleAction != RemoteKeyAction.Default) {
                        executeAction(mapping.singleAction)
                        longPressTriggeredForActiveKey = true
                    }
                }
                true
            }
            KeyEvent.ACTION_UP -> {
                cancelPendingLongPress()
                if (activeDownKeyStorage == keyId && !longPressTriggeredForActiveKey) {
                    val hasDouble = mapping.doubleAction != RemoteKeyAction.Default
                    if (hasDouble) {
                        cancelPendingSinglePress()
                        pendingSinglePressKeyStorage = keyId
                        val singleRunnable = Runnable {
                            if (pendingSinglePressKeyStorage == keyId) {
                                pendingSinglePressKeyStorage = null
                                if (mapping.singleAction != RemoteKeyAction.Default) {
                                    executeAction(mapping.singleAction)
                                }
                            }
                        }
                        pendingSinglePressRunnable = singleRunnable
                        mainHandler.postDelayed(singleRunnable, DOUBLE_TAP_WINDOW_MS)
                    } else if (mapping.singleAction != RemoteKeyAction.Default) {
                        executeAction(mapping.singleAction)
                    }
                }
                activeDownKeyStorage = null
                longPressTriggeredForActiveKey = false
                true
            }
            else -> false
        }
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

    private fun executeAction(action: RemoteKeyAction) {
        when (action) {
            RemoteKeyAction.Default -> Unit
            RemoteKeyAction.DisableButton -> Unit // Consome o evento sem fazer nada
            RemoteKeyAction.OpenPureGHome -> launchPureG(extraRoute = ROUTE_HOME)
            RemoteKeyAction.OpenPureGApps -> launchPureG(extraRoute = ROUTE_APPS)
            RemoteKeyAction.OpenPureGSettings -> launchPureG(extraRoute = ROUTE_SETTINGS)
            RemoteKeyAction.OpenScreensaver -> launchPureG(extraRoute = ROUTE_SCREENSAVER)
            is RemoteKeyAction.LaunchApp -> {
                val intent = packageManager.getLeanbackLaunchIntentForPackage(action.packageName)
                    ?: packageManager.getLaunchIntentForPackage(action.packageName)
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { startActivity(intent) }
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
        cancelPendingLongPress()
        cancelPendingSinglePress()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        cancelPendingLongPress()
        cancelPendingSinglePress()
        _isConnected.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cancelPendingLongPress()
        cancelPendingSinglePress()
        _isConnected.value = false
        super.onDestroy()
    }

    private fun refreshHomeComponentsCache(force: Boolean) {
        val now = SystemClock.elapsedRealtime()
        if (!force && (now - lastCacheRefreshElapsedMs) < HOME_CACHE_TTL_MS && cachedHomeComponents.isNotEmpty()) {
            return
        }
        cachedHomeComponents = HomeButtonManager(this).resolveStockHomeComponents()
        lastCacheRefreshElapsedMs = now
    }

    companion object {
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
