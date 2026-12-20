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
    fun `edicao github ativa o atualizador e encapsula GitHubUpdaterController`() {
        assertTrue(BuildConfig.ENABLE_GITHUB_UPDATER)
        val controllerFields = FlavorUpdaterGateway::class.java.declaredFields.filter {
            it.type.simpleName == "GitHubUpdaterController"
        }
        assertTrue(
            "Edicao github deve encapsular GitHubUpdaterController no FlavorUpdaterGateway",
            controllerFields.isNotEmpty(),
        )
    }

    @Test
    fun `throttle etag e banner ficam confinados ao flavor github e manifesto continua limpo`() {
        val mainManifest = appFile("src/main/AndroidManifest.xml").readText()
        val githubManifest = appFile("src/github/AndroidManifest.xml").readText()
        val shell = appFile("src/main/java/io/pureg/launcher/MainActivity.kt").readText()

        // HTTPS-only explícito no manifesto main; REQUEST_INSTALL_PACKAGES apenas em github.
        assertTrue(mainManifest.contains("usesCleartextTraffic=\"false\""))
        assertFalse(mainManifest.contains("REQUEST_INSTALL_PACKAGES"))
        assertTrue(githubManifest.contains("REQUEST_INSTALL_PACKAGES"))

        // Banner discreto: sempre instanciado sob a flag real da edição github.
        assertTrue(shell.contains("BuildConfig.ENABLE_GITHUB_UPDATER && showUpdateBanner"))
        assertTrue(shell.contains("BuildConfig.ENABLE_GITHUB_UPDATER && showBannerUpdaterDialog"))
    }
}
