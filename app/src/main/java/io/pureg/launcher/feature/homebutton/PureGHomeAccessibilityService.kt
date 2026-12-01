package io.pureg.launcher.feature.homebutton

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import io.pureg.launcher.MainActivity
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Serviço opcional de acessibilidade para redirecionar o botão Home para a PureG Launcher
 * quando o launcher de origem assume o primeiro plano em boxes Google TV / Android TV,
 * sem ler o conteúdo do ecrã e sem desativar pacotes do sistema.
 */
class PureGHomeAccessibilityService : AccessibilityService() {

    private var cachedHomeComponents: Set<String> = emptySet()
    private var lastCacheRefreshElapsedMs: Long = 0L
    private var lastRedirectElapsedMs: Long = 0L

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

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_HOME)
            putExtra(EXTRA_FROM_HOME_REDIRECT, true)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP,
            )
        }
        runCatching { startActivity(launchIntent) }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        _isConnected.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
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
        private const val REDIRECT_DEBOUNCE_MS = 450L
        private const val HOME_CACHE_TTL_MS = 30_000L

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        @Volatile
        private var suppressUntilElapsedMs: Long = 0L

        fun temporarilyAllowStockHome(durationMs: Long = 5_000L) {
            suppressUntilElapsedMs = SystemClock.elapsedRealtime() + durationMs
        }
    }
}
