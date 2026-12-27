package io.pureg.launcher.feature.wallpaper.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import io.pureg.launcher.core.preferences.LauncherPreferences
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import io.pureg.launcher.feature.wallpaper.domain.LocalAstronomyCalculator
import io.pureg.launcher.feature.wallpaper.domain.ResolvedWallpaperScene
import io.pureg.launcher.feature.wallpaper.domain.WallpaperPreviewOverride
import io.pureg.launcher.feature.wallpaper.domain.WallpaperStateResolver
import io.pureg.launcher.feature.wallpaper.domain.WeatherSnapshot
import io.pureg.launcher.feature.weather.OpenMeteoParser
import io.pureg.launcher.feature.weather.WeatherState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

/**
 * Orquestra meteorologia Open-Meteo (apenas para cidade escolhida pelo utilizador),
 * packs WebP sazonais e resolução da cena dinâmica.
 */
class DynamicWallpaperRepository(
    private val preferencesRepository: LauncherPreferencesRepository,
    private val openMeteoClient: OpenMeteoClient,
    private val appContext: Context? = null,
) {
    private val syncMutex = Mutex()

    @Volatile
    private var lastFailedAutoSyncAtMillis: Long = 0L

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _lastSyncError = MutableStateFlow<String?>(null)
    val lastSyncError: StateFlow<String?> = _lastSyncError.asStateFlow()

    private val citySearchCoordinator = CitySearchCoordinator(
        openMeteoClient = openMeteoClient,
        isOffline = ::isDeviceOffline,
        classifyError = ::classifySyncError,
    )

    val citySearchResults: StateFlow<List<OpenMeteoClient.GeocodingCity>> = citySearchCoordinator.results
    val isSearchingCities: StateFlow<Boolean> = citySearchCoordinator.isSearching
    val citySearchError: StateFlow<String?> = citySearchCoordinator.error

    suspend fun syncWeatherIfConfigured(): Boolean {
        val prefs = preferencesRepository.preferences.first()
        if (prefs.weatherCity.isBlank()) return false
        if (prefs.dynamicWallpaperEnabled) {
            return syncIfNeeded()
        }
        return syncIfExpiredWithCooldown(
            updatedAtMillis = prefs.cachedWeatherUpdatedAtMillis,
            forceExtraRefresh = prefs.cachedTemperatureCelsius == null,
        )
    }

    suspend fun syncIfNeeded(): Boolean {
        val prefs = preferencesRepository.preferences.first()
        if (!prefs.dynamicWallpaperEnabled || prefs.weatherCity.isBlank()) return false
        return syncIfExpiredWithCooldown(
            updatedAtMillis = prefs.cachedWeatherUpdatedAtMillis,
            forceExtraRefresh = prefs.cachedSunriseEpochMillis <= 0L,
        )
    }

    private suspend fun syncIfExpiredWithCooldown(
        updatedAtMillis: Long,
        forceExtraRefresh: Boolean,
    ): Boolean {
        val nowMs = System.currentTimeMillis()
        val elapsedSinceSync = nowMs - updatedAtMillis
        val currentBucket = LocalAstronomyCalculator.quantizeToTenMinuteBucket(nowMs)
        val lastSyncedBucket = if (updatedAtMillis > 0L) {
            LocalAstronomyCalculator.quantizeToTenMinuteBucket(updatedAtMillis)
        } else {
            -1L
        }
        val crossedTenMinuteBucket = updatedAtMillis > 0L &&
            currentBucket > lastSyncedBucket &&
            elapsedSinceSync >= MIN_BUCKET_SYNC_GAP_MILLIS
        val expired = updatedAtMillis <= 0L ||
            elapsedSinceSync >= SYNC_TTL_MILLIS ||
            crossedTenMinuteBucket ||
            forceExtraRefresh
        if (!expired) return true

        val lastFailMs = lastFailedAutoSyncAtMillis
        if (lastFailMs > 0L && (nowMs - lastFailMs) < FAILED_AUTO_RETRY_COOLDOWN_MILLIS) {
            return false
        }
        return syncNow()
    }

    suspend fun syncNow(): Boolean = syncMutex.withLock {
        _isSyncing.value = true
        _lastSyncError.value = null
        var succeeded = false
        try {
            succeeded = executeSync()
            lastFailedAutoSyncAtMillis = if (succeeded) 0L else System.currentTimeMillis()
            succeeded
        } catch (c: kotlinx.coroutines.CancellationException) {
            throw c
        } catch (t: Throwable) {
            _lastSyncError.value = classifySyncError(t)
            lastFailedAutoSyncAtMillis = System.currentTimeMillis()
            false
        } finally {
            _isSyncing.value = false
        }
    }

    private data class SavedCityCoordinates(
        val cityName: String,
        val latitude: Double,
        val longitude: Double,
    )

    private suspend fun executeSync(): Boolean {
        val prefs = preferencesRepository.preferences.first()
        if (prefs.weatherCity.isBlank()) {
            // Sem cidade escolhida manualmente: mantém estado limpo sem meteorologia (zero deteção automática).
            return false
        }
        if (isDeviceOffline()) {
            _lastSyncError.value = ERROR_OFFLINE
            return false
        }
        val location = when {
            prefs.weatherLatitude != null && prefs.weatherLongitude != null -> {
                SavedCityCoordinates(
                    cityName = prefs.weatherCity,
                    latitude = prefs.weatherLatitude,
                    longitude = prefs.weatherLongitude,
                )
            }
            else -> {
                val searchResult = openMeteoClient.searchCitiesResult(prefs.weatherCity)
                if (searchResult.isFailure) {
                    _lastSyncError.value = classifySyncError(searchResult.exceptionOrNull())
                    return false
                }
                val match = searchResult.getOrNull()?.firstOrNull()
                if (match != null) {
                    preferencesRepository.saveWeatherLocation(
                        city = match.name,
                        latitude = match.latitude,
                        longitude = match.longitude,
                    )
                    SavedCityCoordinates(
                        cityName = match.name,
                        latitude = match.latitude,
                        longitude = match.longitude,
                    )
                } else {
                    _lastSyncError.value = ERROR_CITY_NOT_FOUND
                    return false
                }
            }
        }

        val forecastResult = openMeteoClient.fetchForecastResult(location.latitude, location.longitude)
        if (forecastResult.isFailure) {
            _lastSyncError.value = classifySyncError(forecastResult.exceptionOrNull())
            return false
        }
        val forecast = forecastResult.getOrNull()
        if (forecast == null) {
            _lastSyncError.value = ERROR_REMOTE
            return false
        }

        val nowMs = System.currentTimeMillis()
        val snapshot = WeatherSnapshot(
            cityName = location.cityName,
            latitude = location.latitude,
            longitude = location.longitude,
            wmoCode = forecast.wmoCode,
            cloudCoverPercent = forecast.cloudCoverPercent,
            precipitationMm = forecast.precipitationMm,
            isDay = forecast.isDay,
            temperatureCelsius = forecast.temperatureCelsius,
            sunriseEpochMillis = forecast.sunriseEpochMillis,
            sunsetEpochMillis = forecast.sunsetEpochMillis,
            timezoneId = forecast.timezoneId,
            updatedAtMillis = nowMs,
        )
        preferencesRepository.saveFullWeatherSnapshot(snapshot)

        // wallpaperRemoteManifestUrl removido: packs remotos por URL ja nao sao
        // configuraveis nem sincronizados a partir das preferencias.
        return true
    }

    suspend fun searchCities(query: String) {
        citySearchCoordinator.search(query)
    }

    fun clearCitySearchResults() {
        citySearchCoordinator.clear()
    }

    suspend fun selectCity(city: OpenMeteoClient.GeocodingCity): Boolean {
        preferencesRepository.saveWeatherLocation(
            city = city.name,
            latitude = city.latitude,
            longitude = city.longitude,
        )
        citySearchCoordinator.clear()
        return syncNow()
    }

    fun buildSnapshotFromPreferences(prefs: LauncherPreferences): WeatherSnapshot? {
        if (prefs.weatherCity.isBlank() || prefs.weatherLatitude == null || prefs.weatherLongitude == null) {
            return null
        }
        return WeatherSnapshot(
            cityName = prefs.weatherCity,
            latitude = prefs.weatherLatitude,
            longitude = prefs.weatherLongitude,
            wmoCode = prefs.cachedWeatherCode ?: 0,
            cloudCoverPercent = prefs.cachedCloudCoverPercent,
            precipitationMm = prefs.cachedPrecipitationMm,
            isDay = !prefs.cachedWeatherIsNight,
            temperatureCelsius = prefs.cachedTemperatureCelsius ?: 20.0,
            sunriseEpochMillis = prefs.cachedSunriseEpochMillis,
            sunsetEpochMillis = prefs.cachedSunsetEpochMillis,
            timezoneId = prefs.cachedWeatherTimezone,
            updatedAtMillis = prefs.cachedWeatherUpdatedAtMillis,
        )
    }

    fun buildWeatherState(
        prefs: LauncherPreferences,
        isSyncing: Boolean = _isSyncing.value,
        hasError: Boolean = _lastSyncError.value != null && prefs.cachedTemperatureCelsius == null,
        nowInstant: Instant = Instant.now(),
        fallbackZoneId: ZoneId = ZoneId.systemDefault(),
    ): WeatherState {
        val realCloudCover = prefs.cachedWeatherCode?.let {
            prefs.cachedCloudCoverPercent.coerceIn(0, 100)
        }
        val condition = prefs.cachedWeatherCode?.let { code ->
            OpenMeteoParser.mapWmoCodeToCondition(
                wmoCode = code,
                cloudCoverPercent = realCloudCover,
            )
        } ?: io.pureg.launcher.core.wallpaper.WeatherCondition.CLEAR
        val isNightAstronomical = WallpaperStateResolver.resolveAstronomicalIsNight(
            snapshot = buildSnapshotFromPreferences(prefs),
            nowInstant = nowInstant,
            fallbackZoneId = fallbackZoneId,
            fallbackIsNight = prefs.cachedWeatherIsNight,
        )
        return WeatherState(
            cityName = prefs.weatherCity,
            temperatureCelsius = prefs.cachedTemperatureCelsius?.roundToInt(),
            condition = condition,
            cloudCoverPercent = realCloudCover,
            isNight = isNightAstronomical,
            isLoading = isSyncing,
            hasError = hasError,
            updatedAtMillis = prefs.cachedWeatherUpdatedAtMillis,
        )
    }

    fun resolveCurrentScene(
        prefs: LauncherPreferences,
        nowInstant: Instant,
        previewOverride: WallpaperPreviewOverride,
        fallbackZoneId: ZoneId = ZoneId.systemDefault(),
    ): ResolvedWallpaperScene {
        return WallpaperStateResolver.resolveScene(
            snapshot = buildSnapshotFromPreferences(prefs),
            nowInstant = nowInstant,
            fallbackZoneId = fallbackZoneId,
            previewOverride = previewOverride,
        )
    }

    private fun isDeviceOffline(): Boolean {
        val ctx = appContext ?: return false
        return runCatching {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return@runCatching false
            val network = cm.activeNetwork ?: return@runCatching true
            val capabilities = cm.getNetworkCapabilities(network) ?: return@runCatching true
            !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(false)
    }

    private fun classifySyncError(error: Throwable?): String =
        Companion.classifyError(error, isDeviceOffline = isDeviceOffline())

    companion object {
        const val ERROR_OFFLINE = "offline"
        const val ERROR_TIMEOUT = "timeout"
        const val ERROR_CITY_NOT_FOUND = "city_not_found"
        const val ERROR_REMOTE = "sync_failed"
        private const val SYNC_TTL_MILLIS = LocalAstronomyCalculator.TEN_MINUTE_BUCKET_MILLIS
        private const val MIN_BUCKET_SYNC_GAP_MILLIS = 3L * 60L * 1000L
        private const val FAILED_AUTO_RETRY_COOLDOWN_MILLIS = 5L * 60L * 1000L

        internal fun classifyError(
            error: Throwable?,
            isDeviceOffline: Boolean = false,
        ): String {
            if (isDeviceOffline) return ERROR_OFFLINE
            return when (error) {
                is SocketTimeoutException -> ERROR_TIMEOUT
                is UnknownHostException,
                is ConnectException,
                is NoRouteToHostException,
                is SocketException,
                -> ERROR_OFFLINE
                else -> error?.message?.trim()?.take(60)?.ifBlank { null } ?: ERROR_REMOTE
            }
        }
    }
}

/**
 * Coordena pesquisas de cidade no Open-Meteo mantendo distinção explícita entre
 * dispositivo sem ligação/erro de rede e ausência real de resultados.
 */
internal class CitySearchCoordinator(
    private val openMeteoClient: OpenMeteoClient,
    private val isOffline: () -> Boolean,
    private val classifyError: (Throwable?) -> String = { error ->
        DynamicWallpaperRepository.classifyError(error, isDeviceOffline = isOffline())
    },
) {
    private val searchSeq = AtomicLong(0L)

    private val _results = MutableStateFlow<List<OpenMeteoClient.GeocodingCity>>(emptyList())
    val results: StateFlow<List<OpenMeteoClient.GeocodingCity>> = _results.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    suspend fun search(query: String) {
        val seq = searchSeq.incrementAndGet()
        val cleaned = query.trim()
        if (cleaned.length < 2) {
            _results.value = emptyList()
            _error.value = null
            _isSearching.value = false
            return
        }
        if (isOffline()) {
            _results.value = emptyList()
            _error.value = DynamicWallpaperRepository.ERROR_OFFLINE
            _isSearching.value = false
            return
        }
        _isSearching.value = true
        _error.value = null
        try {
            val result = openMeteoClient.searchCitiesResult(cleaned)
            if (seq != searchSeq.get()) return
            if (result.isSuccess) {
                _results.value = OpenMeteoClient.deduplicateCities(
                    result.getOrDefault(emptyList()),
                    limit = OpenMeteoClient.MAX_CITY_SUGGESTIONS,
                )
                _error.value = null
            } else {
                _results.value = emptyList()
                _error.value = classifyError(result.exceptionOrNull())
            }
        } finally {
            if (seq == searchSeq.get()) {
                _isSearching.value = false
            }
        }
    }

    fun clear() {
        searchSeq.incrementAndGet()
        _results.value = emptyList()
        _error.value = null
        _isSearching.value = false
    }
}
