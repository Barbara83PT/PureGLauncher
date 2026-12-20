package io.pureg.launcher.feature.updater

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Especificação pura (testável na JVM sem dependências de instalação de APK)
 * para as sessões `PackageInstaller.Session` utilizadas exclusivamente no flavor `github`.
 */
object PackageInstallerSpec {
    /** Equivalente a `PackageInstaller.SessionParams.MODE_FULL_INSTALL`. */
    const val MODE_FULL_INSTALL = 1

    /** Equivalente a `PackageInstaller.PACKAGE_SOURCE_STORE` (API 33+). */
    const val PACKAGE_SOURCE_STORE = 2

    /** Equivalente a `PackageInstaller.PACKAGE_SOURCE_LOCAL_FILE` (evitado para não repor appops). */
    const val PACKAGE_SOURCE_LOCAL_FILE = 3

    /** Equivalente a `PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE` (evitado para não repor appops). */
    const val PACKAGE_SOURCE_DOWNLOADED_FILE = 4

    /** Equivalente a `PackageInstaller.SessionParams.USER_ACTION_REQUIRED` (API 31+). */
    const val USER_ACTION_REQUIRED = 1

    /** Equivalente a `PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED` (API 31+). */
    const val USER_ACTION_NOT_REQUIRED = 2

    /** Buffer de streaming de 64 KB para compatibilidade com boxes de <= 2 GB RAM. */
    const val STREAM_BUFFER_BYTES = 64 * 1024

    /** Nome do fluxo gravado dentro da sessão `PackageInstaller.Session`. */
    const val SESSION_ENTRY_NAME = "pureg_update.apk"

    /** Códigos de estado de `PackageInstaller` espelhados como constantes puras para testes JVM. */
    const val STATUS_PENDING_USER_ACTION = -1
    const val STATUS_SUCCESS = 0
    const val STATUS_FAILURE = 1
    const val STATUS_FAILURE_BLOCKED = 2
    const val STATUS_FAILURE_ABORTED = 3
    const val STATUS_FAILURE_INVALID = 4
    const val STATUS_FAILURE_CONFLICT = 5
    const val STATUS_FAILURE_STORAGE = 6
    const val STATUS_FAILURE_INCOMPATIBLE = 7

    data class SessionConfig(
        val mode: Int = MODE_FULL_INSTALL,
        val packageSourceApi33: Int = PACKAGE_SOURCE_STORE,
        val requireUserActionApi31: Int = USER_ACTION_REQUIRED,
        val bufferSizeBytes: Int = STREAM_BUFFER_BYTES,
        val entryName: String = SESSION_ENTRY_NAME,
    )

    fun defaultSessionConfig(): SessionConfig = SessionConfig()

    fun mapStatus(status: Int, statusMessage: String?): InstallStatusOutcome {
        val cleanMessage = statusMessage?.trim()?.takeIf { it.isNotEmpty() }
        return when (status) {
            STATUS_PENDING_USER_ACTION -> InstallStatusOutcome.PendingUserAction
            STATUS_SUCCESS -> InstallStatusOutcome.Success
            STATUS_FAILURE_ABORTED -> InstallStatusOutcome.Failure(
                status = status,
                message = cleanMessage,
                reason = InstallFailureReason.ABORTED,
            )
            STATUS_FAILURE_INCOMPATIBLE -> InstallStatusOutcome.Failure(
                status = status,
                message = cleanMessage,
                reason = InstallFailureReason.INCOMPATIBLE,
            )
            STATUS_FAILURE_STORAGE -> InstallStatusOutcome.Failure(
                status = status,
                message = cleanMessage,
                reason = InstallFailureReason.STORAGE,
            )
            STATUS_FAILURE_BLOCKED -> InstallStatusOutcome.Failure(
                status = status,
                message = cleanMessage,
                reason = InstallFailureReason.BLOCKED,
            )
            STATUS_FAILURE_CONFLICT -> InstallStatusOutcome.Failure(
                status = status,
                message = cleanMessage,
                reason = InstallFailureReason.CONFLICT,
            )
            STATUS_FAILURE_INVALID -> InstallStatusOutcome.Failure(
                status = status,
                message = cleanMessage,
                reason = InstallFailureReason.INVALID,
            )
            else -> InstallStatusOutcome.Failure(
                status = status,
                message = cleanMessage,
                reason = InstallFailureReason.GENERIC,
            )
        }
    }
}

enum class InstallFailureReason {
    ABORTED,
    INCOMPATIBLE,
    STORAGE,
    BLOCKED,
    CONFLICT,
    INVALID,
    GENERIC,
}

sealed interface InstallStatusOutcome {
    data object PendingUserAction : InstallStatusOutcome
    data object Success : InstallStatusOutcome
    data class Failure(
        val status: Int,
        val message: String?,
        val reason: InstallFailureReason,
    ) : InstallStatusOutcome
}

/**
 * Barramento ligeiro em memória para entregar os resultados do `BroadcastReceiver`
 * ao [GitHubUpdaterController] sem depender de `LocalBroadcastManager`.
 */
object ApkInstallResultBus {
    private val _events = MutableSharedFlow<InstallStatusOutcome>(extraBufferCapacity = 4)
    val events: SharedFlow<InstallStatusOutcome> = _events.asSharedFlow()

    fun emit(outcome: InstallStatusOutcome) {
        _events.tryEmit(outcome)
    }
}
