package io.pureg.launcher.feature.debloat

import io.pureg.launcher.R
import io.pureg.launcher.feature.updater.ApkSelfInstaller
import io.pureg.launcher.feature.updater.GitHubReleaseAsset
import io.pureg.launcher.feature.updater.GitHubReleaseClient
import io.pureg.launcher.feature.updater.GitHubReleaseInfo
import io.pureg.launcher.feature.updater.GitHubReleaseParser
import io.pureg.launcher.feature.updater.InstallFailureReason
import io.pureg.launcher.feature.updater.InstallStatusOutcome
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class CompanionAppInstallerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `parseCompanionRelease seleciona apk de release e associa SHA256SUMS_txt`() {
        val json = """
            {
              "tag_name": "v0.1.0",
              "name": "PureG Clean Debloat v0.1.0 (TV)",
              "published_at": "2026-12-17T17:04:36Z",
              "body": "Release inicial TV",
              "assets": [
                {
                  "name": "PureGCleanDebloat-TV-unsigned.apk",
                  "url": "https://api.github.com/repos/Barbara83PT/PureGCleanDebloat/releases/assets/1",
                  "size": 10000000
                },
                {
                  "name": "PureGCleanDebloat-TV-debug.apk",
                  "url": "https://api.github.com/repos/Barbara83PT/PureGCleanDebloat/releases/assets/2",
                  "size": 10000000
                },
                {
                  "name": "PureGCleanDebloat-TV.apk",
                  "url": "https://api.github.com/repos/Barbara83PT/PureGCleanDebloat/releases/assets/3",
                  "size": 10545917,
                  "content_type": "application/vnd.android.package-archive"
                },
                {
                  "name": "SHA256SUMS.txt",
                  "url": "https://api.github.com/repos/Barbara83PT/PureGCleanDebloat/releases/assets/4",
                  "size": 91
                }
              ]
            }
        """.trimIndent()

        val parsed = GitHubReleaseParser.parseCompanionRelease(json, allowDebugFallback = false)
        assertNotNull(parsed)
        assertEquals("v0.1.0", parsed!!.tagName)
        assertEquals("PureGCleanDebloat-TV.apk", parsed.apkAsset.name)
        assertEquals(
            "https://api.github.com/repos/Barbara83PT/PureGCleanDebloat/releases/assets/4",
            parsed.apkAsset.checksumUrl,
        )
    }

    @Test
    fun `validacao fail-closed de packageName rejeita APK incorreto e limpa temporario`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val cacheDir = tempFolder.newFolder("updates_invalid_pkg")
        var checkedPackage: String? = null

        val installer = GitHubCompanionAppInstaller(
            appContext = null,
            repoSlug = "Barbara83PT/PureGCleanDebloat",
            releasesUrl = "https://github.com/Barbara83PT/PureGCleanDebloat/releases",
            cacheDirectoryProvider = { cacheDir },
            fetchLatestRelease = {
                GitHubReleaseClient.ReleaseFetchResult.Success(fakeRelease())
            },
            downloadAsset = { _, destFile, onProgress, onVerifying, _ ->
                destFile.writeText("fake-apk")
                onProgress(GitHubReleaseClient.DownloadProgress(100, 1024L, 1024L, 512L))
                onVerifying()
                GitHubReleaseClient.AssetDownloadResult.Success(destFile, "a".repeat(64))
            },
            verifyApk = { _, expectedPkg ->
                checkedPackage = expectedPkg
                ApkSelfInstaller.CompanionApkValidationResult.INVALID_PACKAGE
            },
            canInstallPackages = { true },
            openUnknownSources = {},
            launchInstaller = { _, _ -> true },
            dispatcher = dispatcher,
        )

        installer.startInstallFlow()
        advanceUntilIdle()

        assertEquals(CleanYourTvBridgeContract.PACKAGE_RELEASE, checkedPackage)
        assertEquals(CompanionInstallPhase.ERROR, installer.uiState.value.phase)
        assertEquals(CompanionInstallError.INVALID_APK_PACKAGE, installer.uiState.value.error)
        assertFalse(File(cacheDir, "companion_cleandebloat.apk").exists())
    }

    @Test
    fun `transicoes de estado, cancelamento do instalador sem falso erro e refresco pos-instalacao`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val cacheDir = tempFolder.newFolder("updates_happy_path")
        var launchCount = 0

        val installer = GitHubCompanionAppInstaller(
            appContext = null,
            repoSlug = "Barbara83PT/PureGCleanDebloat",
            releasesUrl = "https://github.com/Barbara83PT/PureGCleanDebloat/releases",
            cacheDirectoryProvider = { cacheDir },
            fetchLatestRelease = {
                GitHubReleaseClient.ReleaseFetchResult.Success(fakeRelease())
            },
            downloadAsset = { _, destFile, onProgress, onVerifying, _ ->
                destFile.writeText("valid-apk-payload")
                onProgress(
                    GitHubReleaseClient.DownloadProgress(
                        percent = 50,
                        downloadedBytes = 5_000_000L,
                        totalBytes = 10_000_000L,
                        speedBytesPerSec = 2_000_000L,
                    ),
                )
                onVerifying()
                GitHubReleaseClient.AssetDownloadResult.Success(destFile, "b".repeat(64))
            },
            verifyApk = { _, _ -> ApkSelfInstaller.CompanionApkValidationResult.VALID },
            canInstallPackages = { true },
            openUnknownSources = {},
            launchInstaller = { _, _ ->
                launchCount++
                true
            },
            dispatcher = dispatcher,
        )

        installer.startInstallFlow()
        advanceUntilIdle()

        assertEquals(1, launchCount)
        assertEquals(CompanionInstallPhase.WAITING_INSTALLER, installer.uiState.value.phase)
        assertTrue(installer.uiState.value.isDownloadedFileReady)
        assertTrue(File(cacheDir, "companion_cleandebloat.apk").exists())

        // Cancelar no diálogo do sistema (ABORTED) NÃO gera erro falso e mantém pronto para reabrir
        installer.handleInstallerOutcome(
            InstallStatusOutcome.Failure(
                status = 3,
                message = "User cancelled",
                reason = InstallFailureReason.ABORTED,
            ),
        )
        assertEquals(CompanionInstallPhase.READY_TO_INSTALL, installer.uiState.value.phase)
        assertNull(installer.uiState.value.error)
        assertTrue(installer.uiState.value.isDownloadedFileReady)

        // Refresco pós-instalação (ON_RESUME) limpa temporário e marca INSTALLED
        installer.refreshInstallState(isCompanionInstalled = true)
        assertEquals(CompanionInstallPhase.INSTALLED, installer.uiState.value.phase)
        assertFalse(installer.uiState.value.isDownloadedFileReady)
        assertFalse(File(cacheDir, "companion_cleandebloat.apk").exists())
    }

    @Test
    fun `contrato do subtitulo da Bridge nunca mostra Bridge Pronta quando nao esta instalado`() {
        val notInstalled = DebloatCapability(
            isIncludedInBuild = false,
            editionName = "github",
            isCompanionInstalled = false,
            isCompanionTrusted = false,
        )
        val untrusted = DebloatCapability(
            isIncludedInBuild = false,
            editionName = "github",
            isCompanionInstalled = true,
            isCompanionTrusted = false,
        )
        val ready = DebloatCapability(
            isIncludedInBuild = false,
            editionName = "github",
            isCompanionInstalled = true,
            isCompanionTrusted = true,
        )

        assertNotEquals(R.string.settings_summary_bridge_ready, resolveBridgeSubtitleRes(notInstalled))
        assertEquals(R.string.companion_bridge_not_installed_summary, resolveBridgeSubtitleRes(notInstalled))
        assertNotEquals(R.string.settings_summary_bridge_ready, resolveBridgeSubtitleRes(untrusted))
        assertEquals(R.string.companion_bridge_untrusted_summary, resolveBridgeSubtitleRes(untrusted))
        assertEquals(R.string.settings_summary_bridge_ready, resolveBridgeSubtitleRes(ready))

        // Verifica que os ecrãs usam resolveBridgeSubtitleRes em vez de settings_summary_bridge_ready fixo
        val settingsScreenSrc = appFile("src/main/java/io/pureg/launcher/ui/screens/SettingsScreen.kt").readText()
        val advancedPaneSrc = appFile("src/main/java/io/pureg/launcher/ui/screens/settings/AdvancedAboutSettingsPane.kt").readText()
        val companionUiSrc = appFile("src/github/java/io/pureg/launcher/feature/debloat/CleanYourTvCompanionUi.kt").readText()

        assertTrue(settingsScreenSrc.contains("resolveBridgeSubtitleRes(uiState.debloatCapability)"))
        assertFalse(settingsScreenSrc.contains("R.string.settings_summary_bridge_ready"))
        assertTrue(advancedPaneSrc.contains("resolveBridgeSubtitleRes(uiState.debloatCapability)"))
        assertFalse(advancedPaneSrc.contains("R.string.settings_summary_bridge_ready"))
        assertFalse(companionUiSrc.contains("openGitHubReleasesBrowser"))
        assertTrue(companionUiSrc.contains("PureGQrWriter"))
    }

    private fun fakeRelease(): GitHubReleaseInfo = GitHubReleaseInfo(
        tagName = "v0.1.0",
        releaseName = "PureG Clean Debloat v0.1.0",
        publishedAt = "2026-12-17T17:04:36Z",
        notes = "Release notes",
        apkAsset = GitHubReleaseAsset(
            name = "PureGCleanDebloat-TV.apk",
            apiUrl = "https://api.github.com/repos/Barbara83PT/PureGCleanDebloat/releases/assets/3",
            sizeBytes = 10_000_000L,
            contentType = "application/vnd.android.package-archive",
            expectedSha256 = null,
            checksumUrl = "https://api.github.com/repos/Barbara83PT/PureGCleanDebloat/releases/assets/4",
        ),
    )
}
