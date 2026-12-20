package io.pureg.launcher.feature.screensaver

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.service.dreams.DreamService
import android.util.TypedValue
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
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import io.pureg.launcher.PureGApplication
import io.pureg.launcher.R
import io.pureg.launcher.core.preferences.LauncherPreferences
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import io.pureg.launcher.core.system.LocaleHelper
import io.pureg.launcher.feature.media.NowPlayingState
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.WallpaperPreviewOverride
import io.pureg.launcher.feature.wallpaper.domain.WallpaperStateResolver
import io.pureg.launcher.feature.weather.WeatherState
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.resolveDesignProfile
import io.pureg.launcher.ui.theme.resolveVisualScheme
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
 * Protetor de ecrã / ecrã de bloqueio da PureG Launcher (Ideia 5 — Placa Central Ambient).
 * Mantém o wallpaper a 100% de brilho, texto 100% branco e adapta placas, bordas e tipografia
 * aos 3 temas oficiais (Google TV, Liquid Glass e Nothing OS).
 */
class PureGDreamService : DreamService() {

    private var serviceScope: CoroutineScope? = null
    private var clockJob: Job? = null
    private val dreamMinuteTick = MutableStateFlow(System.currentTimeMillis())
    private var lastAppliedWallpaperUri: String? = null
    private var activeWallpaperDisposable: coil3.request.Disposable? = null

    @Volatile
    private var lastDayPeriod: DayPeriod = DayPeriod.DAY
    private var lastAppliedStyleKey: Pair<PureGDesignProfile, DayPeriod>? = null

    @Volatile
    private var latestWeatherUpdatedAtMillis: Long = 0L

    @Volatile
    private var lastWeatherSyncAttemptMillis: Long = 0L

    private var wallpaperImage: ImageView? = null
    private var clockPlaque: LinearLayout? = null
    private var clockText: TextView? = null
    private var weekdayText: TextView? = null
    private var weatherPill: LinearLayout? = null
    private var nothingDot: View? = null
    private var weatherText: TextView? = null
    private var nowPlayingContainer: LinearLayout? = null
    private var musicBadge: ImageView? = null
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
        isScreenBright = true
        setContentView(R.layout.dream_screensaver)

        // Fundo inicial por período (sem flash "Material Noite" em temas Dia):
        // uiMode tem precedência; sem leitura segura, assume Dia solar por omissão.
        // O styling completo por perfil aplica-se logo a seguir via applyThemeStyling.
        val isNightUi = resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        findViewById<View>(R.id.dreamRoot)?.setBackgroundColor(
            if (isNightUi) 0xFF090C11.toInt() else 0xFFF3F3FA.toInt(),
        )

        wallpaperImage = findViewById(R.id.dreamWallpaperImage)
        clockPlaque = findViewById(R.id.dreamClockPlaque)
        clockText = findViewById(R.id.dreamClockText)
        weekdayText = findViewById(R.id.dreamWeekdayText)
        weatherPill = findViewById(R.id.dreamWeatherPill)
        nothingDot = findViewById(R.id.dreamNothingDot)
        weatherText = findViewById(R.id.dreamWeatherText)
        nowPlayingContainer = findViewById(R.id.dreamNowPlayingContainer)
        musicBadge = findViewById(R.id.dreamMusicBadge)
        nowPlayingTitle = findViewById(R.id.dreamNowPlayingTitle)
        nowPlayingSubtitle = findViewById(R.id.dreamNowPlayingSubtitle)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        serviceScope?.cancel()
        lastAppliedWallpaperUri = null
        lastAppliedStyleKey = null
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
                    latestWeatherUpdatedAtMillis = prefs.cachedWeatherUpdatedAtMillis
                    applyWidgetState(prefs, weather, nowPlaying)
                }
            }

            scope.launch {
                combine(
                    container.preferencesRepository.preferences.distinctUntilChangedBy { prefs ->
                        listOf(
                            prefs.dynamicWallpaperEnabled,
                            prefs.dynamicWallpaperChristmasMode,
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
                    lastDayPeriod = scene?.period ?: fallbackDreamDayPeriod(tickMillis)
                    val memSnap = io.pureg.launcher.core.performance.DeviceMemoryMonitor(this@PureGDreamService)
                        .readSnapshot()
                    val dreamUltraLight = io.pureg.launcher.core.performance.DeviceMemoryProfile.evaluate(
                        isSystemLowRam = memSnap.isSystemLowRam,
                        totalRamBytes = memSnap.totalRamBytes,
                        memoryMode = prefs.memoryProfileMode,
                    ).ultraLightActive
                    applyDreamWallpaper(scene, ultraLightActive = dreamUltraLight)
                    // O Dia/Noite pode mudar ao longo do sonho — re-aplica o estilo se mudar.
                    maybeApplyThemeStyling(prefs)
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
                if (container != null &&
                    shouldTriggerDreamWeatherSync(
                        nowMs = nowMs,
                        lastAttemptMs = lastWeatherSyncAttemptMillis,
                        cachedUpdatedAtMs = latestWeatherUpdatedAtMillis,
                    )
                ) {
                    lastWeatherSyncAttemptMillis = nowMs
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
        activeWallpaperDisposable?.dispose()
        activeWallpaperDisposable = null
        wallpaperImage?.setImageDrawable(null)
        lastAppliedWallpaperUri = null
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        clockJob?.cancel()
        clockJob = null
        serviceScope?.cancel()
        serviceScope = null
        activeWallpaperDisposable?.dispose()
        activeWallpaperDisposable = null
        wallpaperImage?.setImageDrawable(null)
        lastAppliedWallpaperUri = null
        lastAppliedStyleKey = null
        clearViewReferences()
        super.onDetachedFromWindow()
    }

    internal fun clearViewReferences() {
        wallpaperImage = null
        clockPlaque = null
        clockText = null
        weekdayText = null
        weatherPill = null
        nothingDot = null
        weatherText = null
        nowPlayingContainer = null
        musicBadge = null
        nowPlayingTitle = null
        nowPlayingSubtitle = null
    }

    internal fun hasAnyRetainedViewReference(): Boolean = listOf(
        wallpaperImage,
        clockPlaque,
        clockText,
        weekdayText,
        weatherPill,
        nothingDot,
        weatherText,
        nowPlayingContainer,
        musicBadge,
        nowPlayingTitle,
        nowPlayingSubtitle,
    ).any { it != null }

    private fun applyDreamWallpaper(
        scene: io.pureg.launcher.feature.wallpaper.domain.ResolvedWallpaperScene?,
        ultraLightActive: Boolean,
    ) {
        val imageView = wallpaperImage ?: return
        val nextUri = scene?.primaryImageUri
        if (nextUri == null) {
            if (lastAppliedWallpaperUri != null || imageView.visibility != View.GONE) {
                activeWallpaperDisposable?.dispose()
                activeWallpaperDisposable = null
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
        activeWallpaperDisposable?.dispose()
        lastAppliedWallpaperUri = nextUri
        val request = ImageRequest.Builder(this)
            .data(nextUri)
            .size(1280, 720)
            .bitmapConfig(Bitmap.Config.RGB_565)
            .allowRgb565(true)
            .allowHardware(!ultraLightActive)
            .target(imageView)
            .build()
        activeWallpaperDisposable = SingletonImageLoader.get(this).enqueue(request)
    }

    private fun applyWidgetState(
        prefs: LauncherPreferences,
        weather: WeatherState,
        nowPlaying: NowPlayingState?,
    ) {
        maybeApplyThemeStyling(prefs)

        val showClock = prefs.dreamShowClock
        val showWeekday = prefs.dreamShowWeekday
        clockText?.visibility = if (showClock) View.VISIBLE else View.GONE
        weekdayText?.visibility = if (showWeekday) View.VISIBLE else View.GONE
        clockPlaque?.visibility = if (showClock || showWeekday) View.VISIBLE else View.GONE

        val temp = weather.temperatureCelsius
        if (prefs.dreamShowWeather && weather.isConfigured && temp != null) {
            weatherPill?.visibility = View.VISIBLE
            weatherText?.text = getString(
                R.string.weather_temp_format,
                temp,
                getString(weather.conditionLabelRes()),
                weather.cityName,
            )
        } else {
            weatherPill?.visibility = View.GONE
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

    /** Re-aplica o estilo apenas quando perfil visual ou Dia/Noite mudarem. */
    private fun maybeApplyThemeStyling(prefs: LauncherPreferences) {
        val effectivePeriod = prefs.glassDayNightMode.resolveDayPeriod(lastDayPeriod)
        val profile = resolveDesignProfile(
            menuThemeMode = prefs.menuThemeMode,
            materialVariant = prefs.materialVariant,
            liquidGlassVariant = prefs.liquidGlassVariant,
            nothingVariant = prefs.nothingVariant,
        )
        val styleKey = profile to effectivePeriod
        if (styleKey == lastAppliedStyleKey) return
        lastAppliedStyleKey = styleKey
        applyThemeStyling(profile, effectivePeriod)
    }

    /** Dia/Noite quando não há cena de wallpaper dinâmico (limites solares por omissão). */
    private fun fallbackDreamDayPeriod(tickMillis: Long): DayPeriod {
        val now = Instant.ofEpochMilli(tickMillis).atZone(ZoneId.systemDefault())
        val minutesOfDay = now.hour * 60.0 + now.minute + now.second / 60.0
        return WallpaperStateResolver.resolveDayPeriod(
            nowMinutesOfDay = minutesOfDay,
            sunriseMinutesOfDay = WallpaperStateResolver.DEFAULT_SUNRISE_MINUTES,
            sunsetMinutesOfDay = WallpaperStateResolver.DEFAULT_SUNSET_MINUTES,
        )
    }

    private fun applyThemeStyling(
        profile: PureGDesignProfile,
        period: DayPeriod,
    ) {
        val scheme = resolveVisualScheme(profile, period)
        val strokePx = dpToPx(1f).toInt().coerceAtLeast(1)

        val surfaceColor = when {
            profile.isGlass && scheme.isDay -> scheme.surfaceContainerLowest.copy(alpha = 0.80f).toArgb()
            profile.isGlass -> scheme.surface.copy(alpha = 0.62f).toArgb()
            profile.isNothing -> scheme.surfaceDim.copy(alpha = 0.92f).toArgb()
            else -> scheme.surfaceContainerLow.copy(alpha = 0.95f).toArgb()
        }
        val borderColor = if (profile.isGlass && scheme.isDay) {
            0xCCFFFFFF.toInt()
        } else {
            scheme.outlineVariant.copy(alpha = 0.65f).toArgb()
        }
        val plaqueRadiusDp = when {
            profile.isNothing -> 14f
            profile.isGlass -> 28f
            else -> 18f
        }
        val pillRadiusDp = 999f
        val badgeBgColor = scheme.primaryContainer.toArgb()
        val badgeBorderColor = scheme.primary.copy(alpha = 0.45f).toArgb()
        val badgeRadiusDp = if (profile.isNothing) 8f else 999f

        val primaryTextColor = scheme.onSurface.toArgb()
        val weekdayTextColor = scheme.onSurfaceVariant.toArgb()
        val subtitleTextColor = scheme.onSurfaceVariant.toArgb()
        musicBadge?.imageTintList = ColorStateList.valueOf(scheme.onPrimaryContainer.toArgb())

        val textShadowColor = if (scheme.isDay) 0x40FFFFFF else 0x80080B14.toInt()
        val textShadowRadius = if (scheme.isDay) 3f else 6f
        val textShadowDy = if (scheme.isDay) 1f else 2f

        clockText?.setTextColor(primaryTextColor)
        weekdayText?.setTextColor(weekdayTextColor)
        weatherText?.setTextColor(primaryTextColor)
        nowPlayingTitle?.setTextColor(primaryTextColor)
        nowPlayingSubtitle?.setTextColor(subtitleTextColor)
        listOf(clockText, weekdayText, weatherText, nowPlayingTitle, nowPlayingSubtitle)
            .filterNotNull()
            .forEach { textView ->
                textView.setShadowLayer(textShadowRadius, 0f, textShadowDy, textShadowColor)
            }

        clockPlaque?.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(plaqueRadiusDp)
            setColor(surfaceColor)
            setStroke(strokePx, borderColor)
        }

        val pillBg = {
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(pillRadiusDp)
                setColor(surfaceColor)
                setStroke(strokePx, borderColor)
            }
        }
        weatherPill?.background = pillBg()
        nowPlayingContainer?.background = pillBg()

        musicBadge?.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(badgeRadiusDp)
            setColor(badgeBgColor)
            setStroke(strokePx, badgeBorderColor)
        }

        when {
            profile == PureGDesignProfile.NOTHING_DOT -> {
                nothingDot?.visibility = View.VISIBLE
                nothingDot?.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(scheme.error.toArgb())
                }
                val dotFont = ResourcesCompat.getFont(this, R.font.tiny5_regular) ?: Typeface.MONOSPACE
                val bodyFont = ResourcesCompat.getFont(this, R.font.space_grotesk_medium) ?: Typeface.SANS_SERIF
                val monoFont = ResourcesCompat.getFont(this, R.font.spline_sans_mono_regular) ?: Typeface.MONOSPACE
                clockText?.typeface = dotFont
                weekdayText?.typeface = monoFont
                weatherText?.typeface = monoFont
                nowPlayingTitle?.typeface = bodyFont
                nowPlayingSubtitle?.typeface = monoFont
            }
            profile.isGlass -> {
                nothingDot?.visibility = View.GONE
                val displayFont = ResourcesCompat.getFont(this, R.font.wix_madefor_display_bold) ?: Typeface.SANS_SERIF
                val bodyFont = ResourcesCompat.getFont(this, R.font.instrument_sans_regular) ?: Typeface.SANS_SERIF
                clockText?.typeface = displayFont
                weekdayText?.typeface = bodyFont
                weatherText?.typeface = bodyFont
                nowPlayingTitle?.typeface = displayFont
                nowPlayingSubtitle?.typeface = bodyFont
            }
            else -> {
                nothingDot?.visibility = View.GONE
                clockText?.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                weekdayText?.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                weatherText?.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                nowPlayingTitle?.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                nowPlayingSubtitle?.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            }
        }
    }

    private fun dpToPx(dp: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        dp,
        resources.displayMetrics,
    )

    private fun updateClockAndAntiBurnIn(
        nowMs: Long = System.currentTimeMillis(),
        advanceBurnIn: Boolean = true,
    ) {
        val locale = Locale.getDefault()
        val now = Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault())
        clockText?.fontFeatureSettings = "tnum"
        clockText?.text = now.format(
            DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale),
        )
        weekdayText?.text = now.format(
            DateTimeFormatter.ofPattern("EEEE · d MMMM", locale),
        ).replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }

        // Mantém as cápsulas imóveis (zero pixel-shift/tremor) e algarismos tabulares fixos.
        clockPlaque?.translationX = 0f
        clockPlaque?.translationY = 0f
        weatherPill?.translationX = 0f
        nowPlayingContainer?.translationX = 0f
    }

    companion object {
        private const val DREAM_WEATHER_SYNC_TTL_MS = 10L * 60L * 1000L

        internal fun shouldTriggerDreamWeatherSync(
            nowMs: Long,
            lastAttemptMs: Long,
            cachedUpdatedAtMs: Long,
            ttlMs: Long = DREAM_WEATHER_SYNC_TTL_MS,
        ): Boolean {
            val attemptExpired = lastAttemptMs <= 0L || (nowMs - lastAttemptMs) >= ttlMs
            val cacheExpired = cachedUpdatedAtMs <= 0L || (nowMs - cachedUpdatedAtMs) >= ttlMs
            return attemptExpired && cacheExpired
        }
    }
}
