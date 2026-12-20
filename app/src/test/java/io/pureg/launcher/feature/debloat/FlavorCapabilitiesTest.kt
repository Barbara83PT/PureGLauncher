package io.pureg.launcher.feature.debloat

import android.app.Application
import io.pureg.launcher.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlavorCapabilitiesTest {

    @Test
    fun `edicao github nao embute debloat e respeita flags de distribuicao`() {
        assertFalse(BuildConfig.HAS_DEBLOAT_MODULE)
        assertEquals("github", BuildConfig.EDITION_NAME)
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
