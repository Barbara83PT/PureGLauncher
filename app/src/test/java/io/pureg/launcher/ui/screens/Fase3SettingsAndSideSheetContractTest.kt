package io.pureg.launcher.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Contratos da Fase 3 (Definições Split-View / Side-Sheet + Diálogos estilo TV):
 * - 5 painéis modulares + HomeLivePreviewPane em `ui/screens/settings/`
 * - `AboutSettingsModal.kt` (640 dp) eliminado e nenhuma superfície modular força 640 dp
 * - `PureGSideSheet` ancora à direita com largura `380–440 dp`, altura `<= 470 dp` e safe-area 48/27
 * - Todos os 8 diálogos migrados usam `PureGSideSheet` com foco inicial acionável (nunca "Fechar")
 * - `PrivateDnsDialog` oculta completamente `adb shell` no flavor `playStore`
 * - `WallpaperSettingsScreen` sem coordenadas decimais no ecrã principal
 * - `WatchNextSettingsPane` diferencia ícones e move Token TMDB para sub-secção "Avançado"
 * - `GeneralSystemSettingsPane` coloca Idioma no topo
 */
class Fase3SettingsAndSideSheetContractTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    private fun appFileOptional(relativePath: String): File = listOf(
        File(relativePath),
        File("app/$relativePath"),
    ).firstOrNull { it.exists() } ?: File("app/$relativePath")

    @Test
    fun `AboutSettingsModal de 640dp foi eliminado e zero altura 640dp existe`() {
        assertFalse(
            "AboutSettingsModal.kt deve ser removido",
            appFileOptional("src/main/java/io/pureg/launcher/ui/about/AboutSettingsModal.kt").exists(),
        )
        val targets = listOf(
            "src/main/java/io/pureg/launcher/ui/screens/SettingsScreen.kt",
            "src/main/java/io/pureg/launcher/ui/glass/PureGSideSheet.kt",
            "src/main/java/io/pureg/launcher/ui/screens/settings/AdvancedAboutSettingsPane.kt",
        )
        targets.forEach { rel ->
            val src = appFile(rel).readText()
            assertFalse("$rel não pode usar 640.dp", src.contains("640.dp"))
        }
    }

    @Test
    fun `cinco paineis modulares e HomeLivePreviewPane existem`() {
        val panes = listOf(
            "src/main/java/io/pureg/launcher/ui/screens/settings/HomeLivePreviewPane.kt",
            "src/main/java/io/pureg/launcher/ui/screens/settings/AppearanceSettingsPane.kt",
            "src/main/java/io/pureg/launcher/ui/screens/settings/WallpaperLockSettingsPane.kt",
            "src/main/java/io/pureg/launcher/ui/screens/settings/WatchNextSettingsPane.kt",
            "src/main/java/io/pureg/launcher/ui/screens/settings/GeneralSystemSettingsPane.kt",
            "src/main/java/io/pureg/launcher/ui/screens/settings/AdvancedAboutSettingsPane.kt",
        )
        panes.forEach { rel ->
            assertTrue("Painel modular em falta: $rel", appFile(rel).isFile)
        }
    }

    @Test
    fun `PureGSideSheet define largura 380-440dp e altura maxima 470dp e foco inicial acionavel nos 8 dialogos`() {
        val sideSheet = appFile("src/main/java/io/pureg/launcher/ui/glass/PureGSideSheet.kt").readText()
        assertTrue(sideSheet.contains("Alignment.CenterEnd"))
        assertTrue(sideSheet.contains("widthIn(min = 380.dp, max = 440.dp)"))
        assertTrue(sideSheet.contains("heightIn(max = 470.dp)"))
        assertTrue(sideSheet.contains("padding(horizontal = 48.dp, vertical = 27.dp)"))
        assertTrue(sideSheet.contains("onClosedFocusRequester"))

        val mainDialogs = listOf(
            "src/main/java/io/pureg/launcher/ui/components/SelectFavoritesDialog.kt",
            "src/main/java/io/pureg/launcher/ui/components/LanguageSelectorDialog.kt",
            "src/main/java/io/pureg/launcher/ui/components/WeatherCityDialog.kt",
            "src/main/java/io/pureg/launcher/ui/components/NotificationsCenterDialog.kt",
            "src/main/java/io/pureg/launcher/ui/components/TmdbTokenDialog.kt",
            "src/main/java/io/pureg/launcher/ui/components/PrivateDnsDialog.kt",
            "src/main/java/io/pureg/launcher/ui/components/HomeButtonConfigDialog.kt",
        )
        mainDialogs.forEach { rel ->
            val src = appFile(rel).readText()
            assertTrue("$rel deve usar PureGSideSheet", src.contains("PureGSideSheet("))
        }
        val updater = appFile("src/github/java/io/pureg/launcher/ui/components/GitHubUpdaterDialog.kt").readText()
        assertTrue("GitHubUpdaterDialog deve usar PureGSideSheet", updater.contains("PureGSideSheet("))
        assertTrue("GitHubUpdaterDialog oculta configuração atrás de Avançada", updater.contains("showAdvancedConfig"))

        // TmdbTokenDialog: foco no input e nunca no Fechar
        val tmdb = appFile("src/main/java/io/pureg/launcher/ui/components/TmdbTokenDialog.kt").readText()
        assertTrue(tmdb.contains("PureGTvTextField("))
        assertTrue(tmdb.contains(".focusRequester(firstFocus)"))
        assertFalse(tmdb.contains("R.string.app_menu_close"))

        // NotificationsCenterDialog: foco inicial na 1a ação quando há notificações
        val notif = appFile("src/main/java/io/pureg/launcher/ui/components/NotificationsCenterDialog.kt").readText()
        assertTrue(notif.contains("firstActionFocus.requestFocus()"))
        assertTrue(notif.contains("if (index == 0)"))
    }

    @Test
    fun `PrivateDnsDialog oculta instrucoes adb shell no flavor playStore`() {
        val dnsDialog = appFile("src/main/java/io/pureg/launcher/ui/components/PrivateDnsDialog.kt").readText()
        assertFalse("PrivateDnsDialog não deve conter string literal adb shell pm grant", dnsDialog.contains("adb shell pm grant"))
        assertTrue("Instruções ADB devem estar estritamente protegidas por ENABLE_GITHUB_UPDATER", dnsDialog.contains("if (BuildConfig.ENABLE_GITHUB_UPDATER)"))
        assertTrue("Fallback limpo do sistema no playStore", dnsDialog.contains("R.string.settings_private_dns_system_guide"))
    }

    @Test
    fun `WallpaperSettingsScreen e WatchNext e Geral cumprem arrumacao visual Fase 3`() {
        val wall = appFile("src/main/java/io/pureg/launcher/feature/wallpaper/ui/WallpaperSettingsScreen.kt").readText()
        assertFalse("Coordenadas decimais removidas da vista principal", wall.contains("\"%.2f\""))

        val wn = appFile("src/main/java/io/pureg/launcher/ui/screens/settings/WatchNextSettingsPane.kt").readText()
        assertTrue(wn.contains("R.drawable.ic_auto_awesome"))
        assertTrue(wn.contains("R.drawable.ic_wallpaper"))
        assertTrue(wn.contains("R.drawable.ic_verified_user"))
        assertTrue(wn.contains("showTmdbAdvanced"))
        assertTrue(wn.contains("R.string.settings_section_advanced_title"))

        val general = appFile("src/main/java/io/pureg/launcher/ui/screens/settings/GeneralSystemSettingsPane.kt").readText()
        val langIdx = general.indexOf("R.string.settings_language_title")
        val homeIdx = general.indexOf("R.string.settings_home_button_title")
        val mediaIdx = general.indexOf("R.string.settings_media_access_title")
        assertTrue("Idioma deve ficar no topo de Geral & Sistema", langIdx in 0 until homeIdx)
        assertTrue("Notificações multimédia vivem em Geral & Sistema", mediaIdx > homeIdx)

        val adv = appFile("src/main/java/io/pureg/launcher/ui/screens/settings/AdvancedAboutSettingsPane.kt").readText()
        assertFalse("Título principal de RAM sem métricas cruas de MB", adv.contains("settings_memory_profile_ram_desc"))
        assertTrue("Sobre & Política de Privacidade integrados em Avançado & Sobre", adv.contains("R.string.privacy_policy_title"))
    }
}
