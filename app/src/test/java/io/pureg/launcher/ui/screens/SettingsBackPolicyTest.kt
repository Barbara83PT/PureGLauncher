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
            "Material (Tipografia Pura) e Nothing (Sinal Zero) dispensam cápsula envolvente em repouso",
            topBar.contains("val hasOuterCapsule = false") &&
                topBar.contains("scheme.profile.isMaterial -> scheme.primaryContainer"),
        )
        assertFalse(
            "TopNavigationBar mantém zero Color(0x...) literais",
            topBar.contains("Color(0x"),
        )
    }
}
