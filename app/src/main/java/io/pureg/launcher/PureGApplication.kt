package io.pureg.launcher

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.request.allowHardware
import coil3.request.allowRgb565
import coil3.request.crossfade
import io.pureg.launcher.core.coroutines.PureGCoroutineHandlers
import io.pureg.launcher.core.device.DeviceFormFactorDetector
import io.pureg.launcher.core.performance.DeviceMemoryMonitor
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import io.pureg.launcher.feature.apps.AppIconFetcher
import io.pureg.launcher.feature.apps.AppIconKeyer
import io.pureg.launcher.feature.apps.InstalledAppsRepository
import io.pureg.launcher.feature.debloat.DebloatFeatureProvider
import io.pureg.launcher.feature.debloat.createFlavorDebloatFeatureProvider
import io.pureg.launcher.feature.dns.LocalDnsVpnGateway
import io.pureg.launcher.feature.dns.PrivateDnsManager
import io.pureg.launcher.feature.dns.createFlavorLocalDnsVpnGateway
import io.pureg.launcher.feature.homebutton.HomeButtonManager
import io.pureg.launcher.feature.media.NowPlayingRepository
import io.pureg.launcher.feature.personalmessage.PersonalMessageRepository
import io.pureg.launcher.feature.screensaver.ScreensaverManager
import io.pureg.launcher.feature.updater.UpdaterGateway
import io.pureg.launcher.feature.updater.createFlavorUpdaterGateway
import io.pureg.launcher.feature.wallpaper.data.DynamicWallpaperRepository
import io.pureg.launcher.feature.wallpaper.data.LocationResolver
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.feature.wallpaper.data.WallpaperPackRepository
import io.pureg.launcher.feature.watchnext.WatchNextRepository
import kotlinx.coroutines.CoroutineExceptionHandler
import okio.Path.Companion.toOkioPath

/**
 * Contentor manual de dependências da aplicação.
 *
 * Auditoria [PERF-08]: repositórios secundários usam inicialização `by lazy(SYNCHRONIZED)`
 * e partilham um [CoroutineExceptionHandler] centralizado, evitando sobrecarga de IPC/I/O
 * síncrona em `Application.onCreate()` antes do 1.º frame em boxes `<= 2 GB RAM`.
 */
class AppContainer(application: Application) {
    val applicationContext = application.applicationContext
    val coroutineExceptionHandler: CoroutineExceptionHandler =
        PureGCoroutineHandlers.defaultHandler("AppContainer")

    val preferencesRepository = LauncherPreferencesRepository(
        context = application,
        exceptionHandler = coroutineExceptionHandler,
    )
    val memoryMonitor = DeviceMemoryMonitor(application)
    val installedAppsRepository = InstalledAppsRepository(
        context = application,
        exceptionHandler = coroutineExceptionHandler,
    )
    val nowPlayingRepository = NowPlayingRepository(
        context = application,
        memoryMonitor = memoryMonitor,
        exceptionHandler = coroutineExceptionHandler,
    )

    val formFactorDetector: DeviceFormFactorDetector by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        DeviceFormFactorDetector(application)
    }
    val openMeteoClient: OpenMeteoClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        OpenMeteoClient()
    }
    val locationResolver: LocationResolver by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        LocationResolver(preferencesRepository)
    }
    val wallpaperPackRepository: WallpaperPackRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        WallpaperPackRepository(application)
    }
    val dynamicWallpaperRepository: DynamicWallpaperRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        DynamicWallpaperRepository(
            preferencesRepository = preferencesRepository,
            openMeteoClient = openMeteoClient,
            locationResolver = locationResolver,
            packRepository = wallpaperPackRepository,
            appContext = application,
        )
    }
    val personalMessageRepository: PersonalMessageRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        PersonalMessageRepository(
            preferencesRepository = preferencesRepository,
            exceptionHandler = coroutineExceptionHandler,
        )
    }
    val localDnsVpnGateway: LocalDnsVpnGateway by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        createFlavorLocalDnsVpnGateway()
    }
    val privateDnsManager: PrivateDnsManager by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        PrivateDnsManager(application, localDnsVpnGateway)
    }
    val screensaverManager: ScreensaverManager by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        ScreensaverManager(application)
    }
    val homeButtonManager: HomeButtonManager by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        HomeButtonManager(application)
    }
    val debloatFeatureProvider: DebloatFeatureProvider by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        createFlavorDebloatFeatureProvider(application)
    }
    val watchNextRepository: WatchNextRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        WatchNextRepository(
            context = application,
            preferencesRepository = preferencesRepository,
            debloatFeatureProvider = debloatFeatureProvider,
            autoRefreshOnInit = false,
            exceptionHandler = coroutineExceptionHandler,
        )
    }
    val updaterGateway: UpdaterGateway by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        createFlavorUpdaterGateway(application)
    }
}

class PureGApplication : Application(), SingletonImageLoader.Factory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val forceUltraLight = LauncherPreferencesRepository.readCachedForceUltraLightMode(this)

        val profile = container.memoryMonitor.buildProfile(forceUltraLight = forceUltraLight)
        val diskCacheLimitBytes = if (profile.ultraLightActive || profile.isLowRamHardware) {
            ULTRA_LIGHT_DISK_CACHE_BYTES
        } else {
            STANDARD_DISK_CACHE_BYTES
        }

        return ImageLoader.Builder(context)
            .components {
                add(AppIconKeyer())
                add(AppIconFetcher.Factory(this@PureGApplication))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, profile.coilMemoryCachePercent)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache").toOkioPath())
                    .maxSizeBytes(diskCacheLimitBytes)
                    .build()
            }
            .crossfade(!profile.ultraLightActive)
            .allowHardware(!profile.ultraLightActive)
            .allowRgb565(profile.preferRgb565)
            .build()
    }

    companion object {
        private const val ULTRA_LIGHT_DISK_CACHE_BYTES = 32L * 1024L * 1024L
        private const val STANDARD_DISK_CACHE_BYTES = 64L * 1024L * 1024L
    }
}
