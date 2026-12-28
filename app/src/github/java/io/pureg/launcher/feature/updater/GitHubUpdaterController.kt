package io.pureg.launcher.feature.updater

import android.content.Context
import io.pureg.launcher.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Controla a procura pública de releases no GitHub, transferência com validação SHA-256
 * e autoinstalação do APK.
 */
class GitHubUpdaterController(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = GitHubReleaseClient()
    private val updatesCacheDir = File(appContext.cacheDir, "updates")

    @Volatile
    private var checkJob: Job? = null

    @Volatile
    private var downloadJob: Job? = null

    private val _uiState = MutableStateFlow(
        GitHubUpdaterUiState(
            currentVersionName = BuildConfig.VERSION_NAME,
            repositorySlug = BuildConfig.GITHUB_UPDATE_REPO,
            canRequestPackageInstalls = false,
        ),
    )
    val uiState: StateFlow<GitHubUpdaterUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            val canInstall = ApkSelfInstaller.canRequestPackageInstalls(appContext)
            _uiState.update {
                it.copy(canRequestPackageInstalls = canInstall)
            }
            cleanupStaleCache()
        }
        scope.launch {
            ApkInstallResultBus.events.collect { outcome ->
                when (outcome) {
                    InstallStatusOutcome.PendingUserAction -> Unit
                    InstallStatusOutcome.Success -> {
                        cleanupStaleCache()
                        _uiState.update {
                            it.copy(
                                phase = UpdatePhase.UP_TO_DATE,
                                downloadedApkPath = null,
                                errorKind = null,
                                errorDetail = null,
                            )
                        }
                    }
                    is InstallStatusOutcome.Failure -> {
                        val canInstall = ApkSelfInstaller.canRequestPackageInstalls(appContext)
                        _uiState.update {
                            it.copy(
                                phase = UpdatePhase.ERROR,
                                canRequestPackageInstalls = canInstall,
                                errorKind = UpdaterErrorKind.INSTALLER_ERROR,
                                errorDetail = outcome.message ?: outcome.reason.name,
                            )
                        }
                        if (!canInstall) {
                            openUnknownSourcesPermission()
                        }
                    }
                }
            }
        }
    }

    fun refreshCapabilities() {
        val canInstall = ApkSelfInstaller.canRequestPackageInstalls(appContext)
        _uiState.update { state ->
            val downloadedPath = state.downloadedApkPath
            val apkStillPresent = !downloadedPath.isNullOrBlank() && File(downloadedPath).isFile
            val nextPhase = if (state.phase == UpdatePhase.READY_TO_INSTALL && !apkStillPresent) {
                if (state.latestRelease?.isNewerThanCurrent == true) {
                    UpdatePhase.UPDATE_AVAILABLE
                } else {
                    UpdatePhase.IDLE
                }
            } else {
                state.phase
            }
            state.copy(
                phase = nextPhase,
                downloadedApkPath = if (apkStillPresent) downloadedPath else null,
                canRequestPackageInstalls = canInstall,
            )
        }
    }

    fun checkForUpdates() {
        if (downloadJob?.isActive == true) return
        checkJob?.cancel()
        checkJob = scope.launch {
            checkForUpdatesInternal()
        }
    }

    private suspend fun checkForUpdatesInternal(
        previousEtag: String? = null,
    ): GitHubReleaseClient.ReleaseFetchResult {
        val repo = _uiState.value.repositorySlug
        _uiState.update {
            it.copy(
                phase = UpdatePhase.CHECKING,
                errorKind = null,
                errorDetail = null,
                canRequestPackageInstalls = ApkSelfInstaller.canRequestPackageInstalls(appContext),
            )
        }

        val result = client.fetchLatestRelease(repo, previousEtag)
        when (result) {
            is GitHubReleaseClient.ReleaseFetchResult.Failure ->
                applyCheckFailure(result)
            is GitHubReleaseClient.ReleaseFetchResult.Success -> {
                applyReleaseToState(result.release)
                persistCheckState(result.etag, result.rawJson)
            }
            is GitHubReleaseClient.ReleaseFetchResult.NotModified ->
                applyNotModified(previousEtag)
        }
        return result
    }

    /**
     * Ciclo automático no arranque: pedido condicional com `If-None-Match` contra o
     * ETag guardado e, num `304`, reposição do estado a partir do corpo em cache.
     * O chamador (gateway) só regista o timestamp do throttle em sucesso/304.
     */
    suspend fun runStartupCheck(): GitHubReleaseClient.ReleaseFetchResult {
        val cachedEtag = UpdateCheckStateStore.load(updatesCacheDir)?.etag
        return checkForUpdatesInternal(previousEtag = cachedEtag)
    }

    private fun applyCheckFailure(
        result: GitHubReleaseClient.ReleaseFetchResult.Failure,
    ) {
        _uiState.update {
            it.copy(
                phase = UpdatePhase.ERROR,
                errorKind = result.errorKind,
                errorDetail = result.detail,
            )
        }
    }

    private fun applyReleaseToState(
        release: GitHubReleaseInfo,
    ) {
        val isNewer = GitHubVersionComparator.isRemoteNewer(
            currentVersion = BuildConfig.VERSION_NAME,
            remoteTag = release.tagName,
        )
        val info = release.copy(isNewerThanCurrent = isNewer)
        _uiState.update {
            val keepDownloaded = it.latestRelease?.tagName == info.tagName &&
                it.latestRelease.apkAsset.name == info.apkAsset.name &&
                !it.downloadedApkPath.isNullOrBlank() &&
                File(it.downloadedApkPath).isFile
            it.copy(
                phase = if (isNewer) UpdatePhase.UPDATE_AVAILABLE else UpdatePhase.UP_TO_DATE,
                latestRelease = info,
                downloadedApkPath = if (keepDownloaded) it.downloadedApkPath else null,
                errorKind = null,
                errorDetail = null,
            )
        }
    }

    private suspend fun applyNotModified(
        previousEtag: String?,
    ) {
        val cachedRelease = UpdateCheckStateStore.load(updatesCacheDir)
            ?.let { state -> runCatching { GitHubReleaseParser.parseLatestRelease(state.rawJson) }.getOrNull() }
        if (cachedRelease != null) {
            applyReleaseToState(cachedRelease)
            return
        }
        if (previousEtag.isNullOrBlank()) {
            // 304 inesperado sem ETag enviado e sem cache: estado neutro "em dia".
            _uiState.update {
                it.copy(phase = UpdatePhase.UP_TO_DATE, errorKind = null, errorDetail = null)
            }
            return
        }
        // Cache perdida: refetch completo único (sem ETag).
        when (val retry = client.fetchLatestRelease(_uiState.value.repositorySlug, null)) {
            is GitHubReleaseClient.ReleaseFetchResult.Success -> {
                applyReleaseToState(retry.release)
                persistCheckState(retry.etag, retry.rawJson)
            }
            is GitHubReleaseClient.ReleaseFetchResult.Failure ->
                applyCheckFailure(retry)
            is GitHubReleaseClient.ReleaseFetchResult.NotModified ->
                _uiState.update {
                    it.copy(phase = UpdatePhase.UP_TO_DATE, errorKind = null, errorDetail = null)
                }
        }
    }

    private fun persistCheckState(etag: String?, rawJson: String) {
        if (rawJson.isBlank()) return
        UpdateCheckStateStore.save(
            updatesCacheDir,
            UpdateCheckState(
                etag = etag,
                savedAtMillis = System.currentTimeMillis(),
                rawJson = rawJson,
            ),
        )
    }

    fun downloadAndInstall() {
        if (downloadJob?.isActive == true || _uiState.value.phase == UpdatePhase.DOWNLOADING) {
            return
        }
        val release = _uiState.value.latestRelease ?: return
        downloadJob = scope.launch {
            _uiState.update {
                it.copy(
                    phase = UpdatePhase.DOWNLOADING,
                    downloadProgressPercent = 0,
                    downloadedApkPath = null,
                    errorKind = null,
                    errorDetail = null,
                )
            }

            val destFile = File(updatesCacheDir, "pureg-update-${release.apkAsset.name.substringAfterLast('/')}")
            when (
                val res = client.downloadAsset(
                    asset = release.apkAsset,
                    destFile = destFile,
                    onProgress = { pct ->
                        _uiState.update { it.copy(downloadProgressPercent = pct) }
                    },
                )
            ) {
                is GitHubReleaseClient.AssetDownloadResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            phase = UpdatePhase.ERROR,
                            errorKind = res.errorKind,
                            errorDetail = res.detail,
                        )
                    }
                }
                is GitHubReleaseClient.AssetDownloadResult.Success -> {
                    val canInstall = ApkSelfInstaller.canRequestPackageInstalls(appContext)
                    _uiState.update {
                        it.copy(
                            phase = UpdatePhase.READY_TO_INSTALL,
                            downloadedApkPath = res.file.absolutePath,
                            canRequestPackageInstalls = canInstall,
                            errorKind = null,
                            errorDetail = null,
                        )
                    }
                    if (canInstall) {
                        launchInstallerInternal(res.file)
                    }
                }
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _uiState.update { state ->
            val fallbackPhase = when {
                state.latestRelease?.isNewerThanCurrent == true -> UpdatePhase.UPDATE_AVAILABLE
                state.latestRelease != null -> UpdatePhase.UP_TO_DATE
                else -> UpdatePhase.IDLE
            }
            state.copy(
                phase = fallbackPhase,
                downloadProgressPercent = 0,
                errorKind = null,
                errorDetail = null,
            )
        }
    }

    fun installDownloadedApk() {
        val path = _uiState.value.downloadedApkPath ?: return
        val file = File(path)
        scope.launch {
            val canInstall = ApkSelfInstaller.canRequestPackageInstalls(appContext)
            _uiState.update { it.copy(canRequestPackageInstalls = canInstall) }
            if (!canInstall) {
                openUnknownSourcesPermission()
                return@launch
            }
            launchInstallerInternal(file)
        }
    }

    fun openUnknownSourcesPermission() {
        scope.launch {
            val opened = withContext(Dispatchers.Main) {
                ApkSelfInstaller.openUnknownSourcesSettings(appContext)
            }
            if (!opened) {
                _uiState.update {
                    it.copy(
                        phase = UpdatePhase.ERROR,
                        errorKind = UpdaterErrorKind.UNKNOWN_SOURCES_SETTINGS_UNAVAILABLE,
                        errorDetail = null,
                    )
                }
            }
        }
    }

    private suspend fun launchInstallerInternal(apkFile: File) {
        val validPackage = ApkSelfInstaller.verifyApkPackageMatches(appContext, apkFile)
        val launched = if (validPackage) {
            ApkSelfInstaller.launchApkInstaller(appContext, apkFile)
        } else {
            runCatching { apkFile.delete() }
            false
        }
        if (!launched) {
            val canInstall = ApkSelfInstaller.canRequestPackageInstalls(appContext)
            _uiState.update {
                it.copy(
                    phase = UpdatePhase.ERROR,
                    canRequestPackageInstalls = canInstall,
                    downloadedApkPath = if (validPackage) it.downloadedApkPath else null,
                    errorKind = UpdaterErrorKind.INSTALLER_ERROR,
                    errorDetail = null,
                )
            }
        }
    }

    private fun cleanupStaleCache() {
        scope.launch {
            runCatching {
                updatesCacheDir.listFiles()?.forEach { file ->
                    if (file.isFile && (file.name.endsWith(".apk") || file.name.endsWith(".part"))) {
                        file.delete()
                    }
                }
            }
        }
    }
}
