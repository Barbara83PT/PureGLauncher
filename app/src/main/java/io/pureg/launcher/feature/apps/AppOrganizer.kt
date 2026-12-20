package io.pureg.launcher.feature.apps

import io.pureg.launcher.R
import io.pureg.launcher.feature.watchnext.WatchNextMapper
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Regras determinísticas e testáveis para categorização funcional, filtragem sem abas vazias,
 * ordenação (Mais Usadas, Manual, A–Z) e agrupamento em pastas de aplicações.
 */
object AppOrganizer {

    // Valores oficiais de android.content.pm.ApplicationInfo.CATEGORY_* para independência em testes JVM.
    private const val ANDROID_CATEGORY_GAME = 0
    private const val ANDROID_CATEGORY_AUDIO = 1
    private const val ANDROID_CATEGORY_VIDEO = 2

    private val GAME_KEYWORDS = listOf(
        "game",
        "games",
        "retroarch",
        "emulator",
        "dolphin",
        "ppsspp",
        "aethersx",
        "nethersx",
        "geforce",
        "xcloud",
        "moonlight",
        "steamlink",
        "playgames",
        "arcade",
        "chess",
        "tetris",
        "minecraft",
        "roblox",
    )

    private val MUSIC_KEYWORDS = listOf(
        "spotify",
        "tidal",
        "deezer",
        "music",
        "audio",
        "radio",
        "tunein",
        "podcast",
        "soundcloud",
        "bandcamp",
        "shazam",
        "pandora",
        "sonos",
        "poweramp",
        "aimp",
        "foobar",
        "plexamp",
        "qobuz",
        "apple.android.music",
    )

    private val STREAMING_TV_KEYWORDS = listOf(
        "smarttube",
        "tivimate",
        "iptv",
        "mxtech",
        "videolan",
        "vlc",
        "novavideoplayer",
        "player",
        "stream",
        "cinema",
        "telev",
        "tvplus",
        "pluto",
        "rakuten",
        "tubi",
        "twitch",
        "dazn",
        "eurosport",
        "movistar",
        "arte.tv",
        "discovery",
        "paramount",
        "peacock",
        "hulu",
        "vix",
        "mubi",
        "filmin",
        "rtp",
        "sic",
        "tvi",
        "meo",
        "nos.",
        "vodafone",
    )

    private val TOOLS_KEYWORDS = listOf(
        "file",
        "explorer",
        "manager",
        "sendfiles",
        "downloader",
        "aftvnews",
        "browser",
        "tvbro",
        "chrome",
        "firefox",
        "vpn",
        "adguard",
        "dns",
        "buttonmapper",
        "clean",
        "launcher",
        "settings",
        "speedtest",
        "analiti",
        "airscreen",
        "vysor",
        "tailscale",
        "wireguard",
        "nordvpn",
        "surfshark",
        "protonvpn",
        "mullvad",
        "termux",
        "adb",
    )

    fun classifyFunctionalCategory(
        sourceCategory: AppCategory,
        packageName: String,
        label: String,
        appCategoryHint: Int = -1,
    ): AppFunctionalCategory {
        val pkgLower = packageName.lowercase(Locale.ROOT)
        val labelLower = label.lowercase(Locale.ROOT)

        if (appCategoryHint == ANDROID_CATEGORY_GAME ||
            GAME_KEYWORDS.any { pkgLower.contains(it) || labelLower.contains(it) }
        ) {
            return AppFunctionalCategory.GAMES
        }

        if (appCategoryHint == ANDROID_CATEGORY_AUDIO ||
            MUSIC_KEYWORDS.any { pkgLower.contains(it) || labelLower.contains(it) }
        ) {
            return AppFunctionalCategory.MUSIC
        }

        if (appCategoryHint == ANDROID_CATEGORY_VIDEO ||
            WatchNextMapper.isKnownStreamingPackage(pkgLower) ||
            STREAMING_TV_KEYWORDS.any { pkgLower.contains(it) || labelLower.contains(it) }
        ) {
            return AppFunctionalCategory.STREAMING_TV
        }

        if (sourceCategory == AppCategory.SIDELOAD_SMARTPHONE) {
            return AppFunctionalCategory.SIDELOAD
        }

        if (TOOLS_KEYWORDS.any { pkgLower.contains(it) || labelLower.contains(it) }) {
            return AppFunctionalCategory.TOOLS
        }

        return AppFunctionalCategory.TOOLS
    }

    /**
     * Constrói as abas de filtro da esquerda para [viewMode], mantendo sempre `Todas (N)` primeiro
     * e ocultando qualquer categoria ou origem com 0 aplicações.
     */
    fun buildFilterTabs(
        visibleApps: List<InstalledApp>,
        viewMode: AppsViewMode,
    ): List<AppsFilterTab> {
        val tabs = ArrayList<AppsFilterTab>(7)
        tabs += AppsFilterTab(
            filter = AppsFilterOption.All,
            labelRes = R.string.apps_tab_all,
            count = visibleApps.size,
        )

        when (viewMode) {
            AppsViewMode.CATEGORY -> {
                val counts = visibleApps.groupingBy { it.functionalCategory }.eachCount()
                for (category in AppFunctionalCategory.entries) {
                    val count = counts[category] ?: 0
                    if (count > 0) {
                        tabs += AppsFilterTab(
                            filter = AppsFilterOption.ByCategory(category),
                            labelRes = category.labelRes,
                            count = count,
                        )
                    }
                }
            }

            AppsViewMode.SOURCE -> {
                val counts = visibleApps.groupingBy { it.category }.eachCount()
                for (source in AppCategory.visibleSources) {
                    val count = counts[source] ?: 0
                    if (count > 0) {
                        tabs += AppsFilterTab(
                            filter = AppsFilterOption.BySource(source),
                            labelRes = source.labelRes,
                            count = count,
                        )
                    }
                }
            }
        }

        return tabs
    }

    fun sortApps(
        apps: List<InstalledApp>,
        sortOrder: AppsSortOrder,
        customOrder: List<String>,
        launchCounts: Map<String, Int>,
    ): List<InstalledApp> {
        if (apps.size <= 1) return apps
        return when (sortOrder) {
            AppsSortOrder.MOST_USED -> {
                // `lowercase()` dentro do comparador alocava uma String por comparação
                // (~3 000 num sort de 200 apps). A chave é calculada uma única vez por app.
                val labelKeys = appLabelKeys(apps)
                apps.sortedWith(
                    compareByDescending<InstalledApp> { launchCounts[it.packageName] ?: 0 }
                        .thenBy { labelKeys[it.packageName].orEmpty() }
                        .thenBy { it.packageName },
                )
            }

            AppsSortOrder.MANUAL -> AppSourceClassifier.orderApps(
                apps = apps,
                customOrder = customOrder,
            )

            AppsSortOrder.ALPHABETICAL -> {
                val labelKeys = appLabelKeys(apps)
                apps.sortedWith(
                    compareBy<InstalledApp>(
                        { labelKeys[it.packageName].orEmpty() },
                        { it.packageName },
                    ),
                )
            }
        }
    }

    private fun appLabelKeys(apps: List<InstalledApp>): Map<String, String> {
        val keys = HashMap<String, String>(apps.size)
        for (app in apps) {
            keys[app.packageName] = app.label.lowercase(Locale.ROOT)
        }
        return keys
    }

    /**
     * Constrói os elementos da grelha de Aplicações (pastas + apps soltas na vista `Todas`,
     * ou lista direta de apps quando há um filtro de categoria/origem selecionado).
     */
    fun buildGridEntries(
        visibleApps: List<InstalledApp>,
        folders: List<AppFolder>,
        activeFilter: AppsFilterOption,
        sortOrder: AppsSortOrder,
        customOrder: List<String>,
        launchCounts: Map<String, Int>,
    ): List<AppsGridEntry> {
        if (activeFilter != AppsFilterOption.All) {
            val filtered = when (activeFilter) {
                is AppsFilterOption.ByCategory ->
                    visibleApps.filter { it.functionalCategory == activeFilter.category }
                is AppsFilterOption.BySource ->
                    visibleApps.filter { it.category == activeFilter.source }
                AppsFilterOption.All -> visibleApps
            }
            return sortApps(filtered, sortOrder, customOrder, launchCounts)
                .map { AppsGridEntry.AppEntry(it) }
        }

        val visibleByPackage = visibleApps.associateBy { it.packageName }
        val groupedPackages = HashSet<String>()
        val folderEntries = ArrayList<AppsGridEntry.FolderEntry>(folders.size)

        for (folder in folders) {
            val memberApps = folder.packageNames.mapNotNull { pkg ->
                visibleByPackage[pkg]?.takeIf { groupedPackages.add(pkg) }
            }
            if (memberApps.isNotEmpty()) {
                folderEntries += AppsGridEntry.FolderEntry(
                    folder = folder,
                    apps = sortApps(memberApps, sortOrder, customOrder, launchCounts),
                )
            }
        }

        val standaloneEntries = visibleApps
            .filter { it.packageName !in groupedPackages }
            .map { AppsGridEntry.AppEntry(it) }

        val combined: List<AppsGridEntry> = folderEntries + standaloneEntries
        if (combined.size <= 1) return combined

        return when (sortOrder) {
            AppsSortOrder.MOST_USED -> combined.sortedWith(
                compareByDescending<AppsGridEntry> { entry ->
                    when (entry) {
                        is AppsGridEntry.FolderEntry ->
                            entry.apps.sumOf { launchCounts[it.packageName] ?: 0 }
                        is AppsGridEntry.AppEntry ->
                            launchCounts[entry.app.packageName] ?: 0
                    }
                }.thenBy { entry ->
                    if (entry is AppsGridEntry.FolderEntry) 0 else 1
                }.thenBy { entry ->
                    entryDisplayLabel(entry).lowercase(Locale.ROOT)
                }.thenBy { entry ->
                    entry.stableKey
                },
            )

            AppsSortOrder.MANUAL -> {
                val orderIndex = HashMap<String, Int>(customOrder.size)
                customOrder.forEachIndexed { index, key ->
                    orderIndex.putIfAbsent(key, index)
                }
                combined.sortedWith(
                    compareBy<AppsGridEntry>(
                        { entry ->
                            orderIndex[entry.stableKey] ?: if (entry is AppsGridEntry.FolderEntry) -1 else Int.MAX_VALUE
                        },
                        { entry -> if (entry is AppsGridEntry.FolderEntry) 0 else 1 },
                        { entry -> entryDisplayLabel(entry).lowercase(Locale.ROOT) },
                        { entry -> entry.stableKey },
                    ),
                )
            }

            AppsSortOrder.ALPHABETICAL -> combined.sortedWith(
                compareBy<AppsGridEntry>(
                    { entry -> entryDisplayLabel(entry).lowercase(Locale.ROOT) },
                    { entry -> entry.stableKey },
                ),
            )
        }
    }

    private fun entryDisplayLabel(entry: AppsGridEntry): String = when (entry) {
        is AppsGridEntry.FolderEntry -> entry.folder.name
        is AppsGridEntry.AppEntry -> entry.app.label
    }

    fun normalizeFolderId(name: String): String {
        val cleaned = name.trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
        return if (cleaned.isNotEmpty()) cleaned else "folder_${name.trim().hashCode().toUInt()}"
    }

    fun movePackageToFolder(
        existingFolders: List<AppFolder>,
        packageName: String,
        targetFolderId: String,
        targetFolderName: String,
    ): List<AppFolder> {
        val trimmedName = targetFolderName.trim()
        if (trimmedName.isEmpty()) return existingFolders
        val normalizedTargetId = targetFolderId.trim().ifEmpty { normalizeFolderId(trimmedName) }

        val updated = ArrayList<AppFolder>(existingFolders.size + 1)
        var targetFound = false

        for (folder in existingFolders) {
            val remaining = folder.packageNames.filterNot { it == packageName }
            val isSameTarget = folder.id == normalizedTargetId ||
                folder.name.equals(trimmedName, ignoreCase = true)
            if (isSameTarget) {
                targetFound = true
                updated += folder.copy(
                    name = trimmedName,
                    packageNames = (remaining + packageName).distinct(),
                )
            } else if (remaining.isNotEmpty()) {
                updated += folder.copy(packageNames = remaining)
            }
        }

        if (!targetFound) {
            updated += AppFolder(
                id = normalizedTargetId,
                name = trimmedName,
                packageNames = listOf(packageName),
            )
        }

        return updated
    }

    fun removePackageFromFolders(
        existingFolders: List<AppFolder>,
        packageName: String,
    ): List<AppFolder> {
        return existingFolders.mapNotNull { folder ->
            val remaining = folder.packageNames.filterNot { it == packageName }
            if (remaining.isEmpty()) null else folder.copy(packageNames = remaining)
        }
    }

    fun deleteFolder(
        existingFolders: List<AppFolder>,
        folderId: String,
    ): List<AppFolder> = existingFolders.filterNot { it.id == folderId }

    fun decodeFoldersJson(raw: String?): List<AppFolder> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            val result = ArrayList<AppFolder>(array.length())
            val seenIds = HashSet<String>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim()
                if (name.isEmpty()) continue
                val rawId = obj.optString("id").trim()
                val id = if (rawId.isNotEmpty()) rawId else normalizeFolderId(name)
                if (!seenIds.add(id)) continue
                val pkgsArray = obj.optJSONArray("packages") ?: continue
                val pkgs = LinkedHashSet<String>(pkgsArray.length())
                for (j in 0 until pkgsArray.length()) {
                    val pkg = pkgsArray.optString(j).trim()
                    if (pkg.isNotEmpty()) pkgs.add(pkg)
                }
                if (pkgs.isNotEmpty()) {
                    result += AppFolder(id = id, name = name, packageNames = pkgs.toList())
                }
            }
            result
        }.getOrDefault(emptyList())
    }

    fun encodeFoldersJson(folders: List<AppFolder>): String {
        val array = JSONArray()
        for (folder in folders) {
            val name = folder.name.trim()
            val pkgs = folder.packageNames.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (name.isEmpty() || pkgs.isEmpty()) continue
            val obj = JSONObject()
            obj.put("id", folder.id.trim().ifEmpty { normalizeFolderId(name) })
            obj.put("name", name)
            obj.put("packages", JSONArray(pkgs))
            array.put(obj)
        }
        return array.toString()
    }

    fun decodeLaunchCounts(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val map = LinkedHashMap<String, Int>(obj.length())
            val keys = obj.keys()
            while (keys.hasNext()) {
                val pkg = keys.next()
                val count = obj.optInt(pkg, 0)
                if (pkg.isNotBlank() && count > 0) {
                    map[pkg] = count
                }
            }
            map
        }.getOrDefault(emptyMap())
    }

    fun encodeLaunchCounts(counts: Map<String, Int>): String {
        val obj = JSONObject()
        counts.entries
            .filter { it.key.isNotBlank() && it.value > 0 }
            .sortedByDescending { it.value }
            .take(MAX_TRACKED_LAUNCH_PACKAGES)
            .forEach { (pkg, count) ->
                obj.put(pkg, count)
            }
        return obj.toString()
    }

    private const val MAX_TRACKED_LAUNCH_PACKAGES = 250
}
