package io.pureg.launcher.feature.updater

import android.app.Application
import io.pureg.launcher.BuildConfig
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlavorUpdaterIsolationTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `flavor playStore isola completamente o atualizador GitHub sem pedidos nem controlador`() {
        if (!BuildConfig.ENABLE_GITHUB_UPDATER) {
            val gateway = createFlavorUpdaterGateway(Application())
            assertNull(gateway.controllerOrNull())
            assertFalse(gateway.startupNotice.value.isUpdateAvailable)
            assertNull(gateway.startupNotice.value.availableVersionTag)

            // Chamada deve ser estritamente no-op sem rede nem exceções
            gateway.checkForUpdatesOnStartupOnce(autoCheckEnabled = true)
            assertFalse(gateway.startupNotice.value.isUpdateAvailable)
            assertNull(gateway.startupNotice.value.availableVersionTag)

            // Garante que a classe FlavorUpdaterGateway do flavor playStore não referencia GitHubUpdaterController
            val controllerFields = gateway.javaClass.declaredFields.filter {
                it.type.simpleName == "GitHubUpdaterController"
            }
            assertTrue(
                "Flavor playStore nao pode conter referencia a GitHubUpdaterController",
                controllerFields.isEmpty(),
            )
        } else {
            // No flavor github, o BuildConfig ativa explicitamente o updater
            assertTrue(BuildConfig.ENABLE_GITHUB_UPDATER)
            val controllerFields = FlavorUpdaterGateway::class.java.declaredFields.filter {
                it.type.simpleName == "GitHubUpdaterController"
            }
            assertTrue(
                "Flavor github deve encapsular GitHubUpdaterController no FlavorUpdaterGateway",
                controllerFields.isNotEmpty(),
            )
        }
    }

    @Test
    fun `throttle etag e banner ficam confinados ao flavor github e manifesto continua limpo`() {
        val mainManifest = appFile("src/main/AndroidManifest.xml").readText()
        val githubManifest = appFile("src/github/AndroidManifest.xml").readText()
        val playStoreGateway = appFile(
            "src/playStore/java/io/pureg/launcher/feature/updater/FlavorUpdaterGateway.kt",
        ).readText()
        val shell = appFile("src/main/java/io/pureg/launcher/MainActivity.kt").readText()

        // HTTPS-only explícito no manifesto main; REQUEST_INSTALL_PACKAGES nunca em main/playStore.
        assertTrue(mainManifest.contains("usesCleartextTraffic=\"false\""))
        assertFalse(mainManifest.contains("REQUEST_INSTALL_PACKAGES"))
        assertTrue(githubManifest.contains("REQUEST_INSTALL_PACKAGES"))

        // O gateway no-op do playStore não pode tocar em throttle/DataStore/ETag.
        assertFalse(playStoreGateway.contains("UpdateCheckThrottle"))
        assertFalse(playStoreGateway.contains("LauncherPreferencesRepository"))
        assertFalse(playStoreGateway.contains("UpdateCheckStateStore"))

        // Banner discreto: sempre instanciado apenas sob a flag real do flavor github.
        assertTrue(shell.contains("BuildConfig.ENABLE_GITHUB_UPDATER && showUpdateBanner"))
        assertTrue(shell.contains("BuildConfig.ENABLE_GITHUB_UPDATER && showBannerUpdaterDialog"))
    }
}
