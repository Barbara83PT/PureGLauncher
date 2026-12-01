package io.pureg.launcher.feature.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppOrganizerTest {

    @Test
    fun `classifyFunctionalCategory agrupa Streaming Musica Jogos Ferramentas e Sideload`() {
        assertEquals(
            AppFunctionalCategory.STREAMING_TV,
            AppOrganizer.classifyFunctionalCategory(
                sourceCategory = AppCategory.SIDELOAD_SMARTPHONE,
                packageName = "com.stremio.one",
                label = "Stremio",
            ),
        )
        assertEquals(
            AppFunctionalCategory.MUSIC,
            AppOrganizer.classifyFunctionalCategory(
                sourceCategory = AppCategory.PLAY_STORE,
                packageName = "com.spotify.tv.android",
                label = "Spotify",
            ),
        )
        assertEquals(
            AppFunctionalCategory.GAMES,
            AppOrganizer.classifyFunctionalCategory(
                sourceCategory = AppCategory.PLAY_STORE,
                packageName = "com.nvidia.geforcenow",
                label = "GeForce NOW",
            ),
        )
        assertEquals(
            AppFunctionalCategory.TOOLS,
            AppOrganizer.classifyFunctionalCategory(
                sourceCategory = AppCategory.PLAY_STORE,
                packageName = "com.yablio.sendfilestotv",
                label = "Send Files to TV",
            ),
        )
        assertEquals(
            AppFunctionalCategory.SIDELOAD,
            AppOrganizer.classifyFunctionalCategory(
                sourceCategory = AppCategory.SIDELOAD_SMARTPHONE,
                packageName = "org.example.mobileutility",
                label = "Utilitário Telemóvel",
            ),
        )
    }

    @Test
    fun `buildFilterTabs mantem Todas primeiro e oculta categorias ou origens com zero apps`() {
        val apps = listOf(
            fakeApp("com.netflix.ninja", "Netflix", AppCategory.PLAY_STORE, AppFunctionalCategory.STREAMING_TV),
            fakeApp("com.spotify.tv", "Spotify", AppCategory.PLAY_STORE, AppFunctionalCategory.MUSIC),
            fakeApp("org.example.sideload", "Custom APK", AppCategory.SIDELOAD_SMARTPHONE, AppFunctionalCategory.SIDELOAD),
        )

        val categoryTabs = AppOrganizer.buildFilterTabs(apps, AppsViewMode.CATEGORY)
        assertEquals(
            listOf(
                AppsFilterOption.All to 3,
                AppsFilterOption.ByCategory(AppFunctionalCategory.STREAMING_TV) to 1,
                AppsFilterOption.ByCategory(AppFunctionalCategory.MUSIC) to 1,
                AppsFilterOption.ByCategory(AppFunctionalCategory.SIDELOAD) to 1,
            ),
            categoryTabs.map { it.filter to it.count },
        )

        val sourceTabs = AppOrganizer.buildFilterTabs(apps, AppsViewMode.SOURCE)
        assertEquals(
            listOf(
                AppsFilterOption.All to 3,
                AppsFilterOption.BySource(AppCategory.PLAY_STORE) to 2,
                AppsFilterOption.BySource(AppCategory.SIDELOAD_SMARTPHONE) to 1,
            ),
            sourceTabs.map { it.filter to it.count },
        )
    }

    @Test
    fun `sortApps ordena por Mais Usadas Manual e A-Z`() {
        val apps = listOf(
            fakeApp("pkg.zeta", "Zeta", AppCategory.PLAY_STORE, AppFunctionalCategory.TOOLS),
            fakeApp("pkg.alpha", "Alpha", AppCategory.PLAY_STORE, AppFunctionalCategory.TOOLS),
            fakeApp("pkg.beta", "Beta", AppCategory.PLAY_STORE, AppFunctionalCategory.TOOLS),
        )
        val counts = mapOf("pkg.beta" to 5, "pkg.zeta" to 2)
        val manual = listOf("pkg.zeta", "pkg.beta")

        assertEquals(
            listOf("pkg.beta", "pkg.zeta", "pkg.alpha"),
            AppOrganizer.sortApps(apps, AppsSortOrder.MOST_USED, manual, counts).map { it.packageName },
        )
        assertEquals(
            listOf("pkg.zeta", "pkg.beta", "pkg.alpha"),
            AppOrganizer.sortApps(apps, AppsSortOrder.MANUAL, manual, counts).map { it.packageName },
        )
        assertEquals(
            listOf("pkg.alpha", "pkg.beta", "pkg.zeta"),
            AppOrganizer.sortApps(apps, AppsSortOrder.ALPHABETICAL, manual, counts).map { it.packageName },
        )
    }

    @Test
    fun `pastas agrupam pacotes em Todas movem entre pastas e serializam sem perda`() {
        val step1 = AppOrganizer.movePackageToFolder(
            existingFolders = emptyList(),
            packageName = "pkg.settings",
            targetFolderId = "system",
            targetFolderName = "Sistema",
        )
        val step2 = AppOrganizer.movePackageToFolder(
            existingFolders = step1,
            packageName = "pkg.files",
            targetFolderId = "system",
            targetFolderName = "Sistema",
        )
        assertEquals(1, step2.size)
        assertEquals(listOf("pkg.settings", "pkg.files"), step2[0].packageNames)

        // Mover para outra pasta remove automaticamente da pasta anterior
        val step3 = AppOrganizer.movePackageToFolder(
            existingFolders = step2,
            packageName = "pkg.files",
            targetFolderId = "tools",
            targetFolderName = "Ferramentas",
        )
        assertEquals(2, step3.size)
        assertEquals(listOf("pkg.settings"), step3.first { it.id == "system" }.packageNames)
        assertEquals(listOf("pkg.files"), step3.first { it.id == "tools" }.packageNames)

        val encoded = AppOrganizer.encodeFoldersJson(step3)
        val decoded = AppOrganizer.decodeFoldersJson(encoded)
        assertEquals(step3, decoded)

        // Remover último item elimina a pasta vazia
        val removed = AppOrganizer.removePackageFromFolders(decoded, "pkg.settings")
        assertEquals(1, removed.size)
        assertEquals("tools", removed[0].id)

        val apps = listOf(
            fakeApp("pkg.settings", "Definições", AppCategory.PLAY_STORE, AppFunctionalCategory.TOOLS),
            fakeApp("pkg.files", "Ficheiros", AppCategory.PLAY_STORE, AppFunctionalCategory.TOOLS),
            fakeApp("pkg.netflix", "Netflix", AppCategory.PLAY_STORE, AppFunctionalCategory.STREAMING_TV),
        )
        val allEntries = AppOrganizer.buildGridEntries(
            visibleApps = apps,
            folders = decoded,
            activeFilter = AppsFilterOption.All,
            sortOrder = AppsSortOrder.ALPHABETICAL,
            customOrder = emptyList(),
            launchCounts = emptyMap(),
        )
        assertEquals(3, allEntries.size)
        assertTrue(allEntries.any { it is AppsGridEntry.FolderEntry && it.folder.id == "system" })
        assertTrue(allEntries.any { it is AppsGridEntry.FolderEntry && it.folder.id == "tools" })
        assertTrue(allEntries.any { it is AppsGridEntry.AppEntry && it.app.packageName == "pkg.netflix" })

        val filteredTools = AppOrganizer.buildGridEntries(
            visibleApps = apps,
            folders = decoded,
            activeFilter = AppsFilterOption.ByCategory(AppFunctionalCategory.TOOLS),
            sortOrder = AppsSortOrder.ALPHABETICAL,
            customOrder = emptyList(),
            launchCounts = emptyMap(),
        )
        assertEquals(listOf("pkg.settings", "pkg.files"), filteredTools.map { it.stableKey })
    }

    private fun fakeApp(
        packageName: String,
        label: String,
        source: AppCategory,
        functional: AppFunctionalCategory,
    ): InstalledApp {
        return InstalledApp(
            packageName = packageName,
            activityName = "$packageName.MainActivity",
            label = label,
            installerPackageName = null,
            hasLeanbackLauncher = true,
            hasTvBanner = true,
            isSystemApp = false,
            category = source,
            isFavorite = false,
            isHidden = false,
            functionalCategory = functional,
        )
    }
}
