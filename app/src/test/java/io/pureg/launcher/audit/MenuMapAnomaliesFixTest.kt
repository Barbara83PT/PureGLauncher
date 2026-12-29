package io.pureg.launcher.audit

import io.pureg.launcher.feature.apps.AppCategory
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.feature.watchnext.ContinueWatchingItem
import io.pureg.launcher.feature.watchnext.ContinueWatchingSourceType
import io.pureg.launcher.ui.components.ContinueWatchingHeroLogic
import io.pureg.launcher.ui.components.resolveLiveAppInfoTarget
import io.pureg.launcher.ui.screens.SettingsActionCardPolicy
import io.pureg.launcher.ui.screens.settings.WatchNextAccessCardPolicy
import io.pureg.launcher.ui.theme.NothingDotDensity
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.resolveNothingDotGridSpec
import io.pureg.launcher.ui.themes.glass.GlassHomeDockFocusPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Testes unitários de regressão para as correções da auditoria do mapa de menus e funções:
 * 1. `SettingsActionCard` (`showChevron` e `!enabled`) + rail Nothing + remoção de setas enganosas;
 * 2. Mapeamento real de `nothingDotDensity` (sem `8.dp` fixo);
 * 3. Bloqueio de pedidos TMDB de backdrop Hero fora do tema Glass;
 * 4. Atualização imediata do estado de favorito em `AppInfoDialog`;
 * 5. Foco `UP` de `+ Gerir` em `GlassHomeCinematic` e controlo de ordenação em `AppsScreen`.
 */
class MenuMapAnomaliesFixTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `SettingsActionCardPolicy so mostra seta quando showChevron e enabled sao verdadeiros`() {
        assertFalse(SettingsActionCardPolicy.shouldShowChevron(showChevron = false, enabled = true))
        assertFalse(SettingsActionCardPolicy.shouldShowChevron(showChevron = false, enabled = false))
        assertFalse(SettingsActionCardPolicy.shouldShowChevron(showChevron = true, enabled = false))
        assertTrue(SettingsActionCardPolicy.shouldShowChevron(showChevron = true, enabled = true))
    }

    @Test
    fun `WatchNextAccessCardPolicy oculta seta em Ativo e Restrita e mostra apenas quando abre permissoes`() {
        assertFalse(
            WatchNextAccessCardPolicy.shouldShowChevron(
                hasListingPermission = true,
                isStandardOemRestricted = false,
                canRequestRuntimePermission = true,
            ),
        )
        assertFalse(
            WatchNextAccessCardPolicy.shouldShowChevron(
                hasListingPermission = false,
                isStandardOemRestricted = true,
                canRequestRuntimePermission = false,
            ),
        )
        assertFalse(
            WatchNextAccessCardPolicy.shouldShowChevron(
                hasListingPermission = false,
                isStandardOemRestricted = false,
                canRequestRuntimePermission = false,
            ),
        )
        assertTrue(
            WatchNextAccessCardPolicy.shouldShowChevron(
                hasListingPermission = false,
                isStandardOemRestricted = false,
                canRequestRuntimePermission = true,
            ),
        )
        assertTrue(WatchNextAccessCardPolicy.shouldShowHeroSetting(PureGDesignProfile.GLASS_CRISTAL))
        assertFalse(WatchNextAccessCardPolicy.shouldShowHeroSetting(PureGDesignProfile.MATERIAL_TONAL))
        assertFalse(WatchNextAccessCardPolicy.shouldShowHeroSetting(PureGDesignProfile.NOTHING_DOT))
    }

    @Test
    fun `resolveNothingDotGridSpec mapeia cada NothingDotDensity para espacamento, raio e opacidade distintos`() {
        val compact = resolveNothingDotGridSpec(NothingDotDensity.COMPACT)
        val fine = resolveNothingDotGridSpec(NothingDotDensity.FINE)
        val balanced = resolveNothingDotGridSpec(NothingDotDensity.BALANCED)

        assertEquals(11f, compact.spacingDp.value, 0.001f)
        assertEquals(16f, fine.spacingDp.value, 0.001f)
        assertEquals(22f, balanced.spacingDp.value, 0.001f)

        assertNotEquals(compact.spacingDp, fine.spacingDp)
        assertNotEquals(fine.spacingDp, balanced.spacingDp)
        assertEquals(0.95f, compact.dotRadiusDp.value, 0.001f)
        assertEquals(1.1f, fine.dotRadiusDp.value, 0.001f)
        assertEquals(1.35f, balanced.dotRadiusDp.value, 0.001f)

        val themeSpecSrc = appFile("src/main/java/io/pureg/launcher/ui/theme/ThemeSpec.kt").readText()
        assertTrue(themeSpecSrc.contains("LocalPureGThemeMode.current.nothingDotDensity"))
        assertFalse(themeSpecSrc.contains("spacingDp: Dp = 8.dp"))

        val nothingTokensSrc = appFile("src/main/java/io/pureg/launcher/ui/themes/nothing/NothingTokens.kt").readText()
        assertTrue(nothingTokensSrc.contains("LocalPureGThemeMode.current.nothingDotDensity"))
        assertFalse(nothingTokensSrc.contains("spacingDp = 8.dp"))
    }

    @Test
    fun `ContinueWatchingHeroLogic impede pedidos TMDB de backdrop fora do tema Glass`() {
        val sampleItem = ContinueWatchingItem(
            id = "cw-1",
            packageName = "com.example.stream",
            title = "Example Title",
            backdropUrl = "https://example.com/backdrop.jpg",
            posterUrl = "https://example.com/poster.jpg",
            source = ContinueWatchingSourceType.WATCH_NEXT,
        )

        assertTrue(ContinueWatchingHeroLogic.supportsHeroBackdrop(PureGDesignProfile.GLASS_CRISTAL))
        assertFalse(ContinueWatchingHeroLogic.supportsHeroBackdrop(PureGDesignProfile.MATERIAL_TONAL))
        assertFalse(ContinueWatchingHeroLogic.supportsHeroBackdrop(PureGDesignProfile.NOTHING_DOT))

        assertTrue(
            ContinueWatchingHeroLogic.shouldFetchHeroBackdrop(
                heroEnabled = true,
                ultraLightActive = false,
                tmdbEnrichmentEnabled = true,
                profile = PureGDesignProfile.GLASS_CRISTAL,
                hasCandidate = true,
            ),
        )
        assertFalse(
            ContinueWatchingHeroLogic.shouldFetchHeroBackdrop(
                heroEnabled = true,
                ultraLightActive = false,
                tmdbEnrichmentEnabled = true,
                profile = PureGDesignProfile.MATERIAL_TONAL,
                hasCandidate = true,
            ),
        )
        assertFalse(
            ContinueWatchingHeroLogic.shouldFetchHeroBackdrop(
                heroEnabled = true,
                ultraLightActive = false,
                tmdbEnrichmentEnabled = true,
                profile = PureGDesignProfile.NOTHING_DOT,
                hasCandidate = true,
            ),
        )
        assertFalse(
            ContinueWatchingHeroLogic.shouldFetchHeroBackdrop(
                heroEnabled = true,
                ultraLightActive = true,
                tmdbEnrichmentEnabled = true,
                profile = PureGDesignProfile.GLASS_CRISTAL,
                hasCandidate = true,
            ),
        )

        assertEquals(
            "https://example.com/backdrop.jpg",
            ContinueWatchingHeroLogic.resolveBackdropUrl(
                heroEnabled = true,
                ultraLightActive = false,
                activeItem = sampleItem,
                profile = PureGDesignProfile.GLASS_CRISTAL,
            ),
        )
        assertNull(
            ContinueWatchingHeroLogic.resolveBackdropUrl(
                heroEnabled = true,
                ultraLightActive = false,
                activeItem = sampleItem,
                profile = PureGDesignProfile.MATERIAL_TONAL,
            ),
        )
        assertNull(
            ContinueWatchingHeroLogic.resolveBackdropUrl(
                heroEnabled = true,
                ultraLightActive = false,
                activeItem = sampleItem,
                profile = PureGDesignProfile.NOTHING_DOT,
            ),
        )
    }

    @Test
    fun `resolveLiveAppInfoTarget reflete imediatamente alteracoes de favorito sem congelar snapshot`() {
        val snapshot = InstalledApp(
            packageName = "com.example.video",
            activityName = "com.example.video.MainActivity",
            label = "Example Video",
            installerPackageName = "com.android.vending",
            hasLeanbackLauncher = true,
            hasTvBanner = true,
            isSystemApp = false,
            category = AppCategory.PLAY_STORE,
            isFavorite = false,
            isHidden = false,
        )
        val liveFavorite = snapshot.copy(isFavorite = true)

        val updatedToFavorite = resolveLiveAppInfoTarget(
            fallback = snapshot,
            allVisibleApps = listOf(liveFavorite),
            hiddenApps = emptyList(),
            favoriteApps = listOf(liveFavorite),
        )
        assertNotNull(updatedToFavorite)
        assertTrue(updatedToFavorite!!.isFavorite)

        val updatedBackToNonFavorite = resolveLiveAppInfoTarget(
            fallback = liveFavorite,
            allVisibleApps = listOf(snapshot),
            hiddenApps = emptyList(),
            favoriteApps = emptyList(),
        )
        assertNotNull(updatedBackToNonFavorite)
        assertFalse(updatedBackToNonFavorite!!.isFavorite)

        val syncedFromFavoritesFlow = resolveLiveAppInfoTarget(
            fallback = snapshot,
            allVisibleApps = listOf(snapshot),
            hiddenApps = emptyList(),
            favoriteApps = listOf(liveFavorite),
        )
        assertTrue(syncedFromFavoritesFlow!!.isFavorite)
        assertNull(
            resolveLiveAppInfoTarget(
                fallback = null,
                allVisibleApps = listOf(liveFavorite),
                hiddenApps = emptyList(),
                favoriteApps = listOf(liveFavorite),
            ),
        )
    }

    @Test
    fun `GlassHomeDockFocusPolicy UP em Gerir vai para relogio-meteorologia quando sem cartao topo direito`() {
        assertEquals(
            "top_right",
            GlassHomeDockFocusPolicy.resolveManageUpTarget(
                hasTopRightCard = true,
                topRightCardTarget = "top_right",
                weatherTarget = "weather",
                topBarTarget = "topbar",
            ),
        )
        assertEquals(
            "weather",
            GlassHomeDockFocusPolicy.resolveManageUpTarget(
                hasTopRightCard = false,
                topRightCardTarget = "top_right",
                weatherTarget = "weather",
                topBarTarget = "topbar",
            ),
        )
        assertEquals(
            "topbar",
            GlassHomeDockFocusPolicy.resolveManageUpTarget(
                hasTopRightCard = false,
                topRightCardTarget = null,
                weatherTarget = null,
                topBarTarget = "topbar",
            ),
        )
    }

    @Test
    fun `contratos de setas, rail Nothing, confirmacao de foto e ordenacao em AppsScreen`() {
        val settingsComp = appFile("src/main/java/io/pureg/launcher/ui/screens/SettingsComponents.kt").readText()
        assertTrue(settingsComp.contains("showChevron: Boolean = false"))
        assertTrue(settingsComp.contains("enabled: Boolean = true"))
        assertTrue(settingsComp.contains("SettingsActionCardPolicy.shouldShowChevron"))

        val nothingRail = appFile("src/main/java/io/pureg/launcher/ui/themes/nothing/NothingSettingsScreen.kt").readText()
        val categoriesBlock = nothingRail
            .substringAfter("categories.forEachIndexed")
            .substringBefore("onOpenAndroidSettings")
        val androidBlock = nothingRail.substringAfter("onOpenAndroidSettings")
        assertFalse("Itens 01-05 do rail Nothing não devem mostrar chevron", categoriesBlock.contains("ic_chevron_right"))
        assertTrue("Item 06 Definições do Sistema no rail Nothing deve mostrar chevron", androidBlock.contains("ic_chevron_right"))

        val wallpaperSrc = appFile("src/main/java/io/pureg/launcher/feature/wallpaper/ui/WallpaperSettingsScreen.kt").readText()
        assertTrue(wallpaperSrc.contains("RemoveCustomPhotoConfirmDialog("))
        assertTrue(wallpaperSrc.contains("if (uiState.isEnabled) {"))

        val appearanceSrc = appFile("src/main/java/io/pureg/launcher/ui/screens/settings/AppearanceSettingsPane.kt").readText()
        assertTrue(appearanceSrc.contains("if (designProfile == PureGDesignProfile.MATERIAL_TONAL)"))

        val appsSrc = appFile("src/main/java/io/pureg/launcher/ui/screens/AppsScreen.kt").readText()
        assertTrue(appsSrc.contains("onCycleSortOrder()"))
        assertTrue(appsSrc.contains("uiState.appsSortOrder.labelRes"))
    }
}
