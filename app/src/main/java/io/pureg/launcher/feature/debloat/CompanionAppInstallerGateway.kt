package io.pureg.launcher.feature.debloat

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import io.pureg.launcher.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fases do fluxo único de transferência, validação e instalação da app complementar
 * **PureG Clean Debloat** (`io.pureg.cleandebloat`).
 */
enum class CompanionInstallPhase {
    IDLE,
    CHECKING,
    DOWNLOADING,
    VERIFYING,
    READY_TO_INSTALL,
    WAITING_INSTALLER,
    INSTALLED,
    ERROR,
}

/**
 * Erros tipados *fail-closed* do instalador da app complementar.
 */
enum class CompanionInstallError {
    NETWORK_OR_IO,
    RATE_LIMITED,
    NO_COMPATIBLE_ASSET,
    SHA256_MISMATCH,
    INVALID_APK_PACKAGE,
    INVALID_APK_SIGNATURE,
    INSTALL_PERMISSION_REQUIRED,
    INSTALLER_LAUNCH_FAILED,
}

@Immutable
data class CompanionInstallUiState(
    val phase: CompanionInstallPhase = CompanionInstallPhase.IDLE,
    val progress: Float = 0f,
    val progressPercent: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val releaseTag: String? = null,
    val apkFileName: String? = null,
    val hasSha256: Boolean = false,
    val canRequestPackageInstalls: Boolean = true,
    val isDownloadedFileReady: Boolean = false,
    val error: CompanionInstallError? = null,
    val errorDetail: String? = null,
)

/**
 * Resolve o recurso de subtítulo do cartão e cabeçalho *Ligação PureG Clean Bridge*
 * refletindo sempre o estado real da app complementar — nunca devolve «Bridge Pronta»
 * quando `io.pureg.cleandebloat` não está instalado e verificado.
 */
@StringRes
fun resolveBridgeSubtitleRes(capability: DebloatCapability): Int = when {
    capability.isCompanionReady -> R.string.settings_summary_bridge_ready
    capability.isCompanionInstalled -> R.string.companion_bridge_untrusted_summary
    else -> R.string.companion_bridge_not_installed_summary
}

/**
 * Porta neutra em `main` para o fluxo de instalação da app complementar **PureG Clean Debloat**.
 * - Flavor `github`: transfere diretamente da release pública do GitHub, valida SHA-256,
 *   `packageName` e assinatura, e instala via `PackageInstaller.Session` (fallback `ACTION_VIEW`).
 * - Flavor `play` / fallback sem permissão de instalação: usa [QrOnlyCompanionAppInstallerGateway],
 *   abrindo apenas o diálogo com Código QR (`PureGQrWriter`).
 */
interface CompanionAppInstallerGateway {
    val isDirectInstallSupported: Boolean
    val releasesUrl: String
    val uiState: StateFlow<CompanionInstallUiState>

    fun startInstallFlow()
    fun cancelInstallFlow()
    fun relaunchInstaller()
    fun openUnknownSourcesSettings()
    fun refreshInstallState(isCompanionInstalled: Boolean)
    fun clearTemporaryFiles()
}

/**
 * Implementação limpa (sem rede nem instalação de APKs) para flavors que oferecem
 * exclusivamente transferência via Código QR (`PureGQrWriter`).
 */
class QrOnlyCompanionAppInstallerGateway(
    override val releasesUrl: String,
) : CompanionAppInstallerGateway {
    override val isDirectInstallSupported: Boolean = false
    private val _uiState = MutableStateFlow(CompanionInstallUiState())
    override val uiState: StateFlow<CompanionInstallUiState> = _uiState.asStateFlow()

    override fun startInstallFlow() = Unit
    override fun cancelInstallFlow() = Unit
    override fun relaunchInstaller() = Unit
    override fun openUnknownSourcesSettings() = Unit
    override fun refreshInstallState(isCompanionInstalled: Boolean) {
        _uiState.value = if (isCompanionInstalled) {
            CompanionInstallUiState(phase = CompanionInstallPhase.INSTALLED)
        } else {
            CompanionInstallUiState(phase = CompanionInstallPhase.IDLE)
        }
    }

    override fun clearTemporaryFiles() = Unit
}
