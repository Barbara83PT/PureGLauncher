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
        val visible = SettingsSection.visibleOrder()

        assertNotNull(visible.firstOrNull())
        assertEquals(SettingsSection.APPEARANCE, visible.first())
        assertEquals(5, visible.size)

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
    fun `layout modular usa grupos tipograficos sem acordeoes nem caixas duplicadas`() {
        val settingsSrc = readSource("ui/screens/SettingsScreen.kt")
        val appearanceSrc = readSource("ui/screens/settings/AppearanceSettingsPane.kt")
        val componentsSrc = readSource("ui/screens/SettingsComponents.kt")

        assertTrue(componentsSrc.contains("internal fun SettingsSectionGroup("))
        assertFalse(
            "não pode existir o componente expansível legado",
            componentsSrc.contains("SettingsAccordionSection") || settingsSrc.contains("SettingsAccordionSection("),
        )
        assertFalse(
            "não pode existir o mapa de secções abertas",
            settingsSrc.contains("openSections") || settingsSrc.contains("toggleSection("),
        )
        assertFalse(componentsSrc.contains("R.string.settings_section_state_open"))
        assertTrue(appearanceSrc.contains("SettingsSectionGroup("))
        assertTrue(appearanceSrc.contains("SettingsThemeDirectSelectorRow("))
        assertTrue(appearanceSrc.contains("designProfile == PureGDesignProfile.NOTHING_DOT"))

        assertTrue(componentsSrc.contains("up = FocusRequester.Cancel"))
        assertTrue(settingsSrc.contains("topBarSettingsFocusRequester"))
        assertTrue(settingsSrc.contains("LocalSettingsTopBarFocusRequester provides topBarSettingsFocusRequester"))
        assertTrue(componentsSrc.contains("if (isInlineSubpaneOpen) FocusRequester.Cancel else activeCategoryRequester"))
        assertTrue(componentsSrc.contains("prevSiblingFocusRequester"))
        assertTrue(settingsSrc.contains("bridgeAnchorFocusRequester"))
        assertTrue(settingsSrc.contains("updaterAnchorFocusRequester"))
        assertTrue(settingsSrc.contains("showInlineUpdaterPane"))
        assertTrue(settingsSrc.contains("updaterGateway.InlineUpdaterPane("))

        val appsSrc = readSource("ui/screens/AppsScreen.kt")
        assertTrue(appsSrc.contains("up = hiddenButtonFocusRequester"))
        assertTrue(appsSrc.contains("up = topBarFocusRequester"))

        val topBarSrc = readSource("ui/navigation/TopNavigationBar.kt")
        assertTrue(
            "Material segue Quiet Until Focused (Border.None) e Nothing ideia2 usa borda seca 1dp forte no cartão ativo",
            topBarSrc.contains("selectedBorder = if (suppressSelectedPill) normalBorder else selectedBorder") &&
                topBarSrc.contains("val selectedBorder = if (isNothing)") &&
                topBarSrc.contains("BorderStroke(1.dp, scheme.onSurface)") &&
                topBarSrc.contains("} else {\n        Border.None\n    }") &&
                topBarSrc.contains("scheme.focusBorderWidth"),
        )
        assertFalse(settingsSrc.contains("material-preview-strip"))
    }
}
