package io.pureg.launcher

import android.app.Application
import android.content.ComponentCallbacks2
import android.os.Looper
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
import io.pureg.launcher.feature.homebutton.HomeButtonManager
import io.pureg.launcher.feature.media.NowPlayingRepository
import io.pureg.launcher.feature.personalmessage.PersonalMessageRepository
import io.pureg.launcher.feature.screensaver.ScreensaverManager
import io.pureg.launcher.feature.updater.UpdaterGateway
import io.pureg.launcher.feature.updater.createFlavorUpdaterGateway
import io.pureg.launcher.feature.wallpaper.data.DynamicWallpaperRepository
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.feature.wallpaper.ui.MinimalSkyAssetCache
import io.pureg.launcher.feature.watchnext.WatchNextRepository
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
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
    val dynamicWallpaperRepository: DynamicWallpaperRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        DynamicWallpaperRepository(
            preferencesRepository = preferencesRepository,
            openMeteoClient = openMeteoClient,
            appContext = application,
        )
    }
    val personalMessageRepository: PersonalMessageRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        PersonalMessageRepository(
            preferencesRepository = preferencesRepository,
            exceptionHandler = coroutineExceptionHandler,
        )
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
        createFlavorUpdaterGateway(
            application = application,
            preferencesRepository = preferencesRepository,
        )
    }
}

class PureGApplication : Application(), SingletonImageLoader.Factory {

    lateinit var container: AppContainer
        private set

    @Volatile
    private var cachedForceUltraLight: Boolean? = null

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        CoroutineScope(SupervisorJob() + Dispatchers.IO + container.coroutineExceptionHandler).launch {
            cachedForceUltraLight = LauncherPreferencesRepository.readCachedForceUltraLightMode(this@PureGApplication)
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        MinimalSkyAssetCache.onTrimMemory(level)
    }

    @Deprecated("Deprecated in Java")
    override fun onLowMemory() {
        super.onLowMemory()
        MinimalSkyAssetCache.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val forceUltraLight = cachedForceUltraLight ?: if (Looper.myLooper() != Looper.getMainLooper()) {
            LauncherPreferencesRepository.readCachedForceUltraLightMode(this).also {
                cachedForceUltraLight = it
            }
        } else {
            false
        }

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
            .allowHardware(true)
            .allowRgb565(profile.preferRgb565)
            .build()
    }

    companion object {
        private const val ULTRA_LIGHT_DISK_CACHE_BYTES = 32L * 1024L * 1024L
        private const val STANDARD_DISK_CACHE_BYTES = 64L * 1024L * 1024L
    }
}
