package io.pureg.launcher.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SettingsAppearanceFocusRestoreContractTest {

    private fun readSource(relative: String): String {
        val candidates = listOf(
            File("app/src/main/java/io/pureg/launcher/$relative"),
            File("src/main/java/io/pureg/launcher/$relative"),
        )
        val file = candidates.first { it.isFile }
        return file.readText()
    }

    @Test
    fun `seletores com titulo opcional nao renderizam Text quando blank`() {
        val components = readSource("ui/screens/SettingsComponents.kt")
        listOf(
            "SettingsChipSelectorRow",
            "SettingsMaterialVariantSelectorRow",
            "SettingsGlassVariantSelectorRow",
            "SettingsNothingVariantSelectorRow",
            "SettingsAccentPaletteRow",
        ).forEach { name ->
            assertTrue(
                "$name deve declarar title opcional",
                components.contains("$name(\n    title: String? = null") ||
                    (components.contains("fun $name(") && components.contains("title: String? = null")),
            )
        }
        assertTrue("guard isNullOrBlank deve existir nos seletores", components.contains("if (!title.isNullOrBlank())"))
        assertTrue("contagem de guards deve cobrir os 5 seletores", components.split("if (!title.isNullOrBlank())").size - 1 >= 5)
    }

    @Test
    fun `esqueleto unico de Aparencia nao destroi a arvore nem usa hack de 12 frames`() {
        val settings = readSource("ui/screens/SettingsScreen.kt")
        val appearance = readSource("ui/screens/settings/AppearanceSettingsPane.kt")

        assertFalse("SettingsScreen não deve ter when(designProfile)", settings.contains("when (designProfile)"))
        assertFalse("AppearanceSettingsPane não deve ter when(designProfile)", appearance.contains("when (designProfile)"))
        assertFalse("hack repeat(12) removido", settings.contains("repeat(12)"))
        assertFalse("hack withFrameNanos removido", settings.contains("withFrameNanos"))
        assertFalse("parkFocusOnStableSettings removido", settings.contains("parkFocusOnStableSettings"))

        assertTrue("AppearanceSettingsPane mantém seletores unificados", appearance.contains("title = null,"))
        assertTrue(appearance.contains("when (uiState.menuThemeMode)"))
        assertTrue(appearance.contains("SettingsMaterialVariantSelectorRow("))
        assertTrue(appearance.contains("SettingsGlassVariantSelectorRow("))
        assertTrue(appearance.contains("SettingsNothingVariantSelectorRow("))
    }

    @Test
    fun `chip nao trunca rotulos com reticencias`() {
        val cards = readSource("ui/components/PureGCards.kt")
        val chipStart = cards.indexOf("fun PureGFilterChip(")
        val chipEnd = cards.indexOf("fun PureGStatusPill(", chipStart)
        val chipBlock = cards.substring(chipStart, chipEnd)
        assertFalse("chip nao deve usar Ellipsis no rotulo", chipBlock.contains("TextOverflow.Ellipsis"))
        assertTrue("chip deve permitir 2 linhas visiveis", chipBlock.contains("maxLines = 2") && chipBlock.contains("TextOverflow.Visible"))

        val topBar = readSource("ui/navigation/TopNavigationBar.kt")
        assertTrue("TopNavigationBar blinda autoSelect", topBar.contains("autoSelectEnabled"))
        assertTrue("todas as abas auto-selecionam ao focar", topBar.contains("autoSelectEnabled = true"))
    }
}
