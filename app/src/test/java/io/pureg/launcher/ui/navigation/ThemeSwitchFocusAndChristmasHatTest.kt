package io.pureg.launcher.ui.navigation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ThemeSwitchFocusAndChristmasHatTest {

    private fun readSource(relative: String): String {
        val candidates = listOf(
            File("app/src/main/java/io/pureg/launcher/$relative"),
            File("src/main/java/io/pureg/launcher/$relative"),
        )
        return candidates.first { it.isFile }.readText()
    }

    @Test
    fun `mudar de tema nas Definicoes restaura o foco no cartao do tema sem saltar para Inicio`() {
        val settingsSrc = readSource("ui/screens/SettingsScreen.kt")
        val appearanceSrc = readSource("ui/screens/settings/AppearanceSettingsPane.kt")

        assertTrue(
            "SettingsScreen mantém FocusRequesters estáveis fora da ramificação de tema",
            settingsSrc.contains("val themeModeFocusRequesters = remember {") &&
                settingsSrc.contains("MenuThemeMode.entries.associateWith { FocusRequester() }"),
        )
        assertTrue(
            "SettingsScreen restaura o foco no tema selecionado após withFrameNanos",
            settingsSrc.contains("LaunchedEffect(uiState.menuThemeMode, pendingThemeFocusMode)") &&
                settingsSrc.contains("themeModeFocusRequesters.getValue(targetMode).requestFocus()"),
        )
        assertTrue(
            "AppearanceSettingsPane passa modeFocusRequesters ao seletor de tema",
            appearanceSrc.contains("modeFocusRequesters = themeModeFocusRequesters"),
        )

        val onboardingSrc = readSource("ui/components/OnboardingSetupDialog.kt")
        assertTrue(
            "Onboarding preserva o foco no tile do tema ao trocar de tema no Passo 1",
            onboardingSrc.contains("LaunchedEffect(selectedMenuThemeMode, pendingThemeFocusMode)") &&
                onboardingSrc.contains("themeFocusRequesters.getValue(targetMode).requestFocus()"),
        )
    }

    @Test
    fun `ambiente natalicio remove arvore da cabana e usa chapeu vetorial sobre Inicio nos 3 temas`() {
        val wallpaperSrc = readSource("feature/wallpaper/ui/DynamicWallpaperLayer.kt")
        assertFalse("ChristmasFestiveLayer removida do wallpaper", wallpaperSrc.contains("ChristmasFestiveLayer"))
        assertFalse("CHRISTMAS_PALETTE removida do wallpaper", wallpaperSrc.contains("CHRISTMAS_PALETTE"))

        val hatSrc = readSource("ui/components/SeasonalMenuBadge.kt")
        assertFalse("sem cores hex literais nos detalhes sazonais", Regex("Color\\(0x[0-9A-Fa-f]+\\)").containsMatchIn(hatSrc))
        assertTrue("suporta RTL", hatSrc.contains("LayoutDirection.Rtl"))
        assertTrue("adapta-se aos 3 temas", hatSrc.contains("scheme.profile.isNothing") && hatSrc.contains("scheme.profile.isGlass"))

        val topBarSrc = readSource("ui/navigation/TopNavigationBar.kt")
        val glassTopBarSrc = readSource("ui/themes/glass/GlassTopBar.kt")
        assertTrue("TopNavigationBar mostra detalhe sazonal no separador HOME", topBarSrc.contains("SeasonalMenuBadge("))
        assertTrue("GlassTopBar mostra detalhe sazonal no separador HOME", glassTopBarSrc.contains("SeasonalMenuBadge("))
    }
}
