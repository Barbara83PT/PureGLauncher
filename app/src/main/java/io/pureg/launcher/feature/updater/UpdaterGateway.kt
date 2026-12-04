package io.pureg.launcher.feature.updater

import android.app.Application
import kotlinx.coroutines.flow.StateFlow

/**
 * Estado leve de notificação discreta de atualização disponível no arranque.
 * Estritamente ativo apenas no flavor `github`.
 */
data class StartupUpdateNotice(
    val isUpdateAvailable: Boolean = false,
    val availableVersionTag: String? = null,
)

/**
 * Porta de isolamento entre flavors (`github` vs `playStore`) para o verificador automático
 * de atualizações no arranque. No flavor `playStore` é no-op completo (zero pedidos de rede
 * ou referências ao GitHub Updater).
 */
interface UpdaterGateway {
    val startupNotice: StateFlow<StartupUpdateNotice>

    /**
     * Executa uma única verificação silenciosa por sessão se [autoCheckEnabled] for verdadeiro.
     * Falhas de rede são silenciadas sem bloquear o arranque.
     */
    fun checkForUpdatesOnStartupOnce(autoCheckEnabled: Boolean)

    /** Devolve o controlador completo apenas no flavor `github` (sempre `null` em `playStore`). */
    fun controllerOrNull(): Any? = null
}
