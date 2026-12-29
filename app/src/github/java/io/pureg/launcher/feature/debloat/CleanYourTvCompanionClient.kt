package io.pureg.launcher.feature.debloat

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.os.IBinder
import io.pureg.cleanyourtv.bridge.ICleanYourTvBridge
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.MainActivity
import io.pureg.launcher.core.system.PackageTrustHelper
import io.pureg.launcher.feature.watchnext.WatchNextAdbCooldownPolicy
import io.pureg.launcher.feature.watchnext.WatchNextAdbResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Cliente seguro da ponte AIDL [ICleanYourTvBridge] para a aplicação companheira **CleanYourTV**.
 * Exige verificação mútua de assinatura SHA-256 e permissão `protectionLevel="signature"` antes
 * de qualquer invocação IPC.
 */
class CleanYourTvCompanionClient(context: Context) {

    private val appContext = context.applicationContext
    private val callMutex = Mutex()
    private val bridgeCallScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _statusFlow = MutableStateFlow(CleanYourTvBridgeStatus())
    val statusFlow: StateFlow<CleanYourTvBridgeStatus> = _statusFlow.asStateFlow()

    @Volatile
    private var persistentConnection: ServiceConnection? = null

    @Volatile
    private var persistentComponent: ComponentName? = null

    @Volatile
    private var persistentBridge: ICleanYourTvBridge? = null

    @Volatile
    private var pendingConnection: CompletableDeferred<IBinder?>? = null

    suspend fun refreshStatus(): CleanYourTvBridgeStatus = withContext(Dispatchers.IO) {
        val inspection = inspectCompanionPackage()
        if (!inspection.status.isReady || inspection.componentName == null) {
            _statusFlow.value = inspection.status
            return@withContext inspection.status
        }

        val updated = invokeBridge(inspection) { bridge ->
            val bundle = bridge.getStatus(appContext.packageName)
            CleanYourTvBridgeParser.mergeStatusBundle(inspection.status, bundle)
        } ?: inspection.status.copy(isConnected = false)

        _statusFlow.value = updated
        updated
    }

    suspend fun grantReadTvListings(): Boolean = withContext(Dispatchers.IO) {
        val inspection = inspectCompanionPackage()
        if (!inspection.status.isReady) {
            _statusFlow.value = inspection.status
            return@withContext false
        }
        val granted = invokeBridge(
            inspection = inspection,
            timeoutMs = BRIDGE_INTERACTIVE_TIMEOUT_MS,
        ) { bridge ->
            bridge.grantReadTvListings(appContext.packageName)
        } ?: false
        refreshStatus()
        granted
    }

    suspend fun repairRecoveryHome(): Boolean = withContext(Dispatchers.IO) {
        val inspection = inspectCompanionPackage()
        if (!inspection.status.isReady) {
            _statusFlow.value = inspection.status
            return@withContext false
        }
        val repaired = invokeBridge(inspection) { bridge ->
            bridge.repairRecoveryHome(appContext.packageName)
        } ?: false
        refreshStatus()
        repaired
    }

    suspend fun queryWatchNext(includeAppChannels: Boolean): WatchNextAdbResult? =
        withContext(Dispatchers.IO) {
            val inspection = inspectCompanionPackage()
            if (!inspection.status.isReady) {
                _statusFlow.value = inspection.status
                return@withContext null
            }
            val bundle = invokeBridge(
                inspection = inspection,
                timeoutMs = BRIDGE_LONG_OPERATION_TIMEOUT_MS,
            ) { bridge ->
                bridge.queryWatchNext(includeAppChannels, appContext.packageName)
            }
            if (bundle != null) {
                CleanYourTvBridgeParser.parseWatchNextBundle(bundle)
            } else {
                WatchNextAdbResult(
                    adbStatus = WatchNextAdbCooldownPolicy.STATUS_TIMEOUT,
                    diagnosticSummary = "CleanYourTV bridge timeout",
                    errorDetails = "WATCH_NEXT_BRIDGE_TIMEOUT",
                )
            }
        }

    suspend fun pinDefaultHome(): Boolean = withContext(Dispatchers.IO) {
        val inspection = inspectCompanionPackage()
        if (!inspection.status.isReady) {
            _statusFlow.value = inspection.status
            return@withContext false
        }
        val component = ComponentName(appContext.packageName, MainActivity::class.java.name)
            .flattenToShortString()
        val pinned = invokeBridge(
            inspection = inspection,
            timeoutMs = BRIDGE_INTERACTIVE_TIMEOUT_MS,
        ) { bridge ->
            bridge.pinDefaultHome(appContext.packageName, component)
        } ?: false
        refreshStatus()
        pinned
    }

    suspend fun restoreStockLauncher(reenableDisabledPackages: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            val inspection = inspectCompanionPackage()
            if (!inspection.status.isReady) {
                _statusFlow.value = inspection.status
                return@withContext false
            }
            val restored = invokeBridge(
                inspection = inspection,
                timeoutMs = BRIDGE_RESTORE_STOCK_TIMEOUT_MS,
            ) { bridge ->
                bridge.restoreStockLauncher(appContext.packageName, reenableDisabledPackages)
            } ?: false
            refreshStatus()
            restored
        }

    suspend fun syncAppearance(profileName: String, dayNightMode: String): Boolean =
        withContext(Dispatchers.IO) {
            val inspection = inspectCompanionPackage()
            if (!inspection.status.isReady) return@withContext false
            val normalizedProfile = CleanYourTvBridgeContract.normalizeProfileName(profileName) ?: profileName
            val normalizedDayNight = CleanYourTvBridgeContract.normalizeDayNightMode(dayNightMode).orEmpty()
            invokeBridge(inspection) { bridge ->
                runCatching {
                    bridge.syncAppearance(appContext.packageName, normalizedProfile, normalizedDayNight)
                }.getOrDefault(false)
            } ?: false
        }

    suspend fun grantRestrictedSettings(): Boolean = withContext(Dispatchers.IO) {
        val inspection = inspectCompanionPackage()
        if (!inspection.status.isReady) {
            _statusFlow.value = inspection.status
            return@withContext false
        }
        invokeBridge(
            inspection = inspection,
            timeoutMs = BRIDGE_INTERACTIVE_TIMEOUT_MS,
        ) { bridge ->
            runCatching {
                bridge.grantRestrictedSettings(appContext.packageName)
            }.getOrDefault(false)
        } ?: false
    }

    suspend fun inspectQuickSync(): CleanYourTvBridgeStatus = withContext(Dispatchers.IO) {
        val status = inspectCompanionPackage().status
        _statusFlow.value = status
        status
    }

    suspend fun buildOpenPanelIntent(
        initialTab: String = CleanYourTvBridgeContract.TAB_OVERVIEW,
        themeProfile: String? = null,
        themeMode: String? = null,
        languageTag: String? = null,
        ultraLight: Boolean? = null,
    ): Intent? = withContext(Dispatchers.IO) {
        val status = inspectQuickSync()
        val pkg = status.companionPackage ?: return@withContext null
        if (!status.isTrusted) return@withContext null
        val normalizedProfile = themeProfile?.let {
            CleanYourTvBridgeContract.normalizeProfileName(it) ?: it
        }
        val normalizedThemeMode = themeMode?.let {
            CleanYourTvBridgeContract.normalizeDayNightMode(it)
        }
        Intent(CleanYourTvBridgeContract.ACTION_OPEN_PANEL).apply {
            setPackage(pkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(CleanYourTvBridgeContract.EXTRA_HOST_PACKAGE, appContext.packageName)
            putExtra(CleanYourTvBridgeContract.EXTRA_INITIAL_TAB, initialTab)
            if (!normalizedProfile.isNullOrBlank()) {
                putExtra(CleanYourTvBridgeContract.EXTRA_THEME_PROFILE, normalizedProfile)
            }
            if (!normalizedThemeMode.isNullOrBlank()) {
                putExtra(CleanYourTvBridgeContract.EXTRA_THEME_MODE, normalizedThemeMode)
            }
            if (!languageTag.isNullOrBlank()) {
                putExtra(CleanYourTvBridgeContract.EXTRA_LANGUAGE_TAG, languageTag)
            }
            if (ultraLight != null) {
                putExtra(CleanYourTvBridgeContract.EXTRA_ULTRA_LIGHT, ultraLight)
            }
        }
    }

    private fun inspectCompanionPackage(): CompanionInspection {
        val pm = appContext.packageManager
        val services = queryBridgeServices(pm)
        val matchedResolve = CleanYourTvBridgeContract.COMPANION_PACKAGES.firstNotNullOfOrNull { pkg ->
            services.firstOrNull { it.serviceInfo?.packageName == pkg }
        }

        if (matchedResolve == null) {
            val installedPkg = CleanYourTvBridgeContract.COMPANION_PACKAGES.firstOrNull { pkg ->
                runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
            }
            if (installedPkg == null) {
                return CompanionInspection(
                    status = CleanYourTvBridgeStatus(isInstalled = false),
                    componentName = null,
                )
            }
            return CompanionInspection(
                status = CleanYourTvBridgeStatus(
                    isInstalled = true,
                    isTrusted = false,
                    companionPackage = installedPkg,
                    trustError = PackageTrustHelper.SignatureTrustResult.RejectedMissingSignaturePermission,
                ),
                componentName = null,
            )
        }

        val serviceInfo = matchedResolve.serviceInfo
        val pkg = serviceInfo.packageName
        val permissionProtected = PackageTrustHelper.isPermissionSignatureProtected(
            pm = pm,
            permissionName = CleanYourTvBridgeContract.PERMISSION_BRIDGE_SERVICE,
        )
        val hostFingerprints = PackageTrustHelper.readPackageSha256Fingerprints(
            pm = pm,
            packageName = appContext.packageName,
        )
        val companionFingerprints = PackageTrustHelper.readPackageSha256Fingerprints(
            pm = pm,
            packageName = pkg,
        )

        val trustResult = PackageTrustHelper.verifySignatureTrust(
            hostFingerprints = hostFingerprints,
            partnerFingerprints = companionFingerprints,
            pinnedOfficialFingerprint = if (BuildConfig.DEBUG) null else BuildConfig.OFFICIAL_WIDGET_CERT_SHA256,
            requiresSignaturePermission =
                serviceInfo.permission == CleanYourTvBridgeContract.PERMISSION_BRIDGE_SERVICE,
            permissionMatchesContract = permissionProtected,
            isDebugBuild = BuildConfig.DEBUG,
        )

        val pkgInfo = runCatching { pm.getPackageInfo(pkg, 0) }.getOrNull()
        val versionName = pkgInfo?.versionName.orEmpty()
        val versionCode = if (pkgInfo == null) {
            0L
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.versionCode.toLong()
        }

        val isTrusted = trustResult is PackageTrustHelper.SignatureTrustResult.Trusted
        return CompanionInspection(
            status = CleanYourTvBridgeStatus(
                isInstalled = true,
                isTrusted = isTrusted,
                companionPackage = pkg,
                companionVersionName = versionName,
                companionVersionCode = versionCode,
                trustError = if (isTrusted) null else trustResult,
                matchedFingerprint = (trustResult as? PackageTrustHelper.SignatureTrustResult.Trusted)
                    ?.matchedFingerprint,
            ),
            componentName = if (isTrusted) ComponentName(pkg, serviceInfo.name) else null,
        )
    }

    private fun queryBridgeServices(pm: PackageManager): List<ResolveInfo> {
        val intent = Intent(CleanYourTvBridgeContract.ACTION_BRIDGE_SERVICE)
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

    private suspend fun <T> invokeBridge(
        inspection: CompanionInspection,
        timeoutMs: Long = BRIDGE_CALL_TIMEOUT_MS,
        block: (ICleanYourTvBridge) -> T,
    ): T? {
        val component = inspection.componentName ?: return null
        return callMutex.withLock {
            withTimeoutOrNull(timeoutMs) {
                val bridge = ensureBridge(component) ?: return@withTimeoutOrNull null
                val callDeferred = bridgeCallScope.async {
                    runCatching { block(bridge) }.getOrNull()
                }
                try {
                    callDeferred.await()
                } finally {
                    callDeferred.cancel()
                }
            }
        }
    }

    private fun closeConnection() {
        val connection = persistentConnection
        persistentConnection = null
        persistentComponent = null
        persistentBridge = null
        val pending = pendingConnection
        pendingConnection = null
        if (pending != null && pending.isActive) {
            pending.complete(null)
        }
        if (connection != null) {
            runCatching { appContext.unbindService(connection) }
        }
    }

    private suspend fun ensureBridge(component: ComponentName): ICleanYourTvBridge? {
        val cachedBridge = persistentBridge
        if (persistentComponent == component && cachedBridge != null) {
            val binder = cachedBridge.asBinder()
            if (binder != null && binder.isBinderAlive) {
                return cachedBridge
            }
        }
        closeConnection()
        val deferred = CompletableDeferred<IBinder?>()
        pendingConnection = deferred
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                persistentBridge = service?.let { ICleanYourTvBridge.Stub.asInterface(it) }
                if (deferred.isActive) deferred.complete(service)
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                persistentBridge = null
                if (persistentConnection === this) {
                    persistentConnection = null
                    persistentComponent = null
                }
                if (deferred.isActive) deferred.complete(null)
            }

            override fun onBindingDied(name: ComponentName?) {
                persistentBridge = null
                if (persistentConnection === this) {
                    persistentConnection = null
                    persistentComponent = null
                }
                if (deferred.isActive) deferred.complete(null)
            }

            override fun onNullBinding(name: ComponentName?) {
                persistentBridge = null
                if (persistentConnection === this) {
                    persistentConnection = null
                    persistentComponent = null
                }
                if (deferred.isActive) deferred.complete(null)
            }
        }
        persistentConnection = connection
        persistentComponent = component
        val bindIntent = Intent(CleanYourTvBridgeContract.ACTION_BRIDGE_SERVICE).apply {
            setComponent(component)
        }
        val bound = runCatching {
            appContext.bindService(bindIntent, connection, Context.BIND_AUTO_CREATE)
        }.getOrDefault(false)
        if (!bound) {
            closeConnection()
            return null
        }
        val binder = try {
            deferred.await()
        } catch (cancellation: CancellationException) {
            if (pendingConnection === deferred) pendingConnection = null
            closeConnection()
            throw cancellation
        }
        if (pendingConnection === deferred) pendingConnection = null
        if (binder == null) {
            closeConnection()
            return null
        }
        val bridge = ICleanYourTvBridge.Stub.asInterface(binder)
        if (bridge == null) {
            closeConnection()
            return null
        }
        persistentBridge = bridge
        return bridge
    }

    private data class CompanionInspection(
        val status: CleanYourTvBridgeStatus,
        val componentName: ComponentName?,
    )

    companion object {
        internal const val BRIDGE_CALL_TIMEOUT_MS = 6_000L
        internal const val BRIDGE_INTERACTIVE_TIMEOUT_MS = 30_000L
        internal const val BRIDGE_RESTORE_STOCK_TIMEOUT_MS = 35_000L
        internal const val BRIDGE_LONG_OPERATION_TIMEOUT_MS = 35_000L
    }
}
