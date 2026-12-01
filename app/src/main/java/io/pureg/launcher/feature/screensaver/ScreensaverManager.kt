package io.pureg.launcher.feature.screensaver

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Gere a deteção e ativação do [PureGDreamService] como protetor de ecrã do sistema.
 */
class ScreensaverManager(context: Context) {
    private val appContext = context.applicationContext

    fun dreamComponent(): ComponentName {
        return ComponentName(appContext, PureGDreamService::class.java)
    }

    fun isSelectedAsSystemDream(): Boolean {
        val current = runCatching {
            Settings.Secure.getString(appContext.contentResolver, KEY_SCREENSAVER_COMPONENTS)
        }.getOrNull().orEmpty()

        if (current.isBlank()) return false
        val component = dreamComponent()
        val full = component.flattenToString()
        val short = component.flattenToShortString()
        return current.split(',').any { entry ->
            val trimmed = entry.trim()
            trimmed.equals(full, ignoreCase = true) || trimmed.equals(short, ignoreCase = true)
        }
    }

    fun applyAsSystemDream(): Boolean {
        val granted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.WRITE_SECURE_SETTINGS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return false

        return runCatching {
            val resolver = appContext.contentResolver
            Settings.Secure.putInt(resolver, KEY_SCREENSAVER_ENABLED, 1)
            Settings.Secure.putInt(resolver, KEY_SCREENSAVER_ACTIVATE_ON_SLEEP, 1)
            Settings.Secure.putString(
                resolver,
                KEY_SCREENSAVER_COMPONENTS,
                dreamComponent().flattenToString(),
            )
            true
        }.getOrDefault(false)
    }

    companion object {
        private const val KEY_SCREENSAVER_ENABLED = "screensaver_enabled"
        private const val KEY_SCREENSAVER_ACTIVATE_ON_SLEEP = "screensaver_activate_on_sleep"
        private const val KEY_SCREENSAVER_COMPONENTS = "screensaver_components"
    }
}
