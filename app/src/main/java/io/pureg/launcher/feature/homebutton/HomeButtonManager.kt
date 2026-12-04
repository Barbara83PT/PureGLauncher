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
        return resolveServiceState() == AccessibilityServiceState.RUNNING
    }

    /** Verdadeiro se `ENABLED_ACCESSIBILITY_SERVICES` contém o serviço (qualquer grafia). */
    fun isServiceListedInSettings(): Boolean {
        val component = serviceComponent()
        val rawEnabled = runCatching {
            Settings.Secure.getString(
                appContext.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            )
        }.getOrNull()
        return HomeButtonServiceParser.containsComponent(
            rawEnabledServices = rawEnabled,
            fullComponent = component.flattenToString(),
            shortComponent = component.flattenToShortString(),
        )
    }

    /** `Settings.Secure.ACCESSIBILITY_ENABLED == 1` (master switch do sistema). */
    fun isAccessibilityMasterEnabled(): Boolean = runCatching {
        Settings.Secure.getInt(
            appContext.contentResolver,
            Settings.Secure.ACCESSIBILITY_ENABLED,
            0,
        ) == 1
    }.getOrDefault(false)

    /**
     * Classificação detalhada (DISABLED / LISTED_ZOMBIE / RUNNING) para a UI.
     * LISTED_ZOMBIE é o estado típico após `PACKAGE_REPLACED` no Android TV 14.
     */
    fun resolveServiceState(): AccessibilityServiceState {
        val component = serviceComponent()

        val manager = appContext.getSystemService(AccessibilityManager::class.java)
        val enabledViaManager = runCatching {
            manager?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                ?.any { info ->
                    val serviceInfo = info.resolveInfo?.serviceInfo ?: return@any false
                    serviceInfo.packageName == appContext.packageName &&
                        serviceInfo.name == PureGHomeAccessibilityService::class.java.name
                } == true
        }.getOrDefault(false)
        if (enabledViaManager) return AccessibilityServiceState.RUNNING

        if (PureGHomeAccessibilityService.isConnected.value) return AccessibilityServiceState.RUNNING

        return resolveAccessibilityServiceState(
            listedInSettings = isServiceListedInSettings(),
            masterEnabled = isAccessibilityMasterEnabled(),
            runtimeConnected = false,
            resolvedHomeIsPureG = isPureGResolvedAsDefaultHome(),
        )
    }

    /**
     * Verdadeiro quando o Android 13/14 bloqueia a ativação por definições restritas
     * (`ACCESS_RESTRICTED_SETTINGS: deny`). Detetado no diagnóstico da box Google TV.
     * Só se aplica a APKs sideloaded; nunca lança.
     */
    fun isRestrictedSettingsBlocked(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        return runCatching {
            val process = ProcessBuilder(
                "appops", "get", appContext.packageName, "ACCESS_RESTRICTED_SETTINGS",
            ).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            process.waitFor()
            output.contains("ACCESS_RESTRICTED_SETTINGS: deny", ignoreCase = true)
        }.getOrDefault(false)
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
