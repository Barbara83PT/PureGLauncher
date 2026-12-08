package io.pureg.launcher.feature.debloat

import android.app.Application
import io.pureg.launcher.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlavorCapabilitiesTest {

    @Test
    fun `ambos os flavors nao embutem debloat e respeitam flags de distribuicao`() {
        assertFalse(BuildConfig.HAS_DEBLOAT_MODULE)

        when (BuildConfig.EDITION_NAME) {
            "playStore" -> {
                assertFalse(BuildConfig.ENABLE_GITHUB_UPDATER)
                assertFalse(BuildConfig.ENABLE_COMPANION_BRIDGE)
                val provider = createFlavorDebloatFeatureProvider(Application())
                assertFalse(provider.capability.isIncludedInBuild)
                assertFalse(provider.capability.isCompanionReady)
                assertEquals("playStore", provider.capability.editionName)
                assertEquals("PlayStoreDebloatFeatureProvider", provider.javaClass.simpleName)
            }
            "github" -> {
                assertTrue(BuildConfig.ENABLE_GITHUB_UPDATER)
                assertTrue(BuildConfig.ENABLE_COMPANION_BRIDGE)
                val provider = Class
                    .forName("io.pureg.launcher.feature.debloat.CleanYourTvBridgeCompanionProvider")
                    .getDeclaredConstructor()
                    .newInstance() as DebloatFeatureProvider
                assertFalse(provider.capability.isIncludedInBuild)
                assertFalse(provider.capability.isCompanionReady)
                assertEquals("github", provider.capability.editionName)
            }
            else -> throw AssertionError("EDITION_NAME inesperado: ${BuildConfig.EDITION_NAME}")
        }
    }

    @Test
    fun `capacidade torna-se pronta apenas quando companheiro esta autenticado`() {
        val untrusted = DebloatCapability(
            isIncludedInBuild = false,
            editionName = "github",
            isCompanionInstalled = true,
            isCompanionTrusted = false,
        )
        assertFalse(untrusted.isCompanionReady)

        val trusted = untrusted.copy(isCompanionTrusted = true)
        assertTrue(trusted.isCompanionReady)
    }
}
