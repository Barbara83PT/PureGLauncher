package io.pureg.launcher.feature.wallpaper.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.core.wallpaper.WeatherCondition
import io.pureg.launcher.feature.wallpaper.data.CustomPhotoProcessor
import io.pureg.launcher.feature.wallpaper.domain.CustomPhotoWeatherIntensity
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.SkyMotionMode
import io.pureg.launcher.feature.wallpaper.domain.WeatherCondition as DomainWeatherCondition
import io.pureg.launcher.feature.weather.WeatherState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

private val NightDimmingColor = Color(0xFF0A1529)
internal const val NIGHT_DIMMING_ALPHA = 0.20f

/**
 * Calcula gradualmente o escurecimento noturno sobre a fotografia pessoal via `smoothstep(-2°..-12°)`
 * quando `solarElevationDeg` está disponível, evitando saltos bruscos de 0% para 20% ao anoitecer.
 */
internal fun resolveCustomPhotoNightDimmingAlpha(
    nightDimmingEnabled: Boolean,
    dayPeriod: DayPeriod,
    solarElevationDeg: Float,
): Float {
    if (!nightDimmingEnabled) return 0f
    if (solarElevationDeg.isFinite()) {
        val nightFactor = customPhotoSmoothstep(-2f, -12f, solarElevationDeg)
        return (nightFactor * NIGHT_DIMMING_ALPHA).coerceIn(0f, NIGHT_DIMMING_ALPHA)
    }
    return if (dayPeriod == DayPeriod.NIGHT) NIGHT_DIMMING_ALPHA else 0f
}

/**
 * Desloca suavemente a origem horizontal do brilho solar no Modo B da esquerda (manhã)
 * para a direita (tarde/pôr do sol).
 */
internal fun resolveCustomPhotoSolarGlowOriginX(
    dayPeriod: DayPeriod,
    solarElevationDeg: Float,
    isSolarAfternoon: Boolean,
    sunArcProgress: Float = Float.NaN,
): Float {
    if (sunArcProgress.isFinite() && solarElevationDeg.isFinite()) {
        val progress = sunArcProgress.coerceIn(0f, 1f)
        return (0.12f + progress * 0.76f).coerceIn(0.12f, 0.88f)
    }
    if (solarElevationDeg.isFinite()) {
        val elevNorm = ((solarElevationDeg + 2f) / 52f).coerceIn(0f, 1f)
        val progress = if (!isSolarAfternoon) elevNorm * 0.5f else 1f - elevNorm * 0.5f
        return (0.12f + progress * 0.76f).coerceIn(0.12f, 0.88f)
    }
    return when (dayPeriod) {
        DayPeriod.SUNRISE -> 0.14f
        DayPeriod.DAY -> if (isSolarAfternoon) 0.74f else 0.26f
        DayPeriod.SUNSET, DayPeriod.NIGHT -> 0.88f
    }
}

private fun customPhotoSmoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val span = edge1 - edge0
    if (kotlin.math.abs(span) < 0.0001f) return if (x >= edge1) 1f else 0f
    val t = ((x - edge0) / span).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Especificação dos overlays fotográficos aplicados sobre a fotografia pessoal (Modo B).
 * Mantém o centro da foto nítido e luminoso; nunca aplica gotas ou geada no vidro nem
 * simulação de vento.
 * - Animado (> 2 GB): 2 camadas *parallax* de chuva/neve + relâmpago animado de 4 impulsos;
 * - Estático (<= 2 GB): 1 camada limpa e bem doseada em Chuva, Trovoada (+ relâmpago distante
 *   subtil) e Neve, com zero loops contínuos.
 */
internal data class CustomPhotoOverlaySpec(
    val sunGlowStrength: Float,
    val upperCloudsAlpha: Float,
    val stormCanopyAlpha: Float,
    val lowMistAlpha: Float,
    val rainFarAlpha: Float,
    val rainNearAlpha: Float,
    val snowFarAlpha: Float,
    val snowNearAlpha: Float,
    val hailFarAlpha: Float = 0f,
    val hailNearAlpha: Float = 0f,
    val moodTintColor: Color,
    val moodTintAlpha: Float,
    val needLightning: Boolean,
    val staticLightningBoltAlpha: Float,
    val staticLightningAmbientAlpha: Float,
)

private data class SunMote(
    val xFraction: Float,
    val yFraction: Float,
    val radiusFraction: Float,
    val vxPerSec: Float,
    val vyPerSec: Float,
    val phaseRad: Float,
    val alpha: Float,
)

internal fun resolveCustomPhotoOverlaySpec(
    condition: WeatherCondition,
    intensity: CustomPhotoWeatherIntensity,
    isNight: Boolean,
    isAnimated: Boolean,
    isDryStorm: Boolean = false,
    hasHail: Boolean = false,
): CustomPhotoOverlaySpec {
    if (intensity == CustomPhotoWeatherIntensity.OFF) {
        return CustomPhotoOverlaySpec(
            sunGlowStrength = 0f,
            upperCloudsAlpha = 0f,
            stormCanopyAlpha = 0f,
            lowMistAlpha = 0f,
            rainFarAlpha = 0f,
            rainNearAlpha = 0f,
            snowFarAlpha = 0f,
            snowNearAlpha = 0f,
            moodTintColor = Color.Transparent,
            moodTintAlpha = 0f,
            needLightning = false,
            staticLightningBoltAlpha = 0f,
            staticLightningAmbientAlpha = 0f,
        )
    }

    val scale = if (intensity == CustomPhotoWeatherIntensity.NORMAL) 1.0f else 0.62f
    val isDaytime = !isNight

    return when (condition) {
        WeatherCondition.CLEAR -> CustomPhotoOverlaySpec(
            sunGlowStrength = if (isDaytime) scale else 0f,
            upperCloudsAlpha = 0f,
            stormCanopyAlpha = 0f,
            lowMistAlpha = 0f,
            rainFarAlpha = 0f,
            rainNearAlpha = 0f,
            snowFarAlpha = 0f,
            snowNearAlpha = 0f,
            moodTintColor = if (isDaytime) Color(0xFFFFCD73) else Color.Transparent,
            moodTintAlpha = if (isDaytime) (0.09f * scale) else 0f,
            needLightning = false,
            staticLightningBoltAlpha = 0f,
            staticLightningAmbientAlpha = 0f,
        )

        WeatherCondition.PARTLY_CLOUDY -> CustomPhotoOverlaySpec(
            sunGlowStrength = if (isDaytime) (0.58f * scale) else 0f,
            upperCloudsAlpha = (if (isDaytime) 0.34f else 0.22f) * scale,
            stormCanopyAlpha = 0f,
            lowMistAlpha = 0f,
            rainFarAlpha = 0f,
            rainNearAlpha = 0f,
            snowFarAlpha = 0f,
            snowNearAlpha = 0f,
            moodTintColor = Color.Transparent,
            moodTintAlpha = 0f,
            needLightning = false,
            staticLightningBoltAlpha = 0f,
            staticLightningAmbientAlpha = 0f,
        )

        WeatherCondition.CLOUDY -> CustomPhotoOverlaySpec(
            sunGlowStrength = 0f,
            upperCloudsAlpha = (if (isDaytime) 0.44f else 0.28f) * scale,
            stormCanopyAlpha = 0f,
            lowMistAlpha = 0.14f * scale,
            rainFarAlpha = 0f,
            rainNearAlpha = 0f,
            snowFarAlpha = 0f,
            snowNearAlpha = 0f,
            moodTintColor = Color(0xFF475569),
            moodTintAlpha = 0.08f * scale,
            needLightning = false,
            staticLightningBoltAlpha = 0f,
            staticLightningAmbientAlpha = 0f,
        )

        WeatherCondition.FOG -> CustomPhotoOverlaySpec(
            sunGlowStrength = 0f,
            upperCloudsAlpha = 0f,
            stormCanopyAlpha = 0f,
            lowMistAlpha = (if (intensity == CustomPhotoWeatherIntensity.NORMAL) 0.68f else 0.46f),
            rainFarAlpha = 0f,
            rainNearAlpha = 0f,
            snowFarAlpha = 0f,
            snowNearAlpha = 0f,
            moodTintColor = if (isNight) Color(0xFF1E293B) else Color(0xFFD2DEEB),
            moodTintAlpha = 0.12f * scale,
            needLightning = false,
            staticLightningBoltAlpha = 0f,
            staticLightningAmbientAlpha = 0f,
        )

        WeatherCondition.RAIN -> CustomPhotoOverlaySpec(
            sunGlowStrength = 0f,
            upperCloudsAlpha = (if (isDaytime) 0.30f else 0.20f) * scale,
            stormCanopyAlpha = 0f,
            lowMistAlpha = (if (isAnimated) 0.14f else 0.20f) * scale,
            rainFarAlpha = (if (isAnimated) 0.44f else 0.36f) * scale,
            rainNearAlpha = if (isAnimated) (0.58f * scale) else 0f,
            snowFarAlpha = 0f,
            snowNearAlpha = 0f,
            moodTintColor = Color(0xFF122036),
            moodTintAlpha = (if (isAnimated) 0.12f else 0.14f) * scale,
            needLightning = false,
            staticLightningBoltAlpha = 0f,
            staticLightningAmbientAlpha = 0f,
        )

        WeatherCondition.STORM -> CustomPhotoOverlaySpec(
            sunGlowStrength = 0f,
            upperCloudsAlpha = 0f,
            stormCanopyAlpha = (if (isDaytime) 0.34f else 0.28f) * scale,
            lowMistAlpha = (if (isAnimated) 0.16f else 0.22f) * scale,
            rainFarAlpha = if (isDryStorm) 0f else (if (isAnimated) 0.52f else 0.40f) * scale,
            rainNearAlpha = if (!isDryStorm && !hasHail && isAnimated) (0.66f * scale) else 0f,
            snowFarAlpha = 0f,
            snowNearAlpha = 0f,
            hailFarAlpha = if (hasHail) (if (isAnimated) 0.56f else 0.44f) * scale else 0f,
            hailNearAlpha = if (hasHail) (if (isAnimated) 0.46f else 0.26f) * scale else 0f,
            moodTintColor = if (hasHail) Color(0xFF0C222B) else Color(0xFF0B1426),
            moodTintAlpha = (if (isAnimated) 0.16f else 0.18f) * scale,
            needLightning = true,
            staticLightningBoltAlpha = if (isAnimated) 0f else (0.38f * scale),
            staticLightningAmbientAlpha = if (isAnimated) 0f else (0.24f * scale),
        )

        WeatherCondition.SNOW -> CustomPhotoOverlaySpec(
            sunGlowStrength = 0f,
            upperCloudsAlpha = 0.20f * scale,
            stormCanopyAlpha = 0f,
            lowMistAlpha = (if (isAnimated) 0.18f else 0.24f) * scale,
            rainFarAlpha = 0f,
            rainNearAlpha = 0f,
            snowFarAlpha = (if (isAnimated) 0.56f else 0.44f) * scale,
            snowNearAlpha = if (isAnimated) (0.72f * scale) else 0f,
            moodTintColor = if (isNight) Color(0xFF15253E) else Color(0xFFC3D7F0),
            moodTintAlpha = 0.10f * scale,
            needLightning = false,
            staticLightningBoltAlpha = 0f,
            staticLightningAmbientAlpha = 0f,
        )
    }
}

/**
 * **Modo B — Foto Personalizada com Efeitos Meteorológicos Fotográficos** (zero efeito de vidro):
 * - Mantém a fotografia do utilizador sempre nítida e limpa no centro (`ContentScale.Crop`);
 * - Aplica overlays fotográficos `.webp` (`pack_06_upper_clouds`, `pack_07_storm_canopy`,
 *   `pack_05_low_mist`, `pack_08_forked_lightning`, `pack_rain_curtains` e `pack_winter_snow_sky`)
 *   + brilho solar suave no canto superior direito;
 * - Respeita integralmente o perfil de RAM ([SkyMotionMode] + [LocalPerformanceProfile]):
 *   - Animado (`> 2 GB`): 30 FPS com *tiling* parallax em 2 camadas, deriva de nuvens/neblina,
 *     partículas douradas de sol e relâmpagos de 4 impulsos;
 *   - Estático (`<= 2 GB`): zero loops contínuos e sem congelar chuva/neve no ecrã;
 * - ZERO gotas de água no vidro e ZERO geada nas bordas.
 */
@Composable
fun CustomPhotoWeatherLayer(
    weatherState: WeatherState,
    dayPeriod: DayPeriod,
    photoUpdatedAt: Long,
    weatherIntensity: CustomPhotoWeatherIntensity = CustomPhotoWeatherIntensity.SUBTLE,
    nightDimmingEnabled: Boolean = true,
    topLuma: Float = 0.5f,
    bottomLuma: Float = 0.5f,
    skyMotionMode: SkyMotionMode = SkyMotionMode.AUTO,
    domainCondition: DomainWeatherCondition? = null,
    solarElevationDeg: Float = Float.NaN,
    isSolarAfternoon: Boolean = false,
    sunArcProgress: Float = Float.NaN,
    extraScrimAlpha: Float = 0f,
    extraScrimAlphaProvider: (() -> Float)? = null,
    showReadabilityScrim: Boolean = true,
    isAnimationPaused: Boolean = false,
    onPhotoInvalid: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val profile = LocalPerformanceProfile.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnPhotoInvalid by rememberUpdatedState(onPhotoInvalid)

    val motionProfile = remember(
        skyMotionMode,
        profile.totalRamBytes,
        profile.isSystemLowRamDevice,
    ) {
        resolveEffectiveSkyMotionProfile(
            skyMotionMode = skyMotionMode,
            totalRamBytes = profile.totalRamBytes,
            isSystemLowRam = profile.isSystemLowRamDevice,
        )
    }
    val isAnimated = motionProfile.isAnimated

    var isForegroundStarted by remember(lifecycleOwner) {
        mutableStateOf(WallpaperLifecycleAssetPolicy.isInitiallyActive(lifecycleOwner.lifecycle.currentState))
    }

    var photoOverlays by remember {
        mutableStateOf(ActiveCustomPhotoOverlays(tier = motionProfile.decodeTier))
    }

    DisposableEffect(lifecycleOwner, motionProfile.decodeTier) {
        val observer = LifecycleEventObserver { _, event ->
            when (WallpaperLifecycleAssetPolicy.shouldHoldAssetsForEvent(event)) {
                true -> isForegroundStarted = true
                false -> {
                    isForegroundStarted = false
                    photoOverlays = ActiveCustomPhotoOverlays(tier = motionProfile.decodeTier)
                }
                null -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val photoBitmap by rememberCustomPhotoImageBitmap(
        photoUpdatedAt = photoUpdatedAt,
        maxWidthPx = if (isAnimated) 1920 else profile.maxWallpaperWidthPx.coerceAtMost(1280),
        maxHeightPx = if (isAnimated) 1080 else profile.maxWallpaperHeightPx.coerceAtMost(720),
        preferRgb565 = !isAnimated || profile.preferRgb565,
        isForegroundStarted = isForegroundStarted,
        onInvalid = { latestOnPhotoInvalid() },
    )

    val condition = domainCondition?.toCoreWeatherCondition() ?: weatherState.condition
    val hasHail = domainCondition == DomainWeatherCondition.THUNDERSTORM_HAIL
    val effectiveRecipe = remember(domainCondition, condition) {
        resolveWeatherClimateRecipe(
            domainCondition ?: when (condition) {
                WeatherCondition.CLEAR -> DomainWeatherCondition.CLEAR
                WeatherCondition.PARTLY_CLOUDY -> DomainWeatherCondition.PARTLY_CLOUDY
                WeatherCondition.CLOUDY -> DomainWeatherCondition.OVERCAST
                WeatherCondition.FOG -> DomainWeatherCondition.FOG
                WeatherCondition.RAIN -> DomainWeatherCondition.LIGHT_RAIN
                WeatherCondition.SNOW -> DomainWeatherCondition.SNOW
                WeatherCondition.STORM -> DomainWeatherCondition.THUNDERSTORM
            },
        )
    }
    val isNight = if (solarElevationDeg.isFinite()) solarElevationDeg <= -4.5f else dayPeriod == DayPeriod.NIGHT
    val nightDimmingAlpha = remember(nightDimmingEnabled, dayPeriod, solarElevationDeg) {
        resolveCustomPhotoNightDimmingAlpha(
            nightDimmingEnabled = nightDimmingEnabled,
            dayPeriod = dayPeriod,
            solarElevationDeg = solarElevationDeg,
        )
    }
    val solarGlowOriginX = remember(dayPeriod, solarElevationDeg, isSolarAfternoon, sunArcProgress) {
        resolveCustomPhotoSolarGlowOriginX(
            dayPeriod = dayPeriod,
            solarElevationDeg = solarElevationDeg,
            isSolarAfternoon = isSolarAfternoon,
            sunArcProgress = sunArcProgress,
        )
    }
    val overlaySpec = remember(condition, weatherIntensity, isNight, isAnimated, hasHail, solarElevationDeg) {
        val base = resolveCustomPhotoOverlaySpec(
            condition = condition,
            intensity = weatherIntensity,
            isNight = isNight,
            isAnimated = isAnimated,
            isDryStorm = false,
            hasHail = hasHail,
        )
        if (solarElevationDeg.isFinite() && base.sunGlowStrength > 0f) {
            val twilightFade = customPhotoSmoothstep(-4f, 4f, solarElevationDeg)
            base.copy(sunGlowStrength = (base.sunGlowStrength * twilightFade).coerceIn(0f, 1f))
        } else {
            base
        }
    }

    val needUpperClouds = overlaySpec.upperCloudsAlpha > 0.008f
    val needStormCanopy = overlaySpec.stormCanopyAlpha > 0.008f
    val needLowMist = overlaySpec.lowMistAlpha > 0.008f
    val needLightning = overlaySpec.needLightning
    val needRainCurtains = overlaySpec.rainFarAlpha > 0.008f || overlaySpec.rainNearAlpha > 0.008f
    val needWinterSnow = overlaySpec.snowFarAlpha > 0.008f || overlaySpec.snowNearAlpha > 0.008f

    LaunchedEffect(
        isForegroundStarted,
        motionProfile.decodeTier,
        needUpperClouds,
        needStormCanopy,
        needLowMist,
        needLightning,
        needRainCurtains,
        needWinterSnow,
    ) {
        if (!isForegroundStarted) {
            photoOverlays = ActiveCustomPhotoOverlays(tier = motionProfile.decodeTier)
            return@LaunchedEffect
        }
        photoOverlays = MinimalSkyAssetCache.loadCustomPhotoOverlays(
            context = context,
            tier = motionProfile.decodeTier,
            needUpperClouds = needUpperClouds,
            needStormCanopy = needStormCanopy,
            needLowMist = needLowMist,
            needLightning = needLightning,
            needRainCurtains = needRainCurtains,
            needWinterSnow = needWinterSnow,
        )
    }

    // Acumulador monotónico em Double (zero módulo global e zero perda de precisão após 24h+ na TV).
    // Chaveada apenas em (isAnimated, lifecycleOwner) para nunca reiniciar quando muda clima/minuto/fase.
    var elapsedSeconds by remember { mutableDoubleStateOf(0.0) }
    val pausedState = rememberUpdatedState(isAnimationPaused)

    LaunchedEffect(isAnimated, lifecycleOwner) {
        if (!isAnimated) {
            elapsedSeconds = 0.0
            return@LaunchedEffect
        }
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            snapshotFlow { pausedState.value }.collectLatest { paused ->
                if (!SkyAnimationPausePolicy.shouldRunFrameClock(isAnimated = true, isAnimationPaused = paused)) {
                    return@collectLatest
                }
                var lastNanos = 0L
                var lastEmitNanos = 0L
                while (true) {
                    withFrameNanos { frameNanos ->
                        if (lastNanos == 0L) {
                            lastNanos = frameNanos
                            lastEmitNanos = frameNanos
                        } else if ((frameNanos - lastEmitNanos) >= MINIMAL_SKY_ANIMATED_FRAME_NANOS) {
                            val dt = ((frameNanos - lastNanos) / 1_000_000_000.0).coerceIn(0.0, 0.1)
                            elapsedSeconds += dt
                            lastNanos = frameNanos
                            lastEmitNanos = frameNanos
                        }
                    }
                }
            }
        }
    }

    // Motor multi-pulso realista de relâmpago em trovoada (apenas Animado, 8–18s na TV)
    val lightningBoltAlpha = remember { Animatable(0f) }
    val lightningAmbientAlpha = remember { Animatable(0f) }
    val lightningReactiveFlash = remember { Animatable(0f) }
    var lightningOffsetX by remember { mutableFloatStateOf(0f) }
    var lightningFlipX by remember { mutableStateOf(false) }
    var lightningScale by remember { mutableFloatStateOf(1.12f) }

    val allowCustomPhotoLightning = needLightning &&
        SkyAnimationPausePolicy.shouldRunFrameClock(isAnimated, isAnimationPaused)
    LaunchedEffect(allowCustomPhotoLightning, weatherIntensity, lifecycleOwner) {
        if (!allowCustomPhotoLightning) {
            lightningBoltAlpha.snapTo(0f)
            lightningAmbientAlpha.snapTo(0f)
            lightningReactiveFlash.snapTo(0f)
            return@LaunchedEffect
        }
        val peakScale = if (weatherIntensity == CustomPhotoWeatherIntensity.NORMAL) 0.78f else 0.52f
        val rng = Random(4207)
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(rng.nextLong(LIGHTNING_TV_MIN_GAP_MS, LIGHTNING_TV_MAX_GAP_MS))
                lightningOffsetX = (rng.nextFloat() * 0.32f) - 0.16f
                lightningFlipX = rng.nextBoolean()
                lightningScale = 0.96f + rng.nextFloat() * 0.20f

                lightningBoltAlpha.snapTo(0.90f * peakScale)
                lightningAmbientAlpha.snapTo(0.84f * peakScale)
                lightningReactiveFlash.snapTo(0.11f * peakScale)
                delay(50L)
                lightningBoltAlpha.snapTo(0.14f * peakScale)
                lightningAmbientAlpha.snapTo(0.24f * peakScale)
                lightningReactiveFlash.snapTo(0.03f * peakScale)
                delay(80L)
                lightningBoltAlpha.snapTo(0.96f * peakScale)
                lightningAmbientAlpha.snapTo(0.92f * peakScale)
                lightningReactiveFlash.snapTo(0.15f * peakScale)
                delay(70L)
                lightningBoltAlpha.animateTo(0f, animationSpec = tween(durationMillis = 80))
                lightningAmbientAlpha.animateTo(0f, animationSpec = tween(durationMillis = 280))
                lightningReactiveFlash.animateTo(0f, animationSpec = tween(durationMillis = 240))
            }
        }
    }

    val sunMotes = remember(isAnimated) { if (isAnimated) buildSunMotes() else emptyList() }
    val hailParticles = remember { buildPreallocatedHailParticles(seed = 9703) }
    val beamPath = remember { Path() }
    val skewMatrix = remember { Matrix() }
    val ditherPaint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.DITHER_FLAG) }
    val maskPaint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.DITHER_FLAG) }
    val layerPaint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    val weatherScratch = remember { WeatherDrawScratch() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF090C12)),
    ) {
        // 1. Foto personalizada nítida e limpa no centro (ContentScale.Crop)
        photoBitmap?.let { bitmap ->
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = if (!isAnimated) FilterQuality.Low else FilterQuality.Medium,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // 2. Véu noturno suave + scrims adaptativos de legibilidade (topo e base)
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val clampedTopLuma = topLuma.coerceIn(0f, 1f)
                    val clampedBottomLuma = bottomLuma.coerceIn(0f, 1f)
                    val topScrimAlpha = (0.16f + clampedTopLuma * 0.42f).coerceIn(0.16f, 0.58f)
                    val bottomScrimAlpha = (0.20f + clampedBottomLuma * 0.44f).coerceIn(0.20f, 0.64f)

                    val topBrush = if (showReadabilityScrim) {
                        Brush.verticalGradient(
                            0.00f to Color.Black.copy(alpha = topScrimAlpha),
                            0.18f to Color.Black.copy(alpha = topScrimAlpha * 0.44f),
                            0.36f to Color.Transparent,
                            startY = 0f,
                            endY = size.height * 0.36f,
                        )
                    } else {
                        null
                    }

                    val bottomBrush = if (showReadabilityScrim) {
                        Brush.verticalGradient(
                            0.00f to Color.Transparent,
                            0.52f to Color.Black.copy(alpha = bottomScrimAlpha * 0.45f),
                            1.00f to Color.Black.copy(alpha = bottomScrimAlpha),
                            startY = size.height * 0.58f,
                            endY = size.height,
                        )
                    } else {
                        null
                    }

                    onDrawBehind {
                        if (nightDimmingAlpha > 0.002f) {
                            drawRect(color = NightDimmingColor.copy(alpha = nightDimmingAlpha))
                        }
                        if (topBrush != null) {
                            drawRect(brush = topBrush)
                        }
                        if (bottomBrush != null) {
                            drawRect(brush = bottomBrush)
                        }
                    }
                },
        )

        // 3. Overlays meteorológicos fotográficos (100% atmosféricos, sem céu base nem estrelas/Sol/Lua)
        if (weatherIntensity != CustomPhotoWeatherIntensity.OFF) {
            val phaseLight = remember(solarElevationDeg, isSolarAfternoon, isNight) {
                resolvePhaseLightCalibration(
                    solarElevationDeg = if (solarElevationDeg.isFinite()) solarElevationDeg else if (isNight) -15f else 36f,
                    isSolarAfternoon = isSolarAfternoon,
                )
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val timeSec = if (isAnimated) elapsedSeconds else 0.0
                val reactiveFlash = if (isAnimated) lightningReactiveFlash.value else 0f

                // 3.1 Tonalidade atmosférica atenuada com isDither = true
                if (overlaySpec.moodTintAlpha > 0.004f) {
                    drawDitheredLinearTint(
                        topColor = overlaySpec.moodTintColor,
                        bottomColor = overlaySpec.moodTintColor,
                        alpha = overlaySpec.moodTintAlpha,
                        diagonal = false,
                        ditherPaint = ditherPaint,
                        scratch = weatherScratch,
                    )
                }

                // 3.2 Nuvens em esteira contínua unidirecional (BlendMode.SrcOver)
                val upperBmp = photoOverlays.upperClouds
                if (upperBmp != null && overlaySpec.upperCloudsAlpha > 0.008f) {
                    val cloudTint = if (isNight) Color(0xFF9BB8DC) else Color.White
                    drawConveyorWeatherPlate(
                        bitmap = upperBmp,
                        alpha = overlaySpec.upperCloudsAlpha,
                        tintColor = cloudTint,
                        durationSec = effectiveRecipe.cumulusDurationSec,
                        timeSec = timeSec,
                        isAnimated = isAnimated,
                        paneBAlphaMultiplier = effectiveRecipe.cumulusPaneBAlpha,
                        rightSideMask = false,
                        maskPaint = maskPaint,
                        layerPaint = layerPaint,
                        tintSlot = TintFilterSlot.UPPER_CLOUDS,
                        scratch = weatherScratch,
                    )
                }

                val stormBmp = photoOverlays.stormCanopy
                if (stormBmp != null && overlaySpec.stormCanopyAlpha > 0.008f) {
                    val stormTint = if (isNight) Color(0xFF566B92) else Color(0xFFD0D8E4)
                    drawConveyorWeatherPlate(
                        bitmap = stormBmp,
                        alpha = overlaySpec.stormCanopyAlpha,
                        tintColor = stormTint,
                        durationSec = effectiveRecipe.stormCloudDurationSec,
                        timeSec = timeSec + 17.0,
                        isAnimated = isAnimated,
                        paneBAlphaMultiplier = 0.90f,
                        rightSideMask = effectiveRecipe.stormCloudRightMask,
                        maskPaint = maskPaint,
                        layerPaint = layerPaint,
                        tintSlot = TintFilterSlot.STORM_CANOPY,
                        scratch = weatherScratch,
                    )
                }

                // 3.3 Relâmpago fotográfico multi-pulso ou estático bem enquadrado
                val boltFlash = if (isAnimated) lightningBoltAlpha.value else overlaySpec.staticLightningBoltAlpha
                val ambientFlash = if (isAnimated) lightningAmbientAlpha.value else overlaySpec.staticLightningAmbientAlpha
                if (boltFlash > 0.01f || ambientFlash > 0.01f || reactiveFlash > 0.004f) {
                    drawPhotographicLightning(
                        boltBitmap = photoOverlays.forkedLightning,
                        boltAlpha = boltFlash,
                        ambientAlpha = ambientFlash,
                        reactiveFlashAlpha = reactiveFlash,
                        offsetXFraction = if (isAnimated) lightningOffsetX else effectiveRecipe.staticLightningOffsetX,
                        offsetYFraction = if (isAnimated) -0.01f else effectiveRecipe.staticLightningOffsetY,
                        scale = if (isAnimated) lightningScale else effectiveRecipe.staticLightningScale,
                        flipX = if (isAnimated) lightningFlipX else effectiveRecipe.staticLightningFlipX,
                        coreColor = effectiveRecipe.lightningTintCore,
                        haloColor = effectiveRecipe.lightningTintHalo,
                        ditherPaint = ditherPaint,
                        scratch = weatherScratch,
                    )
                }

                // 3.4 Neblina em esteira contínua muito lenta (pack_05_low_mist)
                val mistBmp = photoOverlays.lowMist
                if (mistBmp != null && overlaySpec.lowMistAlpha > 0.008f) {
                    val mistTint = if (isNight) Color(0xFF5A739C) else Color.White
                    drawConveyorWeatherPlate(
                        bitmap = mistBmp,
                        alpha = overlaySpec.lowMistAlpha,
                        tintColor = mistTint,
                        durationSec = effectiveRecipe.mistDurationSec,
                        timeSec = timeSec + 29.0,
                        isAnimated = isAnimated,
                        paneBAlphaMultiplier = 0.88f,
                        rightSideMask = false,
                        maskPaint = maskPaint,
                        layerPaint = layerPaint,
                        tintSlot = TintFilterSlot.LOW_MIST,
                        scratch = weatherScratch,
                    )
                }

                // 3.5 Chuva / Neve / Granizo (velocidades abrandadas e color grading por fase)
                val scaleH = (size.height / 1080f).coerceAtLeast(0.6f)
                val rainBmp = photoOverlays.rainCurtains
                if (rainBmp != null && overlaySpec.rainFarAlpha > 0.008f) {
                    if (isAnimated) {
                        val farY = effectiveRecipe.rainFarSpeedYPerSec.coerceAtLeast(140f)
                        val farX = farY * kotlin.math.tan(effectiveRecipe.rainSkewDeg * (PI / 180.0)).toFloat()
                        drawParallaxTiledPrecipitation(
                            tile = rainBmp,
                            tileSizePx = 460f * scaleH,
                            speedXPerSec = farX,
                            speedYPerSec = farY,
                            skewDeg = effectiveRecipe.rainSkewDeg,
                            alpha = overlaySpec.rainFarAlpha,
                            timeSec = timeSec,
                            phaseOffsetX = 0f,
                            phaseOffsetY = 0f,
                            matrix = skewMatrix,
                            colorFilter = phaseLight.precipColorFilter,
                        )
                        if (overlaySpec.rainNearAlpha > 0.008f) {
                            val nearY = effectiveRecipe.rainNearSpeedYPerSec.coerceAtLeast(280f)
                            val nearX = nearY * kotlin.math.tan(effectiveRecipe.rainSkewDeg * (PI / 180.0)).toFloat()
                            drawParallaxTiledPrecipitation(
                                tile = rainBmp,
                                tileSizePx = 700f * scaleH,
                                speedXPerSec = nearX,
                                speedYPerSec = nearY,
                                skewDeg = effectiveRecipe.rainSkewDeg,
                                alpha = overlaySpec.rainNearAlpha,
                                timeSec = timeSec,
                                phaseOffsetX = 140f,
                                phaseOffsetY = 90f,
                                matrix = skewMatrix,
                                colorFilter = phaseLight.precipColorFilter,
                            )
                        }
                    } else {
                        drawParallaxTiledPrecipitation(
                            tile = rainBmp,
                            tileSizePx = 640f * scaleH,
                            speedXPerSec = 0f,
                            speedYPerSec = 0f,
                            skewDeg = effectiveRecipe.rainSkewDeg,
                            alpha = overlaySpec.rainFarAlpha,
                            timeSec = 0.0,
                            phaseOffsetX = 48f,
                            phaseOffsetY = 24f,
                            matrix = skewMatrix,
                            edgeFade = true,
                            colorFilter = phaseLight.precipColorFilter,
                        )
                    }
                }

                val snowBmp = photoOverlays.winterSnow
                if (snowBmp != null && overlaySpec.snowFarAlpha > 0.008f) {
                    if (isAnimated) {
                        val swayFar = sin(computePeriodicPhase(timeSec, 9.0) * 2f * PI.toFloat()) * 24f
                        drawParallaxTiledPrecipitation(
                            tile = snowBmp,
                            tileSizePx = 440f * scaleH,
                            speedXPerSec = -3.0f,
                            speedYPerSec = 44f,
                            skewDeg = SNOW_NATURAL_SKEW_DEG,
                            alpha = overlaySpec.snowFarAlpha,
                            timeSec = timeSec,
                            phaseOffsetX = swayFar,
                            phaseOffsetY = 0f,
                            matrix = skewMatrix,
                            colorFilter = phaseLight.snowColorFilter,
                        )
                        if (overlaySpec.snowNearAlpha > 0.008f) {
                            val swayNear = sin(computePeriodicPhase(timeSec, 6.4) * 2f * PI.toFloat() + 1.2f) * 34f
                            drawParallaxTiledPrecipitation(
                                tile = snowBmp,
                                tileSizePx = 760f * scaleH,
                                speedXPerSec = -5.0f,
                                speedYPerSec = 108f,
                                skewDeg = SNOW_NATURAL_SKEW_DEG,
                                alpha = overlaySpec.snowNearAlpha,
                                timeSec = timeSec,
                                phaseOffsetX = 180f + swayNear,
                                phaseOffsetY = 120f,
                                matrix = skewMatrix,
                                colorFilter = phaseLight.snowColorFilter,
                            )
                        }
                    } else {
                        drawParallaxTiledPrecipitation(
                            tile = snowBmp,
                            tileSizePx = 780f * scaleH,
                            speedXPerSec = 0f,
                            speedYPerSec = 0f,
                            skewDeg = SNOW_NATURAL_SKEW_DEG,
                            alpha = overlaySpec.snowFarAlpha,
                            timeSec = 0.0,
                            phaseOffsetX = 96f,
                            phaseOffsetY = 40f,
                            matrix = skewMatrix,
                            softenCenter = true,
                            colorFilter = phaseLight.snowColorFilter,
                        )
                    }
                }

                if (overlaySpec.hailFarAlpha > 0.008f || overlaySpec.hailNearAlpha > 0.008f) {
                    drawPreallocatedHail(
                        particles = hailParticles,
                        farAlpha = overlaySpec.hailFarAlpha,
                        nearAlpha = overlaySpec.hailNearAlpha,
                        phaseMultiplier = phaseLight.hailMultiplier,
                        reactiveFlashBoost = reactiveFlash,
                        timeSec = timeSec,
                        isAnimated = isAnimated,
                    )
                }
            }
        }

        // 4. Scrim adicional progressivo entre ecrãs (lido apenas na fase de desenho)
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val alpha = (extraScrimAlphaProvider?.invoke() ?: extraScrimAlpha).coerceIn(0f, 0.85f)
                    if (alpha > 0.004f) {
                        drawRect(color = Color.Black.copy(alpha = alpha))
                    }
                },
        )
    }
}

@Composable
private fun rememberCustomPhotoImageBitmap(
    photoUpdatedAt: Long,
    maxWidthPx: Int,
    maxHeightPx: Int,
    preferRgb565: Boolean,
    isForegroundStarted: Boolean,
    onInvalid: () -> Unit,
): androidx.compose.runtime.State<ImageBitmap?> {
    val context = LocalContext.current
    val state = remember { mutableStateOf<ImageBitmap?>(null) }
    val latestOnInvalid by rememberUpdatedState(onInvalid)

    LaunchedEffect(photoUpdatedAt, maxWidthPx, maxHeightPx, preferRgb565, isForegroundStarted) {
        if (!isForegroundStarted) {
            state.value = null
            return@LaunchedEffect
        }
        val loaded = withContext(Dispatchers.IO) {
            val file = CustomPhotoProcessor.customPhotoFile(context)
            if (!CustomPhotoProcessor.isCustomPhotoFileValid(file)) {
                return@withContext null
            }
            decodePhotoSafely(
                path = file.absolutePath,
                maxWidthPx = maxWidthPx,
                maxHeightPx = maxHeightPx,
                preferRgb565 = preferRgb565,
            )
        }
        if (loaded == null) {
            state.value = null
            latestOnInvalid()
        } else {
            state.value = loaded
        }
    }
    return state
}

private fun decodePhotoSafely(
    path: String,
    maxWidthPx: Int,
    maxHeightPx: Int,
    preferRgb565: Boolean,
): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sampleSize = 1
    while (
        (bounds.outWidth / (sampleSize * 2)) >= maxWidthPx &&
        (bounds.outHeight / (sampleSize * 2)) >= maxHeightPx
    ) {
        sampleSize *= 2
    }

    val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = if (preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
        inMutable = false
    }
    BitmapFactory.decodeFile(path, decodeOpts)?.asImageBitmap()
}.getOrNull()

private fun DrawScope.drawSolarGlowOverlay(
    dayPeriod: DayPeriod,
    intensity: CustomPhotoWeatherIntensity,
    timeSec: Float,
    strengthScale: Float,
    originXFraction: Float,
    beamPath: Path,
) {
    val isNormal = intensity == CustomPhotoWeatherIntensity.NORMAL
    val breathe = 1f + 0.05f * sin(timeSec * 0.45f)
    val baseColor = when (dayPeriod) {
        DayPeriod.SUNRISE, DayPeriod.SUNSET -> Color(0xFFFFCF8B)
        else -> Color(0xFFFFF1C7)
    }
    val outerColor = when (dayPeriod) {
        DayPeriod.SUNRISE, DayPeriod.SUNSET -> Color(0xFFFFA95C)
        else -> Color(0xFFFFDF9E)
    }

    val clampedOriginX = originXFraction.coerceIn(0.12f, 0.88f)
    val origin = Offset(x = size.width * clampedOriginX, y = -size.height * 0.04f)
    val baseRadius = max(size.width, size.height) * (if (isNormal) 0.58f else 0.44f) * breathe
    val peakAlpha = (if (isNormal) 0.30f else 0.22f) * strengthScale

    drawRect(
        brush = Brush.radialGradient(
            0.00f to baseColor.copy(alpha = peakAlpha),
            0.35f to outerColor.copy(alpha = peakAlpha * 0.52f),
            0.72f to outerColor.copy(alpha = peakAlpha * 0.14f),
            1.00f to Color.Transparent,
            center = origin,
            radius = baseRadius,
        ),
        blendMode = BlendMode.Screen,
    )

    if (isNormal) {
        val beamShimmer1 = 0.88f + 0.12f * sin(timeSec * 0.35f)
        val beamShimmer2 = 0.88f + 0.12f * sin(timeSec * 0.28f + 1.8f)
        // Direciona os feixes suavemente para o lado oposto da origem solar (manhã esq->dir, tarde dir->esq)
        val dir = if (clampedOriginX < 0.5f) 1f else -1f
        val far1A = (clampedOriginX + dir * 0.42f).coerceIn(0.06f, 0.94f)
        val far1B = (clampedOriginX + dir * 0.24f).coerceIn(0.06f, 0.94f)
        val far2A = (clampedOriginX + dir * 0.22f).coerceIn(0.06f, 0.94f)
        val far2B = (clampedOriginX + dir * 0.06f).coerceIn(0.06f, 0.94f)
        drawSoftSunBeam(
            path = beamPath,
            origin = origin,
            farStart = Offset(size.width * far1A, size.height * 0.64f),
            farEnd = Offset(size.width * far1B, size.height * 0.72f),
            color = baseColor.copy(alpha = 0.11f * strengthScale * beamShimmer1),
        )
        drawSoftSunBeam(
            path = beamPath,
            origin = origin,
            farStart = Offset(size.width * far2A, size.height * 0.74f),
            farEnd = Offset(size.width * far2B, size.height * 0.80f),
            color = outerColor.copy(alpha = 0.085f * strengthScale * beamShimmer2),
        )
    }
}

private fun DrawScope.drawSoftSunBeam(
    path: Path,
    origin: Offset,
    farStart: Offset,
    farEnd: Offset,
    color: Color,
) {
    path.reset()
    path.moveTo(origin.x, origin.y)
    path.lineTo(farStart.x, farStart.y)
    path.lineTo(farEnd.x, farEnd.y)
    path.close()

    val midEnd = Offset((farStart.x + farEnd.x) * 0.5f, (farStart.y + farEnd.y) * 0.5f)
    drawPath(
        path = path,
        brush = Brush.linearGradient(
            0.00f to color,
            0.55f to color.copy(alpha = color.alpha * 0.35f),
            1.00f to Color.Transparent,
            start = origin,
            end = midEnd,
        ),
        blendMode = BlendMode.Screen,
    )
}

private fun DrawScope.drawSunMotes(
    motes: List<SunMote>,
    timeSec: Float,
    strength: Float,
) {
    val w = size.width
    val h = size.height
    for (i in motes.indices) {
        val m = motes[i]
        val x = (((m.xFraction + m.vxPerSec * timeSec) % 1f) + 1f) % 1f * w
        val y = (((m.yFraction + m.vyPerSec * timeSec) % 1f) + 1f) % 1f * h
        val pulse = 0.6f + 0.4f * sin(timeSec * 1.1f + m.phaseRad)
        val alpha = (m.alpha * pulse * strength).coerceIn(0f, 0.42f)
        if (alpha <= 0.01f) continue
        val radius = m.radiusFraction * size.minDimension
        val center = Offset(x, y)
        drawCircle(
            brush = Brush.radialGradient(
                0.00f to Color(0xFFFFF4C8).copy(alpha = alpha),
                1.00f to Color.Transparent,
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
            blendMode = BlendMode.Screen,
        )
    }
}

private fun DomainWeatherCondition.toCoreWeatherCondition(): WeatherCondition = when (this) {
    DomainWeatherCondition.CLEAR -> WeatherCondition.CLEAR
    DomainWeatherCondition.PARTLY_CLOUDY -> WeatherCondition.PARTLY_CLOUDY
    DomainWeatherCondition.OVERCAST -> WeatherCondition.CLOUDY
    DomainWeatherCondition.FOG -> WeatherCondition.FOG
    DomainWeatherCondition.LIGHT_RAIN,
    DomainWeatherCondition.HEAVY_RAIN,
    DomainWeatherCondition.SHOWERS,
    -> WeatherCondition.RAIN
    DomainWeatherCondition.SNOW -> WeatherCondition.SNOW
    DomainWeatherCondition.THUNDERSTORM,
    DomainWeatherCondition.THUNDERSTORM_HAIL,
    -> WeatherCondition.STORM
}

private fun buildSunMotes(): List<SunMote> {
    val rng = Random(3181)
    return List(32) {
        SunMote(
            xFraction = rng.nextFloat(),
            yFraction = rng.nextFloat(),
            radiusFraction = 0.003f + rng.nextFloat() * 0.0055f,
            vxPerSec = -0.006f + rng.nextFloat() * 0.012f,
            vyPerSec = -0.004f + rng.nextFloat() * 0.008f,
            phaseRad = rng.nextFloat() * (2f * PI.toFloat()),
            alpha = 0.16f + rng.nextFloat() * 0.24f,
        )
    }
}
