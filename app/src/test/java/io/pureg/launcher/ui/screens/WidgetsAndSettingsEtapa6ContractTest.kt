package io.pureg.launcher.ui.screens

import io.pureg.launcher.ui.theme.PureGDesignProfile
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WidgetsAndSettingsEtapa6ContractTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `WidgetsScreen e 100 por cento embutido nos 9 perfis sem UI de widgets externos`() {
        val src = appFile("src/main/java/io/pureg/launcher/ui/screens/WidgetsScreen.kt").readText()
        for (profile in PureGDesignProfile.entries) {
            assertTrue(
                "WidgetsScreen tem de mapear o perfil ${profile.name}",
                src.contains("PureGDesignProfile.${profile.name}"),
            )
        }
        assertFalse(src.contains("VerifiedWidgetGridCard"))
        assertFalse(src.contains("WidgetsEmptyHostCard"))
        assertFalse(src.contains("WidgetsSecurityNoticeBar"))
        assertFalse(src.contains("widgets_host_empty_title"))
        assertTrue(src.contains("ramTile"))
        assertTrue(src.contains("storageTile"))
        assertTrue(src.contains("widgets_builtin_badge"))
        assertTrue(src.contains("scheme.focusBorderWidth"))
        assertTrue(src.contains("scheme.focusScale"))
    }

    @Test
    fun `SettingsScreen expoe botao Sobre Privacidade Atualizacoes e dialogos seguem tema ativo`() {
        val settingsSrc = appFile("src/main/java/io/pureg/launcher/ui/screens/SettingsScreen.kt").readText()
        val componentsSrc = appFile("src/main/java/io/pureg/launcher/ui/screens/SettingsComponents.kt").readText()
        val remapSrc = appFile("src/main/java/io/pureg/launcher/ui/components/RemoteRemapDialog.kt").readText()
        val favSrc = appFile("src/main/java/io/pureg/launcher/ui/components/SelectFavoritesDialog.kt").readText()

        assertTrue(settingsSrc.contains("showAboutModal"))
        assertTrue(settingsSrc.contains("BuildConfig.ENABLE_COMPANION_BRIDGE"))
        assertTrue(settingsSrc.contains("BuildConfig.ENABLE_DEV_LAB"))
        assertTrue(settingsSrc.contains("scheme.focusBorderWidth"))
        assertTrue(componentsSrc.contains("scheme.focusBorderWidth"))
        assertTrue(remapSrc.contains("LocalPureGVisualScheme.current"))
        assertTrue(favSrc.contains("LocalPureGVisualScheme.current"))
    }
}
