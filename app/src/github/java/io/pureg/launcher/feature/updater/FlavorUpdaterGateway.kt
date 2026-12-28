package io.pureg.launcher.feature.updater

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import io.pureg.launcher.ui.components.GitHubUpdaterDialog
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
            StartupUpdateNotice(
                isUpdateAvailable = state.phase == UpdatePhase.UPDATE_AVAILABLE && state.latestRelease != null,
                availableVersionTag = state.latestRelease?.tagName?.takeIf {
                    state.phase == UpdatePhase.UPDATE_AVAILABLE
                },
            )
        }
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = StartupUpdateNotice(),
        )

    override val uiNotice: StateFlow<UpdaterUiNotice> = controller.uiState
        .map { state ->
            UpdaterUiNotice(
                isUpdateAvailable = state.phase == UpdatePhase.UPDATE_AVAILABLE,
                isChecking = state.phase == UpdatePhase.CHECKING,
                availableVersionTag = state.latestRelease?.tagName?.takeIf {
                    state.phase == UpdatePhase.UPDATE_AVAILABLE
                },
            )
        }
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = UpdaterUiNotice(),
        )

    override fun checkForUpdatesOnStartupOnce(autoCheckEnabled: Boolean) {
        if (!autoCheckEnabled) return
        if (!startupCheckTriggered.compareAndSet(false, true)) return
        scope.launch {
            runCatching {
                val lastCheckMillis = preferencesRepository.preferences.first().lastAutoUpdateCheckMillis
                val nowMillis = System.currentTimeMillis()
                if (!UpdateCheckThrottle.shouldRunCheck(
                        lastCheckMillis = lastCheckMillis,
                        nowMillis = nowMillis,
                        intervalMillis = UpdateCheckThrottle.AUTO_CHECK_INTERVAL_MILLIS,
                    )
                ) {
                    return@launch
                }
                // Sucesso ou 304 contam como verificação concluída; falhas de rede
                // deixam o timestamp intacto para tentar na sessão seguinte.
                val result = controller.runStartupCheck()
                if (result is GitHubReleaseClient.ReleaseFetchResult.Success ||
                    result is GitHubReleaseClient.ReleaseFetchResult.NotModified
                ) {
                    preferencesRepository.setLastAutoUpdateCheckMillis(nowMillis)
                }
            }
        }
    }

    override fun onSettingsPanelOpened(autoCheckEnabled: Boolean) {
        controller.refreshCapabilities()
        if (!autoCheckEnabled || controller.uiState.value.phase != UpdatePhase.IDLE) return
        scope.launch {
            runCatching {
                val lastCheckMillis = preferencesRepository.preferences.first().lastAutoUpdateCheckMillis
                val nowMillis = System.currentTimeMillis()
                if (!UpdateCheckThrottle.shouldRunCheck(
                        lastCheckMillis = lastCheckMillis,
                        nowMillis = nowMillis,
                        intervalMillis = UpdateCheckThrottle.AUTO_CHECK_INTERVAL_MILLIS,
                    )
                ) {
                    return@launch
                }
                val result = controller.runStartupCheck()
                if (result is GitHubReleaseClient.ReleaseFetchResult.Success ||
                    result is GitHubReleaseClient.ReleaseFetchResult.NotModified
                ) {
                    preferencesRepository.setLastAutoUpdateCheckMillis(nowMillis)
                }
            }
        }
    }

    override fun triggerPrimaryUpdateAction() {
        if (controller.uiState.value.phase == UpdatePhase.UPDATE_AVAILABLE) {
            controller.downloadAndInstall()
        } else {
            controller.checkForUpdates()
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

    override fun controllerOrNull(): Any = controller
}

fun createFlavorUpdaterGateway(
    application: Application,
    preferencesRepository: LauncherPreferencesRepository,
): UpdaterGateway = FlavorUpdaterGateway(
    application = application,
    preferencesRepository = preferencesRepository,
)
