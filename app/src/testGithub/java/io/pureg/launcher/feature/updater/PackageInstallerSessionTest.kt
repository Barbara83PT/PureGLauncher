package io.pureg.launcher.feature.updater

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
    fun `manifesto main nao declara REQUEST_INSTALL_PACKAGES e github declara receiver fechado`() {
        val mainManifest = appFile("src/main/AndroidManifest.xml").readText()
        assertFalse(
            "AndroidManifest principal não pode declarar REQUEST_INSTALL_PACKAGES",
            mainManifest.contains("REQUEST_INSTALL_PACKAGES"),
        )

        val githubManifest = appFile("src/github/AndroidManifest.xml").readText()
        assertTrue(githubManifest.contains("REQUEST_INSTALL_PACKAGES"))
        assertTrue(githubManifest.contains("ApkInstallResultReceiver"))
        assertTrue(githubManifest.contains("""android:exported="false""""))
    }

    @Test
    fun `instalador github usa PackageInstaller Session com streaming 64KB fsync e abandon`() {
        val githubInstaller = appFile("src/github/java/io/pureg/launcher/feature/updater/ApkSelfInstaller.kt")
            .readText()
        assertTrue(githubInstaller.contains("PackageInstaller.SessionParams"))
        assertTrue(githubInstaller.contains("setRequireUserAction"))
        assertTrue(githubInstaller.contains("PackageInstaller.SessionParams.USER_ACTION_REQUIRED"))
        assertTrue(githubInstaller.contains("PackageInstaller.PACKAGE_SOURCE_STORE"))
        assertTrue(githubInstaller.contains("session.fsync("))
        assertTrue(githubInstaller.contains("session.commit("))
        assertTrue(githubInstaller.contains("session?.abandon()"))
        assertFalse(githubInstaller.contains("FileProvider"))
    }

    @Test
    fun `instalador github valida o certificado do APK descarregado e falha fechado`() {
        val githubInstaller = appFile("src/github/java/io/pureg/launcher/feature/updater/ApkSelfInstaller.kt")
            .readText()
        assertTrue(githubInstaller.contains("GET_SIGNING_CERTIFICATES"))
        assertTrue(githubInstaller.contains("signingCertificates("))
        // Comparação dos certificados do APK com os da app instalada (fail-closed).
        assertTrue(githubInstaller.contains("apkCerts != installedCerts"))
        assertTrue(githubInstaller.contains("MessageDigest.getInstance(\"SHA-256\")"))
        // Fingerprint de release fixada apenas em builds não-debug.
        assertTrue(githubInstaller.contains("RELEASE_CERT_SHA256_HEX"))
        assertTrue(githubInstaller.contains("BuildConfig.DEBUG"))
        assertFalse(
            "não pode voltar a comparar apenas o packageName sem certificado",
            githubInstaller.contains("getPackageArchiveInfo(apkFile.absolutePath, 0L)"),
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
