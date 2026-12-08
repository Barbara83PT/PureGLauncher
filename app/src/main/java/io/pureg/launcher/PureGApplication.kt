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
import io.pureg.launcher.core.coroutines.runSuspendCatching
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
import io.pureg.launcher.feature.wallpaper.data.WeatherSyncWorker
import io.pureg.launcher.feature.watchnext.WatchNextRepository
import io.pureg.launcher.feature.widgets.WidgetPluginHostRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okio.Path.Companion.toOkioPath

/**
 * Contentor manual de dependências da aplicação.
 * Evita reflexão ou geração pesada de código para manter o arranque rápido em boxes com <= 2 GB RAM.
 */
class AppContainer(application: Application) {
    val applicationContext = application.applicationContext
    val preferencesRepository = LauncherPreferencesRepository(application)
    val memoryMonitor = DeviceMemoryMonitor(application)
    val formFactorDetector = DeviceFormFactorDetector(application)
    val openMeteoClient = OpenMeteoClient()
    val locationResolver = LocationResolver(preferencesRepository)
    val wallpaperPackRepository = WallpaperPackRepository(application)
    val dynamicWallpaperRepository = DynamicWallpaperRepository(
        preferencesRepository = preferencesRepository,
        openMeteoClient = openMeteoClient,
        locationResolver = locationResolver,
        packRepository = wallpaperPackRepository,
        appContext = application,
    )
    val installedAppsRepository = InstalledAppsRepository(application)
    val personalMessageRepository = PersonalMessageRepository(preferencesRepository)
    val nowPlayingRepository = NowPlayingRepository(application, memoryMonitor)
    val localDnsVpnGateway: LocalDnsVpnGateway = createFlavorLocalDnsVpnGateway()
    val privateDnsManager = PrivateDnsManager(application, localDnsVpnGateway)
    val screensaverManager = ScreensaverManager(application)
    val homeButtonManager = HomeButtonManager(application)
    val widgetPluginHostRepository = WidgetPluginHostRepository(application)
    val debloatFeatureProvider: DebloatFeatureProvider =
        createFlavorDebloatFeatureProvider(application)
    val watchNextRepository = WatchNextRepository(
        context = application,
        preferencesRepository = preferencesRepository,
        debloatFeatureProvider = debloatFeatureProvider,
    )
    val updaterGateway: UpdaterGateway = createFlavorUpdaterGateway(application)
}

class PureGApplication : Application(), SingletonImageLoader.Factory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runSuspendCatching {
                val enabled = container.preferencesRepository.preferences.first().dynamicWallpaperEnabled
                WeatherSyncWorker.syncScheduling(this@PureGApplication, enabled)
            }
        }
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
