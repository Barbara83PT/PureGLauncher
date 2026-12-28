package io.pureg.launcher.feature.wallpaper.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.core.wallpaper.WeatherCondition as CoreWeatherCondition
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.LocalAstronomyCalculator
import io.pureg.launcher.feature.wallpaper.domain.LocalAstronomySnapshot
import io.pureg.launcher.feature.wallpaper.domain.MoonPhaseCalculator
import io.pureg.launcher.feature.wallpaper.domain.ResolvedWallpaperScene
import io.pureg.launcher.feature.wallpaper.domain.SkyMotionMode
import io.pureg.launcher.feature.wallpaper.domain.WallpaperStateResolver
import io.pureg.launcher.feature.wallpaper.domain.WeatherCondition as DomainWeatherCondition
import io.pureg.launcher.feature.weather.WeatherState
import io.pureg.launcher.ui.glass.rememberAntiBandingNoiseBrush
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan
import kotlin.random.Random

/**
 * Política pura de retenção de bitmaps de wallpaper segundo o ciclo de vida da Activity:
 * em `ON_STOP` (ex.: Netflix/YouTube em primeiro plano) liberta as referências de `ImageBitmap`
 * para devolver 25–60 MB ao GC em boxes `<= 2 GB RAM`; em `ON_START` reativa o carregamento.
 */
internal object WallpaperLifecycleAssetPolicy {
    fun shouldHoldAssetsForEvent(event: Lifecycle.Event): Boolean? = when (event) {
        Lifecycle.Event.ON_START -> true
        Lifecycle.Event.ON_STOP -> false
        else -> null
    }

    fun isInitiallyActive(state: Lifecycle.State): Boolean =
        state.isAtLeast(Lifecycle.State.STARTED)
}

/** Limite de 30 FPS para animações meteorológicas no perfil Animado Fluido (UI mantém 60 FPS). */
internal const val MINIMAL_SKY_ANIMATED_FRAME_NANOS = 33_333_333L
private const val SKY_TRANSITION_DURATION_MS = 2_500
private const val SKY_PREVIEW_TRANSITION_DURATION_MS = 450
private val SkyTransitionEasing = CubicBezierEasing(0.25f, 0.10f, 0.25f, 1.00f)

/** Limites de crepúsculo limpo: Lua apenas <= -7.5°, Sol apenas >= -1.5° (crepúsculo sem astros). */
internal const val MOON_MAX_VISIBLE_SOLAR_ELEVATION_DEG = -7.5f
internal const val MOON_FULL_NIGHT_SOLAR_ELEVATION_DEG = -13.0f
internal const val SUN_MIN_VISIBLE_SOLAR_ELEVATION_DEG = -1.5f
internal const val SUN_FULL_VISIBLE_SOLAR_ELEVATION_DEG = 1.5f

internal const val MOON_SPRITE_SIZE_FRACTION_OF_MIN_DIM = 0.126f
internal const val MOON_SPRITE_MIN_SIZE_PX = 64f
internal const val MOON_SPRITE_MAX_SIZE_PX = 148f
internal const val TOP_READABILITY_SCRIM_HEIGHT_FRACTION = 0.34f
internal const val RAIN_NATURAL_SKEW_DEG = -4f
internal const val SNOW_NATURAL_SKEW_DEG = 0f

internal data class MoonOrientationSpec(
    val flipHorizontal: Boolean,
    val effectiveHaloXFraction: Float,
    val effectiveRotationDeg: Float,
)

internal fun resolveMoonOrientationSpec(
    isSouthernHemisphere: Boolean,
    haloXFraction: Float,
    rotationDeg: Float,
): MoonOrientationSpec = if (isSouthernHemisphere) {
    MoonOrientationSpec(
        flipHorizontal = true,
        effectiveHaloXFraction = (1f - haloXFraction).coerceIn(0f, 1f),
        effectiveRotationDeg = -rotationDeg,
    )
} else {
    MoonOrientationSpec(
        flipHorizontal = false,
        effectiveHaloXFraction = haloXFraction.coerceIn(0f, 1f),
        effectiveRotationDeg = rotationDeg,
    )
}

internal fun resolveMoonBreakthroughAlpha(
    solarElevationDeg: Float,
    condition: DomainWeatherCondition,
    moonPhaseIndex: Int,
    moonIllumination: Float,
): Float {
    // Lua Cheia (4) ou Gibosa (3, 5) em noites parcialmente nubladas ou encobertas
    if (moonPhaseIndex !in 3..5 || moonIllumination < 0.55f) return 0f
    val condFactor = when (condition) {
        DomainWeatherCondition.PARTLY_CLOUDY -> 0.30f
        DomainWeatherCondition.CLOUDY -> 0.24f
        else -> 0f
    }
    if (condFactor <= 0f) return 0f
    val nightVis = resolveMoonNightVisibility(solarElevationDeg)
    if (nightVis <= 0.005f) return 0f
    return (nightVis * condFactor * (0.45f + 0.55f * moonIllumination.coerceIn(0f, 1f))).coerceIn(0f, 0.34f)
}

internal data class MinimalSkyAssetRequest(
    val tier: SkyDecodeTier,
    val primarySky: SkyPhaseAsset,
    val secondarySky: SkyPhaseAsset?,
    val needSunDay: Boolean,
    val needSunGolden: Boolean,
    val moonPhase: MoonPhaseSprite?,
    val needUpperClouds: Boolean,
    val needStormCanopy: Boolean,
    val needLowMist: Boolean,
    val needLightning: Boolean,
    val needRainCurtains: Boolean,
    val needWinterSnow: Boolean,
) {
    val hasAdditionalAssets: Boolean
        get() = secondarySky != null ||
            needSunDay ||
            needSunGolden ||
            moonPhase != null ||
            needUpperClouds ||
            needStormCanopy ||
            needLowMist ||
            needLightning ||
            needRainCurtains ||
            needWinterSnow
}

internal fun shouldStartSkyTransition(
    targetChanged: Boolean,
    assetsReady: Boolean,
): Boolean = targetChanged && assetsReady

internal data class SkyMotionProfile(
    val isAnimated: Boolean,
    val decodeTier: SkyDecodeTier,
    val frameIntervalNanos: Long,
)

internal data class SkyPhaseBlend(
    val primary: SkyPhaseAsset,
    val secondary: SkyPhaseAsset,
    val blendFactor: Float,
)

/**
 * Transformação suave Ken Burns / deriva lateral sobre placa fotográfica 16:9 sem expor bordas.
 */
internal data class SinglePlateCloudTransform(
    val scale: Float,
    val offsetXFraction: Float,
    val offsetYFraction: Float,
)

/**
 * Estado ótico e posicional do Sol (`sprite_01_sun_day` + `sprite_02_sun_golden` + camadas óticas
 * `sunCore`, `sunCorona`, `sunHalo`, `sunBreakthrough` e brilhos laterais de horizonte).
 */
internal data class SolarWindowSpec(
    val isVisible: Boolean,
    val xNorm: Float,
    val yNorm: Float,
    val elevationNorm: Float,
    val edgeFade: Float,
    val dayWeight: Float,
    val goldenWeight: Float,
    val discVisibility: Float,
    val haloVisibility: Float,
    val breakthroughAlpha: Float,
    val breakthroughScale: Float,
    val dawnHorizonGlowAlpha: Float,
    val sunsetHorizonGlowAlpha: Float,
)

/**
 * Camadas meteorológicas fotográficas ativas para o estado atual (100% atmosféricas, sem vidro
 * e sem simulação de vento).
 * - Animado (> 2 GB): 2 camadas *parallax* (`far` + `near`) na chuva/neve + relâmpago animado;
 * - Estático (<= 2 GB): 1 camada estática limpa e equilibrada (`far` > 0, `near` = 0) na chuva,
 *   trovoada e neve + relâmpago distante subtil estático na trovoada, com zero loops contínuos.
 */
internal data class WeatherPhotoOverlaySpec(
    val upperCloudsAlpha: Float,
    val overcastCanopyAlpha: Float,
    val stormCanopyAlpha: Float,
    val lowMistAlpha: Float,
    val rainFarAlpha: Float,
    val rainNearAlpha: Float,
    val snowFarAlpha: Float,
    val snowNearAlpha: Float,
    val staticLightningBoltAlpha: Float,
    val staticLightningAmbientAlpha: Float,
    val weatherTintColor: Color,
    val weatherTintAlpha: Float,
)

internal data class SkyPalette(
    val stop0: Color,
    val stop1: Color,
    val stop2: Color,
    val stop3: Color,
    val stop4: Color,
    val horizonGlow: Color,
    val horizonGlowAlpha: Float,
    val cloudLitColor: Color,
    val cloudShadeColor: Color,
    val cloudRimColor: Color = cloudLitColor,
    val cloudRimStrength: Float = 0.28f,
    val lowerMistColor: Color = horizonGlow,
    val lowerMistAlpha: Float = 0f,
)

internal data class SkyStar(
    val xFraction: Float,
    val yFraction: Float,
    val radiusDp: Float,
    val baseAlpha: Float,
    val twinkleSpeed: Float,
    val twinklePhase: Float,
    val color: Color,
    val hasSoftHalo: Boolean,
)

private data class SkyRenderState(
    val palette: SkyPalette,
    val solarElevationDeg: Float,
    val isSolarAfternoon: Boolean,
    val sunArcProgress: Float,
    val solarSpec: SolarWindowSpec,
    val moonX: Float,
    val moonY: Float,
    val moonRotationDeg: Float,
    val moonWarmth: Float,
    val moonAlpha: Float,
    val moonPhaseFraction: Float,
    val moonPhaseIndex: Int,
    val moonIllumination: Float,
    val moonBreakthroughAlpha: Float,
    val isSouthernHemisphere: Boolean,
    val starVisibility: Float,
    val overlays: WeatherPhotoOverlaySpec,
    val condition: DomainWeatherCondition,
    val horizonGlowX: Float,
)

/**
 * Resolve o perfil efetivo de movimento e memória do motor fotográfico:
 * - `AUTO`: `<= 2 GB RAM` ou `isLowRamDevice` -> Estático Otimizado (downscale 720p em memória,
 *   zero loops contínuos, sem precipitação congelada); `> 2 GB RAM` -> Animado Fluido (1080p nativo,
 *   30 FPS).
 */
internal fun resolveEffectiveSkyMotionProfile(
    skyMotionMode: SkyMotionMode,
    totalRamBytes: Long,
    isSystemLowRam: Boolean,
): SkyMotionProfile {
    val isAnimated = skyMotionMode.resolveEffectiveAnimated(
        totalRamBytes = totalRamBytes,
        isSystemLowRam = isSystemLowRam,
    )
    return if (isAnimated) {
        SkyMotionProfile(
            isAnimated = true,
            decodeTier = SkyDecodeTier.ANIMATED_1080P,
            frameIntervalNanos = MINIMAL_SKY_ANIMATED_FRAME_NANOS,
        )
    } else {
        SkyMotionProfile(
            isAnimated = false,
            decodeTier = SkyDecodeTier.STATIC_720P_RGB565,
            frameIntervalNanos = 0L,
        )
    }
}

/**
 * Mapeia continuamente a elevação solar e `isSolarAfternoon` para o par de chapas base
 * entre as **10 fases** (`Noite -> Alvorada -> Amanhecer -> Manhã Cedo -> Manhã -> Dia/Meio-dia ->
 * Tarde -> Fim de Tarde -> Pôr do Sol -> Crepúsculo -> Noite`) com *crossfade smoothstep*.
 */
internal fun resolveSkyPhaseBlend(
    solarElevationDeg: Float,
    isSolarAfternoon: Boolean,
): SkyPhaseBlend {
    if (!isSolarAfternoon) {
        return when {
            solarElevationDeg <= -14f -> SkyPhaseBlend(SkyPhaseAsset.NIGHT, SkyPhaseAsset.NIGHT, 0f)
            solarElevationDeg <= -6f -> SkyPhaseBlend(
                primary = SkyPhaseAsset.NIGHT,
                secondary = SkyPhaseAsset.ALVORADA,
                blendFactor = smoothstep(-14f, -6f, solarElevationDeg),
            )
            solarElevationDeg <= 3f -> SkyPhaseBlend(
                primary = SkyPhaseAsset.ALVORADA,
                secondary = SkyPhaseAsset.DAWN,
                blendFactor = smoothstep(-6f, 3f, solarElevationDeg),
            )
            solarElevationDeg <= 14f -> SkyPhaseBlend(
                primary = SkyPhaseAsset.DAWN,
                secondary = SkyPhaseAsset.EARLY_MORNING,
                blendFactor = smoothstep(3f, 14f, solarElevationDeg),
            )
            solarElevationDeg <= 28f -> SkyPhaseBlend(
                primary = SkyPhaseAsset.EARLY_MORNING,
                secondary = SkyPhaseAsset.MORNING,
                blendFactor = smoothstep(14f, 28f, solarElevationDeg),
            )
            solarElevationDeg <= 42f -> SkyPhaseBlend(
                primary = SkyPhaseAsset.MORNING,
                secondary = SkyPhaseAsset.MIDDAY,
                blendFactor = smoothstep(28f, 42f, solarElevationDeg),
            )
            else -> SkyPhaseBlend(SkyPhaseAsset.MIDDAY, SkyPhaseAsset.MIDDAY, 0f)
        }
    } else {
        return when {
            solarElevationDeg >= 42f -> SkyPhaseBlend(SkyPhaseAsset.MIDDAY, SkyPhaseAsset.MIDDAY, 0f)
            solarElevationDeg >= 26f -> SkyPhaseBlend(
                primary = SkyPhaseAsset.MIDDAY,
                secondary = SkyPhaseAsset.AFTERNOON,
                blendFactor = smoothstep(42f, 26f, solarElevationDeg),
            )
            solarElevationDeg >= 12f -> SkyPhaseBlend(
                primary = SkyPhaseAsset.AFTERNOON,
                secondary = SkyPhaseAsset.LATE_AFTERNOON,
                blendFactor = smoothstep(26f, 12f, solarElevationDeg),
            )
            solarElevationDeg >= 1f -> SkyPhaseBlend(
                primary = SkyPhaseAsset.LATE_AFTERNOON,
                secondary = SkyPhaseAsset.SUNSET,
                blendFactor = smoothstep(12f, 1f, solarElevationDeg),
            )
            solarElevationDeg >= -7f -> SkyPhaseBlend(
                primary = SkyPhaseAsset.SUNSET,
                secondary = SkyPhaseAsset.CREPUSCULO,
                blendFactor = smoothstep(1f, -7f, solarElevationDeg),
            )
            solarElevationDeg >= -15f -> SkyPhaseBlend(
                primary = SkyPhaseAsset.CREPUSCULO,
                secondary = SkyPhaseAsset.NIGHT,
                blendFactor = smoothstep(-7f, -15f, solarElevationDeg),
            )
            else -> SkyPhaseBlend(SkyPhaseAsset.NIGHT, SkyPhaseAsset.NIGHT, 0f)
        }
    }
}

/**
 * Calcula a trajetória solar, mistura `Day`/`Golden`, camadas óticas (`sunCore`, `sunCorona`,
 * `sunHalo`), luz difusa `sunBreakthrough` por cima das nuvens/neblina e brilhos de horizonte.
 * Respeita o crepúsculo limpo (`-7.5°..-1.5°`) sem Sol nem Lua.
 */
internal fun resolveSolarWindowSpec(
    solarElevationDeg: Float,
    isSolarAfternoon: Boolean,
    sunArcProgress: Float,
    condition: DomainWeatherCondition,
): SolarWindowSpec {
    val weatherDim = when (condition) {
        DomainWeatherCondition.CLEAR -> 1.00f
        DomainWeatherCondition.PARTLY_CLOUDY -> 0.90f
        DomainWeatherCondition.FOG -> 0.28f
        DomainWeatherCondition.CLOUDY -> 0.22f
        DomainWeatherCondition.SNOW -> 0.20f
        DomainWeatherCondition.RAIN -> 0.12f
        DomainWeatherCondition.STORM_DRY,
        DomainWeatherCondition.STORM_WET,
        -> 0.04f
    }

    // Brilhos laterais suaves no horizonte (amanhecer à esquerda, pôr do sol à direita)
    val dawnBell = if (!isSolarAfternoon) {
        (1f - (abs(solarElevationDeg - 1.5f) / 10.5f)).coerceIn(0f, 1f)
    } else {
        0f
    }
    val sunsetBell = if (isSolarAfternoon) {
        (1f - (abs(solarElevationDeg - 1.5f) / 10.5f)).coerceIn(0f, 1f)
    } else {
        0f
    }
    val dawnGlow = (dawnBell * 0.55f * weatherDim).coerceIn(0f, 0.55f)
    val sunsetGlow = (sunsetBell * 0.55f * weatherDim).coerceIn(0f, 0.55f)

    if (solarElevationDeg < SUN_MIN_VISIBLE_SOLAR_ELEVATION_DEG) {
        return SolarWindowSpec(
            isVisible = false,
            xNorm = if (!isSolarAfternoon) 0.04f else 0.96f,
            yNorm = 0.90f,
            elevationNorm = 0f,
            edgeFade = 0f,
            dayWeight = 0f,
            goldenWeight = 1f,
            discVisibility = 0f,
            haloVisibility = 0f,
            breakthroughAlpha = 0f,
            breakthroughScale = 1f,
            dawnHorizonGlowAlpha = dawnGlow,
            sunsetHorizonGlowAlpha = sunsetGlow,
        )
    }

    val dayProgress = if (sunArcProgress.isFinite()) {
        sunArcProgress.coerceIn(0f, 1f)
    } else {
        val elevFrac = ((solarElevationDeg - SUN_MIN_VISIBLE_SOLAR_ELEVATION_DEG) / 55f).coerceIn(0f, 1f)
        if (!isSolarAfternoon) elevFrac * 0.5f else 1f - elevFrac * 0.5f
    }

    val xNorm = (0.04f + dayProgress * 0.92f).coerceIn(0.02f, 0.98f)
    val elevationNorm = sin(dayProgress * PI).toFloat().coerceIn(0f, 1f)
    val yNorm = (0.88f - elevationNorm.pow(0.85f) * 0.70f).coerceIn(0.16f, 0.90f)

    val elevFade = smoothstep(SUN_MIN_VISIBLE_SOLAR_ELEVATION_DEG, SUN_FULL_VISIBLE_SOLAR_ELEVATION_DEG, solarElevationDeg)
    val arcRaw = (elevationNorm * 14f).coerceIn(0f, 1f)
    val arcFade = arcRaw * arcRaw * (3f - 2f * arcRaw)
    val edgeFade = (elevFade * arcFade).coerceIn(0f, 1f)

    // Sol Dourado junto ao horizonte, arrefecendo suavemente para o Sol de Dia ao meio-dia
    val goldenWeight = (1f - smoothstep(6f, 26f, solarElevationDeg)).coerceIn(0f, 1f)
    val dayWeight = 1f - goldenWeight

    val discVis = when (condition) {
        DomainWeatherCondition.CLEAR -> 1.00f
        DomainWeatherCondition.PARTLY_CLOUDY -> 0.94f
        DomainWeatherCondition.FOG -> 0.46f
        else -> 0.0f
    }
    val haloVis = when (condition) {
        DomainWeatherCondition.CLEAR -> 1.00f
        DomainWeatherCondition.PARTLY_CLOUDY -> 0.95f
        DomainWeatherCondition.FOG -> 0.65f
        DomainWeatherCondition.CLOUDY -> 0.30f
        DomainWeatherCondition.SNOW -> 0.25f
        DomainWeatherCondition.RAIN -> 0.14f
        DomainWeatherCondition.STORM_DRY,
        DomainWeatherCondition.STORM_WET,
        -> 0.0f
    }

    val (breakBase, breakScale) = when (condition) {
        DomainWeatherCondition.PARTLY_CLOUDY -> 0.26f to 0.72f
        DomainWeatherCondition.FOG -> 0.54f to 0.96f
        DomainWeatherCondition.CLOUDY -> 0.38f to 1.12f
        DomainWeatherCondition.SNOW -> 0.35f to 1.08f
        DomainWeatherCondition.RAIN -> 0.19f to 1.02f
        else -> 0f to 1f
    }

    return SolarWindowSpec(
        isVisible = edgeFade > 0.005f,
        xNorm = xNorm,
        yNorm = yNorm,
        elevationNorm = elevationNorm,
        edgeFade = edgeFade,
        dayWeight = dayWeight,
        goldenWeight = goldenWeight,
        discVisibility = discVis,
        haloVisibility = haloVis,
        breakthroughAlpha = (breakBase * edgeFade).coerceIn(0f, 0.60f),
        breakthroughScale = breakScale,
        dawnHorizonGlowAlpha = dawnGlow,
        sunsetHorizonGlowAlpha = sunsetGlow,
    )
}

/**
 * Resolve o conjunto de overlays meteorológicos fotográficos (100% atmosféricos, sem vidro e sem
 * simulação de vento).
 * - Animado (`isAnimated == true`): 2 camadas *parallax* na chuva/neve + relâmpagos de 4 impulsos;
 * - Estático (`isAnimated == false`): 1 camada estática limpa e bem doseada em Chuva, Trovoada
 *   (`pack_rain_curtains` + `pack_08_forked_lightning` distante subtil) e Neve (`pack_winter_snow_sky`
 *   espaçada + atmosfera fria/prateada), com zero loops contínuos.
 */
internal fun resolveWeatherPhotoOverlays(
    condition: DomainWeatherCondition,
    cloudCoverPercent: Int,
    solarElevationDeg: Float,
    moonIllumination: Float,
    isAnimated: Boolean,
): WeatherPhotoOverlaySpec {
    val isDaytime = solarElevationDeg >= -4.5f
    val cover = cloudCoverPercent.coerceIn(0, 100) / 100f
    val nightPartlyCloud = (0.34f + moonIllumination.coerceIn(0f, 1f) * 0.28f).coerceIn(0.34f, 0.62f)

    val upperCloudsAlpha = when (condition) {
        DomainWeatherCondition.CLEAR -> if (cloudCoverPercent >= 25) ((cover - 0.25f) * 0.36f).coerceIn(0f, 0.22f) else 0f
        DomainWeatherCondition.PARTLY_CLOUDY -> if (isDaytime) (0.74f + cover * 0.18f).coerceIn(0.74f, 0.92f) else nightPartlyCloud
        DomainWeatherCondition.CLOUDY -> if (isDaytime) 0.58f else 0.28f
        DomainWeatherCondition.RAIN -> if (isDaytime) 0.34f else 0.18f
        DomainWeatherCondition.SNOW -> if (isDaytime) 0.40f else 0.20f
        else -> 0f
    }

    val overcastCanopyAlpha = when (condition) {
        DomainWeatherCondition.CLOUDY -> 0.48f
        DomainWeatherCondition.RAIN -> if (isAnimated) 0.52f else 0.62f
        DomainWeatherCondition.SNOW -> if (isAnimated) 0.34f else 0.44f
        else -> 0f
    }

    val stormCanopyAlpha = when (condition) {
        DomainWeatherCondition.STORM_DRY,
        DomainWeatherCondition.STORM_WET,
        -> if (isAnimated) 0.74f else 0.78f
        else -> 0f
    }

    val lowMistAlpha = when (condition) {
        DomainWeatherCondition.FOG -> 0.88f
        DomainWeatherCondition.CLOUDY -> 0.16f
        DomainWeatherCondition.RAIN -> if (isAnimated) 0.20f else 0.28f
        DomainWeatherCondition.STORM_DRY,
        DomainWeatherCondition.STORM_WET,
        -> if (isAnimated) 0.16f else 0.24f
        DomainWeatherCondition.SNOW -> if (isAnimated) 0.24f else 0.32f
        else -> 0f
    }

    val rainFarAlpha = when (condition) {
        DomainWeatherCondition.RAIN -> if (isAnimated) 0.58f else 0.44f
        DomainWeatherCondition.STORM_WET -> if (isAnimated) 0.68f else 0.48f
        else -> 0f
    }
    val rainNearAlpha = if (isAnimated) {
        when (condition) {
            DomainWeatherCondition.RAIN -> 0.74f
            DomainWeatherCondition.STORM_WET -> 0.84f
            else -> 0f
        }
    } else {
        0f
    }
    val snowFarAlpha = if (condition == DomainWeatherCondition.SNOW) {
        if (isAnimated) 0.76f else 0.50f
    } else {
        0f
    }
    val snowNearAlpha = if (isAnimated && condition == DomainWeatherCondition.SNOW) 0.88f else 0f

    val staticLightningBoltAlpha = if (!isAnimated && condition.isStorm) {
        if (condition == DomainWeatherCondition.STORM_DRY) 0.46f else 0.42f
    } else {
        0f
    }
    val staticLightningAmbientAlpha = if (!isAnimated && condition.isStorm) 0.28f else 0f

    val (tintColor, tintAlpha) = when (condition) {
        DomainWeatherCondition.CLOUDY -> {
            if (isDaytime) Color(0xFF475569) to 0.34f else Color(0xFF0A0F1C) to 0.44f
        }
        DomainWeatherCondition.RAIN -> {
            val boost = if (isAnimated) 0f else 0.04f
            if (isDaytime) Color(0xFF0F172A) to (0.34f + boost) else Color(0xFF060B1C) to (0.48f + boost)
        }
        DomainWeatherCondition.STORM_DRY,
        DomainWeatherCondition.STORM_WET,
        -> {
            if (isDaytime) Color(0xFF080C1A) to 0.54f else Color(0xFF040712) to 0.68f
        }
        DomainWeatherCondition.SNOW -> {
            if (isDaytime) Color(0xFF94A3B8) to 0.26f else Color(0xFF0F172A) to 0.34f
        }
        DomainWeatherCondition.FOG -> {
            if (isDaytime) Color(0xFFCBD5E1) to 0.36f else Color(0xFF1E293B) to 0.44f
        }
        else -> Color.Transparent to 0f
    }

    return WeatherPhotoOverlaySpec(
        upperCloudsAlpha = upperCloudsAlpha,
        overcastCanopyAlpha = overcastCanopyAlpha,
        stormCanopyAlpha = stormCanopyAlpha,
        lowMistAlpha = lowMistAlpha,
        rainFarAlpha = rainFarAlpha,
        rainNearAlpha = rainNearAlpha,
        snowFarAlpha = snowFarAlpha,
        snowNearAlpha = snowNearAlpha,
        staticLightningBoltAlpha = staticLightningBoltAlpha,
        staticLightningAmbientAlpha = staticLightningAmbientAlpha,
        weatherTintColor = tintColor,
        weatherTintAlpha = tintAlpha,
    )
}

internal fun resolveMoonSpriteSizePx(minDimensionPx: Float): Float =
    (minDimensionPx * MOON_SPRITE_SIZE_FRACTION_OF_MIN_DIM)
        .coerceIn(MOON_SPRITE_MIN_SIZE_PX, MOON_SPRITE_MAX_SIZE_PX)

internal fun resolveMoonOcclusionRadiusPx(spriteSizePx: Float): Float =
    spriteSizePx * (MoonPhaseSprite.NORMALIZED_DISC_RADIUS_FRACTION * 0.985f)

internal fun resolveMoonNightVisibility(solarElevationDeg: Float): Float {
    if (solarElevationDeg >= MOON_MAX_VISIBLE_SOLAR_ELEVATION_DEG) return 0f
    return smoothstep(
        MOON_MAX_VISIBLE_SOLAR_ELEVATION_DEG,
        MOON_FULL_NIGHT_SOLAR_ELEVATION_DEG,
        solarElevationDeg,
    )
}

internal fun resolveMoonAlpha(
    solarElevationDeg: Float,
    condition: DomainWeatherCondition,
    moonPhaseIndex: Int,
): Float {
    if (moonPhaseIndex <= 0) return 0f
    val weatherScale = when (condition) {
        DomainWeatherCondition.CLEAR -> 0.98f
        DomainWeatherCondition.PARTLY_CLOUDY -> 0.74f
        else -> 0f
    }
    if (weatherScale <= 0f) return 0f
    return (resolveMoonNightVisibility(solarElevationDeg) * weatherScale).coerceIn(0f, 1f)
}

/**
 * Calcula a deriva suave sobre placa única de nuvens 16:9 no modo Animado (sem expor bordas);
 * no modo Estático devolve escala `1f` centrada.
 */
internal fun resolveSinglePlateCloudTransform(
    isStormCanopy: Boolean,
    timeSec: Float,
    isAnimated: Boolean,
): SinglePlateCloudTransform {
    if (!isAnimated) {
        return SinglePlateCloudTransform(
            scale = 1f,
            offsetXFraction = 0f,
            offsetYFraction = 0f,
        )
    }
    val baseSpeedX = if (isStormCanopy) 0.056f else 0.044f
    val baseSpeedY = if (isStormCanopy) 0.030f else 0.024f
    val scale = 1.12f + 0.010f * sin(timeSec * 0.020f)
    val offsetX = sin(timeSec * baseSpeedX) * 0.042f
    val offsetY = sin(timeSec * baseSpeedY + 1.1f) * 0.014f
    return SinglePlateCloudTransform(
        scale = scale,
        offsetXFraction = offsetX,
        offsetYFraction = offsetY,
    )
}

internal fun resolveTopReadabilityScrimAlpha(
    solarElevationDeg: Float,
    condition: DomainWeatherCondition,
): Float {
    val isNight = solarElevationDeg < -4f
    if (isNight) return 0.14f
    val isDarkWeather = condition == DomainWeatherCondition.STORM_DRY ||
        condition == DomainWeatherCondition.STORM_WET ||
        condition == DomainWeatherCondition.RAIN
    if (isDarkWeather) return 0.22f
    val brightDayBlend = smoothstep(-2f, 10f, solarElevationDeg)
    val base = lerpFloat(0.24f, 0.36f, brightDayBlend)
    val highSunBoost = smoothstep(30f, 52f, solarElevationDeg) * 0.08f
    val brightWeatherBoost = when (condition) {
        DomainWeatherCondition.SNOW -> 0.09f
        DomainWeatherCondition.FOG -> 0.10f
        else -> 0f
    }
    return (base + highSunBoost + brightWeatherBoost).coerceIn(0.14f, 0.52f)
}

internal fun samplePaletteColorAtY(palette: SkyPalette, yFraction: Float): Color {
    val y = yFraction.coerceIn(0f, 1f)
    return when {
        y <= 0.24f -> lerp(palette.stop0, palette.stop1, y / 0.24f)
        y <= 0.52f -> lerp(palette.stop1, palette.stop2, (y - 0.24f) / 0.28f)
        y <= 0.78f -> lerp(palette.stop2, palette.stop3, (y - 0.52f) / 0.26f)
        else -> lerp(palette.stop3, palette.stop4, (y - 0.78f) / 0.22f)
    }
}

/**
 * **Modo A — Janela Meteorológica (Céu Dinâmico 10 Fases)** 100% atmosférico à distância
 * (sem gotas de chuva no vidro nem geada):
 * - 10 chapas fotográficas Full HD (`sky_01_noite` a `sky_06b_crepusculo`) com crossfade smoothstep;
 * - Sol (`sprite_01_sun_day` + `sprite_02_sun_golden` + camadas óticas `sunCore`, `sunCorona`,
 *   `sunHalo`, `sunBreakthrough` e brilhos de horizonte) + 7 fases lunares reais normalizadas;
 * - Overlays fotográficos RGBA (`pack_06_upper_clouds`, `pack_07_storm_canopy`, `pack_05_low_mist`,
 *   `pack_08_forked_lightning`, `pack_rain_curtains` e `pack_winter_snow_sky`);
 * - Perfis de RAM: `> 2 GB` Animado Fluido (1080p nativo `ARGB_8888`, 30 FPS, tiling parallax 2
 *   camadas com vento e sequência de 4 impulsos de relâmpago) vs. `<= 2 GB` Estático Otimizado
 *   (downscale 720p em memória, zero loops contínuos, sem chuva/neve congelada).
 */
@Composable
fun MinimalSkyWallpaperLayer(
    weatherState: WeatherState,
    dayPeriod: DayPeriod,
    scene: ResolvedWallpaperScene? = null,
    skyMotionMode: SkyMotionMode = SkyMotionMode.AUTO,
    extraScrimAlpha: Float = 0f,
    extraScrimAlphaProvider: (() -> Float)? = null,
    showReadabilityScrim: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val memoryProfile = LocalPerformanceProfile.current
    val scheme = LocalPureGVisualScheme.current
    val noiseBrush = rememberAntiBandingNoiseBrush()
    val lifecycleOwner = LocalLifecycleOwner.current

    val motionProfile = remember(
        skyMotionMode,
        memoryProfile.totalRamBytes,
        memoryProfile.isSystemLowRamDevice,
    ) {
        resolveEffectiveSkyMotionProfile(
            skyMotionMode = skyMotionMode,
            totalRamBytes = memoryProfile.totalRamBytes,
            isSystemLowRam = memoryProfile.isSystemLowRamDevice,
        )
    }
    val isAnimated = motionProfile.isAnimated

    var fallbackBucketMillis by remember {
        mutableLongStateOf(LocalAstronomyCalculator.quantizeToTenMinuteBucket(System.currentTimeMillis()))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                fallbackBucketMillis = LocalAstronomyCalculator.quantizeToTenMinuteBucket(
                    System.currentTimeMillis(),
                )
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(scene == null, lifecycleOwner) {
        if (scene != null) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val nowMs = System.currentTimeMillis()
                fallbackBucketMillis = LocalAstronomyCalculator.quantizeToTenMinuteBucket(nowMs)
                val nextBucketDelay = (
                    LocalAstronomyCalculator.TEN_MINUTE_BUCKET_MILLIS -
                        (nowMs % LocalAstronomyCalculator.TEN_MINUTE_BUCKET_MILLIS)
                    ).coerceIn(1_000L, LocalAstronomyCalculator.TEN_MINUTE_BUCKET_MILLIS)
                delay(nextBucketDelay)
            }
        }
    }

    val effectivePeriod = scene?.period ?: dayPeriod
    val effectiveCondition = scene?.condition ?: weatherState.condition.toDomainCondition()
    val effectiveCloudCover = (
        scene?.cloudCoverPercent
            ?: weatherState.cloudCoverPercent
            ?: defaultCloudCoverFor(effectiveCondition)
        ).coerceIn(0, 100)

    val astronomy = remember(
        scene?.solarElevationDeg,
        scene?.isSolarAfternoon,
        scene?.sunArcProgress,
        scene?.moonArcProgress,
        scene?.moonPhaseFraction,
        scene?.orbitBucketMillis,
        effectivePeriod,
        fallbackBucketMillis,
    ) {
        resolveEffectiveAstronomy(
            scene = scene,
            fallbackPeriod = effectivePeriod,
            fallbackBucketMillis = fallbackBucketMillis,
        )
    }

    val targetState = remember(
        astronomy,
        effectivePeriod,
        effectiveCondition,
        effectiveCloudCover,
        scene?.moonPhaseIndex,
        scene?.moonIlluminationFraction,
        scene?.isSouthernHemisphere,
        isAnimated,
    ) {
        buildSkyRenderState(
            astronomy = astronomy,
            period = effectivePeriod,
            condition = effectiveCondition,
            cloudCoverPercent = effectiveCloudCover,
            scene = scene,
            isAnimated = isAnimated,
        )
    }

    var fromState by remember { mutableStateOf(targetState) }
    var toState by remember { mutableStateOf(targetState) }
    val transitionProgress = remember { Animatable(1f) }
    val isPreviewMode = scene?.isPreviewMode == true

    val isStorm = scene?.isStormActive ?: effectiveCondition.isStorm
    val phaseBlendTarget = remember(targetState.solarElevationDeg, targetState.isSolarAfternoon) {
        resolveSkyPhaseBlend(
            solarElevationDeg = targetState.solarElevationDeg,
            isSolarAfternoon = targetState.isSolarAfternoon,
        )
    }
    val activeMoonSprite = remember(targetState.moonAlpha, targetState.moonPhaseIndex) {
        if (targetState.moonAlpha > 0.01f) {
            MoonPhaseSprite.fromPhaseIndex(targetState.moonPhaseIndex)
        } else {
            null
        }
    }
    val needSunDay = targetState.solarSpec.isVisible &&
        targetState.solarSpec.discVisibility > 0.01f &&
        targetState.solarSpec.dayWeight > 0.01f
    val needSunGolden = targetState.solarSpec.isVisible &&
        targetState.solarSpec.discVisibility > 0.01f &&
        targetState.solarSpec.goldenWeight > 0.01f
    val needUpperClouds = targetState.overlays.upperCloudsAlpha > 0.008f
    val needStormCanopy = targetState.overlays.overcastCanopyAlpha > 0.008f ||
        targetState.overlays.stormCanopyAlpha > 0.008f
    val needLowMist = targetState.overlays.lowMistAlpha > 0.008f
    val needLightning = isStorm
    val needRainCurtains = targetState.overlays.rainFarAlpha > 0.008f ||
        targetState.overlays.rainNearAlpha > 0.008f
    val needWinterSnow = targetState.overlays.snowFarAlpha > 0.008f ||
        targetState.overlays.snowNearAlpha > 0.008f

    val assetRequest = remember(
        motionProfile.decodeTier,
        phaseBlendTarget.primary,
        phaseBlendTarget.secondary,
        phaseBlendTarget.blendFactor > 0.005f,
        needSunDay,
        needSunGolden,
        activeMoonSprite,
        needUpperClouds,
        needStormCanopy,
        needLowMist,
        needLightning,
        needRainCurtains,
        needWinterSnow,
    ) {
        MinimalSkyAssetRequest(
            tier = motionProfile.decodeTier,
            primarySky = phaseBlendTarget.primary,
            secondarySky = if (phaseBlendTarget.blendFactor > 0.005f) phaseBlendTarget.secondary else null,
            needSunDay = needSunDay,
            needSunGolden = needSunGolden,
            moonPhase = activeMoonSprite,
            needUpperClouds = needUpperClouds,
            needStormCanopy = needStormCanopy,
            needLowMist = needLowMist,
            needLightning = needLightning,
            needRainCurtains = needRainCurtains,
            needWinterSnow = needWinterSnow,
        )
    }

    var activeBitmaps by remember {
        mutableStateOf(ActiveMinimalSkyBitmaps(tier = motionProfile.decodeTier))
    }
    var loadedBitmaps by remember {
        mutableStateOf(ActiveMinimalSkyBitmaps(tier = motionProfile.decodeTier))
    }
    var readyAssetRequest by remember { mutableStateOf<MinimalSkyAssetRequest?>(null) }
    var isForegroundStarted by remember(lifecycleOwner) {
        mutableStateOf(WallpaperLifecycleAssetPolicy.isInitiallyActive(lifecycleOwner.lifecycle.currentState))
    }

    DisposableEffect(lifecycleOwner, motionProfile.decodeTier) {
        val observer = LifecycleEventObserver { _, event ->
            when (WallpaperLifecycleAssetPolicy.shouldHoldAssetsForEvent(event)) {
                true -> isForegroundStarted = true
                false -> {
                    isForegroundStarted = false
                    val empty = ActiveMinimalSkyBitmaps(tier = motionProfile.decodeTier)
                    activeBitmaps = empty
                    loadedBitmaps = empty
                    readyAssetRequest = null
                }
                null -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(assetRequest, isForegroundStarted) {
        if (!isForegroundStarted) {
            val empty = ActiveMinimalSkyBitmaps(tier = assetRequest.tier)
            activeBitmaps = empty
            loadedBitmaps = empty
            readyAssetRequest = null
            return@LaunchedEffect
        }
        if (shouldPrioritizePrimarySkyColdStart(
                tier = assetRequest.tier,
                hasLoadedPrimarySky = activeBitmaps.primarySky != null,
                hasAdditionalAssetsToLoad = assetRequest.hasAdditionalAssets,
            )
        ) {
            val primaryOnly = MinimalSkyAssetCache.loadPrimarySkyOnly(
                context = context,
                tier = assetRequest.tier,
                primarySky = assetRequest.primarySky,
            )
            if (primaryOnly != null && activeBitmaps.primarySky == null) {
                activeBitmaps = activeBitmaps.copy(
                    primarySkyAsset = assetRequest.primarySky,
                    primarySky = primaryOnly,
                    tier = assetRequest.tier,
                )
            }
        }
        val fullSet = MinimalSkyAssetCache.loadActiveSet(
            context = context,
            tier = assetRequest.tier,
            primarySky = assetRequest.primarySky,
            secondarySky = assetRequest.secondarySky,
            needSunDay = assetRequest.needSunDay,
            needSunGolden = assetRequest.needSunGolden,
            moonPhase = assetRequest.moonPhase,
            needUpperClouds = assetRequest.needUpperClouds,
            needStormCanopy = assetRequest.needStormCanopy,
            needLowMist = assetRequest.needLowMist,
            needLightning = assetRequest.needLightning,
            needRainCurtains = assetRequest.needRainCurtains,
            needWinterSnow = assetRequest.needWinterSnow,
        )
        loadedBitmaps = fullSet
        activeBitmaps = if (targetState == toState || !isAnimated || activeBitmaps.primarySky == null) {
            fullSet
        } else {
            mergeBitmapsForTransition(previous = activeBitmaps, target = fullSet)
        }
        readyAssetRequest = assetRequest
    }

    LaunchedEffect(targetState, readyAssetRequest, isAnimated) {
        if (!shouldStartSkyTransition(
                targetChanged = targetState != toState,
                assetsReady = readyAssetRequest == assetRequest,
            )
        ) {
            return@LaunchedEffect
        }
        if (!isAnimated) {
            fromState = targetState
            toState = targetState
            activeBitmaps = loadedBitmaps
            transitionProgress.snapTo(1f)
            return@LaunchedEffect
        }
        val currentInterpolated = lerpSkyRenderState(fromState, toState, transitionProgress.value)
        fromState = currentInterpolated
        toState = targetState
        transitionProgress.snapTo(0f)
        try {
            transitionProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = if (isPreviewMode) SKY_PREVIEW_TRANSITION_DURATION_MS else SKY_TRANSITION_DURATION_MS,
                    easing = SkyTransitionEasing,
                ),
            )
        } finally {
            if (toState == targetState) {
                activeBitmaps = loadedBitmaps
            }
        }
    }

    val stars = remember(isAnimated) { buildSkyStars(ultraLight = !isAnimated) }
    val skewMatrix = remember { Matrix() }

    // Relógio contínuo 30 FPS apenas no perfil Animado quando existem elementos animados visíveis
    val hasMovingElements = needRainCurtains || needWinterSnow || needUpperClouds ||
        needStormCanopy || needLowMist || targetState.starVisibility > 0.01f
    val needsContinuousClock = isAnimated && hasMovingElements
    var elapsedSeconds by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(needsContinuousClock, lifecycleOwner) {
        if (!needsContinuousClock) {
            elapsedSeconds = 0f
            return@LaunchedEffect
        }
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastNanos = 0L
            var lastEmitNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastNanos == 0L) {
                        lastNanos = frameNanos
                        lastEmitNanos = frameNanos
                    } else if ((frameNanos - lastEmitNanos) >= MINIMAL_SKY_ANIMATED_FRAME_NANOS) {
                        val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                        elapsedSeconds = (elapsedSeconds + dt) % 14_400f
                        lastNanos = frameNanos
                        lastEmitNanos = frameNanos
                    }
                }
            }
        }
    }

    // Sequência realista de 4 impulsos de relâmpago (0ms -> 65ms -> 120ms -> 230ms) + flash ambiente
    val lightningBoltAlpha = remember { Animatable(0f) }
    val lightningAmbientAlpha = remember { Animatable(0f) }
    var lightningOffsetX by remember { mutableFloatStateOf(0f) }
    var lightningFlipX by remember { mutableStateOf(false) }

    LaunchedEffect(isStorm, isAnimated, lifecycleOwner) {
        if (!isStorm || !isAnimated) {
            lightningBoltAlpha.snapTo(0f)
            lightningAmbientAlpha.snapTo(0f)
            return@LaunchedEffect
        }
        val rng = Random(5107)
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val waitMs = rng.nextLong(5_000L, 14_000L)
                delay(waitMs)
                lightningOffsetX = (rng.nextFloat() * 0.34f) - 0.17f
                lightningFlipX = rng.nextBoolean()

                // Impulso 1 (0 ms): pico principal
                lightningBoltAlpha.snapTo(0.95f)
                lightningAmbientAlpha.snapTo(0.85f)
                delay(65L)
                // Impulso 2 (65 ms): queda rápida
                lightningBoltAlpha.snapTo(0.18f)
                lightningAmbientAlpha.snapTo(0.15f)
                delay(55L)
                // Impulso 3 (120 ms): segundo pico
                lightningBoltAlpha.snapTo(0.88f)
                lightningAmbientAlpha.snapTo(0.72f)
                delay(110L)
                // Impulso 4 (230 ms): extinção limpa
                lightningBoltAlpha.animateTo(0f, animationSpec = tween(durationMillis = 90))
                lightningAmbientAlpha.animateTo(0f, animationSpec = tween(durationMillis = 120))
            }
        }
    }

    val readabilityScrimColor = scheme.readabilityScrim
    val isGlassDay = scheme.profile.isGlass && scheme.isDay

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(targetState.palette.stop0),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val state = if (isAnimated) {
                lerpSkyRenderState(fromState, toState, transitionProgress.value)
            } else {
                targetState
            }
            val palette = state.palette
            val timeSec = if (isAnimated) elapsedSeconds else 0f
            val bitmaps = activeBitmaps
            val phaseBlend = resolveSkyPhaseBlend(
                solarElevationDeg = state.solarElevationDeg,
                isSolarAfternoon = state.isSolarAfternoon,
            )

            // 1. Céus Base (10 fases Full HD com crossfade coerente com os bitmaps carregados)
            val primarySky = bitmaps.primarySky
            if (primarySky != null) {
                drawFullBleedPlate(bitmap = primarySky, alpha = 1f)
                val secondarySky = bitmaps.secondarySky
                val blendMatchesLoaded = bitmaps.primarySkyAsset == phaseBlend.primary &&
                    bitmaps.secondarySkyAsset == phaseBlend.secondary
                val effectiveSecondaryAlpha = when {
                    secondarySky == null -> 0f
                    blendMatchesLoaded -> phaseBlend.blendFactor
                    bitmaps.secondarySkyAsset == phaseBlendTarget.secondary -> phaseBlendTarget.blendFactor
                    else -> 0f
                }
                if (secondarySky != null && effectiveSecondaryAlpha > 0.005f) {
                    drawFullBleedPlate(
                        bitmap = secondarySky,
                        alpha = effectiveSecondaryAlpha.coerceIn(0f, 1f),
                    )
                }
                if (noiseBrush != null && !motionProfile.decodeTier.isStaticOptimized) {
                    drawRect(brush = noiseBrush)
                }
            } else {
                drawAtmosphericSkyGradient(
                    palette = palette,
                    horizonGlowX = state.horizonGlowX,
                    noiseBrush = noiseBrush,
                )
            }

            // 2. Estrelas subtis em noites limpas / parcialmente nubladas
            if (state.starVisibility > 0.01f) {
                drawMinimalSkyStars(
                    stars = stars,
                    visibility = state.starVisibility,
                    timeSec = timeSec,
                    twinkleEnabled = isAnimated,
                )
            }

            // 3. Astros (BlendMode.Screen): Brilhos laterais de horizonte + Sol (Day/Golden + Ótico) + Lua (7 fases)
            drawHorizonEdgeGlows(
                dawnAlpha = state.solarSpec.dawnHorizonGlowAlpha,
                sunsetAlpha = state.solarSpec.sunsetHorizonGlowAlpha,
            )
            if (state.solarSpec.isVisible) {
                drawPhotographicSunLayers(
                    spec = state.solarSpec,
                    sunDayBitmap = bitmaps.sunDay,
                    sunGoldenBitmap = bitmaps.sunGolden,
                )
            }
            if (state.moonAlpha > 0.01f && state.moonPhaseIndex > 0) {
                val localSkyColor = samplePaletteColorAtY(palette, state.moonY)
                drawPhotographicMoonWithOcclusion(
                    xNorm = state.moonX,
                    yNorm = state.moonY,
                    rotationDeg = state.moonRotationDeg,
                    warmth = state.moonWarmth,
                    alpha = state.moonAlpha,
                    illumination = state.moonIllumination,
                    isSouthernHemisphere = state.isSouthernHemisphere,
                    localSkyColor = localSkyColor,
                    loadedMoon = bitmaps.moon,
                )
            }

            // 4. Nuvens fotográficas RGBA (pack_06_upper_clouds + pack_07_storm_canopy) com color grading
            val overlays = state.overlays
            val warmEdge = max(state.solarSpec.dawnHorizonGlowAlpha, state.solarSpec.sunsetHorizonGlowAlpha)
            val isDayVisual = state.solarElevationDeg >= -4.5f
            val boltFlash = if (isAnimated) lightningBoltAlpha.value else overlays.staticLightningBoltAlpha
            val ambientFlash = if (isAnimated) lightningAmbientAlpha.value else overlays.staticLightningAmbientAlpha

            val upperCloudsBmp = bitmaps.upperClouds
            if (upperCloudsBmp != null && overlays.upperCloudsAlpha > 0.008f) {
                val upperTint = resolveUpperCloudsTint(
                    isDaytime = isDayVisual,
                    warmEdge = warmEdge,
                    isPartly = state.condition == DomainWeatherCondition.PARTLY_CLOUDY,
                )
                drawDriftingOverlayPlate(
                    bitmap = upperCloudsBmp,
                    alpha = overlays.upperCloudsAlpha,
                    tintColor = upperTint,
                    isStormCanopy = false,
                    timeSec = timeSec,
                    isAnimated = isAnimated,
                )
            }

            val stormCanopyBmp = bitmaps.stormCanopy
            if (stormCanopyBmp != null && overlays.overcastCanopyAlpha > 0.008f) {
                val overcastTint = resolveDenseCloudsTint(
                    isDaytime = isDayVisual,
                    warmEdge = warmEdge,
                    isStorm = false,
                    flashBoost = 0f,
                )
                drawDriftingOverlayPlate(
                    bitmap = stormCanopyBmp,
                    alpha = overlays.overcastCanopyAlpha,
                    tintColor = overcastTint,
                    isStormCanopy = true,
                    timeSec = timeSec,
                    isAnimated = isAnimated,
                )
            }

            if (stormCanopyBmp != null && overlays.stormCanopyAlpha > 0.008f) {
                val stormTint = resolveDenseCloudsTint(
                    isDaytime = isDayVisual,
                    warmEdge = warmEdge,
                    isStorm = true,
                    flashBoost = ambientFlash,
                )
                drawDriftingOverlayPlate(
                    bitmap = stormCanopyBmp,
                    alpha = overlays.stormCanopyAlpha,
                    tintColor = stormTint,
                    isStormCanopy = true,
                    timeSec = timeSec,
                    isAnimated = isAnimated,
                )
            }

            // 5. Tonalidade atmosférica (weatherTint)
            if (overlays.weatherTintAlpha > 0.005f) {
                drawRect(color = overlays.weatherTintColor.copy(alpha = overlays.weatherTintAlpha))
            }

            // 6. Relâmpago fotográfico RGBA (pack_08_forked_lightning): animado em 4 impulsos ou distante subtil no Estático
            if (boltFlash > 0.01f || ambientFlash > 0.01f) {
                drawPhotographicLightning(
                    boltBitmap = bitmaps.forkedLightning,
                    boltAlpha = boltFlash,
                    ambientAlpha = ambientFlash,
                    offsetXFraction = if (isAnimated) lightningOffsetX else 0.06f,
                    flipX = if (isAnimated) lightningFlipX else false,
                )
            }

            // 7. Precipitação fotográfica (queda natural fixa sem vento; zero efeito de vidro)
            val rainBmp = bitmaps.rainCurtains
            if (rainBmp != null && overlays.rainFarAlpha > 0.008f) {
                val scaleH = (size.height / 1080f).coerceAtLeast(0.6f)
                if (isAnimated) {
                    drawParallaxTiledPrecipitation(
                        tile = rainBmp,
                        tileSizePx = 512f * scaleH,
                        speedXPerSec = -38f,
                        speedYPerSec = 420f,
                        skewDeg = RAIN_NATURAL_SKEW_DEG,
                        alpha = overlays.rainFarAlpha,
                        timeSec = timeSec,
                        phaseOffsetX = 0f,
                        phaseOffsetY = 0f,
                        matrix = skewMatrix,
                    )
                    if (overlays.rainNearAlpha > 0.008f) {
                        drawParallaxTiledPrecipitation(
                            tile = rainBmp,
                            tileSizePx = 768f * scaleH,
                            speedXPerSec = -76f,
                            speedYPerSec = 860f,
                            skewDeg = RAIN_NATURAL_SKEW_DEG,
                            alpha = overlays.rainNearAlpha,
                            timeSec = timeSec,
                            phaseOffsetX = 180f,
                            phaseOffsetY = -240f,
                            matrix = skewMatrix,
                        )
                    }
                } else {
                    // Estático: 1 camada limpa e distante com fade natural sob nuvens e neblina
                    drawParallaxTiledPrecipitation(
                        tile = rainBmp,
                        tileSizePx = 680f * scaleH,
                        speedXPerSec = 0f,
                        speedYPerSec = 0f,
                        skewDeg = RAIN_NATURAL_SKEW_DEG,
                        alpha = overlays.rainFarAlpha,
                        timeSec = 0f,
                        phaseOffsetX = 48f,
                        phaseOffsetY = 24f,
                        matrix = skewMatrix,
                        edgeFade = true,
                    )
                }
            }

            val snowBmp = bitmaps.winterSnow
            if (snowBmp != null && overlays.snowFarAlpha > 0.008f) {
                val scaleH = (size.height / 1080f).coerceAtLeast(0.6f)
                if (isAnimated) {
                    drawParallaxTiledPrecipitation(
                        tile = snowBmp,
                        tileSizePx = 512f * scaleH,
                        speedXPerSec = 3.5f,
                        speedYPerSec = 32f,
                        skewDeg = SNOW_NATURAL_SKEW_DEG,
                        alpha = overlays.snowFarAlpha,
                        timeSec = timeSec,
                        phaseOffsetX = 0f,
                        phaseOffsetY = 0f,
                        matrix = skewMatrix,
                    )
                    if (overlays.snowNearAlpha > 0.008f) {
                        drawParallaxTiledPrecipitation(
                            tile = snowBmp,
                            tileSizePx = 896f * scaleH,
                            speedXPerSec = -6.0f,
                            speedYPerSec = 72f,
                            skewDeg = SNOW_NATURAL_SKEW_DEG,
                            alpha = overlays.snowNearAlpha,
                            timeSec = timeSec,
                            phaseOffsetX = 220f,
                            phaseOffsetY = -180f,
                            matrix = skewMatrix,
                        )
                    }
                } else {
                    // Estático: 1 camada suave e espaçada, sem poeira densa no centro
                    drawParallaxTiledPrecipitation(
                        tile = snowBmp,
                        tileSizePx = 820f * scaleH,
                        speedXPerSec = 0f,
                        speedYPerSec = 0f,
                        skewDeg = SNOW_NATURAL_SKEW_DEG,
                        alpha = overlays.snowFarAlpha,
                        timeSec = 0f,
                        phaseOffsetX = 96f,
                        phaseOffsetY = 40f,
                        matrix = skewMatrix,
                        softenCenter = true,
                    )
                }
            }

            // 8. Neblina baixa fotográfica RGBA (pack_05_low_mist) suavizando naturalmente a base
            val lowMistBmp = bitmaps.lowMist
            if (lowMistBmp != null && overlays.lowMistAlpha > 0.008f) {
                val mistTint = resolveLowMistTint(isDaytime = isDayVisual, warmEdge = warmEdge)
                drawFullBleedPlate(
                    bitmap = lowMistBmp,
                    alpha = overlays.lowMistAlpha,
                    colorFilter = ColorFilter.tint(mistTint, BlendMode.Modulate),
                )
            }

            // 9. Luz solar difusa (sunBreakthrough) e luar difuso (moonBreakthrough) por cima das nuvens/neblina
            if (state.solarSpec.breakthroughAlpha > 0.008f) {
                drawSunBreakthrough(
                    spec = state.solarSpec,
                    condition = state.condition,
                )
            }
            if (state.moonBreakthroughAlpha > 0.008f) {
                drawMoonBreakthrough(
                    xNorm = state.moonX,
                    yNorm = state.moonY,
                    alpha = state.moonBreakthroughAlpha,
                )
            }
        }

        // Scrims subtis de legibilidade (topo 0%..34% longo/discreto e base) com drawWithCache
        if (showReadabilityScrim) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val isNightNow = astronomy.solarElevationDeg < -4f
                        val isBrightDay = !isNightNow &&
                            effectiveCondition != DomainWeatherCondition.STORM_DRY &&
                            effectiveCondition != DomainWeatherCondition.STORM_WET &&
                            effectiveCondition != DomainWeatherCondition.RAIN
                        val topAlpha = resolveTopReadabilityScrimAlpha(
                            solarElevationDeg = astronomy.solarElevationDeg,
                            condition = effectiveCondition,
                        )
                        val bottomAlpha = when {
                            isNightNow -> 0.20f
                            isBrightDay || effectiveCondition == DomainWeatherCondition.FOG -> 0.32f
                            else -> 0.26f
                        }
                        val topBrush = Brush.verticalGradient(
                            0.00f to Color.Black.copy(alpha = topAlpha),
                            0.28f to Color.Black.copy(alpha = topAlpha * 0.72f),
                            0.60f to Color.Black.copy(alpha = topAlpha * 0.32f),
                            0.84f to Color.Black.copy(alpha = topAlpha * 0.10f),
                            1.00f to Color.Transparent,
                            startY = 0f,
                            endY = size.height * TOP_READABILITY_SCRIM_HEIGHT_FRACTION,
                        )
                        val bottomBrush = Brush.verticalGradient(
                            0.00f to Color.Transparent,
                            0.52f to Color.Black.copy(alpha = bottomAlpha * 0.42f),
                            1.00f to Color.Black.copy(alpha = bottomAlpha),
                            startY = size.height * 0.65f,
                            endY = size.height,
                        )
                        onDrawBehind {
                            drawRect(brush = topBrush)
                            drawRect(brush = bottomBrush)
                        }
                    },
            )
        }

        // Scrim progressivo entre ecrãs (lido apenas na fase de desenho)
        if (showReadabilityScrim) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val raw = (extraScrimAlphaProvider?.invoke() ?: extraScrimAlpha).coerceIn(0f, 0.85f)
                        val isLightScrim = readabilityScrimColor.red > 0.5f &&
                            readabilityScrimColor.green > 0.5f &&
                            readabilityScrimColor.blue > 0.5f
                        val alpha = when {
                            isGlassDay -> (raw * 0.50f).coerceIn(0f, 0.34f)
                            isLightScrim -> (raw * 0.28f).coerceIn(0f, 0.16f)
                            else -> raw
                        }
                        if (alpha > 0.004f) {
                            drawRect(color = readabilityScrimColor.copy(alpha = alpha))
                        }
                    },
            )
        }
    }
}

private fun resolveEffectiveAstronomy(
    scene: ResolvedWallpaperScene?,
    fallbackPeriod: DayPeriod,
    fallbackBucketMillis: Long,
): LocalAstronomySnapshot {
    if (scene != null && scene.solarElevationDeg.isFinite() && scene.sunArcProgress.isFinite()) {
        val phaseFrac = if (scene.moonPhaseFraction.isFinite()) {
            scene.moonPhaseFraction.coerceIn(0f, 1f)
        } else {
            (scene.moonPhaseIndex.coerceIn(0, 7) / 8f)
        }
        return LocalAstronomySnapshot(
            solarElevationDeg = scene.solarElevationDeg,
            isSolarAfternoon = scene.isSolarAfternoon,
            sunArcProgress = scene.sunArcProgress,
            moonArcProgress = if (scene.moonArcProgress.isFinite()) scene.moonArcProgress else 0.5f,
            moonPhaseFraction = phaseFrac,
            sunriseMinutesOfDay = WallpaperStateResolver.DEFAULT_SUNRISE_MINUTES,
            sunsetMinutesOfDay = WallpaperStateResolver.DEFAULT_SUNSET_MINUTES,
            orbitBucketMillis = scene.orbitBucketMillis,
        )
    }

    val instant = Instant.ofEpochMilli(
        if (fallbackBucketMillis > 0L) fallbackBucketMillis else System.currentTimeMillis(),
    )
    val defaultZone = ZoneId.systemDefault()
    val estimatedLatitude = WallpaperStateResolver.estimateLatitudeFromZoneId(defaultZone)
    val computed = LocalAstronomyCalculator.calculate(
        nowInstant = instant,
        zoneId = defaultZone,
        latitude = estimatedLatitude,
        longitude = null,
    )
    val matchesFallbackPeriod = when (fallbackPeriod) {
        DayPeriod.NIGHT -> computed.solarElevationDeg < -3f
        DayPeriod.SUNRISE -> computed.solarElevationDeg in -5f..12f && !computed.isSolarAfternoon
        DayPeriod.SUNSET -> computed.solarElevationDeg in -5f..12f && computed.isSolarAfternoon
        DayPeriod.DAY -> computed.solarElevationDeg >= 8f
    }
    if (matchesFallbackPeriod) return computed

    val overrideMinutes = when (fallbackPeriod) {
        DayPeriod.SUNRISE -> computed.sunriseMinutesOfDay + 14.0
        DayPeriod.DAY -> (computed.sunriseMinutesOfDay + computed.sunsetMinutesOfDay) / 2.0
        DayPeriod.SUNSET -> computed.sunsetMinutesOfDay - 14.0
        DayPeriod.NIGHT -> 22.5 * 60.0
    }
    return LocalAstronomyCalculator.calculate(
        nowInstant = instant,
        zoneId = defaultZone,
        latitude = estimatedLatitude,
        longitude = null,
        overrideMinutesOfDay = overrideMinutes,
    )
}

private fun mergeBitmapsForTransition(
    previous: ActiveMinimalSkyBitmaps,
    target: ActiveMinimalSkyBitmaps,
): ActiveMinimalSkyBitmaps = ActiveMinimalSkyBitmaps(
    primarySkyAsset = target.primarySkyAsset,
    secondarySkyAsset = target.secondarySkyAsset,
    primarySky = target.primarySky ?: previous.primarySky,
    secondarySky = target.secondarySky,
    sunDay = target.sunDay ?: previous.sunDay,
    sunGolden = target.sunGolden ?: previous.sunGolden,
    moon = target.moon ?: previous.moon,
    upperClouds = target.upperClouds ?: previous.upperClouds,
    stormCanopy = target.stormCanopy ?: previous.stormCanopy,
    lowMist = target.lowMist ?: previous.lowMist,
    forkedLightning = target.forkedLightning ?: previous.forkedLightning,
    rainCurtains = target.rainCurtains ?: previous.rainCurtains,
    winterSnow = target.winterSnow ?: previous.winterSnow,
    tier = target.tier,
)

private fun buildSkyRenderState(
    astronomy: LocalAstronomySnapshot,
    period: DayPeriod,
    condition: DomainWeatherCondition,
    cloudCoverPercent: Int,
    scene: ResolvedWallpaperScene?,
    isAnimated: Boolean,
): SkyRenderState {
    val elev = astronomy.solarElevationDeg
    val palette = resolveContinuousSkyPalette(
        solarElevationDeg = elev,
        isSolarAfternoon = astronomy.isSolarAfternoon,
        condition = condition,
        cloudCoverPercent = cloudCoverPercent,
    )

    val solarSpec = resolveSolarWindowSpec(
        solarElevationDeg = elev,
        isSolarAfternoon = astronomy.isSolarAfternoon,
        sunArcProgress = astronomy.sunArcProgress,
        condition = condition,
    )

    val moonProgress = astronomy.moonArcProgress.coerceIn(0.02f, 0.98f)
    val moonX = (0.08f + moonProgress * 0.84f).coerceIn(0.06f, 0.94f)
    val moonElevation = sin(moonProgress * PI).toFloat().coerceIn(0f, 1f)
    val moonY = (0.68f - moonElevation * 0.46f).coerceIn(0.18f, 0.70f)
    val moonRotationDeg = -12f + moonProgress * 24f
    val moonWarmth = (1f - (moonElevation / 0.34f)).coerceIn(0f, 1f)

    val moonPhaseIndex = scene?.moonPhaseIndex
        ?: MoonPhaseCalculator.calculate(Instant.ofEpochMilli(astronomy.orbitBucketMillis.coerceAtLeast(1L))).moonPhaseIndex
    val moonIllumination = scene?.moonIlluminationFraction?.takeIf { scene.moonPhaseIndex > 0 || it > 0f }
        ?: ((1.0 - cos(2.0 * PI * astronomy.moonPhaseFraction)) / 2.0).toFloat().coerceIn(0f, 1f)

    val moonAlpha = resolveMoonAlpha(
        solarElevationDeg = elev,
        condition = condition,
        moonPhaseIndex = moonPhaseIndex,
    )
    val moonBreakthroughAlpha = resolveMoonBreakthroughAlpha(
        solarElevationDeg = elev,
        condition = condition,
        moonPhaseIndex = moonPhaseIndex,
        moonIllumination = moonIllumination,
    )
    val isSouthernHemisphere = scene?.isSouthernHemisphere
        ?: (WallpaperStateResolver.estimateLatitudeFromZoneId(ZoneId.systemDefault()) < 0.0)

    val starVisibility = resolveContinuousStarVisibility(
        solarElevationDeg = elev,
        condition = condition,
    )
    val overlays = resolveWeatherPhotoOverlays(
        condition = condition,
        cloudCoverPercent = cloudCoverPercent,
        solarElevationDeg = elev,
        moonIllumination = moonIllumination,
        isAnimated = isAnimated,
    )

    val horizonGlowX = when {
        solarSpec.isVisible -> solarSpec.xNorm.coerceIn(0.12f, 0.88f)
        moonAlpha > 0.05f -> moonX.coerceIn(0.18f, 0.82f)
        period == DayPeriod.SUNRISE -> 0.20f
        period == DayPeriod.SUNSET -> 0.80f
        else -> 0.50f
    }

    return SkyRenderState(
        palette = palette,
        solarElevationDeg = elev,
        isSolarAfternoon = astronomy.isSolarAfternoon,
        sunArcProgress = astronomy.sunArcProgress,
        solarSpec = solarSpec,
        moonX = moonX,
        moonY = moonY,
        moonRotationDeg = moonRotationDeg,
        moonWarmth = moonWarmth,
        moonAlpha = moonAlpha,
        moonPhaseFraction = astronomy.moonPhaseFraction,
        moonPhaseIndex = moonPhaseIndex,
        moonIllumination = moonIllumination,
        moonBreakthroughAlpha = moonBreakthroughAlpha,
        isSouthernHemisphere = isSouthernHemisphere,
        starVisibility = starVisibility,
        overlays = overlays,
        condition = condition,
        horizonGlowX = horizonGlowX,
    )
}

private fun lerpSkyRenderState(a: SkyRenderState, b: SkyRenderState, t: Float): SkyRenderState {
    val f = t.coerceIn(0f, 1f)
    if (f <= 0.0005f) return a
    if (f >= 0.9995f) return b
    val sA = a.solarSpec
    val sB = b.solarSpec
    val oA = a.overlays
    val oB = b.overlays
    return SkyRenderState(
        palette = lerpPalette(a.palette, b.palette, f),
        solarElevationDeg = lerpFloat(a.solarElevationDeg, b.solarElevationDeg, f),
        isSolarAfternoon = if (f < 0.5f) a.isSolarAfternoon else b.isSolarAfternoon,
        sunArcProgress = lerpFloat(a.sunArcProgress, b.sunArcProgress, f),
        solarSpec = SolarWindowSpec(
            isVisible = sA.isVisible || sB.isVisible,
            xNorm = lerpFloat(sA.xNorm, sB.xNorm, f),
            yNorm = lerpFloat(sA.yNorm, sB.yNorm, f),
            elevationNorm = lerpFloat(sA.elevationNorm, sB.elevationNorm, f),
            edgeFade = lerpFloat(sA.edgeFade, sB.edgeFade, f),
            dayWeight = lerpFloat(sA.dayWeight, sB.dayWeight, f),
            goldenWeight = lerpFloat(sA.goldenWeight, sB.goldenWeight, f),
            discVisibility = lerpFloat(sA.discVisibility, sB.discVisibility, f),
            haloVisibility = lerpFloat(sA.haloVisibility, sB.haloVisibility, f),
            breakthroughAlpha = lerpFloat(sA.breakthroughAlpha, sB.breakthroughAlpha, f),
            breakthroughScale = lerpFloat(sA.breakthroughScale, sB.breakthroughScale, f),
            dawnHorizonGlowAlpha = lerpFloat(sA.dawnHorizonGlowAlpha, sB.dawnHorizonGlowAlpha, f),
            sunsetHorizonGlowAlpha = lerpFloat(sA.sunsetHorizonGlowAlpha, sB.sunsetHorizonGlowAlpha, f),
        ),
        moonX = lerpFloat(a.moonX, b.moonX, f),
        moonY = lerpFloat(a.moonY, b.moonY, f),
        moonRotationDeg = lerpFloat(a.moonRotationDeg, b.moonRotationDeg, f),
        moonWarmth = lerpFloat(a.moonWarmth, b.moonWarmth, f),
        moonAlpha = lerpFloat(a.moonAlpha, b.moonAlpha, f),
        moonPhaseFraction = lerpAngleFraction(a.moonPhaseFraction, b.moonPhaseFraction, f),
        moonPhaseIndex = if (f < 0.5f) a.moonPhaseIndex else b.moonPhaseIndex,
        moonIllumination = lerpFloat(a.moonIllumination, b.moonIllumination, f),
        moonBreakthroughAlpha = lerpFloat(a.moonBreakthroughAlpha, b.moonBreakthroughAlpha, f),
        isSouthernHemisphere = if (f < 0.5f) a.isSouthernHemisphere else b.isSouthernHemisphere,
        starVisibility = lerpFloat(a.starVisibility, b.starVisibility, f),
        overlays = WeatherPhotoOverlaySpec(
            upperCloudsAlpha = lerpFloat(oA.upperCloudsAlpha, oB.upperCloudsAlpha, f),
            overcastCanopyAlpha = lerpFloat(oA.overcastCanopyAlpha, oB.overcastCanopyAlpha, f),
            stormCanopyAlpha = lerpFloat(oA.stormCanopyAlpha, oB.stormCanopyAlpha, f),
            lowMistAlpha = lerpFloat(oA.lowMistAlpha, oB.lowMistAlpha, f),
            rainFarAlpha = lerpFloat(oA.rainFarAlpha, oB.rainFarAlpha, f),
            rainNearAlpha = lerpFloat(oA.rainNearAlpha, oB.rainNearAlpha, f),
            snowFarAlpha = lerpFloat(oA.snowFarAlpha, oB.snowFarAlpha, f),
            snowNearAlpha = lerpFloat(oA.snowNearAlpha, oB.snowNearAlpha, f),
            staticLightningBoltAlpha = lerpFloat(oA.staticLightningBoltAlpha, oB.staticLightningBoltAlpha, f),
            staticLightningAmbientAlpha = lerpFloat(oA.staticLightningAmbientAlpha, oB.staticLightningAmbientAlpha, f),
            weatherTintColor = lerp(oA.weatherTintColor, oB.weatherTintColor, f),
            weatherTintAlpha = lerpFloat(oA.weatherTintAlpha, oB.weatherTintAlpha, f),
        ),
        condition = if (f < 0.5f) a.condition else b.condition,
        horizonGlowX = lerpFloat(a.horizonGlowX, b.horizonGlowX, f),
    )
}

private fun CoreWeatherCondition.toDomainCondition(): DomainWeatherCondition = when (this) {
    CoreWeatherCondition.CLEAR -> DomainWeatherCondition.CLEAR
    CoreWeatherCondition.PARTLY_CLOUDY -> DomainWeatherCondition.PARTLY_CLOUDY
    CoreWeatherCondition.CLOUDY -> DomainWeatherCondition.CLOUDY
    CoreWeatherCondition.FOG -> DomainWeatherCondition.FOG
    CoreWeatherCondition.RAIN -> DomainWeatherCondition.RAIN
    CoreWeatherCondition.SNOW -> DomainWeatherCondition.SNOW
    CoreWeatherCondition.STORM -> DomainWeatherCondition.STORM_WET
}

internal fun resolveMinimalStarVisibility(
    isNight: Boolean,
    condition: DomainWeatherCondition,
): Float = when {
    !isNight -> 0f
    condition == DomainWeatherCondition.CLEAR -> 1f
    condition == DomainWeatherCondition.PARTLY_CLOUDY -> 0.50f
    else -> 0f
}

internal fun resolveContinuousStarVisibility(
    solarElevationDeg: Float,
    condition: DomainWeatherCondition,
): Float {
    val conditionFactor = when (condition) {
        DomainWeatherCondition.CLEAR -> 1f
        DomainWeatherCondition.PARTLY_CLOUDY -> 0.52f
        else -> 0f
    }
    if (conditionFactor <= 0f) return 0f
    val darkness = smoothstep(-4.0f, -12.0f, solarElevationDeg)
    return (darkness * conditionFactor).coerceIn(0f, 1f)
}

internal fun defaultCloudCoverFor(condition: DomainWeatherCondition): Int = when (condition) {
    DomainWeatherCondition.CLEAR -> 8
    DomainWeatherCondition.PARTLY_CLOUDY -> 45
    DomainWeatherCondition.CLOUDY -> 85
    DomainWeatherCondition.FOG -> 75
    DomainWeatherCondition.RAIN -> 92
    DomainWeatherCondition.SNOW -> 88
    DomainWeatherCondition.STORM_DRY -> 94
    DomainWeatherCondition.STORM_WET -> 98
}

internal fun resolveSkyPalette(
    period: DayPeriod,
    condition: DomainWeatherCondition,
    cloudCoverPercent: Int,
): SkyPalette {
    val (elevDeg, isAfternoon) = when (period) {
        DayPeriod.SUNRISE -> 3.0f to false
        DayPeriod.DAY -> 46.0f to false
        DayPeriod.SUNSET -> 3.0f to true
        DayPeriod.NIGHT -> -24.0f to true
    }
    return resolveContinuousSkyPalette(
        solarElevationDeg = elevDeg,
        isSolarAfternoon = isAfternoon,
        condition = condition,
        cloudCoverPercent = cloudCoverPercent,
    )
}

internal fun resolveContinuousSkyPalette(
    solarElevationDeg: Float,
    isSolarAfternoon: Boolean,
    condition: DomainWeatherCondition,
    cloudCoverPercent: Int,
): SkyPalette {
    val nightClear = SkyPalette(
        stop0 = Color(0xFF040814),
        stop1 = Color(0xFF081124),
        stop2 = Color(0xFF0E1C38),
        stop3 = Color(0xFF162B4E),
        stop4 = Color(0xFF213B63),
        horizonGlow = Color(0xFF6089BC),
        horizonGlowAlpha = 0.15f,
        cloudLitColor = Color(0xFF6A83A6),
        cloudShadeColor = Color(0xFF1A2840),
        cloudRimColor = Color(0xFFAEC8E8),
        cloudRimStrength = 0.34f,
    )

    val twilightClear = if (!isSolarAfternoon) {
        SkyPalette(
            stop0 = Color(0xFF0E1D3A),
            stop1 = Color(0xFF1F3863),
            stop2 = Color(0xFF47608B),
            stop3 = Color(0xFF967A89),
            stop4 = Color(0xFFD29B84),
            horizonGlow = Color(0xFFEFB68E),
            horizonGlowAlpha = 0.25f,
            cloudLitColor = Color(0xFFDFB8A4),
            cloudShadeColor = Color(0xFF444E6B),
            cloudRimColor = Color(0xFFFFCA9B),
            cloudRimStrength = 0.42f,
        )
    } else {
        SkyPalette(
            stop0 = Color(0xFF0F1536),
            stop1 = Color(0xFF232756),
            stop2 = Color(0xFF553F6E),
            stop3 = Color(0xFFA05E68),
            stop4 = Color(0xFFD48466),
            horizonGlow = Color(0xFFF09D70),
            horizonGlowAlpha = 0.26f,
            cloudLitColor = Color(0xFFE0A48C),
            cloudShadeColor = Color(0xFF3E3559),
            cloudRimColor = Color(0xFFFFAE76),
            cloudRimStrength = 0.45f,
        )
    }

    val goldenHourClear = if (!isSolarAfternoon) {
        SkyPalette(
            stop0 = Color(0xFF223B65),
            stop1 = Color(0xFF40659A),
            stop2 = Color(0xFF7D93B6),
            stop3 = Color(0xFFDDA88A),
            stop4 = Color(0xFFF5CC9E),
            horizonGlow = Color(0xFFFFDBA8),
            horizonGlowAlpha = 0.36f,
            cloudLitColor = Color(0xFFFFE7CE),
            cloudShadeColor = Color(0xFF8B8EA8),
            cloudRimColor = Color(0xFFFFCFA0),
            cloudRimStrength = 0.56f,
        )
    } else {
        SkyPalette(
            stop0 = Color(0xFF1B214C),
            stop1 = Color(0xFF423C73),
            stop2 = Color(0xFF8C5C84),
            stop3 = Color(0xFFDB7F62),
            stop4 = Color(0xFFF4B177),
            horizonGlow = Color(0xFFFFBB7D),
            horizonGlowAlpha = 0.38f,
            cloudLitColor = Color(0xFFFFD8B5),
            cloudShadeColor = Color(0xFF6E5579),
            cloudRimColor = Color(0xFFFFAE70),
            cloudRimStrength = 0.62f,
        )
    }

    val lowDayClear = SkyPalette(
        stop0 = Color(0xFF17519E),
        stop1 = Color(0xFF2E77C4),
        stop2 = Color(0xFF5A9FDE),
        stop3 = Color(0xFF94C8EC),
        stop4 = Color(0xFFCDE4F5),
        horizonGlow = Color(0xFFF4F6F9),
        horizonGlowAlpha = 0.28f,
        cloudLitColor = Color(0xFFFFFBF7),
        cloudShadeColor = Color(0xFFADC4DC),
        cloudRimColor = Color(0xFFFFFFFF),
        cloudRimStrength = 0.44f,
    )

    val fullDayClear = SkyPalette(
        stop0 = Color(0xFF0F4C9B),
        stop1 = Color(0xFF2171C5),
        stop2 = Color(0xFF489AE0),
        stop3 = Color(0xFF7FC5EE),
        stop4 = Color(0xFFC1E4F7),
        horizonGlow = Color(0xFFEDF8FF),
        horizonGlowAlpha = 0.28f,
        cloudLitColor = Color(0xFFFFFFFF),
        cloudShadeColor = Color(0xFFACC7E1),
        cloudRimColor = Color(0xFFFFFFFF),
        cloudRimStrength = 0.48f,
    )

    val clearBase = when {
        solarElevationDeg <= -11f -> nightClear
        solarElevationDeg <= -4f -> lerpPalette(
            nightClear,
            twilightClear,
            smoothstep(-11f, -4f, solarElevationDeg),
        )
        solarElevationDeg <= 3f -> lerpPalette(
            twilightClear,
            goldenHourClear,
            smoothstep(-4f, 3f, solarElevationDeg),
        )
        solarElevationDeg <= 16f -> lerpPalette(
            goldenHourClear,
            lowDayClear,
            smoothstep(3f, 16f, solarElevationDeg),
        )
        solarElevationDeg <= 34f -> lerpPalette(
            lowDayClear,
            fullDayClear,
            smoothstep(16f, 34f, solarElevationDeg),
        )
        else -> fullDayClear
    }

    val daylight = smoothstep(-6.5f, 10.5f, solarElevationDeg)
    val twilightBell = smoothstep(-6.5f, 2.5f, solarElevationDeg) *
        (1f - smoothstep(4.5f, 16.0f, solarElevationDeg))

    val cloudyDay = SkyPalette(
        stop0 = Color(0xFF56687B),
        stop1 = Color(0xFF6F8194),
        stop2 = Color(0xFF8A9CAD),
        stop3 = Color(0xFFA7B7C6),
        stop4 = Color(0xFFC6D2DC),
        horizonGlow = Color(0xFFE2EBF3),
        horizonGlowAlpha = 0.14f,
        cloudLitColor = Color(0xFFDEE6EE),
        cloudShadeColor = Color(0xFF738598),
        cloudRimColor = Color(0xFFF0F5FA),
        cloudRimStrength = 0.22f,
    )
    val cloudyNight = SkyPalette(
        stop0 = Color(0xFF0A111E),
        stop1 = Color(0xFF121C2D),
        stop2 = Color(0xFF1B283D),
        stop3 = Color(0xFF24354E),
        stop4 = Color(0xFF2F435E),
        horizonGlow = Color(0xFF566E8E),
        horizonGlowAlpha = 0.09f,
        cloudLitColor = Color(0xFF4B5E78),
        cloudShadeColor = Color(0xFF1A2537),
        cloudRimColor = Color(0xFF6E85A6),
        cloudRimStrength = 0.18f,
    )
    val cloudyTwilight = SkyPalette(
        stop0 = Color(0xFF2D3548),
        stop1 = Color(0xFF454E63),
        stop2 = Color(0xFF676C7E),
        stop3 = Color(0xFF8E858C),
        stop4 = Color(0xFFAE9E9A),
        horizonGlow = Color(0xFFDEC3B4),
        horizonGlowAlpha = 0.16f,
        cloudLitColor = Color(0xFFC8BEBE),
        cloudShadeColor = Color(0xFF5A6072),
        cloudRimColor = Color(0xFFE5C8B8),
        cloudRimStrength = 0.26f,
    )
    val overcastTarget = lerpPalette(
        lerpPalette(cloudyNight, cloudyDay, daylight),
        cloudyTwilight,
        twilightBell * 0.65f,
    )

    val rainDay = SkyPalette(
        stop0 = Color(0xFF2C3D50),
        stop1 = Color(0xFF3D5065),
        stop2 = Color(0xFF50667C),
        stop3 = Color(0xFF677E93),
        stop4 = Color(0xFF8196A9),
        horizonGlow = Color(0xFFB5C7D8),
        horizonGlowAlpha = 0.11f,
        cloudLitColor = Color(0xFFA7B8C8),
        cloudShadeColor = Color(0xFF485B6F),
        cloudRimColor = Color(0xFFC3D2E0),
        cloudRimStrength = 0.16f,
        lowerMistColor = Color(0xFFACC0D2),
        lowerMistAlpha = 0.20f,
    )
    val rainNight = SkyPalette(
        stop0 = Color(0xFF060B15),
        stop1 = Color(0xFF0D1627),
        stop2 = Color(0xFF152338),
        stop3 = Color(0xFF1E2F48),
        stop4 = Color(0xFF283C58),
        horizonGlow = Color(0xFF4C688C),
        horizonGlowAlpha = 0.08f,
        cloudLitColor = Color(0xFF3E5069),
        cloudShadeColor = Color(0xFF141E2E),
        cloudRimColor = Color(0xFF5C7494),
        cloudRimStrength = 0.14f,
        lowerMistColor = Color(0xFF425C7A),
        lowerMistAlpha = 0.16f,
    )
    val rainTarget = lerpPalette(rainNight, rainDay, daylight)

    val stormDay = SkyPalette(
        stop0 = Color(0xFF161D2D),
        stop1 = Color(0xFF212B40),
        stop2 = Color(0xFF2E3B53),
        stop3 = Color(0xFF3D4B65),
        stop4 = Color(0xFF4E5E79),
        horizonGlow = Color(0xFF879AB4),
        horizonGlowAlpha = 0.08f,
        cloudLitColor = Color(0xFF6C7D96),
        cloudShadeColor = Color(0xFF263044),
        cloudRimColor = Color(0xFF93A6C4),
        cloudRimStrength = 0.22f,
        lowerMistColor = Color(0xFF647690),
        lowerMistAlpha = 0.16f,
    )
    val stormNight = SkyPalette(
        stop0 = Color(0xFF050710),
        stop1 = Color(0xFF090F1E),
        stop2 = Color(0xFF111A2F),
        stop3 = Color(0xFF1A2640),
        stop4 = Color(0xFF23314E),
        horizonGlow = Color(0xFF4A6087),
        horizonGlowAlpha = 0.07f,
        cloudLitColor = Color(0xFF364560),
        cloudShadeColor = Color(0xFF101726),
        cloudRimColor = Color(0xFF6376A0),
        cloudRimStrength = 0.20f,
        lowerMistColor = Color(0xFF344766),
        lowerMistAlpha = 0.14f,
    )
    val stormTarget = lerpPalette(stormNight, stormDay, daylight)

    val snowDay = SkyPalette(
        stop0 = Color(0xFF6D839A),
        stop1 = Color(0xFF869CB2),
        stop2 = Color(0xFFA0B4C7),
        stop3 = Color(0xFFBBCBD9),
        stop4 = Color(0xFFD7E3ED),
        horizonGlow = Color(0xFFF0F6FC),
        horizonGlowAlpha = 0.18f,
        cloudLitColor = Color(0xFFEAF1F8),
        cloudShadeColor = Color(0xFF9DB0C4),
        cloudRimColor = Color(0xFFF7FAFD),
        cloudRimStrength = 0.24f,
        lowerMistColor = Color(0xFFEBF4FC),
        lowerMistAlpha = 0.22f,
    )
    val snowNight = SkyPalette(
        stop0 = Color(0xFF0F182A),
        stop1 = Color(0xFF18253C),
        stop2 = Color(0xFF243550),
        stop3 = Color(0xFF314463),
        stop4 = Color(0xFF405677),
        horizonGlow = Color(0xFF809BBD),
        horizonGlowAlpha = 0.14f,
        cloudLitColor = Color(0xFF7288A6),
        cloudShadeColor = Color(0xFF283851),
        cloudRimColor = Color(0xFF9BB2D1),
        cloudRimStrength = 0.24f,
        lowerMistColor = Color(0xFF7E98BA),
        lowerMistAlpha = 0.18f,
    )
    val snowTarget = lerpPalette(snowNight, snowDay, daylight)

    val fogDay = SkyPalette(
        stop0 = Color(0xFF7F91A2),
        stop1 = Color(0xFF95A6B5),
        stop2 = Color(0xFFACBAC7),
        stop3 = Color(0xFFC3CFD9),
        stop4 = Color(0xFFDAE3EB),
        horizonGlow = Color(0xFFF3F7FB),
        horizonGlowAlpha = 0.24f,
        cloudLitColor = Color(0xFFE9F0F6),
        cloudShadeColor = Color(0xFFAAB8C5),
        cloudRimColor = Color(0xFFF7FAFC),
        cloudRimStrength = 0.18f,
        lowerMistColor = Color(0xFFEBF2F7),
        lowerMistAlpha = 0.24f,
    )
    val fogNight = SkyPalette(
        stop0 = Color(0xFF121C2A),
        stop1 = Color(0xFF1B2838),
        stop2 = Color(0xFF263548),
        stop3 = Color(0xFF314358),
        stop4 = Color(0xFF3F5268),
        horizonGlow = Color(0xFF7289A5),
        horizonGlowAlpha = 0.15f,
        cloudLitColor = Color(0xFF60748C),
        cloudShadeColor = Color(0xFF2A384A),
        cloudRimColor = Color(0xFF8197B2),
        cloudRimStrength = 0.16f,
        lowerMistColor = Color(0xFF6B819B),
        lowerMistAlpha = 0.18f,
    )
    val fogTwilight = SkyPalette(
        stop0 = Color(0xFF5D6474),
        stop1 = Color(0xFF767B89),
        stop2 = Color(0xFF9495A1),
        stop3 = Color(0xFFB3AEB4),
        stop4 = Color(0xFFCEC7C6),
        horizonGlow = Color(0xFFF0E5DE),
        horizonGlowAlpha = 0.25f,
        cloudLitColor = Color(0xFFE1D9D7),
        cloudShadeColor = Color(0xFF8F8F9A),
        cloudRimColor = Color(0xFFF4E4DA),
        cloudRimStrength = 0.22f,
        lowerMistColor = Color(0xFFE8DFDA),
        lowerMistAlpha = 0.22f,
    )
    val fogTarget = lerpPalette(
        lerpPalette(fogNight, fogDay, daylight),
        fogTwilight,
        twilightBell * 0.65f,
    )

    return when (condition) {
        DomainWeatherCondition.CLEAR -> {
            val subtleHaze = (cloudCoverPercent / 100f * 0.12f).coerceIn(0f, 0.08f)
            lerpPalette(clearBase, overcastTarget, subtleHaze)
        }
        DomainWeatherCondition.PARTLY_CLOUDY -> {
            val mix = (0.08f + (cloudCoverPercent / 100f) * 0.14f).coerceIn(0.10f, 0.22f)
            lerpPalette(clearBase, overcastTarget, mix)
        }
        DomainWeatherCondition.CLOUDY -> {
            val mix = (0.70f + (cloudCoverPercent / 100f) * 0.24f).coerceIn(0.74f, 0.94f)
            lerpPalette(clearBase, overcastTarget, mix)
        }
        DomainWeatherCondition.RAIN -> lerpPalette(overcastTarget, rainTarget, 0.90f)
        DomainWeatherCondition.STORM_DRY,
        DomainWeatherCondition.STORM_WET,
        -> stormTarget
        DomainWeatherCondition.SNOW -> lerpPalette(overcastTarget, snowTarget, 0.88f)
        DomainWeatherCondition.FOG -> fogTarget
    }
}

private fun lerpPalette(a: SkyPalette, b: SkyPalette, t: Float): SkyPalette {
    val f = t.coerceIn(0f, 1f)
    return SkyPalette(
        stop0 = lerp(a.stop0, b.stop0, f),
        stop1 = lerp(a.stop1, b.stop1, f),
        stop2 = lerp(a.stop2, b.stop2, f),
        stop3 = lerp(a.stop3, b.stop3, f),
        stop4 = lerp(a.stop4, b.stop4, f),
        horizonGlow = lerp(a.horizonGlow, b.horizonGlow, f),
        horizonGlowAlpha = lerpFloat(a.horizonGlowAlpha, b.horizonGlowAlpha, f),
        cloudLitColor = lerp(a.cloudLitColor, b.cloudLitColor, f),
        cloudShadeColor = lerp(a.cloudShadeColor, b.cloudShadeColor, f),
        cloudRimColor = lerp(a.cloudRimColor, b.cloudRimColor, f),
        cloudRimStrength = lerpFloat(a.cloudRimStrength, b.cloudRimStrength, f),
        lowerMistColor = lerp(a.lowerMistColor, b.lowerMistColor, f),
        lowerMistAlpha = lerpFloat(a.lowerMistAlpha, b.lowerMistAlpha, f),
    )
}

private fun resolveUpperCloudsTint(
    isDaytime: Boolean,
    warmEdge: Float,
    isPartly: Boolean,
): Color = when {
    !isDaytime && isPartly -> Color(0xFF6B85B3)
    isDaytime && warmEdge > 0.05f && isPartly -> lerp(Color.White, Color(0xFFFFCBA0), (warmEdge * 1.25f).coerceIn(0f, 0.85f))
    !isDaytime -> Color(0xFF566B92)
    !isPartly -> Color(0xFFD6DCE5)
    else -> Color.White
}

private fun resolveDenseCloudsTint(
    isDaytime: Boolean,
    warmEdge: Float,
    isStorm: Boolean,
    flashBoost: Float,
): Color {
    val base = when {
        !isDaytime -> if (isStorm) Color(0xFF4E6288) else Color(0xFF5A6F96)
        warmEdge > 0.06f -> {
            val warmTarget = if (isStorm) Color(0xFFB5A3A6) else Color(0xFFD2BBB2)
            lerp(if (isStorm) Color(0xFFC2CAD6) else Color(0xFFD4DCE6), warmTarget, (warmEdge * 1.1f).coerceIn(0f, 0.72f))
        }
        else -> if (isStorm) Color(0xFFBCC4D2) else Color(0xFFD4DCE6)
    }
    return if (flashBoost > 0.01f) {
        lerp(base, Color(0xFFE6EEFF), (flashBoost * 0.60f).coerceIn(0f, 0.60f))
    } else {
        base
    }
}

private fun resolveLowMistTint(
    isDaytime: Boolean,
    warmEdge: Float,
): Color = when {
    !isDaytime -> Color(0xFF4B6288)
    warmEdge > 0.06f -> lerp(Color.White, Color(0xFFFFD8BA), (warmEdge * 0.95f).coerceIn(0f, 0.70f))
    else -> Color.White
}

internal fun DrawScope.drawFullBleedPlate(
    bitmap: ImageBitmap,
    alpha: Float,
    colorFilter: ColorFilter? = null,
    blendMode: BlendMode = BlendMode.SrcOver,
) {
    if (alpha <= 0.004f || size.width <= 0f || size.height <= 0f) return
    val srcW = bitmap.width.toFloat().coerceAtLeast(1f)
    val srcH = bitmap.height.toFloat().coerceAtLeast(1f)
    val scale = max(size.width / srcW, size.height / srcH)
    val drawW = ceil(srcW * scale).toInt().coerceAtLeast(1)
    val drawH = ceil(srcH * scale).toInt().coerceAtLeast(1)
    val left = ((size.width - drawW) * 0.5f).roundToInt()
    val top = ((size.height - drawH) * 0.5f).roundToInt()

    drawImage(
        image = bitmap,
        dstOffset = IntOffset(left, top),
        dstSize = IntSize(drawW, drawH),
        alpha = alpha.coerceIn(0f, 1f),
        colorFilter = colorFilter,
        blendMode = blendMode,
        filterQuality = FilterQuality.Medium,
    )
}

private fun DrawScope.drawAtmosphericSkyGradient(
    palette: SkyPalette,
    horizonGlowX: Float,
    noiseBrush: Brush?,
) {
    val mid01 = lerp(palette.stop0, palette.stop1, 0.5f)
    val mid12 = lerp(palette.stop1, palette.stop2, 0.5f)
    val mid23 = lerp(palette.stop2, palette.stop3, 0.5f)
    val mid34 = lerp(palette.stop3, palette.stop4, 0.5f)

    drawRect(
        brush = Brush.verticalGradient(
            0.00f to palette.stop0,
            0.12f to mid01,
            0.24f to palette.stop1,
            0.38f to mid12,
            0.52f to palette.stop2,
            0.65f to mid23,
            0.78f to palette.stop3,
            0.89f to mid34,
            1.00f to palette.stop4,
        ),
    )

    val horizonPeak = palette.horizonGlowAlpha.coerceIn(0f, 0.45f)
    if (horizonPeak > 0.004f) {
        val horizonCenter = Offset(
            x = size.width * horizonGlowX.coerceIn(0.12f, 0.88f),
            y = size.height * 1.06f,
        )
        val horizonRadius = max(size.width * 0.74f, size.height * 0.90f)
        drawRect(
            brush = Brush.radialGradient(
                0.00f to palette.horizonGlow.copy(alpha = horizonPeak),
                0.30f to palette.horizonGlow.copy(alpha = horizonPeak * 0.56f),
                0.64f to palette.horizonGlow.copy(alpha = horizonPeak * 0.16f),
                1.00f to Color.Transparent,
                center = horizonCenter,
                radius = horizonRadius,
            ),
            blendMode = BlendMode.Screen,
        )
    }

    if (noiseBrush != null) {
        drawRect(brush = noiseBrush)
    }
}

private fun DrawScope.drawHorizonEdgeGlows(
    dawnAlpha: Float,
    sunsetAlpha: Float,
) {
    if (dawnAlpha > 0.004f) {
        val center = Offset(0f, size.height * 0.88f)
        val radius = max(size.width * 0.58f, size.height * 0.72f)
        drawRect(
            brush = Brush.radialGradient(
                0.00f to Color(0xFFFFE4A5).copy(alpha = (0.88f * dawnAlpha).coerceIn(0f, 0.60f)),
                0.30f to Color(0xFFFFA862).copy(alpha = (0.52f * dawnAlpha).coerceIn(0f, 0.40f)),
                0.60f to Color(0xFFFF766C).copy(alpha = (0.22f * dawnAlpha).coerceIn(0f, 0.22f)),
                0.85f to Color.Transparent,
                center = center,
                radius = radius,
            ),
            blendMode = BlendMode.Screen,
        )
    }
    if (sunsetAlpha > 0.004f) {
        val center = Offset(size.width, size.height * 0.88f)
        val radius = max(size.width * 0.60f, size.height * 0.74f)
        drawRect(
            brush = Brush.radialGradient(
                0.00f to Color(0xFFFFD680).copy(alpha = (0.90f * sunsetAlpha).coerceIn(0f, 0.60f)),
                0.32f to Color(0xFFFF8042).copy(alpha = (0.56f * sunsetAlpha).coerceIn(0f, 0.42f)),
                0.62f to Color(0xFFEB4C62).copy(alpha = (0.24f * sunsetAlpha).coerceIn(0f, 0.24f)),
                0.86f to Color.Transparent,
                center = center,
                radius = radius,
            ),
            blendMode = BlendMode.Screen,
        )
    }
}

private fun DrawScope.drawPhotographicSunLayers(
    spec: SolarWindowSpec,
    sunDayBitmap: ImageBitmap?,
    sunGoldenBitmap: ImageBitmap?,
) {
    val center = Offset(spec.xNorm * size.width, spec.yNorm * size.height)
    val refScale = (size.height / 1080f).coerceAtLeast(0.55f)
    val gw = spec.goldenWeight.coerceIn(0f, 1f)

    // Paleta solar ótica adaptativa (branco-gelo ao meio-dia -> dourado-âmbar no horizonte)
    val c1 = Color(
        red = (244 + gw * 11f) / 255f,
        green = (250 - gw * 24f) / 255f,
        blue = (255 - gw * 105f) / 255f,
    )
    val c2 = Color(
        red = (212 + gw * 43f) / 255f,
        green = (236 - gw * 58f) / 255f,
        blue = (255 - gw * 165f) / 255f,
    )
    val c3 = Color(
        red = (182 + gw * 73f) / 255f,
        green = (220 - gw * 88f) / 255f,
        blue = (255 - gw * 185f) / 255f,
    )

    // Camada A: Halo atmosférico Rayleigh amplo (sunHalo)
    val haloAlpha = ((0.56f + gw * 0.36f) * spec.edgeFade * spec.haloVisibility).coerceIn(0f, 0.92f)
    if (haloAlpha > 0.005f) {
        val haloScale = 1.28f - spec.elevationNorm * 0.34f
        val haloRadius = 380f * refScale * haloScale
        drawCircle(
            brush = Brush.radialGradient(
                0.00f to c1.copy(alpha = (0.44f * haloAlpha).coerceIn(0f, 0.60f)),
                0.30f to c2.copy(alpha = (0.20f * haloAlpha).coerceIn(0f, 0.36f)),
                0.58f to c3.copy(alpha = (0.07f * haloAlpha).coerceIn(0f, 0.16f)),
                0.80f to Color.Transparent,
                center = center,
                radius = haloRadius,
            ),
            radius = haloRadius,
            center = center,
            blendMode = BlendMode.Screen,
        )
    }

    val discVis = (spec.edgeFade * spec.discVisibility).coerceIn(0f, 1f)
    if (discVis <= 0.005f) return

    // Camada B: Coroa solar interna concentrada (sunCorona em BlendMode.Plus)
    val coronaScale = 1.16f - spec.elevationNorm * 0.24f
    val coronaRadius = 128f * refScale * coronaScale
    val coronaAlpha = (discVis * 0.92f).coerceIn(0f, 0.92f)
    drawCircle(
        brush = Brush.radialGradient(
            0.00f to c1.copy(alpha = 0.62f * coronaAlpha),
            0.32f to c2.copy(alpha = 0.28f * coronaAlpha),
            0.62f to c3.copy(alpha = 0.08f * coronaAlpha),
            0.82f to Color.Transparent,
            center = center,
            radius = coronaRadius,
        ),
        radius = coronaRadius,
        center = center,
        blendMode = BlendMode.Plus,
    )

    // Camada C: Sprites fotográficos do Sol (sprite_01_sun_day + sprite_02_sun_golden em Screen)
    val sunScale = 1.14f - spec.elevationNorm * 0.24f
    val dayAlpha = (spec.dayWeight * discVis).coerceIn(0f, 1f)
    if (sunDayBitmap != null && dayAlpha > 0.005f) {
        val side = (360f * refScale * sunScale).roundToInt().coerceAtLeast(1)
        drawImage(
            image = sunDayBitmap,
            dstOffset = IntOffset((center.x - side * 0.5f).roundToInt(), (center.y - side * 0.5f).roundToInt()),
            dstSize = IntSize(side, side),
            alpha = dayAlpha,
            blendMode = BlendMode.Screen,
            filterQuality = FilterQuality.Medium,
        )
    }
    val goldenAlpha = (spec.goldenWeight * discVis).coerceIn(0f, 1f)
    if (sunGoldenBitmap != null && goldenAlpha > 0.005f) {
        val side = (520f * refScale * sunScale).roundToInt().coerceAtLeast(1)
        drawImage(
            image = sunGoldenBitmap,
            dstOffset = IntOffset((center.x - side * 0.5f).roundToInt(), (center.y - side * 0.5f).roundToInt()),
            dstSize = IntSize(side, side),
            alpha = goldenAlpha,
            blendMode = BlendMode.Screen,
            filterQuality = FilterQuality.Medium,
        )
    }

    // Camada D: Núcleo solar incandescente (sunCore) — garante visibilidade contra o céu claro de meio-dia
    val coreScale = 1.18f - spec.elevationNorm * 0.26f
    val coreRadius = 40f * refScale * coreScale
    val coreMid = Color(
        red = (248 + gw * 7f) / 255f,
        green = (252 - gw * 22f) / 255f,
        blue = (255 - gw * 95f) / 255f,
    )
    val coreEdge = Color(
        red = (225 + gw * 30f) / 255f,
        green = (244 - gw * 56f) / 255f,
        blue = (255 - gw * 165f) / 255f,
    )
    drawCircle(
        brush = Brush.radialGradient(
            0.00f to Color.White.copy(alpha = discVis),
            0.28f to coreMid.copy(alpha = 0.98f * discVis),
            0.48f to coreEdge.copy(alpha = 0.72f * discVis),
            0.70f to coreEdge.copy(alpha = 0.26f * discVis),
            0.94f to Color.Transparent,
            center = center,
            radius = coreRadius,
        ),
        radius = coreRadius,
        center = center,
        blendMode = BlendMode.Screen,
    )
}

private fun DrawScope.drawSunBreakthrough(
    spec: SolarWindowSpec,
    condition: DomainWeatherCondition,
) {
    val alpha = spec.breakthroughAlpha.coerceIn(0f, 0.65f)
    if (alpha <= 0.005f) return

    val center = Offset(spec.xNorm * size.width, spec.yNorm * size.height)
    val refScale = (size.height / 1080f).coerceAtLeast(0.55f)
    val radius = 380f * refScale * spec.breakthroughScale
    val gw = spec.goldenWeight.coerceIn(0f, 1f)

    val warmMid = Color(
        red = (212 + gw * 43f) / 255f,
        green = (236 - gw * 58f) / 255f,
        blue = (255 - gw * 165f) / 255f,
    )
    val innerColor = when (condition) {
        DomainWeatherCondition.FOG -> Color(0xFFFFFAF0)
        DomainWeatherCondition.CLOUDY -> Color(0xFFF4F8FF)
        DomainWeatherCondition.SNOW -> Color(0xFFEBF4FF)
        DomainWeatherCondition.RAIN -> Color(0xFFDAE4F2)
        else -> Color(0xFFFFF8E8)
    }
    val midColor = when (condition) {
        DomainWeatherCondition.SNOW -> Color(0xFFC8DEF8)
        DomainWeatherCondition.RAIN -> Color(0xFFAFC2DA)
        else -> warmMid
    }

    drawCircle(
        brush = Brush.radialGradient(
            0.00f to innerColor.copy(alpha = (0.54f * alpha).coerceIn(0f, 0.50f)),
            0.40f to midColor.copy(alpha = (0.24f * alpha).coerceIn(0f, 0.28f)),
            0.72f to midColor.copy(alpha = (0.07f * alpha).coerceIn(0f, 0.12f)),
            0.90f to Color.Transparent,
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
        blendMode = BlendMode.Screen,
    )
}

private fun DrawScope.drawMoonBreakthrough(
    xNorm: Float,
    yNorm: Float,
    alpha: Float,
) {
    val clamped = alpha.coerceIn(0f, 0.36f)
    if (clamped <= 0.005f) return

    val center = Offset(xNorm * size.width, yNorm * size.height)
    val refScale = (size.height / 1080f).coerceAtLeast(0.55f)
    val radius = 320f * refScale

    drawCircle(
        brush = Brush.radialGradient(
            0.00f to Color(0xFFDCEBFF).copy(alpha = (0.56f * clamped).coerceIn(0f, 0.26f)),
            0.42f to Color(0xFFA7C6F2).copy(alpha = (0.24f * clamped).coerceIn(0f, 0.14f)),
            0.76f to Color(0xFF7FA5DC).copy(alpha = (0.06f * clamped).coerceIn(0f, 0.06f)),
            1.00f to Color.Transparent,
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
        blendMode = BlendMode.Screen,
    )
}

private fun DrawScope.drawPhotographicMoonWithOcclusion(
    xNorm: Float,
    yNorm: Float,
    rotationDeg: Float,
    warmth: Float,
    alpha: Float,
    illumination: Float,
    isSouthernHemisphere: Boolean,
    localSkyColor: Color,
    loadedMoon: LoadedMoonBitmap?,
) {
    if (alpha <= 0.005f) return

    val center = Offset(xNorm * size.width, yNorm * size.height)
    val spriteSizePx = resolveMoonSpriteSizePx(size.minDimension)
    val discRadiusPx = resolveMoonOcclusionRadiusPx(spriteSizePx)
    val orientation = resolveMoonOrientationSpec(
        isSouthernHemisphere = isSouthernHemisphere,
        haloXFraction = loadedMoon?.haloXFraction ?: 0.50f,
        rotationDeg = rotationDeg,
    )

    // 1. Disco subtil de oclusão de estrelas atrás da face escura da Lua
    drawCircle(
        color = localSkyColor.copy(alpha = alpha.coerceIn(0f, 0.96f)),
        radius = discRadiusPx,
        center = center,
    )

    // 2. Luar atmosférico prateado proporcional à fase e deslocado conforme hemisfério
    val clampedIllum = illumination.coerceIn(0.08f, 1f)
    val haloScale = loadedMoon?.haloScale ?: 1f
    val haloShiftX = (orientation.effectiveHaloXFraction - 0.50f) * spriteSizePx * 0.45f
    val haloCenter = Offset(center.x + haloShiftX, center.y)
    val glowRadius = discRadiusPx * 3.4f * haloScale
    val glowPeak = (0.22f * alpha * (0.24f + 0.76f * clampedIllum)).coerceIn(0f, 0.24f)
    drawCircle(
        brush = Brush.radialGradient(
            0.00f to Color(0xFFD2E4FF).copy(alpha = glowPeak),
            0.28f to Color(0xFFA5C8F8).copy(alpha = glowPeak * 0.48f),
            0.58f to Color(0xFF78A0E1).copy(alpha = glowPeak * 0.16f),
            0.84f to Color.Transparent,
            center = haloCenter,
            radius = glowRadius,
        ),
        radius = glowRadius,
        center = haloCenter,
        blendMode = BlendMode.Screen,
    )

    // 3. Sprite fotográfico real da fase lunar (1024×1024 normalizado à escala 1.0) com rotação/espelho por hemisfério
    if (loadedMoon != null) {
        val sideInt = spriteSizePx.roundToInt().coerceAtLeast(1)
        val dstOffset = IntOffset(
            x = (center.x - sideInt * 0.5f).roundToInt(),
            y = (center.y - sideInt * 0.5f).roundToInt(),
        )
        val dstSize = IntSize(sideInt, sideInt)
        val moonTint = if (warmth > 0.04f) {
            ColorFilter.tint(lerp(Color.White, Color(0xFFFFE1B8), warmth * 0.42f), BlendMode.Modulate)
        } else {
            null
        }
        withTransform({
            rotate(degrees = orientation.effectiveRotationDeg, pivot = center)
            if (orientation.flipHorizontal) {
                scale(scaleX = -1f, scaleY = 1f, pivot = center)
            }
        }) {
            drawImage(
                image = loadedMoon.image,
                dstOffset = dstOffset,
                dstSize = dstSize,
                alpha = alpha.coerceIn(0f, 1f),
                colorFilter = moonTint,
                blendMode = BlendMode.Screen,
                filterQuality = FilterQuality.Medium,
            )
        }
    }
}

internal fun DrawScope.drawDriftingOverlayPlate(
    bitmap: ImageBitmap,
    alpha: Float,
    tintColor: Color,
    isStormCanopy: Boolean,
    timeSec: Float,
    isAnimated: Boolean,
) {
    if (alpha <= 0.004f || size.width <= 0f || size.height <= 0f) return
    val colorFilter = if (tintColor != Color.White) {
        ColorFilter.tint(tintColor, BlendMode.Modulate)
    } else {
        null
    }
    if (!isAnimated) {
        drawFullBleedPlate(bitmap = bitmap, alpha = alpha, colorFilter = colorFilter)
        return
    }

    val transform = resolveSinglePlateCloudTransform(
        isStormCanopy = isStormCanopy,
        timeSec = timeSec,
        isAnimated = true,
    )
    val srcW = bitmap.width.toFloat().coerceAtLeast(1f)
    val srcH = bitmap.height.toFloat().coerceAtLeast(1f)
    val cropScale = max(size.width / srcW, size.height / srcH)
    val totalScale = cropScale * transform.scale
    val drawW = ceil(srcW * totalScale).toInt().coerceAtLeast(1)
    val drawH = ceil(srcH * totalScale).toInt().coerceAtLeast(1)

    val slackX = ((drawW - size.width) * 0.5f).coerceAtLeast(0f)
    val slackY = ((drawH - size.height) * 0.5f).coerceAtLeast(0f)
    val shiftX = (transform.offsetXFraction * size.width).coerceIn(-slackX, slackX)
    val shiftY = (transform.offsetYFraction * size.height).coerceIn(-slackY, slackY)

    val left = ((size.width - drawW) * 0.5f + shiftX).roundToInt()
    val top = ((size.height - drawH) * 0.5f + shiftY).roundToInt()

    drawImage(
        image = bitmap,
        dstOffset = IntOffset(left, top),
        dstSize = IntSize(drawW, drawH),
        alpha = alpha.coerceIn(0f, 1f),
        colorFilter = colorFilter,
        filterQuality = FilterQuality.Medium,
    )
}

internal fun DrawScope.drawPhotographicLightning(
    boltBitmap: ImageBitmap?,
    boltAlpha: Float,
    ambientAlpha: Float,
    offsetXFraction: Float,
    flipX: Boolean,
) {
    val clampedAmbient = ambientAlpha.coerceIn(0f, 1f)
    if (clampedAmbient > 0.01f) {
        val glowCenterX = (0.50f + offsetXFraction).coerceIn(0.18f, 0.82f) * size.width
        drawRect(
            brush = Brush.radialGradient(
                0.00f to Color(0xFFD6E4FF).copy(alpha = (clampedAmbient * 0.34f).coerceIn(0f, 0.34f)),
                0.38f to Color(0xFF9EB4F2).copy(alpha = (clampedAmbient * 0.16f).coerceIn(0f, 0.18f)),
                1.00f to Color.Transparent,
                center = Offset(glowCenterX, size.height * 0.22f),
                radius = size.width * 0.52f,
            ),
            size = Size(size.width, size.height * 0.72f),
            blendMode = BlendMode.Screen,
        )
    }

    val clampedBolt = boltAlpha.coerceIn(0f, 1f)
    if (boltBitmap == null || clampedBolt <= 0.01f) return

    val dstW = ceil(size.width * 1.04f).toInt().coerceAtLeast(1)
    val dstH = ceil(size.height * 1.04f).toInt().coerceAtLeast(1)
    val left = (((size.width - dstW) * 0.5f) + (offsetXFraction * size.width)).roundToInt()
    val top = ((size.height - dstH) * 0.5f).roundToInt()
    val pivot = Offset(left + dstW * 0.5f, top + dstH * 0.5f)

    if (flipX) {
        withTransform({
            scale(scaleX = -1f, scaleY = 1f, pivot = pivot)
        }) {
            drawImage(
                image = boltBitmap,
                dstOffset = IntOffset(left, top),
                dstSize = IntSize(dstW, dstH),
                alpha = clampedBolt,
                filterQuality = FilterQuality.Medium,
            )
        }
    } else {
        drawImage(
            image = boltBitmap,
            dstOffset = IntOffset(left, top),
            dstSize = IntSize(dstW, dstH),
            alpha = clampedBolt,
            filterQuality = FilterQuality.Medium,
        )
    }
}

/**
 * Desenha precipitação contínua em *tiling* repetido com inclinação natural fixa (sem vento),
 * reutilizando [matrix] pré-alocada sem alocações por frame.
 * - [edgeFade]: suaviza os tiles nas margens laterais/inferior na chuva estática distante;
 * - [softenCenter]: reduz ligeiramente a densidade no centro na neve estática para manter leitura limpa.
 */
internal fun DrawScope.drawParallaxTiledPrecipitation(
    tile: ImageBitmap,
    tileSizePx: Float,
    speedXPerSec: Float,
    speedYPerSec: Float,
    skewDeg: Float,
    alpha: Float,
    timeSec: Float,
    phaseOffsetX: Float,
    phaseOffsetY: Float,
    matrix: Matrix,
    edgeFade: Boolean = false,
    softenCenter: Boolean = false,
) {
    val clampedAlpha = alpha.coerceIn(0f, 1f)
    if (clampedAlpha <= 0.005f || tileSizePx < 32f || size.width <= 0f || size.height <= 0f) return

    val tileSide = tileSizePx.roundToInt().coerceAtLeast(32)
    val rawOffsetX = (phaseOffsetX + timeSec * speedXPerSec) % tileSide
    val rawOffsetY = (phaseOffsetY + timeSec * speedYPerSec) % tileSide
    val startX = (if (rawOffsetX > 0f) rawOffsetX - tileSide else rawOffsetX) - tileSide
    val startY = (if (rawOffsetY > 0f) rawOffsetY - tileSide else rawOffsetY) - tileSide
    val endX = size.width + tileSide
    val endY = size.height + tileSide

    val skewTan = tan(skewDeg * (PI / 180.0)).toFloat()
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val padScale = 1.12f

    matrix.reset()
    val v = matrix.values
    v[Matrix.ScaleX] = padScale
    v[Matrix.SkewX] = padScale * skewTan
    v[Matrix.ScaleY] = padScale
    v[Matrix.TranslateX] = cx - padScale * (cx + skewTan * cy)
    v[Matrix.TranslateY] = cy - padScale * cy

    val dstSize = IntSize(tileSide, tileSide)
    withTransform({
        transform(matrix)
    }) {
        var y = startY
        while (y < endY) {
            val yi = y.roundToInt()
            val tileCenterY = (y + tileSide * 0.5f) / size.height
            var x = startX
            while (x < endX) {
                val tileCenterX = (x + tileSide * 0.5f) / size.width
                var tileAlpha = clampedAlpha
                if (edgeFade) {
                    val edgeFactorX = (1f - abs(tileCenterX - 0.5f) * 0.55f).coerceIn(0.62f, 1f)
                    val edgeFactorY = (1f - ((tileCenterY - 0.55f).coerceAtLeast(0f) * 0.48f)).coerceIn(0.68f, 1f)
                    tileAlpha *= edgeFactorX * edgeFactorY
                }
                if (softenCenter) {
                    val distCenter = abs(tileCenterX - 0.5f) + abs(tileCenterY - 0.5f)
                    val centerFactor = (0.76f + distCenter * 0.34f).coerceIn(0.76f, 1.0f)
                    tileAlpha *= centerFactor
                }
                drawImage(
                    image = tile,
                    dstOffset = IntOffset(x.roundToInt(), yi),
                    dstSize = dstSize,
                    alpha = tileAlpha.coerceIn(0f, 1f),
                    filterQuality = FilterQuality.Low,
                )
                x += tileSide
            }
            y += tileSide
        }
    }
}

private fun DrawScope.drawMinimalSkyStars(
    stars: List<SkyStar>,
    visibility: Float,
    timeSec: Float,
    twinkleEnabled: Boolean,
) {
    val w = size.width
    val h = size.height
    for (i in stars.indices) {
        val star = stars[i]
        val horizonFade = 1f - ((star.yFraction - 0.44f) / 0.36f).coerceIn(0f, 1f)
        if (horizonFade <= 0.02f) continue
        val twinkle = if (twinkleEnabled) {
            0.76f + 0.24f * sin(timeSec * star.twinkleSpeed + star.twinklePhase)
        } else {
            0.90f
        }
        val alpha = (star.baseAlpha * visibility * horizonFade * twinkle).coerceIn(0f, 0.85f)
        if (alpha <= 0.02f) continue

        val center = Offset(star.xFraction * w, star.yFraction * h)
        val radiusPx = star.radiusDp.dp.toPx()
        if (star.hasSoftHalo && twinkleEnabled) {
            drawCircle(
                color = star.color.copy(alpha = alpha * 0.18f),
                radius = radiusPx * 2.3f,
                center = center,
            )
        }
        drawCircle(
            color = star.color.copy(alpha = alpha),
            radius = radiusPx,
            center = center,
        )
    }
}

internal fun buildSkyStars(ultraLight: Boolean): List<SkyStar> {
    val count = if (ultraLight) 34 else 82
    val rng = Random(7331)
    val palette = arrayOf(
        Color(0xFFFFFFFF),
        Color(0xFFE3EEFF),
        Color(0xFFFFF4E3),
        Color(0xFFD4E6FF),
    )
    return List(count) { idx ->
        val isBright = idx % 9 == 0
        SkyStar(
            xFraction = rng.nextFloat(),
            yFraction = 0.03f + rng.nextFloat() * 0.74f,
            radiusDp = if (isBright) 1.25f + rng.nextFloat() * 0.50f else 0.65f + rng.nextFloat() * 0.65f,
            baseAlpha = if (isBright) 0.50f + rng.nextFloat() * 0.24f else 0.18f + rng.nextFloat() * 0.36f,
            twinkleSpeed = 0.50f + rng.nextFloat() * 1.05f,
            twinklePhase = rng.nextFloat() * (2f * PI.toFloat()),
            color = palette[rng.nextInt(palette.size)],
            hasSoftHalo = isBright,
        )
    }
}

private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val span = edge1 - edge0
    if (abs(span) < 0.0001f) return if (x >= edge1) 1f else 0f
    val t = ((x - edge0) / span).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun lerpAngleFraction(a: Float, b: Float, t: Float): Float {
    var delta = b - a
    if (delta > 0.5f) delta -= 1f
    if (delta < -0.5f) delta += 1f
    val r = (a + delta * t) % 1f
    return if (r < 0f) r + 1f else r
}
