package io.pureg.launcher.ui

import io.pureg.launcher.feature.watchnext.ContinueWatchingItem
import io.pureg.launcher.feature.watchnext.ContinueWatchingSourceType
import io.pureg.launcher.ui.components.ContinueWatchingHeroLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Testes de regressão para as correções da auditoria forense da PureG Launcher.
 */
class ForensicAuditRegressionTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `TvFocusDefaults nao tem Color White hardcoded em selectedContentColor`() {
        val src = appFile("src/main/java/io/pureg/launcher/ui/theme/TvFocusDefaults.kt").readText()
        assertFalse(
            "selectedContentColor = Color.White destrói o contraste em Monocromo Dia",
            src.contains("selectedContentColor = Color.White"),
        )
        assertTrue(
            "TvFocusDefaults deve usar scheme.onSurface em selectedContentColor",
            src.contains("selectedContentColor = scheme.onSurface"),
        )
    }

    @Test
    fun `SettingsScreen nao tem curto-circuito para BACKGROUND_LOCK e liga politica de privacidade`() {
        val settingsSrc = appFile("src/main/java/io/pureg/launcher/ui/screens/SettingsScreen.kt").readText()
        val wallLockSrc = appFile("src/main/java/io/pureg/launcher/ui/screens/settings/WallpaperLockSettingsPane.kt").readText()
        assertFalse(
            "O curto-circuito de BACKGROUND_LOCK bloqueava as opções do Ecrã de Bloqueio",
            settingsSrc.contains("else if (selectedCategory == SettingsSection.BACKGROUND_LOCK)"),
        )
        assertTrue(
            "WallpaperSettingsScreen deve ser embutido no scroll de BACKGROUND_LOCK",
            wallLockSrc.contains("embedInParentScroll = true"),
        )
        assertTrue(
            "Política de Privacidade integrada nas Definições",
            settingsSrc.contains("showPrivacyPolicyDialog"),
        )
    }

    @Test
    fun `WatchNextScreen re-liga o ContinueWatchingHero com respeito por Ultra-Leve`() {
        val src = appFile("src/main/java/io/pureg/launcher/ui/screens/WatchNextScreen.kt").readText()
        assertTrue(src.contains("ContinueWatchingHeroBackdrop("))
        assertTrue(src.contains("ContinueWatchingHeroInfoBlock("))
        assertTrue(src.contains("ContinueWatchingHeroLogic.shouldShowHeroBackdrop("))

        val sample = ContinueWatchingItem(
            id = "wn-1",
            source = ContinueWatchingSourceType.WATCH_NEXT,
            title = "Filme Exemplo",
            packageName = "com.example.stream",
            appLabel = "App Exemplo",
            backdropUrl = "https://example.com/backdrop.jpg",
        )
        assertTrue(ContinueWatchingHeroLogic.shouldShowHeroBackdrop(true, false, sample))
        assertEquals(
            "https://example.com/backdrop.jpg",
            ContinueWatchingHeroLogic.resolveBackdropUrl(true, false, sample),
        )
        assertFalse(ContinueWatchingHeroLogic.shouldShowHeroBackdrop(true, true, sample))
        assertNull(ContinueWatchingHeroLogic.resolveBackdropUrl(true, true, sample))
    }

    @Test
    fun `proguard-rules protege com google zxing nas builds Release com R8`() {
        val rules = appFile("proguard-rules.pro").readText()
        assertTrue(
            "proguard-rules.pro deve incluir regra -keep para com.google.zxing.**",
            rules.contains("-keep class com.google.zxing.** { *; }"),
        )
    }

    @Test
    fun `containers scrollaveis principais mantem contentPadding contra recorte de foco`() {
        val settingsComponents = appFile("src/main/java/io/pureg/launcher/ui/screens/SettingsComponents.kt").readText()
        val appsScreen = appFile("src/main/java/io/pureg/launcher/ui/screens/AppsScreen.kt").readText()
        val devLab = appFile("src/main/java/io/pureg/launcher/ui/screens/DevLabSettingsPane.kt").readText()
        val cleanYourTv = appFile("src/github/java/io/pureg/launcher/feature/debloat/CleanYourTvCompanionUi.kt").readText()

        assertTrue(settingsComponents.contains("contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)"))
        assertTrue(appsScreen.contains("contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)"))
        assertTrue(devLab.contains("contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 36.dp)"))
        assertTrue(cleanYourTv.contains("contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)"))
        assertNotNull(appFile("src/main/java/io/pureg/launcher/ui/screens/WatchNextScreen.kt"))
    }
}
