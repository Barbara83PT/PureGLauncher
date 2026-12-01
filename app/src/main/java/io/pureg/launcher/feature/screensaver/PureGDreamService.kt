package io.pureg.launcher.feature.screensaver

import android.content.Context
import android.graphics.Bitmap
import android.service.dreams.DreamService
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.allowRgb565
import coil3.request.bitmapConfig
import coil3.request.target
import io.pureg.launcher.PureGApplication
import io.pureg.launcher.R
import io.pureg.launcher.core.preferences.LauncherPreferences
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import io.pureg.launcher.core.system.LocaleHelper
import io.pureg.launcher.feature.media.NowPlayingState
import io.pureg.launcher.feature.wallpaper.domain.WallpaperPreviewOverride
import io.pureg.launcher.feature.weather.WeatherState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Protetor de ecrã / ecrã de bloqueio OLED da PureG Launcher.
 * Apresenta Horas, Dia da Semana, Meteorologia e "A Tocar Agora" configuráveis individualmente.
 */
class PureGDreamService : DreamService() {

    private var serviceScope: CoroutineScope? = null
    private var clockJob: Job? = null
    private val dreamMinuteTick = MutableStateFlow(System.currentTimeMillis())
    private var lastAppliedWallpaperUri: String? = null

    private var wallpaperImage: ImageView? = null
    private var widgetContainer: LinearLayout? = null
    private var clockText: TextView? = null
    private var weekdayText: TextView? = null
    private var weatherText: TextView? = null
    private var nowPlayingContainer: LinearLayout? = null
    private var nowPlayingTitle: TextView? = null
    private var nowPlayingSubtitle: TextView? = null

    private var burnInStep = 0

    override fun attachBaseContext(newBase: Context) {
        val savedLanguageTag = LauncherPreferencesRepository.readCachedLanguageTag(newBase)
        super.attachBaseContext(LocaleHelper.wrapContextIfNeeded(newBase, savedLanguageTag))
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        isScreenBright = false
        setContentView(R.layout.dream_screensaver)

        wallpaperImage = findViewById(R.id.dreamWallpaperImage)
        widgetContainer = findViewById(R.id.dreamWidgetContainer)
        clockText = findViewById(R.id.dreamClockText)
        weekdayText = findViewById(R.id.dreamWeekdayText)
        weatherText = findViewById(R.id.dreamWeatherText)
        nowPlayingContainer = findViewById(R.id.dreamNowPlayingContainer)
        nowPlayingTitle = findViewById(R.id.dreamNowPlayingTitle)
        nowPlayingSubtitle = findViewById(R.id.dreamNowPlayingSubtitle)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        serviceScope?.cancel()
        lastAppliedWallpaperUri = null
        dreamMinuteTick.value = System.currentTimeMillis()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        serviceScope = scope

        val container = (application as? PureGApplication)?.container
        if (container != null) {
            scope.launch {
                combine(
                    container.preferencesRepository.preferences,
                    container.dynamicWallpaperRepository.isSyncing,
                    container.dynamicWallpaperRepository.lastSyncError,
                    container.nowPlayingRepository.nowPlaying,
                ) { prefs, isSyncing, lastSyncError, nowPlaying ->
                    val weather = container.dynamicWallpaperRepository.buildWeatherState(
                        prefs = prefs,
                        isSyncing = isSyncing,
                        hasError = lastSyncError != null && prefs.cachedTemperatureCelsius == null,
                    )
                    Triple(prefs, weather, nowPlaying)
                }.collectLatest { (prefs, weather, nowPlaying) ->
                    applyWidgetState(prefs, weather, nowPlaying)
                }
            }

            scope.launch {
                combine(
                    container.preferencesRepository.preferences.distinctUntilChangedBy { prefs ->
                        listOf(
                            prefs.dynamicWallpaperEnabled,
                            prefs.wallpaperRemoteManifestUrl,
                            prefs.weatherCity,
                            prefs.weatherLatitude,
                            prefs.weatherLongitude,
                            prefs.cachedWeatherCode,
                            prefs.cachedWeatherIsNight,
                            prefs.cachedCloudCoverPercent,
                            prefs.cachedPrecipitationMm,
                            prefs.cachedTemperatureCelsius,
                            prefs.cachedSunriseEpochMillis,
                            prefs.cachedSunsetEpochMillis,
                            prefs.cachedWeatherTimezone,
                        )
                    },
                    dreamMinuteTick,
                ) { prefs, tickMillis ->
                    prefs to tickMillis
                }.collectLatest { (prefs, tickMillis) ->
                    val scene = if (prefs.dynamicWallpaperEnabled) {
                        withContext(Dispatchers.IO) {
                            container.wallpaperPackRepository.warmUpIndex()
                            container.dynamicWallpaperRepository.resolveCurrentScene(
                                prefs = prefs,
                                nowInstant = Instant.ofEpochMilli(tickMillis),
                                previewOverride = WallpaperPreviewOverride(),
                            )
                        }
                    } else {
                        null
                    }
                    applyDreamWallpaper(scene)
                }
            }
        } else {
            applyWidgetState(LauncherPreferences(), WeatherState(), null)
        }

        clockJob = scope.launch {
            while (isActive) {
                val nowMs = System.currentTimeMillis()
                dreamMinuteTick.value = nowMs
                updateClockAndAntiBurnIn(nowMs = nowMs, advanceBurnIn = true)
                if (container != null) {
                    launch {
                        container.dynamicWallpaperRepository.syncWeatherIfConfigured()
                    }
                }
                val delayMs = (60_000L - (nowMs % 60_000L)).coerceIn(1_000L, 60_000L)
                delay(delayMs)
            }
        }
    }

    override fun onDreamingStopped() {
        clockJob?.cancel()
        serviceScope?.cancel()
        serviceScope = null
        lastAppliedWallpaperUri = null
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        clockJob?.cancel()
        serviceScope?.cancel()
        serviceScope = null
        lastAppliedWallpaperUri = null
        wallpaperImage = null
        super.onDetachedFromWindow()
    }

    private fun applyDreamWallpaper(
        scene: io.pureg.launcher.feature.wallpaper.domain.ResolvedWallpaperScene?,
    ) {
        val imageView = wallpaperImage ?: return
        val nextUri = scene?.primaryImageUri
        if (nextUri == null) {
            if (lastAppliedWallpaperUri != null || imageView.visibility != View.GONE) {
                lastAppliedWallpaperUri = null
                imageView.setImageDrawable(null)
                imageView.visibility = View.GONE
            }
            return
        }
        imageView.visibility = View.VISIBLE
        if (nextUri == lastAppliedWallpaperUri) {
            return
        }
        lastAppliedWallpaperUri = nextUri
        val request = ImageRequest.Builder(this)
            .data(nextUri)
            .size(1280, 720)
            .bitmapConfig(Bitmap.Config.RGB_565)
            .allowRgb565(true)
            .allowHardware(true)
            .target(imageView)
            .build()
        SingletonImageLoader.get(this).enqueue(request)
    }

    private fun applyWidgetState(
        prefs: LauncherPreferences,
        weather: WeatherState,
        nowPlaying: NowPlayingState?,
    ) {
        clockText?.visibility = if (prefs.dreamShowClock) View.VISIBLE else View.GONE
        weekdayText?.visibility = if (prefs.dreamShowWeekday) View.VISIBLE else View.GONE

        val temp = weather.temperatureCelsius
        if (prefs.dreamShowWeather && weather.isConfigured && temp != null) {
            weatherText?.visibility = View.VISIBLE
            weatherText?.text = getString(
                R.string.weather_temp_format,
                temp,
                getString(weather.conditionLabelRes()),
                weather.cityName,
            )
        } else {
            weatherText?.visibility = View.GONE
        }

        if (prefs.dreamShowNowPlaying && nowPlaying != null) {
            nowPlayingContainer?.visibility = View.VISIBLE
            nowPlayingTitle?.text = nowPlaying.title
            nowPlayingSubtitle?.text = if (nowPlaying.artist.isNotBlank()) {
                getString(R.string.now_playing_source_format, nowPlaying.artist, nowPlaying.appLabel)
            } else {
                nowPlaying.appLabel
            }
        } else {
            nowPlayingContainer?.visibility = View.GONE
        }

        updateClockAndAntiBurnIn(nowMs = System.currentTimeMillis(), advanceBurnIn = false)
    }

    private fun updateClockAndAntiBurnIn(
        nowMs: Long = System.currentTimeMillis(),
        advanceBurnIn: Boolean = true,
    ) {
        val locale = Locale.getDefault()
        val now = Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault())
        clockText?.text = now.format(
            DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale),
        )
        weekdayText?.text = now.format(
            DateTimeFormatter.ofPattern("EEEE, d MMMM", locale),
        ).replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }

        if (advanceBurnIn) {
            val offset = ANTI_BURN_IN_OFFSETS[burnInStep % ANTI_BURN_IN_OFFSETS.size]
            burnInStep++
            widgetContainer?.translationX = offset.first
            widgetContainer?.translationY = offset.second
        }
    }

    companion object {
        private val ANTI_BURN_IN_OFFSETS = listOf(
            0f to 0f,
            16f to -8f,
            -12f to -14f,
            10f to 6f,
        )
    }
}
