package io.pureg.launcher.feature.homebutton

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager

/**
 * Gere o estado no sistema do botão Home e do [PureGHomeAccessibilityService].
 */
class HomeButtonManager(context: Context) {
    private val appContext = context.applicationContext

    fun serviceComponent(): ComponentName {
        return ComponentName(appContext, PureGHomeAccessibilityService::class.java)
    }

    fun resolveDefaultHomePackage(): String? {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val flags = PackageManager.MATCH_DEFAULT_ONLY
        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.packageManager.resolveActivity(
                    homeIntent,
                    PackageManager.ResolveInfoFlags.of(flags.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                appContext.packageManager.resolveActivity(homeIntent, flags)
            }
        }.getOrNull()
        return resolved?.activityInfo?.packageName
    }

    fun isPureGResolvedAsDefaultHome(): Boolean {
        return resolveDefaultHomePackage() == appContext.packageName
    }

    fun isServiceEnabledInSystem(): Boolean {
        val component = serviceComponent()
        val full = component.flattenToString()
        val short = component.flattenToShortString()

        val manager = appContext.getSystemService(AccessibilityManager::class.java)
        val enabledViaManager = runCatching {
            manager?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                ?.any { info ->
                    val serviceInfo = info.resolveInfo?.serviceInfo ?: return@any false
                    serviceInfo.packageName == appContext.packageName &&
                        serviceInfo.name == PureGHomeAccessibilityService::class.java.name
                } == true
        }.getOrDefault(false)
        if (enabledViaManager) return true

        if (PureGHomeAccessibilityService.isConnected.value) return true

        val rawEnabled = runCatching {
            Settings.Secure.getString(
                appContext.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            )
        }.getOrNull()
        val masterEnabled = runCatching {
            Settings.Secure.getInt(
                appContext.contentResolver,
                Settings.Secure.ACCESSIBILITY_ENABLED,
                0,
            ) == 1
        }.getOrDefault(false)

        return masterEnabled && HomeButtonServiceParser.containsComponent(rawEnabled, full, short)
    }

    fun resolveStockHomeComponents(): Set<String> {
        val pm = appContext.packageManager
        val selfPkg = appContext.packageName
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val flags = PackageManager.MATCH_DEFAULT_ONLY

        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(homeIntent, PackageManager.ResolveInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(homeIntent, flags)
            }
        }.getOrDefault(emptyList())

        return resolved.mapNotNull { info ->
            val activity = info.activityInfo ?: return@mapNotNull null
            val pkg = activity.packageName
            if (pkg == selfPkg || pkg in HomeButtonServiceParser.EXCLUDED_SYSTEM_PACKAGES) {
                null
            } else {
                "$pkg/${activity.name}"
            }
        }.toSet()
    }
}
