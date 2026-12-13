package io.pureg.launcher.ui.screens

import io.pureg.launcher.ui.navigation.SettingsSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SettingsInitialStateAndStitchContractTest {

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
            "selectedCategory deve sobreviver a recreate() via rememberSaveable",
            settingsSrc.contains("rememberSaveable("),
        )
    }

    @Test
    fun `layout Stitch usa blocos planos sem acordeoes nem estado Aberto Fechado`() {
        val settingsSrc = readSource("ui/screens/SettingsScreen.kt")
        val componentsSrc = readSource("ui/screens/SettingsComponents.kt")

        assertTrue(componentsSrc.contains("internal fun SettingsFlatBlock(") || settingsSrc.contains("SettingsFlatBlock("))
        assertFalse(
            "não pode existir o componente expansível legado",
            componentsSrc.contains("SettingsAccordionSection") || settingsSrc.contains("SettingsAccordionSection("),
        )
        assertFalse(
            "não pode existir o mapa de secções abertas",
            settingsSrc.contains("openSections") || settingsSrc.contains("toggleSection("),
        )
        assertFalse(componentsSrc.contains("R.string.settings_section_state_open"))
        assertTrue(settingsSrc.contains("SettingsFlatBlock("))
        assertTrue(settingsSrc.contains("SettingsMaterialVariantSelectorRow("))
        assertTrue(settingsSrc.contains("SettingsNothingVariantSelectorRow("))
        assertTrue(settingsSrc.contains("uiState.menuThemeMode == MenuThemeMode.NOTHING_OS"))

        // Regra D-pad CIMA atualizada: conteúdo volta à categoria ativa (strip);
        // só a strip sobe para a TopBar. Esquerda regressa ao rail.
        assertTrue(componentsSrc.contains("up = activeCategoryRequester"))
        assertTrue(settingsSrc.contains("up = topBarSettingsFocusRequester"))
        assertTrue(settingsSrc.contains("LocalSettingsTopBarFocusRequester provides topBarSettingsFocusRequester"))
        assertTrue(componentsSrc.contains("start = if (isFirstHorizontalChip) activeCategoryRequester else prevSiblingFocusRequester"))

        val appsSrc = readSource("ui/screens/AppsScreen.kt")
        assertTrue(appsSrc.contains("up = activeFilterTarget"))
        assertTrue(appsSrc.contains("up = topBarFocusRequester"))

        val topBarSrc = readSource("ui/navigation/TopNavigationBar.kt")
        assertTrue(
            "Selected tab without focus must use 1dp selected border and never focus border",
            topBarSrc.contains("selectedBorder = if (suppressSelectedPill) normalBorder else selectedBorder") &&
                topBarSrc.contains("scheme.selectedBorderWidth") &&
                topBarSrc.contains("scheme.focusBorderWidth"),
        )
        assertFalse(settingsSrc.contains("material-preview-strip"))
    }
}
