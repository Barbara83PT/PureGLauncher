package io.pureg.launcher.feature.updater

import android.app.Application
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Implementação inativa para o flavor `playStore`: não executa qualquer código nem pedido
 * de rede do atualizador GitHub.
 */
class FlavorUpdaterGateway(@Suppress("UNUSED_PARAMETER") application: Application) : UpdaterGateway {
    private val emptyNotice = MutableStateFlow(StartupUpdateNotice())
    private val emptyUiNotice = MutableStateFlow(UpdaterUiNotice())

    override val isSupported: Boolean = false
    override val startupNotice: StateFlow<StartupUpdateNotice> = emptyNotice.asStateFlow()
    override val uiNotice: StateFlow<UpdaterUiNotice> = emptyUiNotice.asStateFlow()

    override fun checkForUpdatesOnStartupOnce(autoCheckEnabled: Boolean) = Unit
}

fun createFlavorUpdaterGateway(application: Application): UpdaterGateway =
    FlavorUpdaterGateway(application)
