package io.pureg.launcher.feature.updater

import android.app.Application
import io.pureg.launcher.BuildConfig
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlavorUpdaterIsolationTest {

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
}
