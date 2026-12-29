package io.pureg.launcher.feature.updater

import io.pureg.launcher.ui.navigation.SettingsSection
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Regressão do bug do painel de Atualizações (GitHub) a fechar-se sozinho na TV:
 * - a categoria ativa não pode ser trocada por `autoSelectOnFocus` com o subpainel aberto;
 * - `showInlineUpdaterPane` sobrevive a recriação (rememberSaveable);
 * - não existe fecho automático por `LaunchedEffect(selectedCategory)`;
 * - o foco fica contido no subpainel (`focusGroup` + `focusRestorer`);
 * - o passo de instalação chama o instalador do sistema sem fechar o subpainel.
 */
class UpdaterInlinePaneStabilityTest {

    private fun readSource(relative: String): String {
        val candidates = listOf(
            File("app/src/main/java/io/pureg/launcher/$relative"),
            File("src/main/java/io/pureg/launcher/$relative"),
            File("app/src/github/java/io/pureg/launcher/$relative"),
            File("src/github/java/io/pureg/launcher/$relative"),
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: error("Fonte não encontrada: $relative")
        return file.readText()
    }

    @Test
    fun `politica impede troca automatica de categoria e fecho involuntario`() {
        assertFalse(UpdaterInlinePanePolicy.shouldAcceptAutoCategorySelection(isInlinePaneOpen = true))
        assertTrue(UpdaterInlinePanePolicy.shouldAcceptAutoCategorySelection(isInlinePaneOpen = false))

        assertTrue(
            UpdaterInlinePanePolicy.shouldCloseOnExplicitNavigation(
                isInlinePaneOpen = true,
                targetSection = SettingsSection.APPEARANCE,
            ),
        )
        assertFalse(
            UpdaterInlinePanePolicy.shouldCloseOnExplicitNavigation(
                isInlinePaneOpen = true,
                targetSection = SettingsSection.ADVANCED_ABOUT,
            ),
        )
        assertFalse(
            UpdaterInlinePanePolicy.shouldCloseOnExplicitNavigation(
                isInlinePaneOpen = false,
                targetSection = SettingsSection.APPEARANCE,
            ),
        )

        assertTrue(UpdaterInlinePanePolicy.shouldIgnoreImmediateBackChipDismiss(elapsedSinceOpenMs = 0L))
        assertTrue(UpdaterInlinePanePolicy.shouldIgnoreImmediateBackChipDismiss(elapsedSinceOpenMs = 299L))
        assertFalse(UpdaterInlinePanePolicy.shouldIgnoreImmediateBackChipDismiss(elapsedSinceOpenMs = 300L))
        assertFalse(UpdaterInlinePanePolicy.shouldIgnoreImmediateBackChipDismiss(elapsedSinceOpenMs = -5L))
    }

    @Test
    fun `SettingsScreen mantem o subpainel inline estavel sem fecho automatico`() {
        val settingsSrc = readSource("ui/screens/SettingsScreen.kt")

        assertTrue(
            "showInlineUpdaterPane deve sobreviver a recriação da Activity",
            settingsSrc.contains("var showInlineUpdaterPane by rememberSaveable { mutableStateOf(false) }"),
        )
        assertTrue(
            "onFocusCategory deve respeitar a política de auto-seleção",
            settingsSrc.contains("UpdaterInlinePanePolicy.shouldAcceptAutoCategorySelection("),
        )
        assertTrue(
            "onSelectCategory deve fechar apenas em navegação explícita",
            settingsSrc.contains("UpdaterInlinePanePolicy.shouldCloseOnExplicitNavigation("),
        )

        val effectStart = settingsSrc.indexOf("LaunchedEffect(selectedCategory)")
        assertTrue("LaunchedEffect(selectedCategory) deve existir", effectStart >= 0)
        val blockEnd = settingsSrc.indexOf("\n    }", effectStart)
        val effectBlock = settingsSrc.substring(effectStart, blockEnd + 6)
        assertFalse(
            "LaunchedEffect(selectedCategory) não pode fechar automaticamente o subpainel",
            effectBlock.contains("showInlineUpdaterPane = false"),
        )
        assertFalse(
            "Não pode existir guarda legada de fecho por categoria",
            settingsSrc.contains("if (selectedCategory != SettingsSection.ADVANCED_ABOUT) {\n            showInlineUpdaterPane = false"),
        )
    }

    @Test
    fun `subpainel inline contem foco e so fecha por BACK ou Voltar explicito`() {
        val updaterSrc = readSource("ui/components/GitHubUpdaterDialog.kt")

        assertTrue(
            "O subpainel inline deve conter o foco com focusGroup",
            updaterSrc.contains(".focusGroup()"),
        )
        assertTrue(
            "O subpainel inline deve restaurar foco quando um botão focado é recriado",
            updaterSrc.contains("LaunchedEffect(state.phase)") &&
                updaterSrc.contains("paneHasFocus") &&
                updaterSrc.contains(".onFocusChanged { paneHasFocus = it.hasFocus }"),
        )
        assertTrue(
            "O chip Voltar deve ignorar o mesmo clique/OK que abriu o subpainel",
            updaterSrc.contains("UpdaterInlinePanePolicy.shouldIgnoreImmediateBackChipDismiss("),
        )
        assertTrue(
            "O fluxo de instalação deve chamar o instalador do sistema",
            updaterSrc.contains("controller.installDownloadedApk()"),
        )
        val closeCalls = Regex("""\bonClose\(\)""").findAll(updaterSrc).count()
        assertTrue(
            "onClose deve ser invocado apenas no fecho explícito (closeInlinePane)",
            closeCalls <= 1,
        )
        val backHandlerCount = Regex("""BackHandler\s*\{""").findAll(updaterSrc).count()
        assertTrue("Deve existir BackHandler no subpainel", backHandlerCount >= 1)
    }
}
