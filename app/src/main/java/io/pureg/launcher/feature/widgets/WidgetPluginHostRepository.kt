package io.pureg.launcher.feature.widgets

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.compose.runtime.Immutable
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.core.system.PackageTrustHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class VerifiedWidgetCardData(
    val widgetId: String,
    val packageName: String,
    val title: String,
    val subtitle: String,
    val primaryValue: String?,
    val clickIntentUri: String?,
    val entitlementStatus: WidgetEntitlementStatus,
)

@Immutable
data class WidgetHostState(
    val widgets: List<VerifiedWidgetCardData> = emptyList(),
    val rejectedPluginCount: Int = 0,
    val hostCertVerified: Boolean = true,
)

/**
 * Descobre extensões externas de widgets (`PureGLauncherWidget`) exigindo assinatura SHA-256
 * idêntica e permissão `protectionLevel="signature"`, bloqueando forks não autorizados.
 */
class WidgetPluginHostRepository(
    context: Context,
    private val entitlementChecker: WidgetEntitlementChecker = PlayBillingHookEntitlementChecker(),
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _widgetHostState = MutableStateFlow(WidgetHostState())
    val widgetHostState: StateFlow<WidgetHostState> = _widgetHostState.asStateFlow()

    @Volatile
    private var refreshJob: Job? = null

    @Volatile
    private var lastRefreshedAtMillis: Long = 0L

    init {
        refresh()
    }

    fun refresh() {
        refreshJob?.cancel()
        refreshJob = scope.launch {
            val state = withContext(Dispatchers.IO) { discoverAndVerifyPlugins() }
            lastRefreshedAtMillis = System.currentTimeMillis()
            _widgetHostState.value = state
        }
    }

    fun refreshIfStale(minIntervalMs: Long = 60_000L) {
        if (refreshJob?.isActive == true) return
        val elapsed = System.currentTimeMillis() - lastRefreshedAtMillis
        if (lastRefreshedAtMillis <= 0L || elapsed >= minIntervalMs) {
            refresh()
        }
    }

    fun openWidget(context: Context, widget: VerifiedWidgetCardData): Boolean {
        val intentUri = widget.clickIntentUri
        if (!intentUri.isNullOrBlank()) {
            val parsed = runCatching {
                Intent.parseUri(intentUri, Intent.URI_INTENT_SCHEME).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }.getOrNull()
            if (parsed != null) {
                try {
                    context.startActivity(parsed)
                    return true
                } catch (_: ActivityNotFoundException) {
                    // Tenta fallback pela app do plugin
                } catch (_: SecurityException) {
                    // Tenta fallback pela app do plugin
                }
            }
        }

        val pm = context.packageManager
        val launchIntent = pm.getLeanbackLaunchIntentForPackage(widget.packageName)
            ?: pm.getLaunchIntentForPackage(widget.packageName)
            ?: return false

        return runCatching {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    private suspend fun discoverAndVerifyPlugins(): WidgetHostState {
        val pm = appContext.packageManager
        val hostPkg = appContext.packageName
        val hostFingerprints = PackageTrustHelper.readPackageSha256Fingerprints(pm, hostPkg)
        val envPin = WidgetSignatureVerifier.normalizeFingerprint(
            BuildConfig.OFFICIAL_WIDGET_CERT_SHA256,
        )
        // Fail-closed em release: sem env var usa a fingerprint PureG Dev fixada (mesma do
        // auto-updater); em debug sem env var mantém comportamento local (verifier recebe
        // isDebugBuild). Nunca hostVerified=true por ausência de pin em release.
        val pinnedOfficial = envPin ?: if (BuildConfig.DEBUG) null else
            WidgetSignatureVerifier.normalizeFingerprint(RELEASE_WIDGET_CERT_SHA256_HEX)
        val hostVerified = when {
            pinnedOfficial != null -> pinnedOfficial in hostFingerprints
            BuildConfig.DEBUG -> hostFingerprints.isNotEmpty()
            else -> false
        }

        val permissionIsSignature = PackageTrustHelper.isPermissionSignatureProtected(
            pm = pm,
            permissionName = WidgetPluginContract.PERMISSION_BIND_WIDGET_PLUGIN,
        )
        val candidates = queryPluginServices(pm)
        if (candidates.isEmpty()) {
            return WidgetHostState(
                widgets = emptyList(),
                rejectedPluginCount = 0,
                hostCertVerified = hostVerified,
            )
        }

        val verifiedWidgets = ArrayList<VerifiedWidgetCardData>()
        var rejectedCount = 0

        for (resolveInfo in candidates) {
            val serviceInfo = resolveInfo.serviceInfo ?: continue
            val pluginPkg = serviceInfo.packageName
            if (pluginPkg == hostPkg) continue

            val pluginFingerprints = PackageTrustHelper.readPackageSha256Fingerprints(pm, pluginPkg)
            val signatureMatchesSystem = pm.checkSignatures(hostPkg, pluginPkg) == PackageManager.SIGNATURE_MATCH
            val requiresPermission =
                serviceInfo.permission == WidgetPluginContract.PERMISSION_BIND_WIDGET_PLUGIN

            val trustResult = WidgetSignatureVerifier.verifyPluginTrust(
                hostFingerprints = hostFingerprints,
                pluginFingerprints = pluginFingerprints,
                pinnedOfficialFingerprint = pinnedOfficial,
                requiresSignaturePermission = requiresPermission && signatureMatchesSystem,
                permissionMatchesContract = permissionIsSignature,
                isDebugBuild = BuildConfig.DEBUG,
            )

            if (trustResult !is WidgetSignatureVerifier.WidgetTrustResult.Trusted) {
                rejectedCount++
                continue
            }

            val meta = serviceInfo.metaData ?: Bundle.EMPTY
            val widgetId = meta.getString(WidgetPluginContract.META_WIDGET_ID)
                ?.takeIf { it.isNotBlank() } ?: "$pluginPkg:${serviceInfo.name}"
            val fallbackTitle = resolveInfo.loadLabel(pm).toString().trim().ifEmpty { pluginPkg }
            val title = meta.getString(WidgetPluginContract.META_WIDGET_TITLE)
                ?.takeIf { it.isNotBlank() } ?: fallbackTitle
            val sku = meta.getString(WidgetPluginContract.META_WIDGET_SKU)?.takeIf { it.isNotBlank() }
            val authority = meta.getString(WidgetPluginContract.META_WIDGET_PROVIDER_AUTHORITY)
                ?.takeIf { it.isNotBlank() }

            val entitlement = entitlementChecker.checkEntitlement(widgetId, sku)
            val providerSnapshot = if (entitlement == WidgetEntitlementStatus.GRANTED && authority != null) {
                queryProviderSnapshot(authority)
            } else {
                null
            }

            verifiedWidgets.add(
                VerifiedWidgetCardData(
                    widgetId = widgetId,
                    packageName = pluginPkg,
                    title = providerSnapshot?.title ?: title,
                    subtitle = providerSnapshot?.subtitle ?: pluginPkg,
                    primaryValue = providerSnapshot?.primaryValue,
                    clickIntentUri = providerSnapshot?.clickIntentUri,
                    entitlementStatus = entitlement,
                ),
            )
        }

        return WidgetHostState(
            widgets = verifiedWidgets,
            rejectedPluginCount = rejectedCount,
            hostCertVerified = hostVerified,
        )
    }

    private fun queryPluginServices(pm: PackageManager): List<ResolveInfo> {
        val intent = Intent(WidgetPluginContract.ACTION_WIDGET_PLUGIN)
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentServices(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.GET_META_DATA.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentServices(intent, PackageManager.GET_META_DATA)
            }
        }.getOrDefault(emptyList())
    }

    private fun queryProviderSnapshot(authority: String): ProviderSnapshot? {
        return runCatching {
            val uri = Uri.parse("content://$authority/summary")
            appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return null
                val titleIdx = cursor.getColumnIndex(WidgetPluginContract.COLUMN_TITLE)
                val subtitleIdx = cursor.getColumnIndex(WidgetPluginContract.COLUMN_SUBTITLE)
                val valueIdx = cursor.getColumnIndex(WidgetPluginContract.COLUMN_PRIMARY_VALUE)
                val clickIdx = cursor.getColumnIndex(WidgetPluginContract.COLUMN_CLICK_INTENT_URI)

                ProviderSnapshot(
                    title = if (titleIdx >= 0 && !cursor.isNull(titleIdx)) cursor.getString(titleIdx) else null,
                    subtitle = if (subtitleIdx >= 0 && !cursor.isNull(subtitleIdx)) cursor.getString(subtitleIdx) else null,
                    primaryValue = if (valueIdx >= 0 && !cursor.isNull(valueIdx)) cursor.getString(valueIdx) else null,
                    clickIntentUri = if (clickIdx >= 0 && !cursor.isNull(clickIdx)) cursor.getString(clickIdx) else null,
                )
            }
        }.getOrNull()
    }

    private data class ProviderSnapshot(
        val title: String?,
        val subtitle: String?,
        val primaryValue: String?,
        val clickIntentUri: String?,
    )

    companion object {
        /**
         * Fingerprint SHA-256 (hex) do certificado de release PureG Dev — a mesma do
         * auto-updater. Usada como pin quando a env var não está configurada em release.
         */
        const val RELEASE_WIDGET_CERT_SHA256_HEX: String =
            "9b0e8fd9e0d158232584200b66a6d8498e605968112e2d3472e0269adc323263"
    }
}
