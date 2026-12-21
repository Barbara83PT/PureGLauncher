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
 * Controla a configuração local do token GitHub, validação automática de acesso ao repositório,
 * procura de releases e autoinstalação do APK `debloat`.
 */
class GitHubUpdaterController(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val vault = GitHubTokenVault(appContext)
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
            hasSavedToken = false,
            maskedToken = "",
            canRequestPackageInstalls = false,
        ),
    )
    val uiState: StateFlow<GitHubUpdaterUiState> = _uiState.asStateFlow()

    private val bridgeServer = LocalTokenBridgeServer(
        scope = scope,
        onTokenReceived = { token ->
            saveTokenAndVerifyInternal(token, receivedFromPhone = true)
        },
        onBridgeStopped = {
            _uiState.update { state ->
                state.copy(
                    bridgeState = state.bridgeState.copy(
                        isRunning = false,
                        accessUrls = emptyList(),
                        pinCode = "",
                    ),
                )
            }
        },
    )

    init {
        scope.launch {
            val initialRepo = vault.loadRepoSlug(BuildConfig.GITHUB_UPDATE_REPO)
            val initialToken = vault.loadToken()
            val canInstall = ApkSelfInstaller.canRequestPackageInstalls(appContext)
            _uiState.update {
                it.copy(
                    repositorySlug = initialRepo,
                    hasSavedToken = initialToken != null,
                    maskedToken = GitHubTokenVault.maskToken(initialToken),
                    canRequestPackageInstalls = canInstall,
                )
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
        _uiState.update {
            it.copy(
                canRequestPackageInstalls = ApkSelfInstaller.canRequestPackageInstalls(appContext),
            )
        }
    }

    fun saveToken(rawToken: String) {
        scope.launch {
            saveTokenAndVerifyInternal(rawToken, receivedFromPhone = false)
        }
    }

    fun clearToken() {
        scope.launch {
            vault.clearToken()
            _uiState.update {
                it.copy(
                    hasSavedToken = false,
                    maskedToken = "",
                    tokenVerified = false,
                    phase = UpdatePhase.IDLE,
                    errorKind = null,
                    errorDetail = null,
                    bridgeState = it.bridgeState.copy(receivedFromPhone = false),
                )
            }
        }
    }

    fun saveRepositorySlug(rawSlug: String) {
        val normalized = GitHubVersionComparator.normalizeRepoSlug(rawSlug)
        if (!GitHubVersionComparator.isValidRepoSlug(normalized)) {
            _uiState.update {
                it.copy(
                    phase = UpdatePhase.ERROR,
                    errorKind = UpdaterErrorKind.INVALID_REPO,
                    errorDetail = null,
                )
            }
            return
        }
        checkJob?.cancel()
        downloadJob?.cancel()
        checkJob = scope.launch {
            vault.saveRepoSlug(normalized)
            UpdateCheckStateStore.clear(updatesCacheDir)
            _uiState.update {
                it.copy(
                    repositorySlug = normalized,
                    tokenVerified = false,
                    latestRelease = null,
                    downloadedApkPath = null,
                    downloadProgressPercent = 0,
                    errorKind = null,
                    errorDetail = null,
                    phase = UpdatePhase.IDLE,
                )
            }
            checkForUpdatesInternal()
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
        tokenOverride: String? = null,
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

        val effectiveToken = tokenOverride ?: vault.loadToken()
        val result = client.fetchLatestRelease(repo, effectiveToken, previousEtag)
        when (result) {
            is GitHubReleaseClient.ReleaseFetchResult.Failure ->
                applyCheckFailure(result, effectiveToken)
            is GitHubReleaseClient.ReleaseFetchResult.Success -> {
                applyReleaseToState(result.release, effectiveToken)
                persistCheckState(result.etag, result.rawJson)
            }
            is GitHubReleaseClient.ReleaseFetchResult.NotModified ->
                applyNotModified(effectiveToken, previousEtag)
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
        effectiveToken: String?,
    ) {
        val verifiedState = if (
            result.errorKind == UpdaterErrorKind.MISSING_TOKEN_OR_UNAUTHORIZED ||
            result.errorKind == UpdaterErrorKind.REPO_ACCESS_DENIED
        ) {
            false
        } else {
            _uiState.value.tokenVerified
        }
        _uiState.update {
            it.copy(
                phase = UpdatePhase.ERROR,
                errorKind = result.errorKind,
                errorDetail = result.detail,
                tokenVerified = verifiedState,
            )
        }
    }

    private fun applyReleaseToState(
        release: GitHubReleaseInfo,
        effectiveToken: String?,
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
                tokenVerified = !effectiveToken.isNullOrBlank(),
                errorKind = null,
                errorDetail = null,
            )
        }
    }

    private suspend fun applyNotModified(
        effectiveToken: String?,
        previousEtag: String?,
    ) {
        val cachedRelease = UpdateCheckStateStore.load(updatesCacheDir)
            ?.let { state -> runCatching { GitHubReleaseParser.parseLatestRelease(state.rawJson) }.getOrNull() }
        if (cachedRelease != null) {
            applyReleaseToState(cachedRelease, effectiveToken)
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
        when (val retry = client.fetchLatestRelease(_uiState.value.repositorySlug, effectiveToken, null)) {
            is GitHubReleaseClient.ReleaseFetchResult.Success -> {
                applyReleaseToState(retry.release, effectiveToken)
                persistCheckState(retry.etag, retry.rawJson)
            }
            is GitHubReleaseClient.ReleaseFetchResult.Failure ->
                applyCheckFailure(retry, effectiveToken)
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
                    token = vault.loadToken(),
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

    fun startPhoneTokenBridge(copy: LocalTokenBridgeServer.BridgeUiCopy) {
        scope.launch {
            val info = bridgeServer.start(copy)
            if (info != null) {
                _uiState.update {
                    it.copy(
                        bridgeState = LocalTokenBridgeState(
                            isRunning = true,
                            accessUrls = info.accessUrls,
                            pinCode = info.pinCode,
                            receivedFromPhone = false,
                        ),
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        phase = UpdatePhase.ERROR,
                        errorKind = UpdaterErrorKind.NETWORK_OR_IO,
                        errorDetail = "BridgeStartFailed",
                    )
                }
            }
        }
    }

    fun stopPhoneTokenBridge() {
        bridgeServer.stop()
        _uiState.update { state ->
            state.copy(
                bridgeState = state.bridgeState.copy(
                    isRunning = false,
                    accessUrls = emptyList(),
                    pinCode = "",
                ),
            )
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

    private suspend fun saveTokenAndVerifyInternal(
        rawToken: String,
        receivedFromPhone: Boolean,
    ): LocalTokenBridgeServer.SubmitResult {
        val sanitized = GitHubTokenVault.sanitizeToken(rawToken)
        if (sanitized.isEmpty()) {
            vault.clearToken()
            _uiState.update {
                it.copy(
                    hasSavedToken = false,
                    maskedToken = "",
                    tokenVerified = false,
                    errorKind = UpdaterErrorKind.MISSING_TOKEN_OR_UNAUTHORIZED,
                    errorDetail = null,
                    phase = UpdatePhase.ERROR,
                    bridgeState = it.bridgeState.copy(receivedFromPhone = false),
                )
            }
            return LocalTokenBridgeServer.SubmitResult(accepted = false, detail = "EmptyToken")
        }

        // Valida primeiro junto à API GitHub usando o token candidato antes de confirmar sucesso na UI
        return when (val fetchRes = checkForUpdatesInternal(tokenOverride = sanitized)) {
            is GitHubReleaseClient.ReleaseFetchResult.Failure -> {
                if (
                    fetchRes.errorKind == UpdaterErrorKind.MISSING_TOKEN_OR_UNAUTHORIZED ||
                    fetchRes.errorKind == UpdaterErrorKind.REPO_ACCESS_DENIED
                ) {
                    _uiState.update { state ->
                        state.copy(
                            bridgeState = state.bridgeState.copy(receivedFromPhone = false),
                        )
                    }
                    LocalTokenBridgeServer.SubmitResult(
                        accepted = false,
                        detail = fetchRes.detail ?: fetchRes.errorKind.name,
                    )
                } else {
                    persistValidatedToken(
                        sanitized = sanitized,
                        receivedFromPhone = receivedFromPhone,
                        tokenVerified = false,
                        successDetail = fetchRes.detail,
                    )
                }
            }
            is GitHubReleaseClient.ReleaseFetchResult.Success -> {
                persistValidatedToken(
                    sanitized = sanitized,
                    receivedFromPhone = receivedFromPhone,
                    tokenVerified = true,
                    successDetail = fetchRes.release.tagName,
                )
            }
            is GitHubReleaseClient.ReleaseFetchResult.NotModified -> {
                // 304: o pedido condicional autenticou com o token candidato — token válido.
                persistValidatedToken(
                    sanitized = sanitized,
                    receivedFromPhone = receivedFromPhone,
                    tokenVerified = true,
                    successDetail = null,
                )
            }
        }
    }

    private fun persistValidatedToken(
        sanitized: String,
        receivedFromPhone: Boolean,
        tokenVerified: Boolean,
        successDetail: String?,
    ): LocalTokenBridgeServer.SubmitResult {
        return when (val saveRes = vault.saveToken(sanitized)) {
            is GitHubTokenVault.SaveResult.Failure -> {
                _uiState.update {
                    it.copy(
                        hasSavedToken = false,
                        maskedToken = "",
                        tokenVerified = false,
                        phase = UpdatePhase.ERROR,
                        errorKind = UpdaterErrorKind.TOKEN_SAVE_FAILED,
                        errorDetail = saveRes.detail,
                        bridgeState = it.bridgeState.copy(receivedFromPhone = false),
                    )
                }
                LocalTokenBridgeServer.SubmitResult(accepted = false, detail = saveRes.detail)
            }
            GitHubTokenVault.SaveResult.Success -> {
                val loaded = vault.loadToken()
                _uiState.update {
                    it.copy(
                        hasSavedToken = loaded != null,
                        maskedToken = GitHubTokenVault.maskToken(loaded),
                        tokenVerified = tokenVerified && loaded != null,
                        bridgeState = it.bridgeState.copy(
                            receivedFromPhone = receivedFromPhone && loaded != null,
                        ),
                    )
                }
                LocalTokenBridgeServer.SubmitResult(
                    accepted = true,
                    detail = successDetail,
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
