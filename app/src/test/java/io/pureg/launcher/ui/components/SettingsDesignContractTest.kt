package io.pureg.launcher.ui.components

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contratos do novo desenho de Definições verificados por inspeção de fonte:
 * painéis flutuantes, botão "Atualizar" inline condicional, nomes sem marcas registadas
 * e ausência de duplicação de opções entre secções.
 */
class SettingsDesignContractTest {

    private val appRoot: File = run {
        val candidates = listOf(
            File("app/src/main/java/io/pureg/launcher"),
            File("src/main/java/io/pureg/launcher"),
            File("../app/src/main/java/io/pureg/launcher"),
        )
        candidates.firstOrNull { it.isDirectory } ?: File("app/src/main/java/io/pureg/launcher")
    }

    private fun read(relative: String): String {
        val file = File(appRoot, relative)
        assertTrue("ficheiro não encontrado: ${file.absolutePath}", file.isFile)
        return file.readText()
    }

    @Test
    fun `definicoes Stitch 6-4 categorias com modal Sobre e sem legado Nuvio`() {
        val source = read("ui/screens/SettingsScreen.kt")
        assertTrue(source.contains("PureGTokens.Scrim.copy(alpha = 0.28f)"))
        assertTrue("categoria ativa abre imediatamente visível", source.contains("mutableStateOf(true)"))
        assertFalse("sem split legado Nuvio 0.34f", source.contains(".weight(0.34f)"))
        assertFalse("sem split legado Nuvio 0.66f", source.contains(".weight(0.66f)"))
        assertFalse("sem SettingsMasterItem legado", source.contains("SettingsMasterItem("))
        assertTrue("Sobre sai da barra para modal tematico", source.contains("showAboutModal"))
        assertTrue("blindagem de foco acima do when", source.contains("stableSettingsFocusRequester") && source.contains(".focusTarget()"))
    }

    @Test
    fun `botao atualizar e inline e condicional ao estado do updater`() {
        val settings = read("ui/screens/SettingsScreen.kt") + read("ui/about/AboutSettingsModal.kt")
        val chrome = read("ui/components/SettingsPanelChrome.kt")
        val githubGatewayFile = listOf(
            File("app/src/github/java/io/pureg/launcher/feature/updater/FlavorUpdaterGateway.kt"),
            File("src/github/java/io/pureg/launcher/feature/updater/FlavorUpdaterGateway.kt"),
            File("../app/src/github/java/io/pureg/launcher/feature/updater/FlavorUpdaterGateway.kt"),
        ).first { it.isFile }
        val githubGateway = githubGatewayFile.readText()

        // Condicional ao estado real do updater (isolado em FlavorUpdaterGateway do flavor github).
        assertTrue(settings.contains("updaterNotice?.isUpdateAvailable == true"))
        assertTrue(settings.contains("updateAvailable -> stringResource(R.string.settings_update_action)"))
        assertTrue(settings.contains("updateChecking -> stringResource(R.string.settings_update_checking)"))
        assertTrue(settings.contains("updaterGateway.UpdaterDialog"))
        assertTrue(githubGateway.contains("UpdatePhase.UPDATE_AVAILABLE"))
        assertTrue(githubGateway.contains("controller.downloadAndInstall()"))

        // O rótulo alterna entre Atualizar / Verificar atualizações / A verificar.
        assertTrue(chrome.contains("R.string.settings_update_action"))
        assertTrue(chrome.contains("R.string.settings_update_check"))
        assertTrue(chrome.contains("R.string.settings_update_checking"))
    }

    @Test
    fun `nomes visiveis nao usam marcas registadas`() {
        val strings = File(
            File(appRoot, "../../../../res").canonicalPath,
        )
        val baseStrings = run {
            val candidates = listOf(
                File("app/src/main/res/values/strings.xml"),
                File("src/main/res/values/strings.xml"),
            )
            candidates.firstOrNull { it.isFile } ?: File("app/src/main/res/values/strings.xml")
        }
        assertTrue("strings.xml não encontrado", baseStrings.isFile)
        val text = baseStrings.readText()

        // Novos nomes presentes.
        assertTrue(text.contains(">PureG Material<"))
        assertTrue(text.contains(">PureG Glass<"))
        assertTrue(text.contains(">PureG Nothing<"))
        assertTrue(text.contains(">Monochrome<"))
        assertTrue(text.contains(">Crystal<"))
        assertTrue(text.contains(">Prism<"))

        // Marcas antigas fora das strings de UI.
        assertFalse("Google TV como nome de tema", text.contains(">TV Material (Google TV)<"))
        assertFalse("tvOS como nome de tema", text.contains(">Liquid Glass / tvOS<"))
        assertFalse("Nothing OS como nome de tema", text.contains(">Nothing OS<"))
        assertFalse("Black & White", text.contains(">Black &amp; White<"))
        assertFalse("Clear Glass", text.contains(">Clear Glass<"))
        assertFalse("Original Icon Colors", text.contains(">Original Icon Colors<"))
    }

    @Test
    fun `protetor de ecra abre submenu e so uma acao vai ao Android`() {
        val source = read("ui/screens/SettingsScreen.kt")
        // A categoria renderiza o submenu da PureG (wallpaper + protetor), nunca salta sozinha.
        assertTrue(source.contains("SettingsSection.BACKGROUND_LOCK -> {"))
        assertTrue(source.contains("R.string.settings_nav_dynamic_wallpaper"))
        // A única ação que abre o Android está explicitamente identificada.
        assertTrue(source.contains("R.string.settings_lock_android_action_title"))
        assertTrue(source.contains("SystemIntentHelper.openDreamSettings(context)"))
        // A categoria não pode ter um onClick que abra diretamente o sistema.
        assertFalse(
            "a categoria não deve abrir ACTION_DREAM_SETTINGS diretamente",
            source.contains("selectedCategory = SettingsSection.BACKGROUND_LOCK\n                                    onOpenDream"),
        )
    }

    @Test
    fun `nao existem seccoes duplicadas no painel`() {
        val source = read("ui/screens/SettingsScreen.kt")
        // Cada secção aparece uma única vez no 'when' de conteúdo.
        // `meta()` (1×) + `liveSubtitle` no rail esquerdo (1×) + `when` de conteúdo (1×) = no máximo 3 ocorrências.
        listOf(
            "SettingsSection.APPEARANCE ->",
            "SettingsSection.BACKGROUND_LOCK ->",
            "SettingsSection.WATCH_NEXT ->",
            "SettingsSection.SYSTEM_PERFORMANCE ->",
        ).forEach { marker ->
            val count = source.lineSequence().count { it.contains(marker) && it.trimStart().startsWith(marker) }
            assertTrue("$marker aparece $count vezes (esperado <= 3)", count <= 3)
        }
    }
}
