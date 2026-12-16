package io.pureg.launcher.feature.compliance

import android.app.Application
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.feature.debloat.createFlavorDebloatFeatureProvider
import io.pureg.launcher.feature.dns.createFlavorLocalDnsVpnGateway
import io.pureg.launcher.feature.updater.createFlavorUpdaterGateway
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer

/**
 * Testes de contrato de conformidade Google Play Store e isolamento entre flavors (`playStore` vs `github`).
 */
class PlayStoreIsolationContractTest {

    private fun repoFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("../$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `localDnsVpnGateway isola completamente VpnService fora do flavor playStore`() {
        val gateway = createFlavorLocalDnsVpnGateway()
        if (BuildConfig.EDITION_NAME == "playStore") {
            assertFalse(gateway.isSupported)
            assertFalse(gateway.isRunning.value)
            assertNull(gateway.activeHostname.value)
            assertNull(gateway.prepareConsentIntent(Application()))
            val forbiddenFields = gateway.javaClass.declaredFields.filter { field ->
                val name = field.type.name
                name.contains("VpnService") || name.contains("PureGLocalDnsVpnService")
            }
            assertTrue("playStore não pode referenciar VpnService", forbiddenFields.isEmpty())
        } else {
            assertTrue(gateway.isSupported)
        }
    }

    @Test
    fun `updaterGateway e debloatProvider respeitam isolamento estrito por flavor`() {
        if (BuildConfig.EDITION_NAME == "playStore") {
            val app = Application()
            val updater = createFlavorUpdaterGateway(app)
            val debloat = createFlavorDebloatFeatureProvider(app)
            assertFalse(updater.isSupported)
            assertNull(updater.controllerOrNull())
            assertFalse(debloat.capability.isCompanionReady)
            assertEquals("PlayStoreDebloatFeatureProvider", debloat.javaClass.simpleName)

            val forbiddenClass = runCatching {
                Class.forName("io.pureg.launcher.feature.debloat.CleanYourTvBridgeCompanionProvider")
            }.getOrNull()
            assertNull("Flavor playStore não pode compilar CleanYourTvBridgeCompanionProvider", forbiddenClass)

            val forbiddenVpnClass = runCatching {
                Class.forName("io.pureg.launcher.feature.dns.PureGLocalDnsVpnService")
            }.getOrNull()
            assertNull("Flavor playStore não pode compilar PureGLocalDnsVpnService", forbiddenVpnClass)
        } else {
            val companionClass = Class.forName(
                "io.pureg.launcher.feature.debloat.CleanYourTvBridgeCompanionProvider",
            )
            val vpnClass = Class.forName("io.pureg.launcher.feature.dns.PureGLocalDnsVpnService")
            assertEquals("CleanYourTvBridgeCompanionProvider", companionClass.simpleName)
            assertEquals("PureGLocalDnsVpnService", vpnClass.simpleName)
        }
    }

    @Test
    fun `manifesto main nao declara BIND_VPN_SERVICE nem REQUEST_INSTALL_PACKAGES nem cleandebloat`() {
        val mainManifest = appFile("src/main/AndroidManifest.xml").readText()
        assertFalse(mainManifest.contains("BIND_VPN_SERVICE"))
        assertFalse(mainManifest.contains("PureGLocalDnsVpnService"))
        assertFalse(mainManifest.contains("REQUEST_INSTALL_PACKAGES"))
        assertFalse(mainManifest.contains("io.pureg.cleandebloat"))
        assertFalse(mainManifest.contains("updater.fileprovider"))

        val githubManifest = appFile("src/github/AndroidManifest.xml").readText()
        assertTrue(githubManifest.contains("BIND_VPN_SERVICE"))
        assertTrue(githubManifest.contains("PureGLocalDnsVpnService"))
        assertTrue(githubManifest.contains("REQUEST_INSTALL_PACKAGES"))
        assertTrue(githubManifest.contains("RECEIVE_BOOT_COMPLETED"))
        assertTrue(githubManifest.contains("LocalDnsBootReceiver"))
        assertTrue(githubManifest.contains("foregroundServiceType=\"specialUse\""))

        val playStoreManifest = appFile("src/playStore/AndroidManifest.xml").readText()
        assertTrue(playStoreManifest.contains("RECEIVE_BOOT_COMPLETED"))
        assertTrue(playStoreManifest.contains("tools:node=\"remove\""))
        assertTrue(playStoreManifest.contains("FOREGROUND_SERVICE"))
    }

    @Test
    fun `tv_banner esta em drawable-xhdpi com dimensoes exatas 640x360 (320x180dp) e nodpi removido`() {
        val xhdpiBanner = appFile("src/main/res/drawable-xhdpi/tv_banner.png")
        assertTrue(xhdpiBanner.isFile)
        val bytes = xhdpiBanner.readBytes()
        assertTrue("PNG deve ter cabeçalho IHDR completo", bytes.size >= 24)
        val width = ByteBuffer.wrap(bytes, 16, 4).int
        val height = ByteBuffer.wrap(bytes, 20, 4).int
        // 320x180dp em xhdpi = 640x360px (requisito Android TV da Play Store).
        assertEquals(640, width)
        assertEquals(360, height)

        val resRoot = requireNotNull(xhdpiBanner.parentFile?.parentFile)
        val oldNodpi = File(resRoot, "drawable-nodpi/tv_banner.png")
        assertFalse("drawable-nodpi/tv_banner.png antigo não pode existir", oldNodpi.exists())
    }

    @Test
    fun `PRIVACY_POLICY existe na raiz em PT-PT e EN e dialogo de divulgacao esta ligado`() {
        val policy = repoFile("PRIVACY_POLICY.md").readText()
        assertTrue(policy.contains("Português (Portugal)"))
        assertTrue(policy.contains("English"))
        assertTrue(policy.contains("canRetrieveWindowContent=\"false\""))
        assertTrue(policy.contains("AES/GCM/NoPadding"))

        val onboarding = appFile("src/main/java/io/pureg/launcher/ui/components/OnboardingSetupDialog.kt").readText()
        val homeBtn = appFile("src/main/java/io/pureg/launcher/ui/components/HomeButtonConfigDialog.kt").readText()
        val remoteRemap = appFile("src/main/java/io/pureg/launcher/ui/components/RemoteRemapDialog.kt").readText()
        val aboutPane = appFile("src/main/java/io/pureg/launcher/ui/about/AboutSettingsPane.kt").readText()

        assertTrue(onboarding.contains("R.string.accessibility_disclosure_title"))
        assertTrue(onboarding.contains("R.string.accessibility_disclosure_accept"))
        assertTrue(onboarding.contains("R.string.accessibility_disclosure_decline"))
        assertTrue(homeBtn.contains("AccessibilityDisclosureDialog("))
        assertTrue(remoteRemap.contains("AccessibilityDisclosureDialog("))
        assertTrue(aboutPane.contains("PrivacyPolicyDialog("))
    }
}
