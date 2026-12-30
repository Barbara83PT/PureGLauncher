package io.pureg.launcher.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SettingsBackPolicyTest {

    private fun readSource(relative: String): String {
        val candidates = listOf(
            File("app/src/main/java/io/pureg/launcher/$relative"),
            File("src/main/java/io/pureg/launcher/$relative"),
        )
        return candidates.first { it.isFile }.readText()
    }

    @Test
    fun `BACK no painel direito foca primeiro a sidebar`() {
        assertEquals(
            SettingsBackAction.FocusSidebar,
            SettingsBackPolicy.resolve(
                isRightPanelFocused = true,
                hasModalOpen = false,
                hasPendingThemeSwitch = false,
            ),
        )
    }

    @Test
    fun `BACK na sidebar barra superior ou sem foco fecha imediatamente para HOME`() {
        assertEquals(
            SettingsBackAction.ExitToHome,
            SettingsBackPolicy.resolve(
                isRightPanelFocused = false,
                hasModalOpen = false,
                hasPendingThemeSwitch = false,
            ),
        )
    }

    @Test
    fun `BACK durante troca de tema pendente fecha para HOME sem ficar preso`() {
        assertEquals(
            SettingsBackAction.ExitToHome,
            SettingsBackPolicy.resolve(
                isRightPanelFocused = true,
                hasModalOpen = false,
                hasPendingThemeSwitch = true,
            ),
        )
    }

    @Test
    fun `BACK com modal aberto deixa o modal tratar`() {
        assertNull(
            SettingsBackPolicy.resolve(
                isRightPanelFocused = true,
                hasModalOpen = true,
                hasPendingThemeSwitch = false,
            ),
        )
    }

    @Test
    fun `debounce pos-fecho das Definicoes impede abrir protetor de ecra acidentalmente`() {
        val closeAt = 10_000L
        assertTrue(
            SettingsBackPolicy.shouldIgnoreHomeBackAfterSettingsClose(
                nowUptimeMs = closeAt + 120L,
                lastSettingsCloseUptimeMs = closeAt,
            ),
        )
        assertFalse(
            SettingsBackPolicy.shouldIgnoreHomeBackAfterSettingsClose(
                nowUptimeMs = closeAt + SettingsBackPolicy.SETTINGS_CLOSE_BACK_GUARD_MS,
                lastSettingsCloseUptimeMs = closeAt,
            ),
        )
        assertFalse(
            SettingsBackPolicy.shouldIgnoreHomeBackAfterSettingsClose(
                nowUptimeMs = 1_000L,
                lastSettingsCloseUptimeMs = 0L,
            ),
        )
    }

    @Test
    fun `contratos visuais dos chips de forma de icones dialogo de acessibilidade e barra superior Dia`() {
        val settingsComponents = readSource("ui/screens/SettingsComponents.kt")
        assertTrue(
            "LazyRow dos chips deve alinhar verticalmente ao centro",
            settingsComponents.contains("verticalAlignment = Alignment.CenterVertically"),
        )
        assertTrue(
            "Cartão de forma dos ícones usa altura uniforme e widthIn sem cortar texto",
            settingsComponents.contains("val baseHeight = 60f") &&
                settingsComponents.contains(".widthIn(min = minTileWidth)") &&
                settingsComponents.contains("softWrap = false"),
        )

        val topBar = readSource("ui/navigation/TopNavigationBar.kt")
        assertTrue(
            "Material (ideia1 · Cápsula Tonal Contínua) e Nothing (ideia2 · Full-Width + Telemetria com cartões mate)",
            topBar.contains("val hasOuterCapsule = isMaterial") &&
                topBar.contains("isMaterial -> scheme.primary") &&
                topBar.contains("NothingTopBarTelemetryBlock(") &&
                topBar.contains("val nothingTabCardBg = if (scheme.isDay) scheme.surfaceContainer else scheme.surfaceContainerLow") &&
                topBar.contains(".background(hairlineColor)"),
        )
        assertFalse(
            "TopNavigationBar mantém zero Color(0x...) literais",
            topBar.contains("Color(0x"),
        )
    }

    @Test
    fun `fix Android 14 garante 1 unico BACK nas Definicoes e contencao inline nos 3 temas`() {
        val settingsScreen = readSource("ui/screens/SettingsScreen.kt")
        assertTrue(
            "SettingsScreen interceta KEYCODE_BACK em onPreviewKeyEvent antes de o Android 14 limpar o foco",
            settingsScreen.contains("settingsBackPreviewModifier") &&
                settingsScreen.contains("android.view.KeyEvent.KEYCODE_BACK") &&
                settingsScreen.contains("handleSettingsBack()"),
        )
        assertTrue(
            "SettingsScreen propaga isInlineSubpaneOpen e LocalSettingsInlineSubpaneOpen para Material, Glass e Nothing",
            settingsScreen.split("isInlineSubpaneOpen = showInlineUpdaterPane || showDebloatSheet").size - 1 >= 3 &&
                settingsScreen.split("LocalSettingsInlineSubpaneOpen provides (showInlineUpdaterPane || showDebloatSheet)").size - 1 >= 3,
        )

        val materialSettings = readSource("ui/themes/material/MaterialSettingsScreen.kt")
        val glassSettings = readSource("ui/themes/glass/GlassSettingsScreen.kt")
        val nothingSettings = readSource("ui/themes/nothing/NothingSettingsScreen.kt")
        listOf(
            "Material" to materialSettings,
            "Glass" to glassSettings,
            "Nothing" to nothingSettings,
        ).forEach { (theme, src) ->
            assertTrue(
                "$theme bloqueia foco na rail/tabs enquanto subpainel inline está aberto",
                src.contains("canFocus = !isInlineSubpaneOpen") &&
                    src.contains("if (!isInlineSubpaneOpen) onFocusCategory(category)") &&
                    src.contains("if (it.isFocused) onRightPanelFocusChange(false)"),
            )
        }
    }

    @Test
    fun `restauro de foco no HOME e protetor abrange os 3 temas e overlays devolvem foco`() {
        val mainActivity = readSource("MainActivity.kt")
        assertTrue(
            "MainActivity bloqueia foco do fundo e TopBar enquanto protetor ou qualquer overlay está ativo",
            mainActivity.contains("val blockBackgroundFocus = isScreensaverActive ||") &&
                mainActivity.contains("canFocus = !blockBackgroundFocus"),
        )
        assertFalse(
            "homeBackReturnNonce não se restringe apenas a GOOGLE_TV",
            mainActivity.contains("uiState.menuThemeMode == MenuThemeMode.GOOGLE_TV"),
        )

        val contextMenu = readSource("ui/components/AppContextMenuDialog.kt")
        assertTrue(
            "AppContextMenuDialog (Material) restaura foco ao fechar por BACK",
            contextMenu.contains("BackHandler { dismissAndRestoreFocus() }") &&
                contextMenu.contains("onClosedFocusRequester.requestFocusAfterDismiss()"),
        )

        val appsScreen = readSource("ui/screens/AppsScreen.kt")
        assertTrue(
            "AppsScreen mantém a rail de filtros Nothing em qualquer filtro ativo",
            appsScreen.contains("activeFilter == AppsFilterOption.All || scheme.profile.isNothing"),
        )
        assertTrue(
            "AppsScreen usa effectiveCols no Modo Mover filtrado",
            appsScreen.contains("gridColumns = effectiveCols"),
        )
        assertTrue(
            "AppsScreen interceta BACK em onPreviewKeyEvent para fechar Apps Ocultas ou sair em 1 unico toque",
            appsScreen.contains("if (hasFolderDialogOpen || moveModeActive) return@onPreviewKeyEvent false") &&
                appsScreen.contains("if (hiddenBackEnabled)"),
        )
    }
}
