package io.pureg.launcher.feature.widgets

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetSignatureVerifierTest {

    @Test
    fun `computeSha256Fingerprint e normalizeFingerprint produzem formato canonico`() {
        val fp = WidgetSignatureVerifier.computeSha256Fingerprint(byteArrayOf(1, 2, 3, 4))
        assertEquals(64 + 31, fp.length)
        val rawNoColons = fp.replace(":", "").lowercase()
        assertEquals(fp, WidgetSignatureVerifier.normalizeFingerprint(rawNoColons))
    }

    @Test
    fun `verifyPluginTrust aprova assinatura coincidente e bloqueia forks e plugins sem permissao`() {
        val officialFp = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99"
        val forkFp = "11:22:33:44:55:66:77:88:99:00:AA:BB:CC:DD:EE:FF:11:22:33:44:55:66:77:88:99:00:AA:BB:CC:DD:EE:FF"

        val trusted = WidgetSignatureVerifier.verifyPluginTrust(
            hostFingerprints = setOf(officialFp),
            pluginFingerprints = setOf(officialFp),
            pinnedOfficialFingerprint = officialFp,
            requiresSignaturePermission = true,
            permissionMatchesContract = true,
        )
        assertTrue(trusted is WidgetSignatureVerifier.WidgetTrustResult.Trusted)

        val blockedForkHost = WidgetSignatureVerifier.verifyPluginTrust(
            hostFingerprints = setOf(forkFp),
            pluginFingerprints = setOf(officialFp),
            pinnedOfficialFingerprint = officialFp,
            requiresSignaturePermission = true,
            permissionMatchesContract = true,
        )
        assertEquals(
            WidgetSignatureVerifier.WidgetTrustResult.RejectedUntrustedHost,
            blockedForkHost,
        )

        val blockedForkPlugin = WidgetSignatureVerifier.verifyPluginTrust(
            hostFingerprints = setOf(officialFp),
            pluginFingerprints = setOf(forkFp),
            pinnedOfficialFingerprint = null,
            requiresSignaturePermission = true,
            permissionMatchesContract = true,
            // Sem pin em release (default): fail-closed como host não confiável.
        )
        assertEquals(
            WidgetSignatureVerifier.WidgetTrustResult.RejectedUntrustedHost,
            blockedForkPlugin,
        )

        // Em debug sem pin mantém-se a comparação host==plugin (fork continua rejeitado).
        val blockedForkPluginDebug = WidgetSignatureVerifier.verifyPluginTrust(
            hostFingerprints = setOf(officialFp),
            pluginFingerprints = setOf(forkFp),
            pinnedOfficialFingerprint = null,
            requiresSignaturePermission = true,
            permissionMatchesContract = true,
            isDebugBuild = true,
        )
        assertEquals(
            WidgetSignatureVerifier.WidgetTrustResult.RejectedSignatureMismatch,
            blockedForkPluginDebug,
        )

        val blockedMissingPermission = WidgetSignatureVerifier.verifyPluginTrust(
            hostFingerprints = setOf(officialFp),
            pluginFingerprints = setOf(officialFp),
            pinnedOfficialFingerprint = officialFp,
            requiresSignaturePermission = false,
            permissionMatchesContract = true,
        )
        assertEquals(
            WidgetSignatureVerifier.WidgetTrustResult.RejectedMissingSignaturePermission,
            blockedMissingPermission,
        )
    }

    @Test
    fun `PlayBillingHookEntitlementChecker libera widgets gratuitos e prepara gancho pago`() = runTest {
        val checker = PlayBillingHookEntitlementChecker()
        assertEquals(
            WidgetEntitlementStatus.GRANTED,
            checker.checkEntitlement("widget_free", null),
        )
        assertEquals(
            WidgetEntitlementStatus.BILLING_NOT_CONNECTED,
            checker.checkEntitlement("widget_pro", "pureg_widget_pack_pro"),
        )
    }
}
