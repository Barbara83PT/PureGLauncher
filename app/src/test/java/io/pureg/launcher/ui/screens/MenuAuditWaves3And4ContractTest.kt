package io.pureg.launcher.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Contratos das Ondas 3 e 4 da auditoria de menus, modais, side sheets e definições:
 * - Paridade de shells Material / Glass / Nothing nos diálogos e `ModalBlurController`
 * - Foco unificado em Glass Noite (`ThemeSpec` vs `GlassSettingsScreen`)
 * - Reutilização de `SettingsActionCard` / `SettingsToggleCard` em `WallpaperSettingsScreen`
 * - `ultraLightActive` respeitado em `PureGCards`, `TopNavigationBar` e `OnboardingSetupDialog`
 * - Monocromático limpo no Nothing e ícone `ic_visibility_off` para ocultar apps
 * - Truncagem segura (`widthIn(max = ...)` em `PureGStatusPill` e `TextOverflow.Ellipsis`)
 * - Remoção de código morto e da cópia duplicada de Notificações Multimédia
 */
class MenuAuditWaves3And4ContractTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `paridade de shells Glass e Nothing e blur nos overlays`() {
        val dialogsWithAllThreeShells = listOf(
            "src/main/java/io/pureg/launcher/ui/components/HomeButtonConfigDialog.kt",
            "src/main/java/io/pureg/launcher/ui/components/SelectFavoritesDialog.kt",
            "src/main/java/io/pureg/launcher/ui/components/LanguageSelectorDialog.kt",
            "src/main/java/io/pureg/launcher/ui/components/WeatherCityDialog.kt",
            "src/main/java/io/pureg/launcher/ui/components/TmdbTokenDialog.kt",
            "src/main/java/io/pureg/launcher/ui/components/PersonalMessageDialogs.kt",
            "src/main/java/io/pureg/launcher/ui/components/AppFolderUi.kt",
            "src/github/java/io/pureg/launcher/feature/debloat/CleanYourTvCompanionUi.kt",
        )
        dialogsWithAllThreeShells.forEach { rel ->
            val src = appFile(rel).readText()
            assertTrue("$rel deve suportar GlassOverlayCardShell", src.contains("GlassOverlayCardShell("))
            assertTrue("$rel deve suportar NothingOverlayCardShell", src.contains("NothingOverlayCardShell("))
            assertTrue("$rel deve suportar PureGSideSheet", src.contains("PureGSideSheet("))
        }

        val glassOverlays = appFile("src/main/java/io/pureg/launcher/ui/themes/glass/GlassOverlays.kt").readText()
        assertTrue(glassOverlays.contains("AttachModalBackdropBlur()"))

        val nothingOverlays = appFile("src/main/java/io/pureg/launcher/ui/themes/nothing/NothingOverlays.kt").readText()
        assertTrue(nothingOverlays.contains("AttachModalBackdropBlur()"))

        val sideSheet = appFile("src/main/java/io/pureg/launcher/ui/glass/PureGSideSheet.kt").readText()
        assertTrue(sideSheet.contains("if (fillMaxSafeHeight) Modifier.fillMaxHeight() else Modifier"))

        val host = appFile("src/main/java/io/pureg/launcher/ui/glass/ExpressiveModalHost.kt").readText()
        assertTrue(host.contains("vertical = 27.dp"))
        assertFalse(host.contains("0xECF7F9FF"))
        assertFalse(host.contains("0xEB121826"))
        assertTrue(host.contains("cachedAntiBandingNoiseBrush"))
    }

    @Test
    fun `consistencia visual Glass Noite, Nothing monocromatico, ultraLight e barra superior`() {
        val themeSpec = appFile("src/main/java/io/pureg/launcher/ui/theme/ThemeSpec.kt").readText()
        assertFalse("Glass Noite não pode misturar foco azul-escuro com branco", themeSpec.contains("0xAD1E2C44"))

        val glassTopBar = appFile("src/main/java/io/pureg/launcher/ui/themes/glass/GlassTopBar.kt").readText()
        assertTrue(glassTopBar.contains("hasAvailableUpdateBadge: Boolean = false"))
        assertFalse(glassTopBar.contains("\"Google Play Store\""))
        assertTrue(glassTopBar.contains("badgeCount = notificationsBadgeCount"))

        val topBar = appFile("src/main/java/io/pureg/launcher/ui/navigation/TopNavigationBar.kt").readText()
        assertTrue(topBar.contains("hasAvailableUpdateBadge = hasAvailableUpdateBadge"))
        assertFalse(topBar.contains("\"Google Play Store\""))

        val glassMenus = appFile("src/main/java/io/pureg/launcher/ui/themes/glass/GlassAppMenus.kt").readText()
        assertTrue(glassMenus.contains("iconPainterRes = R.drawable.ic_visibility_off"))

        val matMenus = appFile("src/main/java/io/pureg/launcher/ui/themes/material/MaterialOverlays.kt").readText()
        assertTrue(matMenus.contains("R.drawable.ic_visibility_off"))

        val wall = appFile("src/main/java/io/pureg/launcher/feature/wallpaper/ui/WallpaperSettingsScreen.kt").readText()
        assertFalse(wall.contains("fun WallpaperActionCard("))
        assertFalse(wall.contains("fun WallpaperToggleCard("))
        assertFalse(wall.contains("fun WallpaperQaLabControls("))
        assertTrue(wall.contains("SettingsActionCard("))
        assertTrue(wall.contains("SettingsToggleCard("))

        val cards = appFile("src/main/java/io/pureg/launcher/ui/components/PureGCards.kt").readText()
        assertTrue(cards.contains("widthIn(max = 160.dp)"))
        assertFalse(cards.contains("overflow = TextOverflow.Visible"))

        val settingsComp = appFile("src/main/java/io/pureg/launcher/ui/screens/SettingsComponents.kt").readText()
        assertTrue(settingsComp.contains("widthIn(max = 160.dp)"))
    }

    @Test
    fun `limpeza da Onda 4 — duplicados, codigo morto e chaves orfas`() {
        val wpPane = appFile("src/main/java/io/pureg/launcher/ui/screens/settings/WallpaperLockSettingsPane.kt").readText()
        assertFalse(
            "Notificações Multimédia devem existir apenas em Geral & Sistema",
            wpPane.contains("settings_media_access_title"),
        )
        val genPane = appFile("src/main/java/io/pureg/launcher/ui/screens/settings/GeneralSystemSettingsPane.kt").readText()
        assertTrue(genPane.contains("settings_media_access_title"))

        val chrome = appFile("src/main/java/io/pureg/launcher/ui/components/SettingsPanelChrome.kt").readText()
        assertFalse(chrome.contains("fun SettingsPanelHeader("))
        assertFalse(chrome.contains("fun SettingsVersionRow("))
        assertTrue(chrome.contains("fun readSettingsSystemStatus("))

        val ptStrings = appFile("src/main/res/values-pt-rPT/strings.xml").readText()
        listOf(
            "nav_widgets",
            "notifications_title",
            "settings_updater_install_update_btn",
            "updater_reinstall_button",
        ).forEach { key ->
            assertFalse("Chave órfã $key deve estar removida", ptStrings.contains("name=\"$key\""))
        }
        assertTrue(ptStrings.contains(">SHA-256</string>"))
        assertTrue(ptStrings.contains("Verificar e instalar novas versões diretamente na TV"))
    }
}
