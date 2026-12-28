package io.pureg.launcher.ui

import io.pureg.launcher.feature.apps.AppsSortOrder
import io.pureg.launcher.feature.apps.RawInstalledApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LauncherFavoritesLoadingTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `isFavoritesCatalogReady permanece false ate preferencias e 1o scan de apps concluirem`() {
        // Antes de qualquer emissão real (estado inicial no arranque a frio)
        assertFalse(
            AppsCatalogLogic.isFavoritesCatalogReady(
                hasPreferencesLoaded = false,
                hasCompletedInitialAppsScan = false,
                isLoadingApps = true,
            ),
        )
        // Preferências lidas do DataStore, mas catálogo de apps ainda em carregamento
        assertFalse(
            AppsCatalogLogic.isFavoritesCatalogReady(
                hasPreferencesLoaded = true,
                hasCompletedInitialAppsScan = false,
                isLoadingApps = true,
            ),
        )
        // Scan ainda não marcado como concluído mesmo com isLoading=false
        assertFalse(
            AppsCatalogLogic.isFavoritesCatalogReady(
                hasPreferencesLoaded = true,
                hasCompletedInitialAppsScan = false,
                isLoadingApps = false,
            ),
        )
        // Catálogo de apps pronto mas preferências ainda sem 1.ª emissão
        assertFalse(
            AppsCatalogLogic.isFavoritesCatalogReady(
                hasPreferencesLoaded = false,
                hasCompletedInitialAppsScan = true,
                isLoadingApps = false,
            ),
        )
        // Ambos prontos -> transita para true
        assertTrue(
            AppsCatalogLogic.isFavoritesCatalogReady(
                hasPreferencesLoaded = true,
                hasCompletedInitialAppsScan = true,
                isLoadingApps = false,
            ),
        )
    }

    @Test
    fun `transicao para isFavoritesLoaded true preserva favoritos preenchidos e tambem lista genuinamente vazia`() {
        val rawApps = listOf(
            RawInstalledApp(
                packageName = "com.example.stream",
                activityName = "com.example.stream.MainActivity",
                label = "Stream TV",
                installerPackageName = "com.android.vending",
                hasLeanbackLauncher = true,
                hasTvBanner = true,
                isSystemApp = false,
                appCategoryHint = -1,
                requestsWriteEpgData = false,
            ),
        )

        // Com favoritos preenchidos
        val filledPolicy = AppsCatalogLogic.AppsPolicyKey(
            favoritePackages = listOf("com.example.stream"),
            hiddenPackages = emptySet(),
            appsSortOrder = AppsSortOrder.ALPHABETICAL,
            customAppOrder = emptyList(),
            appLaunchCounts = emptyMap(),
        )
        val filledSnapshot = AppsCatalogLogic.buildCatalogSnapshot(rawApps, filledPolicy)
        assertTrue(
            AppsCatalogLogic.isFavoritesCatalogReady(
                hasPreferencesLoaded = true,
                hasCompletedInitialAppsScan = true,
                isLoadingApps = false,
            ),
        )
        assertEquals(listOf("com.example.stream"), filledSnapshot.favoriteApps.map { it.packageName })

        // Com lista genuinamente vazia após carregamento real
        val emptyPolicy = filledPolicy.copy(favoritePackages = emptyList())
        val emptySnapshot = AppsCatalogLogic.buildCatalogSnapshot(rawApps, emptyPolicy)
        assertTrue(
            AppsCatalogLogic.isFavoritesCatalogReady(
                hasPreferencesLoaded = true,
                hasCompletedInitialAppsScan = true,
                isLoadingApps = false,
            ),
        )
        assertTrue(emptySnapshot.favoriteApps.isEmpty())
    }

    @Test
    fun `todos os 3 temas ocultam FavoritesEmptyState com Spacer enquanto isFavoritesLoaded for false`() {
        val homeSrc = appFile("src/main/java/io/pureg/launcher/ui/screens/HomeScreen.kt").readText()
        val materialSrc = appFile("src/main/java/io/pureg/launcher/ui/themes/material/MaterialHomeFavorites.kt").readText()
        val glassSrc = appFile("src/main/java/io/pureg/launcher/ui/themes/glass/GlassHomeCinematic.kt").readText()

        assertTrue(homeSrc.contains("isFavoritesLoaded = uiState.isFavoritesLoaded"))
        assertTrue(homeSrc.contains("if (!isFavoritesLoaded)"))
        assertTrue(homeSrc.contains("} else if (favoriteApps.isEmpty())"))

        assertTrue(materialSrc.contains("isFavoritesLoaded: Boolean"))
        assertTrue(materialSrc.contains("if (!isFavoritesLoaded)"))
        assertTrue(materialSrc.contains("} else if (favoriteApps.isEmpty())"))

        assertTrue(glassSrc.contains("isFavoritesLoaded: Boolean"))
        assertTrue(glassSrc.contains("if (!isFavoritesLoaded)"))
        assertTrue(glassSrc.contains("} else if (favoriteApps.isEmpty())"))
    }
}
