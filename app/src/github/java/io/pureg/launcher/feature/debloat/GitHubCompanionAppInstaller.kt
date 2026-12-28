package io.pureg.launcher.feature.debloat

import android.content.Context
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.feature.updater.ApkInstallResultBus
import io.pureg.launcher.feature.updater.ApkSelfInstaller
import io.pureg.launcher.feature.updater.GitHubReleaseAsset
import io.pureg.launcher.feature.updater.GitHubReleaseClient
import io.pureg.launcher.feature.updater.InstallFailureReason
import io.pureg.launcher.feature.updater.InstallStatusOutcome
import io.pureg.launcher.feature.updater.UpdatePhase
import io.pureg.launcher.feature.updater.UpdaterErrorKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/**
 * Implementação exclusiva do flavor `github` de [CompanionAppInstallerGateway].
 * Reutiliza [GitHubReleaseClient], [GitHubReleaseParser] e [ApkSelfInstaller] para
 * transferir, validar (*fail-closed*: SHA-256, `packageName`, assinatura) e instalar
 * `io.pureg.cleandebloat` diretamente dentro do painel *Ligação PureG Clean Bridge*.
 */
class GitHubCompanionAppInstaller(
    private val appContext: Context?,
    private val repoSlug: String = extractRepoSlug(BuildConfig.CLEANYOURTV_RELEASES_URL),
    override val releasesUrl: String = BuildConfig.CLEANYOURTV_RELEASES_URL,
    private val expectedPackageName: String = CleanYourTvBridgeContract.PACKAGE_RELEASE,
    private val cacheDirectoryProvider: () -> File = {
        File(requireNotNull(appContext).cacheDir, CACHE_SUBDIR)
    },
    private val fetchLatestRelease: suspend (String) -> GitHubReleaseClient.ReleaseFetchResult = { slug ->
        GitHubReleaseClient().fetchLatestCompanionRelease(slug)
    },
    private val downloadAsset: suspend (
        asset: GitHubReleaseAsset,
        destFile: File,
        onProgress: (GitHubReleaseClient.DownloadProgress) -> Unit,
        onVerifying: () -> Unit,
        requireSha256: Boolean,
    ) -> GitHubReleaseClient.AssetDownloadResult = { asset, destFile, onProgress, onVerifying, requireSha256 ->
        GitHubReleaseClient().downloadAsset(
            asset = asset,
            destFile = destFile,
            onProgress = {},
            onDownloadProgress = onProgress,
            onPhaseChange = { phase ->
                if (phase == UpdatePhase.VERIFYING_SHA256) onVerifying()
            },
            requireSha256 = requireSha256,
        )
    },
    private val verifyApk: (File, String) -> ApkSelfInstaller.CompanionApkValidationResult = { file, pkg ->
        ApkSelfInstaller.verifyCompanionApk(requireNotNull(appContext), file, pkg)
    },
    private val canInstallPackages: () -> Boolean = {
        appContext?.let { ApkSelfInstaller.canRequestPackageInstalls(it) } ?: false
    },
    private val openUnknownSources: () -> Unit = {
        appContext?.let { ApkSelfInstaller.openUnknownSourcesSettings(it) }
    },
    private val launchInstaller: suspend (File, String) -> Boolean = { file, pkg ->
        ApkSelfInstaller.launchCompanionApkInstaller(requireNotNull(appContext), file, pkg)
    },
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : CompanionAppInstallerGateway {

    override val isDirectInstallSupported: Boolean = true

    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val _uiState = MutableStateFlow(
        CompanionInstallUiState(canRequestPackageInstalls = runCatching { canInstallPackages() }.getOrDefault(true)),
    )
    override val uiState: StateFlow<CompanionInstallUiState> = _uiState.asStateFlow()

    @Volatile
    private var activeJob: Job? = null

    @Volatile
    private var downloadedApkFile: File? = null

    init {
        scope.launch {
            ApkInstallResultBus.events.collect { outcome ->
                handleInstallerOutcome(outcome)
            }
        }
    }

    override fun startInstallFlow() {
        val current = _uiState.value
        if (current.phase == CompanionInstallPhase.CHECKING ||
            current.phase == CompanionInstallPhase.DOWNLOADING ||
            current.phase == CompanionInstallPhase.VERIFYING
        ) {
            return
        }
        val existing = downloadedApkFile
        if ((current.phase == CompanionInstallPhase.READY_TO_INSTALL ||
                current.phase == CompanionInstallPhase.WAITING_INSTALLER) &&
            existing != null && existing.isFile
        ) {
            relaunchInstaller()
            return
        }

        activeJob?.cancel()
        activeJob = scope.launch {
            runFullFlow()
        }
    }

    override fun cancelInstallFlow() {
        activeJob?.cancel()
        activeJob = null
        clearTemporaryFiles()
        _uiState.value = CompanionInstallUiState(
            phase = CompanionInstallPhase.IDLE,
            canRequestPackageInstalls = runCatching { canInstallPackages() }.getOrDefault(true),
        )
    }

    override fun relaunchInstaller() {
        val apkFile = downloadedApkFile?.takeIf { it.isFile }
        if (apkFile == null) {
            startInstallFlow()
            return
        }
        activeJob?.cancel()
        activeJob = scope.launch {
            triggerSystemInstaller(apkFile)
        }
    }

    override fun openUnknownSourcesSettings() {
        runCatching { openUnknownSources() }
    }

    override fun refreshInstallState(isCompanionInstalled: Boolean) {
        val canInstall = runCatching { canInstallPackages() }.getOrDefault(true)
        if (isCompanionInstalled) {
            activeJob?.cancel()
            activeJob = null
            clearTemporaryFiles()
            _uiState.update {
                it.copy(
                    phase = CompanionInstallPhase.INSTALLED,
                    progress = 1f,
                    progressPercent = 100,
                    canRequestPackageInstalls = canInstall,
                    isDownloadedFileReady = false,
                    error = null,
                    errorDetail = null,
                )
            }
            return
        }

        val current = _uiState.value
        val fileReady = downloadedApkFile?.isFile == true
        _uiState.update { state ->
            when {
                state.phase == CompanionInstallPhase.INSTALLED -> CompanionInstallUiState(
                    phase = CompanionInstallPhase.IDLE,
                    canRequestPackageInstalls = canInstall,
                )
                state.phase == CompanionInstallPhase.WAITING_INSTALLER && fileReady -> state.copy(
                    canRequestPackageInstalls = canInstall,
                    isDownloadedFileReady = true,
                )
                state.phase == CompanionInstallPhase.READY_TO_INSTALL && !fileReady -> CompanionInstallUiState(
                    phase = CompanionInstallPhase.IDLE,
                    canRequestPackageInstalls = canInstall,
                )
                state.phase == CompanionInstallPhase.ERROR &&
                    state.error == CompanionInstallError.INSTALL_PERMISSION_REQUIRED &&
                    canInstall && fileReady -> state.copy(
                    phase = CompanionInstallPhase.READY_TO_INSTALL,
                    canRequestPackageInstalls = true,
                    isDownloadedFileReady = true,
                    error = null,
                    errorDetail = null,
                )
                else -> state.copy(
                    canRequestPackageInstalls = canInstall,
                    isDownloadedFileReady = fileReady,
                )
            }
        }
    }

    override fun clearTemporaryFiles() {
        val file = downloadedApkFile
        downloadedApkFile = null
        runCatching { file?.delete() }
        runCatching {
            val dir = cacheDirectoryProvider()
            File(dir, TEMP_APK_NAME).delete()
            File(dir, "$TEMP_APK_NAME.part").delete()
        }
    }

    private suspend fun runFullFlow() {
        clearTemporaryFiles()
        val canInstallInitially = runCatching { canInstallPackages() }.getOrDefault(true)
        _uiState.value = CompanionInstallUiState(
            phase = CompanionInstallPhase.CHECKING,
            canRequestPackageInstalls = canInstallInitially,
        )

        try {
            when (val fetched = fetchLatestRelease(repoSlug)) {
                is GitHubReleaseClient.ReleaseFetchResult.Failure -> {
                    val mapped = when (fetched.errorKind) {
                        UpdaterErrorKind.RATE_LIMITED -> CompanionInstallError.RATE_LIMITED
                        UpdaterErrorKind.NO_COMPATIBLE_ASSET -> CompanionInstallError.NO_COMPATIBLE_ASSET
                        else -> CompanionInstallError.NETWORK_OR_IO
                    }
                    failAndCleanup(mapped, fetched.detail)
                    return
                }
                is GitHubReleaseClient.ReleaseFetchResult.NotModified -> {
                    failAndCleanup(CompanionInstallError.NO_COMPATIBLE_ASSET, "HTTP 304")
                    return
                }
                is GitHubReleaseClient.ReleaseFetchResult.Success -> {
                    val release = fetched.release
                    val asset = release.apkAsset
                    val hasChecksum = !asset.expectedSha256.isNullOrBlank() || !asset.checksumUrl.isNullOrBlank()
                    val destFile = File(cacheDirectoryProvider(), TEMP_APK_NAME)
                    destFile.parentFile?.mkdirs()

                    _uiState.update {
                        it.copy(
                            phase = CompanionInstallPhase.DOWNLOADING,
                            progress = 0f,
                            progressPercent = 0,
                            downloadedBytes = 0L,
                            totalBytes = asset.sizeBytes,
                            speedBytesPerSec = 0L,
                            releaseTag = release.tagName,
                            apkFileName = asset.name,
                            hasSha256 = hasChecksum,
                            error = null,
                            errorDetail = null,
                        )
                    }

                    val downloadResult = downloadAsset(
                        asset,
                        destFile,
                        { p ->
                            val frac = (p.percent.coerceIn(0, 100)) / 100f
                            _uiState.update { st ->
                                st.copy(
                                    phase = CompanionInstallPhase.DOWNLOADING,
                                    progress = frac,
                                    progressPercent = p.percent.coerceIn(0, 100),
                                    downloadedBytes = p.downloadedBytes,
                                    totalBytes = p.totalBytes.takeIf { it > 0L } ?: st.totalBytes,
                                    speedBytesPerSec = p.speedBytesPerSec,
                                )
                            }
                        },
                        {
                            _uiState.update { st ->
                                st.copy(
                                    phase = CompanionInstallPhase.VERIFYING,
                                    progress = 1f,
                                    progressPercent = 100,
                                )
                            }
                        },
                        hasChecksum,
                    )

                    when (downloadResult) {
                        is GitHubReleaseClient.AssetDownloadResult.Failure -> {
                            val mapped = when (downloadResult.errorKind) {
                                UpdaterErrorKind.SHA256_MISMATCH -> CompanionInstallError.SHA256_MISMATCH
                                UpdaterErrorKind.RATE_LIMITED -> CompanionInstallError.RATE_LIMITED
                                else -> CompanionInstallError.NETWORK_OR_IO
                            }
                            failAndCleanup(mapped, downloadResult.detail)
                            return
                        }
                        is GitHubReleaseClient.AssetDownloadResult.Success -> {
                            _uiState.update {
                                it.copy(
                                    phase = CompanionInstallPhase.VERIFYING,
                                    progress = 1f,
                                    progressPercent = 100,
                                )
                            }

                            when (verifyApk(downloadResult.file, expectedPackageName)) {
                                ApkSelfInstaller.CompanionApkValidationResult.INVALID_PACKAGE -> {
                                    failAndCleanup(CompanionInstallError.INVALID_APK_PACKAGE, expectedPackageName)
                                    return
                                }
                                ApkSelfInstaller.CompanionApkValidationResult.INVALID_SIGNATURE -> {
                                    failAndCleanup(CompanionInstallError.INVALID_APK_SIGNATURE, null)
                                    return
                                }
                                ApkSelfInstaller.CompanionApkValidationResult.VALID -> {
                                    downloadedApkFile = downloadResult.file
                                    triggerSystemInstaller(downloadResult.file)
                                }
                            }
                        }
                    }
                }
            }
        } catch (ce: CancellationException) {
            clearTemporaryFiles()
            throw ce
        } catch (t: Throwable) {
            failAndCleanup(CompanionInstallError.NETWORK_OR_IO, t.javaClass.simpleName)
        }
    }

    private suspend fun triggerSystemInstaller(apkFile: File) {
        val canInstall = runCatching { canInstallPackages() }.getOrDefault(false)
        if (!canInstall) {
            _uiState.update {
                it.copy(
                    phase = CompanionInstallPhase.READY_TO_INSTALL,
                    canRequestPackageInstalls = false,
                    isDownloadedFileReady = true,
                    error = CompanionInstallError.INSTALL_PERMISSION_REQUIRED,
                    errorDetail = null,
                )
            }
            runCatching { openUnknownSources() }
            return
        }

        _uiState.update {
            it.copy(
                phase = CompanionInstallPhase.WAITING_INSTALLER,
                canRequestPackageInstalls = true,
                isDownloadedFileReady = true,
                error = null,
                errorDetail = null,
            )
        }

        val launched = runCatching { launchInstaller(apkFile, expectedPackageName) }.getOrDefault(false)
        if (!launched) {
            _uiState.update {
                it.copy(
                    phase = CompanionInstallPhase.READY_TO_INSTALL,
                    isDownloadedFileReady = apkFile.isFile,
                    error = CompanionInstallError.INSTALLER_LAUNCH_FAILED,
                )
            }
        }
    }

    internal fun handleInstallerOutcome(outcome: InstallStatusOutcome) {
        if (_uiState.value.phase != CompanionInstallPhase.WAITING_INSTALLER) return
        when (outcome) {
            InstallStatusOutcome.PendingUserAction -> Unit
            InstallStatusOutcome.Success -> {
                clearTemporaryFiles()
                _uiState.update {
                    it.copy(
                        phase = CompanionInstallPhase.INSTALLED,
                        progress = 1f,
                        progressPercent = 100,
                        isDownloadedFileReady = false,
                        error = null,
                        errorDetail = null,
                    )
                }
            }
            is InstallStatusOutcome.Failure -> {
                if (outcome.reason == InstallFailureReason.ABORTED) {
                    // Cancelamento pelo utilizador no diálogo do sistema: sem falso erro!
                    val ready = downloadedApkFile?.isFile == true
                    _uiState.update {
                        it.copy(
                            phase = if (ready) CompanionInstallPhase.READY_TO_INSTALL else CompanionInstallPhase.IDLE,
                            isDownloadedFileReady = ready,
                            error = null,
                            errorDetail = null,
                        )
                    }
                } else {
                    failAndCleanup(CompanionInstallError.INSTALLER_LAUNCH_FAILED, outcome.message)
                }
            }
        }
    }

    private fun failAndCleanup(error: CompanionInstallError, detail: String?) {
        clearTemporaryFiles()
        _uiState.update {
            it.copy(
                phase = CompanionInstallPhase.ERROR,
                isDownloadedFileReady = false,
                error = error,
                errorDetail = detail,
            )
        }
    }

    companion object {
        private const val CACHE_SUBDIR = "updates"
        private const val TEMP_APK_NAME = "companion_cleandebloat.apk"
        private const val DEFAULT_COMPANION_REPO = "Barbara83PT/PureGCleanDebloat"

        fun extractRepoSlug(releasesUrl: String): String {
            val cleaned = releasesUrl.trim()
                .removePrefix("https://github.com/")
                .removePrefix("http://github.com/")
                .substringBefore("/releases")
                .trim('/')
            return if (cleaned.count { it == '/' } == 1) cleaned else DEFAULT_COMPANION_REPO
        }
    }
}
