package io.pureg.launcher.feature.homebutton

import java.util.Locale

/**
 * Funções puras para manipulação da lista de serviços de acessibilidade e validação de eventos
 * de transição de janela provenientes de launchers de origem (stock).
 */
object HomeButtonServiceParser {

    val KNOWN_STOCK_LAUNCHER_PACKAGES: Set<String> = setOf(
        "com.google.android.apps.tv.launcherx",
        "com.google.android.tvlauncher",
        "com.google.android.leanbacklauncher",
        "com.mitv.tvhome",
        "com.tcl.tv.launcher",
        "com.sony.dtv.homelauncher",
        "com.amazon.tv.launcher",
    )

    private val KNOWN_STOCK_HOME_COMPONENTS: Set<String> = setOf(
        "com.google.android.apps.tv.launcherx/com.google.android.apps.tv.launcherx.home.HomeActivity",
        "com.google.android.apps.tv.launcherx/com.google.android.apps.tv.launcherx.home.VanillaModeHomeActivity",
        "com.google.android.tvlauncher/com.google.android.tvlauncher.MainActivity",
        "com.google.android.leanbacklauncher/com.google.android.leanbacklauncher.MainActivity",
    )

    val EXCLUDED_SYSTEM_PACKAGES: Set<String> = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.tv.settings",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.google.android.tungsten.setupwraith",
        "com.google.android.katniss",
    )

    fun containsComponent(
        rawEnabledServices: String?,
        fullComponent: String,
        shortComponent: String,
    ): Boolean {
        if (rawEnabledServices.isNullOrBlank()) return false
        return rawEnabledServices.split(':').any { raw ->
            matchesComponent(raw.trim(), fullComponent, shortComponent)
        }
    }

    /**
     * Compara uma entrada de `Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES` com o serviço,
     * aceitando os dois formatos devolvidos pelo Android e o formato com classe relativa:
     * - `io.pureg.launcher/io.pureg.launcher.feature.homebutton.PureGHomeAccessibilityService`
     * - `io.pureg.launcher/.feature.homebutton.PureGHomeAccessibilityService`
     * - `io.pureg.launcher/.PureGHomeAccessibilityService`
     *
     * A comparação é feita por pacote + nome de classe totalmente qualificado, pelo que
     * qualquer das grafias resolve para o mesmo serviço.
     */
    fun matchesComponent(
        entry: String,
        fullComponent: String,
        shortComponent: String,
    ): Boolean {
        if (entry.isEmpty()) return false
        if (entry.equals(fullComponent, ignoreCase = true) ||
            entry.equals(shortComponent, ignoreCase = true)
        ) {
            return true
        }
        val entryPkg = entry.substringBefore('/', "").trim()
        val entryClass = entry.substringAfter('/', "").trim()
        if (entryPkg.isEmpty() || entryClass.isEmpty()) return false

        val targetPkg = fullComponent.substringBefore('/', "").trim()
        val targetClass = fullComponent.substringAfter('/', "").trim()
        if (!entryPkg.equals(targetPkg, ignoreCase = true)) return false

        val expandedEntry = if (entryClass.startsWith('.')) "$entryPkg$entryClass" else entryClass
        return expandedEntry.equals(targetClass, ignoreCase = true)
    }

    /** Verdadeiro se a lista contém o serviço em qualquer formato conhecido. */
    fun isServiceEnabled(
        rawEnabledServices: String?,
        masterEnabled: Boolean,
        fullComponent: String,
        shortComponent: String,
    ): Boolean = masterEnabled && containsComponent(rawEnabledServices, fullComponent, shortComponent)

    fun appendComponent(
        rawEnabledServices: String?,
        fullComponent: String,
        shortComponent: String,
    ): String {
        val entries = rawEnabledServices.orEmpty()
            .split(':')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toMutableList()

        val alreadyPresent = entries.any {
            it.equals(fullComponent, ignoreCase = true) ||
                it.equals(shortComponent, ignoreCase = true)
        }
        if (!alreadyPresent) {
            entries.add(fullComponent)
        }
        return entries.joinToString(":")
    }

    fun removeComponent(
        rawEnabledServices: String?,
        fullComponent: String,
        shortComponent: String,
    ): String {
        return rawEnabledServices.orEmpty()
            .split(':')
            .map { it.trim() }
            .filter {
                it.isNotEmpty() &&
                    !it.equals(fullComponent, ignoreCase = true) &&
                    !it.equals(shortComponent, ignoreCase = true)
            }
            .joinToString(":")
    }

    fun normalizeComponentName(packageName: String, className: String?): String? {
        val pkg = packageName.trim()
        val cls = className?.trim().orEmpty()
        if (pkg.isEmpty() || cls.isEmpty()) return null
        val expandedClass = if (cls.startsWith('.')) "$pkg$cls" else cls
        return "$pkg/$expandedClass"
    }

    fun isRelevantWindowPackage(
        packageName: String?,
        selfPackageName: String,
    ): Boolean {
        val pkg = packageName?.trim().orEmpty()
        if (pkg.isEmpty()) return false
        if (
            pkg == selfPackageName ||
            pkg == "io.pureg.launcher" ||
            pkg.startsWith("io.pureg.launcher.") ||
            pkg in EXCLUDED_SYSTEM_PACKAGES
        ) {
            return false
        }
        return true
    }

    fun isCacheRefreshDue(
        force: Boolean,
        lastRefreshElapsedMs: Long,
        nowElapsedMs: Long,
        ttlMs: Long,
    ): Boolean = force || lastRefreshElapsedMs <= 0L || (nowElapsedMs - lastRefreshElapsedMs) >= ttlMs

    fun isStockLauncherHomeEvent(
        packageName: String?,
        className: String?,
        resolvedHomeComponents: Set<String>,
        selfPackageName: String,
    ): Boolean {
        val pkg = packageName?.trim().orEmpty()
        if (!isRelevantWindowPackage(pkg, selfPackageName)) {
            return false
        }

        val component = normalizeComponentName(pkg, className) ?: return false
        if (component in KNOWN_STOCK_HOME_COMPONENTS || component in resolvedHomeComponents) {
            return true
        }

        if (pkg in KNOWN_STOCK_LAUNCHER_PACKAGES) {
            val lowerClass = component.substringAfter('/').lowercase(Locale.ROOT)
            return lowerClass.endsWith(".homeactivity") ||
                lowerClass.endsWith(".vanillamodehomeactivity") ||
                lowerClass.endsWith(".mainactivity") ||
                lowerClass.endsWith(".tvhomeactivity")
        }

        return false
    }
}
