package io.pureg.launcher.feature.updater

import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/**
 * Instalador interno exclusivo do flavor `github`:
 * - Fluxo primário: lança o APK verificado via `Intent.ACTION_VIEW` com `FileProvider`
 *   e `ClipData` para propagação segura da permissão de leitura URI em todas as versões Android TV;
 * - Fallback automático: se não existir handler `ACTION_VIEW` ou ocorrer `ActivityNotFoundException` /
 *   `SecurityException`, recua transparentemente para `PackageInstaller.Session` (definindo
 *   `PACKAGE_SOURCE_STORE` em API 33+ para preservar `ACCESS_RESTRICTED_SETTINGS`).
 */
object ApkSelfInstaller {
    private const val TAG = "PureGApkSelfInstaller"

    /**
     * Fingerprint SHA-256 (hex minúsculo, sem separadores) do certificado de release
     * **PureG Dev** (`CN=PureG Launcher, OU=PureG Dev`). Só é exigida em builds
     * não-debug; em debug é ignorada para não partir builds locais.
     */
    internal const val RELEASE_CERT_SHA256_HEX: String =
        "9b0e8fd9e0d158232584200b66a6d8498e605968112e2d3472e0269adc323263"

    fun canRequestPackageInstalls(context: Context): Boolean {
        return runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
    }

    fun openUnknownSourcesSettings(context: Context): Boolean {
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

    /**
     * Valida não só o package name mas também o certificado de assinatura: um APK descarregado
     * com o mesmo `applicationId` mas assinado por outra chave é rejeitado antes de chegar ao
     * `PackageInstaller`. Fail-closed quando não é possível ler as assinaturas.
     *
     * Em builds **não-debug** (`!BuildConfig.DEBUG`) exige ainda que o certificado corresponda
     * à fingerprint de release PureG Dev fixada abaixo — defesa em profundidade caso a app
     * instalada tenha sido substituída/subvertida. Builds debug continuam a validar apenas
     * contra o certificado da app instalada, para não partir o desenvolvimento local.
     */
    fun verifyApkPackageMatches(context: Context, apkFile: File): Boolean {
        if (!apkFile.isFile) return false
        val pm = context.packageManager

        val archive = packageArchiveInfoSigning(pm, apkFile) ?: return false
        if (archive.packageName != context.packageName) return false

        val apkCerts = signingCertificates(archive)
        val installedCerts = runCatching {
            signingCertificates(installedPackageInfo(pm, context.packageName))
        }.getOrNull().orEmpty()

        if (apkCerts.isEmpty() || installedCerts.isEmpty() || apkCerts != installedCerts) return false

        // Fingerprint fixa de release: só em builds de produção, nunca em debug.
        if (!io.pureg.launcher.BuildConfig.DEBUG) {
            val expected = RELEASE_CERT_SHA256_HEX
            if (expected.isNotBlank() && expected !in apkCerts) return false
        }
        return true
    }

    private fun packageArchiveInfoSigning(
        pm: PackageManager,
        apkFile: File,
    ): PackageInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(
                apkFile.absolutePath,
                PackageManager.PackageInfoFlags.of(
                    PackageManager.GET_SIGNING_CERTIFICATES.toLong(),
                ),
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            @Suppress("DEPRECATION", "InlinedApi")
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNATURES)
        }
    }.getOrNull()

    private fun installedPackageInfo(pm: PackageManager, packageName: String): PackageInfo? =
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(
                        PackageManager.GET_SIGNING_CERTIFICATES.toLong(),
                    ),
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION", "InlinedApi")
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull()

    private fun signingCertificates(pkgInfo: PackageInfo?): Set<String> {
        if (pkgInfo == null) return emptySet()
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pkgInfo.signingInfo ?: return emptySet()
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners.orEmpty()
            } else {
                signingInfo.signingCertificateHistory.orEmpty()
            }
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.signatures.orEmpty()
        }
        return signatures
            .map { sig ->
                MessageDigest.getInstance("SHA-256")
                    .digest(sig.toByteArray())
                    .joinToString("") { byte -> "%02x".format(byte) }
            }
            .toSet()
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
            params.setRequireUserAction(
                if (config.requireUserActionApi31 == PackageInstallerSpec.USER_ACTION_REQUIRED) {
                    PackageInstaller.SessionParams.USER_ACTION_REQUIRED
                } else {
                    PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED
                },
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            params.setPackageSource(
                if (config.packageSourceApi33 == PackageInstallerSpec.PACKAGE_SOURCE_STORE) {
                    PackageInstaller.PACKAGE_SOURCE_STORE
                } else {
                    PackageInstaller.PACKAGE_SOURCE_UNSPECIFIED
                },
            )
        }
        return params
    }

    internal fun buildViewApkIntent(apkUri: Uri): Intent =
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, ActionViewInstallSpec.APK_MIME_TYPE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newRawUri(ActionViewInstallSpec.CLIP_DATA_LABEL, apkUri)
        }

    private fun canResolveActivity(pm: PackageManager, intent: Intent): Boolean =
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(0L)) != null
            } else {
                @Suppress("DEPRECATION")
                pm.resolveActivity(intent, 0) != null
            }
        }.getOrDefault(false)

    private suspend fun launchViaActionView(
        context: Context,
        apkFile: File,
    ): ActionViewInstallSpec.ActionViewLaunchResult {
        val authority = ActionViewInstallSpec.fileProviderAuthority(context.packageName)
        val apkUri = try {
            FileProvider.getUriForFile(context, authority, apkFile)
        } catch (t: Throwable) {
            Log.w(TAG, "FileProvider não conseguiu gerar URI para ${apkFile.name}: ${t.message}", t)
            return ActionViewInstallSpec.ActionViewLaunchResult.FallbackRequired(
                reason = t.javaClass.simpleName,
            )
        }

        val viewIntent = buildViewApkIntent(apkUri)
        if (!canResolveActivity(context.packageManager, viewIntent)) {
            Log.w(TAG, "Nenhum handler ACTION_VIEW disponível para APK; a recuar para PackageInstaller.Session.")
            return ActionViewInstallSpec.ActionViewLaunchResult.FallbackRequired(
                reason = "NoActionViewHandler",
            )
        }

        PostUpdateRelaunchStore.markPending(context)
        return try {
            withContext(Dispatchers.Main) {
                context.startActivity(viewIntent)
            }
            ActionViewInstallSpec.ActionViewLaunchResult.Launched
        } catch (ce: CancellationException) {
            PostUpdateRelaunchStore.clearPending(context)
            throw ce
        } catch (e: ActivityNotFoundException) {
            PostUpdateRelaunchStore.clearPending(context)
            Log.w(TAG, "ACTION_VIEW sem atividade disponível; a recuar para PackageInstaller.Session.", e)
            ActionViewInstallSpec.ActionViewLaunchResult.FallbackRequired("ActivityNotFoundException")
        } catch (e: SecurityException) {
            PostUpdateRelaunchStore.clearPending(context)
            Log.w(TAG, "ACTION_VIEW bloqueado por SecurityException; a recuar para PackageInstaller.Session.", e)
            ActionViewInstallSpec.ActionViewLaunchResult.FallbackRequired("SecurityException")
        }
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

            ActionViewInstallSpec.dispatchInstallWithFallback(
                launchActionView = { launchViaActionView(context, apkFile) },
                launchSessionFallback = { launchViaPackageInstallerSession(context, apkFile) },
            )
        }

    private suspend fun launchViaPackageInstallerSession(context: Context, apkFile: File): Boolean {
        val config = PackageInstallerSpec.defaultSessionConfig()
        val packageInstaller = context.packageManager.packageInstaller
        var session: PackageInstaller.Session? = null
        var committed = false

        return try {
            // Abandona sessões órfãs anteriores para evitar atingir o limite do PackageInstaller
            runCatching {
                packageInstaller.mySessions.forEach { existing ->
                    runCatching { packageInstaller.abandonSession(existing.sessionId) }
                }
            }
            val apkLength = apkFile.length()
            val params = createSessionParams(apkSizeBytes = apkLength, config = config)
            val sessionId = packageInstaller.createSession(params)
            session = packageInstaller.openSession(sessionId)

            session.openWrite(config.entryName, 0L, apkLength).use { outStream ->
                apkFile.inputStream().use { inStream ->
                    val buffer = ByteArray(config.bufferSizeBytes)
                    while (true) {
                        currentCoroutineContext().ensureActive()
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

            PostUpdateRelaunchStore.markPending(context)
            session.commit(pendingIntent.intentSender)
            committed = true
            true
        } catch (ce: CancellationException) {
            if (!committed) {
                PostUpdateRelaunchStore.clearPending(context)
                runCatching { session?.abandon() }
            }
            throw ce
        } catch (t: Throwable) {
            Log.w(TAG, "Erro ao criar ou submeter sessão PackageInstaller: ${t.message}", t)
            if (!committed) {
                PostUpdateRelaunchStore.clearPending(context)
                runCatching { session?.abandon() }
            }
            false
        } finally {
            runCatching { session?.close() }
        }
    }
}
