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

/**
 * Instalador interno exclusivo do flavor `github`:
 * - Fluxo primário: `PackageInstaller.Session` com `PACKAGE_SOURCE_STORE` em API 33+
 *   para evitar que o instalador do sistema grave `packageSource=3` (`LOCAL_FILE`) e
 *   volte a bloquear `ACCESS_RESTRICTED_SETTINGS` (acessibilidade) após atualizações OTA;
 * - Fallback automático: se a criação ou submissão da sessão falhar, recua para
 *   `Intent.ACTION_VIEW` via `FileProvider` com `ClipData` e permissões URI.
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

    /**
     * Lê o `versionCode` real do ficheiro APK transferido (API 28+ `longVersionCode`,
     * fallback seguro em API < 28). Devolve `null` em caso de erro de leitura.
     */
    fun readArchiveVersionCode(context: Context, apkFile: File): Int? {
        if (!apkFile.isFile) return null
        val pm = context.packageManager
        val archive = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(0L),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, 0)
            }
        }.getOrNull() ?: return null
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                archive.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                archive.versionCode
            }
        }.getOrNull()?.takeIf { it > 0 }
    }

    /**
     * Verifica de forma pura (testável em JVM) se o `versionCode` do pacote alvo
     * é estritamente superior ao `versionCode` atualmente instalado.
     */
    internal fun isPackageVersionCodeStrictlyNewer(
        apkVersionCode: Int?,
        currentVersionCode: Int,
    ): Boolean = apkVersionCode != null && apkVersionCode > currentVersionCode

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
     * Compatibilidade multi-versão / multi-OEM:
     * - Em API 28+ tenta primeiro `GET_SIGNING_CERTIFICATES` (comportamento moderno intacto).
     * - Se `getPackageArchiveInfo` / `getPackageInfo` devolver `null` ou não preencher
     *   `signingInfo` (bug conhecido do Android 9 API 28 e de várias ROMs OEM de TV/box),
     *   faz fallback seguro para `GET_SIGNING_CERTIFICATES or GET_SIGNATURES` e, se ainda
     *   assim `signingInfo` vier vazio, lê `pkgInfo.signatures`.
     * - Nunca enfraquece a segurança: mantém fail-closed, validação de `packageName`,
     *   comparação SHA-256 exata contra a app instalada e fingerprint fixa em release.
     */
    /**
     * Resultado da validação *fail-closed* de um APK complementar (ex.: `io.pureg.cleandebloat`).
     */
    enum class CompanionApkValidationResult {
        VALID,
        INVALID_PACKAGE,
        INVALID_SIGNATURE,
    }

    /**
     * Valida *fail-closed* um APK complementar (ex.: `io.pureg.cleandebloat`) com compatibilidade
     * Android 8–16+ (incluindo fallback Android 9 de [ApkSigningVerificationSpec]):
     * - `packageName` do APK tem de ser exatamente [expectedPackageName];
     * - certificado de assinatura tem de ser válido e não vazio;
     * - se [expectedPackageName] já estiver instalado, os certificados têm de coincidir.
     */
    fun verifyCompanionApk(
        context: Context,
        apkFile: File,
        expectedPackageName: String,
    ): CompanionApkValidationResult {
        if (!apkFile.isFile) {
            Log.w(TAG, "Validação do APK complementar rejeitada: ficheiro inexistente (${apkFile.name}).")
            return CompanionApkValidationResult.INVALID_PACKAGE
        }
        val pm = context.packageManager
        val archiveResult = readArchiveSigningCerts(pm, apkFile, expectedPackageName)
        if (archiveResult is SigningReadResult.Failed) {
            Log.w(TAG, "Validação do APK complementar rejeitada: ${archiveResult.reason} (${apkFile.name}).")
            return if (archiveResult.reason.startsWith("PackageNameMismatch") ||
                archiveResult.reason.startsWith("ArchiveInfoNull")
            ) {
                CompanionApkValidationResult.INVALID_PACKAGE
            } else {
                CompanionApkValidationResult.INVALID_SIGNATURE
            }
        }
        val apkCerts = (archiveResult as SigningReadResult.Ok).certs
        if (apkCerts.isEmpty()) {
            return CompanionApkValidationResult.INVALID_SIGNATURE
        }

        // Se já existir uma versão instalada, exige correspondência exata de certificados.
        val alreadyInstalled = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(expectedPackageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(expectedPackageName, 0)
            }
            true
        }.getOrDefault(false)

        if (alreadyInstalled) {
            val installedResult = readInstalledSigningCerts(pm, expectedPackageName)
            if (installedResult is SigningReadResult.Failed) {
                Log.w(TAG, "Validação do APK complementar rejeitada: ${installedResult.reason}.")
                return CompanionApkValidationResult.INVALID_SIGNATURE
            }
            val installedCerts = (installedResult as SigningReadResult.Ok).certs
            val outcome = ApkSigningVerificationSpec.verify(
                apkCerts = apkCerts,
                installedCerts = installedCerts,
                requiredReleaseCertSha256 = "",
            )
            if (outcome != ApkSigningVerificationSpec.Outcome.VALID) {
                Log.w(TAG, "Validação do APK complementar rejeitada: $outcome.")
                return CompanionApkValidationResult.INVALID_SIGNATURE
            }
        }

        return CompanionApkValidationResult.VALID
    }

    /**
     * Lança o instalador do sistema para um APK complementar já validado, usando
     * `PackageInstaller.Session` (`PACKAGE_SOURCE_STORE`) como fluxo primário e
     * `ACTION_VIEW` via `FileProvider` como fallback, sem agendar relançamento da launcher.
     */
    suspend fun launchCompanionApkInstaller(
        context: Context,
        apkFile: File,
        expectedPackageName: String,
    ): Boolean = withContext(Dispatchers.IO) {
        if (!canRequestPackageInstalls(context)) {
            withContext(Dispatchers.Main) {
                openUnknownSourcesSettings(context)
            }
            return@withContext false
        }
        if (verifyCompanionApk(context, apkFile, expectedPackageName) != CompanionApkValidationResult.VALID) {
            return@withContext false
        }
        ActionViewInstallSpec.dispatchSessionFirstWithFallback(
            launchSession = {
                launchViaPackageInstallerSession(
                    context = context,
                    apkFile = apkFile,
                    markRelaunchPending = false,
                )
            },
            launchActionViewFallback = {
                launchViaActionView(
                    context = context,
                    apkFile = apkFile,
                    markRelaunchPending = false,
                )
            },
        )
    }

    fun verifyApkPackageMatches(context: Context, apkFile: File): Boolean {
        if (!apkFile.isFile) {
            Log.w(TAG, "Validação do APK rejeitada: ficheiro inexistente (${apkFile.name}).")
            return false
        }
        val pm = context.packageManager

        val archiveResult = readArchiveSigningCerts(pm, apkFile, context.packageName)
        if (archiveResult is SigningReadResult.Failed) {
            Log.w(TAG, "Validação do APK rejeitada: ${archiveResult.reason} (${apkFile.name}).")
            return false
        }
        val apkCerts = (archiveResult as SigningReadResult.Ok).certs

        val installedResult = readInstalledSigningCerts(pm, context.packageName)
        if (installedResult is SigningReadResult.Failed) {
            Log.w(TAG, "Validação do APK rejeitada: ${installedResult.reason}.")
            return false
        }
        val installedCerts = (installedResult as SigningReadResult.Ok).certs

        val expectedReleaseCert = if (!io.pureg.launcher.BuildConfig.DEBUG) {
            RELEASE_CERT_SHA256_HEX
        } else {
            ""
        }
        val outcome = ApkSigningVerificationSpec.verify(
            apkCerts = apkCerts,
            installedCerts = installedCerts,
            requiredReleaseCertSha256 = expectedReleaseCert,
        )
        if (outcome != ApkSigningVerificationSpec.Outcome.VALID) {
            Log.w(TAG, "Validação do APK rejeitada: $outcome (${apkFile.name}).")
            return false
        }
        return true
    }

    private sealed interface SigningReadResult {
        data class Ok(val certs: Set<String>) : SigningReadResult
        data class Failed(val reason: String) : SigningReadResult
    }

    private fun readArchiveSigningCerts(
        pm: PackageManager,
        apkFile: File,
        expectedPackageName: String,
    ): SigningReadResult {
        val attempts = ApkSigningVerificationSpec.signingReadAttempts(Build.VERSION.SDK_INT)
        var lastReason = "ArchiveInfoNull"
        for (attempt in attempts) {
            val archive = packageArchiveInfoSigning(pm, apkFile, attempt)
            if (archive == null) {
                lastReason = "ArchiveInfoNull($attempt)"
                continue
            }
            if (archive.packageName != expectedPackageName) {
                return SigningReadResult.Failed("PackageNameMismatch(${archive.packageName})")
            }
            val certs = signingCertificates(archive)
            if (certs.isNotEmpty()) {
                return SigningReadResult.Ok(certs)
            }
            lastReason = "EmptyApkCerts($attempt)"
        }
        return SigningReadResult.Failed(lastReason)
    }

    private fun readInstalledSigningCerts(
        pm: PackageManager,
        packageName: String,
    ): SigningReadResult {
        val attempts = ApkSigningVerificationSpec.signingReadAttempts(Build.VERSION.SDK_INT)
        var lastReason = "InstalledInfoNull"
        for (attempt in attempts) {
            val pkgInfo = installedPackageInfo(pm, packageName, attempt)
            if (pkgInfo == null) {
                lastReason = "InstalledInfoNull($attempt)"
                continue
            }
            val certs = signingCertificates(pkgInfo)
            if (certs.isNotEmpty()) {
                return SigningReadResult.Ok(certs)
            }
            lastReason = "EmptyInstalledCerts($attempt)"
        }
        return SigningReadResult.Failed(lastReason)
    }

    private fun packageArchiveInfoSigning(
        pm: PackageManager,
        apkFile: File,
        attempt: ApkSigningVerificationSpec.ReadMode,
    ): PackageInfo? = runCatching {
        val flags = signingFlagsFor(attempt)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(
                apkFile.absolutePath,
                PackageManager.PackageInfoFlags.of(flags.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
        }
    }.getOrNull()

    private fun installedPackageInfo(
        pm: PackageManager,
        packageName: String,
        attempt: ApkSigningVerificationSpec.ReadMode,
    ): PackageInfo? = runCatching {
        val flags = signingFlagsFor(attempt)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(flags.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, flags)
        }
    }.getOrNull()

    private fun signingFlagsFor(mode: ApkSigningVerificationSpec.ReadMode): Int =
        when (mode) {
            ApkSigningVerificationSpec.ReadMode.MODERN_ONLY -> {
                @Suppress("InlinedApi")
                PackageManager.GET_SIGNING_CERTIFICATES
            }
            ApkSigningVerificationSpec.ReadMode.MODERN_AND_LEGACY -> {
                @Suppress("DEPRECATION", "InlinedApi")
                (PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES)
            }
            ApkSigningVerificationSpec.ReadMode.LEGACY_ONLY -> {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
        }

    private fun signingCertificates(pkgInfo: PackageInfo?): Set<String> {
        if (pkgInfo == null) return emptySet()
        val modernBytes: List<ByteArray> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pkgInfo.signingInfo
            if (signingInfo != null) {
                val raw = if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners.orEmpty()
                } else {
                    signingInfo.signingCertificateHistory.orEmpty()
                        .ifEmpty { signingInfo.apkContentsSigners.orEmpty() }
                }
                raw.map { it.toByteArray() }
            } else {
                emptyList()
            }
        } else {
            emptyList()
        }
        @Suppress("DEPRECATION")
        val legacyBytes: List<ByteArray> = pkgInfo.signatures.orEmpty().map { it.toByteArray() }
        return ApkSigningVerificationSpec.extractSha256Certs(
            modernCertBytes = modernBytes,
            legacyCertBytes = legacyBytes,
        )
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
        markRelaunchPending: Boolean = true,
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

        if (markRelaunchPending) {
            PostUpdateRelaunchStore.markPending(context)
        }
        return try {
            withContext(Dispatchers.Main) {
                context.startActivity(viewIntent)
            }
            ActionViewInstallSpec.ActionViewLaunchResult.Launched
        } catch (ce: CancellationException) {
            if (markRelaunchPending) PostUpdateRelaunchStore.clearPending(context)
            throw ce
        } catch (e: ActivityNotFoundException) {
            if (markRelaunchPending) PostUpdateRelaunchStore.clearPending(context)
            Log.w(TAG, "ACTION_VIEW sem atividade disponível; a recuar para PackageInstaller.Session.", e)
            ActionViewInstallSpec.ActionViewLaunchResult.FallbackRequired("ActivityNotFoundException")
        } catch (e: SecurityException) {
            if (markRelaunchPending) PostUpdateRelaunchStore.clearPending(context)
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

            ActionViewInstallSpec.dispatchSessionFirstWithFallback(
                launchSession = { launchViaPackageInstallerSession(context, apkFile) },
                launchActionViewFallback = { launchViaActionView(context, apkFile) },
            )
        }

    private suspend fun launchViaPackageInstallerSession(
        context: Context,
        apkFile: File,
        markRelaunchPending: Boolean = true,
    ): Boolean {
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

            if (markRelaunchPending) {
                PostUpdateRelaunchStore.markPending(context)
            }
            session.commit(pendingIntent.intentSender)
            committed = true
            true
        } catch (ce: CancellationException) {
            if (!committed) {
                if (markRelaunchPending) PostUpdateRelaunchStore.clearPending(context)
                runCatching { session?.abandon() }
            }
            throw ce
        } catch (t: Throwable) {
            Log.w(TAG, "Erro ao criar ou submeter sessão PackageInstaller: ${t.message}", t)
            if (!committed) {
                if (markRelaunchPending) PostUpdateRelaunchStore.clearPending(context)
                runCatching { session?.abandon() }
            }
            false
        } finally {
            runCatching { session?.close() }
        }
    }
}
