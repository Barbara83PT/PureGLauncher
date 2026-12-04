package io.pureg.launcher.feature.updater

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Instalador interno exclusivo do flavor `github` baseado em `PackageInstaller.Session`.
 *
 * Em Android 13/14 (API 33+) define explicitamente `PACKAGE_SOURCE_STORE` para evitar que o
 * sistema carimbe `packageSource=3` (`PACKAGE_SOURCE_LOCAL_FILE`) e reponha
 * `ACCESS_RESTRICTED_SETTINGS` para `deny` após a atualização.
 */
object ApkSelfInstaller {
    private const val TAG = "PureGApkSelfInstaller"

    fun canRequestPackageInstalls(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
        return runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
    }

    fun openUnknownSourcesSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val candidates = listOf(
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ),
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES),
            Intent(Settings.ACTION_SECURITY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val launched = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (launched) return true
        }
        return false
    }

    fun verifyApkPackageMatches(context: Context, apkFile: File): Boolean {
        if (!apkFile.isFile) return false
        val info: PackageInfo? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageArchiveInfo(
                apkFile.absolutePath,
                PackageManager.PackageInfoFlags.of(0L),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
        }
        return info?.packageName == context.packageName
    }

    internal fun createSessionParams(
        apkSizeBytes: Long,
        config: PackageInstallerSpec.SessionConfig = PackageInstallerSpec.defaultSessionConfig(),
    ): PackageInstaller.SessionParams {
        val params = PackageInstaller.SessionParams(config.mode)
        if (apkSizeBytes > 0L) {
            params.setSize(apkSizeBytes)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setRequireUserAction(config.requireUserActionApi31)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            params.setPackageSource(config.packageSourceApi33)
        }
        return params
    }

    suspend fun launchApkInstaller(context: Context, apkFile: File): Boolean =
        withContext(Dispatchers.IO) {
            if (!canRequestPackageInstalls(context)) {
                withContext(Dispatchers.Main) {
                    openUnknownSourcesSettings(context)
                }
                return@withContext false
            }
            if (!verifyApkPackageMatches(context, apkFile)) {
                return@withContext false
            }

            val config = PackageInstallerSpec.defaultSessionConfig()
            val packageInstaller = context.packageManager.packageInstaller
            var session: PackageInstaller.Session? = null
            var committed = false

            try {
                val apkLength = apkFile.length()
                val params = createSessionParams(apkSizeBytes = apkLength, config = config)
                val sessionId = packageInstaller.createSession(params)
                session = packageInstaller.openSession(sessionId)

                session.openWrite(config.entryName, 0L, apkLength).use { outStream ->
                    apkFile.inputStream().use { inStream ->
                        val buffer = ByteArray(config.bufferSizeBytes)
                        while (true) {
                            val bytesRead = inStream.read(buffer)
                            if (bytesRead <= 0) break
                            outStream.write(buffer, 0, bytesRead)
                        }
                    }
                    session.fsync(outStream)
                }

                val callbackIntent = Intent(context, ApkInstallResultReceiver::class.java).apply {
                    action = ApkInstallResultReceiver.ACTION_INSTALL_RESULT
                    putExtra(ApkInstallResultReceiver.EXTRA_APK_PATH, apkFile.absolutePath)
                }
                val pendingIntentFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        PendingIntent.FLAG_MUTABLE
                    } else {
                        0
                    }
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    callbackIntent,
                    pendingIntentFlags,
                )

                session.commit(pendingIntent.intentSender)
                committed = true
                true
            } catch (t: Throwable) {
                Log.w(TAG, "Erro ao criar ou submeter sessão PackageInstaller: ${t.message}", t)
                if (!committed) {
                    runCatching { session?.abandon() }
                }
                false
            } finally {
                runCatching { session?.close() }
            }
        }
}
