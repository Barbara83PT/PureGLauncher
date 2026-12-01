package io.pureg.launcher.feature.apps

import java.util.Locale

/**
 * Regras determinísticas de classificação por origem de instalação e ordenação das aplicações.
 */
object AppSourceClassifier {

    val PLAY_STORE_INSTALLERS: Set<String> = setOf(
        "com.android.vending",
        "com.google.android.feedback",
    )

    val OTHER_STORE_INSTALLERS: Set<String> = setOf(
        "com.aurora.store",
        "cm.aptoidetv.pt",
        "cm.aptoide.pt",
        "com.aptoide.partners.tv",
        "com.amazon.venezia",
        "org.fdroid.fdroid",
        "org.fdroid.basic",
        "com.looker.droidify",
        "com.machiav3lli.fdroid",
        "com.sec.android.app.samsungapps",
        "com.huawei.appmarket",
        "com.xiaomi.mipicks",
        "com.xiaomi.market",
        "com.apkpure.aegon",
        "com.uptodown",
        "com.uptodown.tv",
    )

    fun classify(
        isHidden: Boolean,
        hasLeanbackLauncher: Boolean,
        installerPackageName: String?,
        isSystemApp: Boolean,
    ): AppCategory {
        if (isHidden) {
            return AppCategory.HIDDEN
        }
        if (!hasLeanbackLauncher) {
            return AppCategory.SIDELOAD_SMARTPHONE
        }
        val normalizedInstaller = installerPackageName?.trim()?.takeIf { it.isNotEmpty() }
        if (normalizedInstaller in PLAY_STORE_INSTALLERS) {
            return AppCategory.PLAY_STORE
        }
        if (normalizedInstaller in OTHER_STORE_INSTALLERS) {
            return AppCategory.OTHER_STORES
        }
        if (isSystemApp && normalizedInstaller == null) {
            return AppCategory.PLAY_STORE
        }
        return AppCategory.SIDELOAD_SMARTPHONE
    }

    fun orderApps(
        apps: List<InstalledApp>,
        customOrder: List<String>,
    ): List<InstalledApp> {
        if (apps.size <= 1) return apps
        val orderIndex = HashMap<String, Int>(customOrder.size)
        customOrder.forEachIndexed { index, packageName ->
            orderIndex.putIfAbsent(packageName, index)
        }
        return apps.sortedWith(
            compareBy<InstalledApp>(
                { orderIndex[it.packageName] ?: Int.MAX_VALUE },
                { it.label.lowercase(Locale.ROOT) },
                { it.packageName },
            ),
        )
    }

    /**
     * Move [packageName] dentro de [currentVisibleOrder] segundo [delta] e devolve
     * a ordem completa atualizada preservando a posição relativa de pacotes noutras vistas.
     */
    fun movePackageInOrder(
        currentVisibleOrder: List<String>,
        existingFullOrder: List<String>,
        packageName: String,
        delta: Int,
    ): List<String> {
        if (delta == 0 || currentVisibleOrder.size <= 1) {
            return existingFullOrder.distinct()
        }
        val oldIndex = currentVisibleOrder.indexOf(packageName)
        if (oldIndex < 0) {
            return existingFullOrder.distinct()
        }
        val newIndex = (oldIndex + delta).coerceIn(0, currentVisibleOrder.lastIndex)
        if (newIndex == oldIndex) {
            return existingFullOrder.distinct()
        }

        val reorderedVisible = currentVisibleOrder.toMutableList().apply {
            val moved = removeAt(oldIndex)
            add(newIndex, moved)
        }
        if (existingFullOrder.isEmpty()) {
            return reorderedVisible.distinct()
        }

        val visibleSet = reorderedVisible.toHashSet()
        val iterator = reorderedVisible.iterator()
        val merged = ArrayList<String>(existingFullOrder.size + reorderedVisible.size)
        val added = HashSet<String>()

        for (pkg in existingFullOrder.distinct()) {
            if (pkg in visibleSet) {
                if (iterator.hasNext()) {
                    val nextVisible = iterator.next()
                    if (added.add(nextVisible)) {
                        merged.add(nextVisible)
                    }
                }
            } else if (added.add(pkg)) {
                merged.add(pkg)
            }
        }
        while (iterator.hasNext()) {
            val remaining = iterator.next()
            if (added.add(remaining)) {
                merged.add(remaining)
            }
        }
        return merged
    }
}
