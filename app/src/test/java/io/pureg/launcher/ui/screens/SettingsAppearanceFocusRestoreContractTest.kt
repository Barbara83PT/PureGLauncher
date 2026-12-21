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
    fun `seletor com titulo opcional nao renderiza Text quando blank`() {
        val components = readSource("ui/screens/SettingsComponents.kt")
        assertTrue(
            "SettingsChipSelectorRow deve declarar title opcional",
            components.contains("fun <T> SettingsChipSelectorRow(") && components.contains("title: String? = null"),
        )
        assertTrue("guard isNullOrBlank deve existir em SettingsChipSelectorRow", components.contains("if (!title.isNullOrBlank())"))
    }

    @Test
    fun `esqueleto unico de Aparencia nao destroi a arvore nem usa hack de 12 frames`() {
        val settings = readSource("ui/screens/SettingsScreen.kt")
        val appearance = readSource("ui/screens/settings/AppearanceSettingsPane.kt")

        assertFalse("SettingsScreen não deve ter when(designProfile)", settings.contains("when (designProfile)"))
        assertFalse("AppearanceSettingsPane não deve ter when(designProfile)", appearance.contains("when (designProfile)"))
        assertFalse("hack repeat(12) removido", settings.contains("repeat(12)"))
        assertTrue("aguarda 1 frame antes de restaurar foco no tema selecionado", settings.contains("withFrameNanos { }"))
        assertFalse("parkFocusOnStableSettings removido", settings.contains("parkFocusOnStableSettings"))

        val components = readSource("ui/screens/SettingsComponents.kt")
        val onboarding = readSource("ui/components/OnboardingSetupDialog.kt")
        assertTrue("AppearanceSettingsPane usa seletor direto dos 3 temas", appearance.contains("SettingsThemeDirectSelectorRow("))
        assertTrue("AppearanceSettingsPane mantém iluminacao unificada", appearance.contains("title = null,"))
        assertFalse("zero seletores de sub-variantes ou monocromo", appearance.contains("VariantSelectorRow") || appearance.contains("nothingMonoDirectInversion"))
        assertFalse("sem strings *_variant_* na UI", components.contains("_variant_") || appearance.contains("_variant_") || onboarding.contains("_variant_"))
        assertTrue("cartões de tema usam descrições limpas sem variantes", components.contains("settings_menu_theme_material_desc") && components.contains("settings_menu_theme_glass_desc") && components.contains("settings_menu_theme_nothing_desc"))
        assertFalse("Onboarding sem referencias a variantes no seletor de tema", onboarding.contains("MaterialVariant") || onboarding.contains("LiquidGlassVariant") || onboarding.contains("NothingVariant"))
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
