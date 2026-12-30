package io.pureg.launcher.feature.screensaver

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.service.dreams.DreamService
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import io.pureg.launcher.PureGApplication
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.DeviceMemoryMonitor
import io.pureg.launcher.core.preferences.LauncherPreferences
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import io.pureg.launcher.core.system.LocaleHelper
import io.pureg.launcher.core.wallpaper.WeatherCondition as CoreWeatherCondition
import io.pureg.launcher.feature.media.NowPlayingState
import io.pureg.launcher.feature.wallpaper.data.CustomPhotoProcessor
import io.pureg.launcher.feature.wallpaper.domain.CustomPhotoWeatherIntensity
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.ResolvedWallpaperScene
import io.pureg.launcher.feature.wallpaper.domain.WallpaperSourceMode
import io.pureg.launcher.feature.wallpaper.domain.WallpaperStateResolver
import io.pureg.launcher.feature.wallpaper.domain.WeatherCondition as DomainWeatherCondition
import io.pureg.launcher.feature.wallpaper.ui.MinimalSkyAssetCache
import io.pureg.launcher.feature.wallpaper.ui.MoonPhaseSprite
import io.pureg.launcher.feature.wallpaper.ui.RAIN_NATURAL_SKEW_DEG
import io.pureg.launcher.feature.wallpaper.ui.SNOW_NATURAL_SKEW_DEG
import io.pureg.launcher.feature.wallpaper.ui.SkyDecodeTier
import io.pureg.launcher.feature.wallpaper.ui.SUN_CORE_BASE_RADIUS_PX
import io.pureg.launcher.feature.wallpaper.ui.SUN_DAY_BASE_SIDE_PX
import io.pureg.launcher.feature.wallpaper.ui.SUN_GOLDEN_BASE_SIDE_PX
import io.pureg.launcher.feature.wallpaper.ui.SunSpriteAsset
import io.pureg.launcher.feature.wallpaper.ui.WeatherOverlayAsset
import io.pureg.launcher.feature.wallpaper.ui.resolveContinuousSkyPalette
import io.pureg.launcher.feature.wallpaper.ui.resolveCustomPhotoNightDimmingAlpha
import io.pureg.launcher.feature.wallpaper.ui.resolveCustomPhotoOverlaySpec
import io.pureg.launcher.feature.wallpaper.ui.resolveCustomPhotoSolarGlowOriginX
import io.pureg.launcher.feature.wallpaper.ui.resolveEffectiveSkyMotionProfile
import io.pureg.launcher.feature.wallpaper.ui.resolveMoonAlpha
import io.pureg.launcher.feature.wallpaper.ui.resolveMoonBreakthroughAlpha
import io.pureg.launcher.feature.wallpaper.ui.resolveMoonHaloPeakAlpha
import io.pureg.launcher.feature.wallpaper.ui.resolveMoonHaloRadiusPx
import io.pureg.launcher.feature.wallpaper.ui.resolveMoonOrientationSpec
import io.pureg.launcher.feature.wallpaper.ui.resolveMoonSpriteSizePx
import io.pureg.launcher.feature.wallpaper.ui.resolveSunCoreScale
import io.pureg.launcher.feature.wallpaper.ui.resolveSunDiscScale
import io.pureg.launcher.feature.wallpaper.ui.resolveSunHaloRadiusPx
import io.pureg.launcher.feature.wallpaper.ui.resolveSkyPalette
import io.pureg.launcher.feature.wallpaper.ui.resolveSkyPhaseBlend
import io.pureg.launcher.feature.wallpaper.ui.resolveSolarWindowSpec
import io.pureg.launcher.feature.wallpaper.ui.resolveWeatherPhotoOverlays
import io.pureg.launcher.feature.weather.MoonPhaseCalculator
import io.pureg.launcher.feature.weather.WeatherState
import io.pureg.launcher.ui.components.WeatherGlyphKind
import io.pureg.launcher.ui.components.formatGlassAmbientWeatherSubtitle
import io.pureg.launcher.ui.components.resolveAmbientPillMaxWidthsDp
import io.pureg.launcher.ui.components.resolveAmbientScreensaverStyle
import io.pureg.launcher.ui.components.resolveWeatherGlyphKind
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * Protetor de ecrã / ecrã de bloqueio da PureG Launcher (Ideia 5 — Placa Central Ambient).
 * Renderiza os mesmos fundos fotográficos reais do Launcher (Modo A: 25 `.webp` Full HD /
 * Modo B: `custom_photo.webp` + overlays fotográficos) respeitando o perfil de RAM
 * (`STATIC_720P_RGB565` vs `ANIMATED_1080P`) e libertando tudo em `onDreamingStopped` /
 * `onDetachedFromWindow`.
 */
class PureGDreamService : DreamService() {

    private var serviceScope: CoroutineScope? = null
    private var clockJob: Job? = null
    private val dreamMinuteTick = MutableStateFlow(System.currentTimeMillis())
    private var lastAppliedWallpaperKey: String? = null
    private var activeDreamBitmap: Bitmap? = null

    @Volatile
    private var lastDayPeriod: DayPeriod = DayPeriod.DAY
    private var lastAppliedStyleKey: Pair<PureGDesignProfile, DayPeriod>? = null

    @Volatile
    private var latestWeatherUpdatedAtMillis: Long = 0L

    @Volatile
    private var lastWeatherSyncAttemptMillis: Long = 0L

    private var wallpaperImage: ImageView? = null
    private var materialRadialScrimView: View? = null
    private var clockPlaque: LinearLayout? = null
    private var clockText: TextView? = null
    private var weekdayText: TextView? = null
    private var weatherPill: LinearLayout? = null
    private var nothingDot: View? = null
    private var weatherIconView: ImageView? = null
    private var weatherText: TextView? = null
    private var latestWeatherCondition: CoreWeatherCondition = CoreWeatherCondition.CLEAR
    private var latestWeatherIsNight: Boolean = false
    private var latestWeatherTempCond: String? = null
    private var latestShowWeekday: Boolean = true
    private var lastWeatherIconKey: Triple<PureGDesignProfile, WeatherGlyphKind, Int>? = null
    private var nowPlayingContainer: LinearLayout? = null
    private var musicBadge: ImageView? = null
    private var nowPlayingTitle: TextView? = null
    private var nowPlayingSubtitle: TextView? = null
    private var glassDock: FrameLayout? = null
    private var glassDockSpecular: View? = null
    private var glassClockSection: LinearLayout? = null
    private var glassClockText: TextView? = null
    private var glassDateText: TextView? = null
    private var glassDivider1: View? = null
    private var glassWeatherSection: LinearLayout? = null
    private var glassWeatherIcon: ImageView? = null
    private var glassTempText: TextView? = null
    private var glassWeatherSubtitle: TextView? = null
    private var glassDivider2: View? = null
    private var glassMediaSection: LinearLayout? = null
    private var glassMusicBadge: ImageView? = null
    private var glassMediaTitle: TextView? = null
    private var glassMediaSubtitle: TextView? = null
    private var lastGlassWeatherIconKey: Pair<WeatherGlyphKind, Int>? = null
    private var nothingBar: LinearLayout? = null
    private var nothingClockSection: LinearLayout? = null
    private var nothingBarDot: View? = null
    private var nothingClockLabel: TextView? = null
    private var nothingClockText: TextView? = null
    private var nothingDivider1: View? = null
    private var nothingDateSection: LinearLayout? = null
    private var nothingDateLabel: TextView? = null
    private var nothingDateText: TextView? = null
    private var nothingAstroText: TextView? = null
    private var nothingDivider2: View? = null
    private var nothingWeatherSection: LinearLayout? = null
    private var nothingWeatherLabel: TextView? = null
    private var nothingWeatherIcon: ImageView? = null
    private var nothingWeatherPrimary: TextView? = null
    private var nothingWeatherCity: TextView? = null
    private var nothingMediaStrip: LinearLayout? = null
    private var nothingMediaDot: View? = null
    private var nothingMediaText: TextView? = null
    private var lastNothingWeatherIconKey: Pair<WeatherGlyphKind, Int>? = null
    private var activeDreamProfile: PureGDesignProfile = PureGDesignProfile.MATERIAL_TONAL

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

        val isNightUi = resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        findViewById<View>(R.id.dreamRoot)?.setBackgroundColor(
            if (isNightUi) 0xFF090C11.toInt() else 0xFFF3F3FA.toInt(),
        )

        wallpaperImage = findViewById(R.id.dreamWallpaperImage)
        findViewById<FrameLayout>(R.id.dreamRoot)?.let { root ->
            val scrim = View(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                )
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                visibility = View.GONE
            }
            root.addView(scrim, 1)
            materialRadialScrimView = scrim
        }
        clockPlaque = findViewById(R.id.dreamClockPlaque)
        clockText = findViewById(R.id.dreamClockText)
        weekdayText = findViewById(R.id.dreamWeekdayText)
        weatherPill = findViewById(R.id.dreamWeatherPill)
        nothingDot = findViewById(R.id.dreamNothingDot)
        weatherText = findViewById(R.id.dreamWeatherText)
        weatherPill?.let { pill ->
            val iconSizePx = dpToPx(18f).roundToInt()
            val iconEndMarginPx = dpToPx(10f).roundToInt()
            val iconView = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(iconSizePx, iconSizePx).apply {
                    marginEnd = iconEndMarginPx
                }
                scaleType = ImageView.ScaleType.FIT_CENTER
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                visibility = View.GONE
            }
            pill.addView(iconView, 1)
            weatherIconView = iconView
        }
        nowPlayingContainer = findViewById(R.id.dreamNowPlayingContainer)
        musicBadge = findViewById(R.id.dreamMusicBadge)
        nowPlayingTitle = findViewById(R.id.dreamNowPlayingTitle)
        nowPlayingSubtitle = findViewById(R.id.dreamNowPlayingSubtitle)
        glassDock = findViewById(R.id.dreamGlassDock)
        glassDockSpecular = findViewById(R.id.dreamGlassDockSpecular)
        glassClockSection = findViewById(R.id.dreamGlassClockSection)
        glassClockText = findViewById(R.id.dreamGlassClockText)
        glassDateText = findViewById(R.id.dreamGlassDateText)
        glassDivider1 = findViewById(R.id.dreamGlassDivider1)
        glassWeatherSection = findViewById(R.id.dreamGlassWeatherSection)
        glassWeatherIcon = findViewById(R.id.dreamGlassWeatherIcon)
        glassTempText = findViewById(R.id.dreamGlassTempText)
        glassWeatherSubtitle = findViewById(R.id.dreamGlassWeatherSubtitle)
        glassDivider2 = findViewById(R.id.dreamGlassDivider2)
        glassMediaSection = findViewById(R.id.dreamGlassMediaSection)
        glassMusicBadge = findViewById(R.id.dreamGlassMusicBadge)
        glassMediaTitle = findViewById(R.id.dreamGlassMediaTitle)
        glassMediaSubtitle = findViewById(R.id.dreamGlassMediaSubtitle)
        nothingBar = findViewById(R.id.dreamNothingBar)
        nothingClockSection = findViewById(R.id.dreamNothingClockSection)
        nothingBarDot = findViewById(R.id.dreamNothingBarDot)
        nothingClockLabel = findViewById(R.id.dreamNothingClockLabel)
        nothingClockText = findViewById(R.id.dreamNothingClockText)
        nothingDivider1 = findViewById(R.id.dreamNothingDivider1)
        nothingDateSection = findViewById(R.id.dreamNothingDateSection)
        nothingDateLabel = findViewById(R.id.dreamNothingDateLabel)
        nothingDateText = findViewById(R.id.dreamNothingDateText)
        nothingAstroText = findViewById(R.id.dreamNothingAstroText)
        nothingDivider2 = findViewById(R.id.dreamNothingDivider2)
        nothingWeatherSection = findViewById(R.id.dreamNothingWeatherSection)
        nothingWeatherLabel = findViewById(R.id.dreamNothingWeatherLabel)
        nothingWeatherIcon = findViewById(R.id.dreamNothingWeatherIcon)
        nothingWeatherPrimary = findViewById(R.id.dreamNothingWeatherPrimary)
        nothingWeatherCity = findViewById(R.id.dreamNothingWeatherCity)
        nothingMediaStrip = findViewById(R.id.dreamNothingMediaStrip)
        nothingMediaDot = findViewById(R.id.dreamNothingMediaDot)
        nothingMediaText = findViewById(R.id.dreamNothingMediaText)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        serviceScope?.cancel()
        lastAppliedWallpaperKey = null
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
                            prefs.wallpaperSourceMode,
                            prefs.skyMotionMode,
                            prefs.customPhotoUpdatedAt,
                            prefs.customPhotoWeatherIntensity,
                            prefs.customPhotoNightDimming,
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
                    val (scene, decodeTier) = withContext(Dispatchers.IO) {
                        val resolvedScene = if (prefs.dynamicWallpaperEnabled) {
                            container.dynamicWallpaperRepository.resolveCurrentScene(
                                prefs = prefs,
                                nowInstant = Instant.ofEpochMilli(tickMillis),
                                previewOverride = io.pureg.launcher.feature.wallpaper.domain.WallpaperPreviewOverride(),
                            )
                        } else {
                            null
                        }
                        val memSnap = DeviceMemoryMonitor(this@PureGDreamService).readSnapshot()
                        val motionProfile = resolveEffectiveSkyMotionProfile(
                            skyMotionMode = prefs.skyMotionMode,
                            totalRamBytes = memSnap.totalRamBytes,
                            isSystemLowRam = memSnap.isSystemLowRam,
                        )
                        resolvedScene to motionProfile.decodeTier
                    }
                    lastDayPeriod = scene?.period ?: fallbackDreamDayPeriod(tickMillis)
                    applyDreamWallpaper(
                        prefs = prefs,
                        scene = scene,
                        decodeTier = decodeTier,
                    )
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
                updateClockAndAntiBurnIn(nowMs = nowMs)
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
        clockJob = null
        serviceScope?.cancel()
        serviceScope = null
        releaseDreamWallpaperResources()
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        clockJob?.cancel()
        clockJob = null
        serviceScope?.cancel()
        serviceScope = null
        releaseDreamWallpaperResources()
        lastAppliedStyleKey = null
        clearViewReferences()
        super.onDetachedFromWindow()
    }

    private fun releaseDreamWallpaperResources() {
        wallpaperImage?.setImageDrawable(null)
        activeDreamBitmap = null
        lastAppliedWallpaperKey = null
    }

    internal fun clearViewReferences() {
        wallpaperImage = null
        materialRadialScrimView = null
        clockPlaque = null
        clockText = null
        weekdayText = null
        weatherPill = null
        nothingDot = null
        weatherIconView = null
        lastWeatherIconKey = null
        weatherText = null
        nowPlayingContainer = null
        musicBadge = null
        nowPlayingTitle = null
        nowPlayingSubtitle = null
        glassDock = null
        glassDockSpecular = null
        glassClockSection = null
        glassClockText = null
        glassDateText = null
        glassDivider1 = null
        glassWeatherSection = null
        glassWeatherIcon = null
        glassTempText = null
        glassWeatherSubtitle = null
        glassDivider2 = null
        glassMediaSection = null
        glassMusicBadge = null
        glassMediaTitle = null
        glassMediaSubtitle = null
        lastGlassWeatherIconKey = null
        nothingBar = null
        nothingClockSection = null
        nothingBarDot = null
        nothingClockLabel = null
        nothingClockText = null
        nothingDivider1 = null
        nothingDateSection = null
        nothingDateLabel = null
        nothingDateText = null
        nothingAstroText = null
        nothingDivider2 = null
        nothingWeatherSection = null
        nothingWeatherLabel = null
        nothingWeatherIcon = null
        nothingWeatherPrimary = null
        nothingWeatherCity = null
        nothingMediaStrip = null
        nothingMediaDot = null
        nothingMediaText = null
        lastNothingWeatherIconKey = null
    }

    private suspend fun applyDreamWallpaper(
        prefs: LauncherPreferences,
        scene: ResolvedWallpaperScene?,
        decodeTier: SkyDecodeTier,
    ) {
        val imageView = wallpaperImage ?: return
        if (scene == null) {
            if (lastAppliedWallpaperKey != null || imageView.visibility != View.GONE) {
                imageView.setImageDrawable(null)
                activeDreamBitmap = null
                lastAppliedWallpaperKey = null
                imageView.visibility = View.GONE
            }
            return
        }

        val elevBucket = if (scene.solarElevationDeg.isFinite()) (scene.solarElevationDeg / 2f).roundToInt() else 999
        val renderKey = buildString {
            append(prefs.wallpaperSourceMode.storedValue).append(':')
            append(decodeTier.name).append(':')
            append(scene.period.assetKey).append(':')
            append(scene.condition.assetKey).append(':')
            append(scene.cloudCoverPercent).append(':')
            append(elevBucket).append(':')
            append(scene.isSolarAfternoon).append(':')
            append(scene.moonPhaseIndex).append(':')
            append(scene.isSouthernHemisphere).append(':')
            append(prefs.customPhotoUpdatedAt).append(':')
            append(prefs.customPhotoWeatherIntensity.storedValue).append(':')
            append(prefs.customPhotoNightDimming)
        }
        if (renderKey == lastAppliedWallpaperKey) return
        lastAppliedWallpaperKey = renderKey

        val composed = composeDreamBackdropBitmap(
            prefs = prefs,
            scene = scene,
            tier = decodeTier,
        )

        val currentView = wallpaperImage ?: return
        currentView.visibility = View.VISIBLE
        if (composed != null) {
            currentView.setImageBitmap(composed)
            activeDreamBitmap = composed
        } else {
            activeDreamBitmap = null
            val palette = if (scene.solarElevationDeg.isFinite()) {
                resolveContinuousSkyPalette(
                    solarElevationDeg = scene.solarElevationDeg,
                    isSolarAfternoon = scene.isSolarAfternoon,
                    condition = scene.condition,
                    cloudCoverPercent = scene.cloudCoverPercent,
                )
            } else {
                resolveSkyPalette(
                    period = scene.period,
                    condition = scene.condition,
                    cloudCoverPercent = scene.cloudCoverPercent,
                )
            }
            currentView.setImageDrawable(
                GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(
                        palette.stop0.toArgb(),
                        palette.stop2.toArgb(),
                        palette.stop4.toArgb(),
                    ),
                ),
            )
        }
    }

    private suspend fun composeDreamBackdropBitmap(
        prefs: LauncherPreferences,
        scene: ResolvedWallpaperScene,
        tier: SkyDecodeTier,
    ): Bitmap? {
        val useCustomPhoto = prefs.wallpaperSourceMode == WallpaperSourceMode.CUSTOM_PHOTO &&
            withContext(Dispatchers.IO) {
                CustomPhotoProcessor.isCustomPhotoFileValid(CustomPhotoProcessor.customPhotoFile(this@PureGDreamService))
            }
        return if (useCustomPhoto) {
            composeCustomPhotoDreamBitmap(prefs = prefs, scene = scene, tier = tier)
        } else {
            composeMinimalSkyDreamBitmap(scene = scene, tier = tier)
        }
    }

    private inline fun useDisposableAsset(
        assetPath: String,
        tier: SkyDecodeTier,
        hasAlpha: Boolean,
        isFullScreen16x9: Boolean,
        block: (Bitmap) -> Unit,
    ) {
        val bmp = MinimalSkyAssetCache.decodeDisposableAssetBitmap(
            context = this,
            assetPath = assetPath,
            tier = tier,
            hasAlpha = hasAlpha,
            isFullScreen16x9 = isFullScreen16x9,
        ) ?: return
        try {
            block(bmp)
        } finally {
            if (!bmp.isRecycled) {
                bmp.recycle()
            }
        }
    }

    private suspend fun composeCustomPhotoDreamBitmap(
        prefs: LauncherPreferences,
        scene: ResolvedWallpaperScene,
        tier: SkyDecodeTier,
    ): Bitmap? {
        val coreCondition = scene.condition.toCoreCondition()
        val hasHail = scene.condition == DomainWeatherCondition.THUNDERSTORM_HAIL
        val elev = scene.solarElevationDeg
        val isNight = if (elev.isFinite()) elev <= -4.5f else scene.period == DayPeriod.NIGHT
        val nightDimmingAlpha = resolveCustomPhotoNightDimmingAlpha(
            nightDimmingEnabled = prefs.customPhotoNightDimming,
            dayPeriod = scene.period,
            solarElevationDeg = elev,
        )
        val solarOriginX = resolveCustomPhotoSolarGlowOriginX(
            dayPeriod = scene.period,
            solarElevationDeg = elev,
            isSolarAfternoon = scene.isSolarAfternoon,
            sunArcProgress = scene.sunArcProgress,
        )
        val spec = resolveCustomPhotoOverlaySpec(
            condition = coreCondition,
            intensity = prefs.customPhotoWeatherIntensity,
            isNight = isNight,
            isAnimated = false,
            isDryStorm = false,
            hasHail = hasHail,
        )

        return withContext(Dispatchers.IO) {
            runCatching {
                val targetW = tier.skyTargetWidth
                val targetH = tier.skyTargetHeight
                val file = CustomPhotoProcessor.customPhotoFile(this@PureGDreamService)
                val photoBmp = decodePhotoForDream(file.absolutePath, targetW, targetH, tier.preferRgb565ForOpaque)
                    ?: return@runCatching null

                val outCfg = if (tier.preferRgb565ForOpaque) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
                val out = Bitmap.createBitmap(targetW, targetH, outCfg)
                val canvas = Canvas(out)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)

                try {
                    drawCenterCrop(canvas, photoBmp, targetW, targetH, paint)
                } finally {
                    if (!photoBmp.isRecycled) photoBmp.recycle()
                }

                if (nightDimmingAlpha > 0.002f) {
                    canvas.drawColor(Color(0xFF0A1529).copy(alpha = nightDimmingAlpha).toArgb())
                }

                if (prefs.customPhotoWeatherIntensity != CustomPhotoWeatherIntensity.OFF) {
                    if (spec.moodTintAlpha > 0.004f) {
                        canvas.drawColor(spec.moodTintColor.copy(alpha = spec.moodTintAlpha).toArgb())
                    }
                    if (spec.upperCloudsAlpha > 0.008f) {
                        useDisposableAsset(
                            assetPath = WeatherOverlayAsset.UPPER_CLOUDS.assetPath,
                            tier = tier,
                            hasAlpha = true,
                            isFullScreen16x9 = true,
                        ) { bmp ->
                            drawOverlayTinted(canvas, bmp, targetW, targetH, spec.upperCloudsAlpha, if (isNight) Color(0xFF6B85B3) else Color.White)
                        }
                    }
                    if (spec.stormCanopyAlpha > 0.008f) {
                        useDisposableAsset(
                            assetPath = WeatherOverlayAsset.STORM_CANOPY.assetPath,
                            tier = tier,
                            hasAlpha = true,
                            isFullScreen16x9 = true,
                        ) { bmp ->
                            drawOverlayTinted(canvas, bmp, targetW, targetH, spec.stormCanopyAlpha, if (isNight) Color(0xFF566B92) else Color(0xFFD0D8E4))
                        }
                    }
                    if (spec.sunGlowStrength > 0.01f) {
                        drawDreamSolarCornerGlow(canvas, targetW, targetH, scene.period, prefs.customPhotoWeatherIntensity, spec.sunGlowStrength, solarOriginX)
                    }
                    if (spec.needLightning && spec.staticLightningBoltAlpha > 0.008f) {
                        useDisposableAsset(
                            assetPath = WeatherOverlayAsset.FORKED_LIGHTNING.assetPath,
                            tier = tier,
                            hasAlpha = true,
                            isFullScreen16x9 = true,
                        ) { bmp ->
                            drawOverlayTinted(canvas, bmp, targetW, targetH, spec.staticLightningBoltAlpha, Color.White)
                        }
                    }
                    if (spec.rainFarAlpha > 0.008f) {
                        useDisposableAsset(
                            assetPath = WeatherOverlayAsset.RAIN_CURTAINS.assetPath,
                            tier = tier,
                            hasAlpha = true,
                            isFullScreen16x9 = false,
                        ) { bmp ->
                            drawStaticTiledOverlay(canvas, bmp, targetW, targetH, 680f * (targetH / 1080f), RAIN_NATURAL_SKEW_DEG, spec.rainFarAlpha, edgeFade = true, softenCenter = false)
                        }
                    }
                    if (spec.snowFarAlpha > 0.008f) {
                        useDisposableAsset(
                            assetPath = WeatherOverlayAsset.WINTER_SNOW_SKY.assetPath,
                            tier = tier,
                            hasAlpha = true,
                            isFullScreen16x9 = false,
                        ) { bmp ->
                            drawStaticTiledOverlay(canvas, bmp, targetW, targetH, 820f * (targetH / 1080f), SNOW_NATURAL_SKEW_DEG, spec.snowFarAlpha, edgeFade = false, softenCenter = true)
                        }
                    }
                    if (spec.lowMistAlpha > 0.008f) {
                        useDisposableAsset(
                            assetPath = WeatherOverlayAsset.LOW_MIST.assetPath,
                            tier = tier,
                            hasAlpha = true,
                            isFullScreen16x9 = true,
                        ) { bmp ->
                            drawOverlayTinted(canvas, bmp, targetW, targetH, spec.lowMistAlpha, if (isNight) Color(0xFF5A739C) else Color.White)
                        }
                    }
                }
                out.prepareToDraw()
                out
            }.getOrNull()
        }
    }

    private suspend fun composeMinimalSkyDreamBitmap(
        scene: ResolvedWallpaperScene,
        tier: SkyDecodeTier,
    ): Bitmap? {
        val elev = if (scene.solarElevationDeg.isFinite()) {
            scene.solarElevationDeg
        } else {
            when (scene.period) {
                DayPeriod.SUNRISE -> 3f
                DayPeriod.DAY -> 46f
                DayPeriod.SUNSET -> 3f
                DayPeriod.NIGHT -> -24f
            }
        }
        val isAfternoon = if (scene.solarElevationDeg.isFinite()) {
            scene.isSolarAfternoon
        } else {
            scene.period == DayPeriod.SUNSET || scene.period == DayPeriod.NIGHT
        }
        val blend = resolveSkyPhaseBlend(solarElevationDeg = elev, isSolarAfternoon = isAfternoon)
        val solarSpec = resolveSolarWindowSpec(
            solarElevationDeg = elev,
            isSolarAfternoon = isAfternoon,
            sunArcProgress = scene.sunArcProgress,
            condition = scene.condition,
        )
        val moonAlpha = resolveMoonAlpha(
            solarElevationDeg = elev,
            condition = scene.condition,
            moonPhaseIndex = scene.moonPhaseIndex,
        )
        val moonBreakthroughAlpha = resolveMoonBreakthroughAlpha(
            solarElevationDeg = elev,
            condition = scene.condition,
            moonPhaseIndex = scene.moonPhaseIndex,
            moonIllumination = scene.moonIlluminationFraction,
        )
        val moonSprite = if (moonAlpha > 0.01f) MoonPhaseSprite.fromPhaseIndex(scene.moonPhaseIndex) else null
        val overlaysSpec = resolveWeatherPhotoOverlays(
            condition = scene.condition,
            cloudCoverPercent = scene.cloudCoverPercent,
            solarElevationDeg = elev,
            moonIllumination = scene.moonIlluminationFraction,
            isAnimated = false,
        )

        return withContext(Dispatchers.IO) {
            runCatching {
                val primaryBmp = MinimalSkyAssetCache.decodeDisposableAssetBitmap(
                    context = this@PureGDreamService,
                    assetPath = blend.primary.assetPath,
                    tier = tier,
                    hasAlpha = false,
                    isFullScreen16x9 = true,
                ) ?: return@runCatching null

                val targetW = tier.skyTargetWidth
                val targetH = tier.skyTargetHeight
                val outCfg = if (tier.preferRgb565ForOpaque) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
                val out = Bitmap.createBitmap(targetW, targetH, outCfg)
                val canvas = Canvas(out)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)

                // 1. Céus Base (10 fases com crossfade smoothstep, descodificação descartável sem poluir cache do Launcher)
                try {
                    drawCenterCrop(canvas, primaryBmp, targetW, targetH, paint)
                } finally {
                    if (!primaryBmp.isRecycled) primaryBmp.recycle()
                }
                if (blend.secondary != blend.primary && blend.blendFactor > 0.005f) {
                    useDisposableAsset(
                        assetPath = blend.secondary.assetPath,
                        tier = tier,
                        hasAlpha = false,
                        isFullScreen16x9 = true,
                    ) { secondaryBmp ->
                        paint.alpha = (blend.blendFactor.coerceIn(0f, 1f) * 255f).roundToInt()
                        drawCenterCrop(canvas, secondaryBmp, targetW, targetH, paint)
                        paint.alpha = 255
                    }
                }

                // 2. Sol (sprites Day/Golden + reforço ótico + brilhos de horizonte)
                drawDreamHorizonGlows(canvas, targetW, targetH, solarSpec.dawnHorizonGlowAlpha, solarSpec.sunsetHorizonGlowAlpha)
                if (solarSpec.isVisible) {
                    val needSunDay = solarSpec.discVisibility > 0.01f && solarSpec.dayWeight > 0.01f
                    val needSunGolden = solarSpec.discVisibility > 0.01f && solarSpec.goldenWeight > 0.01f
                    val sunDayBmp = if (needSunDay) {
                        MinimalSkyAssetCache.decodeDisposableAssetBitmap(
                            context = this@PureGDreamService,
                            assetPath = SunSpriteAsset.DAY.assetPath,
                            tier = tier,
                            hasAlpha = false,
                            isFullScreen16x9 = false,
                        )
                    } else {
                        null
                    }
                    val sunGoldenBmp = if (needSunGolden) {
                        MinimalSkyAssetCache.decodeDisposableAssetBitmap(
                            context = this@PureGDreamService,
                            assetPath = SunSpriteAsset.GOLDEN.assetPath,
                            tier = tier,
                            hasAlpha = false,
                            isFullScreen16x9 = false,
                        )
                    } else {
                        null
                    }
                    try {
                        drawDreamSun(
                            canvas = canvas,
                            w = targetW,
                            h = targetH,
                            xNorm = solarSpec.xNorm,
                            yNorm = solarSpec.yNorm,
                            elevationNorm = solarSpec.elevationNorm,
                            edgeFade = solarSpec.edgeFade,
                            dayWeight = solarSpec.dayWeight,
                            goldenWeight = solarSpec.goldenWeight,
                            discVis = solarSpec.discVisibility,
                            haloVis = solarSpec.haloVisibility,
                            sunDayBmp = sunDayBmp,
                            sunGoldenBmp = sunGoldenBmp,
                        )
                    } finally {
                        if (sunDayBmp != null && !sunDayBmp.isRecycled) sunDayBmp.recycle()
                        if (sunGoldenBmp != null && !sunGoldenBmp.isRecycled) sunGoldenBmp.recycle()
                    }
                }

                // 3. Lua (7 fases reais normalizadas à escala 1.0, espelhada no Hemisfério Sul)
                val moonProgress = if (scene.moonArcProgress.isFinite()) scene.moonArcProgress.coerceIn(0.02f, 0.98f) else 0.50f
                val mx = (0.08f + moonProgress * 0.84f) * targetW
                val mElev = sin(moonProgress * PI).toFloat().coerceIn(0f, 1f)
                val my = (0.68f - mElev * 0.46f) * targetH
                if (moonAlpha > 0.01f && moonSprite != null) {
                    val side = resolveMoonSpriteSizePx(minOf(targetW, targetH).toFloat())
                    val rot = -12f + moonProgress * 24f
                    val orientation = resolveMoonOrientationSpec(
                        isSouthernHemisphere = scene.isSouthernHemisphere,
                        haloXFraction = moonSprite.haloXFraction,
                        rotationDeg = rot,
                    )
                    val haloShiftX = (orientation.effectiveHaloXFraction - 0.50f) * side * 0.45f
                    val haloRadius = resolveMoonHaloRadiusPx(side, moonSprite.haloScale)
                    val haloPeak = resolveMoonHaloPeakAlpha(
                        moonAlpha = moonAlpha,
                        illumination = scene.moonIlluminationFraction,
                    )
                    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                        shader = RadialGradient(
                            mx + haloShiftX,
                            my,
                            haloRadius,
                            intArrayOf(
                                Color(0xFFD2E4FF).copy(alpha = haloPeak).toArgb(),
                                Color(0xFFA5C8F8).copy(alpha = haloPeak * 0.45f).toArgb(),
                                android.graphics.Color.TRANSPARENT,
                            ),
                            floatArrayOf(0f, 0.35f, 0.85f),
                            Shader.TileMode.CLAMP,
                        )
                    }
                    canvas.drawCircle(mx + haloShiftX, my, haloRadius, haloPaint)

                    useDisposableAsset(
                        assetPath = moonSprite.assetPath,
                        tier = tier,
                        hasAlpha = false,
                        isFullScreen16x9 = false,
                    ) { moonBmp ->
                        val screenPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                            alpha = (moonAlpha.coerceIn(0f, 1f) * 255f).roundToInt()
                            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                        }
                        canvas.save()
                        canvas.rotate(orientation.effectiveRotationDeg, mx, my)
                        if (orientation.flipHorizontal) {
                            canvas.scale(-1f, 1f, mx, my)
                        }
                        val dst = RectF(mx - side * 0.5f, my - side * 0.5f, mx + side * 0.5f, my + side * 0.5f)
                        canvas.drawBitmap(moonBmp, null, dst, screenPaint)
                        canvas.restore()
                    }
                }

                // 4. Nuvens fotográficas RGBA
                val isDayVisual = elev >= -4.5f
                val warmEdge = max(solarSpec.dawnHorizonGlowAlpha, solarSpec.sunsetHorizonGlowAlpha)
                if (overlaysSpec.upperCloudsAlpha > 0.008f) {
                    useDisposableAsset(
                        assetPath = WeatherOverlayAsset.UPPER_CLOUDS.assetPath,
                        tier = tier,
                        hasAlpha = true,
                        isFullScreen16x9 = true,
                    ) { bmp ->
                        val tint = when {
                            !isDayVisual -> Color(0xFF6B85B3)
                            warmEdge > 0.05f -> lerp(Color.White, Color(0xFFFFCBA0), (warmEdge * 1.2f).coerceIn(0f, 0.85f))
                            else -> Color.White
                        }
                        drawOverlayTinted(canvas, bmp, targetW, targetH, overlaysSpec.upperCloudsAlpha, tint)
                    }
                }
                val canopyAlpha = max(overlaysSpec.overcastCanopyAlpha, overlaysSpec.stormCanopyAlpha)
                if (canopyAlpha > 0.008f) {
                    useDisposableAsset(
                        assetPath = WeatherOverlayAsset.STORM_CANOPY.assetPath,
                        tier = tier,
                        hasAlpha = true,
                        isFullScreen16x9 = true,
                    ) { bmp ->
                        val baseTint = if (!isDayVisual) Color(0xFF4E6288) else Color(0xFFC8D0DC)
                        val tint = if (overlaysSpec.staticLightningAmbientAlpha > 0.01f) {
                            lerp(baseTint, Color(0xFFE6EEFF), overlaysSpec.staticLightningAmbientAlpha * 0.55f)
                        } else {
                            baseTint
                        }
                        drawOverlayTinted(canvas, bmp, targetW, targetH, canopyAlpha, tint)
                    }
                }

                // 5. Tonalidade atmosférica
                if (overlaysSpec.weatherTintAlpha > 0.005f) {
                    canvas.drawColor(overlaysSpec.weatherTintColor.copy(alpha = overlaysSpec.weatherTintAlpha).toArgb())
                }

                // 6. Relâmpago distante subtil em trovoada
                if (overlaysSpec.staticLightningBoltAlpha > 0.008f) {
                    useDisposableAsset(
                        assetPath = WeatherOverlayAsset.FORKED_LIGHTNING.assetPath,
                        tier = tier,
                        hasAlpha = true,
                        isFullScreen16x9 = true,
                    ) { bmp ->
                        drawOverlayTinted(canvas, bmp, targetW, targetH, overlaysSpec.staticLightningBoltAlpha, Color.White)
                    }
                }

                // 7. Cortina única limpa de chuva / neve
                if (overlaysSpec.rainFarAlpha > 0.008f) {
                    useDisposableAsset(
                        assetPath = WeatherOverlayAsset.RAIN_CURTAINS.assetPath,
                        tier = tier,
                        hasAlpha = true,
                        isFullScreen16x9 = false,
                    ) { bmp ->
                        drawStaticTiledOverlay(canvas, bmp, targetW, targetH, 680f * (targetH / 1080f), RAIN_NATURAL_SKEW_DEG, overlaysSpec.rainFarAlpha, edgeFade = true, softenCenter = false)
                    }
                }
                if (overlaysSpec.snowFarAlpha > 0.008f) {
                    useDisposableAsset(
                        assetPath = WeatherOverlayAsset.WINTER_SNOW_SKY.assetPath,
                        tier = tier,
                        hasAlpha = true,
                        isFullScreen16x9 = false,
                    ) { bmp ->
                        drawStaticTiledOverlay(canvas, bmp, targetW, targetH, 820f * (targetH / 1080f), SNOW_NATURAL_SKEW_DEG, overlaysSpec.snowFarAlpha, edgeFade = false, softenCenter = true)
                    }
                }

                // 8. Neblina baixa
                if (overlaysSpec.lowMistAlpha > 0.008f) {
                    useDisposableAsset(
                        assetPath = WeatherOverlayAsset.LOW_MIST.assetPath,
                        tier = tier,
                        hasAlpha = true,
                        isFullScreen16x9 = true,
                    ) { bmp ->
                        val mistTint = if (!isDayVisual) Color(0xFF4B6288) else Color.White
                        drawOverlayTinted(canvas, bmp, targetW, targetH, overlaysSpec.lowMistAlpha, mistTint)
                    }
                }

                // 9. sunBreakthrough / moonBreakthrough difusos
                if (solarSpec.breakthroughAlpha > 0.008f) {
                    val cx = solarSpec.xNorm * targetW
                    val cy = solarSpec.yNorm * targetH
                    val r = 380f * (targetH / 1080f) * solarSpec.breakthroughScale
                    val breakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                        shader = RadialGradient(
                            cx,
                            cy,
                            r,
                            intArrayOf(
                                Color(0xFFFFFAF0).copy(alpha = (0.50f * solarSpec.breakthroughAlpha).coerceIn(0f, 0.48f)).toArgb(),
                                android.graphics.Color.TRANSPARENT,
                            ),
                            floatArrayOf(0f, 1f),
                            Shader.TileMode.CLAMP,
                        )
                    }
                    canvas.drawCircle(cx, cy, r, breakPaint)
                }
                if (moonBreakthroughAlpha > 0.008f) {
                    val r = 320f * (targetH / 1080f)
                    val moonBreakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                        shader = RadialGradient(
                            mx,
                            my,
                            r,
                            intArrayOf(
                                Color(0xFFDCEBFF).copy(alpha = (0.56f * moonBreakthroughAlpha).coerceIn(0f, 0.26f)).toArgb(),
                                Color(0xFFA7C6F2).copy(alpha = (0.24f * moonBreakthroughAlpha).coerceIn(0f, 0.14f)).toArgb(),
                                android.graphics.Color.TRANSPARENT,
                            ),
                            floatArrayOf(0f, 0.45f, 1f),
                            Shader.TileMode.CLAMP,
                        )
                    }
                    canvas.drawCircle(mx, my, r, moonBreakPaint)
                }

                out.prepareToDraw()
                out
            }.getOrNull()
        }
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
        latestWeatherCondition = weather.condition
        latestWeatherIsNight = weather.isNight
        latestShowWeekday = prefs.dreamShowWeekday
        val effectivePeriod = prefs.glassDayNightMode.resolveDayPeriod(lastDayPeriod)
        val activeProfile = resolveDesignProfile(menuThemeMode = prefs.menuThemeMode)
        activeDreamProfile = activeProfile
        val hasWeather = prefs.dreamShowWeather && weather.isConfigured && temp != null
        val conditionLabel = if (hasWeather) getString(weather.conditionLabelRes()) else null
        latestWeatherTempCond = if (hasWeather) {
            "$temp°C ${conditionLabel.orEmpty()}".trim()
        } else {
            null
        }
        val schemeForTint = resolveVisualScheme(activeProfile, effectivePeriod)

        if (activeProfile.isGlass) {
            val hasClockOrDate = showClock || showWeekday
            val hasMedia = prefs.dreamShowNowPlaying && nowPlaying != null
            glassClockSection?.visibility = if (hasClockOrDate) View.VISIBLE else View.GONE
            glassClockText?.visibility = if (showClock) View.VISIBLE else View.GONE
            glassDateText?.visibility = if (showWeekday) View.VISIBLE else View.GONE

            glassWeatherSection?.visibility = if (hasWeather) View.VISIBLE else View.GONE
            if (hasWeather) {
                glassTempText?.text = "$temp°C"
                val subtitle = formatGlassAmbientWeatherSubtitle(
                    conditionLabel = conditionLabel,
                    cityLabel = weather.cityName.takeIf { it.isNotBlank() },
                )
                glassWeatherSubtitle?.text = subtitle
                glassWeatherSubtitle?.visibility = if (subtitle.isNotBlank()) View.VISIBLE else View.GONE
                updateGlassDreamWeatherIcon(tintArgb = schemeForTint.primary.toArgb())
            }

            glassMediaSection?.visibility = if (hasMedia) View.VISIBLE else View.GONE
            if (hasMedia) {
                val mediaTitle = nowPlaying.title.ifBlank { getString(R.string.home_now_playing_title) }
                val mediaSub = if (nowPlaying.artist.isNotBlank()) {
                    getString(R.string.now_playing_source_format, nowPlaying.artist, nowPlaying.appLabel)
                } else {
                    nowPlaying.appLabel
                }
                glassMediaTitle?.text = mediaTitle
                glassMediaSubtitle?.text = mediaSub
                glassMediaSubtitle?.visibility = if (mediaSub.isNotBlank()) View.VISIBLE else View.GONE
            }

            glassDivider1?.visibility = if (hasClockOrDate && hasWeather) View.VISIBLE else View.GONE
            glassDivider2?.visibility = if ((hasClockOrDate || hasWeather) && hasMedia) View.VISIBLE else View.GONE
            glassDock?.visibility = if (hasClockOrDate || hasWeather || hasMedia) View.VISIBLE else View.GONE

            clockPlaque?.visibility = View.GONE
            weatherPill?.visibility = View.GONE
            nowPlayingContainer?.visibility = View.GONE
            updateClockAndAntiBurnIn(nowMs = System.currentTimeMillis())
            return
        }

        if (activeProfile.isNothing) {
            val hasClock = showClock
            val hasDate = showWeekday
            val hasMedia = prefs.dreamShowNowPlaying && nowPlaying != null
            val hasAnyTop = hasClock || hasDate || hasWeather

            nothingBar?.visibility = if (hasAnyTop) View.VISIBLE else View.GONE
            nothingClockSection?.visibility = if (hasClock) View.VISIBLE else View.GONE
            nothingDateSection?.visibility = if (hasDate) View.VISIBLE else View.GONE
            nothingWeatherSection?.visibility = if (hasWeather) View.VISIBLE else View.GONE
            nothingDivider1?.visibility = if (hasClock && hasDate) View.VISIBLE else View.GONE
            nothingDivider2?.visibility = if ((hasClock || hasDate) && hasWeather) View.VISIBLE else View.GONE

            nothingClockLabel?.text = "01 ${getString(R.string.screensaver_toggle_clock).uppercase()} // TNUM"
            nothingDateLabel?.text = "02 ${getString(R.string.screensaver_toggle_weekday).uppercase()}"
            nothingWeatherLabel?.text = "03 ${getString(R.string.screensaver_toggle_weather).uppercase()}"

            if (hasWeather) {
                val primaryWeather = "$temp°C · ${conditionLabel.orEmpty()}".trim().uppercase()
                nothingWeatherPrimary?.text = primaryWeather
                val cityOnly = weather.cityName.trim().uppercase()
                nothingWeatherCity?.text = cityOnly
                nothingWeatherCity?.visibility = if (cityOnly.isNotEmpty()) View.VISIBLE else View.GONE
                updateNothingDreamWeatherIcon(tintArgb = schemeForTint.onSurface.toArgb())
            }

            if (hasMedia) {
                val mediaTitle = nowPlaying.title.ifBlank { getString(R.string.home_now_playing_title) }
                val stripText = if (nowPlaying.artist.isNotBlank()) {
                    "${getString(R.string.home_now_playing_title).uppercase()} · ${mediaTitle.uppercase()} — ${nowPlaying.artist.uppercase()}"
                } else {
                    "${getString(R.string.home_now_playing_title).uppercase()} · ${mediaTitle.uppercase()}"
                }
                nothingMediaText?.text = stripText
                nothingMediaStrip?.visibility = View.VISIBLE
            } else {
                nothingMediaStrip?.visibility = View.GONE
            }

            clockPlaque?.visibility = View.GONE
            weatherPill?.visibility = View.GONE
            nowPlayingContainer?.visibility = View.GONE
            glassDock?.visibility = View.GONE
            materialRadialScrimView?.visibility = View.GONE
            updateClockAndAntiBurnIn(nowMs = System.currentTimeMillis())
            return
        }

        nothingBar?.visibility = View.GONE
        nothingMediaStrip?.visibility = View.GONE
        glassDock?.visibility = View.GONE
        if (hasWeather && !activeProfile.isMaterial) {
            weatherPill?.visibility = View.VISIBLE
            weatherText?.text = getString(
                R.string.weather_temp_format,
                temp,
                getString(weather.conditionLabelRes()),
                weather.cityName,
            )
            updateDreamWeatherIcon(
                profile = activeProfile,
                tintArgb = if (activeProfile.isNothing) {
                    schemeForTint.onSurface.toArgb()
                } else {
                    schemeForTint.primary.toArgb()
                },
            )
        } else {
            weatherPill?.visibility = View.GONE
        }

        if (activeProfile.isMaterial) {
            weekdayText?.visibility = if (prefs.dreamShowWeekday || latestWeatherTempCond != null) {
                View.VISIBLE
            } else {
                View.GONE
            }
            clockPlaque?.visibility = if (showClock || prefs.dreamShowWeekday || latestWeatherTempCond != null) {
                View.VISIBLE
            } else {
                View.GONE
            }
        }

        if (prefs.dreamShowNowPlaying && nowPlaying != null) {
            nowPlayingContainer?.visibility = View.VISIBLE
            if (activeProfile.isMaterial) {
                val mediaTitle = nowPlaying.title.ifBlank { getString(R.string.home_now_playing_title) }
                nowPlayingTitle?.text = if (nowPlaying.artist.isNotBlank()) {
                    "$mediaTitle — ${nowPlaying.artist}"
                } else {
                    mediaTitle
                }
                nowPlayingSubtitle?.visibility = View.GONE
            } else {
                nowPlayingTitle?.text = nowPlaying.title
                nowPlayingSubtitle?.visibility = View.VISIBLE
                nowPlayingSubtitle?.text = if (nowPlaying.artist.isNotBlank()) {
                    getString(R.string.now_playing_source_format, nowPlaying.artist, nowPlaying.appLabel)
                } else {
                    nowPlaying.appLabel
                }
            }
        } else {
            nowPlayingContainer?.visibility = View.GONE
        }

        updateClockAndAntiBurnIn(nowMs = System.currentTimeMillis())
    }

    private fun maybeApplyThemeStyling(prefs: LauncherPreferences) {
        val effectivePeriod = prefs.glassDayNightMode.resolveDayPeriod(lastDayPeriod)
        val profile = resolveDesignProfile(menuThemeMode = prefs.menuThemeMode)
        val styleKey = profile to effectivePeriod
        if (styleKey == lastAppliedStyleKey) return
        lastAppliedStyleKey = styleKey
        applyThemeStyling(profile, effectivePeriod)
    }

    private fun fallbackDreamDayPeriod(tickMillis: Long): DayPeriod =
        Companion.fallbackDreamDayPeriod(tickMillis)

    private fun applyThemeStyling(
        profile: PureGDesignProfile,
        period: DayPeriod,
    ) {
        val scheme = resolveVisualScheme(profile, period)
        val style = resolveAmbientScreensaverStyle(profile = profile, scheme = scheme)
        val strokePx = dpToPx(1f).toInt().coerceAtLeast(1)

        val surfaceColor = style.surfaceColorArgb
        val borderColor = style.borderColorArgb
        val plaqueRadiusDp = style.plaqueRadiusDp
        val pillRadiusDp = style.pillRadiusDp
        val badgeBgColor = style.badgeBgColorArgb
        val badgeBorderColor = style.badgeBorderColorArgb
        val badgeRadiusDp = style.badgeRadiusDp

        val primaryTextColor = style.primaryTextColorArgb
        val weekdayTextColor = style.secondaryTextColorArgb
        val subtitleTextColor = style.secondaryTextColorArgb
        musicBadge?.imageTintList = ColorStateList.valueOf(style.badgeIconTintArgb)

        // Proteção contra sobreposição entre pílula meteorológica e pílula de música
        val dm = resources.displayMetrics
        val availableWidthDp = if (dm.density > 0f) dm.widthPixels / dm.density else 960f
        val pillMaxWidths = resolveAmbientPillMaxWidthsDp(
            availableWidthDp = availableWidthDp,
            hasWeather = true,
            hasMedia = true,
        )
        val weatherIconReserveDp = if (profile.isNothing) 46f else 28f
        weatherText?.apply {
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.END
            maxWidth = dpToPx((pillMaxWidths.weatherMaxWidthDp - 48f - weatherIconReserveDp).coerceAtLeast(100f)).roundToInt()
        }
        updateDreamWeatherIcon(
            profile = profile,
            tintArgb = if (profile.isNothing) scheme.onSurface.toArgb() else scheme.primary.toArgb(),
        )
        val mediaTextMaxPx = dpToPx((pillMaxWidths.mediaMaxWidthDp - 78f).coerceAtLeast(140f)).roundToInt()
        nowPlayingTitle?.maxWidth = mediaTextMaxPx
        nowPlayingSubtitle?.maxWidth = mediaTextMaxPx

        clockText?.setTextColor(primaryTextColor)
        weekdayText?.setTextColor(weekdayTextColor)
        weatherText?.setTextColor(primaryTextColor)
        nowPlayingTitle?.setTextColor(primaryTextColor)
        nowPlayingSubtitle?.setTextColor(subtitleTextColor)
        listOf(clockText, weekdayText, weatherText, nowPlayingTitle, nowPlayingSubtitle)
            .filterNotNull()
            .forEach { textView ->
                textView.setShadowLayer(0f, 0f, 0f, 0x00000000)
            }

        if (profile.isMaterial) {
            // Unificação 1:1 com PureGScreensaverOverlay — Material ideia3 (Essencial Tonal Ultra-Limpa):
            // Relógio 88.sp Medium tnum no topo-esquerdo (48.dp H, 38.dp T) sem placa opaca nem borda
            // (halo radial circular suave no fundo inteiro), linha data · temp/condição 16.sp e
            // micro-pílula de música em baixo-esquerda.
            nothingDot?.visibility = View.GONE
            weatherPill?.visibility = View.GONE

            val scrimPeak = if (scheme.isDay) 0x94FFFFFF.toInt() else 0x6B131314
            materialRadialScrimView?.apply {
                visibility = View.VISIBLE
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    gradientType = GradientDrawable.RADIAL_GRADIENT
                    setGradientCenter(0.167f, 0.167f)
                    gradientRadius = dpToPx(390f)
                    colors = intArrayOf(scrimPeak, android.graphics.Color.TRANSPARENT)
                }
            }

            clockPlaque?.apply {
                gravity = Gravity.START
                layoutParams = (layoutParams as FrameLayout.LayoutParams).apply {
                    gravity = Gravity.TOP or Gravity.START
                    marginStart = dpToPx(48f).roundToInt()
                    marginEnd = dpToPx(48f).roundToInt()
                    topMargin = dpToPx(38f).roundToInt()
                    bottomMargin = 0
                }
                setPadding(0, 0, 0, 0)
                background = null
            }

            clockText?.apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 88f)
                letterSpacing = -0.01f
                typeface = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    Typeface.create(Typeface.SANS_SERIF, 500, false)
                } else {
                    Typeface.create("sans-serif-medium", Typeface.NORMAL)
                }
            }
            weekdayText?.apply {
                isAllCaps = false
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                letterSpacing = 0f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dpToPx(4f).roundToInt()
            }

            nowPlayingContainer?.apply {
                layoutParams = (layoutParams as FrameLayout.LayoutParams).apply {
                    gravity = Gravity.BOTTOM or Gravity.START
                    marginStart = dpToPx(48f).roundToInt()
                    marginEnd = dpToPx(48f).roundToInt()
                    bottomMargin = dpToPx(36f).roundToInt()
                    topMargin = 0
                }
                minimumHeight = dpToPx(44f).roundToInt()
                setPadding(
                    dpToPx(9f).roundToInt(),
                    dpToPx(6f).roundToInt(),
                    dpToPx(16f).roundToInt(),
                    dpToPx(6f).roundToInt(),
                )
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dpToPx(999f)
                    setColor(surfaceColor)
                }
            }
            musicBadge?.apply {
                layoutParams = (layoutParams as LinearLayout.LayoutParams).apply {
                    width = dpToPx(32f).roundToInt()
                    height = dpToPx(32f).roundToInt()
                    marginEnd = dpToPx(9f).roundToInt()
                }
                setPadding(dpToPx(8f).roundToInt(), dpToPx(8f).roundToInt(), dpToPx(8f).roundToInt(), dpToPx(8f).roundToInt())
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(badgeBgColor)
                }
            }
            nowPlayingTitle?.apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                maxWidth = dpToPx(440f).roundToInt()
            }
            nowPlayingSubtitle?.visibility = View.GONE
            return
        }

        if (profile.isGlass) {
            // Unificação 1:1 com PureGScreensaverOverlay — Glass ideia1 (Cristal Flutuante — Dock Ambiente):
            // cápsula única flutuante centrada em baixo (marginBottom 40.dp, minHeight 96.dp, radius 28.dp),
            // divisórias especulares verticais 1.dp, hora 64.sp Light tnum, data, temp 26.sp e música 15.sp/13.sp.
            materialRadialScrimView?.visibility = View.GONE
            nothingDot?.visibility = View.GONE
            clockPlaque?.visibility = View.GONE
            weatherPill?.visibility = View.GONE
            nowPlayingContainer?.visibility = View.GONE
            glassDock?.visibility = View.VISIBLE

            val displayFont = ResourcesCompat.getFont(this, R.font.wix_madefor_display_medium) ?: Typeface.SANS_SERIF
            val displayBoldFont = ResourcesCompat.getFont(this, R.font.wix_madefor_display_bold) ?: displayFont
            val bodyFont = ResourcesCompat.getFont(this, R.font.instrument_sans_regular) ?: Typeface.SANS_SERIF
            val bodyMediumFont = ResourcesCompat.getFont(this, R.font.instrument_sans_semibold) ?: bodyFont
            val specularColor = if (scheme.isDay) 0xCCFFFFFF.toInt() else 0x3DFFFFFF

            glassDock?.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(28f)
                setColor(surfaceColor)
                setStroke(strokePx, borderColor)
            }
            glassDockSpecular?.setBackgroundColor(specularColor)
            glassDivider1?.setBackgroundColor(borderColor)
            glassDivider2?.setBackgroundColor(borderColor)

            glassClockText?.apply {
                setTextColor(primaryTextColor)
                typeface = displayFont
                fontFeatureSettings = "tnum"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 64f)
            }
            glassDateText?.apply {
                setTextColor(weekdayTextColor)
                typeface = bodyMediumFont
                isAllCaps = false
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            }
            glassTempText?.apply {
                setTextColor(primaryTextColor)
                typeface = displayBoldFont
                fontFeatureSettings = "tnum"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            }
            glassWeatherSubtitle?.apply {
                setTextColor(subtitleTextColor)
                typeface = bodyFont
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            }
            glassMusicBadge?.apply {
                imageTintList = ColorStateList.valueOf(style.badgeIconTintArgb)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dpToPx(badgeRadiusDp)
                    setColor(badgeBgColor)
                    setStroke(strokePx, badgeBorderColor)
                }
            }
            glassMediaTitle?.apply {
                setTextColor(primaryTextColor)
                typeface = displayBoldFont
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            }
            glassMediaSubtitle?.apply {
                setTextColor(subtitleTextColor)
                typeface = bodyFont
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            }
            updateGlassDreamWeatherIcon(tintArgb = scheme.primary.toArgb())
            return
        }

        if (profile.isNothing) {
            // Unificação 1:1 com PureGScreensaverOverlay — Nothing ideia2 (Instrumento de Sala — Faixa Superior):
            // régua horizontal superior 108.dp com borda 1.dp, fundo mate sólido (zero dot-matrix),
            // 3 compartimentos separados por divisórias verticais secas 1.dp: RELÓGIO | DATA & ASTRO | METEO,
            // e micro-tira inferior de áudio apenas quando há reprodução.
            materialRadialScrimView?.visibility = View.GONE
            nothingDot?.visibility = View.GONE
            clockPlaque?.visibility = View.GONE
            weatherPill?.visibility = View.GONE
            nowPlayingContainer?.visibility = View.GONE
            glassDock?.visibility = View.GONE

            val headlineBold = ResourcesCompat.getFont(this, R.font.space_grotesk_bold)
                ?: ResourcesCompat.getFont(this, R.font.space_grotesk_medium)
                ?: Typeface.SANS_SERIF
            val monoFont = ResourcesCompat.getFont(this, R.font.spline_sans_mono_regular) ?: Typeface.MONOSPACE

            val barRadius = dpToPx(12f)
            nothingBar?.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = barRadius
                setColor(surfaceColor)
                setStroke(strokePx, borderColor)
            }
            nothingBarDot?.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(style.nothingDotColorArgb)
            }
            nothingDivider1?.setBackgroundColor(borderColor)
            nothingDivider2?.setBackgroundColor(borderColor)

            listOf(nothingClockLabel, nothingDateLabel, nothingWeatherLabel).forEach { tv ->
                tv?.setTextColor(subtitleTextColor)
                tv?.typeface = monoFont
            }
            nothingClockText?.apply {
                setTextColor(primaryTextColor)
                typeface = headlineBold
                fontFeatureSettings = "tnum"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 64f)
            }
            nothingDateText?.apply {
                setTextColor(primaryTextColor)
                typeface = headlineBold
            }
            nothingAstroText?.apply {
                setTextColor(subtitleTextColor)
                typeface = monoFont
                fontFeatureSettings = "tnum"
            }
            nothingWeatherPrimary?.apply {
                setTextColor(primaryTextColor)
                typeface = headlineBold
                fontFeatureSettings = "tnum"
            }
            nothingWeatherCity?.apply {
                setTextColor(subtitleTextColor)
                typeface = monoFont
            }
            nothingMediaStrip?.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(8f)
                setColor(surfaceColor)
                setStroke(strokePx, borderColor)
            }
            nothingMediaDot?.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(style.nothingDotColorArgb)
            }
            nothingMediaText?.apply {
                setTextColor(primaryTextColor)
                typeface = monoFont
            }
            updateNothingDreamWeatherIcon(tintArgb = primaryTextColor)
            return
        }

        // Restaura geometria padrão para outros ramos.
        nothingBar?.visibility = View.GONE
        nothingMediaStrip?.visibility = View.GONE
        glassDock?.visibility = View.GONE
        materialRadialScrimView?.visibility = View.GONE
        clockPlaque?.apply {
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = (layoutParams as FrameLayout.LayoutParams).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                marginStart = 0
                marginEnd = 0
                topMargin = dpToPx(48f).roundToInt()
                bottomMargin = 0
            }
            setPadding(
                dpToPx(42f).roundToInt(),
                dpToPx(18f).roundToInt(),
                dpToPx(42f).roundToInt(),
                dpToPx(20f).roundToInt(),
            )
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(plaqueRadiusDp)
                setColor(surfaceColor)
                setStroke(strokePx, borderColor)
            }
        }
        clockText?.apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 78f)
            letterSpacing = 0.02f
        }
        weekdayText?.apply {
            isAllCaps = true
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            letterSpacing = 0.05f
            (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dpToPx(6f).roundToInt()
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
        nowPlayingContainer?.apply {
            layoutParams = (layoutParams as FrameLayout.LayoutParams).apply {
                gravity = Gravity.BOTTOM or Gravity.END
                marginStart = 0
                marginEnd = dpToPx(48f).roundToInt()
                bottomMargin = dpToPx(40f).roundToInt()
                topMargin = 0
            }
            minimumHeight = 0
            setPadding(
                dpToPx(14f).roundToInt(),
                dpToPx(10f).roundToInt(),
                dpToPx(20f).roundToInt(),
                dpToPx(10f).roundToInt(),
            )
            background = pillBg()
        }
        nowPlayingTitle?.apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            maxWidth = mediaTextMaxPx
        }
        nowPlayingSubtitle?.visibility = View.VISIBLE

        musicBadge?.apply {
            layoutParams = (layoutParams as LinearLayout.LayoutParams).apply {
                width = dpToPx(32f).roundToInt()
                height = dpToPx(32f).roundToInt()
                marginEnd = dpToPx(12f).roundToInt()
            }
            setPadding(dpToPx(7f).roundToInt(), dpToPx(7f).roundToInt(), dpToPx(7f).roundToInt(), dpToPx(7f).roundToInt())
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(badgeRadiusDp)
                setColor(badgeBgColor)
                setStroke(strokePx, badgeBorderColor)
            }
        }

        when {
            style.showNothingDot -> {
                nothingDot?.visibility = View.VISIBLE
                nothingDot?.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(style.nothingDotColorArgb)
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
            else -> Unit
        }
    }

    private fun updateNothingDreamWeatherIcon(tintArgb: Int) {
        val iconView = nothingWeatherIcon ?: return
        val kind = resolveWeatherGlyphKind(
            condition = latestWeatherCondition,
            isNight = latestWeatherIsNight,
        )
        val iconKey = kind to tintArgb
        if (iconKey == lastNothingWeatherIconKey && iconView.visibility == View.VISIBLE) return
        lastNothingWeatherIconKey = iconKey
        if (kind == WeatherGlyphKind.SUN) {
            iconView.setImageResource(R.drawable.ic_weather)
            iconView.imageTintList = ColorStateList.valueOf(tintArgb)
        } else {
            iconView.imageTintList = null
            iconView.setImageDrawable(DreamWeatherGlyphDrawable(kind = kind, tintColor = tintArgb))
        }
        iconView.visibility = View.VISIBLE
    }

    private fun updateGlassDreamWeatherIcon(tintArgb: Int) {
        val iconView = glassWeatherIcon ?: return
        val kind = resolveWeatherGlyphKind(
            condition = latestWeatherCondition,
            isNight = latestWeatherIsNight,
        )
        val iconKey = kind to tintArgb
        if (iconKey == lastGlassWeatherIconKey && iconView.visibility == View.VISIBLE) return
        lastGlassWeatherIconKey = iconKey
        if (kind == WeatherGlyphKind.SUN) {
            iconView.setImageResource(R.drawable.ic_weather)
            iconView.imageTintList = ColorStateList.valueOf(tintArgb)
        } else {
            iconView.imageTintList = null
            iconView.setImageDrawable(DreamWeatherGlyphDrawable(kind = kind, tintColor = tintArgb))
        }
        iconView.visibility = View.VISIBLE
    }

    private fun updateDreamWeatherIcon(
        profile: PureGDesignProfile,
        tintArgb: Int,
    ) {
        val iconView = weatherIconView ?: return
        val kind = resolveWeatherGlyphKind(
            condition = latestWeatherCondition,
            isNight = latestWeatherIsNight,
        )
        val iconKey = Triple(profile, kind, tintArgb)
        if (iconKey == lastWeatherIconKey && iconView.visibility == View.VISIBLE) return
        lastWeatherIconKey = iconKey
        if (kind == WeatherGlyphKind.SUN) {
            iconView.setImageResource(R.drawable.ic_weather)
            iconView.imageTintList = ColorStateList.valueOf(tintArgb)
        } else {
            iconView.imageTintList = null
            iconView.setImageDrawable(DreamWeatherGlyphDrawable(kind = kind, tintColor = tintArgb))
        }
        iconView.visibility = View.VISIBLE
    }

    private fun dpToPx(dp: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        dp,
        resources.displayMetrics,
    )

    private fun updateClockAndAntiBurnIn(nowMs: Long = System.currentTimeMillis()) {
        val locale = Locale.getDefault()
        val now = Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault())
        val formattedDate = now.format(
            DateTimeFormatter.ofPattern("EEEE · d MMMM", locale),
        ).replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
        val formattedTime = now.format(
            DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale),
        )
        clockText?.fontFeatureSettings = "tnum"
        clockText?.text = formattedTime
        glassClockText?.fontFeatureSettings = "tnum"
        glassClockText?.text = formattedTime
        glassDateText?.text = formattedDate
        nothingClockText?.fontFeatureSettings = "tnum"
        nothingClockText?.text = formattedTime
        nothingDateText?.text = formattedDate.uppercase()
        val moonInfo = MoonPhaseCalculator.calculate(epochMillisUtc = nowMs, condition = latestWeatherCondition)
        val astroLabel = "${getString(moonInfo.phase.labelRes)} · ${moonInfo.illuminationPercent}%".uppercase()
        nothingAstroText?.text = astroLabel
        weekdayText?.text = if (activeDreamProfile.isMaterial) {
            buildList {
                if (latestShowWeekday) add(formattedDate)
                if (!latestWeatherTempCond.isNullOrBlank()) add(latestWeatherTempCond!!)
            }.joinToString(" · ")
        } else {
            formattedDate
        }

        clockPlaque?.translationX = 0f
        clockPlaque?.translationY = 0f
        weatherPill?.translationX = 0f
        nowPlayingContainer?.translationX = 0f
        glassDock?.translationX = 0f
        glassDock?.translationY = 0f
        nothingBar?.translationX = 0f
        nothingBar?.translationY = 0f
        nothingMediaStrip?.translationX = 0f
    }

    companion object {
        private const val DREAM_WEATHER_SYNC_TTL_MS = 10L * 60L * 1000L

        internal fun fallbackDreamDayPeriod(
            tickMillis: Long,
            zoneId: ZoneId = ZoneId.systemDefault(),
        ): DayPeriod {
            val now = Instant.ofEpochMilli(tickMillis).atZone(zoneId)
            return WallpaperStateResolver.resolveDefaultDayPeriod(
                hourOfDay = now.hour,
                minuteOfHour = now.minute,
                secondOfMinute = now.second,
            )
        }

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

private fun DomainWeatherCondition.toCoreCondition(): CoreWeatherCondition = when (this) {
    DomainWeatherCondition.CLEAR -> CoreWeatherCondition.CLEAR
    DomainWeatherCondition.PARTLY_CLOUDY -> CoreWeatherCondition.PARTLY_CLOUDY
    DomainWeatherCondition.OVERCAST -> CoreWeatherCondition.CLOUDY
    DomainWeatherCondition.FOG -> CoreWeatherCondition.FOG
    DomainWeatherCondition.LIGHT_RAIN,
    DomainWeatherCondition.HEAVY_RAIN,
    DomainWeatherCondition.SHOWERS,
    -> CoreWeatherCondition.RAIN
    DomainWeatherCondition.SNOW -> CoreWeatherCondition.SNOW
    DomainWeatherCondition.THUNDERSTORM,
    DomainWeatherCondition.THUNDERSTORM_HAIL,
    -> CoreWeatherCondition.STORM
}

private fun decodePhotoForDream(
    path: String,
    targetW: Int,
    targetH: Int,
    preferRgb565: Boolean,
): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
    var sample = 1
    while ((bounds.outWidth / (sample * 2)) >= targetW && (bounds.outHeight / (sample * 2)) >= targetH) {
        sample *= 2
    }
    val opts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = if (preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
    }
    BitmapFactory.decodeFile(path, opts)
}.getOrNull()

private fun drawCenterCrop(canvas: Canvas, bmp: Bitmap, targetW: Int, targetH: Int, paint: Paint) {
    val sw = bmp.width.toFloat().coerceAtLeast(1f)
    val sh = bmp.height.toFloat().coerceAtLeast(1f)
    val scale = max(targetW / sw, targetH / sh)
    val dw = sw * scale
    val dh = sh * scale
    val left = (targetW - dw) * 0.5f
    val top = (targetH - dh) * 0.5f
    canvas.drawBitmap(bmp, null, RectF(left, top, left + dw, top + dh), paint)
}

private fun drawOverlayTinted(
    canvas: Canvas,
    bmp: Bitmap,
    targetW: Int,
    targetH: Int,
    alpha: Float,
    tint: Color,
) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        this.alpha = (alpha.coerceIn(0f, 1f) * 255f).roundToInt()
        if (tint != Color.White) {
            colorFilter = PorterDuffColorFilter(tint.toArgb(), PorterDuff.Mode.MULTIPLY)
        }
    }
    drawCenterCrop(canvas, bmp, targetW, targetH, p)
}

private fun drawStaticTiledOverlay(
    canvas: Canvas,
    tile: Bitmap,
    targetW: Int,
    targetH: Int,
    tileSizePx: Float,
    skewDeg: Float,
    alpha: Float,
    edgeFade: Boolean,
    softenCenter: Boolean,
) {
    val side = tileSizePx.roundToInt().coerceAtLeast(32)
    val skewTan = tan(skewDeg * (PI / 180.0)).toFloat()
    val cx = targetW * 0.5f
    val cy = targetH * 0.5f
    val m = Matrix().apply {
        postTranslate(-cx, -cy)
        postSkew(skewTan, 0f)
        postScale(1.12f, 1.12f)
        postTranslate(cx, cy)
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.save()
    canvas.concat(m)
    var y = -side
    while (y < targetH + side) {
        val tileCenterY = (y + side * 0.5f) / targetH
        var x = -side
        while (x < targetW + side) {
            val tileCenterX = (x + side * 0.5f) / targetW
            var a = alpha.coerceIn(0f, 1f)
            if (edgeFade) {
                val ex = (1f - abs(tileCenterX - 0.5f) * 0.55f).coerceIn(0.62f, 1f)
                val ey = (1f - (tileCenterY - 0.55f).coerceAtLeast(0f) * 0.48f).coerceIn(0.68f, 1f)
                a *= ex * ey
            }
            if (softenCenter) {
                val dist = abs(tileCenterX - 0.5f) + abs(tileCenterY - 0.5f)
                a *= (0.76f + dist * 0.34f).coerceIn(0.76f, 1f)
            }
            paint.alpha = (a * 255f).roundToInt()
            canvas.drawBitmap(tile, null, RectF(x.toFloat(), y.toFloat(), (x + side).toFloat(), (y + side).toFloat()), paint)
            x += side
        }
        y += side
    }
    canvas.restore()
}

private fun drawDreamHorizonGlows(canvas: Canvas, w: Int, h: Int, dawnAlpha: Float, sunsetAlpha: Float) {
    if (dawnAlpha > 0.004f) {
        val r = max(w * 0.58f, h * 0.72f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            shader = RadialGradient(
                0f,
                h * 0.88f,
                r,
                intArrayOf(
                    Color(0xFFFFE4A5).copy(alpha = (0.88f * dawnAlpha).coerceIn(0f, 0.60f)).toArgb(),
                    Color(0xFFFFA862).copy(alpha = (0.48f * dawnAlpha).coerceIn(0f, 0.36f)).toArgb(),
                    android.graphics.Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.35f, 0.85f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    }
    if (sunsetAlpha > 0.004f) {
        val r = max(w * 0.60f, h * 0.74f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            shader = RadialGradient(
                w.toFloat(),
                h * 0.88f,
                r,
                intArrayOf(
                    Color(0xFFFFD680).copy(alpha = (0.90f * sunsetAlpha).coerceIn(0f, 0.60f)).toArgb(),
                    Color(0xFFFF8042).copy(alpha = (0.50f * sunsetAlpha).coerceIn(0f, 0.38f)).toArgb(),
                    android.graphics.Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.35f, 0.85f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    }
}

private fun drawDreamSun(
    canvas: Canvas,
    w: Int,
    h: Int,
    xNorm: Float,
    yNorm: Float,
    elevationNorm: Float,
    edgeFade: Float,
    dayWeight: Float,
    goldenWeight: Float,
    discVis: Float,
    haloVis: Float,
    sunDayBmp: Bitmap?,
    sunGoldenBmp: Bitmap?,
) {
    val cx = xNorm * w
    val cy = yNorm * h
    val refScale = (h / 1080f).coerceAtLeast(0.55f)
    val gw = goldenWeight.coerceIn(0f, 1f)
    val c1 = Color((244 + gw * 11f) / 255f, (250 - gw * 24f) / 255f, (255 - gw * 105f) / 255f)
    val c2 = Color((212 + gw * 43f) / 255f, (236 - gw * 58f) / 255f, (255 - gw * 165f) / 255f)

    val haloAlpha = ((0.56f + gw * 0.36f) * edgeFade * haloVis).coerceIn(0f, 0.92f)
    if (haloAlpha > 0.005f) {
        val r = resolveSunHaloRadiusPx(refScale = refScale, elevationNorm = elevationNorm)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            shader = RadialGradient(
                cx,
                cy,
                r,
                intArrayOf(
                    c1.copy(alpha = (0.44f * haloAlpha).coerceIn(0f, 0.60f)).toArgb(),
                    c2.copy(alpha = (0.20f * haloAlpha).coerceIn(0f, 0.36f)).toArgb(),
                    android.graphics.Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.35f, 0.85f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(cx, cy, r, p)
    }

    val effDisc = (edgeFade * discVis).coerceIn(0f, 1f)
    if (effDisc <= 0.005f) return

    val sunScale = resolveSunDiscScale(elevationNorm)
    val screenPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
    }
    if (sunDayBmp != null && dayWeight > 0.01f) {
        val side = SUN_DAY_BASE_SIDE_PX * refScale * sunScale
        screenPaint.alpha = (dayWeight * effDisc * 255f).roundToInt()
        canvas.drawBitmap(sunDayBmp, null, RectF(cx - side * 0.5f, cy - side * 0.5f, cx + side * 0.5f, cy + side * 0.5f), screenPaint)
    }
    if (sunGoldenBmp != null && goldenWeight > 0.01f) {
        val side = SUN_GOLDEN_BASE_SIDE_PX * refScale * sunScale
        screenPaint.alpha = (goldenWeight * effDisc * 255f).roundToInt()
        canvas.drawBitmap(sunGoldenBmp, null, RectF(cx - side * 0.5f, cy - side * 0.5f, cx + side * 0.5f, cy + side * 0.5f), screenPaint)
    }
    val coreR = SUN_CORE_BASE_RADIUS_PX * refScale * resolveSunCoreScale(elevationNorm)
    val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        shader = RadialGradient(
            cx,
            cy,
            coreR,
            intArrayOf(
                Color.White.copy(alpha = effDisc).toArgb(),
                c1.copy(alpha = 0.72f * effDisc).toArgb(),
                android.graphics.Color.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.45f, 0.95f),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawCircle(cx, cy, coreR, corePaint)
}

private fun drawDreamSolarCornerGlow(
    canvas: Canvas,
    w: Int,
    h: Int,
    period: DayPeriod,
    intensity: CustomPhotoWeatherIntensity,
    strength: Float,
    originXFraction: Float = 0.88f,
) {
    val isNormal = intensity == CustomPhotoWeatherIntensity.NORMAL
    val baseColor = if (period == DayPeriod.SUNRISE || period == DayPeriod.SUNSET) Color(0xFFFFCF8B) else Color(0xFFFFF1C7)
    val radius = max(w, h) * (if (isNormal) 0.58f else 0.44f)
    val peak = (if (isNormal) 0.30f else 0.22f) * strength
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        shader = RadialGradient(
            w * originXFraction.coerceIn(0.12f, 0.88f),
            -h * 0.04f,
            radius,
            intArrayOf(
                baseColor.copy(alpha = peak).toArgb(),
                baseColor.copy(alpha = peak * 0.42f).toArgb(),
                android.graphics.Color.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.40f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
}

/**
 * Drawable vetorial leve para o `PureGDreamService` que reutiliza exatamente o mesmo
 * mapeamento [WeatherGlyphKind] de `WeatherConditionIcon` (sem novos assets).
 */
private class DreamWeatherGlyphDrawable(
    private val kind: WeatherGlyphKind,
    private val tintColor: Int,
) : android.graphics.drawable.Drawable() {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = tintColor
        style = Paint.Style.FILL
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = tintColor
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        if (w <= 0f || h <= 0f) return
        val ox = b.left.toFloat()
        val oy = b.top.toFloat()
        val stroke = (w * 0.10f).coerceAtLeast(1.8f)
        strokePaint.strokeWidth = stroke

        fun drawCloud(yOffset: Float) {
            canvas.drawCircle(ox + w * 0.34f, oy + yOffset + h * 0.08f, w * 0.19f, fillPaint)
            canvas.drawCircle(ox + w * 0.54f, oy + yOffset, w * 0.24f, fillPaint)
            canvas.drawCircle(ox + w * 0.72f, oy + yOffset + h * 0.10f, w * 0.17f, fillPaint)
            strokePaint.strokeWidth = w * 0.16f
            canvas.drawLine(
                ox + w * 0.30f,
                oy + yOffset + h * 0.22f,
                ox + w * 0.74f,
                oy + yOffset + h * 0.22f,
                strokePaint,
            )
            strokePaint.strokeWidth = stroke
        }

        when (kind) {
            WeatherGlyphKind.SUN -> Unit
            WeatherGlyphKind.MOON -> {
                val outer = RectF(ox + w * 0.16f, oy + h * 0.12f, ox + w * 0.84f, oy + h * 0.88f)
                val inner = RectF(ox + w * 0.36f, oy + h * 0.18f, ox + w * 0.90f, oy + h * 0.78f)
                val crescent = Path().apply {
                    arcTo(outer, 36f, 288f, false)
                    arcTo(inner, 304f, -248f, false)
                    close()
                }
                canvas.drawPath(crescent, fillPaint)
            }
            WeatherGlyphKind.CLOUD -> drawCloud(h * 0.44f)
            WeatherGlyphKind.RAIN -> {
                drawCloud(h * 0.34f)
                for (xFrac in listOf(0.32f, 0.52f, 0.70f)) {
                    canvas.drawLine(
                        ox + w * xFrac,
                        oy + h * 0.68f,
                        ox + w * (xFrac - 0.06f),
                        oy + h * 0.88f,
                        strokePaint,
                    )
                }
            }
            WeatherGlyphKind.STORM -> {
                drawCloud(h * 0.32f)
                strokePaint.strokeWidth = stroke * 1.15f
                canvas.drawLine(ox + w * 0.54f, oy + h * 0.62f, ox + w * 0.44f, oy + h * 0.78f, strokePaint)
                canvas.drawLine(ox + w * 0.44f, oy + h * 0.78f, ox + w * 0.56f, oy + h * 0.78f, strokePaint)
                canvas.drawLine(ox + w * 0.56f, oy + h * 0.78f, ox + w * 0.46f, oy + h * 0.94f, strokePaint)
            }
            WeatherGlyphKind.SNOW -> {
                drawCloud(h * 0.34f)
                for (xFrac in listOf(0.32f, 0.52f, 0.72f)) {
                    canvas.drawCircle(ox + w * xFrac, oy + h * 0.78f, stroke * 0.85f, fillPaint)
                }
            }
            WeatherGlyphKind.FOG -> {
                for (yFrac in listOf(0.30f, 0.52f, 0.74f)) {
                    canvas.drawLine(ox + w * 0.16f, oy + h * yFrac, ox + w * 0.84f, oy + h * yFrac, strokePaint)
                }
            }
        }
    }

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = alpha
        strokePaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        strokePaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
}
