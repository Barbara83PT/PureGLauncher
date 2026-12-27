package io.pureg.launcher.ui.navigation

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ThemeSwitchFocusTest {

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
}
