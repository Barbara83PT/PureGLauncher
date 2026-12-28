package io.pureg.launcher.feature.updater

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Testes unitários da migração do atualizador GitHub para `PackageInstaller.Session`
 * e do isolamento estrito entre os flavors `github` e `playStore`.
 */
class PackageInstallerSessionTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `SessionParams usa PACKAGE_SOURCE_STORE e nunca LOCAL_FILE ou DOWNLOADED_FILE`() {
        val cfg = PackageInstallerSpec.defaultSessionConfig()
        assertEquals(PackageInstallerSpec.MODE_FULL_INSTALL, cfg.mode)
        assertEquals(PackageInstallerSpec.PACKAGE_SOURCE_STORE, cfg.packageSourceApi33)
        assertNotEquals(PackageInstallerSpec.PACKAGE_SOURCE_LOCAL_FILE, cfg.packageSourceApi33)
        assertNotEquals(PackageInstallerSpec.PACKAGE_SOURCE_DOWNLOADED_FILE, cfg.packageSourceApi33)
        assertEquals(PackageInstallerSpec.USER_ACTION_REQUIRED, cfg.requireUserActionApi31)
        assertEquals(64 * 1024, cfg.bufferSizeBytes)
        assertEquals("pureg_update.apk", cfg.entryName)
    }

    @Test
    fun `mapeamento de estados do BroadcastReceiver cobre PENDING_USER_ACTION SUCCESS ABORTED e INCOMPATIBLE`() {
        assertEquals(
            InstallStatusOutcome.PendingUserAction,
            PackageInstallerSpec.mapStatus(PackageInstallerSpec.STATUS_PENDING_USER_ACTION, null),
        )
        assertEquals(
            InstallStatusOutcome.Success,
            PackageInstallerSpec.mapStatus(PackageInstallerSpec.STATUS_SUCCESS, null),
        )

        val aborted = PackageInstallerSpec.mapStatus(
            PackageInstallerSpec.STATUS_FAILURE_ABORTED,
            "User cancelled",
        ) as InstallStatusOutcome.Failure
        assertEquals(PackageInstallerSpec.STATUS_FAILURE_ABORTED, aborted.status)
        assertEquals(InstallFailureReason.ABORTED, aborted.reason)
        assertEquals("User cancelled", aborted.message)

        val incompatible = PackageInstallerSpec.mapStatus(
            PackageInstallerSpec.STATUS_FAILURE_INCOMPATIBLE,
            "INSTALL_FAILED_OLDER_SDK",
        ) as InstallStatusOutcome.Failure
        assertEquals(PackageInstallerSpec.STATUS_FAILURE_INCOMPATIBLE, incompatible.status)
        assertEquals(InstallFailureReason.INCOMPATIBLE, incompatible.reason)
        assertEquals("INSTALL_FAILED_OLDER_SDK", incompatible.message)
    }

    @Test
    fun `manifesto main nao declara REQUEST_INSTALL_PACKAGES nem FileProvider e github declara FileProvider e receiver fechados`() {
        val mainManifest = appFile("src/main/AndroidManifest.xml").readText()
        assertFalse(
            "AndroidManifest principal não pode declarar REQUEST_INSTALL_PACKAGES",
            mainManifest.contains("REQUEST_INSTALL_PACKAGES"),
        )
        assertFalse(
            "AndroidManifest principal não precisa declarar FileProvider do updater",
            mainManifest.contains("FileProvider"),
        )

        val githubManifest = appFile("src/github/AndroidManifest.xml").readText()
        assertTrue(githubManifest.contains("REQUEST_INSTALL_PACKAGES"))
        assertTrue(githubManifest.contains("androidx.core.content.FileProvider"))
        assertTrue(githubManifest.contains("""android:authorities="${'$'}{applicationId}.fileprovider""""))
        assertTrue(githubManifest.contains("""android:grantUriPermissions="true""""))
        assertTrue(githubManifest.contains("@xml/updater_file_paths"))
        assertTrue(githubManifest.contains("ApkInstallResultReceiver"))
        assertTrue(githubManifest.contains("""android:exported="false""""))

        val pathsXml = appFile("src/github/res/xml/updater_file_paths.xml").readText()
        assertTrue(pathsXml.contains("<cache-path"))
        assertTrue(pathsXml.contains("""path="updates/""""))
    }

    @Test
    fun `instalador github usa PackageInstaller Session com PACKAGE_SOURCE_STORE como primario e ACTION_VIEW como fallback`() {
        val githubInstaller = appFile("src/github/java/io/pureg/launcher/feature/updater/ApkSelfInstaller.kt")
            .readText()
        // Fluxo primário PackageInstaller.Session com PACKAGE_SOURCE_STORE preservado na íntegra
        assertTrue(githubInstaller.contains("ActionViewInstallSpec.dispatchSessionFirstWithFallback"))
        assertTrue(githubInstaller.contains("PackageInstaller.SessionParams"))
        assertTrue(githubInstaller.contains("setRequireUserAction"))
        assertTrue(githubInstaller.contains("PackageInstaller.SessionParams.USER_ACTION_REQUIRED"))
        assertTrue(githubInstaller.contains("PackageInstaller.PACKAGE_SOURCE_STORE"))
        assertTrue(githubInstaller.contains("session.fsync("))
        assertTrue(githubInstaller.contains("session.commit("))
        assertTrue(githubInstaller.contains("session?.abandon()"))
        // Fluxo fallback ACTION_VIEW + FileProvider + ClipData + flags obrigatórias
        assertTrue(githubInstaller.contains("Intent(Intent.ACTION_VIEW)"))
        assertTrue(githubInstaller.contains("setDataAndType(apkUri, ActionViewInstallSpec.APK_MIME_TYPE)"))
        assertTrue(githubInstaller.contains("Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION"))
        assertTrue(githubInstaller.contains("ClipData.newRawUri(ActionViewInstallSpec.CLIP_DATA_LABEL, apkUri)"))
        assertTrue(githubInstaller.contains("FileProvider.getUriForFile("))
        assertTrue(githubInstaller.contains("ActivityNotFoundException"))
        assertTrue(githubInstaller.contains("SecurityException"))
    }

    @Test
    fun `ActionViewInstallSpec define MIME type flags ClipData e authority corretos`() {
        assertEquals(
            "io.pureg.launcher.fileprovider",
            ActionViewInstallSpec.fileProviderAuthority("io.pureg.launcher"),
        )
        assertEquals(
            "io.pureg.launcher.debug.fileprovider",
            ActionViewInstallSpec.fileProviderAuthority("io.pureg.launcher.debug"),
        )

        val uri = "content://io.pureg.launcher.fileprovider/updater_apks/pureg-update.apk"
        val desc = ActionViewInstallSpec.describeViewIntent(uri)
        assertEquals("android.intent.action.VIEW", desc.action)
        assertEquals("application/vnd.android.package-archive", desc.mimeType)
        assertEquals(uri, desc.uriString)
        assertEquals("apk", desc.clipDataLabel)
        assertEquals(uri, desc.clipDataUriString)
        assertTrue((desc.flags and ActionViewInstallSpec.FLAG_ACTIVITY_NEW_TASK) != 0)
        assertTrue((desc.flags and ActionViewInstallSpec.FLAG_GRANT_READ_URI_PERMISSION) != 0)
    }

    @Test
    fun `dispatchSessionFirstWithFallback usa PackageInstaller Session primeiro e cai para ACTION_VIEW em erro`() = runTest {
        var fallbackCalls = 0
        val primaryOk = ActionViewInstallSpec.dispatchSessionFirstWithFallback(
            launchSession = { true },
            launchActionViewFallback = {
                fallbackCalls++
                ActionViewInstallSpec.ActionViewLaunchResult.Launched
            },
        )
        assertTrue(primaryOk)
        assertEquals(0, fallbackCalls)

        val fallbackOk = ActionViewInstallSpec.dispatchSessionFirstWithFallback(
            launchSession = { false },
            launchActionViewFallback = {
                fallbackCalls++
                ActionViewInstallSpec.ActionViewLaunchResult.Launched
            },
        )
        assertTrue(fallbackOk)
        assertEquals(1, fallbackCalls)

        val fallbackFailed = ActionViewInstallSpec.dispatchSessionFirstWithFallback(
            launchSession = { false },
            launchActionViewFallback = {
                fallbackCalls++
                ActionViewInstallSpec.ActionViewLaunchResult.FallbackRequired("NoActionViewHandler")
            },
        )
        assertFalse(fallbackFailed)
        assertEquals(2, fallbackCalls)
    }

    @Test
    fun `dispatchInstallWithFallback usa ACTION_VIEW primeiro e cai para PackageInstaller Session em erro`() = runTest {
        var fallbackCalls = 0
        val primaryOk = ActionViewInstallSpec.dispatchInstallWithFallback(
            launchActionView = { ActionViewInstallSpec.ActionViewLaunchResult.Launched },
            launchSessionFallback = {
                fallbackCalls++
                true
            },
        )
        assertTrue(primaryOk)
        assertEquals(0, fallbackCalls)

        val fallbackOnNotFound = ActionViewInstallSpec.dispatchInstallWithFallback(
            launchActionView = {
                ActionViewInstallSpec.ActionViewLaunchResult.FallbackRequired("ActivityNotFoundException")
            },
            launchSessionFallback = {
                fallbackCalls++
                true
            },
        )
        assertTrue(fallbackOnNotFound)
        assertEquals(1, fallbackCalls)

        val fallbackOnSecurity = ActionViewInstallSpec.dispatchInstallWithFallback(
            launchActionView = {
                ActionViewInstallSpec.ActionViewLaunchResult.FallbackRequired("SecurityException")
            },
            launchSessionFallback = {
                fallbackCalls++
                false
            },
        )
        assertFalse(fallbackOnSecurity)
        assertEquals(2, fallbackCalls)
    }

    @Test
    fun `instalador github valida o certificado do APK descarregado e falha fechado`() {
        val githubInstaller = appFile("src/github/java/io/pureg/launcher/feature/updater/ApkSelfInstaller.kt")
            .readText()
        val specSrc = appFile("src/github/java/io/pureg/launcher/feature/updater/PackageInstallerSpec.kt")
            .readText()
        assertTrue(githubInstaller.contains("GET_SIGNING_CERTIFICATES"))
        assertTrue(githubInstaller.contains("GET_SIGNATURES"))
        assertTrue(githubInstaller.contains("signingCertificates("))
        assertTrue(githubInstaller.contains("ApkSigningVerificationSpec.verify("))
        assertTrue(githubInstaller.contains("ApkSigningVerificationSpec.signingReadAttempts("))
        assertTrue(specSrc.contains("apkCerts != installedCerts"))
        assertTrue(specSrc.contains("MessageDigest.getInstance(\"SHA-256\")"))
        // Fingerprint de release fixada apenas em builds não-debug.
        assertTrue(githubInstaller.contains("RELEASE_CERT_SHA256_HEX"))
        assertTrue(githubInstaller.contains("BuildConfig.DEBUG"))
        assertFalse(
            "não pode voltar a comparar apenas o packageName sem certificado",
            githubInstaller.contains("getPackageArchiveInfo(apkFile.absolutePath, 0L)"),
        )
    }

    @Test
    fun `ApkSigningVerificationSpec usa fallback seguro para Android 9 e ROMs OEM mantendo fail-closed`() {
        // API 26-27 usa apenas GET_SIGNATURES
        assertEquals(
            listOf(ApkSigningVerificationSpec.ReadMode.LEGACY_ONLY),
            ApkSigningVerificationSpec.signingReadAttempts(26),
        )
        assertEquals(
            listOf(ApkSigningVerificationSpec.ReadMode.LEGACY_ONLY),
            ApkSigningVerificationSpec.signingReadAttempts(27),
        )
        // API 28-36 tenta moderno primeiro e só cai para combinado/legado se vier nulo ou vazio
        for (api in listOf(28, 29, 30, 31, 33, 34, 35, 36)) {
            assertEquals(
                listOf(
                    ApkSigningVerificationSpec.ReadMode.MODERN_ONLY,
                    ApkSigningVerificationSpec.ReadMode.MODERN_AND_LEGACY,
                    ApkSigningVerificationSpec.ReadMode.LEGACY_ONLY,
                ),
                ApkSigningVerificationSpec.signingReadAttempts(api),
            )
        }

        val certA = "cert-a".toByteArray()
        val certB = "cert-b".toByteArray()
        val shaA = ApkSigningVerificationSpec.sha256Hex(certA)
        val shaB = ApkSigningVerificationSpec.sha256Hex(certB)

        // Prioriza signingInfo moderno sobre signatures legado
        assertEquals(
            setOf(shaA),
            ApkSigningVerificationSpec.extractSha256Certs(
                modernCertBytes = listOf(certA),
                legacyCertBytes = listOf(certB),
            ),
        )
        // Quando signingInfo vem null/vazio (bug Android 9), cai para signatures legado
        assertEquals(
            setOf(shaA),
            ApkSigningVerificationSpec.extractSha256Certs(
                modernCertBytes = emptyList(),
                legacyCertBytes = listOf(certA),
            ),
        )
        // Ambos vazios -> conjunto vazio (fail-closed)
        assertTrue(
            ApkSigningVerificationSpec.extractSha256Certs(emptyList(), emptyList()).isEmpty(),
        )

        // Validação fail-closed
        assertEquals(
            ApkSigningVerificationSpec.Outcome.EMPTY_APK_CERTS,
            ApkSigningVerificationSpec.verify(emptySet(), setOf(shaA), shaA),
        )
        assertEquals(
            ApkSigningVerificationSpec.Outcome.EMPTY_INSTALLED_CERTS,
            ApkSigningVerificationSpec.verify(setOf(shaA), emptySet(), shaA),
        )
        assertEquals(
            ApkSigningVerificationSpec.Outcome.CERT_MISMATCH,
            ApkSigningVerificationSpec.verify(setOf(shaB), setOf(shaA), shaB),
        )
        assertEquals(
            ApkSigningVerificationSpec.Outcome.RELEASE_CERT_MISMATCH,
            ApkSigningVerificationSpec.verify(setOf(shaB), setOf(shaB), shaA),
        )
        assertEquals(
            ApkSigningVerificationSpec.Outcome.VALID,
            ApkSigningVerificationSpec.verify(setOf(shaA), setOf(shaA), shaA),
        )
        // Debug (sem fingerprint fixa) continua a exigir igualdade exata com a app instalada
        assertEquals(
            ApkSigningVerificationSpec.Outcome.VALID,
            ApkSigningVerificationSpec.verify(setOf(shaB), setOf(shaB), ""),
        )
    }

    @Test
    fun `HomeButtonManager nao invoca appops via ProcessBuilder`() {
        val managerSrc = appFile("src/main/java/io/pureg/launcher/feature/homebutton/HomeButtonManager.kt")
            .readText()
        assertFalse(managerSrc.contains("ProcessBuilder"))
        assertFalse(managerSrc.contains("appops"))
    }

    @Test
    fun `PostUpdateRelaunchStore valida janela de 2 minutos, rejeita expirados e consome atomicamente`() {
        var stored = 0L
        val fakeStorage = object : PostUpdateRelaunchStorage {
            override fun readTimestampMs(): Long = stored
            override fun writeTimestampMsSync(timestampMs: Long) {
                stored = timestampMs
            }
            override fun clearSync() {
                stored = 0L
            }
        }

        // Flag válida (< 2 min) consumida uma única vez
        PostUpdateRelaunchStore.markPending(fakeStorage, nowMs = 1_000_000L)
        assertTrue(PostUpdateRelaunchStore.consumePendingIfValid(fakeStorage, nowMs = 1_060_000L))
        assertEquals(0L, stored)
        assertFalse(PostUpdateRelaunchStore.consumePendingIfValid(fakeStorage, nowMs = 1_060_001L))

        // Flag expirada (>= 2 min) é rejeitada e limpa
        PostUpdateRelaunchStore.markPending(fakeStorage, nowMs = 2_000_000L)
        assertFalse(
            PostUpdateRelaunchStore.consumePendingIfValid(
                fakeStorage,
                nowMs = 2_000_000L + PostUpdateRelaunchStore.MAX_RELAUNCH_WINDOW_MS,
            ),
        )
        assertEquals(0L, stored)
    }

    @Test
    fun `ApkConfirmIntentBus usa contagem atomica e nao desativa handler da MainActivity ao fechar dialogo`() {
        ApkConfirmIntentBus.resetForTest()
        assertFalse(ApkConfirmIntentBus.hasForegroundHandler)

        // MainActivity regista, depois GitHubUpdaterDialog regista
        ApkConfirmIntentBus.registerForegroundHandler()
        ApkConfirmIntentBus.registerForegroundHandler()
        assertTrue(ApkConfirmIntentBus.hasForegroundHandler)

        // Fechar o diálogo desregista 1 -> MainActivity continua ativa
        ApkConfirmIntentBus.unregisterForegroundHandler()
        assertTrue(ApkConfirmIntentBus.hasForegroundHandler)

        // Fechar MainActivity -> volta a false, e desregistos extra não ficam negativos
        ApkConfirmIntentBus.unregisterForegroundHandler()
        assertFalse(ApkConfirmIntentBus.hasForegroundHandler)
        ApkConfirmIntentBus.unregisterForegroundHandler()
        assertFalse(ApkConfirmIntentBus.hasForegroundHandler)
        ApkConfirmIntentBus.registerForegroundHandler()
        assertTrue(ApkConfirmIntentBus.hasForegroundHandler)
        ApkConfirmIntentBus.resetForTest()
    }
}
