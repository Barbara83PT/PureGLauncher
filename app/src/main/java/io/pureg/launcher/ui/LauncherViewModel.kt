package io.pureg.launcher.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.pureg.launcher.AppContainer
import io.pureg.launcher.R
import io.pureg.launcher.core.coroutines.runSuspendCatching
import io.pureg.launcher.core.device.DeviceDetectionSignals
import io.pureg.launcher.core.device.DeviceFormFactor
import io.pureg.launcher.core.device.DeviceFormFactorState
import io.pureg.launcher.core.performance.DeviceMemoryMonitor
import io.pureg.launcher.core.performance.DeviceMemoryProfile
import io.pureg.launcher.core.performance.MemoryProfileMode
import io.pureg.launcher.core.preferences.LauncherPreferences
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import io.pureg.launcher.core.system.LocaleHelper
import io.pureg.launcher.core.wallpaper.StaticWallpaperStyle
import io.pureg.launcher.core.wallpaper.WallpaperSpec
import io.pureg.launcher.feature.apps.AppCategory
import io.pureg.launcher.feature.apps.AppFolder
import io.pureg.launcher.feature.apps.AppIconMetrics
import io.pureg.launcher.feature.apps.AppIconShape
import io.pureg.launcher.feature.apps.AppIconSize
import io.pureg.launcher.feature.apps.AppIconStyleResolver
import io.pureg.launcher.feature.apps.AppOrganizer
import io.pureg.launcher.feature.apps.AppSourceClassifier
import io.pureg.launcher.feature.apps.AppsFilterOption
import io.pureg.launcher.feature.apps.AppsSortOrder
import io.pureg.launcher.feature.apps.AppsViewMode
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.feature.apps.RawInstalledApp
import io.pureg.launcher.feature.debloat.DebloatCapability
import io.pureg.launcher.feature.homebutton.HomeButtonConfig
import io.pureg.launcher.feature.homebutton.AccessibilityServiceState
import io.pureg.launcher.feature.homebutton.PureGHomeAccessibilityService
import io.pureg.launcher.feature.homebutton.resolveAccessibilityServiceState
import io.pureg.launcher.feature.media.NowPlayingState
import io.pureg.launcher.feature.personalmessage.ParsedPersonalMessageFeed
import io.pureg.launcher.feature.personalmessage.PersonalMessageParser
import io.pureg.launcher.feature.personalmessage.PersonalMessageSyncStatus
import io.pureg.launcher.feature.personalmessage.PersonalMessageUiState
import io.pureg.launcher.feature.screensaver.ScreensaverConfig
import io.pureg.launcher.feature.updater.StartupUpdateNotice
import io.pureg.launcher.feature.wallpaper.data.CustomPhotoProcessor
import io.pureg.launcher.feature.wallpaper.data.LocalPhotoUploadServer
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.feature.wallpaper.data.UploadServerState
import io.pureg.launcher.feature.wallpaper.data.WeatherSyncWorker
import io.pureg.launcher.feature.wallpaper.domain.CustomPhotoWeatherIntensity
import io.pureg.launcher.feature.wallpaper.domain.LocalAstronomyCalculator
import io.pureg.launcher.feature.wallpaper.domain.SkyMotionMode
import io.pureg.launcher.feature.wallpaper.domain.WallpaperSourceMode
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.WallpaperPreviewOverride
import io.pureg.launcher.feature.wallpaper.ui.DynamicWallpaperUiState
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.feature.watchnext.ContinueWatchingItem
import io.pureg.launcher.feature.watchnext.ContinueWatchingMerger
import io.pureg.launcher.feature.watchnext.ContinueWatchingSourceType
import io.pureg.launcher.feature.watchnext.SimklContinueWatchingSource
import io.pureg.launcher.feature.watchnext.SimklPlaybackResolver
import io.pureg.launcher.feature.watchnext.SimklPlaybackTarget
import io.pureg.launcher.feature.watchnext.SimklSyncOutcome
import io.pureg.launcher.feature.watchnext.TmdbEnrichmentClient
import io.pureg.launcher.feature.watchnext.TmdbPosterBatchPlanner
import io.pureg.launcher.feature.watchnext.WatchNextMapper
import io.pureg.launcher.feature.watchnext.toContinueWatchingItem
import io.pureg.launcher.feature.watchnext.WatchNextCardFormat
import io.pureg.launcher.feature.watchnext.WatchNextProgramItem
import io.pureg.launcher.feature.watchnext.WatchNextRepository
import io.pureg.launcher.feature.watchnext.WatchNextServiceCandidate
import io.pureg.launcher.feature.watchnext.WatchNextServiceSettingItem
import io.pureg.launcher.feature.watchnext.WatchNextServiceShelf
import io.pureg.launcher.feature.watchnext.WatchNextUiData
import io.pureg.launcher.feature.weather.OpenMeteoParser
import io.pureg.launcher.feature.weather.WeatherDetailUiState
import io.pureg.launcher.feature.weather.WeatherState
import kotlin.math.roundToInt
import io.pureg.launcher.ui.navigation.LauncherDestination
import io.pureg.launcher.ui.navigation.SettingsSection
import io.pureg.launcher.ui.theme.ExpressiveVisualConfig
import io.pureg.launcher.ui.theme.GlassDayNightMode
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.NothingDotDensity
import io.pureg.launcher.ui.theme.liquidGlassDayPeriod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicBoolean

enum class AppTileSource {
    HOME_FAVORITES,
    APPS_GRID,
}

@Immutable
data class SettingsNavigationTarget(
    val section: SettingsSection,
    val focusDetailPanel: Boolean = false,
    val openAboutModal: Boolean = false,
    val nonce: Long = 0L,
)

@Immutable
data class AppContextMenuTarget(
    val app: InstalledApp,
    val source: AppTileSource,
)

@Immutable
data class AppMoveModeState(
    val packageName: String,
    val label: String,
    val source: AppTileSource,
)

@Immutable
data class AppInteractionState(
    val contextMenuTarget: AppContextMenuTarget? = null,
    val moveFolderTarget: InstalledApp? = null,
    val moveModeState: AppMoveModeState? = null,
    val settingsNavigationTarget: SettingsNavigationTarget? = null,
)

@Immutable
sealed interface SimklManualSyncState {
    data object Idle : SimklManualSyncState
    data object Syncing : SimklManualSyncState
    data class Success(val itemCount: Int, val syncedAtMillis: Long) : SimklManualSyncState
    data object NotConnected : SimklManualSyncState
    data object MissingClientId : SimklManualSyncState
    data class Error(val httpCode: Int? = null, val detail: String? = null) : SimklManualSyncState
}

@Immutable
data class LauncherUiState(
    val currentDestination: LauncherDestination,
    val memoryProfile: DeviceMemoryProfile,
    val visualConfig: ExpressiveVisualConfig,
    val formFactorState: DeviceFormFactorState,
    val wallpaperSpec: WallpaperSpec,
    val dynamicWallpaperUiState: DynamicWallpaperUiState = DynamicWallpaperUiState(),
    val selectedLanguageTag: String,
    val menuThemeMode: MenuThemeMode,
    val nothingDotDensity: NothingDotDensity = NothingDotDensity.FINE,
    val nothingDotMatrixClockEnabled: Boolean = true,
    val glassDayNightMode: GlassDayNightMode = GlassDayNightMode.AUTO,
    val dayPeriod: DayPeriod = DayPeriod.DAY,
    val appIconShape: AppIconShape,
    val appIconSize: AppIconSize,
    val appIconMetrics: AppIconMetrics,
    val dominantIconAccentEnabled: Boolean = true,
    val showHomeAppLabels: Boolean = true,
    /** Falha de cifragem de token (fail-closed); `0` = sem falha pendente de feedback. */
    val tokenEncryptErrorNonce: Int = 0,
    /** Fallback por foto personalizada inválida/removida; `0` = sem aviso pendente. */
    val customPhotoFallbackErrorNonce: Int = 0,
    val mediaIslandEnabled: Boolean = true,
    val topBarVpnBadgeEnabled: Boolean = true,
    val expressiveFocusScaleEnabled: Boolean = true,
    val staticWallpaperStyle: StaticWallpaperStyle = StaticWallpaperStyle.SYSTEM_THEME,
    val debloatCapability: DebloatCapability,
    val favoriteApps: List<InstalledApp>,
    val allVisibleApps: List<InstalledApp>,
    val appsByCategory: Map<AppCategory, List<InstalledApp>>,
    val customAppOrder: List<String>,
    val appsViewMode: AppsViewMode,
    val appsSortOrder: AppsSortOrder,
    val appLaunchCounts: Map<String, Int>,
    val appFolders: List<AppFolder>,
    val isLoadingApps: Boolean,
    /**
     * `true` apenas após a 1.ª emissão real das preferências de favoritos (DataStore)
     * e conclusão do 1.º varrimento do catálogo de apps instaladas — evita o flash
     * transitório de «Sem Aplicações Fixadas» no arranque a frio.
     */
    val isFavoritesLoaded: Boolean = false,
    val contextMenuTarget: AppContextMenuTarget?,
    val moveFolderTarget: InstalledApp?,
    val moveModeState: AppMoveModeState?,
    val settingsNavigationTarget: SettingsNavigationTarget?,
    val weatherState: WeatherState,
    val personalMessageState: PersonalMessageUiState,
    val nowPlaying: NowPlayingState?,
    val isMediaListenerEnabled: Boolean,
    val watchNextData: WatchNextUiData,
    val watchNextShelves: List<WatchNextServiceShelf>,
    val watchNextServices: List<WatchNextServiceSettingItem>,
    val watchNextIncludeAppChannels: Boolean,
    val continueWatchingHeroEnabled: Boolean = true,
    val watchNextBackdropEdgeToEdge: Boolean = true,
    val watchNextCardFormat: WatchNextCardFormat = WatchNextCardFormat.LANDSCAPE,
    val tmdbReadAccessToken: String = "",
    val tmdbEnrichmentEnabled: Boolean = true,
    /** Verdadeiro quando o token TMDB foi rejeitado (401/403) e o circuito está aberto. */
    val tmdbAuthRejected: Boolean = false,
    val isSimklConnected: Boolean = false,
    val simklPlaybackTarget: SimklPlaybackTarget = SimklPlaybackTarget.AUTO,
    val simklManualSyncState: SimklManualSyncState = SimklManualSyncState.Idle,
    val continueWatchingItems: List<ContinueWatchingItem> = emptyList(),
    val watchNextPosterUrls: Map<String, String> = emptyMap(),
    val autoCheckUpdatesOnStartup: Boolean = true,
    val startupUpdateNotice: StartupUpdateNotice = StartupUpdateNotice(),
    val screensaverConfig: ScreensaverConfig,
    val homeButtonConfig: HomeButtonConfig,
    val onboardingCompleted: Boolean = true,
    val accessibilityDisclosureDeclined: Boolean = false,
    val orbitBucketMillis: Long = AppsCatalogLogic.quantizeOrbitBucketMillis(System.currentTimeMillis()),
)

internal object AppsCatalogLogic {
    const val ORBIT_BUCKET_MILLIS = LocalAstronomyCalculator.TEN_MINUTE_BUCKET_MILLIS

    data class AppsPolicyKey(
        val favoritePackages: List<String>,
        val hiddenPackages: Set<String>,
        val appsSortOrder: AppsSortOrder,
        val customAppOrder: List<String>,
        val appLaunchCounts: Map<String, Int>,
    )

    data class AppsCatalogSnapshot(
        val classifiedApps: List<InstalledApp>,
        val appsByPackage: Map<String, InstalledApp>,
        val favoriteApps: List<InstalledApp>,
        val allVisibleApps: List<InstalledApp>,
        val appsByCategory: Map<AppCategory, List<InstalledApp>>,
    )

    fun quantizeOrbitBucketMillis(clockMillis: Long): Long =
        LocalAstronomyCalculator.quantizeToTenMinuteBucket(clockMillis)

    fun isFavoritesCatalogReady(
        hasPreferencesLoaded: Boolean,
        hasCompletedInitialAppsScan: Boolean,
        isLoadingApps: Boolean,
    ): Boolean = hasPreferencesLoaded && hasCompletedInitialAppsScan && !isLoadingApps

    fun policyKeyFrom(prefs: LauncherPreferences): AppsPolicyKey = AppsPolicyKey(
        favoritePackages = prefs.favoritePackages,
        hiddenPackages = prefs.hiddenPackages,
        appsSortOrder = prefs.appsSortOrder,
        customAppOrder = prefs.customAppOrder,
        appLaunchCounts = prefs.appLaunchCounts,
    )

    fun buildCatalogSnapshot(
        rawApps: List<RawInstalledApp>,
        policy: AppsPolicyKey,
    ): AppsCatalogSnapshot {
        val favoriteSet = policy.favoritePackages.toHashSet()
        val classifiedApps = rawApps.map { raw ->
            val isHidden = raw.packageName in policy.hiddenPackages
            val category = AppSourceClassifier.classify(
                isHidden = isHidden,
                hasLeanbackLauncher = raw.hasLeanbackLauncher,
                installerPackageName = raw.installerPackageName,
                isSystemApp = raw.isSystemApp,
            )
            val functionalCategory = AppOrganizer.classifyFunctionalCategory(
                sourceCategory = category,
                packageName = raw.packageName,
                label = raw.label,
                appCategoryHint = raw.appCategoryHint,
            )
            InstalledApp(
                packageName = raw.packageName,
                activityName = raw.activityName,
                label = raw.label,
                installerPackageName = raw.installerPackageName,
                hasLeanbackLauncher = raw.hasLeanbackLauncher,
                hasTvBanner = raw.hasTvBanner,
                isSystemApp = raw.isSystemApp,
                category = category,
                isFavorite = raw.packageName in favoriteSet && !isHidden,
                isHidden = isHidden,
                functionalCategory = functionalCategory,
                launchCount = policy.appLaunchCounts[raw.packageName] ?: 0,
                appCategoryHint = raw.appCategoryHint,
                requestsWriteEpgData = raw.requestsWriteEpgData,
            )
        }
        val appsByPackage = classifiedApps.associateBy { it.packageName }
        val favoriteApps = policy.favoritePackages.mapNotNull { pkg ->
            appsByPackage[pkg]?.takeIf { !it.isHidden }
        }
        val allVisibleApps = AppOrganizer.sortApps(
            apps = classifiedApps.filterNot { it.isHidden },
            sortOrder = policy.appsSortOrder,
            customOrder = policy.customAppOrder,
            launchCounts = policy.appLaunchCounts,
        )
        val grouped = classifiedApps.groupBy { it.category }
        val appsByCategory = AppCategory.entries.associateWith { category ->
            AppOrganizer.sortApps(
                apps = grouped[category].orEmpty(),
                sortOrder = policy.appsSortOrder,
                customOrder = policy.customAppOrder,
                launchCounts = policy.appLaunchCounts,
            )
        }
        return AppsCatalogSnapshot(
            classifiedApps = classifiedApps,
            appsByPackage = appsByPackage,
            favoriteApps = favoriteApps,
            allVisibleApps = allVisibleApps,
            appsByCategory = appsByCategory,
        )
    }
}

class LauncherViewModel(
    private val container: AppContainer,
) : ViewModel() {

    private val currentDestination = MutableStateFlow(LauncherDestination.HOME)
    val activeDestinationFlow: StateFlow<LauncherDestination> = currentDestination.asStateFlow()
    private val activeDateFlow = MutableStateFlow(LocalDate.now())
    private val interactionState = MutableStateFlow(AppInteractionState())
    private val tokenEncryptErrorNonceFlow = MutableStateFlow(0)
    private val customPhotoFallbackErrorNonceFlow = MutableStateFlow(0)
    private val systemStatusTick = MutableStateFlow(0L)
    private val wallpaperClockTickMillis = MutableStateFlow(System.currentTimeMillis())
    val clockTickMillisFlow: StateFlow<Long> = wallpaperClockTickMillis.asStateFlow()
    private val orbitBucketFlow = wallpaperClockTickMillis
        .map { AppsCatalogLogic.quantizeOrbitBucketMillis(it) }
        .distinctUntilChanged()
    private val wallpaperPreviewOverride = MutableStateFlow(WallpaperPreviewOverride())
    @Volatile
    private var latestSimklToken: String = ""
    private val simklSource by lazy {
        SimklContinueWatchingSource(
            context = container.applicationContext,
            clientIdProvider = { BuildConfig.SIMKL_CLIENT_ID },
            accessTokenProvider = { latestSimklToken },
            appVersionProvider = { BuildConfig.VERSION_NAME },
        )
    }
    private val tmdbEnrichmentClient by lazy {
        TmdbEnrichmentClient(container.applicationContext)
    }
    private val simklItemsFlow = MutableStateFlow<List<ContinueWatchingItem>>(emptyList())
    private val simklManualSyncStateFlow = MutableStateFlow<SimklManualSyncState>(SimklManualSyncState.Idle)
    private val enrichedPosterUrlsFlow = MutableStateFlow<Map<String, String>>(emptyMap())
    private val _weatherDetailState = MutableStateFlow(WeatherDetailUiState())
    val weatherDetailState: StateFlow<WeatherDetailUiState> = _weatherDetailState.asStateFlow()
    private data class ExtendedForecastCache(
        val lat: Double,
        val lon: Double,
        val atMillis: Long,
        val forecast: OpenMeteoClient.ExtendedWeatherForecast,
    )

    @Volatile
    private var cachedExtendedSnapshot: ExtendedForecastCache? = null
    private var weatherDetailJob: Job? = null
    private var citySearchJob: Job? = null
    private var resumeSyncJob: Job? = null
    private val simklSyncMutex = Mutex()
    private val moveMutex = Mutex()
    private val hardwareStateFlow = MutableStateFlow(
        DeviceFormFactor.BOX to DeviceDetectionSignals(
            hasLiveTvFeature = false,
            hasHardwareTvInputs = false,
            hardwareInputCount = 0,
            hasOemTvSystemPackage = false,
            matchedKnownBoxDevice = false,
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            device = Build.DEVICE.orEmpty(),
        ),
    )
    private val memorySnapshotFlow = MutableStateFlow(
        DeviceMemoryMonitor.MemorySnapshot(
            isSystemLowRam = false,
            totalRamBytes = 0L,
        ),
    )

    init {
        viewModelScope.launch(Dispatchers.IO + container.coroutineExceptionHandler) {
            memorySnapshotFlow.value = container.memoryMonitor.readSnapshot()
            val prefs = runSuspendCatching { container.preferencesRepository.preferences.first() }.getOrNull()
            if (prefs != null && prefs.simklAccessToken.isNotBlank()) {
                val initialToken = prefs.simklAccessToken
                latestSimklToken = initialToken
                val cached = runSuspendCatching { simklSource.loadCachedItems() }.getOrDefault(emptyList())
                if (cached.isNotEmpty()) {
                    simklSyncMutex.withLock {
                        if (latestSimklToken == initialToken && simklItemsFlow.value.isEmpty()) {
                            simklItemsFlow.value = cached
                        }
                    }
                }
            }
        }
    }

    private val runtimeEnvFlow = combine(
        hardwareStateFlow,
        memorySnapshotFlow,
    ) { hardware, snapshot ->
        hardware to snapshot
    }

    private val appsPolicyFlow = container.preferencesRepository.preferences
        .map { prefs -> AppsCatalogLogic.policyKeyFrom(prefs) }
        .distinctUntilChanged()

    private val appsCatalogUiFlow = combine(
        container.installedAppsRepository.rawApps,
        appsPolicyFlow,
    ) { rawApps, policy ->
        AppsCatalogLogic.buildCatalogSnapshot(rawApps = rawApps, policy = policy)
    }

    private val appsLoadStatusFlow = combine(
        container.installedAppsRepository.isLoading,
        container.installedAppsRepository.hasCompletedInitialScanFlow,
    ) { isLoading, hasCompletedInitialScan ->
        AppsLoadStatus(
            isLoading = isLoading,
            hasCompletedInitialScan = hasCompletedInitialScan,
        )
    }

    private val coreStateFlow = combine(
        currentDestination,
        container.preferencesRepository.preferences,
        appsLoadStatusFlow,
        appsCatalogUiFlow,
        interactionState,
        tokenEncryptErrorNonceFlow,
        customPhotoFallbackErrorNonceFlow,
    ) { values ->
        val destination = values[0] as LauncherDestination
        val prefs = values[1] as LauncherPreferences
        val appsLoadStatus = values[2] as AppsLoadStatus
        val catalog = values[3] as AppsCatalogLogic.AppsCatalogSnapshot
        val interaction = values[4] as AppInteractionState
        val tokenEncryptErrorNonce = values[5] as Int
        val customPhotoFallbackErrorNonce = values[6] as Int
        CoreSnapshot(
            destination = destination,
            prefs = prefs,
            wallpaperSpec = WallpaperSpec.DEFAULT_STATIC_GRADIENT,
            isLoadingApps = appsLoadStatus.isLoading,
            isFavoritesLoaded = AppsCatalogLogic.isFavoritesCatalogReady(
                hasPreferencesLoaded = true,
                hasCompletedInitialAppsScan = appsLoadStatus.hasCompletedInitialScan,
                isLoadingApps = appsLoadStatus.isLoading,
            ),
            catalog = catalog,
            interaction = interaction,
            tokenEncryptErrorNonce = tokenEncryptErrorNonce,
            customPhotoFallbackErrorNonce = customPhotoFallbackErrorNonce,
        )
    }

    private val personalMessageSnapshotFlow = combine(
        container.personalMessageRepository.parsedFeed,
        container.personalMessageRepository.syncStatus,
        activeDateFlow,
    ) { feed, syncStatus, activeDate ->
        PersonalMessageSnapshot(
            feed = feed,
            syncStatus = syncStatus,
            activeDate = activeDate,
        )
    }

    private val mediaAndContentFlow = combine(
        personalMessageSnapshotFlow,
        container.nowPlayingRepository.nowPlaying,
        container.nowPlayingRepository.isListenerPermissionGranted,
        container.watchNextRepository.data,
        simklItemsFlow,
        simklManualSyncStateFlow,
        container.updaterGateway.startupNotice,
    ) { values ->
        val personalMessage = values[0] as PersonalMessageSnapshot
        val nowPlaying = values[1] as NowPlayingState?
        val listenerEnabled = values[2] as Boolean
        val watchNext = values[3] as WatchNextUiData
        @Suppress("UNCHECKED_CAST")
        val simklItems = values[4] as List<ContinueWatchingItem>
        val simklSyncState = values[5] as SimklManualSyncState
        val startupNotice = values[6] as StartupUpdateNotice
        MediaContentSnapshot(
            personalMessage = personalMessage,
            nowPlaying = nowPlaying,
            isMediaListenerEnabled = listenerEnabled,
            watchNextData = watchNext,
            simklItems = simklItems,
            simklManualSyncState = simklSyncState,
            startupUpdateNotice = startupNotice,
        )
    }

    private val systemModulesFlow = combine(
        PureGHomeAccessibilityService.isConnected,
        systemStatusTick,
    ) { isAccessibilityConnected, _ ->
        val resolvedHomePkg = container.homeButtonManager.resolveDefaultHomePackage()
        // Três estados reais: DISABLED / LISTED_ZOMBIE (após update do APK) / RUNNING.
        val accessibilityState = resolveAccessibilityServiceState(
            listedInSettings = container.homeButtonManager.isServiceListedInSettings(),
            masterEnabled = container.homeButtonManager.isAccessibilityMasterEnabled(),
            runtimeConnected = isAccessibilityConnected,
            resolvedHomeIsPureG = resolvedHomePkg == container.homeButtonManager.serviceComponent().packageName,
        )
        val isHomeServiceEnabled = accessibilityState == AccessibilityServiceState.RUNNING
        SystemModulesSnapshot(
            isDreamSelected = container.screensaverManager.isSelectedAsSystemDream(),
            isHomeServiceEnabled = isHomeServiceEnabled,
            resolvedHomePackage = resolvedHomePkg,
            accessibilityState = accessibilityState,
            isRestrictedSettingsBlocked = false,
        )
    }.flowOn(Dispatchers.IO)

    private val wallpaperControlFlow = combine(
        orbitBucketFlow,
        wallpaperPreviewOverride,
        container.dynamicWallpaperRepository.isSyncing,
        container.dynamicWallpaperRepository.isSearchingCities,
    ) { orbitBucketMillis, previewOverride, isSyncing, isSearching ->
        WallpaperControlSnapshot(
            orbitBucketMillis = orbitBucketMillis,
            previewOverride = previewOverride,
            isSyncing = isSyncing,
            isSearchingCities = isSearching,
        )
    }

    private val wallpaperStateFlow = combine(
        wallpaperControlFlow,
        container.dynamicWallpaperRepository.lastSyncError,
        container.dynamicWallpaperRepository.citySearchResults,
        container.dynamicWallpaperRepository.citySearchError,
    ) { ctrl, lastError, cityResults, citySearchError ->
        WallpaperRepoSnapshot(
            control = ctrl,
            lastSyncError = lastError,
            citySearchResults = cityResults,
            citySearchError = citySearchError,
        )
    }

    val uiState: StateFlow<LauncherUiState> = combine(
        coreStateFlow,
        mediaAndContentFlow,
        systemModulesFlow,
        wallpaperStateFlow,
        runtimeEnvFlow,
    ) { core, mediaContent, systemModules, wallpaperSnapshot, (detectedHardware, memorySnapshot) ->
        val prefs = core.prefs
        val memoryProfile = DeviceMemoryProfile.evaluate(
            isSystemLowRam = memorySnapshot.isSystemLowRam,
            totalRamBytes = memorySnapshot.totalRamBytes,
            memoryMode = prefs.memoryProfileMode,
        )
        val visualConfig = ExpressiveVisualConfig.evaluate(
            memoryProfile = memoryProfile,
        )
        val formFactorState = DeviceFormFactorState(
            detected = detectedHardware.first,
            signals = detectedHardware.second,
        )

        val catalog = core.catalog
        val favoriteSet = prefs.favoritePackages.toHashSet()
        val classifiedApps = catalog.classifiedApps
        val appsByPackage = catalog.appsByPackage
        val favoriteApps = catalog.favoriteApps
        val allVisibleApps = catalog.allVisibleApps
        val appsByCategory = catalog.appsByCategory

        val selfPkg = container.applicationContext.packageName
        val serviceCandidates = classifiedApps.map { app ->
            WatchNextServiceCandidate(
                packageName = app.packageName,
                appLabel = app.label,
                activityName = app.activityName,
                hasTvBanner = app.hasTvBanner,
                requestsWriteEpgData = app.requestsWriteEpgData,
                isVideoCategory = app.appCategoryHint == ApplicationInfo.CATEGORY_VIDEO,
            )
        }
        val serviceCandidatesByPackage = serviceCandidates.associateBy { it.packageName }
        val watchNextServices = WatchNextMapper.buildDetectedServices(
            installedCandidates = serviceCandidates,
            providerMetaByPackage = mediaContent.watchNextData.providerServiceMeta,
            disabledPackages = prefs.disabledWatchNextPackages,
            selfPackageName = selfPkg,
        )
        val baseWatchNextShelves = WatchNextMapper.buildServiceShelves(
            watchNextItems = mediaContent.watchNextData.watchNextItems,
            previewChannelItems = mediaContent.watchNextData.previewItems,
            includePreviewFallback = prefs.watchNextIncludeAppChannels,
            disabledPackages = prefs.disabledWatchNextPackages,
            serviceCandidatesByPackage = serviceCandidatesByPackage,
            providerMetaByPackage = mediaContent.watchNextData.providerServiceMeta,
            selfPackageName = selfPkg,
        )
        latestSimklToken = prefs.simklAccessToken
        val watchNextMapped = mediaContent.watchNextData.items.map { it.toContinueWatchingItem() }
        val activeSimkl = if (prefs.simklAccessToken.isNotBlank()) {
            mediaContent.simklItems
        } else {
            emptyList()
        }
        val mergedContinueWatching = ContinueWatchingMerger.merge(watchNextMapped, activeSimkl)
        val existingWatchNextIds = baseWatchNextShelves
            .asSequence()
            .flatMap { it.items.asSequence() }
            .map { it.id }
            .toSet()
        val simklOnlyItems = mergedContinueWatching.filter {
            it.source == io.pureg.launcher.feature.watchnext.ContinueWatchingSourceType.SIMKL &&
                it.id !in existingWatchNextIds
        }
        val simklDisabled = "com.simkl.lists" in prefs.disabledWatchNextPackages
        val watchNextShelves = if (simklOnlyItems.isNotEmpty() && !simklDisabled) {
            val simklPrograms = simklOnlyItems.map { item ->
                io.pureg.launcher.feature.watchnext.WatchNextProgramItem(
                    id = item.id,
                    packageName = item.packageName.ifBlank { "com.simkl.lists" },
                    appLabel = item.appLabel.ifBlank { "Simkl" },
                    title = item.title,
                    episodeTitle = item.subtitle,
                    seasonNumber = null,
                    episodeNumber = null,
                    posterUri = item.preferredHeroBackdropUrl ?: item.preferredPosterUrl,
                    intentUri = item.playbackIntentUri,
                    progressFraction = item.progressPercent?.let { (it / 100f).coerceIn(0f, 1f) },
                    lastEngagementMillis = item.lastEngagementMillis,
                    origin = io.pureg.launcher.feature.watchnext.WatchNextOrigin.WATCH_NEXT_PROVIDER,
                    isPriorityWatchNext = true,
                )
            }
            val simklShelf = io.pureg.launcher.feature.watchnext.WatchNextServiceShelf(
                packageName = "com.simkl.lists",
                appLabel = "Simkl",
                items = simklPrograms,
                latestEngagementMillis = simklPrograms.maxOfOrNull { it.lastEngagementMillis } ?: 0L,
                hasWatchNextItems = true,
                watchNextRawCount = simklPrograms.size,
            )
            (baseWatchNextShelves + simklShelf).sortedByDescending { it.latestEngagementMillis }
        } else {
            baseWatchNextShelves
        }

        val refreshedContextMenu = core.interaction.contextMenuTarget?.let { target ->
            val updatedApp = appsByPackage[target.app.packageName]
            if (updatedApp != null) target.copy(app = updatedApp) else null
        }
        val refreshedMoveFolderTarget = core.interaction.moveFolderTarget?.let { target ->
            appsByPackage[target.packageName]
        }

        val activeMoveMode = core.interaction.moveModeState?.takeIf { move ->
            val exists = appsByPackage.containsKey(move.packageName)
            when (move.source) {
                AppTileSource.HOME_FAVORITES -> exists && move.packageName in favoriteSet
                AppTileSource.APPS_GRID -> exists
            }
        }

        val personalMessageSnapshot = mediaContent.personalMessage
        val resolvedPersonalMessage = if (prefs.personalMessageEnabled) {
            val fallbackPrompt = if (personalMessageSnapshot.feed.prompts.isEmpty()) {
                LocaleHelper
                    .wrapContextIfNeeded(container.applicationContext, prefs.preferredLanguageTag)
                    .getString(R.string.personal_message_default_prompt)
            } else {
                ""
            }
            PersonalMessageParser.resolveForDate(
                feed = personalMessageSnapshot.feed,
                date = personalMessageSnapshot.activeDate,
                fallbackPrompt = fallbackPrompt,
            )
        } else {
            null
        }

        val orbitBucketMillis = wallpaperSnapshot.control.orbitBucketMillis
        val resolvedWallpaperScene = if (prefs.dynamicWallpaperEnabled) {
            container.dynamicWallpaperRepository.resolveCurrentScene(
                prefs = prefs,
                nowInstant = Instant.ofEpochMilli(orbitBucketMillis),
                previewOverride = wallpaperSnapshot.control.previewOverride,
            )
        } else {
            null
        }
        // Dia/Noite real: segue a cena do wallpaper dinâmico (incluindo o preview QA);
        // sem cena (wallpaper dinâmico desligado) usa a janela solar canónica de
        // WallpaperStateResolver.resolveDayPeriod (DAY entre 07:30 e 18:30; SUNRISE/SUNSET
        // mantêm o acabamento escuro na TV).
        val detectedDayPeriod = liquidGlassDayPeriod(resolvedWallpaperScene?.period)
        val dayPeriod = prefs.glassDayNightMode.resolveDayPeriod(detectedDayPeriod)
        val dynamicWallpaperUiState = DynamicWallpaperUiState(
            isEnabled = prefs.dynamicWallpaperEnabled,
            sourceMode = prefs.wallpaperSourceMode,
            skyMotionMode = prefs.skyMotionMode,
            customPhotoUpdatedAt = prefs.customPhotoUpdatedAt,
            customPhotoWeatherIntensity = prefs.customPhotoWeatherIntensity,
            customPhotoNightDimming = prefs.customPhotoNightDimming,
            customPhotoTopLuma = prefs.customPhotoTopLuma,
            customPhotoBottomLuma = prefs.customPhotoBottomLuma,
            scene = resolvedWallpaperScene,
            cityName = prefs.weatherCity,
            latitude = prefs.weatherLatitude,
            longitude = prefs.weatherLongitude,
            lastSyncMillis = prefs.cachedWeatherUpdatedAtMillis,
            isSyncing = wallpaperSnapshot.control.isSyncing,
            lastSyncError = wallpaperSnapshot.lastSyncError,
            citySearchResults = wallpaperSnapshot.citySearchResults,
            isSearchingCities = wallpaperSnapshot.control.isSearchingCities,
            citySearchError = wallpaperSnapshot.citySearchError,
            previewOverride = wallpaperSnapshot.control.previewOverride,
        )

        LauncherUiState(
            currentDestination = core.destination,
            memoryProfile = memoryProfile,
            visualConfig = visualConfig,
            formFactorState = formFactorState,
            wallpaperSpec = core.wallpaperSpec,
            dynamicWallpaperUiState = dynamicWallpaperUiState,
            selectedLanguageTag = prefs.preferredLanguageTag,
            menuThemeMode = prefs.menuThemeMode,
            nothingDotDensity = prefs.nothingDotDensity,
            nothingDotMatrixClockEnabled = prefs.nothingDotMatrixClockEnabled,
            glassDayNightMode = prefs.glassDayNightMode,
            dayPeriod = dayPeriod,
            appIconShape = prefs.appIconShape,
            appIconSize = prefs.appIconSize,
            appIconMetrics = AppIconStyleResolver.metricsFor(prefs.appIconShape, prefs.appIconSize),
            dominantIconAccentEnabled = prefs.dominantIconAccentEnabled,
            showHomeAppLabels = prefs.showHomeAppLabels,
            tokenEncryptErrorNonce = core.tokenEncryptErrorNonce,
            customPhotoFallbackErrorNonce = core.customPhotoFallbackErrorNonce,
            mediaIslandEnabled = prefs.mediaIslandEnabled,
            topBarVpnBadgeEnabled = prefs.topBarVpnBadgeEnabled,
            expressiveFocusScaleEnabled = prefs.expressiveFocusScaleEnabled,
            staticWallpaperStyle = prefs.staticWallpaperStyle,
            debloatCapability = container.debloatFeatureProvider.capability,
            favoriteApps = favoriteApps,
            allVisibleApps = allVisibleApps,
            appsByCategory = appsByCategory,
            customAppOrder = prefs.customAppOrder,
            appsViewMode = prefs.appsViewMode,
            appsSortOrder = prefs.appsSortOrder,
            appLaunchCounts = prefs.appLaunchCounts,
            appFolders = prefs.appFolders,
            isLoadingApps = core.isLoadingApps,
            isFavoritesLoaded = core.isFavoritesLoaded,
            contextMenuTarget = refreshedContextMenu,
            moveFolderTarget = refreshedMoveFolderTarget,
            moveModeState = activeMoveMode,
            settingsNavigationTarget = core.interaction.settingsNavigationTarget,
            weatherState = container.dynamicWallpaperRepository.buildWeatherState(
                prefs = prefs,
                isSyncing = wallpaperSnapshot.control.isSyncing,
                hasError = wallpaperSnapshot.lastSyncError != null &&
                    prefs.cachedTemperatureCelsius == null,
                nowInstant = Instant.ofEpochMilli(orbitBucketMillis),
            ),
            personalMessageState = PersonalMessageUiState(
                isEnabled = prefs.personalMessageEnabled,
                feedUrl = prefs.personalMessageFeedUrl,
                activeMessage = resolvedPersonalMessage,
                isRevealed = resolvedPersonalMessage != null &&
                    resolvedPersonalMessage.signature == prefs.personalMessageOpenedSignature,
                lastSyncMillis = prefs.personalMessageLastSyncMillis,
                stats = personalMessageSnapshot.feed.stats,
                syncStatus = personalMessageSnapshot.syncStatus,
            ),
            nowPlaying = mediaContent.nowPlaying,
            isMediaListenerEnabled = mediaContent.isMediaListenerEnabled,
            watchNextData = mediaContent.watchNextData,
            watchNextShelves = watchNextShelves,
            watchNextServices = watchNextServices,
            watchNextIncludeAppChannels = prefs.watchNextIncludeAppChannels,
            continueWatchingHeroEnabled = prefs.continueWatchingHeroEnabled,
            watchNextBackdropEdgeToEdge = prefs.watchNextBackdropEdgeToEdge,
            watchNextCardFormat = prefs.watchNextCardFormat,
            tmdbReadAccessToken = prefs.tmdbReadAccessToken,
            tmdbEnrichmentEnabled = prefs.tmdbEnrichmentEnabled,
            tmdbAuthRejected = prefs.tmdbReadAccessToken.isNotBlank() &&
                tmdbEnrichmentClient.isAuthCircuitOpen(prefs.tmdbReadAccessToken),
            isSimklConnected = prefs.simklAccessToken.isNotBlank(),
            simklPlaybackTarget = SimklPlaybackTarget.fromStored(prefs.simklPlaybackTarget),
            autoCheckUpdatesOnStartup = prefs.autoCheckUpdatesOnStartup,
            simklManualSyncState = mediaContent.simklManualSyncState,
            startupUpdateNotice = mediaContent.startupUpdateNotice,
            continueWatchingItems = mergedContinueWatching,
            screensaverConfig = ScreensaverConfig(
                showClock = prefs.dreamShowClock,
                showWeather = prefs.dreamShowWeather,
                showWeekday = prefs.dreamShowWeekday,
                showNowPlaying = prefs.dreamShowNowPlaying,
                isSelectedInSystem = systemModules.isDreamSelected,
            ),
            homeButtonConfig = HomeButtonConfig(
                isServiceEnabledInSystem = systemModules.isHomeServiceEnabled,
                isInterceptEnabled = prefs.homeButtonInterceptEnabled,
                isResolvedAsDefaultHome = systemModules.resolvedHomePackage ==
                    container.homeButtonManager.serviceComponent().packageName,
                currentResolvedHomePackage = systemModules.resolvedHomePackage,
                accessibilityState = systemModules.accessibilityState,
                isRestrictedSettingsBlocked = systemModules.isRestrictedSettingsBlocked,
            ),
            onboardingCompleted = prefs.onboardingCompleted,
            accessibilityDisclosureDeclined = prefs.accessibilityDisclosureDeclined,
            orbitBucketMillis = orbitBucketMillis,
        )
    }.combine(enrichedPosterUrlsFlow) { state, posterUrls ->
        if (posterUrls.isEmpty()) state else state.copy(watchNextPosterUrls = posterUrls)
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = buildInitialState(),
    )

    private data class TmdbPreferencesSlice(
        val cardFormat: WatchNextCardFormat,
        val token: String,
        val enabled: Boolean,
        val languageTag: String,
        val includeAppChannels: Boolean,
        val disabledPackages: Set<String>,
        val simklAccessToken: String,
    )

    private data class TmdbEnrichmentInput(
        val prefs: TmdbPreferencesSlice,
        val shelves: List<WatchNextServiceShelf>,
        val continueWatchingItems: List<ContinueWatchingItem>,
        val signature: TmdbPosterBatchPlanner.PosterBatchSignature,
    )

    init {
        // Coleta diretamente os fluxos mínimos do TMDB sem subscrever `uiState`
        // (preservando `SharingStarted.WhileSubscribed(5_000L)`).
        viewModelScope.launch(Dispatchers.IO + container.coroutineExceptionHandler) {
            var lastCardFormat: WatchNextCardFormat? = null
            val tmdbPrefsFlow = container.preferencesRepository.preferences
                .map { prefs ->
                    TmdbPreferencesSlice(
                        cardFormat = prefs.watchNextCardFormat,
                        token = prefs.tmdbReadAccessToken,
                        enabled = prefs.tmdbEnrichmentEnabled,
                        languageTag = prefs.preferredLanguageTag,
                        includeAppChannels = prefs.watchNextIncludeAppChannels,
                        disabledPackages = prefs.disabledWatchNextPackages,
                        simklAccessToken = prefs.simklAccessToken,
                    )
                }
                .distinctUntilChanged()

            combine(
                tmdbPrefsFlow,
                container.watchNextRepository.data,
                simklItemsFlow,
            ) { prefs, watchNextData, simklItems ->
                val watchNextMapped = watchNextData.items.map { it.toContinueWatchingItem() }
                val activeSimkl = if (prefs.simklAccessToken.isNotBlank()) simklItems else emptyList()
                val mergedContinueWatching = ContinueWatchingMerger.merge(watchNextMapped, activeSimkl)
                val rawPrograms = buildList {
                    addAll(watchNextData.watchNextItems)
                    if (prefs.includeAppChannels) {
                        addAll(watchNextData.previewItems)
                    }
                }.filter { it.packageName !in prefs.disabledPackages }
                val existingIds = rawPrograms.asSequence().map { it.id }.toHashSet()
                val simklPrograms = if ("com.simkl.lists" !in prefs.disabledPackages) {
                    mergedContinueWatching
                        .filter { it.source == ContinueWatchingSourceType.SIMKL && it.id !in existingIds }
                        .map { item ->
                            WatchNextProgramItem(
                                id = item.id,
                                packageName = item.packageName.ifBlank { "com.simkl.lists" },
                                appLabel = item.appLabel.ifBlank { "Simkl" },
                                title = item.title,
                                episodeTitle = item.subtitle,
                                seasonNumber = null,
                                episodeNumber = null,
                                posterUri = item.preferredHeroBackdropUrl ?: item.preferredPosterUrl,
                                intentUri = item.playbackIntentUri,
                                progressFraction = item.progressPercent?.let { (it / 100f).coerceIn(0f, 1f) },
                                lastEngagementMillis = item.lastEngagementMillis,
                                origin = io.pureg.launcher.feature.watchnext.WatchNextOrigin.WATCH_NEXT_PROVIDER,
                                isPriorityWatchNext = true,
                            )
                        }
                } else {
                    emptyList()
                }
                val combinedPrograms = (rawPrograms + simklPrograms)
                    .sortedByDescending { it.lastEngagementMillis }
                val minimalShelves = if (combinedPrograms.isEmpty()) {
                    emptyList()
                } else {
                    listOf(
                        WatchNextServiceShelf(
                            packageName = "tmdb_batch",
                            appLabel = "",
                            items = combinedPrograms,
                            latestEngagementMillis = combinedPrograms.first().lastEngagementMillis,
                            hasWatchNextItems = true,
                            watchNextRawCount = combinedPrograms.size,
                        ),
                    )
                }
                val signature = TmdbPosterBatchPlanner.buildBatchSignature(
                    cardFormat = prefs.cardFormat,
                    shelves = minimalShelves,
                    token = prefs.token,
                    enabled = prefs.enabled,
                )
                TmdbEnrichmentInput(
                    prefs = prefs,
                    shelves = minimalShelves,
                    continueWatchingItems = mergedContinueWatching,
                    signature = signature,
                )
            }
                .distinctUntilChanged { old, new -> old.signature == new.signature }
                .collectLatest { input ->
                    val signature = input.signature
                    if (signature.programIds.isEmpty()) {
                        return@collectLatest
                    }
                    val formatChanged = lastCardFormat != null && lastCardFormat != signature.cardFormat
                    lastCardFormat = signature.cardFormat
                    val baseExisting = if (formatChanged) emptyMap() else enrichedPosterUrlsFlow.value
                    val knownMap = TmdbPosterBatchPlanner.collectKnownPosterUrls(
                        shelves = input.shelves,
                        continueWatchingItems = input.continueWatchingItems,
                        existing = baseExisting,
                        cardFormat = signature.cardFormat,
                    ).toMutableMap()
                    if (formatChanged || knownMap.size != enrichedPosterUrlsFlow.value.size) {
                        enrichedPosterUrlsFlow.value = knownMap.toMap()
                    }
                    if (!signature.enabled || signature.token.isBlank()) {
                        return@collectLatest
                    }
                    if (tmdbEnrichmentClient.isAuthCircuitOpen(signature.token)) {
                        return@collectLatest
                    }
                    val pending = TmdbPosterBatchPlanner.selectMissingPrograms(
                        shelves = input.shelves,
                        continueWatchingItems = input.continueWatchingItems,
                        knownUrls = knownMap,
                        limit = TmdbPosterBatchPlanner.MAX_BATCH_ITEMS,
                    )
                    var pendingBatchCount = 0
                    for ((prog, baseItem) in pending) {
                        if (tmdbEnrichmentClient.isAuthCircuitOpen(signature.token)) break
                        val enriched = runSuspendCatching {
                            tmdbEnrichmentClient.enrichItem(
                                item = baseItem,
                                readAccessToken = signature.token,
                                languageTag = input.prefs.languageTag,
                            )
                        }.getOrNull()
                        val resolvedArtwork = when (signature.cardFormat) {
                            WatchNextCardFormat.POSTER -> enriched?.posterUrl?.takeIf { it.isNotBlank() }
                            WatchNextCardFormat.LANDSCAPE -> enriched?.backdropUrl?.takeIf { it.isNotBlank() }
                        }
                        if (resolvedArtwork != null) {
                            knownMap[prog.id] = resolvedArtwork
                            pendingBatchCount += 1
                            if (pendingBatchCount >= TmdbPosterBatchPlanner.EMIT_BATCH_SIZE) {
                                enrichedPosterUrlsFlow.value = knownMap.toMap()
                                pendingBatchCount = 0
                            }
                        }
                    }
                    if (pendingBatchCount > 0) {
                        enrichedPosterUrlsFlow.value = knownMap.toMap()
                    }
                }
        }
    }

    private fun buildInitialState(): LauncherUiState {
        val defaultPrefs = LauncherPreferences()
        val memorySnapshot = memorySnapshotFlow.value
        val detectedHardware = hardwareStateFlow.value
        val initialProfile = DeviceMemoryProfile.evaluate(
            isSystemLowRam = memorySnapshot.isSystemLowRam,
            totalRamBytes = memorySnapshot.totalRamBytes,
            memoryMode = defaultPrefs.memoryProfileMode,
        )
        val initialVisualConfig = ExpressiveVisualConfig.evaluate(
            memoryProfile = initialProfile,
        )
        return LauncherUiState(
            currentDestination = LauncherDestination.HOME,
            memoryProfile = initialProfile,
            visualConfig = initialVisualConfig,
            formFactorState = DeviceFormFactorState(
                detected = detectedHardware.first,
                signals = detectedHardware.second,
            ),
            orbitBucketMillis = AppsCatalogLogic.quantizeOrbitBucketMillis(wallpaperClockTickMillis.value),
            wallpaperSpec = WallpaperSpec.DEFAULT_STATIC_GRADIENT,
            selectedLanguageTag = defaultPrefs.preferredLanguageTag,
            menuThemeMode = defaultPrefs.menuThemeMode,
            nothingDotDensity = defaultPrefs.nothingDotDensity,
            nothingDotMatrixClockEnabled = defaultPrefs.nothingDotMatrixClockEnabled,
            dayPeriod = DayPeriod.DAY,
            appIconShape = defaultPrefs.appIconShape,
            appIconSize = defaultPrefs.appIconSize,
            appIconMetrics = AppIconStyleResolver.metricsFor(
                defaultPrefs.appIconShape,
                defaultPrefs.appIconSize,
            ),
            dominantIconAccentEnabled = defaultPrefs.dominantIconAccentEnabled,
            mediaIslandEnabled = defaultPrefs.mediaIslandEnabled,
            topBarVpnBadgeEnabled = defaultPrefs.topBarVpnBadgeEnabled,
            expressiveFocusScaleEnabled = defaultPrefs.expressiveFocusScaleEnabled,
            staticWallpaperStyle = defaultPrefs.staticWallpaperStyle,
            debloatCapability = container.debloatFeatureProvider.capability,
            favoriteApps = emptyList(),
            allVisibleApps = emptyList(),
            appsByCategory = AppCategory.entries.associateWith { emptyList() },
            customAppOrder = emptyList(),
            appsViewMode = defaultPrefs.appsViewMode,
            appsSortOrder = defaultPrefs.appsSortOrder,
            appLaunchCounts = emptyMap(),
            appFolders = emptyList(),
            isLoadingApps = true,
            isFavoritesLoaded = false,
            contextMenuTarget = null,
            moveFolderTarget = null,
            moveModeState = null,
            settingsNavigationTarget = null,
            weatherState = WeatherState(),
            personalMessageState = PersonalMessageUiState(),
            nowPlaying = null,
            isMediaListenerEnabled = false,
            watchNextData = WatchNextUiData(),
            watchNextShelves = emptyList(),
            watchNextServices = emptyList(),
            watchNextIncludeAppChannels = defaultPrefs.watchNextIncludeAppChannels,
            screensaverConfig = ScreensaverConfig(),
            homeButtonConfig = HomeButtonConfig(
                isInterceptEnabled = defaultPrefs.homeButtonInterceptEnabled,
            ),
        )
    }

    fun selectDestination(destination: LauncherDestination) {
        interactionState.update { AppInteractionState() }
        currentDestination.value = destination
        activeDateFlow.value = LocalDate.now()
        when (destination) {
            LauncherDestination.HOME -> container.personalMessageRepository.syncIfNeeded(force = false)
            LauncherDestination.WATCH_NEXT -> container.watchNextRepository.refreshIfStale()
            LauncherDestination.APPS,
            LauncherDestination.SETTINGS -> Unit
        }
    }

    private var firstResumeCompleted = false
    private val firstFrameTasksDispatched = AtomicBoolean(false)

    /**
     * Tarefas secundárias de arranque adiadas para após o 1.º frame renderizado (`withFrameNanos`),
     * evitando saturação do `PackageManager` (Binder), WorkManager e eMMC antes do Frame 0 (PERF-08).
     */
    fun onFirstFrameRendered() {
        if (!firstFrameTasksDispatched.compareAndSet(false, true)) return
        viewModelScope.launch(Dispatchers.IO + container.coroutineExceptionHandler) {
            val knownPackages = container.installedAppsRepository.rawApps.value.map { it.packageName }
            hardwareStateFlow.value = container.formFactorDetector.detectFormFactor(knownPackages)
            container.watchNextRepository.refresh()
            val prefs = runSuspendCatching { container.preferencesRepository.preferences.first() }.getOrNull()
            if (prefs != null) {
                WeatherSyncWorker.syncScheduling(
                    context = container.applicationContext,
                    dynamicWallpaperEnabled = prefs.dynamicWallpaperEnabled,
                )
            }
        }
    }

    fun onActivityResumed() {
        activeDateFlow.value = LocalDate.now()
        wallpaperClockTickMillis.value = System.currentTimeMillis()
        val isColdStart = !firstResumeCompleted
        firstResumeCompleted = true

        resumeSyncJob?.cancel()
        resumeSyncJob = viewModelScope.launch(Dispatchers.IO + container.coroutineExceptionHandler) {
            if (ContextCompat.checkSelfPermission(
                    container.applicationContext,
                    WatchNextRepository.READ_TV_LISTINGS_PERMISSION,
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                LauncherPreferencesRepository.setWatchNextPermissionPermanentlyDenied(
                    container.applicationContext,
                    false,
                )
            }
            if (isColdStart) {
                kotlinx.coroutines.delay(250L)
            }
            container.installedAppsRepository.refreshIfNeeded()
            refreshSystemModules()
            container.nowPlayingRepository.syncPermissionAndSessions()

            if (isColdStart) {
                kotlinx.coroutines.delay(450L)
            } else {
                container.watchNextRepository.refresh()
            }
            val activeToken = latestSimklToken
            if (activeToken.isNotBlank() && BuildConfig.SIMKL_CLIENT_ID.isNotBlank()) {
                simklSyncMutex.withLock {
                    if (latestSimklToken == activeToken) {
                        val synced = runSuspendCatching {
                            simklSource.syncItems(forceRefresh = false)
                        }.getOrNull()
                        if (synced != null && latestSimklToken == activeToken) {
                            simklItemsFlow.value = synced
                        }
                    }
                }
            }
            container.dynamicWallpaperRepository.syncWeatherIfConfigured()
            if (currentDestination.value == LauncherDestination.HOME) {
                container.personalMessageRepository.syncIfNeeded(force = false)
            }
            if (container.debloatFeatureProvider.repairCompetingRecoveryHomeIfNeeded()) {
                refreshSystemModules()
            }
            if (isColdStart && BuildConfig.ENABLE_GITHUB_UPDATER) {
                val prefs = runSuspendCatching { container.preferencesRepository.preferences.first() }.getOrNull()
                if (prefs != null) {
                    container.updaterGateway.checkForUpdatesOnStartupOnce(prefs.autoCheckUpdatesOnStartup)
                }
            }
        }
    }

    fun refreshSystemModules() {
        systemStatusTick.update { it + 1L }
        viewModelScope.launch(Dispatchers.IO + container.coroutineExceptionHandler) {
            container.debloatFeatureProvider.refreshBridgeStatus()
            systemStatusTick.update { it + 1L }
        }
    }



    fun setMemoryProfileMode(mode: MemoryProfileMode) {
        viewModelScope.launch {
            container.preferencesRepository.setMemoryProfileMode(mode)
        }
    }


    fun setNothingDotDensity(density: NothingDotDensity) {
        viewModelScope.launch {
            container.preferencesRepository.setNothingDotDensity(density)
        }
    }

    fun setNothingDotMatrixClockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setNothingDotMatrixClockEnabled(enabled)
        }
    }

    fun setDominantIconAccentEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setDominantIconAccentEnabled(enabled)
        }
    }

    fun setShowHomeAppLabels(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setShowHomeAppLabels(enabled)
        }
    }

    fun setMediaIslandEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setMediaIslandEnabled(enabled)
        }
    }

    fun setTopBarVpnBadgeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setTopBarVpnBadgeEnabled(enabled)
        }
    }

    fun setExpressiveFocusScaleEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setExpressiveFocusScaleEnabled(enabled)
        }
    }

    fun setStaticWallpaperStyle(style: StaticWallpaperStyle) {
        viewModelScope.launch {
            container.preferencesRepository.setStaticWallpaperStyle(style)
        }
    }

    fun setPreferredLanguageTag(languageTag: String) {
        container.preferencesRepository.cacheLanguageTagSync(languageTag)
        viewModelScope.launch {
            container.preferencesRepository.setPreferredLanguageTag(languageTag)
        }
    }

    fun setMenuThemeMode(mode: MenuThemeMode) {
        viewModelScope.launch {
            container.preferencesRepository.setMenuThemeMode(mode)
        }
    }

    fun setGlassDayNightMode(mode: GlassDayNightMode) {
        viewModelScope.launch {
            container.preferencesRepository.setGlassDayNightMode(mode)
        }
    }

    fun setAppIconShape(shape: AppIconShape) {
        viewModelScope.launch {
            container.preferencesRepository.setAppIconShape(shape)
        }
    }

    fun setAppIconSize(size: AppIconSize) {
        viewModelScope.launch {
            container.preferencesRepository.setAppIconSize(size)
        }
    }

    fun setWeatherCity(city: String) {
        val cleaned = city.trim()
        viewModelScope.launch {
            if (cleaned.isEmpty()) {
                container.preferencesRepository.setWeatherCity("")
            }
        }
    }

    fun tickWallpaperClock() {
        wallpaperClockTickMillis.value = System.currentTimeMillis()
        viewModelScope.launch(Dispatchers.IO + container.coroutineExceptionHandler) {
            container.dynamicWallpaperRepository.syncWeatherIfConfigured()
        }
    }

    fun onSystemTimeOrTimezoneChanged() {
        activeDateFlow.value = LocalDate.now()
        tickWallpaperClock()
    }

    fun onSystemLocaleChanged() {
        activeDateFlow.value = LocalDate.now()
        tickWallpaperClock()
        container.installedAppsRepository.refresh()
        container.nowPlayingRepository.invalidateLabelCacheAndRefresh()
    }

    fun setDynamicWallpaperEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO + container.coroutineExceptionHandler) {
            container.preferencesRepository.setDynamicWallpaperEnabled(enabled)
            WeatherSyncWorker.syncScheduling(container.applicationContext, enabled)
            if (enabled) {
                container.dynamicWallpaperRepository.syncIfNeeded()
            }
        }
    }

    fun fallbackFromInvalidCustomPhoto() {
        viewModelScope.launch(Dispatchers.IO + container.coroutineExceptionHandler) {
            if (!CustomPhotoProcessor.hasValidCustomPhoto(container.applicationContext)) {
                val prefs = container.preferencesRepository.preferences.first()
                val shouldNotify = shouldNotifyInvalidCustomPhotoFallback(prefs)
                container.preferencesRepository.clearCustomPhotoMetadata()
                if (shouldNotify) {
                    customPhotoFallbackErrorNonceFlow.update { it + 1 }
                }
            }
        }
    }

    private val customPhotoUploadServer by lazy {
        LocalPhotoUploadServer(
            context = container.applicationContext,
            onPhotoProcessed = { result ->
                container.preferencesRepository.saveCustomPhotoMetadata(
                    updatedAtMillis = result.updatedAtMillis,
                    topLuma = result.topLuma,
                    bottomLuma = result.bottomLuma,
                    activateCustomMode = true,
                )
            },
        )
    }

    val customPhotoUploadState: StateFlow<UploadServerState>
        get() = customPhotoUploadServer.state

    fun startCustomPhotoUploadServer() {
        customPhotoUploadServer.start()
    }

    fun stopCustomPhotoUploadServer() {
        customPhotoUploadServer.stop()
    }

    fun setWallpaperSourceMode(mode: WallpaperSourceMode) {
        viewModelScope.launch(Dispatchers.IO + container.coroutineExceptionHandler) {
            val effective = CustomPhotoProcessor.resolveEffectiveSourceMode(
                configuredMode = mode,
                context = container.applicationContext,
            )
            container.preferencesRepository.setWallpaperSourceMode(effective)
        }
    }

    fun setSkyMotionMode(mode: SkyMotionMode) {
        viewModelScope.launch {
            container.preferencesRepository.setSkyMotionMode(mode)
        }
    }

    fun setCustomPhotoWeatherIntensity(intensity: CustomPhotoWeatherIntensity) {
        viewModelScope.launch {
            container.preferencesRepository.setCustomPhotoWeatherIntensity(intensity)
        }
    }

    fun setCustomPhotoNightDimming(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setCustomPhotoNightDimming(enabled)
        }
    }

    fun removeCustomPhoto() {
        viewModelScope.launch(Dispatchers.IO + container.coroutineExceptionHandler) {
            CustomPhotoProcessor.deleteCustomPhoto(container.applicationContext)
            container.preferencesRepository.clearCustomPhotoMetadata()
        }
    }

    fun importCustomPhotoFromUri(
        uri: android.net.Uri,
        onResult: (CustomPhotoProcessor.ProcessResult) -> Unit,
    ) {
        viewModelScope.launch(Dispatchers.IO + container.coroutineExceptionHandler) {
            val result = runCatching {
                container.applicationContext.contentResolver.openInputStream(uri)?.use { stream ->
                    CustomPhotoProcessor.processFromStream(container.applicationContext, stream)
                } ?: CustomPhotoProcessor.ProcessResult.Failure(CustomPhotoProcessor.ErrorReason.IO_ERROR)
            }.getOrElse {
                CustomPhotoProcessor.ProcessResult.Failure(CustomPhotoProcessor.ErrorReason.IO_ERROR)
            }
            if (result is CustomPhotoProcessor.ProcessResult.Success) {
                container.preferencesRepository.saveCustomPhotoMetadata(
                    updatedAtMillis = result.updatedAtMillis,
                    topLuma = result.topLuma,
                    bottomLuma = result.bottomLuma,
                    activateCustomMode = true,
                )
            }
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                onResult(result)
            }
        }
    }

    override fun onCleared() {
        customPhotoUploadServer.stop()
        super.onCleared()
    }

    fun setOnboardingCompleted(completed: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setOnboardingCompleted(completed)
        }
    }

    fun refreshDynamicWallpaperNow() {
        viewModelScope.launch(Dispatchers.IO + container.coroutineExceptionHandler) {
            container.dynamicWallpaperRepository.syncNow()
        }
    }

    fun searchWallpaperCities(query: String) {
        citySearchJob?.cancel()
        citySearchJob = viewModelScope.launch(Dispatchers.IO + container.coroutineExceptionHandler) {
            container.dynamicWallpaperRepository.searchCities(query)
        }
    }

    fun clearWallpaperCitySearch() {
        citySearchJob?.cancel()
        citySearchJob = null
        container.dynamicWallpaperRepository.clearCitySearchResults()
    }

    fun selectWallpaperCity(city: OpenMeteoClient.GeocodingCity) {
        viewModelScope.launch(Dispatchers.IO + container.coroutineExceptionHandler) {
            container.dynamicWallpaperRepository.selectCity(city)
        }
    }

    fun openWeatherForecast(forceRefresh: Boolean = false) {
        val currentUi = uiState.value
        val dyn = currentUi.dynamicWallpaperUiState
        val weather = currentUi.weatherState
        val lat = dyn.latitude
        val lon = dyn.longitude
        val city = dyn.cityName.ifBlank { weather.cityName }.trim()
        if (lat == null || lon == null || city.isBlank()) {
            closeWeatherForecast()
            return
        }
        val now = System.currentTimeMillis()
        val snapshot = cachedExtendedSnapshot
        val cacheValid = !forceRefresh &&
            snapshot != null &&
            snapshot.lat == lat &&
            snapshot.lon == lon &&
            (now - snapshot.atMillis) < 30L * 60L * 1000L

        if (cacheValid) {
            val cached = snapshot.forecast
            _weatherDetailState.value = WeatherDetailUiState(
                isOpen = true,
                isLoading = false,
                hasError = false,
                cityName = city,
                currentTempCelsius = cached.current.temperatureCelsius.roundToInt(),
                currentCondition = OpenMeteoParser.mapWmoCodeToCondition(
                    wmoCode = cached.current.wmoCode,
                    cloudCoverPercent = cached.current.cloudCoverPercent,
                ),
                currentCloudCoverPercent = cached.current.cloudCoverPercent,
                isNight = resolveForecastIsNight(cached.current, city, lat, lon, now),
                hourly = cached.hourly,
                daily = cached.daily,
            )
            return
        }

        _weatherDetailState.value = WeatherDetailUiState(
            isOpen = true,
            isLoading = true,
            hasError = false,
            cityName = city,
            currentTempCelsius = weather.temperatureCelsius,
            currentCondition = weather.condition,
            currentCloudCoverPercent = weather.cloudCoverPercent,
            isNight = weather.isNight,
            hourly = snapshot?.forecast?.hourly.orEmpty(),
            daily = snapshot?.forecast?.daily.orEmpty(),
        )
        weatherDetailJob?.cancel()
        weatherDetailJob = viewModelScope.launch(Dispatchers.IO + container.coroutineExceptionHandler) {
            val result = container.openMeteoClient.fetchExtendedForecastResult(lat, lon)
            val jobActive = kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]?.isActive != false
            if (!jobActive || !_weatherDetailState.value.isOpen) {
                return@launch
            }
            val forecast = result.getOrNull()
            if (forecast != null) {
                val syncedAt = System.currentTimeMillis()
                cachedExtendedSnapshot = ExtendedForecastCache(
                    lat = lat,
                    lon = lon,
                    atMillis = syncedAt,
                    forecast = forecast,
                )
                if (!_weatherDetailState.value.isOpen) return@launch
                _weatherDetailState.value = WeatherDetailUiState(
                    isOpen = true,
                    isLoading = false,
                    hasError = false,
                    cityName = city,
                    currentTempCelsius = forecast.current.temperatureCelsius.roundToInt(),
                    currentCondition = OpenMeteoParser.mapWmoCodeToCondition(
                        wmoCode = forecast.current.wmoCode,
                        cloudCoverPercent = forecast.current.cloudCoverPercent,
                    ),
                    currentCloudCoverPercent = forecast.current.cloudCoverPercent,
                    isNight = resolveForecastIsNight(forecast.current, city, lat, lon, syncedAt),
                    hourly = forecast.hourly,
                    daily = forecast.daily,
                )
            } else if (_weatherDetailState.value.isOpen) {
                _weatherDetailState.value = _weatherDetailState.value.copy(
                    isLoading = false,
                    hasError = true,
                )
            }
        }
    }

    fun closeWeatherForecast() {
        weatherDetailJob?.cancel()
        weatherDetailJob = null
        _weatherDetailState.value = _weatherDetailState.value.copy(isOpen = false)
    }

    private fun resolveForecastIsNight(
        current: io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient.OpenMeteoForecast,
        cityName: String,
        latitude: Double,
        longitude: Double,
        nowEpochMillis: Long,
    ): Boolean = io.pureg.launcher.feature.wallpaper.domain.WallpaperStateResolver.resolveAstronomicalIsNight(
        snapshot = io.pureg.launcher.feature.wallpaper.domain.WeatherSnapshot(
            cityName = cityName,
            latitude = latitude,
            longitude = longitude,
            wmoCode = current.wmoCode,
            cloudCoverPercent = current.cloudCoverPercent,
            precipitationMm = current.precipitationMm,
            isDay = current.isDay,
            temperatureCelsius = current.temperatureCelsius,
            sunriseEpochMillis = current.sunriseEpochMillis,
            sunsetEpochMillis = current.sunsetEpochMillis,
            timezoneId = current.timezoneId,
            updatedAtMillis = nowEpochMillis,
        ),
        nowInstant = Instant.ofEpochMilli(nowEpochMillis),
        fallbackIsNight = !current.isDay,
    )

    fun setPersonalMessageEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setPersonalMessageEnabled(enabled)
            if (enabled) {
                container.personalMessageRepository.syncIfNeeded(force = false)
            }
        }
    }

    fun savePersonalMessageFeedUrl(rawUrl: String) {
        viewModelScope.launch(Dispatchers.IO + container.coroutineExceptionHandler) {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) {
                container.preferencesRepository.setPersonalMessageFeedUrl("")
                container.personalMessageRepository.resetSyncStatus()
            } else {
                val normalized = PersonalMessageParser.normalizeFeedUrl(trimmed)
                if (normalized != null) {
                    container.preferencesRepository.setPersonalMessageFeedUrl(normalized)
                    container.personalMessageRepository.testAndSyncNow(normalized)
                }
            }
        }
    }

    fun testAndSyncPersonalMessage() {
        viewModelScope.launch(Dispatchers.IO + container.coroutineExceptionHandler) {
            container.personalMessageRepository.testAndSyncNow()
        }
    }

    fun revealPersonalMessage(signature: String) {
        viewModelScope.launch {
            container.preferencesRepository.setPersonalMessageOpenedSignature(signature)
        }
    }

    fun refreshPersonalMessageIfNeeded() {
        activeDateFlow.value = LocalDate.now()
        container.personalMessageRepository.syncIfNeeded(force = false)
    }

    fun onCalendarDateChanged(date: LocalDate) {
        if (activeDateFlow.value != date) {
            activeDateFlow.value = date
            container.personalMessageRepository.syncIfNeeded(force = false)
        }
    }

    fun mediaPlayPause() {
        container.nowPlayingRepository.playPause()
    }

    fun mediaSkipPrevious() {
        container.nowPlayingRepository.skipToPrevious()
    }

    fun mediaSkipNext() {
        container.nowPlayingRepository.skipToNext()
    }

    fun openNowPlayingApp(context: Context): Boolean {
        return container.nowPlayingRepository.openSourceApp(context)
    }

    fun refreshWatchNext() {
        container.watchNextRepository.refresh(forceAdbRetry = true)
    }

    fun setWatchNextIncludeAppChannels(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setWatchNextIncludeAppChannels(enabled)
            container.watchNextRepository.refresh()
        }
    }

    fun setWatchNextPackageEnabled(packageName: String, enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setWatchNextPackageEnabled(packageName, enabled)
        }
    }

    fun openWatchNextSettings() {
        interactionState.update {
            AppInteractionState(
                settingsNavigationTarget = SettingsNavigationTarget(
                    section = SettingsSection.WATCH_NEXT,
                    focusDetailPanel = true,
                    nonce = System.nanoTime(),
                ),
            )
        }
        currentDestination.value = LauncherDestination.SETTINGS
    }

    fun openSettingsSection(
        section: io.pureg.launcher.ui.navigation.SettingsSection,
        openAboutModal: Boolean = false,
    ) {
        interactionState.update {
            AppInteractionState(
                settingsNavigationTarget = SettingsNavigationTarget(
                    section = section,
                    focusDetailPanel = true,
                    openAboutModal = openAboutModal,
                    nonce = System.nanoTime(),
                ),
            )
        }
        currentDestination.value = LauncherDestination.SETTINGS
    }

    fun openAboutSettings() {
        openSettingsSection(
            section = SettingsSection.ADVANCED_ABOUT,
            openAboutModal = true,
        )
    }

    fun consumeSettingsNavigationTarget() {
        interactionState.update { it.copy(settingsNavigationTarget = null) }
    }

    fun openWatchNextProgram(context: Context, item: WatchNextProgramItem): Boolean {
        return container.watchNextRepository.openProgram(context, item)
    }

    fun setContinueWatchingHeroEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setContinueWatchingHeroEnabled(enabled)
        }
    }

    fun setWatchNextCardFormat(format: WatchNextCardFormat) {
        viewModelScope.launch {
            container.preferencesRepository.setWatchNextCardFormat(format)
        }
    }

    fun setWatchNextBackdropEdgeToEdge(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setWatchNextBackdropEdgeToEdge(enabled)
        }
    }

    fun setTmdbEnrichmentEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setTmdbEnrichmentEnabled(enabled)
        }
    }

    fun setTmdbReadAccessToken(token: String) {
        tmdbEnrichmentClient.resetAuthCircuit()
        viewModelScope.launch {
            container.preferencesRepository.setTmdbReadAccessToken(token)
            if (container.preferencesRepository.lastTokenEncryptFailure != null) {
                tokenEncryptErrorNonceFlow.update { it + 1 }
            }
        }
    }

    fun setAutoCheckUpdatesOnStartup(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setAutoCheckUpdatesOnStartup(enabled)
        }
    }

    fun setSimklAccessToken(token: String) {
        val clean = token.trim()
        viewModelScope.launch(Dispatchers.IO + container.coroutineExceptionHandler) {
            container.preferencesRepository.setSimklAccessToken(clean)
            if (container.preferencesRepository.lastTokenEncryptFailure != null) {
                // Fail-closed: não manter o token em memória nem sincronizar.
                tokenEncryptErrorNonceFlow.update { it + 1 }
                latestSimklToken = ""
                simklSyncMutex.withLock {
                    if (latestSimklToken.isBlank()) {
                        simklItemsFlow.value = emptyList()
                    }
                }
                return@launch
            }
            latestSimklToken = clean
            if (clean.isNotBlank() && BuildConfig.SIMKL_CLIENT_ID.isNotBlank()) {
                simklSyncMutex.withLock {
                    if (latestSimklToken == clean) {
                        val synced = runSuspendCatching {
                            simklSource.syncItems(forceRefresh = true)
                        }.getOrNull()
                        if (synced != null && latestSimklToken == clean) {
                            simklItemsFlow.value = synced
                        }
                    }
                }
            }
        }
    }

    fun disconnectSimkl() {
        latestSimklToken = ""
        simklItemsFlow.value = emptyList()
        viewModelScope.launch(Dispatchers.IO + container.coroutineExceptionHandler) {
            simklSyncMutex.withLock {
                if (latestSimklToken.isBlank()) {
                    simklItemsFlow.value = emptyList()
                }
                container.preferencesRepository.setSimklAccessToken("")
                simklSource.clearCache()
            }
        }
    }

    fun setSimklPlaybackTarget(target: SimklPlaybackTarget) {
        viewModelScope.launch {
            container.preferencesRepository.setSimklPlaybackTarget(target.name)
        }
    }

    fun syncSimklNow() {
        if (simklManualSyncStateFlow.value is SimklManualSyncState.Syncing) return
        viewModelScope.launch(Dispatchers.IO + container.coroutineExceptionHandler) {
            if (!simklSyncMutex.tryLock()) return@launch
            try {
                simklManualSyncStateFlow.value = SimklManualSyncState.Syncing
                val prefs = runSuspendCatching { container.preferencesRepository.preferences.first() }.getOrNull()
                val token = prefs?.simklAccessToken?.trim().orEmpty().ifEmpty { latestSimklToken.trim() }
                latestSimklToken = token

                if (BuildConfig.SIMKL_CLIENT_ID.isBlank()) {
                    simklManualSyncStateFlow.value = SimklManualSyncState.MissingClientId
                    return@launch
                }
                if (token.isBlank()) {
                    simklManualSyncStateFlow.value = SimklManualSyncState.NotConnected
                    return@launch
                }

                when (
                    val outcome = kotlinx.coroutines.withTimeoutOrNull(SIMKL_SYNC_TIMEOUT_MILLIS) {
                        simklSource.syncItemsWithOutcome(forceRefresh = true)
                    }
                ) {
                    null -> {
                        simklManualSyncStateFlow.value = SimklManualSyncState.Error(
                            httpCode = null,
                            detail = "Timeout",
                        )
                    }
                    is SimklSyncOutcome.Success -> {
                        if (latestSimklToken == token) {
                            simklItemsFlow.value = outcome.items
                            simklManualSyncStateFlow.value = SimklManualSyncState.Success(
                                itemCount = outcome.items.size,
                                syncedAtMillis = System.currentTimeMillis(),
                            )
                        } else {
                            simklManualSyncStateFlow.value = SimklManualSyncState.Idle
                        }
                    }
                    SimklSyncOutcome.NotConnected -> {
                        simklManualSyncStateFlow.value = SimklManualSyncState.NotConnected
                    }
                    SimklSyncOutcome.MissingClientId -> {
                        simklManualSyncStateFlow.value = SimklManualSyncState.MissingClientId
                    }
                    is SimklSyncOutcome.NetworkError -> {
                        simklManualSyncStateFlow.value = SimklManualSyncState.Error(
                            httpCode = outcome.httpCode,
                            detail = outcome.detail,
                        )
                    }
                }
            } catch (c: kotlinx.coroutines.CancellationException) {
                simklManualSyncStateFlow.value = SimklManualSyncState.Idle
                throw c
            } catch (t: Throwable) {
                simklManualSyncStateFlow.value = SimklManualSyncState.Error(
                    httpCode = null,
                    detail = t.javaClass.simpleName,
                )
            } finally {
                simklSyncMutex.unlock()
            }
        }
    }

    fun clearSimklManualSyncState() {
        simklManualSyncStateFlow.value = SimklManualSyncState.Idle
    }

    suspend fun enrichContinueWatchingItem(
        @Suppress("UNUSED_PARAMETER") context: Context,
        item: ContinueWatchingItem,
    ): ContinueWatchingItem {
        val currentState = uiState.value
        if (!currentState.tmdbEnrichmentEnabled) return item
        val token = currentState.tmdbReadAccessToken
        if (token.isBlank()) return item
        if (tmdbEnrichmentClient.isAuthCircuitOpen(token)) return item
        val lang = currentState.selectedLanguageTag
        return tmdbEnrichmentClient.enrichItem(
            item = item,
            readAccessToken = token,
            languageTag = lang,
        )
    }

    fun openContinueWatchingItem(context: Context, item: ContinueWatchingItem): Boolean {
        val intentUri = item.playbackIntentUri?.trim().orEmpty()
        if (intentUri.isNotEmpty()) {
            val baseIntent = WatchNextRepository.buildSafeDeepLinkIntent(
                rawUri = intentUri,
                expectedPackage = item.packageName,
                ownPackageName = context.packageName,
            )
            if (baseIntent != null) {
                val pinnedIntent = if (item.packageName.isNotBlank() &&
                    baseIntent.component == null &&
                    baseIntent.`package`.isNullOrBlank()
                ) {
                    android.content.Intent(baseIntent).apply { `package` = item.packageName }
                } else {
                    baseIntent
                }
                val launched = runCatching {
                    context.startActivity(pinnedIntent)
                    true
                }.getOrDefault(false) || (
                    pinnedIntent !== baseIntent && runCatching {
                        context.startActivity(baseIntent)
                        true
                    }.getOrDefault(false)
                    )
                if (launched) return true
            }
        }
        if (item.source == ContinueWatchingSourceType.SIMKL || item.simklId != null) {
            return SimklPlaybackResolver.openSimklItem(
                context = context,
                item = item,
                preferredTarget = uiState.value.simklPlaybackTarget,
            )
        }
        if (item.packageName.isNotBlank()) {
            return io.pureg.launcher.feature.apps.AppLaunchHelper.launchPackage(context, item.packageName)
        }
        return false
    }

    fun setDreamShowClock(enabled: Boolean) {
        viewModelScope.launch { container.preferencesRepository.setDreamShowClock(enabled) }
    }

    fun setDreamShowWeather(enabled: Boolean) {
        viewModelScope.launch { container.preferencesRepository.setDreamShowWeather(enabled) }
    }

    fun setDreamShowWeekday(enabled: Boolean) {
        viewModelScope.launch { container.preferencesRepository.setDreamShowWeekday(enabled) }
    }

    fun setDreamShowNowPlaying(enabled: Boolean) {
        viewModelScope.launch { container.preferencesRepository.setDreamShowNowPlaying(enabled) }
    }

    fun applySystemDream(): Boolean {
        val applied = container.screensaverManager.applyAsSystemDream()
        systemStatusTick.update { it + 1L }
        return applied
    }

    fun onHomeButtonPressed() {
        interactionState.update { AppInteractionState() }
        currentDestination.value = LauncherDestination.HOME
        activeDateFlow.value = LocalDate.now()
        container.personalMessageRepository.syncIfNeeded(force = false)
    }

    fun setHomeButtonInterceptEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setHomeButtonInterceptEnabled(enabled)
        }
    }

    fun setAccessibilityDisclosureDeclined(declined: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setAccessibilityDisclosureDeclined(declined)
        }
    }

    fun setAppsViewMode(viewMode: AppsViewMode) {
        viewModelScope.launch {
            container.preferencesRepository.setAppsViewMode(viewMode)
        }
    }

    fun cycleAppsViewMode() {
        val next = uiState.value.appsViewMode.next()
        setAppsViewMode(next)
    }

    fun setAppsSortOrder(sortOrder: AppsSortOrder) {
        viewModelScope.launch {
            container.preferencesRepository.setAppsSortOrder(sortOrder)
        }
    }

    fun cycleAppsSortOrder() {
        val next = uiState.value.appsSortOrder.next()
        setAppsSortOrder(next)
    }

    fun recordAppLaunch(packageName: String) {
        viewModelScope.launch {
            container.preferencesRepository.recordAppLaunch(packageName)
        }
    }

    fun openContextMenu(app: InstalledApp, source: AppTileSource) {
        interactionState.update {
            AppInteractionState(
                contextMenuTarget = AppContextMenuTarget(app = app, source = source),
                moveFolderTarget = null,
                moveModeState = null,
            )
        }
    }

    fun dismissContextMenu() {
        interactionState.update { it.copy(contextMenuTarget = null) }
    }

    fun openMoveToFolderDialog(app: InstalledApp) {
        interactionState.update {
            it.copy(
                contextMenuTarget = null,
                moveFolderTarget = app,
                moveModeState = null,
            )
        }
    }

    fun dismissMoveToFolderDialog() {
        interactionState.update { it.copy(moveFolderTarget = null) }
    }

    fun moveAppToFolder(packageName: String, folderId: String, folderName: String) {
        dismissMoveToFolderDialog()
        viewModelScope.launch {
            container.preferencesRepository.moveAppToFolder(
                packageName = packageName,
                folderId = folderId,
                folderName = folderName,
            )
        }
    }

    fun removeAppFromFolders(packageName: String) {
        dismissMoveToFolderDialog()
        viewModelScope.launch {
            container.preferencesRepository.removeAppFromFolders(packageName)
        }
    }

    fun deleteAppFolder(folderId: String) {
        viewModelScope.launch {
            container.preferencesRepository.deleteAppFolder(folderId)
        }
    }

    fun toggleFavorite(packageName: String) {
        dismissContextMenu()
        viewModelScope.launch {
            container.preferencesRepository.toggleFavorite(packageName)
        }
    }

    fun setFavorites(packageNames: List<String>) {
        viewModelScope.launch {
            container.preferencesRepository.setFavorites(packageNames)
        }
    }

    fun setAppHidden(packageName: String, hidden: Boolean) {
        dismissContextMenu()
        viewModelScope.launch {
            container.preferencesRepository.setHidden(packageName, hidden)
        }
    }

    fun startMoveMode(app: InstalledApp, source: AppTileSource) {
        if (source == AppTileSource.APPS_GRID && uiState.value.appsSortOrder != AppsSortOrder.MANUAL) {
            setAppsSortOrder(AppsSortOrder.MANUAL)
        }
        interactionState.update {
            AppInteractionState(
                contextMenuTarget = null,
                moveFolderTarget = null,
                moveModeState = AppMoveModeState(
                    packageName = app.packageName,
                    label = app.label,
                    source = source,
                ),
            )
        }
    }

    fun finishMoveMode() {
        interactionState.update { it.copy(moveModeState = null) }
    }

    fun moveActiveApp(delta: Int, activeFilter: AppsFilterOption?) {
        val activeMove = uiState.value.moveModeState ?: return

        viewModelScope.launch {
            moveMutex.withLock {
                val prefs = container.preferencesRepository.preferences.first()
                val rawApps = container.installedAppsRepository.rawApps.value
                when (activeMove.source) {
                    AppTileSource.HOME_FAVORITES -> {
                        val hiddenSet = prefs.hiddenPackages
                        val available = rawApps.map { it.packageName }.toHashSet()
                        val visibleFavorites = prefs.favoritePackages.filter {
                            it in available && it !in hiddenSet
                        }
                        val updated = AppSourceClassifier.movePackageInOrder(
                            currentVisibleOrder = visibleFavorites,
                            existingFullOrder = visibleFavorites,
                            packageName = activeMove.packageName,
                            delta = delta,
                        )
                        container.preferencesRepository.saveFavoriteOrder(updated)
                    }

                    AppTileSource.APPS_GRID -> {
                        val favoriteSet = prefs.favoritePackages.toHashSet()
                        val visibleApps = rawApps.mapNotNull { raw ->
                            val isHidden = raw.packageName in prefs.hiddenPackages
                            if (isHidden) {
                                null
                            } else {
                                val classifiedCategory = AppSourceClassifier.classify(
                                    isHidden = false,
                                    hasLeanbackLauncher = raw.hasLeanbackLauncher,
                                    installerPackageName = raw.installerPackageName,
                                    isSystemApp = raw.isSystemApp,
                                )
                                InstalledApp(
                                    packageName = raw.packageName,
                                    activityName = raw.activityName,
                                    label = raw.label,
                                    installerPackageName = raw.installerPackageName,
                                    hasLeanbackLauncher = raw.hasLeanbackLauncher,
                                    hasTvBanner = raw.hasTvBanner,
                                    isSystemApp = raw.isSystemApp,
                                    category = classifiedCategory,
                                    isFavorite = raw.packageName in favoriteSet,
                                    isHidden = false,
                                    functionalCategory = AppOrganizer.classifyFunctionalCategory(
                                        sourceCategory = classifiedCategory,
                                        packageName = raw.packageName,
                                        label = raw.label,
                                        appCategoryHint = raw.appCategoryHint,
                                    ),
                                    launchCount = prefs.appLaunchCounts[raw.packageName] ?: 0,
                                )
                            }
                        }
                        val visibleKeys = AppOrganizer.buildGridEntries(
                            visibleApps = visibleApps,
                            folders = prefs.appFolders,
                            activeFilter = activeFilter ?: AppsFilterOption.All,
                            sortOrder = AppsSortOrder.MANUAL,
                            customOrder = prefs.customAppOrder,
                            launchCounts = prefs.appLaunchCounts,
                        ).map { it.stableKey }

                        val updated = AppSourceClassifier.movePackageInOrder(
                            currentVisibleOrder = visibleKeys,
                            existingFullOrder = prefs.customAppOrder,
                            packageName = activeMove.packageName,
                            delta = delta,
                        )
                        container.preferencesRepository.saveCustomAppOrder(updated)
                    }
                }
            }
        }
    }

    private data class AppsLoadStatus(
        val isLoading: Boolean,
        val hasCompletedInitialScan: Boolean,
    )

    private data class CoreSnapshot(
        val destination: LauncherDestination,
        val prefs: LauncherPreferences,
        val wallpaperSpec: WallpaperSpec,
        val isLoadingApps: Boolean,
        val isFavoritesLoaded: Boolean,
        val catalog: AppsCatalogLogic.AppsCatalogSnapshot,
        val interaction: AppInteractionState,
        val tokenEncryptErrorNonce: Int = 0,
        val customPhotoFallbackErrorNonce: Int = 0,
    )

    private data class PersonalMessageSnapshot(
        val feed: ParsedPersonalMessageFeed,
        val syncStatus: PersonalMessageSyncStatus,
        val activeDate: LocalDate,
    )

    private data class MediaContentSnapshot(
        val personalMessage: PersonalMessageSnapshot,
        val nowPlaying: NowPlayingState?,
        val isMediaListenerEnabled: Boolean,
        val watchNextData: WatchNextUiData,
        val simklItems: List<ContinueWatchingItem>,
        val simklManualSyncState: SimklManualSyncState = SimklManualSyncState.Idle,
        val startupUpdateNotice: StartupUpdateNotice = StartupUpdateNotice(),
    )

    private data class SystemModulesSnapshot(
        val isDreamSelected: Boolean,
        val isHomeServiceEnabled: Boolean,
        val resolvedHomePackage: String?,
        val accessibilityState: AccessibilityServiceState = AccessibilityServiceState.DISABLED,
        val isRestrictedSettingsBlocked: Boolean = false,
    )

    private data class WallpaperControlSnapshot(
        val orbitBucketMillis: Long,
        val previewOverride: WallpaperPreviewOverride,
        val isSyncing: Boolean,
        val isSearchingCities: Boolean,
    )

    private data class WallpaperRepoSnapshot(
        val control: WallpaperControlSnapshot,
        val lastSyncError: String?,
        val citySearchResults: List<OpenMeteoClient.GeocodingCity>,
        val citySearchError: String?,
    )

    companion object {
        private const val SIMKL_SYNC_TIMEOUT_MILLIS = 45_000L

        internal fun shouldNotifyInvalidCustomPhotoFallback(prefs: LauncherPreferences): Boolean =
            prefs.wallpaperSourceMode == WallpaperSourceMode.CUSTOM_PHOTO || prefs.customPhotoUpdatedAt > 0L

        fun factory(container: AppContainer): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return LauncherViewModel(container) as T
                }
            }
        }
    }
}
