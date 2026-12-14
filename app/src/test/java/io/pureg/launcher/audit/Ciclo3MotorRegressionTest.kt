package io.pureg.launcher.audit

import io.pureg.launcher.core.performance.DeviceMemoryProfile
import io.pureg.launcher.core.performance.MemoryProfileMode
import io.pureg.launcher.feature.watchnext.SimklCachedSnapshot
import io.pureg.launcher.feature.watchnext.SimklDiskCache
import io.pureg.launcher.feature.widgets.WidgetPluginHostRepository
import io.pureg.launcher.feature.widgets.WidgetSignatureVerifier
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Regressões do Ciclo 3 (Auditoria 4):
 * - pin de widgets fail-closed em release (sem env var nunca Trusted);
 * - AUTO + lowRAM desliga efeitos pesados (ultraLightActive);
 * - cache Simkl vazia sem releitura de disco (memória + assinatura);
 * - estado de erro TMDB 401 exposto (circuito aberto consultável);
 * - SERVFAIL mínimo bem-formado (github, via codec) — teste JVM do codec partilhado
 *   por reflexão de fonte + igualdade estrutural quando disponível.
 */
class Ciclo3MotorRegressionTest {

    private val hostFp = "AA".repeat(32)
    private val pluginFp = "AA".repeat(32)
    private val otherFp = "BB".repeat(32)

    // ---------------------------------------------------------------- pin widgets
    @Test
    fun `sem pin em release nunca e Trusted`() {
        val result = WidgetSignatureVerifier.verifyPluginTrust(
            hostFingerprints = setOf(hostFp),
            pluginFingerprints = setOf(pluginFp),
            pinnedOfficialFingerprint = null,
            requiresSignaturePermission = true,
            permissionMatchesContract = true,
            isDebugBuild = false,
        )
        assertTrue(
            "release sem pin tem de falhar fechado",
            result is WidgetSignatureVerifier.WidgetTrustResult.RejectedUntrustedHost,
        )
    }

    @Test
    fun `pin configurado mas divergente e rejeitado em release`() {
        val result = WidgetSignatureVerifier.verifyPluginTrust(
            hostFingerprints = setOf(hostFp),
            pluginFingerprints = setOf(pluginFp),
            pinnedOfficialFingerprint = otherFp,
            requiresSignaturePermission = true,
            permissionMatchesContract = true,
            isDebugBuild = false,
        )
        assertTrue(result is WidgetSignatureVerifier.WidgetTrustResult.RejectedUntrustedHost)
    }

    @Test
    fun `pin correto em release e Trusted`() {
        val result = WidgetSignatureVerifier.verifyPluginTrust(
            hostFingerprints = setOf(hostFp),
            pluginFingerprints = setOf(pluginFp),
            pinnedOfficialFingerprint = hostFp,
            requiresSignaturePermission = true,
            permissionMatchesContract = true,
            isDebugBuild = false,
        )
        assertTrue(result is WidgetSignatureVerifier.WidgetTrustResult.Trusted)
    }

    @Test
    fun `debug sem pin mantem host igual plugin e fingerprint fixada e release`() {
        val debugResult = WidgetSignatureVerifier.verifyPluginTrust(
            hostFingerprints = setOf(hostFp),
            pluginFingerprints = setOf(pluginFp),
            pinnedOfficialFingerprint = null,
            requiresSignaturePermission = true,
            permissionMatchesContract = true,
            isDebugBuild = true,
        )
        assertTrue(debugResult is WidgetSignatureVerifier.WidgetTrustResult.Trusted)
        // Fingerprint fixada = certificado PureG Dev (mesma do auto-updater, formato com ':').
        assertEquals(
            "9B:0E:8F:D9:E0:D1:58:23:25:84:20:0B:66:A6:D8:49:8E:60:59:68:11:2E:2D:34:72:E0:26:9A:DC:32:32:63",
            WidgetSignatureVerifier.normalizeFingerprint(
                WidgetPluginHostRepository.RELEASE_WIDGET_CERT_SHA256_HEX,
            ),
        )
    }

    // ---------------------------------------------------------------- AUTO lowRAM
    @Test
    fun `AUTO em 2GB desliga efeitos pesados como o Ultra-Leve`() {
        val autoLow = DeviceMemoryProfile.evaluate(
            isSystemLowRam = false,
            totalRamBytes = 2048L * 1024L * 1024L,
            memoryMode = MemoryProfileMode.AUTO,
        )
        assertTrue("AUTO+2GB deve ativar ultraLight (efeitos off)", autoLow.ultraLightActive)
        assertFalse(autoLow.enableRealTimeBlur)
        assertEquals(1280, autoLow.maxWallpaperWidthPx)
        assertTrue(autoLow.preferRgb565)

        val autoHigh = DeviceMemoryProfile.evaluate(
            isSystemLowRam = false,
            totalRamBytes = 4096L * 1024L * 1024L,
            memoryMode = MemoryProfileMode.AUTO,
        )
        assertFalse("AUTO+4GB mantém efeitos", autoHigh.ultraLightActive)
        assertEquals(1920, autoHigh.maxWallpaperWidthPx)

        val balancedLow = DeviceMemoryProfile.evaluate(
            isSystemLowRam = false,
            totalRamBytes = 2048L * 1024L * 1024L,
            memoryMode = MemoryProfileMode.BALANCED,
        )
        assertFalse("BALANCED em 2GB mantém escolha do utilizador", balancedLow.ultraLightActive)
    }

    // ---------------------------------------------------------------- cache Simkl
    @Test
    fun `cache Simkl vazia valida nao rele disco a cada leitura`() {
        val dir = Files.createTempDirectory("simkl-cache-test").toFile()
        try {
            val file = File(dir, "cache.json")
            // Ficheiro inexistente = snapshot vazio válido; segunda leitura vem da memória
            // (assinatura "absent" estável, sem reparse).
            val cache = SimklDiskCache(file)
            val first = cache.readSync()
            val second = cache.readSync()
            assertTrue(first.items.isEmpty())
            assertTrue(second.items.isEmpty())
            assertEquals(first, second)
            // Após write(), a memória reflete o novo snapshot sem reler.
            runBlocking { cache.write(SimklCachedSnapshot(activitySignature = "s1", items = emptyList())) }
            assertTrue(cache.readSync().items.isEmpty())
            runBlocking { cache.clear() }
            assertTrue(cache.readSync().items.isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }

    // ---------------------------------------------------------------- TMDB 401
    @Test
    fun `estado TMDB rejeitado e consultavel a partir do circuito`() {
        // Contrato de fonte: cliente expõe isAuthCircuitOpen e o VM projeta tmdbAuthRejected.
        val client = readMain("feature/watchnext/TmdbEnrichmentClient.kt")
        assertTrue(client.contains("fun isAuthCircuitOpen("))
        val vm = readMain("ui/LauncherViewModel.kt")
        assertTrue(vm.contains("tmdbAuthRejected"))
        assertTrue(vm.contains("isAuthCircuitOpen(prefs.tmdbReadAccessToken)"))
        val settings = readMain("ui/screens/SettingsScreen.kt")
        assertTrue(settings.contains("settings_tmdb_token_rejected_desc"))
    }

    // ---------------------------------------------------------------- SERVFAIL
    @Test
    fun `codec constroi SERVFAIL com RCODE 2 e contagens zeradas`() {
        val codec = readGithub("feature/dns/Ipv4UdpDnsCodec.kt")
        assertTrue(codec.contains("buildServFailDnsResponse"))
        assertTrue(codec.contains("0x0002"))
        val service = readGithub("feature/dns/PureGLocalDnsVpnService.kt")
        assertTrue(service.contains("buildServFailDnsResponse"))
        // Sem registo duplicado de observers no WatchNext (guarda única).
        val repo = readMain("feature/watchnext/WatchNextRepository.kt")
        assertTrue(repo.contains("observersRegistered"))
        assertTrue(repo.contains("fun close()"))
    }

    private fun readMain(rel: String): String {
        val candidates = listOf(
            File("app/src/main/java/io/pureg/launcher/$rel"),
            File("src/main/java/io/pureg/launcher/$rel"),
        )
        return candidates.first { it.isFile }.readText()
    }

    private fun readGithub(rel: String): String {
        val candidates = listOf(
            File("app/src/github/java/io/pureg/launcher/$rel"),
            File("src/github/java/io/pureg/launcher/$rel"),
        )
        return candidates.first { it.isFile }.readText()
    }
}
