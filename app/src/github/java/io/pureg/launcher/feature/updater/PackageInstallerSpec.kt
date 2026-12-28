package io.pureg.launcher.feature.updater

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.security.MessageDigest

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

/**
 * Especificação pura (testável na JVM) para a estratégia de instalação OTA:
 * `PackageInstaller.Session` (`PACKAGE_SOURCE_STORE` em API 33+) como fluxo primário
 * para preservar `ACCESS_RESTRICTED_SETTINGS`, e `Intent.ACTION_VIEW` via `FileProvider`
 * como fallback automático caso a sessão falhe.
 */
object ActionViewInstallSpec {
    const val ACTION_VIEW = "android.intent.action.VIEW"
    const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    const val FILE_PROVIDER_AUTHORITY_SUFFIX = ".fileprovider"
    const val CLIP_DATA_LABEL = "apk"

    /** Equivalente a `Intent.FLAG_ACTIVITY_NEW_TASK`. */
    const val FLAG_ACTIVITY_NEW_TASK = 0x10000000

    /** Equivalente a `Intent.FLAG_GRANT_READ_URI_PERMISSION`. */
    const val FLAG_GRANT_READ_URI_PERMISSION = 0x00000001

    const val REQUIRED_INTENT_FLAGS = FLAG_ACTIVITY_NEW_TASK or FLAG_GRANT_READ_URI_PERMISSION

    data class ViewIntentDescriptor(
        val action: String,
        val uriString: String,
        val mimeType: String,
        val flags: Int,
        val clipDataLabel: String,
        val clipDataUriString: String,
    )

    sealed interface ActionViewLaunchResult {
        data object Launched : ActionViewLaunchResult
        data class FallbackRequired(val reason: String) : ActionViewLaunchResult
    }

    fun fileProviderAuthority(packageName: String): String =
        "$packageName$FILE_PROVIDER_AUTHORITY_SUFFIX"

    fun describeViewIntent(apkUriString: String): ViewIntentDescriptor =
        ViewIntentDescriptor(
            action = ACTION_VIEW,
            uriString = apkUriString,
            mimeType = APK_MIME_TYPE,
            flags = REQUIRED_INTENT_FLAGS,
            clipDataLabel = CLIP_DATA_LABEL,
            clipDataUriString = apkUriString,
        )

    /**
     * Tenta instalar primeiro via `PackageInstaller.Session` (que define
     * `PACKAGE_SOURCE_STORE` em API 33+ para não repor `ACCESS_RESTRICTED_SETTINGS`).
     * Apenas se a sessão falhar recua para `ACTION_VIEW` via `FileProvider`.
     */
    suspend fun dispatchSessionFirstWithFallback(
        launchSession: suspend () -> Boolean,
        launchActionViewFallback: suspend () -> ActionViewLaunchResult,
    ): Boolean = if (launchSession()) {
        true
    } else {
        launchActionViewFallback() == ActionViewLaunchResult.Launched
    }

    /**
     * Tenta lançar o instalador via `ACTION_VIEW` e, perante qualquer falha de resolução
     * ou permissão/atividade (`FallbackRequired`), cai automaticamente para o fluxo
     * de `PackageInstaller.Session`.
     */
    suspend fun dispatchInstallWithFallback(
        launchActionView: suspend () -> ActionViewLaunchResult,
        launchSessionFallback: suspend () -> Boolean,
    ): Boolean = when (launchActionView()) {
        ActionViewLaunchResult.Launched -> true
        is ActionViewLaunchResult.FallbackRequired -> launchSessionFallback()
    }
}

/**
 * Especificação pura (testável na JVM) para leitura e verificação fail-closed de certificados
 * de assinatura entre API 26 e API 36+, incluindo fallback para o bug do Android 9 (API 28)
 * e ROMs OEM em que `getPackageArchiveInfo(..., GET_SIGNING_CERTIFICATES)` devolve
 * `signingInfo == null`.
 */
object ApkSigningVerificationSpec {
    const val API_P = 28

    enum class ReadMode {
        MODERN_ONLY,
        MODERN_AND_LEGACY,
        LEGACY_ONLY,
    }

    enum class Outcome {
        VALID,
        EMPTY_APK_CERTS,
        EMPTY_INSTALLED_CERTS,
        CERT_MISMATCH,
        RELEASE_CERT_MISMATCH,
    }

    /**
     * Em API 28+ tenta primeiro `GET_SIGNING_CERTIFICATES` (zero alteração onde já funciona);
     * se falhar ou vier vazio, recua para `GET_SIGNING_CERTIFICATES | GET_SIGNATURES` e, em
     * último recurso, `GET_SIGNATURES` (para ROMs que rejeitam ou ignoram a flag moderna em
     * `getPackageArchiveInfo`).
     */
    fun signingReadAttempts(sdkInt: Int): List<ReadMode> =
        if (sdkInt >= API_P) {
            listOf(
                ReadMode.MODERN_ONLY,
                ReadMode.MODERN_AND_LEGACY,
                ReadMode.LEGACY_ONLY,
            )
        } else {
            listOf(ReadMode.LEGACY_ONLY)
        }

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { byte -> "%02x".format(byte) }

    /**
     * Dá prioridade a `signingInfo` (`modernCertBytes`); só recorre a `signatures`
     * (`legacyCertBytes`) quando `modernCertBytes` está vazio.
     */
    fun extractSha256Certs(
        modernCertBytes: List<ByteArray>,
        legacyCertBytes: List<ByteArray>,
    ): Set<String> {
        val chosen = modernCertBytes.ifEmpty { legacyCertBytes }
        return chosen.map(::sha256Hex).toSet()
    }

    fun verify(
        apkCerts: Set<String>,
        installedCerts: Set<String>,
        requiredReleaseCertSha256: String,
    ): Outcome {
        if (apkCerts.isEmpty()) return Outcome.EMPTY_APK_CERTS
        if (installedCerts.isEmpty()) return Outcome.EMPTY_INSTALLED_CERTS
        if (apkCerts != installedCerts) return Outcome.CERT_MISMATCH
        val expected = requiredReleaseCertSha256.trim().lowercase()
        if (expected.isNotEmpty() && expected !in apkCerts) {
            return Outcome.RELEASE_CERT_MISMATCH
        }
        return Outcome.VALID
    }
}
