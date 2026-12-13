package io.pureg.launcher.feature.apps

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Inventaria aplicações instaladas (Leanback TV e smartphone/sideload) em I/O
 * e mantém a lista sincronizada quando pacotes são instalados, atualizados ou removidos.
 */
class InstalledAppsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _rawApps = MutableStateFlow<List<RawInstalledApp>>(emptyList())
    val rawApps: StateFlow<List<RawInstalledApp>> = _rawApps.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val refreshMutex = Mutex()

    @Volatile
    private var refreshJob: Job? = null

    @Volatile
    private var isReceiverRegistered = false

    @Volatile
    private var hasCompletedInitialScan = false

    @Volatile
    private var lastCompletedScanAtMillis = 0L

    @Volatile
    private var packageEventPending = false

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            packageEventPending = true
            refresh()
        }
    }

    init {
        registerPackageUpdatesReceiver()
        refresh()
    }

    fun refreshIfNeeded(minIntervalMillis: Long = RESUME_REFRESH_MIN_INTERVAL_MS) {
        val elapsedSinceLastScan = System.currentTimeMillis() - lastCompletedScanAtMillis
        val cacheExpired = elapsedSinceLastScan >= minIntervalMillis
        if (!hasCompletedInitialScan || !isReceiverRegistered || packageEventPending || cacheExpired) {
            refresh()
        }
    }

    fun refresh() {
        packageEventPending = false
        refreshJob?.cancel()
        refreshJob = scope.launch {
            refreshMutex.withLock {
                if (!currentCoroutineContext().isActive) return@withLock
                if (_rawApps.value.isEmpty()) {
                    _isLoading.value = true
                }
                val scanned = queryInstalledApps()
                if (!currentCoroutineContext().isActive) return@withLock
                if (scanned == null) {
                    // Falha transitória do PackageManager: preserva a última lista boa
                    // em vez de esvaziar a grelha de apps e os favoritos.
                    _isLoading.value = false
                    return@withLock
                }
                _rawApps.value = scanned
                _isLoading.value = false
                hasCompletedInitialScan = true
                lastCompletedScanAtMillis = System.currentTimeMillis()
            }
        }
    }

    private fun registerPackageUpdatesReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        runCatching {
            // Os broadcasts de pacotes são protegidos pelo sistema (só o sistema os pode
            // emitir), pelo que não é preciso exportar o receiver: RECEIVER_NOT_EXPORTED
            // continua a recebê-los e reduz a superfície de ataque.
            ContextCompat.registerReceiver(
                appContext,
                packageReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }.onSuccess {
            isReceiverRegistered = true
        }
    }

    private fun queryInstalledApps(): List<RawInstalledApp>? {
        val packageManager = appContext.packageManager
        val selfPackage = appContext.packageName

        val leanbackResolved = queryCategoryActivities(packageManager, Intent.CATEGORY_LEANBACK_LAUNCHER)
            ?: return null
        val standardResolved = queryCategoryActivities(packageManager, Intent.CATEGORY_LAUNCHER)
            ?: return null

        val entriesByPackage = LinkedHashMap<String, CandidateEntry>()

        for (info in leanbackResolved) {
            val activityInfo = info.activityInfo ?: continue
            val pkg = activityInfo.packageName
            if (pkg == selfPackage) continue
            entriesByPackage.putIfAbsent(
                pkg,
                CandidateEntry(resolveInfo = info, hasLeanback = true),
            )
        }

        for (info in standardResolved) {
            val activityInfo = info.activityInfo ?: continue
            val pkg = activityInfo.packageName
            if (pkg == selfPackage) continue
            entriesByPackage.putIfAbsent(
                pkg,
                CandidateEntry(resolveInfo = info, hasLeanback = false),
            )
        }

        return entriesByPackage.values.mapNotNull { candidate ->
            val activityInfo = candidate.resolveInfo.activityInfo ?: return@mapNotNull null
            val appInfo = activityInfo.applicationInfo
            val pkg = activityInfo.packageName
            val label = runCatching {
                candidate.resolveInfo.loadLabel(packageManager).toString().trim()
            }.getOrNull().orEmpty().ifEmpty { pkg }

            val hasTvBanner = activityInfo.banner != 0 || appInfo.banner != 0
            val isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            @Suppress("DEPRECATION")
            val isLegacyGame = (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            val appCategoryHint = if (appInfo.category != ApplicationInfo.CATEGORY_UNDEFINED) {
                appInfo.category
            } else if (isLegacyGame) {
                ApplicationInfo.CATEGORY_GAME
            } else {
                -1
            }
            val installer = resolveInstallerPackageName(packageManager, pkg)
            val requestsWriteEpg = requestsWriteEpgPermission(packageManager, pkg)

            RawInstalledApp(
                packageName = pkg,
                activityName = activityInfo.name,
                label = label,
                installerPackageName = installer,
                hasLeanbackLauncher = candidate.hasLeanback,
                hasTvBanner = hasTvBanner,
                isSystemApp = isSystemApp,
                appCategoryHint = appCategoryHint,
                requestsWriteEpgData = requestsWriteEpg,
            )
        }
    }

    private fun requestsWriteEpgPermission(
        packageManager: PackageManager,
        packageName: String,
    ): Boolean {
        val packageInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
            }
        }.getOrNull() ?: return false
        return packageInfo.requestedPermissions?.any { it == WRITE_EPG_DATA_PERMISSION } == true
    }

    private companion object {
        private const val WRITE_EPG_DATA_PERMISSION = "com.android.providers.tv.permission.WRITE_EPG_DATA"
        private const val RESUME_REFRESH_MIN_INTERVAL_MS = 30L * 60L * 1000L
    }

    private fun queryCategoryActivities(
        packageManager: PackageManager,
        category: String,
    ): List<ResolveInfo>? {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(category)
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.queryIntentActivities(intent, 0)
            }
        }.getOrNull()
    }

    private fun resolveInstallerPackageName(
        packageManager: PackageManager,
        packageName: String,
    ): String? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val info = packageManager.getInstallSourceInfo(packageName)
                info.installingPackageName
                    ?: info.initiatingPackageName
                    ?: info.originatingPackageName
            } else {
                @Suppress("DEPRECATION")
                packageManager.getInstallerPackageName(packageName)
            }
        }.getOrNull()
    }

    private data class CandidateEntry(
        val resolveInfo: ResolveInfo,
        val hasLeanback: Boolean,
    )
}
