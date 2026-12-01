package io.pureg.launcher.feature.debloat

import io.pureg.launcher.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlavorCapabilitiesTest {

    @Test
    fun `provider unificado nao embute debloat e coincide com BuildConfig`() {
        val provider = CleanYourTvBridgeCompanionProvider()

        assertEquals(BuildConfig.HAS_DEBLOAT_MODULE, provider.capability.isIncludedInBuild)
        assertEquals(BuildConfig.EDITION_NAME, provider.capability.editionName)
        assertFalse(provider.capability.isIncludedInBuild)
        assertFalse(provider.capability.isCompanionReady)
    }

    @Test
    fun `capacidade torna-se pronta apenas quando companheiro esta autenticado`() {
        val untrusted = DebloatCapability(
            isIncludedInBuild = false,
            editionName = "standard",
            isCompanionInstalled = true,
            isCompanionTrusted = false,
        )
        assertFalse(untrusted.isCompanionReady)

        val trusted = untrusted.copy(isCompanionTrusted = true)
        assertTrue(trusted.isCompanionReady)
    }
}
