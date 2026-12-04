package io.pureg.launcher.feature.updater

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Implementação exclusiva do flavor `github`: mantém uma instância única de [GitHubUpdaterController]
 * e executa a verificação silenciosa no arranque uma vez por sessão quando ativada nas Definições.
 */
class FlavorUpdaterGateway(application: Application) : UpdaterGateway {
    val controller: GitHubUpdaterController = GitHubUpdaterController(application.applicationContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val startupCheckTriggered = AtomicBoolean(false)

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

    override fun checkForUpdatesOnStartupOnce(autoCheckEnabled: Boolean) {
        if (!autoCheckEnabled) return
        if (!startupCheckTriggered.compareAndSet(false, true)) return
        runCatching {
            controller.checkForUpdates()
        }
    }

    override fun controllerOrNull(): Any = controller
}

fun createFlavorUpdaterGateway(application: Application): UpdaterGateway =
    FlavorUpdaterGateway(application)
