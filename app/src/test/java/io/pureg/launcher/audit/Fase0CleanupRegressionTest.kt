package io.pureg.launcher.audit

import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import io.pureg.launcher.feature.wallpaper.data.CitySearchCoordinator
import io.pureg.launcher.feature.wallpaper.data.DynamicWallpaperRepository
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.feature.wallpaper.ui.WallpaperSettingsFocusPolicy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Testes unitários e de contrato para a Fase 0 (purga de código morto + correções P0).
 */
class Fase0CleanupRegressionTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `searchCities propaga erro offline sem efetuar pedido HTTP`() = runTest {
        var httpCalls = 0
        val coordinator = CitySearchCoordinator(
            openMeteoClient = OpenMeteoClient {
                httpCalls++
                "{}"
            },
            isOffline = { true },
        )

        coordinator.search("Lisboa")

        assertEquals(0, httpCalls)
        assertTrue(coordinator.results.value.isEmpty())
        assertEquals(DynamicWallpaperRepository.ERROR_OFFLINE, coordinator.error.value)
        assertFalse(coordinator.isSearching.value)
    }

    @Test
    fun `searchCities distingue falha de rede ou timeout de zero resultados reais`() = runTest {
        val unknownHostCoordinator = CitySearchCoordinator(
            openMeteoClient = OpenMeteoClient { throw UnknownHostException("offline") },
            isOffline = { false },
        )
        unknownHostCoordinator.search("Porto")
        assertTrue(unknownHostCoordinator.results.value.isEmpty())
        assertEquals(DynamicWallpaperRepository.ERROR_OFFLINE, unknownHostCoordinator.error.value)

        val timeoutCoordinator = CitySearchCoordinator(
            openMeteoClient = OpenMeteoClient { throw SocketTimeoutException("timeout") },
            isOffline = { false },
        )
        timeoutCoordinator.search("Braga")
        assertTrue(timeoutCoordinator.results.value.isEmpty())
        assertEquals(DynamicWallpaperRepository.ERROR_TIMEOUT, timeoutCoordinator.error.value)

        val emptySuccessCoordinator = CitySearchCoordinator(
            openMeteoClient = OpenMeteoClient { """{"generationtime_ms":0.2}""" },
            isOffline = { false },
        )
        emptySuccessCoordinator.search("CidadeInexistenteXYZ")
        assertTrue(emptySuccessCoordinator.results.value.isEmpty())
        assertNull(emptySuccessCoordinator.error.value)

        val hitCoordinator = CitySearchCoordinator(
            openMeteoClient = OpenMeteoClient {
                """{"results":[{"name":"Lisbon","admin1":"Lisbon","country":"Portugal","latitude":38.72,"longitude":-9.14}]}"""
            },
            isOffline = { false },
        )
        hitCoordinator.search("Lisbon")
        assertEquals(1, hitCoordinator.results.value.size)
        assertEquals("Lisbon", hitCoordinator.results.value.first().name)
        assertNull(hitCoordinator.error.value)
    }

    @Test
    fun `WeatherCityDialog consome searchError para feedback offline explicito`() {
        val dialogSrc = appFile("src/main/java/io/pureg/launcher/ui/components/WeatherCityDialog.kt").readText()
        assertTrue(dialogSrc.contains("searchError: String? = null"))
        assertTrue(dialogSrc.contains("DynamicWallpaperRepository.ERROR_OFFLINE"))
        assertTrue(dialogSrc.contains("DynamicWallpaperRepository.ERROR_TIMEOUT"))
    }

    @Test
    fun `setFavorites em lote normaliza lista, preserva ordem e desoculta favoritos adicionados`() {
        val (favorites, hidden) = LauncherPreferencesRepository.applyFavoritesBatch(
            packageNames = listOf("  app.one ", "app.two", "app.one", "", "app.three"),
            currentHiddenPackages = listOf("app.two", "app.stay.hidden", "app.three"),
        )
        assertEquals(listOf("app.one", "app.two", "app.three"), favorites)
        assertEquals(listOf("app.stay.hidden"), hidden)

        val (clearedFavorites, preservedHidden) = LauncherPreferencesRepository.applyFavoritesBatch(
            packageNames = emptyList(),
            currentHiddenPackages = listOf("app.stay.hidden"),
        )
        assertTrue(clearedFavorites.isEmpty())
        assertEquals(listOf("app.stay.hidden"), preservedHidden)

        val mainActivitySrc = appFile("src/main/java/io/pureg/launcher/MainActivity.kt").readText()
        assertTrue(mainActivitySrc.contains("onSetFavorites = viewModel::setFavorites"))
        assertTrue(mainActivitySrc.contains("onSetFavorites(existingOrdered + newlyAdded)"))
        assertFalse(mainActivitySrc.contains("toAdd.forEach { pkg -> onToggleFavorite(pkg) }"))
        assertFalse(mainActivitySrc.contains("toRemove.forEach { pkg -> onToggleFavorite(pkg) }"))
    }

    @Test
    fun `refreshWidgets atualiza fontes reais em vez de plugins externos mortos`() {
        val vmSrc = appFile("src/main/java/io/pureg/launcher/ui/LauncherViewModel.kt").readText()
        val start = vmSrc.indexOf("fun refreshWidgets()")
        assertTrue("refreshWidgets() tem de existir em LauncherViewModel", start >= 0)
        val snippet = vmSrc.substring(start, (start + 350).coerceAtMost(vmSrc.length))
        assertTrue(snippet.contains("wallpaperClockTickMillis"))
        assertTrue(snippet.contains("systemStatusTick"))
        assertTrue(snippet.contains("refreshWeather()"))
        assertTrue(snippet.contains("watchNextRepository.refreshIfStale()"))
        assertTrue(snippet.contains("nowPlayingRepository.syncPermissionAndSessions()"))
        assertFalse(vmSrc.contains("WidgetPluginHostRepository"))
        assertFalse(vmSrc.contains("openWidgetAction"))
    }

    @Test
    fun `WallpaperSettingsFocusPolicy respeita direcao horizontal LTR e RTL sem armadilha`() {
        val ltrCard = WallpaperSettingsFocusPolicy.resolveCardHorizontalFocus(
            isRtl = false,
            backToCategories = "LEFT_CATS",
            stopTarget = "CANCEL",
        )
        assertEquals("LEFT_CATS", ltrCard.left)
        assertEquals("CANCEL", ltrCard.right)

        val rtlCard = WallpaperSettingsFocusPolicy.resolveCardHorizontalFocus(
            isRtl = true,
            backToCategories = "LEFT_CATS",
            stopTarget = "CANCEL",
        )
        assertEquals("CANCEL", rtlCard.left)
        assertEquals("LEFT_CATS", rtlCard.right)

        val ltrFirstChip = WallpaperSettingsFocusPolicy.resolveChipHorizontalFocus(
            isRtl = false,
            index = 0,
            lastIndex = 2,
            backToCategories = "LEFT_CATS",
            stopTarget = "CANCEL",
        )
        assertEquals("LEFT_CATS", ltrFirstChip.left)
        assertNull(ltrFirstChip.right)

        val ltrMiddleChip = WallpaperSettingsFocusPolicy.resolveChipHorizontalFocus(
            isRtl = false,
            index = 1,
            lastIndex = 2,
            backToCategories = "LEFT_CATS",
            stopTarget = "CANCEL",
        )
        assertNull(ltrMiddleChip.left)
        assertNull(ltrMiddleChip.right)

        val ltrLastChip = WallpaperSettingsFocusPolicy.resolveChipHorizontalFocus(
            isRtl = false,
            index = 2,
            lastIndex = 2,
            backToCategories = "LEFT_CATS",
            stopTarget = "CANCEL",
        )
        assertNull(ltrLastChip.left)
        assertEquals("CANCEL", ltrLastChip.right)

        val rtlLastChip = WallpaperSettingsFocusPolicy.resolveChipHorizontalFocus(
            isRtl = true,
            index = 2,
            lastIndex = 2,
            backToCategories = "LEFT_CATS",
            stopTarget = "CANCEL",
        )
        assertEquals("CANCEL", rtlLastChip.left)
        assertNull(rtlLastChip.right)

        val wallSrc = appFile("src/main/java/io/pureg/launcher/feature/wallpaper/ui/WallpaperSettingsScreen.kt").readText()
        assertFalse(wallSrc.contains("left = FocusRequester.Cancel"))
        assertFalse(wallSrc.contains("right = backToLeftFocusRequester"))
    }

    @Test
    fun `ficheiros mortos e permissao BIND_WIDGET_PLUGIN foram removidos`() {
        val removedPaths = listOf(
            "src/main/java/io/pureg/launcher/ui/components/GlobalSearchDialog.kt",
            "src/main/java/io/pureg/launcher/feature/search/GlobalSearchEngine.kt",
            "src/main/java/io/pureg/launcher/ui/components/ProfilesParentalDialog.kt",
            "src/main/java/io/pureg/launcher/ui/components/PinUnlockDialog.kt",
            "src/main/java/io/pureg/launcher/feature/profiles/ProfilePinPolicy.kt",
            "src/main/java/io/pureg/launcher/ui/components/NothingDotMatrixClock.kt",
            "src/main/java/io/pureg/launcher/ui/components/LiquidGlassClock.kt",
            "src/main/java/io/pureg/launcher/ui/screens/settings/SettingsPanes.kt",
            "src/main/java/io/pureg/launcher/feature/widgets/WidgetPluginHostRepository.kt",
            "src/main/java/io/pureg/launcher/feature/widgets/WidgetPluginContract.kt",
            "src/main/java/io/pureg/launcher/feature/widgets/WidgetSignatureVerifier.kt",
            "src/main/java/io/pureg/launcher/feature/widgets/WidgetEntitlementChecker.kt",
            "src/main/res/drawable/ic_check_circle.xml",
            "src/main/res/drawable/ic_memory.xml",
        )
        removedPaths.forEach { path ->
            val candidates = listOf(File(path), File("app/$path"))
            assertTrue("$path devia ter sido removido na Fase 0", candidates.none { it.exists() })
        }

        val mainManifest = appFile("src/main/AndroidManifest.xml").readText()
        assertFalse(mainManifest.contains("BIND_WIDGET_PLUGIN"))
        assertFalse(mainManifest.contains("WIDGET_PLUGIN"))

        val mainActivity = appFile("src/main/java/io/pureg/launcher/MainActivity.kt").readText()
        assertTrue(mainActivity.contains("if (showVpnTopBar)"))
    }
}
