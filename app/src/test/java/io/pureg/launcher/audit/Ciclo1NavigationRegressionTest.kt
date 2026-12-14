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
    fun `CIMA do conteudo aponta para a categoria ativa e nunca direto para a TopBar`() {
        val components = read("ui/screens/SettingsComponents.kt")
        assertTrue(components.contains("up = activeCategoryRequester"))
        assertFalse(
            "o helper não pode continuar a subir direto para a engrenagem",
            components.contains("up = topBarFocusRequester ?: activeCategoryRequester"),
        )
        // A strip continua a ser o único caminho CIMA -> TopBar.
        val settings = read("ui/screens/SettingsScreen.kt")
        assertTrue(settings.contains("up = topBarSettingsFocusRequester"))
    }

    @Test
    fun `rodape Sobre tem up de volta e BACK de 2 fases cobre o rodape`() {
        val settings = read("ui/screens/SettingsScreen.kt")
        assertTrue(settings.contains("up = rightPanelFirstItemRequester") ||
            settings.contains(".onFocusChanged { isFooterFocused = it.isFocused }"))
        assertTrue(settings.contains("isFooterFocused"))
        assertTrue(settings.contains("(isRightPanelFocused || isFooterFocused)"))
        // deep-link Sobre abre o modal em vez de renderizar painel vazio:
        assertTrue(settings.contains("target.section == SettingsSection.ABOUT_UPDATES"))
        assertTrue(settings.contains("showAboutModal = true"))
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
        assertFalse(topbar.contains("testTag = \"topbar_search\"") && topbar.contains("showSearchButton: Boolean = true"))
        assertFalse(topbar.contains("showProfileButton: Boolean = true"))
    }

    @Test
    fun `TopBar auto-seleciona qualquer aba ao focar`() {
        val topbar = read("ui/navigation/TopNavigationBar.kt")
        assertTrue("autoSelect sempre ativo nas abas", topbar.contains("autoSelectEnabled = true"))
        assertTrue("debounce zero nas abas", topbar.contains("debounceMillis = 0L"))
        assertTrue("engrenagem terminal visível", topbar.contains("end = FocusRequester.Cancel") && topbar.contains("topbar_settings"))
    }

    @Test
    fun `WeatherCityDialog sem deteção nem sugestões rápidas`() {
        val city = read("ui/components/WeatherCityDialog.kt")
        assertFalse(city.contains("dw_city_dialog_auto_detect"))
        assertFalse(city.contains("weather_dialog_quick_cities"))
        assertFalse(city.contains("onAutoDetect"))
        assertFalse(city.contains("onSelectQuickCity"))
        assertTrue(city.contains("dw_city_dialog_search"))
        assertTrue(city.contains("weather_dialog_clear"))
    }

    @Test
    fun `Notificacoes tem chip Fechar focavel`() {
        val notif = read("ui/components/NotificationsCenterDialog.kt")
        assertTrue(notif.contains("R.string.app_menu_close"))
        assertTrue(notif.contains("onClick = { close() }"))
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
        for (rel in listOf("ui/theme/GlassPalette.kt", "ui/theme/MaterialPalette.kt", "ui/theme/NothingPalette.kt")) {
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
    fun `titulo duplicado da barra superior corrigido para Mensagem Pessoal`() {
        val settings = read("ui/screens/SettingsScreen.kt")
        val count = settings.split("settings_section_home_topbar_title").size - 1
        assertEquals("só um uso do título da barra superior", 1, count)
        assertTrue(settings.contains("settings_personal_message_title"))
    }
}
