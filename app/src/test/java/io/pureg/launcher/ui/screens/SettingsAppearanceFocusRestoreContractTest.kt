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
            assertTrue("$name deve declarar title opcional", components.contains("$name(\n    title: String? = null") || components.contains("fun $name(") && components.contains("title: String? = null"))
        }
        assertTrue("guard isNullOrBlank deve existir nos seletores", components.contains("if (!title.isNullOrBlank())"))
        assertTrue("contagem de guards deve cobrir os 5 seletores", components.split("if (!title.isNullOrBlank())").size - 1 >= 5)
    }

    @Test
    fun `Aparencia usa title null dentro de cartoes linhas e prateleiras`() {
        val settings = readSource("ui/screens/SettingsScreen.kt")
        assertTrue(settings.contains("title = null,"))
        assertTrue("prateleira 01", settings.contains("settings_shelf_theme_title"))
        assertTrue("prateleira 02 Nothing", settings.contains("settings_shelf_variant_nothing_title"))
        assertTrue("prateleira 03 iluminacao", settings.contains("settings_shelf_lighting_title"))
        assertTrue("prateleira 04 personalizacao", settings.contains("settings_shelf_personalization_title"))
        // ordem sequencial no bloco Mono: 01 antes de 02 antes de 03 antes de 04
        val monoStart = settings.indexOf("PureGDesignProfile.NOTHING_MONO ->")
        val monoBlock = settings.substring(monoStart, monoStart + 6000)
        val i01 = monoBlock.indexOf("settings_shelf_theme_title")
        val i02 = monoBlock.indexOf("settings_shelf_variant_nothing_title")
        val i03 = monoBlock.indexOf("settings_shelf_lighting_title")
        val i04 = monoBlock.indexOf("settings_shelf_personalization_title")
        assertTrue("ordem 01<02", i01 in 0 until i02)
        assertTrue("ordem 02<03", i02 in 0 until i03)
        assertTrue("ordem 03<04", i03 in 0 until i04)
        assertFalse("nao deve restar titulo duplicado de variante curta dentro de cartao", settings.contains("title = stringResource(R.string.settings_variant_short_title)"))
    }

    @Test
    fun `chip nao trunca rotulos com reticencias`() {
        val cards = readSource("ui/components/PureGCards.kt")
        val chipStart = cards.indexOf("fun PureGFilterChip(")
        val chipEnd = cards.indexOf("fun PureGStatusPill(", chipStart)
        val chipBlock = cards.substring(chipStart, chipEnd)
        assertFalse("chip nao deve usar Ellipsis no rotulo", chipBlock.contains("TextOverflow.Ellipsis"))
        assertTrue("chip deve permitir 2 linhas visiveis", chipBlock.contains("maxLines = 2") && chipBlock.contains("TextOverflow.Visible"))
    }

    @Test
    fun `restauracao de foco tenta varios frames ate ao no anexado`() {
        val settings = readSource("ui/screens/SettingsScreen.kt")
        assertTrue(settings.contains("pendingRestoreAppearanceFocusKey"))
        assertTrue(settings.contains("withFrameNanos"))
        assertTrue(settings.contains("repeat(12)"))
        assertTrue(settings.contains("appearanceFocusRequesters[focusKey]?.requestFocus()") || settings.contains("requester.requestFocus()"))
        // nao deve limpar a chave antes de confirmar sucesso
        assertTrue(settings.contains("if (restored)"))
    }

    @Test
    fun `contentor estavel fica acima do when e o foco estaciona antes da troca`() {
        val settings = readSource("ui/screens/SettingsScreen.kt")
        assertTrue("stableSettingsFocusRequester declarado", settings.contains("val stableSettingsFocusRequester = remember { FocusRequester() }"))
        assertTrue("focusTarget ligado ao contentor pai", settings.contains(".focusRequester(stableSettingsFocusRequester)") && settings.contains(".focusTarget()"))
        val stableIdx = settings.indexOf(".focusRequester(stableSettingsFocusRequester)")
        val whenIdx = settings.indexOf("when (designProfile) {", stableIdx)
        assertTrue("contentor estavel deve ficar acima do when(designProfile)", stableIdx in 0 until whenIdx)
        assertTrue("parkFocusOnStableSettings definido", settings.contains("fun parkFocusOnStableSettings()"))
        // cada troca de familia/variante/paleta/modo estaciona antes do callback
        val parkCount = settings.split("parkFocusOnStableSettings()").size - 1
        assertTrue("park deve ser chamado em todas as trocas da Aparencia (encontrados $parkCount)", parkCount >= 10)
        listOf(
            "onMenuThemeModeChange(mode)",
            "onMaterialVariantChange(variant)",
            "onNothingVariantChange(variant)",
            "onLiquidGlassVariantChange(variant)",
            "onGlassDayNightModeChange(mode)",
            "onExpressiveAccentPaletteChange(palette)",
            "onPrismaAccentPaletteChange(palette)",
            "onGlyphAccentPaletteChange(palette)",
        ).forEach { call ->
            val callIdx = settings.indexOf(call)
            val parkIdx = settings.lastIndexOf("parkFocusOnStableSettings()", callIdx)
            assertTrue("park antes de $call", parkIdx in 0 until callIdx && callIdx - parkIdx < 300)
        }
        val topBar = readSource("ui/navigation/TopNavigationBar.kt")
        assertTrue("TopNavigationBar blinda autoSelect", topBar.contains("autoSelectEnabled"))
        assertTrue("todas as abas auto-selecionam ao focar", topBar.contains("autoSelectEnabled = true"))
    }
}
