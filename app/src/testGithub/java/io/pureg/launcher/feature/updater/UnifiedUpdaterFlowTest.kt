package io.pureg.launcher.feature.updater

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files

@OptIn(ExperimentalCoroutinesApi::class)
class UnifiedUpdaterFlowTest {

    private class InMemoryHistoryStorage : UpdateHistoryStorage {
        var value: UpdateHistorySnapshot = UpdateHistorySnapshot()
        override fun read(): UpdateHistorySnapshot = value
        override fun writeSync(snapshot: UpdateHistorySnapshot) {
            value = snapshot
        }
    }

    private class FakeUpdaterEnvironment(
        override var currentVersionName: String = "1.0.0.26",
        override var currentVersionCode: Int = 26,
        override val repositorySlug: String = "Barbara83PT/PureGLauncher",
        override val updatesCacheDir: File = Files.createTempDirectory("pureg_unified_updater").toFile(),
        val historyStorage: InMemoryHistoryStorage = InMemoryHistoryStorage(),
    ) : GitHubUpdaterEnvironment {
        override val historyStore: UpdateHistoryStore = UpdateHistoryStore(historyStorage)
        val installBus = MutableSharedFlow<InstallStatusOutcome>(extraBufferCapacity = 4)
        override val installResults: Flow<InstallStatusOutcome> = installBus

        var fakeNowMs: Long = 1_767_000_000_000L
        var canInstall: Boolean = true
        var archiveVersionCode: Int? = 27
        var verifyPackageResult: Boolean = true
        var launchInstallerResult: Boolean = true
        var openUnknownSourcesResult: Boolean = true
        var lastRequireSha256: Boolean? = null
        var downloadCallCount: Int = 0
        var fetchCallCount: Int = 0
        var launchInstallerCallCount: Int = 0
        var deletedFiles: MutableList<File> = mutableListOf()
        var existingPaths: MutableSet<String> = mutableSetOf()

        var nextFetchResult: GitHubReleaseClient.ReleaseFetchResult =
            GitHubReleaseClient.ReleaseFetchResult.NotModified()
        var onDownloadHook: (
            suspend (
                asset: GitHubReleaseAsset,
                destFile: File,
                onProgress: (GitHubReleaseClient.DownloadProgress) -> Unit,
                onPhaseChange: (UpdatePhase) -> Unit,
                requireSha256: Boolean,
            ) -> GitHubReleaseClient.AssetDownloadResult
        )? = null

        override fun nowEpochMs(): Long = fakeNowMs
        override fun canRequestPackageInstalls(): Boolean = canInstall
        override fun readArchiveVersionCode(apkFile: File): Int? = archiveVersionCode

        override suspend fun fetchLatestRelease(
            repoSlug: String,
            previousEtag: String?,
        ): GitHubReleaseClient.ReleaseFetchResult {
            fetchCallCount += 1
            return nextFetchResult
        }

        override suspend fun downloadAsset(
            asset: GitHubReleaseAsset,
            destFile: File,
            onProgress: (GitHubReleaseClient.DownloadProgress) -> Unit,
            onPhaseChange: (UpdatePhase) -> Unit,
            requireSha256: Boolean,
        ): GitHubReleaseClient.AssetDownloadResult {
            downloadCallCount += 1
            lastRequireSha256 = requireSha256
            val hook = onDownloadHook
            if (hook != null) {
                return hook(asset, destFile, onProgress, onPhaseChange, requireSha256)
            }
            onProgress(
                GitHubReleaseClient.DownloadProgress(
                    percent = 50,
                    downloadedBytes = 5_000_000L,
                    totalBytes = 10_000_000L,
                    speedBytesPerSec = 2_000_000L,
                ),
            )
            onPhaseChange(UpdatePhase.VERIFYING_SHA256)
            destFile.parentFile?.mkdirs()
            destFile.writeText("fake-apk")
            existingPaths.add(destFile.absolutePath)
            return GitHubReleaseClient.AssetDownloadResult.Success(destFile, "a".repeat(64))
        }

        override fun verifyApkPackageMatches(apkFile: File): Boolean = verifyPackageResult

        override suspend fun launchApkInstaller(apkFile: File): Boolean {
            launchInstallerCallCount += 1
            return launchInstallerResult
        }

        override suspend fun openUnknownSourcesSettings(): Boolean = openUnknownSourcesResult

        override fun fileExists(path: String?): Boolean =
            !path.isNullOrBlank() && (path in existingPaths || File(path).isFile)

        override fun deleteFile(file: File) {
            deletedFiles.add(file)
            existingPaths.remove(file.absolutePath)
            runCatching { file.delete() }
        }

        override fun cleanupStaleCache(updatesDir: File) {
            updatesDir.listFiles()?.forEach { file ->
                if (file.isFile && (file.name.endsWith(".apk") || file.name.endsWith(".part"))) {
                    existingPaths.remove(file.absolutePath)
                    file.delete()
                }
            }
        }
    }

    private fun sampleRelease(
        tag: String = "v1.0.0.27",
        versionCode: Int? = 27,
        expectedSha256: String? = "a".repeat(64),
        checksumUrl: String? = null,
    ): GitHubReleaseInfo = GitHubReleaseInfo(
        tagName = tag,
        releaseName = "PureG Launcher $tag",
        publishedAt = "2026-12-28T19:00:00Z",
        notes = "versionCode: ${versionCode ?: ""}\n- Melhorias",
        apkAsset = GitHubReleaseAsset(
            name = "PureGLauncher-github-release.apk",
            apiUrl = "https://api.github.com/repos/Barbara83PT/PureGLauncher/releases/assets/123",
            sizeBytes = 10_000_000L,
            contentType = "application/vnd.android.package-archive",
            expectedSha256 = expectedSha256,
            checksumUrl = checksumUrl,
        ),
        targetVersionCode = versionCode,
    )

    @Test
    fun `prepareForOpen entra imediatamente em verificacao a partir de IDLE e em download a partir de UPDATE_AVAILABLE`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val env = FakeUpdaterEnvironment()
            env.nextFetchResult = GitHubReleaseClient.ReleaseFetchResult.Success(
                release = sampleRelease(tag = "v1.0.0.27", versionCode = 27),
            )
            val controller = GitHubUpdaterController(
                env = env,
                ioDispatcher = dispatcher,
                mainDispatcher = dispatcher,
                autoInitialize = false,
            )

            // 1. Abrir em IDLE -> inicia verificação imediatamente
            controller.prepareForOpen(autoStartIfAvailable = true)
            advanceUntilIdle()
            assertEquals(1, env.fetchCallCount)
            assertEquals(UpdatePhase.UPDATE_AVAILABLE, controller.uiState.value.phase)
            assertEquals("v1.0.0.27", controller.uiState.value.targetVersionName)
            assertEquals(27, controller.uiState.value.targetVersionCode)
            assertEquals("v1.0.0.27", controller.uiState.value.pendingTargetVersion)

            // 2. Abrir com UPDATE_AVAILABLE -> inicia download e entra em WAITING_INSTALLER sem segundo modal
            controller.prepareForOpen(autoStartIfAvailable = true)
            advanceUntilIdle()
            assertEquals(1, env.downloadCallCount)
            assertEquals(1, env.launchInstallerCallCount)
            assertEquals(UpdatePhase.WAITING_INSTALLER, controller.uiState.value.phase)
            assertEquals("v1.0.0.27", controller.uiState.value.readyToInstallVersion)
            assertEquals("v1.0.0.27", controller.uiState.value.targetVersionName)
            assertFalse(controller.uiState.value.isBackgroundMinimized)

            env.updatesCacheDir.deleteRecursively()
        }

    @Test
    fun `minimizeToBackground preserva progresso e estado e cancelDownload volta a UPDATE_AVAILABLE`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val env = FakeUpdaterEnvironment()
            val controller = GitHubUpdaterController(
                env = env,
                ioDispatcher = dispatcher,
                mainDispatcher = dispatcher,
                autoInitialize = false,
            )
            val release = sampleRelease()
            controller.applyReleaseToState(release, allowAutoDownload = false)

            env.onDownloadHook = { _, _, onProgress, _, _ ->
                onProgress(
                    GitHubReleaseClient.DownloadProgress(
                        percent = 42,
                        downloadedBytes = 4_200_000L,
                        totalBytes = 10_000_000L,
                        speedBytesPerSec = 1_500_000L,
                    ),
                )
                kotlinx.coroutines.awaitCancellation()
            }

            controller.downloadAndInstall()
            testScheduler.runCurrent()

            assertEquals(UpdatePhase.DOWNLOADING, controller.uiState.value.phase)
            assertEquals(42, controller.uiState.value.downloadProgressPercent)
            assertEquals(4_200_000L, controller.uiState.value.downloadedBytes)
            assertEquals(1_500_000L, controller.uiState.value.downloadSpeedBytesPerSec)

            // Minimizar para segundo plano mantém fase e progresso intactos
            controller.minimizeToBackground()
            assertTrue(controller.uiState.value.isBackgroundMinimized)
            assertEquals(UpdatePhase.DOWNLOADING, controller.uiState.value.phase)
            assertEquals(42, controller.uiState.value.downloadProgressPercent)
            assertEquals("v1.0.0.27", controller.uiState.value.targetVersionName)

            // Cancelar download limpa progresso mas mantém versão alvo e release disponível
            controller.cancelDownload()
            assertEquals(UpdatePhase.UPDATE_AVAILABLE, controller.uiState.value.phase)
            assertEquals(0, controller.uiState.value.downloadProgressPercent)
            assertEquals(0L, controller.uiState.value.downloadedBytes)
            assertEquals("v1.0.0.27", controller.uiState.value.targetVersionName)

            env.updatesCacheDir.deleteRecursively()
        }

    @Test
    fun `cancelamento no instalador do sistema nao produz falso erro silencioso`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val env = FakeUpdaterEnvironment()
        val controller = GitHubUpdaterController(
            env = env,
            ioDispatcher = dispatcher,
            mainDispatcher = dispatcher,
            autoInitialize = false,
        )
        val release = sampleRelease()
        controller.applyReleaseToState(release, allowAutoDownload = false)
        controller.runDownloadFlow(
            release = release,
            autoInstallAfterVerify = true,
            requireSha256 = false,
            isBackgroundAuto = false,
        )
        assertEquals(UpdatePhase.WAITING_INSTALLER, controller.uiState.value.phase)

        // Utilizador toca Cancelar / Voltar
        controller.cancelWaitingInstaller()
        assertEquals(UpdatePhase.READY_TO_INSTALL, controller.uiState.value.phase)
        assertNull(controller.uiState.value.errorKind)
        assertEquals("v1.0.0.27", controller.uiState.value.readyToInstallVersion)

        // Reabrir instalador e simular PackageInstaller STATUS_FAILURE_ABORTED
        controller.installDownloadedApkInternal(File(controller.uiState.value.downloadedApkPath!!))
        assertEquals(UpdatePhase.WAITING_INSTALLER, controller.uiState.value.phase)
        controller.handleInstallOutcome(
            InstallStatusOutcome.Failure(
                status = PackageInstallerSpec.STATUS_FAILURE_ABORTED,
                message = "User cancelled",
                reason = InstallFailureReason.ABORTED,
            ),
        )
        assertEquals(UpdatePhase.READY_TO_INSTALL, controller.uiState.value.phase)
        assertNull(controller.uiState.value.errorKind)

        env.updatesCacheDir.deleteRecursively()
    }

    @Test
    fun `autoDownload exige SHA-256 e versionCode estritamente superior e nao lanca instalador sozinho`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val env = FakeUpdaterEnvironment(currentVersionName = "1.0.0.26", currentVersionCode = 26)
            val controller = GitHubUpdaterController(
                env = env,
                ioDispatcher = dispatcher,
                mainDispatcher = dispatcher,
                autoInitialize = false,
            )

            // 1. Sem hash publicado -> NÃO inicia auto-transferência (fail-closed)
            env.nextFetchResult = GitHubReleaseClient.ReleaseFetchResult.Success(
                release = sampleRelease(tag = "v1.0.0.27", versionCode = 27, expectedSha256 = null, checksumUrl = null),
            )
            controller.runStartupCheck(autoDownloadEnabled = true)
            advanceUntilIdle()
            assertEquals(0, env.downloadCallCount)
            assertEquals(UpdatePhase.UPDATE_AVAILABLE, controller.uiState.value.phase)

            // 2. Com hash publicado mas APK real com versionCode <= 26 -> rejeitado fail-closed
            env.archiveVersionCode = 26
            env.nextFetchResult = GitHubReleaseClient.ReleaseFetchResult.Success(
                release = sampleRelease(tag = "v1.0.0.27", versionCode = 27, expectedSha256 = "b".repeat(64)),
            )
            controller.runStartupCheck(autoDownloadEnabled = true)
            advanceUntilIdle()
            assertEquals(1, env.downloadCallCount)
            assertEquals(true, env.lastRequireSha256)
            assertEquals(UpdatePhase.ERROR, controller.uiState.value.phase)
            assertEquals(UpdaterErrorKind.VERSION_NOT_NEWER, controller.uiState.value.errorKind)
            assertEquals(0, env.launchInstallerCallCount)

            // 3. Com hash publicado e versionCode = 27 (> 26) -> transfere e fica READY_TO_INSTALL sem abrir instalador
            env.archiveVersionCode = 27
            controller.runStartupCheck(autoDownloadEnabled = true)
            advanceUntilIdle()
            assertEquals(2, env.downloadCallCount)
            assertEquals(0, env.launchInstallerCallCount)
            assertEquals(UpdatePhase.READY_TO_INSTALL, controller.uiState.value.phase)
            assertEquals("v1.0.0.27", controller.uiState.value.pendingTargetVersion)
            assertEquals("v1.0.0.27", controller.uiState.value.readyToInstallVersion)
            assertTrue(controller.uiState.value.isBackgroundMinimized)

            env.updatesCacheDir.deleteRecursively()
        }

    @Test
    fun `historico pos-OTA deteta subida de versionCode no arranque e persiste vA para vX`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val sharedStorage = InMemoryHistoryStorage()

        // Sessão 1 (v1.0.0.26, code 26): inicia instalação para v1.0.0.27
        val envBefore = FakeUpdaterEnvironment(
            currentVersionName = "1.0.0.26",
            currentVersionCode = 26,
            historyStorage = sharedStorage,
        )
        val controllerBefore = GitHubUpdaterController(
            env = envBefore,
            ioDispatcher = dispatcher,
            mainDispatcher = dispatcher,
            autoInitialize = false,
        )
        val release = sampleRelease(tag = "v1.0.0.27", versionCode = 27)
        controllerBefore.applyReleaseToState(release, allowAutoDownload = false)
        controllerBefore.runDownloadFlow(
            release = release,
            autoInstallAfterVerify = true,
            requireSha256 = false,
            isBackgroundAuto = false,
        )
        assertEquals(UpdatePhase.WAITING_INSTALLER, controllerBefore.uiState.value.phase)
        assertEquals("1.0.0.26", sharedStorage.value.pendingFromVersion)
        assertEquals(26, sharedStorage.value.pendingFromVersionCode)

        // Sessão 2 (v1.0.0.27, code 27): deteta subida real de versionCode no arranque
        val envAfter = FakeUpdaterEnvironment(
            currentVersionName = "1.0.0.27",
            currentVersionCode = 27,
            historyStorage = sharedStorage,
        )
        envAfter.fakeNowMs = 1_767_000_123_000L
        val controllerAfter = GitHubUpdaterController(
            env = envAfter,
            ioDispatcher = dispatcher,
            mainDispatcher = dispatcher,
            autoInitialize = false,
        )
        controllerAfter.initializeState()

        val stateAfter = controllerAfter.uiState.value
        assertEquals("1.0.0.26", stateAfter.lastUpdatedFromVersion)
        assertEquals("1.0.0.27", stateAfter.lastUpdatedToVersion)
        assertEquals(1_767_000_123_000L, stateAfter.lastUpdatedAtEpochMs)
        assertTrue(stateAfter.showPostUpdateConfirmation)
        assertNull(sharedStorage.value.pendingFromVersion)

        // Fechar banner mantém histórico persistido
        controllerAfter.acknowledgePostUpdateConfirmation()
        assertFalse(controllerAfter.uiState.value.showPostUpdateConfirmation)
        assertEquals("1.0.0.26", controllerAfter.uiState.value.lastUpdatedFromVersion)
        assertEquals("1.0.0.27", controllerAfter.uiState.value.lastUpdatedToVersion)

        envBefore.updatesCacheDir.deleteRecursively()
        envAfter.updatesCacheDir.deleteRecursively()
    }

    @Test
    fun `copyAndVerifyAssetStream rejeita sem SHA-256 quando requireSha256 e verdadeiro e emite fase VERIFYING_SHA256`() =
        runTest {
            val client = GitHubReleaseClient()
            val tmpDir = Files.createTempDirectory("pureg_require_sha_test").toFile()
            try {
                val payload = "pureg-test-apk".toByteArray()
                val phases = mutableListOf<UpdatePhase>()
                val assetNoHash = GitHubReleaseAsset(
                    name = "PureGLauncher-github-release.apk",
                    apiUrl = "https://api.github.com/repos/Barbara83PT/PureGLauncher/releases/assets/999",
                    sizeBytes = payload.size.toLong(),
                    contentType = "application/vnd.android.package-archive",
                    expectedSha256 = null,
                    checksumUrl = null,
                )
                val part = File(tmpDir, "auto.apk.part")
                val dest = File(tmpDir, "auto.apk")
                val result = client.copyAndVerifyAssetStream(
                    input = ByteArrayInputStream(payload),
                    asset = assetNoHash,
                    httpContentLength = payload.size.toLong(),
                    partFile = part,
                    destFile = dest,
                    onPhaseChange = { phases.add(it) },
                    requireSha256 = true,
                )
                assertEquals(listOf(UpdatePhase.VERIFYING_SHA256), phases)
                assertEquals(
                    GitHubReleaseClient.AssetDownloadResult.Failure(UpdaterErrorKind.SHA256_MISSING),
                    result,
                )
                assertFalse(part.exists())
                assertFalse(dest.exists())
            } finally {
                tmpDir.deleteRecursively()
            }
        }

    @Test
    fun `extractVersionCode e isPackageVersionCodeStrictlyNewer validam limites`() {
        assertEquals(27, GitHubReleaseParser.extractVersionCode("PureG Launcher\nversionCode: 27"))
        assertEquals(42, GitHubReleaseParser.extractVersionCode("version_code=42"))
        assertNull(GitHubReleaseParser.extractVersionCode("Notas sem código"))
        assertNull(GitHubReleaseParser.extractVersionCode("versionCode: 0"))

        assertTrue(ApkSelfInstaller.isPackageVersionCodeStrictlyNewer(27, 26))
        assertFalse(ApkSelfInstaller.isPackageVersionCodeStrictlyNewer(26, 26))
        assertFalse(ApkSelfInstaller.isPackageVersionCodeStrictlyNewer(25, 26))
        assertFalse(ApkSelfInstaller.isPackageVersionCodeStrictlyNewer(null, 26))
        assertNotNull(GitHubReleaseParser.extractVersionCode("Release versionCode = 99"))
    }

    @Test
    fun `UpdaterVersionSummaryPolicy suprime texto redundante origem igual destino e fluxo inline esta ativo`() {
        assertFalse(UpdaterVersionSummaryPolicy.isDistinctVersionTransition("1.0.0.30", "1.0.0.30"))
        assertFalse(UpdaterVersionSummaryPolicy.isDistinctVersionTransition("v1.0.0.30", "1.0.0.30"))
        assertFalse(UpdaterVersionSummaryPolicy.isDistinctVersionTransition(" 1.0.0.30 ", "V1.0.0.30"))
        assertFalse(UpdaterVersionSummaryPolicy.isDistinctVersionTransition("", "1.0.0.30"))
        assertFalse(UpdaterVersionSummaryPolicy.isDistinctVersionTransition(null, "1.0.0.30"))
        assertTrue(UpdaterVersionSummaryPolicy.isDistinctVersionTransition("1.0.0.29", "1.0.0.30"))

        val redundantHistory = UpdateHistorySnapshot(
            lastUpdatedFromVersion = "1.0.0.30",
            lastUpdatedToVersion = "1.0.0.30",
            lastUpdatedAtEpochMs = 1_767_000_000_000L,
            postUpdateAcknowledged = false,
        )
        assertFalse(redundantHistory.shouldShowPostUpdateConfirmation)

        val distinctHistory = redundantHistory.copy(lastUpdatedFromVersion = "1.0.0.29")
        assertTrue(distinctHistory.shouldShowPostUpdateConfirmation)

        val candidates = listOf(File("src"), File("app/src"))
        val srcRoot = candidates.first { it.isDirectory }
        val updaterUiSrc = File(srcRoot, "github/java/io/pureg/launcher/ui/components/GitHubUpdaterDialog.kt").readText()
        val aboutPaneSrc = File(srcRoot, "main/java/io/pureg/launcher/ui/screens/settings/AdvancedAboutSettingsPane.kt").readText()
        assertTrue(updaterUiSrc.contains("fun GitHubUpdaterInlinePane("))
        assertTrue(updaterUiSrc.contains("controller.cancelDownload()"))
        assertTrue(updaterUiSrc.contains("LinearProgressIndicator("))
        assertTrue(aboutPaneSrc.contains("UpdaterVersionSummaryPolicy.isDistinctVersionTransition"))
    }
}
