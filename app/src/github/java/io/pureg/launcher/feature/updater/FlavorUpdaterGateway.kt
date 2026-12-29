package io.pureg.launcher.feature.updater

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.focus.FocusRequester
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import io.pureg.launcher.ui.components.GitHubUpdaterDialog
import io.pureg.launcher.ui.components.GitHubUpdaterInlinePane
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Implementação exclusiva do flavor `github`: mantém uma instância única de [GitHubUpdaterController]
 * e executa a verificação silenciosa no arranque no máximo uma vez por janela de
 * [UpdateCheckThrottle.AUTO_CHECK_INTERVAL_MILLIS] (persistida entre sessões) quando
 * ativada nas Definições. Ações manuais nunca passam pelo throttle.
 */
class FlavorUpdaterGateway(
    application: Application,
    private val preferencesRepository: LauncherPreferencesRepository,
) : UpdaterGateway {
    val controller: GitHubUpdaterController = GitHubUpdaterController(application.applicationContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val startupCheckTriggered = AtomicBoolean(false)

    override val isSupported: Boolean = true

    override val startupNotice: StateFlow<StartupUpdateNotice> = controller.uiState
        .map { state ->
            val updateVisible = (
                state.phase == UpdatePhase.UPDATE_AVAILABLE ||
                    state.phase == UpdatePhase.READY_TO_INSTALL
                ) && state.latestRelease != null
            StartupUpdateNotice(
                isUpdateAvailable = updateVisible,
                availableVersionTag = state.latestRelease?.tagName?.takeIf { updateVisible },
                targetVersionName = state.targetVersionName,
                targetVersionCode = state.targetVersionCode,
                pendingTargetVersion = state.pendingTargetVersion,
                readyToInstallVersion = state.readyToInstallVersion,
                lastUpdatedFromVersion = state.lastUpdatedFromVersion,
                lastUpdatedToVersion = state.lastUpdatedToVersion,
                lastUpdatedAtEpochMs = state.lastUpdatedAtEpochMs,
                showPostUpdateConfirmation = state.showPostUpdateConfirmation,
            )
        }
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = StartupUpdateNotice(),
        )

    override val uiNotice: StateFlow<UpdaterUiNotice> = controller.uiState
        .map { state ->
            val hasUpdate = state.phase == UpdatePhase.UPDATE_AVAILABLE ||
                state.phase == UpdatePhase.READY_TO_INSTALL ||
                state.phase == UpdatePhase.DOWNLOADING ||
                state.phase == UpdatePhase.VERIFYING_SHA256 ||
                state.phase == UpdatePhase.WAITING_INSTALLER
            UpdaterUiNotice(
                isUpdateAvailable = hasUpdate,
                isChecking = state.phase == UpdatePhase.CHECKING,
                isDownloading = state.phase == UpdatePhase.DOWNLOADING,
                isVerifying = state.phase == UpdatePhase.VERIFYING_SHA256,
                isReadyToInstall = state.phase == UpdatePhase.READY_TO_INSTALL,
                isWaitingInstaller = state.phase == UpdatePhase.WAITING_INSTALLER,
                isBackgroundMinimized = state.isBackgroundMinimized,
                hasError = state.phase == UpdatePhase.ERROR,
                downloadProgressPercent = state.downloadProgressPercent,
                availableVersionTag = (state.targetVersionName ?: state.latestRelease?.tagName)?.takeIf { hasUpdate },
                targetVersionName = state.targetVersionName,
                targetVersionCode = state.targetVersionCode,
                pendingTargetVersion = state.pendingTargetVersion,
                readyToInstallVersion = state.readyToInstallVersion,
                lastUpdatedFromVersion = state.lastUpdatedFromVersion,
                lastUpdatedToVersion = state.lastUpdatedToVersion,
                lastUpdatedAtEpochMs = state.lastUpdatedAtEpochMs,
                showPostUpdateConfirmation = state.showPostUpdateConfirmation,
            )
        }
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = UpdaterUiNotice(),
        )

    override fun checkForUpdatesOnStartupOnce(autoCheckEnabled: Boolean) {
        checkForUpdatesOnStartupOnce(
            autoCheckEnabled = autoCheckEnabled,
            autoDownloadEnabled = false,
        )
    }

    override fun checkForUpdatesOnStartupOnce(
        autoCheckEnabled: Boolean,
        autoDownloadEnabled: Boolean,
    ) {
        controller.setAutoDownloadEnabled(autoDownloadEnabled)
        if (!autoCheckEnabled) return
        if (!startupCheckTriggered.compareAndSet(false, true)) return
        scope.launch {
            runCatching {
                val prefs = preferencesRepository.preferences.first()
                controller.setAutoDownloadEnabled(prefs.autoDownloadUpdates)
                val lastCheckMillis = prefs.lastAutoUpdateCheckMillis
                val nowMillis = System.currentTimeMillis()
                if (!UpdateCheckThrottle.shouldRunCheck(
                        lastCheckMillis = lastCheckMillis,
                        nowMillis = nowMillis,
                        intervalMillis = UpdateCheckThrottle.AUTO_CHECK_INTERVAL_MILLIS,
                    )
                ) {
                    return@launch
                }
                val result = controller.runStartupCheck(autoDownloadEnabled = prefs.autoDownloadUpdates)
                if (result is GitHubReleaseClient.ReleaseFetchResult.Success ||
                    result is GitHubReleaseClient.ReleaseFetchResult.NotModified
                ) {
                    preferencesRepository.setLastAutoUpdateCheckMillis(nowMillis)
                }
            }
        }
    }

    override fun onSettingsPanelOpened(autoCheckEnabled: Boolean) {
        onSettingsPanelOpened(
            autoCheckEnabled = autoCheckEnabled,
            autoDownloadEnabled = false,
        )
    }

    override fun onSettingsPanelOpened(
        autoCheckEnabled: Boolean,
        autoDownloadEnabled: Boolean,
    ) {
        controller.refreshCapabilities()
        controller.setAutoDownloadEnabled(autoDownloadEnabled)
        if (!autoCheckEnabled || controller.uiState.value.phase != UpdatePhase.IDLE) return
        scope.launch {
            runCatching {
                val prefs = preferencesRepository.preferences.first()
                controller.setAutoDownloadEnabled(prefs.autoDownloadUpdates)
                val lastCheckMillis = prefs.lastAutoUpdateCheckMillis
                val nowMillis = System.currentTimeMillis()
                if (!UpdateCheckThrottle.shouldRunCheck(
                        lastCheckMillis = lastCheckMillis,
                        nowMillis = nowMillis,
                        intervalMillis = UpdateCheckThrottle.AUTO_CHECK_INTERVAL_MILLIS,
                    )
                ) {
                    return@launch
                }
                val result = controller.runStartupCheck(autoDownloadEnabled = prefs.autoDownloadUpdates)
                if (result is GitHubReleaseClient.ReleaseFetchResult.Success ||
                    result is GitHubReleaseClient.ReleaseFetchResult.NotModified
                ) {
                    preferencesRepository.setLastAutoUpdateCheckMillis(nowMillis)
                }
            }
        }
    }

    override fun onAutoDownloadPreferenceChanged(enabled: Boolean) {
        controller.setAutoDownloadEnabled(enabled)
    }

    override fun prepareForImmediateOpen(autoStartIfAvailable: Boolean) {
        controller.prepareForOpen(
            autoStartIfAvailable = autoStartIfAvailable,
            launchIfReady = autoStartIfAvailable,
        )
    }

    override fun acknowledgePostUpdateConfirmation() {
        controller.acknowledgePostUpdateConfirmation()
    }

    override fun triggerPrimaryUpdateAction() {
        when (controller.uiState.value.phase) {
            UpdatePhase.UPDATE_AVAILABLE -> controller.downloadAndInstall()
            UpdatePhase.READY_TO_INSTALL, UpdatePhase.WAITING_INSTALLER -> controller.installDownloadedApk()
            else -> controller.checkForUpdates()
        }
    }

    @Composable
    override fun BindInstallConfirmHandler() {
        val context = androidx.compose.ui.platform.LocalContext.current
        val pendingConfirmIntent by ApkConfirmIntentBus.pendingIntent.collectAsState()
        androidx.compose.runtime.DisposableEffect(Unit) {
            ApkConfirmIntentBus.registerForegroundHandler()
            onDispose {
                ApkConfirmIntentBus.unregisterForegroundHandler()
            }
        }
        androidx.compose.runtime.LaunchedEffect(pendingConfirmIntent) {
            val intentToLaunch = pendingConfirmIntent ?: return@LaunchedEffect
            ApkConfirmIntentBus.consume(intentToLaunch)
            runCatching { context.startActivity(intentToLaunch) }
        }
    }

    @Composable
    override fun UpdaterDialog(onDismiss: () -> Unit) {
        GitHubUpdaterDialog(
            controller = controller,
            onDismiss = onDismiss,
        )
    }

    @Composable
    override fun InlineUpdaterPane(
        activeCategoryRequester: FocusRequester,
        firstItemFocusRequester: FocusRequester,
        onFirstItemPlaced: () -> Unit,
        onClose: () -> Unit,
    ) {
        GitHubUpdaterInlinePane(
            controller = controller,
            activeCategoryRequester = activeCategoryRequester,
            firstItemFocusRequester = firstItemFocusRequester,
            onFirstItemPlaced = onFirstItemPlaced,
            onClose = onClose,
        )
    }

    override fun controllerOrNull(): Any = controller
}

fun createFlavorUpdaterGateway(
    application: Application,
    preferencesRepository: LauncherPreferencesRepository,
): UpdaterGateway = FlavorUpdaterGateway(
    application = application,
    preferencesRepository = preferencesRepository,
)
