package io.pureg.launcher.feature.updater

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.StateFlow

/**
 * Estado leve de notificação discreta de atualização disponível no arranque.
 * Estritamente ativo apenas no flavor `github`.
 */
@Immutable
data class StartupUpdateNotice(
    val isUpdateAvailable: Boolean = false,
    val availableVersionTag: String? = null,
)

/**
 * Estado neutro de interface para o botão de verificação de atualizações nas Definições.
 */
@Immutable
data class UpdaterUiNotice(
    val isUpdateAvailable: Boolean = false,
    val isChecking: Boolean = false,
    val availableVersionTag: String? = null,
)

/**
 * Porta para o verificador automático de atualizações GitHub e respetivo diálogo.
 */
interface UpdaterGateway {
    val isSupported: Boolean
    val startupNotice: StateFlow<StartupUpdateNotice>
    val uiNotice: StateFlow<UpdaterUiNotice>

    /**
     * Executa uma única verificação silenciosa por sessão se [autoCheckEnabled] for verdadeiro.
     * Falhas de rede são silenciadas sem bloquear o arranque.
     */
    fun checkForUpdatesOnStartupOnce(autoCheckEnabled: Boolean)

    /** Atualiza estado de permissões/capacidades quando o painel de Definições é aberto. */
    fun onSettingsPanelOpened(autoCheckEnabled: Boolean) = Unit

    /** Ação rápida do botão inline de atualização (verifica ou inicia download/instalação). */
    fun triggerPrimaryUpdateAction() = Unit

    /** Diálogo de gestão do atualizador GitHub. */
    @Composable
    fun UpdaterDialog(onDismiss: () -> Unit) = Unit

    /** Regista o consumidor de confirmação de instalação na Activity em primeiro plano. */
    @Composable
    fun BindInstallConfirmHandler() = Unit

    /** Devolve o controlador completo do atualizador GitHub. */
    fun controllerOrNull(): Any? = null
}
