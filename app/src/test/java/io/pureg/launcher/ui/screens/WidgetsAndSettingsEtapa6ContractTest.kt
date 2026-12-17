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
        // Catálogo enxuto: cartão unificado «Sistema & Rede» (barras RAM/Armazenamento)
        // + cartão clicável de DNS Privado & VPN que abre o painel de presets.
        assertTrue(src.contains("SystemNetworkCardContent"))
        assertTrue(src.contains("TelemetryBarBlock"))
        assertTrue(src.contains("DnsPrivateVpnCard"))
        assertTrue(src.contains("PrivateDnsDialog("))
        assertTrue(src.contains("SystemTelemetryMonitor"))
        assertFalse(src.contains("BuiltinWidgetId.CLOCK"))
        assertFalse(src.contains("BuiltinWidgetId.WEATHER"))
        assertFalse(src.contains("BuiltinWidgetId.MEDIA"))
        assertFalse(src.contains("BuiltinWidgetId.RAM"))
        assertFalse(src.contains("BuiltinWidgetId.STORAGE"))
        assertTrue(src.contains("widgets_builtin_badge"))
        assertTrue(src.contains("scheme.focusBorderWidth"))
        assertTrue(src.contains("scheme.focusScale"))
    }

    @Test
    fun `SettingsScreen e AdvancedAboutSettingsPane expoem Privacidade Atualizacoes e dialogos seguem tema ativo`() {
        val settingsSrc = appFile("src/main/java/io/pureg/launcher/ui/screens/SettingsScreen.kt").readText()
        val advancedSrc = appFile("src/main/java/io/pureg/launcher/ui/screens/settings/AdvancedAboutSettingsPane.kt").readText()
        val componentsSrc = appFile("src/main/java/io/pureg/launcher/ui/screens/SettingsComponents.kt").readText()
        val remapSrc = appFile("src/main/java/io/pureg/launcher/ui/components/RemoteRemapDialog.kt").readText()
        val favSrc = appFile("src/main/java/io/pureg/launcher/ui/components/SelectFavoritesDialog.kt").readText()
        val sideSheetSrc = appFile("src/main/java/io/pureg/launcher/ui/glass/PureGSideSheet.kt").readText()

        assertTrue(settingsSrc.contains("PrivacyPolicyDialog("))
        assertTrue(advancedSrc.contains("R.string.privacy_policy_title"))
        assertTrue(advancedSrc.contains("BuildConfig.ENABLE_COMPANION_BRIDGE"))
        assertTrue(advancedSrc.contains("BuildConfig.ENABLE_DEV_LAB"))
        assertTrue(componentsSrc.contains("scheme.focusBorderWidth"))
        assertTrue(remapSrc.contains("LocalPureGVisualScheme.current"))
        assertTrue(favSrc.contains("LocalPureGVisualScheme.current"))
        assertTrue(sideSheetSrc.contains("PureGGlassDialogSurface"))
    }
}
