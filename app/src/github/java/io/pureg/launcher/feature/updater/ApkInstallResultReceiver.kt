package io.pureg.launcher.feature.updater

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import java.io.File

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
    }
}
