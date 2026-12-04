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
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.resolveDreamCapsuleColors
import io.pureg.launcher.ui.theme.resolveDreamCapsuleSurface
import io.pureg.launcher.ui.theme.resolveLiquidGlassPalette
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

    @Volatile
    private var lastDayPeriod: DayPeriod = DayPeriod.DAY
    private var lastAppliedStyleKey: Triple<MenuThemeMode, LiquidGlassVariant, DayPeriod>? = null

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
                    lastDayPeriod = scene?.period ?: fallbackDreamDayPeriod(tickMillis)
                    applyDreamWallpaper(scene)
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
        lastAppliedStyleKey = null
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

    /** Re-aplica o estilo apenas quando tema, variante de vidro ou Dia/Noite mudarem. */
    private fun maybeApplyThemeStyling(prefs: LauncherPreferences) {
        val styleKey = Triple(prefs.menuThemeMode, prefs.liquidGlassVariant, lastDayPeriod)
        if (styleKey == lastAppliedStyleKey) return
        lastAppliedStyleKey = styleKey
        applyThemeStyling(prefs.menuThemeMode, prefs.liquidGlassVariant, lastDayPeriod)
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
        theme: MenuThemeMode,
        variant: LiquidGlassVariant,
        period: DayPeriod,
    ) {
        val strokePx = dpToPx(1f).toInt().coerceAtLeast(1)

        val surfaceColor: Int
        val borderColor: Int
        val plaqueRadiusDp: Float
        val pillRadiusDp: Float
        val badgeBgColor: Int
        val badgeBorderColor: Int
        val badgeRadiusDp: Float

        when (theme) {
            MenuThemeMode.GOOGLE_TV -> {
                surfaceColor = 0xC2090C11.toInt()
                borderColor = 0x38EDF2FF.toInt()
                plaqueRadiusDp = 28f
                pillRadiusDp = 999f
                badgeBgColor = 0xFF1D2C4D.toInt()
                badgeBorderColor = 0x47EDF2FF.toInt()
                badgeRadiusDp = 999f
            }
            MenuThemeMode.LIQUID_GLASS -> {
                val palette = resolveLiquidGlassPalette(variant, period)
                val dreamColors = resolveDreamCapsuleColors(palette)
                // Cápsula branca leitosa em Modo Dia (texto antracite legível sobre qualquer
                // céu) e vidro fumado à noite — mesma política do overlay Compose.
                surfaceColor = dreamColors.surface.toArgb()
                borderColor = dreamColors.border.toArgb()
                plaqueRadiusDp = 32f
                pillRadiusDp = 999f
                badgeBgColor = dreamColors.iconBadgeContainer.toArgb()
                badgeBorderColor = dreamColors.iconBadgeBorder.toArgb()
                badgeRadiusDp = 999f
            }
            MenuThemeMode.NOTHING_OS -> {
                surfaceColor = 0xE606080B.toInt()
                borderColor = 0x66FFFFFF.toInt()
                plaqueRadiusDp = 14f
                pillRadiusDp = 10f
                badgeBgColor = 0xFF141820.toInt()
                badgeBorderColor = 0x66FFFFFF.toInt()
                badgeRadiusDp = 8f
            }
        }

        // Cores de texto: o Liquid Glass "Branco & Preto" inverte com o Dia/Noite;
        // os restantes temas mantêm o branco original do layout.
        val primaryTextColor: Int
        val weekdayTextColor: Int
        val subtitleTextColor: Int
        // Sombra do texto: em Modo Dia (cápsula clara) a sombra escura do XML produziria um
        // borrão sujo; usa um halo branco suave (mesma política de PureGTokens.TextShadow).
        val textShadowColor: Int
        val textShadowRadius: Float
        var textShadowDy = 2f
        if (theme == MenuThemeMode.LIQUID_GLASS) {
            val palette = resolveLiquidGlassPalette(variant, period)
            val dreamColors = resolveDreamCapsuleColors(palette)
            primaryTextColor = dreamColors.contentPrimary.toArgb()
            weekdayTextColor = dreamColors.contentSecondary.toArgb()
            subtitleTextColor = dreamColors.contentSecondary.toArgb()
            musicBadge?.imageTintList = ColorStateList.valueOf(dreamColors.iconBadgeTint.toArgb())
            if (dreamColors.isLightSurface) {
                textShadowColor = 0x59FFFFFF.toInt()
                textShadowRadius = 4f
                textShadowDy = 1f
            } else {
                textShadowColor = 0xE608090C.toInt()
                textShadowRadius = 6f
            }
        } else {
            primaryTextColor = 0xFFFFFFFF.toInt()
            weekdayTextColor = 0xEBFFFFFF.toInt()
            subtitleTextColor = 0xD1FFFFFF.toInt()
            musicBadge?.imageTintList = ColorStateList.valueOf(0xFFFFFFFF.toInt())
            textShadowColor = 0x8C080B14.toInt()
            textShadowRadius = 8f
        }
        clockText?.setTextColor(primaryTextColor)
        weekdayText?.setTextColor(weekdayTextColor)
        weatherText?.setTextColor(primaryTextColor)
        nowPlayingTitle?.setTextColor(primaryTextColor)
        nowPlayingSubtitle?.setTextColor(subtitleTextColor)
        // Sombra coerente com a cápsula (halo branco em Modo Dia, sombra escura à noite/restantes).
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

        if (theme == MenuThemeMode.NOTHING_OS) {
            nothingDot?.visibility = View.VISIBLE
            nothingDot?.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFFF420A6.toInt())
            }
            clockText?.typeface = Typeface.MONOSPACE
            weekdayText?.typeface = Typeface.MONOSPACE
            weatherText?.typeface = Typeface.MONOSPACE
            nowPlayingTitle?.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            nowPlayingSubtitle?.typeface = Typeface.MONOSPACE
        } else {
            nothingDot?.visibility = View.GONE
            clockText?.typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            weekdayText?.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            weatherText?.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            nowPlayingTitle?.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            nowPlayingSubtitle?.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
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
        clockText?.text = now.format(
            DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale),
        )
        weekdayText?.text = now.format(
            DateTimeFormatter.ofPattern("EEEE · d MMMM", locale),
        ).replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }

        if (advanceBurnIn) {
            val offset = ANTI_BURN_IN_OFFSETS[burnInStep % ANTI_BURN_IN_OFFSETS.size]
            burnInStep++
            clockPlaque?.translationX = offset.first
            clockPlaque?.translationY = offset.second
            weatherPill?.translationX = offset.first * 0.5f
            nowPlayingContainer?.translationX = -offset.first * 0.5f
        }
    }

    companion object {
        private val ANTI_BURN_IN_OFFSETS = listOf(
            0f to 0f,
            10f to -6f,
            -10f to 6f,
            6f to 8f,
        )
    }
}
