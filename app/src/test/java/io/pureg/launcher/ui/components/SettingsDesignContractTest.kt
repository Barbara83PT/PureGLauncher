package io.pureg.launcher.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Contratos do novo desenho de Definições PureG Pro Split-View / 5 painéis modulares:
 * esqueleto único para os 9 perfis, botão "Atualizar" condicional por flavor,
 * nomes sem marcas registadas e ausência de duplicação de opções.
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
    fun `definicoes Split-View 5 categorias sem legado Nuvio nem AboutModal gigante`() {
        val source = read("ui/screens/SettingsScreen.kt")
        assertTrue(source.contains("HomeLivePreviewPane("))
        assertTrue(source.contains("widthIn(min = 380.dp, max = 440.dp)"))
        assertFalse("sem split legado Nuvio 0.34f", source.contains(".weight(0.34f)"))
        assertFalse("sem split legado Nuvio 0.66f", source.contains(".weight(0.66f)"))
        assertFalse("sem SettingsMasterItem legado", source.contains("SettingsMasterItem("))
        assertFalse("AboutSettingsModal de 640dp foi eliminado", source.contains("AboutSettingsModal("))
        assertFalse("zero when(designProfile) destrutivo em SettingsScreen", source.contains("when (designProfile)"))
        assertFalse("zero hack de 12 frames", source.contains("repeat(12)"))
    }

    @Test
    fun `atualizacoes estao integradas e condicionadas ao flavor github`() {
        val settings = read("ui/screens/SettingsScreen.kt")
        val advanced = read("ui/screens/settings/AdvancedAboutSettingsPane.kt")
        val githubGatewayFile = listOf(
            File("app/src/github/java/io/pureg/launcher/feature/updater/FlavorUpdaterGateway.kt"),
            File("src/github/java/io/pureg/launcher/feature/updater/FlavorUpdaterGateway.kt"),
            File("../app/src/github/java/io/pureg/launcher/feature/updater/FlavorUpdaterGateway.kt"),
        ).first { it.isFile }
        val githubGateway = githubGatewayFile.readText()

        assertTrue(advanced.contains("BuildConfig.ENABLE_GITHUB_UPDATER && updaterSupported"))
        assertTrue(advanced.contains("R.string.settings_updater_title"))
        assertTrue(advanced.contains("updaterNotice?.isUpdateAvailable == true"))
        assertTrue(settings.contains("updaterGateway.UpdaterDialog"))
        assertTrue(githubGateway.contains("UpdatePhase.UPDATE_AVAILABLE"))
        assertTrue(githubGateway.contains("controller.downloadAndInstall()"))
    }

    @Test
    fun `nomes visiveis nao usam marcas registadas`() {
        val baseStrings = run {
            val candidates = listOf(
                File("app/src/main/res/values/strings.xml"),
                File("src/main/res/values/strings.xml"),
            )
            candidates.firstOrNull { it.isFile } ?: File("app/src/main/res/values/strings.xml")
        }
        assertTrue("strings.xml não encontrado", baseStrings.isFile)
        val text = baseStrings.readText()

        assertTrue(text.contains(">PureG Material<"))
        assertTrue(text.contains(">PureG Glass<"))
        assertTrue(text.contains(">PureG Nothing<"))
        assertTrue(text.contains(">Monochrome<"))
        assertTrue(text.contains(">Crystal<"))
        assertTrue(text.contains(">Prism<"))

        assertFalse("Google TV como nome de tema", text.contains(">TV Material (Google TV)<"))
        assertFalse("tvOS como nome de tema", text.contains(">Liquid Glass / tvOS<"))
        assertFalse("Nothing OS como nome de tema", text.contains(">Nothing OS<"))
        assertFalse("Black & White", text.contains(">Black &amp; White<"))
        assertFalse("Clear Glass", text.contains(">Clear Glass<"))
        assertFalse("Original Icon Colors", text.contains(">Original Icon Colors<"))
    }

    @Test
    fun `protetor de ecra abre submenu e so uma acao vai ao Android`() {
        val settings = read("ui/screens/SettingsScreen.kt")
        val wallLock = read("ui/screens/settings/WallpaperLockSettingsPane.kt")
        assertTrue(settings.contains("SettingsSection.BACKGROUND_LOCK -> WallpaperLockSettingsPane("))
        assertTrue(wallLock.contains("R.string.settings_nav_dynamic_wallpaper"))
        assertTrue(wallLock.contains("R.string.settings_lock_android_action_title"))
        assertTrue(wallLock.contains("SystemIntentHelper.openDreamSettings(context)"))
        assertFalse(
            "a categoria não deve abrir ACTION_DREAM_SETTINGS diretamente",
            settings.contains("selectedCategory = SettingsSection.BACKGROUND_LOCK\n                                    onOpenDream"),
        )
    }

    @Test
    fun `nao existem seccoes duplicadas no painel`() {
        val source = read("ui/screens/SettingsScreen.kt")
        listOf(
            "SettingsSection.APPEARANCE ->",
            "SettingsSection.BACKGROUND_LOCK ->",
            "SettingsSection.WATCH_NEXT ->",
            "SettingsSection.GENERAL_SYSTEM ->",
            "SettingsSection.ADVANCED_ABOUT ->",
        ).forEach { marker ->
            val count = source.lineSequence().count { it.contains(marker) && it.trimStart().startsWith(marker) }
            assertTrue("$marker aparece $count vezes (esperado <= 2)", count <= 2)
        }
    }
}
