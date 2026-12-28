package io.pureg.launcher.feature.updater

import android.content.Context
import io.pureg.launcher.BuildConfig
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Ambiente abstraído do [GitHubUpdaterController] para permitir testes unitários JVM
 * determinísticos sem depender de Android Runtime.
 */
internal interface GitHubUpdaterEnvironment {
    val currentVersionName: String
    val currentVersionCode: Int
    val repositorySlug: String
    val updatesCacheDir: File
    val historyStore: UpdateHistoryStore
    val installResults: Flow<InstallStatusOutcome>

    fun nowEpochMs(): Long
    fun canRequestPackageInstalls(): Boolean
    fun readArchiveVersionCode(apkFile: File): Int?
    suspend fun fetchLatestRelease(
        repoSlug: String,
        previousEtag: String?,
    ): GitHubReleaseClient.ReleaseFetchResult

    suspend fun downloadAsset(
        asset: GitHubReleaseAsset,
        destFile: File,
        onProgress: (GitHubReleaseClient.DownloadProgress) -> Unit,
        onPhaseChange: (UpdatePhase) -> Unit,
        requireSha256: Boolean,
    ): GitHubReleaseClient.AssetDownloadResult

    fun verifyApkPackageMatches(apkFile: File): Boolean
    suspend fun launchApkInstaller(apkFile: File): Boolean
    suspend fun openUnknownSourcesSettings(): Boolean
    fun fileExists(path: String?): Boolean
    fun deleteFile(file: File)
    fun cleanupStaleCache(updatesDir: File)
}

/**
 * Controla a procura pública de releases no GitHub, transferência com validação SHA-256
 * fail-closed, fluxo único sem modais intermédios, auto-transferência em segundo plano
 * e registo pós-OTA («Atualizado de vA para vX»).
 */
class GitHubUpdaterController internal constructor(
    private val env: GitHubUpdaterEnvironment,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main,
    autoInitialize: Boolean = true,
) {
    constructor(context: Context) : this(
        env = createAndroidEnvironment(context.applicationContext),
        ioDispatcher = Dispatchers.IO,
        mainDispatcher = Dispatchers.Main,
        autoInitialize = true,
    )

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    @Volatile
    private var checkJob: Job? = null

    @Volatile
    private var downloadJob: Job? = null

    @Volatile
    private var autoDownloadEnabledFlag: Boolean = false

    private val _uiState = MutableStateFlow(
        GitHubUpdaterUiState(
            currentVersionName = env.currentVersionName,
            currentVersionCode = env.currentVersionCode,
            repositorySlug = env.repositorySlug,
            canRequestPackageInstalls = false,
        ),
    )
    val uiState: StateFlow<GitHubUpdaterUiState> = _uiState.asStateFlow()

    init {
        if (autoInitialize) {
            scope.launch {
                initializeState()
            }
            scope.launch {
                env.installResults.collect { outcome ->
                    handleInstallOutcome(outcome)
                }
            }
        }
    }

    internal fun initializeState() {
        val canInstall = env.canRequestPackageInstalls()
        val history = env.historyStore.detectPostUpdateOnStartup(
            currentVersionName = env.currentVersionName,
            currentVersionCode = env.currentVersionCode,
            nowEpochMs = env.nowEpochMs(),
        )
        _uiState.update { state ->
            state.copy(
                canRequestPackageInstalls = canInstall,
                lastUpdatedFromVersion = history.lastUpdatedFromVersion,
                lastUpdatedToVersion = history.lastUpdatedToVersion,
                lastUpdatedAtEpochMs = history.lastUpdatedAtEpochMs,
                showPostUpdateConfirmation = history.shouldShowPostUpdateConfirmation,
            )
        }
        if (_uiState.value.downloadedApkPath.isNullOrBlank()) {
            env.cleanupStaleCache(env.updatesCacheDir)
        }
    }

    internal fun handleInstallOutcome(outcome: InstallStatusOutcome) {
        when (outcome) {
            InstallStatusOutcome.PendingUserAction -> {
                _uiState.update { state ->
                    if (state.phase == UpdatePhase.READY_TO_INSTALL || state.phase == UpdatePhase.WAITING_INSTALLER) {
                        state.copy(
                            phase = UpdatePhase.WAITING_INSTALLER,
                            errorKind = null,
                            errorDetail = null,
                        )
                    } else {
                        state
                    }
                }
            }

            InstallStatusOutcome.Success -> {
                val targetName = _uiState.value.targetVersionName
                    ?: _uiState.value.latestRelease?.tagName
                    ?: env.currentVersionName
                val history = env.historyStore.recordInstallSuccess(
                    fromVersionName = env.currentVersionName,
                    toVersionName = targetName,
                    nowEpochMs = env.nowEpochMs(),
                )
                env.cleanupStaleCache(env.updatesCacheDir)
                _uiState.update {
                    it.copy(
                        phase = UpdatePhase.UP_TO_DATE,
                        downloadedApkPath = null,
                        pendingTargetVersion = null,
                        readyToInstallVersion = null,
                        isBackgroundMinimized = false,
                        lastUpdatedFromVersion = history.lastUpdatedFromVersion,
                        lastUpdatedToVersion = history.lastUpdatedToVersion,
                        lastUpdatedAtEpochMs = history.lastUpdatedAtEpochMs,
                        showPostUpdateConfirmation = history.shouldShowPostUpdateConfirmation,
                        errorKind = null,
                        errorDetail = null,
                    )
                }
            }

            is InstallStatusOutcome.Failure -> {
                env.historyStore.clearPendingInstall()
                val canInstall = env.canRequestPackageInstalls()
                if (outcome.reason == InstallFailureReason.ABORTED) {
                    // O utilizador cancelou no instalador do sistema: não mostrar falso erro.
                    _uiState.update { state ->
                        val apkStillPresent = env.fileExists(state.downloadedApkPath)
                        val nextPhase = when {
                            apkStillPresent -> UpdatePhase.READY_TO_INSTALL
                            state.latestRelease?.isNewerThanCurrent == true -> UpdatePhase.UPDATE_AVAILABLE
                            else -> UpdatePhase.IDLE
                        }
                        state.copy(
                            phase = nextPhase,
                            canRequestPackageInstalls = canInstall,
                            downloadedApkPath = if (apkStillPresent) state.downloadedApkPath else null,
                            readyToInstallVersion = if (apkStillPresent) state.readyToInstallVersion else null,
                            errorKind = null,
                            errorDetail = null,
                        )
                    }
                    return
                }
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

    fun setAutoDownloadEnabled(enabled: Boolean) {
        autoDownloadEnabledFlag = enabled
        _uiState.update { it.copy(autoDownloadEnabled = enabled) }
        val state = _uiState.value
        val release = state.latestRelease
        if (enabled && state.phase == UpdatePhase.UPDATE_AVAILABLE && release?.isNewerThanCurrent == true) {
            if (hasSha256Source(release.apkAsset) && downloadJob?.isActive != true) {
                startDownloadInternal(
                    release = release,
                    autoInstallAfterVerify = false,
                    requireSha256 = true,
                    isBackgroundAuto = true,
                )
            }
        }
    }

    fun refreshCapabilities() {
        val canInstall = env.canRequestPackageInstalls()
        val history = env.historyStore.readSnapshot()
        _uiState.update { state ->
            val downloadedPath = state.downloadedApkPath
            val apkStillPresent = env.fileExists(downloadedPath)
            val nextPhase = when {
                (state.phase == UpdatePhase.READY_TO_INSTALL || state.phase == UpdatePhase.WAITING_INSTALLER) &&
                    !apkStillPresent -> {
                    if (state.latestRelease?.isNewerThanCurrent == true) {
                        UpdatePhase.UPDATE_AVAILABLE
                    } else {
                        UpdatePhase.IDLE
                    }
                }
                else -> state.phase
            }
            state.copy(
                phase = nextPhase,
                downloadedApkPath = if (apkStillPresent) downloadedPath else null,
                readyToInstallVersion = if (apkStillPresent) state.readyToInstallVersion else null,
                canRequestPackageInstalls = canInstall,
                lastUpdatedFromVersion = history.lastUpdatedFromVersion ?: state.lastUpdatedFromVersion,
                lastUpdatedToVersion = history.lastUpdatedToVersion ?: state.lastUpdatedToVersion,
                lastUpdatedAtEpochMs = if (history.lastUpdatedAtEpochMs > 0L) {
                    history.lastUpdatedAtEpochMs
                } else {
                    state.lastUpdatedAtEpochMs
                },
                showPostUpdateConfirmation = history.shouldShowPostUpdateConfirmation,
            )
        }
    }

    /**
     * Prepara o controlador ao abrir o diálogo/menu de atualizações no fluxo único:
     * restaura a visibilidade em primeiro plano e entra imediatamente no progresso
     * sem segundo diálogo intermédio nem fecho automático.
     */
    fun prepareForOpen(
        autoStartIfAvailable: Boolean = true,
        launchIfReady: Boolean = false,
    ) {
        _uiState.update { it.copy(isBackgroundMinimized = false) }
        refreshCapabilities()
        val state = _uiState.value
        when (state.phase) {
            UpdatePhase.DOWNLOADING,
            UpdatePhase.VERIFYING_SHA256,
            UpdatePhase.WAITING_INSTALLER,
            UpdatePhase.CHECKING,
            -> Unit

            UpdatePhase.READY_TO_INSTALL -> {
                if (launchIfReady && state.canRequestPackageInstalls && !state.downloadedApkPath.isNullOrBlank()) {
                    installDownloadedApk()
                }
            }

            UpdatePhase.UPDATE_AVAILABLE -> {
                if (autoStartIfAvailable) {
                    downloadAndInstall()
                }
            }

            UpdatePhase.IDLE -> checkForUpdates()

            UpdatePhase.UP_TO_DATE -> {
                if (autoStartIfAvailable) {
                    checkForUpdates()
                }
            }

            UpdatePhase.ERROR -> Unit
        }
    }

    fun minimizeToBackground() {
        _uiState.update { it.copy(isBackgroundMinimized = true) }
    }

    fun cancelWaitingInstaller() {
        env.historyStore.clearPendingInstall()
        _uiState.update { state ->
            val apkStillPresent = env.fileExists(state.downloadedApkPath)
            val fallbackPhase = when {
                apkStillPresent -> UpdatePhase.READY_TO_INSTALL
                state.latestRelease?.isNewerThanCurrent == true -> UpdatePhase.UPDATE_AVAILABLE
                state.latestRelease != null -> UpdatePhase.UP_TO_DATE
                else -> UpdatePhase.IDLE
            }
            state.copy(
                phase = fallbackPhase,
                isBackgroundMinimized = false,
                errorKind = null,
                errorDetail = null,
            )
        }
    }

    fun acknowledgePostUpdateConfirmation() {
        val updated = env.historyStore.acknowledgePostUpdateConfirmation()
        _uiState.update {
            it.copy(
                lastUpdatedFromVersion = updated.lastUpdatedFromVersion,
                lastUpdatedToVersion = updated.lastUpdatedToVersion,
                lastUpdatedAtEpochMs = updated.lastUpdatedAtEpochMs,
                showPostUpdateConfirmation = false,
            )
        }
    }

    fun checkForUpdates() {
        if (downloadJob?.isActive == true) return
        val phase = _uiState.value.phase
        if (phase == UpdatePhase.DOWNLOADING || phase == UpdatePhase.VERIFYING_SHA256) return
        checkJob?.cancel()
        checkJob = scope.launch {
            checkForUpdatesInternal(
                previousEtag = null,
                allowAutoDownload = autoDownloadEnabledFlag,
            )
        }
    }

    internal suspend fun checkForUpdatesInternal(
        previousEtag: String? = null,
        allowAutoDownload: Boolean = autoDownloadEnabledFlag,
    ): GitHubReleaseClient.ReleaseFetchResult {
        val repo = _uiState.value.repositorySlug
        _uiState.update {
            it.copy(
                phase = UpdatePhase.CHECKING,
                errorKind = null,
                errorDetail = null,
                canRequestPackageInstalls = env.canRequestPackageInstalls(),
            )
        }

        val result = env.fetchLatestRelease(repo, previousEtag)
        when (result) {
            is GitHubReleaseClient.ReleaseFetchResult.Failure ->
                applyCheckFailure(result)
            is GitHubReleaseClient.ReleaseFetchResult.Success -> {
                applyReleaseToState(result.release, allowAutoDownload = allowAutoDownload)
                persistCheckState(result.etag, result.rawJson)
            }
            is GitHubReleaseClient.ReleaseFetchResult.NotModified ->
                applyNotModified(previousEtag, allowAutoDownload = allowAutoDownload)
        }
        return result
    }

    /**
     * Ciclo automático no arranque: pedido condicional com `If-None-Match` contra o
     * ETag guardado e, num `304`, reposição do estado a partir do corpo em cache.
     * Se [autoDownloadEnabled] estiver ativo e a release for estritamente superior
     * (com hash SHA-256 publicado), transfere e valida automaticamente em segundo plano.
     */
    suspend fun runStartupCheck(
        autoDownloadEnabled: Boolean = autoDownloadEnabledFlag,
    ): GitHubReleaseClient.ReleaseFetchResult {
        autoDownloadEnabledFlag = autoDownloadEnabled
        _uiState.update { it.copy(autoDownloadEnabled = autoDownloadEnabled) }
        val cachedEtag = UpdateCheckStateStore.load(env.updatesCacheDir)?.etag
        return checkForUpdatesInternal(
            previousEtag = cachedEtag,
            allowAutoDownload = autoDownloadEnabled,
        )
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

    internal fun applyReleaseToState(
        release: GitHubReleaseInfo,
        allowAutoDownload: Boolean = false,
    ) {
        val versionNameNewer = GitHubVersionComparator.isRemoteNewer(
            currentVersion = env.currentVersionName,
            remoteTag = release.tagName,
        )
        val versionCodeAllowed = release.targetVersionCode == null ||
            env.currentVersionCode <= 0 ||
            release.targetVersionCode > env.currentVersionCode
        val isNewer = versionNameNewer && versionCodeAllowed
        val info = release.copy(isNewerThanCurrent = isNewer)
        var shouldTriggerAutoDownload = false
        _uiState.update { state ->
            val keepDownloaded = state.latestRelease?.tagName == info.tagName &&
                state.latestRelease.apkAsset.name == info.apkAsset.name &&
                env.fileExists(state.downloadedApkPath)
            val nextPhase = when {
                !isNewer -> UpdatePhase.UP_TO_DATE
                keepDownloaded && state.phase == UpdatePhase.WAITING_INSTALLER -> UpdatePhase.WAITING_INSTALLER
                keepDownloaded -> UpdatePhase.READY_TO_INSTALL
                else -> UpdatePhase.UPDATE_AVAILABLE
            }
            shouldTriggerAutoDownload = isNewer &&
                allowAutoDownload &&
                !keepDownloaded &&
                hasSha256Source(info.apkAsset)
            state.copy(
                phase = nextPhase,
                latestRelease = info,
                targetVersionName = if (isNewer) info.tagName else null,
                targetVersionCode = if (isNewer) info.targetVersionCode else null,
                pendingTargetVersion = if (isNewer) info.tagName else null,
                readyToInstallVersion = if (keepDownloaded && isNewer) info.tagName else null,
                downloadedApkPath = if (keepDownloaded) state.downloadedApkPath else null,
                errorKind = null,
                errorDetail = null,
            )
        }
        if (shouldTriggerAutoDownload && downloadJob?.isActive != true) {
            startDownloadInternal(
                release = info,
                autoInstallAfterVerify = false,
                requireSha256 = true,
                isBackgroundAuto = true,
            )
        }
    }

    private suspend fun applyNotModified(
        previousEtag: String?,
        allowAutoDownload: Boolean,
    ) {
        val cachedRelease = UpdateCheckStateStore.load(env.updatesCacheDir)
            ?.let { state -> runCatching { GitHubReleaseParser.parseLatestRelease(state.rawJson) }.getOrNull() }
        if (cachedRelease != null) {
            applyReleaseToState(cachedRelease, allowAutoDownload = allowAutoDownload)
            return
        }
        if (previousEtag.isNullOrBlank()) {
            _uiState.update {
                it.copy(phase = UpdatePhase.UP_TO_DATE, errorKind = null, errorDetail = null)
            }
            return
        }
        when (val retry = env.fetchLatestRelease(_uiState.value.repositorySlug, null)) {
            is GitHubReleaseClient.ReleaseFetchResult.Success -> {
                applyReleaseToState(retry.release, allowAutoDownload = allowAutoDownload)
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
            env.updatesCacheDir,
            UpdateCheckState(
                etag = etag,
                savedAtMillis = env.nowEpochMs(),
                rawJson = rawJson,
            ),
        )
    }

    fun downloadAndInstall() {
        val release = _uiState.value.latestRelease ?: return
        startDownloadInternal(
            release = release,
            autoInstallAfterVerify = true,
            requireSha256 = false,
            isBackgroundAuto = false,
        )
    }

    internal fun startDownloadInternal(
        release: GitHubReleaseInfo,
        autoInstallAfterVerify: Boolean,
        requireSha256: Boolean,
        isBackgroundAuto: Boolean,
    ) {
        val activePhase = _uiState.value.phase
        if (downloadJob?.isActive == true ||
            activePhase == UpdatePhase.DOWNLOADING ||
            activePhase == UpdatePhase.VERIFYING_SHA256
        ) {
            return
        }
        downloadJob = scope.launch {
            runDownloadFlow(
                release = release,
                autoInstallAfterVerify = autoInstallAfterVerify,
                requireSha256 = requireSha256,
                isBackgroundAuto = isBackgroundAuto,
            )
        }
    }

    internal suspend fun runDownloadFlow(
        release: GitHubReleaseInfo,
        autoInstallAfterVerify: Boolean,
        requireSha256: Boolean,
        isBackgroundAuto: Boolean,
    ) {
        _uiState.update {
            it.copy(
                phase = UpdatePhase.DOWNLOADING,
                targetVersionName = release.tagName,
                targetVersionCode = release.targetVersionCode,
                pendingTargetVersion = release.tagName,
                readyToInstallVersion = null,
                downloadProgressPercent = 0,
                downloadedBytes = 0L,
                totalBytes = release.apkAsset.sizeBytes.coerceAtLeast(0L),
                downloadSpeedBytesPerSec = 0L,
                downloadedApkPath = null,
                isBackgroundMinimized = isBackgroundAuto,
                errorKind = null,
                errorDetail = null,
            )
        }

        val destFile = File(env.updatesCacheDir, "pureg-update-${release.apkAsset.name.substringAfterLast('/')}")
        when (
            val res = env.downloadAsset(
                asset = release.apkAsset,
                destFile = destFile,
                onProgress = { progress ->
                    _uiState.update {
                        it.copy(
                            downloadProgressPercent = progress.percent.coerceIn(0, 100),
                            downloadedBytes = progress.downloadedBytes.coerceAtLeast(0L),
                            totalBytes = progress.totalBytes.coerceAtLeast(0L),
                            downloadSpeedBytesPerSec = progress.speedBytesPerSec.coerceAtLeast(0L),
                        )
                    }
                },
                onPhaseChange = { nextPhase ->
                    _uiState.update { state ->
                        if (state.phase == UpdatePhase.DOWNLOADING || state.phase == UpdatePhase.VERIFYING_SHA256) {
                            state.copy(phase = nextPhase)
                        } else {
                            state
                        }
                    }
                },
                requireSha256 = requireSha256,
            )
        ) {
            is GitHubReleaseClient.AssetDownloadResult.Failure -> {
                _uiState.update {
                    it.copy(
                        phase = UpdatePhase.ERROR,
                        downloadSpeedBytesPerSec = 0L,
                        errorKind = res.errorKind,
                        errorDetail = res.detail,
                    )
                }
            }

            is GitHubReleaseClient.AssetDownloadResult.Success -> {
                val apkVersionCode = env.readArchiveVersionCode(res.file)
                if (isBackgroundAuto &&
                    apkVersionCode != null &&
                    !ApkSelfInstaller.isPackageVersionCodeStrictlyNewer(apkVersionCode, env.currentVersionCode)
                ) {
                    env.deleteFile(res.file)
                    _uiState.update {
                        it.copy(
                            phase = UpdatePhase.ERROR,
                            downloadedApkPath = null,
                            readyToInstallVersion = null,
                            downloadSpeedBytesPerSec = 0L,
                            errorKind = UpdaterErrorKind.VERSION_NOT_NEWER,
                            errorDetail = "versionCode=$apkVersionCode <= ${env.currentVersionCode}",
                        )
                    }
                    return
                }
                val canInstall = env.canRequestPackageInstalls()
                _uiState.update {
                    it.copy(
                        phase = UpdatePhase.READY_TO_INSTALL,
                        targetVersionName = release.tagName,
                        targetVersionCode = apkVersionCode ?: release.targetVersionCode,
                        pendingTargetVersion = release.tagName,
                        readyToInstallVersion = release.tagName,
                        downloadProgressPercent = 100,
                        downloadSpeedBytesPerSec = 0L,
                        downloadedApkPath = res.file.absolutePath,
                        canRequestPackageInstalls = canInstall,
                        errorKind = null,
                        errorDetail = null,
                    )
                }
                if (autoInstallAfterVerify && canInstall && !isBackgroundAuto) {
                    launchInstallerInternal(res.file)
                }
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        val release = _uiState.value.latestRelease
        if (release != null) {
            val partFile = File(env.updatesCacheDir, "pureg-update-${release.apkAsset.name.substringAfterLast('/')}.part")
            env.deleteFile(partFile)
        }
        _uiState.update { state ->
            val fallbackPhase = when {
                state.latestRelease?.isNewerThanCurrent == true -> UpdatePhase.UPDATE_AVAILABLE
                state.latestRelease != null -> UpdatePhase.UP_TO_DATE
                else -> UpdatePhase.IDLE
            }
            state.copy(
                phase = fallbackPhase,
                downloadProgressPercent = 0,
                downloadedBytes = 0L,
                totalBytes = 0L,
                downloadSpeedBytesPerSec = 0L,
                readyToInstallVersion = null,
                errorKind = null,
                errorDetail = null,
            )
        }
    }

    fun installDownloadedApk() {
        val path = _uiState.value.downloadedApkPath ?: return
        val file = File(path)
        scope.launch {
            installDownloadedApkInternal(file)
        }
    }

    internal suspend fun installDownloadedApkInternal(file: File) {
        val canInstall = env.canRequestPackageInstalls()
        _uiState.update { it.copy(canRequestPackageInstalls = canInstall) }
        if (!canInstall) {
            openUnknownSourcesPermission()
            return
        }
        launchInstallerInternal(file)
    }

    fun openUnknownSourcesPermission() {
        scope.launch {
            val opened = withContext(mainDispatcher) {
                env.openUnknownSourcesSettings()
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

    internal suspend fun launchInstallerInternal(apkFile: File) {
        val stateSnapshot = _uiState.value
        val validPackage = env.verifyApkPackageMatches(apkFile)
        if (!validPackage) {
            env.deleteFile(apkFile)
            env.historyStore.clearPendingInstall()
            _uiState.update {
                it.copy(
                    phase = UpdatePhase.ERROR,
                    downloadedApkPath = null,
                    readyToInstallVersion = null,
                    errorKind = UpdaterErrorKind.INSTALLER_ERROR,
                    errorDetail = null,
                )
            }
            return
        }

        val targetName = stateSnapshot.targetVersionName
            ?: stateSnapshot.latestRelease?.tagName
            ?: ""
        val targetCode = stateSnapshot.targetVersionCode
            ?: env.readArchiveVersionCode(apkFile)
            ?: 0

        env.historyStore.recordInstallStarted(
            fromVersionName = env.currentVersionName,
            fromVersionCode = env.currentVersionCode,
            toVersionName = targetName,
            toVersionCode = targetCode,
            nowEpochMs = env.nowEpochMs(),
        )

        val launched = env.launchApkInstaller(apkFile)
        if (launched) {
            _uiState.update {
                it.copy(
                    phase = UpdatePhase.WAITING_INSTALLER,
                    targetVersionName = targetName.ifEmpty { it.targetVersionName },
                    targetVersionCode = targetCode.takeIf { c -> c > 0 } ?: it.targetVersionCode,
                    readyToInstallVersion = targetName.ifEmpty { it.readyToInstallVersion },
                    canRequestPackageInstalls = env.canRequestPackageInstalls(),
                    errorKind = null,
                    errorDetail = null,
                )
            }
        } else {
            env.historyStore.clearPendingInstall()
            val canInstall = env.canRequestPackageInstalls()
            _uiState.update {
                it.copy(
                    phase = UpdatePhase.ERROR,
                    canRequestPackageInstalls = canInstall,
                    errorKind = UpdaterErrorKind.INSTALLER_ERROR,
                    errorDetail = null,
                )
            }
        }
    }

    private fun hasSha256Source(asset: GitHubReleaseAsset): Boolean =
        !asset.expectedSha256.isNullOrBlank() || !asset.checksumUrl.isNullOrBlank()

    companion object {
        private fun createAndroidEnvironment(appContext: Context): GitHubUpdaterEnvironment {
            val client = GitHubReleaseClient()
            val cacheDir = File(appContext.cacheDir, "updates")
            val historyStore = UpdateHistoryStore(appContext)
            return object : GitHubUpdaterEnvironment {
                override val currentVersionName: String = BuildConfig.VERSION_NAME
                override val currentVersionCode: Int = BuildConfig.VERSION_CODE
                override val repositorySlug: String = BuildConfig.GITHUB_UPDATE_REPO
                override val updatesCacheDir: File = cacheDir
                override val historyStore: UpdateHistoryStore = historyStore
                override val installResults: Flow<InstallStatusOutcome> = ApkInstallResultBus.events

                override fun nowEpochMs(): Long = System.currentTimeMillis()
                override fun canRequestPackageInstalls(): Boolean = ApkSelfInstaller.canRequestPackageInstalls(appContext)
                override fun readArchiveVersionCode(apkFile: File): Int? =
                    ApkSelfInstaller.readArchiveVersionCode(appContext, apkFile)

                override suspend fun fetchLatestRelease(
                    repoSlug: String,
                    previousEtag: String?,
                ): GitHubReleaseClient.ReleaseFetchResult = client.fetchLatestRelease(repoSlug, previousEtag)

                override suspend fun downloadAsset(
                    asset: GitHubReleaseAsset,
                    destFile: File,
                    onProgress: (GitHubReleaseClient.DownloadProgress) -> Unit,
                    onPhaseChange: (UpdatePhase) -> Unit,
                    requireSha256: Boolean,
                ): GitHubReleaseClient.AssetDownloadResult = client.downloadAsset(
                    asset = asset,
                    destFile = destFile,
                    onProgress = {},
                    onDownloadProgress = onProgress,
                    onPhaseChange = onPhaseChange,
                    requireSha256 = requireSha256,
                )

                override fun verifyApkPackageMatches(apkFile: File): Boolean =
                    ApkSelfInstaller.verifyApkPackageMatches(appContext, apkFile)

                override suspend fun launchApkInstaller(apkFile: File): Boolean =
                    ApkSelfInstaller.launchApkInstaller(appContext, apkFile)

                override suspend fun openUnknownSourcesSettings(): Boolean =
                    ApkSelfInstaller.openUnknownSourcesSettings(appContext)

                override fun fileExists(path: String?): Boolean =
                    !path.isNullOrBlank() && File(path).isFile

                override fun deleteFile(file: File) {
                    runCatching { file.delete() }
                }

                override fun cleanupStaleCache(updatesDir: File) {
                    runCatching {
                        updatesDir.listFiles()?.forEach { file ->
                            if (file.isFile && (file.name.endsWith(".apk") || file.name.endsWith(".part"))) {
                                file.delete()
                            }
                        }
                    }
                }
            }
        }
    }
}
