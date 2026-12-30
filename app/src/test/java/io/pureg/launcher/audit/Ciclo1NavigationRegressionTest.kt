package io.pureg.launcher.audit

import io.pureg.launcher.ui.components.OnboardingNavigationPolicy
import io.pureg.launcher.ui.theme.TvFocusDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Regressões do Ciclo 1 (Auditorias 1+2):
 * - ausência total de `SettingsAccordionSection`/`openSections`/`toggleSection`;
 * - CIMA do conteúdo aponta para `activeCategoryRequester` (nunca TopBar direto);
 * - BACK em 2 fases cobre o rodapé; Sobre abre modal em deep-link (sem painel vazio);
 * - `selectedCategory` com `rememberSaveable`;
 * - chips "Fechar" em Pesquisa e Notificações; ponte RTL na Pesquisa; Onboarding passo 0 sai;
 * - escala de foco unificada (constantes em TvFocusDefaults, sem órfãs nas paletas).
 */
class Ciclo1NavigationRegressionTest {

    private fun read(rel: String): String {
        val candidates = listOf(
            File("app/src/main/java/io/pureg/launcher/$rel"),
            File("src/main/java/io/pureg/launcher/$rel"),
        )
        return candidates.first { it.isFile }.readText()
    }

    private fun readTestTree(): String =
        File("app/src").walkTopDown()
            .filter { it.isFile && it.extension == "kt" && !it.path.contains("Ciclo1NavigationRegressionTest") && !it.path.contains("SettingsInitialStateAndNuvio") }
            .joinToString("\n") { it.readText() }

    @Test
    fun `zero acordeoes nem estado de expansao em todo o projeto`() {
        val tree = readTestTree()
        // Excluir este próprio ficheiro de teste das verificações de fonte.
        assertFalse(tree.contains("SettingsAccordionSection"))
        assertFalse(tree.contains("openSections"))
        assertFalse(tree.contains("toggleSection("))
        // strings órfãs de estado removidas do recurso base
        val stringsFile = listOf(
            File("app/src/main/res/values/strings.xml"),
            File("src/main/res/values/strings.xml"),
        ).first { it.isFile }
        val strings = stringsFile.readText()
        assertFalse(strings.contains("settings_section_state_open"))
        assertFalse(strings.contains("settings_section_state_closed"))
    }

    @Test
    fun `CIMA do conteudo fixa o topo da seccao ativa e nunca foge direto para a TopBar`() {
        val components = read("ui/screens/SettingsComponents.kt")
        assertTrue(components.contains("up = FocusRequester.Cancel"))
        assertFalse(
            "o helper não pode continuar a subir direto para a engrenagem",
            components.contains("up = topBarFocusRequester ?: activeCategoryRequester"),
        )
        // O rail lateral continua a ser o único caminho CIMA -> TopBar nos 3 temas.
        val glass = read("ui/themes/glass/GlassSettingsScreen.kt")
        val settings = read("ui/screens/SettingsScreen.kt")
        assertTrue(glass.contains("topBarSettingsFocusRequester ?: FocusRequester.Cancel"))
        assertTrue(glass.contains("LocalSettingsCategoryTabsOnTop provides false"))
        assertTrue(settings.contains("topBarSettingsFocusRequester"))
    }

    @Test
    fun `BACK de 2 estagios volta ao rail lateral e deep-link Sobre abre Avancado e Sobre`() {
        val settings = read("ui/screens/SettingsScreen.kt")
        assertTrue(settings.contains("BackHandler(enabled = !hasModalOpen && !showInlineUpdaterPane)"))
        assertTrue(settings.contains("SettingsBackAction.FocusSidebar"))
        assertTrue(settings.contains("SettingsBackAction.ExitToHome"))
        assertTrue(settings.contains("aboutAnchorFocusRequester"))
        assertTrue(settings.contains("target.openAboutModal"))
        assertTrue(settings.contains("SettingsSection.ADVANCED_ABOUT"))
    }

    @Test
    fun `selectedCategory sobrevive a recreate via rememberSaveable`() {
        val settings = read("ui/screens/SettingsScreen.kt")
        assertTrue(settings.contains("rememberSaveable("))
        assertTrue(settings.contains("selectedCategory by rememberSaveable"))
    }

    @Test
    fun `Pesquisa e Perfis fora da cadeia ativa`() {
        // A Lupa e o avatar foram removidos da TopBar e os diálogos já não abrem:
        // nem MainActivity nem TopBar os invocam (ficheiros podem existir dormentes).
        assertFalse(read("MainActivity.kt").contains("showGlobalSearch = true"))
        val topbar = read("ui/navigation/TopNavigationBar.kt")
        assertFalse(topbar.contains("topbar_search"))
        assertFalse(topbar.contains("showSearchButton"))
        assertFalse(topbar.contains("showProfileButton"))
    }

    @Test
    fun `TopBar auto-seleciona qualquer aba ao focar exceto com subpainel inline aberto`() {
        val topbar = read("ui/navigation/TopNavigationBar.kt")
        assertTrue(
            "auto-select ativo fora do bloqueio do subpainel inline",
            topbar.contains("autoSelectEnabled = !isSettingsSubpaneOpen"),
        )
        assertTrue(
            "foco da TopBar bloqueado durante subpainel inline",
            topbar.contains("canFocus = !isSettingsSubpaneOpen"),
        )
        assertTrue("debounce zero nas abas", topbar.contains("debounceMillis = 0L"))
        assertTrue("engrenagem terminal visível", topbar.contains("end = FocusRequester.Cancel") && topbar.contains("topbar_settings"))
    }

    @Test
    fun `WeatherCityDialog sem deteção nem sugestões rápidas fixas`() {
        val city = read("ui/components/WeatherCityDialog.kt")
        val autocomplete = read("ui/components/CitySearchAutocompleteSection.kt")
        assertFalse(city.contains("dw_city_dialog_auto_detect"))
        assertFalse(city.contains("weather_dialog_quick_cities"))
        assertFalse(city.contains("onAutoDetect"))
        assertFalse(city.contains("onSelectQuickCity"))
        assertTrue(city.contains("CitySearchAutocompleteSection("))
        assertTrue(autocomplete.contains("weather_dialog_clear"))
        assertTrue(autocomplete.contains("CITY_AUTOCOMPLETE_DEBOUNCE_MS"))
    }

    @Test
    fun `onboarding BACK no passo 0 sai na politica pura`() {
        assertEquals(
            OnboardingNavigationPolicy.BackOutcome.ExitOnboarding,
            OnboardingNavigationPolicy.resolveBackAction(currentStep = 0, isMicroIntroVisible = false),
        )
        assertEquals(
            OnboardingNavigationPolicy.BackOutcome.DismissIntro,
            OnboardingNavigationPolicy.resolveBackAction(currentStep = 0, isMicroIntroVisible = true),
        )
        assertEquals(
            OnboardingNavigationPolicy.BackOutcome.GoToStep(0),
            OnboardingNavigationPolicy.resolveBackAction(currentStep = 1, isMicroIntroVisible = false),
        )
    }

    @Test
    fun `escala de foco unificada sem orfas nas paletas`() {
        // Constantes centrais presentes e sensatas.
        assertTrue(TvFocusDefaults.SCALE_ULTRA_BANNER in 1.0f..1.1f)
        assertTrue(TvFocusDefaults.SCALE_HIGHLIGHT_BANNER > TvFocusDefaults.SCALE_HIGHLIGHT_ROW)
        // Nenhuma palette declara escalas por tipo (órfãs removidas).
        for (rel in listOf("ui/theme/GlassPalette.kt", "ui/theme/NothingPalette.kt")) {
            assertFalse(
                "$rel não pode declarar focusScaleCard/Chip/Tile",
                read(rel).contains("focusScaleCard"),
            )
        }
        // tvFocusHighlight delega nas constantes centrais.
        val defaults = read("ui/theme/TvFocusDefaults.kt")
        assertTrue(defaults.contains("SCALE_HIGHLIGHT_BANNER"))
        assertTrue(defaults.contains("scheme.focusScale"))
    }

    @Test
    fun `dialogos de Definicoes e grelhas declaram restauro de foco`() {
        for (rel in listOf(
            "ui/components/LanguageSelectorDialog.kt",
            "ui/components/WeatherCityDialog.kt",
            "ui/components/HomeButtonConfigDialog.kt",
            "ui/components/AppInfoDialog.kt",
            "ui/components/AppContextMenuDialog.kt",
            "ui/components/SelectFavoritesDialog.kt",
            "ui/components/AccessibilityDisclosureDialog.kt",
        )) {
            assertTrue("$rel deve declarar onClosedFocusRequester", read(rel).contains("onClosedFocusRequester"))
        }
    }

    @Test
    fun `titulo duplicado da barra superior corrigido e Mensagem Diaria em Avancado`() {
        val appearance = read("ui/screens/settings/AppearanceSettingsPane.kt")
        val count = appearance.split("settings_section_home_topbar_title").size - 1
        assertEquals("só um uso do título da barra superior", 1, count)
        val advanced = read("ui/screens/settings/AdvancedAboutSettingsPane.kt")
        assertTrue(advanced.contains("settings_personal_message_title"))
    }
}
