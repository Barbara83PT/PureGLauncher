package io.pureg.launcher.feature.updater

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.focus.FocusRequester
import io.pureg.launcher.ui.navigation.SettingsSection
import kotlinx.coroutines.flow.StateFlow

/**
 * Política de estabilidade do subpainel inline de Atualizações (Definições → Avançado & Sobre):
 * - A seleção automática por foco D-Pad da barra lateral nunca muda a categoria enquanto o
 *   subpainel está aberto (evita fecho involuntário por `autoSelectOnFocus`);
 * - Só uma navegação explícita do utilizador para outra categoria fecha o subpainel;
 * - `BACK`/Voltar explícito é a única via normal de fecho (além do fecho explícito da ação).
 */
internal object UpdaterInlinePanePolicy {
    const val BACK_CHIP_GRACE_MS: Long = 300L

    fun shouldAcceptAutoCategorySelection(isInlinePaneOpen: Boolean): Boolean = !isInlinePaneOpen

    fun shouldCloseOnExplicitNavigation(
        isInlinePaneOpen: Boolean,
        targetSection: SettingsSection,
    ): Boolean = isInlinePaneOpen && targetSection != SettingsSection.ADVANCED_ABOUT

    fun shouldIgnoreImmediateBackChipDismiss(
        elapsedSinceOpenMs: Long,
        graceMs: Long = BACK_CHIP_GRACE_MS,
    ): Boolean = elapsedSinceOpenMs in 0L until graceMs
}

/**
 * Regras puras para formatar resumos de versão do atualizador sem redundância
 * (ex.: nunca exibir «Atualizado de 1.0.0.30 para 1.0.0.30» quando origem == destino).
 */
internal object UpdaterVersionSummaryPolicy {
    fun normalizeVersion(raw: String?): String =
        raw.orEmpty().trim().removePrefix("v").removePrefix("V")

    fun isDistinctVersionTransition(fromVersion: String?, toVersion: String?): Boolean {
        val fromNorm = normalizeVersion(fromVersion)
        val toNorm = normalizeVersion(toVersion)
        return fromNorm.isNotEmpty() && toNorm.isNotEmpty() && !fromNorm.equals(toNorm, ignoreCase = true)
    }
}

/**
 * Estado leve de notificação discreta de atualização disponível no arranque.
 * Estritamente ativo apenas no flavor `github`.
 */
@Immutable
data class StartupUpdateNotice(
    val isUpdateAvailable: Boolean = false,
    val availableVersionTag: String? = null,
    val targetVersionName: String? = null,
    val targetVersionCode: Int? = null,
    val pendingTargetVersion: String? = null,
    val readyToInstallVersion: String? = null,
    val lastUpdatedFromVersion: String? = null,
    val lastUpdatedToVersion: String? = null,
    val lastUpdatedAtEpochMs: Long = 0L,
    val showPostUpdateConfirmation: Boolean = false,
)

/**
 * Estado neutro de interface para o botão de verificação de atualizações nas Definições.
 */
@Immutable
data class UpdaterUiNotice(
    val isUpdateAvailable: Boolean = false,
    val isChecking: Boolean = false,
    val isDownloading: Boolean = false,
    val isVerifying: Boolean = false,
    val isReadyToInstall: Boolean = false,
    val isWaitingInstaller: Boolean = false,
    val isBackgroundMinimized: Boolean = false,
    val hasError: Boolean = false,
    val downloadProgressPercent: Int = 0,
    val availableVersionTag: String? = null,
    val targetVersionName: String? = null,
    val targetVersionCode: Int? = null,
    val pendingTargetVersion: String? = null,
    val readyToInstallVersion: String? = null,
    val lastUpdatedFromVersion: String? = null,
    val lastUpdatedToVersion: String? = null,
    val lastUpdatedAtEpochMs: Long = 0L,
    val showPostUpdateConfirmation: Boolean = false,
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

    /**
     * Variante com preferência de auto-transferência/validação SHA-256 em segundo plano.
     */
    fun checkForUpdatesOnStartupOnce(
        autoCheckEnabled: Boolean,
        autoDownloadEnabled: Boolean,
    ) = checkForUpdatesOnStartupOnce(autoCheckEnabled)

    /** Atualiza estado de permissões/capacidades quando o painel de Definições é aberto. */
    fun onSettingsPanelOpened(autoCheckEnabled: Boolean) = Unit

    /** Atualiza estado de permissões/capacidades e preferência de auto-transferência. */
    fun onSettingsPanelOpened(
        autoCheckEnabled: Boolean,
        autoDownloadEnabled: Boolean,
    ) = onSettingsPanelOpened(autoCheckEnabled)

    /** Atualiza o estado em memória da opção de auto-transferência. */
    fun onAutoDownloadPreferenceChanged(enabled: Boolean) = Unit

    /** Prepara o fluxo único ao abrir o diálogo (sem segundo modal intermédio). */
    fun prepareForImmediateOpen(autoStartIfAvailable: Boolean) = Unit

    /** Marca como vista a confirmação pós-atualização («Atualizado de vA para vX»). */
    fun acknowledgePostUpdateConfirmation() = Unit

    /** Ação rápida do botão inline de atualização (verifica ou inicia download/instalação). */
    fun triggerPrimaryUpdateAction() = Unit

    /** Diálogo de gestão do atualizador GitHub (usado a partir do banner da Home). */
    @Composable
    fun UpdaterDialog(onDismiss: () -> Unit) = Unit

    /**
     * Painel 100% inline dentro do painel direito das Definições (sem fechar o menu
     * nem abrir pop-ups intermédios).
     */
    @Composable
    fun InlineUpdaterPane(
        activeCategoryRequester: FocusRequester,
        firstItemFocusRequester: FocusRequester,
        onFirstItemPlaced: () -> Unit,
        onClose: () -> Unit,
    ) = Unit

    /** Regista o consumidor de confirmação de instalação na Activity em primeiro plano. */
    @Composable
    fun BindInstallConfirmHandler() = Unit

    /** Devolve o controlador completo do atualizador GitHub. */
    fun controllerOrNull(): Any? = null
}
