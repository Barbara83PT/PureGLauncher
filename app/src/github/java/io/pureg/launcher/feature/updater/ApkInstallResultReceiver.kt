package io.pureg.launcher.feature.updater

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/**
 * Entrega o `Intent` de confirmação do `PackageInstaller` à Activity em primeiro plano
 * (evitando bloqueios de Background Activity Launch em Android 14+).
 */
object ApkConfirmIntentBus {
    private val foregroundHandlerCount = AtomicInteger(0)

    val hasForegroundHandler: Boolean
        get() = foregroundHandlerCount.get() > 0

    private val _pendingIntent = MutableStateFlow<Intent?>(null)
    val pendingIntent: StateFlow<Intent?> = _pendingIntent.asStateFlow()

    fun registerForegroundHandler() {
        foregroundHandlerCount.incrementAndGet()
    }

    fun unregisterForegroundHandler() {
        foregroundHandlerCount.updateAndGet { current -> (current - 1).coerceAtLeast(0) }
    }

    fun post(intent: Intent) {
        _pendingIntent.value = intent
    }

    fun consume(intent: Intent) {
        if (_pendingIntent.value === intent) {
            _pendingIntent.value = null
        }
    }

    internal fun resetForTest() {
        foregroundHandlerCount.set(0)
        _pendingIntent.value = null
    }
}

/**
 * Recetor exclusivo do flavor `github` que recebe os resultados da sessão
 * `PackageInstaller.Session` e abre o diálogo nativo de confirmação na TV
 * ou notifica o [GitHubUpdaterController] em caso de sucesso/falha.
 */
class ApkInstallResultReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_INSTALL_RESULT) return

        val status = intent.getIntExtra(
            PackageInstaller.EXTRA_STATUS,
            PackageInstaller.STATUS_FAILURE,
        )
        val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        val apkPath = intent.getStringExtra(EXTRA_APK_PATH)

        when (val outcome = PackageInstallerSpec.mapStatus(status, statusMessage)) {
            InstallStatusOutcome.PendingUserAction -> {
                val confirmIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (ApkConfirmIntentBus.hasForegroundHandler) {
                        ApkConfirmIntentBus.post(confirmIntent)
                        ApkInstallResultBus.emit(InstallStatusOutcome.PendingUserAction)
                    } else {
                        val launched = runCatching {
                            context.startActivity(confirmIntent)
                            true
                        }.getOrDefault(false)
                        if (!launched) {
                            Log.w(TAG, "Falha ao abrir diálogo nativo de confirmação do PackageInstaller.")
                            ApkInstallResultBus.emit(
                                InstallStatusOutcome.Failure(
                                    status = PackageInstallerSpec.STATUS_FAILURE,
                                    message = "ConfirmDialogLaunchFailed",
                                    reason = InstallFailureReason.GENERIC,
                                ),
                            )
                        } else {
                            ApkInstallResultBus.emit(InstallStatusOutcome.PendingUserAction)
                        }
                    }
                } else {
                    Log.w(TAG, "STATUS_PENDING_USER_ACTION recebido sem Intent.EXTRA_INTENT.")
                    ApkInstallResultBus.emit(
                        InstallStatusOutcome.Failure(
                            status = PackageInstallerSpec.STATUS_FAILURE,
                            message = "MissingConfirmIntent",
                            reason = InstallFailureReason.GENERIC,
                        ),
                    )
                }
            }

            InstallStatusOutcome.Success -> {
                if (!apkPath.isNullOrBlank()) {
                    runCatching { File(apkPath).delete() }
                }
                ApkInstallResultBus.emit(InstallStatusOutcome.Success)
            }

            is InstallStatusOutcome.Failure -> {
                PostUpdateRelaunchStore.clearPending(context)
                if (!apkPath.isNullOrBlank() && outcome.reason in PERMANENT_FAILURE_REASONS) {
                    runCatching { File(apkPath).delete() }
                }
                Log.w(
                    TAG,
                    "Instalação via PackageInstaller falhou (status=${outcome.status}, reason=${outcome.reason}): ${outcome.message}",
                )
                ApkInstallResultBus.emit(outcome)
            }
        }
    }

    companion object {
        private const val TAG = "PureGInstallReceiver"
        const val ACTION_INSTALL_RESULT = "io.pureg.launcher.action.GITHUB_APK_INSTALL_RESULT"
        const val EXTRA_APK_PATH = "io.pureg.launcher.extra.APK_PATH"
        private val PERMANENT_FAILURE_REASONS = setOf(
            InstallFailureReason.INCOMPATIBLE,
            InstallFailureReason.INVALID,
            InstallFailureReason.CONFLICT,
        )
    }
}
