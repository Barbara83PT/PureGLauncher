package io.pureg.launcher.ui.screens

import io.pureg.launcher.ui.theme.PureGDesignProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HomeScreenContractTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `HomeScreen mapeia os 3 temas finais no layout Zen unificado`() {
        val src = appFile("src/main/java/io/pureg/launcher/ui/screens/HomeScreen.kt").readText()
        assertEquals(3, PureGDesignProfile.entries.size)
        assertTrue(src.contains("HomeZenTopStrip"))
        assertFalse(src.contains("TRIO_DOCK"))
        assertFalse(src.contains("HomeExpressiveTopSection"))
        assertFalse(src.contains("HomeTrioTopSection"))
    }

    @Test
    fun `Fase 2 Home garante wallpaper vivo com scrim so nos 150dp inferiores e sem bloco tecnico DNS`() {
        val homeSrc = appFile("src/main/java/io/pureg/launcher/ui/screens/HomeScreen.kt").readText()
        // Scrim apenas nos 150.dp inferiores (sem véu escuro na metade superior/central)
        assertTrue(homeSrc.contains(".height(150.dp)"))
        assertTrue(homeSrc.contains("drawWithCache"))
        assertFalse(homeSrc.contains("scrimGradient"))
        assertTrue(homeSrc.contains(".align(Alignment.BottomCenter)"))
        assertFalse(homeSrc.contains("0.62f"))
        // Remoção do fallback técnico DNS e caixas vazias
        assertFalse(homeSrc.contains("settings_private_dns_title"))
        assertFalse(homeSrc.contains("home_trio_messages_empty"))
        // Dock justa e botão + Gerir sempre presente quando moveMode == null
        assertTrue(homeSrc.contains("vertical = 12.dp"))
        assertTrue(homeSrc.contains("home_manage_favorites"))
        assertTrue(homeSrc.contains("home_favorites_manage_short"))
        assertTrue(homeSrc.contains("showSelectFavoritesDialog = true"))

        // MainActivity considera cartão direito ativo apenas quando há Mensagem Pessoal ativa
        val mainSrc = appFile("src/main/java/io/pureg/launcher/MainActivity.kt").readText()
        assertTrue(mainSrc.contains("val hasHomeRightCard = uiState.personalMessageState.activeMessage != null"))
    }

    @Test
    fun `Fase 2 TopNavigationBar e DynamicMediaIsland cumprem faixa 56dp sem cores literais e sem empurrar abas`() {
        val topBarSrc = appFile("src/main/java/io/pureg/launcher/ui/navigation/TopNavigationBar.kt").readText()
        assertTrue(topBarSrc.contains(".height(56.dp)"))
        assertTrue(topBarSrc.contains("drawWithCache"))
        assertTrue(topBarSrc.contains(".size(40.dp)"))
        assertFalse("TopNavigationBar não deve ter Color(0x...) literal", topBarSrc.contains("Color(0x"))
        assertFalse("TopNavigationBar não deve ter leftSpacerWeight assimétrico", topBarSrc.contains("leftSpacerWeight"))
        assertTrue("Material alinha abas ao Start com Spacer(weight(1f))", topBarSrc.contains("if (scheme.profile.isMaterial)") && topBarSrc.contains("Spacer(modifier = Modifier.weight(1f))"))
        // Lote 1 Glass (Apple tvOS): pílula flutuante dedicada em ui/themes/glass, ativada só quando o tema é PureG Glass.
        assertTrue(
            "Glass usa a pílula dedicada GlassTopBarTabRow (só quando isGlass)",
            topBarSrc.contains("if (isGlass)") && topBarSrc.contains("GlassTopBarTabRow"),
        )
        val glassTopBarSrc = appFile("src/main/java/io/pureg/launcher/ui/themes/glass/GlassTopBar.kt").readText()
        assertTrue("Pílula Glass centrada com pílula tvOS", glassTopBarSrc.contains("GlassTvOsDimensions"))
        assertTrue("Separadores Glass com auto-seleção imediata por foco", glassTopBarSrc.contains("autoSelectOnFocus"))

        val islandSrc = appFile("src/main/java/io/pureg/launcher/ui/components/DynamicMediaIsland.kt").readText()
        assertTrue(islandSrc.contains("lockedCollapsedWidthPx"))
        assertTrue(islandSrc.contains("220.dp"))
    }

    @Test
    fun `Fase 2 EmptyStates usa icones contextuais e LauncherWallpaperLayer usa drawWithCache`() {
        val emptySrc = appFile("src/main/java/io/pureg/launcher/ui/components/EmptyStates.kt").readText()
        assertTrue(emptySrc.contains("R.drawable.ic_apps_grid"))
        assertTrue(emptySrc.contains("R.drawable.ic_play_circle"))
        assertTrue(emptySrc.contains("R.drawable.ic_dns"))
        // Refresh só no estado offline
        val refreshCount = Regex("Icons\\.Rounded\\.Refresh").findAll(emptySrc).count()
        assertEquals("Icons.Rounded.Refresh deve aparecer apenas em OfflineEmptyState", 1, refreshCount)

        val wallpaperSrc = appFile("src/main/java/io/pureg/launcher/ui/components/LauncherWallpaperLayer.kt").readText()
        assertTrue(wallpaperSrc.contains(".drawWithCache {"))
        assertFalse(wallpaperSrc.contains(".drawBehind {"))

        val iconCardSrc = appFile("src/main/java/io/pureg/launcher/ui/components/PureGAppIconCard.kt").readText()
        assertTrue(
            "Badge Mobile deve aparecer só quando focado",
            iconCardSrc.contains("isFocused && !isBeingMoved && !app.hasLeanbackLauncher"),
        )
    }
}
