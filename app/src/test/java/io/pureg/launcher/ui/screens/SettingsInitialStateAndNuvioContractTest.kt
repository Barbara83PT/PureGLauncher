package io.pureg.launcher.ui.screens

import io.pureg.launcher.ui.navigation.SettingsSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SettingsInitialStateAndNuvioContractTest {

    private fun readSource(relative: String): String {
        val candidates = listOf(
            File("app/src/main/java/io/pureg/launcher/$relative"),
            File("src/main/java/io/pureg/launcher/$relative"),
        )
        val file = candidates.first { it.isFile }
        return file.readText()
    }

    @Test
    fun `categoria inicial das Definicoes e sempre Aparencia e nunca nula`() {
        val githubVisible = SettingsSection.visibleOrder(includeDebloat = true, includeDevLab = true)
        val playVisible = SettingsSection.visibleOrder(includeDebloat = false, includeDevLab = false)

        assertNotNull(githubVisible.firstOrNull())
        assertEquals(SettingsSection.APPEARANCE, githubVisible.first())
        assertEquals(SettingsSection.APPEARANCE, playVisible.first())

        val settingsSrc = readSource("ui/screens/SettingsScreen.kt")
        assertTrue(
            "selectedCategory inicial deve usar SettingsSection.APPEARANCE",
            settingsSrc.contains("uiState.settingsNavigationTarget?.section ?: SettingsSection.APPEARANCE"),
        )
        assertTrue(
            "1.ª secção de Aparência (app-theme) deve abrir imediatamente",
            settingsSrc.contains("SettingsSection.APPEARANCE to setOf(\"app-theme\")"),
        )
    }

    @Test
    fun `layout Nuvio usa seccoes expansiveis no cartao unico e mantem regra D-pad CIMA`() {
        val settingsSrc = readSource("ui/screens/SettingsScreen.kt")
        val componentsSrc = readSource("ui/screens/SettingsComponents.kt")

        assertTrue(componentsSrc.contains("internal fun SettingsAccordionSection("))
        assertTrue(componentsSrc.contains("R.string.settings_section_state_open"))
        assertTrue(componentsSrc.contains("R.string.settings_section_state_closed"))
        assertTrue(settingsSrc.contains("SettingsAccordionSection("))
        assertTrue(settingsSrc.contains("SettingsMaterialVariantSelectorRow("))
        assertTrue(settingsSrc.contains("SettingsNothingVariantSelectorRow("))
        assertTrue(settingsSrc.contains("uiState.menuThemeMode == MenuThemeMode.NOTHING_OS"))

        // Regra D-pad CIMA nas Definições e Aplicações
        assertTrue(settingsSrc.contains("up = topBarSettingsFocusRequester"))
        assertTrue(settingsSrc.contains("LocalSettingsTopBarFocusRequester provides activeCategoryRequester"))

        val appsSrc = readSource("ui/screens/AppsScreen.kt")
        assertTrue(appsSrc.contains("up = activeFilterTarget"))
        assertTrue(appsSrc.contains("up = topBarFocusRequester"))

        val topBarSrc = readSource("ui/navigation/TopNavigationBar.kt")
        assertTrue("Selected tab without focus must not show focus border", topBarSrc.contains("selectedBorder = Border.None"))
        assertFalse(settingsSrc.contains("material-preview-strip"))
    }
}
